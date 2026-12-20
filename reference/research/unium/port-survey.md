---
type: research note (not a concept)
title: "Unium 2.0 on NeoForge 1.21.1: port survey and work packages (B-110)"
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-04T01:24:00Z }
---

# Unium 2.0 on NeoForge 1.21.1: port survey and work packages (B-110)

Read-only survey for the planner of B-110. Nothing was built or edited. Evidence marks used throughout:
**[src]** read in the 2.0 source or the 1.1 decompile; **[bc]** read from bytecode (javap on the 1.21.1 vanilla
`client-1.21.1-20240808.144430-srg.jar`, NeoForge 21.1.265 client/universal jars, or a mod jar through `tools/jar.js`);
**[log]** the pack's own `minecraft/logs/latest.log` of 2026-12-03 (Unium 1.1 in single player); **[mr]** Modrinth API
(`/v2/project/<slug>/version?loaders=["neoforge"]&game_versions=["1.21.1"]`); **[map]** taken from the four B-109 maps
without re-checking; **[inf]** my inference. Unknown stays unknown.

## Conclusion in short

- **Base: S2, the 2.0 source moved to 1.21.1, with the 1.1 decompile as the per-hook reference** and 1.1's own
  1.21.1 pieces carried over (ChunkStepMixin, Statuses, PoiFresh, RegionChunkCache with WorldGenRegionChunkMixin,
  ViewLead, PoiDebugMixin, ChunkMapFreshPoiMixin and five accessors, the 1.21.1 C2ME drop list, FeatureSafety's
  VANILLA_FIELDS, the AT's Mojang field name, the NeoForge wiring). One amendment to the planner's working order
  (section 1.3): 2.0's classes reference each other so densely that **the whole non-mixin tree (88 classes) has to
  compile before any jar loads**; the skeleton is therefore "all 88 classes compile on 1.21.1, mixins enabled group
  by group", not "a few classes first".
- **Hook table (all 128 mixins): A 94, B 19, C 5, D 10.** Of the 51 that 2.0 applies next to C2ME: A 31, B 11, C 1,
  D 8. 1.21.1's renames are smaller than feared: ChunkTaskPriorityQueueSorter, getChunkRangeFuture and the worldgen
  mailbox all still exist in 1.21.1 [bc] (they go in 1.21.2+, not 1.21); what is gone is ChunkStatus.generate
  (now ChunkStep.apply), ChunkMap.scheduleChunkGeneration, ChunkMap.playerLoadedChunk and ServerPlayer.untrackChunk
  (1.20.2 chunk sending), LevelRenderer.updateRenderChunks, and every Forge networking/handshake class.
- **The working assumption holds in substance**: companion-mode code first (lookups, previews, flight), the lead
  engine later, separately and optionally. Previews' value to this pack is less certain than their size suggests
  (risk 2: C2ME's density compiler is on in the pack and SharpTerrain gives up on compiled routers).
- **Biggest risks**: (1) PolyForm Shield's noncompete plus Unium's own README listing "1.21.1 NeoForge: v2.0
  planned" (talk to Norevy before sharing beyond them); (2) previews may degrade to the coarse estimate under C2ME's
  density compiler; (3) the 1.1 decompile does not recompile as is (event listener lambdas lost their types, raw
  generic casts, one Vineflower finally-block warning), so 1.1 is a reference, not a base.

## How this was derived

Scripts in the scratch folder `C:\Users\Ace\AppData\Local\Temp\claude\s\572060785324\scratchpad\port\` (all
read-only on their inputs):
- `parse-mixins.js`: parses every mixin source (2.0 and the 1.1 decompile, whose Vineflower output kept the
  class-retention Mixin annotations) into targets, priority, and per member the annotation kind, `method` strings,
  `@At` value/target. One known parse gap: WroughtnautColumnsMixin builds its `target` from concatenated strings
  (fixed by hand in its row); and the only two fully qualified annotations in 2.0, ChunkMapAccessor's `@org.spongepowered...Accessor` lines (checked by hand).
- `javap-collect.js` + `javap-supers.js`: one javap run over the 143 named classes, then four rounds over their
  superclasses and interfaces (237 classes), recording methods with descriptors and fields.
- `compare.js`: each member checked against 1.21.1: target class present; injector method name present (with the
  descriptor when the mixin gives one; superclasses walked, so a method found only in a superclass shows as
  "inherited", which for an injector means the mixin must move); every `@At` INVOKE/FIELD owner+name+descriptor
  present; SRG names flagged. **Control**: the same check over 1.1's 78 mixins (written for 1.21.1) resolves 266
  references with 5 failures, all explained: three hook methods that another mod merges in (ByePregen, Lithium)
  and NmtmsStructureGuardMixin, whose 1.1 copy still uses SRG names and so is dead on 1.21.1 (a 1.1 bug, row 87).
- `anchors.js`: one `javap -c -p` over the 30 vanilla classes injected at INVOKE/FIELD points, checking that each
  anchor still sits inside the target method body in 1.21.1. 84 anchors: all vanilla anchors found except those
  listed in the rows (Forge event-bus posts, the Forge fluid overload, gone methods).
- `c2me-mixins.js` + `overlap.js`: C2ME 0.4.0-alpha.0.124's 19 module jars (20 mixin configs) extracted from the installed jar,
  their 226 mixins read with `javap -v` (targets, injectors, @Overwrite), cross-referenced with 2.0's targets.
  `reference/source/c2me` holds only the NeoForge port's patches (the `C2ME-fabric` submodule is empty), so the
  jar was the only C2ME source used.
- `deps.js` (class reference closure), `breaks.js` (1.20.1/Forge API markers per class), `forge-uses.js` /
  `neo-uses.js` (every Forge/NeoForge reference).
- By hand: TagKeyMixin, HolderReferenceTagMixin, PlayerChunkPacketsMixin, JourneyMapPreviewMixin,
  WroughtnautColumnsMixin, CompanionChunkWaitsMixin and the ChunkMap/ChunkStep/WorldGenContext members were
  re-read against javap output; the port classes in the table are my judgement on top of the scripts' facts.

## 1. Base choice

### 1.1 What each base offers

| | S1: decompiled 1.1 + 2.0's features | S2: 2.0 source moved to 1.21.1, 1.1 as reference |
|---|---|---|
| 1.1's 1.21.1 work reused as it stands | All of it as text: 58 classes and 78 mixins already aimed at 1.21.1 (73 of 78 mixins resolve fully [bc]; the 5 others hook mod-merged methods or are dead SRG). | As knowledge per hook: every renamed descriptor, the Statuses shim, ChunkStepMixin's step offload, the NeoForge event and config wiring, the 1.21.1 C2ME drop list. Copied as text only for the 12 files 1.1 alone has (4 classes, 8 mixins) [src]. |
| What still has to be written | Every 2.0 feature: 2.0 has 88 classes and 128 mixins to 1.1's 58 and 78; 34 classes and 58 mixins exist only in 2.0 [src] (previews, flight, lookups, DensityPure, StallWatch, DirectMain ...), and the shared classes were rewritten in 2.0 (PriorityPool 707 lines with MAX_RUNNING, lock lending and more; NoiseShare, FlatClimate, FastNoise faster [map]). In S1 each must be grafted onto decompiled code. | The 1.20.1 to 1.21.1 changes in 2.0's text: 23 classes import Forge, 13 use the old ChunkStatus package, 7 read ChunkHolder futures (Either to ChunkResult), 2 `new ResourceLocation`, 1 hand-built chunk packet, networking, and 24 B/C mixins. 45 of 88 non-mixin classes carry no 1.20.1/Forge marker at all [src, breaks.js]. |
| Diff Unium's author gets | Against their own 2.0 source: everything differs (decompiled names `var1`.. in 43 files, no comments, Vineflower's reordering and casts); against their private 1.1 source: also noisy. Unreviewable. | Against 2.0: renames, NeoForge APIs and the reworked hooks only, in their own words and comments. The 1.1-only files arrive as decompiled text, which they can replace with their own originals. |
| Risk | The decompile does not recompile as is (section 6, risk 3); the 2.0 grafts are the larger half of the work anyway and would land on code nobody wrote. | Compile errors drive the work (visible, local). The lead path is re-planned on 1.1's design, which is the stalled one (risk 4). |

### 1.2 Recommendation

**S2.** It is the only base whose result Unium's author can read and take back, and it costs little of 1.1's value:
the per-hook adaptations are short and are read off the decompile (or off `m11.txt` in the scratch folder) while
porting each 2.0 mixin. Carry over as files from the decompile, cleaned: ChunkStepMixin (the 1.21.1 step
offload, then add 2.0's StageClock and Preview.afterSurface calls), Statuses, PoiFresh + ChunkMapFreshPoiMixin
(`ChunkMap.createEmptyChunk` HEAD [src]) + PoiDebugMixin (`PoiManager.add/remove` HEAD) + SectionStorageInvoker,
SimpleRegionStorageAccessor, IOWorkerStorageAccessor, MinecraftServerStorageAccessor, RegionChunkCache +
WorldGenRegionChunkMixin (`WorldGenRegion.getChunk` HEAD/RETURN), ViewLead. All of these act only when Unium leads
[map], so they belong to the lead package, not to the skeleton.

### 1.3 The amendment: compile the whole core first

`deps.js` over 2.0: starting from `Unium` and `UniumMixinPlugin`, the reference closure takes in 98 of the 213
files, 78 of the 88 non-mixin classes [src]. Even the 17 vanilla-targeting mixins of 1.1's companion set, with
Companion/Unium/Wiring/Config/BoostStats treated as stops, pull in 47 classes, among them Lod, PriorityPool,
DensityCompiler, TicketGovernor and ServerSupport (e.g. `Companion.summary()` calls Lod, FlightZone, TagKeyFast;
`ClimateMemo` keeps its scratch on PriorityPool workers; `Lod` calls PriorityPool.share, TicketGovernor and
StageClock). So a package cannot compile only "its" classes. What does split cleanly is the mixin side: mixins
are leaves (only accessors and invokers are referenced from the core), and 2.0 is built to run with any subset
of them, because the config has `defaultRequire: 0`, `Companion.applies` admits mixins by name, and
`Wiring.check()` switches a feature back to vanilla when its hooks were not recorded [src, map]. Hence:

- **Skeleton = every non-mixin class compiles on 1.21.1 + every accessor/invoker + only the mixins of 1.1's
  companion set in `unium.mixins.json`**; every other mixin class is left out of the source set and the config
  until its package. Features that need networking or a 1.21.1 redesign are switched off in the skeleton by the
  smallest possible edit (ServerSupport registers nothing, so the client never reports "ready" and Lod never
  sends; Companion.mayLead() answers false), each marked `PORT:` so its package replaces it.
- Later packages then own disjoint mixin classes plus the bodies of "their" core classes; the shared registries
  (`unium.mixins.json`, `Companion.MIXINS`, the Gradle exclude list, `Config` keys, `neoforge.mods.toml`) are
  touched in one small last commit per package, merged by the planner in order.

A third way, S1 for a quick 1.1-equivalent jar and S2 afterwards, would build the same thing twice; not
recommended.

## 2. The hook table (all 128 mixins of 2.0)

Columns: **Target and methods** as written for 1.20.1 (`mc.` = `net.minecraft.`; `ac:`/`in:`/`ov:` = accessor,
invoker, overwrite; priority shown as `pNNNN`). **1.21.1** = `compare.js` and `anchors.js` against the 1.21.1
jars [bc]; "present (N refs found)" means the target class, every injected method, accessor, shadow and @At
anchor resolved (anchors also inside the method body); mod targets were checked in the pack's jar where the mod is
installed, else on Modrinth [mr]. **1.1** = the 1.1 mixin of the same name, or one on the same target class [src];
"2.0 adds" lists members only 2.0 has. **Class** as the brief defines it (A copy with renames, B adapt, C redesign,
D drop). **Mode**: `comp` = in 2.0's `Companion.MIXINS` (applied next to C2ME, the only mode single player runs);
`(1.1 comp)` = also in 1.1's list of 21; `lead` = applied only when Unium leads or C2ME is absent; `client` =
client-side config list.

Counts: **A 94, B 19, C 5, D 10** (all); **companion set (51): A 31, B 11, C 1, D 8**. The companion mixins that act
on this pack (their mod is present or they hook vanilla): the 17 vanilla ones of 1.1's set, ClimateSamplerMemo,
TagKey, HolderReferenceTag, ConnectionFaultLog, Balm (probably moot, row 1), the five preview mixins that matter
here (PlayerChunkPackets, ChunkMapAccessor, ClientChunkCachePreview, ClientPacketListenerPreview, JourneyMapPreview),
Flywheel (if the 1.0.4 bug survives in 1.0.6), the five flight mixins on vanilla, CompanionChunkWaits: about 33.
In 1.1's set, NmtmsData, NoiseChunkBindLog (ByePregen), ZetaEventBus and IntegratedApiPieceCounts are inert here
(mods absent; modlist searched by quoted ID).

A means "the hook still lands"; it does not promise identical behaviour. Rows that copy vanilla maths (aquifer,
surface rules, noise) need a vanilla 1.20.1 vs 1.21.1 diff of that method before the exactness claim is trusted;
the terrain fingerprint is the check (section 5).

| # | Mixin | Target and methods (1.20.1) | 1.21.1 | 1.1 counterpart | Class | Mode |
|---|---|---|---|---|---|---|
| 1 | BalmConfigMixin | net.blay09.mods.balm.common.config.AbstractBalmConfig: getActiveConfig | mod target; Balm 21.0.67 in pack, class AbstractBalmConfig present (jar); Map.computeIfAbsent shape inside getActiveConfig not checked | none | B | comp |
| 2 | BeardifierAccessor | mc.world.level.levelgen.Beardifier: ac:pieceIterator, ac:junctionIterator | present (2 refs found) | same name | A | comp (1.1 comp) |
| 3 | BeardifierFilterMixin | mc.world.level.levelgen.Beardifier: compute | present (6 refs found) | none; same target: BeardifierAccessor, BeardifierZeroMixin | A | lead |
| 4 | BeardifierInvoker | mc.world.level.levelgen.Beardifier: in:getBeardContribution, in:getBuryContribution | present (2 refs found) | none; same target: BeardifierAccessor, BeardifierZeroMixin | A | lead |
| 5 | BeardifierZeroMixin | mc.world.level.levelgen.Beardifier p1100: compute | compute present; C2ME opts-worldgen-vanilla @Overwrites Beardifier.compute and getBuryContribution: Unium injects at p1100, after it, as 1.1 does in the pack today | same name (1.1 companion) | A | comp (1.1 comp) |
| 6 | BiomeManagerAccessor | mc.world.level.biome.BiomeManager: ac:biomeZoomSeed, ac:noiseBiomeSource | present (2 refs found) | same name | A | comp (1.1 comp) |
| 7 | BiomeManagerFastMixin | mc.world.level.biome.BiomeManager p1100: getBiome | getBiome present; C2ME opts-natives-math @Overwrites BiomeManager.getBiome; Unium p1100 HEAD inject, as 1.1 | same name (1.1 companion) | A | comp (1.1 comp) |
| 8 | BiomeSourceMixin | mc.world.level.biome.BiomeSource: findBiomeHorizontal | present (4 refs found) | same name | A | comp (1.1 comp) |
| 9 | BlendedNoiseFastMixin | mc.world.level.levelgen.synth.BlendedNoise p2000: compute | present (2 refs found) | same name | A | lead |
| 10 | BlockableEventLoopAccessor | mc.util.thread.BlockableEventLoop: ac:blockingCount, ac:pendingRunnables | present (2 refs found) | same name; 2.0 adds Accessor:pendingRunnables | A | lead |
| 11 | BlockableEventLoopBlockMixin | mc.util.thread.BlockableEventLoop: managedBlock, waitForTasks | present (4 refs found) | none; same target: BlockableEventLoopAccessor | A | lead |
| 12 | BobbyPreviewMixin | mc.client.multiplayer.ClientChunkCache p2000: saveRealChunk | saveRealChunk is a Bobby-added method on ClientChunkCache; Bobby has no NeoForge 1.21.1 build on Modrinth (0 versions) | none | D | comp, client |
| 13 | CacheAllInCellAccessor | mc.world.level.levelgen.NoiseChunk$CacheAllInCell: ac:values, ac:noiseFiller | present (2 refs found) | same name | A | lead |
| 14 | ChunkAccessNoiseAccessor | mc.world.level.chunk.ChunkAccess: ac:noiseChunk | present (2 refs found) | same name | A | lead |
| 15 | ChunkExecutorPumpMixin | mc.server.level.ServerChunkCache$MainThreadExecutor: m_7245_ | SRG m_7245_ = pollTask (1.1 uses pollTask); present | same name, pollTask | A | lead |
| 16 | ChunkGeneratorMixin | mc.world.level.chunk.ChunkGenerator: tryGenerateStructure | present (2 refs found) | same name | A | lead |
| 17 | ChunkGeneratorStructureStateAccessor | mc.world.level.chunk.ChunkGeneratorStructureState: ac:ringPositions | present (1 refs found) | same name | A | comp (1.1 comp) |
| 18 | ChunkHolderProtoMarksMixin | mc.server.level.ChunkHolder p1500: mfix$markAsNeedingProtoChunkDrop | hooks ModernFix-merged mfix$markAsNeedingProtoChunkDrop; ModernFix 5.27.27 has ChunkHolderMixin.markAsNeedingProtoChunkDrop (jar); merged name and whenCompleteAsync shape unverified | none (1.1 has ProtoDropMap only) | B | lead |
| 19 | ChunkHolderSaveInvoker | mc.server.level.ChunkHolder: in:addSaveDependency | present (1 refs found) | none | A | lead |
| 20 | ChunkMapAccessor | mc.server.level.ChunkMap: in:getVisibleChunkIfPresent | getVisibleChunkIfPresent present; C2ME rewrites-chunk-system @Overwrites it (an invoker still works); 2.0 also declares accessors mainThreadExecutor and level (fully qualified annotations the parser missed, checked by hand: both fields present [bc]) | same name (not in 1.1 companion list) | A | comp |
| 21 | ChunkMapDirectMainMixin | mc.server.level.ChunkMap: <init> | <init>, mainThreadMailbox, mainThreadExecutor present; DirectMain posts through the sorter path, which 1.21.1 still has but no longer uses for generation steps | none | B | lead |
| 22 | ChunkMapEarlySendMixin | mc.server.level.ChunkMap: prepareAccessibleChunk, playerLoadedChunk | playerLoadedChunk gone (1.20.2 chunk sending moved to PlayerChunkSender.sendChunk/markChunkPendingToSend); Forge fireChunkWatch -> NeoForge EventHooks | none | C | lead |
| 23 | ChunkMapFeatureDispatchMixin | mc.server.level.ChunkMap p1100: scheduleChunkGeneration | scheduleChunkGeneration gone; 1.21 runs steps through ChunkMap.applyStep / ChunkGenerationTask / ChunkStep.apply | none (1.1 ChunkStepMixin covers the step) | C | lead |
| 24 | ChunkMapPlayersMixin | mc.server.level.ChunkMap: updatePlayerStatus | present (2 refs found) | same name | A | lead |
| 25 | ChunkMapPreviewMixin | mc.server.level.ChunkMap: updateChunkTracking | present (2 refs found) | none; same target: ChunkMapAccessor, ChunkMapFreshPoiMixin, ChunkMapPlayersMixin | A | lead |
| 26 | ChunkMapProtoDropMixin | mc.server.level.ChunkMap p1500: <init> | present (1 refs found) | same name | A | lead |
| 27 | ChunkMapRangeFutureMixin | mc.server.level.ChunkMap: getChunkRangeFuture | getChunkRangeFuture still present, new signature (ChunkHolder,int,IntFunction), now only for FULL/ticking promotion; generation neighbourhoods moved to ChunkGenerationTask/StaticCache2D | none | C | lead |
| 28 | ChunkMapUnloadMixin | mc.server.level.ChunkMap: tick, processUnloads | present (12 refs found) | same name | A | lead |
| 29 | ChunkStatusMixin | mc.world.level.chunk.ChunkStatus: generate | class moved to world.level.chunk.status; generate() gone: steps are ChunkStep.apply(WorldGenContext, StaticCache2D, ChunkAccess) | ChunkStepMixin (1.1) is the 1.21.1 redesign: same offload, ChunkStep.apply HEAD/RETURN; lacks 2.0 StageClock and Preview.afterSurface | C | lead |
| 30 | ChunkTaskPriorityQueueAccessor | mc.server.level.ChunkTaskPriorityQueue: ac:maxTasks | present (1 refs found) | same name | A | lead |
| 31 | ChunkTaskPriorityQueueMixin | mc.server.level.ChunkTaskPriorityQueue: pop | present (7 refs found) | same name | A | lead |
| 32 | ClientChunkCachePreviewMixin | mc.client.multiplayer.ClientChunkCache: replaceWithPacketData, drop | replaceWithPacketData, drop present; Forge IEventBus.post(Event)Z calls are NeoForge.EVENT_BUS.post(Event)Event in 1.21.1 (desc differs) | none | B | comp, client |
| 33 | ClientPacketListenerPreviewMixin | mc.client.multiplayer.ClientPacketListener: handleLevelChunkWithLight, handleForgetLevelChunk | all anchors present (handleLevelChunkWithLight, handleForgetLevelChunk, queueLightUpdate); the helper code (PreviewChunks light reset) is B | none | A | comp, client |
| 34 | ClimateRTreeFlatMixin | mc.world.level.biome.Climate$RTree p1100: search | present (1 refs found) | same name | A | comp (1.1 comp) |
| 35 | ClimateSamplerMemoMixin | mc.world.level.biome.Climate$Sampler: sample | present (2 refs found) | none | A | comp |
| 36 | CompanionChunkWaitsMixin | mc.server.level.ServerChunkCache p1500: getChunk, getChunkBlocking | getChunk desc: ChunkStatus moved package; m_18701_ = managedBlock; getChunkBlocking is Lithium 0.15.4s (present); C2ME base/instrumentation WrapOperations the same managedBlock call and rewrites-chunk-system injects getChunk HEAD | none by name; 1.1 ServerChunkCacheMixin already has these two anchors in 1.21.1 form | B | comp |
| 37 | ConcentricRingsPlacementMixin | mc.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement: isPlacementChunk | present (1 refs found) | same name | A | comp (1.1 comp) |
| 38 | ConfiguredFeatureGuardMixin | mc.world.level.levelgen.feature.ConfiguredFeature: place | present (2 refs found) | same name | A | lead |
| 39 | ConnectionFaultLogMixin | mc.network.Connection: exceptionCaught | Connection.exceptionCaught present | none | A | comp |
| 40 | CountOnEveryLayerPlacementMixin | mc.world.level.levelgen.placement.CountOnEveryLayerPlacement: getPositions, findOnGroundYPosition | present (3 refs found) | same name | A | comp (1.1 comp) |
| 41 | DensityHashMixin | 13 DensityFunctions/CubicSpline types: hashCode | present (2 refs found) | same name | A | lead |
| 42 | DensityMapAllMemoMixin | 9 DensityFunctions/CubicSpline types: mapAll | present (2 refs found) | same name | A | lead |
| 43 | DensityMappedMemoMixin | mc.world.level.levelgen.DensityFunctions$Mapped: mapAll | present (2 refs found) | same name | A | lead |
| 44 | DistanceManagerAccessor | mc.server.level.DistanceManager: ac:playersPerChunk | present (1 refs found) | same name | A | lead |
| 45 | DistanceManagerDirectTicketsMixin | mc.server.level.DistanceManager: <init> | present (2 refs found) | none; same target: DistanceManagerAccessor | A | lead |
| 46 | DistanceManagerLightMixin | mc.server.level.DistanceManager: addTicket, removeTicket | present (2 refs found) | none; same target: DistanceManagerAccessor | A | lead |
| 47 | DistanceManagerReleaseMixin | mc.server.level.DistanceManager: runAllUpdates | present (2 refs found) | none; same target: DistanceManagerAccessor | A | lead |
| 48 | DistanceManagerUpdatesMixin | mc.server.level.DistanceManager: runAllUpdates | present (4 refs found) | none; same target: DistanceManagerAccessor | A | lead |
| 49 | EndDragonFightMixin | mc.world.level.dimension.end.EndDragonFight: findExitPortal, hasActiveExitPortal | present (4 refs found) | same name | A | comp (1.1 comp) |
| 50 | FarsightDiskPreviewMixin | com.farsight.preview.PreviewRegionFileManager: saveChunkPacket | Farsight not in pack; no Modrinth project under "farsight"; NeoForge 1.21.1 build unknown; pinned to Farsight 1.20.1-5.1 | none | D | comp, client |
| 51 | FarsightEventsMixin | com.farsight.FarsightMod: lambda$clientSetup$4, lambda$clientSetup$3 | as FarsightDiskPreviewMixin; also Forge IEventBus | none | D | comp, client |
| 52 | FarsightPreviewMixin | com.farsight.FarsightClientChunkManager: delayUnload, m_194116_, m_104455_ | as FarsightDiskPreviewMixin; SRG names m_194116_, m_104455_ | none | D | comp, client |
| 53 | FeaturePlacementMixin | mc.world.level.chunk.ChunkGenerator p3000: applyBiomeDecoration | present (2 refs found) | same name; Vineflower flagged its finally blocks ($VF comment): take 2.0s text | A | lead |
| 54 | FlightAetherReduxClientMixin | net.zepalesque.redux.client.event.listener.ClientQuicksoilListener: movementHandling | Aether Redux not in pack; no Modrinth project under "aether-redux"; Forge LivingTickEvent signature and SRG-shaped injection point (AetherBeforeTerrain) | none | D | comp, client |
| 55 | FlightAetherReduxMixin | net.zepalesque.redux.event.listener.MobListener: movementHandling | as FlightAetherReduxClientMixin | none | D | comp |
| 56 | FlightBlockCollisionsMixin | mc.world.level.BlockCollisions: getChunk | present (4 refs found) | none | A | comp |
| 57 | FlightFallSupportMixin | mc.server.level.ServerPlayer: doCheckFallDamage | present (4 refs found) | none | A | comp |
| 58 | FlightMovementStatisticsMixin | mc.world.entity.player.Player: checkMovementStatistics | checkMovementStatistics(DDD)V moved from Player to ServerPlayer in 1.21.1 (javap); onClimbable anchor present (inherited); ForgeConfig use | none | B | comp |
| 59 | FlightNoWaitMixin | mc.world.entity.Entity: move, checkInsideBlocks, lambda$updateInWaterStateAndDoWaterCurrentPushing$8, updateFluidHeightAndDoFluidPushing, updateFluidOnEyes, setPosRaw | move, checkInsideBlocks, setPosRaw, updateFluidOnEyes present with anchors; Forge-only updateFluidHeightAndDoFluidPushing(Predicate) overload and lambda$updateInWaterStateAndDoWaterCurrentPushing$8 gone (NeoForge FluidType path: lambdas $21/$22); FlightCollisionSweep/LionfishFluid ASM shape checks must be re-derived | none | B | comp |
| 60 | FlightQuarkLaddersMixin | org.violetmoon.quark.content.tweaks.module.EnhancedLaddersModule$Client: onPlayerTick | Quark has NeoForge 1.21.1 (4.1-489, Modrinth), not in pack; pin 4.0-462 and SRG m_6147_ (onClimbable) to redo | none | B | comp |
| 61 | FlowingFluidOcclusionMixin | mc.world.level.material.FlowingFluid: canPassThroughWall | present (1 refs found) | same name | A | comp (1.1 comp) |
| 62 | FluidStatusAccessor | mc.world.level.levelgen.Aquifer$FluidStatus: ac:fluidLevel | present (1 refs found) | same name | A | lead |
| 63 | FlywheelPageBoundsMixin | dev.engine_room.flywheel.backend.engine.indirect.IndirectInstancer: (interface/shadows only) | Flywheel 1.0.6 nested in Create 6.0.10 (pin is 1.0.4); IndirectInstancer and its InstancePage present; whether the crash it fixes still exists in 1.0.6 is unknown | none | B | comp, client |
| 64 | FtbChunksPreviewMixin | dev.ftb.mods.ftbchunks.client.FTBChunksClient: handlePacket | FTB Chunks not in pack (FTB Library/Teams/Quests are); no Modrinth project under "ftb-chunks-forge", CurseForge not checked; FTBChunksClient.handlePacket unverified | none | B | comp, client |
| 65 | GameRulesKeyMixin | mc.world.level.GameRules$Key: (interface/shadows only) | present (0 refs found) | same name | A | comp (1.1 comp) |
| 66 | GameRulesMixin | mc.world.level.GameRules: getRule | present (1 refs found) | same name | A | comp (1.1 comp) |
| 67 | HandshakeHandlerMixin | forge.network.HandshakeHandler: tickServer | Forge net.minecraftforge.network.HandshakeHandler (login handshake, fastLogin); NeoForge 1.21.1 negotiates in the configuration phase, no counterpart | none | D | lead |
| 68 | HandshakeSentListMixin | forge.network.HandshakeHandler: <init> | Forge HandshakeHandler sent-list leak fix; no NeoForge counterpart | none | D | comp |
| 69 | HolderReferenceTagMixin | mc.core.Holder$Reference: bindTags, is | present (3 refs found) | none | A | comp |
| 70 | IOWorkerParallelSaveMixin | mc.world.level.chunk.storage.IOWorker: storePendingChunk, createOldDataForRegion | present; 2.0 adds createOldDataForRegion (C2ME rewrites-chunk-system overwrites it; dropped when leading) | same name, without createOldDataForRegion | A | lead |
| 71 | IOWorkerPendingStoreAccessor | mc.world.level.chunk.storage.IOWorker$PendingStore: ac:data, ac:result | present (2 refs found) | same name | A | lead |
| 72 | ImprovedNoiseMixin | mc.world.level.levelgen.synth.ImprovedNoise: <init> | present (2 refs found) | same name | A | lead |
| 73 | IntegratedApiPieceCountsMixin | com.craisinlord.integrated_api.misc.structurepiececounter.StructurePieceCountsManager: <init> | mod target; Integrated API has NeoForge 1.21.1 (1.10.0, Modrinth), not in pack | same name | A | comp (1.1 comp) |
| 74 | JourneyMapPreviewMixin | journeymap.client.io.nbt.JMChunkLoader: getChunkMdFromMemory | JourneyMap 1.21.1-6.0.10 in pack: JMChunkLoader.getChunkMdFromMemory(Level,int,int) calls Level.getChunk(II) (jar bytecode); rename m_6325_ -> getChunk | none | A | comp, client |
| 75 | LegacyRandomSourceAccessor | mc.world.level.levelgen.LegacyRandomSource: ac:seed | present (1 refs found) | same name | A | lead |
| 76 | LevelChunkFromRegionMixin | mc.world.level.Level: getChunk | getChunk desc: ChunkStatus moved package (rename only) | same name | A | lead |
| 77 | LevelChunkPostProcessMixin | mc.world.level.chunk.LevelChunk: postProcessGeneration | present (2 refs found) | same name | A | lead |
| 78 | LevelDifficultyMixin | mc.world.level.Level: getCurrentDifficultyAt | present (2 refs found) | same name | A | lead |
| 79 | LevelRendererFlightMixin | mc.client.renderer.LevelRenderer: updateRenderChunks | updateRenderChunks and ChunkRenderDispatcher$RenderChunk gone (1.20.2: SectionRenderDispatcher, setupRender/applyFrustum); with Sodium 0.8 in the pack the vanilla section path does not run at all | none | C | comp, client |
| 80 | LevelTickPumpMixin | mc.world.level.Level: tickBlockEntities | present (1 refs found) | none; same target: LevelChunkFromRegionMixin, LevelDifficultyMixin | A | lead |
| 81 | LoginWrapperAccessor | forge.network.LoginWrapper: in:sendServerToClientLoginPacket | Forge LoginWrapper; no counterpart | none | D | lead |
| 82 | LostCitiesTodoMixin | mcjty.lostcities.worldgen.GlobalTodo: executeAndClearTodo | mod target; Lost Cities has NeoForge 1.21.1 (1.21-8.4.8), not in pack | same name | A | lead |
| 83 | MinecraftServerMixin | mc.server.MinecraftServer: pollTaskInternal, stopServer, runServer, waitUntilNextTick, tickServer, prepareLevels | nextTickTime/delayedTasksMaxNextTickTime are ...Nanos in 1.21.1; ServerLifecycleHooks moved to NeoForge; other anchors present | same name, already renamed to the Nanos fields | B | lead |
| 84 | MoogsPieceCountsMixin | com.finndog.moogs_structures.misc.structurepiececounter.StructurePieceCountsManager: (interface/shadows only) | mod target, ASM patch pinned to one Moogs version; Moogs Structure Lib has NeoForge 1.21.1 (3.4.2), not in pack | none | B | comp |
| 85 | MovePlayerZoneMixin | mc.server.network.ServerGamePacketListenerImpl: handleMovePlayer, isPlayerCollidingWithAnythingNew, teleport | present (19 refs found) | none | A | comp |
| 86 | NmtmsDataMixin | com.windrinn.ash_of_sin_no_more_too_many_structures.util.NoMoreTooManyStructuresSavedData: lambda$addPlacedObject$1/lambda$load$0, lambda$checkPlacement$5, checkPlacement/addPlacedObject | mod target (No More Too Many Structures); not in pack; NeoForge 1.21.1 build unknown (no Modrinth slug found) | same name | A | comp (1.1 comp) |
| 87 | NmtmsStructureGuardMixin | mc.world.level.chunk.ChunkGenerator p3000: m_223104_ | SRG m_223104_ / StructureManager.m_220516_ never match on 1.21.1 (Mojang names at run time): tryGenerateStructure / setStartForStructure | same name, still SRG: dead on 1.21.1 (require 0, silent) | B | lead |
| 88 | NoiseBasedAquiferAccessor | mc.world.level.levelgen.Aquifer$NoiseBasedAquifer: ac:aquiferLocationCache, ac:positionalRandomFactory, ac:globalFluidPicker, in:getIndex, in:getAquiferStatus | present (5 refs found) | same name | A | lead |
| 89 | NoiseBasedAquiferMixin | mc.world.level.levelgen.Aquifer$NoiseBasedAquifer: (interface/shadows only) | all members present; its AquiferFast path re-implements vanilla computeSubstance: diff that method 1.20.1 vs 1.21.1 before trusting exactness; C2ME opts-worldgen-vanilla overwrites computeSubstance (lead/no-C2ME only) | none; same target: NoiseBasedAquiferAccessor | A | lead |
| 90 | NoiseBasedChunkGeneratorMixin | mc.world.level.levelgen.NoiseBasedChunkGenerator: doFill, applyCarvers, fillFromNoise/createBiomes, getBaseHeight, fillFromNoise | present (10 refs found) | same name | A | lead |
| 91 | NoiseChunkBindLogMixin | mc.world.level.levelgen.NoiseChunk p1100: byepregen$bindFinalDensityColumn | hooks ByePregen-merged byepregen$bindFinalDensityColumn; ByePregen has NeoForge 1.21.1 (1.1.3.4), not in pack | same name | A | comp (1.1 comp) |
| 92 | NoiseChunkDriverMixin | mc.world.level.levelgen.NoiseChunk: <init>, lambda$new$0/m_209215_, forIndex | lambda$new$0 present; drop the SRG alias m_209215_ | same name | A | lead |
| 93 | NoiseChunkMemoMixin | mc.world.level.levelgen.NoiseChunk: <init>, <init>/cachedClimateSampler, cachedClimateSampler | present (13 refs found) | same name; 2.0 adds Shadow:firstNoiseX, Shadow:firstNoiseZ, Shadow:noiseSizeXZ | A | lead |
| 94 | NoiseChunkRawAccessor | mc.world.level.levelgen.NoiseChunk: in:cachedClimateSampler | present (1 refs found) | none; same target: NoiseChunkBindLogMixin, NoiseChunkDriverMixin, NoiseChunkMemoMixin | A | lead |
| 95 | NoiseChunkShareMixin | mc.world.level.levelgen.NoiseChunk: <init>, fillSlice, computePreliminarySurfaceLevel | present (17 refs found) | same name | A | lead |
| 96 | NoiseChunkSkyMixin | mc.world.level.levelgen.NoiseChunk: selectCellYZ, advanceCellX/initializeForFirstCellX/stopInterpolation, getInterpolatedState | present (21 refs found) | same name | A | lead |
| 97 | NoiseGeneratorFillInvoker | mc.world.level.levelgen.NoiseBasedChunkGenerator: in:doFill | present (1 refs found) | same name | A | lead |
| 98 | NoiseGeneratorRawAccessor | mc.world.level.levelgen.NoiseBasedChunkGenerator: ac:globalFluidPicker | present (1 refs found) | none; same target: NoiseBasedChunkGeneratorMixin, NoiseGeneratorFillInvoker | A | lead |
| 99 | NoiseInterpolatorAccessor | mc.world.level.levelgen.NoiseChunk$NoiseInterpolator: ac:noise000, ac:noise001, ac:noise100, ac:noise101, ac:noise010, ac:noise011, ac:noise110, ac:noise111 | present (8 refs found) | same name | A | lead |
| 100 | NoiseInterpolatorLazyMixin | mc.world.level.levelgen.NoiseChunk$NoiseInterpolator: <init>, selectCellYZ, compute, fillArray | present (23 refs found) | same name; 2.0 adds <init>, selectCellYZ, fillArray | A | lead |
| 101 | NoiseInterpolatorSliceAccessor | mc.world.level.levelgen.NoiseChunk$NoiseInterpolator: ac:slice0, ac:slice1 | present (2 refs found) | same name | A | lead |
| 102 | PalettedContainerPackMixin | mc.world.level.chunk.PalettedContainer: pack | present (3 refs found) | same name | A | comp (1.1 comp) |
| 103 | PerlinNoiseFastMixin | mc.world.level.levelgen.synth.PerlinNoise p2000: <init>, getValue | present; C2ME opts-math @Overwrites PerlinNoise.getValue (lead/no-C2ME only) | same name; 2.0 adds 4 shadows and <init> | A | lead |
| 104 | PlayerChunkPacketsMixin | mc.server.network.ServerGamePacketListenerImpl p900: send | send(Packet,PacketSendListener) moved to ServerCommonPacketListenerImpl (1.20.2): retarget there and filter to ServerGamePacketListenerImpl | none | B | comp |
| 105 | RandomStateShareMixin | mc.world.level.levelgen.RandomState: (interface/shadows only) | present (1 refs found) | same name | A | lead |
| 106 | RegionFileAccessor | mc.world.level.chunk.storage.RegionFile: ac:version, in:write | present (2 refs found) | same name | A | lead |
| 107 | RegionFileStorageAccessor | mc.world.level.chunk.storage.RegionFileStorage: in:getRegionFile, in:write, ac:regionCache, ac:folder, ac:sync | present (5 refs found) | same name; 2.0 adds Accessor:regionCache, Accessor:sync | A | lead |
| 108 | RegionFileStorageFastReadMixin | mc.world.level.chunk.storage.RegionFileStorage: getRegionFile, read, scanChunk | getRegionFile, read, scanChunk present (1.20.5+ RegionStorageInfo changes constructors, not these) | none (1.1 has SimpleRegionStorageAccessor, SectionStorageInvoker instead) | A | lead |
| 109 | ServerChunkCacheInvoker | mc.server.level.ServerChunkCache: in:getChunkFutureMainThread | present (1 refs found) | same name | A | comp (1.1 comp) |
| 110 | ServerChunkCacheMixin | mc.server.level.ServerChunkCache p1500: getChunk, getChunkBlocking | getChunk desc (ChunkStatus package), m_18701_ = managedBlock; getChunkBlocking from Lithium | same name | B | lead |
| 111 | ServerChunkCacheTickPumpMixin | mc.server.level.ServerChunkCache: tick | present (3 refs found) | none; same target: ServerChunkCacheInvoker, ServerChunkCacheMixin | A | lead |
| 112 | ServerLevelMixin | mc.server.level.ServerLevel: onStructureStartsAvailable | present (2 refs found) | same name | A | lead |
| 113 | ServerLevelTickPumpMixin | mc.server.level.ServerLevel: tick | present (2 refs found) | none; same target: ServerLevelMixin | A | lead |
| 114 | ServerPlayerWatchMixin | mc.server.level.ServerPlayer: untrackChunk | untrackChunk gone (1.20.2): PlayerChunkSender.dropChunk / ChunkMap.dropChunk | none | B | lead |
| 115 | SorterMessageAccessor | mc.server.level.ChunkTaskPriorityQueueSorter$Message: ac:task | ChunkTaskPriorityQueueSorter$Message.task still present in 1.21.1 | none | A | lead |
| 116 | StructureStartPlacementMixin | mc.world.level.levelgen.structure.StructureStart: placeInChunk | present (5 refs found) | same name | A | lead |
| 117 | StructureTemplateCacheMixin | mc.world.level.levelgen.structure.templatesystem.StructureTemplateManager p900: get | StructureTemplateManager.get present; gated on ModernFix 5.27.51+mc1.20.1 (pack: 5.27.27+mc1.21.1) and its LocalCache; re-pin after checking ModernFix 1.21.1 still swaps the cache | none | B | lead |
| 118 | StructureTemplatePaletteMixin | mc.world.level.levelgen.structure.templatesystem.StructureTemplate$Palette: <init> | present (2 refs found) | same name | A | lead |
| 119 | SurfaceContextMixin | mc.world.level.levelgen.SurfaceRules$Context: ov:updateY | updateY present; C2ME opts-allocs @Overwrites it too (1.1 LEAD_DROPS removes C2MEs when leading) | same name | A | lead |
| 120 | SurfaceSequenceMixin | mc.world.level.levelgen.SurfaceRules$SequenceRule: <init>, ov:tryApply | tryApply present; C2ME opts-allocs @Overwrites it too (dropped when leading) | same name; 2.0 adds <init> | A | lead |
| 121 | SurfaceSystemBiomeMixin | mc.world.level.levelgen.SurfaceSystem: buildSurface | present (3 refs found) | same name | A | comp (1.1 comp) |
| 122 | TagKeyMixin | mc.tags.TagKey: create | present (2 refs found) | none | A | comp |
| 123 | TickTaskAccessor | mc.server.TickTask: ac:runnable | present (1 refs found) | none | A | lead |
| 124 | VanillaRegistriesMixin | mc.data.registries.VanillaRegistries: createLookup | present (2 refs found) | same name | A | comp (1.1 comp) |
| 125 | WroughtnautColumnsMixin | com.bobmowzie.mowziesmobs.server.world.feature.structure.WroughtnautChamberStructure: generatePieces, tryWroughtChamber | Mowzie's 1.8.2 for 1.21.1 in pack: generatePieces, tryWroughtChamber present, calls ChunkGenerator.getBaseColumn (SRG m_214184_); plugin never applies it with C2ME | none | B | lead |
| 126 | XaeroMapPreviewMixin | xaero.map.MapWriter: writeChunk | Xaero's World Map has NeoForge 1.21.1 (1.47.0), not in pack; SRG m_6522_/m_6325_ -> getChunk; MapWriter.writeChunk unverified | none | B | comp, client |
| 127 | XenonInitialBuildMixin | me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager: (interface/shadows only) | Xenon is a Forge 1.20.1 Embeddium fork (no NeoForge 1.21.1 build); Sodium 0.8 internals differ | none | D | comp, client |
| 128 | ZetaEventBusMixin | org.violetmoon.zetaimplforge.event.ForgeZetaEventBus: subscribeMethod | mod target; Zeta has NeoForge 1.21.1 (1.1-41), not in pack | same name | A | comp (1.1 comp) |

## 3. Non-mixin work

### 3.1 Forge to NeoForge 21.1, every `net.minecraftforge` use (49 distinct references in 34 files: 23 classes, 11 mixins [src])

Counterparts marked [bc] were confirmed with javap on NeoForge 21.1.265; [1.1] = the 1.1 decompile already uses it.

| Forge 1.20.1 (files) | NeoForge 21.1 counterpart |
|---|---|
| `fml.loading.FMLLoader`, `FMLEnvironment`, `FMLPaths(.CONFIGDIR)` (Companion, UniumMixinPlugin, FeatureSafety, Lod, PriorityPool, LionfishFluid, LockFreeStructures, MiscTweaksFlight, EarlyStart, LegacyNames, Unium, ServerSupport) | `net.neoforged.fml.loading.*`, same names; `getLoadingModList().getModFileById` [1.1] |
| `fml.ModList` (ChunkyInFlight, EarlyStart, NmtmsGuard, Wiring, ClientSide) | `net.neoforged.fml.ModList` [1.1] |
| `fml.common.Mod`, `ModLoadingContext`, `javafmlmod.FMLJavaModLoadingContext` (Unium, Config) | `net.neoforged.fml.common.Mod`; constructor `Unium(IEventBus modBus, ModContainer)` [1.1] |
| `fml.IExtensionPoint` + `network.NetworkConstants.IGNORESERVERONLY` (Unium) | `displayTest="IGNORE_ALL_VERSION"` in `neoforge.mods.toml` [1.1] |
| `common.ForgeConfigSpec`, `fml.config.ModConfig`, `fml.event.config.ModConfigEvent` (Config) | `net.neoforged.neoforge.common.ModConfigSpec`, `container.registerConfig(ModConfig.Type.COMMON, spec)`, `net.neoforged.fml.event.config.ModConfigEvent` [1.1] |
| `fml.event.lifecycle.FMLLoadCompleteEvent` (Unium) | `net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent` on the mod bus [1.1] |
| `common.MinecraftForge(.EVENT_BUS)` (Unium, InertWater, JobTiming, ClientSide) | `net.neoforged.neoforge.common.NeoForge.EVENT_BUS` [1.1] |
| `event.TickEvent.ServerTickEvent/LevelTickEvent/ClientTickEvent` + `Phase.END` (Unium, ClientSide) | `neoforge.event.tick.ServerTickEvent.Post`, `LevelTickEvent.Post` [1.1], `neoforge.client.event.ClientTickEvent.Post` [bc] |
| `event.server.ServerAboutToStart/Started/Stopping/StoppedEvent` (Unium) | `net.neoforged.neoforge.event.server.*` [1.1] |
| `event.level.ChunkEvent(.Load)`, `LevelEvent`, `BlockEvent` (JobTiming, ClientChunkCachePreviewMixin, ClientSide, InertWater) | `net.neoforged.neoforge.event.level.ChunkEvent$Load/$Unload` [bc], `LevelEvent`, `BlockEvent` |
| `client.event.ClientPlayerNetworkEvent` (ClientSide) | `net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn/LoggingOut` [inf] |
| `event.ForgeEventFactory.fireChunkWatch` (ChunkMapEarlySendMixin) | `net.neoforged.neoforge.event.EventHooks.fireChunkWatch(ServerPlayer, LevelChunk, ServerLevel)` [bc] |
| `eventbus.api.Event`, `IEventBus` (ClientChunkCachePreviewMixin, FarsightEventsMixin) | `net.neoforged.bus.api.Event`, `IEventBus`; `post` returns the event, not a boolean (descriptor differs [bc]) |
| `eventbus.EventBus`, `ListenerList`, `api.EventListenerHelper`, `IEventListener` (InertWater: inspects who listens to BlockEvent) | no public equivalent known in `net.neoforged.bus`: redesign or drop that check (InertWater is lead/no-C2ME only) [inf] |
| `common.Tags` (BiomePreview, LodTerrain) | `net.neoforged.neoforge.common.Tags`; biome tags are `c:` tags with new names (`Tags.Biomes.IS_SANDY`, `IS_SNOWY`, `IS_DESERT`, `IS_BADLANDS`, `IS_MUSHROOM`, `IS_OCEAN` exist [bc]); map each use |
| `common.ForgeConfig` (FlightMovementStatisticsMixin, FlightQuarkLaddersMixin: ladder bounding box) | `net.neoforged.neoforge.common.NeoForgeConfig.SERVER.fullBoundingBoxLadders` [bc] |
| `event.entity.living.LivingEvent$LivingTickEvent` (Aether Redux flight mixins) | `neoforge.event.tick.EntityTickEvent.Pre/Post`; moot, both rows are D |
| `registries.ForgeRegistries` (NmtmsGuard) | `BuiltInRegistries` |
| `server.ServerLifecycleHooks` (NmtmsGuard, NoiseShare, ServerWaits, MinecraftServerMixin) | `net.neoforged.neoforge.server.ServerLifecycleHooks` [1.1] |
| `api.distmarker.Dist` (Lod, PriorityPool, Unium) | `net.neoforged.api.distmarker.Dist` |
| `network.NetworkRegistry`, `simple.SimpleChannel`, `NetworkDirection`, `NetworkHooks` (ServerSupport) | rewrite, 3.3 |
| `network.HandshakeHandler`, `LoginWrapper` (Wiring, HandshakeHandlerMixin, HandshakeSentListMixin, LoginWrapperAccessor) | none: NeoForge 1.21.1 negotiates in the configuration phase; drop `fastLogin` and the sent-list fix (D) |

### 3.2 Config

Copy 1.1's `Config` shape (`ModConfigSpec`, `Config.register(ModContainer, IEventBus)`, same file
`config/unium-common.toml`, same 18 keys and comments as the pack's file [map]) and add 2.0's five keys
(`earlyStart`, `fastLogin`, `distantPreviews`, `exactPreviews`, `flightNoWait`). Drop `fastLogin` (Forge handshake)
or keep it as a no-op key so old files load. `-Dunium.<key>` overrides and `LegacyNames` carry over unchanged. Keys
are read once at load (restart needed), as now.

### 3.3 Networking and packets (previews)

- **Channel**: two Forge `SimpleChannel`s become NeoForge payloads: register on `RegisterPayloadHandlersEvent`
  with `event.registrar("1").optional()` so clients and servers without Unium still connect; `PreviewReady`
  (client to server) and `PreviewRetract` (server to client) become `CustomPacketPayload` records with a
  `StreamCodec<FriendlyByteBuf, ...>`; send with `PacketDistributor.sendToServer` / `sendToPlayer` [bc]. The
  "presence" channel becomes a check that the other side has the payload type (connection's channel set);
  exact call to confirm in NeoForge 21.1 [inf].
- **The preview chunk packet** (`Preview.packet`, [src] lines 216-284) writes a raw `FriendlyByteBuf` and calls
  `new ClientboundLevelChunkWithLightPacket(buf)`. In 1.21.1 that constructor takes a `RegistryFriendlyByteBuf` and
  the class has a `STREAM_CODEC` [bc]: build `new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess())`
  and decode through `STREAM_CODEC`. `ClientboundLevelChunkPacketData.heightmaps` is still a `CompoundTag` in 1.21.1
  [bc], so the `unium_preview` marker key survives (it would not after 1.21.5's heightmap change, [inf]). The light
  part (sky BitSets and byte arrays) keeps its 1.20 layout [inf]; check with one packet round-trip test.
- Previews leave through `connection.send`, unchanged; the outgoing watcher moves to
  `ServerCommonPacketListenerImpl.send` (row 104).

### 3.4 Access transformer

2.0's and 1.1's files list the same 26 entries; the only difference is 2.0's SRG field `f_188032_ # data`, which
1.1 writes as `data` [src]. **Carry 1.1's file as it is.** No 2.0 class needs more access than 1.1's file gives on
1.20.1 [inf: 2.0 compiles with the same list]; any new error in 1.21.1 shows at compile time.

### 3.5 The mixin plugin and C2ME

- `UniumMixinPlugin`: keep 2.0's (`Companion.applies` first, then per-mixin gates, `postApply` call recorder, the
  BCLib `bclib_featureIteratorSeed` rewrite) [map]. Re-pin or retire its version gates, all 1.20.1 versions today:
  Flywheel 1.0.4 (pack: 1.0.6 inside Create 6.0.10 [bc]), Xenon 0.3.31 (no 1.21.1 build), Moog's, Aether Redux
  2.0.19, Quark 4.0-462 (1.21.1: 4.1-489 [mr]), ModernFix 5.27.51+mc1.20.1 (pack: 5.27.27+mc1.21.1), Mowzie's 1.8.2
  (same string on 1.21.1, so it would match: check the bytecode shape too). `AetherBeforeTerrain` uses SRG
  `m_9236_`: drop with its rows. A gate that does not match simply leaves its mixin out: safe by design.
