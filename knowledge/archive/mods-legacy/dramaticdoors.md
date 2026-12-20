---
type: Mod
title: Dramatic Doors
description: Adds tall and short door variants of every vanilla door type.
resource: https://modrinth.com/mod/aQ7h7gal
tags: [building, decoration]
mods: { dramaticdoors: "1.21.1-3.3.2" }
integrates: [biomesoplenty, biomeswevegone, create, createdeco, framedblocks, mcwdoors, regions_unexplored, supplementaries]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/DramaticDoors-NeoQuiFab-1.21.1-3.3.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/dramatic-doors
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../../minecraft/config/dramaticdoors-startup.toml]
---

# What it adds

- Adds tall and short doors in every vanilla variety.[^jar]
- Its Modrinth summary describes them as 3-block-tall doors.[^modrinth]
- Registers 593 items and 593 blocks.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

# Config

- [minecraft/config/dramaticdoors-startup.toml](../../../minecraft/config/dramaticdoors-startup.toml): startup settings

# Integration points

- [Create](/mods/create.md): adds its doors to Create's `brittle` block tag.[^jar]
- Tall-door variants of other pack mods' doors, from compat classes in `neoforge/compat/registries/`, each loaded only when that mod is: [Biomes O' Plenty](/mods/biomesoplenty.md), [Oh The Biomes We've Gone](/mods/biomeswevegone.md), [Chipped](/mods/chipped.md), [Create Deco](/mods/createdeco.md), [Framed Blocks](/mods/framedblocks.md), [Macaw's Doors](/mods/mcwdoors.md) (also a mixin into its Japanese doors), [Regions Unexplored](/mods/regions_unexplored.md) and [Supplementaries](/mods/supplementaries.md) (whose classes its tall netherite door uses).[^jar]
- Also has compat for Woodworks (sawmill recipes, loaded only with Woodworks), the Aether, Caupona, Locksmith and Twilight Forest (block tags), which are not in the pack.[^jar]

# Test pack

`test`: adds 593 items, 593 blocks, no recipe types.

# Open questions

- Not yet tested in game: do tall doors fit with Macaw's Doors? ([Every Compat](/mods/everycomp.md) was disabled on 2026-11-18, so its wood sets are gone.)
- latest.log: 24 recipe parse errors (`RecipeManager`, still seen in latest.log of 2026-11-23): 12 tall and short doors for six Oh The Biomes We've Gone woods that BWG doesn't register (bulbis, embur, ether, imparius, nightshade, sythian) exist as items with no recipe, because the log gives "Unknown registry key" for their source doors (each logged twice; the headless server of 2026-11-13 logged the same). Hiding them is the author's call.[^latestlog]
- The 18 Moonlight "Could not find resource" lines for tall Macaw door loot tables, seen while [Every Compat](/mods/everycomp.md) generated its server resources, ended with Every Compat (disabled 2026-11-18); the log of 2026-11-23 has no such lines. The compat doors ship no loot table of their own (the jar has loot tables only for its 40 vanilla doors) and drop themselves through its always-applied `BlockLootMixin.alterDrops`. Read from the DramaticDoors 1.21.1-3.3.2 jar's bytecode (2026-11-25), not seen in game: break a tall Macaw door to confirm.[^latestlog]

[^jar]: Installed jar `DramaticDoors-NeoQuiFab-1.21.1-3.3.2.jar`, mod metadata, data files and compat classes.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
