---
type: Mod
title: Necronomicon API
description: Utility library for its author's mods.
resource: https://modrinth.com/mod/P1Kv5EAO
tags: [library]
mods: { necronomicon: "1.6.0" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:24:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Necronomicon-NeoForge-1.6.0+1.21.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/necronomicon
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/necronomicon.json5]
---

# What it adds

- Utility library for its author's mods.[^jar]
- Has a necronomicon.json5 config.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Item Obliterator](/mods/item_obliterator.md).[^meta]

# Dependencies

- **Required by:** [Item Obliterator](/mods/item_obliterator.md).[^meta]

# Config

- [necronomicon.json5](../../../minecraft/config/necronomicon.json5)

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library).

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar Necronomicon-NeoForge-1.6.0+1.21.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for necronomicon, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