- `Companion`: take 2.0's rules (companion on a dedicated server unless `-Dunium.leadOnServer=true`) with **1.1's**
  `LEAD_VERSIONS = {"0.4.0-alpha.0.124+1.21.1"}` and `LEAD_DROPS`. Checked against the installed jar: all 8 named
  opts-scheduling mixins and 3 opts-allocs mixins of 1.1's list exist, and `c2me-rewrites-chunk-system` and
  `c2me-notickvd` configs exist [bc]; 2.0's list names `c2me-threading-worldgen`, `c2me-opts-worldgen-cellproof`
  and `c2me-opts-chunk-access`, which **do not exist** in 0.4.0 [bc], so 2.0's leave-out would count a mismatch
  and refuse to lead (safe, but useless). 2.0's ByePregen cell-proof clash code keys on Forge's `c2meforge`
  versions and never fires on NeoForge; 1.1's version looks for the cell-proof config and logs "not found"
  [src]. The reflection into Mixin internals (`transformer.processor`, `pendingConfigs`) runs only when leading or
  with ByePregen; the pack runs Fabric's sponge-mixin 0.16.4 (Mixin 0.8.7) [log].
- In the skeleton `mayLead()` returns false (logged), so nothing reaches the leave-out until the lead package.

### 3.6 MixinExtras, refmaps

