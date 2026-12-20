---
type: Mod
title: Effortless Building Expanded
description: Mirror, array and shape-based building tools; Sophisticated Building under a new name and mod ID.
resource: https://www.curseforge.com/projects/1414718
tags: [building]
mods: { effortlessbuildingexpanded: "7.1.0" }
integrates: [curios, sophisticatedbackpacks, sophisticatedcore]
testpack: test
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:42:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/effortlessbuildingexpanded-neoforge-1.21.1-7.1.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml, its mixin configs, the language file, recipes, data tags and class list, read 2026-12-17
  - id: index
    resource: ../../../minecraft/mods/.index/effortlessbuilding-sophisticated.pw.toml
    title: Prism's index file for the mod (CurseForge project 1414718), and its change in commit 722370dc
---

# What it adds

- By Requios and Navrelis, LGPL-3.0-only; the jar describes it as advanced building tools with mirror, array and shape-based placement modes, based on Effortless Building.[^jar]
- It is [Sophisticated Building](/mods/sophisticatedbuilding.md) renamed: the same CurseForge project (1414718), whose Prism index file went from `sophisticatedbuilding-neoforge-1.21.1-5.1.2.jar` to this jar in the mod revamp, and the same code package, `sophisticated.building`. The mod ID changed from `sophisticatedbuilding` to `effortlessbuildingexpanded`, so it has this page of its own.[^index][^jar]
- 16 items, by its language file: four randomizer bags, three reach upgrades, four compressed blocks (dirt, cobblestone, sand, cobbled deepslate) and five building upgrades for Sophisticated Backpacks.[^jar]
- 20 vanilla crafting recipes (shaped and shapeless), five of them behind a `mod_loaded` condition; no recipe types of its own. One mixin, on NeoForge's server lifecycle hooks.[^jar]

# Role in the pack

Added by the author in his mod revamp of 2026-12-17; no pack-specific role recorded.

# Dependencies

- **Optional / integrates with:** [Sophisticated Backpacks](/mods/sophisticatedbackpacks.md) 3.20.26 or later (the jar's reason: the building upgrades work in backpack upgrade slots) and [Sophisticated Core](/mods/sophisticatedcore.md) 0.7.13 or later.[^jar]

# Config

Written by the first launch on 2026-12-17, in the main folder's `minecraft/config/` (not in git when this page was written): `effortlessbuildingexpanded-client.toml`, `-common.toml` and `-server.toml`.[^cfg]

- The pack's tracked `sophisticatedbuilding-client.toml`, `-common.toml` and `-server.toml` carry the old mod ID in their names, so this mod does not read them.[^cfg]
- Beside the old files: the client file gains a `[Wheel]` section for the build-mode wheel's look and turns balanced breaking on (`balancedBreakingEnabled = true`, where the old file had `balancedBreaking = false`); the server file gains `maxRequestsPerSecond` (30), `maxBlocksPerTick` (2048) and `maxUndoBlocks` (300000), and its `maxBlocksPlacedAtOnce` is 1,000,000 where the old file had 10,000.[^cfg]

# Integration points

- [Sophisticated Backpacks](/mods/sophisticatedbackpacks.md): its data adds the building upgrades to Sophisticated Backpacks' upgrade item tag, and `integration/` holds backpack, backpack-scan and Tool Swapper classes.[^jar]
- [Sophisticated Core](/mods/sophisticatedcore.md): six class files reference Sophisticated Core's classes: the building upgrade's item, helper and wrapper (`item/upgrade/`) and `integration/ToolSwapperIntegration`.[^jar]
- [Curios](/mods/curios.md): `compatibility/CuriosCompatHelper` calls Curios' API.[^jar]

# Test pack

`test`: adds 16 items, no recipe types.

# Open questions

- Balanced breaking is on by default now, where the old config had it off: whether the author wants survival mass breaking to cost time, durability and hunger is his call.
- [Effortless Building](/mods/effortlessbuilding.md) 4.2, which this mod is based on, is enabled beside it: whether the two clash (key binds, build modes) is untested.
- The old `sophisticatedbuilding-*.toml` files are still in the instance and in git; keeping or removing them is the author's call.

[^jar]: Installed jar `effortlessbuildingexpanded-neoforge-1.21.1-7.1.0.jar`: neoforge.mods.toml (authors, licence, description, optional dependencies with reasons), effortlessbuildingexpanded.neoforge.mixins.json, `assets/effortlessbuildingexpanded/lang/en_us.json`, `data/effortlessbuildingexpanded/recipe/` (types counted), `data/sophisticatedbackpacks/tags/item/upgrade.json`, and the class list under `sophisticated/building/` (references to `theillusivec4` and `p3pp3rf1y/sophisticatedcore` counted with `node tools/jar.js grep`).
[^index]: `minecraft/mods/.index/effortlessbuilding-sophisticated.pw.toml` and its diff in commit 722370dc: `filename`, `x-prismlauncher-version-number` ("Sophisticated Building 5.1.2" to "Effortless Building Expanded 7.1.0") and `file-id` changed; `project-id` 1414718 did not.
[^cfg]: The three `effortlessbuildingexpanded-*.toml` files as the launch of 2026-12-17 wrote them, compared with the tracked `minecraft/config/sophisticatedbuilding-*.toml` (comments and values, by `diff`).
