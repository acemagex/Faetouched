---
title: The Whole Computer & Places
summary: "Every slot in one turn (whole) for timed runs, a turn that two test clients may share (client), and one slot for another program (place)."
kind: guide
status: active
updated: 2027-01-01
covers:
  - tools/headless-test.js
  - tools/headless-slots.js
  - tools/whole-run.js
relates_to:
  - knowledge/guides/testing/headless-server.md
  - knowledge/guides/testing/waiting-in-line.md
---

# The Whole Computer & Places

Three commands of `tools/headless-test.js` that start no server themselves: one takes every slot, one lets a test client run beside one other, and one keeps a single slot for a program that isn't ours. How slots and memory are shared out: [Headless Server & Slots](headless-server.md).
## The Whole Computer (`headless-test.js whole`)

Work that must run with nothing beside it (a timed run, a quiet gap) takes every slot in one turn:

`node tools/headless-test.js whole --what "<why>" --minutes <n> [--wait <min>|--no-wait] [-- <command>]`

- **Order:** one taker collects at a time, oldest first. Runs and builds that queued before it, or were waiting when the last whole turn ended, go first, so two turns never pass the same waiting run. The exceptions are a waiting series, and a run that has lacked memory for 3 minutes even counting all that servers and builds hold. Running ones finish; later ones wait.
- **Output:** one line, `WHOLE COMPUTER HELD since ...`, once it holds everything, and one, `WHOLE COMPUTER LET GO ...`, at the end. Meanwhile `slots` shows until when it may last.
- **`--first`, only at the author's word** that this turn goes next: it stands before everyone who waits, save a [short build](waiting-in-line.md#short-builds-between-two-turns) that is due. What runs ends normally; `slots` shows it.
- **It ends** with its command, after `--minutes` (at most 120), on Ctrl+C, or when the file `<scratch>/slots/whole-<pid>.stop` appears. All but the first also end the command and what it started, except a program cut loose with `start`. If the holder is killed, its slots are free at once, but its command may run on. Everything else waits meanwhile, so keep turns short.
- **From a script:** `tools/whole-run.js` starts a script again inside a turn and tells "nothing ran" (exit 3) and "no verdict" (exit 4) from a result. The gas control uses it for more than 40 mutants. Heavy runs need no approval (the author, 2026-12-23). Tests: `node tools/test-whole-run.js`.
- **Inside the turn,** the command's own `headless-test.js run`, `--bare` runs and builds work in the turn's slots, and keep them if they outlive it. A copy of the tool from before 2026-12-23 can't: its runs would wait for the very turn they are in, so merge `main` into that branch first.
- **A `hold`:** it waits while one is up, and holds nothing and nobody up meanwhile. A `gradlew` started by hand is not seen, nor a build by a copy of the tool from before 2026-12-22 (it takes no slot).
- **A test client** that measures no time takes a client's turn instead (below). How it runs unseen and muted: [Hidden Test Clients](hidden-clients.md).
- **Scripts:** start the script after `--`. Taking slots one by one jams, so a process that holds a slot can't wait for another. `acquireAll` in the module works only inside `headless-test.js`, because older copies of the tool remove the locks of any other program.

## A Client's Turn (`headless-test.js client`)

`node tools/headless-test.js client --gb <n> --what "<why>" --minutes <n> [--folder <folder>] -- <command>` plays one test client. A second one may run beside it, and nothing else.

| Takes `client` | Takes `whole` |
|---|---|
| Looks, scenes, trials with a right or wrong answer | Every run that measures time or frames |
| A Wicket trial with a lent castle | A Wicket trial that starts its own castle (`--press-accept`): that is a `javaw.exe`, like the author's game, and would end the neighbour |

