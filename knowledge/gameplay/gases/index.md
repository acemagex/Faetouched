---
title: Gases
summary: The pack's 18 gases on the mod Effluvia: fluids and replaceable cloud blocks, 40 reactions as data, and thin scripts for vent, pipes and fans.
kind: router
status: active
updated: 2026-12-30
covers:
  - minecraft/kubejs/startup_scripts/faetouched_gases.js
  - minecraft/kubejs/server_scripts/faetouched_gases.js
  - minecraft/kubejs/data/faetouched/effluvia/**
  - mbd2/machines/gas_vent.json
relates_to:
  - knowledge/gameplay/suite-roadmap/effluvia.md
  - knowledge/technical/suite-bridges/suite-heddle.md
---

# Gases

Faetouched's gases are KubeJS fluids and layered cloud blocks, moved and reacted by the pack's own mod [Effluvia](../../../suite/effluvia/docs/index.md): one conserved quantity (`1 layer = 125 mB`, `8 layers = 1,000 mB`) moves seamlessly between Create pipes/tanks and physical clouds in the world.

| Doc | Kind | Read when you need... |
|---|---|---|
| [Catalog & Simulation](catalog-and-simulation.md) | spec | Dual-form contract, 18-gas table, density order, settling condensates, ceilings, sim loop, drift, pressure BFS, permeable runs |
| [Reactions, Bleaching & Vibrations](reactions.md) | spec | Rule schema, 7 conditions, block results, all 40 rules (`R1`–`R40`), explosions, `R24` bleaching, sculk frequencies, reaction fluids |
| [Machines, Airflow, Gear & Heddle Bridge](machines-and-gear.md) | spec | Open pipes, kinetic Gas Vent (MBD2), Collector, Tank View UI, fans/nozzles/filters, rime intake, sensors, Mask, Lamp, AgriCraft crops, Heddle bridge, art |
| [Testing & Open Items](testing-and-open-items.md) | guide | `/effluvia put` and the test rig, the recordings of the script engine, remaining in-game checks, open tuning questions |

**What lives where:**

| Part | Where |
|---|---|
| Gases, reactions, bleaching, intakes, masks, detectors | Data files in `minecraft/kubejs/data/faetouched/effluvia/` ([format](../../../suite/effluvia/docs/data-formats.md)), read again on `/reload` |
| Movement, reactions, collector, filters, mask and lamp | [Effluvia](../../../suite/effluvia/docs/index.md) |
| Fluids, cloud colours and light, open pipe ends | `startup_scripts/faetouched_gases.js` |
| Vent and its screen; fans and nozzles; tags and recipes | `server_scripts/faetouched_gas_vent.js`, `faetouched_gas_fans.js`, `faetouched_gases.js` |
| The script engine that ran before, and what it did tick by tick | `prototypes/gases/engine/`, `prototypes/gases/traces/` |

## Settled Design Decisions

- **No third-party gas mod:** Mekanism, Gasworks and Create: Smog were turned down for first-party [Effluvia](../suite-roadmap/effluvia.md); Gassy, PneumaticCraft and Chemica were only skipped, not studied. Mekanism's gases are a chemical type of its own that Create's pipes can't carry and scripts can't add to. The pack's gases are KubeJS fluids (`#faetouched:gases`) and cloud blocks (`faetouched:<gas>_cloud`).
- **When a process uses a gas (the author, 2026-11-19):** where it makes the process more interesting, by giving the player something to solve (vent it, catch it, scrub it, keep it from a fire), never as decoration. Each gas has at least three reactions.
- **No mixing & strict layering:** Denser gases always swap below lighter gases; combinations happen strictly through explicit reaction rules.
- **Replaceable clouds & visible steps:** Clouds are replaceable, a piston destroys them, and the sides of stepped layers are drawn.
- **Tactile pacing & plumes:** Global `GAS_INTERVAL_SCALE = 3`; straight moves roll drift (`0.33` rising, `0.2` sinking) splitting `floor(L/2)` diagonally into spreading cones.
- **Condensation pattern:** Gas-to-fluid reactions yield 8 layers of heavy condensate (8-for-8, "for now") that settles into fluid after 20 real ticks still (disabled in ultrawarm dimensions).
- **Pass-through & crops:** Gases cross `#effluvia:permeable` runs up to 64 blocks and act on [AgriCraft](../../technical/mods/content-and-qol/agricraft.md) crops from beneath the soil (liquid crops use AgriCraft fluidlogging). Gas inside host blocks is **unbuilt and left out of Effluvia** (default of 2026-12-22, which the author can reopen).
- **Reactions never drop items directly:** Block results do one `setBlock` or `randomTick`. Open flames exclude torches, lanterns, furnaces, and blaze burners.
- **Outlet, intake & gear roles:** Open pipes stay a slow leak (`~1 mB/t`); MBD2 kinetic **Gas Vent** is the pipe-to-world outlet; Create's **Nozzle** on an encased fan is the RPM-scaled world intake; **Rime** never forms natural clouds (drawn from blue/packed ice in snowy biomes); **Beaked Mask** is Curios `curios:head` only.

## Key Reference Numbers

| Quantity | Value |
|---|---|
| Layer / full cloud block | `125 mB` / `8 layers` (`1,000 mB`) |
| Registered gases / reactions | `18` gases (`7` rising, `11` sinking incl. `5` condensates) · `40` rules (`R1`–`R40`) |
| Simulation tick budget | `64` cell updates/tick · `192` pressure BFS visits/tick (`48`/search) · `2` ignitions/tick |
| Airflow tick budget | `512` cell reads/tick · fan pace `12`→`2` ticks (`1`→`256` RPM) · nozzle search `256` cells |
| Ceilings | Rising: `level.getMaxBuildHeight() - 1` (Overworld `Y 319`, End `Y 255`); Nether override `Y 245` |
| Vent / Collector tank & cadence | `4,000 mB` tank · acts every `10` ticks (`1` layer/10t unpowered vent; `5 × |RPM|` mB powered) |
| Sculk vibration frequencies | Block `10` · Gas `11` · Vanish `12` · Fluid/Settle `13` · Explode `15` |

## Sources

- Archived monolith & v1 router: [gases-legacy.md](../../archive/systems/gases-legacy.md), [gases-index.md](../../archive/wave3-v1-systems/gases-index.md).
