---
title: Gases — Catalog & Simulation
summary: Dual-form fluid/cloud contract, 17-gas table, density order, settling condensates, ceilings, simulation loop, drift, pressure BFS, and permeable blocks.
kind: spec
status: active
updated: 2026-12-24
covers:
  - minecraft/kubejs/startup_scripts/faetouched_gases.js
  - minecraft/kubejs/server_scripts/faetouched_gases.js
depends_on:
  - knowledge/gameplay/gases/index.md
relates_to:
  - knowledge/gameplay/suite-roadmap/effluvia.md
---

# Gases — Catalog & Simulation

Part of the [Gases](index.md) pack system. Full historical build logs and stub metrics live in [archive/systems/gases-legacy.md](../../archive/systems/gases-legacy.md).

## Two Forms, One Quantity

- **Fluid (`faetouched:<gas>`):** KubeJS `thin` fluid (no fluid block, no bucket), registered in `#faetouched:gases`. `FluidType` density matches the table; temperatures are `373` (steam), `473` (scalding steam), `263` (rime), and `293` (all others). `1,000 mB = 1 bucket`.
- **Cloud block (`faetouched:<gas>_cloud`):** Uses vanilla `layers` (`1`–`8`), where **1 layer = 125 mB**. Every move and swap conserves layers; gas disappears only at ceilings, below the void, in reactions, when settling into fluid, or when replaced.
- **Block properties:** Zero collision, zero-size selection `box` (clicks pass through to blocks behind), no drops/sound/mob spawns, explosion resistance `0`, translucent rendering, per-gas tint. Calls `copyPropertiesFrom(Block.getBlock('minecraft:structure_void'))` to become **replaceable** with `DESTROY` push reaction (sand, pistons, portals, buckets, and placed blocks destroy gas; flowing water/lava still stop at clouds because KubeJS blocks refuse liquids).
- **Models & side faces:** Rising clouds hang from the ceiling (`faetouched:block/gas_layer_up_1..8`); sinking clouds rest on the floor (`faetouched:block/gas_layer_down_1..8`), tinted on `faetouched:block/gas`. Water condensate uses `minecraft:block/water_still` (`0x3F76E4`); the four fluid condensates use `kubejs:block/thin_fluid_still` (moonwater, vitriol) or `kubejs:block/thick_fluid_still` (vermilion, quicksilver). Clouds end with `.transparent(false)` so KubeJS `skipRendering` does not cull stepped side faces next to shorter same-gas cells (accepted trade-off: coincident internal faces between equal cells also render).

## The 17-Gas Table

Defined once in `startup_scripts/faetouched_gases.js` and shared via `global.faetouchedGases`. After a change to its tables run `node tools/effluvia-export.js`, which copies them into the files of the engine being built ([data formats](../../../suite/effluvia/docs/data-formats.md)). Table `interval` is multiplied by `GAS_INTERVAL_SCALE = 3` in the server script (`/reload`-editable). `Light` is a `0..1` fraction (`× 15` block light).

| Gas | Density | Dir | Interval (ticks) | Tint | Light | Entity Effect |
|---|---|---|---|---|---|---|
| `steam` | `-1000` | rises | `2` (`6t`) | `0xE8EEF2` | `0` | none |
| `hydrogen` | `-3000` | rises | `1` (`3t`) | `0xF4F8FF` | `0` | none (explodes: R2) |
| `glimmermist` | `-300` | rises | `4` (`12t`) | `0xC9A7FF` | `0.5` (7) | glowing 10s |
| `bog_miasma` | `+400` | sinks | `4` (`12t`) | `0x6B8F3A` | `0` | nausea 8s, poison I 4s |
| `carbon_dioxide` | `+1500` | sinks | `2` (`6t`) | `0xB8BCC0` | `0` | slowness I 6s, weakness I 6s |
| `chlorine` | `+3000` | sinks | `1` (`3t`) | `0xD8E85A` | `0` | poison II 4s |
| `condensate` | `+5000` | sinks | `1` (`3t`) | `0x3F76E4` | `0` | settles into `minecraft:water` (20t still); evaporates in Nether (R6) |
| `zephyr` | `-2000` | rises | `1` (`3t`) | `0xB8F0E0` | `0` | slow falling 4s |
| `firedamp` | `-1400` | rises | `2` (`6t`) | `0xE3D9A6` | `0` | none (flashes: R16/R36) |
| `scalding_steam` | `-1200` | rises | `1` (`3t`) | `0xFFE4D6` | `0` | scald: `1` dmg `minecraft:hot_floor` every `10t` |
| `reek` | `+900` | sinks | `3` (`9t`) | `0xA8843A` | `0` | blindness 6s, hunger I 10s |
| `rime` | `+2200` | sinks | `2` (`6t`) | `0xCFEFFF` | `0` | slowness I 6s |
| `argent` | `+8000` | sinks | `1` (`3t`) | `0x9AA4B4` | `0` | mining fatigue I 8s, nausea 8s |
| `moonwater_condensate` | `+5500` | sinks | `1` (`3t`) | `0xD8D0FF` | `0` | settles into `faetouched:moonwater` (20t still) |
| `vitriol_condensate` | `+6500` | sinks | `1` (`3t`) | `0xC8D86A` | `0` | settles into `faetouched:vitriol` (20t still) |
| `vermilion_condensate` | `+9000` | sinks | `1` (`3t`) | `0xC8302C` | `0` | settles into `faetouched:vermilion` (20t still) |
| `quicksilver_condensate` | `+10000` | sinks | `1` (`3t`) | `0xC8CED6` | `0` | settles into `faetouched:quicksilver` (20t still) |

