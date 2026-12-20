# Why the same world generates at 3 or at 5 chunks per CPU second (B-109/B-110): the cause of the speed levels, and a separate cause for the underground

Analyst note, 2026-12-04 (UTC). Two diagnosis launches of my own (d1, d2), the twenty earlier runs' consoles and
results, the six kept region files, the two spark profiles of 2026-12-03, and the code of Lithostitched 1.8.1,
Feature Recycler 2.0.0 and DFU 8.0.16 read with `node tools/jar.js class` and `javap`. Nothing in the pack or tools
was changed. Each claim is tagged: [measured] (a run, profile, recording or region file), [code] (read in a jar or
source), [inference] (reasoned, not measured). The series was stopped by the coordinator after two launches (the
scratch server went to another project), so the decisive A/B with a fix is still to run (section 6).

## Conclusion

1. **The speed level is set by the order in which Lithostitched tests each biome injector's parameters, and that
   order is drawn anew at every launch** [code, measured]. `ParameterMap` (Lithostitched 1.8.1) keeps an injector's
   parameters in a `java.util.HashMap` keyed by DFU `Either`s, walks it in hash order and returns false at the first
   parameter out of range [code]. The keys' hashes come from identity hash codes (an enum's for climate parameters,
   deep record hashes reaching identity-hashed objects for density functions) [code], so the walk order changes
   from launch to launch while the answer, a plain AND, never does. The pack's 104 pool injectors
   (`force_placement`, tested on nearly every biome lookup) each hold two cheap climate keys and two costly density
   functions (`faetouched:pool/dist`, `faetouched:pool/pick`); the 25 cave-zone injectors one costly one
   (`faetouched:cave_zone/pick`). When a costly key comes first, every lookup pays for it: hashing the density
   function for Lithostitched's per-lookup cache (a recursive hash through C2ME/vanilla noise objects) and
   evaluating the 2D cellular function. Launch d1 (3.59 chunks per CPU s) spent 25.6% of its worker samples in that
   hashing and 9.8% in the pool cellular function; launch d2 (4.30) spent 5.8% and 0.6% [measured]. Converted to
   worker CPU per chunk that difference (about 0.064 s) is the whole gap between the two launches (0.207 against
   0.145 s) [measured, inference for the conversion].
2. **Why it holds for the whole run and why it comes in levels** [inference from code]: the order is fixed when the
   injector maps are built at server start and never changes; and because every pool injector has the same four
   (equal) keys, all 104 share one order in a launch, so the choice is all-or-nothing for the pools, and separately
   for the cave zones. A few discrete levels follow (pool order cheap or costly, cave order cheap or costly), which
   fits the observed 3.0 / 3.6 / 5.0 better than two clusters. Not yet measured: the actual key order per launch.
3. **The underground differs per launch for a different reason: feature seeds** [measured, code]. Between two
   launches biomes match in 100.00% of 1.57 million 4x4x4 cells and terrain blocks (water, air, lava, bedrock,
   sandstone, Alex's Caves stone) in 90-100% of positions, while every decoration feature lands elsewhere: ores,
   tuff/andesite/diorite/granite/gravel/dirt blobs, kelp and seagrass, Dynamic Trees, Alex's Caves and Regions
   Unexplored cave decoration (position overlap 0-15% for every feature block type) [measured]. Feature Recycler,
   which replaces vanilla's feature sorter in this pack, numbers each placed feature by its last position in a
   concatenation of every biome's feature list (ore_tuff = 5469 in a step list of 5492 entries for 86 distinct
   features) [code, measured], and that number seeds the feature's random source [code]. So any per-launch change in
   the biome order or in one biome's list shifts every seed. For the Twilight Forest dimension the biome order
   demonstrably varies (its Feature Recycler moves differ between launches: 0, 2, 8 or 14) [measured]; for the
   overworld the varying input is not yet identified (its 184 moves are identical in all 19 consoles) [measured].
   This does not explain the speed levels (fast and slow launches differ in the same way underground) [measured],
   but it is a pack bug of its own: one seed does not give one world.
