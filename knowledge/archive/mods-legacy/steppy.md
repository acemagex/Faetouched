---
type: Mod
title: Steppy
description: Client-side mod that raises the player's step height, tuned in steppy.toml.
resource: https://modrinth.com/mod/i2ljaWrq
tags: [exploration, game-mechanics, transportation, utility]
mods: { steppy: "1.21.1-1.3.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T03:24:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/steppy-neoforge-1.21.1-1.3.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/steppy
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cfg
    resource: ../../../minecraft/config/steppy.toml
    title: Steppy config file
files: [../../../minecraft/config/steppy.toml]
---

# What it adds

- Client-only mod (Modrinth lists it as required on the client, unsupported on the server) whose summary is "Take the big steppy of your dreams!".[^modrinth]
- Its config has an on/off switch, a separate switch for while sneaking, and a step height, currently set to 1.25 blocks.[^cfg]
- Neither the jar description nor the Modrinth summary says more, so the exact behaviour is inferred from the config option names.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Cloth Config](/mods/cloth_config.md).[^meta]

# Config

- [steppy.toml](../../../minecraft/config/steppy.toml) - enableSteppy, enableSteppyWhenSneaking and stepHeight (1.25).

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: game-mechanics, transportation, utility).

# Open questions

- What does the step height change in play (walking up full blocks without jumping)? Test in game.

[^jar]: Installed jar `steppy-neoforge-1.21.1-1.3.1.jar`, `META-INF/neoforge.mods.toml`.
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
[^cfg]: Config file `minecraft/config/steppy.toml`, read for its option names.
