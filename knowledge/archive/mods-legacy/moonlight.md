---
type: Mod
title: Moonlight Lib
description: Library with dynamic asset generation, villager schedules, data-driven trades and map markers.
resource: https://modrinth.com/mod/twkfQtEc
tags: [library]
mods: { moonlight: "1.21.1-3.9.6" }
integrates: [biomesoplenty, biomeswevegone, configured, create, farmersdelight, iris, modernfix]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/moonlight-1.21.1-3.8.5-neoforge.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/moonlight
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../../minecraft/config/moonlight-client.toml, ../../../minecraft/config/moonlight-common.toml]
---

# What it adds

- Small library with dynamic asset generation, dynamic villager schedules, data-driven trades, map markers and multi-loader utilities.[^jar]
- Registers two items and one block.[^meta]
- Bundles one nested jar, the codecui library.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Amendments](/mods/amendments.md), [Every Compat](/mods/everycomp.md), [Stone Zone](/mods/stonezone.md), [Supplementaries](/mods/supplementaries.md), [Supplementaries Squared](/mods/suppsquared.md).[^meta]

# Dependencies

- **Required by:** [Amendments](/mods/amendments.md), [Every Compat](/mods/everycomp.md), [Stone Zone](/mods/stonezone.md), [Supplementaries](/mods/supplementaries.md), [Supplementaries Squared](/mods/suppsquared.md).[^meta]
- **Optional / integrates with:** [Configured](/mods/configured.md).[^meta]
- **Bundled in the jar:** codecui.[^meta]

# Config

- [moonlight-client.toml](../../../minecraft/config/moonlight-client.toml)
- [moonlight-common.toml](../../../minecraft/config/moonlight-common.toml)

# Integration points

- [Biomes O' Plenty](/mods/biomesoplenty.md): `api/integration/HardcodedBlockTypes` hardcodes which wood type Biomes O' Plenty's origin leaves (`biomesoplenty:origin`) belong to.[^jar]
- [Oh The Biomes We've Gone](/mods/biomeswevegone.md): the same class hardcodes many of its leaves-to-wood mappings (firecracker, yucca, orchard, palo verde, holly and others).[^jar]
- [Configured](/mods/configured.md): an `integration/configured` folder with custom config screens for Configured.[^meta][^jar]
- [Create](/mods/create.md): its honey soft fluid (`data/moonlight/moonlight/soft_fluid/honey.json`) counts Create's `create:honey` fluid as equivalent and takes its texture from it.[^jar]
- [Farmer's Delight](/mods/farmersdelight.md): its milk soft fluid (`soft_fluid/milk.json`) accepts Farmer's Delight's milk bottle (`farmersdelight:milk_bottle`) as a bottle container.[^jar]
- [Iris](/mods/iris.md): an `IrisCompat` class checks whether an Iris shader pipeline is active.[^jar]
- [ModernFix](/mods/modernfix.md): a `ModernFixCompat` class checks whether ModernFix's dynamic resources option is on.[^jar]
- Also has compat code for Map Atlases, Polymer, Sable and Quark, which are not in the pack.[^jar]

# Test pack

`light`: required by [Amendments](/mods/amendments.md), which is in the light pack.

# Open questions

- Whether it needs any tuning in this pack is untested.
- latest.log: 18 "Could not find resource" lines for Dramatic Doors' tall Macaw door loot tables, read while Every Compat generated its server resources (see [Dramatic Doors](/mods/dramaticdoors.md)). Ended with Every Compat: the 2026-11-23 latest.log has none.[^latestlog]
- latest.log: 1 "Fabric API detected! This is not a Fabric mod" notice, logged at ERROR level although it is informational. Still possible.[^latestlog]
- latest.log: 1 mask-size error for an Every Compat Chipped frosted oak leaves mask. Ended with Every Compat (disabled), as did Chipped: the 2026-11-23 latest.log has none.[^latestlog]

[^jar]: Installed jar moonlight-1.21.1-3.7.2-neoforge.jar: mod metadata, as summarised in reference/mod-meta.json, plus its integration classes and data.
[^modrinth]: Modrinth project summary for moonlight, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
