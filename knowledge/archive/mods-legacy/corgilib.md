---
type: Mod
title: CorgiLib
description: Library of utilities shared across Corgi Taco's mods.
resource: https://modrinth.com/mod/ziOp6EO8
tags: [library]
mods: { corgilib: "5.0.0.10" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-28T18:22:48Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Corgilib-NeoForge-1.21.1-5.0.0.10.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/corgilib
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Library of code used across Corgi Taco's mods.[^modrinth]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Oh The Biomes We've Gone](/mods/biomeswevegone.md).[^meta]

# Dependencies

- **Required by:** [Oh The Biomes We've Gone](/mods/biomeswevegone.md).[^meta]

# Config

No config files found under `minecraft/config/` for this mod.

# Integration points

- None found.

# Test pack

`test`: required by [Oh The Biomes We've Gone](/mods/biomeswevegone.md), which is in the test pack.

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar Corgilib-NeoForge-1.21.1-5.0.0.10.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for corgilib, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
