# The gas mod: plan for moving the gas system from KubeJS to a Java mod, with gaslogging (draft 2, 2026-11-26)

A plan only. Nothing is built, nothing in the pack changed, nothing is committed. Working name in this document: **the gas mod**, mod ID written `<gasmod>` (the name is question 1 in section 10).

Marks: **[checked]** = read in an installed jar or pack file during this session; **[carried]** = taken from `blocklogging-mod-plan.md` or `gases-agricraft-fluidlogging.md` (their own checks and survey links apply); **[unverified]** = my belief, to confirm in the spike (M0) or during the build. Behaviour of today's system is cited from `knowledge/systems/gases.md` (called gases.md below).

## 0. Summary

- **What it is.** A NeoForge 1.21.1 Java mod that owns the gas simulation, the gas blocks and fluids, the collector, filters and Create hooks, and reads everything else (gases' behaviour, reactions, intakes, sensors, masks, detectors, hosts) from datapack JSON that `/reload` applies. The pack keeps its gases under its own `faetouched:` IDs, so existing worlds, recipes, quests and tanks keep working with no data fixer.
- **Recommended storage: hybrid.** Gas in open air stays what it is today, a layered cloud block (`faetouched:<gas>_cloud[layers=1..8]`). Gas inside a host block (gaslogging) lives in a sparse per-chunk layer, a NeoForge chunk data attachment. One accessor (`GasAccess`) hides which store a cell is in, so every rule of the simulation is written once.
- **Why hybrid.** Cloud blocks give native rendering under Sodium and Iris, light, saving, sync, `/setblock`, structure and worldgen placement, and visibility to other mods, all for free and all already tested in this pack. A storage layer for *all* gas would have to rebuild each of those, with custom rendering of big clouds as its largest risk. A layer for logged gas only is small and sparse, which is the case the event renderer suits.
- **Gaslogging in one sentence.** A host in `hold` mode is an ordinary simulation cell with room for 8 layers whose gas happens to be stored in the chunk layer; moves, swaps, pressure, reactions, collectors, sensors, fans and entity effects reach it through the same accessor as a cloud cell. Today's pass-through stays as the other host mode, `pass`.
- **Mixins: none planned.** Milestone 1 (parity) needs none: a Java `Block` subclass gets the callbacks the script lacked. Gaslogging needs none either, because a logged gas entry is validated whenever the engine or the renderer reads it, and stale entries are harmless for a gas (section 7). One optional mixin is costed as a fallback, and one optional compat mixin into AgriCraft, each only if a test shows the need.
- **What goes away with KubeJS.** Rhino overload traps, renamed and hidden methods, two script copies sharing `global` maps, no kinetic blocks, no replaceable switch, same-block face culling, no neighbour-update hook (`/setblock` gas waking a minute late), the player-area fan scan, and the Node stub's blind spots.
- **Order.** M0 spike, M1 parity cut-over (one atomic pack commit), M2 gaslogging, M3 extensions. The pack is never without gases: the KubeJS system runs until the commit that swaps it.

## 1. Architecture

### 1.1 Where gas lives: the options

| | A. Cloud blocks only (today) | B. Own layer for all gas, no blocks | C. Hybrid: blocks in air, layer in hosts (**recommended**) |
|---|---|---|---|
| Gas inside a host | impossible: one block per position | natural: one store | the layer, behind one accessor |
| Rendering | native block models; Sodium's own mesher | all custom, through `AddSectionGeometryEvent` (Sodium's fallback path [carried]) or a level-stage renderer: translucent sorting, Iris shaders and big clouds are all untested | native for clouds; custom only for logged cells, which are sparse |
| Light (glimmermist, block light 7) | free | needs a light-engine hook (ScalableLux replaces that engine: high risk [carried]) | free for clouds; logged gas gives no light |
| Entities | `entityInside` on the block | own check per living entity | `entityInside` for clouds; own check only in chunks with logged gas |
| Explosions | vanilla destroys clouds; the event primes explosive ones | own handling for everything | as today, plus one lookup for logged cells |
| Other mods | see a block: AgriCraft `block_conditions` [carried], structure templates, `/fill`, worldgen features can place gas pockets, Create treats cells as replaceable | see nothing; water and blocks would coexist with gas unless more hooks displace it | see clouds as blocks; see logged gas only through the API |
| Cost of a change | a `setBlock` (flags 18 for a layer change): section write, packet, remesh | an array write, own packet, own remesh | as A for clouds, as B for logged cells |
| Save | chunk palettes (the cheapest form for dense gas) | attachment on every chunk with gas | palettes, plus an attachment only on chunks with logged gas |
| Existing worlds | untouched | every cloud block must be converted | untouched |
| Mixins | none | several (block changes, fluids, light) | none planned |

- **B is rejected for now**, not forever. It is the cleaner model (one store, several gases a cell possible later), but it trades tested vanilla machinery for custom code in the exact places the pack's performance mods are most fragile, and it would make milestone 1 a rewrite rather than a port. The engine is written against an interface (1.2), so B stays reachable if block-update cost ever proves to be the bottleneck.
- **A alone can't do gaslogging**, which is the request.

### 1.2 The shape of the code

```
engine/      pure Java, no Minecraft classes: queue, update rules, reactions, pressure, drift, settle, fans' cell logic
             talks to the world only through GasWorld (cells as ints, positions as longs)
world/       GasWorld for a ServerLevel: GasAccess (clouds + logged layer), wakes, chunk events, saved bits
content/     GasCloudBlock, the fluids and fluid types, collector, filters, vent (when Create is present)
data/        codecs and reload listeners: gas, reaction, condition, host, intake, sensor, mask, detector, transform
logging/     the chunk attachment, its sync payloads, the client copy, the renderer
compat/      create/, kubejs/, curios/, jade/, emi/, agricraft/: each loaded only when its mod is
api/         the stable Java API (section 3.6)
```

