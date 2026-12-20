---
type: Mod
title: Create
description: Kinetic tech mod at the centre of the pack.
resource: https://modrinth.com/mod/LNytGWDc
tags: [core, tech]
mods: { create: "6.0.10" }
integrates: [biomesoplenty, biomeswevegone, curios, dynamictrees, farmersdelight, framedblocks, jei, journeymap, regions_unexplored, sodium, supplementaries]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-29T10:23:49Z }
sources:
  - id: packs
    resource: ../../reference/research/2026-11-11-packs-at-scale.md
    title: Packs-at-scale research report (F4, 2026-11-11)
  - id: jar
    resource: ../../minecraft/mods/create-1.21.1-6.0.10.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: repo
    resource: https://github.com/Creators-of-Create/Create
    title: Source repository
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../minecraft/crash-reports/crash-2026-10-27_11.57.58-client.txt
    title: Crash report crash-2026-10-27_11.57.58-client.txt (not in git)
---

# Role in the pack

The core tech mod. [Factories](/systems/factories.md) take Create stress as power, and Create products are likely goods for the [Stock Demand](/systems/stock-demand.md) market.

# Dependencies

- **Required by:** [Create: Bells & Whistles](/archive/mods-legacy/bellsandwhistles.md), [Create Bits 'n' Bobs](/archive/mods-legacy/bits_n_bobs.md), [Create: Copycats+](/archive/mods-legacy/copycats.md), [Create Heat JS](/archive/mods-legacy/create_heat_js.md), [Create Jetpack](/archive/mods-legacy/create_jetpack.md), [Create Mechanical Extruder](/archive/mods-legacy/create_mechanical_extruder.md), [Create: Mobile Packages](/archive/mods-legacy/create_mobile_packages.md), [Create: Power Loader](/archive/mods-legacy/create_power_loader.md), [Create cobblestone](/archive/mods-legacy/createcobblestone.md), [Create Deco](/archive/mods-legacy/createdeco.md), [Create Diesel Generators](/mods/createdieselgenerators.md), [Create: Liquid Fuel](/archive/mods-legacy/createliquidfuel.md), [Create Ore Excavation](/mods/createoreexcavation.md), [KubeJS Diesel Generators](/archive/mods-legacy/dg_js.md), [Extended Wrenches](/archive/mods-legacy/extendedwrenches.md), [Create Numismatics](/archive/mods-legacy/numismatics.md), [Crafting Recipes For Create](/archive/mods-legacy/recipesforcreate.md), KubeJS Create (in [KubeJS](/mods/kubejs.md)) and MMR Create (in [Modular Machinery Reborn](/archive/mods-legacy/modular-machinery-reborn.md)).[^meta]

# Integration points

- [Biomes O' Plenty](/mods/biomesoplenty.md): milling and crushing recipes for its materials, loaded only when it is present.[^jar]
- [Oh The Biomes We've Gone](/mods/biomeswevegone.md): milling, pressing, cutting, filling and crushing recipes for its materials, loaded only when it is present.[^jar]
- [Curios API](/mods/curios.md): the goggles go in the Curios head slot (a `curios` item tag) and render there.[^jar]
- [Dynamic Trees](/mods/dynamictrees.md): compat code so Create's tree felling handles Dynamic Trees' trees.[^jar]
- [Farmer's Delight](/mods/farmersdelight.md): compat code plus haunting, emptying and filling recipes for its rotten tomato and milk bottle, loaded only when it is present.[^jar]
- [FramedBlocks](/archive/mods-legacy/framedblocks.md): compat code for framed blocks in schematics.[^jar]
- [Just Enough Items (JEI)](/archive/mods-legacy/jei.md): a JEI plugin with categories for Create's recipe types, including sequenced assembly.[^jar]
- [JourneyMap](/archive/mods-legacy/journeymap.md): shows trains on the JourneyMap map (optional dependency on its API, plus a train-map compat class).[^jar]
- [Regions Unexplored](/mods/regions_unexplored.md): milling, cutting, mixing and filling recipes for its materials, loaded only when it is present.[^jar]
- [Sodium](/mods/sodium.md): rendering compat code; the optional dependency asks for Sodium 0.6.9 or later for the APIs it uses.[^jar]
- [Supplementaries](/mods/supplementaries.md): a milling recipe, loaded only when it is present.[^jar]
- Also has compat for ComputerCraft, FTB Chunks, Xaero's World Map, Inventory Sorter, Tinkers' Construct and Quark, and conditional recipes for many more mods (Aether, Botania, Mekanism, Thermal and others), which are not in the pack.[^jar]
- Other mods build on Create in the other direction: KubeJS Create adds Create's recipe types to KubeJS (see [KubeJS](/mods/kubejs.md)), which hard-requires Create.[^meta] Factory multiblocks draw Create stress and RPM through [Multiblocked2](/mods/mbd2.md)'s built-in Create integration (MMR Create did this until 2026-11-20).

# Test pack

`light`: registers Create's recipe types and machines, the base of the factories.

# Mods to evaluate

Not installed; weighed only if a profile points at the cost they address (the author's call, 2026-11-11).

- **Create: Threaded Trains**: runs the railway network's calculations on a second thread beside the server tick; server-side; its page says it works with all Create 6 versions and warns that add-ons touching Create's train code can freeze or crash the server.[^packs] Evaluate if the spark scenario S1 in the [stack limits report](../../reference/research/2026-11-11-stack-limits.md) shows `GlobalRailwayManager.tick` as the cost. First check: [Create: Power Loader](/archive/mods-legacy/create_power_loader.md) adds a mixin to `Train#tick`, the kind of add-on the warning is about. Its version for NeoForge 1.21.1 and its mod ID are not confirmed yet.

# Open questions

- Create 6 changed many internals. Check each Create addon against 6.0.10 before relying on it.
- At game start Create failed in `RegisterClientExtensionsEvent`: "Duplicate client extensions registration for create:cardboard_helmet"; both the old and the new registration are Create's own `CardboardArmorStealthOverlay`, so Create's registration ran twice. It happened on the first launch after adding [Icon Exporter](/archive/mods-legacy/iconexporter.md) and [Cyclops Core](/archive/mods-legacy/cyclopscore.md); it is intermittent (see those concepts). It came back: four more crash reports with the same error (2026-11-20 08:49 and 20:38, 2026-11-21 10:36 and 18:14), each fine on the next launch. [Azimuth](/mods/azimuth.md) "Known issues" holds the cause (traced from source, untested in this pack: Azimuth 1.4.10's `fix.RegistrateOTERFix` can flush Create's queued client-extension listeners twice) and the patch; [Faetouched Fixes](/mods/faetouched_fixes.md) 1.2.0's `registrate_listener_dedupe` guards against it (B-082, not yet tested in game).[^crash]

[^packs]: `reference/research/2026-11-11-packs-at-scale.md`, "What the train-performance mods show" (the mod's ModpackIndex page, read 2026-11-11).
[^jar]: Installed jar contents (compat code, data and metadata).
[^meta]: `reference/mod-meta.json`: dependency lists (required_by).
[^crash]: `minecraft/crash-reports/crash-2026-10-27_11.57.58-client.txt`, read 2026-11-03.
