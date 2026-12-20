# Chunk generation speed additions (B-111)

The record of backlog item B-111: the additions A1 to A3 of [the Unium assessment](../../../knowledge/proposals/unium-port.md),
built in Faetouched Fixes. What was found, what was built, every run's numbers, and what was left out and why.
Session 19b0720b, started 2026-12-03.

**Every jar measured up to 2026-12-13 is the branch's Faetouched Fixes 1.6.0. The counts of 2026-12-16 ("A2") ran 1.10.0 builds with a
counting probe, and batch 4 (2026-12-16, the last section) the released 1.10.0, as installed in the pack.** The 1.6.0 jars (the first functional start's built at `93b4d0db`;
the second functional start, batch 1 and the timed batches 2 and 3 at `57147f96`; the A3 functional start on an
uncommitted build of that same `fixes/` tree with A3 put back in `Fixes.ALL`) do not carry main's
1.7.0 fix of 2026-12-13 (B-170, `zombieawareness_data_lock`: Zombie Awareness's mob data map read and written under a
lock, since mobs saved on world-generation threads could get null back and fail their chunk). It is meant to
change no generated block or biome (only to stop that failure; not checked here), but it adds a lock on those threads, so figures measured without it may differ slightly
from the release, 1.10.0. That carries the order fix alone beside main's nine fixes (B-205's
`commonnetworking_packet_queue` is the ninth), not A1's two: figures taken with A1 on (batch 3, the pinned heap, the
re-profile, the count under "A2") are for setups the release does not ship; batch 2's `b111-order` is the one it does.

**State (2026-12-13): three fixes built and unit-tested in Faetouched Fixes 1.6.0 on `task/B-111`; verify mode over
the full benchmark square showed 0 mismatches for each; the order fix is measured (batch 2: every launch at the fast
level, 5.05 against 3.56 chunks per CPU second, biomes unchanged); A1 adds nothing measurable on top of it and is
parked (the author, 2026-12-16: "Yes, leave them out"), and a pinned heap adds 15% (batch 3).** Resumed by session 2d6c8733 on the author's word of 2026-12-12,
narrowed to Lithostitched: the parameter-order fix (first, below), then A1's two fixes. A3 (the surface step's stored
biomes) was tested after the re-profile and is not exact (14 mismatches in 144,097 lookups), so it stays out of the
jar ("A3", near the end). A2's repeated lookups are counted (2026-12-16, "A2", at the end): a small table for each
thread could answer 87% of the surface step's lookups; nothing is built. Counted again with Unium in, the same repeats are there but
worth at most about 1.5-2% of the server's CPU ("A2 counted again with Unium in", near the end), and the author dropped it on 2026-12-16. **The order fix
is timed with Unium in (batch 4, 2026-12-16, the last section): 5.48 against 3.19 chunks per CPU second, 72% more, 95% interval 55% to 93%.** Reusing the climate point was looked into and not
built: Unium, in the author's pack but left out of every `b111-*` setup, already does it ("The climate point", at the end).

## The parameter-order fix (`litho_parameter_order`)

### What was found

B-109's analyst traced the per-launch speed levels to Lithostitched's `ParameterMap` (`two-clusters.md`, on
`task/B-109`, 2026-12-03). Checked again in the installed 1.8.1 jar with `node tools/jar.js class lithostitched
dev/worldgen/lithostitched/impl/worldgen/biomeinjector/internal/ParameterMap` on 2026-12-12, and DFU 8.0.16 with javap:

- The field `parameters` is a `Map<Either<ClimateParameter, DensityFunction>, InclusiveRange<Double>>`. The
  constructor stores `new HashMap<>(decoded)`; `mapAll` fills a `new HashMap()` with `Either.mapRight` of every key,
  then `parameters.clear()` and `putAll`. Both leave hash order.
- `matches` checks the region, then walks `parameters.entrySet()`: a climate key reads `getter.apply(target) / 10000`,
  a density key `densities.computeIfAbsent(df, d -> d.compute(ctx))`; the first value out of range returns false.
  Nothing else is written.
- `Either$Left.hashCode()` is `value.hashCode()`; `ClimateParameter` is an enum (`CONTINENTALNESS`, `EROSION`,
  `WEIRDNESS`, `HUMIDITY`, `TEMPERATURE`, `DEPTH`), whose `hashCode` is `Object`'s identity hash, new at every launch.
  So the bucket order, and with it the walk order, is drawn at every launch.
- DFU's `BaseMapCodec.decode` collects entries into an `Object2ObjectArrayMap` and returns `ImmutableMap.copyOf` of
  it: insertion order, which for a JSON file is the file's order. That is the order the fix keeps for density
  functions.

### What was built

`litho_parameter_order` in Faetouched Fixes 1.6.0, pinned to Lithostitched `1.8.1`: the order is built once at the
end of the constructor and of `mapAll` (climate parameters by enum order, then density functions in file order; a
stable sort, checked against the live map) and handed to `matches` in place of `entrySet()`, so Lithostitched's own
loop runs over it. Exact because the loop is an AND of side-effect-free range tests (the per-lookup memo only stores
values). Off switch `-Dfaetouched.fixes.litho_parameter_order=false`; verify mode
`-Dfaetouched.fixes.litho_parameter_order.verify=true` adds a mixin (listed only then) that runs `matches` in
Lithostitched's order, returns that, runs it again in the fixed order and compares. Unit tests in
`ParameterOrderTest`: 20,000 random injectors give the same answer in both orders, a failing climate parameter stops
before any density function, a control shows the `HashMap` order varying between "launches" of identity-hashed keys
while the fixed order does not, and maps whose entries do not match are refused.

### What it should change (the claim to test)

Every launch at the fast level: with `continentalness` and `depth` tested first, a pool injector's lookup outside
its depth and continentalness band never reaches `pool/dist` or `pool/pick`. Measured as six or more launches on
against six off, by chunks per CPU second and by profile seconds in `ParameterMap`, the hashing and
`CellularDensityFunction`.

### Runs

- **Functional start, 2026-12-12 23:29 local** (`run.js --keep-region --rounds 1 --radius 128 --variants b111-allv`,
  slot pack-1, results in `minecraft/local/unium-bench/b111-func/b111-allv-1/`): the jar built at `93b4d0db`, every
  B-111 fix in verify mode. `Applied` lines for `ParameterMapMixin`, `ParameterMapVerifyMixin`,
  `InjectorBiomeSourceMixin` and `CellularDensityFunctionMixin`; no parameter map fell back to Lithostitched's order
  (no "could not be matched" warning). Over the square of radius 128 (256 blocks across): `litho_parameter_order` 151,105,064 checks,
  `litho_density_memo` 87,124,304, `litho_cellular_cells` 199,155,619, **0 mismatches each**. Its speed is not a
  timing (verify mode computes every answer twice, and the machine was 99% busy).
