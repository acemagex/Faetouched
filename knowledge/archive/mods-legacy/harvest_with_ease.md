---
type: Mod
title: Harvest with ease
description: Server-side mod that lets players right-click fully grown crops to harvest and replant them instantly.
resource: https://modrinth.com/mod/W4Ajthd2
tags: [farming-food, food, game-mechanics, utility]
mods: { harvest_with_ease: "9.4.0" }
integrates: [farmersdelight]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T00:57:02Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/harvest-with-ease-neoforge-1.21-9.4.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/harvest-with-ease
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/W4Ajthd2
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/harvest_with_ease-common.toml]
---

# What it adds

- Right-click a fully grown crop to harvest and replant it in one step; works with vanilla crops, most modded crops, nether wart and cocoa beans.[^page]
- Server-side only, but a client without it can see block flashing when harvesting while holding a block; the page suggests setting the config option `require hoe` to true.[^page][^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Cobweb](/mods/cobweb.md).[^meta]

# Config

- [harvest_with_ease-common.toml](../../../minecraft/config/harvest_with_ease-common.toml)

# Integration points

- [Farmer's Delight](/mods/farmersdelight.md): its harvest handler special-cases Farmer's Delight's tomatoes (`farmersdelight:tomatoes`); other modded crops are handled generically.[^page][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: food, game-mechanics, utility).

# Open questions

- None yet.

[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
[^jar]: Installed jar contents (classes and metadata).
