# Stint: the third drawing trial, tracing a staff at a station (B-177)

> **Retired (B-201, 2026-12-16).** `/spiketrial3` no longer exists (B-197 stopped reading it); its code (`suite/spike/src/main/java/net/faetouched/spike/client/Trial3.java` and the cell classes) is in git at commit `6c179f93`.

A short, throwaway test of one question, before tracing is built: **can a zoomed crosshair follow a staff-sized pattern well enough when the staff is turned in the world?** It follows your answers of 2026-12-13 after the [second trial](trial-2.md): "97. A" (the staff turns in the world and the view zooms, tried first in a third short trial) and "98. A" (quarter turns that bring each of six sides to face you). If the answer is no, the way out is a screen with the staff drawn in it (way (c) in [Stint's contract](../../knowledge/archive/apis/suite-stint-legacy.md), "After the second trial"). Nothing here stays: the code sits in the spike's test mod (`suite/spike/`, the jar still `faetouched_spike-0.1.0.jar`) beside the first two trials, which work as before.

## What it draws

- **A freed staff:** the second trial's staff with all the wood gone: a shaft two cells (an eighth of a block) square, a ring a third of the way up, a knob at the top, in stripped oak, about two blocks tall. It stands in the space in front of the block face you look at, as a station would hold it, with face 1 toward you.
- **Six sides:** four long faces, numbered 1 to 4 (1 is the one toward you when placed), each a strip an eighth of a block wide and a block long between the ring and the knob; and two ends, the knob's top (a quarter of a block across) and the shaft's foot (an eighth).
- **Turning:** the arrow keys turn the staff a quarter turn at a time, eased rather than snapped. Left and right spin it about the up-and-down line, so the next long face comes round to you. Up tips its top end toward you, down its bottom end; from an end, left and right bring a long face back. The action bar says which side now faces you.
- **The zoom:** narrows your view, like a spyglass, at a strength you set (2x, 4x and 8x on the mouse wheel, or any strength by command). While zoomed the mouse turns slower by the same amount, so the crosshair moves the same distance on screen for the same hand movement; that can be switched off to compare.
- **Patterns:** every long face carries the same blue path, and each end a small circle. The blue band is exactly as wide as the tolerance: inside it counts as on the path. Three patterns, coarse to finest: `coarse` (a zigzag of 4 legs up the face), `fine` (12 legs) and `finest` (a square meander of 16 runs across the face, the runs about a cell apart).
- **The stroke:** hold use (right click) on a face and follow its path. The stroke is drawn as you go, green where you are inside the band and red where you are out of it; the action bar says "On the path" with how much is covered, or how far off you are. When you let go, chat gives the stroke's score: how much of the path you covered, how much of your stroke was on it, how far off you were on average and at worst (in blocks), how long it took and the zoom you used.

## Commands

All are typed in chat and change only what your own game draws.

| Command | What it does |
|---|---|
| `/spiketrial3 here` | The staff in the space in front of the block face you look at (needs two blocks of air), face 1 toward you |
| `/spiketrial3 clear` | Removes it (and the zoom) |
| `/spiketrial3` or `status` | What is placed, the side facing you, every setting and the last stroke's score |
| `/spiketrial3 turn left` / `right` / `up` / `down` | A quarter turn, as the arrow keys do |
| `/spiketrial3 face 1` / `2` / `3` / `4` / `top` / `bottom` | Turns straight to that side |
| `/spiketrial3 ease <seconds>` | How long a quarter turn takes (default 0.3; `0` snaps, to compare) |
| `/spiketrial3 zoom <strength>` | The zoom's strength, from 1 to 16 (default 4) |
| `/spiketrial3 zoom on` / `off` | The zoom without the key (in `hold` mode only the key zooms) |
| `/spiketrial3 zoom mode toggle` / `hold` | The zoom key turns the zoom on and off (default), or zooms only while held |
| `/spiketrial3 zoom slow on` / `off` | Whether the mouse slows while zoomed (default on) |
| `/spiketrial3 pattern coarse` / `fine` / `finest` | Which path the long faces carry (default `coarse`) |
| `/spiketrial3 tolerance <blocks>` | How far off the path still counts as on it, from 0.002 to 0.1 (default 0.01, about a sixth of a cell; a long face is 0.125 wide) |
| `/spiketrial3 trace clear` | Wipes the strokes |
| `/spiketrial3 path shared` / `own`, `stage <stage>` | The second trial's fallbacks for shaders, the same here: how the pieces are handed to the game, and when in the frame they are drawn |

**Keys** (while a staff is placed; changeable under Controls, "Faetouched spike: trial 3"): the arrow keys turn the staff; **M** zooms; the mouse wheel steps the strength through 2x, 4x and 8x while zoomed (a strength set by command above 8 or below 2 stays until you scroll back toward the steps; sneak and scroll still moves the hotbar). The arrow keys and M do nothing in the world while no staff is placed. M was chosen because Z is already Twilight Forest's zoom and Effortless Building's undo here.

## Before you start

The plan's session installs the spike's test jar with the game closed (`node tools/spike.js install`) and removes it afterwards. A creative test world is enough. `/spiketrial` and `/spiketrial2` are still there and unchanged. Stand two or three blocks back from the staff: tipped end-on, it reaches about a block toward you.

## The order

1. **Shaders off, daylight.** Look at the top of a block (a floor, or a block standing in the open) and `/spiketrial3 here`. Without zoom, try to trace face 1's coarse zigzag. Then press M (4x) and trace it again; scroll to 2x and 8x and trace at each. Note which strength feels right.
2. **The turns.** Arrow left and right through faces 1 to 4, then up and down to each end; use `face top` and `face 2` to jump. Trace on a face you turned to, and the circle on each end.
3. **Finer.** `/spiketrial3 pattern fine`, then `pattern finest`, at the zoom you liked. Try `tolerance 0.005` and `tolerance 0.02` on the finest. Try `zoom slow off` once, to feel the difference.
4. **A dark room.** The same at a station in a dark room (a torch or two): is the staff and the blue path still readable?
5. **Shaders on** (your Complementary pack): daylight, then the dark room. If the path, the stroke or the staff look wrong, try `/spiketrial3 stage after_translucent_blocks` and `/spiketrial3 path own`, and note which fixed it.

## What to report

Write "yes", "no", or what was wrong and which setting (if any) fixed it. The chat lines after each stroke say the numbers; a screenshot of a few is enough.

- **The finest pattern:** can you keep the stroke on it (mostly green), and at which tolerance?
- **The zoom:** which strength (2x, 4x, 8x, or another); is the slowed mouse better or worse?
- **The turns:** does each arrow bring the side you expected? Is the easing too slow, too quick, or right?
- **Under shaders:** is anything unreadable (the staff, the blue band, the stroke, the cursor's dot), in daylight or the dark room?
- **Overall:** is tracing at a station like this good enough, or should it be a screen with the staff drawn in it?

## How it is built, for the record

- **The staff** is the second trial's cell grid (16 cells a block) with every wood cell removed, meshed and drawn as the second trial draws its body, all lit by the light of the block the staff's middle stands in. Its faces are found from the cells: the long faces are the shaft's four sides along the longest run of rows that are only the shaft (between the ring and the knob), 0.125 by 1 block.
- **The turn** is a rotation eased from one quarter turn to the next (smoothstep over `ease` seconds); the pick and the drawing both use the eased turn, so you can trace on a face that has just come round. A stroke starts only with a fresh press while the staff is at rest.
- **The zoom,** as read from NeoForge 21.1.265's jars: the game asks for the field of view every frame (`GameRenderer.getFov`), and NeoForge's `ViewportEvent.ComputeFov` lets a mod change the final value. The trial sets it so the strength is a true magnification (`2 atan(tan(fov / 2) / strength)`: at the usual 70 degrees, 4x is about 20 degrees and 8x about 10), only for the world's view, not the hand's, eased in and out over a fraction of a second. The other event, `ComputeFovModifierEvent`, is the spyglass's way (a multiplier the game eases each tick, kept between 0.1 and 1.5); it was not used, since the zoom wanted is up to 16x and set every frame. The mouse is slowed through `CalculatePlayerTurnEvent`, which hands a mod the mouse sensitivity before the game turns the player by its cube.
- **The judge** is the second trial's, fed in units eight to a block, so its steps (samples 1/800 of a block apart, coverage checked every 1/400) fit a face an eighth of a block wide.
- **A bug found in the game's maths library:** in JOML 1.10.5, which Minecraft 1.21.1 ships, `Quaterniond.rotationX` builds a wrong rotation (asked for a quarter turn about x, it gives a half turn about another axis). The trial turns about x another way; the float version, `Quaternionf.rotationX`, is right.

## What nobody has checked before you look

Everything drawn and felt: the trial was built and its pure parts checked with a plain Java (the staff's six faces lie exactly on its open cell faces, a ray at a face meets the cells where it meets the face, every sequence of quarter turns lands on a clean side, the zoom and mouse sums); no one has seen it in a game. In particular: that the staff faces the right way when placed, that each arrow turns it the way this page says, that the zoom takes and eases, that the mouse slows, that the blue band and the stroke show on so thin a face, and how it all looks under shaders. A drawing error stops the trial (and drops the zoom) instead of breaking the game, says so in chat, and `/spiketrial3 status` says so too; tell the plan's session.
