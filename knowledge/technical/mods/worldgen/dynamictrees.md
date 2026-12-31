---
title: Dynamic Trees
summary: Trees that grow over time and forests that spread.
kind: reference
status: active
updated: 2026-12-31
covers:
  - minecraft/config/dynamictrees-common.toml
  - minecraft/config/dynamictrees-server.toml
  - minecraft/kubejs/assets/dynamictrees/patchouli_books/**
---

# Dynamic Trees

**Mod ID:** `dynamictrees` `1.7.2` (`dynamictrees-neoforge-1.21.1-1.7.2.jar`)

## What it adds

- Trees that grow, and forests that spread.
- Registers 31 items, 93 blocks and 2 entity types.
- Addons such as Dynamic Trees Plus and the biome compat mods build on it.

## Role in the pack

It grows most of the pack's trees; which species grow in which biome is set by `tools/apply-tree-hosts.js` in `minecraft/trees/dynamictrees/world_gen/default.json` ([tree hosts](../../../archive/proposals/tree-hosts.md)). Dynamic Trees never reads `kubejs/data` for this, so it can't be done by a data pack.

- **Every wood and tree kind of a disabled biome keeps a home in an active one** (the author's wish). The rows, shares and calls are in `tools/tree-hosts.json`; [Switching off one more biome](../../../world/worldgen/biomes-and-injectors.md#switching-off-one-more-biome) has the steps.
- **Open:** whether EMI shows a player how a seed becomes a sapling.

### Felling

Chopping a tree is Dynamic Trees' own. [Pollard](../../../../suite/pollard/docs/index.md), the suite's mod, adds felling them by hand: sneak and right-click the trunk with an axe. Its plumb line and wedges have no recipe yet.

**By a creature:** call `BranchBlock.futureBreak`; a plain `destroyBlock` gives no wood with this pack's settings. Leaves are full solid blocks for creatures here (`vanillaLeavesCollision`), but for those in the tag `dynamictrees:can_pass_through_leaves`.

### Around structures

How its trees meet structures matters for the pack's own structures; details and the fix are in [Structure placement](../../../world/structures/tools-and-rules.md), "Dynamic Trees Around Structures":

- It adds two placed features to vegetal decoration: `dynamictrees:dynamic_tree` (the forest, empty placement list, run once per chunk at the chunk's minimum corner at the world's bottom, discs of radius 2-8) and `dynamictrees:cave_rooted_tree`.
- **Branches overwrite `#minecraft:logs`, any block holding fluid and leaves; its leaves overwrite `#minecraft:leaves`** (`JoCode.isFreeToSetBlock`). A DT tree beside a log-built or leaf-crowned structure (the fae treehouse village) can fuse into it, which vanilla trees can't.
- No structure check and no config key for one; structures that cut trees leave floating parts.
- `dynamictrees:tree_pool_element` plants a DT sapling from a jigsaw pool; with `cancelVanillaVillageTrees = true` (the pack's setting) vanilla village trees become such saplings.
- `debug = true` marks each tree attempt with a concrete circle, useful when testing a structure's clearing.
- The no-Java fix: override its placed feature with a `lithostitched:in_structure` filter (untested, including whether a KubeJS data file overrides DT's own).

### Pack overrides

- **Guide book, page "Dirt Bucket":** 1.7.2 makes all seeds and saplings with one recipe (`seed_conversion`), but the page still names three old ones and showed empty boxes. Ours (`minecraft/kubejs/assets/dynamictrees/patchouli_books/guide/en_us/entries/mechanics/dirt_bucket.json`) says it in words. **When the mod is updated:** hold it against the mod's page; recycle ours once no recipe there is missing (`patchouli` ... `not found` in the log).
- **Jade** passes over `dynamictrees:lingering_effector`, a marker without a name that is never drawn (`minecraft/config/jade/hide-entities.json`). If an update removes the entity, Jade logs `Unknown id`: take the line out.

## Dependencies

- **Required by:** [Dynamic Trees - BetterEnd](../../../archive/mods-legacy/dtbetterend.md), [Dynamic Trees - BetterNether](../../../archive/mods-legacy/dtbetternether.md), [Dynamic Trees - Biomes O' Plenty](../../../archive/mods-legacy/dtbop.md), [Dynamic Trees for Regions Unexplored](dtru.md), [Dynamic Trees - Terralith](dtterralith.md), [Dynamic Trees for The Twilight Forest](../../../archive/mods-legacy/dttwilightforest.md), [Dynamic Trees Plus](../../../archive/mods-legacy/dynamictreesplus.md).

## Config

- [minecraft/config/dynamictrees-common.toml](../../../../minecraft/config/dynamictrees-common.toml) - common settings
- [minecraft/config/dynamictrees-server.toml](../../../../minecraft/config/dynamictrees-server.toml) - server settings

## Integration points

- [Create](../core-and-tooling/create.md): Dynamic Trees' own `dynamictrees:enhanced_fertilizer` item tag lists Create's tree fertilizer.
- [Jade](../../../archive/mods-legacy/jade.md): a Jade plugin (`compat/waila/WailaCompat`, built on Jade's `IWailaPlugin` API) adds tooltip handlers for branches, fruit, pods and rooty soil.
- [Patchouli](../../../archive/mods-legacy/patchouli.md): ships a Patchouli guide book (`assets/dynamictrees/patchouli_books/guide/`); Patchouli is not required, so the book appears only when it is installed.
- [JEI](../../../archive/mods-legacy/jei.md): a JEI plugin class (`DTJeiPlugin`), including a subtype interpreter.
- Also has a season provider for Serene Seasons, which is not in the pack.

## Test pack

`test`: adds 31 items, 93 blocks, 2 entity types, worldgen, no recipe types.

## Open questions

- With the pack's worldgen mods: every surface biome mod with trees has its Dynamic Trees addon (Biomes O' Plenty, Oh The Biomes We've Gone, Regions Unexplored, Terralith, Twilight Forest, BetterEnd, BetterNether); Alex's Caves' pewen and thornwood trees have none. `tools/apply-tree-hosts.js` places species in 49 host biomes ([tree hosts](../../../archive/proposals/tree-hosts.md)), one checked in game by the author (2026-11-19). Open: the other 48 hosts in a new world, and the Nether and End (see [dtbetterend](../../../archive/mods-legacy/dtbetterend.md) and [dtbetternether](../../../archive/mods-legacy/dtbetternether.md)).
- latest.log: 1 "ColorMultiplier resource 'birch' could not be found". Still possible.

## Sources

- Installed jar `dynamictrees-neoforge-1.21.1-1.7.2.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/dynamictrees-common.toml`, `minecraft/config/dynamictrees-server.toml`.