- **Why a pure engine.** The stub tests already treat the script as logic over a fake level. A Java engine with no Minecraft imports runs under plain JUnit in milliseconds, with a seeded random source, and is where every stub case and mutant is ported (section 5.3). The game-facing half is thin and tested with NeoForge GameTests.
- **A cell, to the engine**, is one of: `OPEN` (air or another replaceable non-gas block), `GAS(g, layers)`, `HOLD(g or none, layers)` (a host that stores gas: treated as open or gas with room 8, plus a `logged` flag), `PASS` (today's permeable block), `SOLID`. The classifier is cached per block state and cleared on reload, as the script's permeable cache is.

### 1.3 Scheduling

- **One `GasLevel` per `ServerLevel`**, created on first use and dropped on `LevelEvent.Unload`. No statics that outlive a world: this removes the "second world inherits the first's queue" class of bug by construction.
- **The queue** keeps today's meaning (a cell is due at a game time; a queued cell keeps its place) with cheaper parts: a timing wheel of `LongArrayFIFOQueue` buckets indexed by due tick, and a `Long2LongOpenHashMap` of member positions to due time (fastutil ships with Minecraft). Positions are packed longs, so the hot loop allocates nothing. Delays are short (3 to 24 ticks, settle 20, retries 10), so a 64-slot wheel with an overflow map covers them.
- **The cap stays, as two numbers.** `updates_per_tick` (64, today's value, so parity tests compare like with like) and a time budget (`max_ms_per_tick`, checked every 16 updates). Both are config values; raising the count is a tuning step after spark shows what Java affords (section 6). Dimensions still take turns from a rotating start; the pressure cap (192 visits), ignition cap (2) and airflow budget (512 reads) carry over as config values.
- **Server thread only.** Every read and write of the simulation runs in `ServerTickEvent.Post`. C2ME moves chunk generation and I/O off-thread, not level ticking [carried]. The two places another thread touches gas data are the chunk save (may run off-thread under C2ME's `async_serialization` [carried, unverified]) and the client's meshing workers; both read immutable snapshots of the logged layer, never the live maps.

### 1.4 Chunk loading, unloading and the queue across restarts

- **Don't save the queue; rebuild it on load.** Today random ticks rebuild it, which takes about a minute per cell. In Java, `ChunkEvent.Load` [checked: class present] finds a chunk's gas cheaply: a section whose palette holds no cloud state is skipped with one palette test, and the logged layer lists its own cells. Found cells are woken over the next ticks with a small jitter, so a restart resumes gas within seconds and no stale saved queue can exist. Random ticks stay as the backstop.
- **Why not save it:** a saved queue buys only the exact due tick of each cell (at most 24 ticks of difference) and costs a file that can disagree with the world after a crash.
- **Borders.** A cell whose chunk doesn't tick counts as solid, as today (`shouldTickBlocksAt`). When a chunk starts ticking (`ChunkEvent.Load`, `ChunkTicketLevelUpdatedEvent` [checked: class present]) the gas in the facing edge columns of its neighbours is woken, so gas that stalled at a border moves on. Entries whose chunk stopped ticking are dropped when popped.
- **Small state that is saved**, in a per-level `SavedData`: the open pipe ends' mB remainders (under 125 mB each, lost on restart today). Settle timers restart on load (1 s). Fans are found from `ChunkEvent.Load` (the chunk's block entity map) and place events, replacing the player-area scan.

### 1.5 The cloud block in Java

`GasCloudBlock` keeps the ID, the `layers` property and every property of today's block (no collision, empty outline, replaceable, push reaction destroy, no drops, translucent). What a Java block adds:

- `onPlace`, `neighborChanged` and `updateShape` wake the cell and its neighbours, so gas placed by `/setblock`, `/fill`, a structure or worldgen moves at once. Today only a random tick finds it.
- `onRemove(state, level, pos, newState, moved)` tells the engine what replaced the gas: forget its marks (as the script does lazily), and, with gaslogging, move its layers into the new block if that block is a `hold` host (section 2.4).
- `skipRendering` can compare the neighbour's layers, which a model's `cullface` can't: side faces between two equal cells of one gas can be culled and those between unequal cells drawn. That removes the "faint grid" trade-off gases.md records. It is a visual change, so it is listed as an author's call (section 10), not part of parity.
- `entityInside` applies effects and the scald as today; the mask check calls Curios' API directly [checked: `CuriosApi` present in curios 9.6.1].

## 2. Gaslogging

### 2.1 Hosts: two modes, data-driven

A **host rule** (section 3.4) names blocks by ID or tag and gives a mode:

- `pass`: today's permeable block. Gas crosses a run of them in one step and never rests inside. Nothing is stored. This is the default for everything in `#faetouched:gas_permeable`, so milestone 2 changes no behaviour until a rule says otherwise.
- `hold`: gas rests inside. The cell has room for 8 layers of one gas.

Which blocks get which mode is the author's design call (question 9). The engine handles any mix: a `pass` run ends at a `hold` cell as it ends at air.

- **Capacity is fixed at 8 layers** in version 1. A per-host capacity (a fence holding 2) breaks the whole-cell density swap, which trades up to 8 layers, and would need partial swaps or blocked swaps that strand light gas under heavy. The save format leaves room for it.
- **A host with a fluid in it** (a waterlogged fence, lava-logged crop sticks) holds no gas: the classifier reads the state's own fluid and treats the cell by the rule's `when_fluid` (`solid` by default; `pass` keeps today's behaviour for the permeable tag). Gas already inside when the host becomes waterlogged is pushed out through `gasAdd`; what finds no room is lost, as when a bucket is emptied into a cloud today.
- **Refused as hosts**, with a message at reload: air, cloud blocks, blocks whose default state is a full opaque cube (gas inside stone would be invisible and unreachable), and fluids' own blocks.

### 2.2 Storage

- **A chunk data attachment** [carried: NeoForge 21.1.265 saves chunk attachments itself], absent on chunks with no logged gas. Per section with content: a `Short2ByteOpenHashMap` from the packed local position (12 bits) to `gas index << 4 | (layers - 1)`. About 3 to 6 bytes a cell in memory.
- **Saved by name.** The codec writes a small palette of gas IDs per chunk and cells against it, plus a `version`. Today a cloud state's engine code is its gas's table index, which is why the table's order is frozen; the saved form must not inherit that. An unknown gas ID on load is dropped and counted in one log line per chunk.
- **Fast "nothing here" test.** `GasLevel` keeps a `LongOpenHashSet` of chunk positions that hold logged gas. The entity check, the classifier and the renderer consult it first, so a world with no logged gas pays one hash probe in the paths that could pay more.
- **Simpler than the general logging plan** because there is one kind of content with one known shape: no palette of arbitrary block states, no per-rule behaviour flags, no fluid exposure, no block entities, no drops, no break order, no insertion by hand. The whole "what does a logged block do" table of that plan (its section 2) collapses to "it is a gas cell".

### 2.3 How each part of the simulation treats logged gas

| Part | Treatment |
|---|---|
| Moves, spread, flow, pressure, drift | A `hold` cell is a cell. Straight, spread and flow moves enter and leave it like air. The diagonal move treats `hold` hosts as open and `pass` hosts as solid (today's rule for permeable blocks). Pressure walks through `hold` cells as through gas |
| Density swap | Works across stores: a cloud above a logged cell trades places with it through the accessor. Target written first, rolled back if the second write fails, as now |
| Reactions | Logged gas reacts with its six neighbours as any gas does. New partner kind `host`: the block the gas is inside, with block results `at: 'host'` (carbon dioxide inside crop sticks fertilizes that crop; chlorine inside leaves could wither them). No rule uses it until the author adds one |
| Settling | A full logged cell of a settling gas can't become a fluid source inside a host. Rule: if the host is waterloggable and the fluid is water, set `waterlogged=true` and remove the gas (condensate waterlogs a fence); otherwise the gas doesn't settle there and stays gas. Author's call (question 9c) |
| Ceiling and void failsafe | Unchanged: they test the position |
| Entity effects | For clouds, `entityInside`. For logged cells, `EntityTickEvent.Post` [checked: class present] on living entities: one set probe for the entity's chunk, then the cells at its feet and eyes. Same effect code, mask check and scald timer |
| Collector, sensors, lamp, filter ray | Read through the accessor, so they take from, count and see logged gas with no extra code. The filter's ray already passes permeable blocks; it now also stops at a `hold` cell with gas |
| Vent and `gasAdd` | A `hold` cell with room accepts gas, so a vent can release into crop sticks beside it |
| Fans | Create's air current stops at the first block with a collision shape (gases.md), so a straight current only ever contains hosts without collision; gas in those moves with the current through the accessor. The nozzle's search counts `hold` hosts as cells and `pass` hosts as solid, as now |
| Explosions | A logged cell at an affected position follows the cloud rule: an explosive gas is primed, any other is destroyed. If the host survives the blast the same applies |
| Vibrations, bleaching | Unchanged: they act on positions |
| Light | Logged gas emits none (glimmermist glows only as a cloud). Stated limit, not a bug |
| Queue and wakes | Positions only; nothing in the queue knows the store. Rule E's reads go through the classifier |

### 2.4 When the host changes

The rule: **gas doesn't ride with blocks. It stays at its position, and what is there afterwards decides its form.**

| Event | Result |
|---|---|
| Host broken (player, explosion, `/setblock air`) | The cell is now air: the logged gas becomes a cloud block there with the same layers, like water staying when a waterlogged fence is broken |
| Host replaced by another `hold` host, or its state changes (a fence reconnecting, a crop growing) | Nothing: storage is by position, not by state. AgriCraft's crop changes state often (its `light` property alone has 17 values [carried]); none of it costs anything |
| Host replaced by a `pass` host, a solid block or a fluid | Gas is pushed out by `gasAdd` into neighbouring cells; what finds no room is lost (parity with "a block placed in a cloud destroys it"; displacement is the kinder rule and is cheap here) |
| A `hold` host is placed into a cloud | `GasCloudBlock.onRemove` sees the new state and moves the cloud's layers into the logged layer. So crop sticks or a fence placed in gas keep the gas |
| Piston moves the host | The gas stays behind and becomes a cloud. A host pushed *into* a cloud: the piston destroys the cloud first (push reaction destroy), so that gas is lost, as today. Carrying it is possible later with `PistonEvent.Pre` [checked: class present]; not planned |
| Create contraption assembles the host | Same as broken: the gas stays in the world as a cloud. On disassembly into a cloud, the `onRemove` rule applies |
| Chunk unloads and loads | Saved in the attachment; woken on load (1.4) |
| Host rules change on `/reload` | Entries whose block no longer has a `hold` rule are treated as "host replaced": released or pushed out when next validated. A reload never deletes gas silently |

**How the change is noticed, without a mixin** (section 7 has the reasoning): three layers, each covering the last one's gaps.

1. **Events**: `BlockEvent.BreakEvent`, `EntityPlaceEvent`, `FluidPlaceBlockEvent`, `NeighborNotifyEvent` (fires for any block change made with the neighbour-update flag, which players, pistons, explosions, fluids, falling blocks, `/setblock` and `/fill` all use [checked: the classes are present, and NeoForge's hook `onNeighborNotify` is referenced from the patched `Level` and `ServerLevel`; which callers pass that flag is unverified]), `ExplosionEvent.Detonate`. A hit on a position in a chunk with logged gas queues a revalidation for the end of the tick.
2. **Validation on every read.** The accessor checks that the block at a logged entry's position still classifies as `hold` before returning it. The engine can never act on a stale entry.
3. **A slow sweep**: each tick a few logged entries per level are validated round robin, so an entry nothing reads and no event announced is still corrected within seconds.

The client validates too: its renderer draws a logged entry only where the client's own block at that position is a `hold` host (or air, drawn as the cloud it is about to become), so a stale entry is never visible.

### 2.5 Sync and rendering

- **Sync** [carried, simplified]: not NeoForge's attachment sync (it resends the whole value per change). Two optional payloads: the chunk's logged cells on `ChunkWatchEvent.Sent` (only chunks that have any), and one delta payload per chunk per tick of `(position, gas, layers)`. Gas definitions and host rules are sent on `OnDatapackSyncEvent` [checked: class present] (login and after `/reload`).
- **Rendering**: `AddSectionGeometryEvent` [checked: class present; Sodium 0.8.14-beta.2 honours it, carried]. Per logged cell the renderer draws the gas's layer model, inset slightly so its faces don't lie in the host's planes, tinted, in the translucent layer. A host rule may set `render: model | none`; `none` is right for dense hosts where the gas can't be seen anyway and costs nothing.
- **Fallback if the spike shows trouble** (translucent sorting under Sodium's fallback path, or an Iris shader pack): draw logged gas from cached buffers in `RenderLevelStageEvent`, which doesn't pass through any chunk mesher. Both renderers sit behind one interface. Iris 1.8.14-beta.1 is installed [checked: modlist], so this is tested, not assumed.

### 2.6 How logged gas looks to other mods

- **By default: invisible.** `Level.getBlockState` returns the host, `getFluidState` the host's own fluid. Nothing can be confused by gas it can't see. This is deliberate: the general plan's hook on `LevelChunk.getFluidState` (which Lithium overwrites [carried]) is **not** taken. Exposing a gas fluid there would also switch on NeoForge's per-fluid-type entity logic (swimming, drowning) for every entity touching a host [unverified in detail], and the hazard in the AgriCraft notes (a gas fluid's legacy block is air, so a fluid tick would place air into neighbours [carried]).
- **Through the API**: `GasApi.get(level, pos)` answers for clouds and logged gas alike (section 3.6); KubeJS scripts get the same call.
- **Jade**: a plugin line on a host holding gas ("Chlorine, 3 layers") [checked: `IWailaPlugin`, `IServerDataProvider` present in jade 15.10.6].
- **AgriCraft crop requirement**, the named use case. Three routes, cheapest first:
  1. **Works at milestone 2 with no AgriCraft code**: crop sticks (`agricraft:crop`, already in the pack's extra IDs) become a `hold` host, and a reaction with partner `host` gives the crop growth ticks or holds it back. The requirement is real in play but invisible in AgriCraft's tooltips and EMI pages.
  2. **A compat growth condition**: AgriCraft's `AgriGrowthConditionRegistry` extends `AgriRegistry`, which has a public `add` [checked in the 4.0.30 jar]. A `gas` condition registered there would show as a requirement. Whether plant JSON can name a condition AgriCraft's codecs don't know is [unverified], and decides this route.
  3. **A compat mixin into AgriCraft** where `fluid_condition` reads the fluid at the crop [carried: `AgriGrowthConditionRegistry`, source lines 142 to 161], answering with the logged gas's fluid for that one read. Narrow, but tied to AgriCraft's version; only if route 2 fails and the author wants the tooltip.
  - `block_conditions` (gas as a cloud block under the soil) works today and keeps working, with no logging at all [carried].

## 3. Data-driven definitions

### 3.1 The one thing that can't be reloaded

Blocks and fluids are registered once, at start-up, before any datapack exists. So a gas has two halves:

- **Identity** (start-up, a restart to add one): the gas's ID. The mod registers `<ns>:<path>` (fluid and fluid type), `<ns>:flowing_<path>` and `<ns>:<path>_cloud` for it, in the namespace the pack names: `faetouched:steam` stays `faetouched:steam`. Two ways to declare, feeding one list: a file `config/<gasmod>/gases.json` (works with no KubeJS), or a KubeJS start-up event (section 3.5). KubeJS loads its plugins and runs the start-up scripts inside its own mod constructor [checked: `dev.latvian.mods.kubejs.KubeJS.<init>` calls `KubeJSPlugins.load`, then `StartupScriptManager.reload`], and NeoForge fires `RegisterEvent` only after every mod is constructed [unverified, from memory], so script declarations should arrive in time; the spike confirms it in the running pack. The config file is the route that needs no KubeJS.
- **Behaviour** (datapack, `/reload` applies): everything else.

This is the same line the pack lives with today (the gas table is a start-up script), moved so that only the ID needs the restart.

### 3.2 Files

All under `data/<namespace>/<gasmod>/<kind>/<name>.json`, each with a codec, each validated at reload.

| Kind | Replaces | Fields (today's names kept where they exist) |
|---|---|---|
| `gas` | `GAS_TABLE` | `density`, `interval`, `ceiling` (`"top"`, a Y, or absent) with per-dimension overrides (the Nether's 120), `drift`, `tint`, `light`, `effects` (mob effects; `damage` with `amount`, `every`), `settles` (`into`, `after`, `ultrawarm`), `temperature` |
| `reaction` | `GAS_REACTIONS` | `gas`, `with` (list of `{gas}`, `{block, state, source, growing}`, `{fluid}`, `{condition}`, new `{host}`), `min_layers`, `chance`, `consume`, `consume_other`, `result` (`{gas, layers | ratio, at}`, `{block | state | tick | fluid, at}`), `when_full`, `effect` (`explode`, `particles`), `transform` (bleach), `vibration`, `skip_ultrawarm`, and **`priority`** |
| `transform` | `GAS_BLEACH` | an ordered list of source (ID or tag) to plain block, with `except` |
| `host` | the `gas_permeable` tag | section 3.4 |
| `intake` | `GAS_INTAKES` | `gas`, `block`, `every`, `conditions` |
| `sensor` | `GAS_SENSORS` | `block`, `gas`, `faces`, `min_layers`, `min_faces`, `spend`, `every`, `property` |
| `mask` | `GAS_MASKS` | `item`, `gases` |
| `detector` | `GAS_DETECTORS` | `item`, `signals` (gas to signal) |

- **`priority` is new and needed**: today a gas's rules are tried in table order, and files have no order. The export script (5.2) numbers them from the table.
- **`light` and `tint`** are behaviour fields with a limit: light is applied to cells written after the reload (the light engine only rechecks changed blocks), tint re-renders at once.
- **Conditions** are a small registry of named tests: the seven built in (`always`, `ultrawarm`, `day`, `sky`, `storm`, `warm`, `snowy`), parameterised ones that cost nothing to add (`biome_tag`, `dimension`, `y_range`, `light`), and ones a mod or a KubeJS script registers.
- **Sensors without tick hooks.** Today a sensor needs a KubeJS block entity that ticks. In Java the engine knows when a gas cell changes, so it looks at the six neighbours for a block with a sensor rule (one map lookup by block) and schedules that position's reading, at most once per `every`. Any block can be a sensor target, including MBD2 machines; machines can also call `GasApi.sense` themselves.

### 3.3 Reload, validation, errors

- `AddReloadListenerEvent` [checked: class present] loads the files; **not** a datapack registry, which would sync for free but only loads with the world, and tuning numbers by `/reload` is how the pack works today (the interval scale lives in the server script for that reason).
- **One file's error never drops the rest.** Each bad file is skipped with a message naming the file, the field and the reason ("reaction faetouched:recombination: with[1].gas names unknown gas 'faetouched:reak'"), sent to the log and to operators in chat after the reload, with a count. A gas ID with no behaviour file is inert and reported; a behaviour file with no registered ID says to add the ID and restart.
- Cross-checks the script does at load are kept (an explode effect on a block result is dropped, a fluid result needs 8 layers, radius 1 to 4, known vibration names), and `/gas validate` reprints the report.
- **Global tuning** (the interval scale, the caps, drift defaults, reaches) lives in one `data/<gasmod>/<gasmod>/settings.json`, so it is reloadable like the rest; machine-level switches (simulation on or off, the time budget) in the mod's server config.

### 3.4 Host rules

```json
{
  "blocks": ["#minecraft:fences", "agricraft:crop"],
  "mode": "hold",
  "gases": "#faetouched:gases",
  "when_fluid": "solid",
  "render": "model"
}
```

- One-line route: the block tags `#<gasmod>:gas_passable` and `#<gasmod>:gas_holding` need no rule file. The pack's existing `#faetouched:gas_permeable` is included in the first by the pack's own tag file, so nothing is renamed.
- `gases` (optional) limits which gases a host holds; others treat it by `otherwise` (`pass` or `solid`).
- A block matched by two rules takes the one naming its ID over one naming a tag, then the higher `priority`; the loser is reported once.

### 3.5 KubeJS integration

A plugin class inside the mod, listed in `kubejs.plugins.txt`, loaded only when KubeJS is [checked: `KubeJSPlugin` has `registerBindings`, `registerEvents`, `registerBuilderTypes`, `generateData`, `generateAssets` in 2101.7.2].

- **Start-up**: `GasEvents.registry(e => e.create('faetouched:steam'))` declares an identity (timing: 3.1).
- **Reload-time**: `GasEvents.gases`, `GasEvents.reactions`, `GasEvents.hosts`, and so on, fired after the JSON is parsed: `e.add({...})`, `e.remove(id)`, `e.modify(id, r => ...)`. Entries added here go through the same validation and error report as files. A pack dev can therefore keep the tables in a script, as now, or in JSON, or mix them.
- **Run-time events**: `GasEvents.reactionFired` (rule ID, level, position, layers: the hook for quests and advancements), `settled`, `released` (logged gas left a host), `sensorChanged`.
- **Binding `Gas`**: `Gas.get(level, pos)`, `Gas.add(level, pos, gasId, layers)` (returns the layers not placed, like `gasAdd`), `Gas.take(level, pos, layers)`, `Gas.sense(level, pos, spec)`, `Gas.wake(level, pos)`, `Gas.condition(id, fn)`.
- **Designed against Rhino's traps** (`.claude/rules/kubejs.md`): every bound method has one signature and one name; positions are `BlockPos` only, IDs are strings, numbers are `int`; nothing is overloaded, nothing takes a functional interface next to a wrapped type. A script callback registered as a condition runs on the server thread inside the gas tick, and the docs say what that costs.

### 3.6 Java API

`GasApi.get`, `add`, `take`, `sense`, `wake`, `isHost`; events on the NeoForge bus mirroring the KubeJS ones (`GasReactionEvent`, `GasSettleEvent`, `GasReleaseEvent`); registries for condition types and reaction effect types. Small, in its own package, stable from 1.0.

## 4. Machines and items

| Thing | Today | Plan |
|---|---|---|
| Cloud blocks, gas fluids | KubeJS | The mod, same IDs (pack-declared identities) |
| Collector `faetouched:gas_collector` | KubeJS block entity with tank and slot attachments | A Java block entity in M1: 4000 mB tank through `RegisterCapabilitiesEvent` [checked: class present], filter slot (hoppers from top and bottom), a real menu and screen in place of the title-text view, cloud and rime intake |
| Filters | KubeJS items, gas in custom data | Java items with a data component; the legacy `faetouched_gas` custom-data key is read once and converted |
| Mask, lamp | KubeJS items | **Stay pack items.** The mod only reads `mask` and `detector` rules naming any item, so quest rewards stay pack content. The lamp's look moves from rewriting custom model data each second to a client item property fed by a synced reading, which removes the "lamp carries a component a fresh lamp lacks" open question |
| Create open pipe ends | `CreateEvents.pipeFluidEffect` | `OpenPipeEffectHandler.REGISTRY` directly [checked: `com.simibubi.create.api.effect.OpenPipeEffectHandler`, with `apply(Level, AABB, FluidStack)`, in Create 6.0.10]. Same 125 mB banking; the bank is saved and can be capped (the open "no backpressure" question) |
| Fans and nozzles | Script reading `EncasedFanBlockEntity.airCurrent` | The same fields from Java [checked: `EncasedFanBlockEntity`, `AirCurrent` present], found on chunk load |
| Gas vent `faetouched:gas_vent` | Multiblocked2 kinetic machine, ticked from the script | **M1: stays the MBD2 machine**, its tick a five-line KubeJS shim calling `Gas.add`. **M3 (author's call): a native Create kinetic block** (`DirectionalKineticBlock` and `KineticBlockEntity` [checked: present], stress through `BlockStressValues` [checked: `com.simibubi.create.api.stress.BlockStressValues`]), which removes the cancelled-UI trick, the view trait and the wrench workaround |
| Tank views | KubeJS screens with orphan sweeps | The collector's own menu (vanilla closes it when the block goes). The vent's view stays as it is until the vent goes native |
| `/gas` and `/gas debug` | Script commands, about 1,100 lines of rig builder | `/gas <layers> [gas]`, `/gas get`, `/gas validate`, `/gas pause` in Java. The rig builder stays a KubeJS script on the `Gas` binding in M1 (it only places blocks and signs), and is the first real user of the binding |
| Recipes, tags, vermilion compacting | Script | Stay pack content (KubeJS recipes with `faetouched:` IDs, the pack's rule) |
| Jade | Jade's own fluid-handler readout | The same for the Java collector, plus the logged-gas line (2.6) |
| EMI | none | M3: a category listing reactions and intakes from the loaded rules [checked: `EmiPlugin`, `EmiEntrypoint`, `EmiRegistry` present in emi 1.1.24] |

- **Why the vent waits.** It is the newest, most hand-fitted piece (MBD2 file generator, facing rules, wrench cases), it works, and a native replacement changes its block entity format, so placed vents would lose their tank and perhaps their facing [unverified: MBD2's saved property names]. Nothing in milestones 1 or 2 needs it replaced. Decision 0013 (factories use MBD2) is about factories; the vent landed in MBD2 only because KubeJS couldn't make a kinetic block, so going native doesn't contradict it, but it is the author's call.
- **Create is optional to the mod, required by the pack.** Everything Create-specific sits in `compat/create` and loads only with Create, so the engine stays usable (and testable) without it.

## 5. Migration

### 5.1 IDs: nothing changes for gases; aliases for the rest

- **Gases keep `faetouched:` IDs** because the pack declares them (3.1): cloud blocks in saved chunks, fluids in Create tanks and pipes, the `faetouched:gases` tag, `block_conditions` in AgriCraft data, quest and recipe references all stay valid. The `layers` property is the same vanilla property. **No data fixer.**
- The mod registers into a namespace that isn't its own mod ID, as KubeJS does today. NeoForge allows it [unverified: whether it logs a warning per entry]; the spike confirms.
- **Mod-owned things** (collector, filters, later the vent): two choices, question 2 for the author. (a) Register them in the pack's namespace too, by config, so `faetouched:gas_collector` stays. (b) Give them the mod's namespace and add registry aliases from the old IDs: `DeferredRegister.addAlias(from, to)` exists in NeoForge 21.1.265 [checked], so placed blocks and held items load under the new ID, and the pack's recipes and quests are updated by search (`tools/where-said.js`). (b) is the normal shape for a mod others could use; (a) is zero churn.
- **Block entity data**: the Java collector reads KubeJS's saved layout for its tank and slot once on load [unverified: the exact NBT keys, read from a saved chunk in M1], so collectors keep their contents and filters.
- **Resources**: the cloud blockstates and models already live in the pack's assets under `faetouched:` and keep working unchanged. The gas fluids lose KubeJS's built-in `thin_fluid` textures; the mod points them at vanilla's water textures with the gas tint, so no art is needed. **Art list for the author: none new in M1.** (M3 option: the mod generates a blockstate and name for a newly declared gas, so a pack dev writes no resource file.)

### 5.2 Order of steps

1. **In the mod's repository**: build the engine and its tests; export today's tables to JSON with a Node script that loads the start-up script under the existing stub and writes one file per entry (17 gases, 40 reactions, 2 intakes, 1 mask, 1 detector, 1 transform, the permeable tag: the counts are the check).
2. **In the light test instance**, not the main pack: the mod with the KubeJS gas scripts removed; GameTests, the rig, a copy of a real world.
3. **Cut-over, one task branch, one merge**: add the jar and the data files; delete the gas registrations from `startup_scripts/faetouched_gases.js` (keeping the mask, the lamp and the three reaction fluids, which aren't gases); replace `server_scripts/faetouched_gases.js` with the vent shim, the rig script, the tags and the recipes. The two can't coexist, since both would register `faetouched:steam_cloud`, so the swap is atomic. Rolling back is reverting that merge: worlds are valid under either side.
4. **After the author's in-game pass**: retire the stub tests' engine cases (the Java tests replace them), keep the specs as history, update gases.md, the rules file and the lessons.

**The pack is never without gases**: until step 3 merges, the KubeJS system is the system.

### 5.3 Parity testing

- **Port the stub cases to JUnit against the pure engine**, one test class per stub area (`sim-test5.js` and the `mutants-*.js` areas: drift, fans, pump, sculk, signs, top, view, bleach, cond, qg4, qg5). The in-memory `GasWorld` is the stub's fake level in Java.
- **Three kinds of comparison**, because a line-for-line trace match isn't achievable everywhere:
  1. *Deterministic cases* (chance 1, drift 0): the Java end state must equal the JS stub's end state cell for cell. A shared tiny generator (the same 32-bit PRNG written in both languages) extends this to seeded cases wherever the port keeps the script's order of random draws, which a first, literal port should.
  2. *Invariant cases*: mass conserved, no lighter gas under a denser one, queue drains, no gas outside the rig, pressure levels a chamber. Run over many seeds (the lessons say 6 to 16, and that seeds must actually vary).
  3. *Statistical cases* (intake rates, R20's share, drift spread): the same bands the stub uses.
- **Mutants**: the control's idea carries over as PIT mutation testing on the engine package, run per area while iterating. This replaces the 45-minute control for engine logic; it doesn't touch `control-par.js`, which nobody runs as part of this plan.
- **GameTests** [checked: `RegisterGameTestsEvent` present] for what only the game shows: `/setblock` gas wakes at once, chunk reload resumes gas, effects and the mask, the collector with pipes, an open pipe end, a fan and nozzle, explosions priming hydrogen, sculk frequencies, settle into each fluid.
- **The author's in-game checklist** is the "Testing in game" section of gases.md, run on the rig after cut-over. Everything gases.md lists as never run in game stays listed; the port doesn't make an untested claim tested.

## 6. Performance and reliability

- **Budgets.** Engine: 64 updates a tick at cut-over (parity), then raised by measurement; target under 0.3 ms a tick on average and a hard stop at the time budget (2 ms to start). Logged-layer sync: one delta payload per changed chunk per tick. Entity check: one set probe per living entity per tick when a level has no logged gas.
- **What Java changes about cost.** No Rhino dispatch, no string keys (`'x,y,z'` map keys become longs), no `BlockPos` garbage in the hot loop, classifier results cached per state. The update count Java affords at the same tick cost is the first thing to measure; my expectation of 5 to 20 times is a guess until then.
- **What Java doesn't change.** A cloud layer change is still a block change the client must remesh. Big moving clouds cost client frame time under any design; the cap is what bounds it.
- **Profiling plan (spark)**, each with the KubeJS build as the baseline: (1) idle world, no gas: the mod's tick must not show; (2) the full rig; (3) a 30-leaf canopy with gas crossing; (4) a 4,000-layer hydrogen room ignited (the chain is capped at 2 ignitions a tick); (5) ten fans with nozzles; (6) 5,000 logged cells in view, static, then moving; (7) flying through chunks with gas under C2ME, then a restart, comparing layer counts before and after.
- **Worst cases and what bounds them**: large clouds (the update cap and time budget: gas just moves slower); explosion chains (the ignition cap); long permeable runs (64-block cap, unchanged); many logged hosts (sparse maps; `render: none` for dense hosts; the sweep is a fixed few entries a tick); wake storms (a queued cell keeps its place, so duplicates cost one map probe).
- **Failure modes.**
  - An exception inside one cell's update is caught, logged once per site with the rule and position, and that cell leaves the queue. The gas tick never takes the server down.
  - A kill switch (`/gas pause`, and a config flag) stops the simulation and leaves the world intact.
  - Bad data: section 3.3.
  - The mod removed: cloud blocks load as air and logged gas is ignored, the same loss as removing the scripts today. Hosts are untouched, because they were never changed.
  - A client without the mod can't join (it lacks the blocks), as with any content mod.
  - Crash mid-tick: gas is world state (blocks and the attachment), so it is exactly as consistent as the chunks that were saved; there is no separate queue file to disagree.

## 7. Mixins

**Planned: none.** Each place the general logging plan needed one, and why gas doesn't:

| General plan's mixin | Why gas-only logging avoids it |
|---|---|
| `LevelChunk.setBlockState` (know when any host changes) | A stale gas entry is harmless: if the host became air the gas is where it should be and only its form is wrong for a moment; if it became solid the gas is hidden. So events, validation on read and a sweep (2.4) are enough. A logged *block* with drops and behaviour couldn't tolerate that; a gas can |
| `LevelChunk.getFluidState` (expose logged fluids) | Not wanted: logged gas is deliberately invisible to vanilla (2.6). This was the general plan's top risk (Lithium overwrites the method [carried]) |
| `Level.setBlock`, light, `FlowingFluid`, `StructureTemplate` | No vanilla ticking, no light from logged gas, no flowing, no template capture |

**Costed, not planned:**

| # | Target | When it would be added | Risk |
|---|---|---|---|
| F1 | `LevelChunk.setBlockState`, inject at return, behind a per-chunk flag, queueing a position | Only if in-game testing finds a host change that events miss and the sweep's delay is visible in play | Low [carried: Lithium and ScalableLux inject there too; an inject at return doesn't collide]. Off by config |
| F2 | AgriCraft's fluid read for `fluid_condition` (compat, only with AgriCraft loaded) | Only if the author wants the gas requirement in AgriCraft's own tooltips and route 2 of section 2.6 fails | Low to medium: tied to AgriCraft's version; fails soft (the condition just doesn't see gas) |

No mixin into `LevelChunkSection`, `PalettedContainer`, `ChunkSerializer`, chunk packets, any Sodium, Lithium, C2ME, ScalableLux, ModernFix, FerriteCore or Create class. The cloud blocks add states to the block-state table exactly as they do today (8 per gas), so FerriteCore and ModernFix see nothing new.

## 8. Scope and milestones

| | Contents | Rough size |
|---|---|---|
| **M0 spike** | A throwaway build answering: does registering into the pack's namespace work cleanly; do KubeJS start-up declarations arrive before block registration in the running pack (the jar suggests yes); does `AddSectionGeometryEvent` geometry draw and sort under Sodium 0.8.14-beta.2 and an Iris shader pack; does a chunk attachment survive save, load and fast flight under C2ME; which block-change causes miss `NeighborNotifyEvent`; what NBT a KubeJS collector saves | 1 session |
| **M1 parity** | Pure engine with every rule of gases.md; cloud block, fluids; data files and reload with the error report; collector and filters; Create open pipes, fans, nozzles; mask and lamp rules; Curios; `/gas`; KubeJS plugin (binding, reload events, `reactionFired`); the vent shim and the rig script; JUnit port of the stub cases; GameTests; cut-over | Engine about 3,000 lines, data about 1,500, content about 1,200, compat about 1,200, tests about 3,000 to 4,000. Perhaps 8 to 12 sessions with reviews |
| **M2 gaslogging** | Attachment, accessor branch, host rules with `hold`, validation and sweep, sync, renderer, entity check, `host` partner, release rules, Jade line, tests for every row of 2.3 and 2.4 | About 1,500 to 2,000 lines plus tests; 4 to 6 sessions |
| **M3 extensions**, each on its own | Native kinetic vent; EMI category; generated blockstates and names for new gases; AgriCraft compat condition; layer-aware culling; raising the caps after profiling; anything from question 9 | By item |

Milestone 1 changes no behaviour on purpose (apart from the fixes that come free: `/setblock` gas waking, gas resuming after a restart, saved pipe remainders). Every design change waits for milestone 2 or 3, so a parity failure is always a port bug.

**Build set-up** (outside the pack): NeoForge ModDevGradle, Java 21, Parchment names; compile-only dependencies on Create 6.0.10, KubeJS 2101.7.2, Curios 9.6.1, Jade 15.10.6, EMI 1.1.24, AgriCraft 4.0.30, the versions in `reference/modlist.csv`. Using those APIs means building against those mods' published artifacts under their licences; nothing has been downloaded or accepted.

## 9. Risks

1. **Parity drift.** About 4,000 lines of tuned rules, many found by multi-seed tests. A port can be subtly different and still pass invariants. Countered by the literal first port, the shared generator, the cell-for-cell deterministic cases and mutation testing; still the largest risk.
2. **Rendering logged gas** under Sodium's fallback path and Iris. Two renderers planned; decided in M0, before any gaslogging code.
3. **Registering into the pack's namespace.** KubeJS does it today, so it is possible; whether NeoForge warns per entry, and whether anything keys behaviour on the namespace's owner, is checked in M0. The fallback is the mod's own namespace with aliases from the old IDs (`addAlias`, checked). If script declarations turn out to arrive late, gases are declared in the config file.
4. **A real mod to maintain**: a build, a repository, releases, updates when NeoForge, Create or KubeJS change. Zero mixins keeps this small. The jar isn't in the pack's git (jars are ignored), so how it is versioned and restored with the pack needs an answer (question 3).
5. **Event coverage of host changes.** If a mod changes blocks with flags that fire no event, logged gas there waits for the sweep. Fallback F1 exists.
6. **Scope creep at cut-over.** The temptation to fix design questions during the port. The rule in section 8 is the defence.
7. **Unverified vanilla claims.** Vanilla method bodies weren't read this session (which callers pass the neighbour-update flag; what `onRemove` sees during piston moves; NeoForge's per-fluid-type entity logic). Each is marked and belongs to M0 or the first GameTests.

## 10. Questions for the author

1. **Name and mod ID.** Candidates (none checked against Modrinth or CurseForge for clashes): Miasmata, Brume, Effluvium, Wisp, Plume. Gasworks, Gassy and Create: Smog are taken (gases.md).
2. **Is the mod general, or the pack's own?** General: gases are declared by the pack, machines live in the mod's namespace with aliases from today's IDs. Pack's own: everything is hard-wired under `faetouched:`. The plan assumes general, which costs little and matches "easy for a pack dev".
3. **Repository**: where (it must be outside the pack's repository), public or private, and how the built jar reaches the pack (a GitHub release the pack's tooling records, or a local build). Nothing has been created.
4. **Licence**: yours to choose (MIT, LGPL-3.0, all rights reserved, other). It matters before the first commit; the mod would compile against Create, KubeJS, Curios, Jade, EMI and AgriCraft.
5. **The vent**: keep the MBD2 machine for good, or go native in M3 (placed vents lose their tank contents, as at the last change)?
6. **Collector, filters, mask, lamp**: agree that the first two become Java and the last two stay pack items driven by rules? Should the mask become wearable as a helmet now that it can be?
7. **Clients**: fine that the mod is required on clients?
8. **Old tests**: once the Java tests pass, retire the Node stub and `control-par.js` for the engine, or keep them frozen as the reference?
9. **Gas design calls this makes possible but doesn't decide:**
   a. Which blocks **hold** gas and which keep **passing** it? (Leaves holding gas means a canopy fills visibly and slowly; passing is today's behaviour. Crop sticks holding gas is what the crop use case needs.)
   b. A block placed into a cloud: destroy the gas (today) or **push it aside**?
   c. A settling gas inside a host: waterlog it where it can, or never settle there?
   d. Should a gas inside a host affect the **host** (wither leaves, fertilize crops, rust, bleach wool)? The `host` partner makes each one a rule file.
   e. Layer-aware side culling (no faint grid in big clouds).
   f. A cap on the open pipe ends' bank (the standing "no backpressure" question).
   g. The update cap, once measured: faster gas, or the same pace at less cost?
   h. Natural gas pockets placed by worldgen, which now wake by themselves.
   i. Gas and breath: should some gases use up air like water does?
10. **AgriCraft**: is a gas requirement that works but isn't shown in AgriCraft's tooltips enough (2.6 route 1), or should the compat condition be pursued?
11. **Where to record this plan**: a Proposal concept in `knowledge/proposals/` (AGENTS.md's rules, awaiting a verdict), the new mod's design document in its own repository, or a short proposal linking to the design.

## 11. Notes for other sessions

- **Checked this session** (2026-11-26): NeoForge 21.1.265 universal jar: `DeferredRegister.addAlias(ResourceLocation, ResourceLocation)` and `IRegistryExtension.addAlias`; classes `AddSectionGeometryEvent`, `AddReloadListenerEvent`, `OnDatapackSyncEvent`, `RegisterGameTestsEvent`, `RegisterCapabilitiesEvent`, `ChunkEvent.Load/Unload`, `ChunkTicketLevelUpdatedEvent`, `ChunkWatchEvent.Sent`, `BlockEvent.BreakEvent/EntityPlaceEvent/FluidPlaceBlockEvent/NeighborNotifyEvent`, `ExplosionEvent.Detonate`, `PistonEvent`, `EntityTickEvent.Post`, `DataPackRegistryEvent`. Create 6.0.10: `api/effect/OpenPipeEffectHandler` (`REGISTRY`, `apply(Level, AABB, FluidStack)`), `api/stress/BlockStressValues`, `content/kinetics/fan/EncasedFanBlockEntity`, `AirCurrent`, `content/kinetics/base/KineticBlockEntity`, `DirectionalKineticBlock`, `content/fluids/OpenEndedPipe`. KubeJS 2101.7.2-build.381: `plugin/KubeJSPlugin` and its `register*` methods; the `KubeJS` constructor loads plugins, then start-up scripts. NeoForge 21.1.265 client jar: `onNeighborNotify` is referenced from `Level`, `ServerLevel` and `DiodeBlock`. Jade 15.10.6: `IWailaPlugin`, `IServerDataProvider`, `IBlockComponentProvider`. EMI 1.1.24: `EmiPlugin`, `EmiEntrypoint`, `EmiRegistry`. Curios 9.6.1: `CuriosApi`. AgriCraft 4.0.30: `api/requirement/AgriGrowthConditionRegistry` extends `api/AgriRegistry` (public `add`, `remove`, `get`). `reference/modlist.csv` has no mod with the ID `faetouched`. Only class presence and signatures were read, not method bodies.
- **Not read**: vanilla 1.21.1 method bodies; MBD2's saved state and block entity format; KubeJS's block entity NBT layout; Iris; the gas scripts' function bodies beyond their outline (behaviour is cited from gases.md); `prototypes/gases/tests` contents beyond file names. No test was run.
- **Sources reused**: `blocklogging-mod-plan.md` (storage options, mixin greps of Lithium, Sodium, C2ME, ScalableLux, ModernFix, FerriteCore, sync design, the prior-art survey) and `gases-agricraft-fluidlogging.md` (AgriCraft's fluid property, `fluid_condition`, `block_conditions`, the air-placing hazard).
