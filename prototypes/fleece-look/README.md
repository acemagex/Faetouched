# A Look at Sheep's Fleeces

A small hidden, muted client puts sheep of each grade side by side and keeps pictures of them. It covers what no server row can: whether poor, plain and fine wool can be told apart by eye, on light and on dark sheep. How a look file changes the wool is written in [Qualia's page on looks](../../suite/qualia/docs/look-overlays-and-items.md#fleece).

| File | What it is |
|---|---|
| `run.js` | Compiles the test mod, prepares a game folder of its own, plays, says what held. Its head says how to call it |
| `paint.js` | Draws the two test fleeces from sums alone. They are placeholders for this look, not the pack's |
| `mod/` | The scene, a test quale `fleecelook:grade`, its look file, and a mixin that draws one sheep's wool thicker |

**What it shows,** with Heddle, Qualia, Sodium, ImmediatelyFast, and Iris with the pack's shader. From the left: poor, plain, fine, and fine again with the wool a little thicker. The thicker wool is only a proposal to look at: Qualia can't do it.

- White, grey, brown and black sheep, from 5 and from 10 blocks, without shaders and with them.
- A grade that changes while the sheep is in view, and the change back.
- Lambs, a shorn sheep, and two invisible ones that glow.
- Fifty sheep: the frame time with no grades, with a third of each, and with all looks off.

**Last run of the pictures: 2027-01-01,** with Heddle 0.36.1 and Qualia 0.13.0: all 17 checks held in 1.6 minutes, and the pictures were looked at one by one. A new grade shows at once, and plain again is the game's own wool to the last pixel.

| How much one sheep changes (mean change of brightness, of 255) | White | Grey | Brown | Black |
|---|---|---|---|---|
| Plain wool becomes poor | 40 | 21 | 22 | 19 |
| Plain wool becomes fine | 25 | 7 | 8 | 3 |

| Seen | What it is |
|---|---|
| On white, grey and brown sheep the three grades can be told apart from 10 blocks | Poor by its holes and flecks, fine by its curls |
| On black sheep fine can hardly be told from plain: faint curls from 5 blocks, next to nothing from 10, and less with shaders | The dye multiplies the texture, and little is left of its greys. Poor still shows by its holes |
| Fine wool drawn 12% thicker stands out on black too | By its outline. Scaled as one piece it also hides the face: each part would have to grow about its own middle |
| From 10 blocks the numbers are the same as from 5 | Only the sheep gets smaller |

**Last run of the fifty: 2027-01-01,** same versions, in a turn of the whole computer, on empty flat land without shaders. Each figure is the mean of four windows of 80 ticks; equal windows lay at most 0.004 ms apart.

| Fifty sheep in view | One frame |
|---|---|
| Qualia's looks all off (tints, glow, overlays and fleece) | 0.333 ms |
| Looks on, no sheep has a grade | 0.354 ms |
| Looks on, a third of each grade | 0.370 ms |
| The fleece's own lookup, for one sheep | 62 ns without a grade, 85 ns with a third of each |

**To try other textures:** `--textures <folder>` takes your own `fleece_poor.png` and `fleece_fine.png`.

**Needs:** `node tools/suite.js gradle :heddle:jar :qualia:jar` first. It takes a turn of the whole computer and stops when the author opens a game. The pictures land in `local/temp/fleece-look/runs/<time>/shots/`, never in git. A check that fails is named in the last lines; what a picture shows is for eyes.
