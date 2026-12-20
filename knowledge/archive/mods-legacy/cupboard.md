---
type: Mod
title: Cupboard mod
description: Library of utilities and config helpers for other mods.
resource: https://www.curseforge.com/projects/326652
tags: [library]
mods: { cupboard: "4.2" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:58:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/cupboard-1.21.1-4.2.jar
    title: Installed jar, mod metadata
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/cupboard.json]
---

# What it adds

- Library for utilities and configs, used by other mods.[^jar]
- Listed as a server-side mod in the mod list.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Connectivity Mod](/mods/connectivity.md).[^meta]

# Dependencies

- **Required by:** [Connectivity Mod](/mods/connectivity.md).[^meta]

# Config

- [cupboard.json](../../../minecraft/config/cupboard.json)

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (no Modrinth categories).

# Open questions

- It's a CurseForge mod with no Modrinth page, so only the jar description was read.

[^jar]: Installed jar cupboard-1.21.1-4.2.jar, mod metadata, as summarised in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
