---
title: "Lessons: Shipped Data, Saves & Test Switches"
summary: "Path-scoped traps with the data files a suite mod ships or reads, what it writes into a save, and the switches that turn its tests on."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/*/testing/**
  - suite/*/src/test/**
  - suite/*/src/main/java/**/test/**
  - tools/*-mutants.js
  - suite/*/src/main/resources/**
  - tools/id-check.js
relates_to:
  - knowledge/lessons/index.md
---

# Lessons: Shipped Data, Saves & Test Switches

Loaded automatically when working on a suite mod's data files or tests. How rows are written is in [Writing Server Rows](server-rows.md).

- **A file can pass its schema, the build and every unit test and still be refused as the server loads it:** Anneal's `quench.json` was committed with an optional `stint:trace`, which Stint's reader refused; only the server's log said so (`refused sequence anneal:quench`), and the row that failed spoke of a visit that never began. A mod that ships files for another suite mod reads them with that mod's own reader in a unit test (Anneal's `ShippedStintsTest`), and in a new row's first run look for `refused` in the console output. (2026-12-23)
- **A promise that another mod's rule keeps for you needs a check of your own:** Anneal's page said that nobody breaks the quench trough in the middle of a stroke, and it held only because Stint refused every such break. Stint then let whoever is at a station break it, and every row of Anneal's would have stayed green. When a page says that something can't happen, find what refuses it; if that is another mod, refuse it yourself too. (2026-12-23)
- **A new key of a data file needs two entries, and `verify.js` looks at neither:** the `world` list of `schemas/kinds.json` and a row that watches it. Anneal's `fuel` lacked the first and only GitHub's `suite.js check` said so, minutes on. That check needs every jar built; its static half takes a second: `node -e "const w=require('./tools/suite-world.js'),s=require('./tools/suite.js');console.log(w.worldProblems('suite',s.SUITE_IDS,'minecraft/kubejs/server_scripts/test_world/tests'))"`. (2026-12-24)
- **A mod's test commands exist only under a test switch, Heddle's or the mod's own:** three bare runs of Pollard's rows, copied from a pull request's list, ended at row 1 with "Incorrect argument for command", because `--jvm-prop heddle.test=true` was missing. `node tools/suite-rows.js <mod> --with <other mod>` passes it by itself. (2026-12-25)
- **Heddle's test switch is on in the author's own game, so nothing may change play by it alone:** Cotter's test side registered a gas engine of its own whenever `heddle.test` was on, and the pack's was refused (`script medium engine faetouched:gases refused: the Java engine cotter:test_engine answers`); its test data also made milk a gas, and Hand and Hearth's made every nautilus shell a can of water. On a bare server none of it showed. A command that somebody must type may hang on that switch. What works by itself (an engine, a data pack, a capability, a listener) hangs on a switch of the mod's own (`cotter.test`, `effluvia.test`), listed under `jvmProps`, or on a mark that only the rows give. (2026-12-25)
- **A test that writes another mod's file by hand shares the reader's mistake:** Heddle's reader of spell files looked for Photon's `enabled` in the object's data, and its unit test wrote it there; Photon keeps it one level down, under `_additional`, so a moment switched off in the editor would have played nothing without a word, while the test passed. A reviewer found it in Photon's source. Let the other mod save the sample, as the `player` scene of `prototypes/photon-effects` does, and copy its shape into the unit test. (2026-12-25)
- **`optionalFieldOf(key, default)` writes no key for the default value:** a row of Anneal's looked for `drift` in the save of a fire whose drift was 0, and could never have passed. Give such a test a value that is not the default. (2026-12-24)
- **Anything that keeps a loaded file's text for later needs a row in which that file breaks while it is in use:** Instinct goes on by what a refused file said before, but its tuning read the broken text, which threw out of the server's tick (a crash) and out of `/reload`. Keep the text that is in force. The rows for right values all passed; only a deep review saw it. A file name taken from an ID (`mod:path`) also throws in `Path.resolve` on Windows, and a one-letter namespace in the test hid that (`a:` is a drive). (2026-12-30)
- **Whole numbers in a list are saved as an int array, and `execute if data` never matches one with a plain list:** the marks of Anneal's plate, a codec's `listOf` of ints, stand in the save as `[I;3,2,2,0,0,0]`. A scene's check for `hits:[3,2,2]` stayed silent, though the half-done plate was right. Ask once with `/data get`, then write the whole array: it must be equal in form and in length. (2026-12-31)
- **Pack data that names a new suite mod fails `tools/id-check.js`** ("unknown or disabled namespace") while `reference/modlist.csv` does not list the mod: add its ID to our own mods in that tool. The data may then land before the jar only if it loads quietly without it: `neoforge:item_exists` in loot tables (`mod_loaded` also holds for an older jar that lacks the items), `"required": false` in tags, `Platform.isLoaded` in scripts (Haft and Helm, issue 122). (2026-12-23)
- **No server shows a missing word:** every row and unit test passed while a finished blade's tooltip read `quale.anneal.forging: 90%`, because Qualia names a quale by its ID and the language file had no such key. Anneal's `LangTest` compares every key the code and the shipped files ask for with `en_us.json`. (2026-12-23)
- **Pack data given with `--overlay` skips the server's ID check:** it reads the pack folder alone, so the garden's data passed so and failed once committed, on 32 names no registry holds. (2026-12-23)
- When a script's block entity moves to a mod under a new type name, its old saved record is dropped whole (`Skipping BlockEntity with id ...` in the log), and items may carry their data where the new code does not look. Fill every slot of the old block before the test, and use the old items in the new block. (2026-12-25)
