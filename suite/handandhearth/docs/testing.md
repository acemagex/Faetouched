---
title: "Hand and Hearth Testing & Verification"
summary: "Hand and Hearth's JUnit tests and their mutants, the schema checks, and the server rows with the faults that prove they bite."
kind: guide
status: active
updated: 2026-12-31
covers:
  - suite/handandhearth/src/test/java/**
  - suite/handandhearth/testing/**
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/test/**
  - tools/handandhearth-mutants.js
depends_on:
  - suite/handandhearth/docs/core.md
---

# Hand and Hearth Testing & Verification

## JUnit

They run in every build (`node tools/suite.js check`), with no game. A test that takes over two minutes fails: a fault in the engine can make it step for ever.

| Test | Shows |
|---|---|
| `EngineTest` | Random stations come out as the slow twin has them, turns included, in one run or cut anywhere; what an unattended station does; how few jumps a long time takes |
| `HandsTest` | Laying down, lifting, filling a pool, taking from a dose |
| `SlotsTest` | A station that gains and loses slots at the top, and what a stage shows |
| `AboutTest` | How roughly a player is told of a time, by each clock |
| `TellingTest` | That work which may be taken already is not called "not enough yet" |
| `GridTest` | Where a surface's places are, from every side; none meet, and all lie on the block |
| `PegsTest`, `NearestTest` | Where a board's pegs are, from every side, and how the picked one comes forward; which of several stations a board serves |
| `BatchTest` | When things in many lots are a batch, how many times over, and when they may still become one, held against trying every way to share them out; what adding does to the doses |
| `BodyTest` | Where a vessel's mouth, lid and arrow are, from every side |
| `LayoutTest` | Where a site's places, handles and arrow are, from every side; which layouts nobody could work |
| `PressesTest` | What a use key held down goes on with |
| `ClientsTest` | Each client of [the core](core.md) as a small file, with answers worked out by hand |
| `DefinitionsTest` | The shipped files load; each kind of wrong file is refused with a line that names the fault; what a client is sent; conditions |
| `SavedTest` | A station and a half-worked piece survive being saved |
| `PageTest` | What a recipe page says of a process: how long and how much, on what conditions, which pools, how many pages |
| `LastingTest` | In which unit a page tells a time, and how far off it may be |
| `WordsTest` | How a page and Jade's lines read in English |
| `EmiPluginFirstLoadTest` | The EMI plugin loads without a game, and a fault in it stays its own |
| `PureTest` | No game class is named in `rules` |
| `LangTest` | Every text the code asks for stands in `en_us.json`, those it puts together from a fit or a time included |

`SlowTwin` is the definition of a tick written out plainly, from the page and not from the code. A change to the order of a tick changes the page first, then the twin, then the engine.

`node tools/handandhearth-mutants.js` breaks the code in one place at a time, in a copy of `suite/`, and fails when no test notices. `node tools/github-twin.js start handandhearth-mutants` runs it on GitHub's machines, in four parts. `--only <word>` runs those whose name starts so, and `--wait <minutes>` waits longer for a place in the queue. It is run by hand after a change to `rules`, `data`, `page` or the places in `surface`, `vessel`, `site` and `board`; a full run takes many minutes.

## Schemas

`node tools/suite-schemas.js` checks the two schemas against the shipped files, the marked examples in [data-formats.md](data-formats.md), and the wrong files in `tools/suite-schema-fixtures/hearth_*/`.

## Server Rows

Each row in `testing/world.json` runs `/handandhearth test row <name>`, which exists only under Heddle's test switch (`-Dheddle.test=true`). A row ends with one line, `[handandhearth-test] <name> ok` or `FAIL: <why>`. A station looks by itself only every 100 ticks, and time goes on between a row's own steps, so a limit in a row's file leaves room for 100 ticks more than the row counts.

| Row | Shows |
|---|---|
| `loads` | The files of the jar load as a server starts, with Heddle's rules and the tags in them, and a client that is sent them has the same stations and processes |
| `reloads` | `/reload` reads the files anew, and clients are sent what it read |
| `clocks` | Each station counts by the clock its file names. A slow day is slow and a night asleep whole by the `day` clock, neither by the `game` clock, and a day set back takes nothing; looked at each tick or once, the answer is the same |
| `sees` | A look reads the sky above its own place, and again once that place is walled in; above the top of the world too, and nothing where no chunk is loaded. It knows water by its tag |
| `alone` | What waits with nobody there goes on when it is looked at in time, and stood still when it was left for longer |
| `lays` | Eight things go on by hand, each a real step higher, with an armour stand raised on top; no ninth, and nothing else |
| `lifts` | The top comes off first by how it stands: untouched, half worked, right, cracked, and not at all; what is shown before each |
| `looks` | A rack nobody touches shows what became of its layer at its next look, and as soon as a block beside it changes |
| `heaps` | A heap begins on the ground, comes off by shears alone, is gone when empty, leaves string its own use, and falls without its ground |
| `held` | A key held down lays nothing back |
| `sneaks` | Sneaking with an empty main hand takes a half-worked piece off a heap without its shears, the off hand full; the key held on does not place it; what is finished stays |
| `machines` | Real hoppers above and below a rack; asking alone; what is taken in parts |
| `made` | A finished thing is made once: asked for many times, saved, lifted by hand and fallen; with a listener that fails, and with one that takes the block away |
| `regrows` | A layer that starts over gives all or nothing |
| `piles` | `Stacks.pile`: how much goes, and where none begins |
| `falls` | A rack taken away drops each layer as it stands |
| `shut` | Behind a touch guard no hand and no machine moves anything, no heap begins, and tall grass where one was refused is whole |
| `gone` | Without its files a rack takes nothing more and gives back what lies there with its work on it |
| `places` | A thing to each place, in any order, by the click on its part; no second, and nothing else; a half-salted piece goes on at another place; a comparator |
| `tells` | The words at a place, what it waits for, the ghost of what would fit, and what is drawn: the thing, what it became, and a stage's own look |
| `fills` | A pool is filled at a place, on what lies there and on the block, before anything is laid; what is left is the player's; nothing goes in that does not fit |
| `slots` | A machine fills a gap, and a hopper takes the finished thing from between two that are not |
| `feeds` | A machine's slot for a pool: how much goes in, a hopper above, and nothing that would leave a bottle |
| `turns` | A table turned round keeps its things, and its parts are put anew |
| `breaks` | A table taken away drops each thing as it stands, and its parts are gone |
| `shrinks` | What a save has at a place the block no longer has falls beside it; work left without its thing takes no place |
| `sends` | What a rack offers, which place a table names, three bricks to two places and one to the player, 200 to a full table and a full pack, and a full table's word |
| `guards` | Behind a touch guard nothing is laid, lifted, filled or sent |
| `mixes` | Things and a bucket go into a vessel one click at a time; work begins once it is a batch and is off again with one too many; the words, the ghost and a comparator |
| `thins` | What is added to young work thins it; what is done takes nothing raw |
| `changes` | Potatoes that simmer become a stew as carrots are added; a stew that is not done stays in |
| `recalls` | Pieces out and back in, by the gesture too, beside new ones and without |
| `covers` | The lid: hands, hoppers and pipes are kept out, fuel is not, and what its process reads of the lid counts at once |
| `brews` | What a batch becomes is made once, saved or not; it rests; ten stacks from a vessel of eight |
| `pours` | Buckets and pipes: what each draws off and pours in, and what not |
| `tends` | A machine's places, how much of what it may put in, and real hoppers above and below |
| `spills` | A vessel taken away, with what was begun and with what was done |
| `passes` | What a vessel offers, what it is sent, and the words of a full and of a shut one |
| `keeps` | A vessel saved and loaded, at work and between; what a client is told of its colour; a vessel turned round |
| `bars` | Behind a touch guard nothing goes in, comes out, is poured, drawn off or sent, and the lid stays |
| `steeps` | A fluid with nothing in it: more of it, a brick before and after it is well on, a save, and more made of it than there is room for |
| `spoils` | Beside a piece that is spoilt in one way goes another like it, and neither one spoilt in another way nor a good one nor a new one |
| `empties` | An outcome that leaves nothing, asked by a machine and by a hand; a listener that takes from the vessel as it breaks |
| `cans` | Two buckets in one stack, with room for one and for half a one; a part-full can and an empty one; the key held on with empty buckets, and after a lift |
| `alters` | An outcome that leaves nothing frees the layer; one that leaves 200 loses none of them, saved whole and in part, to a machine and to a hand |
| `cranks` | A wheel held for some turns, tapped, and filled to the brim, a machine at it then too; wool spun for as long as it runs, half spun and done; its words and its state, which stops with it; the block turned round |
| `strokes` | A handle that wants shears: refused without, worn with, as far as there is room; a machine's click |
| `wards` | A guard who is there before a handle is turned, and one who comes meanwhile |
| `floods` | A wheel placed in the dry and in water, and the water flowing on from it |
| `grows` | A clam half grown, in the dry, and done: what is read, drawn, counted and taken, by hand, by machine and as it breaks |
| `anchors` | A clam the world set, with no word to the block that it was placed; one copied in a structure long after it was saved |
| `reaps` | A listener that takes the clam away as its clay is made, and one that takes the clay; what grows by a file with another name, and a brick laid where the file is gone |
| `bathes`, `airs`, `ruins` | One bucket is the bath of one thing or of three. What a batch gives off is out of it with its block's next tick, but not under a stone or a lid, where it says so and is spoilt in the end. A vessel or a rack broken before its work is done leaves what the file says; a vessel whose batch never began, what lay in it |
| `shuns-stack`, `shuns-site`, `shuns-vessel` | Files that say `"machines": false`: hoppers, pipes and a stand-in's clicks move nothing, begin no heap and turn neither handle nor lid; a real player's hand does it all; with the word taken back they work at once |
| `stores` | What Jade is told of a station: its pools and levels by name, what they hold, and of how much |
| `sheds` | What is done in a stage that `drops` falls out with the block's tick, not into stone and not by a look; what is done without it stays |
| `seeks` | The rule `handandhearth:station`: by its ID, so far below, with so much in a pool, with a place free |
| `spares` | In a stage that says `"machines": false` neither a machine's side nor a stand-in's click takes anything, a player does; in the next stage all may |
| `unloads` | A rack whose chunk was really unloaded has all of that time behind it, and what waits has the time it was watched, though nothing had marked the chunk |
| `restart-before`, `restart-after` | A rack saved by a stopped server goes on in the next one, the time since its last save included. It stands after every row with files of its own, which take away the process the rack goes by. No planted fault runs these two |
| `board-hangs`, `board-picks` | One pattern to a free peg, only what a station near goes by, off by the gesture alone; the ghost and the words; a click picks, the last one counts, and what the station refuses or lets go hangs flat |
| `board-nearest`, `board-seeks` | The nearest station, of two equally near the left one, never two, and the word where there is none; a pick found again after a start, and an empty peg told to its station |
| `board-falls`, `board-guards`, `board-places` | Broken it drops each pattern once and ends the pick, cleared by a command none; a claim stops all three acts; on a wall it hangs, on the ground it stands, and it is one item again |
| `board-restart-before`, `board-restart-after` | After a restart its patterns hang where they hung, and its parts are there |
| `board-moved` | Lifted by Create's mechanical piston it arrives with its patterns and nothing picked. It needs Create's jar beside it: `testing/create.json` |

- `node tools/suite.js server --bare` runs the bare server.
- `node tools/headless-test.js run --bare` with the Heddle, Helve and Hand and Hearth jars, `--jvm-prop heddle.test=true` and `--commands suite/handandhearth/testing/world.json --then suite/handandhearth/testing/world-again.json` runs every row, the last on the same world started again.
- The row `scripted` needs KubeJS and Rhino from the pack, so it is in a list of its own: the same run with their two jars beside, `--overlay suite/handandhearth/testing/scripts` and `--commands suite/handandhearth/testing/world-scripts.json`. It checks that a script's rack, heap, bench, tub and wheel are there as it made them, and take and finish work. KubeJS brings the mod `betteradvancedtooltips` inside its own jar: the tool's check "Only the given mods are loaded" expects what a given jar brings. Should it name such a mod all the same, the run ends with exit code 1 and the row's own line judges it.
- `node tools/suite.js world-faults --mod handandhearth` plants each fault in `testing/world-faults.json` and fails unless its row notices.

## Not Covered by a Server

A kill of the server in the middle of work: what was not written yet is as old as the last save, for the block and its chunk alike. Nor does any row have a real client: how a station looks, sounds and swings is for eyes. Helve takes no click from a stand-in player, so the rows of the surface and the vessel ask them what Helve would, in Helve's order; the click itself and the arrow's search for a station are Helve's to test.
