# Spec: gases as world blocks, first slice (B-034, steam)

Pack: Faetouched, Minecraft 1.21.1, NeoForge 21.1.265, KubeJS 2101.7.2-build.377 (KubeJS 7, Rhino), Create 6.0.10, MMR 3.0.25.
Project root: C:\Users\Ace\AppData\Roaming\PrismLauncher\instances\Faetouched. Pack rules: its CLAUDE.md (confirmed IDs, `faetouched:` IDs for pack content, OKF knowledge).

## Decisions by the author (2026-11-18)
- Gases are KubeJS fluids (pipes, tanks, MMR) that also exist in the world as layered blocks that rise, spread and dissipate. No new mods.
- First gas: steam. Fixed height limit Y=192. Gas trapped below the limit stays forever (no decay).

## Two forms, one quantity
- Fluid `faetouched:steam`: KubeJS fluid, `noBlock()`, `noBucket()`, `.type(t => t.density(-1000).temperature(373))`, thin/translucent with tint. 1000 mB = 1 bucket.
- Block `faetouched:steam_cloud`: IntegerProperty `layers` 1..8. **1 layer = 125 mB**; mass is conserved in every move. Only dissipation above the ceiling destroys gas.
- Block properties: `noCollision`, `notSolid`, `transparent`, `suffocating(false)`, `viewBlocking(false)`, `noValidSpawns(true)`, `noItem()`, `noDrops()`, `canBeReplaced(() => true)`, translucent render type, tint via `.color(...)`, empty outline shape (so players target blocks behind it; to verify: a zero-size `box`), `randomTick` enabled. Not obtainable as an item.
- Look: upside-down layers. Eight shared models `faetouched:block/gas_layer_up_<n>` (element from [0, 16-2n, 0] to [16,16,16], all faces `tintindex: 0`, texture `faetouched:block/gas`), one blockstate per gas mapping `layers=n` to them. One greyscale placeholder texture `faetouched:block/gas` (made by `tools/placeholder-art.mjs`), tinted per gas.

## Gas table (startup script, the single source of truth)
Per gas: key, display name, tint, `dir` (+1 rises; -1 sinks, reserved: only +1 is built now), `ceiling` (Y; for dir +1), `interval` (ticks between updates of one block), `effect` (none for steam), `light` (0).
Steam: tint 0xE8EEF2, dir +1, ceiling 192, interval 2, effect none.
Exposed to server scripts through `global.faetouchedGases` (KubeJS 7: only startup scripts may assign to `global`).

