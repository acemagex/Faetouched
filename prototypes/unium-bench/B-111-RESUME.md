# B-111: where it stopped, and how to resume

Written 2026-12-03 (local) by session 19b0720b when the author paused all Unium and speed work to keep usage for the
systems suite. Branch `task/B-111`, folder `.tasks/B-111`. Nothing is merged, installed or run on a server.
The brief is backlog item B-111 plus the planning session's (030bcab1) later messages, which are summarised under
"What changed after the brief" because a fresh session will not have them.

## Resumed 2026-12-12 (session 2d6c8733)

The author resumed B-111 on 2026-12-12 for Lithostitched first, then extended it the same day (a re-profile, then A3, and a pinned-heap test; A2 was counted, then dropped by him on 2026-12-16). Since then on this branch: `main` merged in
(`5d5cc3ef`; Faetouched Fixes became 1.6.0, after main's own 1.4.0 and 1.5.0; since main's 1.9.0 came in on 2026-12-16 the
branch's release is 1.10.0 (1.8.0 in between), while every jar measured was the branch's 1.6.0), the review findings on `dfa70048`
fixed (`2fc7ef78`), and the parameter-order fix `litho_parameter_order` built (`reference/research/unium/speed-additions.md`,
first section). The `tools/headless-test.js` running-server guard below (item 4) is obsolete: headless slots
(B-143) gave every run its own server folder. The `ignoreIds` request (item 5) is obsolete too: B-144 made the
recipe check skip gated IDs.