- **Functional start again, 2026-12-12 about 23:41 local, on the jar built at `57147f96`** (the same command, `--out
  .../b111-func2`) (the mixins' logic moved into
  `ParameterOrder` after a review; results in `minecraft/local/unium-bench/b111-func2/b111-allv-1/`): the same four
  `Applied` lines, no fallback; `litho_parameter_order` 150,718,622 checks, `litho_density_memo` 155,360,214,
  `litho_cellular_cells` 157,949,973, **0 mismatches each**. The runner marked it OVERLAPPED by another headless
  server: not a timing. The memo and cell counts differ from the first run's (87 M and 199 M) as the finding
  predicts: in verify mode the first pass walks Lithostitched's own map order, drawn anew at every launch, so how
  many density functions a lookup reaches changes from launch to launch.
- **Exactness over the full square, 2026-12-12 about 23:44 local** (batch 1: `run.js --keep-region --rounds 1 --variants b111-allv
  --out .../b111-verify`, radius 384, 2,401 chunks; the jar built at `57147f96`; not a timing, the machine had 8.7
  other busy cores): the four `Applied` lines, no fallback; `litho_parameter_order` 731,220,896 checks,
  `litho_density_memo` 762,558,665, `litho_cellular_cells` 55,282,052, **0 mismatches each**.
