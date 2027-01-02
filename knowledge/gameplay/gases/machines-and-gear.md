---
title: Gases — Machines, Airflow, Gear & Heddle Bridge
summary: Create pipes, the kinetic Gas Vent and its screen, the Collector, fans, nozzles and filters, rime intake, sensors, mask, lamp, crops, Heddle, art.
kind: spec
status: active
updated: 2026-12-20
covers:
  - minecraft/kubejs/startup_scripts/faetouched_gases.js
  - minecraft/kubejs/server_scripts/faetouched_gases.js
  - minecraft/kubejs/server_scripts/faetouched_gas_vent.js
  - minecraft/kubejs/server_scripts/faetouched_gas_fans.js
  - minecraft/kubejs/data/faetouched/effluvia/**
  - mbd2/machines/gas_vent.json
  - minecraft/ldlib2/assets/mbd2/create_machine/gas_vent.cm
depends_on:
  - knowledge/gameplay/gases/index.md
  - knowledge/technical/suite-bridges/suite-heddle.md
relates_to:
  - knowledge/gameplay/suite-roadmap/effluvia.md
  - knowledge/technical/mbd2/mbd2-kinetic.md
---

# Gases — Machines, Airflow, Gear & Heddle Bridge

Part of the [Gases](index.md) pack system. Full historical build logs and bytecode citations live in [archive/systems/gases-legacy.md](../../archive/systems/gases-legacy.md).

## Pipe-to-World Outlets & Collectors

- **Create open pipe ends:** `CreateEvents.pipeFluidEffect` handles `#faetouched:gases` in the startup script, adding up mB per outlet cell and putting whole `125 mB` layers into the air. What finds no room waits, up to `1,000 mB` an outlet and gas (a placeholder), and the rest is lost. Create caps fluids with an effect handler and no fluid block at **`~1 mB/tick`** (`1` layer every `125` ticks) regardless of pump speed; open ends intentionally stay slow leaks while the Gas Vent is the true outlet. Because clouds are replaceable, open ends now top up existing gas cells.
- **Gas Vent (`faetouched:gas_vent`):** A generated [Multiblocked2](../../technical/mods/core-and-tooling/mbd2.md) Create kinetic machine (`mbd2/machines/gas_vent.json` → `gas_vent.cm`; see [MBD2 kinetic machines](../../technical/mbd2/mbd2-kinetic.md)):
  - **Tank & faces:** `4,000 mB` `gas` trait filtered to `#faetouched:gases`, accessible on the 4 non-shaft sides and null side (Jade). Front and back are spinning shaft faces (`4 su/RPM`, Gearshift textures).
  - **Output rate (every 10 offset ticks):** Places on the gas's buoyancy side first (up for rising, down for sinking), else the first open non-shaft side; drains strictly via `FluidStack` (never `int`, avoiding Rhino overload ambiguity). Unpowered: `1` layer/action (`12.5 mB/t`). Powered: earns `max(125, 5 × |RPM|)` mB/action (`~2.6` layers at 64 RPM, `~5.1` at 128, `~10.2` at 256; max `40`, carrying fractional remainder).
  - **Wrenching:** Right-clicking any face with a Create or Extended Wrench turns the front a quarter turn the same way (side clicks proxy to `onWrenched` as top clicks so `NON_Y_AXIS` does not half-flip; respects `mayBuild()`).
- **Gas Collector (`faetouched:gas_collector`):** [Effluvia's collector](../../../suite/effluvia/docs/gear.md#collector) with the pack's id, look and recipe: a `4,000 mB` tank, one layer from each cloud against it every `10` ticks, and a slot for one imprinted filter. A pulling nozzle hands it gas as well. A collector saved by the script engine comes up empty (the author accepted that, 2026-12-24).
- **The vent's screen:** A right-click opens a KubeJS inventory of one slot that takes nothing, titled with the tank's content (`Gas Vent: Steam, 520 mB (4 layers)`). Sneaking passes to vanilla and Create, a wrench turns the vent, and a blank filter looks for gas in sight instead. Every `5` ticks the screens of players more than `8` blocks away, or whose vent is gone, are closed. The collector has its own screen.
- **Placeholder recipes:** `faetouched:gases/gas_vent`, `faetouched:gases/gas_collector`, `faetouched:gases/gas_filter` (2 blank from paper + charcoal), `faetouched:gases/gas_filter_clear` (imprinted → blank).

## Create Fans, Nozzles & Filters

A pack script (`server_scripts/faetouched_gas_fans.js`), to be taken over by [Cotter](../suite-roadmap/cotter.md). Create's `EncasedFanBlockEntity` (`airCurrent.direction`, `pushing`, `maxDistance`, `getSpeed()`) drives gas movement directly — **current overrides buoyancy** inside the region, with normal rules resuming immediately past its end (no coast; no hose pulleys).

- **Discovery & budget:** Fans register on placement/neighbour breaks and via a rotating player-area scan (`1` player/tick, every `100` ticks, `6`-chunk radius via `getChunkNow`: finished chunks only, never loading or waiting for one). All fans share **`512` cell reads/tick**; a step that could need more waits a tick.
- **Pace:** `round(12 - 10 × min(|rpm| / 256, 1))` ticks/step (`12t` slowest, `10t` at 64 RPM, `7t` at 128, `2t` at 256; reach `3`→`20` blocks per Create config). A fan that finds no gas looks again after `20` ticks.
- **Straight current:** Moves gas 1 cell downstream-first (no swaps; another gas blocks). Cells stay held until `step + pace + 2` ticks except the downstream end cell. Stopping/changing a fan releases its last two steps' held cells immediately.
- **Nozzle (`create:nozzle` on fan front):** Searches from the nozzle's 5 free faces (permeable blocks act as solid) up to Manhattan distance `R = floor(getMaxDistance())` or the fan's `3×3×3` cube (excluding the fan's own 6 outlet faces), max **`256` cell visits**:
  - **Pulling (world intake):** Earns `max(125, |RPM| × 0.5 × pace)` mB/step (matching Create's pump rate `|RPM|/2` mB/t; draws up to 8 layers/step, carrying fractional mB). Draws fullest adjacent cell first and routes to the fan's other 5 faces: **filtered/matching Collectors first** (round-robin), then **open faces** (1 layer/face), else **backpressure** (draws nothing, conserving mass). Remaining cells step 1 cell closer to the nozzle.
  - **Pushing (disperser):** Moves gas farthest-first 1 step outward (up to `32` edge reads past the search boundary).
- **Gas Filters:** `faetouched:gas_filter` (blank, stack 16) and `faetouched:gas_filter_imprinted` (stack 1) are [Effluvia's](../../../suite/effluvia/docs/gear.md#filters). An imprint keeps its gas as plain text, which a renaming never changes: an old filter works through the aliases in `startup_scripts/faetouched_gases.js`, so these stay for good.

## Rime Intake, Gas Sensors, Mask & Safety Lamp

- **Rime Intake (files in `effluvia/intake/`, K3):** Rime never forms natural clouds. Every `10`-tick collector action rolls `10 / every` per face touching a listed block and checks conditions **at the ice**:
  - `rime_blue_ice`: `minecraft:blue_ice`, `every: 200` (`5%`, ~1 layer / `10s`), condition `snowy`.
  - `rime_packed_ice`: `minecraft:packed_ice`, `every: 800` (`1.25%`, ~1 layer / `40s`), condition `snowy`.
  - Ice is never consumed; rime goes straight into the collector tank if compatible and not full.
- **Gas-Reading Blocks (K2):** A file in `effluvia/sensor/` makes any block with a block entity [read the gas against it](../../../suite/effluvia/docs/gear.md#sensors). There is none yet, and none is planned. Examples from the profession design that was set aside, with the gas each would read: cold heats and ice moulds (rime), annealing beds and a white-lead stack (carbon dioxide), a casting pit that refuses a pour (sulfur dioxide), a steam hood and curing yard (**normal `steam` only**, never `scalding_steam`), a wind loft (zephyr). More in `prototypes/professions/gas-dossier.md`.
- **Beaked Mask (`faetouched:beaked_mask`, K5):** Plain stack-1 non-armor item tagged `curios:head` (it is no armor, so it goes only into the Curios head slot). Blocks mob effects and damage from `bog_miasma` and `chlorine` (cached `10` ticks per entity/gas; existing effects run out). No recipe yet: how players get it is open for the author.
- **Sapper's Safety Lamp (`faetouched:safety_lamp`, K5):** Plain stack-1 item checked every `20` ticks while held in either hand across a `3×3×5` box (`45` cells: `y-1..y+3` around feet). Signals `blue` (`custom_model_data: 1`, action bar warning) in `methane` and `gutter` (smoke particles + action bar) in `carbon_dioxide`. Never ignites methane. No recipe yet: how players get it is open for the author.

## AgriCraft Crops & Heddle Medium Bridge

- **AgriCraft crops (chosen, not built; [archived gas-mod.md](../../archive/proposals/gas-mod.md)):** Liquid crops use [AgriCraft](../../technical/mods/content-and-qol/agricraft.md) `4.0.31`'s native `fluidloggable_fluids` with settled condensate fluids (`816` blockstates per registered fluid — never register raw gas clouds there). Gas-fed crops sense gases from **beneath the soil**. How is open: AgriCraft's `block_conditions` (the block two below the crop), a rule in a script, or both.
- **Heddle medium bridge:** Effluvia answers [Heddle](../../technical/suite-bridges/suite-heddle.md)'s `Medium` interface for every gas, values included ([values](../../../suite/effluvia/docs/values.md)).

## Placeholder Art (Final Author Art Pending)

Tracked in `minecraft/kubejs/placeholders-faetouched.md` (generated by `tools/placeholder-art.mjs`):

- `minecraft/kubejs/assets/faetouched/textures/block/gas.png`, `gas_vent.png`, `gas_collector.png`
- `minecraft/kubejs/assets/faetouched/textures/item/beaked_mask.png`, `safety_lamp.png`, `safety_lamp_blue.png` (models `safety_lamp.json`, `safety_lamp_blue.json`), `gas_filter.png`, `gas_filter_imprinted.png`

## Sources

- The pack's scripts (`faetouched_gas*.js`), `mbd2/machines/gas_vent.json`, [gases-legacy.md](../../archive/systems/gases-legacy.md), and [gas-mod.md](../../archive/proposals/gas-mod.md).
