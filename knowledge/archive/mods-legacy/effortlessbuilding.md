---
type: Mod
title: Effortless Building
description: Building tools such as mirrors, arrays, build modes and a block randomizer.
resource: https://modrinth.com/mod/DYtfQEYj
tags: [building, decoration, game-mechanics, utility]
mods: { effortlessbuilding: "4.2" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T00:44:54Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/effortlessbuilding-4.2+1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/effortless-building
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/DYtfQEYj
    title: Modrinth project page text (body field)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/effortless.toml, ../../../minecraft/config/effortless-client.toml]
---

# What it adds

- Makes placing many blocks easier with mirrors, arrays, build modes and a block randomizer; works in survival and creative.[^jar][^page]
- The page lists build modes including line, wall, floor, cube, circle, cylinder and sphere, opened from a radial menu, plus undo and redo.[^page]
- Registers 1 item.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

# Config

- [minecraft/config/effortless.toml](../../../minecraft/config/effortless.toml): common settings (by name)
- [minecraft/config/effortless-client.toml](../../../minecraft/config/effortless-client.toml): client settings (by name)

# Integration points

- Also has compat for Applied Energistics 2 (`compat/ae2`), which is not in the pack.[^jar]

# Test pack

`test`: adds 1 item, no recipe types.

# Open questions

- Not yet tested in game.
- Its AE2 integration (`compat/ae2`) also reads [Curios](/mods/curios.md) slots by reflection, but only on that AE2 path, and AE2 is not in the pack, so Curios is not in `integrates`.[^jar]

[^jar]: Installed jar `effortlessbuilding-4.2+1.21.1.jar`, mod metadata and compat classes.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, summarised.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
