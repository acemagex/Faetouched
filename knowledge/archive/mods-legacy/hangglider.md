---
type: Mod
title: Hang Glider
description: A craftable hang glider for gliding across the world.
resource: https://modrinth.com/mod/uHWrqYcS
tags: [exploration, adventure, equipment, transportation]
mods: { hangglider: "21.1.0" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T05:01:13Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/HangGlider-v21.1.0-1.21.1-NeoForge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/hang-glider
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/hangglider-client.toml, ../../../minecraft/config/hangglider-server.toml]
---

# What it adds

- A hang glider to soar through the skies.[^jar][^modrinth]
- About 4 items are registered.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Puzzles Lib](/mods/puzzleslib.md)[^meta]

# Config

- [minecraft/config/hangglider-client.toml](../../../minecraft/config/hangglider-client.toml): client settings
- [minecraft/config/hangglider-server.toml](../../../minecraft/config/hangglider-server.toml): server settings

# Integration points

- None found.

# Test pack

`test`: adds 4 items, no recipe types.

# Open questions

- Overlaps with Aileron and Icarus as a flight option; whether progression should limit it is not decided.

[^jar]: Installed jar metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
