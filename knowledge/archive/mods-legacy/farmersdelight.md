---
type: Mod
title: Farmer's Delight
description: Cozy farming and cooking expansion with hearty meals, soil improvement, tools and decorations.
resource: https://modrinth.com/mod/R2OftAxM
tags: [farming-food, decoration, equipment, food]
mods: { farmersdelight: "1.3.4" }
integrates: [bettercombat, create, emi, jei, supplementaries]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:16:40Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/FarmersDelight-1.21.1-1.3.4.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/farmers-delight
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/R2OftAxM
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../minecraft/config/farmersdelight-client.toml, ../../minecraft/config/farmersdelight-common.toml]
---

# What it adds

- A simple cooking system for a wide range of meals, from sandwiches and salads to stews and desserts.[^page]
- Utilities for improving crop soil, new tools and weapons, and decorations.[^page]
- Adds about 185 items, 132 blocks, one entity type and two recipe types.[^meta]
- Its advancements explain the basics; the page recommends following them as the guide.[^page]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [Create](/mods/create.md), [EMI](/mods/emi.md), [JEI](/archive/mods-legacy/jei.md).[^meta]

# Config

- [farmersdelight-client.toml](../../minecraft/config/farmersdelight-client.toml)
- [farmersdelight-common.toml](../../minecraft/config/farmersdelight-common.toml)

# Integration points

- [Better Combat](/mods/bettercombat.md): ships a weapon-attributes file for its skillet (`data/farmersdelight/weapon_attributes/skillet.json`, parent `bettercombat:mace`).[^jar]
- [Create](/mods/create.md): a `create` integration folder, data under the `create` namespace and recipes conditioned on Create being loaded, including Create milling (8), mixing (3) and filling (1) recipes.[^jar]
- [EMI](/mods/emi.md): a built-in EMI plugin.[^jar]
- [JEI](/archive/mods-legacy/jei.md): a built-in JEI plugin.[^jar]
- [Supplementaries](/mods/supplementaries.md): its rope and quiver tags list Supplementaries' rope and quiver, so tomatoes climb Supplementaries rope.[^jar]
- Also has compat data for Immersive Engineering, Silent Gear, Create Crafts & Additions, Origins, Serene Seasons, Tinkers' Construct, `sable`, CraftTweaker (integration classes and an optional dependency), Quark (its rope in the ropes tag) and Autumnity (its turkey in the cutting-board tag), which are not in the pack.[^jar]
- In the other direction, the Farmer's Cutting datapacks ([Biomes O' Plenty](/archive/mods-legacy/fcbop.md), [Oh The Biomes We've Gone](/archive/mods-legacy/mr_farmers_cuttingohthebiomeswevegone.md), [Regions Unexplored](/archive/mods-legacy/mr_farmers_cuttingregionsunexplored.md)) add cutting recipes for it (per their own concepts).

# Test pack

`light`: registers the cooking and cutting recipe types (Cooking Pot, Cutting Board).

# Open questions

- None yet.

[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
[^jar]: Installed jar contents (compat code, data and metadata).
