---
type: Mod
title: TrashSlot
description: Adds a draggable trash slot to inventory screens, with undo and delete keys.
resource: https://modrinth.com/mod/vRYk0bv7
tags: [storage-inventory, game-mechanics, management, utility]
mods: { trashslot: "21.1.11" }
integrates: [jei]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T05:23:38Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/trashslot-neoforge-1.21.1-21.1.11.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/trashslot
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/vRYk0bv7
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/trashslot-common.toml]
---

# What it adds

- A trash slot deletes items dropped into it, and the last deleted item can be taken back out.[^page]
- The slot can be dragged to a new position; a delete key removes the item under the cursor, and shift plus delete removes every item of that type.[^page]
- Optional on clients; the server and players who want it need it.[^page]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Balm](/mods/balm.md).[^meta]

# Config

- [trashslot-common.toml](../../../minecraft/config/trashslot-common.toml)

# Integration points

- [JEI](/mods/jei.md): a JEI plugin (`compat/JEIAddon`) in the jar.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: game-mechanics, management, utility).

# Open questions

- None yet.

[^jar]: Installed jar contents (compat code, data and metadata).
[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