- NeoForge 21.1.265 ships `mixinextras-neoforge-0.5.5` as a game library [log]; 2.0's `src/stubs` (WrapOperation,
  Operation stand-ins) go away and the real API is on the compile classpath through NeoForge. 2.0 uses
  WrapOperation 6 times [src]; 0.5.5 has it.
- No refmap: 1.21.1 NeoForge runs with Mojang names, so `"refmap"` is dropped from the config (1.1 has none [src])
  and every SRG string in mixins and ASM code must become the Mojang name (rows flagged SRG; `FeatureSafety`'s
  `f_\d+_` test and dev-environment test do nothing on 1.21.1 [map], 1.1 adds VANILLA_FIELDS instead: carry that).
- `compatibilityLevel` JAVA_21 as in 1.1.

### 3.7 Build

A ModDevGradle project modelled on `fixes/`: `net.neoforged.moddev` 2.0.149, Java 21 toolchain, `neo_version=21.1.265`,
`minecraft_version_range=[1.21.1]`, the same reproducible-jar settings (2.0 has them too), no refmap, the AT and
mixin config declared in `neoforge.mods.toml` (`[[mixins]]`, `[[accessTransformers]]`, as 1.1 does), and a Gradle
`sourceSets.main.java { exclude ... }` list holding the mixin classes not yet ported (shrinks each package). A
helper modelled on `tools/fixes.js` (build, check, install): `check` should read the jar and assert that every
class named in `unium.mixins.json` is in the jar and vice versa, that no refmap and no `src/stubs` class is packed,
and that `LICENSE` and the Required Notice line are present. `tools/fixes.js install` has no running-game check
(rules note for Node tools): the Unium helper should refuse while the game runs, as `tools/headless-test.js` does.
Where it lives (a new top-level folder such as `unium/`, beside `fixes/` and `suite/`) is a layout change for the
author to approve. The jar's mod ID stays `unium`, version e.g. `2.0.1-neo.1`; it replaces
`unium-neo-1.21.1-1.1.jar` (never both: same mod ID).

