---
title: "Lessons: Server Rows & Shipped Data"
summary: "Path-scoped traps for the suite mods' own tests: rows on a bare server, planted faults and shipped data files."
kind: reference
status: active
updated: 2026-12-26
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

# Lessons: Server Rows & Shipped Data

Loaded automatically when working on a suite mod's tests. Builds, the slot queue and full-pack runs are in [Suite & Headless Testing](suite-and-testing.md), scripted clients in [Test Clients & Installs](test-clients.md).

## Rows & Planted Faults

Which rows get a planted fault, and when full sets run: [How Much Is Tested](../guides/testing/how-much-is-tested.md).

- **Give every wait in a test a limit:** one of Anneal's tests waited with a bare `while` for a piece to burn; it cooled first, and the process ran on in a shared build slot with no failure to read. Wait through a helper that fails after a number of ticks and says what it waited for (`Forge.until`). (2026-12-23)
- **Test the first entry of a list too:** straw was the lowest step of Anneal's temper quale, and Qualia never stores or shows a quale's lowest value, so a blade tempered to straw showed no temper. The row checked bronze, the second step, and passed; a client's tooltip showed it. Give a quale of levels a lowest step that means "none". (2026-12-23)
- **A file can pass its schema, the build and every unit test and still be refused as the server loads it:** Anneal's `quench.json` was committed with an optional `stint:trace`, which Stint's reader refused; only the server's log said so (`refused sequence anneal:quench`), and the row that failed spoke of a visit that never began. A mod that ships files for another suite mod reads them with that mod's own reader in a unit test (Anneal's `ShippedStintsTest`), and in a new row's first run look for `refused` in the console output. (2026-12-23)
- **A place for clicks laid over a block takes that block's other gestures too:** Stint's line on the side of Anneal's trough also took the sneaking click that lifts the piece out, and began the plunge instead. The rows tried the block and the line apart, so none showed it. List what the block does with each button, sneaking and not, and give each a row. (2026-12-23)
- **A promise that another mod's rule keeps for you needs a check of your own:** Anneal's page said that nobody breaks the quench trough in the middle of a stroke, and it held only because Stint refused every such break. Stint then let whoever is at a station break it, and every row of Anneal's would have stayed green. When a page says that something can't happen, find what refuses it; if that is another mod, refuse it yourself too. (2026-12-23)
- **A new row can take older faults:** a bare run ends at its first failed row, so a broad row put early stops faults that belong to later ones (Stint's stroke rows would have stopped four). Go through the older faults whenever you add a row. (2026-12-23)
- **A planted fault that only an optional mod can show never bites:** `suite.js world-faults` runs a mod with what it requires and nothing else, and a row that skips a check when that mod is missing says ok. One of Anneal's faults changed the Temper a finished blade carries, which Qualia alone stores, and all 30 rows passed. Prove such a rule with a unit test that reads the shipped file, and plant the fault in `tools/<mod>-mutants.js`. (2026-12-24)
- **A planted fault that no test catches means a weak test or code that does nothing:** find out which before a test is written round it. A count of unread chunks in Instinct's `Journey` guarded what its `Follower` cuts already, and is gone again. (2026-12-26)
- **Give fault jars dates of their own from this week:** Windows deletes files from the temporary folder when their date is more than 7 days old, even if they were made today. Jars dated three weeks back, so that no two looked alike to the server slots, were gone the same evening (76 of 87, as `SilentCleanup` and `StorageSense` ran), and the runs ended with "undefined is not a .jar". Files unpacked with their old dates are at risk too. (2026-12-23)
- **A new key of a data file needs two entries, and `verify.js` looks at neither:** the `world` list of `schemas/kinds.json` and a row that watches it. Anneal's `fuel` lacked the first and only GitHub's `suite.js check` said so, minutes on. That check needs every jar built; its static half takes a second: `node -e "const w=require('./tools/suite-world.js'),s=require('./tools/suite.js');console.log(w.worldProblems('suite',s.SUITE_IDS,'minecraft/kubejs/server_scripts/test_world/tests'))"`. (2026-12-24)
- **A mod's test commands exist only under a test switch, Heddle's or the mod's own:** three bare runs of Pollard's rows, copied from a pull request's list, ended at row 1 with "Incorrect argument for command", because `--jvm-prop heddle.test=true` was missing. `node tools/suite-rows.js <mod> --with <other mod>` passes it by itself. (2026-12-25)
- **Heddle's test switch is on in the author's own game, so nothing may change play by it alone:** Cotter's test side registered a gas engine of its own whenever `heddle.test` was on, and the pack's was refused (`script medium engine faetouched:gases refused: the Java engine cotter:test_engine answers`); its test data also made milk a gas, and Hand and Hearth's made every nautilus shell a can of water. On a bare server none of it showed. A command that somebody must type may hang on that switch. What works by itself (an engine, a data pack, a capability, a listener) hangs on a switch of the mod's own (`cotter.test`, `effluvia.test`), listed under `jvmProps`, or on a mark that only the rows give. (2026-12-25)
- **A test that writes another mod's file by hand shares the reader's mistake:** Heddle's reader of spell files looked for Photon's `enabled` in the object's data, and its unit test wrote it there; Photon keeps it one level down, under `_additional`, so a moment switched off in the editor would have played nothing without a word, while the test passed. A reviewer found it in Photon's source. Let the other mod save the sample, as the `player` scene of `prototypes/photon-effects` does, and copy its shape into the unit test. (2026-12-25)
- **A control must fail for its own reason:** one of those three runs was the control and "failed as it should", at row 1 like the others. Read which row failed and what it says before counting it. (2026-12-25)
- **A rule that says "never" is worked out, not tried on a few seeds:** Anneal took a furnace if a key held down lost the metal in 8 random burns, and a test of 300 furnaces with one burn each agreed. A reviewer found accepted furnaces where 3 burns in 10 gave metal. A bound in a few lines replaced it, and the test now burns 20 charges in each. (2026-12-24)
- **`optionalFieldOf(key, default)` writes no key for the default value:** a row of Anneal's looked for `drift` in the save of a fire whose drift was 0, and could never have passed. Give such a test a value that is not the default. (2026-12-24)
- **NeoForge's stand-in player never rides:** `FakePlayer.startRiding` answers no to everything, so a row that mounts one tests nothing: let a subclass's `getVehicle` answer. Moved with `moveTo` it keeps its old foothold until `setOnGround(true)` is called again. (2026-12-25)
- **A row that hands the server a finished message skips every check the player's game makes on it:** Knack 0.2.0 dropped every activation, since its note was over Heddle's size limit, while its rows passed with notes built by hand. Build the message with the mod's own code, run the client's check in the row, and name each path that only a real game runs as the first thing to try there. (2026-12-10)
- **A server stopped while it still makes land hangs for ever:** `ChunkMap.scheduleUnload` puts a chunk that is still being generated back into the queue that the same loop empties, and only that thread could finish it. Dwindle's tiny-block rows end in the tick they begin in, on far plots, and 3 of 4 runs were killed after 3 minutes ("did not stop within 3 minutes") though every row had passed. A row that is done at once waits 60 ticks before its ok; 8 of 8 stopped cleanly since. A thread dump showed it (`jstack` of the server's process). (2026-12-30)
- **A step that failed in a client is worked out in numbers before the next turn:** Dwindle's climb to a loft failed three times. After the first the scene was "mended", after the second the ladder was made longer, and only after the third a short sum showed the cause: 0.51 blocks to the floor's edge, and small hands hold on for 0.3. A row that plays the climb tick by tick with the mod's own numbers takes a minute, a client a turn of the whole computer. (2026-12-30)
- **Far from the spawn a row can't look for entities:** `getEntitiesOfClass` finds none in a chunk that is only loaded for the moment, so an item that did fall counted as lost. Force the chunk, or count `EntityJoinLevelEvent` while the thing happens. (2026-12-30)
- **A new command needs a row that types the command:** the showcase's eight tests each built their own rig, and nothing ran `/testworld showcase` itself. (2026-12-08)
