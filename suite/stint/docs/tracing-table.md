---
title: "Stint: The Tracing Table"
summary: "stint:tracing_table: a piece lies flat on it and is rolled over by quarter turns, to trace each side; arrows, keys, a view from above, piece files, stint:side."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/table/**
  - suite/stint/src/main/java/dev/acemagex/stint/client/TableClient.java
  - suite/stint/src/main/java/dev/acemagex/stint/client/TableInput.java
  - suite/stint/src/main/java/dev/acemagex/stint/client/Closer.java
  - suite/stint/src/main/java/dev/acemagex/stint/client/Above.java
  - suite/stint/schemas/piece.schema.json
depends_on:
  - suite/stint/docs/carving-and-tracing.md
  - knowledge/gameplay/suite-roadmap/station-contract.md
---
# The Tracing Table (`0.31.0`)

`stint:tracing_table` is a low table for any mod whose things are traced on. A piece is set on it, lies there in the world, and is rolled over by quarter turns. **The side that is up is the one that is traced,** so every side with something to trace comes up in turn, and it can be worked from any side of the table. There is no window: the line is on the piece, and the words stand beside it. That it lies flat is the author's choice (2027-01-01).

Stint brings the block with a plain model and **no recipe**: a pack gives it one.

## At the Table

| The player | What happens |
|---|---|
| Uses the table with a piece in the hand | One of it lies on the table, lengthwise before them, its head to their right. Its first side is up, and that side's line lights up |
| Holds the use button and follows the line | The line is traced, as [anywhere else](carving-and-tracing.md#tracing-stinttrace) |
| Clicks an arrow beside the piece, or presses an arrow key | It rolls over that way by a quarter turn, seen by everybody near. Then the new side's line lights up |
| Presses M | A closer view, straight down onto the side: four times larger, the mouse slowed by as much. The wheel goes to twice and eight times. M again, or looking away, ends it |
| Sneaks and uses it with an empty hand | The piece is in their hand again |

- **Sides are numbered:** 1 is up when the piece is set on, 2 to 4 follow as it is rolled away from whoever set it on, 5 is its head and 6 its foot.
- **There is an arrow for each way that brings up a side with something to trace,** and the keys go by the same rule. A staff has two, away and toward: it is never tipped onto its end.
- **A side that is done keeps its line in sight** until the piece is lifted. It does not light up again by itself, only when it is clicked.
- **A line half traced stays on its side.** It is on the item (`stint:half_traced`), so turning, lifting, breaking the table and a restart keep it, and any tracing table goes on with it.
- **One player at a time.** Whoever traces has the piece alone: another can't turn or lift it, and is told why. Once they leave, the next one goes on.
- **The keys work only at a piece** and can be changed in the game's controls. They send a turn to the server, which asks for the same reach and the same right as a click: a hand at the table, and a place where the player may change things.

## What the Table Keeps

Its one slot is called `workpiece`, as the [station contract](../../../knowledge/gameplay/suite-roadmap/station-contract.md) asks. No hopper and no pipe reaches it. A broken table drops the piece with its half-traced lines. What a side's stint pays for goes onto the piece where it lies. A machine that moves the whole table takes the piece along, but not what was traced since the last turn. Anything more than the one piece goes to the player.

## A Piece File

`data/<namespace>/stint/piece/<path>.json` says which items can be set on, and what they look like there. An item without one is refused with words. Schema: `suite/stint/schemas/piece.schema.json`.

<!-- schema: stint_piece -->
```json
{ "format": 1, "items": "mypack:staff", "pattern": "mypack:stave",
  "around": { "width": 0.125, "height": 1, "up": 0.25 } }
```

| Key | Meaning |
|---|---|
| `items` | An item, a `#tag`, or a list of up to 64. Required |
| `pattern` or `box` | One of them: the cells of a [pattern](carving-and-tracing.md#patterns--the-pattern-editor-0100--0120), or a plain box `[x, y, z]` of at most `[16, 32, 16]` cells, 16 to a block. Empty cells round a pattern are cut off |
| `look` | The sprites it is drawn with, `side` and `end`. Default: stripped oak |
| `around` | The part of sides 1 to 4 that is traced on: `width` across and `height` along the piece, in blocks (0.1 to 2), and `up`, how far its middle lies from the piece's own toward the head. Required |
| `ends` | The same for the head and the foot. Without it nothing is traced there. Only for a piece at most 8 cells long: a longer one, tipped up, is too tall for anyone to see its end |

The shape is written as the piece stands upright, `y` along its length. A file that is wrong is left out, and the log says why. After a `/reload` a piece that lies on a table already is drawn by the old file until it is next turned or traced.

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

- **`stint:side`** is the path source. Each point of `lines` is `[right, up]` in blocks from the middle of the side's part, seen from in front with the piece held upright: `up` goes toward its head. At most 16 lines, 64 points in a line and 256 in all. A line that leaves the part can't be traced, and the log says so.
- **The number `side`** of the target is the side in work: 1 to 6.
- **The item `workpiece`** is the piece on the table, for conditions and for outcomes. An outcome that changes it changes the piece that stays there.
- **Give the first step a `needs`** that refuses a side which can't be worked. Its `reason` is what the player reads.
- **Several steps** are traced one after the other on the same side. Each keeps its own half-traced line.
- `tolerance` of a slender piece is small: a fortieth of a block for a staff. A surface less than half a block wide is picked in finer cells for it, up to 256 to a block (`SurfaceGrid.fineness`).

## The Client's Side

The piece is a body of cells drawn by Heddle, as a carving is. A turn takes a third of a second. The arrows are drawn strokes, so they need no texture: half see-through glass that grows and turns green when it is looked at, and comes and goes softly, as [the arrows of the castle's wheel](../../wicket/docs/doorway.md) do.

What is clicked of an arrow is a small bent sheet over it, not a box: Heddle draws a yellow box round a box that is aimed at. A finished line is left out while its side is seen from its edge, since it lies a hair over the wood and would stick out past it.

**The view from above moves only the camera** (`Above`): it swings about the point the player looks at, so the crosshair stays on it, and aiming, strokes and the server's checks go on from the player's own eye. The hand is not drawn meanwhile.

Three classes hold what somebody may want otherwise: how a piece lies and rolls (`Resting`), which key goes which way (`Way`), and the view (`Above`).

[The words beside the piece](words-beside-the-work.md) say what to do next, to the player who has just clicked it or looks closer: trace this side, look closer (until the player has done so once), this side is done, every side is done and how to take it off. `/stint client` tells what lies on each table.

## Art to Draw

The model uses the game's own textures. A finished table needs these, in `suite/stint/src/main/resources/assets/stint/textures/block/`: `tracing_table_top.png`, `tracing_table_side.png`, `tracing_table_bottom.png`.

## Tests

Three server rows: `table-sides` (five sides traced, the sixth refused), `table-kept` (half-traced lines through a turn, a lift, a save and a broken table) and `table-shared` (two players, and one who claims to click from far away). They hand the server finished strokes. The keys, the arrows, a held button and the view from above are played in a small client by [`prototypes/table-look`](../../../prototypes/table-look/README.md). How a stroke feels shows only in a game.