### 3.8 Licence

PolyForm Shield 1.0.0 [src LICENSE]: changes and new works are licensed for any permitted purpose; distribution
must pass on the licence terms (or their URL) and every `Required Notice:` line, here
`Required Notice: Copyright 2026 Norevy`. **Noncompete**: no permitted purpose includes "providing any product
that competes with the software or any product the licensor provides using the software", and products compete
"even when provided free of charge" or on another platform. Unium's README lists "1.21.1 NeoForge: Released (v1.1),
v2.0 planned" [src README]. Using the port in this pack and handing it to Norevy is clearly fine [inf]; publishing
it as a separate download likely competes with their planned 2.0 [inf, not legal advice]. So: ship `LICENSE` in
the jar (2.0's build already does `from('LICENSE')`) and at the source root, keep the notice line, keep 2.0's
`README` attribution for `src/stubs` only if the stubs stay (they should not), and share outward only through
Norevy. The pack's tester pack (B-050) redistributes jars to friends: whether that counts as distribution of a
competing product is a question for Norevy, asked early (risk 1).

### 3.9 Core code changes outside mixins (beyond 3.1)

From `breaks.js` [src] (markers per class; a marker is a place to look, not always a break):
- **ChunkHolder futures** (Lod, FlightZone, ServerWaits, WaitWatch, StallWatch, RangeFuture, EarlyStart):
  `Either<ChunkAccess, ChunkLoadingFailure>` and `getFutureIfPresentUnchecked` became `ChunkResult` and
  `GenerationChunkHolder` methods in 1.21 [bc for ChunkResult and GenerationChunkHolder; exact method mapping per
  call to read off 1.1, whose ServerWaits, WaitWatch, EarlyStart already compile on 1.21.1].
- **ChunkStatus** moved to `net.minecraft.world.level.chunk.status` (13 classes; rename) and `ChunkStatus.getDistance`
  is gone: use 1.1's `Statuses.distance` (`ChunkLevel.byStatus(s) - 33`) [map] in PlayerFocus, PriorityPool, WaitWatch.
- **SRG strings in ASM code**: FlightCollisionSweep, ForgeryLanding, LionfishFluid, MiscTweaksFlight, FlightZone,
  FeatureSafety, UniumMixinPlugin. The flight sweeps also count call shapes in Forge 1.20.1's `Entity`
  ("exactly five collideBoundingBox calls" [map]): re-derive against 1.21.1's patched `Entity`.
- `new ResourceLocation(..)` (Lod, ServerSupport) is private in 1.21: `ResourceLocation.fromNamespaceAndPath`.
- Light layers in `PreviewChunks` (client light reset) and `JobTiming`/`StallWatch` diagnostics: check against
  1.21.1's `LevelLightEngine`/`DataLayer` API (unchanged names [bc for presence]).
- `DirectMain` uses the sorter path (still in 1.21.1 [bc]) but 1.21.1 runs generation steps through
  `ChunkGenerationTask` and the worldgen mailbox: lead package.

## 4. Other mods' hooks

Pack status from `reference/modlist.csv` (searched by quoted ID); hooked class checked in the pack's jar [bc]
where installed; availability from Modrinth [mr]; CurseForge was not checked, so "unknown" there means unknown.

| Mod (2.0 hook) | NeoForge 1.21.1 build | In pack | Hooked class in the pack's jar | Verdict |
|---|---|---|---|---|
| Farsight (3 preview mixins, pinned 1.20.1-5.1) | unknown (no Modrinth project "farsight") | no | - | drop (D) |
| Xaero's World Map (MapWriter.writeChunk) | yes, 1.47.0 | no | - | port later for Norevy (B) |
| JourneyMap (JMChunkLoader.getChunkMdFromMemory) | yes | yes, 1.21.1-6.0.10 | present; calls `Level.getChunk(II)` | port (A, rename SRG) |
| FTB Chunks (FTBChunksClient.handlePacket) | unknown on Modrinth, CurseForge not checked | no (FTB Library, Teams, Quests are) | - | port later (B) |
| Bobby (saveRealChunk on ClientChunkCache) | no (0 NeoForge 1.21.1 versions) | no | - | drop (D) |
| Flywheel (IndirectInstancer page bounds, pinned 1.0.4) | yes, inside Create | yes, Flywheel 1.0.6 nested in Create 6.0.10 | IndirectInstancer and InstancePage present | adapt only if the crash still exists in 1.0.6 (B) |
| Xenon (RenderSectionManager initial build) | no (Forge 1.20.1 fork) | no; Sodium 0.8.14 instead | different classes | drop (D) |
| Aether Redux (2 flight mixins) | unknown (no Modrinth project "aether-redux") | no | - | drop (D) |
| Quark / Zeta (ladders; Zeta event bus) | yes, Quark 4.1-489, Zeta 1.1-41 | no | - | Zeta: carry 1.1's (A); Quark: re-pin later (B) |
| Balm (AbstractBalmConfig.getActiveConfig race) | yes | yes, 21.0.67 (Waystones 21.1.47 uses it) | present; the class already builds its maps as ConcurrentHashMap and has monitor blocks | probably fixed upstream; port only if the race is seen (B) |
| Lost Cities (GlobalTodo) | yes, 1.21-8.4.8 | no | - | carry 1.1's (A) |
| Integrated API (piece counts) | yes, 1.10.0 | no | - | carry 1.1's (A) |
| Moog's structures (piece counts, ASM, pinned) | yes, Moog's Structure Lib 3.4.2 (namespace match assumed) | no | - | re-pin later (B) |
| Mowzie's Mobs (Wroughtnaut columns) | yes | yes, 1.8.2 | WroughtnautChamberStructure.generatePieces/tryWroughtChamber present, calls `getBaseColumn` | port (B), but the plugin never applies it with C2ME: no value here |
| ModernFix (proto drop marks; template cache) | yes | yes, 5.27.27+mc1.21.1 | `perf.release_protochunks.ChunkHolderMixin` with markAsNeedingProtoChunkDrop present; template cache not checked | lead package (B) |
| Chunky (ChunkyInFlight: `chunky.maxWorkingCount` by reflection) | yes | yes, 1.4.23 | not checked (reflection by property name) | lead-only (Wiring skips in companion [map]); check in lead package |
| Distant Horizons (mode switch) | yes, 3.4.0 | present but disabled (`.jar.disabled`) | - | keep 2.0's FIXES-only rule (A) |
| C2ME (leave-out lists, companion detection) | yes | yes, 0.4.0-alpha.0.124+1.21.1 | see 3.5 | use 1.1's lists (B) |
| ByePregen (bind-log mute, cell-proof clash) | yes, 1.1.3.4 | no | - | carry 1.1's (A) |
| Lithium (getChunkBlocking wait hook) | yes | yes, 0.15.4 | `ServerChunkCacheMixin.getChunkBlocking` present | port (B, row 51) |
| No More Too Many Structures (2 mixins) | unknown (no Modrinth slug found) | no | - | carry, with Mojang names in the guard (B) |
| StructBlend (keeps ChunkGeneratorMixin out) | yes (pack has 1.0.5) | present but disabled | - | keep the gate (A) |

## 5. Work packages

Order: what loads soonest first, then by value to this pack (companion mode beside C2ME) over risk. Each package
ends with one small commit that adds its mixins to `unium.mixins.json` and `Companion.MIXINS`, removes them from the
Gradle exclude list and adds any config keys; the planner merges those commits in order, so packages marked
parallel never edit the same file otherwise. Verification tools named below: the pack's headless runner
(`tools/headless-test.js`) and B-109's benchmark (`node prototypes/unium-bench/run.js --mode companion|lead`, which
fingerprints the centre 256 chunks and flies a spectator at 30 blocks/s for 60 s on seed 7637826658531608882;
`compare.js` reports matching fingerprints), and Unium's own server-stop summary line.

