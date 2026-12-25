---
title: Structurify
summary: "Configures structure generation without datapacks, covering spacing, overlap, flat terrain, size and biomes."
kind: reference
status: active
updated: 2026-12-24
covers:
  - minecraft/config/structurify.json
  - minecraft/config/structurify/**
---

# Structurify

**Mod ID:** `structurify` `2.0.43` (`structurify-neoforge-2.0.43+mc1.21.1.jar`)

## What it adds

- A structure configuration mod that removes the need for datapacks.
- It can spread out structures, prevent overlap, enforce flat terrain, and customize size and biomes.

## Role in the pack

It turns off the pack's unwanted structures and, once enabled per structure, gates where structures may generate. What the checks do and how they sample is in [Structure placement](../../../world/structures/tools-and-rules.md), "Placement checks".

- **What the pack sets** (`minecraft/config/structurify.json`, written by config format 2.0.11): `prevent_structure_overlap: true` with padding 0 (the default, so the key is absent), and, since B-025 ([0016 Structure keep list](../../../decisions/0016-structure-keep-list.md), 2026-11-28), 65 structures and 5 structure sets disabled (`minecraft:ruined_portals` and BWG's villages, aspen manors, prairie houses and bog trial). The new entries are written minimal (`name` and `is_disabled` only), and they load: the game log of 2026-11-28 18:07 says "Disabled 65 structures". BetterEnd and BetterNether structures go through their own toggles instead where they have one, and the stronghold through a KubeJS override of its structure set, because Structurify's per-structure disable leaves the 128 ring positions for eyes of ender to search. No flatness, biome or distance check is on anywhere.
- **How the checks work:** they hook vanilla `Structure.generate` (`StructureMixin` calling `StructureChecker.checkStructure`), so they reach every structure type, the pack's own YUNG's API structures included, in the order overlap, biome, flatness. They sample 5 points (corners and centre) from each piece wider than 2 blocks, on `OCEAN_FLOOR_WG`, with biomes read at one Y; the distance check measures from world centre 0,0, not spawn. **An exception inside a check counts as a pass**, so a misconfigured check fails silently.
- **The keys that matter for the pack's structures:** `enable_flatness_check`, `flatness_check_mode` (`auto`: clamp(round(√area × 0.35), 3, 32); or manual with `flatness_check_max_height_difference`, default 21), `flatness_check_allow_non_solid_blocks` (false: about 1 water column in 10 samples fails it), `enable_biome_check` with `biome_check_mode` `strict` (every sample in the structure's biomes; the better river guard for big structures) or `blacklist` (rivers and oceans by default), `overlap_padding` (2 chunks per structure), and per structure set `spacing`, `separation`, `salt`, `frequency` and `placement_attempts` (1-9 retries in the same region; it warns on duplicate salts).
- **Debugging:** `/structurify debug enable` with `debug_mode flatness|biome|overlap` draws each sample's result in the world.

## Turn off another structure

Which structures stay is the author's decision ([0016](../../../decisions/0016-structure-keep-list.md)). Use the first way that fits:

| What it is | What to edit |
|---|---|
| A BetterEnd or BetterNether structure with a key of its own | Set the key to `false` in `minecraft/config/betterend/structures_toggle.json` or `minecraft/config/betternether/structures_toggle.json` |
| Wild Waystones, Artifacts campsites (off already) | `chunksBetweenWildWaystones = 0` in `waystones-common.toml`, `campsiteCount = 0` in `artifacts/general.toml` (both in `minecraft/config/`) |
| Any other structure, or a whole structure set | An entry in the `structures` or `structure_sets` list of `minecraft/config/structurify.json`, as below |
| A placed feature (a well, a dungeon, an urn), which is no structure | Its ID in the `features` of a `minecraft/kubejs/data/faetouched/neoforge/biome_modifier/remove_structure_features_*.json` file |

```json
{ "name": "minecraft:igloo", "is_disabled": true }
```

Only new chunks change. What is off now: the entries with `is_disabled` in `structurify.json`, the keys that are `false` in the two toggle files, the features in the biome modifiers, the two settings above, the emptied `strongholds` set, and Terralith's structures through its No Structures add-on.

## Dependencies

- **Requires:** [YACL](../../../archive/mods-legacy/yet_another_config_lib_v3.md).

## Config

- [structurify.json](../../../../minecraft/config/structurify.json)
- [structurify/](../../../../minecraft/config/structurify/), timestamped backups of structurify.json

## Integration points

- [Lithostitched](lithostitched.md): a mixin on Lithostitched's alternate jigsaw structure type, plus a `LithostitchedCompat` class, so Structurify's settings also reach structures built on it.
- [YUNG's API](yungsapi.md): a mixin on YUNG's jigsaw structure type, so Structurify's settings also reach YUNG's structures.
- Also has compat for Repurposed Structures, Cataclysm, Global Packs, Open Loader and Terra, which are not in the pack.
- The YUNG's API and Lithostitched mixins only add Structurify's jigsaw overrides (`size` capped at 20); the placement checks reach those structures through the vanilla hook above.

## Known issues

- **Its height cache keeps finished chunks in memory** in 2.0.43 (Structurify issue #98). Faetouched Fixes mends it at that version only (`structurify_height_cache`, [Worldgen fixes](../../../../fixes/docs/worldgen-and-c2me.md)): at an update, check whether Structurify mended it itself.
- **`/locate` and maps searching for a disabled structure** hung servers in old versions (Structurify issue #31, fixed in 1.0.20). The pack disables villages, so a cartographer map or Explorer's Compass Enhance search for a village is worth one test on a server.
- **C2ME:** one report (C2ME issue #609, Fabric with Distant Horizons, October 2026) blamed Structurify's checks for stalling worldgen during `/locate`. A single report; watch spark during `/locate` if it hitches.
- Twilight Forest crashed the overlap check until 2.0.30, which leaves Twilight's structures out of it.

## Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: management, utility, worldgen).

## Open questions

- Which structures stay, and why the rest are off, is in [0016 Structure keep list](../../../decisions/0016-structure-keep-list.md). Which checks to turn on for the keepers waits for B-047. The author checked a new world on 2026-11-28 and reported it working.
- Whether the checks also run for `/place structure` is unconfirmed (the source hooks every structure, which suggests they do: a `/place` that fails for no visible reason may be a check).

## Sources

- Installed jar `structurify-neoforge-2.0.43+mc1.21.1.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/structurify.json`, `minecraft/config/structurify/**`.
