---
type: Scripting API
title: Structure placement
description: How jigsaw structures meet terrain in 1.21.1 and what the pack can set: generation order, terrain adaptation (the beard) and its reach, heightmaps and projection, why structures and trees get cut off, water, the knobs in vanilla, YUNG's API, Lithostitched and Better Nether Fortresses' pillar processor, Structurify's placement checks, Dynamic Trees around structures, and rules for the pack's own structures.
tags: [worldgen, structures, jigsaw, terrain, trees]
mods: { yungsapi: "1.21.1-NeoForge-5.1.9", lithostitched: "1.8.1", structurify: "2.0.43", dynamictrees: "1.7.2", betterfortresses: "1.21.1-NeoForge-3.1.5" }
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-24T20:53:33Z }
sources:
  - id: research
    resource: ../../reference/research/2026-11-24-structure-generation.md
    title: Structures without jank, research report (five researchers, the jars' bytecode, vanilla data, GitHub source and issues), 2026-11-24
  - id: mc
    resource: ../../../../libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar
    title: Minecraft 1.21.1 classes with Mojang names (Beardifier, NoiseChunk, JigsawPlacement, JigsawStructure, ChunkPyramid, ChunkGenerator, WorldGenRegion, SinglePoolElement, StructureTemplate, TreeFeature, Heightmap)
  - id: mcdata
    resource: ../../../../libraries/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar
    title: Minecraft 1.21.1 client jar data (worldgen/structure/village_plains.json, processor_list/street_plains.json)
  - id: yung
    resource: ../../minecraft/mods/YungsApi-1.21.1-NeoForge-5.1.9.jar
    title: YUNG's API 5.1.9 (YungJigsawStructure, YungJigsawPoolElement, CustomAdaptation, EnhancedBeardifierHelper, StructureConditionType, the remove_*_feature_in tags)
  - id: litho
    resource: ../../minecraft/mods/lithostitched-1.8.1-neoforge-21.1.jar
    title: Lithostitched 1.8.1 (LithostitchedBuiltInRegistries, InStructurePredicate, AlternateJigsawConfig, DelegatingConfig)
  - id: structurify
    resource: ../../minecraft/mods/structurify-neoforge-2.0.43+mc1.21.1.jar
    title: Structurify 2.0.43 (StructureMixin, StructureChecker, the config serializers)
  - id: dt
    resource: ../../minecraft/mods/dynamictrees-neoforge-1.21.1-1.7.2.jar
    title: Dynamic Trees 1.7.2 (AddDynamicTreesBiomeModifier, DynamicTreeFeature, BiomeRadiusCoordinator, JoCode, placed_feature/dynamic_tree.json)
  - id: bnf
    resource: ../../minecraft/mods/YungsBetterNetherFortresses-1.21.1-NeoForge-3.1.5.jar
    title: YUNG's Better Nether Fortresses 3.1.5 (StructureProcessorTypeModule, the pillar processor, processor_list/main.json)
  - id: wiki
    resource: https://minecraft.wiki/w/Structure/JSON_format
    title: Minecraft Wiki, structure JSON format (liquid_settings, terrain_adaptation)
  - id: litho-wiki
    resource: https://github.com/Apollounknowndev/lithostitched/wiki
    title: Lithostitched wiki (covers newer versions too)
---

# Summary

A jigsaw structure is planned on bare terrain and hung from one height sample; the game then reshapes the ground around its rigid pieces with a short-reaching density term, the beard. Almost every structure complaint (floating corners, sheer cut walls, buried doors, dirt blobs, paths on rivers, leaves in rooms) follows from those two facts. Polished mods don't fix the beard: they refuse bad sites, build the ground into the pieces, grow legs down with a processor and keep the beard's job small. This note collects the mechanics and the settings; the [research report](../../reference/research/2026-11-24-structure-generation.md) has the evidence, the player complaints and the mods surveyed.[^research] How the pack builds structures is in [Structure Dev](/playbooks/structure-dev.md).

Terms: a **jigsaw pool** is a list of pieces a connector picks from; a **rigid** piece is placed as built, a **terrain_matching** one is dropped column by column onto the ground; a **processor** is a rule applied to each block of a piece as it is placed; a **heightmap** is the per-column top block the game tracks.

# Generation order

| Status | What happens | Why it matters |
|---|---|---|
| `structure_starts` | The whole jigsaw layout is planned | Heights come from the bare noise column only: no surface, caves, trees or other structures |
| `structure_references` | Chunks record starts within 8 chunks | Source of the 128-block reach limit |
| `noise` | Terrain density, beard included | The only point where terrain adapts to a structure |
| `surface` | Grass, dirt, sand painted | Beard fill looks like natural ground |
| `carvers` | Caves, ravines | Ignore structures |
| `features` | 11 decoration steps; each places its structures, then its features | A `surface_structures` structure (step 4) lands before trees (`vegetal_decoration`, step 9) in its own chunk |

Each chunk writes only its own 16x16 slice of every piece (`ChunkGenerator.getWritableArea`), re-running the piece's processors and keeping its slice. Features may write into the 8 chunks around their own; further writes are dropped and logged at ERROR as "Detected setBlock in a far chunk" (`WorldGenRegion.ensureCanWrite`).[^mc]

# Terrain adaptation (the beard)

The **Beardifier** adds one density term per block after everything else, noise caves included (`NoiseChunk`, `Beardifier`). It never places blocks: it makes ground solid or empty before the surface is painted. Its **kernel** is a 24x24x24 table of e^(-(x² + (y+0.5)² + z²)/16), radius 12; the curve falls off fast, so the useful reach is about 4-6 blocks. Only **rigid** pieces get a beard, plus every **jigsaw junction** at 0.4 weight. The ground is template layer y=1: layer 0 and below get fill, layer 1 and up get carved.[^mc]

Computed strengths (a script re-implementing the bytecode maths; how many blocks a value flips depends on the terrain's own density gradient, not measured):[^research]

| `terrain_adaptation` | Below the floor | At and above the floor | Sideways | Vanilla users |
|---|---|---|---|---|
| `beard_thin` | +0.557 at -1, +0.263 at -4, +0.085 at -6, +0.017 at -8 | -0.557 at 0, -0.160 at +4, -0.040 at +6 | at -1: 0.557, 0.234, 0.105, 0.052, 0.025 at 0-4 out (a 45° skirt) | villages, outposts |
| `beard_box` | same fill | the whole piece height at -0.557, plus 4-6 around | same | ancient cities |
| `bury` | fill 1.0 at the floor, 0.5 at ±6, 0 at ±12 | | 0 at 6 out | strongholds, trail ruins |
| `encapsulate` | 0.8 inside the box, 0 at 12 out on every axis | | 12 | trial chambers |
| junction | 0.278 at the joint, 0.053 at 2, 0.013 at 4 | | | every connection |

What it looks like (inference): on a slope with `beard_thin`, downhill gets a skirt 3-4 blocks deep, then overhang; uphill, the template's air empties its box and the hill stands as a near-vertical wall, softened over 2-4 blocks, with doors opening into dirt. Over a deep drop the fill hangs in the air. An elevated rigid piece grows a mound wherever ground comes within about 6 blocks. `beard_box` cuts cleaner but box-shaped.

**The 116 cap:** any adaptation inflates the start's box by 12 (`Structure.adjustBoundingBox`), and `JigsawStructure.verifyRange` rejects reach + 12 above 128, because the Beardifier only sees starts its chunk references (8 chunks). Reach is 116 with adaptation, 128 without.[^mc]

# Heights and projection

- `WORLD_SURFACE_WG` stops at the first non-air block, so **water and leaves count as ground**; `OCEAN_FLOOR_WG` skips water (`Heightmap$Types`).[^mc]
- The start piece is snapped at **one column**, its centre, to `start_height` plus that heightmap. A rigid child of a rigid parent keeps its relative height; any other child is snapped at one column, the parent's jigsaw (`JigsawPlacement$Placer`). So a start on a cliff lip or riverbank sets the height for the whole rigid assembly, and a rigid house on a terrain-matching street floats or buries on its far side.[^mc]
- `terrain_matching` is vanilla's `gravity` processor (`WORLD_SURFACE_WG`, offset -1), applied per block when the piece is placed.
- An element's own processors run **before** gravity (`SinglePoolElement.getSettings`), so a rule testing the world block sees the pre-gravity position. That is probably why vanilla's dirt-path-to-planks rule (`street_plains`) misses shallow water ([MC-200492](https://mojira.dev/MC-200492)); inference, to test.[^mcdata]

# Why structures get cut off

- **Old-world borders:** chunks already `full` never place their slice, so a structure added by an update stops at the edge of explored land.
- **Height limits:** pieces near the world's top or bottom are clipped; Lithostitched's `dimension_padding` keeps them clear.
- **Template air** is placed as air and erases whatever is there, trees a neighbour wrote included. `structure_void` isn't saved, so it keeps the world's blocks (YUNG's elements behave the same).[^mc]
- **Missing pools:** a jigsaw that targets a pool which doesn't exist spams the log and has stalled servers for seconds (CTOV, Lithostitched issues); end dead ends in `minecraft:empty`.[^research]

# Water

- Carvers ignore structures and run after the beard, so they can undercut fill. Aquifers fill any space with density zero or below, so carving below the local water level floods (`Aquifer$NoiseBasedAquifer`).[^mc]
- YUNG's `aquifer_override` (below) turns fluid in a structure's carved space into stone.[^yung]
- `liquid_settings: ignore_waterlogging` (1.21) stops a piece's stairs and slabs becoming waterlogged when placed in water.[^wiki]

# The knobs

## Vanilla jigsaw

`size` 0-20, `max_distance_from_center` 1-128 (116 with adaptation), `start_height`, `project_start_to_heightmap`, `terrain_adaptation`, `step`, `biomes`, `spawn_overrides`, pool `fallback`, `projection` per element, processor lists. Vanilla villages: terrain-matching streets with the `street_plains` processor (dirt path over water becomes planks), rigid houses, `beard_thin`, size 6, reach 80.[^mcdata]

## YUNG's API

The pack's own structures use `yungsapi:yung_jigsaw` (depth 0-128).[^yung] Its `enhanced_terrain_adaptation` replaces vanilla's, never both, and then reach + `kernel_size`/2 must stay at or below 128. It can be set on the structure or **per piece** (`YungJigsawPoolElement`):

| Type | Fields | Effect |
|---|---|---|
| `yungsapi:none` | | No shaping for that piece (Better Nether Fortresses uses it on single pieces) |
| `yungsapi:carved_top_no_beard_small` | preset kernel 12, distance 6 | Carve only, no fill |
| `yungsapi:carved_top_no_beard_large` | preset kernel 24, distance 16 | Carve only, softer |
| `yungsapi:custom` | required `kernel_size`, `kernel_distance`, `top` and `bottom` (`carve`, `bury`, `none`); optional `bottom_offset`, `padding` (x, top, bottom, z), `aquifer_override` (`yungsapi:solidify` or `replace`) | `top: carve` clears the piece's whole height plus a margin; a larger `kernel_distance` gives softer slopes |

Also: piece conditions (`all_of`, `any_of`, `not`, `always_true`, `altitude`, `biome`, `depth`, `rotation`, `random_chance`, `piece_in_range`, `piece_in_horizontal_direction`, `mod_loaded`, `mod_loader`), piece actions (`transform`, `delay_generation`), `max_count`, `min_required_depth`, `max_possible_depth`, `is_priority`, `ignore_bounds`, `deadend_pool`, `yungsapi:enhanced_random_spread` placement with an exclusion zone, and four structure tags that cancel vanilla features inside tagged structures: `yungsapi:remove_vines_feature_in`, `remove_magma_feature_in`, `remove_basalt_columns_feature_in`, `remove_delta_feature_in` (none for trees). YUNG's API registers **no processors**, and none of this is documented online: everything is from bytecode.[^yung] Whether a vanilla `terrain_adaptation` on the structure and a YUNG adaptation on one piece add up is unconfirmed (the codec refuses both on the structure).

## Lithostitched

The pack uses Lithostitched only for biome injectors and density functions so far. Its registry (`LithostitchedBuiltInRegistries`) also has:[^litho][^litho-wiki]

| Feature | What it gives |
|---|---|
| `lithostitched:jigsaw` structure | depth 0-128, `start_projection` (a heightmap, or `floor`/`ceiling` for cave surfaces), separate horizontal and vertical reach, `fixed_rotation`, pool aliases, `dimension_padding`, `liquid_settings` |
| `lithostitched:delegating` structure, `set_structure_spawn_condition` modifier | a spawn condition on any structure, other mods' included, as data |
| conditions `grid`, `height_filter`, `in_biome`, `sample_density`, `sample_noise_router`, `multiple_of`, `offset`, `all_of`, `any_of`, `not`, `true` | a true grid check of an area (the wiki's example: no `#minecraft:is_river` within 80 blocks at spacing 16), heightmap-relative height ranges, noise-level flatness |
| `lithostitched:delegating` pool element | `forced_count` or `max_count`, `allowed_depth`, `condition`, `allow_bounding_box_collisions`, `other_pieces_can_intersect`, `override_terrain_adaptation`, and an undocumented `terrain_matching_heightmap` (only in Lithostitched's own jigsaw) |
| processors `condition`, `set_block`, `discard_input`, `apply_random`, `block_swap`, `reference`, `schedule_tick`; tests `matching_blocks`, `matching_biomes`, `position`, `random_chance` | keep the world's block, per-biome palettes, random variants |
| modifiers `add_template_pool_elements`, `add_processor_list_processors`, `add_structure_set_entries`, `remove_structure_set_entries`, `set_pool_aliases`, `set_pool_element_processors` | change other mods' structures without copying their files |
| block predicate `lithostitched:in_structure` | `structure` (optional), `search_range` with `horizontal` 0-32 and an optional `vertical` (default: the world's height); true when a structure piece's box is within range. Each test reads the chunks its box crosses through `ServerLevel.getChunk(..., STRUCTURE_REFERENCES)`: up to 16 at `horizontal` 24 or less, up to 25 at 32 |
| feature `lithostitched:structure_template`, placement modifier `noise_slope` | one NBT placed as a feature (no `/locate`, no checks); placement by terrain slope |

Cautions: per-piece `override_terrain_adaptation` has open bugs ([#102](https://github.com/Apollounknowndev/lithostitched/issues/102), [#138](https://github.com/Apollounknowndev/lithostitched/issues/138)), so the pack prefers YUNG's per-piece adaptation; the wiki's `attributes` field isn't in 1.8.1; Lithostitched's `JigsawStructureMixin` always routes vanilla `minecraft:jigsaw` structures through its own generator (it swaps the `addPieces` call, with no config switch), so mods that optimise vanilla's jigsaw code, such as [Structure Layout Optimizer](/mods/structure_layout_optimizer.md), don't reach worldgen jigsaws here; and both YUNG's API and Lithostitched hook the Beardifier.[^research][^litho]

## Foundations: Better Nether Fortresses' pillar processor

`betterfortresses:pillar_processor` (fields `target_block`, `target_block_output`, `pillar_states`, `direction`, `pillar_length`) swaps a marker block for `target_block_output`, then writes pillar blocks straight down through air and fluid to the first other block, in the current chunk only. Its loop never reads `direction` or `pillar_length`, and no cap on depth was seen, so a leg can run down a cave. Any pack structure may use it (the mod is installed), which makes Better Nether Fortresses a dependency of that structure. This is the no-Java route to the legs YUNG's Witch Huts and Better Mineshafts grow with their own processors.[^bnf]

# Placement checks

## Structurify

Structurify's checks hook vanilla `Structure.generate` (`StructureMixin` calling `StructureChecker.checkStructure`), so they cover every structure type, YUNG's and Lithostitched's included, in the order overlap, biome, flatness. **An exception inside a check counts as a pass.** Its YUNG and Lithostitched compat mixins only add the jigsaw overrides, whose `size` is capped at 20.[^structurify] Details and the pack's current settings: [Structurify](/mods/structurify.md).

| Key | Default | What it does |
|---|---|---|
| `enable_flatness_check`, `flatness_check_mode` | off, `auto` | auto limit = clamp(round(√area × 0.35), 3, 32) over the main pieces' area (one 20x20 piece: 7) |
| `flatness_check_max_height_difference` | 21 | manual limit: highest minus lowest sample on `OCEAN_FLOOR_WG` |
| `flatness_check_allow_non_solid_blocks` | false | fails once water columns reach max(1, ⌊n × 0.33 × min(1, n/100)^0.33⌋): 1 of 10 samples, 13 of 50, 33 of 100 |
| `enable_biome_check`, `biome_check_mode` | off, `blacklist` | `strict`: every sample in the structure's biome list; `blacklist`: none in the listed biomes (rivers and oceans by default) |
| `prevent_structure_overlap`, `overlap_padding` | per structure 2 chunks (global 0) | overlap by 16-block sections around each piece |
| `step`, `terrain_adaptation`, jigsaw overrides | the structure's own | retune any structure |
| structure sets: `spacing`, `separation`, `salt`, `frequency`, `placement_attempts` (1-9) | 1 attempt | retries in the same region; warns on duplicate salts |

Sampling takes 5 points (corners and centre) from each piece wider than 2 blocks, **not a grid**, so a narrow river can slip between samples, and biomes are read at one Y (the centre of the whole structure). The distance check measures from world centre 0,0, not from spawn. `/structurify debug enable` with `debug_mode flatness|biome|overlap` draws every sample's result in the world.[^structurify][^research]

## Lithostitched spawn conditions

For an exact check, wrap a structure (the pack's own, or another mod's through `set_structure_spawn_condition`) in a condition: `grid` samples a real grid over an area, `height_filter` keeps a structure inside a height band relative to a heightmap, `in_biome` tests a biome or tag, `sample_density` reads a density function (open cave space, slope). Coarse checks in Structurify for the whole pack, exact ones in Lithostitched for one structure.[^litho-wiki]

# Trees and features around structures

- **Order:** in its own chunks a structure (step 4) comes before trees (step 9), but neighbouring chunks decorate in no fixed order, made less predictable by C2ME. A neighbour that decorates **first** writes its tree into the structure's chunk, then the structure's template air erases part of it: sliced trunks, floating canopies. A neighbour that decorates **after** stops its logs at solid blocks but fills every reachable air block with leaves: rooms, under decks, doorways.[^mc]
- **Vanilla trees** write only into air or `#minecraft:replaceable_by_trees` (leaves and water included) and need dirt a sapling survives on, so they can't root on roofs, planks or `dirt_path`. No vanilla 1.21.1 feature, placement modifier or block predicate checks for structures; Mojang's tickets for leaves in village houses ([MC-202198](https://mojira.dev/MC-202198)) and decorations inside structures ([MC-140727](https://mojira.dev/MC-140727)) are open.[^mc]
- **Dynamic Trees 1.7.2** adds two placed features to vegetal decoration, `dynamictrees:dynamic_tree` (the forest) and `dynamictrees:cave_rooted_tree` (`AddDynamicTreesBiomeModifier`). `dynamic_tree` has an empty placement list and runs once per chunk at the chunk's minimum corner, at the world's bottom, growing every tree whose disc (radius 2-8) is centred in that chunk; ground comes from `WORLD_SURFACE`, so planks count and discs under decks fail on soil. **Branches overwrite `#minecraft:logs`, any block holding fluid, and leaves; DT leaves overwrite `#minecraft:leaves`** (`JoCode.isFreeToSetBlock`), so a DT tree beside a log-built or leaf-crowned structure can fuse into it. It has no structure check and no config key for one ([DT #493](https://github.com/DynamicTreesTeam/DynamicTrees/issues/493), floating parts after structures, has no fix in 1.7.2). `dynamictrees:tree_pool_element` plants a DT sapling from a jigsaw; the pack's `cancelVanillaVillageTrees = true` (`minecraft/config/dynamictrees-common.toml`) swaps vanilla village trees for it; `debug = true` marks each tree attempt with a concrete circle.[^dt]
- **Fixes without Java**, all untested:
  - A `lithostitched:in_structure` filter on Dynamic Trees' placed feature keeps its trees away from a structure. The override file would be `minecraft/kubejs/data/dynamictrees/worldgen/placed_feature/dynamic_tree.json` (whether KubeJS data overrides DT's own file is untested):

    ```json
    {"feature":"dynamictrees:dynamic_tree","placement":[{"type":"minecraft:block_predicate_filter","predicate":{"type":"minecraft:not","predicate":{"type":"lithostitched:in_structure","structure":"faetouched:fae_treehouse_village","search_range":{"horizontal":24,"vertical":384}}}}]}
    ```

    The test point is the chunk's corner at the world's bottom, so `vertical` 384 covers the overworld and `horizontal` 24 adds at least 8 blocks around the chunk, enough for canopies of radius 8; the clearing is chunk-shaped. Add no `heightmap` modifier (DT reads the origin's Y). It covers only `dynamic_tree`, not `cave_rooted_tree`. Each test reads up to 16 chunks from a worldgen thread, so profile it with spark before shipping: a stall under C2ME is possible.
  - `structure_void` wherever a piece needs no clearance keeps neighbours' canopies whole; air only in rooms and a few blocks above walkways. A `minecraft:rule` processor turning template air over logs and leaves into void is a further idea.
  - `#yungsapi:remove_vines_feature_in` for vines. Moving a structure to `top_layer_modification` only clears its own chunk and slices trees at its box faces: not recommended.
  - Biome modifiers remove a feature from a whole biome, never around a structure, and no 1.21.1 NeoForge mod that keeps trees out of structures was found.[^research]

# Rules for the pack's structures

From the mods that generate well (each rule used by two or more of YUNG's, Repurposed Structures, Moog's, CTOV, Formations):[^research]

1. Check the whole footprint before placing (flatness, biome, liquid): Structurify for the coarse gate, Lithostitched conditions for exact ones.
2. Sample corners and centre and keep the footprint small on uneven ground.
3. Build the ground into the piece: drawn foundations, an apron below the floor, roots, a buried anchor with only the top showing.
4. Grow legs with a marker processor (the pillar processor above), current chunk only, capped over caves.
5. Choose adaptation per piece shape: `none` for stilted or buried pieces, a carve or small kernel for ground pieces, never a big beard on an elevated piece.
6. Rigid buildings on terrain-matching paths, with a fallback when a building won't fit.
7. Fix water crossings with a processor (planks or a bridge block over water) and keep `ignore_waterlogging`.
8. Suppress harmful features by tag; keep trees off with the `in_structure` filter and `structure_void`.
9. Keep structures apart: a unique salt per structure set, a minimum distance from 0,0, overlap padding.
10. Keep pools sane: size 6-8 and reach about 80 for a village, each child wholly inside or outside its parent, every dead end ending in `minecraft:empty`.

# Open questions

All untested in game: the computed beard numbers and how many blocks they flip; whether vanilla and YUNG per-piece adaptation stack; pre- or post-gravity reads in rule processors; whether KubeJS data overrides Dynamic Trees' placed feature, and what `in_structure` costs under C2ME; the pillar processor's `direction` and `pillar_length`; whether Structurify checks `/place` and the KubeJS-defined YUNG structure (its source says it hooks every structure); Dynamic Trees' growth into structures after worldgen. Settled since the report: Lithostitched does reroute every vanilla jigsaw structure (`JigsawStructureMixin`, read for B-055).

[^research]: [Structures without jank](../../reference/research/2026-11-24-structure-generation.md), sections 1-6, and its notes (beard maths re-implemented from the bytecode; player complaints from GitHub and Mojira counts).
[^mc]: Minecraft 1.21.1 classes read with `node tools/jar.js class`: `ChunkPyramid`, `ChunkGenerator.applyBiomeDecoration` and `getWritableArea`, `WorldGenRegion.ensureCanWrite`, `Beardifier`, `NoiseChunk`, `Structure.adjustBoundingBox`, `JigsawStructure.verifyRange`, `JigsawPlacement$Placer`, `SinglePoolElement.getSettings`, `Heightmap$Types`, `TreeFeature`, `Aquifer$NoiseBasedAquifer`, `StructureBlockEntity`.
[^mcdata]: Minecraft 1.21.1 client jar: `data/minecraft/worldgen/structure/village_plains.json` (size 6, reach 80, `beard_thin`) and `processor_list/street_plains.json`.
[^yung]: YUNG's API 5.1.9 jar: `YungJigsawStructure` codec and validation messages, `YungJigsawPoolElement` and `YungJigsawSinglePoolElement` fields, `EnhancedTerrainAdaptationType`, `CustomAdaptation`, `EnhancedBeardifierHelper`, `StructureConditionType`, `StructureActionType`, `EnhancedRandomSpread`, `EnhancedExclusionZone`, and `data/yungsapi/tags/worldgen/structure/remove_*_feature_in.json`; checked by a reviewer, 2026-11-24.
[^litho]: Lithostitched 1.8.1 jar: `LithostitchedBuiltInRegistries` (every registered type name), `InStructurePredicate` (fields, range limits and the chunk reads), `AlternateJigsawConfig`, `DelegatingConfig`; checked by a reviewer, 2026-11-24.
[^litho-wiki]: [Lithostitched wiki](https://github.com/Apollounknowndev/lithostitched/wiki): spawn conditions and the river-grid example (the wiki also covers versions after 1.8.1).
[^wiki]: [Minecraft Wiki, structure JSON format](https://minecraft.wiki/w/Structure/JSON_format): `liquid_settings`.
[^structurify]: Structurify 2.0.43 jar and its GitHub `master` at 2.0.43: `StructureMixin`, `StructureChecker`, the config serializers and defaults; the pack's settings in `minecraft/config/structurify.json`; checked by a reviewer, 2026-11-24.
[^dt]: Dynamic Trees 1.7.2 jar: `AddDynamicTreesBiomeModifier`, `DynamicTreeFeature`, `BiomeRadiusCoordinator`, `JoCode.isFreeToSetBlock`, `data/dynamictrees/worldgen/placed_feature/dynamic_tree.json`; `minecraft/config/dynamictrees-common.toml` line `cancelVanillaVillageTrees = true`.
[^bnf]: YUNG's Better Nether Fortresses 3.1.5 jar: `StructureProcessorTypeModule` registering `pillar_processor`, the processor class, and `data/betterfortresses/worldgen/processor_list/main.json`; checked by a reviewer, 2026-11-24.