| WP | Contents | Needs | Classes | Size | Parallel with |
|---|---|---|---|---|---|
| 0a Core compiles | build project, metadata, AT, all 88 non-mixin classes on 1.21.1, 25 accessors/invokers, stubs marked `PORT:` | - | B mostly renames; 1.1 as reference | L (splittable in two by file set) | - |
| 0b 1.1 parity | the 21 mixins of 1.1's companion set | 0a | 21 A | M | 1, 2, 3a, 5 |
| 1 Lookups and hygiene | ClimateSamplerMemo, TagKey, HolderReferenceTag, ConnectionFaultLog (+ Balm only if needed) | 0a | 4 A (+1 B) | S | 0b, 2, 3a, 5 |
| 2 Flight without waits | FlightZone, FlightCollisionSweep, FlightNoWait, MovePlayerZone, FlightBlockCollisions, FlightMovementStatistics, FlightFallSupport | 0a | 3 A, 2 B mixins + ASM shape re-derivation | M | 0b, 1, 3a, 5 |
| 3a Preview terrain probe | a `-Dunium.previewProbe` self-test: SharpTerrain/LodTerrain heights for finished chunks against their real heightmaps, logging the tier used and accuracy | 0a | new code, S | S | 0b, 1, 2, 5 |
| 3 Previews, server and network | Lod, LodTerrain, SharpTerrain, RawTerrain (kept off), BiomePreview, Preview packet, HeapGuard, ServerSupport payloads; PlayerChunkPacketsMixin, ChunkMapAccessor (already in 0a), CompanionChunkWaitsMixin | 0a; go from 3a | 2 B mixins; B core | L | 2, 5 (not 4) |
| 4 Previews, client | ClientSide, PreviewChunks, ClientChunkCachePreview, ClientPacketListenerPreview, JourneyMapPreview; LevelRendererFlight and FastCamera left out (Sodium) | 3's payload records | 2 A, 1 B | M | 5 |
| 5 Worldgen maths without C2ME | the lead-or-no-C2ME worldgen mixins that are A (NoiseChunk*, Density*, noise, aquifer, beardifier filter, surface rules, palette, post-process, difficulty) and their core bodies | 0a, 0b | about 20 A (injectors; their accessors are in 0a) | M | 1, 2, 3, 4 |
| 7 Adapters for Norevy | Xaero, FTB Chunks, Quark, Moog's, Flywheel re-pin, StructureTemplateCache (ModernFix re-pin), Wroughtnaut, NMTMS guard with Mojang names | 0a | B | S each | any |
| 6 Lead engine (optional, later) | L1: 1.1's ChunkStepMixin path plus 2.0's scheduler, locks, saving, unloading, waits, StallWatch; the 1.1-only files. L2: the C rows (ChunkMapEarlySend, FeatureDispatch, RangeFuture, DirectMain, EarlySend, ServerPlayerWatch) redesigned or dropped | 0a, 5 | A/B/C | L + L | 7 |