- **Biomes against `off`:** `biomes.js` on the centre region (`r.390.390.mca`) of this run against
  `v201-companion/off-1` (the Unium 2.0.1 batch's `off` setup, same seed, 2026-12-12): **1,024 of 1,024 chunks,
  1,572,864 of 1,572,864 cells identical**; the two functional runs against the same file: 289 shared chunks,
  identical. Control: `v201-companion/off-1` against `off-2` (two launches without the fixes) is identical too, and
  the comparer's own one-cell control passed every time. **What this does and does not show:** in verify mode
  Lithostitched's original answers decide, so a verify run's biomes match by construction; its proof is the 0
  mismatches above. The biome test of the fixes acting is a run with them on and not verifying (`b111-order-1` and
  `b111-all-1` of the timed batches) against `off`.
- Batch 3 (A1 on top of the order fix, and the pinned heap) ran in a second window the same day: "Timed: batch 3", below.

### Timed: batch 2, the order fix on against off (2026-12-13, from 10:26 local)

`run.js --keep-region --profile --rounds 6 --variants b111-off,b111-order`, the jar built at `57147f96`, interleaved
off and on, Unium and the installed Faetouched Fixes left out, full tier, radius 384 (2,401 chunks a run), seed
7637826658531608882. A quiet window from the planning session (opened 17:26 UTC): no other headless server (no run
marked overlapped), no game; four Claude Code sessions reading and editing files and running read-only reviewers,
which is the 1.4-3.4 other busy cores below. Results in `minecraft/local/unium-bench/b111/`.

| Round | `b111-off` ch/CPU s | CPU s | others | `b111-order` ch/CPU s | CPU s | others |
|---|---|---|---|---|---|---|
| 1 (then profiled) | 2.72 | 883.5 | 1.6 | 5.19 | 462.3 | 3.4 |
| 2 | 3.95 | 608.6 | 2.4 | 4.88 | 492.5 | 2.3 |
| 3 | 3.53 | 679.3 | 2.3 | 4.83 | 496.9 | 1.4 |
| 4 | 3.35 | 717.4 | 1.6 | 4.81 | 498.8 | 1.5 |
| 5 | 4.76 | 504.5 | 1.6 | 5.59 | 429.8 | 1.4 |
| 6 | 3.06 | 785.3 | 2.5 | 4.99 | 481.3 | 2.1 |
| **Mean** | **3.56** | | | **5.05** (+41.7%) | | |

Wall-clock chunks per second (`compare.js --base b111-off`): off 37.0 (sd 8.5; 30.5-52.5), on 54.5 (sd 2.8;
52.3-59.9), +47.2%. **The claim holds:** without the fix the launches landed at levels from 2.72 to 4.76; with it every
launch landed at 4.81-5.59 chunks per CPU second, above every launch without it (the best of those, 4.76), and the
spread of chunks per second fell from sd 8.5 to 2.8. In wall-clock chunks per second one launch without the fix
(`b111-off-5`, 52.5) beat two with it (52.4 and 52.3): wall-clock time moves with the machine's other load, which CPU
seconds per chunk barely sees. Round 1's timing is from the unprofiled square; the profile ran after it, in other land.

**Biomes:** `biomes.js` on each run's centre region against `b111-off-1`: `b111-off-2..6` and `b111-order-1, -2,
-3, -5, -6` identical in all 1,572,864 cells. `b111-order-4` differs in 13 cells of one chunk (12489, 12511, sections
3-4, Y about -16 to 15: Regions Unexplored's `muddy_river` against Oh The Biomes We've Gone's `basalt_barrera`), and is
identical in every cell to `diag/d3/off-1`, a launch of 2026-12-03 with none of the B-111 fixes; `diag/d4/off-1`,
also without them, differs from `b111-off-1` in the same chunk (22 cells: 19 `basalt_barrera` and 2 `poppy_fields` to
`muddy_river`, 1 `muddy_river` to `basalt_barrera`). So that chunk has at least three outcomes
across launches without the fix, and the fix's launches land only on outcomes unfixed launches also give: **the fix
changes no biome.** The pack itself has a small per-launch biome difference in that one chunk, cause unknown (a
finding of its own, not chased here). `basalt_barrera` and `muddy_river` are placed by no injector of the pack's, but
`regions_unexplored:poppy_fields`, in d4's outcome, is: by `faetouched/lithostitched/biome_injector/balance_14.json`
(`replace_partially`) and `pool/pool_057.json` (`force_placement` on `pool/dist` and `pool/pick`), which is where a look
at the cause would start. All three outcomes come from launches without the order fix, so the fix is not among the
causes. Block hashes differ between every two runs, off against off included: the known per-launch feature
seeds, not a test.

**The profiles** (spark, round 1 of each, the second square; C2ME worker threads, shares of their busy samples, parked
frames left out; spark's sampler stops threads at safepoints; batch 3 later showed that with the order fix on and the
memo off it inflates the memo's hashing far beyond its timed cost, so this table's 23.8% overstates it):

| Frames | `b111-off-1` | `b111-order-1` |
|---|---|---|
| `InjectorBiomeSource.getNoiseBiome` (every noise-biome lookup) | 64.2% | 58.7% |
| - `ParameterMap.matches` | 42.5% | 33.3% |
| - - hashing (`HashMap.hash` of the per-lookup memo) | 23.1% | 23.8% |
| - - `CellularDensityFunction` | 16.5% | 3.8% |
| - `Climate.Sampler.sample` | 18.0% | 21.4% |
| - the base lookup (`MultiNoiseBiomeSource.getNoiseBiome`) | 10.0% | 11.8% |
| noise fill (`fillFromNoise`) | 11.5% | 12.4% |
| features (`applyBiomeDecoration`) | 17.5% | 19.9% |
| carvers | 7.9% | 8.6% |
| surface rules (`buildSurface`) | 3.7% | 4.3% |

Biome lookups by caller: the SURFACE step (Oh The Biomes We've Gone's extensions) 32.4% and 31.7%, the BIOMES step
(zfastnoise's `FastBiomeGen.populateBiomes`) 24.6% and 20.0%, the aquifer 3.8% and 3.6%, features 3.1% and 3.1%.
Streams Reflowing's sampler thread had about 55 s and 33 s of busy samples beside the workers' 822 s and 703 s.

**What is left after the order fix:** the cellular function mostly went (16.5% to 3.8%), but the memo's hashing did
not (23.8%). Nearly all of it is `faetouched:pool/dist`: its `HolderHolder` > `Ap2` > `ShiftedNoise` > `PerlinNoise`
record tree, re-hashed whole on every `computeIfAbsent`, is 138 of the 167 s; another 25 s hash `Ap2` trees without a
noise in them (`pool/pick`'s, or `pool/dist`'s top before its noise; the profile does not separate them), and about
4 s the holders alone. Climate parameters first do not stop a pool injector
in the common case: a surface lookup inside the pools' depth and continentalness bands passes both and reaches
`pool/dist`, the first density function in the files, which then fails, so `pool/pick` and most cellular sampling are
skipped. That remaining hashing is exactly what `litho_density_memo` removes, which batch 3 measures
(`b111-order-memo`, `b111-order-cells`, `b111-all`). **Batch 3 showed that share is mostly the profiler's own
weight:** timed, the memo gains nothing measurable (A1's "Runs").


## Where the profile's time is

Both spark profiles of 2026-12-03 (`minecraft/local/unium-bench/companion2/off-1` and `on-1`, the profiled second
squares; `on-1` came from a slower launch), C2ME worker threads only, as shares of all sampled worker time. Spark's
own overhead inflates these shares, and not always alike (batch 3: the memo's hashing far more in launches with the
order fix on), and the rows overlap (a row is inside the rows above it where indented).

| Frames | off-1 | on-1 |
|---|---|---|
| `InjectorBiomeSource.getNoiseBiome` (every noise-biome lookup) | 63.6% | 69.0% |
| - `ForcePlacement.matches` (the pool and cave-zone injectors' conditions) | 42.6% | 49.9% |
| - - `HashMap.hash` of the per-lookup memo (`HolderHolder.hashCode`) | 18.7% | 13.8% |
| - - computing the density functions | 20.2% | 34.4% |
| - - - `CellularDensityFunction` | 19.2% | 33.7% |
| - - - - of that, the random source (`WorldgenRandom`, `LegacyRandomSource`) | 18.0% | not separable (inlined) |
| - `Climate.Sampler.sample`, called by the injector source and again inside the base lookup | 17.2% | 15.1% |
| - the base lookup (`MultiNoiseBiomeSource.getNoiseBiome`, with TerraBlender's and Alex's Caves' handlers) | 9.5% | 8.2% |
| - `RegionManager` | 1.0% | 1.0% |
| - `ReplacePartially.matches` | 0.9% | 0.9% |

Who asks, split by caller (the four rows add up to 63.1% and 68.5% of the 63.6% and 69.0% above; the remaining 0.5% in each comes from smaller callers not split out):

| Caller | off-1 | on-1 |
|---|---|---|
| Oh The Biomes We've Gone's surface extensions (SURFACE step) | 31.9% | 33.3% |
| the BIOMES step (`FastBiomeGen.populateBiomes`, zfastnoise's rewrite of it) | 24.5% | 28.2% |
| the aquifer, through YUNG's Cave Biomes' `noLavaAquifersInFrostedCaves` handler | 3.9% | 4.1% |
| features, through `getUncachedNoiseBiome` (river carver, Dynamic Trees, cave tree placement) | 2.8% | 2.9% |

Read with `node tools/spark-report.js` as a library (the thread's call tree, inclusive time of the outermost matching
frames); the one-off script is not kept.

## A1: the cellular functions in injector conditions

### What was found

The assessment's reading, "evaluated once per condition", is not what happens. Read from Lithostitched's source
(GitHub `Apollounknowndev/lithostitched`, branch `21.1`, commit `38779fe`, "1.8.0 done", MIT; no 1.8.1 commit is
public, and the local clone in `reference/source/lithostitched` is 1.4.7) and confirmed method by method in the
installed 1.8.1 jar with javap:

- `InjectorBiomeSource.getNoiseBiome` makes one `HashMap<DensityFunction, Double>` per lookup and passes it to every
  injector; `ParameterMap.matches` reads a density condition as `densities.computeIfAbsent(df, compute)`. So **each
  distinct density function is already computed at most once per lookup**, and a condition that fails ends its
  injector early.
- The memo's keys are record trees: a `DensityFunctions.HolderHolder` around a direct holder around the function's
  whole definition. A record's `hashCode` walks the tree on every call. The pack has 129 `force_placement`
  injectors (104 pools naming `faetouched:pool/dist` and `faetouched:pool/pick`, 25 cave zones naming
  `faetouched:cave_zone/pick`; counted from the files, 2026-12-03), all tried on every lookup. **That hashing is
  18.7% of worker time in that profile**, about as much as the functions it saves computing; timed, removing it
  gained nothing measurable on top of the order fix (batch 3), so the profile overstated its cost there.
- One `lithostitched:cellular` sample makes a new `WorldgenRandom(new LegacyRandomSource(0L))`, re-seeds it for each
  of the 9 neighbouring cells (27 for a 3D function) and draws the cell's point and value: 9 re-seeds and 27 draws for a
  2D sample, 27 and 108 for a 3D one, all through an atomic seed. `faetouched:pool/pick` names `faetouched:pool/cell` twice (it is `x - floor(x)` of the cell value
  times 997), and nothing memoises inside a function, so a lookup that reaches the pool conditions samples the 2D
  grid twice, more when `pool/dist` is reached. In `off-1` the 2D samples are 16.8% and the cave zones' 3D sample
  1.2%.
- No data-only fix is exact: the vanilla cache markers (`cache_once`, `flat_cache`, `cache_2d`) do nothing outside
  a `NoiseChunk`, there is no density function that computes a fraction from one reference, and a map's iteration
  order cannot be set from JSON.

A side observation for whoever looks for the cause of the per-launch speed levels (the assessment's A4): the
cellular function's share is 19.2% in the fast launch's profile and 33.7% in the slow one's, and in the slow one
`sample2D` and the random source no longer appear as frames (inlined into `compute`). The same code is compiled
differently between launches. That is a lead, not a finding.

### What was built

Two fixes in Faetouched Fixes 1.4.0, both pinned to Lithostitched `1.8.1`, each with an off switch
(`-Dfaetouched.fixes.<id>=false`) and a verify mode (`-Dfaetouched.fixes.<id>.verify=true`):

- **`litho_density_memo`**: the per-lookup `HashMap` becomes an `IdentityMemo`, a subclass whose `computeIfAbsent`
  finds a key by `==` in a short array. Values are still what Lithostitched's own function computes. Verify mode
  also runs the original `HashMap.computeIfAbsent`, compares bits and answers with the original's value.
- **`litho_cellular_cells`**: `sample2D` and `sample3D` answer from `CellularCells`: a neighbourhood's cell points
  are drawn once, by the same calls in the same order, kept in a lock-free table of 4,096 entries shared by all
  threads (keyed by seed, salt, grid size, jitter and grid cell; emptied when a server stops), and the original's
  distance loop runs over them with the same float arithmetic and order. A function with a cell `condition` keeps
  the original code. Verify mode lets the original run and compares bits.

Unit tests (`node tools/fixes.js build`): `CellularCellsTest` compares with a copy of Lithostitched's loops, bit for
bit, over about 1.4 million samples (the pack's three functions on the benchmark's land, random settings and seeds,
negative coordinates, far more neighbourhoods than the table holds), with a control that the reference depends on
each input; `IdentityMemoTest` checks one compute per key, no `hashCode` call, the same answers as a `HashMap`, and
that verify mode catches a function that answers differently twice.

### What it should save (an estimate, not a result)

In `off-1` the two fixes remove the 18.7% of hashing and most of the 19.2% of cellular sampling: at most 37.9%
of worker time there (18.7% + 19.2%), 47.5% in `on-1` (13.8% + 33.7%). Spark inflates deep, short frames, so the real share is probably
smaller.

### Runs

Exact: both fixes ran in the order fix's two functional runs and in batch 1 over the full square in verify mode, 0
mismatches (memo 87,124,304, 155,360,214 and 762,558,665 checks; cells 199,155,619, 157,949,973 and 55,282,052).

**Timed (batch 3, below): they add nothing measurable on top of the order fix.** In one window, interleaved, four
launches each: order fix + memo 5.18 chunks per CPU second, order fix + cells 5.26, all three 5.12. If the memo saved
real CPU, the setups with it (5.18, 5.12) would beat the one without (5.26); if the cells did, 5.26 and 5.12 would
beat 5.18. Neither holds: the differences are inside one setup's own launch-to-launch spread (4.84-5.56). The order
fix alone ran in batch 2 (5.05), another window with more load on the machine, so against it the comparison crosses
windows (see batch 3's caveats).

**Why the profile promised more:** in the launches with the order fix on and the memo off, the profiled square ran
about twice as long as the timed one (89.7 against 45.8 s with the order fix alone, 83.0 against 43.4 s with order
+ cells: 1.96x and 1.91x), while with the memo it ran about 1.4-1.5x as long (order + memo 59.3 against 39.7 s, all
three 59.5 against 42.2 s). One profiled square each. So in those launches spark inflated the deep record hashing
(`PerlinNoise.hashCode` and its `double[]` copies) well beyond its timed cost, and batch 2's "24% of worker time"
for it was mostly the profiler's weight. **It does not hold for every launch:** `b111-off-1` (no fix), whose profile
gave the hashing 23.1%, slowed only 1.39x under spark (105.2 against 75.8 s), no more than the memo setups, so its
share is not shown to be inflated; the fast launch `companion2/off-1` of 2026-12-03 slowed about 2.25x (49.1 against
21.8 chunks per second, squares of different sizes). The mechanism is not established (spark's Java sampler takes
its stacks at safepoints). **Resolution:** with four launches a setup, a gain below about 6% would not have shown;
"nothing measurable" means no more than that.

## Timed: batch 3, A1 on top of the order fix, and the pinned heap (2026-12-13, from 11:53 local)

`run.js --keep-region --profile --rounds 4 --variants b111-order-memo,b111-order-cells,b111-all,b111-all-heap`, the
same jar (built at `57147f96`), interleaved, 16 runs, radius 384. A second quiet window (opened 18:53 UTC): no run
overlapped, no game; the suite's sessions held to the same conditions as batch 2's window, and the machine was
quieter (0.6-1.6 other busy cores against batch 2's 1.4-3.4). The whole batch took 31 minutes (about 1.7 minutes a
run plus round 1's profiled square), half of the 65 estimated.

| Round | order + memo | order + cells | all three | all three, heap pinned |
|---|---|---|---|---|
| 1 (then profiled) | 5.45 (440.5 s, 1.2) | 5.12 (468.9 s, 1.3) | 5.56 (431.8 s, 1.5) | 5.52 (434.6 s, 1.0) |
| 2 | 4.94 (485.7 s, 1.2) | 5.41 (444.2 s, 1.6) | 4.99 (481.5 s, 0.6) | 5.91 (406.0 s, 0.6) |
| 3 | 5.33 (450.3 s, 1.2) | 5.02 (478.2 s, 1.2) | 4.84 (496.5 s, 1.6) | 5.88 (408.1 s, 1.2) |
| 4 | 5.01 (479.7 s, 1.0) | 5.48 (438.4 s, 1.3) | 5.09 (471.6 s, 0.7) | 6.19 (387.6 s, 1.4) |
| **Mean** | **5.18** | **5.26** | **5.12** | **5.88** |

Chunks per CPU second (server CPU seconds for 2,401 chunks, other busy cores). Wall-clock chunks per second
(`compare.js --base b111-off`): 56.9, 56.1, 55.6 and 58.7. Every run's fixes log shows exactly its setup's fixes
armed; every `b111-all-heap` report says "8 GB heap (starting at 8 GB, -Xms)". `compare.js` grouped the three
hyphenated setups as `off` until its setup pattern allowed hyphens (fixed in this commit).

- **The pinned heap pays: +15%** (5.88 against `b111-all`'s 5.12 in the same window, interleaved; ahead in rounds 2-4 by
  0.9-1.1 and level in round 1, 5.52 against 5.56; wall-clock 58.7 against 55.6 chunks per second, only +5.5%; against all 12 launches without it in this window,
  about +13%; four launches against four). The server
  starts at 8 GB instead of the JVM's default (about 1/64 of the machine's memory) and never resizes. G1's marking
  threads' own time was not read (spark samples Java threads only, and the analyst's thread sampler starts a flight
  recording), so whether the gain is the concurrent marking the analyst saw is unconfirmed. It is a JVM setting, not
  a fix: for the author's game it means `-Xms` equal to `-Xmx` in Prism's JVM arguments (the client was not
  measured).
- **A1 adds nothing measurable** on top of the order fix (A1's "Runs" above, with why the profile promised more).
- **Biomes:** every run's centre region identical to `b111-off-1` in all 1,572,864 cells, except `b111-order-cells-4`,
  which is identical to `diag/d3/off-1`: the same chunk and the same no-fix outcome as `b111-order-4` in batch 2.
- **Caveats:** batch 3 has no run of the order fix alone, so A1 against it crosses windows (batch 2's 5.05 under more
  load); and the B-111 batches use a 2,401-chunk square (radius 384) where the Unium batches of 2026-12-03 and
  2026-12-12 used 4,225 chunks (radius 512), so chunks per CPU second from the two are not comparable without that
  said. The suite installed new jars after this batch (Heddle 0.11.1, Stint 0.3.1, Knack 0.3.2), so any later batch
  needs its own baseline runs.

## The re-profile after the Lithostitched fixes (for the author)

From `b111-off-1` (no B-111 fix) and `b111-all-1` (all three fixes), spark, round 1's profiled square, C2ME worker
threads, shares of their busy samples. Spark's inflation of the deep record hashing (batch 3, above) was seen in the
launches with the order fix and without the memo, not in `b111-off-1`, so this table's shares for it are given as
measured; `b111-all-1` has no such hashing left, so nothing in its column depends on that question.

| Frames | no fix | all three fixes |
|---|---|---|
| every noise-biome lookup (`InjectorBiomeSource.getNoiseBiome`) | 64.2% | 41.6% |
| - `ParameterMap.matches` | 42.5% | 6.2% |
| - - the memo's hashing | 23.1% | 0.0% |
| - - `CellularDensityFunction` | 16.5% | 0.6% |
| - `Climate.Sampler.sample` (in the injector source and again inside the base lookup) | 18.0% | 30.1% |
| - the base lookup (`MultiNoiseBiomeSource.getNoiseBiome`) | 10.0% | 16.5% |
| features (`applyBiomeDecoration`) | 17.5% | 26.7% |
| noise fill (`fillFromNoise`) | 11.5% | 15.1% |
| carvers | 7.9% | 12.2% |
| surface rules (`buildSurface`) | 3.7% | 6.2% |

Biome lookups by caller, all three fixes on: **the SURFACE step 29.4%** (Oh The Biomes We've Gone's extensions
asking the biome source for biomes the chunk and its neighbours already store), the BIOMES step 6.6%, the aquifer
2.3%, features 3.0%, carvers 0.3%. Streams Reflowing's sampler thread: about 29 s of busy samples beside the workers'
462 s. The largest items left: the SURFACE step's lookups (29%), features (27%), the climate sampling inside every
lookup (30%, overlapping the first), noise fill (15%) and carvers (12%).

**Opinion on A2 (an exact biome cache shared by threads), revised 2026-12-13 after A3 was found not exact (history:
the counts of 2026-12-16 answered it, and the author dropped A2 that day):** with
A3 out, the SURFACE step's 29% is unaddressed again, and a cache of the biome source's own answers is the only exact
way left to reach it (A3's option (b), below, is a narrow form of the same cache). Whether it pays is not known:
Oh The Biomes We've Gone already keeps a map of answers for each call, so a cache would gain only where the same
position is asked again across calls: neighbouring chunks' SURFACE steps asking the same positions (each looks past
its own chunk), and the SURFACE step, aquifer and features asking positions already answered. Neither rate has been
measured, and a shared cache costs a concurrent lookup on every call. The BIOMES step's lookups are each a first
computation and out of any cache's reach. So: **not to build blind.** If the author wants A2 pursued, the first
step is cheap: count those repeats in one functional start (a counting-only mode that changes no answer), and build
the cache only if the hit rate promises more than its own cost. Two smaller exact candidates seen in this profile
are listed for the author's choice, not built: the climate point is sampled twice per lookup (once by
Lithostitched's injector source, again inside the base lookup), about half of the 30% if the base lookup reused it
(2026-12-16: Unium already does this in the author's pack, "The climate point" at the end);
and the heap pinning above, a JVM argument with no code at all.

## A3: the SURFACE step from stored biomes is not exact (2026-12-13)

The re-profile put the SURFACE step's lookups at 29% of worker time with the Lithostitched fixes on, so A3
(`surface_stored_biomes`, half-built since 2026-12-03) was finished far enough to test: put back in `Fixes.ALL`,
the runner given `b111-all-a3` and `b111-all-a3v`. Checked first, in the installed jars:

- Oh The Biomes We've Gone 2.6.3's `ChunkStatusTasksMixin.injectExtensions` runs its crag garden and basalt barrera
  extensions with a `BiomeManager` whose source is `generator.getBiomeSource().getNoiseBiome(x, y, z,
  level.getChunkSource().randomState().sampler())`: exactly the source and sampler A3's scope compares.
- Vanilla 1.21.1's `WorldGenRegion.getChunk` reads a chunk at the step's `directDependencies` status for its
  chessboard distance, through `getChunkIfPresentUnchecked`: the rule A3's `Scope.chunk` copies. (A unit test of that
  rule against the real generation pyramid could not run: `Bootstrap` needs FML's mod list, which a unit test has
  not.)

**The functional start** (`run.js --keep-region --rounds 1 --radius 128 --variants b111-all-a3v`, 2026-12-13 about
12:40 local, `minecraft/local/unium-bench/b111-a3func/`): the fix armed (the `minecraft` pin is accepted),
`ChunkStatusTasksMixin` and `InjectorBiomeSourceStoredMixin` applied, and the scope caught the extensions' lookups
(144,097 checks: `@WrapMethod` does enclose the other mod's injection). The three Lithostitched fixes: 0 mismatches
again (151,150,590, 125,569,216 and 218,391,647 checks). **A3: 14 mismatches in 144,097 checks.** At those
positions the chunk's stored biome is not what the biome source answers: stored `minecraft:deep_ocean` where the
source gives `minecraft:ocean` (quart 49961, 8, 49969), stored `minecraft:beach` where it gives
`minecraft:stony_shore` (49998, 9, 50011) and `minecraft:ocean` (50003, 9, 50015, asked eight times among the
ten logged): borders between vanilla biomes, about 0.01% of the lookups.

So answering the extensions from stored biomes would change what they see at a few border positions: a change to
the world, which the brief rules out. **A3 is parked again as it was** (left out of `Fixes.ALL`; its code unchanged
on the branch; the runner's A3 setups removed again). Not chased then: why the stored biome differs from the source's
answer there (the count of 2026-12-16 found that the source itself gives two answers at some of those positions, probably where two
biomes are equally close, "A2"). The BIOMES step samples the climate through the chunk's own caches, and here through zfastnoise's
`FastBiomeGen.populateBiomes` and Lithostitched's re-wrapped injector, any of which could give a border cell
another answer; the world's stored biomes are what players see, so this is a difference between the extensions'
view and the world that exists today, unchanged by B-111.

Options for the author (nothing built): (a) leave A3 out; (b) an exact variant that remembers the source's own
answers during one SURFACE step instead of reading stored ones (exact by construction, but Oh The Biomes We've Gone
already keeps a per-call map of its own, so the gain is unknown and would need its own profile); (c) find the cause
of the border difference first (a diagnostic run without zfastnoise would show whether it is that mod).

## A2: the repeated lookups counted (2026-12-16)

**Dropped by the author on 2026-12-16** ("Skip the biome cache"), after the second count, with Unium in (below).

The author's answer of 2026-12-16: count first. **The repeats A2 was meant for are there, and catching them needs no
cache shared between threads:** in the surface step 90.6% of the lookups ask for a position the same source and
sampler have already answered, nearly always on the same thread, and 256 remembered answers a thread catch 86.8%.

**How it was counted.** The probe `biome_lookups` (`BiomeLookupTrace`, `BiomeLookupProbeMixin`; not a fix, not in
`Fixes.ALL`, listed only with `-Dfaetouched.probe.biome_lookups=true`) writes a record for every outermost
`InjectorBiomeSource.getNoiseBiome` (it is in git at `577e6b7b` and was taken out of the code afterwards: the
counter is not merged): position, start and end on one shared clock, time, thread, generation step, the
identity of source and sampler, and the answer. `prototypes/unium-bench/lookups.js` replays it. Two runs of
`run.js --keep-region --rounds 1 --variants b111-count` (benchmark seed, radius 384, 2,401 chunks, the three
Lithostitched fixes on; `minecraft/local/unium-bench/b111-count` and `b111-count2`), both without another headless
server but on a busy machine (10.0 and 6.2 other busy cores). Biomes in both identical to `b111-off-1`. Between the
runs the probe was changed (below); the shares of lookups agree to within 0.5 points, the carvers' and structures' to
within 1.1. Figures are the first run's, the second's in brackets where they differ by more than 0.4 points. Counted: lookups inside the square and 256 blocks around it, 6,122,145 (6,123,080) of
6,494,439 (6,530,816).

| Step | Lookups | Of all | Of lookup time | Asked there before, by any | Same source and sampler | - same thread | - another thread |
|---|---|---|---|---|---|---|---|
| BIOMES | 4,646,400 | 75.9% | 33.5% (34.0%) | 0.2% | 0.0% | 0.0% | 0.0% |
| SURFACE | 734,750 | 12.0% | 37.8% (39.3%) | 100.0% | **90.6%** | 87.7% | 2.9% |
| Aquifer | 524,206 | 8.6% | 15.2% (12.7%) | 99.3% | 0.0% | 0.0% | 0.0% |
| Features | 181,303 | 3.0% | 10.3% | 87.0% | 56.1% | 30.1% | 26.0% |
| Carvers | 14,944 | 0.2% | 1.2% | 68.8% (67.7%) | 66.7% (65.7%) | 28.4% (27.4%) | 38.3% |
| Structures | 13,220 | 0.2% | 0.9% | 35.3% | 35.3% | 15.5% (16.1%) | 19.7% (19.2%) |
| Other threads (Streams Reflowing's) | 7,322 | 0.1% | 1.1% (2.0%) | 1.7% | 1.7% | 0.8% | 1.0% |
| **All** | 6,122,145 | | | 23.5% | **12.8%** | 11.5% | 1.3% |

Only "same source and sampler" is a repeat a cache may answer. In the BIOMES step every chunk asks its own clone of
the source through its own cached sampler, each position once, so nothing there repeats; the aquifer asks the plain
source through its chunk's sampler, also each position once. The surface step, carvers, features and structure starts
share one source and one sampler.

| Cache | Surface lookups answered | All lookups | Lookup time |
|---|---|---|---|
| unlimited, shared | 90.6% | 12.8% | 41.6% (42.4%) |
| 1,048,576 entries, shared | 90.5% | 12.7% | 41.4% (42.2%) |
| 65,536, shared | 90.3% | 12.5% | 40.6% (41.3%) |
| 4,096, shared | 89.1% | 11.8% | 38.3% (39.0%) |
| 4,096 a thread | 87.6% | 11.4% | 37.0% (37.7%) |
| 1,024 a thread | 87.4% | 11.3% | 36.6% (37.4%) |
| **256 a thread** | **86.8%** | 11.2% | 35.9% (36.8%) |

(Direct-mapped, the newest entry wins: what a simple table would do. A perfect least-recently-used cache is at most
2.1 points better at any size.)

**The most it could save: about 7-8% of the server's CPU**, less the cache's own cost (one comparison a lookup). The
trace has the time each lookup took, so the repeats that 256 entries a thread answer can be added up:

| | First run | Second run |
|---|---|---|
| As timed | 63.1 s | 38.2 s |
| - of that, in hits over 1 ms | 27.5 s in 3,661 | 5.1 s in 1,512 |
| Each hit counted at most 1 ms | **39.3 s** | **34.7 s** |
| Each at most 200 microseconds | 33.1 s | 31.5 s |

The time is elapsed, not CPU: on a loaded machine a lookup that is interrupted counts with its whole wait, which is
the difference between the runs (10.0 other busy cores against 6.2). Capped, they agree. A whole square takes about
470 CPU seconds (batch 3's `b111-all`, quieter runs): 39.3 and 34.7 s are 8.4% and 7.4% of it. The spark profile says far
more, 26% of worker time (the surface step's lookups at 29.4%), but it said 24% for the memo's hashing, which timed
gained nothing (A1), so it is not used here.

**The same question can have two answers, in the game as it is.** Outside the BIOMES step 115,142 positions were asked more
than once of the same source and sampler, and 31 of them got more than one answer, 17 within one thread (30 of 115,350
in the second run). Vanilla's `Climate.RTree.search` starts from the thread's last result and takes another biome only when it is
strictly closer (read in the 1.21.1 client jar with javap), so where two biomes are equally close the answer depends
on what that thread asked before. All are border pairs (ocean and deep ocean, beach and ocean, beach and stony shore,
and a few of Biomes O' Plenty's, Regions Unexplored's and Oh The Biomes We've Gone's). That the 31 are such ties is the reading
that fits; the distances were not measured. What follows:

- **A cache is as exact as the game, not more.** It returns an answer the source gave for that position on that
  thread. At a tie the game might have given the other one; and since a hit skips the search, the thread's last
  result differs afterwards, which can tip a later tie. A verify mode would see such positions as
  mismatches: replaying the table of 256 a thread on both traces gives 31 in the surface step a square, or 8 if it keeps
  the newest answer instead of the first. So it would have to tell a tie from a real difference by the distances.
- **A3's mismatches are probably partly this.** Two of its three logged positions, (49961, 8, 49969) and (49998, 9,
  50011), are among the 31; of the third, (50003, 9, 50015), only the height 11 is. A3 stays parked, the author's call.
- **The benchmark chunk whose biomes differ between launches** (12489, 12511; batch 2) is not among them, so a tie is
  only a candidate for its cause.

**Opinion: worth one try, as a small table for each thread, not as A2 was drawn, and with modest hopes.** 256 to 1,024
answers a thread, keyed by position, source and sampler, outside the BIOMES step, catch over 95% of what any cache
could in the surface step, without locks, sharing or much memory. This is A3's option (b) with its gain now known. But
7-8% at most is close to the 6% or so that four launches a setup can show (A1's "Runs"), so a batch for it needs eight
or more launches each way (about half an hour of a quiet machine), and it should ship only if that shows a gain. Reusing
the climate point, which he has already chosen to try, would make every repeat cheaper and so leave this less to save
(it turned out that Unium already does that in his pack, where at most about 1.5-2% is left, and the author dropped A2:
"A2 counted again with Unium in", below). My earlier doubt, that Oh The Biomes We've Gone's own map leaves little to
gain, was wrong: that map does not stop the repeats. Why it does not was not looked into.

**Put right on the way:** the probe's first version kept twelve sample call stacks of lookups it could not name.
They came from Streams Reflowing's threads, so they held that mod's class names, and its notice refuses analysis. The
samples were deleted from the results, and the probe now keeps no stack text and passes over that mod's threads and
frames. Nothing of it was read or used.

## The climate point: Unium already reuses it, so nothing was built (2026-12-16)

The author chose to try it ("Yes, after the order fix"): Lithostitched's `InjectorBiomeSource.getNoiseBiome` samples the
climate at a position, then asks the base source, which samples the same sampler at the same position again.

**It could be exact, by reading.** Of the mixins found on `Climate$Sampler` (Streams Reflowing's jar was not looked at),
forgified-fabric-api's adds a seed field and an End noise and leaves `sample` alone; Unium's is the one below. C2ME swaps
the sampler's density functions for compiled ones. TerraBlender replaces the base lookup's body and samples once more;
Alex's Caves samples before it, at the same position and, for some positions, at its biome cell's centre. All of these
call `sample`, and none replaces its answer.

**But Unium 2.0.1 already does it.** `ClimateSamplerMemoMixin` on `Climate$Sampler.sample` keeps each thread's last answer
and returns it when the next call has the same sampler object and position: the planned fix, placed where it also serves
TerraBlender's and Alex's Caves' samples. It is on by default (`-Dunium.climateMemo=false` turns it off; the author's
`instance.cfg` sets no `unium.` property) and is in the companion set his game runs. It stands down when another mod's mixin
changes `Climate$Sampler`, and forgified-fabric-api has one there, so reading alone suggested it was off. Why it stays on was not looked into.
Two headless starts of the full pack with Unium as companion settle it (289 chunks, `run.js` setups `on-stats` and
`on-stats-nomemo`, Unium's counters on; for reading, not timing). The counters are kept in the main folder (git-ignored),
`minecraft/local/unium-bench/b111-climate-stats/on-stats-1/unium.log` and `on-stats-nomemo-1/unium.log`:

| Start | At server start | At server stop |
|---|---|---|
| as shipped | 593,280 climate samples repeated from memory | 1,715,968 |
| `unium.climateMemo=false` (the control) | "climate memo off" | "climate memo off" |

What follows:

- **Nothing to build.** With the memo on, the base lookup's sample is answered from memory unless another position was sampled
  in between, which of the code read only Alex's Caves does, at some positions. How many that leaves was not counted.
- **The profile's share was the benchmark's, not the game's.** Every `b111-*` setup leaves Unium out, so the 30.1% for climate
  sampling, and the "about 15%" drawn from it, describe a pack without Unium.
- **A2's 7-8% is too high for his pack,** since a repeated lookup there already costs one climate sample less. By how much was
  counted afterwards: at most about 1.5-2% is left (next section). Unium does not catch A2's repeats itself: its "surface biome grid" gave 0 answers in the same start.
- **The order fix was also measured without Unium.** Nothing read in Unium touches the order Lithostitched tests parameters in,
  so its gain should hold; batch 4 measured it beside Unium afterwards, and it does (the last section). Any further batch should keep Unium in.

## A2 counted again with Unium in (2026-12-16)

The author's word: "Recount with Unium on." **The repeats are all still there, but Unium has made them cheap: a table of
256 answers a thread could now save at most about 1.5-2% of the server's CPU, not 7-8%.**

**How.** The same probe (from `577e6b7b`, put back for these runs only, never committed), square and seed as the first count,
Unium 2.0.1 as C2ME's companion, the order fix on. Two differences from the first count besides Unium: A1's two fixes were on then and are
off now (parked), and Unium's counters were on in all three runs (`-Dunium.stats=true`). Two runs with Unium as the author has it, one with `unium.climateMemo=false` as the control (a second control was
stopped in its first minute to free memory for another session's runs). No other headless server; 4.2 to 5.0 other busy
cores. Biomes in all three identical to each other, and the first's to `b111-off-1`. Kept in
`minecraft/local/unium-bench/b111-count-unium/` (main folder, git-ignored): traces, `unium.log`, `lookups-*.json` and
`probe-and-setups.patch`, which rebuilds the probe.

**Measured: the probe still sees every lookup.** The surface step asked exactly 734,750 times and the BIOMES step 4,646,400
times in every run, as without Unium; all steps together 6,121,583, 6,123,660 and (control) 6,124,574 against 6,122,145 and
6,123,080. Unium's own surface biome grid gave 0 answers in each, so nothing is answered before Lithostitched's source.

**Measured: the repeats are the same.** Share of each step's lookups that the same source and sampler had already answered:

| Step | Without Unium (two runs) | With Unium (two runs) | Climate memo off |
|---|---|---|---|
| SURFACE | 90.6%, 90.6% | 90.6%, 90.6% | 90.6% |
| - on the same thread | 87.7%, 87.7% | 87.7%, 87.7% | 87.7% |
| BIOMES, aquifer | 0.0% | 0.0% | 0.0% |
| Features | 56.1%, 56.4% | 55.9%, 56.3% | 56.6% |
| Carvers | 66.7%, 65.7% | 66.1%, 66.9% | 65.6% |
| Structures | 35.3%, 35.3% | 35.3%, 35.2% | 35.3% |
| **256 answers a thread catch, of SURFACE** | 86.8%, 86.8% | **86.8%, 86.8%** | 86.8% |

**Measured: what a lookup costs, and what those 256 answers would have saved** (elapsed time, so waits on a loaded machine are in it):

| | With Unium (two runs) | Climate memo off | Without Unium (two runs) |
|---|---|---|---|
| A lookup in SURFACE, on average | **13.5 and 14.3 microseconds** | **48.0** | 90.4 and 55.6 |
| A lookup in the BIOMES step | 5.8 and 6.4 | 6.3 | 12.6 and 7.6 |
| Time in the hits of 256 a thread, all steps | 8.4 and 8.9 s | 32.8 s | 63.1 and 38.2 s |
| - each hit counted at most 1 ms | **7.8 and 8.2 s** | 29.0 s | 39.3 and 34.7 s |
| Server's CPU in the timed square | 570 and 554 s | 603 s | 660 and 650 s |
| Other busy cores | 4.2 and 5.0 | 5.0 | 10.0 and 6.2 |

So the climate memo alone cuts a surface lookup to under a third (one control run). The two columns without Unium ran on a busier
machine with A1's fixes on, so they are there for the order of size only.

**Inferred: the ceiling.** 7.8 and 8.2 s are 1.4% and 1.5% of those runs' CPU. The probe itself costs CPU, which makes that share too
small; against the 470 CPU seconds the first count used (a pack without Unium and without the probe) it is 1.7% for both. The time is
elapsed, not CPU, which makes it too large. **So at most about 1.5-2%, before the table's own cost**, which is one comparison and one
store on about 1.5 million lookups: small, not measured. The figure stays as it is, inferred: with A2 dropped, the timed batch is not needed to refine it. The spark profile is not used: it has overstated small, frequent calls before (A1's "Runs").

**Dropped by the author, 2026-12-16** ("Skip the biome cache"), as this count's opinion advised. The best case is about 2%, and a batch of eight launches a side cannot show less than roughly 6% even between two setups
that both have the order fix (sd about 0.3 on 5 chunks per CPU second), so it could never be shown to work. It would still add a mixin on
another mod's hot path to keep up with each Lithostitched update, and a tie between two biomes could fall differently ("The same
question can have two answers", above).

## The order fix with Unium in: how batch 4 will be judged (written 2026-12-16, before the batch)

**Run on 2026-12-16** on the author's word, after one short trial start of each setup; the result is in the next section. The rule
below is unchanged since before the batch; only the words on what `compare.js` prints were made more exact afterwards.

The author's word (2026-12-16): "test the order fix with Unium on." The pack as installed: Faetouched Fixes 1.10.0 from
his mods folder, Unium 2.0.1 as C2ME's companion, nothing left out beyond the headless tier's own drop list. Two setups
that differ only in `-Dfaetouched.fixes.litho_parameter_order`: `unium-order-on` and `unium-order-off`. Unium's counters
are off in both (they could cost time); that its climate memo is live was shown by untimed starts ("The climate
point", above).

    node .tasks/B-111/prototypes/unium-bench/run.js --rounds 8 --variants unium-order-off,unium-order-on --radius 384 --keep-region --out minecraft/local/unium-bench/b111-unium

- **The measure:** chunks per CPU second of the server during the timed square, mean and sd of each side, and the
  difference with its 95% interval (Welch; computed separately, since `compare.js` prints each run, the mean, the sd and the percentage, but no interval). Wall-clock chunks per second comes second: other programs move it.
- **The fix gains with Unium in** if that whole interval is above zero. If it holds zero, the batch does not show a
  gain, and that is what is written, whatever the means say. The size reported is the interval, not only the mean.
- **What eight launches a side can see:** with batch 2's spreads (sd about 0.7 off, 0.3 on) the measured difference must
  reach about 0.6 chunks per CPU second, roughly 17% of the off side, to count. A true gain of exactly 0.6 would pass only
  about half the time, so a batch that shows none does not rule out a gain of that size. Batch 2's gain was 1.49.
- **Left out:** runs marked OVERLAPPED, and runs where the switch or Unium's companion role is not as meant
  (`fixes.log`, `unium.log`). Nothing is left out for being slow or fast. Runs with more than 5 other busy cores stay
  in, are named, and the result is also given without them. Below six good runs on a side, the missing ones are run again.
- **No `--profile`:** `/biome bench profile` samples the call stacks of every thread, Streams Reflowing's among them, and that mod is
  not to be recorded.
- **Not compared with the batches of 2026-12-13** in absolute numbers: another jar, another day, Unium in.
- **Biomes:** `biomes.js` on `unium-order-off-1` against `unium-order-on-1`. A difference only in chunk (12489, 12511),
  which differs between launches without the fix too, is no finding against it; any other is.

## Batch 4: the order fix on against off with Unium in (2026-12-16, 22:13 to 22:44 local)

**With Unium in, the order fix gains clearly: 5.48 against 3.19 chunks per CPU second, +2.29, 95% interval +1.93 to +2.66
(72% more, 95% interval 55% to 93%).** The whole interval is above zero, which is what the rule above asked for. By the clock 61.2
against 34.5 chunks per second, +26.7, interval +21.2 to +32.2 (77% more, 53% to 111%). The percentages' intervals are those of the
ratio of the two means (Fieller's method, unequal variances), wider than the difference's interval divided by 3.19, because the mean
without the fix is itself uncertain; the same test on the logarithms gives 55% to 93% too.

| In launch order | Seconds | CPU seconds | Chunks/s | Chunks per CPU second | Other busy cores |
|---|---|---|---|---|---|
| off-1 | 49.6 | 616.3 | 48.4 | 3.90 | 0.9 |
| on-1 | 40.1 | 457.7 | 59.9 | 5.25 | 1.4 |
| off-2 | 63.7 | 702.8 | 37.7 | 3.42 | 0.7 |
| on-2 | 39.2 | 452.7 | 61.3 | 5.30 | 1.1 |
| off-3 | 67.6 | 711.1 | 35.5 | 3.38 | 1.2 |
| on-3 | 39.6 | 454.3 | 60.6 | 5.29 | 1.1 |
| off-4 | 78.6 | 827.4 | 30.6 | 2.90 | 0.9 |
| on-4 | 38.8 | 417.1 | 62.0 | 5.76 | 1.1 |
| off-5 | 85.5 | 888.3 | 28.1 | 2.70 | 1.0 |
| on-5 | 38.5 | 428.9 | 62.4 | 5.60 | 1.2 |
| off-6 | 71.2 | 731.9 | 33.7 | 3.28 | 1.2 |
| on-6 | 38.9 | 421.6 | 61.8 | 5.69 | 1.2 |
| off-7 | 86.1 | 891.9 | 27.9 | 2.69 | 1.3 |
| on-7 | 39.6 | 419.7 | 60.6 | 5.72 | 2.3 |
| off-8 | 69.9 | 738.6 | 34.4 | 3.25 | 1.4 |
| on-8 | 39.2 | 456.5 | 61.3 | 5.26 | 1.1 |
| **off, mean (sd) of 8** | | | 34.5 (6.6) | **3.19 (0.41)** | |
| **on, mean (sd) of 8** | | | 61.2 (0.8) | **5.48 (0.23)** | |

**Measured:**

- All 16 runs count: 2,401 chunks each, exit 0, none OVERLAPPED, none with more than 2.3 other busy cores. `fixes.log` shows the
  switch as meant in each (armed in the eight `on` runs, skipped in the eight `off`), and `unium.log` shows Unium as C2ME's companion in all 16.
- The two sides do not meet: the slowest launch with the fix (5.25) is faster than the fastest without it (3.90).
- The spread is far smaller with the fix: by the clock 59.9 to 62.4 chunks per second, against 27.9 to 48.4 without it.
- **Biomes:** `biomes.js` on the centre region of `off-1` against `on-1`: 1,024 of 1,024 chunks and all 1,572,864 cells identical, its
  control passed. `off-5` against `on-5` came out the same, as did one pair within each side.

**Inferred:**

- The fix still matters with Unium in because Unium makes a lookup's climate sampling cheap, while Lithostitched's injector conditions
  are still tested at every lookup, in the order the launch drew. No profile was taken, so this batch does not show it.
- No `off` launch reached the fast level (5.0 and up) that batch 2's and 2.0.1's own runs without the fix sometimes showed or came near.
  With eight draws that can be chance.

**Read together with the batch without Unium** (batch 2, above):

| Order fix on against off | Launches a side | Off, mean (sd) | On, mean (sd) | Difference (95%) | Gain (95%) |
|---|---|---|---|---|---|
| Unium left out, the branch's 1.6.0 (2026-12-13) | 6 | 3.56 (0.72) | 5.05 (0.30) | +1.49 (+0.73 to +2.25) | 42% (17% to 80%) |
| Unium in, the released 1.10.0 (2026-12-16) | 8 | 3.19 (0.41) | 5.48 (0.23) | +2.29 (+1.93 to +2.66) | 72% (55% to 93%) |

The fix gains clearly in both, and per CPU second every launch with it beat every launch without it in both. The two gains' intervals overlap, and the
batches differ in day, jar and load on the machine as well as in Unium, so they do **not** show that the fix gains more beside Unium, nor what Unium adds.

**What it does not say:** nothing about play in the author's game (one headless square of radius 384, one seed, an 8 GB heap, no
player, no client); nothing about what Unium itself gains, since it was in on both sides; and it is not to be compared in absolute
numbers with the batches of 2026-12-13. With the fix a launch's speed no longer depends on the draw, so a batch that asks what Unium
gains should need far fewer launches than before (inferred from the spread).

**The window:** quiet for three minutes before the trial starts, with 14.8 GB free; no other Java program ran when the batch started or ended,
and no run saw another headless server. Results: `minecraft/local/unium-bench/b111-unium/` (not in git); the trial starts:
`b111-unium-smoke/` (radius 128, 289 chunks, too few to time).
