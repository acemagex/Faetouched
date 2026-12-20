---
type: Mod
title: iChunUtil
description: Shared library required by most of iChun's mods.
resource: https://modrinth.com/mod/W6ROj0Hl
tags: [library]
mods: { ichunutil: "1.0.3" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:23:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/iChunUtil-1.21-NeoForge-1.0.3.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/ichunutil
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/ichunutil/]
---

# What it adds

- Shared library mod required by most of iChun's mods.[^jar]
- Has a client config and a folder of theme files.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Ding](/mods/ding.md).[^meta]

# Dependencies

- **Required by:** [Ding](/mods/ding.md).[^meta]

# Config

- [ichunutil](../../../minecraft/config/ichunutil/)

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library).

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar iChunUtil-1.21-NeoForge-1.0.3.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for ichunutil, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