4. **Ruled out as the cause of the levels**: the machine's other load, the setup, Streams Reflowing, garbage
   collection and heap sizing, console-visible startup differences, the Registrate listener race, and a different
   JIT compilation of the hot methods (details in section 3).
5. **Fixes**: a small mixin in Faetouched Fixes that makes the parameter walk deterministic and cheapest-first
   (climate keys before density functions) should make every launch at least as fast as the fast level; a second
   step removes the per-check deep hashing; and the feature numbering needs a stable order (section 4). The
   benchmark needs that first fix, or many launches per setup, before any A/B means anything (section 5).

## 1. The speed levels

### Mechanism [code]

- `InjectorBiomeSource.getNoiseBiome` (Lithostitched 1.8.1, `dev/worldgen/lithostitched/impl/worldgen/biomeinjector/
  internal/`) makes a new `HashMap<DensityFunction, Double>` per lookup, then tests the `force_placement` injectors in
  priority order (first match wins), then `dispatch_alternate_layout`, `replace_partially`, `replace_fully`.
- Each injector's `ParameterMap.matches` walks `parameters`, a `HashMap<Either<ClimateParameter, DensityFunction>,
  InclusiveRange<Double>>` built by `new HashMap<>(decoded)` in the constructor and rebuilt the same way in
  `mapAll`. For a climate key it reads the target point; for a density function it calls
  `cache.computeIfAbsent(df, d -> d.compute(ctx))`. The first value out of range returns false.
- DFU's `Either.Left.hashCode()` is `value.hashCode()` (javap of datafixerupper-8.0.16); `ClimateParameter` is an
  enum, so its hash is the identity hash of the enum constant, new at every launch. A density-function key's hash is
  the record hash of its whole tree; `CellularDensityFunction` is a record whose components include an enum
  (`ReturnType`), so that hash also changes per launch. The bucket order of the four pool keys, and of the three
  cave-zone keys, is therefore a fresh draw at every launch.
- `computeIfAbsent` hashes the key on every call, so every injector that reaches a density-function key re-hashes
  its whole tree, even when the value is already cached for this lookup. For `faetouched:pool/dist`
  (`add(cellular distance_1, mul(shifted_noise faetouched:pool_edge, 85))`) that hash recurses through
  `ShiftedNoise` -> `NoiseHolder` -> `NormalNoise` -> `PerlinNoise.hashCode()`, which hashes the octave array and
  copies the amplitude list to a new `double[]` (`AbstractDoubleList.toDoubleArray`) on each call [code, measured:
  the stacks below; which mod adds `PerlinNoise.hashCode` was not identified].
- The pack's injectors (`minecraft/kubejs/data/faetouched/lithostitched/biome_injector/`): 104 `pool/pool_NNN`
  files, `force_placement`, keys `faetouched:pool/dist`, `faetouched:pool/pick`, `continentalness`, `depth`; 25
  `cave_zone/*`, `force_placement`, keys `depth`, `continentalness`, `faetouched:cave_zone/pick` (3D cellular, grid
  256 x 96). `pool/pick` and `pool/dist` both read the 2D cellular `faetouched:pool/cell` (grid 720) [code].
  Pools are rare, so for most lookups all 104 pool injectors are tested and fail.

### Evidence [measured]

Two launches of the same `off` setup (run.js's arguments; Unium left out), d1 and d2, with a flight recording
attached from the first second (JFR, profile settings, every compilation) and every thread's CPU time sampled each
10 s. Shares are of the C2ME worker threads' execution samples during the timed square (JFR stacks are cut at 64
frames, which hides the callers of the deepest hash chains, so the caller frames below are lower bounds).

| | d1 | d2 |
|---|---|---|
| chunks/s, chunks per CPU s (run.js's method) | 34.88, 3.59 | 47.42, 4.30 |
| C2ME worker CPU, per chunk | 873 s (6.9 cores), 0.207 s | 613 s (6.5 cores), 0.145 s |
| G1 concurrent marking CPU | 162 s | 138 s |
| `Objects.hashCode` on the stack | 25.6% | 5.8% |
| `PerlinNoise.hashCode` / `ShiftedNoise.hashCode` | 19.9% / 19.0% | 4.8% / 1.8% |
| `CellularDensityFunction.sample2D` (pool cell) | 9.8% | 0.6% |
| `CellularDensityFunction.sample3D` (cave zone pick) | 1.5% | 2.3% |
| `BitRandomSource.nextInt` (the cellular functions' random) | 11.3% | 3.2% |
| `ParameterMap.matches` (lower bound) | 20.6% | 8.8% |
| self time in `Arrays.hashCode(Object[])` | 16.8% | 4.0% |

- The pool density functions are hashed and evaluated far more in d1; the cave-zone function slightly more in d2:
  the two key orders were drawn differently [measured; the order itself inferred]. The callee slices under the
  cache lambda (`ParameterMap.lambda$matches$6`) show the same: in d1 it evaluates the `pool/dist` Ap2 tree and
  hashes through `Ap2.hashCode`; in d2 that tree is absent and the cave-zone `sample3D` dominates.
- Allocation (d1, JFR samples): 70.7 GB of `double[]` from `toDoubleArray` under `PerlinNoise.hashCode`, 40 GB from
  `sample2D` (`BlockPos`), 22.7 GB from `LegacyRandomSource.<init>` (with `AtomicLong`, `MarsagliaPolarGaussian`),
  26 GB of the cache lambda's captures, of about 312 GB in the square (2.6 GB/s) [measured]. The cellular function
  builds a new `WorldgenRandom(new LegacyRandomSource(0))` per call and reseeds it for each of 9 (2D) or 27 (3D)
  cells, through a `synchronized` `setSeed` and an `AtomicLong` [code].
- The 2026-12-03 spark profiles (second, profiled square of `companion2/off-1`, a fast launch, and `on-1`, a slow
  one, same land): 169.7 s against 322.1 s under `CellularDensityFunction.compute` [measured with
  `diag/spark-subtree.js`], as the Streams Reflowing analyst found. Their self-time splits differ (setSeed in one,
  compute in the other), but spark's Java sampler stops threads at safepoints, so that split says little.
- The hot methods' JIT compilations are the same in d1 and d2 (`sample3D` C2 15.8 kB with 1.5 kB inlined,
  `sample2D` 11.8 kB / 1.2 kB, `ParameterMap.matches` 7.4 kB / 914 B, `PerlinNoise.hashCode` 3.4-3.5 kB / 751 B), all
  compiled in the first seconds of the spawn-area generation at startup [measured, `diag/jfr-compiles.js`]: the
  difference is in what runs, not in how it was compiled.
- Output is order-independent, as the AND predicts: biomes identical in every pair of region files [measured].

### What is still open

- The key order of each launch was not read directly (a probe or the fix A/B in section 6 settles it).
- How many levels there are, and how often each is drawn; whether some draw is faster than d2 (d2 still spends
  about 6% in hashing and evaluates the cave-zone function).
- Which mod gives `PerlinNoise` its `hashCode` (not C2ME's base jar by a grep; not searched further).

## 2. The underground: feature seeds, not cave biomes

### Measured (region files `sr/off-1` against `sr/off-2`, and `sr/sr-off-1` against `sr/sr-off-2`, 1,024 full chunks each)

- Biome cells (4x4x4): 0.0% differ at every height, in both pairs (`diag/region-diff.js`). The brief's suspect 1 as
  written (cave biomes laid out differently per launch) is ruled out for these pairs.
- Blocks: 10.5% differ below Y 0, 16.2% at Y 0-63, 0.3% at Y 64-127, 0.0% above 128 (off pair; sr-off pair 10.2 /
  15.4 / 0.2 / 0.0%). Differences are flat from the chunk border to its centre (4.5% in every column ring), so they
  are not neighbour overlaps at chunk borders.
- Block substitutions come in near-symmetric pairs: tuff/deepslate, andesite/diorite/granite against stone,
  gravel, dirt, packed ice, kelp/water, seagrass/water, copper ore/stone. Air below Y 64 changes by 0.2%.
- Position overlap per block type (`diag/block-overlap.js`): 0-15% for every feature-placed type (all ores incl.
  the pack's own and Create's, glow lichen, kelp, seagrass, Dynamic Trees branches and leaves, Alex's Caves bones,
  tube worms and vents, Biomes O' Plenty glowing moss and webs, Regions Unexplored prismarite, YUNG's icicles);
  90-100% for noise and carver output (water 98.2%, air 99.6%, lava 99.1%, bedrock 99.7%, Alex's Caves
  abyssmarine 99.0% and limestone 97.9%, sandstone 99.3%). So noise, aquifers, carvers and biomes repeat; every
  decoration feature gets a different random source.
- The fast `sr-off-2` differs from the slow `sr-off-1` exactly as two slow runs differ: the underground difference
  is not what separates fast from slow.

### Mechanism [code, measured]

- In vanilla, `ChunkGenerator.applyBiomeDecoration` seeds each placed feature with
  `setFeatureSeed(decorationSeed, index, step)`, the index coming from the generator's per-step feature list.
- Feature Recycler 2.0.0 (installed, `featurerecycler`) cancels vanilla's `FeatureSorter.buildFeaturesPerStep` and
  returns its own lists: per step, the concatenation of every biome's list in biome-source order, duplicates kept,
  each feature indexed by its LAST position (`indexGetter.put` overwrites) [code, source clone]. d2's dump confirms
  it in the running game: step 6 holds 5,492 entries for 86 distinct features, `minecraft:ore_tuff` has index 5469
  (first position 8, last 5469) [measured, `/b109dump`].
- So every feature's seed depends on the length of everything before its last occurrence: one biome moved in the
  biome-source order, or one feature added or moved in one biome's list, shifts the seed of every feature after it.
- What varies per launch for the overworld is not identified. Feature Recycler logs a "Moved placed feature" line
  per conflict it resolves: the overworld's 184 moves were identical, rule-setter biomes included, in all 19
  launches whose consoles I checked; the Twilight Forest dimension's moves varied (0, 2, 8 or 14 moves; six different sets of 14)
  [measured, scratch `recycler.js`]. Candidates [inference]: an injected biome or a mod-added feature list built in
  hash order (Lithostitched's `InjectorBiomeSource` keeps its `injectorsByType` in a HashMap keyed by codec
  objects; TerraBlender appends region biomes; WorldWeaver and Lithostitched both rebuild `featuresPerStep`).
  Two feature dumps from two launches settle it (section 6, run 2).

### Effect on players [inference]

The same seed gives different ores, trees and cave decoration in every launch; within one world, chunks generated in
different sessions use different feature seeds. Terrain, biomes and structures' positions are unaffected.

## 3. Ruled out as the cause of the speed levels

- Other load on the machine: 1.4-3.5 busy cores beside the server in every run, fast or slow (cpu.json) [measured].
- The setup: fast and slow launches in off, on, sr-off and sr-low alike (brief; compare.js) [measured].
- Streams Reflowing: equal reads and identical networks in fast and slow runs (Streams Reflowing note) [measured
  by that analyst].
- Garbage collection and heap sizing: the heap is never pre-sized (`-Xmx8G` only, initial 500 MB), but the slow
  spark launch had the larger committed heap (4.9 GB against 3.3 GB, spark platform statistics), and G1's
  concurrent marking ran throughout both of my launches (162 s and 138 s of CPU, a cycle every 1.5-2 s with a live
  set of about 1.6 GB) [measured]. It costs about 1.3 cores in every launch: a cost worth removing (section 4), not
  the switch.
- Startup differences visible in the console: of 3,632 normalised line kinds, one separated three fast from three
  slow consoles (Faetouched Fixes' Registrate dedupe count), and it does not follow the speed over all 23 runs
  [measured, scratch `condiff.js`, `runs.js`].
- A different JIT compilation of the hot code: same C2 code sizes and inlining in d1 and d2 (section 1)
  [measured]. JIT variation between other launches is not excluded, but it is not needed to explain d1 against d2.
- Unseeded randomness or feature races in generation: they change blocks, not cost; the underground differs in fast
  and slow launches alike [measured].

## 4. Fixes proposed

1. **Deterministic, cheapest-first parameter order in Lithostitched's `ParameterMap`** (Faetouched Fixes mixin; the
   fix for the speed levels). Redirect the two `new HashMap` in `ParameterMap.<init>` and `ParameterMap.mapAll` to
   `LinkedHashMap`, and in the constructor insert climate keys (`Either.Left`) before density-function keys
   (`Either.Right`), keeping file order within each group. Results cannot change (the test is an AND without side
   effects other than the per-lookup cache) [code]; every launch then takes the cheap path, and pool lookups stop
   at `depth`/`continentalness` before any density function is hashed or evaluated [inference]. Cost: about an
   hour plus `node tools/fixes.js` build and check. Expected: every launch at or above d2's 4.3 chunks per CPU s,
   probably at the 5.0 level (the brief's fast runs); compared with today's mean of about 3.6, roughly +30-40%
   on average [inference from the measured shares]. Confirmed by run 1 in section 6. Worth reporting upstream to
   Lithostitched with the two-line diagnosis (HashMap walk order plus deep re-hashing in `computeIfAbsent`).
   Optional data change: list `depth` first in the 104 pool files, the most selective key underground (only matters
   if the mixin keeps file order instead of sorting).
2. **Stop re-hashing density functions per check** (second step, measure after fix 1): make the per-lookup cache an
   `IdentityHashMap` and intern equal density-function instances once in `mapAll` (so the 104 injectors share one
   `pool/dist` object), or memoise `PerlinNoise.hashCode`/`NormalNoise.hashCode`. After fix 1 this cost shrinks to
   the lookups where all climate keys pass, so it may not be worth it [inference].
3. **Allocation-free cellular sampling** (Lithostitched's `CellularDensityFunction.sample2D`/`sample3D`; mixin or
   upstream PR): the same LCG arithmetic as `LegacyRandomSource` inline (seed scramble, `next(bits)`,
   `nextInt(bound)` with vanilla's rejection loop, `nextFloat`), no `WorldgenRandom`/`AtomicLong`/`synchronized`,
   no `BlockPos` per cell. Values stay bit-identical, so biomes do not move [code for the arithmetic; identity of
   results to be checked with region-diff.js]. Cuts most of the 3-11% the cellular functions take [measured share].
4. **Stable feature numbering** (the underground): first identify what varies (run 2); then either fix that input,
   or renumber Feature Recycler's lists in a mixin so a feature's index no longer depends on the biome-source order
   (for example: biomes sorted by registry key before concatenation, index = first occurrence). Either way every
   ore and tree position in new chunks changes once (existing worlds keep their chunks; decoration differs only in
   chunks generated after the change) [inference]. Dropping Feature Recycler is not an option without resolving the
   feature-order cycles it hides (184 moves in the overworld, from Twilight Forest biomes injected there) [measured].
5. **Heap** (not a cause, a cost): the server and, presumably, the client start at the JVM's default initial heap,
   and G1 kept about 3 GB committed for a 1.6 GB live set, marking continuously at about 1.3 cores in both launches
   [measured]. `-Xms` equal to `-Xmx` (or a higher initiating occupancy) would likely cut that marking [inference];
   a JVM flag the runner cannot pass, so for the planning session (headless-test.js option, Prism's JVM arguments).

## 5. Does the benchmark need changing

- Yes, before any A/B: today each launch draws its own key order, which moves chunks per CPU s by up to 60%, far
  more than any setup tested so far changes it. Either apply fix 1 first (it pins the order) and re-baseline, or
  run at least 8 launches per setup and compare distributions, not means of 2-4 [inference from measured spread].
- Record the drawn level per launch: with `diag/watch-server.ps1` beside a run, the share of
  `ShiftedNoise.hashCode` and `sample2D` in the JFR samples marks the pool order (19% / 9.8% in d1 against
  1.8% / 0.6% in d2) [measured].
- compare.js's terrain check (section hashes against the first run) fails underground for every run until the
  feature numbering is stable; judge terrain changes on biome cells and noise blocks (`diag/region-diff.js`,
  `diag/block-overlap.js`) or only after fix 4.
- headless-test.js should refuse to prepare the scratch folder while a server JVM runs there: d1's world was partly
  deleted mid-run by another session's run (section 8).
- Optional: an option to pass JVM flags (`-Xms`, JFR) so the heap can be pinned and recordings started at launch.

## 6. Runs still to make (quiet window, one server at a time), most valuable first

All from the main folder (paths below are the main folder's, where the scripts are after `task/B-109` merges).
Since the headless slots (B-143, 2026-12-11) `diag\diag-run.js` refuses to run until it is ported to them (its
header says what to change), `diag\watch-server.ps1` needs `-Slot`, and runs 2 below were made on 2026-12-03 (`d3`,
`d4`: identical feature order, 4.4% of blocks still differing; `knowledge/proposals/unium-port.md`, "Paused").
For a recording: `jfr configure --input profile --output <dir>\b109.jfc
jdk.Compilation#threshold=0ms jdk.OldObjectSample#enabled=false` with the `jfr.exe` in
`%APPDATA%\PrismLauncher\java\java-runtime-delta\bin`.

1. **Fix 1 A/B**, after Faetouched Fixes carries fix 1:
   `node prototypes\unium-bench\run.js --variants off --rounds 6 --radius 512 --keep-region --out minecraft\local\unium-bench\diag\fix1`
   (about 25 minutes). Settles causality: all six launches at or above about 4.8 chunks per CPU s with a small
   spread (today 2.9-5.4 over 14 launches), and `diag/region-diff.js` against `sr/off-1` showing 0.0% biome
   differences. If one launch stays slow, run it with `diag/watch-server.ps1` beside to see what remains.
2. **Feature order, two launches**:
   `node prototypes\unium-bench\diag\diag-run.js minecraft\local\unium-bench\diag\d3 --jfc <dir>\b109.jfc`
   and the same with `d4`; then
   `node prototypes\unium-bench\diag\featuredump-diff.js minecraft\local\unium-bench\diag\d2\off-1\b109\featuredump-2026-12-04T01-45-49-198Z.json <d3 dump>`
   (and d3 against d4). Settles what varies per launch for the overworld (biome order or which biome's list) and
   adds two JFR data points to the level model (about 6 minutes each). Can be combined with run 1's fixed jar.
3. **Order probe** (only if run 1 is ambiguous): extend the overlay to encode each injector's `ParameterMap` with its
   `CODEC` (the encoded key order is the HashMap walk order) and print it at `/b109dump`; 4-6 launches show which
   draw gives which level. Not built: the injector registry key and KubeJS's class filter for Lithostitched classes
   need checking first.
4. **Heap**: one or two launches with `-Xms8G` (needs the runner option of section 5) to price G1's continuous marking.

## 7. The scripts in `prototypes\unium-bench\diag\` (all new, all finished unless said)

| File | What it does | State |
|---|---|---|
| `mca.js` | Reads a 1.21.1 region file and chunk NBT (zlib, gzip, uncompressed; refuses LZ4 and external chunks); decodes sections' block and biome palettes | finished; used on 4 region files |
| `region-diff.js` | Two region files of the same land: biome cells and blocks differing by height band, commonest substitutions, differences by height and by distance from the chunk border | finished |
| `block-overlap.js` | Per block type, the share of positions two region files share (near 100% = same placement, near 0% = different seed) | finished |
| `watch-server.ps1` | Waits for the server JVM of the slot named with `-Slot` (required since the headless slots, 2026-12-12), starts a flight recording at once (dumped at exit, 4 GB cap), saves every thread's CPU time and the code cache every 10 s | finished; used for d1 and d2 before the slots |
| `thread-cpu.js` | CPU seconds per thread group (C2ME workers, G1 marking, G1 pauses, compilers, server thread) over the timed square, from watch-server's snapshots | finished |
| `jfr-stacks.js` | Aggregates JFR execution or allocation samples by top frame, by frame anywhere on the stack, and by stack slice from a frame up or down (`--frame`, `--down`), in a time window | finished |
| `jfr-compiles.js` | JIT compilations, failures and deoptimisations of methods matching a regex | finished |
| `jfr-heap.js` | Young GCs, concurrent cycles, pauses, committed heap and heap after GC per 10 s | finished |
| `spark-subtree.js` | In a spark profile, the time under a method, split by the self time of each method beneath it | finished |
| `diag-run.js` | One launch of run.js's `off` setup plus the feature-dump overlay, watch-server, run.js's CPU sampling (cpu.json) and the centre region file | used for d2 to d4; since the headless slots (2026-12-12) it refuses to run until ported to them (its header says what to change) |
| `overlay-featuredump/kubejs/server_scripts/zz_b109_featuredump.js` | Overlay for the scratch server only: `/b109dump` writes the overworld's biome order, each biome's feature lists and each step's feature list with indices | finished; worked in d2 |
| `featuredump-diff.js` | Compares two such dumps | written and checked against one dump only (a self-comparison, which must find nothing); not yet run on two launches |

Scratch helpers not meant for the repository (in my scratchpad `bimodal\`): `condiff.js` (console line kinds that
separate fast from slow), `runs.js` (runs matched to consoles), `recycler.js` (Feature Recycler move fingerprints),
`sparkmeta.js` (spark platform statistics), `cmpexec.js`, `dumpinfo.js`, `keys.js`, `probe.js`, `pstest.js`.

## 8. Runs made, and problems hit

- **d1** (2026-12-04 01:33 UTC, `run.js --variants off --rounds 1 --radius 512 --keep-region --out
  minecraft\local\unium-bench\diag\d1`, watch-server beside it): 34.88 chunks/s, 3.59 chunks per CPU s, Qualia
  0.7.0 (the scratch server still held it). Damaged: at 01:34:48, during generation, another session's
  headless-test.js run (empty run folder `2026-12-04T013448Z`) prepared the scratch folder and deleted part of the
  running server's world; the server crashed at the end on missing AStages files, was killed after 3 minutes, no
  region file was kept and the recording was not dumped. I rebuilt the recording from the JVM's five complete
  repository chunks in `C:\Users\Ace\AppData\Local\Temp\2026_12_03_18_33_36_21204\` (89 MB, left there; it covers
  the first 111 of the 121 s square). Its speed and samples are used above with that caveat; the generation itself
  ran in memory and finished. Cause: headless-test.js checks for a game client, not for a server already running in
  the scratch folder.
- **d2** (01:44 UTC, `diag-run.js minecraft\local\unium-bench\diag\d2`): clean (13 checks, clean stop), 47.42
  chunks/s, 4.30 chunks per CPU s, Qualia 0.8.0 and the new Heddle 0.5.0 (83 jars copied back after another
  session's test-tier preparation between my runs). Feature dump, region file, recording (78 MB) and thread
  snapshots kept. Compare d1 and d2 with each other, not with the earlier batches' absolute figures (Qualia
  differs; it should not touch world generation [inference]).
- The series stopped after two launches at the coordinator's word (the scratch server went to another project).
- Problems: the brief's pointer to existing region readers in `prototypes\caves\` and `tools\` found none (no file
  mentions `.mca`), so I wrote `mca.js`; one Bash command of mine began with `cd` into the task folder and the
  `cd-task-folder` check blocked it (my slip; nothing ran); `jfr print` prints local time (UTC-7), so my first
  windowed aggregation matched nothing until I used local times; my first `spark-subtree.js` passed a buffer to
  spark-report's `readProfile` (which takes a path) and failed, fixed to `parseProfile`; `jfr help` and pipes into
  `Select-Object -First` ended with exit 255 (known, output whole); `kubejs-lint.js` warned that its table is from
  KubeJS build 377 while build 381 is installed (no warnings in my script); the JFR default 250 MB cap was not hit
  in d1 and is raised in watch-server.ps1. None of these could be logged as lessons here (no knowledge edits
  allowed): listed for the planning session.

## 9. Verify in game

1. After fix 1: start the game twice, each time a new world on seed 7637826658531608882, `/unibench` once per
   launch: the two generation times should now agree within about 10%.
2. After fix 4: two new worlds on the same seed (two launches), compare the ore veins of one chunk (F3 coordinates,
   or `/unibench`'s fingerprint, which should then match between launches in every band).
3. That injected pools and cave zones still appear where they did (fix 1 changes no result; a quick look at one
   pool and one cave zone confirms the mixin did not disable them).
