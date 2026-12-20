---
type: Mod
title: Double Doors
description: Lets identical double doors, trapdoors and fence gates open together.
resource: https://modrinth.com/mod/JrvR9OHr
tags: [building, game-mechanics, utility]
mods: { doubledoors: "7.5" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-27T01:26:24Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/doubledoors-1.21.1-7.5.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/double-doors
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/serilum/doubledoors.json]
---

# What it adds

- Lets identical double doors, trapdoors and fence gates open simultaneously by click, pressure plate or button.[^jar][^modrinth]
- Registers no items or blocks of its own in the dumps.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [collective](/mods/collective.md).

# Config

- [minecraft/config/serilum/doubledoors.json](../../../minecraft/config/serilum/doubledoors.json): the mod's settings

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: game-mechanics, utility).

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `doubledoors-1.21.1-7.5.jar`, mod metadata.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
