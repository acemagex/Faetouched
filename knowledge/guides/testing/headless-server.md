---
title: Headless Server & Slots
summary: Running dedicated headless server checks via tools/headless-test.js, slot queuing, memory budgets, --bare, --test-world, hold, ID/recipe gates, and runtime traps.
kind: guide
status: active
updated: 2026-12-23
covers:
  - tools/headless-test.js
  - tools/headless-slots.js
  - tools/game-pause.js
  - tools/headless-test.json
relates_to:
  - knowledge/guides/testing/dev-loop-and-author-checks.md
  - knowledge/guides/testing/test-packs.md
  - knowledge/lessons/suite-and-testing.md
---

# Headless Server & Slots

Worldgen, script load, ID/recipe integrity, and test-world suites run on a headless dedicated server via `tools/headless-test.js` (full flags at top of file). Never pass `--accept-eula` — the scratch server already holds the author's EULA acceptance. While the author's game is open nothing of ours starts (below); only `hold` is made to run beside it.

## Slots, Queuing & Memory Budget (`tools/headless-slots.js`)

- **Isolated folders & ports:** Three pack slots (`pack-1..3`, ports `25571..25573`) and three bare slots (`bare`, `bare-2` and `bare-3`, ports `25574`, `25576` and `25577`) each run in `<scratch>/slots/<slot>/server` so concurrent runs never collide. Check status with `node tools/headless-test.js slots`; cap concurrency with `slots --pack-slots <1-3>`.
- **Queueing:** Use `--wait <min>` (default 240; `--no-wait` exits 2 immediately) rather than custom shell polling loops. Runs queue oldest-first until both a slot and memory are available. The time the author's game is open does not count against the wait.
- **Memory rule:** Each server reserves `heap + 1.5 GB`, a bare one `heap + 0.75 GB` (`hold` reserves `heap + 2 GB`). A bare server's heap is 1 GB: if one logs `OutOfMemoryError`, give it `--memory 2`. Combined reserves stay under `RAM - 8 GB`, and a new server requires `reserve + 4 GB` free after accounting for growth of active servers.
- **Builds share the rule:** Every Gradle call of `tools/suite.js`, `tools/fixes.js` and the `*-mutants.js` tools takes one of three build slots, waiting up to 4 hours. A build counts as 2.5 GB and leaves 2 GB free, so it wants 4.5 GB. A mutant tool keeps its slot for 4 minutes of short builds, then queues again. Use `node tools/suite.js gradle :stint:test` for a single Gradle task: `gradlew` by hand takes no slot. Clones without the scratch folder (CI, contributors) take none either. A build gives way to an older server run that waits for memory which builds hold.
- **Measured (2026-12-22):** a full `suite.js check` holds 2.2 to 3.0 GB at its peak (137 to 159 s); a full-pack server holds 3.3 GB at its peak and is up in 71 s; a bare server with the whole suite holds about 1.4 GB, with one mod 0.7 to 1.0 GB (both with a 2 GB heap).
- **Waiting is cheap:** a waiter that is behind another, finds every slot held, lacks free memory or sees a held `whole` turn lists the processes every 5 minutes only. Copies of the tool from before 2026-12-23 do so every 5 seconds, and 20 of them cost about 2 processors: merge `main` into such a branch.
- **From a task worktree:** Pass `--pack <worktree> --mods <main-repo>/minecraft/mods` (or run the worktree's copy of `headless-test.js` with `--mods`).

## While the Author Plays (`tools/game-pause.js`)

From about 4 busy processor threads beside the game, new land begins to hitch; at 8 it hitches some 240 times a minute (measured 2026-12-23). So everything of ours stands still while the author's game is open, and for 5 minutes after it closes, in case it is started again. `slots` says so in its first line.

- **Nothing new starts:** no run, build, place or whole turn. The line keeps its order.
- **What runs already:** a build finishes (2 to 3 minutes). A mutant or fault set stops before its next piece, gives its slot back, and goes on by itself at its old place in the line. A server run has 2 minutes; then the tool ends its own server and makes the whole run again after the game, since a run gives no verdict before its end. A whole turn has 2 minutes too, then it ends with exit 1.
- **A long script of small pieces** calls `await whileGame()` from `tools/whole-run.js` before each, and passes `pauses: true` to `runInTurn` (`whole --pauses`): it keeps its turn, whose clock stands still. The gas control does. A `hold` finds no slot during such a turn: end the turn with its stop file.
- **The author's game** is a Minecraft client that Prism started: `javaw.exe`, or Prism's launcher class in the command line. Start a hidden test client with `java.exe` and it never counts.
- **Beside the game:** `hold` and `--allow-client`, ahead of the line. For anything else set `FAETOUCHED_BESIDE_GAME` to the reason, only at the author's word.
- **Cost:** the waiters ask whether the game's process still lives, which is free, and one of them lists the processes every 5 minutes. Running work looks for a new `javaw.exe` once in 10 seconds, for all tools together.
- **Not covered:** a program in a `place`, a `gradlew` started by hand, and copies of the tool from before this, so merge `main` into older branches. Tests: `node tools/test-game-pause.js`.

## The Whole Computer (`headless-test.js whole`)

Work that must run with nothing beside it (a timed run, a scripted client, a quiet gap) takes every slot in one turn:

`node tools/headless-test.js whole --what "<why>" --minutes <n> [--wait <min>|--no-wait] [-- <command>]`

- **Order:** one taker collects at a time, oldest first. Runs and builds that queued before it, or were waiting when the last whole turn ended, go first, so two turns never pass the same waiting run. The exception is a run that has lacked memory for 3 minutes even counting all that servers and builds hold. Running ones finish; later ones wait.
- **Output:** one line, `WHOLE COMPUTER HELD since ...`, once it holds everything, and one, `WHOLE COMPUTER LET GO ...`, at the end. All nine locks carry that same time.
- **It ends** with its command, after `--minutes` (at most 120), on Ctrl+C, or when the file `<scratch>/slots/whole-<pid>.stop` appears. All but the first also end the command and what it started, except a program cut loose with `start`. If the holder is killed, its slots are free at once, but its command may run on. Everything else waits meanwhile, so keep turns short.
- **From a script:** `tools/whole-run.js` starts a script again inside a turn and tells "nothing ran" (exit 3) and "no verdict" (exit 4) from a result. The gas control uses it for more than 40 mutants. Heavy runs need no approval (the author, 2026-12-23). Tests: `node tools/test-whole-run.js`.
- **Inside the turn,** the command's own `headless-test.js run`, `--bare` runs and builds work in the turn's slots, and keep them if they outlive it. A copy of the tool from before 2026-12-23 can't: its runs would wait for the very turn they are in, so merge `main` into that branch first.
- **A `hold`:** it waits while one is up, and holds nothing and nobody up meanwhile. A `gradlew` started by hand is not seen, nor a build by a copy of the tool from before 2026-12-22 (it takes no slot).
- **A hidden client plays no sound:** set `soundCategory_master:0.0` in the copy's `options.txt`, never in the author's own (on 2026-12-23 they heard a client whose settings were copied from theirs). `whole` can't check this, since it doesn't see what its command starts: the script that starts the client refuses a copy that isn't muted, unless the run says why it needs sound.
- **Scripts:** start the script after `--`. Taking slots one by one jams, so a process that holds a slot can't wait for another. `acquireAll` in the module works only inside `headless-test.js`, because older copies of the tool remove the locks of any other program.

## GitHub's Side of a Run (`tools/github-twin.js`)

The same job for the same commit runs here and on GitHub, and the tool compares the two by name. This PC's result alone decides; nothing here is left out for it, and no pull request needs it.

1. `node tools/github-twin.js start anneal-mutants` starts GitHub's side: a clean checkout, its commit pushed.
2. `node tools/github-twin.js local anneal-mutants` runs this PC's side and logs it.
3. `node tools/github-twin.js compare anneal-mutants` names every verdict that differs (exit 0: none, 1: some, 3: a side isn't done). `pairs` counts the comparisons per job.

- **Limits:** at most 8 of these runs at once over all sessions, one per commit and job, none while a pull request's checks wait for a runner, 60 minutes each. A new start on the same branch cancels the older one. No schedule.
- **Never there:** the full pack, clients, timings, secrets, and Minecraft's own files in a log, an artifact or the cache.
- **A new job** needs a line in `JOBS` and one in `.github/workflows/twin.yml` (the test compares them): `node tools/test-github-twin.js`.

## A Place for Another Program (`headless-test.js place`)

`node tools/headless-test.js place --what "<why>" --minutes <n> --memory <GB> [--wait <min>|--no-wait]` keeps one pack slot for a program that isn't ours, and starts nothing.

- It queues like a run. Builds and servers go on in the other slots as memory allows; a `whole` turn, and so a scripted client, waits for it to end. It never begins while a Minecraft client runs, the author's included.
- It prints `PLACE HELD since ...` and `PLACE LET GO ...`, and ends after `--minutes` (at most 120), on Ctrl+C or at `<scratch>/slots/place-<pid>.stop`. It does not end the other program.
- `--memory` is all that program may use. It counts in full throughout, so what the program already uses counts twice: give no more than it needs, and take the place before starting it.

## What a Run Copies (and Pinning Rules)

- **Copied fresh per run:** `config`, `defaultconfigs`, `kubejs`, `datapacks`, `patchouli_books`, `moonlight-global-datapacks`, `trees`, and `ldlib2/assets/mbd2/create_machine/` (applied last: `--overlay <dir>`).
- **HEAD-pinned by default:** Modified or deleted tracked files run at their `HEAD` version (listed under `Pinned to HEAD` in `report.md`); untracked/added files copy as-is. Pass `--use-working <comma-list>` to include specific uncommitted files/folders (including deletions), or `--working-tree` to copy all working changes. Do not edit pack files while a batch is copying.

## Core Modes & Options

| Flag / Command | Purpose |
|---|---|
| `--tier full \| test \| light` | Mod subset. **Always use `--tier full` for worldgen** — `test` drops C2ME (2–2.5× slower generation and shifts surface biome shares by ~9.64 points) and drops Paxi (hiding `config/paxi/datapacks/`). Use `test` / `light` for script/recipe/ID checks. |
| `--bare` | Loads only NeoForge + named jars in the `bare` slot (`1 GB` heap); used by `node tools/suite.js server` to prove standalone suite mods load with only declared dependencies. |
| `--test-world <ids\|all>` | Injects `faetouched:testlab` dimension, runs `/testworld start <ids>`, and waits for completion. Combine with `--flat`, `--extra-mod <jar>`, `--use-working`, and `--collect-dir <dir>` (keeps `latest.json`). **Always read the `finished: N pass, M error` summary line** — exit code `0` alone does not guarantee every row passed. |
| `--drop-mod <id>` / `--jvm-prop k=v` / `--min-memory <GB>` | A/B mod testing and heap pinning (repeatable). Note dedicated-server mode differences (e.g., Unium requires `--jvm-prop unium.leadOnServer=false` to mirror single-player chunk scheduling beside C2ME). Give `--drop-mod <id>` with every `--extra-mod` of a suite mod that `reference/modlist.csv` lists: a jar of a name the pack holds is refused, and only after the run has waited for its slot (2026-12-23). |
| `hold` / `stop` | Starts a persistent `full`-tier server (`127.0.0.1:25565`, flat, peaceful, survival, auto-op on localhost login) alongside the game client for manual multiplayer/client checks. Restores `holdKeep` jars in `tools/headless-test.json` (e.g., Photon) so NeoForge channel handshakes succeed. |
| Quick surface check | `/biome share 20000` (~130 s, 97,969 samples) catches surface regressions after cave/underground changes (compare only against a 20,000-radius baseline; reserve 50,000 radius for final biome distribution decisions). Generation timing varies ±25 s per run — only benchmark heavy changes and run twice. |

## Built-In ID & Recipe Checks

- **ID check:** Validates every quoted `namespace:path` in `kubejs/` and `datapacks/` against server registries, and checks template-pool `location` targets against `data/<ns>/structure/<path>.nbt`.
  - Non-registry or gated strings go under `ignoreIds` in `tools/headless-test.d/<mod or system>.json` (with explanation). Each mod or pack system has its own file, read together with `tools/headless-test.json`.
  - Custom suite data-file names (e.g., Cantrip effect pieces, stats, events) go under `modNames` in the same file (cross-checked against mod source by `tools/test-headless-test.js`).
- **Recipe check:** Verifies every explicit `.id('...')` in KubeJS scripts (excluding `server_scripts/test_world/tests/`). Scripts gated on `local/suite-test.json` are excluded when the gate is absent and checked when present via `--overlay`.
- **Fail-on rule:** Any `--commands` entry whose `waitFor` matches `FAIL` must also include `FAIL` in `failOn`. Lines matching `[<mod>-test] ... FAIL` fail runs automatically.

## Known Runtime & Test Traps

- **Run full-pack servers alone:** Concurrent servers or `world-faults` starve C2ME's entity-ticking threads, causing newly loaded or forced chunks to delay entity ticking for 2+ seconds. Rows spawning entities on newly forced chunks must wait on `ServerLevel.isPositionEntityTicking`, and rows should wait on real conditions (`Row.until`) with a wall-clock cap rather than fixed tick counts.
- **Chunk-unload shutdown hang:** Stopping a server immediately after unforcing newly generated chunks can spin indefinitely in `ChunkMap.processUnloads` (`did not stop within 3 minutes`). Wait ~100 ticks after releasing forced chunks before ending the test.
- **Slow tick-rate tests require Faetouched Fixes:** Without `citadel_tick_rate` (`fixes/`, included in `test` and `full` tiers), Citadel resets `/tick rate` back to `20` every tick. Verify with `--test-world F1`.
- **Parallel test-world rows:** `--test-world` starts listed tests simultaneously. Tests mutating global state (tick rate, shared logs) must run alone; dependent tests must wait for prerequisites; commands executed via `runCommandSilent` inside a command handler run *after* the outer command returns in 1.21 (`scheduleInTicks` across ticks).
- **Transient startup failures:** `ENOENT` on a jar during copy (concurrent mod install), rare vanilla `GameRules` OOM, Moonlight `DispenserHelper` parallel-load race, or a midnight `latest.log` rotation hiding `Mod List:` — inspect the error and rerun before blaming code.
- **Client-process detection:** `hold` and `tools/game-guard.js` take any Java process whose command line contains the pack path (excluding Gradle and anything under `.claude/worktrees/` or `.tasks/`) for the game: wait for stray Java probes to exit.
- **`suite.js` `--java` trap:** Do not pass a JDK *directory* to `suite.js server` or `world-faults` (`headless-test.js` expects an executable `bin/java.exe` or auto-detection).
- **Fluid & sky-light tests:** Wall fluid sources on three sides (fluids flow only toward drops within 4 blocks for water / 2 for lava). Wait 1–2 ticks after `/time set` before reading sky darkening.
- **NeoForge attachments & Java 25 Rhino reflection:** Attachments save only after `getData()` has initialized them (`getExistingDataOrNull()` creates nothing). On Java 25, Rhino throws uncaught `Type T not present` when KubeJS reads a Sparkweave-mixed `DeferredHolder` — expose those references via Java helper methods instead.
- **Compile-broken mutants:** A mutant reported `MISSED` with `"no test failed, Gradle exit 1"` failed to compile — inspect its compiler error before assuming missing test coverage.

## Sources

- Archived v1 snapshot: [testing-loop.md](../../archive/v1-snapshots/playbooks/testing-loop.md).
