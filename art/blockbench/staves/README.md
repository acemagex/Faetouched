# Stave patterns

Staves are shaped in the game with Stint's [pattern editor](../../../suite/stint/docs/pattern-editor.md). A pattern reaches the game as a Stint pattern file, which a carving step or a Cantrip frame names. This page is the earlier way, in Blockbench, kept for its template.

A stave pattern is the staff hidden inside the wood: the cells a carver must leave standing. Each pattern is one Blockbench project here, started from `stave-template.bbmodel`.

## Starting one

1. Open `stave-template.bbmodel` in Blockbench and save it under a new name in this folder (File, Save Model As). Leave the template as it is.
2. Model inside the grey frame. Replace the example shaft.
3. Check it: `node tools/stave-boxes.js art/blockbench/staves/<name>.bbmodel`. It says what breaks a rule, or prints the pattern as the game's data takes it.

## Adding and removing single cells

Blockbench works in boxes, so it has no tool of its own for one cell. The plugin `tools/blockbench/stave_cells.js` adds two, in Edit mode:

- **Add Cell:** click a face, and one cell is added outward from the cell under the cursor.
- **Remove Cell:** click a face, and the cell under the cursor is taken away. The cube is cut into smaller boxes round the hole.

A white box shows the cell a click would add or take, and each click is one undo step. It is loaded in the author's Blockbench from this file (2026-12-14), and both tools sit on the toolbar; on another computer, load it once with File, Plugins, Load Plugin from File. They refuse a cube that is rotated, inflated or off the whole numbers.

## What the template sets

- **Format:** Java Block/Item, per-face UV, a 16 by 16 texture size. One Blockbench unit is one cell, a sixteenth of a block, so the grid's whole-number snapping is the cell grid.
- **The log:** the grey frame is the wood the staff is carved from, 16 cells wide and deep and 32 tall (a log two blocks high), standing as a log stands. The ring halfway up marks one block. The frame is locked and not exported, and the checker leaves it out. Hide it with its eye in the outliner.
- **No texture.** In the game the carved staff is drawn from the wood's own textures, so a pattern needs none. Cubes show in Blockbench's marker colours.

## The rules a pattern keeps

The game reads a pattern as whole cells, so:

- **Cubes only, on whole numbers.** No half cells: dragging with Shift or Ctrl held moves in fractions.
- **No rotation and no inflate.** Cells cannot turn. A slanted or curved part is built as steps.
- **Inside the frame:** 0 to 16 across and deep, 0 to 32 up.
- **One piece.** Every part touches the rest by a face, not only by an edge or corner: a part that hangs loose would fall away as it is carved.

Cubes may overlap; the pattern is everything they cover together.

## Not settled yet

- **The log's height.** The carving test in the game today uses a one-block workpiece (16 tall); the contract plans a two-block log (32 tall), which is what the frame shows. For a one-block pattern, stay under the ring and check with `--size 16,16,16`.
- **The staff as an item.** Whether the staff in the hand is drawn from this same model is not decided, so the display settings (the Display tab) are left at Blockbench's defaults.
