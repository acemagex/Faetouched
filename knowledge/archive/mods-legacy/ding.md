---
type: Mod
title: Ding
description: Plays a configurable sound when the game reaches the main menu, joins a server or finishes reloading resources.
resource: https://modrinth.com/mod/UEtTD3gP
tags: [interface, game-mechanics, utility]
mods: { ding: "1.5.0" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T05:04:34Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Ding-1.21-NeoForge-1.5.0.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/ding
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/ding.toml]
---

# What it adds

- Plays a configurable sound when Minecraft loads to the main menu, connects to a server or finishes reloading resources.[^modrinth]
- Client-side only.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [ichunutil](/mods/ichunutil.md)[^meta]

# Config

- [ding.toml](../../../minecraft/config/ding.toml)

Only the file names were checked, not their contents.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: game-mechanics, utility).

# Open questions

- Which sound it plays is set in ding.toml; whether the author supplies a custom one is not decided.

[^jar]: Installed jar `Ding-1.21-NeoForge-1.5.0.jar`, its mod metadata and description.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
