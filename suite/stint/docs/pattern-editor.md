---
title: "Stint In-Game Pattern Editor"
summary: "Controls and /stint pattern commands for sculpting, selecting, transforming, and saving 16x32x16 stave patterns in stint:pattern_editor."
kind: guide
status: active
updated: 2026-12-30
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/pattern/**
depends_on:
  - suite/stint/docs/carving-and-tracing.md
---
# The pattern editor (0.12.0)

A block that holds a stave's pattern while it is shaped, for the author of a pack: placed by command, never made or found. The file it writes is documented in [data-formats-carving-and-patterns.md](data-formats-carving-and-patterns.md).

## Commands

All need permission level 4 (the owner's: a save writes a file). `save`, `load` and `remove` work on the editor nearest you, within 16 blocks.

| Command | What it does |
|---|---|
| `/stint pattern place` | An editor two blocks ahead, empty; `place log` begins with a whole log |
| `/stint pattern save <id>` | Saves it, and it is known at once. With no ID, under the name it has. Another pattern is replaced only with `overwrite` after the ID |
| `/stint pattern load <id>` | Opens a saved pattern in it; undo brings back what it held |
| `/stint pattern list` | The patterns there are |
| `/stint pattern remove` | Takes it away; with unsaved changes, only with `discard` after it |
| `/stint test pattern <id>` | With the test switch on: a whole log two blocks ahead, to carve the pattern out of. In survival only: in creative it says so and places nothing |

`config/stint-server.toml` names the folder saves go to (`kubejs/data`) and the namespace a bare name gets.

## Keys

They work while a pattern is edited (begun by placing the editor or right-clicking it) and can be changed under Controls.

| Key | What it does |
|---|---|
| Left, right | Take cells, add cells. Hold and sweep to go on |
| Sneak and scroll | The shape: cell, 2x2x2, 3x3x3, line, plane, box, push/pull |
| Middle click | The tools: select, copy, paste, move, turn, mirror, layer |
| `;` | Edit or Select. Selecting, right adds to the selection and left takes out of it |
| `,` and `.` | Undo and redo. Not Ctrl+Z: NeoForge gives a key to every mapping on it, so a building mod's undo there would take back blocks in the world too |
| Arrows | Turn the log |
| M, then scroll | Zoom, and its strength |

**Lines and planes** take two presses of the same button; the other button drops the first point. **In empty air** cells go on the inside of the far wall, or with **Layer** on at a layer inside the log, which Ctrl and scroll moves.

**A box** (0.12.0) begins as a plane: two presses set its base. Then look along its side to make it deeper, and press again to finish. Right adds it, growing toward you; left takes it, going into the wood.

**Push/pull** (0.12.0) lights the whole face under the crosshair: every open cell level with it and joined to it edge to edge. Right pulls the face out a layer, left pushes it in a layer. For more, hold the button and look along the way it goes; it is set when the button comes up, and one undo takes it all back. A pulled face stops at the log's edge and where it meets wood, a pushed one where it breaks through into a gap, each part of it by itself.

**For both:** looked at straight on, look up for more layers and down for fewer. The wheel sets the layers exactly, and looking then leaves them alone. The other button drops it. Selecting, they select or unselect the wood they cover.

**A piece being moved or pasted** is blue. The arrows move it, sneak and scroll moves it toward or away from you, Ctrl and the arrows still turn the log, right places it and left drops it. It merges with the cells it lands on, and one undo takes it back.