**Parked again after its verify run (2026-12-13): not exact.** Put back in `Fixes.ALL` for a functional start in verify
mode, A3 gave 14 mismatches in 144,097 checks (the stored biome at a few border positions is not what the source
answers; `speed-additions.md`, "A3"), so it was taken out again and the decision goes to the author. A3 `surface_stored_biomes` stays in code as it stopped (the table's third row: no unit
test, no concept section), run once in verify mode (2026-12-13). Its `Fix` is still declared in `Fixes.java` but left out of `Fixes.ALL`, so
the plugin never lists its two mixins (`minecraft.ChunkStatusTasksMixin`, `lithostitched.InjectorBiomeSourceStoredMixin`);
their classes are compiled into the jar and do nothing. `run.js`'s old `b111-a3`, `b111-a1a3` and `b111-a1a3v` setups
went with the runner's move onto main's slot-aware version (`9d0f41bd`), and the `b111-all-a3` and `b111-all-a3v` setups
used for A3's verify run were never committed: they were taken out again before `4ed494a0` (which only records the
run) and would have to be written again: a fix back in `Fixes.ALL` also goes into `B111_FIXES` in `run.js`
(which `b111()` checks every id against and writes a `-D` switch for), and each setup names the fixes it turns on.
**Do not put A3 back as it is:** it would change what the terrain
extensions see. Resuming A3 means one of the author's options in `speed-additions.md`, "A3": (b) an exact variant
that remembers the source's own answers, or (c) finding why the stored biomes differ first. **A2 is dropped by the author** (2026-12-16, "Skip the biome cache"), counted and never built
(`speed-additions.md`, "A2"): 90.6% of the surface step's lookups repeat, and 256 answers a thread catch 86.8%.
At most about 7-8% of the server's CPU, counted with Unium out; less in the author's pack, where Unium already reuses the
climate point (2026-12-16, so that fix was not built: `speed-additions.md`, "The climate point"). **Counted again with Unium in (2026-12-16):** the same
repeats, worth at most about 1.5-2% (inferred). **The order fix's batch with Unium in (`unium-order-off`, `unium-order-on`) is done**
(2026-12-16, on the author's word): 72% more chunks per CPU second, 95% interval 55% to 93% (`speed-additions.md`, "Batch 4").
No run is left to do here.

**A1's two fixes are parked too** (the author, 2026-12-16: "Yes, leave them out"): declared in `Fixes.java`, out of
`Fixes.ALL`, their `run.js` setups removed (in git at `577e6b7b`). The release, 1.10.0, carries the order fix alone
beside main's nine. The commands under "Next steps" that name `b111-all` or `b111-order-memo` are history.

## What is committed (as of the pause, 2026-12-03)

| Commit | What | State |
|---|---|---|
| `33db2284` | `run.js --wait`, setup fields for the built Fixes jar and Java properties, `b111-*` setups; `compare.js --base` | Reviewed, PASS |
| `dfa70048` | **A1**: Faetouched Fixes 1.4.0 with `litho_density_memo` and `litho_cellular_cells`, the per-fix system property switch and verify mode, unit tests, the Mod concept, playbook, log entry and `reference/research/unium/speed-additions.md` | Compiles, 37 unit tests pass. The deep review came back FAIL after the pause (next section); answered in one review-fix commit on 2026-12-12 (`2fc7ef78`) |
| the commit that adds this file | **A3 (work in progress)**: `surface_stored_biomes` (`fix/minecraft/SurfaceBiomes.java`, `mixin/minecraft/ChunkStatusTasksMixin.java`, `mixin/lithostitched/InjectorBiomeSourceStoredMixin.java`, its entry in `Fixes.java`); `prototypes/unium-bench/biomes.js` (the region biome comparer); `run.js` setups `b111-a3`, `b111-a1a3`, `b111-a1a3v`, one jar lookup per series, `fixes.log` kept per run | Compiles and the unit tests pass (last build: all three fixes, 2026-12-03). **Not reviewed. Half-done:** A3 has no unit test, no section in `knowledge/mods/faetouched_fixes.md`, no section in `speed-additions.md`, no log entry. `biomes.js` is finished and tried on real region files. `keepFixesLog` in `run.js` has never run |

**Nothing has run on a server.** No mixin of the three fixes has ever applied in game, no verify run, no biome
comparison of on against off, no measurement. Every percentage in the notes is from the two spark profiles of
2026-12-03, not from these fixes.

## The review of `dfa70048` came back FAIL after the pause (answered by `2fc7ef78`, 2026-12-12)

The deep review confirmed every exactness point (the compiled `CellularCells` against the 1.8.1 jar instruction by
instruction, the cache key, thread safety, the mixin descriptors, `computeIfAbsent` as the map's only use, the
injector counts). It failed the commit on these, all fixed in `2fc7ef78` (with a `Review-fix: dfa70048` line):

1. `knowledge/mods/faetouched_fixes.md` (the `litho_density_memo` problem line) and `IdentityMemo.java`'s class
   comment say the hashing is 18.6% of worker time; `speed-additions.md` and the commit message say 18.7% for the
   same row. 18.7% is the measured figure.
2. In verify mode `IdentityMemo.computeIfAbsent` returns the fix's own value and only compares the original's, so a
   verify run with a mismatch goes on generating from the fix's value. That breaks the rule the same commit adds
   to the playbook (in verify mode the original still runs and the fix only compares). Return `original` in verify
   mode (the cellular mixin already keeps the original's result), and rebuild.
3. In `speed-additions.md`: "at most about 37%" and "about 47%" should be the sums 37.9% and 47.5%; and the caller
   table is said to split "the same 63.6% and 69.0%" while its rows add up to 63.1% and 68.5% (name the rest or
   reword).

The reviewer's note, not a finding, now a line in the concept (`litho_density_memo`, "Sharing"): the identity memo matches the original's
once-per-lookup sharing only because `DensityFunctionWrapper.apply` folds equal `HolderHolder`s into one instance,
and the pack names its three functions by ID. An injector naming a Lithostitched function inline would get its own
instance and be computed once per injector: slower, same values.

## What I found (all in `reference/research/unium/speed-additions.md`, A1 section)

- The brief's premise ("evaluated once per injector condition") is wrong. Lithostitched 1.8.1 already computes each
  density function once per biome lookup, through a per-lookup `HashMap<DensityFunction, Double>`. The cost is
  (a) that map's `hashCode` of record-tree keys, for every density condition of 129 force-placement injectors
  (18.7% of C2ME worker time in `companion2/off-1`), and (b) the cellular function drawing its cell points from a
  new `WorldgenRandom` on every sample (19.2%; 33.7% in `on-1`). `faetouched:pool/pick` samples `pool/cell` twice.
- Lithostitched's public source stops at 1.8.0 (GitHub branch `21.1`, commit `38779fe`, MIT). `reference/source/lithostitched`
  is 1.4.7 and useless for this. I read 1.8.0's source and checked each method against the installed 1.8.1 jar with
  `node tools/jar.js class lithostitched <class>`: `CellularDensityFunction`, `ParameterMap`, `InjectorBiomeSource`
  match. To get the source again: `gh api repos/Apollounknowndev/lithostitched/tarball/21.1`.
- A3's call path: Oh The Biomes We've Gone 2.6.3 (licence: **All Rights Reserved**, in its jar's `neoforge.mods.toml`
  and its public repository's `LICENSE`; no notice against reading it; source in `reference/source/biomeswevegone`,
  `Common/.../mixin/ChunkStatusTasksMixin.java`) injects into `ChunkStatusTasks.generateSurface` before
  `buildSurface` and makes a `BiomeManager` with `withDifferentSource((x, y, z) -> generator.getBiomeSource().getNoiseBiome(x, y, z, randomState.sampler()))`.
  It needs that because its extensions look past radius 1, where `WorldGenRegion.getChunk` throws in 1.21.1.
  SURFACE requires BIOMES at radius 1, so the chunk and its eight neighbours have stored biomes.
- Other callers of the source seen in the profile, not addressed: the aquifer through YUNG's Cave Biomes'
  `noLavaAquifersInFrostedCaves` (3.9%), features through `getUncachedNoiseBiome` (2.8%), and
  `Climate.Sampler.sample` running twice per lookup (once in `InjectorBiomeSource`, again inside the base
  lookup; 17.2% together). These are what A2 would have to justify itself on.

## What changed after the brief (the planning session's messages, 2026-12-03)

1. **No headless server without a window from the planning session.** The systems suite has priority on
   `~/faetouched-headless` and on a quiet CPU (the author's ruling). When rounds are needed: end the turn with the
   exact `run.js` command and let the planning session confirm the window or run it.
   Check free memory before starting, not only the process list: every launch waits until 13.5 GB is free (9.5 GB
   for the server, 4 GB left over), silently for anyone not reading its output. On 2026-12-16 a smoke run waited
   21 minutes at 11-13 GB free on an otherwise quiet machine and used up the window.
2. **A new first addition, ahead of A1: the per-launch speed levels (the proposal's A4).** An analyst's note,
   `.tasks/B-109/reference/research/unium/two-clusters.md` (untracked there; sections 6 and 7 list its open runs and
   its twelve scripts in `.tasks/B-109/prototypes/unium-bench/diag/`), says: `ParameterMap` keeps an injector's
   parameters in a `HashMap` and tests them in hash order, stopping at the first that fails; the keys are an enum
   (identity hash) and record-hashed density functions, so the order is drawn anew at every launch while the
   answer (an AND) never changes. When an expensive density function comes first, every lookup pays for it across
   the 104 pool injectors. Measured by the analyst: 25.6% of worker samples in the hashing and 9.8% in `sample2D`
   in a slow launch, 5.8% and 0.6% in a fast one.
   **I have not read that note or verified it.** What I can say from my own reading: `ParameterMap`'s constructor
   does `new HashMap<>(parameters)`, `mapAll` refills it, and `matches` iterates `parameters.entrySet()` with an
   early `return false`; and my two profiles show the cellular function's share nearly doubling between a fast and
   a slow launch (19.2% and 33.7%). Both fit the analyst's account.
   Asked for, in this order: (0) the `headless-test.js` guard below; (1) verify the finding against the source,
   then build the order fix as the first addition: the parameter map iterated in a fixed order, cheap climate
   parameters before any density function, a mixin pinned to Lithostitched 1.8.1, with an off switch and verify
   mode; measure it first, 6 or more rounds on against off, expecting every launch at the fast level; (2) weigh
   the analyst's fixes 2 and 3 (no deep re-hash per lookup; cellular sampling without allocation) against A1:
   they are the same ground as `litho_density_memo` and `litho_cellular_cells`, which are already built; (3) A3
   and A2 as briefed.
3. **Copy the analyst's note and scripts into this branch**: the note to `reference/research/unium/`, the scripts
   to `prototypes/unium-bench/diag/`, saying in the commit that an analyst wrote them, dropping any that is
   unfinished or tied to its scratch paths. Leave `streams-reflowing-assessment.md` where it is (held out of git on
   purpose). **Done by the merge `9d0f41bd`:** main brought both (`reference/research/unium/two-clusters.md`,
   `prototypes/unium-bench/diag/`) when `task/B-109` merged.
4. **`tools/headless-test.js` running-server guard. Not started.** `run` must refuse (exit 2, a clear message) while
   a `java.exe` whose command line holds `nogui` is running, with a `--wait [minutes]` option that waits instead;
   tests in `tools/test-headless-test.js`; a line in the testing-loop playbook; `run.js --wait` then passes it on
   (its own `waitForFreeServer` can go). Reason: another session's run deleted part of a world under a running
   benchmark server on 2026-12-03. `listJavaProcesses` in that file already lists the processes.
5. **`ignoreIds` in `tools/headless-test.js`. Not started, and its request was voided at the pause**: the check "IDs
   the scripts write out in full" (about lines 1479-1480, `namedMissing` from `scriptRecipeIds()`) does not honour
   `ignoreIds`, so gated test recipe IDs on that list fail a full server run. Asked by the suite's session; ask the
   planning session whether it is still wanted here.
6. **Not mine unless told:** the same seed giving different ores per launch (the analyst traced it to Feature
   Recycler numbering features by position in the concatenated feature lists; the varying input is not found).
   I saw nothing bearing on it.

## Next steps, in order (rewritten 2026-12-12; the steps of the pause are in git history)

Every command from the main folder, by absolute path, never `cd` into the task folder. Every `b111-*` setup leaves
Unium and the installed Faetouched Fixes out and passes the jar built here (`node C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.tasks/B-111/tools/fixes.js build`;
exactly one jar may sit in `fixes/build/libs`). Runs take a headless slot and wait for one themselves; a timed batch
still needs a quiet window from the planning session (030bcab1), and a run another server overlapped is marked
`OVERLAPPED` and left out of `compare.js`'s means.

1. **Functional start** (done 2026-12-12, twice: on the jars built at `93b4d0db` and `57147f96`, all four mixins applied, 0 mismatches each; `speed-additions.md`, the order fix's "Runs"). Allowed without a window; small square, verify mode, every fix: `fixes.log` must show
   `litho_parameter_order`, `litho_density_memo` and `litho_cellular_cells` armed, `Applied` lines for
   `ParameterMapMixin`, `ParameterMapVerifyMixin`, `InjectorBiomeSourceMixin` and `CellularDensityFunctionMixin`,
   and `verify: N checks, 0 mismatches` with N above zero for each:

       node C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.tasks/B-111/prototypes/unium-bench/run.js --keep-region --rounds 1 --radius 128 --variants b111-allv --out C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/local/unium-bench/b111-func3

   (`b111-func` and `b111-func2` hold the two runs made; a run skips a setup whose folder already holds results.)

2. **Exact, full square** (done 2026-12-12: 0 mismatches each over 2,401 chunks; biomes identical to an `off`
   region; `speed-additions.md`, the order fix's "Runs"). Verify mode is slow and never timed:

       node C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.tasks/B-111/prototypes/unium-bench/run.js --keep-region --rounds 1 --variants b111-allv --out C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/local/unium-bench/b111-verify

3. **The order fix, timed** (done 2026-12-13: on 5.05 against off 3.56 chunks per CPU second, every launch at the fast
   level, biomes unchanged; `speed-additions.md`, "Timed: batch 2"). Quiet window, about 50 minutes: six launches on against six off, interleaved, round 1
   of each with a spark profile:

       node C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.tasks/B-111/prototypes/unium-bench/run.js --keep-region --profile --rounds 6 --variants b111-off,b111-order --out C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/local/unium-bench/b111

4. **What A1 still earns on top of it, and the pinned heap** (done 2026-12-13 in 31 minutes: A1 adds nothing
   measurable, 5.12-5.26 chunks per CPU second; the pinned heap +15%, 5.88 against 5.12; biomes unchanged;
   `speed-additions.md`, "Timed: batch 3"). Quiet window: `b111-all-heap` is
   `b111-all` with `-Xms` equal to `-Xmx` (8 GB; the author's call of 2026-12-12, "Queue the test for pinning the heap
   size"), judged against `b111-all` by server CPU seconds per chunk. The G1 marking threads' own time is not read:
   the analyst's `diag/watch-server.ps1` samples it but always starts a flight recording, which would change the timing.

       node C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.tasks/B-111/prototypes/unium-bench/run.js --keep-region --profile --rounds 4 --variants b111-order-memo,b111-order-cells,b111-all,b111-all-heap --out C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/local/unium-bench/b111

5. **Biomes and the table:**

       node C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.tasks/B-111/prototypes/unium-bench/biomes.js C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/local/unium-bench/b111/b111-off-1/r.390.390.mca C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/local/unium-bench/b111/b111-order-1/r.390.390.mca
       node C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.tasks/B-111/prototypes/unium-bench/biomes.js C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/local/unium-bench/b111/b111-off-1/r.390.390.mca C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/local/unium-bench/b111/b111-all-1/r.390.390.mca
       node C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.tasks/B-111/prototypes/unium-bench/compare.js C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/local/unium-bench/b111 --base b111-off

   and the profiles' seconds under `ParameterMap.matches`, the hashing (`HolderHolder.hashCode`, `Objects.hashCode`)
   and `CellularDensityFunction` with `node tools/spark-report.js` (or `prototypes/unium-bench/diag/spark-subtree.js`).
6. Keep A1's fixes only if they are exact and still pay on top of the order fix; write every run into
   `speed-additions.md`, the Mod concept and the playbook.
7. **The re-profile report** (the author's scope of 2026-12-12, through the planning session): from the profiles of
   `b111-off-1` and `b111-all-1` (spark, C2ME worker threads), the shares as the assessment gave them: every
   noise-biome lookup by caller (SURFACE through Oh The Biomes We've Gone's extensions, the BIOMES step, the aquifer,
   features), what is left of `ParameterMap`, the hashing and the cellular function, Streams Reflowing's threads, and
   the largest items left; with an opinion on whether an exact cross-thread biome cache (A2) would still pay. A2 is
   not built (dropped by the author, 2026-12-16).
8. **Then A3** (`surface_stored_biomes`), unless the re-profile shows the surface reads are no longer a large item
   (then say so and stop). Finish it as above (put it back in `Fixes.ALL`; unit test; concept section; the open
   questions at the end of this file), pinned to Oh The Biomes We've Gone's installed version, with an off switch and
   verify mode, biomes identical on and off; measure it in a later window against the Lithostitched fixes alone.
   **Outcome (2026-12-13): stopped before measuring.** The functional start in verify mode found A3 not exact (14
   mismatches in 144,097 lookups at vanilla coastal borders; `speed-additions.md`, "A3"), so A3 is parked again and
   its options are the author's (since answered: A1 and A3 parked, A2 dropped, 2026-12-16). The planning session merges and installs.

## Open questions and unverified points

- **`@WrapOperation` on a `NEW`** (`InjectorBiomeSourceMixin`): MixinExtras 0.5.5 has
  `WrapOperationInjector$InstantiationOperation`, so it should be supported. **Answered 2026-12-12:** the functional run applied it and the memo's verify counter
  counted 87,124,304 checks (`speed-additions.md`, the order fix's "Runs").
- **`"minecraft"` as a pinned mod id** in `surface_stored_biomes`: `FixesMixinPlugin.modVersion` reads
  `LoadingModList`, which I believe lists `minecraft` at `1.21.1`, unchecked. If the log says
  `skipped (minecraft is not loaded)`, drop that pin. **Answered 2026-12-13:** the fix armed; the pin is accepted.
- **`@WrapMethod` on `ChunkStatusTasks.generateSurface`** must enclose Oh The Biomes We've Gone's injection into the
  same method (MixinExtras wraps the whole method, other mods' injections included); unchecked in game. Verify
  mode's check count for `surface_stored_biomes` shows it: above zero means lookups inside the scope were found.
  **Answered 2026-12-13:** yes, 144,097 checks.
- **Is a stored biome what the source answers?** Not provable from the code: the BIOMES step samples through the
  chunk's cached climate sampler, Lithostitched re-wraps the injector there (`rewrapInjector`) and zfastnoise
  replaces `populateBiomes` (`FastBiomeGen`). Verify mode measures it; if it shows any mismatch, A3 is left out or
  narrowed, and that is a finding to report, not to fix around. **Answered 2026-12-13: no** (14 mismatches in
  144,097 lookups); A3 is left out.
- **`SurfaceBiomes.OLD_CHUNK_RANGE = 8`** is `Blender.HEIGHT_BLENDING_RANGE_CHUNKS` (private; 7 in 1.21.1, read in
  NeoForge 21.1.265's sources) plus one. The check costs one `isOldChunkAround` per SURFACE step.
- The reviewer's advisory notes on `33db2284` not yet taken: `compare.js`'s JSON key `againstOff` now means
  "against the base setup"; two waiting sessions can still start in the gap `--wait` leaves (item 4 above closes it).
- `fixes/.gitignore` ignores `fixes/logs/`, which the Minecraft-backed unit test writes; the folder is there now.
- Not chased: why the cellular function's frames differ between the two profiles (inlined in the slow launch).

## Housekeeping

- `knowledge/mods/faetouched_fixes.md` keeps `mods` at the installed jar's version: 1.10.0, this branch's release, installed on 2026-12-16.
- The claim on B-111 in `knowledge/backlog.md` was session 19b0720b's; session 2d6c8733 took it over on 2026-12-12
  on the author's word (`0f9e0b74` on main).
- My scratch files (the 1.8.0 source, javap dumps, the profile reader) were in the session scratchpad and are not
  kept; everything needed is in the notes or regenerable with the commands above.
