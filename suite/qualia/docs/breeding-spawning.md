# Breeding and spawning rules

For a pack maker. Two kinds of data file set qualia on entities at the moment a child is born and at the moment a mob first spawns. They use the same entries as [carry rules](carry-rules.md), plus any Heddle outcome for what the entries cannot say. No script is needed. The quale must list `entity` ([Qualia on entities](entities.md)).

## Breeding files

`data/<namespace>/qualia/breeding/<path>.json`, in your pack's own namespace (`minecraft` and `qualia` are refused).

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1` |
| `entities` | yes | The child's entity types: IDs or `#tags` (`"minecraft:cow"`, `"#mypack:fae_beasts"`) |
| `inherit` | no | Quale IDs, each taken whole from one parent or the other, half and half. Short for `{ "quale": q, "from": ["parent_a", "parent_b"], "aggregate": "pick_each" }` |
| `carry` | no | Entries, as in a carry rule (below) |
| `outcome` | no | Any Heddle outcome, run after `inherit` and `carry` |

At least one of `inherit`, `carry` and `outcome`. A quale is written once: by `inherit` or by one `carry` entry, not both.

**An entry in `carry`:**

| Key | Required | Meaning |
|---|---|---|
| `quale` | yes | The quale written. It must be declared and list `entity` |
| `from` | one of `from`, `value`, `number` | Which entities the value is read from: a list of `"parent_a"` and `"parent_b"`. Subject names only, never selectors |
| `aggregate` | no | How the parents' values become one. Any rule the quale's shape allows as a combine (`weighted`, `lowest`, `highest`, `union`, `shared`, with an optional `min_share`), `"mean"`, `"pick"` or `"pick_each"`. Left out: the quale's own `combine`; a quale with none must name one |
| `through` | no | A change to the reading, as in a carry rule ([through](carry-rules.md#through)); not on labels |
| `value` | one of the three | A fixed value to set, written as the shape writes values |
| `number` | one of the three | A Heddle quantity, landed by the shape's way back from a number ([carry rules](carry-rules.md#a-formula-number)); the subjects below are what it reads. Refused on labels |
| `to` | no | Who receives the value: a list of `"offspring"`, `"parent_a"`, `"parent_b"`. Left out: `["offspring"]` |

`aggregate` goes only with `from`, and `through` not with `value`.

**Every entity counts as amount 1,** since a mob has no count. So over parents `weighted` equals `mean`, and `pick` equals `pick_each`. Weighing the parents by health or size is a rule of its own: write a `number` entry.

A parent that is not there (gone by then) adds no value. An entry that finds no parent writes nothing.

### The subjects

Rules in `carry` and `outcome` name these (`"subject": "parent_a"` focuses a rule on one, [rules over qualia](rules.md)):

| Subject | Is |
|---|---|
| `parent_a`, `parent_b` | the parents, in the game's own order |
| `offspring` | the child; also the context's entity |
| `player` | the player who caused the breeding, when there is one; also the context's actor |

### Which rules run

**Every rule whose `entities` match the child runs,** in file ID order, so a pack's and a mod's rules for the same animal compose. Within a rule: `inherit`, then `carry`, then `outcome`. Each step sees the earlier ones' writes on the offspring.

### Worked example 1: plain inheritance

<!-- schema: breeding -->
```json
{ "format": 1, "entities": ["#mypack:fae_beasts"], "inherit": ["mypack:coat", "mypack:vigour"] }
```

Each calf takes its coat from one parent or the other, and its vigour from one parent or the other, each by a fair draw.

### Worked example 2: a mutation chance that rises with a trait

Two quale files (`mypack:coat` and `mypack:vigour`):

<!-- schema: quale -->
```json
{ "format": 1, "shape": { "type": "labels", "labels": ["silver", "dusk", "moonlit"] }, "carriers": ["entity"], "colour": "#B9A9E8" }
{ "format": 1, "shape": "percentage", "carriers": ["entity"], "colour": "#7FD08A" }
```

The rule: the coat and the vigour are inherited first. Then, when parent A is silver and parent B is dusk, a chance that rises with parent A's vigour adds `moonlit` to the calf's coat. The chance is 2 % at vigour 0 and 20 % at 100:

<!-- schema: breeding -->
```json
{
  "format": 1,
  "entities": ["#mypack:fae_beasts"],
  "inherit": ["mypack:coat", "mypack:vigour"],
  "outcome": {
    "type": "if",
    "condition": { "type": "all", "conditions": [
      { "type": "qualia:quale_is", "subject": "parent_a", "quale": "mypack:coat", "has": "silver" },
      { "type": "qualia:quale_is", "subject": "parent_b", "quale": "mypack:coat", "has": "dusk" },
      { "type": "chance", "probability": { "type": "curve",
          "input": { "type": "qualia:quale", "subject": "parent_a", "quale": "mypack:vigour" },
          "points": [[0, 0.02], [100, 0.2]] } }
    ] },
    "then": { "type": "qualia:set_quale", "subject": "offspring", "quale": "mypack:coat", "mode": "add", "value": "moonlit" }
  }
}
```

### Worked example 3: either parent order

The same condition for silver and dusk in either order is an `any` of two `all`s. Here the chance rises with the higher of the two parents' vigour:

<!-- schema: rule#/$defs/condition at /condition -->
```json
{
  "condition": { "type": "all", "conditions": [
    { "type": "any", "conditions": [
      { "type": "all", "conditions": [
        { "type": "qualia:quale_is", "subject": "parent_a", "quale": "mypack:coat", "has": "silver" },
        { "type": "qualia:quale_is", "subject": "parent_b", "quale": "mypack:coat", "has": "dusk" } ] },
      { "type": "all", "conditions": [
        { "type": "qualia:quale_is", "subject": "parent_a", "quale": "mypack:coat", "has": "dusk" },
        { "type": "qualia:quale_is", "subject": "parent_b", "quale": "mypack:coat", "has": "silver" } ] } ] },
    { "type": "chance", "probability": { "type": "curve",
        "input": { "type": "max", "values": [
          { "type": "qualia:quale", "subject": "parent_a", "quale": "mypack:vigour" },
          { "type": "qualia:quale", "subject": "parent_b", "quale": "mypack:vigour" } ] },
        "points": [[0, 0.02], [100, 0.2]] } }
  ] }
}
```

### When breeding rules run

On NeoForge's `BabyEntitySpawnEvent`, listened to last and skipped when the birth is cancelled (a cancelled birth makes no child), on the final child (another mod's replacement of the child included). The child is not in the world yet, so its values go out with its first sync to each client. The random source is the level's, so a birth differs each time.

**What it covers:** whatever posts that event: vanilla's `Animal.spawnChildFromBreeding` and the fox's breeding goal, so every animal whose breeding ends in that call (cows, sheep, pigs, wolves, horses and most others; not the frog, the turtle or the sniffer, below). EntityJS 1.5.2's animals (`AnimalEntityJS`, `TameableMobJS`) call vanilla's `spawnChildFromBreeding` (read in their jar), so their births run breeding rules, and their spawns reach spawn rules.

**What it does not cover:**

- **Villagers.** Their breeding posts no such event. A villager's child reaches **spawn rules** as the type `breeding`, with no parents named. A pack that wants villager inheritance runs `Qualia.breed` from a script.
- **Frogs, turtles and sniffers, and chicks from thrown eggs.** A frog's breeding makes it carry spawn, a turtle's lays an egg and a sniffer's drops an egg (their overrides never post the event, read in NeoForge 21.1.265's classes by a reviewer); the young hatch later from frogspawn, a turtle egg or a sniffer egg, and a chick from a thrown egg, all added with no spawn setup, so they reach no rule either and start at the defaults. A script that wants them graded calls `Qualia.breed` or `Qualia.spawned` on the young itself.
- **A child made by a spawn egg used on a grown animal,** and the baby mobs a spawn egg makes the same way (zombie, husk, drowned, zombie villager, piglin, zombified piglin, zoglin): these reach no rule at all (a villager's child, made that way, reaches spawn rules as `breeding`).

## Spawn files

`data/<namespace>/qualia/spawn/<path>.json`:

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1` |
| `entities` | yes | Entity types: IDs or `#tags` |
| `spawn_types` | no | Which spawns it runs on (the table below). Left out: every covered type |
| `player_within` | no | How far to look for the player to scale by, in blocks, a whole number from 1 to 256. Default 128 (vanilla's despawn distance) |
| `outcome` | yes | Any Heddle outcome |

### The subjects

| Subject | Is |
|---|---|
| `entity` | the mob; also the context's entity |
| `player` | the nearest player within `player_within` of the spawn position; also the context's actor |

**With no player near, `player` is missing,** so a rule reading it gets Heddle's stand-ins: a quantity is 0, a condition says no. A rule that must not scale without a player wraps itself in an `if` on a condition about `player` ([rules](rules.md)).

**Every matching rule runs,** in file ID order, as breeding rules do: one whose `entities` match and whose `spawn_types` hold the spawn's type (or list none).

### Worked example 4: a zombie's toughness from the player's progress

Quest progress is a pack script's quantity. `mypack:progress` stands in for it; a script registers it ([Heddle scripts](../../heddle/docs/scripts.md)):

```js
// kubejs/server_scripts/progress.js
HeddleEvents.registerTypes(event => {
  event.quantity('mypack:progress', (ctx, settings) => {
    var player = ctx.entity().orElse(null)          // the rule below focuses it on the player
    return player == null ? 0 : player.persistentData.getInt('mypack_progress')
  })
})
```

The quale (`mypack:toughness`) and the rule:

<!-- schema: quale -->
```json
{ "format": 1, "shape": { "type": "number", "min": 0, "max": 10, "decimals": 1 }, "carriers": ["entity"], "colour": "#C05050",
  "bands": [ { "from": 7, "band": "bad" } ] }
```

<!-- schema: spawn -->
```json
{
  "format": 1,
  "entities": ["minecraft:zombie", "minecraft:husk", "minecraft:drowned"],
  "spawn_types": ["natural", "spawner", "patrol", "reinforcement"],
  "outcome": { "type": "qualia:set_quale_from_number", "quale": "mypack:toughness",
    "number": { "type": "curve", "input": { "type": "mypack:progress", "subject": "player" },
      "points": [[0, 1], [25, 2], [60, 5], [100, 8]] } }
}
```

A player at progress 40 meets zombies of toughness 3.2: 40 lies between 25 and 60, so the curve gives 2 + 3 x 15/35 = 3.286, rounded down to one decimal. With no player near, `mypack:progress` reads 0 and the curve gives 1.0. The drowned that a zombie becomes keeps its toughness, since a conversion keeps every value and this rule does not list `conversion` ([entities](entities.md#what-happens-when-the-entity-changes)).

### When spawn rules run

On NeoForge's `FinalizeSpawnEvent`, listened to last. It fires when a mob is first set up, and not when a saved mob loads again, so a value set at spawn is set once. A rule runs even when the event was cancelled, since a cancelled event still spawns the mob; it is skipped only when the spawn itself is cancelled.

**The spawn types** are vanilla's, written in lower case. The covered ones, by what spawns the mob:

| `spawn_types` | What spawns it |
|---|---|
| `natural` | the game's natural spawning; also village cats and phantoms |
| `spawner`, `trial_spawner` | spawners and trial spawners |
| `spawn_egg`, `dispenser`, `bucket`, `triggered` | any spawn made through `EntityType`, with the type its caller gives (`triggered`: also a skeleton horse trap) |
| `command` | `/summon` without data, and `/raid` |
| `event` | raids, village sieges, wandering traders and their llamas |
| `patrol` | pillager patrols |
| `jockey` | the rider of a strider, the chicken under a chicken jockey. A spider's skeleton rider takes the **spider's** own spawn type |
| `reinforcement` | zombie reinforcements |
| `mob_summoned` | evokers' vexes, a village's iron golem |
| `breeding` | a villager's child (no parents named) |
| `conversion` | a mob that converted; runs after Qualia's copy of the old mob's values ([entities](entities.md#what-happens-when-the-entity-changes)) |

**World generation is not covered.** `chunk_generation` and `structure` are refused in `spawn_types`, and such spawns run no rule: their level is a world-generation region, not a world a rule can run in, and may be off the server thread. A mob placed by world generation starts at the defaults.

**Not covered either:** an entity that is not a mob (an item, an arrow, a boat); `/summon` given data (vanilla skips setting the mob up then); a mob another mod adds without setting it up; a conversion that does not post `LivingConversionEvent.Post`. For these a script calls `Qualia.spawned(entity, { type: ... })` ([by hand](#by-hand)).

### The cost

A spawn with no matching rule costs one hash lookup by entity type (the lookup is filled on the first spawn of each type after a load or a tag update). The search for the nearest player runs only when a matching rule may read a player, which is when it names `"player"`, or uses a rule type outside Heddle's, Qualia's and vanilla's namespaces (a script's or another mod's type may read the actor). It is one pass over the level's players.

## By hand

For a mob or a birth the events do not reach, or to try a rule:

```js
// a mob made by a script, set as a spawn would set it
var e = level.createEntity('minecraft:zombie'); e.setPos(x, y, z); e.spawn()
Qualia.spawned(e, { player: player, type: 'natural' })   // runs every zombie spawn rule that lists natural, or lists none
Qualia.breed(cowA, cowB, calf, { player: player, seed: 42 })   // every breeding rule for the calf's type, repeatably
// or any rule at all, through Heddle directly
Heddle.apply(Heddle.outcome({ type: 'qualia:set_quale', quale: 'mypack:coat', value: 'dusk', subject: 'calf' }),
  Heddle.context(level).entitySubject('calf', calf).seed(42).build(), Heddle.outputs().build())
```

| Call | Options | Returns |
|---|---|---|
| `Qualia.breed(parentA, parentB, child[, options])` | `player` (the player who caused it), `seed` (a whole number: the rules draw from a fresh seeded source, so a run repeats) | how many entries and outcomes ran |
| `Qualia.spawned(entity[, options])` | `player`, `seed`, `type` (the spawn type the rules are matched against; `command` by default) | how many outcomes ran |

- By hand, **no nearest player is searched for:** the `player` option is the subject `player`, whatever the distance, and with none the subject is missing.
- With no `type`, a rule that lists `spawn_types` without `command` does not run.
- Java: `QualiaApi.breed` and `QualiaApi.spawned` ([entities](entities.md#for-a-mod-author)).

**Commands** ([commands](commands.md)): `/qualia breed <parent a> <parent b> <child> [seed <n>]` and `/qualia spawned <entity> [type <spawn type>] [seed <n>]` run the rules by hand and return how many ran (-1 on error). A player running the command is the `player`.

**Checking:** `/qualia breeding list`, `refused` and `check <name> <json>`, and the same under `/qualia spawn`: `list` shows each loaded rule, `refused` each refused file with its reason, `check` runs the loader's checks on a file given as text and loads nothing.

## When a file is refused

A refused file loads nothing, and the rest load. Each refusal is one error line in the log naming the file (`mypack:qualia/breeding/cow.json: ...`), and `/qualia breeding refused` or `/qualia spawn refused` lists them until the next `/reload`. Refused:

- a missing or newer `format`; the namespace `minecraft` or `qualia`; an unknown key (`inherit` in a spawn file, `spawn_types` in a breeding file);
- `entities` missing or empty, an entry that is not an ID or a `#tag`, or an ID no entity type has registered;
- a breeding file with none of `inherit`, `carry` and `outcome`; a spawn file with no `outcome`;
- an `inherit` or entry quale that is not declared, or does not list `entity`; a quale written twice by `inherit` and `carry`;
- an entry with none or several of `from`, `value` and `number`; `aggregate` with no `from`; `through` with `value`; `through` or `number` on a shape with no way back from a number (labels);
- a `from` or `to` naming anything but its subjects (`parent_a`, `parent_b` for `from`; `offspring`, `parent_a`, `parent_b` for `to`), or a selector;
- an aggregate the shape does not allow, a `min_share` that is not a whole percent from 1 to 50 or is on a rule that takes none, or no aggregate on a quale with no `combine`;
- an `outcome` or a `number` that does not read (with Heddle's path);
- an unknown `spawn_types` entry, or `chunk_generation` or `structure`;
- a `player_within` that is not a whole number from 1 to 256.
