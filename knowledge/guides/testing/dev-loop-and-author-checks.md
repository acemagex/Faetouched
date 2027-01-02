---
title: Dev Loop & Author Playtest Rules
summary: Reload vs restart workflow, reading logs and crash reports, the four automation rules, and the nine rules for writing concise author playtest passes.
kind: guide
status: active
updated: 2026-12-31
covers:
  - prototypes/test-world/README.md
  - prototypes/suite-plan/author-test-list.md
relates_to:
  - knowledge/guides/testing/headless-server.md
  - knowledge/guides/git-and-prs.md
---

# Dev Loop & Author Playtest Rules

## Reload vs Restart Matrix

**The game runs from the main folder.** A change on a branch is not in the game until its pull request is merged and the main folder has pulled it. For a quick look before that, copy the files over by hand and delete the copies afterwards; never `git checkout <branch> -- <path>`, which also stages them.

Once the change lies in the game's folder:

| What Changed | How to Load in Game |
|---|---|
| KubeJS `server_scripts/` and datapacks (`kubejs/data/`) | `/reload` in an open world |
| Worldgen data (`worldgen/`, and Lode's `lode/vein/` and `lode/rod/`) | Close the world and open it again, or restart the server: `/reload` doesn't read it |
| KubeJS `client_scripts/` and resource packs (`kubejs/assets/`) | Restart the game (`F3+T` reloads client assets in vanilla, but hangs this modpack with a world open) |
| KubeJS `startup_scripts/`, startup configs, mod jars, or lang files | Full game restart |

### Reading Logs & Crash Reports

- `minecraft/logs/kubejs/server.log` resets on every `/reload`; only `minecraft/logs/latest.log` preserves every reload in a session (and rotated `minecraft/logs/*.log.gz`, readable with `zcat` or Node `zlib.gunzipSync`).
- `minecraft/logs/` and `minecraft/crash-reports/` are git-ignored (so git-aware search tools skip them). Search them directly by path; use `grep -a` if plain `grep` flags a crash report containing stray non-ASCII bytes as binary.
- **Neruina hides crashes.** It catches a crash inside a ticking block or creature, writes one warning and freezes that block or creature; neither game-watch nor `headless-test.js` stops at the line. Search `latest.log` for `Neruina caught an exception` before calling a run with the full pack clean.
- **Author's instance:** Java 25 (Temurin 25.0.5.1) with 8 GB of memory (figures measured before 2027-01-01 had 12,000 MB: compare them with a run that has `--xmx 12000`) and `-XX:+UseCompactObjectHeaders -XX:+UnlockDiagnosticVMOptions -XX:-ReduceAllocationMerges -XX:MaxTenuringThreshold=1 -XX:-G1UseAdaptiveIHOP -XX:InitiatingHeapOccupancyPercent=65` (`instance.cfg`, untracked). The second and third, in that order, avoid a Java compiler bug ([create_item_rescue](../../../fixes/docs/runtime-and-ui.md)). A `dev-setup.js` instance leaves the choice to Prism: Java 21, which lacks the bug. Collectors, heap size and a bug in compact object headers: [Java memory research](../../../reference/research/2026-12-24-java-memory.md), and [what was measured](../../../reference/research/2026-12-25-java-memory-measured.md).

## Proving a Mod's Unit Tests

- **Give the tests a time limit** before planting faults: one of Hand and Hearth's faults made its engine loop for ever, and the test held a build slot for 12 minutes without a word. Set `junit.jupiter.execution.timeout.default` with thread mode `SEPARATE_THREAD`, or Gradle's `timeout` on the test task (Cantrip, Instinct).
- **A slow twin proves that the code matches its page, not that the page is right.** Hand and Hearth's shared its page's mistake, and its random stations never tested an order they left out. Count what happens in the random runs, fail when it is little, and have a reviewer read the page.

More on faults: [Planted Faults](../../lessons/planted-faults.md). On servers: [Headless Runs & GitHub](../../lessons/headless-runs.md).

## Four Rules Before Asking the Author to Test

Apply all four before handing any check to the author:

1. **Automate it first.** If a script can build the setup, load items, and assert the outcome, write a test in the test world (`prototypes/test-world/README.md`, World Type **Faetouched Test**, `/testworld start` or `/testworld watch start`, results in `minecraft/local/test-world/`). Ask for human hands only for visuals, audio, or hand-worked input — and automate the setup and diagnostic readout for those.
2. **Test only what is uncertain.** Read mod/pack source first. Facts proven by reading code are recorded with their class/file reference instead of burned as manual checks.
3. **Fewest steps, least time.** Use the minimum items and ticks that answer the question (one smelted item tests data retention; two items of distinct data test stacking).
4. **Switch off finished modules.** Group automated tests into modules and toggle completed modules off in the same change that records their results so test runs stay focused on open checks.

## Nine Rules for Writing Author Playtest Checks

Whenever handing in-game checks to the author (`prototypes/suite-plan/author-test-list.md`, PR descriptions, or replies):

1. **Only what is waiting right now.** Remove an item in the same turn the author reports it; move results to docs/PR notes, never keep closed rows in the checklist.
2. **One test per standing location.** Group every check visible from one setup in the order the author encounters it, regardless of which mod or commit added it.
3. **Only what a server test cannot prove, and only what is new** since the author last checked.
4. **Silence means pass.** `"A2 ok"` closes test A2; any line not flagged as broken worked. Broad author statements cover everything they name — never re-ask or hedge them.
5. **Never ask how something feels** or whether tuning numbers feel right; the author volunteers feel feedback unprompted.
6. **No redundant variants.** Do not repeat checks for deepslate, shaders, caves, underwater, FPS, or "again on server" once the plain case works unless a bug appears there.
7. **Separate choices from checks.** Put design decisions only the author can make on a distinct **Choose** line, limited to decisions that change what gets built.
8. **Everything listed must be actionable immediately.** The jar/script must already be installed and prerequisites ready; never list "watch out for X" as a test.
9. **Batch multiplayer checks.** Hold two-player checks on one deferred line until the author calls a multiplayer sitting.

### Numbers: A1, A2, A3

The author's call, 2026-12-31: they play tests in bulk and name each by its number.

- **Every test on the list is `A` and a number,** A for author test, in one row down the page. `A2.3` is step 3 of A2. No letters, no second row of numbers.
- **A number stays with its test and is never used again,** also when the test is closed. A new test goes to the end and takes the number the list names as the next free one; raise that line in the same change. "Play first" at the top says what to begin with.
- **A draft, a branch or a report writes `A?`.** Whoever puts the test on the list gives it its number, so that two sessions don't take the same.
- The test world's own old tests A2 to A7 are something else: a retired module of the automatic tests.

### Builder Handoff Standard

- **Any world will do:** a test names a world only when it can't work in the one the author has open, and says why. The **Faetouched Test** world type is an empty void for the automatic tests, so it is never a test's setting; what a test needs, its setup command places.

- **One setup line + max six checks:** Every feature requiring manual verification hands over one setup command (build the setup command if setup takes multiple steps), at most six checks, and any choices separated cleanly.
- **No silent client misses:** Anything only visible on the client must expose a diagnostic command printing internal state so a visual miss comes back with data instead of guesswork.

## Sources

- Archived v1 snapshot: [testing-loop.md](../../archive/v1-snapshots/playbooks/testing-loop.md).
