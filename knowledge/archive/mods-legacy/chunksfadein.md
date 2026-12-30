---
type: Mod
title: Chunks Fade In
description: Adds fade-in and motion animations to chunks as they load.
resource: https://modrinth.com/mod/JaNmzvA8
tags: [visuals-audio, cursed, decoration, utility]
mods: { chunksfadein: "3.0.30-1.21" }
integrates: [iris, sodium]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/chunksfadein-neoforge-3.0.26-1.21.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/chunks-fade-in
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/chunksfadein.properties]
---

# What it adds

- Adds different animations for chunks as they appear.[^modrinth]
- Includes fade-in and motion animations.[^jar]
- Client-side only.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [iris](/mods/iris.md), [sodium](/mods/sodium.md)[^meta]

# Config

- [chunksfadein.properties](../../../minecraft/config/chunksfadein.properties)

Only the file names were checked, not their contents.

# Integration points

- [Iris](/mods/iris.md): compat code and an Iris mixin config; Iris is an optional dependency.[^meta][^jar]
- [Sodium](/mods/sodium.md): compat code, Sodium mixin configs and a page in Sodium's settings screen. Sodium is declared optional, but the dependency's reason says Sodium or Embeddium is required for Chunks Fade In.[^meta][^jar]
- Also has compat for Distant Horizons (installed but disabled), Embeddium, Monocle and Sable, which are not in the pack.[^jar]
- **Beside Distant Horizons 3.5.0 the shaders fail without Faetouched Fixes 1.28.0** (3.0.30, seen 2026-12-25): switched off by `mod-enabled = false`, it still hands Iris an empty piece of far-land shader ([research](../../../reference/research/2026-12-25-distant-horizons.md#shaders)).

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: cursed, decoration, utility).

# Open questions

- None recorded.

[^jar]: Installed jar `chunksfadein-neoforge-3.0.26-1.21.jar`, its mod metadata, description, mixin configs and compat code.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
