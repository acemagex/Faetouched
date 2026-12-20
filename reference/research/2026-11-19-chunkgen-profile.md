# Slow chunk generation: two spark profiles (Faetouched, 2026-11-19)

Profiles: `mrEvFXjk5k` (P1, 22:30:15-22:32:15 local, view distance 14) and `Vq1jeeXAdA` (P2, 22:32:34-22:34:34, view distance 18). Times are local (UTC-7); spark stores UTC (05:30-05:34).
Machine: Ryzen 7 9700X (8 cores / 16 threads), 31 GB, Windows 11, Microsoft JDK 21.0.7, `-Xmx12000m`. spark 1.10.124, built-in Java sampler, 4 ms interval, all threads, threads grouped by pool. World `New World (18)`.

## Conclusion

1. **New chunks are slow because the C2ME workers are saturated and each chunk is expensive.** The 7 C2ME workers were busy 91% (P1) and 99.9% (P2) of the time. Throughput from the region files' save stamps (a lower bound): at least 3,800 fully generated chunks in P1's 2 minutes (about 31/s) and 2,926 in P2 (about 24/s), plus about 1,400 and 1,000 part-generated ones. Sprint-flying (21.6 blocks/s) needs about 39 new chunks/s at view distance 14 and about 50/s at 18, so generation falls behind. About 200 ms of worker time per full chunk (P1), 230 ms (P2).
2. **Streams Reflowing asks for as much terrain work as the chunk generation itself.** Its 14 sampler threads re-run the full noise column to read heights ahead of the player: 555 s of runnable thread time in P1 (41.5% of all worldgen thread time) and 136 s in P2 (16.5%; that flight crossed more ocean, which it skips). Half of each read is cell-corner density over the whole 384-block column, the other half per-block aquifer and material rules from the top of the world down to the ground. Its samplers run at the lowest Java priority, so some of this may run on spare CPU, but on 8 cores / 16 threads they share physical cores, caches and memory bandwidth with the C2ME workers, and chunk steps can be deferred until an area's plan is ready (its `ChunkStepDefer`; plates over land took 2-23 s each in P1, and one plate in P2 was still unfinished after 45 s when the stall hit). On the workers themselves its features and hooks take 7.5% / 6.4% of worker time. The gain from cutting it lies between that direct 6-8% and a much larger figure if its reads take CPU from the workers; the Chunky test below settles it.
3. **On the C2ME workers**, by stage (P1 / P2, share of worker time): features 30% / 28%, noise 24% / 24%, carvers 13% / 14%, surface 13% / 15%, biomes 10% / 10%, structure starts 1-2%, outside the steps 8% (saving 3%, light 1.5%). The avoidable items:
   - Better Caves carvers: 11.9% / 12.1%.
   - Lithostitched's biome-injector overhead: 97 s of P1's 147 s of biome lookups (12.6% / 13.6% of worker time): Regions Unexplored's biome placements (its config turns each into a Lithostitched ForcePlacement injector) 46 s / 39 s (half of it hashing a density function as a map key on every lookup), a second climate sample on every lookup 27 s / 28 s, region lookups 14.5 s / 14.4 s.
   - Underground Rivers' `river_lichen`: 64 Lithostitched `sample_density` tests per chunk, each re-mapping the density function (98% of its time is the re-mapping): 52 s / 44 s = 6.8% / 6.6%.
   - BWG's crag garden extension: 43 s / 44 s = 5.6% / 6.6%, almost all raw biome lookups made on every chunk (so it also pays the Lithostitched overhead).
   - Underground Rivers' `final_density` wrap: small on the workers (about 10 s, 1.3%, in P1) but 53 s of Streams Reflowing's reads, since those re-run the column. (Inferred: C2ME compiles the router into numbered methods; the one topped by a `max`, as UR's `underground_rivers:total` is, takes 19% of the workers' cell-corner density work.)
   - YUNG's Cave Biomes' aquifer hook 2.5% / 2.7%; YUNG's API beardifier hook 1.9% / 1.8%; sculk patches (deep dark under mountains) 3.4% / 1.1%.
   - Dynamic Trees only 1.2% / 1.8%; structure starts 1.2% / 1.6%; lighting 1.5%; chunk saving 3.1%: none of these is the problem.
