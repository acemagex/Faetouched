---
type: Mod
title: Dynamic Sound Culling
description: Dampens and limits overlapping sounds with look-direction culling and per-category limits.
resource: https://modrinth.com/mod/sFgqI5oP
tags: [performance, optimization, utility]
mods: { soundculling: "2.1.0" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-27T01:26:24Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/soundculling-2.1.0.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/sound-culling
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/soundculling.json]
---

# What it adds

- Adds dynamic sound volume dampening, look-direction-based culling and per-category limits.[^jar]
- Modrinth says it limits and dampens overlapping sounds to reduce audio clutter and improve performance in sound-heavy areas; client-side only.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Config

- [soundculling.json](../../../minecraft/config/soundculling.json) - Dynamic Sound Culling settings.

# Integration points

- None found. Its `integration` package holds only its own config screen, built with vanilla widgets.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization, utility).

# Open questions

- None recorded.

[^jar]: Installed jar soundculling-2.1.0.jar, mod metadata and code.
[^modrinth]: Modrinth project summary for sound-culling, as stored in reference/mod-meta.json.
