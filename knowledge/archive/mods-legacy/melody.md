---
type: Mod
title: Melody
description: OpenAL-based library for playing background music.
resource: https://modrinth.com/mod/CVT4pFB2
tags: [library]
mods: { melody: "1.0.10" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:59:16Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/melody_neoforge_1.0.10_MC_1.21.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/melody
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- OpenAL-based library mod for playing background music.[^jar]
- Client-side only.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [FancyMenu](/mods/fancymenu.md).[^meta]

# Dependencies

- **Required by:** [FancyMenu](/mods/fancymenu.md).[^meta]

# Config

No config files found under `minecraft/config/` for this mod.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library).

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar melody_neoforge_1.0.10_MC_1.21.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for melody, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
