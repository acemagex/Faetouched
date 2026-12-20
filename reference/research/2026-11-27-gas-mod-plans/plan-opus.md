# Gas mod with gaslogging: plan (Opus, draft 1, 2026-11-26)

A plan only. Nothing is built, nothing in the pack changed, no repository was created. Working name in this document: **the gas mod** (name, ID, repository and licence are open questions, section 10).

Marks: **[checked]** = read this session in an installed jar, the pack's files or the NeoForge jars; **[prior]** = checked by the dropped block-logging plan (`.claude/handoffs/gas-plan-context/blocklogging-mod-plan.md`), not re-read here; **[unverified]** = my belief, to be settled in the spike (M0) or during the build.

Sources read: `knowledge/systems/gases.md` (Goal through Numbers, Open questions skimmed), both gas scripts by section (`startup_scripts/faetouched_gases.js` tables and registrations, `server_scripts/faetouched_gases.js` cell helpers, queue, wakes, tick, explosion hook, function index), `.claude/rules/kubejs.md`, the two context files, `reference/modlist.csv`, `prototypes/gases/` (layout and sizes).

---

## 0. Summary

- **Recommended architecture: "blocks for open gas, a sparse layer for logged gas, one grid for the simulation".** Open gas stays what it is today, the layered cloud blocks `faetouched:<gas>_cloud[layers=1..8]`, now registered by the mod with the same IDs. Gas inside host blocks lives in a sparse per-chunk **gas layer** (a NeoForge chunk data attachment). The simulation never sees two stores: it reads and writes cells through one `GasGrid` interface whose cell can be air, a cloud, a host with room (empty or holding gas), a pass-through block, or solid.
- **Why not move all gas into the layer:** it would throw away what the blocks give for free and reliably (vanilla meshing and Sodium's fast path for big clouds, block light for glimmermist, explosions listing the cells, `entityInside`, the cell being visible to other mods such as AgriCraft's `block_conditions`, save, sync), and put the riskiest new code (custom rendering under Sodium and Iris) under the largest volume of gas. With the hybrid, that new code carries only the sparse logged cells. The `GasGrid` boundary keeps the all-layer option open if spark ever shows block writes dominating.
- **Gaslogging:** data-driven host rules give a block (ID or tag) a mode: `pass` (today's permeable behaviour, gas skips runs of it) or `hold` with a capacity (gas sits inside, up to 8 layers, moves cell to cell like in air). Logged gas renders with the same cloud models inside the host (via NeoForge's `AddSectionGeometryEvent`), affects entities, reacts (including with its own host: carbon dioxide in crop sticks can fertilize the crop it sits in), is read by collectors, sensors, lamps and fans, and is released as a cloud block when the host goes.
- **Data-driven definitions:** registry-bound facts (which gases exist, their IDs, light, direction for models) are declared at startup (a config file, the KubeJS startup event, or Java); everything else (density, interval, ceiling, drift, effects, settling, reactions, intakes, sensors, gear, hosts, transforms) is datapack JSON with codecs, reloadable by `/reload`, validated per entry with clear messages. A KubeJS plugin gives startup registration, server-side modification events, custom conditions, and a `Gas` binding designed around the Rhino pitfalls the pack has hit.
- **Machines:** the collector, filters, mask and lamp become Java blocks and items with the same IDs; the vent becomes a Java Create kinetic block (dropping its Multiblocked2 machine); fans and nozzles keep using Create's own blocks through Create's public fields; open pipe ends use Create 6's `OpenPipeEffectHandler.REGISTRY` [checked]. Tank screens become real menus (most of today's screen workarounds disappear). Jade and EMI plugins.
- **Mixins: none planned for M1 and M2.** Every behaviour uses blocks the mod owns, NeoForge events, or Create's API. One optional mixin is described for M3 (exposing logged gas as a fluid to `Level.getFluidState`, only if the author wants AgriCraft's `fluid_condition` to see logged gas), with its risk against Lithium.
- **Migration without a gap:** step 1 moves only registration into Java (same IDs, same models) while the KubeJS simulation keeps running against the Java blocks; step 2 adds the Java engine behind a switch so both engines run on the same world and test rig for A/B comparison; then the KubeJS code is deleted piece by piece. No data fixer is needed except for the vent's tank (MBD2's block entity data).
- **MVP (M1):** the parity port, about 9,000 to 11,000 lines of Java with tests, roughly 10 to 15 working sessions with review. **M2:** gaslogging, about 3,000 to 4,000 more lines, 5 to 8 sessions. **M3:** extensions, each optional.
- **Top risks:** parity drift in a 4,300-line rule set (handled by porting the stub cases and A/B runs), custom rendering of logged gas under Sodium 0.8 beta and Iris, chunk save ordering for the persisted queue under C2ME, and the maintenance of a real Java mod in a pack that so far has none.

---

## 1. Architecture

### 1.1 Where gas lives: the options

