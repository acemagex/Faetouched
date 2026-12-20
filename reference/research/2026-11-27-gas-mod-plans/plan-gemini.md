# Gas mod plan: Gemini 4 Neon XHigh (independent plan, 2026-11-27)

The reply of a read-only agy run, saved word for word by the Claude session that started it.

# Plan: Migrating the Faetouched Gas System to a Custom NeoForge 1.21.1 Java Mod with Gaslogging

*Independent architecture and migration plan (read-only; no files modified).*

**Verification markers used throughout:**
- **`[checked: <source>]`** — confirmed directly in a workspace file, mod jar via `tools/jar.js`, or NeoForge 21.1.265 jar during this run.
- **`[checked-prior: <source>]`** — confirmed in jar/source reads already recorded in [gases.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/knowledge/systems/gases.md), [blocklogging-mod-plan.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.claude/handoffs/gas-plan-context/blocklogging-mod-plan.md), or [gases-agricraft-fluidlogging.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.claude/handoffs/gas-plan-context/gases-agricraft-fluidlogging.md).
- **`[unverified]`** — design assumption or bytecode detail to confirm in the M0 spike (primarily because `tools/jar.js class` is disallowed in this read-only run).

---

## 1. Architecture

### 1.1 World Storage: Cloud Blocks vs. Pure Gas Layer vs. Hybrid

The central architectural choice is how gas exists in the world. Three designs are viable:

| Dimension | Option A: **Hybrid — Java `GasCloudBlock` in air + sparse chunk attachment for logged hosts** *(Recommended)* | Option B: Pure chunk-attachment gas layer (no cloud blocks anywhere) | Option C: Second `LevelChunkSection` palette (Fluidlogged-Refilled style) |
|---|---|---|---|
| **Open-air gas** | Real `GasCloudBlock` (`faetouched:<gas>_cloud[layers=1..8]`) | Sparse NeoForge chunk attachment (`GasChunkData`) | Extra map/palette mixed into `LevelChunkSection` |
| **Gaslogged hosts** | Sparse NeoForge chunk attachment (`GasChunkData`) | Same chunk attachment (air is just a host) | Same extra section map |
| **Rendering (Sodium 0.8.14 + Iris 1.8.14)** | Open-air clouds use **Sodium's native block mesher + Iris's native block shaders**; custom `skipRendering` fixes KubeJS's coincident-face grid `[checked-prior: gases.md:96]`. Only sparse logged hosts use `AddSectionGeometryEvent` `[checked: sodium-neoforge NeoForgeLevelRenderHooks]`. | **100%** of gas uses `AddSectionGeometryEvent` through Sodium's fallback vertex consumer; Iris has 0 references to `AddSectionGeometryEvent` `[checked: iris-neoforge grep]` (`MixinChunkMeshBuildTask` only `[checked: iris-neoforge]`). High visual/FPS risk for large plumes. | Requires Sodium + Iris renderer mixins (Refilled needed 5 Sodium mixins `[checked-prior: blocklogging-mod-plan.md]`). |
| **Lighting (Glimmermist light=7 + ScalableLux 0.3.0)** | Open-air glimmermist emits block light 7 **natively with 0 light mixins**; ScalableLux handles it normally. Logged glimmermist emits no extra light (acceptable trade-off). | Open-air glimmermist loses light unless you mix into ScalableLux's off-thread `BlockStarLightEngine` / `BlockStateBaseMixin` `[checked: ScalableLux jar]` — high risk. | High risk against ScalableLux `LevelChunkMixin` + `BlockStarLightEngine` `[checked: scalablelux.mixins.json]`. |
| **Entities inside gas** | Open-air uses vanilla `Block.entityInside` natively; logged hosts use chunk-flag-gated `EntityTickEvent.Post` `[checked: neoforge-universal]`. | Every living entity in any gas-bearing chunk checked in `EntityTickEvent.Post` (fast with chunk flag, still extra hook). | Same as Option B. |
| **Explosions** | Vanilla `Explosion` raycasts cloud blocks (resistance 0) into `affectedBlocks`; `ExplosionEvent.Detonate` `[checked: neoforge-universal]` removes explosive gases and primes them. | Vanilla `Explosion` ignores air cells `[unverified: Explosion.explode]`; mod must run its own blast-radius sweep over `GasChunkData`. | Same as Option B. |
| **Other mods & vanilla tools** | Existing worlds keep all clouds untouched. `/setblock`, `/fill`, `/execute if block`, `/clone`, Structure Templates, Create schematics, AgriCraft `block_conditions` `[checked-prior: gases-agricraft-fluidlogging.md]`, falling sand, pistons (`PushReaction.DESTROY`), and Create `OpenEndedPipe` all work natively. | Existing cloud blocks need chunk migration; `/execute if block`, Structure Templates, `/clone`, and AgriCraft `block_conditions` cannot see gas without extra mixins. | Breaks chunk serialization/networking; vanilla clients cannot join. |
| **Simulation write cost** | `setBlock` for air moves (layer-only changes use flags `18`, skipping shape updates `[checked: server_scripts/faetouched_gases.js:823]`); logged-host-to-logged-host moves avoid `setBlock`. | Fastest raw writes (primitive array/map write + custom delta packet, zero block-state churn). | Fast writes, catastrophic mixin maintenance. |
| **Save size** | Air clouds use standard vanilla chunk section palette (adds 1 palette entry per active gas in a section); logged hosts add 0 bytes to empty chunks and ~4–8 bytes/cell in `GasChunkData`. | 0 bytes for empty chunks; ~4–8 bytes/cell for all gas; never widens section block palettes. | Custom section NBT; incompatible with C2ME `MixinChunkSerializer` `[checked: c2me jar]` and ScalableLux `SerializableChunkDataMixin` `[checked: scalablelux.mixins.json]`. |
| **Mixins into hot shared classes** | **1 required** (`LevelChunk.setBlockState` `@At("RETURN")`), **0** in `PalettedContainer`/`LevelChunkSection`/`ChunkSerializer`/`FlowingFluid`/light engine. | Same 1 mixin + **light engine mixin** if glimmermist keeps glowing. | `LevelChunkSection`, `PalettedContainer`, `ChunkSerializer`, Sodium, Lithium — **rejected**. |

**Recommendation: Option A (Hybrid) behind a unified `GasCellAccessor` abstraction.**

