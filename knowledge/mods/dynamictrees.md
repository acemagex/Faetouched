---
type: Mod
title: Dynamic Trees
description: Trees that grow over time and forests that spread.
resource: https://modrinth.com/mod/vdjF5PL5
tags: [worldgen, decoration]
mods: { dynamictrees: "1.7.2" }
integrates: [create, jade, jei, patchouli]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/dynamictrees-neoforge-1.21.1-1.7.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml; AddDynamicTreesBiomeModifier, DynamicTreeFeature, BiomeRadiusCoordinator, JoCode and placed_feature/dynamic_tree.json (read 2026-11-24)
  - id: research
    resource: ../../reference/research/2026-11-24-structure-generation.md
    title: Structures without jank, research report, 2026-11-24 (section 3, Dynamic Trees)
  - id: issue493
    resource: https://github.com/DynamicTreesTeam/DynamicTrees/issues/493
    title: Dynamic Trees issue 493, structures leaving floating tree parts (no fix in 1.7.2)
  - id: modrinth
    resource: https://modrinth.com/mod/dynamictrees
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../minecraft/config/dynamictrees-common.toml, ../../minecraft/config/dynamictrees-server.toml]
---

# What it adds

- Trees that grow, and forests that spread.[^jar][^modrinth]
- Registers 31 items, 93 blocks and 2 entity types.[^meta]
- Addons such as Dynamic Trees Plus and the biome compat mods build on it.[^meta]

# Role in the pack

It grows most of the pack's trees; which species grow in which biome is set by `tools/apply-tree-hosts.js` in `minecraft/trees/dynamictrees/world_gen/default.json` ([tree hosts](/archive/proposals/tree-hosts.md)).

## Around structures

How its trees meet structures matters for the pack's own structures; details and the fix are in [Structure placement](/world/structures/tools-and-rules.md), "Trees and features around structures":[^jar][^research]

- It adds two placed features to vegetal decoration: `dynamictrees:dynamic_tree` (the forest, empty placement list, run once per chunk at the chunk's minimum corner at the world's bottom, discs of radius 2-8) and `dynamictrees:cave_rooted_tree`.
- **Branches overwrite `#minecraft:logs`, any block holding fluid and leaves; its leaves overwrite `#minecraft:leaves`** (`JoCode.isFreeToSetBlock`). A DT tree beside a log-built or leaf-crowned structure (the fae treehouse village) can fuse into it, which vanilla trees can't.
- No structure check and no config key for one; structures that cut trees leave floating parts.[^issue493]
- `dynamictrees:tree_pool_element` plants a DT sapling from a jigsaw pool; with `cancelVanillaVillageTrees = true` (the pack's setting) vanilla village trees become such saplings.
- `debug = true` marks each tree attempt with a concrete circle, useful when testing a structure's clearing.
- The no-Java fix: override its placed feature with a `lithostitched:in_structure` filter (untested, including whether a KubeJS data file overrides DT's own).

# Dependencies

- **Required by:** [Dynamic Trees - BetterEnd](/archive/mods-legacy/dtbetterend.md), [Dynamic Trees - BetterNether](/archive/mods-legacy/dtbetternether.md), [Dynamic Trees - Biomes O' Plenty](/archive/mods-legacy/dtbop.md), [Dynamic Trees for Regions Unexplored](/mods/dtru.md), [Dynamic Trees - Terralith](/mods/dtterralith.md), [Dynamic Trees for The Twilight Forest](/archive/mods-legacy/dttwilightforest.md), [Dynamic Trees Plus](/archive/mods-legacy/dynamictreesplus.md).[^meta]

# Config

- [minecraft/config/dynamictrees-common.toml](../../minecraft/config/dynamictrees-common.toml) - common settings
- [minecraft/config/dynamictrees-server.toml](../../minecraft/config/dynamictrees-server.toml) - server settings

# Integration points

- [Create](/mods/create.md): Dynamic Trees' own `dynamictrees:enhanced_fertilizer` item tag lists Create's tree fertilizer.[^jar]
- [Jade](/mods/jade.md): a Jade plugin (`compat/waila/WailaCompat`, built on Jade's `IWailaPlugin` API) adds tooltip handlers for branches, fruit, pods and rooty soil.[^jar]
- [Patchouli](/archive/mods-legacy/patchouli.md): ships a Patchouli guide book (`assets/dynamictrees/patchouli_books/guide/`); Patchouli is not required, so the book appears only when it is installed.[^jar]
- [JEI](/archive/mods-legacy/jei.md): a JEI plugin class (`DTJeiPlugin`), including a subtype interpreter.[^meta][^jar]
- Also has a season provider for Serene Seasons, which is not in the pack.[^jar]

# Test pack

`test`: adds 31 items, 93 blocks, 2 entity types, worldgen, no recipe types.

# Open questions

- With the pack's worldgen mods: every surface biome mod with trees has its Dynamic Trees addon (Biomes O' Plenty, Oh The Biomes We've Gone, Regions Unexplored, Terralith, Twilight Forest, BetterEnd, BetterNether); Alex's Caves' pewen and thornwood trees have none. `tools/apply-tree-hosts.js` places species in 49 host biomes ([tree hosts](/archive/proposals/tree-hosts.md)), one checked in game by the author (2026-11-19). Open: the other 48 hosts in a new world, and the Nether and End (see [dtbetterend](/archive/mods-legacy/dtbetterend.md) and [dtbetternether](/archive/mods-legacy/dtbetternether.md)).
- latest.log: 1 "ColorMultiplier resource 'birch' could not be found". Still possible.[^latestlog]

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `dynamictrees`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
[^research]: [Structures without jank](../../reference/research/2026-11-24-structure-generation.md), section 3, checked against the jar by a reviewer (2026-11-24); `minecraft/config/dynamictrees-common.toml` for `cancelVanillaVillageTrees`.
[^issue493]: [Dynamic Trees issue 493](https://github.com/DynamicTreesTeam/DynamicTrees/issues/493): structures spawning on trees leave floating parts; no fix in 1.7.2.
