---
type: Mod
title: Crafting Tweaks
description: Adds buttons to crafting windows to rotate, balance or clear the crafting grid.
resource: https://modrinth.com/mod/DMu0oBKf
tags: [storage-inventory, management, utility]
mods: { craftingtweaks: "21.1.11" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T06:09:40Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/craftingtweaks-neoforge-1.21.1-21.1.11.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/crafting-tweaks
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/DMu0oBKf
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/craftingtweaks-common.toml]
---

# What it adds

- Buttons to rotate the outer ring of the grid, balance stack sizes and clear the grid into the inventory.[^page]
- Also spreads a stack over the grid, crafts a full stack on right-clicking the result, and compresses items through a keybind.[^page]
- Supports many modded crafting tables; optional on client and server.[^page]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Balm](/mods/balm.md).[^meta]

# Config

- [craftingtweaks-common.toml](../../../minecraft/config/craftingtweaks-common.toml)

# Integration points

- Ships data-driven grid files (`craftingtweaks/grids/`) for AE2, Extended Crafting, Storage Network and Tom's Storage, which are not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: management, utility).

# Open questions

- None yet.

[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^jar]: Installed jar contents (compat code, data and metadata).
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
