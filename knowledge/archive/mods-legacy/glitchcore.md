---
type: Mod
title: GlitchCore
description: Library that abstracts mod loaders and supplies shared utilities for its author's mods.
resource: https://modrinth.com/mod/s3dmwKy5
tags: [library]
mods: { glitchcore: "2.1.0.2" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T05:01:13Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/GlitchCore-neoforge-1.21.1-2.1.0.2.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/glitchcore
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Library mod aimed at abstracting mod loaders and providing various utilities for its authors' mods.[^modrinth]

# Role in the pack

A library needed by [Biomes O' Plenty](/mods/biomesoplenty.md).[^meta] No pack-specific role decided yet.

# Dependencies

- **Required by:** [Biomes O' Plenty](/mods/biomesoplenty.md).[^meta]

# Config

No config files found under `minecraft/config/` for this mod.

# Integration points

- None found.

# Test pack

`test`: required by [Biomes O' Plenty](/mods/biomesoplenty.md), which is in the test pack.

# Open questions

- None recorded yet; not yet tested in game.

[^jar]: Installed jar GlitchCore-neoforge-1.21.1-2.1.0.2.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for glitchcore, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