Why Option A best satisfies the author's criteria (*best practices, performance, versatility, simplicity, no jank that breaks other systems*):
1. **Zero high-risk mixins:** Open-air clouds keep native ScalableLux lighting (glimmermist = light 7) and native Sodium + Iris rendering. We never touch `PalettedContainer`, `LevelChunkSection`, `ChunkSerializer`, `FlowingFluid`, or `StarLightEngine`.
2. **Fixes KubeJS's visual compromise natively:** In KubeJS, `BasicKubeBlock.skipRendering` ignored `layers`, forcing `.transparent(false)` and drawing ugly coincident translucent faces inside clouds `[checked: startup_scripts/faetouched_gases.js:657-665]`. A Java `GasCloudBlock` overrides `skipRendering(BlockState state, BlockState adjacent, Direction side)` to cull interior equal-layer horizontal faces (`adjacent.layers >= state.layers`) and touching full vertical faces (`layers == 8`), while keeping exposed step-height side faces drawn.
3. **No dual-store spaghetti:** In KubeJS, [gases.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/knowledge/systems/gases.md#L223) rejected settling inside hosts because scripts would have to branch across two stores everywhere. In Java, a single `GasCellAccessor` (and `IGasWorld` interface for headless tests) hides the distinction completely: `getCell(level, pos)` returns a packed primitive `int` (`AIR`, `BLOCKED`, `PERMEABLE`, or `(flags | gasIndex << 4 | layers)`), and `setCell(level, pos, gas, layers)` writes either `GasCloudBlock` or `GasChunkData` transparently.
4. **Clean escape hatch to Option B:** Because all simulation code goes through `GasCellAccessor`, if M0 proves `AddSectionGeometryEvent` renders flawlessly under Sodium + Iris and spark ever shows `setBlock` on open-air clouds is a real bottleneck, air storage could later move into `GasChunkData` without rewriting simulation logic (with the caveat of glimmermist lighting).

### 1.2 Simulation Engine Design

The KubeJS server script (`4,277` lines `[checked: server_scripts/faetouched_gases.js]`) suffers from Rhino overhead, string-keyed maps, double-loaded server-script copies needing startup `global` bridges, lost queues on restart, and periodic 13×13 player-chunk fan scans `[checked: .claude/rules/kubejs.md:11,14; server_scripts/faetouched_gases.js:2439-2452]`. Moving to Java fixes all of these structurally:

1. **Per-Dimension State (`GasLevelManager`)**:
   - One `GasLevelManager` per `ServerLevel`, attached via a `ServerLevel` data attachment (or a `Map<ResourceKey<Level>, GasLevelManager>` cleaned on `LevelEvent.Unload` and `ServerStoppedEvent`). Never leaks state across worlds within one game launch (solving the KubeJS `global` leak `[checked: .claude/rules/kubejs.md:14]`).
   - Holds:
     - **Priority queue**: `Long2ObjectRBTreeMap<LongArrayFIFOQueue>` (`dueTick -> packed BlockPos.asLong()`) + `LongOpenHashSet queuedMembers` (fastutil primitives bundled with Minecraft — zero `BlockPos` boxing).
     - **Settle tracker**: `Long2LongOpenHashMap settleSince` (packed pos -> gameTime first seen full & still).
     - **Primed explosion set**: `LongOpenHashSet primed`.
     - **Pipe remainder map**: `Long2ObjectOpenHashMap<Object2IntOpenHashMap<Fluid>> pipeRemainders` (with configurable backpressure cap, e.g. 1000 mB/cell).
     - **Airflow state**: `GasAirflowManager` (fan records, `Long2LongOpenHashMap heldUntil`, `Long2LongOpenHashMap idleCurrentCells`).
     - **Pending host revalidations**: `LongOpenHashSet dirtyHosts` (drained at end of tick).
2. **Per-Tick Scheduling & Budgets (`ServerTickEvent.Post` `[checked: neoforge-universal]`)**:
   - Exact behavioural parity with today's tick order `[checked: server_scripts/faetouched_gases.js:1702-1732]`:
     1. Reset per-tick counters (`pressureVisits = 0`, `airflowReads = 0`, `ignitionsThisTick = 0`).
     2. Drain any random-tick inbox entries (safety backstop for clouds placed externally).
     3. Every `20` ticks: run detector checks (`SafetyLamp`) for players holding a registered detector.
     4. Iterate all `ServerLevel`s starting at rotating index `tickCount % levels.size()` so no dimension starves another:
        - Drain open-pipe remainders (`125 mB -> 1 layer` via `gasAdd`).
        - Step due Create fans/nozzles within `airflowReadsPerTick` (default `512`).
        - Run due cell updates within shared `updatesPerTick` budget (default `64`, configurable in server TOML; due updates over the cap carry over cleanly to the next tick).
     5. Flush end-of-tick host revalidations (`dirtyHosts`) and send one coalesced delta packet per dirty chunk to watching players.
3. **Chunk Loading, Unloading, and Persistence (Replacing Random-Tick Queue Rebuilds)**:
   - **Chunk-scoped persistence inside `GasChunkData` (NeoForge `AttachmentType` on `LevelChunk` `[checked: neoforge-universal]`)**:
     - Alongside logged host cells, `GasChunkData` optionally persists a compact `short[]` of currently queued local cell positions and `(short localPos, short elapsedSettleTicks)` pairs for settling cells inside that chunk!
     - On **`ChunkEvent.Load`** `[checked: neoforge-universal]`: re-enqueue persisted active/settling positions immediately (`due = now + 1`, preserving elapsed settle progress) AND scan the chunk's `getBlockEntities().values()` *once* to register any `create:encased_fan` — **eliminating the 68-second post-restart wake stall AND eliminating the 13×13 periodic player chunk fan scan!**
     - On **`ChunkEvent.Unload`** `[checked: neoforge-universal]`: evict that chunk's entries from `queuedMembers`, `settleSince`, `primed`, `heldUntil`, and `GasAirflowManager` so unloaded chunks never bloat RAM or waste queue pops (chunk serialization already wrote the attachment before unload).
     - `GasCloudBlock.randomTick` stays enabled as a cheap backstop in case an external tool modifies chunks bypassing hooks.
4. **Threading Model**:
   - **Server thread only** for all simulation reads/writes, reactions, explosions, block updates, and queue mutation.
   - **Off-thread readers (C2ME chunk serialization + Sodium chunk meshing):** Never touch mutable maps. Each non-empty section of `GasChunkData` maintains a `volatile SectionGasSnapshot` rebuilt copy-on-write on the owning main thread whenever dirty (same proven pattern from [blocklogging-mod-plan.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.claude/handoffs/gas-plan-context/blocklogging-mod-plan.md#L44)).

---

## 2. Gaslogging

### 2.1 Why Gas-Only Logging Is Dramatically Simpler Than General Blocklogging

The dropped general plan ([blocklogging-mod-plan.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.claude/handoffs/gas-plan-context/blocklogging-mod-plan.md)) had to worry about arbitrary `BlockState`s, arbitrary `FluidState`s, vanilla random ticks via `Level.setBlock` interception, `FlowingFluid` spread redirects against Lithium, breaking-order inversion, bucket pickup/placement, block-entity rejection, and loot drops.

For **gas-only logging**, every one of those headaches disappears:
- **Single known content type:** `(GasType, int layers 1..8)` — fits in a single `short` per cell (`(paletteIndex << 4) | layers`).
- **No collision, no outline/picking, no redstone, no drops, no buckets, no `FlowingFluid` spread:** Gases already have none of these `[checked: startup_scripts/faetouched_gases.js:666-676]`.
- **No arbitrary ticking:** Gas runs exclusively on our own `GasSimulationManager` queue — zero `Level.setBlock` tick-scope mixins!
- **No `break_order` ambiguity:** Breaking a host block always releases the gas inside it into the newly opened air cell as a `GasCloudBlock` (just like breaking a fence releases trapped gas).

### 2.2 Host Selection (Data-Driven)

Two-tier configuration (tag for the 90% case, JSON rules for overrides):
1. **Simple block tag:** `#<modid>:gas_loggable` (or `#faetouched:gas_loggable`). Any block in this tag accepts up to 8 layers of any gas with default settings (`render: true`, `render_inset: 0.002`, `on_host_gone: release`, `settle_in_host: waterlog_only`, `allow_host_reaction: true`, `expose_fluid: false`).
2. **Optional datapack host rules (`data/<ns>/<modid>/loggable/<name>.json`)** for fine control:
   - `hosts`: list of block IDs / `#tags` (e.g., `["agricraft:crop", "#minecraft:fences"]`).
   - `allowed_gases`: optional list of gas IDs or `#tag` (default: all).
   - `max_layers`: `1..8` (default `8`, e.g., partial-volume blocks if ever desired).
   - `render`: `true` / `false`, plus `render_inset` (float, default `0.002` blocks to prevent z-fighting with flat panes/bars/fences).
   - `on_host_broken`: `"release"` (place cloud block in emptied cell, default) | `"disperse"` (`gasAdd` nearby) | `"void"`.
   - `on_host_replaced`: `"disperse"` (`gasAdd` nearby, default — mass conserved) | `"void"`.
   - `settle_in_host`: `"waterlog_only"` (set `WATERLOGGED=true` if water & host supports it, else hold/spill — **never destroys host**, default) | `"spill_nearby"` | `"prevent"`.
   - `allow_host_reaction`: `true` (default) / `false` — lets logged gas react with the host block itself.
   - `expose_fluid`: `false` (default; see §2.6).
- **Automatic exclusions (enforced at runtime & reload):**
  - Air and `GasCloudBlock` itself (they use cloud blocks, not logging).
  - Any host state whose `getFluidState()` is non-empty (e.g., `waterlogged=true`, AgriCraft `agricraft_lavalogged=true`, water plants): **waterlogging and gaslogging are mutually exclusive**. If a gaslogged host becomes waterlogged, the host-change hook disperses the gas via `gasAdd`.
  - Solid full-cube occluding blocks are allowed *only* if explicitly tagged (reload logs a notice if a full-cube occluder is in `#gas_loggable`, since gas inside solid stone is invisible).

### 2.3 Storage & Sync

- **Chunk Attachment (`GasChunkData`)**:
  - Registered via NeoForge `AttachmentType.builder(...).serialize(CODEC).build()` `[checked: neoforge-universal]`. Absent on chunks with no logged gas (0 memory, 0 NBT).
  - Per non-empty chunk section (`SectionGasStorage`):
    - Small `List<ResourceLocation> palette` (typically 1–4 gases).
    - Sparse `Short2ShortOpenHashMap` (`12-bit localPos -> (paletteIdx << 4) | layers`), automatically promoting to a compact `short[4096]` if occupancy exceeds 512 cells (caps worst-case section memory at 8 KB with O(1) array indexing) and shrinking back when sparse.
    - Counters: `totalCount`, `effectGasCount`, `exposedFluidCount` (rolled up to chunk-level booleans cached directly on `LevelChunk` via Mixin #1).
    - `volatile SectionGasSnapshot snapshot` (immutable copy for C2ME async save and Sodium worker meshing).
  - **Save format (Codec):** `{ version: 1, sections: [{ y, palette: [...], cells: int[] }], queued?: short[], settling?: int[] }`. Unknown gas IDs on chunk load are skipped with one warning per chunk; removing the mod leaves every host block intact.
- **Sync (Custom Payloads, NOT NeoForge `AttachmentSync`):**
  - NeoForge's `AttachmentSync` resends the entire chunk attachment on every mutation `[checked-prior: blocklogging-mod-plan.md:62]`, which would flood bandwidth when gas flows through fences.
  - Instead, register two `CustomPacketPayload`s via `RegisterPayloadHandlersEvent` `[checked: neoforge-universal]`:
    1. `SyncChunkGasPayload`: sent on `ChunkWatchEvent.Sent` `[checked-prior: blocklogging-mod-plan.md:63]` only when `hasLoggedGas == true`.
    2. `UpdateChunkGasPayload`: sent once per tick per dirty chunk at end of `ServerTickEvent.Post`, packing only changed `(short localPos, short networkGasIdAndLayers)` entries (0 = cleared).
  - Client applies updates to the chunk's `GasChunkData`, refreshes `SectionGasSnapshot`, and marks only the affected chunk section(s) dirty for remeshing (`LevelRenderer.setSectionDirty` `[unverified: exact public signature vs setBlocksDirty]`).

### 2.4 Rendering Logged Gas

- Subscribes to NeoForge's **`AddSectionGeometryEvent`** `[checked: neoforge-universal]`. Sodium 0.8.14-beta.2 explicitly honours this event in `NeoForgeLevelRenderHooks` `[checked: sodium-neoforge jar]`.
- For sections with `hasLoggedGas == false`, the listener returns immediately in one field read (0 overhead on empty sections).
- For sections with logged gas, attaches an `AdditionalSectionRenderer` holding the immutable `SectionGasSnapshot` (plus a lightweight view of adjacent section border gas/clouds):
  - Emits tinted translucent quads matching the gas's exact layer geometry (`gas_layer_up_1..8`, `gas_layer_down_1..8`, or condensate fluid texture + tint) inset by `render_inset` (default `0.002`) into `ctx.getOrCreateChunkBuffer(RenderType.translucent())`, lit through `ctx.getQuadLighter()` `[checked-prior: blocklogging-mod-plan.md:271]`.
  - **Seamless culling across air <-> host boundaries:** Checks both neighbor `BlockState` (is it the same `GasCloudBlock`?) and neighbor `SectionGasSnapshot` (is it the same logged gas?), suppressing coincident interior faces between equal-or-taller adjacent gas cells!
  - **Iris 1.8.14-beta.1 note:** Iris is enabled in Faetouched `[checked: reference/modlist.csv:164]` and has no explicit `AddSectionGeometryEvent` handler `[checked: iris-neoforge grep]`, though it hooks `ChunkBuilderMeshingTask` via `MixinChunkMeshBuildTask` `[checked: iris-neoforge mixins.iris.compat.sodium.json]`. Testing translucent `AddSectionGeometryEvent` rendering with Iris shaders active is Gate #1 of the M0 spike.

### 2.5 Unified Integration into Simulation, Reactions, Entities, and Machines

Because **`GasCellAccessor`** presents air clouds and gaslogged hosts identically, gaslogging is native to the entire simulation rather than bolted on:

| Subsystem | Behaviour with Logged Gas |
|---|---|
| **Movement, Swaps, Drift, Spread, Flow, Pressure** | All read/write through `GasCellAccessor`. Gas flows smoothly from open air into a fence/crop/leaf host, layers by density inside it, swaps with another gas across/inside hosts, and flows back out into air. Permeable-only blocks (not in `#gas_loggable`) still use the fast straight-line pass-through (`gasBeyond`). |
| **Reactions** | A logged gas checks its **six neighbours** AND its **own host block** (when `allow_host_reaction: true`). Example: logged CO2 inside `agricraft:crop` or `minecraft:wheat` triggers R31 fertilizing directly; logged zephyr inside `minecraft:iron_bars` or `minecraft:chain` triggers R25 grounding directly! |
| **Settling & Block Results (`at: 'self'`)** | Never overwrites/destroys a host block. When full `condensate` settles inside a `SimpleWaterloggedBlock`, `waterlog_only` sets `WATERLOGGED=true` and clears the gas; inside a non-waterloggable host (or for moonwater/vitriol/vermilion/quicksilver condensate, or R33 ice formation), it either spills the fluid source/ice to an open neighbour (`spill_nearby`) or stays gas until it leaves the host (`waterlog_only` / `prevent`). |
| **Entity Effects & Damage** | `EntityTickEvent.Post` `[checked: neoforge-universal]` checks `chunk.hasLoggedGasWithEffects` (1 boolean). If true, checks the 1–4 cells overlapping the living entity's bounding box and invokes the exact same `GasEffectApplier` (respecting masks and per-entity scald cooldown). |
| **Collector, Vent, Filters, Sensors (K2), Lamp (K5)** | All use `GasCellAccessor`: collectors extract logged gas from adjacent hosts; vents can vent through an adjacent loggable grate/bars if open air is blocked; blank filter DDA rays imprint from logged gas as well as air clouds; K2 sensors detect logged gas on their faces; Safety Lamp detects logged firedamp/CO2 in its 45-cell box. |
| **Create Fans & Nozzles** | Straight currents and nozzle BFS use `GasCellAccessor`. Where Create's `AirCurrent` passes through non-colliding loggable hosts (crops, scaffolding), fans push/pull logged gas seamlessly; solid-collision hosts (fences, bars) block Create's `AirCurrent` as Create itself defines `[checked-prior: gases.md:397]`. |

### 2.6 Host Lifecycle & Other Mods (Especially AgriCraft)

- **Host broken, exploded, `/setblock`, `/fill`, Create contraption assembly, or waterlogged:**
  - Caught by Mixin #1 (`LevelChunk.setBlockState` `@At("RETURN")`), queueing `pos` into `dirtyHosts` for end-of-tick revalidation (never mutating blocks re-entrantly inside `setBlockState`).
  - Revalidation outcome:
    1. New state is still a compatible loggable host (and dry) -> **keep** gas (so crop age ticks, fence connections, or candle lighting changes never flicker or drop gas).
    2. New state is air -> **release** as `faetouched:<gas>_cloud[layers=L]` and enqueue immediately.
    3. New state is solid, incompatible, or waterlogged -> **disperse** via `gasAdd` to neighbours (or clear if completely sealed).
- **Host placed into an existing cloud block:**
  - Handled cleanly in `LevelChunk.setBlockState` (when `oldState` is `GasCloudBlock` and `newState` is a compatible dry loggable host): **absorb** `(g, L)` directly into `GasChunkData` so building fences or planting crop sticks inside a gas room preserves the gas instead of deleting it!
- **Pistons:**
  - Handled via NeoForge `PistonEvent.Pre` and `PistonEvent.Post` `[checked: neoforge-universal]` (0 mixins). Default policy: **release** (host moves out, gas remains in the vacated air cell; any gas in the destination cell is dispersed via `gasAdd` — physically natural for a gas). Optional `carry` mode can be supported per host rule if ever wanted.
- **Create Contraptions:**
  - Assembly removes host blocks via `setBlock` -> triggers revalidation -> releases gas behind as cloud blocks. Carrying gas *on* a moving contraption is out of scope.
- **AgriCraft 4.0.30 & Other Mods — Critical Design Finding:**
  - Research in [gases-agricraft-fluidlogging.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.claude/handoffs/gas-plan-context/gases-agricraft-fluidlogging.md#L9) found that AgriCraft's `fluid_condition` calls `Level.getFluidState(pos)` and returns **`LETHAL`** (withering the plant) for **any ordinary crop with no fluid requirement whenever ANY non-empty `FluidState` is present**.
  - Therefore, blindly exposing logged gases via `LevelChunk.getFluidState` would **kill ordinary AgriCraft crops whenever CO2 (which is supposed to fertilize them via R31!) or steam drifts through their sticks**, AND would risk vanilla fluid physics (swimming/pushing/drowning/fog) AND require a mixin targeting `LevelChunk.getFluidState` where Lithium 0.15.4 overwrites the method `[checked: lithium.mixins.json]`.
  - **Recommended solution (two clean paths):**
    1. **Primary (Recommended): Optional Native AgriCraft Compat via `AgriGrowthConditionRegistry`** `[checked: AgriCraft-neoforge-1.21.1-4.0.30.jar!com/agricraft/agricraft/api/requirement/AgriGrowthConditionRegistry.class]`. This registry feeds `CropBlockEntity`, `PlantPage` (Journal), `AgriCraftJadePlugin`, `AgriCraftEmiPlugin`, and `AgriCraftJeiPlugin` `[checked: jar grep]`. Registering a custom `gas_condition` (checking logged gas at `pos` or adjacent cloud + minimum layers) lets gas-loving crops require a gas with full Journal/Jade/EMI/JEI visibility, **0 mixins into `getFluidState`**, **0 Lithium conflict**, and **ordinary crops stay healthy in CO2**! *(Exact `AgriRequirement` JSON codec extensibility is `[unverified]` — verify in M0.)*
    2. **Fallback / Opt-in:** Keep `expose_fluid: false` by default, with an optional config-gated Mixin #2 (`LevelChunk.getFluidState`) for specific host/gas rules where a pack dev explicitly wants `Level.getFluidState` visibility (with gas `FluidType` properties `canSwim(false)`, `canDrown(false)`, `motionScale(0.0)`, `canExtinguish(false)` `[unverified: FluidType$Properties builder names]` to prevent swimming/pushing). Also note that AgriCraft's `block_conditions` (checking `pos.below().below()` for `faetouched:<gas>_cloud`) continues to work natively in Option A!

---

## 3. Data-Driven Definitions & KubeJS Integration

### 3.1 Separating Startup Registration from Reloadable Behaviour

In NeoForge 1.21.1, `FluidType`, `Fluid`, `Block`, and `Item` registries freeze during mod startup and cannot be modified during `/reload` `[checked: standard NeoForge lifecycle]`. To maximize pack-dev ergonomics without fighting Minecraft's registry model, split definitions cleanly into two tiers:

1. **Tier 1 — Startup Registry Manifest (restart only when adding a brand-new gas fluid/block):**
   - File: `config/<modid>/gases.json` (or `config/<modid>/gases/*.json`), **or** KubeJS startup event (`GasEvents.register`).
   - Declares only what Minecraft's frozen startup registries require:
     ```json
     {
       "id": "faetouched:steam",
       "cloud_block": "faetouched:steam_cloud",
       "existing_fluid": null,
       "tint": "#E8EEF2",
       "light": 0,
       "temperature": 373,
       "density": -1000,
       "fluid_style": "thin"
     }
     ```
   - Supports **wrapping an existing fluid** (`"existing_fluid": "other_mod:chlorine"`) so pack devs can turn any mod's fluid into a world gas without registering duplicate fluids.
   - **Zero-boilerplate visuals:** If a pack doesn't supply custom blockstate/model JSON for `<ns>:<key>_cloud`, the mod automatically maps it to built-in tinted up/down layer models (or fluid-still texture for condensates), while resource packs / `kubejs/assets/` override them cleanly when custom art exists.
   - Auto-populates `#<modid>:gases` (and configured aliases like `#faetouched:gases`) or lets datapack tags manage membership cleanly.

2. **Tier 2 — Reloadable Datapack JSON (live `/reload`, Mojang `Codec`s):**
   - Loaded via NeoForge **`AddReloadListenerEvent`** (`SimpleJsonResourceReloadListener` with Mojang `Codec`s) + **`OnDatapackSyncEvent`** `[checked: neoforge-universal]`.
   - *Why `SimpleJsonResourceReloadListener` instead of `DataPackRegistryEvent.NewRegistry`?* Although `DataPackRegistryEvent` exists `[checked: neoforge-universal]`, it fails hard on a single bad JSON entry, runs before tag binding nuances, and doesn't let KubeJS mutate rules cleanly on reload. A `Codec`-backed `SimpleJsonResourceReloadListener` gives us:
     - **Non-fatal, pinpoint validation:** One typo logs `[gases] data/faetouched/gases/reactions/recombination.json: unknown partner gas 'reekk' — rule skipped` instead of crashing world load.
     - **Deterministic priority order:** Reactions carry an explicit integer `priority` (e.g., `R20 = 100`, `R11 = 200`, tie-broken by ID) so ordering guarantees (`R20 before R11`, `R39 before R37` `[checked: gases.md:264,292]`) are explicit and immune to filesystem enumeration order!
     - **Live `/reload` tuning:** Density, intervals, `interval_scale`, drift, ceilings, entity effects, damage, settle targets/timers, reactions, intakes, sensors, masks, detectors, bleaching, and loggable host rules ALL update live on `/reload` and sync the lightweight client slice (tints, render direction, loggable host rules, lamp signals) via `OnDatapackSyncEvent`!
     - **Safe reload over existing world content:** Removing a gaslogging rule on `/reload` never silently deletes existing logged gas in loaded chunks (it revalidates when touched or via `/gas validate`). Changing startup-frozen fields (`light`) logs a one-line reminder that a restart is needed for light-level updates.

### 3.2 Mapping Today's JS Tables to Datapack JSON

Every table in [startup_scripts/faetouched_gases.js](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/kubejs/startup_scripts/faetouched_gases.js) maps 1:1 to a clean folder under `data/<namespace>/<modid>/`:

| Today (KubeJS) | New Datapack Path | Key Fields & Improvements |
|---|---|---|
| `GAS_TABLE` | `gases/<key>.json` | `fluid`, `cloud_block`, `density`, `interval`, `ceiling` (`"top"` or int), `dimension_ceilings`, `drift` (optional `0..1`), `tint`, `effects` (`mob_effect` or `damage` with `every`), `settles` (`fluid`, `after`, `allow_ultrawarm` boolean). |
| `GAS_REACTIONS` | `reactions/<id>.json` | `priority`, `gas`, `with` (partners: `gas`, `block`+`state`+`growing`, `fluid`+`source`, `condition`, or reusable `#partner_group` presets like `faetouched:open_flame` so R2/R13/R16/R17/R40 still share ONE definition!), `min_layers`, `chance`, `consume`, `consume_other`, `result` (`gas`/`fluid`/`block`/`state`/`tick`, `at`, `when_full`), `effect` (`explode`/`particles`), `bleach`, `vibration`, `skip_ultrawarm`, optional `debug_test`. |
| `GAS_INTAKES` | `intakes/<id>.json` | `gas`, `block` (ID or `#tag`), `every`, `conditions`. |
| `GAS_SENSORS` | `sensors/<id>.json` | `block` (**works on ANY ticking or non-ticking block**, including Create/MBD2/KubeJS blocks via a lightweight level-managed or chunk-tracked poller, removing KubeJS's "KubeJS block entity only" limit `[checked: gases.md:386]`), `gas`, `faces`, `min_layers`, `min_faces`, `spend`, `every`, `property`, `data_key`. |
| `GAS_MASKS` | `masks/<id>.json` | `items` (ID or `#tag`), `gases` (list or `#tag`), `slots` (`head`, `curios:head`), `clear_existing` (boolean). |
| `GAS_DETECTORS` | `detectors/<id>.json` | `item`, `interval`, `radius`, `down`, `up`, `signals` (`gas -> { mode, message, particle }`). |
| `GAS_BLEACH` | `bleach/<id>.json` | `priority`, `from` (ID or `#tag`), `to`, `except`. |
| `GAS_PERMEABLE_TAG`, `sky_shade`, `gases` | Standard datapack tags (`tags/block/`, `tags/fluid/`, `tags/item/`) | `#faetouched:gas_permeable`, `#faetouched:gas_loggable`, `#faetouched:sky_shade` (auto-merged with optional ID substring fallback), `#faetouched:gases`, `#curios:head`. |
| *(New)* | `loggable/<id>.json` | Fine-grained gaslogging host rules (max layers, render inset, allowed gases, break/replace/settle policy, optional `expose_fluid`). |
| *(New)* | `partner_groups/<id>.json` | Reusable partner lists (`open_flame`, `cold_iron`) referenced by `"group": "faetouched:open_flame"` in reactions — preserves the "one open-flame list everywhere" invariant `[checked: proposals/quest-gases.md:32]` in JSON! |

**Validation & Diagnostics:**
- Validates every ID against registries, checks `0 <= chance, drift <= 1`, `every >= 1`, `consume == 0` only on block results, `at: "self"` consuming full cell, no self-gas partners, no unknown conditions, no unknown `GameEvent`s, no duplicate IDs, and no invalid block properties.
- Adds **`/gas validate`** (OP 2): prints active counts, resolved reaction priority table per gas, and any load warnings directly to chat.

### 3.3 KubeJS 2101.7 Integration

Ship an optional KubeJS plugin inside the mod, discovered via `kubejs.plugins.txt` (`<pkg>.compat.kubejs.GasKubeJSPlugin kubejs` — exact KubeJS 2101.7 mechanism `[checked: kubejs-create jar!kubejs.plugins.txt]`), never loaded if KubeJS is absent:
- **Startup Event (`GasEvents.register`)**: Register new gas fluids/cloud blocks from startup scripts using builder syntax, as an alternative to `config/<modid>/gases.json`.
- **Server Reload Event (`GasEvents.modify`)**: Runs right after datapack JSON loads on startup and `/reload`, letting pack scripts programmatically add, modify, or remove reactions, intakes, sensors, masks, detectors, bleach entries, or loggable host rules (and mirror dynamic tag logic like `sky_shade` if ever needed).
- **Runtime Events (`GasEvents.reacted`, `GasEvents.settled`, `GasEvents.logged`)**: Optional hooks for quest triggers or bespoke profession machine behaviours.
- **Bindings (`Gases`)** — designed with **strictly single-signature methods** so Rhino never hits overload ambiguity `[checked: .claude/rules/kubejs.md:21,37]`:
  - `Gases.get(level, pos)` -> `GasCellView` (`gasId`, `layers`, `logged`, `empty`)
  - `Gases.add(level, pos, gasId, layers)` -> `int` leftover
  - `Gases.set(level, pos, gasId, layers)` -> `boolean`
  - `Gases.remove(level, pos)` -> `boolean`
  - `Gases.sense(level, pos, mapSpec)` -> `GasSenseResult` (`met`, `faces`, `layers`, `spent`) — drop-in replacement for K2 profession machines scripted in KubeJS or MBD2!
  - `Gases.isMasked(livingEntity, gasId)` -> `boolean`

---

## 4. Machines, Items, and Mod Integrations

### 4.1 What Moves to Java vs. What Stays Outside

| Component | Decision | Rationale & Details |
|---|---|---|
| **Gas Vent** (`gas_vent`) | **Move out of MBD2 -> Native Java Create `HorizontalKineticBlock` + `KineticBlockEntity`** | Eliminates every MBD2 workaround recorded in [gases.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/knowledge/systems/gases.md#L369-L371) & B-062 `[checked: knowledge/backlog.md]`: restores `requiresCorrectToolForDrops()`, restores solid light occlusion, fixes side-face wrenching to a clean 90° quarter-turn on all 6 faces (`IWrenchable` `[checked: create-1.21.1]`), exposes `Capabilities.FluidHandler.BLOCK` ONLY on the 4 non-shaft faces + `null` (so pipes never connect to shaft faces and Jade reads the tank natively), registers `4 su/RPM` via `BlockStressValues` `[checked: create-1.21.1]`, renders the spinning shaft via Create's `ShaftVisual` `[checked: create-1.21.1]` + existing `gas_vent_kinetic.json`, implements `IHaveGoggleInformation` `[checked: create-1.21.1]` (tank, speed, release rate in goggles!), and fixes headless-test registration (B-062). Retires `mbd2/machines/gas_vent.json` and `gas_vent.cm`; MBD2 remains solely for multiblock factory machines (decision 0013). |
| **Gas Collector** (`gas_collector`) | **Move to Native Java `Block` + `BlockEntity` + `AbstractContainerMenu`** | Native 4000 mB gas-only `FluidTank` (`Capabilities.FluidHandler.BLOCK` on all 6 faces + `null`) + 1-slot imprinted-filter `ItemStackHandler` (`Capabilities.ItemHandler.BLOCK` on `UP`/`DOWN` only — hoppers/funnels work top/bottom, Jade hides filter on `null`). Native `GasCollectorMenu`/`Screen` displays a live-synced tinted fluid gauge + filter slot with vanilla `stillValid()` closing — **deletes all of `gasViewOrphans`, `gasViewSweep`, `gasViewJustOpened`, fake-player UUID workarounds, and placement-sound hacks** `[checked: server_scripts/faetouched_gases.js:2647-2795]`. `onRemove()` drops the filter on drills/explosions too (fixing the KubeJS drop gap `[checked: gases.md:769]`). Implements `IHaveGoggleInformation`, collects from both clouds and logged hosts, and runs K3 intakes. |
| **Create Open Pipe Ends** | **Move to Native Java `OpenPipeEffectHandler`** `[checked: create-1.21.1!com/simibubi/create/api/effect/OpenPipeEffectHandler.class]` | Registered directly against Create's API for `#faetouched:gases` (removes KubeJS Create dependency for gases). Adds configurable backpressure cap (default 1000 mB per open end) so sealed pipes stop draining infinitely `[checked: gases.md:770]`. |
| **Create Fans & Nozzles** | **Move to Native Java `GasAirflowManager`** | Directly reads `EncasedFanBlockEntity.airCurrent`, `getSpeed()`, `getMaxDistance()`, and `NozzleBlockEntity` `[checked: create-1.21.1; gases.md:397]` with zero reflection/Rhino overhead. Discovered on `ChunkEvent.Load` + block placement. |
| **Gas Filters** (`gas_filter`, `gas_filter_imprinted`) | **Move to Native Java `Item`s with `DataComponentType`** | Typed `DataComponentType<ResourceLocation>` replaces untyped `CustomData` NBT (with transparent legacy NBT migration). Native `Item.use()` / `useOn()` DDA raycast imprints from clouds or logged hosts with zero double-fire bug `[checked: server_scripts/faetouched_gases.js:2460]`. Optional per-gas item color tinting via `RegisterColorHandlersEvent.Item`. |
| **Beaked Mask** (`beaked_mask`) | **Move to Native Java `Item`** | Plain stack-1 Curios head item (`#curios:head`, also works in head armor slot). Soft-depends on Curios (`CuriosApi.getCuriosInventory` `[checked: curios-neoforge]`) — zero Rhino `isEquipped` overload traps `[checked: .claude/rules/kubejs.md:37]`. |
| **Sapper's Safety Lamp** (`safety_lamp`) | **Move to Native Java `Item` with `ItemPropertyFunction`** | Uses a typed client-synced component or `ItemProperties` predicate instead of writing `CustomModelData(0)` onto every held plain lamp — **fixes the component mismatch bug against strict quest/recipe matching** `[checked: gases.md:772]`. |
| **Non-gas reaction liquids** (`vitriol`, `moonwater`, `vermilion`) + recipes | **Stay in KubeJS** (tiny ~15-line script alongside `faetouched_metals.js`'s `quicksilver`) | Keeps the Java mod a clean, pack-agnostic gas + gaslogging engine instead of hardcoding Faetouched alchemy liquids or placeholder crafting recipes. Recipes (`faetouched:gases/*`) stay in KubeJS / pack datapacks where pack balance lives. |
| **Future profession machines** (hoods, beds, kilns, etc.) | **Stay in MBD2 / KubeJS**, calling our K2 sensors / `Gases.sense(...)` | Our Java K2 sensor system supports ANY block (MBD2, KubeJS, Create, vanilla), not just KubeJS block entities! |

### 4.2 Jade & EMI Integration

- **Jade 15.10.6** (`@WailaPlugin` + `IWailaPlugin` + `IBlockComponentProvider` + `IServerDataProvider` `[checked: Jade-1.21.1 jar]`):
  - **Logged gas on any host block:** Appends a clean tooltip line (`Steam — 5/8 layers (625 mB)`) using synced server data (or reading the client chunk's `GasChunkData` directly for zero extra Jade network packets!).
  - **Vent & Collector:** Tank displays automatically via NeoForge `Capabilities.FluidHandler.BLOCK` on `null` side (`FluidView` `[checked: Jade-1.21.1 jar]`); adds extra Jade lines for Vent speed/rate (`128 RPM · 5.1 layers/action`) and Collector filter (`Filter: Steam`).
  - **Cloud blocks:** Respects the author's 2026-11-20 call (empty outline targets behind clouds; Jade does not clutter the crosshair on open air clouds).
- **EMI 1.1.24** (`@EmiEntrypoint` + `EmiPlugin` `[checked: emi-1.1.24 jar]`):
  - Registers three data-driven EMI recipe categories auto-built from loaded datapack JSON:
    1. **Gas Reactions:** Reacting gas (`EmiStack.of(fluid, minLayers * 125)`), partner (gas fluid, block/tag, fluid/tag, or condition badge), chance %, result (gas fluid, block result, explosion icon, bleach badge).
    2. **Gas Settling:** `1000 mB` condensate gas + `20t still` -> `1000 mB` liquid source (with ultrawarm caveat icon).
    3. **Gas Collector Intake:** Collector + block (`minecraft:blue_ice`, `packed_ice`) + `snowy` badge -> `125 mB` rime + average interval (`10 s`, `40 s`).
  - Native mod registration ensures EMI sees `gas_vent`, `gas_collector`, filters, mask, lamp, and all gas fluids cleanly without MBD2's EmiAccelerator cache surprise `[checked: knowledge/lessons.md:62]`.

---

## 5. Migration

### 5.1 Keeping IDs Compatible (Zero World Breakage)

Today's pack registers these IDs in `faetouched:` `[checked: startup_scripts/faetouched_gases.js; mbd2/machines/gas_vent.json; git grep]`:
- **17 gas fluids** (`faetouched:steam` .. `faetouched:quicksilver_condensate` + `flowing_*`) and **17 cloud blocks** (`faetouched:*_cloud`).
- **2 machines** (`faetouched:gas_vent`, `faetouched:gas_collector`) and **4 items** (`faetouched:gas_filter`, `faetouched:gas_filter_imprinted`, `faetouched:beaked_mask`, `faetouched:safety_lamp`).
- **3 tags** (`#faetouched:gases`, `#faetouched:gas_permeable`, `#faetouched:sky_shade`) and **5 recipes** (`faetouched:gases/*`).
- `git grep` across `minecraft/` confirmed **no FTB Quests, configs, or other scripts reference any gas machine, item, or cloud block yet** `[checked: git grep]`; only `faetouched_gases.js`, `mbd2/machines/gas_vent.json`, and `gas_vent.cm` do.

**Recommended ID Strategy:**
1. **All 17 gas fluids & 17 cloud blocks keep their exact `faetouched:` IDs** via the startup manifest (`config/<modid>/gases.json`), which registers fluids/blocks under their declared `ResourceLocation` `[unverified: confirm zero NeoForge 21.1.265 RegisterEvent warnings on cross-namespace registration in M0; KubeJS uses the same mechanism]`.
2. **Core machines & items (`gas_vent`, `gas_collector`, `gas_filter`, `gas_filter_imprinted`, `beaked_mask`, `safety_lamp`):**
   - Register natively under the new mod's ID (e.g. `<modid>:gas_vent`) so the mod stays clean and standalone.
   - Use NeoForge's **`DeferredRegister.addAlias` / `IRegistryExtension.addAlias`** `[checked: neoforge-21.1.265-universal.jar]` (configured via an optional pack file `config/<modid>/aliases.json` mapping `faetouched:gas_vent -> <modid>:gas_vent`, etc.) so any existing test world automatically remaps saved blocks, block entities, and items on load!
   - *(Alternative if the author prefers the mod to be Faetouched-internal: register them directly as `faetouched:*` — see Open Question #5.)*
3. **BlockEntity & Item Data Migration (In-Place, No DataFixerUpper Needed):**
   - `GasCollectorBlockEntity.loadAdditional`: if legacy KubeJS `attachments.tank` / `attachments.filter` or `data.faetouched_gas_filter` tags exist, migrate fluid and filter stack seamlessly on first load.
   - `GasVentBlockEntity.loadAdditional`: if legacy MBD2 `gas` trait NBT exists, migrate fluid (or default to empty tank, already accepted during the MBD2 transition `[checked: gases.md:369]`).
   - `ImprintedGasFilterItem`: transparently reads legacy `minecraft:custom_data.faetouched_gas` and upgrades it to the new `DataComponentType`.
4. **Assets:** Keep `minecraft/kubejs/assets/faetouched/textures/` and custom models (`gas_vent_kinetic.json`, condensate models, `safety_lamp*.json`) as pack resource overrides on top of the mod's built-in defaults, so the author's art workflow in `kubejs/assets/` stays untouched.

### 5.2 Migration Order (Pack Is Never Without Gases)

1. **Build & verify in isolated mod repo + test world (M0 + M1):** Develop the Java mod in its own repository outside Faetouched, with full JUnit 5 parity tests and NeoForge GameTests passing, while the pack's KubeJS gas scripts remain untouched and working.
2. **Single atomic cutover commit/task branch in Faetouched:**
   - Drop the built mod jar into `minecraft/mods/`.
   - Add `config/<modid>/gases.json` (+ `aliases.json`) and datapack JSON under `minecraft/kubejs/data/faetouched/<modid>/` (all 17 gases, 40 reactions, 2 intakes, 1 mask, 1 detector, 5 bleach rules, tags).
   - Extract the 3 non-gas alchemy fluids (`vitriol`, `moonwater`, `vermilion`) and 5 placeholder recipes (`faetouched:gases/*`) into minimal KubeJS scripts (~25 lines total).
   - Remove `minecraft/kubejs/startup_scripts/faetouched_gases.js`, `minecraft/kubejs/server_scripts/faetouched_gases.js`, `mbd2/machines/gas_vent.json`, and `minecraft/ldlib2/assets/mbd2/create_machine/gas_vent.cm` via `tools/recycle.ps1`.
   - Run `tools/modlist.ps1`, refresh `reference/dumps/` (`tools/import-dumps.ps1`), run `/emiacc reload --force`, and verify `/gas debug` in-game.
3. **Retire JS stub tests (`prototypes/gases/tests/`):** Keep archived for reference until M2 gaslogging is verified in game, then archive/remove per the author's call.

### 5.3 Parity Testing Strategy

Today's `prototypes/gases/tests/sim-test5.js` has **~705 checks** across 9 seeds and **533–542 control mutants** (`control-par.js` takes ~46 min for a full run) `[checked: gases.md:546,750]`.

1. **Pure-Java JUnit 5 Parity Harness (`FakeGasWorld` implementing `IGasWorld`):**
   - Port every assertion group from `sim-test5.js` (solo chambers, 17-gas density sorting across all 136 pairs, side-by-side sorting, permeable runs 1–30 thick, pressure reach & 192-visit cap, rule E wakeups, all 40 reactions including R5 flip, R8/R29–R33/R39 block results, R34–R36/R38 conditions, 5 settling condensates at exact tick 20 vs 19, drift & split, `'top'` + Nether Y=120 ceilings, sculk frequencies 10/11/12/13/15, R24 bleaching radius-2 sphere, K3 rime intakes, K2 sensors, K5 mask & lamp, fans/nozzles/filters/vent RPM curves, and `/gas debug` planning/signs).
   - Runs deterministically over 8+ seeds in **~1–2 seconds** in Gradle (`./gradlew test`), enabling fast mutation/regression checks on every change!
   - During cutover, run a **differential comparison** on identical starting grids & deterministic RNG sequences against `sim-test5.js` to confirm exact behavioural equivalence (drain bounds, mass conservation, reaction counts, density ordering, and chamber plans).
2. **NeoForge GameTests (`RegisterGameTestsEvent` `[checked: neoforge-universal]`):**
   - Cover everything the JS stub could *never* prove in real Minecraft: real `Explosion` raycasts & `ExplosionEvent.Detonate` priming, real `SculkSensorBlockEntity` / `CalibratedSculkSensorBlockEntity` comparator frequencies, real `Create` pipe/fan/nozzle/vent shaft connections, real `AgriCraft` crop growth & gas condition, real `Curios` head slot wearing, real chunk unload/reload persistence, and every gaslogging host lifecycle case (break, place-into-cloud, waterlog, explosion, piston, `/setblock`).

---

## 6. Performance and Reliability

### 6.1 Budgets & Data-Structure Targets

| Resource | Default Budget (Server TOML) | Hot-Path Optimization |
|---|---|---|
| Cell updates | `64 / tick` shared across dimensions (rotating start) | Primitive `Long2ObjectRBTreeMap<LongArrayFIFOQueue>` + `LongOpenHashSet`; `MutableBlockPos` everywhere (near-zero GC). |
| Pressure BFS | `48` visits/search, `192` visits/tick | Primitive `long[]` BFS queue + `LongOpenHashSet` reused per search (no string keys like `nx + ',' + ny + ',' + nz` `[checked: server_scripts/faetouched_gases.js:1409]`). |
| Airflow (fans/nozzles) | `512` reads/tick (`256` nozzle + `32` edge) | Direct typed access to `EncasedFanBlockEntity`; chunk-load discovery removes periodic 13×13 player scans. |
| Explosion chains | `2` ignitions/tick | `ExplosionEvent.Detonate` scans affected positions once. |
| State/Tag lookups | O(1) cached | `Reference2IntOpenHashMap<BlockState>` & `Reference2BooleanOpenHashMap<BlockState>` (identity hashing on singleton `BlockState`s — ~3 ns vs KubeJS string comparisons); cleared on `/reload`. |
| Network sync (logged gas) | Max 1 delta packet / dirty chunk / tick | Packed `short` localPos + `short` gas/layers; empty chunks send 0 bytes. |
| Empty chunk overhead | ~0 ns | Single cached `boolean hasLoggedGas` on `LevelChunk`; `AddSectionGeometryEvent`, `EntityTickEvent.Post`, and `setBlockState` return immediately when false. |

### 6.2 Worst Cases & Mitigations

1. **Large rising plumes with drift+split climbing to Y=319 (~7× cell count high up `[checked: gases.md:200]`):** CPU stays hard-capped by `updatesPerTick` (`64`). Unloaded chunks evict their queued cells cleanly on `ChunkEvent.Unload`.
2. **Large gaslogged greenhouse (e.g., 2,000+ logged crop sticks or fences):**
   - Section map auto-promotes to `short[4096]` above 512 entries (8 KB ceiling, no rehash spikes).
   - Client marks each modified chunk section dirty at most once per tick regardless of how many cells changed inside it.
   - `hasLoggedGasWithEffects` skips entity scanning completely when logged gas is harmless (steam, condensates, hydrogen, firedamp).
3. **Explosion inside 200 gaslogged fences:**
   - Mixin #1 only pushes `pos.asLong()` into `dirtyHosts` (nanoseconds, no re-entrant `setBlock`). End-of-tick revalidation processes in a bounded batch (e.g., `256` hosts/tick, carrying overflow to the next tick) so massive blasts never cause a single-tick freeze.
4. **C2ME async chunk saving + Sodium multi-threaded meshing:**
   - Copy-on-write `volatile SectionGasSnapshot` prevents races and `ConcurrentModificationException` without blocking the server or render threads.
5. **Failure modes:** Corrupt/unknown gas IDs in NBT drop safely with one warning per chunk; bad datapack JSON drops only that file with file+field diagnostics; missing optional mods (`Create`, `Curios`, `AgriCraft`, `Jade`, `EMI`, `KubeJS`) are isolated in dedicated classes gated by `ModList.get().isLoaded(...)` so classloading never throws `NoClassDefFoundError`.

### 6.3 Spark Profiling Plan

Run `spark` (`1.10.124` installed `[checked: reference/modlist.csv:246]`) across four scenarios in the full Faetouched pack:
1. **Zero-gas baseline:** Confirm `LevelChunk.setBlockState`, `EntityTickEvent.Post`, and `AddSectionGeometryEvent` show unmeasurable overhead (< 0.05%).
2. **Open-air parity stress:** Break all dividers in `/gas debug reactions` + a 256 RPM vent plume rising to Y=319. Target: **< 0.5 ms/tick** server (down from KubeJS's ~2 ms target `[checked: gases.md:842]`), and verify whether `updatesPerTick` can comfortably rise to 128 if desired.
3. **Gaslogging stress:** Flood a 16×16×8 dense fence/crop-stick/leaf structure (2,048 logged cells) with active plumes + 20 living mobs; measure server tick ms, client chunk remesh time under Sodium + Iris, and packet KB/s.
4. **C2ME chunk-churn stress:** Fly rapidly across loaded/unloaded chunks containing active clouds and logged hosts, save, restart, verify zero serialization errors and conserved layer totals.

---

## 7. Mixins

Prefer NeoForge events and interfaces everywhere (`ServerTickEvent`, `ChunkEvent`, `ChunkWatchEvent`, `ExplosionEvent.Detonate`, `BlockEvent`, `PistonEvent`, `EntityTickEvent`, `AddReloadListenerEvent`, `OnDatapackSyncEvent`, `RegisterCapabilitiesEvent`, `RegisterPayloadHandlersEvent`, `AddSectionGeometryEvent` — all `[checked: neoforge-21.1.265-universal.jar]`).

### Required Mixin (1 total)

| # | Target Class & Method | Injection | Guard | Why No Event Suffices | Compatibility & Risk |
|---|---|---|---|---|---|
| **1** | `LevelChunk#setBlockState` (plus field/interface `IGasChunkHolder`) | `@Inject(at = @At("RETURN"))` | `if (!this.hasLoggedGas && !isGasCloud(oldState) && !isGasCloud(newState)) return;` | NeoForge's `BreakEvent`/`EntityPlaceEvent` miss `/setblock`, `/fill`, explosions, waterlogging changes, Create drills/contraptions, and external mods calling `setBlock` directly `[checked: neoforge-universal BlockEvent list]`. Also allows absorbing a cloud when a host is placed into it and waking `/setblock` clouds. | **Low.** Lithium 0.15.4 (`combined_heightmap_update`, `inline_block_access`, etc. `[checked: lithium.mixins.json]`), ScalableLux 0.3.0 (`common.chunk.LevelChunkMixin` `[checked: scalablelux.mixins.json]`), and ModernFix 5.27.27 (`missing_block_entities` `[checked: modernfix jar]`) mix into `LevelChunk`, while FerriteCore has 0 hits `[checked: ferritecore jar]`. An additive `@At("RETURN")` that only queues a `long` position does not conflict with any of them. |

### Optional Mixin (0 by default — only if `expose_fluid` is wanted)

| # | Target Class & Method | Injection | Guard | Why Needed | Compatibility & Risk |
|---|---|---|---|---|---|
| **2** *(Opt-in, config-off by default)* | `LevelChunk#getFluidState(int, int, int)` | MixinExtras `@ModifyReturnValue` at priority `1500` | `if (!this.hasExposedGasFluid \|\| !original.isEmpty()) return original;` | Only needed if the author chooses `expose_fluid` for vanilla/AgriCraft `Level.getFluidState` visibility instead of native AgriCraft `gas_condition` compat. | **Medium.** Lithium 0.15.4 **overwrites** this method (`world/inline_block_access/LevelChunkMixin` `[checked-prior: blocklogging-mod-plan.md:211; checked: lithium.mixins.json]`). Running `@ModifyReturnValue` after the overwrite must be verified in M0 and stays switchable off in config. |

### Explicitly Zero Mixins In
- `PalettedContainer`, `LevelChunkSection`, `ChunkSerializer`, chunk network packets (avoids Lithium, Sodium, C2ME, ScalableLux, ModernFix, FerriteCore).
- `FlowingFluid` (gases never spread as flowing vanilla liquids — avoids Lithium `FlowingFluidMixin`).
- `StarLightEngine` / `BlockStarLightEngine` / `BlockStateBase` light methods (avoids ScalableLux off-thread light bugs).
- Any Sodium, Iris, or Create class (uses `AddSectionGeometryEvent` and Create's public Java APIs).

---

## 8. Scope and Milestones

| Milestone | Scope | Rough Size | Exit / Test Criteria |
|---|---|---|---|
| **M0: Compatibility Spike** | Throwaway NeoForge 21.1.265 mod in the full pack testing: (1) `AddSectionGeometryEvent` translucent quads under Sodium 0.8.14 + Iris 1.8.14 (shaders on/off); (2) Mixin #1 (and optionally Mixin #2 against Lithium's overwrite); (3) chunk attachment save/load under C2ME 0.4.0 async serialization; (4) cross-namespace `RegisterEvent` + `DeferredRegister.addAlias`; (5) AgriCraft 4.0.30 `AgriGrowthConditionRegistry` extensibility. | ~400 LOC, 1 session | All 5 checks pass in the full pack with clean logs; any Iris or Lithium issue surfaces before writing real code. |
| **M1: Parity Replacement (MVP)** | Full Java simulation engine (`GasLevelManager`, `GasCellAccessor` for air/cloud/permeable, 17 gases, 40 reactions, K1/K2/K3/K5/K6, drift+split, ceilings, pressure, rule E, settling, sculk, bleaching, explosions); native `GasCloudBlock` (proper `skipRendering`), Create kinetic `GasVentBlock`, `GasCollectorBlock` + native GUI, filters, mask, safety lamp, Create `OpenPipeEffectHandler`, `GasAirflowManager`, `/gas` + `/gas debug` + `/gas validate`; startup manifest + reloadable `Codec` datapack JSON; **JUnit 5 parity suite (all ~705 cases from `sim-test5.js`)** + core NeoForge GameTests; **pack cutover** deleting KubeJS gas scripts & MBD2 vent. | ~4,000–5,500 LOC, 5–8 sessions | 100% JUnit parity pass across 8+ seeds; GameTests pass; in-game `/gas debug` sections + spark check pass; pack runs with KubeJS gas scripts & MBD2 vent removed. |
| **M2: Gaslogging** | `GasChunkData` + `SectionGasSnapshot` + Mixin #1 + custom chunk/delta sync payloads; `AddSectionGeometryEvent` renderer with cloud<->logged culling & `render_inset`; `GasCellAccessor` host support; host reactions; waterlogged exclusion; break/replace/place-absorb/explosion/`PistonEvent` lifecycle; `EntityTickEvent.Post` effects; Jade plugin for logged hosts & machines. | ~1,500–2,000 LOC, 3–5 sessions | Gaslogging GameTests pass; greenhouse visual check under Sodium + Iris (shaders on/off); C2ME fly-and-restart conservation check; spark profile within budget. |
| **M3: Ecosystem & Pack-Dev Extensions** | KubeJS 2101.7 plugin (`kubejs.plugins.txt`: `GasEvents`, `Gases` binding); EMI 1.1.24 plugin (Reactions, Settling, Intakes categories); optional AgriCraft 4.0.30 `gas_condition` integration (or opt-in `expose_fluid` Mixin #2); Create Goggles polish; optional `/gas log` admin commands. | ~1,000–1,500 LOC, 2–4 sessions | KubeJS script test adds a custom reaction/sensor live on `/reload`; EMI displays all 40 reactions, 5 condensates, and 2 intakes; AgriCraft crop test verifies gas requirement without killing wheat in CO2. |

**Total estimated size:** ~6,500–9,000 lines of modular Java + tests (~11–18 sessions with reviews), replacing ~5,040 lines of KubeJS + 84 lines of MBD2 JSON + ~6,000 lines of JS stub tests while adding gaslogging, EMI, Jade, and native Create kinetics.

---

## 9. Risks and Open Questions for the Author

### Top Risks
1. **Iris 1.8.14-beta.1 + Sodium 0.8.14-beta.2 translucent rendering in `AddSectionGeometryEvent`:** Iris has no explicit `AddSectionGeometryEvent` code `[checked: iris-neoforge grep]`; translucent sorting or shader fog on logged gas could misbehave under shaders. *Mitigation:* Tested first in M0; open-air clouds are unaffected under Hybrid Option A; fallback for logged gas is a lightweight custom level-render pass (`RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS` `[unverified: exact 1.21.1 enum name]`).
2. **C2ME 0.4.0 async chunk serialization reading chunk attachments off-thread:** *Mitigation:* Copy-on-write immutable `SectionGasSnapshot`, stress-tested in M0 and M2.
3. **Lithium 0.15.4 `LevelChunk.getFluidState` overwrite conflict (ONLY if `expose_fluid` Mixin #2 is adopted):** *Mitigation:* Strongly prefer native AgriCraft `gas_condition` integration so Mixin #2 isn't needed at all; if needed, test priority-ordered `@ModifyReturnValue` in M0 and keep config-switchable.
4. **AgriCraft ordinary-crop lethality hazard:** Exposing logged gas through `Level.getFluidState` kills normal AgriCraft crops (including wheat fertilized by CO2!) `[checked-prior: gases-agricraft-fluidlogging.md:9]`. *Mitigation:* `expose_fluid: false` by default + dedicated AgriCraft `gas_condition`.
5. **Maintenance burden of a Java mod:** Requires a separate Gradle repository, builds, and NeoForge/Create/Sodium updates when pack mods bump versions. *Mitigation:* 1 tiny mixin, zero internal Sodium/Create mixins, strict soft-dependency isolation.

### Open Questions for the Author

**Mod identity & repository:**
1. **Mod name and mod ID?** (Standalone candidates: `aetherlog`, `vapourworks`, `pneumalog`, `mephitic`, `fume`; or pack-specific `faetouched_gases`.)
2. **Repository location & visibility?** Must live outside this pack repo (e.g., `D:\Modding\<modname>`, private or public GitHub under `acemagex/`).
3. **Licence?** (MIT, LGPL-3.0, or All Rights Reserved — settle before publishing or referencing third-party mod source.)
4. **Create dependency:** Make Create **required** (simpler code for kinetic vent, fans, nozzles, open pipes) or **optional soft-dependency** (usable in packs without Create)?

**IDs & packaging:**
5. **Machine/item namespace:** Register the 2 machines & 4 items under `<modid>:` with `DeferredRegister.addAlias` from `faetouched:` (cleanest for a reusable mod; no quests reference them yet), or register them directly under `faetouched:`? *(All 17 pack gas fluids & cloud blocks keep `faetouched:` via the startup manifest either way.)*
6. **Reaction liquids (`vitriol`, `moonwater`, `vermilion`):** Keep them in a tiny KubeJS file beside `quicksilver` (recommended so the mod stays a pure gas engine), or move them into the mod?

**Gas & gaslogging design calls unlocked by this move:**
7. **Permeable vs. Gasloggable hosts:** Should blocks currently in `#faetouched:gas_permeable` (leaves, fences, chains, iron bars, glass panes, scaffolding) now **hold/settle gas inside them** (gasloggable), **keep passing gas straight through** (permeable), or **split by group** (e.g., fences, bars, chains, scaffolding, crop sticks hold gas; glass panes leak through; leaves hold or slow gas)?
8. **AgriCraft gas crop requirements:** Prefer a dedicated optional **AgriCraft `gas_condition`** (0 `getFluidState` mixins, CO2 never hurts ordinary crops, full Journal/Jade/EMI support — pending M0 check), or **`expose_fluid`** (uses AgriCraft's built-in `fluid_condition`, withering ordinary crops in non-matching gases)?
9. **Gas Vent UI:** Now that Create Engineer's Goggles + Jade show the vent's tank, RPM, and release rate, do you still want right-clicking the vent to open a read-only GUI screen, or is Goggles/Jade + action-bar click reading cleaner? *(Collector keeps its 1-slot filter + live tank gauge screen.)*
10. **Pistons & settling inside hosts:** Confirm defaults: (a) pistons **release** logged gas in place rather than carrying it; (b) settling condensate inside a host waterlogs vanilla waterloggable hosts (`waterlogged=true`) and otherwise **spills nearby or stays condensate** (never breaking the host); (c) logged glimmermist emits no extra light inside a host (keeps 0 ScalableLux mixins; open-air glimmermist keeps light=7).
11. **Existing open gas design calls worth settling during the port** (from [gases.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/knowledge/systems/gases.md) & [quest-gases.md](file:///C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/knowledge/proposals/quest-gases.md)):
    - Cap Create open-pipe buffered remainder (e.g., `1000 mB` backpressure cap per open end)?
    - Allow the four fluid condensates (`moonwater`, `vitriol`, `vermilion`, `quicksilver`) to settle in the Nether via an `allow_ultrawarm` flag on `settles`?
    - Should equipping the Beaked Mask clear existing masked effects immediately or keep blocking new ones only?
    - Keep `R20` rolling on both argent & reek updates, and keep `R8` / `R39` as block results?

---

## Summary for the Author

- **Recommended Architecture:** **Hybrid (Option A)** — keep layered `GasCloudBlock`s in open air (native Sodium + Iris rendering, native ScalableLux lighting for glimmermist, proper `skipRendering` fixing the coincident-face grid, full world/command compatibility) paired with a **sparse NeoForge chunk attachment (`GasChunkData`)** for gaslogged hosts, unified behind one `GasCellAccessor` so the simulation, reactions, fans, collectors, vents, sensors, and lamp treat air clouds and logged hosts identically. Queue & settle state persist per chunk (no 68 s post-restart wake stall; `ChunkEvent.Load` replaces periodic fan chunk scans).
- **How Gaslogging Works:** Gas-only `(gasId, layers 1..8)` stored per non-empty section with copy-on-write snapshots (safe for C2ME & Sodium workers), custom coalesced chunk/delta sync packets, NeoForge `AddSectionGeometryEvent` translucent rendering with air<->host face culling, `LevelChunk.setBlockState` `@At("RETURN")` (**1 mixin**) for host break/replace/waterlog/absorption, `PistonEvent` for pistons, `EntityTickEvent.Post` (chunk-flag-gated) for logged gas effects, and an optional native AgriCraft `gas_condition` (avoiding `LevelChunk.getFluidState` / Lithium conflicts and avoiding killing ordinary crops in CO2).
- **MVP Scope:** **M0** (1-session compatibility spike in the full pack: Sodium+Iris, Lithium, C2ME, cross-namespace/aliases, AgriCraft) -> **M1** (full parity replacement of all KubeJS gas scripts + MBD2 kinetic gas vent -> native Create kinetic `GasVentBlock` + native `GasCollectorBlock` GUI + datapack JSON + JUnit parity port of all ~705 stub checks + GameTests) -> **M2** (gaslogging + Jade) -> **M3** (KubeJS plugin, EMI categories, AgriCraft compat).
- **Migration Path:** Build & test in a separate repository while Faetouched keeps running on KubeJS; switch over in one atomic commit keeping all 17 `faetouched:` gas/cloud IDs via startup manifest and remapping machine/item IDs via NeoForge `DeferredRegister.addAlias` + transparent BlockEntity/Item NBT migration; keep `vitriol`/`moonwater`/`vermilion` and recipes in tiny KubeJS scripts.
- **Top Risks:** (1) Translucent `AddSectionGeometryEvent` under Iris 1.8.14-beta.1 + Sodium 0.8.14-beta.2; (2) C2ME off-thread attachment serialization; (3) Lithium `getFluidState` overwrite (eliminated if using AgriCraft `gas_condition` instead of `expose_fluid`); (4) AgriCraft `LETHAL` response on ordinary crops if gas exposes `FluidState`; (5) separate Java mod maintenance.

---

## Run notes

### Could not read or confirm (flagged `[unverified]` in the plan; verify in M0)
- `node tools/jar.js class` is disallowed in this read-only delegated run, so class bytecode could not be disassembled directly. Specifically unconfirmed by bytecode inspection:
  - Exact method signatures / codec registration points inside `com.agricraft.agricraft.api.requirement.AgriGrowthConditionRegistry` and `AgriRequirement` for adding a custom `gas_condition`.
  - Exact interaction of Iris's `MixinChunkMeshBuildTask` with Sodium's `NeoForgeLevelRenderHooks` (`AddSectionGeometryEvent`) for translucent buffers and shader packs.
  - Whether C2ME's `MixinChunkSerializer` runs NeoForge chunk attachment `Codec` serialization off-thread (snapshotting handles it either way).
  - Exact NeoForge 21.1.265 `RegisterEvent` logging/warnings when registering cross-namespace `faetouched:` fluids/blocks from a differently named mod ID.
  - Exact `FluidType.Properties` builder method names (`canSwim`, `canDrown`, `motionScale`, `canExtinguish`), exact `LevelRenderer` section-dirty method signature, exact `RenderLevelStageEvent.Stage` enum constant name, and Vanilla 1.21.1 `Explosion.explode` air-cell inclusion.
- Note on workspace state: `git status --short` showed pre-existing uncommitted edits across knowledge, config, mod index, and dump files from other sessions; nothing was modified by this run.

### Problems hit during this run
1. **Guard refusal on regex alternation (`|`):** The first batch of 10 `node tools/jar.js list|grep` commands included `|` inside the regex argument and was denied by `tools/agy-guard.js` (`shell metacharacters ... are not allowed in a delegated run`). **Cause:** `|` is treated as a shell metacharacter by the read-only guard. **What I did instead:** Split the checks into single-pattern `node tools/jar.js list|read|grep` calls with no shell metacharacters, all of which succeeded.
2. **Jar filename prefix mismatch for EMI:** `node tools/jar.js list emi-1.21.1 EmiEntrypoint` exited 1 (`no jar ... starts with "emi-1.21.1"`). **Cause:** The installed jar is named `emi-1.1.24+1.21.1+neoforge.jar`. **What I did instead:** Queried `emi-1.1.24` in the same batch, which succeeded (exit 0).
