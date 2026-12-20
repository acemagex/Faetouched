---
type: Mod
title: Item Obliterator
description: Disables items and their interactions, and hides them from creative tabs, recipes, trades and recipe viewers.
resource: https://modrinth.com/mod/3ESR84kR
tags: [pack-tooling, management]
mods: { item_obliterator: "2.3.0" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:23:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Item-Obliterator-NeoForge-MC1.21.1-2.3.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/item-obliterator
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/item_obliterator.json5]
---

# What it adds

- A modpack utility that disables items and/or their interactions.[^modrinth]
- Also removes them from creative tabs, recipes, trades, and the JEI, REI and EMI recipe viewers.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Necronomicon](/mods/necronomicon.md).[^jar]

# Config

- [item_obliterator.json5](../../../minecraft/config/item_obliterator.json5)

# Integration points

- None found. The summary says disabled items vanish from JEI, REI and EMI, but the NeoForge jar has no recipe-viewer code: only mixins for creative tabs, recipes, trades, item entities and interactions.[^modrinth][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: management).

# Open questions

- Which items the pack disables with it, if any, is not recorded. Reliable Remover does a similar job; whether both are needed is not decided.
- Whether disabled items really disappear from JEI and EMI (perhaps only because their recipes and creative-tab entries are gone) is untested.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `item-obliterator`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
