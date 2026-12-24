---
title: Gases — Machines, Airflow, Gear & Heddle Bridge
summary: Create pipes, kinetic Gas Vent, Gas Collector, Tank View UI, fans/nozzles/filters, rime intake, sensors, mask, lamp, AgriCraft crops, Heddle bridge, art.
kind: spec
status: active
updated: 2026-12-20
covers:
  - minecraft/kubejs/startup_scripts/faetouched_gases.js
  - minecraft/kubejs/server_scripts/faetouched_gases.js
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

- **Create open pipe ends:** `CreateEvents.pipeFluidEffect` handles `#faetouched:gases`, banking mB per cell and releasing whole `125 mB` layers via `gasAdd`. Create caps fluids with an effect handler and no fluid block at **`~1 mB/tick`** (`1` layer every `125` ticks) regardless of pump speed; open ends intentionally stay slow leaks while the Gas Vent is the true outlet. Because clouds are replaceable, open ends now top up existing gas cells.
- **Gas Vent (`faetouched:gas_vent`):** A generated [Multiblocked2](../../technical/mods/core-and-tooling/mbd2.md) Create kinetic machine (`mbd2/machines/gas_vent.json` → `gas_vent.cm`; see [MBD2 kinetic machines](../../technical/mbd2/mbd2-kinetic.md)):
  - **Tank & faces:** `4,000 mB` `gas` trait filtered to `#faetouched:gases`, accessible on the 4 non-shaft sides and null side (Jade). Front and back are spinning shaft faces (`4 su/RPM`, Gearshift textures).
  - **Output rate (every 10 offset ticks):** Places on the gas's buoyancy side first (up for rising, down for sinking), else the first open non-shaft side; drains strictly via `FluidStack` (never `int`, avoiding Rhino overload ambiguity). Unpowered: `1` layer/action (`12.5 mB/t`). Powered: earns `max(125, 5 × |RPM|)` mB/action (`~2.6` layers at 64 RPM, `~5.1` at 128, `~10.2` at 256; max `40`, carrying fractional remainder).
  - **Wrenching:** Right-clicking any face with a Create or Extended Wrench turns the front a quarter turn the same way (side clicks proxy to `onWrenched` as top clicks so `NON_Y_AXIS` does not half-flip; respects `mayBuild()`).
- **Gas Collector (`faetouched:gas_collector`):** KubeJS block entity with a `4,000 mB` `#faetouched:gases` tank on all sides + null side. Every `10` ticks takes `1` layer from each adjacent gas cell matching its tank/filter, runs rime intakes (below), and receives gas from adjacent pulling nozzles.
  - **Filter slot:** 1-slot inventory attachment accepting imprinted `faetouched:gas_filter_imprinted` only, accessible to hoppers/funnels on **top and bottom faces only** (so Jade shows the tank, not the filter). Legacy `faetouched_gas_filter` NBT keys auto-migrate into the slot.
- **Right-click Tank View UI:** Non-sneaking right-clicks on Vent or Collector open a 1-slot KubeJS inventory screen titled with live contents (e.g., `Gas Collector: Steam, 520 mB (4 layers + 20 mB)`). Priority order: (1) imprinted filter inserts/swaps on Collector; (2) sneak + empty hand removes Collector filter; (2b) wrench rotates Vent; (3) sneak + item passes to vanilla placement; (4) blank filter imprints from look-ray cloud; (5) opens screen. An orphan sweep every `5` ticks closes screens if the block was broken (including drills/explosions), unloaded, or the player moved `> 8` blocks away; fake players get no screen.
- **Placeholder recipes:** `faetouched:gases/gas_vent`, `faetouched:gases/gas_collector`, `faetouched:gases/gas_filter` (2 blank from paper + charcoal), `faetouched:gases/gas_filter_clear` (imprinted → blank).

## Create Fans, Nozzles & Filters

Create's `EncasedFanBlockEntity` (`airCurrent.direction`, `pushing`, `maxDistance`, `getSpeed()`) drives gas movement directly — **current overrides buoyancy** inside the region, with normal rules resuming immediately past its end (no coast; no hose pulleys).