**Density order (lightest → heaviest):** hydrogen (`-3000`), zephyr (`-2000`), firedamp (`-1400`), scalding steam (`-1200`), steam (`-1000`), glimmermist (`-300`), bog miasma (`+400`), reek (`+900`), carbon dioxide (`+1500`), rime (`+2200`), chlorine (`+3000`), condensate (`+5000`), moonwater condensate (`+5500`), vitriol condensate (`+6500`), argent (`+8000`), vermilion condensate (`+9000`), quicksilver condensate (`+10000`).

- **Entity effects & scald:** Startup `entityInside` refreshes effects on the server when `≤ 40` ticks remain. Scald damage tracks per-entity last hit in `faetouched_gas_damage_at` so overlapping cells still deal at most `1` `minecraft:hot_floor` damage every `10` ticks (blocked by Fire Resistance / fire immunity).

## Adding a Gas

> While the Java port runs, the live gas scripts stay unchanged ([Testing & Open Items](testing-and-open-items.md)).

1. **Append an entry to `GAS_TABLE`** in `startup_scripts/faetouched_gases.js`. The scripts make the fluid, the cloud block, both names and the `#faetouched:gases` tag from it, so it needs no lang entry:
   ```js
   { key: 'zephyr', name: 'Zephyr', density: -2000, dir: 1, interval: 1, tint: 0xB8F0E0, light: 0,
     temperature: 293, ceiling: 'top', ceilings: GAS_RISING_CEILINGS,
     effects: [{ id: 'minecraft:slow_falling', seconds: 4, amplifier: 0 }] }
   ```
   - `dir` is `1` for a negative density (rises) and `-1` for a positive one (sinks). Only rising gases take `ceiling` and `ceilings`. `effects` is `[]` for none.
   - An effect may be damage: `{ damage: 'minecraft:hot_floor', amount: 1, every: 10 }`. Optional: `settles` and `drift` (below).
2. **Make its blockstate by hand,** `minecraft/kubejs/assets/faetouched/blockstates/<key>_cloud.json`: copy `steam_cloud.json` for a rising gas or `chlorine_cloud.json` for a sinking one.
3. **Confirm both IDs,** `faetouched:<key>` and `faetouched:<key>_cloud`, in `reference/dumps/extra-ids-gases.txt` (a new file, one ID a line).
4. **Add its rules** to `GAS_REACTIONS` in the same script ([Reactions](reactions.md)), and to `GAS_MASKS` or `GAS_DETECTORS` if the mask or lamp should know it.
5. **Restart the game,** then try `/gas 8 <key>` and `/gas debug gas <key>` ([Testing & Open Items](testing-and-open-items.md)).

## Density, Settling Condensates & Ceilings

- **Strict layering, no mixing:** A cell holds one gas. Whenever a lighter gas sits below a denser gas (including across permeable runs), they swap whole cells; passive side-by-side mixing was removed (combinations use reaction rules).
- **Settling rule:** Any gas with `settles: { into: { fluid }, after: 20 }` converts a **full (8-layer) still cell** into its fluid source after `20` real ticks (`global.faetouchedGasSettle`, unscaled). Any write, swap, or layer drop resets the timer. Settling is disabled in ultrawarm dimensions (the Nether). All fluid-conversion reactions (`R9`–`R12`, `R19`, `R20`) produce 8 layers of condensate for 8 consumed layers; only `R8` and `R39` remain direct block results.
- **Ceilings & void failsafe:** Rising gases set `ceiling: 'top'` → `level.getMaxBuildHeight() - 1` (Overworld `Y 319`, End `Y 255`; fallback `GAS_CEILING_FALLBACK = 192` on error), losing 1 layer per update at/above the ceiling. The Nether keeps an explicit override at **`Y 120`** (`GAS_RISING_CEILINGS`). Sinking gases pool indefinitely and clear immediately if the cell below exits build height.