**WP0a, core compiles.** Contents: the project (section 3.7), `neoforge.mods.toml` from 1.1, AT from 1.1, LICENSE;
all 88 classes ported to compile: Forge imports (3.1), ChunkStatus package, ChunkResult futures, Statuses shim,
`ResourceLocation.fromNamespaceAndPath`, SRG strings, 1.1's Config and Unium wiring with 2.0's listeners, 1.1's C2ME
lists in Companion, `mayLead()` false, ServerSupport registering nothing, FeatureSafety with 1.1's VANILLA_FIELDS.
Mixin config: the 25 accessors/invokers only. Verify: it compiles; the jar check of 3.7; client and dedicated server
start with C2ME (log: "Unium loaded as C2ME's companion", Wiring's summary) and without C2ME, no Mixin errors; the
companion summary prints at server stop. Gives the pack: nothing yet (a base).

**WP0b, 1.1 parity.** The 13 vanilla injectors, 4 accessors and 4 mod mixins of 1.1's list (rows marked
`(1.1 comp)`). Verify: the server-stop summary against 1.1's baseline from this pack [log, 2026-12-03, about 6 min
of play]: flat climate search 12,982,871 answers in 15 trees; beardifiers answering 0 at once 5158 of 5158;
single-value sections saved without repacking 645,864; surface biome grid 0 answers; End portal scans 0; then the
benchmark with 1.1 and with the port: terrain fingerprints identical to each other and to Unium-off (the shortcuts
claim exactness), chunks/s within noise; `-Dunium.hookDump` lists the same hooks as 1.1. Gives the pack: 1.1's
behaviour from readable source; the 1.1 jar can go.

