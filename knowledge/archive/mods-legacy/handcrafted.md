---
type: Mod
title: Handcrafted
description: Adds over 250 furniture pieces such as chairs, tables, benches and desks.
resource: https://modrinth.com/mod/pJmCFF0p
tags: [building, decoration, utility]
integrates: []
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/handcrafted-neoforge-1.21.1-4.0.3.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/handcrafted
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/pJmCFF0p
    title: Modrinth project page text (body field)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 4.0.3, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

- A furniture mod from the creators of Chipped, adding over 250 pieces such as chairs, tables, benches and desks.[^page]
- Registers 285 items, 267 blocks and 2 entity types.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [resourcefullib](/mods/resourcefullib.md).

# Config

No config files.

# Integration points

- None found. Resourceful Lib is a required library, not an integration.[^meta]

# Test pack

`test`: adds 285 items, 267 blocks, 2 entity types, no recipe types.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `handcrafted-neoforge-1.21.1-4.0.3.jar`, mod metadata.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, summarised.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
