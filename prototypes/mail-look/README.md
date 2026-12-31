# A Look at a Sheet of Mail

A small hidden, muted client links sheets of mail with the game's own mouse handlers and a look that moves every frame, keeps pictures, and times what the sheets take of a frame. It covers what no server row can: whether a drag takes its row at any speed, what the rings and the lit path look like, and the cost. What the board does is written in [Stint's page on linking](../../suite/stint/docs/linking.md), how the sheet is drawn in [Heddle's on weaves](../../suite/heddle/docs/scenes-weaves.md).

| File | What it is |
|---|---|
| `run.js` | Compiles the test mod, prepares a game folder of its own, plays, says what held. Its head says how to call it |
| `mod/` | The scene and its driver |

**What it plays,** with Heddle, Stint, KubeJS, Sodium, and Iris with the pack's shader, and of the pack's own files only those of armour making:

- The kit from its loot table, and the board put down flat on a block, upright on a wall, and on the floor.
- A slow drag, a flick of a twentieth of a second, a drag back along the same line, one far from the path, a look with no button held, a drag that leaves the path half way.
- The half-done sheet lifted, laid on the upright board, the world left and opened again, the sheet finished.
- A whole sheet on the floor, linked by turning the head alone.
- Pictures of all of it, one with shaders.
- Frame times with 0, 1, 10 and 30 half-done sheets in sight, in turns there and back, without shaders and with them; and of one sheet being linked among thirty, against the same look with no button held.

Where a link lies is worked out in the scene, not asked of Stint, so that a mistake there can't hide.

**Needs:** `node tools/suite.js gradle :heddle:jar :stint:jar` first. It takes a turn of the whole computer and stops when the author opens a game. The pictures land in `local/temp/mail-look/runs/<time>/shots/`, never in git. A check that fails is named in the last lines; what a picture shows is for eyes.
