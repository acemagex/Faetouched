# A Look at the Staff Workshop

A small hidden, muted client plays the workshop's blocks as a player meets them, with the game's own mouse and key handlers, and keeps a picture of each step. It covers what no server row can: where words, sheets and arrows stand, which way a staff and its gems turn, and whether the crosshair meets the part that is seen. What the blocks do is written in [Cantrip's workshop page](../../suite/cantrip/docs/workshop.md) and in [Helve's](../../suite/helve/docs/looking-closer.md).

| File | What it is |
|---|---|
| `run.js` | Compiles the test mod, prepares a game folder of its own, plays, says what held. Its head says how to call it |
| `mod/` | The scene, and bare models for Cantrip's test blocks, which have none of their own |

**What it plays,** with Heddle, Helve, Cantrip and its test content, Photon, LDLib2, Sodium, and Iris with the pack's shader:

- `/function faetouched:try/workshop`, which hands the author what the workshop needs in any world: the pack's own text, with the names of Cantrip's test content. `--only setup` plays this alone.
- A staff laid on its stand by a click on the block, seen from four sides, turned, and the words of each part.
- A gem in the hand before a socket, set and taken off again.
- Looking closer: the key held as a finger holds it, the page in the world, the crosshair on the page, the wheel, a walk round it, and the page on the screen.
- The cutting block's arc, a held press, the arrow, the other place it can point to, and the gem's flight.
- The attuning stone's held press, the reading stand's leaves, bookmarks and page.
- What lies at the foot of a stand that was a workstation, and the click that gives it back.
- Words and page with stone standing before them: the text must be there all the same.
- Words, page, the stone and the arc again with shaders.

**Last run: 2026-12-30,** with Heddle 0.31.0, Helve 0.7.0 and Cantrip 0.25.0: all 38 checks held, in 2.3 minutes, and the pictures were looked at one by one. The setup came after that and was played alone, 9 checks in half a minute.

| Seen | What it is |
|---|---|
| Words and sheet stand in front of a stone column, without shaders and with them | As the author's rule asks: the text is always in front |
| The gem leaves the tray and is on the staff half a second later | The flight, in six pictures a tick or two apart |
| A gem on one of the test staff's two narrow sides is hidden by its wide head | Only this staff's: its picture reaches 0.35 of a block to each side and a gem stands 0.24 out. The pack's staff reaches 0.20. New art that is wider needs its gems further out (`GEM_OUT` in `StandShape`) |
| The sheet and the words say nearly the same of a part with little to tell | As designed: the words stay while the sheet is open |
| The words go on saying "Press M to read it" while the page is open | They are asked for without a word on whether the player looks closer |

**Not seen here:** a workstation that turns into a stand as its chunk loads, and its light; more than one player; a page longer than the sheet.

**Needs:** `node tools/suite.js gradle :heddle:jar :helve:jar :cantrip:jar` first. It takes a turn of the whole computer and stops when the author opens a game. The pictures land in `local/temp/workshop-look/runs/<time>/shots/`, never in git. A check that fails is named in the last lines; what a picture shows is for eyes.