4. **The lag spike is at the end of `Vq1jeeXAdA`**, the second profile in time, not `mrEvFXjk5k`, whose last 16 s ran at 20 TPS with a worst tick of 87 ms. In P2's last 34 s: 290 ticks (8.4 TPS), worst tick 3,482 ms, "Can't keep up! Running 14846ms or 296 ticks behind" at 22:34:24. In that minute Minecraft got only 4.7 of 16 logical CPUs while the whole system was 92% busy, so about 10 logical CPUs were busy outside the game. spark got only 39% of its samples (each thread dump took about 10 ms instead of 4); in the samples it got, the server thread ran ordinary tick work flat out with no idle time and no unusual frame, and the C2ME workers were runnable but starved. It is not a worldgen code path, not saving (saves stopped for 30 s), and not GC alone (68 young collections, 2.36 s in total, between the two exports). It points to an outside CPU load plus memory pressure (Windows commit charge at 97.5% of its limit; the page file grew 3.25 GB between the two profiles; the heap's committed size grew 8.2 to 10.7 GB), made worse by the profiler's own safepoints. One concurrent job is identified: another Claude session's test run that started at 22:33:52 (sequential, about 1-2 cores); the rest of the outside load is unidentified.
   - P1's big ticks (667 ms and 903 ms, the second between 22:31:00 and 22:31:16) are worldgen-related: the server thread waited synchronously on chunks for 1.0 s and 0.9 s in those two minutes and not at all in the last 16 s, which had no big tick. Those waits come mostly from natural spawning's biome lookups at the edge of loaded land, and also from YUNG's Better Fortresses' spawn hook and a trial-chamber vault updating its neighbours; each blocks until the neighbouring chunk is generated far enough. Faster generation shortens them.
