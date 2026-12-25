---
title: "Stint Data Formats: Vein Order, Chisel & Finish"
summary: "Schema-validated JSON settings for Stint 0.8–0.13 vein order: wrapped webs, manual hammering, clocks, stint:chisel, and lit-web finish."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/stint/schemas/sequence.schema.json
  - suite/stint/src/main/java/dev/acemagex/stint/step/**
depends_on:
  - suite/stint/docs/veins.md
---
# Stint Data Formats: Vein Order, Chisel & Finish

### The veins' new order (0.8.0)

**`stint:hammer`** has the player strike an earlier `set_props` step's props in by hand, left-clicking each, in any order. The last one home ends with the split, `drive_ticks` later, and the step passes with 1 (with a `wedge`, the share of good blows).

<!-- schema: stint_sequence#/$defs/hammer -->
```json
{ "props": "spikes", "tool": { "mines": "minecraft:deepslate_iron_ore" }, "blows": 1, "depth": 0.35, "drive_ticks": 8,
  "blow_sound": "minecraft:block.heavy_core.place", "pop_sound": "minecraft:item.mace.smash_ground", "effect": "mypack:vein_split", "effect_at": "props" }
```

| Setting | Default | Meaning |
|---|---|---|
| `props` | required | The earlier step whose props are struck: a `stint:set_props` step or, since 0.23.0, one of another mod's type. A prop that carries a pick shape of its own is struck on that, posed as the prop is; one at a free point (`Anchor.Point`) cannot be struck |
| `tool` | any hand | `{ "mines": <block ID> }`: the striking hand must hold a right tool for that block's drops, its tier included. A block that does not exist is refused at load |
| `blows` | 1 | Blows a prop, 1 to 8; each sinks it its share of `depth`. A prop drawn at half size sinks half its model's length: 9/32 for a shaft of 9/16 leaves the head on the face |
| `depth`, `drive_ticks` | 0.35, 8 | How far a prop sinks in all, 0 to 1 block, and how long one blow's sinking takes, 1 to 40 ticks |
| `blow_sound`, `pop_sound` | none | Sound events the server plays to everyone near: at each blow, and when the split plays |
| `effect`, `effect_at` | none, `"props"` | As `stint:drive` |
| `wedge` (0.15.0) | none | Props gripped differently, judged by their ring, in place of `blows`: [a vein by ear](data-formats-veins-ear.md) |

With no props to strike it ends at once. It is never optional.

A deep vein's sequence in that order, with a clock:

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "memory", "type": "stint:recall", "on_fail": "count_as_missed", "settings": { "from": "faces", "length": 5 } },
    { "id": "spikes", "type": "stint:set_props",
      "input": { "item": "mypack:spike", "count": 3, "returns": "on_complete" },
      "settings": { "prop": { "item": { "id": "mypack:spike" } }, "grid": 3, "draw": "each", "take_back": false, "min_count": 3, "placement": "lenient", "score": "accuracy", "layout": "sphere" } },
    { "id": "trace", "type": "stint:trace", "ended_by": "hammer",
      "settings": { "path": { "type": "stint:web", "along": "spikes" }, "tolerance": 0.2, "complete": 0.9, "look": { "area": false } } },
    { "id": "hammer", "type": "stint:hammer", "settings": { "props": "spikes", "effect": "mypack:vein_split" } } ],
  "clock": { "from": "trace", "through": "hammer", "length": 1200, "zero": ["spikes", "trace"] },
  "yield": [ { "score": { "spikes": 1, "trace": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item" } },
             { "score": { "memory": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:memory_quale", "carrier": "item" } } ] }
```

#### `clock`: a clock over several steps (0.8.0)

| Key | Meaning |
|---|---|
| `from`, `through` | Required steps, `through` the same or a later one, with no `length` of its own and no live session between. The clock starts when `from` opens and stops when `through` resolves (a `stint:hammer` stops it at its last blow) |
| `length` | A Heddle quantity of ticks, worked out when it starts (at least 1), on the world's clock like a step's `length` |
| `zero` | The steps its running out costs, none after `through`: from then on each counts as 0, with its weight, in every `score` |

Run out, it ends every open step before `through` with what it has, and `through` waits to be played. It never fails the stint, so a vein may have one. The holder sees the time left by the crosshair.

#### `finish`: how the harvest goes (0.11.0)

<!-- schema: stint_sequence#/properties/finish -->
```json
{ "along": "chisel", "light_ticks": 40, "pop_ticks": 40, "light_colour": 4294959234,
  "pop_sound": "minecraft:item.mace.smash_ground", "effect": "mypack:vein_split" }
```

| Key | Default | Meaning |
|---|---|---|
| `along` | required | A `stint:chisel` or `stint:trace` step of the sequence: the line the light follows |
| `light_ticks` | 40 | How long the light takes over the whole line, 0 to 200 |
| `pop_ticks` | 40 | How long the blocks take to go, 1 to 200: the *k*-th of *n* goes *k* times this over *n* ticks after the light |
| `light_colour` | a warm near-white gold | An ARGB colour, signed or unsigned |
| `pop_sound` | none | Played once, as the first block goes. Each block has its own break sound too |
| `effect` | none | A Heddle effect, played at each prop as its block goes |

Once the last step has resolved, a light runs along the line, all its paths end to end, and stays. Any other line the stint drew goes when it starts (0.12.1). Then the target's blocks go one by one, in the order the light reached them; a block off the line goes with the point of it nearest the block. Each breaks, pays and leaves the record within one tick, its props with it. With no line there is no light, and the blocks go from the first prop outwards.

It needs a survival player holding the stint, and every block still to go loaded. Otherwise it waits: a player who left, or the next to touch the target, gets what is left. It goes on from where it was, across a restart too. A block broken or replaced meanwhile is not paid for, and what stands in its place is left alone. One that will not break is tried again at the end, then keeps a released record with the target's numbers. The inputs come back at the end.

**The yield runs once for each block,** on that block's drops, where it runs once for the whole target without a `finish`. Outcomes that mark the items come out the same. `heddle:pick`, `heddle:chance` and `heddle:random` roll for each block, an `outputs` list counts within one block's drops, and Knack's outcomes run once a block. `target_number` `size` stays the whole target's.

Refused at load: with `harvest` false, beside `hand_off`, along a step of another type, and on a zone or an entity. Leave it out where taking one block takes another with it.

**Changing a sequence's steps** locks every target already in play on it: a record plays only while its steps' IDs and types match. Give a new order a new file, and leave the old one for them.


### `stint:chisel`: cut a line by clicks (0.11.0)

The line is drawn as the trace's guide is, and each click of the use button on it cuts the stretch round it, drawn as a groove twice as wide, darker than the rock it lies on; the line is gone where it is cut (0.12.1). No holding. The step passes when `complete` of the line is cut and scores the share cut; an act that ends it (`ended_by`) or a clock running out passes it with what is cut by then. A face under rock cannot be clicked until it is dug open. The line stays drawn while the record is in play.

<!-- schema: stint_sequence#/$defs/chisel -->
```json
{ "path": { "type": "stint:web", "along": "spikes" }, "reach": 1, "tolerance": 0.25, "complete": 1,
  "tool": { "mines": "minecraft:deepslate_iron_ore" }, "sound": "minecraft:block.stone.hit", "effect": "mypack:chip",
  "spread": { "chunk": 0.125, "ticks": 2, "sound": "minecraft:block.lantern.hit", "particles": 2 },
  "look": { "guide_colour": 2431047600, "cut_colour": 1711276032, "cut_grain": 0.3, "width": 0.06 } }
```

| Setting | Default | Meaning |
|---|---|---|
| `path` | required | A path source, as `stint:trace`'s |
| `reach` | 1 | Blocks of line a click cuts, centred on it: everything within half of it, straight distance, so two legs on one line are cut together. 0.1 to 8. An uncut stretch under a quarter of it beside a cut one goes too |
| `tolerance` | 0.25 | Blocks: how far from the line a click may land. 0.01 to 1 |
| `complete` | 1 | The share of the line to cut. 0.1 to 1 |
| `tool` | any hand | As `stint:hammer`'s |
| `sound`, `effect` | none | Played where a click cut |
| `spread` (0.13.0) | dark at once | `{ "chunk", "ticks", "sound", "particles" }`: the cut goes dark outward from the place clicked, `chunk` blocks of line each way (0.125; 0.03125 to 8) every `ticks` (2; 1 to 20), each chunk with the sound once and that many chips of its rock at each place (0; up to 8). A cut counts at the click all the same; the step passes when its last spread is over. Refused when a click of this reach would spread for more than 200 ticks |
| `look` | pale line, cut to 60% of its rock's light | `{ "guide_colour", "cut_colour", "cut_grain", "width" }`, the width the line's. `cut_grain` (0.13.0; 0, 0 to 1) is how far apart the brightest and the darkest of the cut rock are, in soft patches that stay put in the world: 0.3 with the default colour leaves it 45% to 75% of its light. `cut_colour` is what the rock under it is multiplied by, its alpha how strongly (the default, 0x66000000, takes 40% of its light); the rock's texture stays |

It is never optional, and not for an entity target or a workpiece two blocks tall.
