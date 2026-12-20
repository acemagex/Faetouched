---
type: Mod
title: Sophisticated Building
description: Building tools with mirror, array and shape-based placement modes, based on Effortless Building.
tags: [building]
integrates: [curios, sophisticatedbackpacks, sophisticatedcore]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:42:23Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/sophisticatedbuilding-neoforge-1.21.1-5.1.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/sophisticatedbuilding-client.toml, ../../../minecraft/config/sophisticatedbuilding-common.toml, ../../../minecraft/config/sophisticatedbuilding-server.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 5.1.2, the last the pack had. Its jar is gone, so the `jar` source no longer exists. The same CurseForge project (1414718) now ships [Effortless Building Expanded](/mods/effortlessbuildingexpanded.md) 7.1.0 under the new mod ID `effortlessbuildingexpanded`, with the same code package; Prism's index file for the project now records that jar, and the project link moved to that page.

# What it adds

- Advanced building tools with mirror, array and shape-based placement modes.[^jar]
- Based on Effortless Building.[^jar]
- About 16 items are registered.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [Sophisticated Backpacks](/mods/sophisticatedbackpacks.md), [Sophisticated Core](/mods/sophisticatedcore.md)[^meta]

# Config

- [minecraft/config/sophisticatedbuilding-client.toml](../../../minecraft/config/sophisticatedbuilding-client.toml): client settings
- [minecraft/config/sophisticatedbuilding-common.toml](../../../minecraft/config/sophisticatedbuilding-common.toml): common settings
- [minecraft/config/sophisticatedbuilding-server.toml](../../../minecraft/config/sophisticatedbuilding-server.toml): server settings

# Integration points

- [Sophisticated Backpacks](/mods/sophisticatedbackpacks.md): when it is loaded, adds backpack building upgrades (`building_upgrade_1` to `building_upgrade_4` and `building_upgrade_omega`, tagged `sophisticatedbackpacks:upgrade`), reads backpack inventories, and works with the backpack Tool Swapper upgrade, all through Sophisticated Core's upgrade classes.[^meta][^jar]
- [Sophisticated Core](/mods/sophisticatedcore.md): an optional dependency; about ten classes call its API, for example `item/upgrade/BuildingUpgradeItem` extends Core's `UpgradeItemBase` and `integration/ToolSwapperIntegration` uses its `UpgradeHandler`.[^meta][^jar]
- [Curios](/mods/curios.md): when Curios is loaded, it also finds backpacks worn in Curios slots (`CuriosCompatHelper`).[^jar]
- The `sophisticated/building/create` package is a bundled copy of Create's GUI and rendering helpers, not an integration with Create.[^jar]

# Test pack

`test`: adds 16 items, no recipe types.

# Open questions

- This CurseForge mod has no Modrinth page stored and its jar gives only a short description. How it behaves with the optional Sophisticated mods is unverified.

[^jar]: Installed jar metadata (description, authors, license, dependencies), plus its compat code and data.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
