---
type: Mod
title: Inventory Essentials
description: Inventory tweaks such as drag-to-transfer, single-item moves and inventory sorting.
resource: https://modrinth.com/mod/Boon8xwi
tags: [storage-inventory, management, utility]
mods: { inventoryessentials: "21.1.20" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:23:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/inventoryessentials-neoforge-1.21.1-21.1.20.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/inventory-essentials
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/Boon8xwi
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/inventoryessentials-common.toml]
---

# What it adds

- Control-click moves a single item and shift-control-click moves every stack of a type; shift-dragging quick-moves items.[^page]
- Dragging with a bundle inserts or empties it as you pass over slots; middle-click sorts an inventory.[^page]
- Optional on client and server; works for clients even if the server lacks it.[^page]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Balm](/mods/balm.md).[^meta]

# Config

- [inventoryessentials-common.toml](../../../minecraft/config/inventoryessentials-common.toml)

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: management, utility).

# Open questions

- None yet.

[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