| | A. Cloud blocks only (today, in Java) | B. Gas layer only (no blocks) | **C. Hybrid (recommended)**: blocks for open gas, layer for logged gas | D. Cloud blocks + logged gas in block entities |
|---|---|---|---|---|
| Gaslogging | impossible (can't add a property to other mods' blocks; gases.md "Settling inside a block") | natural: a host cell is a cell | yes, through the layer | no: a host can't get a block entity |
| Rendering of big clouds | vanilla/Sodium meshing, fast, proven | custom geometry through `AddSectionGeometryEvent` for every cell; under Sodium that goes through its fallback path [prior], cost for big clouds unknown | open gas as today; custom geometry only for sparse logged cells | - |
| Light (glimmermist 7) | block light, free | needs a light-engine mixin (ScalableLux replaces the engine) or an emissive look with no real light | open gas: free; logged glimmermist: no light (or M3) | - |
| Entities | `entityInside`, free | own per-entity scan | open: free; logged: own scan over flagged chunks only | - |
| Explosions | cells are in the blast's block list; chain priming as today | cells are air, so vanilla never lists them: own sphere scan per explosion | open: as today; logged: hosts are non-air, so they are listed | - |
| Other mods see the gas | as a block (AgriCraft `block_conditions`, observers, Jade with a ray hook, `/setblock`, KubeJS) | not at all (air) | open gas: as today | - |
| Write cost | `setBlock`: section write, heightmaps, light check when light properties differ, neighbour and shape updates (flag 3), section packet, client remesh | map write + own delta packet + client remesh | as A for open gas, as B for logged | - |
| Save size | palette entries, tiny | sparse map, tiny | both, tiny | - |
| Migration | none (same IDs) | every cloud in every world converted | none for open gas | - |
| Two stores in the simulation | no | no | hidden behind `GasGrid` | - |

**B's real attraction** is that every cell is the same and writes are cheap. Its real costs are the ones in the table: light, other mods' view of gas, explosions, and a custom renderer carrying every cloud, plus a world conversion. The write-cost difference matters less than it looks: the simulation is capped per tick, and a Java `setBlock` costs on the order of microseconds [unverified: to be measured in M0], so 500 writes a tick is around a millisecond.

**C keeps the door open**: if spark later shows block writes dominating, open gas can move into the layer behind the same `GasGrid` interface without touching the rules.

### 1.2 The cell model (`GasGrid`)

One interface, used by every rule:

```java
interface GasGrid {
    long   read(BlockPos pos);          // packed cell: kind | gas index | layers | capacity
    boolean write(BlockPos pos, int gas, int layers, long had);   // target-first writes, returns success
    boolean swap(BlockPos p, long cp, BlockPos q, long cq);
}
```

Cell kinds: `AIR`, `CLOUD(gas, layers)` (cap 8), `HOST(cap, gas?, layers)` (a holding host, empty or with gas), `PASS` (pass-through block, today's permeable), `SOLID` (anything else, outside the build height, or a chunk that doesn't tick: as today, `gasCell` in `server_scripts/faetouched_gases.js:774`). `room(cell, gas) = cap - layers` when the cell is air, empty, or holds the same gas; otherwise none. That one change makes logged gas fit every existing rule (straight move, drift split, diagonal, spread, flow search, pressure, swap) without special cases; only `PASS` keeps today's run logic (`gasBeyond`, line 798).

The level-backed implementation reads the block state first (one `getBlockState`), maps it through a per-state table built at reload (cloud state -> gas and layers; host state -> rule; pass state; else solid), and only for holding hosts looks into the gas layer (a cached per-chunk object, section 2.2). Reads of plain blocks never touch the layer.

### 1.3 The simulation in Java

The behaviour is gases.md's, rule for rule. What changes is the machinery around it:

| Today (KubeJS) | In the gas mod |
|---|---|
| A `TreeMap<due, ArrayDeque<pos>>` plus a `HashSet` per dimension, on `global` (`gasQueue`, line 880) | Per `ServerLevel`, a **bucketed timing wheel** of 64 slots for near due times (every interval, the 10-tick retry and the 20-tick settle fit) and an overflow `TreeMap` for later ones; positions as `long` (`BlockPos.asLong`), fastutil `LongLinkedOpenHashSet` per slot; a `Long2LongOpenHashMap` pos -> due. Keeps today's rule that a queued position keeps its earlier place (`gasEnqueue`, line 892; the lessons file has a test lesson that depends on it) |
| 64 updates per tick, all dimensions, rotating start | Same fairness, but the cap becomes a **count cap and a time budget** (config, default 2 ms a tick, measured with `System.nanoTime` every 16 updates), with the 64 kept as the default count until spark says otherwise. An optional MSPT guard halves the budget while the server runs behind |
| Queue not saved; random ticks rebuild it | **Saved per chunk** (section 1.4); random ticks on cloud blocks kept as the backstop |
| Wakes from KubeJS `BlockEvents.broken/placed` (players only; `/setblock` waits for a random tick, gases.md "Test command") | The cloud block's own `neighborChanged` and `onPlace`/`onRemove` wake the gas, so any block change that notifies neighbours wakes it (commands, pistons, other mods). The engine's own writes set a guard so a move doesn't wake its whole neighbourhood through vanilla's updates; wake rule E stays explicit as today. Non-cloud neighbours: NeoForge's `BlockEvent.NeighborNotifyEvent`, fired from `Level.updateNeighborsAt` [checked: `neoforge-21.1.265-client.jar` `Level`, `ServerLevel`] |
| Two loaded copies of the server script, `global` maps to share state, `ServerEvents.loaded` clearing | Gone: one Java instance per server, state per `ServerLevel`, cleared on `ServerStoppedEvent` |
| Rhino overload ambiguity, renamed vanilla methods (`getGameTime`, `getStringUUID`), `BlockState.equals` unavailable, `drain(int)` vs `drain(FluidStack)` (`.claude/rules/kubejs.md`) | Gone: plain Java against Mojang names |
| Cloud state codes from the block's possible states | A `Reference2IntMap<BlockState>` built once per reload |

**Threading: server thread only.** Every write is a world write, and NeoForge and the performance mods assume block changes happen on the server thread. C2ME parallelises chunk generation and IO, not block ticking. An off-thread planner was considered and rejected: it would need snapshots of a moving world for a gain that the per-tick budget already caps. Client code only renders.

**Chunk loading:** the engine never loads a chunk. A cell in a chunk that doesn't tick counts as solid (today's rule). Queue entries are indexed by chunk, so `ChunkEvent.Unload` removes that chunk's entries from the wheel in one pass (they stay in the chunk's saved data, 1.4), and `ChunkEvent.Load` puts them back [checked: both events exist in the universal jar; which thread fires `Load` for a full chunk under C2ME is unverified: if not the server thread, the handler only records the chunk and the next tick re-adds].

