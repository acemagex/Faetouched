---
title: Streams Reflowing
summary: "Adds flowing streams, rivers and lakes to any terrain."
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/config/streamsreflowing/**
  - minecraft/config/reflowing-client.properties
  - minecraft/config/reflowing.properties
---

# Streams Reflowing

**Mod ID:** `streamsreflowing` `3.0.0-pre218` (`StreamsReflowing-1.21.1-neoforge-3.0.0-pre218.jar`). Its blocks, fluids and world data sit in a mod inside its jar, `reflowing` (Reflowing Core), and keep their `streamsreflowing:` names.

## What it adds

- Adds flowing streams, rivers and lakes to any terrain.
- Registers 1 block and 2 fluids.
- **Wands** (since 2.16.1 and 2.17.0): the Flow Wand draws currents by hand, like a pen tool, with a still mode that calms water; the Carve Wand lays out a path with a width and height at each point and carves it into the ground as a real stream with banks and a current. Ctrl+Z undoes the last wand action, ground dug included. Both are a vanilla `minecraft:brush` with custom data, crafted from two sticks over a nautilus shell (Flow) or a Heart of the Sea (Carve); the two recipes load only while the `wands` setting is on.
- **Commands:** `/streams reflow radius <blocks>` (or `all`) gives water already in a world a current that runs downhill; `/streams reflow carve radius <blocks>` carves streams into land generated without the mod, leaving lived-in places and villages alone, with a preview first and `/streams reflow carve undo`; `/streams wand` hands out a Flow Wand.

## Role in the pack

No pack-specific role decided yet. **The wands stay on for now** (the author's call, 2026-11-26): `wands=true`, so both recipes load.

**Don't read its code** (our tools don't: `tools/closed-jars.js`). The licence (all rights reserved) forbids decompiling, and `META-INF/NOTICE-AI.txt` says the same to AI assistants. Free to use: its settings, logs and crash reports, and the author's public documentation at `github.com/nice-john/SR-Public`.

## Config

- [minecraft/config/streamsreflowing/](../../../../minecraft/config/streamsreflowing/)
- [minecraft/config/reflowing-client.properties](../../../../minecraft/config/reflowing-client.properties) - client settings
- [minecraft/config/reflowing.properties](../../../../minecraft/config/reflowing.properties) - world settings. 3.0 takes them over from `streamsreflowing.properties` at its first start and renames that file `.imported`. Three old defaults change on the way: `widthScale` 1.0 to 0.75 (new worlds only), `helpRegionsAtOnce` 3 to `auto`, `vesselDriftSpeed` 30 to 1 (Sable vessels, not in the pack).
- **Worlds made before 3.0 keep their old streams:** new banks, bends, widths, splits and lakes come in new worlds only. In every world, new land gets plunge pools, alcoves behind falls and bank scenery.
- **Large rivers and erosion do nothing here:** they need Rivers Reflowing and Earth Reflowing, which are not in the pack, though their settings stand in the file.
- **`playersHelpServer=true` logs one error for each world** (`streamsreflowing-helper`: `Registry loading errors`, on `twilightforest:raw_biome_noise`): the helper can't read Twilight Forest's world data. Streams come out all the same, since the game does the work without it.
- `streamsreflowing/bank_styles/` holds the bank style guide and examples, rewritten by 2.17.x: each ring now has a single reach (out from the water plus up), older files still load, and new fields include `steepness`, `wander_across`, `wander_along`, `shore_reach`, `claims_banks` and `blob_size`. Bank and stream changes reach new land only.
- **Proposed, not applied:** `adaptiveGridRead=true` -> `false` (the log showed it reading 64-100% of the blended grid nodes for real on Terralith's rugged terrain, so its saving mostly vanishes) and `terrainAccuracyLevel` MEDIUM -> LOW (fewer points). Both change the shape of the streams for a small gain, and apply to new land only ([findings](../../../../reference/research/2026-11-19-chunkgen-profile.md)). The config still has `adaptiveGridRead=true` and `terrainAccuracyLevel=MEDIUM`.

## Integration points

- [Concurrent Chunk Management Engine](../performance/c2me.md): `worldgen/ChunkStepDefer` checks whether C2ME is loaded.
- [Create](../core-and-tooling/create.md): a mixin, `neoforge/mixin/CreateDrainMixin`, patches Create's `FluidDrainingBehaviour`.
- [Dynamic Trees](dynamictrees.md): `compat/DynamicTreesCompat` hooks Dynamic Trees' ground finder during worldgen so its trees are not planted in stream and lake water.
- [Iris](../performance/iris.md): a mixin, `WorldRenderingSettingsMixin`, references Iris's `WorldRenderingSettings`.
- [Oh The Biomes We've Gone](biomeswevegone.md): `worldgen/StreamsWorldgen` names its noise-sphere feature, and the NeoForge config's default stream biome blacklist includes `biomeswevegone:crag_gardens`, so no streams are carved there (the pack's [world config](../../../../minecraft/config/reflowing.properties) keeps that default).
- [Sodium](../performance/sodium.md): a mixin, `SodiumWaterFamilyMixin`, patches Sodium's `DefaultFluidRenderer`.
- [Waystones](../../../archive/mods-legacy/waystones.md): its placed-feature tag `biome_boost_excluded` lists Waystones' wild waystone features (`waystones:waystone` and its five stone variants) as optional entries, leaving them out of its biome boost.
- Also has compat for Flowing Fluids, Particular, Physics Mod, ReTerraForged, and Sable, which are not in the pack, and for Distant Horizons, which is switched off.

## Test pack

`test`: adds 1 block, 2 fluids, worldgen, no recipe types.

## Open questions

- How do its streams interact with [Climate Rivers](../../../archive/mods-legacy/climaterivers.md) and [Underground Rivers](../../../archive/mods-legacy/underground_rivers.md)? Check in game.
- **Can `fastChunkLoading` go back on?** It has been off since 2026-11-22 only as a test for the "Network Protocol Error" disconnects (`LongArray with size N is bigger than allowed M`, on new land). Fast Noise very likely caused those ([performance index](../performance/index.md), "Setting Kept So Land Arrives Whole"). What the setting brings here is not measured.

## Sources

- Installed jar `StreamsReflowing-1.21.1-neoforge-3.0.0-pre218.jar`, its changelog on Modrinth, a hidden client on a copy of the author's world (2026-12-25) (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/streamsreflowing/**`, `minecraft/config/reflowing-client.properties`, `minecraft/config/reflowing.properties`.