- **Discovery & budget:** Fans register on placement/neighbour breaks and via a rotating player-area scan (`1` player/tick, every `100` ticks, `6`-chunk radius via `getChunkNow`: finished chunks only, never loading or waiting for one). Airflow runs before the 64 cell updates under a global budget of **`512` cell reads/tick** (`GAS_AIRFLOW_READS_PER_TICK`).
- **Pace:** `round(12 - 10 × min(|rpm| / 256, 1))` ticks/step (`12t` slowest, `10t` at 64 RPM, `7t` at 128, `2t` at 256; reach `3`→`20` blocks per Create config). Idle fans wait `20` ticks unless woken by gas written into their current.
- **Straight current:** Moves gas 1 cell downstream-first (no swaps; another gas blocks). Cells stay held until `step + pace + 2` ticks except the downstream end cell. Stopping/changing a fan releases its last two steps' held cells immediately.
- **Nozzle (`create:nozzle` on fan front):** Searches from the nozzle's 5 free faces (permeable blocks act as solid) up to Manhattan distance `R = floor(getMaxDistance())` or the fan's `3×3×3` cube (excluding the fan's own 6 outlet faces), max **`256` cell visits** (`GAS_NOZZLE_VISITS`):
  - **Pulling (world intake):** Earns `max(125, |RPM| × 0.5 × pace)` mB/step (matching Create's pump rate `|RPM|/2` mB/t; draws up to 8 layers/step, carrying fractional mB). Draws fullest adjacent cell first and routes to the fan's other 5 faces: **filtered/matching Collectors first** (round-robin), then **open faces** (1 layer/face), else **backpressure** (draws nothing, conserving mass). Remaining cells step 1 cell closer to the nozzle.
  - **Pushing (disperser):** Moves gas farthest-first 1 step outward (up to `32` edge reads past the search boundary).
- **Gas Filters:** `faetouched:gas_filter` (blank, stack 16) raycasts along the player's look up to block interaction range (passing air, clouds, and permeable blocks), consuming 1 layer from the first cloud hit to grant `faetouched:gas_filter_imprinted` (stack 1, `faetouched_gas` custom data + lore).

## Rime Intake, Gas Sensors, Mask & Safety Lamp

- **Rime Intake (`GAS_INTAKES`, K3):** Rime never forms natural clouds. Every `10`-tick collector action rolls `10 / every` per face touching a listed block and checks conditions **at the ice**:
  - `rime_blue_ice`: `minecraft:blue_ice`, `every: 200` (`5%`, ~1 layer / `10s`), condition `snowy`.
  - `rime_packed_ice`: `minecraft:packed_ice`, `every: 800` (`1.25%`, ~1 layer / `40s`), condition `snowy`.
  - Ice is never consumed; rime goes straight into the collector tank if compatible and not full.
- **Gas-Reading Blocks (`GAS_SENSORS`, K2):** `gasSense(level, pos, spec)` reads up to 6 configured faces and returns `{ met, faces, layers, spent }`, optionally spending layers fullest-first. `GAS_SENSORS` is currently empty (populated as profession machines are built; requires ticking KubeJS block entities, minimum `every: 20`, writing `faetouched_gas_sense_<id>` / `faetouched_gas_layers_<id>` and optional boolean blockstate property). Planned consumers: cold/chill heats, ice/loam moulds, annealing beds, Arbor Dianae jar, steam hood & curing yard (**normal `steam` only** — never `scalding_steam`), vapour chambers, baghouse/brimstone sacks, casting pit, white-lead stack, wind-loft bench, swan loom.
- **Beaked Mask (`faetouched:beaked_mask`, K5):** Plain stack-1 non-armor item tagged `curios:head` (generic `GAS_MASKS` engine checks head armor slot then Curios; because `beaked_mask` is non-armor, it equips strictly in the Curios head slot). Blocks mob effects and damage from `bog_miasma` and `chlorine` (cached `10` ticks per entity/gas; existing effects run out). No recipe yet (quest reward).
- **Sapper's Safety Lamp (`faetouched:safety_lamp`, K5):** Plain stack-1 item checked every `20` ticks while held in either hand across a `3×3×5` box (`45` cells: `y-1..y+3` around feet). Signals `blue` (`custom_model_data: 1`, action bar warning) in `firedamp` and `gutter` (smoke particles + action bar) in `carbon_dioxide` (`GAS_DETECTORS`). Never ignites firedamp. No recipe yet (quest reward).

## AgriCraft Crops & Heddle Medium Bridge

- **AgriCraft crops (settled via [archived gas-mod.md](../../archive/proposals/gas-mod.md)):** Liquid crops use [AgriCraft](../../technical/mods/content-and-qol/agricraft.md) `4.0.31`'s native `fluidloggable_fluids` with settled condensate fluids (`816` blockstates per registered fluid — never register raw gas clouds there). Gas-fed crops sense gases from **beneath the soil** (`block_conditions` 2 blocks below crop sticks or via `R31` fertilizing above).
- **Heddle medium bridge:** A 30-line adapter at the end of `server_scripts/faetouched_gases.js` registers `faetouched:gases` on [Heddle](../../technical/suite-bridges/suite-heddle.md)'s `Medium` interface (no-op when Heddle is absent):
  - Emissions place whole `125 mB` layers via `gasAdd` and return accepted mB (`< 125 mB` refused whole).
  - Readings return cell contents from `gasCell` marked as **not stored** (script engine stores no component data on clouds).
  - `"Is anything simulating here?"` checks whether the cell's chunk is ticking. Replaced transparently when [Effluvia](../suite-roadmap/effluvia.md) takes over.

## Placeholder Art (Final Author Art Pending)

Tracked in `minecraft/kubejs/placeholders-faetouched.md` (generated by `tools/placeholder-art.mjs`):

- `minecraft/kubejs/assets/faetouched/textures/block/gas.png`, `gas_vent.png`, `gas_collector.png`
- `minecraft/kubejs/assets/faetouched/textures/item/beaked_mask.png`, `safety_lamp.png`, `safety_lamp_blue.png` (models `safety_lamp.json`, `safety_lamp_blue.json`), `gas_filter.png`, `gas_filter_imprinted.png`

## Sources

- Live scripts (`faetouched_gases.js`), `mbd2/machines/gas_vent.json`, [gases-legacy.md](../../archive/systems/gases-legacy.md), and [gas-mod.md](../../archive/proposals/gas-mod.md).