**WP1, lookups and hygiene.** Exact lookups on every caller (mods' tag checks included): TagKeyFast's bitset for
`Holder.Reference.is(TagKey)`, ClimateMemo's one-entry climate memo. Verify: fingerprints identical; the summary's
TagKeyFast/ClimateMemo counters non-zero; a cross-check switch comparing the fast answer with `tags.contains` for
the first N calls if 2.0 has none (not checked); spark tick profile before/after. Gives: small, broad server-tick
gain, worldgen included.

**WP2, flight.** Creative fliers and spectators no longer block the server thread on unfinished chunks.
Verify: the benchmark's spectator flight exercises it (spectators qualify where `spectatorsGenerateChunks` is
true): FlightZone's counters non-zero, no "moved too quickly/wrongly" lines, server tick p99 compared with WP0b;
`FlightCollisionSweep`'s shape check must report "wired" on 1.21.1's Entity (it disables itself otherwise). Only
the author can judge the feel: fast creative flight into new land, then switching flight off over unfinished land.
Gives: smoother fast flight in new land, the author's main complaint (now.md Next 10).

**WP3a, probe; WP3 and WP4, previews.** 3a answers whether previews are worth it here: with C2ME's density compiler
on (`useDensityFunctionCompiler = "default"`, default true, in `config/c2me.toml`), SharpTerrain may give up on
compiled routers (it needs `interpolated` markers [map]) and leave only the estimate, "off by several blocks", with
no calibration in companion mode (calibration runs only from ChunkStatusMixin [map]). 3a logs which tier runs and
how close it is; the author decides go or stop. WP3 verify: server starts with and without C2ME; a client without
Unium joins (optional payloads); packet round trip (encode, decode, compare) at start-up; the summary's Lod counters
(built, sent, unsupported) after a flight; no tickets or chunk futures created (count before/after). WP4 verify:
`ClientSide` reports its hooks verified (it tells the server "ready" only then); the author's look in single player:
previews appear ahead in fast flight, are replaced in place without holes or black frames, JourneyMap does not
record them. Gives: terrain visible beyond what has generated, if 3a says the tier is good enough.

