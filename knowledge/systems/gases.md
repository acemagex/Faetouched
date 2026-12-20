---
type: Pack System
title: Gases
summary: Dual-form KubeJS gas system (17 fluids + replaceable cloud blocks) with density simulation, 40 reactions, Create airflow, and Heddle medium bridge.
tags: [gases, fluids, kubejs, create, simulation, reactions]
status: active
mods: { kubejs: "2101.7.2-build.381", kubejs_create: "2101.3.1-build.18", create: "6.0.10", agricraft: "4.0.31", curios: "9.6.1+1.21.1", mbd2: "21.1.3", ldlib2: "2.2.51" }
files: [../../minecraft/kubejs/startup_scripts/faetouched_gases.js, ../../minecraft/kubejs/server_scripts/faetouched_gases.js, ../../mbd2/machines/gas_vent.json, ../../minecraft/ldlib2/assets/mbd2/create_machine/gas_vent.cm]
generated: { by: antigravity/gemini-neon-xhigh, at: 2026-12-20T02:52:42Z }
---

# Gases

Faetouched implements gases natively through KubeJS fluids and layered cloud blocks with zero extra gas mods: one conserved quantity (`1 layer = 125 mB`, `8 layers = 1,000 mB`) moves seamlessly between Create pipes/tanks and physical clouds in the world.

> **Historical record & stub-test logs:** The verbatim pre-split monolith (including full bytecode footnotes and mutant-control build diaries) is preserved in [archive/systems/gases-legacy.md](/archive/systems/gases-legacy.md).

## Modular Documentation Map

| Page | Contents |
|---|---|
| [Catalog & Simulation](gases/catalog-and-simulation.md) | Dual-form contract, 17-gas table, density ordering, settling condensates, ceilings, simulation loop, drift, pressure BFS, permeable runs, and replaceability |
| [Reactions, Bleaching & Vibrations](gases/reactions.md) | Rule schema, conditions, block results, all 40 reaction rules (`R1`–`R40`), explosions, R24 bleaching, sculk vibration frequencies, and reaction fluids |
| [Machines, Airflow, Gear & Heddle Bridge](gases/machines-and-gear.md) | Create open pipes, kinetic Gas Vent (MBD2), Gas Collector, Tank View UI, Create fans/nozzles/filters, rime intake, gas sensors, Beaked Mask, Safety Lamp, Heddle medium bridge, and placeholder art |
| [Testing & Open Items](gases/testing-and-open-items.md) | `/gas` and `/gas debug` test rig sections, floating signs, stub/mutant control workflow, remaining in-game checks, and open design questions |

## Settled Author Design Decisions

- **No separate gas mod:** Implemented as KubeJS fluids (`#faetouched:gases`) + layered cloud blocks (`faetouched:<gas>_cloud`). Mekanism, Gasworks, Create: Smog, Gassy, PneumaticCraft, and Chemica were evaluated and rejected.
- **No mixing & strict layering:** Denser gases always swap below lighter gases; gases do not mix passively (combinations use explicit reaction rules).
- **Replaceable clouds & visible steps:** Clouds copy `minecraft:structure_void` properties (replaceable, `DESTROY` push reaction — sand/pistons/portals destroy clouds) and use `.transparent(false)` so stepped layer side faces draw.
- **Tactile pacing & plumes:** Global tick multiplier `GAS_INTERVAL_SCALE = 3`; straight moves roll drift (`0.33` rising, `0.2` sinking) splitting `floor(L/2)` diagonally into spreading cones.
- **Condensation pattern:** Every gas-to-fluid reaction produces 8 layers of a heavy condensate gas (8-for-8) that settles into its fluid source after 20 ticks still (disabled in ultrawarm dimensions).
- **Pass-through, not gaslogging:** Gas crosses runs of `#faetouched:gas_permeable` (including glass panes) up to 64 blocks. Gaslogging inside blocks stays unbuilt; gases affect [AgriCraft](/mods/agricraft.md) crops from beneath the soil ([gas-mod.md](/proposals/gas-mod.md)).
- **Reactions never drop items directly:** Block results perform a single `setBlock` or `randomTick` (vanilla neighbour pop-offs accepted). One shared `GAS_OPEN_FLAME` list excludes torches, lanterns, furnaces, and blaze burners.
- **Outlet, intake & gear roles:** Open Create pipe ends stay a slow leak (`~1 mB/t`); the MBD2 kinetic **Gas Vent** is the pipe-to-world outlet; Create's **Nozzle** on an encased fan is the RPM-scaled world intake; **Rime** never forms natural clouds (drawn from blue/packed ice in snowy conditions); the **Beaked Mask** is Curios `curios:head` only.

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
