---
title: Gases
summary: Live dual-form KubeJS gas engine (17 fluids + replaceable cloud blocks), 40 reactions, Create airflow, gear, Heddle medium bridge, and Phase 3a Effluvia link.
kind: router
status: active
updated: 2026-12-20
covers:
  - minecraft/kubejs/startup_scripts/faetouched_gases.js
  - minecraft/kubejs/server_scripts/faetouched_gases.js
  - mbd2/machines/gas_vent.json
relates_to:
  - knowledge/gameplay/suite-roadmap/effluvia.md
  - knowledge/technical/suite-bridges/suite-heddle.md
---

# Gases

Faetouched runs a live dual-form gas engine implemented in KubeJS fluids and layered cloud blocks: one conserved quantity (`1 layer = 125 mB`, `8 layers = 1,000 mB`) moves seamlessly between Create pipes/tanks and physical clouds in the world.

| Doc | Kind | Read when you need... |
|---|---|---|
| [Catalog & Simulation](catalog-and-simulation.md) | spec | Dual-form contract, 17-gas table, density order, settling condensates, ceilings, sim loop, drift, pressure BFS, permeable runs |
| [Reactions, Bleaching & Vibrations](reactions.md) | spec | Rule schema, 7 conditions, block results, all 40 rules (`R1`–`R40`), explosions, `R24` bleaching, sculk frequencies, reaction fluids |
| [Machines, Airflow, Gear & Heddle Bridge](machines-and-gear.md) | spec | Open pipes, kinetic Gas Vent (MBD2), Collector, Tank View UI, fans/nozzles/filters, rime intake, sensors, Mask, Lamp, AgriCraft crops, Heddle bridge, art |
| [Testing & Open Items](testing-and-open-items.md) | guide | `/gas` & `/gas debug` test rig (`230 + 3` chambers), `542`-mutant control workflow, remaining in-game checks, open tuning questions |

> **Planned Java port:** Phase 3a [Effluvia](../suite-roadmap/effluvia.md) replaces the KubeJS engine behind Heddle's `Medium` contract, adding per-cell gas Qualia and bounded chunk-hold ticking.

## Settled Design Decisions

- **No third-party gas mod:** Mekanism, Gasworks, Create: Smog, Gassy, PneumaticCraft, and Chemica were rejected; live KubeJS fluids (`#faetouched:gases`) + cloud blocks (`faetouched:<gas>_cloud`) run today until first-party [Effluvia](../suite-roadmap/effluvia.md) takes over.
- **No mixing & strict layering:** Denser gases always swap below lighter gases; combinations happen strictly through explicit reaction rules.
- **Replaceable clouds & visible steps:** Clouds copy `minecraft:structure_void` (replaceable, `DESTROY` push reaction) and set `.transparent(false)` so stepped layer side faces draw.
- **Tactile pacing & plumes:** Global `GAS_INTERVAL_SCALE = 3`; straight moves roll drift (`0.33` rising, `0.2` sinking) splitting `floor(L/2)` diagonally into spreading cones.
- **Condensation pattern:** Gas-to-fluid reactions yield 8 layers of heavy condensate (8-for-8) that settles into fluid after 20 real ticks still (disabled in ultrawarm dimensions).
- **Pass-through & crops:** Gases cross `#faetouched:gas_permeable` runs up to 64 blocks and act on [AgriCraft](../../technical/mods/content-and-qol/agricraft.md) crops from beneath the soil (liquid crops use AgriCraft fluidlogging). Host-block gaslogging is **unbuilt in KubeJS and stays open for Effluvia** (author call, 2026-12-20).
- **Reactions never drop items directly:** Block results do one `setBlock` or `randomTick`. `GAS_OPEN_FLAME` excludes torches, lanterns, furnaces, and blaze burners.
- **Outlet, intake & gear roles:** Open pipes stay a slow leak (`~1 mB/t`); MBD2 kinetic **Gas Vent** is the pipe-to-world outlet; Create's **Nozzle** on an encased fan is the RPM-scaled world intake; **Rime** never forms natural clouds (drawn from blue/packed ice in snowy biomes); **Beaked Mask** is Curios `curios:head` only.

## Key Reference Numbers

| Quantity | Value |
|---|---|
| Layer / full cloud block | `125 mB` / `8 layers` (`1,000 mB`) |
| Registered gases / reactions | `17` gases (`6` rising, `11` sinking incl. `5` condensates) · `40` rules (`R1`–`R40`) |
| Simulation tick budget | `64` cell updates/tick · `192` pressure BFS visits/tick (`48`/search) · `2` ignitions/tick |
| Airflow tick budget | `512` cell reads/tick · fan pace `12`→`2` ticks (`1`→`256` RPM) · nozzle search `256` cells |
| Ceilings | Rising: `level.getMaxBuildHeight() - 1` (Overworld `Y 319`, End `Y 255`); Nether override `Y 120` |
| Vent / Collector tank & cadence | `4,000 mB` tank · acts every `10` ticks (`1` layer/10t unpowered vent; `5 × |RPM|` mB powered) |
| Sculk vibration frequencies | Block `10` · Gas `11` · Vanish `12` · Fluid/Settle `13` · Explode `15` |

## Sources

- Archived monolith & v1 router: [gases-legacy.md](../../archive/systems/gases-legacy.md), [gases-index.md](../../archive/wave3-v1-systems/gases-index.md).
