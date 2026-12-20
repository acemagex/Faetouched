---
type: Mod
title: More Culling
description: Culls more of what the client draws, such as leaves, item frames, paintings, sign text, rain, clouds and beacon beams.
resource: https://modrinth.com/mod/51shyZVL
tags: [performance, client]
mods: { moreculling: "1.0.11" }
integrates: [modernfix, sodium]
testpack: full
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:43:15Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/moreculling-neoforge-1.21.1-1.0.11.jar
    title: Installed jar, META-INF/neoforge.mods.toml, its mixin configs and CompatUtils (string constants), read 2026-12-17
  - id: index
    resource: ../../../minecraft/mods/.index/moreculling.pw.toml
    title: Prism's index file for the mod (Modrinth project ID)
---

# What it adds

- By FX - PR0CESS and 1Foxy2, GPL-3.0; a client mod (its own badge). The jar's description says only "Processes main resources."[^jar]
- About 54 client mixins: block-face culling against rails, doors, ladders, leaves, mangrove roots, powder snow and shulker boxes, simpler cull shapes for torches, candles, campfires and similar blocks, and culling for clouds, rain, sign text, end gateway and beacon beams, item frames and maps; no blocks, items or entities.[^jar]
- It bundles `conditional-mixin` 0.6.3 and `mixinsquared` 0.2.0.[^jar]

# Role in the pack

Added by the author in his mod revamp of 2026-12-17; no pack-specific role recorded.

# Dependencies

- **Requires:** [Cloth Config](/mods/cloth_config.md) 15 or later.[^jar]
- **Incompatible with:** Sodium older than 0.8.0 (the pack has [Sodium](/mods/sodium.md) 0.8.15).[^jar]

# Config

Written by the first launch on 2026-12-17, in the main folder's `minecraft/config/` (not in git when this page was written): `moreculling.toml`, all at defaults: culling switches for clouds, sign text, rain, paintings, beacon beams (on) and end gateways (off), item-frame level of detail (range 16) and three-face culling (range 2.0), a leaves culling mode and amount, a list of blocks never to cull (empty), and whether to apply to modded blocks by default (true).[^cfg]

# Integration points

- [Sodium](/mods/sodium.md): its config screen is registered through Sodium's config API, and it has mixins into Sodium's block occlusion cache and item renderer.[^jar]
- [ModernFix](/mods/modernfix.md): `CompatUtils` checks whether ModernFix is loaded.[^jar]
- It also has compat mixins named for `clientTweaks`, `ebe` and TerraFirmaCraft (`TFCLeavesBlockMixin`), none of them pack mods; the launch of 2026-12-17 warned that the TerraFirmaCraft target was not found, as expected without it.[^jar][^log]

# Test pack

`full`: client only, with no blocks, items, fluids, entities or worldgen.

# Open questions

- Its neoforge.mods.toml gives Minecraft `[1.21,1.21.1)`, a range that leaves out 1.21.1 itself, yet it loaded in the launch of 2026-12-17 (it is in the log's mod list); why NeoForge accepted it was not looked into.[^jar][^log]
- Leaves culling with the pack's tree mods (Dynamic Trees, Biomes O' Plenty, Oh The Biomes We've Gone) and culling on modded blocks by default are untested for visual errors.

[^jar]: Installed jar `moreculling-neoforge-1.21.1-1.0.11.jar`: neoforge.mods.toml (authors, licence, description, dependencies, and the mod property that names its Sodium config builder, `MoreCullingSodiumConfigBuilder`), moreculling.mixins.json and moreculling.neoforge.mixins.json, the string constants of `utils/CompatUtils` (`sodium`, `modernfix`), and the nested jars.
[^cfg]: `minecraft/config/moreculling.toml` as the launch of 2026-12-17 wrote it.
[^log]: `minecraft/logs/latest.log` of the launch at 2026-12-17 19:22 (not in git): "More Culling 1.0.11 (moreculling)" in the mod list, and the mixin warning for `net.dries007.tfc.common.blocks.wood.TFCLeavesBlock`.
