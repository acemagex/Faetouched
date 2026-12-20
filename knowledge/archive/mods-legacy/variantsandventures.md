---
type: Mod
title: Variants&Ventures
description: Adds multiple new mob variants integrated into the Minecraft world.
resource: https://modrinth.com/mod/lNDRiXkY
tags: [mobs, adventure, worldgen]
integrates: [biomesoplenty, regions_unexplored, yet_another_config_lib_v3]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:58Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/variantsandventures-neoforge-1.0.30+mc1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/variants-and-ventures
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/variantsandventures.json]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.0.30, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

- Adds multiple new mob variants integrated into the world.[^jar][^modrinth]
- Registers 4 entity types and 4 items.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [resourcefullib](/mods/resourcefullib.md).

**Optional / integrates with:** [yet_another_config_lib_v3](/mods/yet_another_config_lib_v3.md).

# Config

- [minecraft/config/variantsandventures.json](../../../minecraft/config/variantsandventures.json): the mod's settings

# Integration points

- [Biomes O' Plenty](/mods/biomesoplenty.md): its biome collection tags (`data/variantsandventures/tags/worldgen/biome/collections/*.json`) list Biomes O' Plenty biomes, and its `has_<mob>` spawn tags include those collections, so its mob variants spawn there.[^jar]
- [Regions Unexplored](/mods/regions_unexplored.md): the same collection tags list Regions Unexplored's cold deciduous forest, cold boreal taiga, frozen pine taiga and frozen tundra.[^jar]
- Also lists Terralith, Oh The Biomes You'll Go, Project Vibrant Journeys and Wythers biomes in the same collection tags, which are not in the pack.[^jar]
- [YetAnotherConfigLib](/mods/yet_another_config_lib_v3.md): an optional dependency; `config/client/gui/VariantsAndVenturesConfigScreen` builds its in-game config screen with the YACL API.[^meta][^jar]

# Test pack

`test`: adds 4 items, 4 entity types, worldgen, no recipe types.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `variantsandventures-neoforge-1.0.28+mc1.21.1.jar`, mod metadata, classes and data.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