**Fans, nozzles and the airflow budget** run before the cell updates as today, under their own read budget. Fans are found by reading block entities of chunks as they load and on placement events, so the player-area scan (`gasFanScan`) goes away.

### 1.4 Saving the queue and timers

One attachment type per chunk, `<modid>:gas_chunk`, holding:
- the chunk's queued positions with due times relative to the game time at save,
- settle timers (`gasSettleMap`, today lost on restart, which is harmless but now free to keep),
- primed cells (explosion chain),
- the logged gas (section 2.2).

The attachment object is the live data; the scheduler indexes into it. NeoForge serializes attachments with the chunk [prior: `AttachmentType.Builder.serialize`]. Because C2ME has an async serialization mixin on `ChunkSerializer` [prior], serialization copies the data under a lock on the object (uncontended in practice) rather than reading it while the server thread writes. If M0 shows the attachment isn't serialized at the moments needed, the fallback is to rebuild on load: enqueue every cloud cell of the loaded chunk's sections that hold a cloud state (`PalettedContainer.maybeHas`), spread over several ticks. Random ticks stay either way.

---

## 2. Gaslogging

### 2.1 Hosts and modes

A **host rule** (datapack, section 3) names blocks by ID or tag and gives them a mode:

| Mode | Meaning | Today's equivalent |
|---|---|---|
| `pass` | gas skips any run of these blocks in one step (straight move, spread, swap, flow, pressure, wakes; diagonal treats them as solid; the 64-block cap) | `faetouched:gas_permeable` (leaves, fences, chains, panes, iron bars, scaffolding) |
| `hold` | the block is a cell with `capacity` (1 to 8 layers): gas moves in and out cell by cell like air, rests there, reacts there | new |

Further fields: `states` (only some states host: for example a trapdoor only when open, a crop stick only when it has no plant or only when it has one), `gases` (all, or a list or tag of gases), `render` (`model`, `none`, with an `inset`), `on_host_removed` (`release`, the default, or `destroy`), `settle` (whether a settling gas may turn into its fluid here: only if the host can take the fluid, see 2.5).

Both modes are kept because they behave differently and the author may want both: a leaf canopy that held gas would trap mass in every tree; one that passes it keeps today's look. Which blocks get which mode is a design call (section 10, question 9). For parity, M1 ships today's tag as `pass` and no `hold` hosts.

**Host states that already hold a fluid** (waterlogged fences): a waterlogged host takes no gas, and a host holding gas that becomes waterlogged releases it (the mod never takes over `waterlogged`).

### 2.2 Storage

Sparse, in the per-chunk attachment of 1.4: per section that has logged gas, a `Short2ShortOpenHashMap` from packed local position (12 bits) to `gas index << 4 | layers`. A chunk with none has no attachment value at all. About 4 to 8 bytes a logged cell in memory; in NBT an int array per section.

Simpler than the general logging plan's design because there is only one kind of content: no palette of block states, no fluid-or-block union, no per-entry behaviour flags. A cached reference on the server per loaded chunk (a `Long2ObjectMap` from chunk position, maintained on load and unload) makes a lookup one hash read, with no mixin field on `LevelChunk` (the general plan needed one because it hooked `getFluidState`, which entities call constantly; gas lookups happen only from the gas mod's own code).

### 2.3 How each part of the system treats logged gas

| Part | Behaviour |
|---|---|
| Simulation | through `GasGrid` (1.2): logged gas moves, drifts, spreads, swaps by density and is reached by pressure exactly like open gas; a cloud's straight move into a holding host fills it, then the next update moves on |
| Ceiling, failsafe | as for open gas |
| Reactions | the same rules, partners read around the cell. New partner position `host` (M3): a rule may name the host itself as partner (carbon dioxide logged in `agricraft:crop` sticks fertilizes that crop, R31 with `at: host`) |
| Settling | a full, still settling gas becomes its fluid only where the host can hold that fluid (`LiquidBlockContainer.canPlaceLiquid`: condensate in a waterloggable fence sets `waterlogged`); elsewhere it stays gas. Per host rule, default off |
| Entities | every 10 ticks per level, for chunks flagged as holding logged gas with effects, living entities whose bounding box overlaps a logged cell get the gas's effects through the same code path as `entityInside` (masks and the scald's timer included) |
| Explosions | hosts are non-air, so they are in the blast's list: logged ignitable gas is primed like open gas; if the blast destroys the host, the gas is released first (into the emptied cell), then primed |
| Collector, intake | the collector draws from neighbouring cells through `GasGrid`, so logged neighbours count |
| Sensors, lamp | read through `GasGrid` |
| Fans, nozzles | a straight current or a nozzle region crosses holding hosts as cells, `pass` hosts as today (solid for nozzles) |
| Filters | the ray passes `pass` hosts and stops at a holding host, taking its gas if any |
| Tank screen, Jade | Jade shows a "Gas: Steam, 3 layers" line on a host holding gas (section 4.5) |
| Light | logged glimmermist gives no block light (host blocks decide their light; adding it needs a light-engine mixin, refused for M1 and M2) |

### 2.4 When the host changes