## Simulation Loop

Per-dimension queues (`TreeMap<Long, ArrayDeque<Pos>>` + `HashSet<Pos>` on `global`, fed by startup random-tick inbox; rebuilt by random ticks after restart/`/reload`) execute up to **`64` due updates per tick** across all dimensions (`GAS_UPDATES_PER_TICK`, rotating start dimension). Non-ticking chunks and out-of-bounds cells count as solid.

For a cell of `L` layers ("ahead" = up for rising, down for sinking):

0. **Primed explosion:** Explosive gases primed by an explosion ignite here (capped at `2`/tick).
1. **Ceiling / void failsafe:** Lose 1 layer at/above rising ceiling, or all layers above void; stop.
2. **Reactions:** Evaluate rules against 6 neighbours (and cell conditions); first firing ends update.
   - **2a. Fan-held:** Cells held by a running fan current (except downstream end) or nozzle stop here; reaction retries and settle timers still apply.
3. **Density swap:** Swap whole cell with an ahead cell holding a passable gas (looking across permeable runs); stop.
4. **Movement fallback chain:**
   - **4a. Straight move (+ Drift):** Into air or same gas (across permeable runs). Plain adjacent straight moves roll drift (`GAS_DRIFT_RISING = 0.33`, `GAS_DRIFT_SINKING = 0.2`, overrideable per gas via `drift`). On a hit, `max(1, floor(L / 2))` layers move diagonally ahead along an open path (`gasMoveDiagonal`, edges before corners, never clipping wall-roof seams) and the remainder moves straight — turning plumes into thinning cones. Drift never runs across permeable runs or sealed 1-wide shafts.
   - **4b. Diagonal ahead:** Move whole cell diagonally ahead along an open path.
   - **4c. Spread:** Move 1 layer to side neighbours that are air (when `L ≥ 2` or the cell ahead of that air can take gas) or same gas with `≥ 2` fewer layers (across permeable runs).
   - **4d. Flow search:** Look up to `4` cells along each horizontal line (through air, same gas, and permeable blocks) for a cell with room whose cell ahead also has room; step 1 layer toward the nearest (random tie-break).
   - **4e. Pressure BFS:** When local rules stall, BFS through face-connected air/same-gas cells (never stepping behind the cell; crossing permeable runs in straight lines without branching or entering backward), visiting up to **`48` cells** (`GAS_PRESSURE_REACH`) within a global cap of **`192` visits/tick** (`GAS_PRESSURE_VISITS_PER_TICK`), moving 1 layer to the nearest strictly ahead cell with room.

- **Conservation & flags:** Target always writes before source decrements (`setBlock` flags `3` for air/gas type changes, `18` for layer-only updates). `gasAdd(level, pos, gas, layers)` fills target, spills ahead then sideways, and queues all written cells.
- **Wake-ups (Rule E, `gasWakeWide`):** Emptied cells, swaps, reactions, and block breaks/placements wake the `3×3×3` cube, 4-cell horizontal lines on `y-1..y+1`, cells `±2` and `±3` vertically, and the first gas cell beyond a permeable run in all 6 directions (`gasWakeThrough`).

## Permeable Blocks & Crop Interaction

- **`faetouched:gas_permeable`:** Defined in server tags as `#minecraft:leaves`, `#minecraft:fences`, `#c:chains`, `#c:glass_panes` (glass panes leak), `minecraft:iron_bars`, and `minecraft:scaffolding`. Cached per state.
- **Unlimited runs (safety cap 64):** Straight moves, spreads, density swaps, flow searches, pressure BFS, and wake-ups all cross runs up to `GAS_PERMEABLE_MAX = 64` blocks in one step. Diagonal moves treat permeable blocks as solid.
- **Host-block gaslogging & crops:** Settling gas inside host blocks is **unbuilt in KubeJS and left out of the [Effluvia](../suite-roadmap/effluvia.md) port** (default of 2026-12-22, which the author can reopen). Liquid crops use AgriCraft's fluidlogging with settled condensate fluids; gases affect [AgriCraft](../../technical/mods/content-and-qol/agricraft.md) crops from beneath the soil.

## Sources

- Live KubeJS scripts (`startup_scripts/faetouched_gases.js`, `server_scripts/faetouched_gases.js`) and [gases-legacy.md](../../archive/systems/gases-legacy.md).
