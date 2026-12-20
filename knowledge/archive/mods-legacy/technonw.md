---
type: Mod
title: Technophobia's Create Numismatified Waystones Compat
description: Makes Waystones charge Create Numismatics currency for teleports instead of XP.
resource: https://modrinth.com/mod/7aKColhN
tags: [factory-economy, economy]
integrates: [numismatics, waystones]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:58Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/technonw-1.1.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/technophobias-create-numismatified-waystones-compat
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/7aKColhN
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/technonw-common.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.1.0, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

- Waystone teleport fares are paid in [Numismatics](/mods/numismatics.md) currency rather than XP.[^jar][^modrinth]
- A config tunes how expensive travel is by distance and by dimension.[^page]
- It works with currency in the inventory or on bank cards, and returns exact change for inventory currency.[^page]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Numismatics](/mods/numismatics.md), [Waystones](/mods/waystones.md).[^meta]

# Config

- [technonw-common.toml](../../../minecraft/config/technonw-common.toml): travel cost settings, per the mod's page.

# Integration points

- [Numismatics](/mods/numismatics.md): a required dependency this mod extends; its payment code charges fares in Numismatics coins and bank cards.[^meta][^jar]
- [Waystones](/mods/waystones.md): a required dependency this mod extends; its mixins (`WaystonesApiMixin`, `WaystoneTeleportManagerMixin`) replace the XP cost of Waystones teleports.[^meta][^jar]

# Test pack

`test`: data-only glue for test-pack content mods.

# Open questions

- The fare levels the pack uses. Read the config before balancing against stock-demand payouts.

[^jar]: `neoforge.mods.toml` description, mixin config and classes in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