**WP5, worldgen maths without C2ME.** No value beside C2ME (not applied in companion mode). Worth it for the
no-C2ME A/B on the headless runner and for Norevy. Verify on the headless runner with C2ME removed: fingerprints
identical with and without Unium, `-Dunium.verify` self-checks (the 1.1 log prints `verify=`), chunks/s.

**WP6, lead engine.** Separate, optional, dedicated server only, opt-in (`-Dunium.leadOnServer=true`). First
reproduce B-109's stall with 1.1 under StallWatch-style logging, then port. Verify: `run.js --mode lead`,
fingerprints, StallWatch reports, ticket counts. Gives the pack nothing in single player.

## 6. Risks and unknowns (most serious first)

1. **Licence and upstream.** PolyForm Shield's noncompete (3.8) and Unium's README listing "1.21.1 NeoForge: v2.0
   planned" [src]. A public NeoForge 2.0 port would likely compete with Norevy's own; even the friends' tester pack
   is a distribution. *Retire before WP0a*: write to Norevy: is a port welcome, do they already have 2.0 on 1.21.1
   under way, would they share their 1.1 source (that alone removes risk 3), may the pack's tester build carry it.
2. **Previews may be coarse in this pack.** C2ME's density compiler is on by default here (`config/c2me.toml`
   `useDensityFunctionCompiler = "default"`) and its `opts-dfc` mixin hooks `RandomState` [bc], whose `router()`
   Lod reads [src]; SharpTerrain returns null without `interpolated` markers [map], leaving the estimate, which in
   companion mode is never calibrated [map]. *Retire*: WP3a, a server-side probe on finished chunks, before WP3.
3. **The 1.1 decompile does not recompile as is.** Vineflower logged no warnings, but [src]: 14 event listeners
   written `addListener(e -> ...)` in Unium.java and Config.java lost their event types (NeoForge picks the event
   from the lambda's parameter type, so these neither compile nor register; the types are in the jar's lambda
   descriptors), raw generic casts in ChunkStepMixin (lines 152, 176, 190) and NoiseBasedChunkGeneratorMixin (146),
   a `$VF: Could not verify finally blocks` semaphore in FeaturePlacementMixin, a `label74:` block in WaitWatch,
   decompiled names (`varN`) in 43 files, and NmtmsStructureGuardMixin still on SRG names (dead in 1.1 itself).
   Under S2 only the 12 1.1-only files are copied as text. *Retire*: each copied file is compiled and its javap
   (members, descriptors, string constants) diffed against the jar's class in the same session.
4. **Lead mode.** It stalled generation on the pack's dedicated server under 1.1 (B-109) and keeps FEATURES serial
   for the generator because Wover (WorldWeaver 21.0.32, in the pack) adds the mutable field
   `wover_configuredWorldPreset` to ChunkGenerator, which FeatureSafety refuses [map]. 1.1 leads by default on a
   dedicated server, 2.0 does not, for stated reasons (heavier p99 ticks, more G1 copying [src comment]). The port's
   skeleton never leads, so the pack's server changes from 1.1's default to companion: a behaviour change for the
   author to accept (it also avoids the stall). *Retire*: WP6 starts by reproducing the stall with logging.
5. **Collisions with C2ME 0.4.0-alpha.0.124's own mixins** [bc, overlap.js]. Companion hooks on methods C2ME
   @Overwrites: BeardifierZeroMixin (Beardifier.compute) and BiomeManagerFastMixin (BiomeManager.getBiome), both at
   priority 1100 so they apply after C2ME; 1.1 does exactly this in the pack with no Mixin error [log]. New in 2.0:
   CompanionChunkWaitsMixin injects at the `managedBlock` call inside `ServerChunkCache.getChunk`, the same call
   C2ME's `base/instrumentation` mixin wraps with @WrapOperation, and C2ME's chunk-system rewrite injects at
   getChunk HEAD; MixinExtras applies WrapOperation late, so the plain inject should still see the call [inf].
   *Retire*: the summary's "server thread waits for chunks seen" must be above 0 after a session with waits (2.0's
   own comment: 0 means the hook found nothing). Lead-only overlaps (C2ME overwrites createOldDataForRegion,
   PerlinNoise.getValue, the surface rules, NoiseChunk updates) are handled by 1.1's drop list or only matter
   without C2ME.
6. **Other mods on the same targets, not scanned.** Flight redirects calls inside `Entity.move`, `BlockCollisions`
   and `handleMovePlayer`; Lithium and other mods mix into those, and two @Redirects of one call clash. Client
   preview hooks sit on `ClientChunkCache`/`ClientPacketListener`, which Sodium may also touch. *Retire*: at the
   start of WP2 and WP4, `node tools/jar.js grep --all` for mixins on each target class, and the first start's log
   read for "conflict" and "Skipping".
7. **Silent no-ops.** `defaultRequire: 0`, version-pin gates and `require = 0` mean a jar that compiles and starts
   can do nothing. *Retire*: every package's verification includes `-Dunium.hookDump` (applied hooks) and its
   summary counters non-zero.
8. **Vanilla maths drift.** Shortcuts that copy vanilla code (AquiferFast's computeSubstance, surface rules,
   noise, Beardifier) are exact only if 1.21.1's vanilla method equals 1.20.1's. 1.1 already runs the companion
   ones; 2.0's new copies are lead/no-C2ME only. *Retire*: fingerprints in WP0b and WP5, plus a vanilla diff of
   each copied method.
9. **What 1.1 left out on purpose: unknown.** 1.1 lacks 2.0's sorter-era scheduling (DirectMain, RangeFuture,
   EarlySend, DistanceManager mixins, tick pumps, NestedWaits, StallWatch) and adds 1.21-only pieces (PoiFresh,
   RegionChunkCache, ViewLead off by default, Statuses). Whether 1.1 dropped the former because 1.21's
   ChunkGenerationTask made them moot, or simply predates them, cannot be told from code [inf]. Companion mode is
   unaffected. *Retire*: ask Norevy (risk 1's message).
10. **Smaller unknowns.** NeoForge 1.21.1 builds of Farsight, FTB Chunks, Aether Redux, NMTMS (CurseForge not
    checked); whether Flywheel 1.0.6 still has the page-bounds crash; whether this pack's overworld generator is
    exactly `NoiseBasedChunkGenerator` (previews need that class [map]); the exact NeoForge call for "the other side
    has this payload"; the preview light layout; the modlist marks Unium `side: server` (CurseForge metadata), so a
    client install for previews may need the tester pack's side handling checked.

## 7. What to verify in game (only the author)

- After WP0b: play as usual with the port instead of 1.1; nothing should look different (the shortcuts are
  exact). Claude reads the server-stop summary from `latest.log`.
- After WP2: fast creative flight into new land, then a spectator flight; turn flight off over land still
  generating: no rubber-banding, no "moved wrongly", no falling through finished terrain.
- After WP3a: nothing to look at (a log line), but the go/stop decision on previews is the author's.
- After WP4: previews appear ahead in fast flight and are replaced in place without holes or black frames; the
  JourneyMap minimap does not draw preview terrain.

## Open points for the planner

- Where the port lives (a new top-level folder is a layout change for the author) and its version string.
- Keep `unium-neo-1.21.1-1.1.jar` installed until WP0b passes; never both jars at once (same mod ID).
- Whether WP7 (adapters for mods outside the pack) is in scope at all, or left to Norevy.
