---
type: Mod
title: Stone Zone
description: Stone compatibility mod that adds stone block variants for Create, Twigs, Stoneworks and other mods (disabled 2026-11-18: launch time and EMI clutter).
resource: https://modrinth.com/mod/uYwn8IP5
tags: [building, library, utility]
integrates: [biomesoplenty, biomeswevegone, chipped, create, handcrafted, mcwbridges, mcwfences, mcwroofs, mcwstairs, mcwwindows, regions_unexplored, supplementaries, waystones]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:58Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/stonezone-1.21-2.11.21-neoforge.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/stone-zone
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: dumps
    resource: ../../../reference/dumps/item.txt
    title: Generated item registry dump, with reference/dumps/block.txt
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-01-05_15.38.21-fml.txt
    title: Crash report crash-2026-01-05_15.38.21-fml.txt (not in git)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../../minecraft/config/stonezone-common.toml, ../../../minecraft/config/stonezone-hazardous.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.21-2.11.21, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- Universal stone compat: stone block variants matching Create, Twigs, Stoneworks and others.[^modrinth]
- About 2352 items and 2351 blocks are registered, which makes it a large block source.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Every Compat](/mods/everycomp.md), [Moonlight Lib](/mods/moonlight.md)[^meta]

# Config

- [minecraft/config/stonezone-common.toml](../../../minecraft/config/stonezone-common.toml): common settings
- [minecraft/config/stonezone-hazardous.toml](../../../minecraft/config/stonezone-hazardous.toml): settings for hazardous variants (purpose inferred from the file name)

# Integration points

Every integration but Biomes O' Plenty, Oh The Biomes We've Gone, Regions Unexplored and Supplementaries is a module (a folder under `stone_zone/modules/` in the jar) that adds another mod's stone blocks in every installed stone type. The item and block dumps show which modules are active, by their `stonezone:<prefix>/` IDs.[^jar][^dumps] The stone types come from whichever mods are installed: in this pack Oh The Biomes We've Gone, Biomes O' Plenty, Create and Regions Unexplored. Create is both a module (its `c/` palette, below) and a stone-type source; the other three are stone-type sources, not modules.[^dumps]

- [Biomes O' Plenty](/mods/biomesoplenty.md) and [Regions Unexplored](/mods/regions_unexplored.md): beyond supplying stone types, `api/intergration/CompatStoneType` hardcodes finders for Biomes O' Plenty's orange sandstone and Regions Unexplored's argillite.[^jar]
- [Oh The Biomes We've Gone](/mods/biomeswevegone.md): beyond supplying stone types, `api/intergration/CompatStoneType` hardcodes finders for its coloured sandstones (white, blue, black, purple, pink and windswept).[^jar]
- [Chipped](/mods/chipped.md): Chipped's stone variants (`ch/`, 1,382 items).[^jar][^dumps]
- [Create](/mods/create.md): Create's stone palette blocks: cut, polished cut, bricks, small bricks, layered and pillar (`c/`, 216 items).[^jar][^dumps]
- [Handcrafted](/mods/handcrafted.md): stone trims (`hc/`, 42 items).[^jar][^dumps]
- [Macaw's Bridges](/mods/mcwbridges.md): stone bridges (`mcb/`, 21 items).[^jar][^dumps]
- [Macaw's Fences and Walls](/mods/mcwfences.md): stone railings, walls and gates (`mcf/`, 18 items).[^jar][^dumps]
- [Macaw's Roofs](/mods/mcwroofs.md): stone roofs (`mcr/`, 175 items).[^jar][^dumps]
- [Macaw's Stairs](/mods/mcwstairs.md): stone stairs and balconies (`mcs/`, 48 items).[^jar][^dumps]
- [Macaw's Windows](/mods/mcwwindows.md): stone windows (`mcw/`, 92 items).[^jar][^dumps]
- [Supplementaries](/mods/supplementaries.md): `misc/HardcodedBlockType` blacklists Supplementaries' ash (`supplementaries:ash`) as a stone type, so no stone variants are made from it.[^jar][^dumps]
- [Waystones](/mods/waystones.md): `modules/waystones/WaystonesModule` calls Waystones' `WaystoneBlock` API, but it registers no `stonezone` waystones in this pack.[^dumps][^jar]
- Also has modules for Quark, Twigs, Stoneworks, Rechiseled, Decorative Blocks, Additional Lights, Stone Chest, Let's Do Candlelight, Macaw's Paths, Building But Better, More Beautiful Torches and Better Archeology, which are not in the pack.[^jar]

# Test pack

`test`: adds 2352 items, 2351 blocks, no recipe types.

# Why it's disabled

The author disabled it on 2026-11-18, with Every Compat and Chipped, for launch time and EMI clutter: see [Every Compat](/mods/everycomp.md), Why it's disabled.

# Open questions

Stone Zone is disabled since 2026-11-18 (with Every Compat, for launch time and EMI clutter, the author's call): these lines stay as the record and won't be checked.

- Whether Stone Zone counts as an extension of [Every Compat](/mods/everycomp.md) (it requires it) is open; it is left out of `integrates` as a required library.
- Stone Zone 1.21-2.11.6 required Every Compat 2.11.10 or later, which was not installed. Its jar paths point to another Prism instance (Rawr goes the dinosaur xd), so it came from that instance's mod set. Not possible with the current mod list: Every Compat 1.21-2.11.56 is installed.[^crash]
- latest.log: Every Compat's "129 of our models could not be loaded" names Stone Zone's Macaw bridge and fence models for Biomes O' Plenty and BetterEnd stones among its first examples (see [Every Compat](/mods/everycomp.md)). Still possible: those blocks may show missing models.[^latestlog]

[^jar]: Installed jar metadata (description, authors, license, dependencies), plus its module code (`stone_zone/modules/`) and other compat code (`misc/HardcodedBlockType`, `api/intergration/CompatStoneType`).
[^dumps]: `reference/dumps/item.txt` and `reference/dumps/block.txt`: `stonezone:` IDs counted per module prefix on 2026-10-20.
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
[^crash]: `minecraft/crash-reports/crash-2026-01-05_15.38.21-fml.txt`, read 2026-11-03.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
