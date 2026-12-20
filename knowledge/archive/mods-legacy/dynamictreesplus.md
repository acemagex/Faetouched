---
type: Mod
title: Dynamic Trees Plus
description: Vanilla addon for Dynamic Trees, with more than trees.
resource: https://modrinth.com/mod/qaO9Dqpu
tags: [worldgen, decoration]
mods: { dynamictreesplus: "1.3.2" }
integrates: [dynamictrees, patchouli]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/DynamicTreesPlus-neoforge-1.21.1-1.3.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/dynamictreesplus
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/dynamictreesplus-common.toml, ../../../minecraft/config/dynamictreesplus-server.toml]
---

# What it adds

- A vanilla addon for Dynamic Trees; the Modrinth summary is "More than just trees!".[^jar][^modrinth]
- Registers 7 items and 14 blocks.[^meta] The registry dump of 2026-11-21 shows what they are: dynamic red and brown mushrooms (caps, branch, saplings), cacti (pillar, pipe and saguaro saplings, cactus branch, saguaro fruit) and rooty stone and deepslate. Addons build on its types: [Dynamic Trees for Regions Unexplored](/mods/dtru.md) (bioshrooms), [Dynamic Trees - Biomes O' Plenty](/mods/dtbop.md) (glowshroom), [Dynamic Trees - BetterEnd](/mods/dtbetterend.md) (fungi and neon cactus). How they look in game isn't recorded.

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Dynamic Trees](/mods/dynamictrees.md)
- **Required by:** [Dynamic Trees - Oh The Biomes We've Gone](/mods/dtbwg.md), [Dynamic Trees - Terralith](/mods/dtterralith.md).[^meta]
- **Optional for:** [Dynamic Trees - BetterEnd](/mods/dtbetterend.md) and [Dynamic Trees - BetterNether](/mods/dtbetternether.md) (both have mushroom code for it; see their concepts), and [Dynamic Trees - Biomes O' Plenty](/mods/dtbop.md) and [Dynamic Trees for Regions Unexplored](/mods/dtru.md).[^meta]

# Config

- [minecraft/config/dynamictreesplus-common.toml](../../../minecraft/config/dynamictreesplus-common.toml) - common settings
- [minecraft/config/dynamictreesplus-server.toml](../../../minecraft/config/dynamictreesplus-server.toml) - server settings

# Integration points

- [Dynamic Trees](/mods/dynamictrees.md): an addon; it adds mushroom and cactus tree types to Dynamic Trees, with tree data and tags under the Dynamic Trees namespace.[^meta][^jar]
- [Patchouli](/mods/patchouli.md): ships Patchouli guide-book pages (`patchouli_books/`); Patchouli is not required.[^jar]

# Test pack

`test`: adds 7 items, 14 blocks, no recipe types.

# Open questions

- How its mushrooms and cacti look in game isn't recorded.[^jar]

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `dynamictreesplus`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
