---
type: Mod
title: Waystones
description: Craftable waystones and warp items for teleporting between activated waystones.
resource: https://modrinth.com/mod/LOpKHB2A
tags: [exploration, adventure, magic, transportation]
mods: { waystones: "21.1.48" }
integrates: [jade, journeymap, lithostitched]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/waystones-neoforge-1.21.1-21.1.47.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/waystones
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/LOpKHB2A
    title: Modrinth project page text (API body field), fetched 2026-10-10
  - id: cl
    resource: https://modrinth.com/mod/LOpKHB2A/changelog
    title: Waystones 21.1.47 (Modrinth) changelog, read 2026-11-26
files: [../../minecraft/config/waystones-common.toml]
---

# What it adds

- Waystone blocks the player can return to once activated, using a Warp Scroll, a rechargeable Warp Stone or another waystone.[^page]
- Craftable waystones, warp plates and warp scrolls; waystones can be made global, and an optional inventory teleport button needs no item.[^page]
- A waystone structure generates in villages.[^page] Wild waystones are placed by code as a feature, every `chunksBetweenWildWaystones` chunks. The pack sets that to 0, which turns them off ([0016 Structure keep list](/decisions/0016-structure-keep-list.md), B-025, 2026-11-28). With villages off too, no waystone generates. Where waystones form will be customised later (the author's call).
- Adds about 55 items and 44 blocks.[^meta]
- 21.1.47 (2026-11-15) bumped its network version, so server and clients must match; removed the `fixVanillaTeleportBug` option (the pack had it off, and the first launch dropped the line from `waystones-common.toml`, 2026-11-26); capped custom groups at 64; and added resource pack overrides for rune colours.[^cl]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Balm](/archive/mods-legacy/balm.md).[^meta]
- **Required by:** [Technophobia's Create Numismatified Waystones Compat](/archive/mods-legacy/technonw.md).[^meta]
- **Optional / integrates with:** [JEI](/archive/mods-legacy/jei.md).[^meta]

# Config

- [waystones-common.toml](../../minecraft/config/waystones-common.toml)

# Integration points

- [Jade](/mods/jade.md): `compat/JadeIntegration` is a Jade plugin (`@WailaPlugin`) that adds waystone details to Jade's block tooltip.[^jar]
- [JourneyMap](/archive/mods-legacy/journeymap.md): `compat/JourneyMapIntegration` is a JourneyMap client plugin that adds the waystones the player knows as JourneyMap waypoints.[^jar]
- [Lithostitched](/mods/lithostitched.md): worldgen modifiers (`data/waystones/lithostitched/worldgen_modifier/guaranteed_waystone_*.json`, one per village type) use Lithostitched's `add_template_pool_elements` to force one waystone into each village. They load only when `spawnInVillages` is `FREQUENT`; the pack's [config](../../minecraft/config/waystones-common.toml) has `REGULAR`.[^jar]
- Also has compat for BlueMap, Dynmap, Repurposed Structures, The One Probe, Unbreakables and WTHIT, which are not in the pack.[^jar]

# Test pack

`test`: adds 55 items, 44 blocks, worldgen, no recipe types.

# Open questions

- The jar has a `compat/jei` folder, but its only class (`AttunedShardJeiRecipe`) references no JEI API and the jar has no JEI plugin class, so JEI is not in `integrates`. The "Optional / integrates with" JEI line under Dependencies comes from that folder name in `mod-meta.json`.[^jar][^meta]

[^jar]: Installed jar contents (compat code, data and metadata).
[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
[^cl]: Waystones 21.1.47 (Modrinth) changelog, read 2026-11-26.
