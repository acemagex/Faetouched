---
type: Mod
title: Comforts
description: Adds sleeping bags and hammocks in 16 colours that don't set a new spawn.
resource: https://modrinth.com/mod/SaCpeal4
tags: [building, adventure, decoration]
mods: { comforts: "9.0.5+1.21.1" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:56:03Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/comforts-neoforge-9.0.5+1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/comforts
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/comforts-common.toml, ../../../minecraft/config/comforts-server.toml]
---

# What it adds

- Adds sleeping bags for portability and hammocks for turning day to night, without setting new spawns.[^jar][^modrinth]
- Comes in 16 colours; registers 33 items and 33 blocks.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Bundled in the jar:** spectrelib (bundled in the jar).

# Config

- [minecraft/config/comforts-common.toml](../../../minecraft/config/comforts-common.toml): common settings
- [minecraft/config/comforts-server.toml](../../../minecraft/config/comforts-server.toml): server settings

# Integration points

- None found.

# Test pack

`test`: adds 33 items, 33 blocks, no recipe types.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `comforts-neoforge-9.0.5+1.21.1.jar`, mod metadata.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
