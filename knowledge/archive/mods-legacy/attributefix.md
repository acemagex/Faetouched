---
type: Mod
title: AttributeFix
description: Removes the vanilla limits on attribute values so higher values work.
resource: https://modrinth.com/mod/lOOpEntO
tags: [performance, utility]
mods: { attributefix: "21.1.3" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-11-28T06:40:07Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/attributefix-neoforge-1.21.1-21.1.3.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/attributefix
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-01-08_18.02.11-fml.txt
    title: Crash report crash-2026-01-08_18.02.11-fml.txt (not in git)
  - id: cfg
    resource: ../../../minecraft/config/attributefix/
    title: The config folder, listed 2026-11-27, and apothic_attributes/crit_damage.json
  - id: log
    resource: ../../../minecraft/logs/latest.log
    title: Game log of 2026-11-27 23:24 (not in git)
  - id: research
    resource: ../../../reference/research/2026-11-27-apothic-mods.md
    title: Research note of 2026-11-27, the checks against the installed pack
files: [../../../minecraft/config/attributefix/]
---

# What it adds

- Extends the maximum attribute ranges to allow higher values.[^jar]
- Removes arbitrary limits on the attribute system, which fixes many mods.[^modrinth]
- Its config folder holds per-mod subfolders (aileron, apothic_attributes, artifacts, caelus, epicfight, hackersandslashers, icarus, minecraft, neoforge, twilightforest; listed 2026-11-27), one JSON file per ranged attribute: `modify_range` (whether to change the range at all), `min` and `max`. It writes a file for every ranged attribute it finds, so a new attribute mod gets a folder on its first launch.[^cfg]
- The one change seen in the log (2026-11-27): the armour attribute's maximum raised from 30 to 1,000,000.[^log]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [bookshelf](/mods/bookshelf.md), [prickle](/mods/prickle.md)[^meta]

# Config

- [attributefix/](../../../minecraft/config/attributefix/)
- [attributefix/apothic_attributes/](../../../minecraft/config/attributefix/apothic_attributes/): 21 files written on 2026-11-27 for [Apothic Attributes](/mods/apothic_attributes.md)' ranged attributes, each with `modify_range: false`, so they change nothing as written. Setting `crit_damage.json` to a maximum of 1.0 with `modify_range: true` is one of three untested ways to switch off that mod's random critical hits (its concept has all three).[^cfg][^research]

Of the other folders only the file names and the armour file were checked.

# Integration points

- None found in its code. By the research note of 2026-11-27 it has one accessor mixin on `RangedAttribute` and no overlap with Apothic Attributes' mixins.[^research]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: utility).

# Open questions

- Which attribute limits the pack raises is not recorded beyond armour (above): the other files' `modify_range` values were not read.
- AttributeFix 21.1.3 required Prickle 21.1, which was not installed. Its jar paths point to another Prism instance (Rawr goes the dinosaur xd), so it came from that instance's mod set. Not possible with the current mod list: Prickle 21.1.11 is installed.[^crash]

[^jar]: Installed jar `attributefix-neoforge-1.21.1-21.1.3.jar`, its mod metadata and description.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
[^crash]: `minecraft/crash-reports/crash-2026-01-08_18.02.11-fml.txt`, read 2026-11-03.
[^cfg]: `minecraft/config/attributefix/`: the folder names, and `apothic_attributes/crit_damage.json` read, 2026-11-27.
[^log]: `minecraft/logs/latest.log` of 2026-11-27 23:24: "Changing maximum value for minecraft:generic.armor from 30.0 to 1000000.0".
[^research]: `reference/research/2026-11-27-apothic-mods.md`, "Against the installed pack".
