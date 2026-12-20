---
type: Mod
title: Biomes O' Plenty
description: Adds over 50 biomes with new blocks, trees and flowers.
resource: https://modrinth.com/mod/HXF82T3G
tags: [worldgen, adventure, decoration]
mods: { biomesoplenty: "21.1.0.14" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/BiomesOPlenty-neoforge-1.21.1-21.1.0.14.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/biomes-o-plenty
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/biomesoplenty/biome_toggles.json, ../../minecraft/config/biomesoplenty/gameplay.toml, ../../minecraft/config/biomesoplenty/generation.toml]
---

# What it adds

- Adds over 50 new biomes, blocks and more.[^jar][^modrinth]
- Registers about 430 items, about 430 blocks, 4 fluids and 2 entity types.[^meta]
- Built on TerraBlender and GlitchCore, both hard requirements.[^meta]

# Role in the pack

No pack-specific role decided yet. It shares the overworld with Regions Unexplored and Oh The Biomes We've Gone through TerraBlender regions, with RU replacing parts of vanilla's slots by Lithostitched injectors ([decision 0012](/decisions/0012-disabling-biomes.md), "Context"; [worldgen](/world/worldgen/index.md)). In the `/biome share` run of 2026-11-20 (radius 50,000, Y 64, all samples, oceans included: `minecraft:ocean` alone 7.4%) the shares were vanilla 35.9%, Regions Unexplored 19.1%, Oh The Biomes We've Gone 18.6% and Biomes O' Plenty 12.7%; `biome-share.json` is rewritten by every `/biome share` run, so rerun before citing.

# Dependencies

- **Required by:** [Dynamic Trees - Biomes O' Plenty](/archive/mods-legacy/dtbop.md)
- **Requires:** [GlitchCore](/archive/mods-legacy/glitchcore.md), [TerraBlender](/mods/terrablender.md)[^meta]

# Config

- [minecraft/config/biomesoplenty/biome_toggles.json](../../minecraft/config/biomesoplenty/biome_toggles.json)
- [minecraft/config/biomesoplenty/gameplay.toml](../../minecraft/config/biomesoplenty/gameplay.toml) - gameplay settings
- [minecraft/config/biomesoplenty/generation.toml](../../minecraft/config/biomesoplenty/generation.toml) - generation settings

# Integration points

- Also has compat for Serene Seasons (crop season and biome tags) and Tough As Nails (hot and neutral biome tags), which are not in the pack.[^meta][^jar]

# Test pack

`test`: adds 434 items, 429 blocks, 4 fluids, 2 entity types, worldgen, no recipe types.

# Open questions

- None open.

[^jar]: Installed jar `BiomesOPlenty-neoforge-1.21.1-21.1.0.14.jar`: META-INF/neoforge.mods.toml (description, dependencies) and its data files.
[^modrinth]: Modrinth project summary for `biomes-o-plenty`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
