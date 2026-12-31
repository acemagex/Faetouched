# A Look at the Knee Plate

A small hidden, muted client hammers the pack's knee plate on Anneal's anvil as a player does, with the game's own mouse and key handlers, and keeps a picture of each step. It covers what no server row can: how the sheet looks as it bends, whether the rings can be seen and hit, and how the plate turns in the hand. How it works is written in [Anneal's page on plates](../../suite/anneal/docs/plates.md).

| File | What it is |
|---|---|
| `run.js` | Compiles the test mod, prepares a game folder of its own, plays, says what held. Its head says how to call it |
| `mod/` | The scene. The test mod registers the pack's two knee items itself, since KubeJS isn't there, and carries copies of the pack's art and Anneal files for armour |

**What it plays,** with Heddle, Stint, Anneal, Sodium, and Iris with the pack's shader:

- The flat sheet laid on the stake, cold, then hot with its rings.
- Every mark in its order, half done, and with a dent beside the marks.
- The turn: the use key held while the mouse moves, and the view that must stand still meanwhile.
- A short press that lifts the plate, and the plate in the hand and on the anvil again.
- The finished knee, and a cold blow that cracks.
- The same plate with shaders.
- What it costs: the frame time before 16 anvils, bare and with plates in turns, and the time one new bend takes to work out.

**Last run:** 2026-12-31, 17 checks, none failed. One plate with its rings costs 0.035 ms a frame (16 anvils: 0.42 ms bare, 0.97 ms with plates), and a blow's new sheet with its rings 0.38 ms, once. The scene only notes these figures: compare them with the ones here. From where a player stands a ring on the flat sheet is about 60% as high as wide, and nearly round on the near side of a bent one. On the far side it is a flat line until the plate is turned.

**Not seen here:** more than one player, and a body of another size.

**Needs:** `node tools/suite.js gradle :heddle:jar :stint:jar :anneal:jar` first. It takes a turn of the whole computer and stops when the author opens a game. The pictures land in `local/temp/plate-look/runs/<time>/shots/`, never in git. A check that fails is named in the last lines; what a picture shows is for eyes.
