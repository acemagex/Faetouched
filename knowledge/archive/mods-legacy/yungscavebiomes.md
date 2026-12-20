---
type: Mod
title: YUNG's Cave Biomes
description: Adds new vanilla-style cave biomes with underground content.
resource: https://modrinth.com/mod/cs7iGVq1
tags: [worldgen, adventure, mobs]
mods: { yungscavebiomes: "1.21.1-NeoForge-3.1.1" }
integrates: [jei]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/YungsCaveBiomes-1.21.1-NeoForge-3.1.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/yungs-cave-biomes
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/yungscavebiomes-neoforge-1_21_1.toml]
---

# What it adds

- Adds new vanilla-style cave biomes and underground content.[^jar][^modrinth]
- Registers 30 items, 26 blocks and 3 entity types.[^meta]

# Role in the pack

No pack-specific role decided yet beyond placement. Since 2026-11-21 and 22 its two cave biomes (Lost Caves and Frosted Caves) are placed by the pack's cave zones ([Caves](/proposals/caves.md), option A): a depth wrap stops every mod's own cave placement, and the `cave_zone` injectors place them in even slices (25 cave biomes in the headless runs, 3.66-4.25% each). Its TerraBlender region (weight 3, [decision 0012](/decisions/0012-disabling-biomes.md)) still shapes the surface and uses the vanilla surface table.

# Dependencies

**Requires:** [geckolib](/mods/geckolib.md), [terrablender](/mods/terrablender.md), [yungsapi](/mods/yungsapi.md).

# Config

- [minecraft/config/yungscavebiomes-neoforge-1_21_1.toml](../../../minecraft/config/yungscavebiomes-neoforge-1_21_1.toml): the mod's settings

# Integration points

- [JEI](/mods/jei.md): a JEI plugin (`modcompat/YungsCaveBiomesJEIPluginNeoForge`) in the jar.[^jar]
- Also adds its cave biomes to an underground-biome tag of Traveler's Titles, which is not in the pack.[^jar]

# Test pack

`test`: adds 30 items, 26 blocks, 3 entity types, worldgen, no recipe types.

# Open questions

- Its biomes' look in game (placement is by the pack's cave zones, see "Role in the pack"; the shares are headless-server runs, not the author's game).

[^jar]: Installed jar `YungsCaveBiomes-1.21.1-NeoForge-3.1.1.jar`, mod metadata, classes and data.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
