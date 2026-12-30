---
title: "Qualia Breeding Rules"
summary: "Schema-validated JSON format for Qualia breeding rules: inheritance, mutations, parent/offspring subjects, and hooks."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/qualia/schemas/breeding.schema.json
depends_on:
  - suite/qualia/docs/entities.md
---
# Breeding and spawning rules

For a pack maker. Two kinds of data file set qualia on entities: breeding files (this page) at the moment a child is born, and [spawn files](spawning.md) at the moment a mob first spawns. Running either [by hand](spawning.md#by-hand), checking them and [what is refused](spawning.md#when-a-file-is-refused) are on that page too. They use the same entries as [carry rules](carry-rules.md), plus any Heddle outcome for what the entries cannot say. No script is needed. The quale must list `entity` ([Qualia on entities](entities.md)).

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
| `number` | one of the three | A Heddle quantity, landed by the shape's way back from a number ([carry rules](carry-formulas-and-hooks.md#a-formula-number)); the subjects below are what it reads. Refused on labels |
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
