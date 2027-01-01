# A Look at Sheep's Fleeces

A small hidden, muted client puts sheep of each grade side by side and keeps pictures of them. It covers what no server row can: whether poor, plain and fine wool can be told apart by eye, on light and on dark sheep. How a look file changes the wool is written in [Qualia's page on looks](../../suite/qualia/docs/look-overlays-and-items.md#fleece).

| File | What it is |
|---|---|
| `run.js` | Compiles the test mod, prepares a game folder of its own, plays, says what held. Its head says how to call it |
| `paint.js` | Draws the two test fleeces from sums alone. They are placeholders for this look, not the pack's |
| `mod/` | The scene and two test qualia with their look files: `fleecelook:grade` (poor, plain, fine) and `fleecelook:thickness` (the fine texture at four thicknesses) |

**What it shows,** with Heddle, Qualia, Sodium, ImmediatelyFast, and Iris with the pack's shader. From the left: poor, plain and fine. The fine wool is one pixel thicker (`"thicker": 1`).

- White, grey, brown and black sheep, from 5 and from 10 blocks, without shaders and with them.
- A grade that changes while the sheep is in view, and the change back.
- The fine texture at four thicknesses, on white and on black: as the game's, then 0.5, 1 and 2 pixels more.
- One and the same sheep against the empty place: how much of the picture it covers with each wool.
- Lambs, a shorn sheep, and three invisible ones that glow.
- Fifty sheep: the frame time with no grades, with a third of each, and with all looks off.

**Last run of the pictures: 2027-01-01,** with Heddle 0.36.1 and Qualia 0.13.1, in 2.2 minutes: 18 of 19 checks held, and the pictures were looked at one by one. The 19th asked that wool thicker by a pixel cover 0.3% more of the picture, which was a guess; it covered 0.24% more, while another texture alone covered exactly what the game's wool does. The bound is 0.1% since, and the run was not repeated for it.

| How much one sheep changes (mean change of brightness, of 255) | White | Grey | Brown | Black |
|---|---|---|---|---|
| Plain wool becomes poor | 40 | 21 | 22 | 19 |
| Plain wool becomes fine, one pixel thicker | 30 | 19 | 19 | 22 |
| The same without the thickness (Qualia 0.13.0) | 25 | 7 | 8 | 3 |

| Seen | What it is |
|---|---|
| The three grades can be told apart from 10 blocks on all four colours, with and without shaders | Poor by its holes and flecks, fine by its curls and its fuller outline |
| On black sheep nearly all of fine wool's difference is the outline | The dye multiplies the texture, and little is left of its greys |
| The face stays free at every thickness | Each part grows about its own middle, and the wool around the head by 0.7 pixels at most. Scaled as one piece, as an earlier try did, it hid the face |
| One pixel shows from 10 blocks, half a pixel hardly does | With two the sheep looks round and its belly hangs low |
| Lambs and the glowing outline follow | The game itself puts the model into its pose |

The sheep stand turned alike, but each is seen from a slightly different side, so part of what tells them apart in a picture is the angle. The figures above are of one and the same sheep.

**Last run of the fifty: 2027-01-01,** with Qualia 0.13.0, which asked once for each sheep (0.13.1 asks twice, for the texture and for the model), in a turn of the whole computer, on empty flat land without shaders. Each figure is the mean of four windows of 80 ticks; equal windows lay at most 0.004 ms apart.

| Fifty sheep in view | One frame |
|---|---|
| Qualia's looks all off (tints, glow, overlays and fleece) | 0.333 ms |
| Looks on, no sheep has a grade | 0.354 ms |
| Looks on, a third of each grade | 0.370 ms |
| The fleece's own lookup, for one sheep | 62 ns without a grade, 85 ns with a third of each |

**To try other textures:** `--textures <folder>` takes your own `fleece_poor.png` and `fleece_fine.png`.

**Needs:** `node tools/suite.js gradle :heddle:jar :qualia:jar` first. It takes a turn of the whole computer and stops when the author opens a game. The pictures land in `local/temp/fleece-look/runs/<time>/shots/`, never in git. A check that fails is named in the last lines; what a picture shows is for eyes.
