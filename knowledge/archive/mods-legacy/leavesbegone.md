---
type: Mod
title: Leaves Be Gone
description: Makes leaves decay quickly after the trees they belong to are cut down.
resource: https://modrinth.com/mod/AVq17PqV
tags: [interface, utility]
mods: { leavesbegone: "21.1.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:23:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/LeavesBeGone-v21.1.1-1.21.1-NeoForge.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/leaves-be-gone
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/leavesbegone-server.toml]
---

# What it adds

- Speeds up leaf decay after cutting down trees.[^modrinth]
- Described as built for fast performance and mod compatibility.[^modrinth]
- Server-side only.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [puzzleslib](/mods/puzzleslib.md)[^meta]

# Config

- [leavesbegone-server.toml](../../../minecraft/config/leavesbegone-server.toml) (server settings)

Only the file names were checked, not their contents.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: utility).

# Open questions

- Test that leaves from modded trees decay as expected.

[^jar]: Installed jar `LeavesBeGone-v21.1.1-1.21.1-NeoForge.jar`, its mod metadata and description.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