| Cause | What happens | How it's detected |
|---|---|---|
| Player breaks the host | gas released into the emptied cell as a cloud block of the same gas and layers (spilling by `gasAdd` if the cell can't take it all) | `BlockEvent.BreakEvent`, then a check at end of tick |
| Explosion | released, then primed if ignitable (2.3) | `ExplosionEvent.Detonate` [checked], list mutable |
| `/setblock`, `/fill`, most mods' `setBlock` with neighbour updates | released if the new block isn't a host for it; kept if it is | `NeighborNotifyEvent` [checked] |
| Pistons | M2: released as the host leaves (the piston's moving block replaces it). M3: carried with the host through `PistonEvent.Pre/Post` | `PistonEvent` [prior] |
| Create contraption assembly | released and left behind [unverified: Create's assembly writes with flags that may skip neighbour updates, in which case the lazy check below catches it] | lazy check |
| A mod's flag-2 write (no neighbour update) | caught lazily | lazy check |
| Player places a holding host into a cloud | the cloud's layers become the host's logged gas (up to capacity, the rest spills) | `BlockEvent.EntityPlaceEvent`, whose snapshot holds the replaced cloud state |
| Player places a non-host block into a cloud | parity: the gas is destroyed (replaceable clouds, the author's call 2026-11-20). Option for the author: displace it by `gasAdd` instead | `EntityPlaceEvent` |

**The lazy check** replaces the general plan's `LevelChunk.setBlockState` mixin: every read of a logged cell checks that the block there is still a valid host (one state lookup; the read happens anyway), the client renderer does the same before drawing, entity effects do too, and a slow sweep validates a few hundred logged entries a tick round robin. A stale entry therefore can't render, harm or react; at worst its release is delayed until something reads it. If M2 testing shows that delay matters, the mixin (inject at return of `LevelChunk.setBlockState`, one field read when a chunk has no logged gas) is the fallback, priced in section 7.

### 2.5 Rendering

- Client keeps a mirror of the logged entries per section, filled by a full chunk payload on `ChunkWatchEvent.Sent` and per-tick delta payloads (vanilla state IDs are not needed: gas index and layers fit in a short) [prior: the events exist]. Not NeoForge's attachment sync, which resends whole values [prior].
- An `AddSectionGeometryEvent` renderer per section with logged gas draws each entry's cloud model (the same `gas_layer_up_n`/`gas_layer_down_n` models) through a small `BlockAndTintGetter` view that answers with the cloud state at that position, so tinting works, into the translucent buffer, inset slightly (default 0.002 of a block) so faces in the host's planes don't z-fight [prior: event and its `SectionRenderingContext` checked; Sodium 0.8.14 calls it].
- Unverified: Iris with a shader pack, and Sodium's translucent sorting of event geometry. Both are M0 items. Fallback if shader packs mis-render it: `render: none` per host rule, and particles.

The cloud block itself also improves in Java: `skipRendering` can compare layers (cull a side face only toward a same-gas neighbour at least as tall, a top or bottom face only toward a full one), which removes the faint grid gases.md accepted as KubeJS's trade-off ("Side faces"). Sodium consults `skipRendering` [prior via gases.md, `BlockOcclusionCache.shouldDrawSide`].

### 2.6 How logged gas looks to other mods, AgriCraft first

AgriCraft 4.0.30's growth conditions are a fixed set with a private registry constructor: no mod can add a condition type [checked: `AgriGrowthConditionRegistry` members]. Two of its conditions can see gas:

| Route | Works with | Cost |
|---|---|---|
| `block_conditions` (block two below the crop) | open gas: a `faetouched:<gas>_cloud` (optionally `layers=8`) under the soil, as today | none: works now, and option C keeps it working |
| `fluid_condition` (reads `Level.getFluidState` at the crop) | logged gas, only if the mod exposes logged gas as a fluid state | the M3 mixin (section 7). It also means any **ordinary** crop in logged gas reads a non-matching fluid, which AgriCraft treats as LETHAL (context file, "Facts"); so exposure is per host rule and off by default |
| The gas mod's own reaction with `at: host` | logged gas fertilizing or harming the crop it sits in, through AgriCraft's public growth calls | M3, no mixin; invisible to AgriCraft's tooltips and EMI pages unless the gas mod's EMI plugin shows it |

AgriCraft's own extra-fluid property (the context file's option A) isn't needed any more and its state-count cost (816 x (N+1)) disappears.

Other mods see a host as the host, always: `Level.getBlockState` is never changed.

---

## 3. Data-driven definitions

### 3.1 Two layers: what needs a restart and what doesn't

Blocks, fluids and items must exist when the registries freeze, before any datapack loads. So:

**Startup declarations** (restart needed), from any of three equal sources:
1. a file per gas in `config/<modid>/gases/` (`{ "id": "faetouched:steam", "direction": "rising", "light": 0, "fluid_texture": "thin", "temperature": 373 }`),
2. a KubeJS startup event (`GasEvents.registry(e => e.create('faetouched:steam').rising().temperature(373))`),
3. Java (`GasRegistration` API) for other mods.

Each declared gas gets its fluid (`<id>`, no block, no bucket), its cloud block (`<id>_cloud`) and its blockstate. The mod ships the shared up and down models and generates each gas's blockstate from its direction in a built-in resource pack, so a new gas needs no resource files; a resource pack overrides it (the condensates' water and fluid looks, gases.md "Look"). Registering under the pack's own namespace keeps every ID: a NeoForge mod may register entries in any namespace, as KubeJS does for `faetouched:` today (`faetouched` is not a mod ID in `reference/modlist.csv` [checked]).

**Datapack definitions** (reloadable by `/reload`), under `data/<namespace>/<modid>/`:

| Folder | One file per | Replaces |
|---|---|---|
| `gas/` | gas behaviour: `density`, `interval`, `ceiling` (`"top"`, a Y, per-dimension overrides), `drift`, `effects` (mob effects, damage), `settles` (`into`, `after`, `in_ultrawarm`), `tint` | `GAS_TABLE`, `GAS_RISING_CEILINGS` |
| `reaction/` | rule (fields as gases.md "Reactions": `gas`, `with`, `min_layers`, `chance`, `consume`, `consume_other`, `result`, `effects`, `skip_ultrawarm`, `when_full`, `vibration`, `priority`) | `GAS_REACTIONS` |
| `intake/` | intake (`gas`, `block`, `every`, `conditions`) | `GAS_INTAKES` |
| `sensor/` | sensor entry (block, gases, faces, `min_layers`, `min_faces`, `spend`, `every`, `property`) | `GAS_SENSORS` (empty today) |
| `gear/` | mask (`item`, `protects`) or detector (`item`, `signals`) | `GAS_MASKS`, `GAS_DETECTORS` |
| `host/` | host rule (2.1) | `faetouched:gas_permeable`, new hold hosts |
| `block_transform/` | a mapping list (sources to plain forms, skipping block entities) used by a reaction effect | `GAS_BLEACH` |

Tags stay tags: `#faetouched:gases` (fluids), `#faetouched:sky_shade`, the open-flame and cold-iron lists become block tags the reactions name (`#faetouched:open_flame`, `#faetouched:cold_iron`), so a pack dev extends them in one line. Today `sky_shade` is built by a KubeJS tag script with a pre-event subtlety (gases.md "Conditions"); as a plain datapack tag it needs none.

**Why a reload listener, not datapack registries:** NeoForge's data pack registries load only when a world opens; `/reload` doesn't refresh them [unverified for 21.1.265, but the vanilla design]. Today's workflow changes numbers with `/reload`, so the mod uses a `SimpleJsonResourceReloadListener` per folder (`AddReloadListenerEvent`) and syncs what the client needs (EMI pages, Jade names, tints) on `OnDatapackSyncEvent` [checked: both events in the universal jar].

**Pass and hold together:** a block has at most one host rule (the highest `priority` wins, then an ID over a tag; the loser is reported). A `pass` run ends at the first block that isn't `pass`, so a holding host inside a canopy is a cell the run stops at, exactly as air would be.

**Extensible types:** partner kinds (`gas`, `block`, `fluid`, `condition`, later `host`), result kinds (`gas`, `fluid`, `block`, `state`, `tick`), effect kinds (`explode`, `particles`, `transform`, `vibration`, `sound`) and conditions (`always`, `ultrawarm`, `day`, `sky`, `storm`, `warm`, `snowy`) are dispatch codecs over small Java registries, so another mod or a KubeJS script adds a kind without touching the mod.

### 3.2 Validation and reload behaviour

- Each file is decoded alone; a bad file or entry is dropped with one line naming the file, the field path and why (`reaction/faetouched/acid_mist.json: with[1]: unknown gas faetouched:stem`), never the whole folder. The rules gases.md lists as warnings today (bad drift, ceiling, vibration, block results that leave layers, conditions that don't exist, partners with no kind) become decode errors with the same meaning.
- A summary line per reload (`gases: 17, reactions: 40 (0 dropped), hosts: 2 ...`), and ops get a chat line when anything was dropped. `/gas validate` repeats the report.
- A gas declared at startup with no datapack definition is inert (it exists, never moves) and reported; a datapack definition for a gas never declared is reported and dropped.
- A reload swaps the compiled tables between ticks; queued cells stay queued; logged gas whose host rule disappeared stays in place and is only released when its cell is next read and no rule allows it (a reload never silently deletes world content).

### 3.3 Today's tables, mapped

The JS tables convert mechanically (a one-off Node script in the pack repo, reviewed, run once, then deleted or kept as a tool): keys `steam` become IDs `faetouched:steam`, camelCase fields become snake_case, `with` arrays stay arrays, `GAS_OPEN_FLAME` becomes the tag `#faetouched:open_flame` plus the lit-state filter. Table order matters today (rules are tried in order per gas); the JSON gets an explicit `priority` per rule, filled from today's order, so file names don't decide behaviour.

### 3.4 KubeJS integration

A plugin inside the mod, loaded only when KubeJS is present, using KubeJS 2101.7's `KubeJSPlugin` hooks (`registerEvents`, `registerBindings`, `registerBuilderTypes`, `registerRecipeSchemas` exist [checked: `dev.latvian.mods.kubejs.plugin.KubeJSPlugin`]):

- **Startup**: `GasEvents.registry` (declare gases, 3.1).
- **Server**: `GasEvents.modify` runs after the datapack definitions load, to add or change gases, reactions, intakes, hosts in script (the same objects the JSON decodes to); `GasEvents.conditions` registers custom conditions (`e.register('faetouched:full_moon', ctx => ctx.level.getMoonPhase() == 0)`).
- **Events during play**: `GasEvents.reacted` (rule, cell, partner), `GasEvents.settled`, `GasEvents.released` (a host lost its gas), `GasEvents.entityInside` (cancellable: custom protection).
- **Binding** `Gas`: `Gas.add(level, pos, 'faetouched:steam', layers)` (returns layers not placed), `Gas.get(level, pos)` (an object with `gas`, `layers`, `logged`), `Gas.take(level, pos, layers)`, `Gas.sense(level, pos, spec)`, `Gas.tank(blockEntity)`. **Designed for Rhino**: each method has one signature, takes IDs as strings and counts as ints, and no parameter is a type KubeJS wraps (the lessons file records Rhino binding `drain(125, ...)` to the `FluidStack` overload and `isEquipped(fn)` to `isEquipped(Item)`).
- **Recipes**: if the vent or collector gain recipe types later, KubeJS recipe schemas come with them.
- The pack's profession machines (MBD2 or KubeJS) read gas through `Gas.sense` from their own ticks, as `gasSense` is meant to be used today.

---

## 4. Machines and items

### 4.1 What becomes what

| Thing | Today | In the gas mod | Notes |
|---|---|---|---|
| Cloud blocks | KubeJS blocks, structure-void properties copied for `replaceable` | Java `GasCloudBlock`, one per gas, real `replaceable()`, `pushReaction(DESTROY)`, empty shapes, no item, light from the declaration | same IDs and `layers` states: worlds load unchanged |
| Gas fluids | KubeJS `thin` fluids | Java `BaseFlowingFluid`-free fluids with a `FluidType` (density, temperature), no block, no bucket | same IDs; KubeJS's thin textures replaced by the mod's own greyscale textures, tinted (placeholder art, the author's to replace) |
| Collector | KubeJS block entity, tank and filter slot | Java block + block entity + menu: 4000 mB tank, filter slot, the NeoForge fluid capability on all sides and the null side | same ID; block entity NBT differs, so a collector's tank empties once at migration unless a small reader converts KubeJS's attachment NBT (cheap: both are ours; recommended) |
| Filters | KubeJS items with custom data | Java items, the gas in a data component | same IDs; old filters' `faetouched_gas` custom data read once and converted |
| Mask, lamp | KubeJS items | Java items; the mask is a real head-slot wearable (the author found it couldn't be worn as a helmet: gases.md Open questions) and a Curios head item; the lamp switches its model by an item property instead of custom model data | same IDs |
| Vent | MBD2 kinetic machine (`mbd2/machines/gas_vent.json`) | Java Create kinetic block (`KineticBlock` + `KineticBlockEntity` [checked: classes in Create 6.0.10]), modelled on Create's mechanical pump: shaft through front and back, 4 su per RPM, a tank on the four other faces | same ID; MBD2's `.cm` file and its spec are deleted; vent tank contents lost once unless converted (MBD2's trait NBT layout: [unverified]); MBD2's state property names mapped to the new block's facing in M0 |
| Fans, nozzles | Create blocks read through `EncasedFanBlockEntity.airCurrent` | unchanged blocks, same reads, now in Java with Create as a compile dependency [checked: `AirCurrent`, `EncasedFanBlockEntity` in Create 6.0.10] | found on chunk load and placement, no area scan |
| Open pipe ends | `CreateEvents.pipeFluidEffect` | `OpenPipeEffectHandler.REGISTRY.register(fluid, handler)` per gas fluid [checked: `register(K, V)`, `apply(Level, AABB, FluidStack)`] | same behaviour (count mB, place whole layers); the "no backpressure" open question stays the author's |
| Tank screens | KubeJS inventory screen, title as the reading, orphan sweeps, click guards | real menus with a tank gauge that updates; vanilla's `stillValid` closes them on distance or removal | `gasViewOrphans`, the off-hand guards and the item-use guard are no longer needed |
| `/gas` and `/gas debug` | KubeJS commands, rig builder (about 1,200 lines) | `/gas add|get|take|validate|stats` in Java; the rig builder stays a KubeJS tool on the `Gas` binding during migration, then becomes GameTest structures | the rig is pack-specific; the mod's tests don't need it |
| Recipes | KubeJS recipe event | stay in the pack (KubeJS or datapack JSON), unchanged IDs | the mod ships no recipes, or optional defaults |

### 4.2 Create integration

Create is a hard dependency of the vent and the fan and nozzle code, but should be optional for the mod as a whole (the core, logging and data work without it) if the mod is meant for other packs: a `compat/create` package loaded only when Create is present. Create 6's API classes used are public and documented as API (`com.simibubi.create.api...`); fan internals (`airCurrent`, `getSpeed`) are public fields and methods but not API, so they are read in one adapter class, the first place to check on a Create update.

Optional later: a Ponder scene for the vent; the gases as Create fan processing types (bulk "haunting"-like processing by blowing gas through items) if the author wants it.

### 4.3 Jade and EMI

- **Jade** (15.10.6): clouds have an empty outline, so Jade never targets them. A ray callback (`IWailaClientRegistration.addRayTraceCallback(int, JadeRayTraceCallback)` [checked: Jade 15.10.6]) that passes through air and returns the first gas cell (or host with gas) lets Jade show "Steam, 4 layers (500 mB)". Tanks of the collector and vent show through Jade's fluid provider as today.
- **EMI** (1.1.24): categories for reactions (gas + partner -> result, chance, conditions), intakes, settling (gas -> fluid), gear (mask protects; lamp signals). Data comes from the synced definitions, so `/reload` updates the pages on rejoin. This makes the rule set discoverable to players and pack devs alike.

---

## 5. Migration

### 5.1 IDs

Every ID stays: `faetouched:<gas>` fluids, `faetouched:<gas>_cloud` blocks, `faetouched:gas_collector`, `faetouched:gas_vent`, `faetouched:gas_filter`, `faetouched:gas_filter_imprinted`, `faetouched:beaked_mask`, `faetouched:safety_lamp`, the fluids `faetouched:vitriol`, `faetouched:moonwater`, `faetouched:vermilion` (these are reaction products; they could stay in KubeJS, but moving them keeps the gas mod's examples whole: an author call, default keep in KubeJS), and the tags. So worlds, recipes, quests, configs and the visualizer keep working with no fixer. If the author prefers the mod's own namespace (a public mod), NeoForge's `DeferredRegister.addAlias(from, to)` [checked] maps old world data; recipes, tags and quests would still need text edits.

### 5.2 Order of steps (the pack always has gases)

1. **M0 spike** (throwaway branch of the mod repo, not the pack): answers the unverified items that decide the plan (section 8).
2. **Registration moves.** The mod registers all gas fluids, clouds, collector, items with today's IDs and properties; the KubeJS startup script's registrations are deleted in the same pack commit; the startup script keeps creating the `global` maps the server script needs. Cloud random ticks call a tiny bridge (`GasBridge.inbox()`, a Java queue the server script drains through a binding) so the KubeJS engine runs unchanged against Java blocks. Entity effects move into Java now (they belong to the block). Test: the existing rig in game, the stub tests still pass (they fake the level).
3. **Java engine behind a switch.** A server config `engine = kubejs | java` (default kubejs); the server script's tick returns early when the binding says java. Both engines run on the same world and rig, switchable with a command, so behaviour is compared on identical setups (A/B).
4. **Pieces move to Java one at a time**, each its own pack commit with its KubeJS code deleted: core moves and density, permeable runs, pressure, drift, reactions (block results, conditions, vibrations, bleach), settling, explosions, collector and intake, open pipes, vent (MBD2 removed), fans and nozzles, sensors, mask and lamp, screens. The switch's default flips to java once the core parity tests pass.
5. **KubeJS gas code deleted**: the server script except the rig builder (kept on the binding), the startup tables (now JSON), the stub tests archived (their cases live in Java, 5.3).
6. **M2 gaslogging** lands on the finished Java engine; **M3** extensions after.

### 5.3 Parity testing

| Layer | What | Replaces |
|---|---|---|
| JUnit on a fake grid | the simulation core is written against `GasGrid` and a `GasRandom`, so the stub's 474 checks (`prototypes/gases/tests/sim-test5.js`, 6,011 lines) port case by case to plain JVM tests that run in seconds: conservation, density order of all 17 gases and 136 pairs, permeable runs of 1 to 30, drift spread statistics, pressure levelling, settle at 20 not 19, every reaction's mass and products, multi-seed end-state scans | the Node stub |
| Mutation testing | PIT (pitest) on the core package, targeted by class, replacing the hand-written control mutants (`control-par.js`, about 45 min); run per area while iterating, in full before a release | the control |
| GameTests | NeoForge's GameTest framework (`RegisterGameTestsEvent`, `@GameTestHolder` [checked: classes exist]) in a dev server with Create: explosions and chains, pistons, `/setblock`, breaking hosts, open pipes, vent at speeds, fans and nozzles, collectors with filters, saving and reloading a chunk mid-simulation | in-game rig checks that can be automated |
| A/B in game | the step-3 switch on the KubeJS rig: the author watches both engines on the same chambers | the author's eye |
| Differential statistics | the same scenario in the Node stub and in JUnit, comparing distributions (drift spread at height, drain times, R20-vs-R11 outcome rates), not cells, since the random sequences differ | - |

---

## 6. Performance and reliability

**Budgets** (config, defaults to confirm with spark): cell updates 64 a tick and 2 ms; pressure 192 visits a tick; airflow 512 reads a tick; ignitions 2 a tick; logged-entry sweep 256 a tick; entity scan of logged gas every 10 ticks. A level with no gas costs one empty-wheel check a tick; a chunk with no logged gas costs nothing.

**Profiling plan** (spark 1.10.124 is installed [checked]): fixed scenarios in a test world, each profiled for 5 minutes with `/spark profiler --only-ticks-over 40` and once without the filter:
1. a vent at 256 RPM releasing steam for 10 minutes (plume growth, drift splits);
2. a 10,000-cell carbon dioxide lake settling, then walked away from and back to (chunk unload and reload with a saved queue);
3. a 2,000-cell hydrogen cloud lit at one end (the ignition chain under the cap);
4. 100 fans and 20 nozzles moving gas;
5. 5,000 logged cells in a leaf canopy set to `hold` (render and sync cost on the client too: Sodium's frame times with F3 and spark's client profiler);
6. four players in three dimensions, each with an active cloud (fairness).

**Worst cases and what bounds them:** a big leak is bounded by the update budget (gas moves more slowly, the server doesn't); the explosion chain by the ignition cap (vanilla's explosion cost dominates); a long permeable run by the 64-block cap; a client by remesh frequency, which follows block changes as today for open gas, and is batched per section per tick for logged gas.

**Multiplayer sync:** open gas through vanilla block updates (unchanged); logged gas through the mod's payloads (full on chunk watch, deltas per tick); definitions on login and reload. The mod is required on both sides (it registers blocks and items).

**Failure modes:**
- An exception in one cell's update is caught, logged once per rule or step with the position (rate-limited), and that cell leaves the queue; the tick goes on.
- A gas or rule removed between sessions: cloud blocks of a removed gas become air (vanilla's handling of missing blocks); logged entries of an unknown gas are dropped on load with a count per chunk.
- A slow tick: the time budget stops the pass; a watchdog warns ops once if the gas pass exceeded its budget for 200 ticks in a row.
- Corrupt attachment data: decode errors drop that chunk's gas data with one log line, never the chunk.
- Mod removed from a world: cloud blocks become air, logged gas is ignored (NeoForge leaves unknown attachment keys [unverified: does it keep or drop them]).

---

## 7. Mixins

**Planned for M1 and M2: none.** What would usually need one, and what is used instead:

| Need | Event or owned code instead |
|---|---|
| Wake gas on any neighbour change | the cloud block's own `neighborChanged`, `onPlace`, `onRemove`; `NeighborNotifyEvent` [checked] for non-cloud cells |
| Host replaced | events plus the lazy check (2.4) |
| Explosion chain | `ExplosionEvent.Detonate` [checked] |
| Rendering logged gas | `AddSectionGeometryEvent` [prior] |
| Pipes, fans | Create's registry and public fields |
| Saving | NeoForge attachments [prior] |
| Entity effects | the block's `entityInside`; a scan for logged gas |

**Optional, each behind its own config switch, only if wanted:**

| # | Milestone | Target | Why | Risk |
|---|---|---|---|---|
| 1 | M2 fallback | inject at return of `LevelChunk.setBlockState`, guarded by "this chunk has logged gas" | release logged gas at the exact tick its host goes, for writes that notify nobody | low: an inject at return, Lithium and ScalableLux inject there too [prior] |
| 2 | M3 | modify the return of `LevelChunk.getFluidState(int,int,int)` for positions whose host rule says `expose_fluid` | AgriCraft's `fluid_condition` (and anything else) sees logged gas as the gas fluid | medium: Lithium overwrites that method [prior]; entities would also see a fluid there (the gas `FluidType` must refuse swimming, pushing, drowning and fog), and ordinary AgriCraft crops in such hosts die (2.6). Off by default |
| 3 | refused | light emission of logged glimmermist | - | high: the light engine runs off-thread and ScalableLux replaces it |

---

## 8. Scope, milestones, tests

**M0, spike (1 to 2 sessions).** A throwaway mod in the full pack: (a) register one cloud block and fluid under `faetouched:` while KubeJS registers the rest (does NeoForge accept a second registrant of a namespace without complaint); (b) a chunk attachment saves and loads under C2ME, including at unload, and which thread fires `ChunkEvent.Load`; (c) `AddSectionGeometryEvent` geometry in the translucent layer under Sodium 0.8.14 and an Iris shader pack; (d) the cost of a Java `setBlock` of a cloud with flags 3 and 18 (to set the budget); (e) MBD2's vent state and NBT layout for the conversion. These answers can change the plan; nothing else starts before them.

**M1, parity port (10 to 15 sessions; about 6,000 to 7,000 lines of main code and 3,000 to 4,000 of tests).** Startup declarations (file, KubeJS, Java); datapack definitions with validation and reload; the engine (queue, saving, budgets, every rule in gases.md); clouds with layer-aware culling; reactions with all kinds; settling; explosions; collector, filters, intake; vent as a Create kinetic block; fans and nozzles; open pipes; mask, lamp; menus; sensors API; `/gas` commands; KubeJS plugin; Jade and EMI basics; JUnit port of the stub, GameTests, PIT. Done when: the switch defaults to java, every stub case passes in JUnit, the A/B rig shows no difference the author objects to, and the KubeJS gas code is gone.

**M2, gaslogging (5 to 8 sessions; about 2,500 to 3,500 lines with tests).** Host rules (`pass`, `hold`), the layer and its saving, `GasGrid` reads and writes, release and capture (2.4), the lazy check and sweep, client sync and rendering, entity effects, Jade line, GameTests for each case in 2.4. Done when: holding hosts behave like air cells in every rule's tests, no logged gas survives its host in any test, and the spark scenario 5 is within budget.

**M3, extensions, each only if wanted.** Reactions with the host as partner (`at: host`; crop sticks); pistons carrying logged gas; displacement instead of destruction when a block is placed into gas; the fluid view mixin for AgriCraft; Ponder scene; EMI pages for sensors; gases as Create fan processing; a Nether rule for the fluid condensates (gases.md's proposed R6 flag).

---

## 9. Risks

1. **Parity drift.** gases.md is long and precise, and many behaviours exist because a test or an in-game report forced them (wake rule E, the pressure search's direction rule, settle timing). Mitigation: port the stub's cases before porting the code they test, run the A/B switch, and keep gases.md as the specification, updating it only where the author decides a change.
2. **Rendering logged gas** under Sodium beta and Iris. Mitigation: M0 item (c), small volumes by design (hybrid), `render: none` fallback.
3. **Save ordering** of the per-chunk queue under C2ME. Mitigation: M0 item (b); random ticks and the load-scan fallback mean a wrong answer only costs a rebuild, never lost gas.
4. **A Java mod in a pack that has none.** Build tooling (ModDevGradle, Java 21), a repository, releases, and updates when NeoForge, Create or KubeJS change. Mitigation: no mixins, Create internals behind one adapter, the KubeJS plugin optional.
5. **Getting the jar into the pack.** Mod jars aren't in git (`minecraft/mods/*.jar`); Prism's `.index` metadata expects a Modrinth or CurseForge source. A private GitHub release plus a pack tool that fetches it, or an unlisted Modrinth project, or a git exception for this one jar: an author call.
6. **Scope creep.** Many improvements become cheap in Java (displacement, piston carrying, light). The milestones keep them out of M1.

---

## 10. Questions for the author

1. **Name and mod ID.** Candidates: *Vapours* (`vapours`), *Plume* (`plume`), *Fumework* (`fumework`), *Exhale* (`exhale`), or a pack core mod with the ID `faetouched`. Or yours.
2. **For this pack only, or reusable?** Pack-only allows hard-coding Create and the `faetouched:` namespace; reusable means optional integrations and the gases shipped as the pack's data, not the mod's. The plan is written for reusable with the pack's IDs kept.
3. **Repository**: where (for example `D:\Modding\<name>`, private GitHub `acemagex/<name>`), public or private? Nothing has been created.
4. **Licence**: yours to choose (MIT, LGPL-3.0, all rights reserved...), needed before any code is published.
5. **Distribution into the pack** (risk 5): a release fetched by a tool, an unlisted Modrinth project, or a committed jar?
6. **The vent**: as a Java Create kinetic block (recommended), or keep it in MBD2? And may vents and collectors lose their tank contents once at migration, or should the conversion be written?
7. **Placing a block into gas**: keep destroying the gas (today), or displace it into neighbouring cells?
8. **The three reaction-product fluids** (vitriol, moonwater, vermilion): stay in KubeJS, or move into the gas mod's data?
9. **Gaslogging design calls**: which blocks pass gas and which hold it (leaves and fences hold, or keep passing, or by block)? Capacity per host, or always 8? May condensate settle inside a waterloggable host as water?
10. **AgriCraft**: is "gas under the soil" (works today) plus "gas in the sticks reacts with the crop" (M3, no mixin) enough, or do you want AgriCraft's own fluid requirement to see logged gas (the M3 mixin, which also makes ordinary crops die in it)?
11. **Light from logged glimmermist**: accept none?
12. **Where to record this plan**: a Proposal concept in `knowledge/proposals/`, the mod's design document in its own repository, or both.
