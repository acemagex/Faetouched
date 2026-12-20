---
type: Mod
title: TerraBlender
description: A library for adding biomes in a simple way that stays compatible with other biome mods.
resource: https://modrinth.com/mod/kkmrDlKT
tags: [library, worldgen]
mods: { terrablender: "4.1.0.8" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/TerraBlender-neoforge-1.21.1-4.1.0.8.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/terrablender
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/terrablender.toml]
---

# What it adds

- A library for adding biomes in a simple and compatible manner with Minecraft's biome and terrain system.[^jar][^modrinth]
- Data under its own namespace; no registry entries.[^meta]
- Documentation is on the [TerraBlender wiki](https://github.com/Glitchfiend/TerraBlender/wiki).[^modrinth]

# Role in the pack

A library needed by [biomesoplenty](/mods/biomesoplenty.md), [biomeswevegone](/mods/biomeswevegone.md), [climaterivers](/archive/mods-legacy/climaterivers.md), [terrablenderfix](/archive/mods-legacy/terrablenderfix.md) and [yungscavebiomes](/archive/mods-legacy/yungscavebiomes.md).[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [biomesoplenty](/mods/biomesoplenty.md), [biomeswevegone](/mods/biomeswevegone.md), [climaterivers](/archive/mods-legacy/climaterivers.md), [terrablenderfix](/archive/mods-legacy/terrablenderfix.md), [yungscavebiomes](/archive/mods-legacy/yungscavebiomes.md).[^meta]

# Config

- [terrablender.toml](../../minecraft/config/terrablender.toml): TerraBlender's settings. The pack changes three `[general]` values from 4.1.0.8's defaults: `overworld_region_size` 6 (default 3, range 2-6, so the maximum; 4 at the first commit, 6 since 3aef5b7 on 2026-11-20 for B-031's size field), `vanilla_overworld_region_weight` 6 (default 10) and `vanilla_nether_region_weight` 8 (10); `nether_region_size` and every `[end]` value are defaults. Defaults and range read from `TerraBlenderConfig.class` in the jar (2026-11-25); the +23% that enlarging regions alone gave typical biomes is in [biome distribution](/archive/proposals/biome-distribution.md).

# Integration points

- None found in its own jar.
- The other direction: [WorldWeaver](/archive/mods-legacy/wover.md), which BetterEnd and BetterNether need, imports TerraBlender's region and End biomes when TerraBlender is loaded and sets TerraBlender's surface-rule category (see its concept).

# Test pack

`test`: adds worldgen, no recipe types.

# Open questions

- None open.

[^jar]: Installed jar TerraBlender-neoforge-1.21.1-4.1.0.8.jar: its mod metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
