---
type: Mod
title: Critters and Companions
description: Adds vanilla-style animals to the overworld, such as otters, ferrets and koi fish.
resource: https://modrinth.com/mod/Yd4wb5wZ
tags: [mobs]
mods: { crittersandcompanions: "2.7.1" }
integrates: [curios]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:31:56Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/crittersandcompanions-neoforge-1.21.1-2.7.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/critters-and-companions
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/Yd4wb5wZ
    title: Modrinth project page text (body field)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/crittersandcompanions-common.json5]
---

# What it adds

- A vanilla-style creature mod that fills the overworld with new animals.[^jar][^page]
- The page lists creatures such as otters that open clams for pearls, tameable ferrets, and koi fish.[^page]
- Registers 18 entity types, 39 items and 2 blocks.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [architectury](/mods/architectury.md), [geckolib](/mods/geckolib.md), [yet_another_config_lib_v3](/mods/yet_another_config_lib_v3.md).

# Config

- [minecraft/config/crittersandcompanions-common.json5](../../../minecraft/config/crittersandcompanions-common.json5): common settings

# Integration points

- [Curios API](/mods/curios.md): its three pearl necklaces go in the Curios `necklace` slot (an item tag plus a compat class).[^jar]

# Test pack

`test`: adds 39 items, 2 blocks, 18 entity types, worldgen, no recipe types.

# Why it's disabled

Switched off by the author in his mod revamp of 2026-12-17 (its jar now ends in `.disabled`); he gave no reason beyond finalising the mod list. The same revamp also updated it from 2.7.0 to 2.7.1, so the jar now disabled is `crittersandcompanions-neoforge-1.21.1-2.7.1.jar.disabled`; the `jar` source above names the 2.7.0 file this page was read from.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `crittersandcompanions-neoforge-1.21.1-2.7.0.jar`: mod metadata, data files and compat code.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, summarised.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
