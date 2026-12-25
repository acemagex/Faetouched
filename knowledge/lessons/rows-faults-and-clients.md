---
title: "Lessons: Server Rows, Planted Faults & Test Clients"
summary: "Path-scoped traps for the suite mods' own tests: rows on a bare server, planted faults, shipped data files and scripted test clients."
kind: reference
status: active
updated: 2026-12-25
covers:
  - suite/*/testing/**
  - suite/*/src/test/**
  - suite/*/src/main/java/**/test/**
  - tools/*-mutants.js
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/suite-and-testing.md
  - knowledge/guides/testing/headless-server.md
  - knowledge/guides/testing/how-much-is-tested.md
---

# Lessons: Server Rows, Planted Faults & Test Clients

Loaded automatically when working on a suite mod's tests. Builds, the slot queue and full-pack runs are in [Suite & Headless Testing](suite-and-testing.md).

## Rows & Planted Faults

Which rows get a planted fault, and when full sets run: [How Much Is Tested](../guides/testing/how-much-is-tested.md).

- **Give every wait in a test a limit:** one of Anneal's tests waited with a bare `while` for a piece to burn; it cooled first, and the process ran on in a shared build slot with no failure to read. Wait through a helper that fails after a number of ticks and says what it waited for (`Forge.until`). (2026-12-23)
- **Test the first entry of a list too:** straw was the lowest step of Anneal's temper quale, and Qualia never stores or shows a quale's lowest value, so a blade tempered to straw showed no temper. The row checked bronze, the second step, and passed; a client's tooltip showed it. Give a quale of levels a lowest step that means "none". (2026-12-23)
- **A file can pass its schema, the build and every unit test and still be refused as the server loads it:** Anneal's `quench.json` was committed with an optional `stint:trace`, which Stint's reader refused; only the server's log said so (`refused sequence anneal:quench`), and the row that failed spoke of a visit that never began. A mod that ships files for another suite mod reads them with that mod's own reader in a unit test (Anneal's `ShippedStintsTest`), and in a new row's first run look for `refused` in the console output. (2026-12-23)
- **A place for clicks laid over a block takes that block's other gestures too:** Stint's line on the side of Anneal's trough also took the sneaking click that lifts the piece out, and began the plunge instead. The rows tried the block and the line apart, so none showed it. List what the block does with each button, sneaking and not, and give each a row. (2026-12-23)
- **A promise that another mod's rule keeps for you needs a check of your own:** Anneal's page said that nobody breaks the quench trough in the middle of a stroke, and it held only because Stint refused every such break. Stint then let whoever is at a station break it, and every row of Anneal's would have stayed green. When a page says that something can't happen, find what refuses it; if that is another mod, refuse it yourself too. (2026-12-23)
- **A new row can take older faults:** a bare run ends at its first failed row, so a broad row put early stops faults that belong to later ones (Stint's stroke rows would have stopped four). Go through the older faults whenever you add a row. (2026-12-23)
- **A planted fault that only an optional mod can show never bites:** `suite.js world-faults` runs a mod with what it requires and nothing else, and a row that skips a check when that mod is missing says ok. One of Anneal's faults changed the Temper a finished blade carries, which Qualia alone stores, and all 30 rows passed. Prove such a rule with a unit test that reads the shipped file, and plant the fault in `tools/<mod>-mutants.js`. (2026-12-24)
- **Give fault jars dates of their own from this week:** Windows deletes files from the temporary folder when their date is more than 7 days old, even if they were made today. Jars dated three weeks back, so that no two looked alike to the server slots, were gone the same evening (76 of 87, as `SilentCleanup` and `StorageSense` ran), and the runs ended with "undefined is not a .jar". Files unpacked with their old dates are at risk too. (2026-12-23)
- **A new key of a data file needs two entries, and `verify.js` looks at neither:** the `world` list of `schemas/kinds.json` and a row that watches it. Anneal's `fuel` lacked the first and only GitHub's `suite.js check` said so, minutes on. That check needs every jar built; its static half takes a second: `node -e "const w=require('./tools/suite-world.js'),s=require('./tools/suite.js');console.log(w.worldProblems('suite',s.SUITE_IDS,'minecraft/kubejs/server_scripts/test_world/tests'))"`. (2026-12-24)
- **A mod's test commands exist only under a test switch, Heddle's or the mod's own:** three bare runs of Pollard's rows, copied from a pull request's list, ended at row 1 with "Incorrect argument for command", because `--jvm-prop heddle.test=true` was missing. `node tools/suite-rows.js <mod> --with <other mod>` passes it by itself. (2026-12-25)
- **Heddle's test switch is on in the author's own game, so nothing may change play by it alone:** Cotter's test side registered a gas engine of its own whenever `heddle.test` was on, and the pack's was refused (`script medium engine faetouched:gases refused: the Java engine cotter:test_engine answers`); its test data also made milk a gas, and Hand and Hearth's made every nautilus shell a can of water. On a bare server none of it showed. A command that somebody must type may hang on that switch. What works by itself (an engine, a data pack, a capability, a listener) hangs on a switch of the mod's own (`cotter.test`, `effluvia.test`), listed under `jvmProps`, or on a mark that only the rows give. (2026-12-25)
- **A control must fail for its own reason:** one of those three runs was the control and "failed as it should", at row 1 like the others. Read which row failed and what it says before counting it. (2026-12-25)
- **A rule that says "never" is worked out, not tried on a few seeds:** Anneal took a furnace if a key held down lost the metal in 8 random burns, and a test of 300 furnaces with one burn each agreed. A reviewer found accepted furnaces where 3 burns in 10 gave metal. A bound in a few lines replaced it, and the test now burns 20 charges in each. (2026-12-24)
- **`optionalFieldOf(key, default)` writes no key for the default value:** a row of Anneal's looked for `drift` in the save of a fire whose drift was 0, and could never have passed. Give such a test a value that is not the default. (2026-12-24)
- **NeoForge's stand-in player never rides:** `FakePlayer.startRiding` answers no to everything, so a row that mounts one tests nothing: let a subclass's `getVehicle` answer. Moved with `moveTo` it keeps its old foothold until `setOnGround(true)` is called again. (2026-12-25)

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
