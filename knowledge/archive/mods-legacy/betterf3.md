---
type: Mod
title: BetterF3
description: Replaces the vanilla F3 debug screen with a customizable, more readable HUD.
resource: https://modrinth.com/mod/8shC1gFX
tags: [interface, decoration, game-mechanics, utility]
mods: { betterf3: "11.0.3" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:53:23Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/BetterF3-11.0.3-NeoForge-1.21.1.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/betterf3
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/betterf3.toml]
---

# What it adds

- Replaces the original debug HUD with a highly customizable, more human-readable one.[^modrinth]
- Client-side only.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [cloth_config](/mods/cloth_config.md)[^meta]

# Config

- [betterf3.toml](../../../minecraft/config/betterf3.toml)

Only the file names were checked, not their contents.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: decoration, game-mechanics, utility).

# Open questions

- None recorded.

[^jar]: Installed jar `BetterF3-11.0.3-NeoForge-1.21.1.jar`, its mod metadata and description.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
