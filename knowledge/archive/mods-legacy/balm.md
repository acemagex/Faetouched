---
type: Mod
title: Balm
description: Abstraction layer for Blay's multiplatform mods.
resource: https://modrinth.com/mod/MBAkmtvl
tags: [library]
mods: { balm: "21.0.68" }
integrates: [curios, jade, jei]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:04Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/balm-neoforge-1.21.1-21.0.67.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/balm
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Described in the jar as an abstraction layer (but not really) for Blay's multiplatform mods.[^jar]
- Modrinth lists it as an abstraction layer for multi-loader mods.[^modrinth]
- Bundles kuma_api.[^meta]

# Role in the pack

Library needed by [Crafting Tweaks](/mods/craftingtweaks.md), [Default Options](/mods/defaultoptions.md), [Forgiving Void](/mods/forgivingvoid.md), [Inventory Essentials](/mods/inventoryessentials.md), [NetherPortalFix](/mods/netherportalfix.md), [Trash Slot](/mods/trashslot.md) and [Waystones](/mods/waystones.md).

# Dependencies

- **Required by:** [Crafting Tweaks](/mods/craftingtweaks.md), [Default Options](/mods/defaultoptions.md), [Forgiving Void](/mods/forgivingvoid.md), [Inventory Essentials](/mods/inventoryessentials.md), [NetherPortalFix](/mods/netherportalfix.md), [Trash Slot](/mods/trashslot.md), [Waystones](/mods/waystones.md).[^meta]
- **Bundled in the jar** (plain text): kuma_api.[^meta]

# Config

No config files.

# Integration points

These are services Balm offers to the mods built on it, not features of its own.

- [Curios](/mods/curios.md): a Curios integration lets Balm-based mods find items worn in Curios slots.[^jar]
- [Jade](/mods/jade.md): a Jade plugin passes Balm-based mods' block info to Jade's HUD.[^jar]
- [JEI](/mods/jei.md): a JEI plugin registers Balm-based mods' recipe categories, recipe transfer and screen handling with JEI.[^meta][^jar]
- Also has compat for The One Probe, WTHIT and Trinkets, which are not in the pack.[^jar]

# Test pack

`test`: required by [Waystones](/mods/waystones.md), which is in the test pack.

# Open questions

- None recorded.

[^jar]: Installed jar balm-neoforge-1.21.1-21.0.66.jar: mod metadata and compat code.
[^modrinth]: Modrinth project summary for balm, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
