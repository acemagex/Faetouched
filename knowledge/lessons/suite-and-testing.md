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

## Headless Runs, Mutants & Fault Tests

- **Read every non-pass row in `report.md` beside `--extra-mod`:** Dropping a mod and supplying a newly built jar via `--extra-mod` puts that mod's IDs under `"From mods left out of this run (not checked)"` (status `look`, not `FAIL`), hiding missing `ignoreIds` / `modNames` entries in `tools/headless-test.json` until merged. Always register new suite IDs in both `tools/headless-test.d/<mod>.json` and `reference/dumps/extra-ids-<mod>.txt`. (2026-12-12, 2026-12-16)
- **Never install jars while headless slots are active or waiting:** `headless-test.js` snapshots jar names before waiting for a slot and copies them after; replacing a jar mid-wait fails queued runs with `ENOENT`. Check `node tools/headless-test.js slots` (and running start times) before installing. (2026-12-12, 2026-12-13)
- **Re-run all downstream mutant suites after shared library changes:** Refactoring a shared library (`heddle`, `qualia`) can silently break mutant patch targets in downstream mods (`knack-mutants.js`, `stint-mutants.js`) without `suite.js check` noticing. Always rebuild clean jars after deliberate fault tests, and verify a faulted jar actually differs from the clean jar before accepting a fault check. (2026-12-12, 2026-12-13)
- **Isolate parallel test-world state & scope `where-said.js`:** Key shared test logs by record/scene so parallel test-world rows cannot mix output, and fence/drain dry-ground test pads against flat-world water. Remember `tools/where-said.js` scans `knowledge/` and rules only — also run `git grep` across `suite/` and `minecraft/kubejs/` on renames. (2026-12-13)
- **A run queued behind a "no client is open" wait starts in the gap between another session's runs:** Effluvia's queued full-pack server started that way between two Immersive Portals test clients. Ask the other session, or the one that started both, before queueing. (2026-12-22)
- **The test tier leaves Cloth Config out, and Immersive Portals 6.0.7 crashes at load without it** (`NoClassDefFoundError: me/shedaniel/autoconfig/ConfigData`): if the run needs no portals, add `--drop-mod immersive_portals_core`. (2026-12-22)
- **A `--bare` run with C2ME always fails two checks:** "No client code is touched" (C2ME's nested client mixins) and "Only the given mods are loaded" (it lists its nested mods). Judge such a run by its rows. (2026-12-22)
- **Give each scripted client run a new world name:** opening an existing world from a script stopped at BetterX's `ConfirmFixScreen` until the time limit, and creating a world under a used name kept the old one's portals, so a "no portal" frame time was not one. To compare speed, put the player at fixed coordinates too: `spreadplayers` picks a random spot, and the drawn sections underground ranged from 383 to 675 with the same setting. Compare section counts first; frame times more than doubled between equal runs. (2026-12-22)
- **Pack data that names a new suite mod fails `tools/id-check.js`** ("unknown or disabled namespace") while `reference/modlist.csv` does not list the mod: add its ID to our own mods in that tool. The data may then land before the jar only if it loads quietly without it: `neoforge:item_exists` in loot tables (`mod_loaded` also holds for an older jar that lacks the items), `"required": false` in tags, `Platform.isLoaded` in scripts (Haft and Helm, issue 122). (2026-12-23)
- **`node tools/suite.js world-faults` copies only `suite/`:** a mod whose tests read files outside it fails every mod's fault run at the build (Effluvia reads `prototypes/gases/traces/data`: "specifies directory ... which doesn't exist"). Until the runner copies them, set `TEMP` and `TMP` to a folder of your own that holds `prototypes/gases/traces/`, since the copy is made beside it. (2026-12-23)
- **A scripted click must go through the mouse handler:** `KeyMapping.click` and `setDown(true)` on the use key did nothing to a Heddle part, because Heddle listens for the raw mouse event. Call `MouseHandler.onPress(window, button, action, 0)` by reflection, press and release, with the window hidden. (2026-12-23)
