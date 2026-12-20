---
type: Mod
title: Dynamic Trees - Terralith
description: Dynamic Trees compat for Terralith's biomes and trees.
resource: https://modrinth.com/mod/o8eM9Cnp
tags: [worldgen, decoration]
mods: { dtterralith: "1.3.0" }
integrates: [terralith, dynamictrees, dynamictreesplus]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/dtterralith-1.3.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml, tree data and fix packs
  - id: terralith
    resource: ../../minecraft/mods/Terralith_1.21.1_v2.6.2_Neoforge.jar
    title: Terralith 2.6.2's biome files, compared with the addon's copies
files: [../../minecraft/config/dtterralithconfig.toml]
---

# What it adds

- Tree families, 77 species and worldgen data (`world_gen/default.json`, `feature_cancellers.json`) that turn Terralith's trees into dynamic ones.[^jar]
- Two fix packs that override Terralith files, each with a switch in its config: `replace_tree_features_fix` and `skylands_winter_fix`.[^jar]

# Role in the pack

Added by the author on 2026-11-04 with [Terralith](/mods/terralith.md), so its forests match the pack's other [Dynamic Trees](/mods/dynamictrees.md) biomes.

# Dependencies

- **Requires:** [Terralith](/mods/terralith.md) 2.5.8 or later, [Dynamic Trees](/mods/dynamictrees.md) 1.6.0 or later. The pack's versions pass.[^jar]
- **Optional / integrates with:** [Dynamic Trees Plus](/archive/mods-legacy/dynamictreesplus.md) 1.3.1-BETA01 or later.[^jar]

# Config

- [dtterralithconfig.toml](../../minecraft/config/dtterralithconfig.toml), left in the folder since January 2026: both fixes on, the defaults.

# Integration points

- [Terralith](/mods/terralith.md): its fix packs hold copies of 5 biome files (`fractured_savanna`, `siberian_grove`, `siberian_taiga`, `skylands_summer`, `skylands_winter`). Their tree features are removed on purpose. `fractured_savanna`'s spawners also differ from 2.6.2's, so that copy is older than the installed Terralith; it makes no difference, because `terralith:fractured_savanna` is disabled ([0012](/decisions/0012-disabling-biomes.md)) and its slot is retargeted to `terralith:savanna_badlands` (`retarget_terralith_fractured_savanna.json`, 2026-11-20), so the copy's spawners never apply.[^jar][^terralith]
- [Dynamic Trees](/mods/dynamictrees.md): an addon, with its species, families and worldgen data.[^jar]
- [Dynamic Trees Plus](/archive/mods-legacy/dynamictreesplus.md): optional.[^jar]

# Test pack

`test`: adds Dynamic Trees content.

# Open questions

- Species load errors, like `dtbop`'s: check the log of the first launch.
- Registry counts wait for the next dump.

[^jar]: Installed jar `dtterralith-1.3.0.jar`, read 2026-11-05.
[^terralith]: The addon's `resourcepacks/` copies compared with Terralith 2.6.2's `data/terralith/worldgen/biome/`, 2026-11-05.
