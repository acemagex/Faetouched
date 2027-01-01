# A Look at Sheep's Fleeces

A small hidden, muted client puts sheep of each grade side by side and keeps pictures of them. It covers what no server row can: whether poor, plain and fine wool can be told apart by eye, on light and on dark sheep. How a look file changes the wool is written in [Qualia's page on looks](../../suite/qualia/docs/look-overlays-and-items.md#fleece).

| File | What it is |
|---|---|
| `run.js` | Compiles the test mod, prepares a game folder of its own, plays, says what held. Its head says how to call it |
| `Bare.java` | Cuts small bare patches into the game's own wool texture, for the trial of thin wool. What it writes lies in the work folder, never in git |
| `mod/` | The scene and three test qualia with their look files: `fleecelook:grade` (poor, plain, fine), `fleecelook:trial` (the same in two strengths, poor with and without bare patches) and `fleecelook:thickness` |

**What it shows,** with Heddle, Qualia, Sodium, ImmediatelyFast, and Iris with the pack's shader. From the left: poor with bare patches, poor without, plain, and fine. The grade shifts the one colour of the wool (`colourise`); fine wool is one pixel thicker (`"thicker": 1`).

- White, black, brown and blue sheep in two strengths, from 5 and from 10 blocks, without shaders and with them.
- A grade that changes while the sheep is in view, and the change back.
- One and the same sheep: how much of the picture it covers with each wool, and how much light and dark its wool has in it.
- Lambs, a shorn sheep, three invisible ones that glow, and three named `jeb_`.
- Fifty sheep: the frame time with no grades, with a third of each, and with all looks off.

**Last run of the pictures: 2027-01-01,** with Heddle 0.36.1 and Qualia 0.13.1, in 2.6 minutes: all 32 checks held, and the pictures were looked at.

| Strength | Poor | Fine |
|---|---|---|
| Softer | `lighter` -4, `richer` -10, `warmer` 5 | `lighter` 3, `richer` 6, `warmer` -1.5 |
| About twice as strong | `lighter` -8, `richer` -20, `warmer` 10 | `lighter` 6, `richer` 12, `warmer` -3 |

| How much one sheep changes, softer and stronger (mean change of brightness, of 255) | White | Black | Brown | Blue |
|---|---|---|---|---|
| Plain wool becomes poor | 9, 17 | 6, 10 | 7, 14 | 6, 11 |
| The same with bare patches | 11, 18 | 10, 14 | 10, 16 | 9, 14 |
| Plain wool becomes fine, one pixel thicker | 20, 24 | 18, 20 | 13, 16 | 14, 17 |

| Seen | What it is |
|---|---|
| Each sheep has wool of one colour | The spread of light and dark in it is 0.12 of its brightness, as in the game's own wool |
| Poor wool without bare patches, in the softer strength, can hardly be told from plain on black and blue | There is less light to take away |
| A poor white sheep is cream, not grey | `warmer` |
| Poor black wool is a deeper black, fine black wool a lighter one | `lighter` goes the same way on every dye |
| The face stays free, and lambs and the glowing outline follow | The game itself puts the model into its pose |

An earlier trial drew the grades with textures of their own. On white sheep their light and dark pixels looked like patchwork, and on black ones they hardly showed.

The sheep stand turned alike, but each is seen from a slightly different side, so part of what tells them apart in a picture is the angle. The figures above are of one and the same sheep.

**Last run of the fifty: 2027-01-01,** with Qualia 0.13.0, which asked once for each sheep (0.13.1 asks three times, for the colour, the texture and the model), in a turn of the whole computer, on empty flat land without shaders. Each figure is the mean of four windows of 80 ticks; equal windows lay at most 0.004 ms apart.

| Fifty sheep in view | One frame |
|---|---|
| Qualia's looks all off (tints, glow, overlays and fleece) | 0.333 ms |
| Looks on, no sheep has a grade | 0.354 ms |
| Looks on, a third of each grade | 0.370 ms |
| The fleece's own lookup, for one sheep | 62 ns without a grade, 85 ns with a third of each |

In the run of the pictures, whose mod holds four look files for sheep in place of two, the colour of one sheep took 219 ns with a grade and 399 ns without one, its lookup included.

**To try other numbers:** they stand in `mod/res/assets/fleecelook/qualia/look/trial.json`.

**Needs:** `node tools/suite.js gradle :heddle:jar :qualia:jar` first. It takes a turn of the whole computer and stops when the author opens a game. The pictures land in `local/temp/fleece-look/runs/<time>/shots/`, never in git. A check that fails is named in the last lines; what a picture shows is for eyes.
