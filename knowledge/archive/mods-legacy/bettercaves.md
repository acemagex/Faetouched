---
type: Mod
title: YUNG's Better Caves
description: Replaces vanilla cave generation with new cave shapes, underground lakes and rivers, and lava oceans.
resource: https://modrinth.com/mod/Dfu00ggU
tags: [worldgen, adventure, decoration]
mods: { bettercaves: "1.21.1-NeoForge-3.1.7" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/YungsBetterCaves-1.21.1-NeoForge-3.1.6.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/yungs-better-caves
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/bettercaves/neoforge-1_21_1/liquidregions.json, ../../../minecraft/kubejs/data/bettercaves/worldgen/configured_carver/better_cave.json]
---

# What it adds

- Overhauls Minecraft's cave generation.[^jar]
- Adds underground lakes and rivers and lava oceans.[^modrinth]
- Registers no items or blocks under its own namespace in the dumps; it works through world generation.[^meta]

# Role in the pack

It swaps vanilla's cave carvers for its own and, measured on the full pack, carves about 70% of the open space beside Terralith's noise caves. Since 2026-11-21 the pack overrides its `better_cave.json` in `minecraft/kubejs/data/bettercaves/worldgen/configured_carver/` with the two cave carvers' `noise_threshold` lowered by 0.03 (0.92 and 0.79), part of option A; how it works with the other cave mods is in [Caves](/proposals/caves.md), "How caves are made in this pack".

# Dependencies

**Requires:** [yungsapi](/mods/yungsapi.md).

# Config

- [minecraft/config/bettercaves/neoforge-1_21_1/liquidregions.json](../../../minecraft/config/bettercaves/neoforge-1_21_1/liquidregions.json): liquid region settings (by name)
- Each config folder also holds README.txt files shipped by the mod.

# Integration points

- None found.

# Test pack

`test`: adds worldgen, no recipe types.

# Open questions

- Whether it cuts Terralith's pillars: it likely does (the author saw floating bits on 2026-11-22); not checked in game.

[^jar]: Installed jar `YungsBetterCaves-1.21.1-NeoForge-3.1.6.jar`, mod metadata.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
