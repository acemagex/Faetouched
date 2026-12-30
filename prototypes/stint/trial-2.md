# Stint's segment 13: the second drawing trial (B-145)

> **Retired (B-201, 2026-12-16).** `/spiketrial` and `/spiketrial2` no longer exist; their code (`suite/spike/src/main/java/net/faetouched/spike/client/Trial.java`, `Trial2.java` and their helpers) is in git at commit `562fbe84`, and so are the cell classes that `trial-2-bench/run.js` compiles (also at `6c179f93`; the bench stops with a note, since they are gone).

A short, throwaway test of the drawing pieces carving and tracing need that the first trial ([trial 0](trial-0.md)) did not try, with and without your shader pack, before Heddle builds them (segment 14, the carving release, now Heddle 0.13.0: 0.11.0 went to Cantrip's asks, B-152, and 0.12.0 to the vein's see-through outline, B-171). The plan is [Stint's contract](../../knowledge/archive/apis/suite-stint-legacy.md), "Carving and tracing, on paper" and "13 to 16. Carving and tracing". Nothing here stays: the code sits in the spike's test mod (`suite/spike/`, `faetouched_spike`, the jar still `faetouched_spike-0.1.0.jar`) beside the first trial, which still works as before.

What you are judging: does a body made of tiny cubes look and light like wood, chip cleanly where you aim, show the staff inside it in a way you can see with shaders on, and does a traced stroke follow your crosshair; at a block and riding a moving mob? And two Photon questions: does a colour set from code take, and does a beam end where it is aimed? Each row of the checklist at the end gets a pass, or the change it asks of Heddle's carving release.

## What it draws

- **A body of cells:** a block of wood (or a log two blocks tall) made of cells 1/16 of a block on a side, so each cell is one pixel of the wood's texture (stripped oak, end grain on top and bottom). It is lit like the space it stands in: each face by the block in front of it. When cells go, the body is rebuilt at once.
- **Chipping:** look at the body and attack (left click): the cells in the outlined square go. The yellow boxes show what the next chip takes; red boxes are cells of the staff, which refuse the chip ("That is the staff: the guide refuses the chip" when nothing else would go). A chip takes only the layer you hit, and only cells open on that side, so it never digs under an overhang. Sneak and scroll the mouse wheel to change the chip: 1x1, 2x2 or 3x3 (the action bar says which). One chip per click; `repeat` makes holding the button keep chipping.
- **The guide:** a staff (a placeholder: a thin shaft two cells across, a knob near the top, a ring four cells across a third of the way up) inside the wood. Six ways to see it, one at a time, switched by command (below). The status line says how much wood still touches the staff, and "FREE" when none does.
- **A traced stroke:** a blue guide path (a zigzag or a circle) on a block face or on the body's front. Hold use (right click) on the surface and follow the path: the stroke grows under your crosshair, green where you are within the tolerance and red where you stray, with "On the path" or "OFF the path" in the action bar and, when you let go, how much of the path you covered.
- **Riding an entity:** the same body (and its guide, chipping and trace) sits on top of a mob and turns with it. A command walks it round a circle so you can watch it move.
- **Photon:** Multiblocked2's test effect (the only effect file the installed mods ship) tinted from code; and a beam built in code from the body's top to a point you choose, or to you.

## Commands

All are typed in chat and change only what your own game draws, except `mover`, which moves a mob by `/tp` (it needs cheats).

| Command | What it does |
|---|---|
| `/spiketrial2 here` or `here block` | A one-block body in the air space in front of the face you look at, its front toward you |
| `/spiketrial2 here log` | The same, two blocks tall (needs two air blocks) |
| `/spiketrial2 ride` or `ride block` / `ride log` | A body on top of the entity you look at, turning with it |
| `/spiketrial2 mover circle <radius> <seconds>` | Walks the ridden entity round a circle of that radius once every that many seconds, by `/tp` each tick. Run `/gamerule sendCommandFeedback false` first, or chat fills with "Teleported" lines |
| `/spiketrial2 mover stop` | Stops it |
| `/spiketrial2 reset` | Makes the body whole again |
| `/spiketrial2 clear` | Removes everything |
| `/spiketrial2` or `status` | What is placed and every switch, with the cell count, how much wood touches the staff, the mesh's size and the re-mesh times |
| `/spiketrial2 size 1` / `2` / `3` | The chip, as sneak and scroll sets it |
| `/spiketrial2 repeat <ticks>` | Holding attack chips again every that many ticks (20 is a second); `0` (the default) is one chip per click |
| `/spiketrial2 guide <mode>` | How the staff shows (the default is `tint`): `translucent` (the wood see-through, the staff solid gold inside), `xray` (the wood solid, the staff drawn through it in see-through gold), `outline` (the wood solid, the staff's edges drawn through it as gold lines), `tint` (the staff's shape painted on the wood's surface by warming its colour), `overlay` (the same shape as an orange layer floating just off the surface), `off` |
| `/spiketrial2 alpha body <0.05 to 1>` | How see-through the wood is in `translucent` (default 0.55) |
| `/spiketrial2 alpha xray <0.05 to 1>` | How strong the staff is in `xray` (default 0.5) |
| `/spiketrial2 trace here` | A guide path on the block face you look at |
| `/spiketrial2 trace body` | A guide path on the body's front (the side that faced you when placed, or the mob's front) |
| `/spiketrial2 trace shape zigzag` / `circle` | Which path |
| `/spiketrial2 trace tolerance <blocks>` | How far off the path still counts as on it (default 0.06) |
| `/spiketrial2 trace clear` / `off` | Wipes the stroke, or removes the path |
| `/spiketrial2 photon tint start <rgb>` | Plays the effect on the body's top with its particles' start colour set right after it starts, such as `ff4020` |
| `/spiketrial2 photon tint late <rgb>` | Plays it untinted and sets the start colour two seconds later |
| `/spiketrial2 photon tint multiply <rgb>` | Plays it with the emitter's own colour set, which multiplies every particle already alive |
| `/spiketrial2 photon beam to` | A beam from the body's top to the point you look at |
| `/spiketrial2 photon beam player` | A beam from the body's top to you, following you |
| `/spiketrial2 photon beam aim transform` / `end` | How the beam is aimed (from the next frame): by turning and stretching its emitter (the default), or by setting its end point directly |
| `/spiketrial2 photon stop` | Stops the effect and the beam |
| `/spiketrial2 path shared` / `own` | How the trial's pieces are handed to the game, as in the first trial: along with the game's entities (default) or drawn at once on their own |
| `/spiketrial2 stage <stage>` | When in the frame they are drawn: `after_block_entities` (default), `after_entities`, `after_translucent_blocks`, `after_particles`, `after_weather` |
| `/spiketrial2 lift <blocks>` | How far the guide path, the stroke and the overlay float off their surface (default step 0.002) |
| `/spiketrial2 cells 16` / `32` | Cells a block, from the next `here` or `ride` (32 is finer and costs about four times the work) |
| `/spiketrial2 light face` / `whole` | At a block: each face lit by the block in front of it (default), or the whole body by its own block |
| `/spiketrial2 yaw facing` / `body` | On a mob: turn with where it faces (default), or with its drawn body, which lags behind its head |
| `/spiketrial2 pick on` / `off` | Off gives your clicks back to the world |

Photon's own shader switch from the first trial still applies: `/photon_iris mode auto|primary|after|scene|off`.

## Before you start

The plan's session installs the spike's test jar with the game closed (`node tools/spike.js install`) and removes it afterwards. Single player in a creative test world is enough: `mover` needs cheats. The first trial's `/spiketrial` is still there and unchanged.

## The order

1. **Shaders off, daylight, open ground.** `/spiketrial2 here log` against a block. Chip it: one click, then sneak and scroll to 2x2 and 3x3. Dig toward the middle until gold shows (the staff's skin is gold once uncovered), and try to chip it (it refuses). Try each guide mode on the same body. Then `/spiketrial2 trace body` and trace the zigzag; `trace here` on a nearby wall and trace that too.
2. **A mob.** Summon an armor stand (or lead a pig), look at it, `/spiketrial2 ride log`, then `/spiketrial2 mover circle 3 10`. Chip it and trace it while it moves; watch the body as it turns. A cow or pig left to wander is the other kind of mover.
3. **Photon.** On the body at a block and on the moving mob: `photon tint start ff4020`, then `late`, then `multiply`; `photon beam player` and walk around; `photon beam to` at a block, both `aim` ways.
4. **Shaders on** (your pack): the same, at least daylight, a dark cave and under water. For the guide, note which modes still show the staff clearly. If anything looks wrong, try `path own` and `stage after_translucent_blocks`, and note which fixed it.
5. **The frame rate (F3):** before `here`, with a whole log, and with a heavily chipped one (many small holes).

## The checklist

Write "pass", or what was wrong and which setting (if any) fixed it. Heddle's carving release (segment 14) is built from these answers.

**Filled from the author's report of 2026-12-13** (his words are under "The author's look" below; B-175 entered them): he played with shaders off, in daylight, at a block and on a ridden log. "Pass" is what he said works; "not named" is a row his "Carving: works" covers without a word on that point; "changed" is a pass with a change he asked for; an empty cell is still open (he has not run shaders on, a cave, water or the frame rate). The release is now Heddle 0.13.0 (0.11.0 went to Cantrip's asks, B-152, and 0.12.0 to the vein's see-through outline, B-171).

| Row | Shaders off: day | Cave | Under water | Shaders on: day | Cave | Under water | Pass, or the change it asks of the carving release (Heddle 0.13.0) |
|---|---|---|---|---|---|---|---|
| **Body:** looks like wood, with the grain the right way up | not named | | | | | | No remark ("Carving: works") |
| **Body:** lit like the blocks beside it (dark in a cave, bright in day) | not named | | | | | | No remark; the cave rows are the test |
| **Body:** no flicker or seams between cells, or where it touches a block | not named | | | | | | No remark. **Changed:** the body needs collision ("No collision yet, of course, but that will be necessary.") |
| **Chipping:** the boxes show exactly what goes; easy to aim at a single cell | changed | | | | | | The outline shows whole cubes through blocks, in a see-through mode of its own, under the staff ("The chipping guide will need to outline full cubes through blocks, in its own xray mode.") |
| **Chipping:** sneak and scroll goes 1x1, 2x2, 3x3 and back, and the hotbar does not move | changed | | | | | | Sizes become cubes, 2x2x2 and 3x3x3; and a held button drags the chip along the wood, taking the next new face aimed at after the mouse moves, not the face the first click uncovered |
| **Chipping:** the staff refuses, and it is clear why | changed | | | | | | No refusal: the player can ruin the staff, with no warning ("the player should be able to mess up their staff and ruin it without warning"); the gold skin passes ("The gold staff core functions.") |
| **Guide `translucent`:** the staff is clear through the wood | not chosen | | | | | | X-ray chosen instead |
| **Guide `xray`** | pass, changed | | | | | | Chosen as the default ("I like xray mode the most"), at half see-through ("I need half transparency") and drawn over the chip's outline |
| **Guide `outline`** | not chosen | | | | | | |
| **Guide `tint`** | not chosen | | | | | | Kept as a client setting until the shaders-on rows are in (his answer 91, "A", 2026-12-13) |
| **Guide `overlay`** | not chosen | | | | | | |
| **Stroke:** grows right under the crosshair, on a block face and on the body | pass | | | | | | "Tracing works, tested on wall and staff." **Changed:** done at a station of its own, the staff turned in quarter turns and the view zoomed, for small patterns (his answers 97 A, 98 A, 99 B, 2026-12-13; tried first in the third trial, B-177) |
| **Stroke:** on and off the path is clear (colour and action bar), the tolerance feels fair | not named | | | | | | No remark on the tolerance |
| **Entity:** body, boxes, stroke and path stay on the mob as it moves and turns, nothing lags behind or jitters | not named | | | | | | No remark |
| **Entity:** chipping and tracing still work while it moves | pass | | | | | | "Chipping with a riding log works. Tracing also works on the log." |
| **Photon tint:** `start` tints the effect; `late` only new particles; `multiply` all of them | pass | | | | | | "Everything regarding photon seems to work" |
| **Photon beam:** the beam shows, runs from the body's top, and ends where aimed (`transform` and `end`), following you or the mob | pass | | | | | | He asked what `transform` and `end` do: two ways of aiming the same beam (turning and stretching its emitter, or setting its end point); the plan session is telling him |
| **Frame rate:** before / whole log / chipped log | | | | | | | Not reported: open |

Which guide mode should Heddle build? Which chip sizes felt right (choice C21)? Anything else (the gold too strong, the path too thin, the tolerance too tight):

- The guide: `xray`, at half see-through, over the chip's outline. The chips: cubes (1, 2x2x2, 3x3x3), and dragging. See "The author's look".

## The author's look (2026-12-13, shaders off)

His words, whole, as he gave them after `/spiketrial2`:

> "Carving: works. No collision yet, of course, but that will be necessary. When we finalize the feature, the player should be able to mess up their staff and ruin it without warning. The gold staff core functions. I like xray mode the most, that is the default, but I need half transparency. It also should render over the chipping guide. The chipping guide will need to outline full cubes through blocks, in its own xray mode. Really like that mode. I would like the 2x2 and 3x3 modes to be 2x2x2 and 3x3x3, not flat planes. I'd like the player to be able to drag along the log to drag the carving mode along that, rather than always having to click to remove material. The removal should be applied not to a newly revealed pixel face that happens on the initial click, but to the next new face they aim at, when they move their mouse."
>
> "Tracing works, tested on wall and staff. We'll likely have to do that at a station, so that we can allow the player to zoom into the staff, and rotate around the six axis of the staff, since the carving patterns are gonna be much smaller and more intricate."
>
> "Chipping with a riding log works. Tracing also works on the log."
>
> "Everything regarding photon seems to work, except I'm not sure what aim transform and end are supposed to do."

What it changes, and the questions it leaves for him, are in [Stint's contract](../../knowledge/archive/apis/suite-stint-legacy.md), "Carving and tracing, on paper" ("After the second trial") and "Before segment 14" (B-175), where his answers of the same night (90 to 100) are recorded (B-176). Still to run, when he chooses: step 4 (shaders on: daylight, a cave, under water) and step 5 (the frame rate); the shaders-off cave and water columns too.

## How it is built, for the record

- **The body** is a grid of cells (16 a block, or 32) and a second grid, the guide; one quad is drawn for each cell face open to the air, textured with the wood's pixel at that cell. The mesh is rebuilt only when cells change, at most once a frame however many chips land. Measured with a plain JDK by `node prototypes/stint/trial-2-bench/run.js` (best and worst of 200 runs on this machine): a whole block at 16 cells, 1,536 faces, 0.14 to 0.28 ms; a whole log, 2,560 faces, 0.28 to 0.64 ms; a log with 3,000 random cells gone, about 11,400 faces, 0.52 to 0.88 ms; a checkerboard log, the worst surface a log can have (about 24,100 faces), 0.54 to 0.95 ms; a whole log at 32 cells, 10,240 faces, 2.1 to 3.7 ms. In the game, `status` gives the last and slowest re-mesh. Not measured: the cost of drawing the faces each frame (every face is sent again every frame; a heavily chipped log sends tens of thousands), which is what the frame-rate row is for. Heddle could upload the mesh once and draw it as a buffer instead.
- **The pick** steps a ray from your eye cell by cell through the body's grid, in the body's own frame (so it works on a turning mob), and wins when it is no farther than the nearest block (or any entity but the one carrying the body).
- **The guide modes** are the candidates for shaders: `tint` changes only the wood's own colour (nothing extra drawn: the safest under shaders); `overlay` is a second layer just off the surface (the first trial's decals, proven); `translucent` draws the wood see-through (translucency is where Iris is riskiest); `xray` and `outline` draw with the depth test off (the least proven).
- **Photon, as its jar reads** (Photon 2.2.12): an effect's runtime does not exist until `start()` makes it, so "set the colour before start()" cannot be done; the trial asks for the runtime before starting (the chat line says what it got) and sets the colour right after (`start`), later (`late`) or as the emitter's own colour (`multiply`). A particle reads its start colour once, when it is born; the emitter's colour multiplies every live particle each frame. No installed effect file holds a beam, so the trial builds one in code. A beam's end is its start plus its end vector turned and stretched by the emitter's transform; the beam has no end setting of its own, and its end vector is shared by every copy of the same beam config (the trial's beam has its own config).

## What nobody has checked before you look

Everything drawn: the trial was built, its pure parts checked and timed by the bench, and the jar loaded on a bare server (where none of its drawing exists); no one has seen it in a game. In particular: that the wood's texture runs the right way, that faces wind the right way out (a wrong winding shows the inside of the body), the lighting, every guide mode, the stroke under the crosshair, the body's turn matching the mob (`yaw facing` and `yaw body`), whether `/tp` each tick moves the mob smoothly or in steps, whether sneak and scroll is caught before the hotbar moves, whether a held attack is fully stopped from mining the block behind, the Photon tints, and whether a beam built in code draws at all (it may need render settings the trial does not set: if no beam appears, that is the answer, and an effect file with a beam made in `/photon_editor` would be the next try). A drawing error stops the trial's drawing for the session instead of breaking the game, and `/spiketrial2 status` says so; tell the plan's session.
