---
type: Mod
title: Rotten Creatures
description: Adds new zombie variants to the game.
resource: https://modrinth.com/mod/5Zusp48B
tags: [mobs]
integrates: []
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:58Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/rottencreatures-neoforge-1.21.1-1.1.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/rottencreatures
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/rottencreatures-common.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.1.2, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

- Adds many new zombie variants.[^jar][^modrinth]
- Registers 14 entity types, 28 items and 20 blocks.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [platform](/mods/platform.md).

# Config

- [minecraft/config/rottencreatures-common.toml](../../../minecraft/config/rottencreatures-common.toml): common settings

# Integration points

- None found.

# Test pack

`test`: adds 28 items, 20 blocks, 14 entity types, no recipe types.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `rottencreatures-neoforge-1.21.1-1.1.2.jar`, mod metadata.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
