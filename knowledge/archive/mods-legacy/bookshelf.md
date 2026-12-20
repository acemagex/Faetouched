---
type: Mod
title: Bookshelf
description: Library mod providing code, frameworks and utilities for other mods.
resource: https://modrinth.com/mod/uy4Cnpcm
tags: [library, utility]
mods: { bookshelf: "21.1.81" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:56:03Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/bookshelf-neoforge-1.21.1-21.1.81.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/bookshelf-lib
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A library mod that provides code, frameworks and utilities for other mods.[^jar]
- Modrinth lists it as an open source library for other mods.[^modrinth]

# Role in the pack

Library needed by [AttributeFix](/mods/attributefix.md) and [Enchantment Descriptions](/mods/enchdesc.md).

# Dependencies

- **Required by:** [AttributeFix](/mods/attributefix.md), [Enchantment Descriptions](/mods/enchdesc.md).[^meta]

# Config

No config files.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library, utility).

# Open questions

- None recorded.

[^jar]: Installed jar bookshelf-neoforge-1.21.1-21.1.81.jar, mod metadata.
[^modrinth]: Modrinth project summary for bookshelf-lib, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
