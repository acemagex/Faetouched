---
title: Create
summary: Kinetic tech mod at the centre of the pack.
kind: reference
status: active
updated: 2026-12-24
---

# Create

**Mod ID:** `create` `6.0.10` (`create-1.21.1-6.0.10.jar`)

## Role in the pack

The core tech mod. [Factories](../../../gameplay/factories.md) take Create stress as power, and Create drives Faetouched's shared mechanical backbone ([Economy](../../../gameplay/economy.md) notes the parked Stock Demand market).

## Dependencies

- **Required by:** [Create: Bells & Whistles](../../../archive/mods-legacy/bellsandwhistles.md), [Create Bits 'n' Bobs](../../../archive/mods-legacy/bits_n_bobs.md), [Create: Copycats+](../../../archive/mods-legacy/copycats.md), [Create Heat JS](../../../archive/mods-legacy/create_heat_js.md), Create: Better Belt, AgriCraft Create Compat, [Create Mechanical Extruder](../../../archive/mods-legacy/create_mechanical_extruder.md), [Create: Mobile Packages](../../../archive/mods-legacy/create_mobile_packages.md), [Create: Power Loader](../../../archive/mods-legacy/create_power_loader.md), [Create cobblestone](../../../archive/mods-legacy/createcobblestone.md), [Create Deco](../../../archive/mods-legacy/createdeco.md), [Create Diesel Generators](createdieselgenerators.md), [Create: Liquid Fuel](../../../archive/mods-legacy/createliquidfuel.md), [Create Ore Excavation](createoreexcavation.md), [KubeJS Diesel Generators](../../../archive/mods-legacy/dg_js.md), [Extended Wrenches](../../../archive/mods-legacy/extendedwrenches.md), and [KubeJS Create](kubejs_create.md).

## Integration points

- [Biomes O' Plenty](../worldgen/biomesoplenty.md): milling and crushing recipes for its materials, loaded only when it is present.
- [Oh The Biomes We've Gone](../worldgen/biomeswevegone.md): milling, pressing, cutting, filling and crushing recipes for its materials, loaded only when it is present.
- [Curios API](../../../archive/mods-legacy/curios.md): the goggles go in the Curios head slot (a `curios` item tag) and render there.
- [Dynamic Trees](../worldgen/dynamictrees.md): compat code so Create's tree felling handles Dynamic Trees' trees.
- [Farmer's Delight](../../../archive/mods-legacy/farmersdelight.md): compat code plus haunting, emptying and filling recipes for its rotten tomato and milk bottle, loaded only when it is present.
- [FramedBlocks](../../../archive/mods-legacy/framedblocks.md): compat code for framed blocks in schematics.
- [Just Enough Items (JEI)](../../../archive/mods-legacy/jei.md): a JEI plugin with categories for Create's recipe types, including sequenced assembly.
- [JourneyMap](../../../archive/mods-legacy/journeymap.md): shows trains on the JourneyMap map (optional dependency on its API, plus a train-map compat class).
- [Regions Unexplored](../worldgen/regions_unexplored.md): milling, cutting, mixing and filling recipes for its materials, loaded only when it is present.
- [Sodium](../performance/sodium.md): rendering compat code; the optional dependency asks for Sodium 0.6.9 or later for the APIs it uses.
- [Supplementaries](../content-and-qol/supplementaries.md): a milling recipe, loaded only when it is present.
- Also has compat for ComputerCraft, FTB Chunks, Xaero's World Map, Inventory Sorter, Tinkers' Construct and Quark, and conditional recipes for many more mods (Aether, Botania, Mekanism, Thermal and others), which are not in the pack.
- Other mods build on Create in the other direction: [KubeJS Create](kubejs_create.md) adds Create's recipe types to KubeJS, and factory multiblocks draw Create stress and RPM through [Multiblocked2](mbd2.md)'s built-in Create integration.

## Test pack

`light`: registers Create's recipe types and machines, the base of the factories.

## Mods to evaluate

Not installed; weighed only if a profile points at the cost they address (the author's call, 2026-11-11).

- **Create: Threaded Trains**: runs the railway network's calculations on a second thread beside the server tick; server-side; its page says it works with all Create 6 versions and warns that add-ons touching Create's train code can freeze or crash the server. Evaluate if the spark scenario S1 in the [stack limits report](../../../../reference/research/2026-11-11-stack-limits.md) shows `GlobalRailwayManager.tick` as the cost. First check: [Create: Power Loader](../../../archive/mods-legacy/create_power_loader.md) adds a mixin to `Train#tick`, the kind of add-on the warning is about. Its version for NeoForge 1.21.1 and its mod ID are not confirmed yet.

## Known fault: hitches from its drawing library

Flywheel, inside Create's jar, gives its helper threads a low priority. By itself that makes the drawing thread wait for them whenever the processors are busy, above all over new land and with no machine near. [Faetouched Fixes raises them](../../../../fixes/docs/flywheel-helpers.md) at every start. Cause, reports and repairs: [Flywheel's hitches](../../../../reference/research/2026-12-24-flywheel-hitches.md). With a shader pack on, Flywheel turns itself off and the fault is gone.

## Open questions

- Create 6 changed many internals. Check each Create addon against 6.0.10 before relying on it.
- At game start Create failed in `RegisterClientExtensionsEvent`: "Duplicate client extensions registration for create:cardboard_helmet"; both the old and the new registration are Create's own `CardboardArmorStealthOverlay`, so Create's registration ran twice. It happened on the first launch after adding [Icon Exporter](../../../archive/mods-legacy/iconexporter.md) and [Cyclops Core](../../../archive/mods-legacy/cyclopscore.md); it is intermittent (see those concepts). It came back: four more crash reports with the same error (2026-11-20 08:49 and 20:38, 2026-11-21 10:36 and 18:14), each fine on the next launch. [Azimuth](../performance/azimuth.md) "Known issues" holds the cause (traced from source, untested in this pack: Azimuth 1.4.10's `fix.RegistrateOTERFix` can flush Create's queued client-extension listeners twice) and the patch; [Faetouched Fixes](../../../../fixes/docs/index.md) 1.2.0's `registrate_listener_dedupe` guards against it (B-082, not yet tested in game).

## Sources

- Installed jar `create-1.21.1-6.0.10.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
