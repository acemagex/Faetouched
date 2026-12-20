---
type: Mod
title: "Terralith: No Structures"
description: Official Terralith add-on that removes its custom structures by emptying their structure sets.
resource: https://modrinth.com/mod/AVxrmCCE
tags: [worldgen]
mods: { terralith_no_structures: "1.1" }
integrates: [terralith]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-05T04:18:01Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Terralith_No_Structures_v1.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml and its data
---

# What it adds

- Replaces Terralith's 7 structure sets (`mage`, `rare_dungeon`, `rare_village`, `regular`, `rubble`, `underground`, `underground_dungeon`) with empty ones.[^jar]
- Data only: no code, blocks or items.[^jar]

# Role in the pack

Added by the author on 2026-11-04 with [Terralith](/mods/terralith.md), to keep its biomes without its structures. Structures are remapped later ([B-025](/backlog.md)).

# Dependencies

- **Optional / integrates with:** [Terralith](/mods/terralith.md) 2.0 or later, ordered to load after it, so its empty sets win.[^jar]

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Integration points

- [Terralith](/mods/terralith.md): overrides its `data/terralith/worldgen/structure_set/` files. Terralith's own `custom_structures` switch, set to false, does the same job with the same 7 files.[^jar]

# Test pack

`test`: its jar has worldgen data, and it's a data-only add-on to a test-pack mod.

# Open questions

- Not seen in game yet: `/locate structure` on a Terralith structure should find nothing.

[^jar]: Installed jar `Terralith_No_Structures_v1.1.jar`, read 2026-11-05.
