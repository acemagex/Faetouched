# Where our stack hits its limits: trains, contraptions, Ore Excavation, MMR and a market intake (F8, 2026-11-11)

Research for B-012 (train-linked Ore Excavation outposts), B-011 (the market) and the factories system. Read on 2026-11-11 (UTC) from the installed jars (bytecode through `tools/jar.js` and `javap`) and from upstream source at the installed version, as named in each footnote. **Nothing here was run in game: every number that is not read straight from code or config is an estimate, and is labelled so.** This report changes no config.

## Versions

From `reference/modlist.csv` in this worktree. Minecraft 1.21.1, NeoForge 21.1.265.

| Mod | ID | Installed version |
|---|---|---|
| Create (trains are part of it) | `create` | 6.0.10 |
| Create Ore Excavation | `createoreexcavation` | 1.6.8 |
| Modular Machinery Reborn | `modular_machinery_reborn` | 3.0.25 |
| Modular Machinery Reborn Create | `mmrcreate` | 0.1.1 |
| Create: Power Loader | `create_power_loader` | 2.0.5-mc1.21.1 |
| KubeJS | `kubejs` | 2101.7.2-build.377 |
| Create: Numismatics | `numismatics` | 1.1.0+neoforge-mc1.21.1 |
| FTB Quests | `ftbquests` | 2101.1.38 |
| spark | `spark` | 1.10.124 |
| Chunky | `chunky` | 1.4.23 |

## Summary

1. **Trains are simulated everywhere, all the time.** Create moves every train along the track graph on every server tick whether or not its chunks are loaded; only the carriage *entity* (blocks, actors, passengers) comes and goes with chunk loading.[^grm][^carriage] The per-tick work grows with train count, and one part of it (the collision check) grows with the square of the trains on one network.[^train-collide]
2. **Create never loads a chunk itself.** The Create jar holds no chunk-ticket or force-load call.[^create-noload] What can force-load chunks in the pack is Create: Power Loader (its brass loader works on trains, stations and contraptions by default) and, if a pack machine ever uses it, MMR's chunkloader block.[^cpl-cfg][^mmr-chunk]
3. **An outpost only produces while its chunks are loaded.** Drills are ordinary ticking block entities.[^coe-be] So the real cost of a B-012 outpost is its forced chunks and everything ticking in them, not the vein.
4. **Ore Excavation veins are recipes placed like vanilla structures.** One vein at most per chunk; `spacing`, `separation` and `salt` in chunks; the biome test is one tag, checked at a single random 3D point of the chunk (so cave biomes count); a chunk's vein is fixed the first time anything asks for it.[^coe-gen][^coe-vein][^coe-data]
5. **MMR has three costs worth knowing:** every controller builds and loops 256 processor "cores" each tick; a formed structure is fully re-matched whenever a block changes at one of its positions; and its "ticks" settings are not all game ticks.[^mmr-proc][^mmr-mixin][^mmr-wsd]
6. **For the market, a small KubeJS block entity is the cleanest counter:** exact, one script call per sample, and the count has an obvious home. Create's own item counters are display-only, and Numismatics vendors trade by hand only.[^kjs-be][^display][^numis]
7. **spark can save a profile to a file:** `/spark profiler stop --save-to-file` writes `minecraft/config/spark/profile-<date>.sparkprofile`.[^spark-cmd][^spark-file]

## 1. What costs tick time at scale

### 1a. Create trains

**Where the work starts.** `CommonEvents#onServerWorldTick` (after each level tick) calls `Create.RAILWAYS.tick(level)`; `GlobalRailwayManager#tick` returns at once for every dimension except the overworld, so all trains in all dimensions are ticked once per server tick, from the overworld's tick.[^grm]

| Code path | What it does each tick |
|---|---|
| `GlobalRailwayManager#tick` | Clears every signal group's train list; ticks every edge point (signal, station, observer) of every track graph twice, before and after trains; ticks all trains; every 100 ticks rebuilds the departure-board data from all scheduled trains.[^grm] |
| `EdgePointStorage#tick` → `SignalBoundary#tick` | Per signal: recompute its state from its group; a cross signal also reads its chained signals.[^signal] |
| `Train#earlyTick` | Re-registers the train in each signal group it occupies or has reserved; checks track observers it stands on (scanning cargo only when the storage changed).[^train] |
| `Train#tick` | Marks the railway save data dirty; a mail transfer about once a second while at a station; schedule; navigation; then moves every carriage.[^train] |
| `Carriage#travel` → `TravellingPoint#travel` | Moves each wheel point (two per bogey) along graph edges, calling signal and turn listeners; then `Carriage#manageEntities`.[^carriage][^tp] |
| `Train#collideWithOtherTrains` → `Train#findCollidingTrain` | For **every** train on a graph, loops over **all other trains** on the same graph and compares positions; it skips a train early once it is further away than `maxAssemblyLength` blocks.[^train-collide] |

**Navigation and pathfinding.**

