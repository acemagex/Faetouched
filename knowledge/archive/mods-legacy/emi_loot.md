---
type: Mod
title: EMI Loot
description: An EMI plugin showing chest loot, block drops, mob drops and gameplay loot such as fishing.
resource: https://modrinth.com/mod/qbbO7Jns
tags: [recipe-info, library, management, utility]
mods: { emi_loot: "0.7.10+1.21+neoforge" }
integrates: [emi]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/emi_loot-0.7.10+1.21+neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/emi-loot
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/emi_loot_config.toml]
---

# What it adds

- An EMI plugin that shows chest loot, block drops, mob drops and gameplay loot like fishing.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [EMI](/mods/emi.md), [Fzzy Config](/mods/fzzy_config.md).[^jar]

# Config

- [emi_loot_config.toml](../../../minecraft/config/emi_loot_config.toml), found by name pattern rather than by the generated list

# Integration points

- [EMI](/mods/emi.md): an EMI plugin class that adds loot pages for chests, blocks, mobs and gameplay loot.[^meta][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library, management, utility).

# Open questions

- None recorded yet; not yet tested in game.

[^jar]: Installed jar `emi_loot-0.7.9+1.21+neoforge.jar`, META-INF/neoforge.mods.toml (description, dependencies).
[^modrinth]: Modrinth project summary for `emi-loot`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
