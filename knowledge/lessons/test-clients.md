---
title: "Lessons: Test Clients & Installs"
summary: "Path-scoped traps with scripted test clients, runs on GitHub, copied mods folders and installs from a worktree."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/*/testing/**
  - suite/*/src/test/**
  - suite/*/src/main/java/**/test/**
  - tools/*-mutants.js
  - prototypes/performance/**
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/rows-faults-and-clients.md
  - knowledge/lessons/client-drawing.md
---

# Lessons: Test Clients & Installs

Loaded automatically when working on a suite mod's tests or a timed run. How rows are written is in [Server Rows & Shipped Data](rows-faults-and-clients.md), how a hidden client draws in [Client Drawing](client-drawing.md).
## Test Clients

- **Aim a scripted click at the face you mean:** a click meant for the top of Anneal's trough met its side, and every later step showed nothing. (2026-12-23)
- **Work by hand is tried in survival, with the feet on the ground:** Heddle refuses an activity in creative ("That works in survival only"), and a player set down with the feet in the ground is pushed away by the game, so the pictures of Pollard's first hands run showed no trunk. Put the eye 1.62 blocks above the ground. (2026-12-25)
- **Put a test player somewhere from the server, never on the client alone:** Pollard's driver moved the player on the client, the way led through a felled log, and the server put them back every tick ("moved wrongly", 558 times). The two then disagreed on where the player stood, and a click with the axe stripped the bark in place of cutting. Search the log of such a run for "moved wrongly". (2026-12-25)
- **Aim a test player at the middle of a cell:** from `x.5` with a yaw of 180 the crosshair runs exactly between two of a carving's 16 cells, and a chip on such a corner was not taken. 0.03 blocks beside it the same chip was. Most likely the corner; not looked into further. (2026-12-25)
- **A walk over random draws is written for the worst draw:** a wedge of Pollard's takes three to six blows, by a grip drawn for each blow. A walk that had passed was shortened to four blows a wedge, and the tree stood. Before shortening, read the range in the code and give the most it can take. (2026-12-25)
- **Hide a test client's window from the thread that owns it:** `enqueueWork` in `FMLConstructModEvent` runs on a loading thread, and `glfwHideWindow` there hung the full pack's start for good, because the window's own thread was waiting for the loading. The first client tick is safe, and so is a mixin at the end of the constructor of `Window`. (2026-12-23)
- **Code pushed without a local compile fails late, on small things:** GitHub is the first to compile it, minutes on, and a run of broken rules started on that commit fails with it. Three of Anneal's pushes did: a missing import, a missing static import, and a record with a part named `wait` (Java also refuses `clone`, `finalize`, `getClass`, `hashCode`, `notify`, `notifyAll` and `toString`). Compare a changed file's names with its imports before the push, and start a mutant run only once the build is green. (2026-12-24)
- **Run planted faults on GitHub from a branch of their own at a fixed commit:** they start only after the rows, and only if the branch's tip is still the checked-out commit, so a push in between stops them. (2026-12-24, read in the code)
- **A rows run on GitHub counts as failed without verdict lines,** even if every row passed. (2026-12-24)
- **A driver that charges the same bloomery twice must first lift the fuel left over:** "coal" burnt charcoal, and only the drift in `/anneal look` showed it. (2026-12-24)
- **Gradle's green build of a suite mod says nothing about the suite's rules:** Snag's 105 tests passed and its jar flew in the full pack, and GitHub then refused it for naming LWJGL. `node tools/suite.js check` holds the rules, and it had last run before that class came in. Run it on the last jar, before the flight that proves the jar: a class moved for a rule makes another jar. (2026-12-25)
- **A test of a recorder that samples must not judge how often it got to look:** `aLittleTooMuchWork` asked that 70% of the lost time be named and got 65% on GitHub, where the watcher had one or two looks at some pictures instead of ten. Ask that nothing goes to a wrong cause, and let "unknown" count as an honest answer. (2026-12-25)
- A folder of jars made for `headless-test.js run --mods <folder>` needs a copy of `minecraft/mods/.index` in it: the tool reads there which mods are client only. Without it 20 more jars went to the server, which died while loading (`McQoy`), with the unchanged jars just the same. Running the unchanged set too showed at once that no new jar was at fault. (2026-12-25)
- **A timed check can fail on the quiet computers and pass on the busy ones:** Snag's `aLittleTooMuchWork` on the real clock draws 1.94 s of 5 ms pictures and asked for more than 200 in the full seconds, of which one holds 200 at most. Only where a busy computer stretched it past two seconds did it pass. Before calling a red test a busy server's doing, work out what an exact computer gives, and run it alone a few times. (2026-12-25)
- A rehearsal of an install needs the author's own switches: with `minecraft/local/heddle-test.json` missing from the server, Cotter 0.2.0 passed, while in the author's game its test engine would have pushed the gas engine out. Lay that file over the run, and read which engines answer and which are refused. (2026-12-25)
- `--drop-mod` hides names the runner does not know: it files every ID of that mod as not checked. Ten names of Cantrip and Stint passed for days and failed in the first run with the jars in the `--mods` folder. Before an install, run once with all jars there and no `--drop-mod`. (2026-12-25)
- When a script's block entity moves to a mod under a new type name, its old saved record is dropped whole (`Skipping BlockEntity with id ...` in the log), and items may carry their data where the new code does not look. Fill every slot of the old block before the test, and use the old items in the new block. (2026-12-25)
- **An install from a worktree has an order:** `node tools/fixes.js install` in the main folder first, then restore the lists it rewrote there (`git restore reference/modlist.csv reference/mod-meta.json`), since `suite.js install` wants them clean, then the worktree's `tools/suite.js install`. That one writes the new lists into the worktree itself: copying the main folder's over them put the old ones back. Where a pack file needs the new jar, put the jar in before pulling `main`: the install refuses beside any client, a hidden one too (`java.exe`, seen in `headless-test.js slots`), and the game would stand there with a file its old jar refuses. (2026-12-25, -28)
- The installer refuses a jar whose source stamp differs, and a commit of documents alone changes the stamp: build the jars after the last commit, and compare them with the rehearsed ones entry by entry (only the manifest may differ). (2026-12-25)
- A copied `mods` folder for `headless-test.js --mods` needs `minecraft/mods/.index` beside the jars: without it the tool can't tell which mods are for the client alone, and the server stops on one of them (`mcqoy`). (2026-12-25)
- A test launcher reads NeoForge's version from the checkout or the instance, never from a line of its own: after the pack update two of them started 21.1.265 under jars made for 21.1.268, and Create Deco refused (24 minutes of the whole computer lost). `headless-test.js` takes it from the checkout given with `--pack`, not from `--mods`. (2026-12-26)
- `headless-test.js run` takes the pack's files as committed: a test file changed only on disk is left out, with one line in the log ("pinned to HEAD"). Pass `--use-working <file>` for it. (2026-12-26)
- A test driver waits for a creature's state (`InstinctApi.state`), not for its clip: a climb is played by the pack's script and never shows as one. And `%.2f` given a whole number ends the client: write `-1.0`. (2026-12-25)
- Start a run that holds new mods with that branch's own `tools/headless-test.js`: the main folder's older copy did not know 23 names of theirs and called a healthy start failed. (2026-12-25)
- `prototypes/performance/run.js` puts the scratch game back to the author's mods at each start and removes any other jar: try a jar of ours with `--add <jar>`, never by copying it into `client/mods`. It also ended with exit code 0 when the game never started: read `run.json` and `stderr.log`. (2026-12-25)
- In a trial for pictures, never set the camera down with vanilla spreadplayers: in a forest it lands on a treetop, and six pictures of the Leshy showed leaves. Give a known open place, and look at the first picture of the scene. (2026-12-27)
- Play a client scene in sections, each of which may fail alone: one that stopped at its first mistake cost Dwindle three turns of the whole computer, and each showed one fault. The fourth, in sections, showed all the others at once. To let a player drop from mid-air, put them on a barrier and take it away: they fall before a teleport is confirmed, and another mod may give gravity back every tick (Oil Canister's jetpack). (2026-12-30)
- **A hidden test client has no focus, and a mod may take a held key as let go in such a window:** Cantrip does (`HeldSpell.down`), so several runs showed no wind-up at any size, and nothing said why. Call `mc.setWindowActive(true)` before a key is held and in each tick that it is. (2026-12-30)
- **Dust asked for smaller also lives shorter:** the game multiplies a `DustParticleOptions`' lifetime by its scale, so dust of 1/32 is gone after one tick and a scaled-down trail can't be seen. Look at the picture, not only at the size measured. (2026-12-30)
- In a scripted client, ask the integrated server's world on the server's own thread (`server.submit(...).join()`): from the client's thread `getBlockEntity` gives null, with no word of why. (2026-12-30)
- Aim a scripted crosshair at what the block says is there now (its parts, the arc it has laid), never at a place worked out by hand: three slips of the staff workshop's scene were a click through one part at another, or into a gap between two. (2026-12-30)
- **Build the client driver from your own checkout before a scene that needs a newer step** (`build-probe.js --work <work> --jars <folder>`, then `run.js ... --jars <folder>`): a shared `perfdrive.jar` was older than its source, `press` and `release` were unknown steps, and the ward was never placed. The run still ended with exit 0: read "failed steps" in its last line before the pictures. (2026-12-30)
- `/tp` puts a whole number for x or z in the middle of its block: a scene that stood at `z 2` stood at 2.5, every aim worked out from 2 was half a block off, the linen landed one block too far and the scene's own glass replaced it, with 0 failed steps. Write decimals (`2.00`). (2026-12-30)
- **A test that works a station by code can't notice that a player has nothing to click:** `TX1` shut the retting vat through its entity and passed 11 of 11, while the vat had no lid at all. Ask in the row for what the hand takes hold of, and let one client go the whole way by clicks. (2026-12-30)
