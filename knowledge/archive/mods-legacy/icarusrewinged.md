---
type: Mod
title: "Icarus: Re-Winged"
description: Customisation add-on for Icarus with many new wing styles and some bug fixes.
resource: https://modrinth.com/mod/vIKddJF1
tags: [exploration, equipment]
mods: { icarusrewinged: "1.1.3" }
integrates: [curios, icarus]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/icarusrewinged-1.1.3-1.21.1-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/icarus-rewinged
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A customisation add-on for Icarus adding many wings, from chainmail to End wings.[^jar][^modrinth]
- Also fixes some bugs and shortcomings of Icarus.[^jar]
- About 75 items are registered.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Icarus](/mods/icarus.md)[^meta]

# Config

No config files.

# Integration points

- [Icarus](/mods/icarus.md): an add-on; its wings join the `icarus:wings` item tag, so Icarus treats them as wings.[^meta][^jar]
- [Curios API](/mods/curios.md): a `curios` back-slot tag lets every `#icarus:wings` item go in the Curios back slot.[^meta][^jar]

# Test pack

`test`: adds 75 items, no recipe types.

# Open questions

- Nothing about this mod has been playtested; check in game what it does beyond the summary.
- Answered: the Curios back-slot tag in the pre-1.21 plural folder `data/curios/tags/items/` doesn't matter: Re-Winged lists its wings in `#icarus:wings` (singular folder, loaded) and Icarus's `data/curios/tags/item/back.json` pulls `#icarus:wings` into `#curios:back`; the tag dump of 2026-11-20 lists all 74 Re-Winged wings there. The slot fit follows from the tag; not looked at in game.[^jar]

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
