# Stint's segment 0: the drawing-and-picking trial (B-135)

> **Retired (B-201, 2026-12-16).** `/spiketrial` and `/spiketrial2` no longer exist; their code (`suite/spike/src/main/java/net/faetouched/spike/client/Trial.java`, `Trial2.java` and their helpers) is in git at commit `562fbe84`.

A short, throwaway test of how the things Stint will draw in the world look in this pack, with and without your shader pack, before Heddle's drawing api is written (segment 2, Heddle 0.10.0). Nothing here stays: the code is in the spike's test mod (`suite/spike/`, `faetouched_spike`, its jar still `faetouched_spike-0.1.0.jar`), which is removed when the spike ends. The plan is [Stint's contract](../../knowledge/archive/apis/suite-stint-legacy.md), section "0. The drawing-and-picking trial".

What you are judging: does each piece sit where it should, lit like the blocks around it, with nothing flickering, in every light and with shaders on? Each row of the checklist at the end gets a pass, or the change it asks of segment 2.

## What it draws

Look at a block face and type `/spiketrial here`. At the point you looked at:

- **A prop:** a small spike (a pointed dripstone tip stands in for the real model) that slides into the face over a few ticks when it appears, then sits with its tip on the face. It is lit by the light in front of the face, so it should be dark in a cave and bright in daylight. Each strike drives it a little deeper, with the same short animation.
- **A pick:** aim at the spike and a yellow box outlines it; the block behind it loses its usual black outline. A left-click on the spike drives it in instead of mining the block; a right-click pulls it back out and replays the entry. The box is bigger than the spike on purpose, so it is easy to aim at: a little longer than the spike at both ends, and 0.3 of a block wide across the face, where the spike itself is thin.
- **A decal:** a crack (Minecraft's own block-breaking texture as the placeholder) on the face, around the point.
- **A ribbon:** a thin pink band that runs from the point across the surface for 5 blocks, turning over edges. It heads the way you were looking along the face (straight at a wall: up).
- **A meter:** a small bar near the bottom of the face that fills every 3 seconds.
- **Heddle's beat cue:** the same blue-to-gold pulsing face as `/heddlecue test`, on that face.
- **A Photon effect** on the same point. No effect of the pack's own exists yet: the trial plays the one effect file the installed mods ship (Multiblocked2's `mbd2:test_machine_fx`). If you make a placeholder in Photon's editor (`/photon_editor`, single player), it goes at `suite/spike/src/main/resources/assets/faetouched_spike/fx/trial.fx` and the trial plays it instead after a rebuild; or play any effect you have with `/spiketrial fx <id>`.

Not in this trial: a GeckoLib model drawn with no entity (optional in the plan). It needs a GeckoLib model and texture file to draw, and none fit for a placeholder ships in the pack, so it waits for segment 2, where a prop that needs bones first appears.

To see the ribbon turn both kinds of corner, build a small step first: stand on flat ground facing a wall one block high, look at the ground just in front of the wall, and type `/spiketrial here`. The ribbon runs to the wall, climbs it (an inside corner), and folds over its top (an outside corner). The chat line says how many corners it found.

## Commands

All are typed in chat. They only change what your own game draws.

| Command | What it does |
|---|---|
| `/spiketrial here` | Puts everything at the face you look at (clears the last one) |
| `/spiketrial clear` | Removes everything |
| `/spiketrial` or `/spiketrial status` | Says what is placed and how each switch is set |
| `/spiketrial enter` | Replays the spike's entry animation |
| `/spiketrial drive` | Drives the spike one step (the same as left-clicking it) |
| `/spiketrial pick on` / `off` | Turns picking on or off. Off: no box, and your clicks reach the block again |
| `/spiketrial pick size <blocks>` | The hit box's width across the face (default 0.3); its length always follows the spike |
| `/spiketrial path shared` / `own` | How the trial's own pieces (spike, decal, ribbon, meter) are handed to the game: along with the game's entities (shared, the default) or drawn at once on their own (own). The same two ways Heddle's cue can draw |
| `/spiketrial stage <stage>` | When in the frame the trial's own pieces are drawn: `after_block_entities` (the default, where Heddle's cue draws), `after_entities`, `after_translucent_blocks` (after water and glass), `after_particles`, `after_weather` |
| `/spiketrial cue shared` / `own` | The same switch for Heddle's real cue: writes `cue_draw` in `config/heddle-client.toml`. If the cue doesn't change within a few seconds, change that line in the file by hand |
| `/spiketrial show <piece> on` / `off` | Hides or shows one piece: `prop`, `decal`, `ribbon`, `meter`, `cue`, `effect` |
| `/spiketrial lift <blocks>` | How far apart the layers float off the face (default 0.002 between each: cue, decal, ribbon, meter). Raise it if layers flicker where they overlap |
| `/spiketrial timing <entry ticks> <drive ticks>` | How long the entry and each drive take (default 8 and 4; 20 ticks is a second) |
| `/spiketrial ribbon <length>` | The ribbon's length in blocks, from the next `here` |
| `/spiketrial fx <id>` | Plays another Photon effect; `/spiketrial fx` replays it; `/spiketrial fx list` lists every effect Photon can find |

