---
type: Mod
title: Oh The Biomes We've Gone
description: Sequel to Oh The Biomes You'll Go, with 50+ new biomes.
resource: https://modrinth.com/mod/NTi7d3Xc
tags: [worldgen, adventure, decoration]
mods: { biomeswevegone: "2.6.4" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/Oh-The-Biomes-Weve-Gone-NeoForge-2.6.3.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/oh-the-biomes-weve-gone
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/biomeswevegone/misc.json, ../../minecraft/config/biomeswevegone/mob_spawn.json, ../../minecraft/config/biomeswevegone/trades.json, ../../minecraft/config/biomeswevegone/world_generation.json]
---

# What it adds

- Sequel to Oh The Biomes You'll Go, adding a variety of new biomes, with over 50 biomes in the Modrinth summary.[^jar][^modrinth]
- Registers about 930 items, about 1,020 blocks and 6 entity types.[^meta]

# Role in the pack

No pack-specific role decided yet. It shares the overworld with Biomes O' Plenty and Regions Unexplored through TerraBlender regions, with RU replacing parts of vanilla's slots by Lithostitched injectors ([decision 0012](/decisions/0012-disabling-biomes.md), "Context"; [worldgen](/world/worldgen/index.md)). In the `/biome share` run of 2026-11-20 (radius 50,000, Y 64, all samples, oceans included: `minecraft:ocean` alone 7.4%) the shares were vanilla 35.9%, Regions Unexplored 19.1%, Oh The Biomes We've Gone 18.6% and Biomes O' Plenty 12.7%; `biome-share.json` is rewritten by every `/biome share` run, so rerun before citing.

# Dependencies

- **Requires:** [CorgiLib](/archive/mods-legacy/corgilib.md), [GeckoLib 4](/mods/geckolib.md), [Oh The Trees You'll Grow](/archive/mods-legacy/ohthetreesyoullgrow.md), [TerraBlender](/mods/terrablender.md)
- **Required by:** [Dynamic Trees - Oh The Biomes We've Gone](/archive/mods-legacy/dtbwg.md)

# Config

- [minecraft/config/biomeswevegone/misc.json](../../minecraft/config/biomeswevegone/misc.json) - miscellaneous settings
- [minecraft/config/biomeswevegone/mob_spawn.json](../../minecraft/config/biomeswevegone/mob_spawn.json) - mob spawn settings
- [minecraft/config/biomeswevegone/trades.json](../../minecraft/config/biomeswevegone/trades.json) - trade settings
- [minecraft/config/biomeswevegone/world_generation.json](../../minecraft/config/biomeswevegone/world_generation.json) - generation settings

# Integration points

- Also has compat for Serene Seasons (crop season and biome tags) and WTHIT (a tooltip plugin), which are not in the pack.[^meta][^jar]

# Test pack

`test`: adds 934 items, 1016 blocks, 6 entity types, worldgen, no recipe types.

# Open questions

- None open.

[^jar]: Installed jar `Oh-The-Biomes-Weve-Gone-NeoForge-2.6.3.jar`, META-INF/neoforge.mods.toml (description, dependencies) and compat code.
[^modrinth]: Modrinth project summary for `oh-the-biomes-weve-gone`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
