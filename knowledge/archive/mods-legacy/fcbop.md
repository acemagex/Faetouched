---
type: Mod
title: "Farmer's Cutting: Biomes O' Plenty"
description: Adds Farmer's Delight cutting recipes for Biomes O' Plenty.
resource: https://modrinth.com/mod/QWfaJXEc
tags: [farming-food, adventure, decoration]
mods: { fcbop: "2.0.0" }
integrates: [biomesoplenty, farmersdelight]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:16:40Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/farmers-cutting-biomes-o-plenty-2.0.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/farmers-cutting-biomes-o-plenty
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Adds cutting-board recipes for Biomes O' Plenty blocks to Farmer's Delight.[^modrinth]
- Server-side; it adds data only, with no items or blocks.[^meta]
- Its project page is a Modrinth datapack project.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [Farmer's Delight](/mods/farmersdelight.md), [Biomes O' Plenty](/mods/biomesoplenty.md) (named in its description; no declared dependency).[^modrinth]

# Config

No config files.

# Integration points

- [Biomes O' Plenty](/mods/biomesoplenty.md): the recipes take Biomes O' Plenty blocks and plants as their inputs.[^jar][^modrinth]
- [Farmer's Delight](/mods/farmersdelight.md): 93 recipes of Farmer's Delight's `farmersdelight:cutting` type, for the Cutting Board.[^jar]

# Test pack

`test`: data-only: Cutting Board recipes for Biomes O' Plenty, a test-pack mod.

# Open questions

- None yet.

[^jar]: Installed jar `farmers-cutting-biomes-o-plenty-2.0.0.jar`: `META-INF/neoforge.mods.toml` and the recipe files under `data/fcbop/recipe/cutting/`.
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