5. **World height:** an estimated 25-38% of worldgen thread time scales with the depth below sea level (carvers, surface rules, the underground part of the noise and of Streams Reflowing's column reads, underground features). Halving the underground would save roughly 12-19%, but it needs overrides of Terralith's noise settings, the dimension type and every height-ranged carver, feature, ore and structure, plus a new world. **Lowering the sea level by itself does not help** (more land means more Streams Reflowing reads and more land features). Not worth it before the cheap levers below.

## Recommendations, cheapest first

Gains are estimates from the profile shares; none is measured. Measure each with Chunky (see "Verify in game").

1. **Streams Reflowing** (`minecraft/config/streamsreflowing.properties`; both apply to new worlds only):
   - `adaptiveGridRead=true` -> `false`. The log shows it reading 64-100% of the "blended" grid nodes in full (`[SR-FILL] adaptive read on: 1211 of 1220 blended nodes read for real (99%)`); off, they are estimated.
   - `terrainAccuracyLevel=MEDIUM` -> `LOW` (or `POTATO`). The jar's presets are POTATO, LOW, MEDIUM, HIGH, EXTREME, MAX; their constants suggest read spacings of 24, 20 and 16 blocks (MEDIUM's 16 matches the log's "spacing 16"), so LOW reads about 64% as many points and POTATO about 44% (inferred from bytecode; check the `[SR-FILL]` line after the change).
   - Expected: much less of the 136-555 s of reading per 2 minutes, shorter plate waits, and C2ME workers no longer sharing their cores with up to 14 samplers. Risk: streams follow the land less closely.
   - `watershedSize` changes pause length, not total work ("same total work in bigger pieces"): leave it.
   - Upper bound for the test: `generateStreams=false` and `generateLakes=false`.
2. **Underground Rivers' lichen** (6.6-6.8% of worker time). Either override `data/underground_rivers/worldgen/placed_feature/river_lichen.json` (KubeJS data) with `count` 64 -> 8 (about 5.8% of worker time back, fewer lichens), or disable it by overriding `data/underground_rivers/lithostitched/worldgen_modifier/add_river_lichen.json` with `{"type": "lithostitched:no_op"}` (all of it back). `no_op` is registered in Lithostitched 1.8.1's `LithostitchedBuiltInRegistries`; the worldgen registries are not in `reference/dumps`, so add the ID to `extra-ids.txt` if used. Risk: fewer glow lichens in underground rivers.
3. **Free CPU on the client side** (these threads share cores with the C2ME workers while flying):
   - Flywheel `workerThreads = -1` -> `2` (`minecraft/config/flywheel-client.toml`, restart needed). Its 10 worker threads spin-wait; at P2's end they were 1.8 cores of samples and the render thread was stuck in Flywheel's notifier.
   - Sodium `chunk_builder_threads` 0 (auto: 10 threads, about 1.4 cores while flying) -> 4 (`minecraft/config/sodium-options.json`); chunks may appear a little later on screen.
   - JourneyMap mapping costs about 1.2 cores while flying (JM-task plus its region writes): pause mapping during flights or turn off cave mapping.
4. **C2ME** (`minecraft/config/c2me.toml`):
   - `threadPoolPriorityPreset = "BELOW_NORMAL"`: keeps Below Normal priority but drops the Windows power throttling that the default (LOW on clients) turns on for the workers. Cheap to test; gain unknown.
   - After Streams Reflowing is cut back: set `globalExecutorParallelism` to 9 or 10 (default 7 on 8 cores / 16 threads). Risk: frame-time spikes.
5. **Better Caves** (about 12% of worker time, plus its aquifer hook `fixAquiferLiquids`, which also runs inside Streams Reflowing's reads: about 32 s in P1). Its carver `bettercaves:better_cave` carves cave layers from Y -63 to 80 with two noise generators each, and caverns from -63 to -18/-28 at 23%. A datapack override with a lower cave `top_y` (80 -> 48 cuts about a fifth of the cave-layer noise range) or one generator per layer saves part of it; removing the mod saves all of it (vanilla noise caves stay). Risk: the look of the caves.
6. **Background and memory:** keep other heavy programs and other sessions' test runs off the machine during play tests (as this was written, another session's builder was running 15 parallel node workers, about 12 logical CPUs, since 22:58). Consider `-Xmx10G`: the old generation holds about 4.7 GB after collections, and G1 grew the committed heap by 2.5 GB in 2 minutes while Windows's commit charge hit 97.5%.
7. **View distance:** 18 needs 28% more new chunks per block flown than 14 (a front 37 chunks wide instead of 29).
8. **Upstream reports** (no config fix): BWG's crag garden extension (raw biome lookups on every chunk); Lithostitched's ForcePlacement (a `HashMap<DensityFunction, Double>` keyed by record `hashCode` on every lookup: an identity map would remove about 23 s per 2 minutes) and its `sample_density` condition (re-maps the density function on every test); YUNG's Cave Biomes' aquifer hook. Disabling unwanted Regions Unexplored biomes in its `common.json` would shrink the injector list checked on every lookup (unmeasured).
9. **Do not cut the world height yet** (point 5 of the conclusion).

## Numbers

### Profiles

| | P1 `mrEvFXjk5k` | P2 `Vq1jeeXAdA` |
|---|---|---|
| Time (local) | 22:30:15-22:32:15 | 22:32:34-22:34:34 |
| View distance | 14 | 18 |
| Ticks (expected about 2,400) | 2,400 | 1,914 |
| Samples per thread kept | 100% | 79% (39% in the last 34 s) |
| Window MSPT max (rolling last 1,200 ticks) | 667 / 903 / 87 | 308 / 1,145 / 3,482 |
| Window TPS (ticks / s) | 20.0 / 20.0 / 20.0 | 20.0 / 18.5 / 8.4 |
| Server thread waiting on chunks (s) | 1.0 / 0.9 / 0.0 | 0.3 / 0.6 / 0.0 |
| Process CPU (logical CPUs, 1-min avg) | 8.4 / 10.8 / 11.0 | 11.8 / 9.7 / 4.7 |
| System CPU (logical CPUs) | 9.7 / 12.8 / 12.7 | 13.1 / 12.7 / 14.7 |
| Full chunks saved in the window | >= 3,800 (+1,400 part-generated) | >= 2,926 (+1,000) |
| Worldgen thread time (samples) | 1,336 s | 826 s |

Windows are wall-clock minutes (P1: 44 s, 60 s, 16 s; P2: 26 s, 60 s, 34 s).

### Active time by thread group (cores = active s / window s)

| Group | P1 | P2 |
|---|---|---|
| c2me-worker (x7, Java priority 3) | 767 s (6.6 / 6.4 / 5.9) | 668 s (7.0 / 6.6 / 2.7*) |
| streamsreflowing-sampler (14, priority 1) | 555 s (2.5 / 5.7 / 6.5) | 136 s (1.1 / 1.3 / 0.8*) |
| Chunk Render Task Executor (Sodium, x10) | 171 s | 166 s |
| spark's own sampler (x6) | 170 s (about 120 s is the dumping thread seeing itself) | 133 s |
| Render thread | 120 s (74 s in native GL calls) | 95 s |
| JM-task (JourneyMap) | 92 s | 69 s |
| IO-Worker (mostly JourneyMap writes) | 53 s | 48 s |
| Server thread (active, not idle) | 50 s of 120 | 55 s of 96 |
| Flywheel Task Executor (x10) | 20 s | 88 s (1.8 cores in the last window) |
| Worker-Main (x13) | 5 s | 14 s |

*Only 39% of samples were taken in P2's last window; in the samples taken, the C2ME workers were all busy.

### Worldgen thread time by component (share of C2ME workers, Worker-Main and Streams Reflowing threads)

| Component | P1 | P2 |
|---|---|---|
| SR reads: cell-corner noise over the whole column | 251 s, 18.8% | 61 s, 7.4% |
| SR reads: aquifer per block, top down to ground | 144 s, 10.8% | 21 s, 2.6% |
| SR reads: other per-block work, top down | 96 s, 7.2% | 36 s, 4.4% |
| SR planning logic, biome and other reads (sampler threads) | 63 s, 4.7% | 18 s, 2.1% |
| SR prefetch and urgent threads | 10 s, 0.7% | 7 s, 0.9% |
| Better Caves carvers | 92 s, 6.9% | 81 s, 9.8% |
| Noise: density functions (whole router, compiled by C2ME) | 83 s, 6.2% | 74 s, 9.0% |
| Noise: aquifer | 69 s, 5.2% | 58 s, 7.0% |
| Surface rules | 56 s, 4.2% | 53 s, 6.4% |
| UR river_lichen sample_density | 52 s, 3.9% | 44 s, 5.3% |
| BWG crag garden extension | 43 s, 3.2% | 44 s, 5.4% |
| Random patches (flowers, grass) | 39 s, 2.9% | 33 s, 3.9% |
| Streams Reflowing features | 36 s, 2.7% | 24 s, 2.9% |
| Lithostitched ForcePlacement (biome stage only) | 35 s, 2.6% | 29 s, 3.5% |
| Beardifier (structure terrain fit) | 31 s, 2.3% | 21 s, 2.5% |
| Sculk patches | 26 s, 2.0% | 8 s, 0.9% |
| Chunk save (serialize and compress) | 24 s, 1.8% | 21 s, 2.5% |
| Climate tree search (base biome lookup) | 18 s, 1.3% | 15 s, 1.9% |
| Lighting, structure starts, ores, Dynamic Trees | each under 1% | each under 1.3% |

Full tables: `out/classify-*.txt`. The density functions of Terralith, vanilla caves and Underground Rivers' `final_density` wrap are compiled by C2ME into one class (`DfcCompiled_2`, numbered methods), so the profile cannot split them by source, except that the interpolated cell-corner work on the workers (54 s in P1) is 69% one main function (terrain and caves) and 19% a `max`-topped function, probably Underground Rivers' `total`.

### The world-height estimate

Share of each component assumed to scale with the depth below sea level (low-high): Better Caves 0.85-0.95, other carvers 0.8-1, surface rules 0.8-0.95 (they run on every stone block from the surface down to the bottom), density functions 0.3-0.5 (16 of 48 cells lie below sea level; cave noise makes them dearer), aquifer 0.15-0.35 (most non-solid blocks are air above ground), beardifier 0.25-0.4, biome fill 0.3-0.35 (all 24 sections are filled), Streams Reflowing's whole-column fill 0.3-0.5 and its top-down per-block work 0, sculk, ores and dripstone 0.8-1, light and saving 0.3-0.5. Result: 25-35% (P1), 28-38% (P2); halving the depth saves about 12-17% (P1) and 14-19% (P2). Script: `scripts/height-share.js`.

The empty height above the ground costs as much or more (Streams Reflowing's per-block top-down work alone is 18% of P1), but lowering the world's top would clip Terralith's peaks, so that is not recommended either.

## The spike, in detail

- spark's windows are wall-clock minutes; the MSPT in each is a rolling figure over the last 1,200 ticks at the moment it was measured. P2's 3,482 ms tick appears only in the third window, so it happened after 22:34:00. P1's 903 ms tick is in its second window but not its third (which covers 22:31:16-22:32:16), so it happened between 22:31:00 and 22:31:16.
- In P2's last window the server thread's samples show ticking only (chunk ticks and spawning 5.9 s, entities 3.5 s, fluids 0.6 s). The render thread was blocked in Flywheel's `ThreadGroupNotifier.postNotification` (69% of its samples).
- Chunk saves stopped from 22:34:10 to 22:34:30 (C2ME saves only when the server has spare time).
- GC (cumulative, from the two exports): young collections 1,040 -> 1,108, total pause 14.46 s -> 16.82 s, so 68 collections and 2.36 s in the 139 s between, average 35 ms (lifetime average 14 ms). At most about 1.4 s of that could be one long pause, so GC cannot explain a 3.5 s tick alone.
- The profiler itself: the Java sampler takes a full thread dump (about 180 threads with deep worldgen stacks) every 4 ms at a safepoint, and its threads used 1.1-1.4 cores. When the CPU is short, reaching each safepoint takes longer and every Java thread waits, so profiling made the stall worse than it would otherwise have been.

## Caveats

- The Java sampler records stacks at safepoints, so self time lands on safepoint polls (tiny methods like `ChunkAccess.getHeight` look hot); inclusive times of large frames are reliable.
- "Active" means not parked, waiting, sleeping or yielding (leaf-frame test). It includes threads waiting for a CPU, blocked on monitors or stalled on page faults, so it is thread time, not CPU time. Shares between threads of the same priority (the C2ME workers' stages) are sound; the Streams Reflowing share is demand, of which an unknown part ran on spare CPU.
- Chunk counts are last-save stamps: lower bounds.
- The height factors are assumptions; per-Y cost is not in the data.
- spark 1.10.124 was matched to upstream commit 509aa7a by commit count after tag v1.10; the decoder found no unknown fields in either file.
- The outside load in P2's last minute is unidentified apart from one sequential test run.
- The W0 size-field datapack is not referenced by the noise router and adds no features, so it is not evaluated during generation; nothing in the profile points at it.

## Verify in game

1. Close other heavy programs; make sure no other session's tests are running (Task Manager's CPU column, and the commit charge on its Memory page).
2. Chunky on one fixed square in a new world with the same seed, after the world has loaded and settled; note chunks/s. Runs: baseline; `adaptiveGridRead=false` + `terrainAccuracyLevel=LOW`; `generateStreams=false` + `generateLakes=false` (upper bound); the `river_lichen` override; C2ME `BELOW_NORMAL`; parallelism 10.
3. After the Streams Reflowing change, check the log's `[SR-FILL]` line (spacing 20 for LOW) and the `[SR-READS]` counts per plate, and that streams still look right.
4. Fly the same route at view distance 14 and 18 and watch for holes and for "Can't keep up" lines.
5. To profile again: `/spark profiler start --thread * --interval 10 --timeout 120` (fewer safepoints), or the server thread alone with `--only-ticks-over 150` to catch spikes, with Task Manager open to see what else uses the CPU.

## Files

- Decoder and tools: `scripts/spark-decode.js` (protobuf, schema from spark commit 509aa7a), `lib.js`, `overview.js`, `threads.js` (per thread: waiting vs active, top self and inclusive frames), `tree.js` (merged call tree under a frame), `callers.js`, `totalunder.js`, `summary.js`, `classify.js` (stage and component attribution), `modincl.js`, `leafs.js`, `height-share.js`, `region-times.js`, `region-status.js`.
- Outputs: `out/overview-*.txt`, `out/threads-*.txt`, `out/classify-*.txt` and `.json`.
- Schema: `upstream/proto-509aa7a/` (and `proto-master/` for comparison).