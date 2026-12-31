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

**What it said** on 2026-12-31 (all 24 checks held). Milliseconds a frame, the mean of 5 to 6 turns of about 5,500 frames each without shaders (the first turn with no sheet left out: the game was still warming up) and of 4 turns of about 1,250 with the pack's shader. The slowest single frame of a turn, after the first round: 1.4 to 1.6 without a sheet, 1.5 to 2.1 with any number of them. In the first round single frames took 8 to 13; an earlier run had such a one (14) with no sheet as well. With shaders: at most 3.1 without a sheet, 3.9 with thirty.

| Half-linked sheets in sight | No shaders | Shaders |
|---|---|---|
| 0 | 0.54 | 2.40 |
| 1 | 0.55 | not timed |
| 10 | 0.58 | not timed |
| 30 | 0.59 | 2.57 |

One sheet being linked among thirty: 0.54 both times, against 0.45 and 0.55 for the same look with no button held. So linking costs less than the turns differ among themselves.

Its pictures found what no check did: rings that leaned or were drawn with shrunken textures were gone from the side and from three blocks away, and a pale lit path was lost under shaders. So look at `7-half-with-shaders` and `8-thirty` first.

**Needs:** `node tools/suite.js gradle :heddle:jar :stint:jar` first. It takes a turn of the whole computer and stops when the author opens a game. The pictures land in `local/temp/mail-look/runs/<time>/shots/`, never in git. A check that fails is named in the last lines; what a picture shows is for eyes.
