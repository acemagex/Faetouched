---
title: Gases — Catalog & Simulation
summary: Dual-form fluid/cloud contract, 18-gas table, density order, settling condensates, ceilings, simulation loop, drift, pressure BFS, and permeable blocks.
kind: spec
status: active
updated: 2026-12-31
covers:
  - minecraft/kubejs/startup_scripts/faetouched_gases.js
  - minecraft/kubejs/server_scripts/faetouched_gases.js
  - minecraft/kubejs/data/faetouched/effluvia/**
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
- **Block properties:** Zero collision, zero-size selection `box` (clicks pass through to blocks behind), no drops/sound/mob spawns, explosion resistance `0`, translucent rendering, per-gas tint. **Replaceable:** sand, pistons, portals, buckets and placed blocks destroy gas; flowing water and lava stop at clouds.
- **Models & side faces:** Rising clouds hang from the ceiling (`faetouched:block/gas_layer_up_1..8`); sinking clouds rest on the floor (`faetouched:block/gas_layer_down_1..8`), tinted on `faetouched:block/gas`. Water condensate uses `minecraft:block/water_still` (`0x3F76E4`); the four fluid condensates use `kubejs:block/thin_fluid_still` (moonwater, sulfuric acid) or `kubejs:block/thick_fluid_still` (vermilion, quicksilver). Stepped side faces next to shorter cells of the same gas are drawn (accepted trade-off: so are the faces between equal cells).

## The 18-Gas Table

Each gas is a file, `minecraft/kubejs/data/faetouched/effluvia/gas/<gas>.json`. Its tint, light and temperature, and its density once more, are in `GAS_LOOKS` in `startup_scripts/faetouched_gases.js`, since blocks and fluids are made before any data is read. The file's `interval` counts in steps of 3 ticks.

| Gas | Density | Dir | Interval (ticks) | Tint | Light | Entity Effect |
|---|---|---|---|---|---|---|
| `steam` | `-1000` | rises | `2` (`6t`) | `0xE8EEF2` | `0` | none |
| `hydrogen` | `-3000` | rises | `1` (`3t`) | `0xF4F8FF` | `0` | none (explodes: R2) |
| `glimmermist` | `-300` | rises | `4` (`12t`) | `0xC9A7FF` | `7` | glowing 10s |
| `thistledown` | `-600` | rises | `3` (`9t`) | `0xF3E9DC` | `0` | none (blown off ripe [thistles](../textiles-built.md#thistledown-built)) |
| `bog_miasma` | `+400` | sinks | `4` (`12t`) | `0x6B8F3A` | `0` | nausea 8s, poison I 4s |
| `carbon_dioxide` | `+1500` | sinks | `2` (`6t`) | `0xB8BCC0` | `0` | slowness I 6s, weakness I 6s |
| `chlorine` | `+3000` | sinks | `1` (`3t`) | `0xD8E85A` | `0` | poison II 4s |
| `condensate` | `+5000` | sinks | `1` (`3t`) | `0x3F76E4` | `0` | settles into `minecraft:water` (20t still); evaporates in Nether (R6) |
| `zephyr` | `-2000` | rises | `1` (`3t`) | `0xB8F0E0` | `0` | slow falling 4s |
| `methane` | `-1400` | rises | `2` (`6t`) | `0xE3D9A6` | `0` | none (flashes: R16/R36) |
| `scalding_steam` | `-1200` | rises | `1` (`3t`) | `0xFFE4D6` | `0` | scald: `1` dmg `minecraft:hot_floor` every `10t` |
| `sulfur_dioxide` | `+900` | sinks | `3` (`9t`) | `0xA8843A` | `0` | blindness 6s, hunger I 10s |
| `rime` | `+2200` | sinks | `2` (`6t`) | `0xCFEFFF` | `0` | slowness I 6s |
| `argent` | `+8000` | sinks | `1` (`3t`) | `0x9AA4B4` | `0` | mining fatigue I 8s, nausea 8s |
| `moonwater_condensate` | `+5500` | sinks | `1` (`3t`) | `0xD8D0FF` | `0` | settles into `faetouched:moonwater` (20t still) |
| `sulfuric_acid_mist` | `+6500` | sinks | `1` (`3t`) | `0xC8D86A` | `0` | settles into `faetouched:sulfuric_acid` (20t still) |
| `vermilion_condensate` | `+9000` | sinks | `1` (`3t`) | `0xC8302C` | `0` | settles into `faetouched:vermilion` (20t still) |
| `quicksilver_condensate` | `+10000` | sinks | `1` (`3t`) | `0xC8CED6` | `0` | settles into `faetouched:quicksilver` (20t still) |

**Density order (lightest → heaviest):** hydrogen (`-3000`), zephyr (`-2000`), methane (`-1400`), scalding steam (`-1200`), steam (`-1000`), thistledown (`-600`), glimmermist (`-300`), bog miasma (`+400`), sulfur dioxide (`+900`), carbon dioxide (`+1500`), rime (`+2200`), chlorine (`+3000`), condensate (`+5000`), moonwater condensate (`+5500`), sulfuric acid mist (`+6500`), argent (`+8000`), vermilion condensate (`+9000`), quicksilver condensate (`+10000`).

- **Entity effects & scald:** Effects are given again once `≤ 40` ticks of them remain. Scalding steam deals at most `1` `minecraft:hot_floor` damage every `10` ticks however many cells one stands in (blocked by Fire Resistance / fire immunity).

## Adding a Gas

1. **Its file,** `minecraft/kubejs/data/faetouched/effluvia/gas/<key>.json` ([format](../../../suite/effluvia/docs/data-formats.md)). Copy `zephyr.json` for a rising gas or `chlorine.json` for a sinking one.
2. **Its line in `GAS_LOOKS`** in `startup_scripts/faetouched_gases.js`: key, name, the same density, tint, light (0 to 15), temperature. The fluid and the cloud block come from it.
3. **Its looks and names:** `minecraft/kubejs/assets/faetouched/blockstates/<key>_cloud.json` (copy `steam_cloud.json` or `chlorine_cloud.json`), `block.faetouched.<key>_cloud` in that folder's `lang/en_us.json`, and both fluid ids in `minecraft/kubejs/data/faetouched/tags/fluid/gases.json`.
4. **Confirm both IDs,** `faetouched:<key>` and `faetouched:<key>_cloud`, in `reference/dumps/extra-ids-gases.txt` (a new file, one ID a line).
5. **Its rules** as files in `effluvia/reaction/` ([Reactions](reactions.md)), and a line in `mask/` or `detector/` if the mask or lamp should know it.
6. **Restart the game,** then `/effluvia put faetouched:<key> 8` and `/effluvia rig gas faetouched:<key>` ([Testing & Open Items](testing-and-open-items.md)). Later changes to its files need only `/reload`; `/effluvia data` names each file that was left out, with why.

## Density, Settling Condensates & Ceilings

- **Strict layering, no mixing:** A cell holds one gas. Whenever a lighter gas sits below a denser gas (including across permeable runs), they swap whole cells; passive side-by-side mixing was removed (combinations use reaction rules).
- **Settling rule:** Any gas with `settles: { into: { fluid }, after: 20 }` converts a **full (8-layer) still cell** into its fluid source after `20` real ticks (not scaled by the interval). Any write, swap, or layer drop resets the timer. Settling is disabled in ultrawarm dimensions (the Nether). All fluid-conversion reactions (`R9`–`R12`, `R19`, `R20`) produce 8 layers of condensate for 8 consumed layers; only `R8` and `R39` remain direct block results.
- **Ceilings & void failsafe:** Rising gases set `ceiling: 'top'` → `level.getMaxBuildHeight() - 1` (Overworld `Y 319`, End `Y 255`), losing 1 layer per update at/above the ceiling. The Nether has its own ceiling at **`Y 245`**. Sinking gases pool indefinitely and clear immediately if the cell below exits build height.

## Simulation Loop

[Effluvia's engine](../../../suite/effluvia/docs/engine.md) carries this out, up to **`64` due updates per tick** across all dimensions, starting with another dimension each tick. What waits is saved with its chunk. Chunks that don't tick and cells outside the world count as solid.

For a cell of `L` layers ("ahead" = up for rising, down for sinking):

0. **Primed explosion:** Explosive gases primed by an explosion ignite here (capped at `2`/tick).
1. **Ceiling / void failsafe:** Lose 1 layer at/above rising ceiling, or all layers above void; stop.
2. **Reactions:** Evaluate rules against 6 neighbours (and cell conditions); first firing ends update.
   - **2a. Fan-held:** Cells held by a running fan current (except downstream end) or nozzle stop here; reaction retries and settle timers still apply.
3. **Density swap:** Swap whole cell with an ahead cell holding a passable gas (looking across permeable runs); stop.
4. **Movement fallback chain:**
   - **4a. Straight move (+ Drift):** Into air or same gas (across permeable runs). Plain adjacent straight moves roll drift (`0.33` rising, `0.2` sinking; a gas file's `drift` overrides it). On a hit, `max(1, floor(L / 2))` layers move diagonally ahead along an open path (edges before corners, never clipping wall-roof seams) and the remainder moves straight — turning plumes into thinning cones. Drift never runs across permeable runs or sealed 1-wide shafts.
   - **4b. Diagonal ahead:** Move whole cell diagonally ahead along an open path.
   - **4c. Spread:** Move 1 layer to side neighbours that are air (when `L ≥ 2` or the cell ahead of that air can take gas) or same gas with `≥ 2` fewer layers (across permeable runs).
   - **4d. Flow search:** Look up to `4` cells along each horizontal line (through air, same gas, and permeable blocks) for a cell with room whose cell ahead also has room; step 1 layer toward the nearest (random tie-break).
   - **4e. Pressure BFS:** When local rules stall, BFS through face-connected air/same-gas cells (never stepping behind the cell; crossing permeable runs in straight lines without branching or entering backward), visiting up to **`48` cells** within a global cap of **`192` visits/tick**, moving 1 layer to the nearest strictly ahead cell with room.

- **Conservation:** The target is written before the source. Gas put in at a cell fills it, spills ahead and then sideways.
- **Wake-ups (Rule E):** Emptied cells, swaps, reactions, and block breaks/placements wake the `3×3×3` cube, 4-cell horizontal lines on `y-1..y+1`, cells `±2` and `±3` vertically, and the first gas cell beyond a permeable run in all 6 directions.

- **The Nether's ceiling of Y 245** (the author, 2026-12-30) lies just under the roof that Amplified Nether puts near Y 250, so that gas does not pool there for ever. Without that mod the roof is at 128, and it has to go back to 120.

## Permeable Blocks & Crop Interaction

- **`effluvia:permeable`:** The mod's own block tag: `#minecraft:leaves`, `#minecraft:fences`, `#c:chains`, `#c:glass_panes` (glass panes leak), `minecraft:iron_bars`, and `minecraft:scaffolding`.
- **Unlimited runs (safety cap 64):** Straight moves, spreads, density swaps, flow searches, pressure BFS, and wake-ups all cross runs up to `64` blocks in one step. Diagonal moves treat permeable blocks as solid.
- **Host-block gaslogging & crops:** Settling gas inside host blocks is **unbuilt and left out of [Effluvia](../suite-roadmap/effluvia.md)** (default of 2026-12-22, which the author can reopen). Liquid crops use AgriCraft's fluidlogging with settled condensate fluids; gases affect [AgriCraft](../../technical/mods/content-and-qol/agricraft.md) crops from beneath the soil.

## Sources

- The pack's data files, [Effluvia's docs](../../../suite/effluvia/docs/index.md) and [gases-legacy.md](../../archive/systems/gases-legacy.md).