- **Order:** clients and whole turns stand in one line. A second client starts only when no turn, run or build that came before it waits, and never before one that was waiting when the last client ended. So clients that keep coming hold nobody up for long.
- **Memory:** `--gb` is all that the command takes at its peak, a lent server included, not the heap ([the sizes](#how-much-to-ask-for)). It starts when that much and 4 GB more are free, less what the other client may still take. The second of a pair leaves only 2 GB while nobody has touched mouse or keyboard for 10 minutes (remote control counts as touching). A size asked for too high keeps a pair apart that would fit. If memory is missing that nothing of ours holds, it steps out of the line after 3 minutes and comes back to its place.
- **Two folders:** the command's own `--work`, or `--folder`, says where the game plays. Two with the same one never run together.
- **When memory gets short,** under 1.5 GB for 10 seconds, the younger of a pair is ended. That is no verdict on what it tested: start it again.
- **It ends** as a whole turn does; the stop file is `<scratch>/slots/client-<pid>.stop`. The author's game and another heavy game stop both clients.
- **Runners** let exactly this neighbour pass: `neighbours()` in `tools/headless-slots.js` knows it by its process. A runner from a branch without that is refused before it waits.

**Switches:** `slots --clients 1` puts one client at a time back, `slots --clients 2` allows two (the default). `slots --client-builds on` lets builds start beside clients; it is off, [for a reason](#builds-beside-a-client). `slots --client-servers on` does the same for bare server tests; it is off, since nobody has measured it. `slots --tight-pairs off` keeps 4 GB free beside every pair.

**What `slots` shows:** `client by pid ...` in the rows, `waiting as a test client: ...`, and `a new test client may start now, with up to <n> GB`. `whole by pid ...` means a whole turn alone.

**Older copies of the tool** take a client's turn for a whole one and start nothing beside it: its ticket and its locks are a whole turn's, and while a client runs all nine slots are locked. The second client takes over one slot of each kind; whoever ends leaves its slots to the other. If one is killed, the other takes them within a second.

Tests, with planted faults and real older copies: `node tools/test-two-clients.js`.

### How Much to Ask For

| Command | `--gb` | The most it took (2027-01-01) |
|---|---:|---|
| Wicket's `door` or `flight plain`, with the castle it is lent | 4 | 2.9 and 2.6 GB of the free memory; 4.0 and 3.0 with what Java only reserved |
| The pack with a heap of 4.6 GB (`--xmx 4608`), no castle and no server: [two at once](#two-whole-packs-at-once) | 7 | 6.8 each of two at once (2027-01-02) |
| Any other small client with a heap of 3 GB | 6 | Held on another computer with 16 GB, by scene: `small-guardian` 1.8 GB, `small-portals` 1.7, `small-plate` 1.9, `small-photon` 2.0, `small-workshop` 2.0, `small-trellis` 2.4, `small-tiny` 2.5, `small-mail` 3.5. Not measured here |
| The pack with a heap of 8 GB, no castle and no server: the scene `prototypes/performance/scenes/fresh-world.txt` | 10 | 9.3 GB alone, about 9.5 beside `door`; another scene 9.0 |

- **A pack run beside a small client only for tests that pass or fail.** That scene was played beside `flight plain` and beside `door`, once each. Every verdict was as alone, the pair took 1.1 times as long as the scene alone, and at least 7.7 GB stayed free. But beside `door` its slowest 1% of frames over new land was a quarter slower, with one frame of 273 ms: whatever measures takes `whole`.
- **The whole pack with a castle** (`pack door`) takes `whole`: the two together need more than a pair can have, [12.2 to 12.6 GB](../../gameplay/lobby-trials.md#memory) with a heap of 8 GB. Without the castle the pack is the row above.
- **Measure** with `prototypes/two-clients/`: it notes the free memory twice a second. A size counts from the free memory before the start down to the least.

### Two Whole Packs at Once

It works, with a smaller heap. Three steps of one turn (2027-01-02), all with the same scene in a flat world, with shaders and 15 pictures:

| Played | Free before, and at the least | Time | Result |
|---|---|---|---|
| The pack alone, heap 4.6 GB | 14.7 and 9.1 GB | 258 s | passed, as with 8 GB the night before (252 s of play both times) |
| The pack with 8 GB beside Wicket's `door` | 16.2 and 5.2 GB | 333 s, the pack 273 s | both passed |
| **The pack twice, heap 4.6 GB each** | 16.8 and **3.2 GB** | 282 s in place of 516 | both passed, same pictures and same log errors |

- **`--xmx 4608` and `--gb 7` are the usual sizes for a pack test that only passes or fails and whose scene is known to fit.** The start takes 15 to 20 s longer in a pair; the scene itself keeps its pace.
- **8 GB stay** for whatever measures, for the last proof before an install, and for a scene that holds more: this one kept 3.5 GB after each clean-up, others up to 4.4. The log says so: `Pause ... 4541M->3520M` in `perf-gc.log`. A game without memory ends at once and fails, it doesn't hang.
- **Two with 8 GB never fit:** they take 18 GB, and 14 to 17 were free with nothing running.
- **Why 2 GB are enough while nobody is there:** at 3.2 GB free Windows moved about 0.4 GB of other programs to the disk, once, and nobody failed. Less than that is not tried. A pair from the line may come down to about 2.4, which leaves no room for a browser: so 4 stay free while the PC is in use.
- **What was free with nothing running changes from day to day.** Look at it before blaming a size.

### Builds Beside a Client

They stay off. Wicket's `door` was played twice beside a build of the whole suite from scratch, which ran through every scene (2027-01-01, Wicket 0.10.1):

- **One run passed and one failed,** each with 170 of 170 facts. The error was a race in Wicket itself: it read `servers.dat` in the instant in which Minecraft replaced it. A busy computer makes such races likelier, and each costs a run and somebody's time to read it.
- **Pictures get slow:** those over 100 ms took 20 and 27 seconds together, with 8 in a run without a build (the trial of Wicket 0.8.1). A trial that judges by time, such as `flight`, can't be trusted there.
- **Memory is no obstacle:** at least 10.7 GB stayed free.

The switch goes on only when all of this holds; until then nobody needs to ask anew:

1. Wicket no longer reads `servers.dat` while it is replaced.
2. Two runs of `door` in a row are clean, each beside a build that runs until the trial's last scene has begun. An earlier run was clean and proved nothing, since its build was over after 25 seconds, and the player goes through the door only after more than two minutes.
3. Trials that judge by time still take their turn without a build.

## A Place for Another Program (`headless-test.js place`)

`node tools/headless-test.js place --what "<why>" --minutes <n> --memory <GB> [--wait <min>|--no-wait]` keeps one pack slot for a program that isn't ours, and starts nothing.

- It queues like a run. Builds and servers go on in the other slots as memory allows; a `whole` turn, and so a scripted client, waits for it to end. It never begins while a Minecraft client runs, the author's included.
- It prints `PLACE HELD since ...` and `PLACE LET GO ...`, and ends after `--minutes` (at most 120), on Ctrl+C or at `<scratch>/slots/place-<pid>.stop`. It does not end the other program.
- `--memory` is all that program may use. It counts in full throughout, so what the program already uses counts twice: give no more than it needs, and take the place before starting it.
