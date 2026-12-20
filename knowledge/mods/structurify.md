---
type: Mod
title: Structurify
description: Configures structure generation without datapacks, covering spacing, overlap, flat terrain, size and biomes.
resource: https://modrinth.com/mod/yz7AM2zx
tags: [pack-tooling, worldgen, management, utility]
mods: { structurify: "2.0.43" }
integrates: [lithostitched, yungsapi]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-29T01:08:06Z }
sources:
  - id: b025
    resource: ../../reference/research/2026-11-28-structures-end-nether-disable.md
    title: "Research for B-025: End and Nether structures, intended disable routes and the stronghold (2026-11-28)"
  - id: jar
    resource: ../../minecraft/mods/structurify-neoforge-2.0.43+mc1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml, StructureMixin, StructureChecker and the config serializers (read 2026-11-24)
  - id: src
    resource: https://github.com/Faboslav/structurify
    title: Structurify source, master at 2.0.43 (its tags stop at 1.0.21), read 2026-11-24
  - id: research
    resource: ../../reference/research/2026-11-24-structure-generation.md
    title: Structures without jank, research report, 2026-11-24 (sections 4 and 5)
  - id: modrinth
    resource: https://modrinth.com/mod/structurify
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/structurify.json, ../../minecraft/config/structurify/]
---

# What it adds

- A structure configuration mod that removes the need for datapacks.[^modrinth]
- It can spread out structures, prevent overlap, enforce flat terrain, and customize size and biomes.[^modrinth]

# Role in the pack

It turns off the pack's unwanted structures and, once enabled per structure, gates where structures may generate. What the checks do and how they sample is in [Structure placement](/world/structures/tools-and-rules.md), "Placement checks".

- **What the pack sets** (`minecraft/config/structurify.json`, written by config format 2.0.11): `prevent_structure_overlap: true` with padding 0 (the default, so the key is absent), and, since B-025 ([0016 Structure keep list](/decisions/0016-structure-keep-list.md), 2026-11-28), 65 structures and 5 structure sets disabled (`minecraft:ruined_portals` and BWG's villages, aspen manors, prairie houses and bog trial). The new entries are written minimal (`name` and `is_disabled` only), and they load: the game log of 2026-11-28 18:07 says "Disabled 65 structures". BetterEnd and BetterNether structures go through their own toggles instead where they have one, and the stronghold through a KubeJS override of its structure set, because Structurify's per-structure disable leaves the 128 ring positions for eyes of ender to search.[^b025] No flatness, biome or distance check is on anywhere.[^jar][^research]
- **How the checks work:** they hook vanilla `Structure.generate` (`StructureMixin` calling `StructureChecker.checkStructure`), so they reach every structure type, the pack's own YUNG's API structures included, in the order overlap, biome, flatness. They sample 5 points (corners and centre) from each piece wider than 2 blocks, on `OCEAN_FLOOR_WG`, with biomes read at one Y; the distance check measures from world centre 0,0, not spawn. **An exception inside a check counts as a pass**, so a misconfigured check fails silently.[^jar][^src]
- **The keys that matter for the pack's structures:** `enable_flatness_check`, `flatness_check_mode` (`auto`: clamp(round(√area × 0.35), 3, 32); or manual with `flatness_check_max_height_difference`, default 21), `flatness_check_allow_non_solid_blocks` (false: about 1 water column in 10 samples fails it), `enable_biome_check` with `biome_check_mode` `strict` (every sample in the structure's biomes; the better river guard for big structures) or `blacklist` (rivers and oceans by default), `overlap_padding` (2 chunks per structure), and per structure set `spacing`, `separation`, `salt`, `frequency` and `placement_attempts` (1-9 retries in the same region; it warns on duplicate salts).[^src]
- **Debugging:** `/structurify debug enable` with `debug_mode flatness|biome|overlap` draws each sample's result in the world.[^research]

# Dependencies

- **Requires:** [YACL](/archive/mods-legacy/yet_another_config_lib_v3.md).[^jar]

# Config

- [structurify.json](../../minecraft/config/structurify.json)
- [structurify/](../../minecraft/config/structurify/), timestamped backups of structurify.json

# Integration points

- [Lithostitched](/mods/lithostitched.md): a mixin on Lithostitched's alternate jigsaw structure type, plus a `LithostitchedCompat` class, so Structurify's settings also reach structures built on it.[^meta][^jar]
- [YUNG's API](/mods/yungsapi.md): a mixin on YUNG's jigsaw structure type, so Structurify's settings also reach YUNG's structures.[^meta][^jar]
- Also has compat for Repurposed Structures, Cataclysm, Global Packs, Open Loader and Terra, which are not in the pack.[^jar]
- The YUNG's API and Lithostitched mixins only add Structurify's jigsaw overrides (`size` capped at 20); the placement checks reach those structures through the vanilla hook above.[^src]

# Known issues

- **`/locate` and maps searching for a disabled structure** hung servers in old versions (Structurify issue #31, fixed in 1.0.20). The pack disables villages, so a cartographer map or Explorer's Compass Enhance search for a village is worth one test on a server.[^research]
- **C2ME:** one report (C2ME issue #609, Fabric with Distant Horizons, October 2026) blamed Structurify's checks for stalling worldgen during `/locate`. A single report; watch spark during `/locate` if it hitches.[^research]
- Twilight Forest crashed the overlap check until 2.0.30, which leaves Twilight's structures out of it.[^research]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: management, utility, worldgen).

# Open questions

- Which structures are disabled, and why, is in [0016 Structure keep list](/decisions/0016-structure-keep-list.md). Which checks to turn on for the keepers waits for B-047. The author checked a new world on 2026-11-28 and reported it working.
- Whether the checks also run for `/place structure` is unconfirmed (the source hooks every structure, which suggests they do: a `/place` that fails for no visible reason may be a check).

[^jar]: Installed jar `structurify-neoforge-2.0.43+mc1.21.1.jar`, META-INF/neoforge.mods.toml (description, dependencies), plus its compat code and mixins; `StructureMixin`, `StructureChecker` and the config serializers read with `node tools/jar.js class` (2026-11-24); the pack's `minecraft/config/structurify.json`.
[^src]: [Structurify source](https://github.com/Faboslav/structurify), `master` at 2.0.43: the checker, its sampling and the config defaults.
[^b025]: [End, Nether and stronghold research](../../reference/research/2026-11-28-structures-end-nether-disable.md), section E1-E2, and the [Overworld research](../../reference/research/2026-11-28-structures-overworld-disable.md), section 3.
[^research]: [Structures without jank](../../reference/research/2026-11-24-structure-generation.md), sections 4 and 5, with links to Structurify issues #31, #77, #85 and #95 and C2ME issue #609.
[^modrinth]: Modrinth project summary for `structurify`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