## Simulation (server script)
- An active set per level: positions of gas blocks that may move, keyed by `BlockPos.asLong()`, each with a "not before" game time. Created in startup as Java collections on `global` so the block's random tick callback (startup) can add to it.
- `ServerEvents.tick`: process at most **256** due positions per tick across all levels. Skip and drop positions whose chunk isn't loaded or whose block is no longer a gas.
- Update of one gas block at `p` with `L` layers, `dir` +1:
  1. **Ceiling:** if `p.y >= ceiling`: remove 1 layer (block becomes air at 0); requeue `p`. Done.
  2. **Rise:** `q = p.above()`. If `q` is air: move all layers to `q` (set `q`, clear `p`). If `q` is the same gas with `A < 8`: move `min(L, 8-A)` layers up.
  3. **Spread** (only if it didn't rise): horizontal neighbours `n` in random order. Eligible if air and `L >= 2`, or the same gas with `layers(n) <= L - 2`. Move 1 layer to each eligible neighbour while still eligible. **Escape:** even at `L == 1`, a neighbour that is air *and has air above it* takes the layer (gas slides out from under an edge).
  4. Any change: requeue `p` (if still gas), every changed block, and the 6 neighbours of `p` that are gas (so gas below follows). No change: drop `p` (settled; costs nothing).
- Gas only ever moves into air or the same gas. Different gases block each other. Other fluids are not entered.
- Random tick on a gas block: add it to the active set (recovers after restarts and `/reload`, since the set is not saved).
- Placing gas from any source goes through one function `addGas(level, pos, gasKey, layers)` that fills the target, spills overflow upward or sideways by the same rules, and returns the layers it could not place.

## Getting gas into and out of the world
- **Create open pipe ends:** register `com.simibubi.create.api.effect.OpenPipeEffectHandler.REGISTRY.register(fluid, handler)` for each gas fluid. `apply(Level, AABB, FluidStack)` converts the stack to layers (keep sub-125 mB remainders per AABB position so nothing is lost) and calls `addGas` at the open end. Verify in Create 6.0.10's `OpenEndedPipe$OpenEndFluidHandler.fill` how much fluid it consumes per call and whether a fluid with no block state reaches the handler (bytecode suggests it does: `FluidHelper.hasBlockState` then the registry). If Rhino can't implement the interface, drop this and rely on the vent.
- **Gas vent** `faetouched:gas_vent`: block with a block entity, fluid tank attachment 4000 mB accepting fluids in the fluid tag `faetouched:gases` (all gas fluids; the tag is the pack's own), all sides. Every 10 ticks: if the tank holds >= 125 mB and the block on the gas's `dir` side can take gas, place 1 layer there via `addGas`. Creative tab item, placeholder texture.
- **Gas collector** `faetouched:gas_collector`: block entity, fluid tank 4000 mB, all sides. Every 10 ticks: take up to 1 layer from each of its 6 neighbours that holds a gas, if the tank can take that gas (one gas type at a time), and requeue those positions. Create pipes connect (KubeJS's FluidTankAttachment exposes `Capabilities.FluidHandler.BLOCK`, checked in the jar).
- Recipes for vent and collector: placeholders (copper + Create parts), explicit `faetouched:` IDs, IDs confirmed in dumps.

## Files
- `minecraft/kubejs/startup_scripts/faetouched_gases.js`: gas table, global sets, fluids, cloud blocks, vent, collector.
- `minecraft/kubejs/server_scripts/faetouched_gases.js`: simulation, vent and collector ticks (`BlockEvents.blockEntityTick`), Create handler registration, fluid tag, recipes.
- `minecraft/kubejs/assets/faetouched/blockstates/steam_cloud.json`, `models/block/gas_layer_up_1..8.json`, textures via `tools/placeholder-art.json`.
- Lang names through `displayName`.
- Knowledge: `knowledge/systems/gases.md` (Pack System, draft), index and log entries; `minecraft/kubejs/placeholders-faetouched.md` regenerated.

## Open points to settle in game
- Empty outline shape; kubejs/assets blockstate overriding KubeJS's generated one; Rhino implementing `OpenPipeEffectHandler`; Create's per-call amount; water flowing into gas (assume the gas is replaced and lost for now); performance with a large leak (target: 256 updates per tick stays under ~2 ms, check with spark).

## Changes after the analyst's check (these override anything above)
1. **Create pipes:** no `REGISTRY.register` (Rhino stores the raw function; crash on `checkcast`; duplicate key on reload). Instead, in the **startup** script: `CreateEvents.pipeFluidEffect(e => e.add('#faetouched:gases', (level, aabb, stack) => ...))` (kubejs_create 2101.3.1-build.18). The handler only adds mB to a startup-made `global` map keyed by dimension + output position (minX, maxY-1, minZ) and gas; the server tick turns each full 125 mB into `addGas` and keeps the remainder. Create gives 1 mB per tick per open end (one layer per ~6.25 s) and stalls when the output cell holds gas: accepted as backpressure.
2. **Chunk guards:** treat a position as solid if `level.shouldTickBlocksAt(pos)` is false or it's outside build height. Write the target first, and take from the source only if `setBlock` returned true.
3. **Queue:** per dimension a `TreeMap<Long(gameTime), ArrayDeque<BlockPos>>` plus a `HashSet<BlockPos>` of members (Java collections; never JS numbers from `asLong()`). A requeue never pushes an entry later; due entries over the cap carry over.
4. **Cap:** start at **64** updates per tick (a constant at the top of the server script, to tune with spark).
5. **Wake-ups:** `BlockEvents.broken`, `BlockEvents.placed` and `LevelEvents.afterExplosion` requeue gas within 1 block (and explosion-affected positions' neighbours). When a cell becomes air, also requeue the horizontal neighbours of the cell below it.
6. **Slope search (the author asked for flowing gas, so it's in):** a cell that can neither rise nor spread searches up to 4 cells along each horizontal direction (stopping at anything not air/same gas) for an air cell with air above it, and moves one layer one step toward the nearest one. Ties are broken randomly. Still mass-conserving; it moves toward a strictly higher exit, so it terminates.
7. **setBlock flags:** 3 when a cell changes between air and gas, 18 when only the layer count changes. Build a layers -> BlockState table once from `getPossibleStates()`; never `setValue(LAYERS, n)` from JS.
8. **Water:** KubeJS blocks refuse liquids (`canPlaceLiquid` false), so flowing water and lava stop at gas; buckets and placed blocks replace gas and destroy it. Accepted.
9. **Block:** `.property(BlockProperties.LAYERS)`, `defaultTranslucent()`, `noCollision()`, `box(0,0,0,0,0,0)` for an empty outline, `noItem()`, `noDrops()`, `randomTick(...)` (startup, pushes into the global queue).
10. **Tanks:** `be.fluidTank('tank', Direction.ALL_SET, 4000, '#faetouched:gases')`, `be.serverTicking()`, `be.tickFrequency(10)`; in `BlockEvents.blockEntityTick`, `e.block.entity.attachments.get('tank')` is a NeoForge `FluidTank`. The vent drains only what `addGas` placed.
11. **Models:** `cullface` on up and side faces, on down only in `_8`; a `particle` texture. List `faetouched:block/gas` and the eight `faetouched:block/gas_layer_up_*` models (and the vent and collector textures) in `reference/dumps/extra-ids.txt` with a comment, as B-017 did.
12. **Ceilings per dimension:** the gas table's `ceiling` is the overworld value (192); a per-dimension override map, with `minecraft:the_nether` at 120 (below its bedrock roof at 127) so Nether steam dissipates. Other dimensions use the gas's own value.
13. Add `kubejs_create` (and `kubejs`, `create`) to the concept's `mods` with versions from `reference/modlist.csv`. Recipe item IDs must be confirmed in `reference/dumps/item.txt` (CRLF: don't anchor with `$`).
