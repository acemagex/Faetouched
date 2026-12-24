# Performance mods for 1.21.1 NeoForge, judged for this pack (research, 2026-12-24)

The author's point: "Every performance mod for our version". The trouble to solve is hitches when moving into new land, not the average frame rate. Nothing was installed, removed or set. No game, server or build ran for this page. Written by claude-code/claude-sonnet-5-6 from three subagents' reading and the performance session's measurements.

How sure each statement is: **measured** (in this game, by the performance session, 2026-12-23), **stand-in** (a small separate Java program), **read** (in the installed jars, configs and logs), **claim** (a mod's own page).

## In short

1. **No mod found here has an independent hitch or frame-time benchmark on 1.21.1 NeoForge.** The figures that exist are authors' claims, mostly chunks a second while pre-generating.
2. **The biggest hitches come from two things no performance mod on offer addresses:** Flywheel's helper threads and JourneyMap writing map pictures on the drawing thread (both measured). Both are already in the performance session's hands.
3. **One installed setting is a plain cost:** spark's background profiler stops the whole game about 100 times a second.
4. **Few new mods are worth a try.** One, Heimlich, is worth it as a detector for server stalls.
5. **Immersive Portals rules out most chunk-sending mods,** because it replaces that code itself.

## Where the hitches are (measured)

Over new land on a quiet computer, 57 of 62 frames over 50 ms were blocked at Flywheel's lock, 4 were JourneyMap's writing and 1 was Flywheel's second wait. Beside eight busy threads it was 406 of 412 at Flywheel's lock. Long server ticks (2.3 to 3.7 s) came from a gas script waiting for chunks (pull request 161 mends it). Garbage collection pauses 16 to 25 ms more than once a second ([Java page](2026-12-24-java-memory.md)). Source: `reference/research/2026-12-23-performance-profile.md` on branch `claude/performance-profiling-1fbfee` (not yet on `main`) and that session's message of 2026-12-24.

**Already tried or ruled out** (measured; each is one or two runs): Flywheel `workerThreads=0` gave 5 late frames in two minutes against 21 and 41, and 4 was worse than its ten; without JourneyMap, 16 against 21 and 41; the server thread's priority (ModernFix's 4 against the game's 8) made no difference; Immersive Portals is not the cause on entering the Nether.

## Installed mods that cost more than they give

| Mod or setting | Cost | How sure |
|---|---|---|
| **spark's `backgroundProfiler`** (`config/spark/config.json`, `true`) | It starts in single player (the log says so) and reads the server thread's stack every 10 ms; each read stops every thread, the drawing thread included. In a stand-in on the game's Java: mean stop 0.27 ms with one busy thread and 0.89 ms with 25, worst 10 ms. That is small each time, constant, and not the long hitches | read, stand-in. The times come from a loaded computer and may be high |
| **Chunks Fade In** (`mod-enabled = false`) | Switched off, yet still patches Sodium and makes a graphics buffer for each new region | read; the gain from removing it is tiny |
| **AI-Improvements** | Only swaps in a faster look controller | read; harmless |

**Features that cost time while moving** (not performance mods, so this is a trade, not a fault): LambDynamicLights takes a lock on the client thread every tick that the chunk builders also take; Better Biome Reblend takes one lock on each chunk load and, at blend radius 14, samples 1,331 biomes for each section it builds (343 at radius 7). Read, not measured. The recorded late frames show no wait at either, so at most they matter below 50 ms or for how fast land appears.

**Overlaps.** Beside C2ME, Unium runs as a companion: by the code, its `prefetch`, `playerTicketSlots`, `priorityPool`, `async*` and `exactPreviews` options do nothing in single player. The [Unium page](../../knowledge/technical/mods/performance/unium.md) says `prefetch` loads ahead of a flying player; that needs checking. ScalableLux uses C2ME's thread pool, so it adds no threads.

**Immersive Portals replaces chunk ticketing** (`enableImmPtlChunkLoading`, on): its mixin cancels the game's own ticket tracker and gives every chunk in render distance an entity-ticking ticket. So lowering simulation distance should save nothing. At today's render distance 8 and simulation distance 12 it makes no difference; with a longer view, ticking would grow with it. Read; not checked in the game (the chunk counter in F3 would show it).

## Settings we leave unused

| Setting | Now | Could be |
|---|---|---|
| spark `backgroundProfiler` | on | off (proposal 1) |
| Sodium `chunk_builder_threads` | 0 (automatic: 10 threads) | 4 (proposal 3) |
| `betterBiomeBlendRadius` (`options.txt`) | 14 | 7 (proposal 4) |
| LambDynamicLights `mode` | fancy | off, as a test (proposal 4) |
| Flywheel `workerThreads` | -1 (10 helpers) | the performance session's subject |

C2ME's `midTickChunkTasksInterval` stays off (it lengthens ticks), and Sodium's chunk update deferral is already the gentlest mode. ModernFix's options that are off by default showed nothing for hitches; `dynamic_resources` was not read closely.

## Mods we do not have

**Worth a try**

- **[Heimlich](https://modrinth.com/mod/heimlich)** 1.0.1 (2026-12-02, MIT): stops the server thread waiting for unfinished chunks and logs who caused each wait. Claim: freezes in a large pack went from 4.6-6.2 s to 0.3-4.3 s. Very new (two releases). Proposal 2.
- **[Jasione](https://modrinth.com/mod/jasione)** 1.1.0: fewer throwaway copies in mods' code, so less garbage. Gain unknown. Look at it only if the allocation recording (Java page, proposal 2) shows such copies.
- **[AllTheLeaks](https://www.curseforge.com/minecraft/mc-mods/alltheleaks)**: fixes memory leaks. Only if hitches grow over a session.
- **[ServerCore](https://modrinth.com/mod/servercore)** 1.5.19, for `reduce-sync-loads`: narrower than Heimlich, and it patches chunk broadcasting as Immersive Portals does, with an [open report](https://github.com/Wesley1808/ServerCore/issues/155) of Create blocks not updating. Only if Heimlich's log shows waits it covers.

**Not now, and why**

| Mod | Reason |
|---|---|
| [Bye?Pregen!](https://www.curseforge.com/minecraft/mc-mods/bye-pregen) | Aims at exactly this (generation stalls, claim 30-70% fewer), but open reports of memory growth, one on our NeoForge and C2ME versions ([#28](https://github.com/MoePus/Bye-Pregen/issues/28)), and its output is not identical to vanilla's |
| [SuperChunk](https://github.com/TheProKnightGamer/SuperChunk) | Would replace C2ME and ScalableLux; no downloadable release found |
| [Generator Accelerator 2](https://www.curseforge.com/minecraft/mc-mods/generator-accelerator) | Calls itself alpha; untested with C2ME and Unium |
| NoisiumForked, Noisiumed, Noisium | Clash with ZFastNoise, which we have |
| [Moonrise](https://modrinth.com/mod/moonrise-opt), [Better Chunk Loading](https://www.curseforge.com/minecraft/mc-mods/better-chunk-loading-forge-fabric), [Adrenaline](https://modrinth.com/mod/flys-adrenaline) | Take C2ME's place or clash with it |
| [ChunkOpt](https://modrinth.com/mod/chunkopt), [Chunk Sending](https://www.curseforge.com/minecraft/mc-mods/chunk-sending-forge-fabric), [SeamlessChunks](https://modrinth.com/mod/schunks), Krypton forks | Touch the chunk sending or tracking that Immersive Portals replaces ([its issue 52](https://github.com/iPortalTeam/ImmersivePortalsModForNeo/issues/52)) |
| [Smooth Chunk Save](https://www.curseforge.com/minecraft/mc-mods/smooth-chunk-save) and any second mod saving chunks on threads | C2ME already does; world-damage reports exist |
| [Async](https://modrinth.com/mod/async), HariEntity, [Dimensional Threading](https://modrinth.com/mod/dimthreads), KAllFix | Threaded entities or dimensions: crashes and wrong behaviour |
| [Async Locator Refined](https://modrinth.com/mod/async-locator-refined) 1.6.0 | Open server-thread hang |
| [Sparse Structures](https://www.curseforge.com/minecraft/mc-mods/sparse-structures), [Structure Essentials](https://www.curseforge.com/minecraft/mc-mods/structure-essentials-forge-fabric) | Change the world; Structurify is installed |
| [Lazy Chunk Load](https://modrinth.com/mod/lazy-chunk-load) | Trades hitches for land arriving later |
| [ServerCore](https://modrinth.com/mod/servercore)'s other parts, entity-tick throttles (Immersive Optimization, NoTick, Does It Tick), TT20, Dynamic View | Change farms, mobs or distances; not new-land fixes |

**No effect on new-land hitches** (average frame rate, factories, start-up or multiplayer): Sodium Extra, Reese's, leaf culling mods (may shorten meshing in forests; untested with Dynamic Trees), Colorwheel and Nowheel (Create drawing), AsyncParticles, Particle Core, Better Block Entities (states support for an older Sodium), Ixeris and Stable FPS (mouse input), Flerovium, Accelerated Rendering, Gnetum, Acedium, Distant Horizons and Roxy (far land adds work), FastSuite, FastWorkbench, FastFurnace and Recipe Essentials (recipes), Alternate Current (redstone), LightSpeed, Lightload, Lazyyyyy, PackForge and JEIOptimizer (start-up), Not Enough Bandwidth and Annuus (servers). Chloride declares Chunks Fade In incompatible. VulkanMod and Embeddium can't sit beside Sodium.

**No 1.21.1 NeoForge build found:** Voxy, Nvidium, VulkanMod (original), Exordium, Enhanced Block Entities (original), Cull Less Leaves, Bobby, VMP, C3H6N6O6, Starlight, FastChunkGen, Canary, Carpet, ThreadTweak, LazyDFU, Fastload, FastQuit (original), Smooth Boot (Reloaded), Krypton (original), MemoryLeakFix.

**Newer builds of what we have:** ModernFix 5.29.1 (2026-12-24; nothing new for speed on 1.21.1), Structure Layout Optimizer 1.0.14 (matches vanilla better, not faster), Better Biome Blend 1.4.2, the original of our Reblend (fixes wrong colours after neighbours load). Sodium, Lithium, Iris, C2ME, Unium, Entity Culling and ImmediatelyFast are at their latest 1.21.1 builds. **Cupboard**, installed, can log synchronous chunk loads; that switch is off.

## Proposals, ranked

Above all five stands the performance session's work on Flywheel's helpers (and JourneyMap's writing): it is where the measured long frames are. Test one change at a time. Separate restarts of one flight can differ by a factor of two, so compare states in turn within one flight where the setting allows it.

### 1. Turn spark's background profiler off

`"backgroundProfiler": false` in `config/spark/config.json`.

- **Gain:** about 100 whole-game stops a second go away, under 1 ms each in the stand-in. A small, steady gain in every scene, not an end to long hitches.
- **Risk:** no automatic history to look back at after a lag spike. `/spark profiler start` still records on demand (not tried). End it with `/spark profiler stop --save-to-file`: a plain `stop` **uploads the recording, mod list and stacks included, to spark's website** (read in spark 1.10.124).
- **Test:** in one flight, take turns: `/spark profiler cancel` (ends it, uploads nothing) and `/spark profiler start --interval 10` to bring a like one back, then `cancel` again. With `-Xlog:safepoint` on, count `ThreadDump` stops, and compare mean and 99th-percentile frame time. The performance session has this pair queued for the night of 2026-12-24.

### 2. Try Heimlich as a detector

In a scratch copy, with `-Dheimlich.guards=none` (log only).

- **Gain:** names who makes the server thread wait for chunks, and with its guards on skips some of those waits. In earlier test flights about one server stall in five was the player's own collision check (the performance session's measuring plan), which mending the gas script does not touch; part of that may be the test's own teleporting.
- **Risk:** a new mod with few users, untested beside C2ME, Unium or Immersive Portals. With guards on, machines beside unloaded land pause for a moment. Installing it is the author's call.
- **Test:** the scripted flight, then the longest server ticks and Heimlich's own log, without and with its guards.

### 3. Sodium with 4 chunk builders

`chunk_builder_threads` 4 in `config/sodium-options.json`.

- **Gain:** fewer threads wanting a processor over new land, so fewer chances for a thread holding a lock to be left waiting. Size unknown.
- **Risk:** land appears later on screen. The same change to Flywheel's helpers made things worse, so it may not pay.
- **Test:** flight with 10 and 4 in turns: late frames, and seconds until the view is complete.

### 4. Cheaper biome blending, and a look at dynamic lights

`betterBiomeBlendRadius:7`; separately, LambDynamicLights off.

- **Gain:** a quarter of the biome samples for each section built, so land appears faster; two locks between builders and the drawing thread get rarer or go.
- **Risk:** sharper biome colour edges; no held light while the test runs.
- **Test:** the flight with each in turn, comparing frames of 20 to 50 ms and the drawing thread's stacks at `BlendCache.invalidateChunk` and `LambDynLights.onEndLevelTick`. If only the lock matters, Faetouched Fixes could mend it and keep the light.

### 5. Remove Chunks Fade In

- **Gain:** one mod fewer in Sodium's drawing path. Too small to measure.
- **Risk:** none found, unless the author means to turn fading on one day.
- **Test:** the game starts and draws as before.

## Not checked

- Any gain from any mod or setting here in the game itself, except the measured figures above.
- The size of the two lock waits, and how ImmediatelyFast, Iris, FerriteCore and most of Lithium work inside.
- Coverage: Modrinth lists about 1,000 optimisation mods for this version; about 230 were read one by one and the rest filtered by keyword. CurseForge's category could not be browsed, so a mod only there may be missing.
