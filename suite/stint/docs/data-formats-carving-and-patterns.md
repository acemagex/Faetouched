---
title: "Stint Data Formats: Carving, Tracing & Patterns"
summary: "Schema-validated JSON formats for stint:carve, stint:trace, sequence remains, and stint:pattern files."
kind: reference
status: active
updated: 2026-12-22
covers:
  - suite/stint/schemas/pattern.schema.json
  - suite/stint/schemas/sequence.schema.json
depends_on:
  - suite/stint/docs/carving-and-tracing.md
---
# Stint Data Formats: Carving, Tracing & Patterns

## Carving and tracing (0.7.0)

Three step types and one sequence key, for work done on a shaped piece or along a line: carving a staff out of a log, tracing a pattern on a face, chiselling one into it.  All three take their settings under `"settings"`, and refuse any key they do not know.

### `stint:carve`: chip a workpiece around a guide

The player holds attack on the workpiece and chips it cell by cell. A chip takes a cube of cells (1, 2x2x2 or 3x3x3, the player's choice) going into the material, or, on a workpiece (resolution 16) only, a plane: the whole layer of cells through the aimed one, square to the face (Heddle 0.14.0's planing), taken on the press. A chip that takes any guide cell **fails the step at once**, with no warning before (the author's 94 A: the player may ruin their staff). The step **passes with score 1** once no cell outside the guide shares a face with a guide cell ("until it is free"). A carve or trace step is required, never optional: the load refuses an optional one (two open at once would share one scene and its picks).

<!-- schema: stint_sequence#/$defs/carve -->
```json
{ "resolution": 16,
  "guide": { "boxes": [[7, 1, 7, 9, 14, 9], [6, 14, 6, 10, 15, 10], [5, 5, 5, 11, 6, 11]] },
  "look": { "side": "minecraft:block/stripped_oak_log", "end": "minecraft:block/stripped_oak_log_top", "guide_colour": 4293439552 } }
```

| Setting | Default | Meaning |
|---|---|---|
| `resolution` | required | `16`: the target is one `stint:workpiece`, its cells 1/16 of a block (16 x 16 x 16, or 16 x 32 x 16 for a piece two blocks tall, since 0.10.0). `1`: the target's own blocks are the cells (a kind with members, `heddle:block_blob`), each removed with no tool. Nothing else |
| `guide.boxes` | none | The cells to keep: boxes `[x0, y0, z0, x1, y1, z1]` of whole numbers, half-open (`x0` up to but not including `x1`), in the grid's own cells: 0 to 16 at resolution 16; at resolution 1, blocks from the members' lowest corner, 0 to 64. At most 32 boxes. Each box has `lo < hi` on every axis |
| `guide.blocks` | none | Resolution 1 only: a block ID or a `#tag`; every member of those blocks is a guide cell. With `boxes`, the guide is their union. At resolution 16 it is refused |
| `guide.pattern` | none | 0.10.0. Resolution 16 only, and alone: a saved pattern's ID (below). The step keeps the cells it began with, so saving the pattern again, or removing it, changes no carving under way. A pattern nobody has, or one not the workpiece's size, is refused when the step begins; a data load warns of it |
| `guide.workpiece` | none | 0.10.0. `true`, resolution 16 only, and alone: the pattern the workpiece itself names |
| `look` | stripped oak, gold | Resolution 16 only (refused at 1): `side` and `end`, sprites of the block atlas for the drawn body, and `guide_colour`, the guide's ARGB colour. **Colours are numbers**, written signed (`-1`) or unsigned (`4294967295`), never hex strings. A look: the game shows it, no row watches it |

A guide needs `boxes`, `blocks` or both, or a `pattern`, or `workpiece` (`"guide": {}` is refused). A guide with no cell inside the grid at the target is refused when the step begins, not at load, since the grid's size is known only then. A workpiece already missing guide cells is refused then too ("already ruined"). `on_fail` offered: `count_as_missed`, `end_with_score`, `fail_stint`; the author's design is `fail_stint`, so the stint ends failed and `remains` (below) can leave something. A `length` is allowed.

At resolution 1, a member another way removed (a player mining it) counts as gone but is never a chip: it does not ruin, and it is not the step's. A chip may take at most 20 blocks a second there. Resolution 16 allows 200 chips a second.

**What a chip's break takes along** in the same moment, such as the other half of a door or of a tall plant, counts as chipped too: it leaves the target, and a guide cell among it fails the step. A member that only turned into another block stays. One that falls a tick or more later (sugar cane, sand over a chipped block) isn't covered: the next touch ends the stint as `TARGET_GONE`, so leave such blocks out of `blocks`.

The workpiece's target file finds the block like any blob. A workpiece is one block, and as a `heddle:block_blob` two side by side are one blob too large and refused by `max_size` (one-block pieces as `heddle:block` are a target each); one two blocks tall needs `"max_size": 2`, and the step then takes nothing but the two blocks of one tall piece, or a single one:

<!-- schema: stint_target -->
```json
{ "format": 1, "kind": "heddle:block_blob", "blocks": "stint:workpiece", "max_size": 1, "floor": "none",
  "sequence": "mypack:staff/carve" }
```

`stint:workpiece` has no block item: a mod places one with `StintApi.workpieces().placeFrom(...)` from an item, or `place(level, pos)` from none. It gives back the item it was placed from, half worked if anything was done to it, until it is used ([Placed From an Item](carving-and-tracing.md#placed-from-an-item--taken-back-0140)), and otherwise drops nothing (a pack may add `data/stint/loot_table/blocks/workpiece.json`, which every broken piece then pays, an unused one beside its item). A carving's target is never ore: a stint that can fail is refused on `"floor": "ore"`.

At resolution 1 the target is a real blob, for instance a block of ore round a gold seam:

<!-- schema: stint_sequence#/$defs/carve -->
```json
{ "resolution": 1, "guide": { "blocks": "#mypack:seam" } }
```


### `stint:trace`: follow a path with the use button held

What is traced stays traced, in as many strokes as the player likes and however short each is, unless the file asks for one `stroke`.

The client draws the guide path and the growing stroke. Each sample of the held use button is judged on the server: it is **on** when within `tolerance` of a path, else off. Paths are cut into stations every `tolerance` of their length (at most 2,048 stations in all). Two consecutive on-samples of one stroke on the same path cover the stations between them; a jump across a gap, an off sample, or a sample that has not moved half a tolerance covers nothing new. The step **passes when coverage reaches `complete`**, with the score **coverage times accuracy** (accuracy is the share of samples that were on; 0 with no samples). It never fails by itself: with no `length` it waits; a `length` makes it time-gated and its deadline fails it with the coverage so far. A workpiece two blocks tall is refused (0.10.0), and an entity target is refused since 0.7.0 (the paths are fixed in world coordinates when the step begins).

<!-- schema: stint_sequence#/$defs/trace -->
```json
{ "path": { "type": "stint:points", "paths": [ [[0.5, 1.001, 0.2], [0.5, 1.001, 0.8]] ] },
  "tolerance": 0.06, "complete": 0.95,
  "look": { "guide_colour": 2431219120, "stroke_colour": 3758061618, "width": 0.04 } }
```

| Setting | Default | Meaning |
|---|---|---|
| `path` | required | A path source: `type` names a registered source (Stint's own are `stint:points` and `stint:web`, both below), and its other keys are that source's settings. An unknown or missing `type` is refused |
| `tolerance` | 0.06 | Blocks: a sample farther than this from every path is off it (about one cell at 16 a block). 0.01 to 1 |
| `complete` | 0.95 | The share of the paths' length that must be covered. 0.1 to 1 |
| `stroke` | none | (0.16.0) `{ "within": 20 }`: the first stroke is the only one, and may take that many ticks of the server, 1 to 1,200, from the press. However it ends, the step passes with the coverage and accuracy so far. A `length` beside it is then the time to begin the stroke |
| `look` | pale guide, gold stroke | `{ "guide_colour", "stroke_colour", "width", "area" }`: ARGB numbers as above, the ribbons' width in blocks, 0.01 to 0.5, and (0.8.0) whether the holder sees an outline round the faces to trace (default true) |

**Optional (0.16.0).** A trace may be `"optional": true`. It is then open until the next required step is done, and is skipped if it was not drawn by then, a stroke on it included. The steps between two required ones are open together, so the file is refused, with both steps named, when another trace or another of Stint's own steps that take clicks (`set_props`, `recall`, `beat`, `carve`, `chisel`, `hammer`, `sound`, `live_session`) stands there or is that next step. Two traces with a required step between them are fine; `needs` that exclude each other are no proof, for they are asked only as a step begins. Stint cannot see which clicks another mod's step takes: one beside an optional trace should not use the same button on the same faces. A `finish` runs only along a required line.

**`stint:points`** writes the paths out in the data:

| Key | Meaning |
|---|---|
| `paths` | 1 to 16 paths. Each is a list of points `[x, y, z]`, or `{ "points": [...], "face": "up" }` |
| a path's points | 2 to 64 of them, 256 in all, in **blocks from the target's origin** (a block target's own block, or the lowest corner of its members' bounding box), each coordinate within 63 blocks of it |
| `face` | A direction (`up`, `down`, `north`, `south`, `west`, `east`): the outward normal of every point in that path, for a carved body's cells, which the world's blocks cannot tell. Without it each point's normal is read from the world when the step begins (a point on a face between a solid block and an open one faces the open one; up when it cannot tell) |

**`stint:web`** (0.8.0) lays the paths itself, over a vein: a closed web over its outer shell, through up to nine points spread round it and every prop an earlier step set, wherever they are; one path from each prop to the next.

| Key | Default | Meaning |
|---|---|---|
| `along` | required | The earlier `stint:set_props` step whose props the web passes |
| `wrap` | 9 | Points spread round the vein that the web also passes, 0 to 9; 0: the props alone |
| `max_gap` | 32 | The longest path over the faces between two of its points, 1 to 64 blocks. A web that cannot be laid is tried through the props alone |

A stretch under rock is not seen and cannot be traced until it is dug open. A vein no web can be laid on is never stuck: the trace passes without a score, which a yield's weighted mean leaves out.

The points should lie on a surface the player can aim at: the target's own block faces, a carved workpiece's cells, or a flat surface the source itself gives (`TracePathSource.surface`, 0.23.0: picked in cells of 1/32 block, so a tolerance under 0.02 may not be met there). A sample on cells is judged to the cell, no finer. Another mod may register a path source with `RegisterStintEvent.tracePath`; one whose paths come from the world says whether a trace with none passes (`TracePathSource.passesWithoutPaths`). The paths are worked out once, when the step begins, and kept; a source may ask to draw them afresh for whoever takes the stint up, until some of them is traced (`againUntilTraced`, 0.23.0).

A carve followed by a trace, with `remains` for a ruined carving:

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "carve", "type": "stint:carve", "on_fail": "fail_stint",
      "settings": { "resolution": 16, "guide": { "boxes": [[7, 0, 7, 9, 16, 9]] } } },
    { "id": "inscribe", "type": "stint:trace",
      "settings": { "path": { "type": "stint:points", "paths": [ { "points": [[0.4, 0.5, 0.9], [0.6, 0.9, 0.9]], "face": "south" } ] } } } ],
  "remains": { "items": [ { "id": "mypack:broken_staff", "count": 1 } ], "consume": true } }
```

### `remains`: what a failed stint leaves (0.7.0)

A failing stint ran nothing before 0.7.0. A sequence's `remains` names items given when the stint ends **failed**, Heddle outcomes run over them, and whether the target is consumed. The author's 95: a ruined staff may drop a broken staff.

| Key | Default | Meaning |
|---|---|---|
| `items` | `[]` | At most 8 stacks, each `{ "id": <item ID>, "count": 1 to 64 }` (count 1 if left out). An ID that names no item when the stack is given is logged and left out, since the readers do not look at the game's registries |
| `run` | `[]` | Heddle outcomes run over the stacks before they are given, each `{ "score"?, "run" }` as a `yield` entry: a `score` names steps of this sequence and a step with no score counts 0. An outcome may change or replace a stack, never add one |
| `consume` | `false` | `true`: the target is removed when the stint ends failed, with no drops (members broken with no tool and nothing collected). Refused at load on a zone, whose blocks are a player's |

- **When:** only when the stint ends `FAILED` (a step's `fail_stint`, a live session's loss, a held zone's disturbance). Not on a reset, a target that is gone, an operator's `/stint end`, or a completion. The target is not consumed when a listener of the failed event began a new stint on it.
- **Order:** the stint ends as before (inputs lost, `StintEndedEvent(FAILED)` posted), then the remains are made, then the target is consumed. A listener on the failed event still sees the target in place.
- **To whom:** the player whose act failed the stint, into their inventory, what does not fit dropped at their feet. With no player (a deadline found at a chunk load, a zone's disturbance), dropped at the target: a block target's centre, an entity's position, a zone's corner. `consume` with no player drops nothing.
- **On ore:** a stint on ore never fails, so a sequence with `remains` is refused where an ore target file names it (the target is refused, the sequence alone still loads).
- **Marked for the world check** (rule 8): `remains` is in `schemas/kinds.json`'s `world` list, watched by the console row `stint-remains` and broken by a fault in `testing/world-faults.json`.

Checked when the files load, beyond the schema: `resolution` is 1 or 16; box numbers whole, in bounds, `lo < hi`, at most 32 boxes; `blocks` only at resolution 1 and `look` only at 16; a trace's tolerance and complete within their bounds and its path source known and satisfied; `stint:points` within 16 paths, 2 to 64 points, 256 points in all, 63 blocks; a carve step never optional; an optional trace never where a second trace, or another step of Stint's own that takes clicks, could be open beside it; `remains` within 8 stacks, counts 1 to 64, a `run` score naming a step of the sequence, `consume` a boolean and not on a zone.

## A pattern file: `data/<namespace>/stint/pattern/<path>.json` (0.10.0)

The cells a carver keeps of a log two blocks tall, for `stint:carve`'s `guide.pattern`. Made in the game with the pattern editor (`/stint pattern place`, then `save <id>`; [the editor's page](pattern-editor.md)) and as readable as a drawing:

<!-- schema: stint_pattern -->
```json
{ "format": 1, "resolution": 16, "size": [16, 32, 16],
  "layers": [
    { "y": [2, 30],
      "rows": ["................", "................", "................", "................", "................", "................", "................", ".......##.......",
               ".......##.......", "................", "................", "................", "................", "................", "................", "................"] } ],
  "mymod:stave": { "slots": 3 } }
```

| Key | Meaning |
|---|---|
| `format`, `resolution`, `size` | 1, 16 and `[16, 32, 16]`: the only ones this version reads |
| `layers` | Lowest first. `y` is from and to, the end not counted: every height between has the same `rows`. A height no layer names is empty. A row is one z (0 first), its characters one x each (0 first): `#` a cell to keep, `.` none |
| a key with a namespace | Another mod's (Cantrip's school and slots). A save keeps it word for word, and Stint never reads it. A key with no namespace is refused |

A pattern with no cell is refused. One that fails is left out with one log line; the rest load.