Photon has its own switch for how its effects are blended with a shader pack: `/photon_iris mode auto|primary|after|scene|off` and `/photon_iris status` (the pack's setting is `auto`). Worth one try each if the effect looks wrong with shaders on.

## Before you start

The plan's session installs the spike's test jar into the pack with the game closed (`node tools/spike.js install`) and removes it afterwards (`node tools/spike.js remove`). Nothing else changes in the pack. The trial needs no test switch: it exists only while that jar is in the mods folder.

## The order

1. **Single player, shaders off:** a creative flat or test world is fine. Daylight on open ground (build the one-block step), then a dark cave (a hole roofed over is enough), then under water (the face of a block at the bottom of a pool, looked at from above the water and from inside it).
2. **Single player, shaders on:** your own shader pack, the same three places.
3. **On the joinable server, once:** the plan's session starts it (`node tools/headless-test.js hold`); join `127.0.0.1:25565`, and repeat daylight with shaders on. The trial is all on your side, so this only shows it behaves the same when the world comes from a server.

In each place, try `/spiketrial path own` and back to `shared` once, and if anything looks wrong, `/spiketrial stage after_translucent_blocks`. Note which setting fixed it. Watch the frame counter (F3) before and after `/spiketrial here`.

## The checklist

Write "pass", or what was wrong and which setting (if any) fixed it. Segment 2 is built from these answers.

| Row | Shaders off: day | Cave | Under water | Shaders on: day | Cave | Under water | Server |
|---|---|---|---|---|---|---|---|
| The spike sits on the face and is lit like the blocks beside it | | | | | | | |
| Its entry animation (and each drive) is smooth, not jumpy | | | | | | | |
| Nothing flickers or shimmers where layers meet (cue, crack, ribbon, meter) | | | | | | | |
| The ribbon's corners are clean: no gap, no overlap, no flicker at the step | | | | | | | |
| The spike is easy to aim at, the yellow box is clear, a click drives it rather than mining the block, and `pick off` gives the block back | | | | | | | |
| The Photon effect sits where the cue is | | | | | | | |
| The frame rate is unharmed | | | | | | | |

Anything else you notice (the crack too faint, the spike too small, the ribbon too bright) goes here too:

-

## The author's look (2026-12-11)

The author looked the same day the trial was installed, and wrote:

> Everything seems to work well regarding the spike trial! The spike slides in, a crack renders, a pink ribbon wraps 5 blocks, the meter renders and continuously restarts, the pulsing cue renders, and the photon particles show. The yellow box outlines it on hover, left click drives it in up to three states, and right click "pulls it out" which I believe for right now just plays the pull out animation and resets it to un-driven stage. If that's not the expected behavior (is it supposed to actually come out?) let me know. I tested it with water, night, shaders, and none. All the conditions work as expected. It wraps corners well.

**Verdict for segment 2:** every piece drew and behaved as meant on the defaults (the `shared` path, the `after_block_entities` stage), with shaders off and on, at night and under water; the ribbon turned its corners; the pick, the drive and the pull-out worked. The right-click the author asks about is the trial's intended behaviour: it replays the spike coming out and resets it to the un-driven state. **Not reported, so still unknown:** the joinable server round, the frame rate before and after, the `own` path and the other stages, and whether `/spiketrial cue shared|own` takes without editing the file. No change is asked of segment 2.

## What could not be checked before you look

Everything on this page needs a real game: the trial was built and loaded on a bare server (where none of its drawing exists), and no one has seen it drawn. In particular nobody has checked that the spike's model faces the right way, that the yellow box lines up with it, or how Photon's effect looks beside the cue. If something is plainly broken (nothing appears, the game logs an error), tell the plan's session; a drawing error stops the trial's drawing for that session instead of breaking the game, the spike then stops taking clicks (they go to the blocks again), and `/spiketrial status` says so.
