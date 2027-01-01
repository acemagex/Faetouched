---
title: "Stint: The Tracing Table"
summary: "stint:tracing_table: a piece stands on it and turns by quarter turns, so each of its six sides can be traced; keys, closer view, piece files, stint:side."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/table/**
  - suite/stint/src/main/java/dev/acemagex/stint/client/TableClient.java
  - suite/stint/src/main/java/dev/acemagex/stint/client/TableInput.java
  - suite/stint/src/main/java/dev/acemagex/stint/client/Closer.java
  - suite/stint/schemas/piece.schema.json
depends_on:
  - suite/stint/docs/carving-and-tracing.md
  - knowledge/gameplay/suite-roadmap/station-contract.md
---
# The Tracing Table (`0.31.0`)

`stint:tracing_table` is a low table for any mod whose things are traced on. A piece is set on it, stands there in the world, and turns by quarter turns, so that each of its six sides comes before the player. There is no window: the line is on the piece, and the words stand beside it.

Stint brings the block with a plain model and **no recipe**: a pack gives it one.

## At the Table

| The player | What happens |
|---|---|
| Uses the table with a piece in the hand | One of it stands on the table, its first side toward them, and that side's line lights up |
| Holds the use button and follows the line | The line is traced, as [anywhere else](carving-and-tracing.md#tracing-stinttrace) |
| Clicks an arrow beside the piece, or presses an arrow key | A quarter turn, seen by everybody near. Then the new side's line lights up |
| Presses M | A closer view: four times larger, the mouse slowed by as much. The wheel goes to twice and eight times. M again, or looking away, ends it |
| Clicks the piece from another side of the table | The side that faces them is the one in work from now on |
| Sneaks and uses it with an empty hand | The piece is in their hand again |

- **Sides are numbered:** 1 is the one toward whoever set the piece on, 2 to 4 follow as it is turned to the left, 5 is its top and 6 its foot.
- **A side that is done keeps its line in sight** until the piece is lifted. It does not light up again by itself, only when it is clicked.
- **A line half traced stays on its side.** It is on the item (`stint:half_traced`), so turning, lifting, breaking the table and a restart keep it, and any tracing table goes on with it.
- **One player at a time.** Whoever traces has the piece alone: another can't turn or lift it, and is told why. Once they leave, the next one goes on.
- **The keys work only at a piece** and can be changed in the game's controls. They send a turn to the server, which asks for the same reach and the same right as a click.

## What the Table Keeps

Its one slot is called `workpiece`, as the [station contract](../../../knowledge/gameplay/suite-roadmap/station-contract.md) asks. No hopper and no pipe reaches it. A broken table drops the piece as it stands, with its half-traced lines. What a side's stint pays for goes onto the piece where it stands. Anything more than the one piece goes to the player.

## A Piece File

`data/<namespace>/stint/piece/<path>.json` says which items can be set on, and what they look like there. An item without one is refused with words. Schema: `suite/stint/schemas/piece.schema.json`.

<!-- schema: stint_piece -->
```json
{ "format": 1, "items": "mypack:staff", "pattern": "mypack:stave",
  "around": { "width": 0.125, "height": 1, "up": 0.25 },
  "ends": { "width": 0.125, "height": 0.125 } }
```

| Key | Meaning |
|---|---|
| `items` | An item, a `#tag`, or a list of up to 64. Required |
| `pattern` or `box` | One of them: the cells of a [pattern](carving-and-tracing.md#patterns--the-pattern-editor-0100--0120), or a plain box `[x, y, z]` of at most `[16, 32, 16]` cells, 16 to a block. Empty cells round a pattern are cut off |
| `look` | The sprites it is drawn with, `side` and `end`. Default: stripped oak |
| `around` | The part of sides 1 to 4 that is traced on: `width` and `height` in blocks (0.1 to 2), and `up`, how far its middle lies above the piece's own. Required |
| `ends` | The same for the top and the foot. Without it nothing is traced there |

A file that is wrong is left out, and the log says why.

## A Side's Stint

A target file of kind `heddle:block` with `"blocks": "stint:tracing_table"` and `placed_from` set to the item says which sequence a side begins. The sequence belongs to **one side**: it ends when the side is done, and the next side begins its own.

<!-- schema: stint_sequence -->
```json
{ "format": 1, "harvest": false,
  "steps": [ { "id": "trace", "type": "stint:trace",
    "needs": { "type": "heddle:compare", "left": { "type": "heddle:target_number", "name": "side" }, "op": "<=", "right": 4 },
    "settings": { "path": { "type": "stint:side", "lines": [ [[-0.04, -0.2], [0.04, 0], [-0.04, 0.2]] ] }, "tolerance": 0.025 } } ],
  "yield": [ { "run": { "type": "mymod:engrave", "subject": "workpiece" } } ] }
```

- **`stint:side`** is the path source. Each point of `lines` is `[right, up]` in blocks from the middle of the side's part, seen from in front with the piece upright. At most 16 lines, 64 points in a line and 256 in all. A line that leaves the part can't be traced, and the log says so.
- **The number `side`** of the target is the side in work: 1 to 6.
- **The item `workpiece`** is the piece on the table, for conditions and for outcomes. An outcome that changes it changes the piece that stays there.
- **Give the first step a `needs`** that refuses a side which can't be worked. Its `reason` is what the player reads.
- `tolerance` of a slender piece is small: a fortieth of a block for a staff. A surface less than half a block wide is picked in finer cells for it, up to 256 to a block (`SurfaceGrid.fineness`).

## The Client's Side

The piece is a body of cells drawn by Heddle, as a carving is. A turn takes a third of a second. The arrows are drawn strokes, so they need no texture.

[The words beside the piece](words-beside-the-work.md) say what to do next: trace this side, look closer (until the player has done so once), this side is done, take it off. `/stint client` tells what stands on each table.

## Art to Draw

The model uses the game's own textures. A finished table needs these, in `suite/stint/src/main/resources/assets/stint/textures/block/`: `tracing_table_top.png`, `tracing_table_side.png`, `tracing_table_bottom.png`.

## Tests

Three server rows: `table-sides` (five sides traced, the sixth refused), `table-kept` (half-traced lines through a turn, a lift, a save and a broken table) and `table-shared` (two players). They hand the server finished strokes, so how a stroke feels, the keys, the arrows and the closer view show only in a game.
