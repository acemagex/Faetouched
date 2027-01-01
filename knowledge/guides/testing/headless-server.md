---
title: Headless Server & Slots
summary: Running dedicated headless server checks via tools/headless-test.js, slot queuing, memory budgets, --bare, --test-world, hold, ID/recipe gates, and runtime traps.
kind: guide
status: active
updated: 2027-01-01
covers:
  - tools/headless-test.js
  - tools/build-in-slot.js
  - tools/headless-slots.js
  - tools/headless-test.json
relates_to:
  - knowledge/guides/testing/dev-loop-and-author-checks.md
  - knowledge/guides/testing/test-packs.md
  - knowledge/guides/testing/where-jobs-run.md
  - knowledge/guides/testing/while-the-author-plays.md
  - knowledge/lessons/suite-and-testing.md
---

# Headless Server & Slots

Worldgen, script load, ID/recipe integrity, and test-world suites run on a headless dedicated server via `tools/headless-test.js` (full flags at top of file). Never pass `--accept-eula` — the scratch server already holds the author's EULA acceptance. While the author's game is open nothing of ours starts (below); only `hold` is made to run beside it.

## Slots, Queuing & Memory Budget (`tools/headless-slots.js`)

- **Isolated folders & ports:** Three pack slots (`pack-1..3`, ports `25571..25573`) and three bare slots (`bare`, `bare-2` and `bare-3`, ports `25574`, `25576` and `25577`) each run in `<scratch>/slots/<slot>/server` so concurrent runs never collide. Check status with `node tools/headless-test.js slots`: its last two lines say whether a new pack run or build may start now, or what it would wait for. In a `whole` turn they name the holder and the time it ends at the latest; start nothing then, not even a light test that takes no slot. Scripts outside this repository read some words of `slots`; `tools/test-headless-whole.js` pins them. Cap concurrency with `slots --pack-slots <1-3>`.
- **Queueing:** Long waits: [lean line](waiting-in-line.md). `--wait <min>` (default 240, `whole` and `series` 900; `--no-wait` exits 2 immediately), no shell loops. Runs queue oldest-first until both a slot and memory are available ([some can stand behind](waiting-in-line.md#who-stands-behind)). The time the author's game is open does not count against the wait.
- **Giving up:** a wait that runs out ends with the line `GAVE UP: never ran, waited <n> min, <n> ahead` and exit code 75, so a script around it must pass that code on. `slots` shows when each waiting one gives up.
- **Memory rule:** Each server reserves `heap + 1.5 GB`, a bare one `heap + 0.75 GB` (`hold` reserves `heap + 2 GB`). A bare server's heap is 1 GB: if one logs `OutOfMemoryError`, give it `--memory 2`. Combined reserves stay under `RAM - 8 GB`, and a new server requires `reserve + 4 GB` free after accounting for growth of active servers.
- **Builds share the rule:** Every Gradle call of `tools/suite.js`, `tools/fixes.js` and the `*-mutants.js` tools takes one of three build slots, waiting up to 4 hours. A build counts as 2.5 GB and leaves 2 GB free, so it wants 4.5 GB. A mutant tool keeps its slot for 4 minutes of short builds, then queues again. Use `node tools/suite.js gradle :stint:test` for a single Gradle task: `gradlew` by hand takes no slot. Clones without the scratch folder (CI, contributors) take none either. A build gives way to an older server run that waits for memory which builds hold.
- **A build reads the folder once it has its slot:** `build` and `check` of both tools start afresh then (`tools/build-in-slot.js`), so source, stamp and rules are those of that moment, even after a merge during the wait. If one changes later, before they are done, they give no verdict (exit 2) and remove jars whose source moved: run it again. The mutant tools take one copy of `suite/` at the start.
- **Measured (2026-12-22):** a full `suite.js check` holds 2.2 to 3.0 GB at its peak (137 to 159 s); a full-pack server holds 3.3 GB at its peak and is up in 71 s; a bare server with the whole suite holds about 1.4 GB, with one mod 0.7 to 1.0 GB (both with a 2 GB heap).
- **Waiting is cheap:** a waiter that is behind another, finds every slot held, lacks free memory or sees a held `whole` turn lists the processes every 5 minutes only.
- **A holder that hangs:** when a run's or build's programs have used next to no processor time for 10 minutes, `slots` says `SEEMS TO HANG` in its first lines, and so do the waiters. If it is yours, look at it and end it; if not, tell its session. Never flagged: `hold`, a place, a whole turn (it has its `--minutes`). It shows 10 minutes after the first full look at the earliest.
- **Never wait in a slot for a `whole` turn to end:** it waits for that slot. `slots` then tells it `A WHOLE TURN WAITS FOR YOU`, and names whoever is `PAST ITS TIME`.
- **Time limits:** each Gradle call in a build slot is ended with all it started after 60 minutes, a piece of a mutant set after 15 (`withBuildSlot`, `minutes`). A mutant ended so counts as `MISSED` with "it ran past its time limit", never as caught. A script of your own gets this through `withBuildSlot`: pass its marks on to Gradle. Without Gradle, all that the call started is ended.
- **From a task worktree:** Pass `--pack <worktree> --mods <main-repo>/minecraft/mods` (or run the worktree's copy of `headless-test.js` with `--mods`).

## While the Author Plays

Nothing of ours starts while the author's Minecraft is open, nor for 5 minutes after; what runs already stops or finishes within minutes. Another heavy game does nothing until the author has chosen. Rules, exceptions and the switch: [While the Author Plays](while-the-author-plays.md).

## Many Short Runs (`headless-test.js series`)

For a set of short bare runs, such as planted faults: each run alone would wait behind every whole turn queued before it, and a series waits once.

`node tools/headless-test.js series --what "<why>" --minutes <n> -- <command>`

- Every `run --bare` that the command starts uses the series' one bare slot, one after another, without queueing. Two at the same moment take turns.
- **Limits:** 30 minutes, and two series at once over all sessions, so single runs always have a bare slot. When the time is up the command goes on: the run in progress finishes, later ones queue one by one. So give one series as many runs as fit.
- **Build the jars first.** A Gradle call inside a series queues for a build slot while the series' minutes run.
- **It gives way to a `whole` turn:** when only series keep a turn waiting, each lets its slot go before its next run and goes on after the turn. A run in it can so wait through a whole turn (its `--wait` doesn't count that), so give your own script no short time limit per run. A waiting series goes before a turn only if it queued first.
- `--memory <GB>` books a larger heap for its runs (default 1).
- When the author's game opens, the run in progress starts again after it has closed, and the minutes stand still.
- Runs of a checkout without this command, started inside a series, queue as before. Test: `node tools/test-headless-series.js`.

## The Whole Computer and Places

A timed run, a scripted client or a quiet gap needs a turn in which nothing else runs (`whole`), and a program that isn't ours can be given one slot (`place`): [The Whole Computer & Places](whole-computer.md).

## What a Run Copies (and Pinning Rules)

- **Copied fresh per run:** `config`, `defaultconfigs`, `kubejs`, `datapacks`, `patchouli_books`, `moonlight-global-datapacks`, `trees`, and `create_machine/`, `multiblock/` and `predicate/` of `ldlib2/assets/mbd2/` (applied last: `--overlay <dir>`). Only what `main` holds comes along, so **a machine that is still behind a gate is in the game and not on the server**, and a client of the game counts its blocks as missing: hand over the game's own `ldlib2/assets/mbd2` as the overlay.
- **HEAD-pinned by default:** Modified or deleted tracked files run at their `HEAD` version (listed under `Pinned to HEAD` in `report.md`); untracked/added files copy as-is. Pass `--use-working <comma-list>` to include specific uncommitted files/folders (including deletions), or `--working-tree` to copy all working changes. Edit no pack file until the whole batch has ended: each run copies the pack anew.

## Core Modes & Options

**One run per question:** put every command the question needs into one commands file. A second run waits, starts and makes its world again.

| Flag / Command | Purpose |
|---|---|
| `--tier full \| test \| light` | Mod subset. **Always use `--tier full` for worldgen** — `test` drops C2ME (2–2.5× slower generation and shifts surface biome shares by ~9.64 points) and drops Paxi (hiding `config/paxi/datapacks/`). Use `test` / `light` for script/recipe/ID checks. |
| `--bare` | Loads only NeoForge + named jars in the `bare` slot (`1 GB` heap); used by `node tools/suite.js server` to prove standalone suite mods load with only declared dependencies. |
| `--test-world <ids\|all>` | Injects `faetouched:testlab` dimension, runs `/testworld start <ids>`, and waits for completion. Brings the stand-in player by itself (`--jvm-prop cantrip.standin=false`: none), and names what was skipped for want of one. Combine with `--flat`, `--extra-mod <jar>`, `--use-working`, and `--collect-dir <dir>` (keeps `latest.json`). **Always read the `finished: N pass, M error` summary line** — exit code `0` alone does not guarantee every row passed. |
| `--drop-mod <id>` / `--jvm-prop k=v` / `--min-memory <GB>` | A/B mod testing and heap pinning (repeatable). Note dedicated-server mode differences (e.g., Unium requires `--jvm-prop unium.leadOnServer=false` to mirror single-player chunk scheduling beside C2ME). |
| `hold` / `stop` | Starts a persistent `full`-tier server (`127.0.0.1:25565`, flat, peaceful, survival, auto-op on localhost login) alongside the game client for manual multiplayer/client checks. Restores `holdKeep` jars in `tools/headless-test.json` (e.g., Photon) so NeoForge channel handshakes succeed. |
| Quick surface check | `/biome share 20000` (~130 s, 97,969 samples) catches surface regressions after cave/underground changes (compare only with a baseline of the same radius, seed and tier; keep 50,000 radius for final biome distribution decisions). Generation timing varies ±25 s per run — only benchmark heavy changes and run twice. |

## Built-In ID & Recipe Checks

- **ID check:** Validates every quoted `namespace:path` in `kubejs/` and `datapacks/` against server registries, and checks template-pool `location` targets against `data/<ns>/structure/<path>.nbt`.
  - A name that no registry holds, or only behind a gate, gets `# held by nothing: <what it is>` behind it in its `extra-ids` file; `tools/id-check.js` asks for that [at every commit](../../maintainer/knowledge-tools.md). Older ones stand under `ignoreIds` in `tools/headless-test.d/<mod or system>.json`, which counts the same.
  - A suite mod's own names (e.g., Cantrip's effect pieces) go under `modNames` there (`tools/test-headless-test.js` checks its source); a part the pack writes for it counts by its file.
- **Recipe check:** Verifies every explicit `.id('...')` in KubeJS scripts (excluding `server_scripts/test_world/tests/`). A script behind a gate (a file under `minecraft/local/` listed in `GATES` of `tools/headless-test.js`) is excluded while its gate is absent and checked when an `--overlay` brings it. The same holds for the recipes of the last export of the author's game, which may have run with a gate open. A new gate goes into that list, or every plain run counts its recipes as missing.
- **Fail-on rule:** Any `--commands` entry whose `waitFor` matches `FAIL` must also include `FAIL` in `failOn`. Lines matching `[<mod>-test] ... FAIL` fail runs automatically.

## Known Runtime & Test Traps

- **Late entities beside C2ME:** a chunk just loaded or forced starts ticking its entities up to about 2 seconds late, also in a run that is alone ([why](../../technical/mods/performance/c2me.md)). A second server or `world-faults` beside it makes that worse, so run a full-pack server alone, and rerun it alone before treating such a failure as the change's. A row that spawns entities on a chunk it forced waits on `ServerLevel.isPositionEntityTicking`; every row waits on a real condition (`Row.until`) with a wall-clock cap, never a fixed number of ticks.
- **Chunk-unload shutdown hang:** Stopping a server immediately after unforcing newly generated chunks can spin indefinitely in `ChunkMap.processUnloads` (`did not stop within 3 minutes`). Wait ~100 ticks after releasing forced chunks before ending the test.
- **Slow tick-rate tests require Faetouched Fixes:** Without `citadel_tick_rate` (`fixes/`, included in `test` and `full` tiers), Citadel resets `/tick rate` back to `20` every tick. Verify with `--test-world F1`.
- **Parallel test-world rows:** `--test-world` starts listed tests simultaneously. Tests mutating global state (tick rate, shared logs) must run alone; dependent tests must wait for prerequisites; commands executed via `runCommandSilent` inside a command handler run *after* the outer command returns in 1.21 (`scheduleInTicks` across ticks).
- **No gas in a test's first tick:** Effluvia takes gas only where blocks tick (`ServerLevel` `isPositionTicking`), and a test-world test starts as soon as its chunk is loaded, which is sooner. Every gas put out then is refused, and nothing says so: flax fouled in the vat of `TX1`. Ask `HeddleApi.medium().simulating(level, pos)` first, or put such rows last.
- **Transient startup failures:** `ENOENT` on a jar during copy (concurrent mod install), rare vanilla `GameRules` OOM or, on the world's first tick, a `GameRules.getRule(...)` that is null (2026-12-31, cause unknown), or Moonlight `DispenserHelper` parallel-load race — inspect the error and rerun before blaming code.
- **Client-process detection:** `hold` and `tools/game-guard.js` take any Java process whose command line contains the pack path (excluding Gradle and anything under `.claude/worktrees/` or `.tasks/`) for the game: wait for stray Java probes to exit.
- **`suite.js` `--java` trap:** Do not pass a JDK *directory* to `suite.js server` or `world-faults` (`headless-test.js` expects an executable `bin/java.exe` or auto-detection).
- **Fluid & sky-light tests:** Wall fluid sources on three sides (fluids flow only toward drops within 4 blocks for water / 2 for lava). Wait 1–2 ticks after `/time set` before reading sky darkening.
- **NeoForge attachments & Java 25 Rhino reflection:** Attachments save only after `getData()` has initialized them (`getExistingDataOrNull()` creates nothing). On Java 25, Rhino throws uncaught `Type T not present` when KubeJS reads a Sparkweave-mixed `DeferredHolder` — expose those references via Java helper methods instead.
- **Compile-broken mutants:** A mutant reported `MISSED` with `"no test failed, Gradle exit 1"` failed to compile — inspect its compiler error before assuming missing test coverage.

## Sources

- Archived v1 snapshot: [testing-loop.md](../../archive/v1-snapshots/playbooks/testing-loop.md).
