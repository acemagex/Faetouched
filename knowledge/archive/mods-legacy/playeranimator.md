---
type: Mod
title: playerAnimator
description: Lightweight library for animating the player.
resource: https://modrinth.com/mod/gedNE4y2
tags: [library]
mods: { playeranimator: "2.0.4+1.21.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:24:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/player-animation-lib-forge-2.0.4+1.21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/playeranimator
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Lightweight library to easily animate the player.[^jar]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Better Combat](/mods/bettercombat.md).[^meta]

# Dependencies

- **Required by:** [Better Combat](/mods/bettercombat.md).[^meta]

# Config

No config files found under `minecraft/config/` for this mod.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library).

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar player-animation-lib-forge-2.0.4+1.21.1.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for playeranimator, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
