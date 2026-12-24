# Performance mods for 1.21.1 NeoForge, judged for this pack (research, 2026-12-24)

The author's point: "Every performance mod for our version". The trouble to solve is hitches when moving into new land, not the average frame rate. Nothing was installed, removed or set. No game or server ran for this page. Written by claude-code/claude-sonnet-5-6 from three subagents' reading and the performance session's measurements.

How sure each statement is: **measured** (in this game, by the performance session, 2026-12-23 and the night after), **read** (in the installed jars, configs and logs), **claim** (a mod's own page).

## In short

1. **No mod found here has an independent hitch or frame-time benchmark on 1.21.1 NeoForge.** The figures that exist are authors' claims, mostly chunks a second while pre-generating.
2. **Almost all the late frames of the scripted flights came from two things no performance mod on offer addresses:** Flywheel's helper threads and JourneyMap writing map pictures on the drawing thread (both measured). Both are already in the performance session's hands. On a busy computer spark's stops (next point) come on top. Two much longer stalls from the author's own play are still unexplained.
3. **Two installed settings are plain costs.** spark's background profiler stops the whole game 100 times a second: 1 to 2% of the time on a quiet computer, a quarter and more on a busy one, and with the computer completely full the game stood still. KubeJS's web server keeps one processor busy.
4. **Few new mods are worth a try.** One, Heimlich, is worth it as a detector for server stalls.
5. **Immersive Portals rules out most chunk-sending mods,** because it replaces that code itself.

## Where the hitches are (measured)

Over new land on a quiet computer, 57 of 62 frames over 50 ms were blocked at Flywheel's lock, 4 were JourneyMap's writing and 1 was Flywheel's second wait. Beside eight busy threads it was 406 of 412 at Flywheel's lock. Long server ticks (2.3 to 3.7 s) came from a gas script waiting for chunks (mended since by pull request 161), and one new Nether portal cost a 2.1 s tick while the game looked for its place (seen once). Garbage collection pauses 16 to 25 ms more than once a second ([Java page](2026-12-24-java-memory.md)). Source: `reference/research/2026-12-23-performance-profile.md` on branch `claude/performance-profiling-1fbfee` (not yet on `main`) and that session's message of 2026-12-24.

**Not explained:** stalls of 28 and 58 seconds in the author's play on the morning of 2026-12-23 (that page, "Still open"). spark's stops made single frames of 2 to 5 seconds on a very full computer; which makes it a likely cause of these two, not a proved one: Java's log of its stops was off then.

**Already tried or ruled out** (measured; each is one or two runs): Flywheel `workerThreads=0` gave 5 late frames in two minutes against 21 and 41, and 4 was worse than its ten; without JourneyMap, 16 against 21 and 41; the server thread's priority (ModernFix's 4 against the game's 8) made no difference to late frames, though a later flight without ModernFix's lowering (server thread and Minecraft's workers) had about half the average tick beside 8 and 12 busy threads; Immersive Portals is not the cause on entering the Nether.

## Installed mods that cost more than they give

| Mod or setting | Cost | How sure |
|---|---|---|
| **KubeJS's web server** (`enabled`, on unless set off) | 0.92 to 0.99 of one of 16 processors, all the time. No effect on late frames shown yet | measured, in all nine runs with it; 0 without |
| **spark's `backgroundProfiler`** (`config/spark/config.json`, `true`) | It starts in single player (the log says so) and reads the server thread's stack 100 times a second. Java first waits until every running thread has halted, and one that Windows has put aside can't halt. Share of all time in those stops, by how many threads wait for a processor: 0.5 to 2% on a quiet computer, 12 to 30% over new land on a busy one, 38 to 84% beside builds and test servers; single stops up to 5.3 s | measured, 54 stretches of 19 runs |
| **Chunks Fade In** (`mod-enabled = false`) | Switched off, yet still patches Sodium and makes a graphics buffer for each new region. Could be removed; the gain is too small to measure | read |
| **AI-Improvements** | Only swaps in a faster look controller | read; harmless |

**Features that cost time while moving** (not performance mods, so this is a trade, not a fault): LambDynamicLights takes a lock on the client thread every tick that the chunk builders also take. Better Biome Reblend takes one lock once for each chunk loaded, whatever the blend radius, and works colours out outside it; at radius 14 it samples 1,331 biomes for each section it builds (343 at radius 7). Read, not measured. The recorded late frames show no wait at either lock, so at most these matter below 50 ms or for how fast land appears.

**Overlaps.** Beside C2ME, Unium runs as a companion: by the code, its `prefetch`, `playerTicketSlots`, `priorityPool`, `async*` and `exactPreviews` options do nothing in single player. The [Unium page](../../knowledge/technical/mods/performance/unium.md) says `prefetch` loads ahead of a flying player; that needs checking. ScalableLux uses C2ME's thread pool, so it adds no threads.

**Immersive Portals replaces chunk ticketing** (`enableImmPtlChunkLoading`, on): its mixin cancels the game's own ticket tracker and gives every chunk in render distance an entity-ticking ticket. So lowering simulation distance should save nothing. At today's render distance 8 and simulation distance 12 it makes no difference; with a longer view, ticking would grow with it. Read; not checked in the game (the chunk counter in F3 would show it).

## Settings we leave unused

| Setting | Now | Could be |
|---|---|---|
| spark `backgroundProfiler` | on | off (proposal 1) |
| KubeJS web server `enabled` | on | off (proposal 2) |
| Sodium `chunk_builder_threads` | 0 (automatic: 10 threads) | 4 (proposal 4) |
| `betterBiomeBlendRadius` (`options.txt`) | 14 | 7 (proposal 5) |
| LambDynamicLights `mode` | fancy | off, as a test (proposal 5) |
| Flywheel `workerThreads` | -1 (10 helpers) | the performance session's subject |

C2ME's `midTickChunkTasksInterval` stays off (it lengthens ticks), and Sodium's chunk update deferral is already the gentlest mode. ModernFix's options that are off by default showed nothing for hitches; `dynamic_resources` was not read closely.

## Mods we do not have

**Worth a try**

- **[Heimlich](https://modrinth.com/mod/heimlich)** 1.0.1 (2026-12-02, MIT): stops the server thread waiting for unfinished chunks and logs who caused each wait. Claim: freezes in a large pack went from 4.6-6.2 s to 0.3-4.3 s. Very new (two releases). Proposal 3.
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

**No effect on new-land hitches** (average frame rate, factories, start-up or multiplayer): Sodium Extra, Reese's, leaf culling mods (More Culling is installed, its `leavesCullingMode` at `DEFAULT`; other modes and other leaf mods untested with Dynamic Trees), Colorwheel and Nowheel (Create drawing), AsyncParticles, Particle Core, Better Block Entities (states support for an older Sodium), Ixeris and Stable FPS (mouse input), Flerovium, Accelerated Rendering, Gnetum, Acedium, Distant Horizons and Roxy (far land adds work), FastSuite, FastWorkbench, FastFurnace and Recipe Essentials (recipes), Alternate Current (redstone), LightSpeed, Lightload, Lazyyyyy, PackForge and JEIOptimizer (start-up), Not Enough Bandwidth and Annuus (servers). Chloride declares Chunks Fade In incompatible. VulkanMod and Embeddium can't sit beside Sodium.

**No 1.21.1 NeoForge build found:** Voxy, Nvidium, VulkanMod (original), Exordium, Enhanced Block Entities (original), Cull Less Leaves, Bobby, VMP, C3H6N6O6, Starlight, FastChunkGen, Canary, Carpet, ThreadTweak, LazyDFU, Fastload, FastQuit (original), Smooth Boot (Reloaded), Krypton (original), MemoryLeakFix.

**Newer builds of what we have:** ModernFix 5.29.1 (2026-12-24; nothing new for speed on 1.21.1), Structure Layout Optimizer 1.0.14 (matches vanilla better, not faster), Better Biome Blend 1.4.2, the original of our Reblend (fixes wrong colours after neighbours load). Sodium, Lithium, Iris, C2ME, Unium, Entity Culling and ImmediatelyFast are at their latest 1.21.1 builds. **Cupboard**, installed, can log synchronous chunk loads (`debugChunkloadAttempts`); it is off, and its config says it is incompatible with Lithium, which we have.

## Proposals, ranked

Proposal 1 and the performance session's work on Flywheel's helpers (and JourneyMap's writing) come first: they are where the measured lost time is. Test one change at a time. Separate restarts of one flight can differ by a factor of two, so compare states in turn within one flight where the setting allows it.

### 1. Turn spark's background profiler off

`"backgroundProfiler": false` in `config/spark/config.json`.

- **Gain:** no freeze on a full computer, and faster ticks on a busy one (beside 12 busy threads the average tick was 57 ms with it and 20 without). Below full it cost the picture nothing measurable: late frames with and without it were 4 and 2 on a quiet computer, 0 and 6 beside 8 threads, 6 and 6 beside 12. With 16 threads the game showed 7 frames in 61 s with it and 568 in 14 s without. One flight a load.
- **Risk:** no automatic history to look back at after a lag spike. `/spark profiler start` still records on demand (not tried). End it with `/spark profiler stop --save-to-file`: a plain `stop` **uploads the recording, mod list and stacks included, to spark's website** (read in spark 1.10.124). While the config still has the background profiler on, a `stop` also starts it again.
- **Test:** the on and off flights are done (the performance session's `reference/research/2026-12-24-spark-and-thread-ranks.md` on its branch `claude/performance-profiling-1fbfee`, not on `main` when this was written). Open: whether spark's stops and Flywheel's low helpers make the many late frames only together, which is likely and not proved. `/spark profiler cancel` ends the background profiler until the next start and uploads nothing.

### 2. Turn KubeJS's web server off

`enabled` in KubeJS's web server settings (`kubejs/config/web_server.json`). **The author does this:** the file also holds a login, so agents must not open it.

- **Gain:** one of 16 processors stops being busy for nothing, a quarter to a third of what the world generator's threads use over new land. Whether that shows as fewer late frames is not known.
- **Risk:** KubeJS's browser pages (its local reference and tools) stop working. No tool in this repository was found to use them. Whether the author does is theirs to say.
- **Effort:** one switch, then restart the game.
- **Test:** the game's processor use with it on and off (the performance session's recorder does this), then late frames in the flight beside a busy load, where a free processor would count.

### 3. Try Heimlich as a detector

First with `-Dheimlich.guards=none` (log only).

- **Gain:** names who makes the server thread wait for chunks in ordinary play. The performance session's recorder already does that for its own runs (`analyze.js --sums`); Heimlich would do it without the recorder. With its guards on it also skips some waits (comparators, machines, portals, FTB Quests and others). None of them covers the player's own collision check.
- **Risk:** a new mod with few users, untested beside C2ME, Unium or Immersive Portals. With guards on, machines beside unloaded land pause for a moment. Installing it is the author's call.
- **Test:** in a scratch copy, step through a new Nether portal without and with the `portals` guard and compare the longest server tick (the measured one was 2.1 s). The scripted flight alone would give most guards nothing to do: it has no Create base and no machines in view.

### 4. Sodium with 4 chunk builders

`chunk_builder_threads` 4 in `config/sodium-options.json`.

- **Gain:** fewer threads wanting a processor over new land, so fewer chances for a thread holding a lock to be left waiting. The [2026-11-19 profile](2026-11-19-chunkgen-profile.md) measured its 10 builder threads at about 1.4 processors while flying and already proposed 4. Effect on hitches unknown.
- **Risk:** land appears later on screen. Fewer Flywheel helpers measured worse, so fewer threads is not sure to help.
- **Test:** flight with 10 and 4 in turns: late frames, and seconds until the view is complete.

### 5. Cheaper biome blending, and a look at dynamic lights

`betterBiomeBlendRadius:7`; separately, LambDynamicLights off.

- **Gain:** the radius gives the chunk builders a quarter of the biome samples to take, so land may appear faster (not measured); it does not change the biome lock. Turning the lights off removes their lock.
- **Risk:** sharper biome colour edges; no held light while the test runs.
- **Test:** the flight with each in turn, comparing frames of 20 to 50 ms. To see whether the drawing thread ever waits at `LambDynLights.onEndLevelTick` or `BlendCache.invalidateChunk`, use a run with the recorder's `sampler on`, which writes stacks all the time (by itself it only writes them for frames over 30 ms), and take no frame times from that run. If only the lights' lock matters, Faetouched Fixes could mend it and keep the light.

## Not checked

- Any gain from any mod or setting here in the game itself, except the measured figures above.
- The size of the two lock waits, and how ImmediatelyFast, Iris, FerriteCore and most of Lithium work inside.
- Coverage: Modrinth lists about 1,000 optimisation mods for this version; about 230 were read one by one and the rest filtered by keyword. CurseForge's category could not be browsed, so a mod only there may be missing.
