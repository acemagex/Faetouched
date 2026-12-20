---
type: Mod
title: Dynamic Trees for The Twilight Forest
description: An unofficial 1.21.1 port of the Dynamic Trees addon for Twilight Forest's trees; installed for the Twilight biomes proposal; the author confirmed it works.
resource: https://github.com/dannykim2011/DynamicTrees-TheTwilightForest
tags: [worldgen, decoration]
mods: { dttwilightforest: "1.0.0" }
integrates: [twilightforest, dynamictrees, dynamictreesplus]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/dttwilightforest-1.21.1-1.0.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml, tree data and classes read with javap
  - id: repo
    resource: https://github.com/dannykim2011/DynamicTrees-TheTwilightForest
    title: Fork's branch 1.21.1 and release 1.21.1-1.0.0, read through the GitHub API
  - id: official
    resource: https://www.curseforge.com/minecraft/mc-mods/dynamic-trees-the-twilight-forest
    title: The official addon, Forge 1.20.1 at newest
---

# What it adds

- Dynamic versions of Twilight Forest's trees: 9 families and 18 species, among them canopy, darkwood, rainbow oak, the magic trees and mushgloom, with worldgen data.[^jar]
- Two files select biomes, `world_gen/default.json` and `feature_cancellers.json`, and both name `twilightforest:` biomes only.[^jar]

# Role in the pack

Added by the author on 2026-11-04 for [Twilight biomes in the overworld](/proposals/twilight-biomes-overworld.md), so those forests would behave like the pack's other [Dynamic Trees](/mods/dynamictrees.md) biomes. `faetouched:` copies get nothing from it by themselves and would need their own entries. Its four magic-tree species (`dttwilightforest:mining`, `sorting`, `time`, `transformation`) are skipped by the [tree hosts](/proposals/tree-hosts.md), since the magic trees are to be disabled and hidden (the author's call, 2026-11-19, B-037); their core branches' loot tables give only logs and sticks, never the tree's core (`twilightforest:time_log_core` and the like), which matters only if they come back.[^jar]

**It is unofficial.** The official addon stops at Forge 1.20.1.[^official] This is one person's fork, published on GitHub only, with 52 downloads at install. Prism can't update it: `minecraft/mods/.index/dynamic-trees-the-twilight-forest.pw.toml` records the URL and hash, and the mod list shows it as `manual`.

# Dependencies

- **Requires:** [The Twilight Forest](/mods/twilightforest.md) 4.8.3345 or later, [Dynamic Trees](/mods/dynamictrees.md) 1.7.2 or later, NeoForge 21.1 or later.[^jar]
- **Optional / integrates with:** [Dynamic Trees Plus](/mods/dynamictreesplus.md) 1.3.2 or later.[^jar]

# Config

None found in the jar.

# Integration points

- [The Twilight Forest](/mods/twilightforest.md): replaces its tree features in its biomes, and adds loot modifiers.[^jar]
- [Dynamic Trees](/mods/dynamictrees.md): an addon, with its families, species and worldgen data.[^jar] Its `TwilightForestGroundFinder` is registered for the dimension `twilightforest:twilight_forest` only (`DynamicTreesTheTwilightForest.commonSetup`), and Dynamic Trees picks a finder by `level.dimension()` (`GroundFinder.getGroundFinder`), so the overworld, with the 12 remade Twilight biomes, uses Dynamic Trees' default finder. Read from the dttwilightforest 1.0.0 and dynamictrees 1.7.2 jars (bytecode, 2026-11-25), not seen in game.
- [Dynamic Trees Plus](/mods/dynamictreesplus.md): optional, reached by reflection, for the mushrooms.[^jar]

# Safety check at install

The jar was checked before it went in, since it comes from an unknown developer.[^jar][^repo] Its classes match the source, apart from `SolidRootsNode`, which is fully commented out. Its 46 tree files match in number. No class uses the network, files, processes or class loading, and it has no mixins and no nested jars. Its one reflective call looks up Dynamic Trees Plus. Its update URL points at the official Dynamic Trees team's file. SHA-256: `312012ea8e9bd70e64a6457aba04218c3d8738b40d4d4798012b51c605718f4f`.

# Test pack

`test`: adds Dynamic Trees content.

# Open questions

- The author confirmed it works in game (2026-11-04). What was tested wasn't recorded, and the `faetouched:` copy route hasn't been tried.
- Species load errors, like `dtbop`'s: check the log of the first launch.
- Registry counts wait for the next dump.

[^jar]: Installed jar `dttwilightforest-1.21.1-1.0.0.jar`, read 2026-11-04; the core branches' loot tables (`data/dttwilightforest/loot_table/trees/branches/<tree>_core.json`) read 2026-11-19.
[^repo]: Branch `1.21.1`, compared with the jar on 2026-11-04.
[^official]: CurseForge project 391986, read 2026-11-04.
