# Through a mouse hole, really tiny

A hidden client shrinks its player to 1/16 and walks them through a hole of 4 x 5 sixteenths into a full-size room in another dimension, and back. It is the first trial of [tiny places behind doors](../../reference/research/2026-12-27-tiny-places-behind-doors.md), in the way in that the author chose on 2026-12-28. A throwaway test mod, our own code only; nothing here is part of the pack.

**State on 2026-12-28: compiled, read by a second reader, not run yet.**

| File | What it does |
|---|---|
| `mod/src/tinydoor/Scene.java` | The hole, the room and the parts of the scene |
| `mod/src/tinydoor/Tiny.java` | Stands in for the potion: the size, and speed, fall, jump and step that follow it |
| `mod/src/tinydoor/mixin/` | The camera's mend: draws things nearer than 0.05 blocks while the player is tiny, and tells the shader pack so |
| `mod/src/tinydoor/Driver.java` | Plays the steps in a hidden window, takes pictures, writes `results.jsonl` |
| `run.js` | Compiles the mod, makes a small game folder, starts the client, calls the judge |
| `check.js` | The judge. `--self-test` plants each kind of fault in good results and wants it found, alone |

## Steps

```
node prototypes/tiny-door/check.js --self-test
node prototypes/tiny-door/run.js build
node tools/line.js add --kind whole --what "tiny door" -- node tools/headless-test.js whole --minutes 16 --what "tiny door" -- node prototypes/tiny-door/run.js
```

`build` is one `javac` of some seconds and takes a build slot. No Gradle is needed: the game's classes come from an earlier build of Heddle, and every mod from the pack's own folder, which is only read. The client takes one start, counted at 8 to 9 minutes, and is ended after 14.

## What it needs and what it leaves alone

- 7.5 GB of free memory (a heap of 3 GB), and the pack's jars of Immersive Portals, Sodium, Iris, Cloth Config and Faetouched Fixes, with its shader pack.
- The client is silent, hidden and offline, under a test name, in `~/faetouched-tiny-door/runs/<time>`. It ends at once when the author starts a game.
- Only these few mods are loaded. Steppy, Better Combat and the pack's other mods that touch a body are not tried here.

## What would make each part fail

- **View:** a chunk of the room is missing on the client with our own chunk loader. What Immersive Portals loads by itself is only written down.
- **Crossing, pace in proportion:** one of five walks each way doesn't cross; the size isn't 1 inside and 1/16 outside from the first tick; the eyes are at the wrong height; the player lands above or in the floor, or moves faster than a walk at that size; the camera swoops; server and client disagree.
- **Crossing, today's pace:** size, eyes and place as above. Speed and how far they slide are written down.
- **The trap:** the potion ends inside, and the player is *not* a giant of 16, or taking off the portal's own factor doesn't undo it.
- **At the wall:** unmended nothing is seen through it (then there was nothing to mend), or something still is with the mend. Behind the wall and under the floor all is magenta, and the judge counts it. Immersive Portals clears its buffers to magenta too: if only the view towards the hole fails with shaders, look at the picture before blaming the camera.
- **Pigs:** one of normal size gets into the hole, or a tiny one, or one from inside, doesn't cross and change size. Items and arrows are written down.
- **Frame time:** one door costs more than 0.9 ms a frame, or 2.6 ms with shaders.

For eyes, in `shots/`: the room through the hole from each distance, out of the room at a giant player, the crossing picture by picture with and without the mend (`film-*`), and the wall. Look also at `wall-away-shaders` against `wall-away-shaders-mend`: fog and water must look the same.
