---
title: "Qualia Spawning Rules"
summary: "Schema-validated JSON format for Qualia spawn rules, nearest-player scaling, manual script invocation, and load refusals."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/qualia/schemas/spawn.schema.json
depends_on:
  - suite/qualia/docs/entities.md
---
# Qualia Spawning Rules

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

Quest progress is a pack script's quantity. `mypack:progress` stands in for it; a script registers it ([Heddle scripts](../../heddle/docs/scripts-rules.md)):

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
