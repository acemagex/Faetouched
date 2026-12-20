---
type: Mod
title: Supplementaries Squared
description: Extra block variations for Supplementaries that do not fit in the base mod.
resource: https://modrinth.com/mod/dCCkNFwE
tags: [building, decoration]
mods: { suppsquared: "1.21-1.2.18" }
integrates: [supplementaries]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:56:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/suppsquared-neoforge-1.21-1.2.18.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/supplementaries-squared
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/suppsquared-common.toml]
---

# What it adds

- Additional block variations for Supplementaries.[^jar][^modrinth]
- About 119 items and 118 blocks are registered.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Moonlight Lib](/mods/moonlight.md), [Supplementaries](/mods/supplementaries.md)[^meta]

# Config

- [minecraft/config/suppsquared-common.toml](../../../minecraft/config/suppsquared-common.toml): common settings

# Integration points

- [Supplementaries](/mods/supplementaries.md): an add-on that requires it; its coloured sacks, gold candle holders and heavy key join Supplementaries' `sacks`, `candle_holders` and `keys` tags, so they work in Supplementaries' mechanics.[^meta][^jar]
- Its `farmersdelight` knife tag sits in the pre-1.21 `tags/blocks/` folder; its sacks are knife-mineable anyway, through Supplementaries' own tag on `#supplementaries:sacks`, so Farmer's Delight is not listed.[^jar]
- Also has compat for Alex's Mobs, Buzzier Bees, Cave Enhancements, Caverns and Chasms and Endergetic, which are not in the pack.[^meta]

# Test pack

`test`: adds 119 items, 118 blocks, no recipe types.

# Open questions

- Nothing about this mod has been playtested; check in game what it does beyond the summary.
- Does NeoForge 21.1 still read the legacy `data/farmersdelight/tags/blocks/` folder? If it does, that tag is a (redundant) Farmer's Delight integration.

[^jar]: Installed jar metadata (description, authors, license, dependencies), plus its data.
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
