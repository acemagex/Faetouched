---
type: Mod
title: EMI Enchanting
description: An EMI plugin showing where enchantments are found, what they apply to and what excludes them.
resource: https://modrinth.com/mod/wbWoo11W
tags: [recipe-info, library, management, utility]
mods: { emi_enchanting: "0.1.2+1.21+neoforge" }
integrates: [emi]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T05:04:34Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/emi_enchanting-0.1.2+1.21+neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/emi-enchanting
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- An EMI plugin that shows enchantment information: how to find them, what they can enchant, and what enchantments exclude them.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [EMI](/mods/emi.md).[^jar]

# Config

No config files.

# Integration points

- [EMI](/mods/emi.md): an EMI plugin class that adds enchantment information to EMI.[^meta][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library, management, utility).

# Open questions

- None recorded yet; not yet tested in game.

[^jar]: Installed jar `emi_enchanting-0.1.2+1.21+neoforge.jar`, META-INF/neoforge.mods.toml (description, dependencies).
[^modrinth]: Modrinth project summary for `emi-enchanting`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
