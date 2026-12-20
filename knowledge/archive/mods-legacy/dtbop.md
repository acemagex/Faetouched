---
type: Mod
title: Dynamic Trees - Biomes O' Plenty
description: Dynamic Trees compat for Biomes O' Plenty.
resource: https://modrinth.com/mod/8QHjGuhP
tags: [worldgen, decoration]
mods: { dtbop: "" }
integrates: [biomesoplenty, dynamictrees, dynamictreesplus]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/dtbop-3.4.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/dynamic-trees-biomes-o-plenty
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
---

# What it adds

- Compatibility mod between Dynamic Trees and Biomes O' Plenty.[^jar][^modrinth]
- Registers 37 items and 101 blocks.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Biomes O' Plenty](/mods/biomesoplenty.md), [Dynamic Trees](/mods/dynamictrees.md)
- **Optional / integrates with:** [Dynamic Trees Plus](/mods/dynamictreesplus.md)

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Integration points

- [Biomes O' Plenty](/mods/biomesoplenty.md): a compat mod between it and Dynamic Trees; its tree data references Biomes O' Plenty content throughout.[^modrinth][^jar]
- [Dynamic Trees](/mods/dynamictrees.md): an addon, with tree families, species and worldgen data for Dynamic Trees and tags under its namespace.[^meta][^jar]
- [Dynamic Trees Plus](/mods/dynamictreesplus.md): optional; its glowshroom species uses Dynamic Trees Plus mushroom cap types.[^jar]

# Test pack

`test`: adds 37 items, 101 blocks, no recipe types.

# Open questions

- modlist.csv has no version for this mod. The jar name says 3.4.0; the pack list leaves it empty, so it is pinned as an empty string.
- latest.log: 1 "Error whilst loading type Species" for its aspen (`primitive_sapling` element: "Json element was not a json object"), beside a warning that its `environment_factors` property was removed; still seen in latest.log of 2026-11-23. What it costs in game is untested.[^latestlog]

[^jar]: Installed jar `dtbop-3.4.0.jar`, META-INF/neoforge.mods.toml (description, dependencies) and its tree data.
[^modrinth]: Modrinth project summary for `dynamic-trees-biomes-o-plenty`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
