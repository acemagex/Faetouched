---
type: Mod
title: Oh The Trees You'll Grow
description: Tree library that builds trees from structure template NBT files.
resource: https://modrinth.com/mod/g8NOG5OR
tags: [library, worldgen]
mods: { ohthetreesyoullgrow: "5.3.6" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Oh-The-Trees-Youll-Grow-neoforge-1.21.1-5.3.6.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/oh-the-trees-youll-grow
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Library that lets users configure trees through Minecraft structure template NBT files.[^jar]
- Used by popular mods such as Oh The Biomes You'll Go.[^modrinth]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Oh The Biomes We've Gone](/mods/biomeswevegone.md).[^meta]

# Dependencies

- **Required by:** [Oh The Biomes We've Gone](/mods/biomeswevegone.md).[^meta]

# Config

No config files found under `minecraft/config/` for this mod.

# Integration points

- None found.

# Test pack

`test`: adds worldgen, no recipe types.

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar Oh-The-Trees-Youll-Grow-neoforge-1.21.1-5.3.5.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for oh-the-trees-youll-grow, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
