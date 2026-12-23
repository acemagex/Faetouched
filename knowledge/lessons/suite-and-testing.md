---
title: "Lessons: Suite Builds & Headless Testing"
summary: "Path-scoped engineering traps for suite/ and fixes/ Java builds, JOML math bugs, mutant checks, and headless server runs."
kind: reference
status: active
updated: 2026-12-23
covers:
  - suite/**
  - fixes/**
  - tools/headless-test.js
  - tools/suite.js
relates_to:
  - knowledge/lessons/index.md
  - knowledge/guides/testing/headless-server.md
---

# Lessons: Suite Builds & Headless Testing

Loaded automatically when working on `suite/`, `fixes/`, `tools/headless-test.js`, or `tools/suite.js`.

## Java, JOML & Gradle Builds

- **JOML `1.10.5` `Quaterniond.rotationX` is buggy:** Minecraft 1.21.1's bundled JOML `1.10.5` computes a wrong rotation for `Quaterniond.rotationX(angle)` (a quarter turn became a half turn about `x+z`). Use `rotationAxis(angle, 1, 0, 0)` or `rotateX(angle)` (`Quaternionf.rotationX`, `Quaterniond.rotationY`, and `rotationZ` are unaffected). (2026-12-13)
- **Decompiled NeoForge source path:** Untracked decompiled game+NeoForge sources live in the main checkout once built (`suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`), not inside fresh `.tasks/` worktrees until Gradle runs there. Running vanilla classes standalone also requires `fastutil` on the classpath alongside Guava and DataFixerUpper. (2026-12-08, 2026-12-13)
- **Check that Gradle ran before saying tests pass:** `sh ./suite/gradlew ... | tail` on a machine with no JDK 21 on its path stopped with "Cannot find a Java installation" while the command ended with exit 0 (`tail`'s own), and the tests were reported as passed when none had run. Run Gradle through `node tools/suite.js` (it finds Prism's JDK 21) or set `JAVA_HOME` first, keep Gradle's own exit code, and count the results in `build/test-results/`. After a compile error that folder still holds the last run's passes. (2026-12-22)
- **Never build or run mutants beside an active server or open game:** Running Gradle in a worktree while its `--bare` server runs breaks jar reads (`not a zip file`); running builds/mutants while the author's Minecraft client is open competes for CPU/RAM and stalls the game. Check running Java processes (`tools/game-guard.js`) and sequence builds and server runs of one worktree. Build slots (`tools/headless-slots.js`) keep sessions within memory, not off the CPU: rows that time ticks still need the machine to themselves. (2026-12-12, 2026-12-16, 2026-12-22)
- **Source stamp & release ordering:** `suite.js`'s source stamp covers `suite/README.md` (edit it before `suite.js install` so jars stay current). Before bumping a suite mod version, check open task branches (`git show <branch>:suite/<mod>/gradle.properties`) to avoid version collisions. Never set `notInstalled` on a mod already active in-game (it recycles the installed jar). (2026-12-13)
- **Merge pack data + jar changes atomically:** Do not merge pack data referencing a new suite mod feature onto `main` until the matching suite jar can be installed immediately, or the live instance rejects the new data on next launch. (2026-12-16)
- **Cast the partial tick to `double` before adding it to the game time:** the game hands it out as a `float`, and in Java a `long` plus a `float` is a `float`, even when it is stored in a `double`. From 2^23 ticks (about 5 days of play) the drawing is no longer smooth, and from 2^24 the clock moves in steps of 2. A new test world never shows it. (2026-12-23)

## Headless Runs, Mutants & Fault Tests

- **Read every non-pass row in `report.md` beside `--extra-mod`:** Dropping a mod and supplying a newly built jar via `--extra-mod` puts that mod's IDs under `"From mods left out of this run (not checked)"` (status `look`, not `FAIL`), hiding missing `ignoreIds` / `modNames` entries in `tools/headless-test.json` until merged. Always register new suite IDs in both `tools/headless-test.d/<mod>.json` and `reference/dumps/extra-ids-<mod>.txt`. (2026-12-12, 2026-12-16)
- **Never install jars while headless slots are active or waiting:** a run lists the jars once it has its slot and then copies them, so a jar replaced in between fails it with `ENOENT`. Copies of the tool from before 2026-12-23 list them before they wait, so there a jar changed while the run is queued fails it too. Check `node tools/headless-test.js slots` (and running start times) before installing. (2026-12-12, 2026-12-13, 2026-12-23)
- **Taking the slots one by one to have the computer alone jams it:** on 2026-12-23 a quiet gap, a workshop client and a portals client each held part of the slots and waited for the rest, with every build and server queued behind them for 18 minutes. `node tools/headless-test.js whole` takes them all in one turn. A holder whose command line does not name `headless-test.js` also loses its locks to older copies of the tool. (2026-12-23)
- **A row that throws while it sets itself up must say FAIL:** a row that works through a list of steps says ok once the list is empty, so one whose setup threw before the first step was added passed without testing anything (the command only reports the exception, and the server goes on). Catch around the setup, and try it once with a setup that throws. A reviewer found it in a draft of Qualia's rows; `HoldRows` and `WatchRows` had it too. (2026-12-23)
- **Leave the tree alone while `suite.js world-faults` runs:** it copies `suite/` anew for every fault and every clean run, not once at the start, so an edit made in between lands in the next copy. A half-made edit to Heddle stopped a run at its second copy with compile errors, before any fault was judged. To run one group of faults alone, start their names with the same word and pass it to `--only`. (2026-12-22)
- **Re-run all downstream mutant suites after shared library changes:** Refactoring a shared library (`heddle`, `qualia`) can silently break mutant patch targets in downstream mods (`knack-mutants.js`, `stint-mutants.js`) without `suite.js check` noticing. Always rebuild clean jars after deliberate fault tests, and verify a faulted jar actually differs from the clean jar before accepting a fault check. (2026-12-12, 2026-12-13)
- `goalSelector.removeAllGoals` leaves the flags of running goals locked, so goals added after it never start: stop each running goal first. (2026-12-22)
- `EntityLeaveLevelEvent` can come with no join after it: let go of all a creature held when it leaves, and count on nothing later to do it. (2026-12-22)
- Way-finding (1.21.1): `createPath` gives a partial path for a goal it cannot reach, so ask `path.canReach()`; and it gives back the path the creature is on when it was last asked for the same goal, even if a mod has since laid another with `moveTo(Path)`: call `stop()` before asking anew (read in the source by a reviewer). (2026-12-22)
- A creature run by Instinct thinks every tenth tick with no player within 64 blocks: a server row that looks sooner needs a stand-in player near by, or it fails at a thing that works (row `box`). (2026-12-22)
- A stand-in player cannot be hurt for its first 60 ticks (`ServerPlayer.spawnInvulnerableTime`): a row about a blow waits those out, or a real blow fails and "it strikes nobody" passes for nothing (row `hit`). Its name holds 16 characters at most: a longer one passes on a bare server and throws in the pack, where a mod has it sent (row `box`). (2026-12-23)
- Plant a fault for each test before trusting it: some of Instinct's first tests passed with their rule taken out, because another check on the way hid it (`LineTest`'s low roof). (2026-12-22)
- `node tools/verify.js` passes with merge conflict markers in a Knowledge page: a script that merges must stop on `git diff --name-only --diff-filter=U`. (2026-12-22)
- **Isolate parallel test-world state & scope `where-said.js`:** Key shared test logs by record/scene so parallel test-world rows cannot mix output, and fence/drain dry-ground test pads against flat-world water. Remember `tools/where-said.js` scans `knowledge/` and rules only — also run `git grep` across `suite/` and `minecraft/kubejs/` on renames. (2026-12-13)
- **A run queued behind a "no client is open" wait starts in the gap between another session's runs:** Effluvia's queued full-pack server started that way between two Immersive Portals test clients. Ask the other session, or the one that started both, before queueing. (2026-12-22)
- **The test tier leaves Cloth Config out, and Immersive Portals 6.0.7 crashes at load without it** (`NoClassDefFoundError: me/shedaniel/autoconfig/ConfigData`): if the run needs no portals, add `--drop-mod immersive_portals_core`. (2026-12-22)
- **A `--bare` run with C2ME always fails two checks:** "No client code is touched" (C2ME's nested client mixins) and "Only the given mods are loaded" (it lists its nested mods). Judge such a run by its rows. (2026-12-22)
- **Inject a registry fault on more than one kind of entry:** `create_item_rescue` passed every fault on `create:chocolate_bucket`, an item with no block. A reviewer found that a repaired block item (`create:brown_toolbox`) left its block handing out air. Fault a plain item and a block item, and make one repair fail halfway. (2026-12-22)
- **Run a Gradle build in the background when other sessions are active:** it waits for a build slot for up to 60 minutes, and two foreground builds hit the 10-minute tool limit in that wait. (2026-12-23)
- **Java calls a diagnostic option nonexistent while it is locked:** `HotSpotDiagnosticMXBean.getVMOption("ReduceAllocationMerges")` throws "does not exist" on Java 25 without `-XX:+UnlockDiagnosticVMOptions`, so that answer does not show the option is missing. (2026-12-23)
- **Give each scripted client run a new world name:** opening an existing world from a script stopped at BetterX's `ConfirmFixScreen` until the time limit, and creating a world under a used name kept the old one's portals, so a "no portal" frame time was not one. To compare speed, put the player at fixed coordinates too: `spreadplayers` picks a random spot, and the drawn sections underground ranged from 383 to 675 with the same setting. Compare section counts first; frame times more than doubled between equal runs. (2026-12-22)
- **A scripted click must go through the mouse handler:** `KeyMapping.click` and `setDown(true)` on the use key did nothing to a Heddle part, because Heddle listens for the raw mouse event. Call `MouseHandler.onPress(window, button, action, 0)` by reflection, press and release, with the window hidden. (2026-12-23)
- **A `--test-world` run exits 0 when its tests fail:** `tools/headless-test.js` checks only that the run finished ("The console commands run: pass"), so M1, M2 and M3 were taken as passed on exit 0 while each had failed. Read the counts in `[testworld] run ... finished: 1 fail`, or `latest.json` in the collected folder; "skipped" counts as no pass either. (2026-12-23)
- **Test-world tests run at the same time:** `/leshy` and a test's clean-up reach 64 blocks, and M2 and M3 stood 32 apart, so each swept away the other's creatures and stands, and both failed at things that work. Lay the grounds of tests that act on what is near farther apart than they reach. (2026-12-23)