- `Navigation#tick` runs for each train that has a destination. Each tick it sends a "signal scout" point ahead along the planned path, up to `distanceToDestination + 50` blocks; the walk stops only when a listener says so at an edge point (a signal or the destination) beyond the braking distance. A train waiting at a red signal skips the scan.[^nav] So on a long stretch with no signals, the scout walks the whole remaining route every tick.
- `Navigation#search` is the path search: a priority queue over graph edges ordered by distance + penalty + a straight-line estimate to the nearest destination. Before searching it loops over every train on the graph to build a penalty map.[^nav-search]
- When it runs: when a schedule step starts (`ScheduleRuntime#tick` → `DestinationInstruction#start`, which first tests every station name on the graph against the schedule's filter); again during travel roughly every 100 blocks (`Train#updateNavigationTarget`); and every 100 ticks while waiting at a cross signal.[^sched][^train]
- If no path exists, the train waits 40 ticks (`ScheduleRuntime.INTERVAL`) and searches again. A search with no reachable destination has nothing to stop it early, so it explores everything reachable.[^sched][^nav-search]

**Trains in unloaded chunks.** Verified at 6.0.10:

- The train itself (position on the graph, schedule, signals, collisions) keeps ticking as above: nothing in `Train#tick` asks whether a chunk is loaded.[^train]
- The carriage *entity* exists only where the server is ticking entities. `CarriageEntityHandler` flags a carriage that enters a chunk that is not entity-ticking; `Carriage#manageEntities` then calls `removeAndSaveEntity`, which serialises the whole entity (the contraption's blocks included) into the `Carriage` object and discards it. When the carriage's position is in an active chunk again, `createEntity` rebuilds the entity from that saved data.[^carriage][^ceh]
- So the cost in unloaded chunks is the graph movement only: no actors, no entity collision, no rendering. The cost of *crossing* a loaded-area edge is one full save or rebuild of each carriage, a spike that grows with the carriage's block count.
- One exception to "always moves": if a player is riding a carriage and the chunk 16 blocks ahead is not active, the train stands still until it is (`Train.carriageWaitingForChunks`).[^carriage]

**Saving.** `Train#tick` calls `markTracksDirty()` every tick, so the `create_tracks` saved data is dirty at every autosave while any train exists. `RailwaySavedData#save` writes every track graph, every signal group and every train; `Carriage#write` re-serialises each loaded carriage entity and copies its saved NBT.[^saved] This is a save-time spike, not a per-tick cost, and it grows with network size and total carriage blocks.

**Chunk loading: what can force-load chunks in this pack.**

| Source | Behaviour | Evidence |
|---|---|---|
| Create 6.0.10 | Nothing. A search of the whole jar (13,009 entries) for `TicketType`, `setChunkForced`, `addRegionTicket`, `TicketController`, `forceChunk` and `ChunkLoad` found no hit. | [^create-noload] |
| Create: Power Loader 2.0.5 | `create_power_loader:andesite_chunk_loader` and `create_power_loader:brass_chunk_loader`. Powered by rotation when placed; loads through a NeoForge `TicketController` with ticking tickets. A mixin adds a `TrainChunkLoader` to every Create train and ticks it at the end of `Train#tick`; a carriage carrying an enabled loader forces chunks around its two bogeys every tick. Stations can hold a loader too. | [^cpl] |
| MMR 3.0.25 | `modular_machinery_reborn:chunkloader`, a machine component. When a recipe's chunkload requirement activates it, `Chunkloader#setActive` calls `ServerLevel.setChunkForced` on its chunk and adds a region ticket of radius + 1. Only matters once a pack machine uses that requirement; none exists yet. | [^mmr-chunk] |
| Chunky 1.4.23 | A world pre-generator run by command; not read in this pass (see "not confirmed"). | [^modlist] |

No FTB Chunks or other claim-and-load mod is in the mod list.[^modlist]

### 1b. Contraptions

| Phase | Code path | Cost |
|---|---|---|
| Assembly | `Contraption#searchMovedStructure` → `moveBlock` | A breadth-first walk from the anchor over attached blocks; each block is captured with its block entity data. Stops with "structure too large" above `maxBlocksMoved` (2048) or after 100,000 steps. One-off, proportional to block count; the block removals and placements also fire block updates.[^contraption] |
| Every tick, moving or not | `AbstractContraptionEntity#tick` → `tickContraption` → `tickActors` | Ticks mounted storage, then every actor (drill, saw, harvester, deployer, storage interface...): a position transform and `actor.tick`. `visitNewPosition` (the actual work, such as breaking a block) fires only when the actor enters a new block position, so a stationary contraption's actors still tick but do little.[^contraption-tick] |
| Every tick, moving or not | `ContraptionHandler#tick` → `ContraptionCollider#collideEntities` | For every loaded contraption: an entity query over its bounding box (grown by 2 blocks and 32 up), then an oriented-box collision per entity found. Cost grows with contraptions × nearby entities (dropped items and mobs count).[^collider] |
| While translating | `ContraptionCollider#collideBlocks` → `isCollidingWithWorld` | Checks the world ahead of a piston, pulley or gantry contraption, and other contraptions in the way. Call sites were not traced.[^collider] |
| Trains | `CarriageContraptionEntity#tickContraption` | Actors as above; pushes carriage sync data to clients at the entity type's update interval when it changed; emits a `RESONATE_8` game event every tick per loaded carriage.[^cce] |

**Rendering against server cost.** The classes that draw contraptions (`CarriageContraptionVisual`, `CarriageContraptionEntityRenderer` and the like) are client-side; none of the paths above render.[^cce] Client cost was not examined here; profile it separately with `/sparkc` (section 6).

**Stationary against moving.** A contraption that is assembled but stopped still exists as an entity: it still runs `tickActors` and the entity-collision query every tick. Only a *disassembled* contraption (blocks back in the world) costs nothing extra. Anything permanently assembled (a windmill, a bearing that never stops, a parked train in loaded chunks) pays the per-tick price forever.[^contraption-tick][^collider]

### 1c. Create Ore Excavation: drills and veins

**A drill is a multiblock of ordinary block entities:** the controller (`ExcavatingBlockEntity`, a Create `SmartBlockEntity`), a `KineticInputBlockEntity` (a Create kinetic block entity, so it joins a kinetic network) and non-ticking IO blocks.[^coe-be]

| Code path | What it does |
|---|---|
| `ExcavatingBlockEntity#tick`, running | Each tick: set the kinetic input's stress (does work only when the value changed), check output space and drilling fluid, compare the speed with Create's "medium" level, test the drill item against the recipe's ingredient, and check that the block two below is a full block. Then add progress.[^coe-be] |
| `ExcavatingBlockEntity#tick`, cycle done | `updateState` → `updateRecipe`: reads the chunk's vein data, then filters and sorts **all** recipes of its type to find those for this vein. Rolls outputs into its buffer, adds 1 to the chunk's extracted count, marks itself changed.[^coe-be] |
| `ExcavatingBlockEntity#tick`, idle or in error (no vein, vein empty, no recipe) | About every 12 ticks (a counter runs past 10, then resets): the same `updateState`, including a client sync packet.[^coe-be] |
| `ExcavatingBlockEntity#lazyTick` | Every 20 ticks, always: `notifyUpdate()`, which marks the chunk for saving and sends the block entity to watching clients.[^coe-be] |
| `DrillBlockEntity` output | A 16-stack queue that only allows extraction; the drill stops when it is full. Something must pull from the IO block.[^coe-drill] |

**Speed has steps.** Progress is a whole number, and each tick adds `rotation speed / medium speed` with the fraction dropped. With `mediumSpeed` at 30 RPM (the pack's value), a drill at 30 to 59 RPM works at 1×, 60 to 89 at 2×, up to 8× at 240 RPM and above; below 30 RPM it does nothing. This is a reading of the source, not a test.[^coe-be][^speedlevel]

**Vein lookup and saved data.**

- The vein of a chunk lives in a NeoForge data attachment on the chunk (`ore_vein`): four values (`loaded`, `recipe`, `extracted`, `random`). It is created the first time something asks (`OreDataAttachment.getData`): a drill, the vein finder, or a `/coe` command.[^coe-data]
- Picking a chunk's vein (`RandomSpreadGenerator#pick`) is one loop over the vein recipes with a little arithmetic each; cheap, and done once per chunk.[^coe-gen]
- The vein finder is the expensive query: it loads the 3×3 chunks around the player, then searches outward up to 16 rings of `spacing`-sized cells for each vein type, calling the picker (and a biome lookup for candidate chunks) for every cell. `/coe locate` does the same out to 100 rings and logs how long it took. These are one-off spikes behind a 100-tick item cooldown, not tick costs.[^coe-finder][^coe-cmd]
- No world-wide saved data: nothing beyond the per-chunk attachment and each drill's own NBT.[^coe-data]

### 1d. Modular Machinery Reborn and MMR Create

Read from the local source clone (3.0.23) and checked method by method against the 3.0.25 jar; the two differ in three files that are not on these paths.[^mmr-src]

**Structure checks.**

- *Unformed controllers.* A background thread ("MMR Multiblock Async Thread") wakes every 250 ms and, for each unformed controller, decides whether a check is due using `check_structure_ticks` (5). When due it queues a full pattern match **on the server thread**. So the setting counts 250 ms periods, not game ticks: an unformed controller is matched about every 1.25 seconds of real time, however the server is doing.[^mmr-wsd][^mmr-ctrl]
- An unformed controller also runs, every game tick, a check that scans the list of unformed controllers and the values of the formed-machine map (`containsAsyncLogicOrMapping`).[^mmr-ctrl][^mmr-wsd]
- *Formed controllers* are not polled. A mixin into `Level.markAndNotifyBlock` (at the neighbour-update step) runs for **every** such block change on the server: it looks up the saved data, copies the set of controllers registered for that chunk, and for each formed controller whose pattern covers the position runs `onBlockStateChanged`, a full `Structure.match` of the whole pattern, synchronously.[^mmr-mixin][^mmr-ctrl]

**Recipe search and per-tick work.**

| Code path | What it does |
|---|---|
| `MachineProcessor` constructor | Creates one `MachineProcessorCore` per possible parallel recipe: the larger of `maxParallel` (256) and the biggest parallel hatch's `max` (256). Each core owns a recipe finder and a crafting context. **Every controller, formed or not, holds 256 of them.**[^mmr-proc] |
| `MachineControllerEntity#doRestrictedTick` → `MachineProcessor#tick` | Each tick, for a formed, unpaused machine: read redstone (pause), then call `tick` on all 256 cores; inactive cores return at once. When not idle it also streams over the cores to see whether any has a recipe.[^mmr-ctrl][^mmr-proc] |
| `MachineRecipeFinder#findRecipe` | An active core with no recipe counts down `check_recipe_ticks` (20), then tests this machine's recipes. Recipes that failed on inventory alone are dropped from the list until a component changes, so an idle machine with unchanged inventories does little.[^mmr-finder] |
| `MachineProcessorCore#tick`, crafting | Each tick: world conditions, then requirements due at this point of the recipe, then per-tick requirements, then progress.[^mmr-core] |
| `ItemInputBusEntity#tickAutoInput`, `ItemOutputBusEntity#tickAutoOutput` | Each tick, for each side enabled in the bus GUI: look up the neighbour's item handler and try to move every slot. No cooldown. Sides start disabled.[^mmr-bus] |
| Saving a controller | `MachineProcessor#serialize` writes all 256 cores into the controller's NBT.[^mmr-proc] |

**Tick-interval config.** `check_structure_ticks` (5, in 250 ms periods), `check_recipe_ticks` (20 game ticks; its own comment says "Default: 80" but the code default is 20), `maxParallel` (256).[^mmr-cfg]

**MMR Create.** The kinetic input hatch is a plain Create kinetic block entity with no tick of its own; it stores `speed × stress impact` when its speed changes, and the recipe requirement is one comparison per tick. The output hatch checks its controller every 10 ticks and calls Create's `updateGeneratedRotation` (a kinetic network update) when a machine starts or stops producing, held back by a 10-tick timeout so back-to-back recipes do not flicker the network.[^mmrc]

## 2. Counting items per second for a market intake

Each option was checked to exist in the installed jars. None was built or run.

| Option | How it counts | Where the count lives | Accuracy | Tick cost | Fit |
|---|---|---|---|---|---|
| **A. KubeJS intake block** (a pack block with a block entity) | The block entity has an inventory that hoppers, funnels and buses can fill. A script handler runs every N ticks, removes what it accepts and adds it up. | Per block: the block entity's own saved `data`. Pack-wide (ratchet step, baseline): the server's persistent data. | Exact: every item removed is counted, by item. | One script call per intake per sample; nothing in between (the engine skips other ticks). | Best. |
| **B. An MMR "market" machine** | Input bus plus one recipe per good; each finished recipe is one accepted batch. Recipe time caps the rate by itself. | Wherever a function-requirement script puts it (same two places as A). | Exact per recipe cycle. | One controller (the 256-core loop) plus buses moving items every tick. | Good if the market should look like a factory. The ratchet still needs a script. |
| **C. Create belt tunnel + Display Link** | A belt tunnel reports each stack that passes to Display Links reading it. | In the Display Link's `Source` NBT: `Collected` (a running total) or `Rate` (items per tick, averaged over the last 10 arrivals). | Exact for what passes the tunnel, but it measures a belt, not a hand-in; the rate goes "inactive" after a gap. | None beyond the belt. | A display next to the intake. Not for payment. |
| **D. Script polling a normal container** | A tick handler empties a vault, chest or depot at known positions. | Server persistent data. | Exact. | A slot scan per container per sample; the script must track positions. | Works; clumsier than A. |
| **E. Numismatics Vendor in buy mode** | A player sells by hand. | The vendor. | Exact. | None. | Hand trades only: both trade methods take a player and a hand. Fits "simple by hand at first". |
| **F. FTB Quests task screen** | Automation inserts items into a quest's item task. | Team quest progress. | Exact totals. | None of note. | Flat deliveries (contracts), not rates. |

Evidence: A,[^kjs-be][^kjs-ev] B,[^mmr-finder][^mmr-bus] C,[^display][^tunnel] E,[^numis] F.[^ftbq]

**Details for A, from the KubeJS jar.** `BlockBuilder.blockEntity(info => ...)` gives a `BlockEntityInfo` with `inventory(id, sides, width, height[, filter])`, `serverTicking()`, `tickFrequency(n)` and `tickOffset(n)`. `KubeBlockEntity#tick` posts `BlockEvents.blockEntityTick` for that block only when `tick % tickFrequency == tickOffset`, and writes to disk at most once every 20 ticks. The block entity has a saved `data` tag and its attachments by id; the inventory attachment's type is `inventory` in KubeJS's namespace.[^kjs-be][^kjs-ev] The server object carries persistent data (`WithPersistentData`).[^kjs-ev]

**Recommendation: A, with C beside it for show.**

- The script samples once a second (`tickFrequency(20)`). Per sample it takes at most `cap × 1 s` items of each wanted good out of the inventory and leaves the rest. Leaving the rest is the rate cap: the inventory fills and the player's belt backs up, which is exactly "accepts at most X per second".
- The per-second count for that intake goes in the block entity's `data`. The ratchet (current step, the baseline rate, how long it has held) goes in server persistent data, keyed by good or by market, so a restart cannot reroll it and several intake blocks can feed one market.
- Estimated cost: one short script call per intake per second. Even dozens of intakes should be far below a millisecond per tick on average, but that is an estimate until scenario S5 is profiled.
- Trade-offs: it needs a new pack block (a placeholder texture is enough to start) and KubeJS 7 block-entity scripting that the pack has not used yet; the exact script syntax must be confirmed in game. Like every block entity, it counts only while its chunk is loaded.
- Choose B instead if the intake should be a multiblock: MMR then enforces the rate without script, but changing the rate with the ratchet step means swapping recipes or parallelism from a script anyway.

## 3. Ore Excavation veins (for B-012)

### Format

A vein is a recipe of type `createoreexcavation:vein`. Fields, from the codec:[^coe-vein]

| Field | Type | Meaning |
|---|---|---|
| `name` | text component written as a string | Display name |
| `icon` | item stack | Shown in the finder, atlas and recipe viewers |
| `priority` | int | Higher wins when two vein types land on one chunk |
| `biomeWhitelist` | biome **tag** ID, optional | Vein only where the sampled biome is in this tag |
| `biomeBlacklist` | biome **tag** ID, optional | Checked first; never where the sampled biome is in this tag |
| `finite` | `"default"`, `"always"` or `"never"` | Finite by config, always finite, or never finite |
| `amountMultiplierMin`, `amountMultiplierMax` | float | Size range for finite veins, times `finiteAmountBase` |
| `placement` | vanilla random-spread placement: `spacing`, `separation`, `salt`, optional `spread_type` | Where candidates fall (below) |

A real one from the installed jar, `data/createoreexcavation/recipe/ore_vein_type/iron.json`:[^coe-json]

```json
{
  "type": "createoreexcavation:vein",
  "amountMultiplierMax": 30.0,
  "amountMultiplierMin": 10.0,
  "biomeWhitelist": "minecraft:is_overworld",
  "finite": "default",
  "icon": { "count": 1, "id": "minecraft:raw_iron" },
  "name": "{\"translate\":\"item.minecraft.raw_iron\"}",
  "placement": { "salt": 1544847576, "separation": 8, "spacing": 128 },
  "priority": 0
}
```

What comes out of a vein is a separate recipe (`createoreexcavation:drilling` for items, `createoreexcavation:extracting` for fluids) that names the vein in `veinId`, with `drill` (an ingredient; the stock ones use the `createoreexcavation:drills` item tag), `output` (items, each with an optional `chance`), optional `fluid`, `stress` and `ticks`.[^coe-json] The pack currently removes all three recipe types, so no vein exists until B-012 adds its own.[^pack-coe-js]

In KubeJS the vein builder is `event.recipes.createoreexcavation.vein(name, icon)` with `.placement(spacing, separation, salt)`, `.biomeWhitelist(tag)`, `.biomeBlacklist(tag)`, `.veinSize(min, max)`, `.alwaysFinite()`, `.alwaysInfinite()`, `.defaultFinite()`, `.priority(n)` and `.spread(type)`; a new vein starts at placement (64, 8, 0), size 1 to 2, finite by config.[^coe-kjs] The drilling builder's methods (`.stress`, `.drill`, `.fluid`) were read from the upstream README only.[^coe-readme]

### Placement and spacing

There is no per-chunk chance. `RandomSpreadGenerator#pick` works like vanilla structure placement:[^coe-gen][^vanilla-rs]

1. The world is cut into cells of `spacing` × `spacing` **chunks**. In each cell, each vein type gets one candidate chunk, at a pseudo-random offset of 0 to `spacing − separation − 1` chunks on each axis, from the world seed, the cell and the vein's `salt`. So two candidates of the same type are never closer than `separation` chunks.
2. A chunk asks each vein type in turn (higher `priority` first, then by recipe ID): "am I your candidate?" The first type that says yes *and* passes the biome test becomes the chunk's vein. A chunk holds one vein at most.
3. Only `getPotentialStructureChunk` is called. The placement's `frequency` and `exclusion_zone` fields are parsed but never used, so the builder's `.reduction(...)` has no effect on generation (a reading of the code, untested).

Density is therefore one candidate per `(16 × spacing)²` blocks per vein type: `spacing` 128 (the stock iron vein) is one per 2,048 × 2,048 blocks; 64 is one per 1,024 × 1,024; 32 is one per 512 × 512. Different vein types need different `salt` values, or their candidates fall on the same chunks and only the higher priority one appears.

### Biome restriction

- Tags only: `biomeWhitelist` and `biomeBlacklist` each take one biome tag ID (written without `#`). There is no list of biomes; to restrict to a set, the pack defines its own biome tag.[^coe-vein]
- The blacklist is checked first, then the whitelist; with neither, the vein generates anywhere.[^coe-vein]
- **The biome is sampled at one point only:** a pseudo-random position inside the candidate chunk, at a pseudo-random height between the bottom of the world and, by the code's arithmetic for a 384-block-high overworld, about y 250.[^coe-gen] Two consequences:
  - Cave biomes count. If the point lands underground in a cave biome that is not in the whitelist tag, the candidate fails and that cell simply has no vein of that type; there is no retry. A surface-only tag will lose some share of candidates this way (estimate: noticeable, since a large part of the height range is below ground; not measured).
  - A chunk on a biome border can pass or fail on the biome of one corner.
- The tag is read from the live registry each time, and the picker is rebuilt when tags reload.[^coe-vein][^coe-main]

### Finite or infinite

- `finite: "default"` follows the config `defaultInfinite`, which is `true` in the pack: veins are infinite now.[^coe-cfg][^pack-coe]
- A finite vein's size is `round((min + (max − min) × random) × finiteAmountBase)`, where `random` is fixed per chunk from the seed. It counts **completed drilling cycles** (each adds 1), not items.[^coe-data][^coe-be]
- `maxExtractorsPerVein` (0 = no limit, the pack's value) caps the drills on one vein; the list of drills is kept in memory only.[^coe-data][^pack-coe]

### What B-012 needs from this

1. **Decide density in chunks, per vein type.** `spacing` sets how far apart outposts are and so how long the train lines get; `separation` keeps two of the same type apart.
2. **A biome tag per restricted vein, written with the single-point sampling in mind:** either include the cave biomes found under the target biomes, or accept the lost candidates and lower `spacing` to make up for it.
3. **Veins are frozen per chunk at first query.** A chunk records its result (a vein or none) the first time a drill, a finder or a command touches it, and never recomputes.[^coe-data] Changing vein recipes later changes only chunks nobody has scanned yet. Settle vein definitions before a long-lived world; a removed vein recipe leaves its chunks reading "nothing".
4. **Hand-placed veins are possible.** `/coe setvein <pos> <recipe> [multiplier]`, `/coe removevein <pos>` and `/coe locate <recipe>` exist (permission level 2).[^coe-cmd] Fixed outposts with assigned veins are an alternative to random spread.
5. **Throughput per drill is `outputs per cycle × floor(RPM / 30) × 20 / ticks` items per second,** capped by the 16-stack output queue being emptied.[^coe-be][^coe-drill]
6. **Outposts need loading to run** (section 1a), which is the performance question in B-012's title.

## 4. Config settings that matter

"Pack now" is the committed file in this worktree. Defaults are from the mod's code or, where noted, from the `# Default:` comment the mod writes into the file.

| Mod, file | Key | Default | Pack now | Suggested direction (changes nothing) |
|---|---|---|---|---|
| Create, `config/create-server.toml`[^pack-create] | `trains.maxBogeyCount` | 20[^ctrains] | 20 | Lower if train length becomes a save or sync cost. |
| | `trains.maxAssemblyLength` | 128[^ctrains] | 128 | Also the early-exit distance of the train collision check; lower is cheaper. |
| | `trains.trainTopSpeed`, `poweredTrainTopSpeed` | 28, 40[^ctrains] | 28, 40 | Faster trains cross loaded-area edges more often; leave. |
| | `kinetics.contraptions.maxBlocksMoved` | 2048 (file comment) | 2048 | The hard cap on contraption size; lower to bound assembly spikes and carriage size. |
| | `kinetics.kineticValidationFrequency` | 60 (file comment) | 60 | Leave unless profiling shows kinetic validation. |
| | `logistics.defaultExtractionTimer`, `brassTunnelTimer`, `factoryGaugeTimer` | 8, 10, 100 (file comments) | 8, 10, 100 | Raise only if logistics show up in a profile. |
| Power Loader, `config/create_power_loader-server.toml`[^pack-cpl] | `brass.enableTrain`, `brass.enableStation`, `brass.enableContraption` | true[^cpl-cfg] | true | Decide per B-012: station loaders fit fixed outposts; train loaders drag a loaded area along every line. |
| | `andesite.enableTrain`, `enableStation`, `enableContraption` | false[^cpl-cfg] | false | Leave. |
| | `rangeOnTrain`, `rangeOnStation`, `rangeOnContraption` (both tiers) | 2 = 3×3 chunks[^cpl-cfg] | 2 | 1 (a single chunk) is cheapest; the mod's own comment says contraptions need 2. |
| | `chunkUpdateInterval`, `unloadGracePeriod` | 10, 20 (file comments) | 10, 20 | Leave. |
| Ore Excavation, `config/createoreexcavation-server.toml`[^pack-coe] | `defaultInfinite` | true[^coe-cfg] | true | The economy question already open in the mod's concept. |
| | `finiteAmountBase` | 1000[^coe-cfg] | 1000 | Only matters for finite veins. |
| | `maxExtractorsPerVein` | 0 (no limit)[^coe-cfg] | 0 | A real number here is the one hard cap on drills per vein. |
| | `veinFinderNear`, `veinFinderFar`, `veinFinderCd` | 1, 25, 100[^coe-cfg] | 1, 25, 100 | Raise the cooldown if finder searches show as spikes. |
| MMR, `config/modular_machinery_reborn/base/common.toml`[^pack-mmr] | `check_structure_ticks` | 5 (×250 ms)[^mmr-cfg] | 5 | Higher means unformed machines form more slowly but match less often. |
| | `check_recipe_ticks` | 20[^mmr-cfg] | 20 | Higher makes idle machines cheaper and slower to start. |
| | `maxParallel` | 256[^mmr-cfg] | 256 | Cores per controller are the larger of this and the biggest parallel hatch. To shrink them, lower both. |
| | `logDebugRecipe`, `debug_level` | true, INFO[^mmr-cfg] | true, INFO | No effect unless `debug_level` is DEBUG or ALL. |
| MMR, `.../base/parallel_hatch.toml`[^pack-mmr] | `[max] max` | 256 (not read from code) | 256 | See `maxParallel`. |
| MMR, `.../base/item_bus.toml` | slots per tier | 1 to 32 (not read from code) | 1 to 32 | Buses try every slot each tick on enabled sides; small buses are cheaper. |
| spark, `config/spark/config.json` | `backgroundProfiler` | not read from code | `true` in the live folder; **the file is not committed** | Leave; starting a profiler stops the background one first.[^spark-cmd] |

Settings files that do not exist in the worktree: none of the above. `config/createoreexcavation-common.toml` holds only a notice.[^pack-coe]

## 5. Risks and design limits

Likelihood and impact are judgements from the code. **Every numeric limit is an estimate to confirm by profiling**, except where marked "hard" (enforced by code or config).

| # | Risk | Likelihood / impact | Evidence | Design limit to consider |
|---|---|---|---|---|
| R1 | Train count on one network: per-tick cost per train, plus a collision check that grows with trains squared | Likely with outposts / medium | `GlobalRailwayManager#tick`, `Train#findCollidingTrain`[^grm][^train-collide] | Estimate: at most 20 trains per connected network, 40 in the world. Prefer few, longer trains over many short ones. |
| R2 | Long unsignalled lines: the signal scout walks the whole remaining route each tick | Likely on outpost lines / low to medium | `Navigation#tick`[^nav] | Estimate: a signal at least every 200 blocks of main line. |
| R3 | A train whose destination cannot be reached searches the whole network every 40 ticks | Possible (a renamed or removed station) / medium on big networks | `ScheduleRuntime#tick`, `DestinationInstruction#start`, `Navigation#search`[^sched][^nav-search] | No schedule should name a station that may not exist; check train status after edits. Hard: the 40-tick retry. |
| R4 | Autosave spikes from `create_tracks`, growing with track, trains and carriage size | Certain while trains exist / low to medium | `Train#tick`, `RailwaySavedData#save`, `Carriage#write`[^saved] | Estimate: carriages under 200 blocks; hard cap available through `maxBlocksMoved` and `maxBogeyCount`. |
| R5 | Carriages saved and rebuilt each time a train crosses the edge of a loaded area | Certain / low per crossing, adds up | `Carriage#manageEntities`[^carriage] | Keep carriages small; do not route busy lines along the edge of a loaded base. |
| R6 | Chunk loading spreads: every forced chunk ticks everything in it; a loader on a train loads a moving 3×3 (or two) along the whole line | Likely once outposts exist / high | Power Loader defaults[^cpl][^cpl-cfg] | Estimate: static or station loaders at outposts only, 9 forced chunks per outpost, 10 outposts. Decide whether train loaders stay enabled. |
| R7 | Many drills: two ticking block entities each, a sync packet and a chunk save mark every second per drill, a kinetic network per outpost | Likely / low each | `ExcavatingBlockEntity#lazyTick`, `#tick`[^coe-be] | Estimate: 8 drills per outpost, 64 loaded at once. Hard cap available: `maxExtractorsPerVein`. |
| R8 | Permanently assembled contraptions (windmills, always-on bearings, parked trains): actors and an entity query every tick each | Likely in a Create pack / medium | `AbstractContraptionEntity#tick`, `ContraptionCollider#collideEntities`[^contraption-tick][^collider] | Estimate: 20 assembled contraptions in loaded chunks. Keep dropped items away from them. |
| R9 | MMR per-controller overhead: 256 cores looped per tick and saved per controller | Certain per machine / low each | `MachineProcessor`[^mmr-proc] | Estimate: 100 formed machines loaded. If the pack never uses parallelism above N, set both parallel settings to N. |
| R10 | MMR full re-match on block changes inside a structure; the hook itself on every block change in the world | Likely if frames hold blocks whose state flips / medium to high | `LevelMixin`, `MachineControllerEntity#onBlockStateChanged`[^mmr-mixin][^mmr-ctrl] | Design rule: no block that changes state in normal running at any pattern position, "anything" cells included. Estimate: frames under 500 pattern positions. |
| R11 | Unformed controllers: a main-thread match every 1.25 s each, plus a list scan per tick each | Possible (half-built or broken factories) / low to medium | `MMRWorldSavedData`, `MachineControllerEntity#asyncCheckPattern`[^mmr-wsd][^mmr-ctrl] | Estimate: under 10 unformed controllers loaded. |
| R12 | MMR buses moving items every tick on enabled sides | Likely / low each | `tickAutoInput`, `tickAutoOutput`[^mmr-bus] | Enable only the sides in use; one bus per flow. |
| R13 | Vein finder and `/coe locate` searches: cost grows with vein types squared and the rarity of matches | Possible / low (spikes) | `RandomSpreadGenerator#locate`[^coe-finder] | Estimate: under 15 vein types; avoid biome tags that almost never match. |
| R14 | Market intake script cost | Unlikely / low | `KubeBlockEntity#tick`[^kjs-be] | Sample once a second; estimate: any number of intakes a base will have. |

## 6. A spark profiling plan

spark 1.10.124. Flags below were read from the jar's command classes; none was run.[^spark-cmd]

### Commands

| Purpose | Command |
|---|---|
| TPS and tick durations right now | `/spark tps` |
| Health report in chat (add `--memory`, `--network`; `--upload` sends it to spark's site, so leave it off) | `/spark health` |
| Report slow ticks as they happen | `/spark tickmonitor --threshold-tick 50` (ticks over 50 ms), or `--threshold <percent>` over the average; add `--without-gc` to hide garbage collections |
| Garbage collection | `/spark gc`, `/spark gcmonitor` |
| Start a profile | `/spark profiler start` |
| ... for a fixed time | `/spark profiler start --timeout 300` (seconds; spark refuses 10 or less and advises more than 30) |
| ... only the slow ticks | `/spark profiler start --only-ticks-over 50` (milliseconds) |
| ... all threads, not just the server thread | `/spark profiler start --thread *` |
| ... finer or coarser sampling | `--interval <milliseconds>` |
| Is it running? | `/spark profiler info` |
| Throw it away | `/spark profiler cancel` |
| **Stop and save to a file** | `/spark profiler stop --save-to-file` |
| Label a profile | add `--comment <text>` to the stop command |
| Client-side profile (rendering) | the same commands under `/sparkc` |

**Saving to a file.** With `--save-to-file`, `profilerStop` saves instead of uploading and prints "Data has been written to:" with the path. The path is spark's folder, which on NeoForge is the config folder plus the mod ID: **`minecraft/config/spark/profile-<yyyy-MM-dd_HH.mm.ss>.sparkprofile`**.[^spark-file] The same message says the file can be opened with the web viewer at `https://spark.lucko.me/`. Without the flag, spark uploads the profile to its own servers. The same flag is read on `profiler start`, for profiles that end by `--timeout`.[^spark-cmd]

Note: `minecraft/config/spark/` exists in the main folder and is not committed. Profiles saved there will show up as untracked files (see the questions).

### Method

1. A test world on a fixed seed, in creative, with the same render and simulation distance every time. Stand still at the test site.
2. Let the world settle for a minute, then `/spark tps` and note the tick duration figures.
3. `/spark profiler start --timeout 300`, wait, then `/spark profiler stop --save-to-file --comment <scenario>` (or let the timeout save it).
4. For spikes, a second run with `--only-ticks-over 50` across at least two autosaves.
5. Change one thing per run.

### Scenarios

| # | Scenario | Build | Record |
|---|---|---|---|
| S0 | Baseline | The empty test site | Tick duration (mean and the high percentiles `/spark tps` shows); share of the main frames |
| S1 | Trains | One loop with stations and signals; 10, 20, then 40 scheduled trains of 3 carriages; then the same 20 trains with signals removed from a long stretch | Share of `GlobalRailwayManager.tick`, and inside it `Navigation.tick`, `TravellingPoint.travel`, `Train.findCollidingTrain`, `Navigation.search`; spike profile for `RailwaySavedData.save` |
| S1b | Trains and loading | 5 trains running out of the loaded area and back; then with a brass chunk loader on each | Chunk loading and unloading frames; `Carriage.manageEntities`; entity counts from `/spark health` |
| S2 | Contraptions | 10, 20, 40 windmills or always-turning bearings; then the same with 200 dropped items nearby | `AbstractContraptionEntity.tick`, `ContraptionCollider.collideEntities` |
| S3 | Drills | Veins set by `/coe setvein`; 8, 32, 64 drills running with outputs pulled; then the same drills idle (no vein) | `ExcavatingBlockEntity.tick`, `SmartBlockEntity.tick`, kinetic frames; packets if `--network` shows them |
| S4 | Multiblocks | The B-004 slice machine: 10, 50, 100 formed and running; then 20 unformed; then one formed machine with a block inside its frame flipping state each second | `MachineControllerEntity.doRestrictedTick`, `MachineProcessor.tick`, `Structure.match`, the `markAndNotifyBlock` hook; use `--thread *` once to see the MMR async thread |
| S5 | Market intake | 1, 10, 50 intake blocks fed by hoppers at their cap | `KubeBlockEntity.tick` and the script frames under it |

### What would confirm or refute each risk

Thresholds are estimates chosen against a 50 ms tick; adjust them once S0 is known.

| Risk | Confirmed if | Refuted if |
|---|---|---|
| R1 | `GlobalRailwayManager.tick` more than doubles from 20 to 40 trains, or passes 2 ms per tick at 20 | Under 0.5 ms per tick at 40 trains |
| R2 | `Navigation.tick` rises clearly when signals are removed in S1 | No visible change |
| R3 | With one train given a missing station, `Navigation.search` appears as a regular spike | It does not appear |
| R4 | `RailwaySavedData.save` is in ticks over 50 ms at 40 trains | Autosave ticks stay under 50 ms |
| R5, R6 | S1b shows carriage save/rebuild or chunk frames above 1 ms per tick averaged | They stay in the noise |
| R7 | 64 drills cost over 1 ms per tick, or idle drills cost as much as running ones | Under 0.5 ms per tick at 64 |
| R8 | 40 contraptions cost over 2 ms per tick, or items nearby multiply the cost | Under 1 ms per tick at 40 |
| R9 | 100 idle formed machines cost over 1 ms per tick | Under 0.3 ms per tick |
| R10 | `Structure.match` shows in the flipping-block run, or the hook shows in S0 during block-heavy activity | Neither is visible |
| R11 | 20 unformed controllers produce visible `Structure.match` time or hitches about every 1.25 s | Not visible |
| R14 | 50 intakes cost over 0.5 ms per tick averaged | Under 0.1 ms per tick |

## What could not be confirmed

- **Nothing was run.** Every cost statement is a reading of code; magnitudes are unknown until the profiles exist.
- **Chunky** was not read. That it only pre-generates, and holds no chunks loaded afterwards, is assumed from what the mod is for.
- **Other possible chunk loaders** were not checked: Create: Mobile Packages, vanilla spawn chunks and `/forceload`, and what view and simulation distance the pack ends up with.
- **Power Loader:** the brass loader's adjustable range values and the exact speed needed were not read; whether a loader on a train keeps working while the carriage entity is unloaded was not traced to the end (`CarriageChunkLoader#tick` reads the train's graph position, which suggests yes).
- **Cargo at unloaded stations:** whether a train can load or unload at a station in an unloaded chunk was not read (it would need the station-side block entities, which do not tick there). Treat "outposts must be loaded to load a train" as likely, not proven.
- **Create kinetic networks** (`KineticBlockEntity`, `KineticNetwork`, `RotationPropagator`) and belts, funnels and the stock/package system were not read for cost. Call sites of `ContraptionCollider#collideBlocks` were not traced.
- **Client cost** (rendering trains, contraptions, MMR machines) was not examined.
- **Ore Excavation:** the share of vein candidates lost to cave biomes is an estimate; the drill speed steps are read from source, not tested; the drilling recipe's KubeJS methods come from the README, not the builder class; the drill multiblock's footprint was not read.
- **MMR:** the installed 3.0.25 jar was matched to upstream commit `40d92f7` by its version line and a file comparison, and key methods were checked in bytecode, but not every method was. The cost of `Structure.match` per position was not read. `parallel_hatch.toml` and `item_bus.toml` defaults were taken from the pack files, not from code.
- **KubeJS:** the block-entity classes and methods exist in the jar; the script syntax around them (how sides and filters are written, how a handler reaches the inventory and the server's persistent data) was not written or tested.
- **FTB Quests:** its block IDs are not in `reference/dumps/` (the dumps predate the mod). The jar has blockstate files named `screen_1`, `screen_3`, `screen_5`, `screen_7` and `aux_task_screen`; the registry IDs are unconfirmed and none is written in this report.
- **Biome tags are not in the dumps.** `minecraft:is_overworld` and `minecraft:is_nether` are confirmed from Ore Excavation's own files only.
- **spark:** the default sampling interval, whether `tickmonitor` is switched off by running it again, whether the allocation profiler (`--alloc`) works on Windows, and whether the web viewer keeps a dropped file local were not checked. Where `backgroundProfiler` defaults were not read from code.
- **Upstream pages:** all GitHub reads went through `gh` at the tags or commits named below and succeeded. No other web page was needed or read.

## Open questions for the author

1. **Outposts and loading.** Should outposts run while nobody is there? If yes, by which means: a Power Loader block at each outpost or station (a fixed set of chunks), loaders on trains (a moving loaded area), or neither, with outposts producing only when visited?
2. **Random or placed veins.** Random spread with biome tags, or fixed outposts with veins assigned by `/coe setvein` (or by a script at world start)? The second makes B-012's spacing a map-design question instead of a config one.
3. **Vein density.** Roughly how far apart should outposts be? That sets `spacing` (in chunks) and the length of the train lines.
4. **Cave biomes in vein tags.** Should a restricted vein's tag include the cave biomes under its surface biomes, or should the lost candidates be accepted?
5. **Finite veins.** Still open in the Ore Excavation concept; note that a finite vein counts drilling cycles, not items.
6. **Parallel hatches.** Will factories ever use more than a handful of parallel recipes? If not, lowering `maxParallel` and the largest parallel hatch together shrinks every controller.
7. **Market shape.** A single intake block (option A) or a market multiblock (option B)? And where does the market stand: it only counts while its chunk is loaded.
8. **spark files.** Should `minecraft/config/spark/` (its `config.json`, temp folders and saved profiles) be git-ignored, or should saved profiles be kept somewhere under `reference/`?
9. **Design limits.** Which of the limits in section 5 should become pack rules now, and which should wait for the profiles?

## Sources

Jar paths are relative to the main project folder. "Source at tag" means the file was read from GitHub at that tag or commit, and the methods named were then checked in the installed jar's bytecode where the footnote says so.

[^modlist]: `reference/modlist.csv` in this worktree.
[^grm]: Create source at tag `mc1.21.1-6.0.10` (https://github.com/Creators-of-Create/Create/tree/mc1.21.1-6.0.10), `content/trains/GlobalRailwayManager.java` (`tick`, `tickTrains`) and `foundation/events/CommonEvents.java` (`onServerWorldTick`); `tick` and `tickTrains` checked in `minecraft/mods/create-1.21.1-6.0.10.jar`, as was `graph/EdgePointStorage#tick`.
[^signal]: Same tag, `content/trains/signal/SignalBoundary.java` (`tick`, `tickState`, `resolveSignalChain`).
[^train]: Same tag, `content/trains/entity/Train.java` (`earlyTick`, `tickOccupiedObservers`, `tick`, `updateNavigationTarget`); the start of `tick` (including `markTracksDirty`) checked in the jar.
[^train-collide]: Same file, `collideWithOtherTrains` and `findCollidingTrain`.
[^carriage]: Same tag, `content/trains/entity/Carriage.java` (`travel`, `manageEntities`, and in `DimensionalCarriageEntity`: `createEntity`, `removeAndSaveEntity`, `alignEntity`).
[^ceh]: Same tag, `content/trains/entity/CarriageEntityHandler.java` (`onEntityEnterSection`, `validateCarriageEntity`, `isActiveChunk`).
[^tp]: Same tag, `content/trains/entity/TravellingPoint.java` (`travel`, `edgeTraversedFrom`).
[^nav]: Same tag, `content/trains/entity/Navigation.java` (`tick`).
[^nav-search]: Same file, `findPathTo` and `search`.
[^sched]: Same tag, `content/trains/schedule/ScheduleRuntime.java` (`tick`, `startCurrentInstruction`, `INTERVAL = 40`) and `schedule/destination/DestinationInstruction.java` (`start`).
[^saved]: Same tag, `content/trains/RailwaySavedData.java` (`save`, data name `create_tracks`) and `Carriage.java` (`write`, `serialize`).
[^create-noload]: `node tools/jar.js grep` over `minecraft/mods/create-1.21.1-6.0.10.jar` for `TicketType|setChunkForced|addRegionTicket|TicketController|forceChunk|ChunkLoad`: 0 hits in 13,009 entries, 3 nested jars, nothing skipped.
[^cpl]: Create: Power Loader source at tag `2.0.5-mc1.21.1` (https://github.com/Hlysine/create_power_loader/tree/2.0.5-mc1.21.1): `content/ChunkLoadManager.java` (`TICKET_CONTROLLER`, `forceChunk`), `mixin/TrainMixin.java`, `content/trains/TrainChunkLoader.java`, `content/trains/CarriageChunkLoader.java` (`tick`), `content/AbstractChunkLoaderBlockEntity.java`; the jar `minecraft/mods/create_power_loader-2.0.5-mc1.21.1.jar` holds the same classes and `forceChunk`. Block IDs in `reference/dumps/block.txt`.
[^cpl-cfg]: Same tag, `config/CLoader.java`: `enableContraption`, `enableTrain` and `enableStation` default to true for the brass type only; ranges default to 2 (1 to 10).
[^mmr-chunk]: MMR local source (see [^mmr-src]) `common/util/Chunkloader.java` and `common/entity/ChunkloaderEntity.java`; `Chunkloader#setActive` checked in `minecraft/mods/modular_machinery_reborn-1.21.1-3.0.25.jar`. Block ID in `reference/dumps/block.txt`; "no machine yet" from `knowledge/systems/factories.md`.
[^contraption]: Create source at the same tag, `content/contraptions/Contraption.java` (`searchMovedStructure`, `moveBlock`).
[^contraption-tick]: Same tag, `content/contraptions/AbstractContraptionEntity.java` (`tick`, `tickActors`) and `ControlledContraptionEntity.java` (`tickContraption`).
[^collider]: Same tag, `content/contraptions/ContraptionHandler.java` (`tick`) and `ContraptionCollider.java` (`collideEntities`, `collideBlocks`, `isCollidingWithWorld`).
[^cce]: Same tag, `content/trains/entity/CarriageContraptionEntity.java` (`tickContraption`); the client classes are listed in the jar under `content/trains/entity/`.
[^speedlevel]: `IRotate$SpeedLevel#getSpeedValue` in the Create jar reads the server config's kinetics values (`fastSpeed`, `mediumSpeed`); `mediumSpeed = 30.0` in `minecraft/config/create-server.toml`.
[^coe-be]: Create Ore Excavation source at commit `724e18dd2c792440976c0ec469d56d9f2c5e8411`, titled "1.6.8" (https://github.com/tom5454/Create-Ore-Excavation/tree/724e18dd2c792440976c0ec469d56d9f2c5e8411; the repository has no tags): `NeoForge/src/platform-shared/java/com/tom/createores/block/entity/ExcavatingBlockEntity.java` (`tick`, `updateState`, `updateRecipe`, `lazyTick`, constructor) and `KineticInputBlockEntity.java` (`setStress`, `getRotationSpeed`); `tick`, `lazyTick` and the lazy tick rate of 20 checked in `minecraft/mods/createoreexcavation-1.21-1.6.8.jar`.
[^coe-drill]: Same commit, `NeoForge/src/main/java/com/tom/createores/block/entity/DrillBlockEntity.java` and `util/QueueInventory.java` (`hasSpace`, `insertItem`).
[^coe-vein]: Same commit, `NeoForge/src/platform-shared/java/com/tom/createores/recipe/VeinRecipe.java` (`Serializer.CODEC`, `canGenerate`, `isInTag`) and `util/ThreeState.java`.
[^coe-gen]: Same commit, `util/RandomSpreadGenerator.java` (`loadAll`, `pick`) and `OreVeinGenerator.java`; `pick` checked in the jar, including the call to `getPotentialStructureChunk` and the single `getNoiseBiome`.
[^coe-data]: Same commit, `OreData.java` (`populate`, `getResourcesRemaining`, `canExtract`, `getRecipe`) and `NeoForge/src/main/java/com/tom/createores/OreDataAttachment.java`.
[^coe-main]: Same commit, `NeoForge/src/main/java/com/tom/createores/CreateOreExcavation.java` (`ORE_DATA`, `reloadEvent`).
[^coe-cfg]: Same commit, `Config.java`.
[^coe-kjs]: Same commit, `kubejs/VeinRecipeJS.java`.
[^coe-readme]: Same commit, `README.md`, section "KubeJS", "1.21".
[^coe-cmd]: Same commit, `NeoForge/src/main/java/com/tom/createores/COECommand.java`.
[^coe-finder]: Same commit, `item/OreVeinFinderItem.java` (`detect`) and `util/RandomSpreadGenerator.java` (`locate`, `getNearestGenerated`).
[^coe-json]: `minecraft/mods/createoreexcavation-1.21-1.6.8.jar`: `data/createoreexcavation/recipe/ore_vein_type/iron.json`, `recipe/drilling/iron.json`, `recipe/drilling/netherite.json`, `recipe/extractor/water.json`. Recipe type IDs also in `reference/dumps/recipe_type.txt`.
[^vanilla-rs]: Minecraft 1.21.1, `net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement` (`getPotentialStructureChunk`, the codec with `spacing`, `separation`, `spread_type`), read as bytecode from Prism's `libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar`.
[^pack-coe-js]: `minecraft/kubejs/server_scripts/faetouched_ore_excavation.js` in this worktree.
[^mmr-src]: `reference/source/mmr-src` in the main folder: a clone of https://github.com/alec016/modular-machinery-reborn at `828278c` (mod_version 3.0.23). Upstream commit `40d92f7` sets mod_version 3.0.25; GitHub's comparison of the two lists only `ModularMachineryReborn.java`, `ConfigLoaded.java`, `RedstoneHelper.java` and build files. Paths below are under `src/main/java/es/degrassi/mmreborn/`.
[^mmr-ctrl]: `common/entity/MachineControllerEntity.java` (`doRestrictedTick`, `onBlockStateChanged`, `asyncCheckPattern`); all three checked in the 3.0.25 jar.
[^mmr-wsd]: `api/controller/MMRWorldSavedData.java` (`createExecutorService` at 250 ms, `searchingTask`, `containsAsyncLogicOrMapping`, data name `mmr_multiblocks`) and `common/util/Utils.java` (`shouldRunPeriodicCheck`); the 250 ms schedule checked in the jar.
[^mmr-mixin]: `mixin/LevelMixin.java` (`mmr$updateChunkMultiblocks`); checked in the jar.
[^mmr-proc]: `common/manager/crafting/MachineProcessor.java` (constructor, `tick`, `serialize`); constructor and `tick` checked in the jar.
[^mmr-core]: `common/manager/crafting/MachineProcessorCore.java` (`tick`, `checkConditions`, `processRequirements`, `processTickRequirements`).
[^mmr-finder]: `common/manager/crafting/MachineRecipeFinder.java` (`init`, `findRecipe`); checked in the jar.
[^mmr-cfg]: `common/data/MMRConfig.java`.
[^mmr-bus]: `common/entity/ItemInputBusEntity.java`, `ItemOutputBusEntity.java`, `base/IServerTickEntity.java`, `base/IAutoEntity.java`; default-disabled sides from `knowledge/apis/mmr-structures.md`.
[^mmrc]: `reference/source/mmr-create-src` in the main folder (https://github.com/marcin212/MMR-Create at `dc44977`, mod_version 0.1.1): `blockentity/KineticInputHatchEntity.java`, `blockentity/KineticOutputHatchEntity.java` (`tick`), `data/RequirementKinetic.java`; the output hatch's `tick` checked in `minecraft/mods/mmrcreate-0.1.1.jar`.
[^display]: Create source at the same tag, `content/redstone/displayLink/source/AccumulatedItemCountDisplaySource.java`, `ItemThroughputDisplaySource.java` and `displayLink/DisplayLinkBlockEntity.java` (the `Source` tag).
[^tunnel]: `com/simibubi/create/content/kinetics/belt/transport/BeltTunnelInteractionHandler` in the Create jar (`flapTunnelsAndCheckIfStuck` calls `DisplayLinkBlock.sendToGatherers` with `AccumulatedItemCountDisplaySource`); it is the only caller found by a search of the jar.
[^kjs-be]: `minecraft/mods/kubejs-neoforge-2101.7.2-build.377.jar`, bytecode: `dev/latvian/mods/kubejs/block/BlockBuilder` (`blockEntity`), `block/entity/BlockEntityInfo`, `BlockEntityAttachmentHandler` (`inventory`), `InventoryAttachment` (type `KubeJS.id("inventory")`), `KubeBlockEntity` (`tick`, `data`, `attachments`).
[^kjs-ev]: Same jar: `plugin/builtin/event/BlockEvents` (`blockEntityTick`), `ServerEvents` (`tick`), `LevelEvents`, `core/WithPersistentData`, `core/MinecraftServerKJS`.
[^numis]: `minecraft/mods/CreateNumismatics-1.1.0+neoforge-mc1.21.1.jar`, bytecode: `dev/ithundxr/createnumismatics/content/vendor/VendorBlockEntity` (`trySellTo` and `tryBuyFrom`, both taking a `Player` and an `InteractionHand`) and `VendorBlockEntity$Mode` (`SELL`, `BUY`).
[^ftbq]: `minecraft/mods/ftb-quests-neoforge-2101.1.38.jar`, bytecode: `dev/ftb/mods/ftbquests/block/neoforge/NeoForgeTaskScreenBlockEntity` and its `TaskItemHandler#insertItem` (calls `ItemTask.insert`).
[^spark-cmd]: `minecraft/mods/spark-1.10.124-neoforge.jar`, string constants and bytecode of `me/lucko/spark/common/command/modules/SamplerModule` (`registerCommands`, `profilerStart`, `profilerStop`, `handleUpload`, `getExportProps`), `TickMonitoringModule`, `HealthModule`, `GcMonitoringModule`; `sparkc` in `me/lucko/spark/neoforge/plugin/NeoForgeClientSparkPlugin`.
[^spark-file]: Same jar: `me/lucko/spark/common/SparkPlatform#resolveSaveFile` (plugin directory, name, `-`, date as `yyyy-MM-dd_HH.mm.ss`, `.`, extension; called with `profile` and `sparkprofile`) and `me/lucko/spark/neoforge/NeoForgeSparkMod` (config directory = `FMLPaths.CONFIGDIR` plus the mod ID).
[^ctrains]: Create source at the same tag, `infrastructure/config/CTrains.java`.
[^pack-create]: `minecraft/config/create-server.toml` in this worktree; `# Default:` comments in the file are written by the mod.
[^pack-cpl]: `minecraft/config/create_power_loader-server.toml` in this worktree.
[^pack-coe]: `minecraft/config/createoreexcavation-server.toml` and `createoreexcavation-common.toml` in this worktree.
[^pack-mmr]: `minecraft/config/modular_machinery_reborn/base/common.toml`, `parallel_hatch.toml` and `item_bus.toml` in this worktree.
