---
type: Proposal
title: Custom structures and a Structure Dev world
description: Adopted (2026-11-23), first on a fae treehouse village; slice 1 (B-044) and slice 2, the wiring (B-045), work in game. What the pack can build for its own segmented structures, like mineshafts and strongholds, with the installed jigsaw engines (YUNG's API, Lithostitched), and a Structure Dev world type where the author builds pieces in premade, connected bounding boxes that a tool exports, checks and wires into pools. Recommends YUNG's engine by default, Lithostitched where a piece must appear exactly N times, and the dev world built in four slices.
tags: [worldgen, structures, jigsaw, tooling, design]
status: draft
verdict: adopted
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
mods: { lithostitched: "1.8.1", yungsapi: "1.21.1-NeoForge-5.1.9", betterfortresses: "1.21.1-NeoForge-3.1.5", structurify: "2.0.43", paxi: "1.21.1-NeoForge-5.1.3", kubejs: "2101.7.2-build.381" }
sources:
  - id: litho-jar
    resource: ../../../minecraft/mods/lithostitched-1.8.1-neoforge-21.1.jar
    title: Lithostitched 1.8.1 (api/registry/LithostitchedBuiltInRegistries, worldgen/structure/AlternateJigsawConfig, api/worldgen/structure/MaxDistanceFromCenter and SurfaceSnap, worldgen/poolelement/DelegatingConfig, worldgen/placementcondition/, worldgen/processor/condition/, worldgen/modifier/, data/lithostitched/worldgen/processor_list/)
  - id: yung-jar
    resource: ../../../minecraft/mods/YungsApi-1.21.1-NeoForge-5.1.9.jar
    title: YUNG's API 5.1.9 (world/structure/YungJigsawStructure, jigsaw/element/YungJigsawPoolElement and YungJigsawSinglePoolElement, placement/EnhancedRandomSpread, exclusion/EnhancedExclusionZone, condition/StructureConditionType, action/StructureActionType, terrainadaptation/, module/StructureTypeModule, StructurePlacementTypeModule)
  - id: bnf-jar
    resource: ../../../minecraft/mods/YungsBetterNetherFortresses-1.21.1-NeoForge-3.1.5.jar
    title: YUNG's Better Nether Fortresses 3.1.5 (data/betterfortresses/worldgen/structure/fortress.json, structure_set/fortress.json, template_pool/keep.json and halls.json; 169 .nbt pieces, 15 pools)
  - id: mc-jar
    resource: ../../../../../libraries/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar
    title: Minecraft 1.21.1 client jar (obfuscated; the jigsaw structure codec's size 0-20 and max_distance_from_center 1-128, the structure block's 48-block size cap, data/minecraft/worldgen/world_preset/flat.json and tags/worldgen/world_preset/normal.json)
  - id: structurify
    resource: /mods/structurify.md
    title: Structurify concept (compat mixins for Lithostitched's and YUNG's jigsaw types)
  - id: kubejs-jar
    resource: ../../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: KubeJS 2101.7.2 (searched for structure events; none found)
---

# Custom structures and a Structure Dev world

The author's questions (2026-11-23): what can the pack build for custom structure generation, can structures have segments like mineshafts and strongholds, and how intricate can they get? Then: can Claude build a "Structure Dev" world type, open air, with premade, connected, visible bounding boxes for a structure's layout, which the author fills in and changes, and which Claude exports to connect the pieces, with several variants of different sizes per piece?

## The short answer

Yes to both, with mods already installed and no new ones. Vanilla mineshafts and strongholds are hardcoded Java, which the pack can't write, but the **jigsaw** system (villages, bastions, trial chambers) is pure data: pieces saved as `.nbt` with jigsaw blocks at their doorways, pools of interchangeable pieces, and a structure file that grows the layout outward from a start piece. Two installed libraries add their own, stronger jigsaw engines beside vanilla's, and YUNG's Better Nether Fortresses, already in the pack, is a working example: `yungsapi:yung_jigsaw`, depth 46, 169 pieces in 15 pools.[^bnf-jar]

The Structure Dev world is buildable too: a world preset is a data file, a structure block in save mode already draws its bounding box and saves its contents to a named `.nbt`, and the pack already has a Node NBT writer (`tools/mbd2-gen.js`) and a gzip-aware jar reader. The "math" is aligning jigsaw connectors, which doesn't care how big a piece is, so variants of any size work as long as their connectors match.

## How big a structure can get

| Limit | Vanilla jigsaw | YUNG's API / Lithostitched |
|---|---|---|
| Depth (`size`, pieces chained from the start) | 0-20[^mc-jar] | 0-128[^yung-jar][^litho-jar] |
| Reach (`max_distance_from_center`) | 1-128 blocks, at most 116 with terrain adaptation[^mc-jar] | 1-128 (YUNG: at most 116 with vanilla terrain adaptation, and reach plus half the enhanced kernel at most 128)[^yung-jar] |
| One piece saved by a structure block | 48 blocks per axis[^mc-jar] | the same |

So one structure spans up to about 256 blocks across, with the reach applying vertically as well, from up to 128 links of pieces.

## What can be controlled

### Segments and connections (vanilla)

- Pools of pieces with weights; a pool's fallback for dead ends (caps, collapsed tunnels, end rooms).
- Jigsaw blocks carry a name, a target name and a target pool; joints are rigid or rollable (vertical shafts); selection and placement priorities order which connectors fill first.
- Terrain adaptation: `beard_thin`, `beard_box`, `bury`, `encapsulate`.
- Placement in structure sets: `random_spread` (spacing, separation, salt) and `concentric_rings` (a fixed count in rings around spawn, as strongholds do).
- Per-structure mob spawn overrides; pool aliases (one theme chosen per structure, as trial chambers pick their spawners).

### YUNG's API

- Structure type `yungsapi:yung_jigsaw`, depth up to 128, with `enhanced_terrain_adaptation` (`yungsapi:custom`, `carved_top_no_beard_small`, `carved_top_no_beard_large`, `none`) and aquifer overrides that keep water out.[^yung-jar]
- Piece element `yungsapi:yung_single_element` with `max_count`, `min_required_depth`, `max_possible_depth`, `is_priority`, `ignore_bounds` (overlap allowed: props inside rooms), `deadend_pool`, `condition` and `enhanced_terrain_adaptation` per piece.[^yung-jar] Better Fortresses' halls pool uses depth conditions on 35 entries and `max_count` on 24.[^bnf-jar]
- Conditions: `all_of`, `any_of`, `not`, `always_true`, `altitude`, `biome`, `depth`, `rotation`, `random_chance`, `piece_in_range` (only if a named piece is, or isn't, within a range), `piece_in_horizontal_direction`, `mod_loaded`, `mod_loader`.[^yung-jar]
- Actions on placed pieces: `transform` (swap for another piece, with offsets) and `delay_generation`.[^yung-jar]
- Placement `yungsapi:enhanced_random_spread`, with an exclusion zone against a tag of other structure sets.[^yung-jar][^bnf-jar]

### Lithostitched

- Structure type `lithostitched:jigsaw`: depth up to 128, `start_projection` snapping the start to a floor or ceiling (cave camps, hanging structures), `max_distance_from_center` split into horizontal and vertical, `fixed_rotation`, pool aliases, dimension padding and liquid settings.[^litho-jar]
- Structure type `lithostitched:delegating`: wraps any structure in a `spawn_condition`, from conditions `grid`, `height_filter`, `in_biome`, `multiple_of`, `offset`, `sample_density` (place only where a density function says, such as open cave space), `sample_noise_router`, `all_of`, `any_of`, `not`, `true`.[^litho-jar]
- Pool element `lithostitched:delegating`: `forced_count` (exactly N copies, as a stronghold has one portal room; vanilla can't promise this) or `max_count` (one or the other, not both), `allowed_depth`, `condition`, `allow_bounding_box_collisions`, `other_pieces_can_intersect`, `override_terrain_adaptation`.[^litho-jar]
- Processors beyond vanilla's: `block_swap`, `set_block`, `apply_random`, `schedule_tick`, `discard_input`, `reference`, and `condition` with tests `matching_blocks`, `matching_biomes`, `position`, `random_chance`, `all_of`, `any_of`, `not`. With a biome test, one structure builds in a different palette per biome.[^litho-jar]
- Worldgen modifiers that change existing structures without copying them: `add_template_pool_elements` (our pieces inside villages, trial chambers or YUNG's structures), `add_processor_list_processors` (it ships processor lists named for the hardcoded mineshaft and stronghold, so even those can be re-skinned), `add_structure_set_entries`, `remove_structure_set_entries`, `set_pool_aliases`, `set_pool_element_processors`, `set_structure_spawn_condition`.[^litho-jar]

### Structurify

Structurify has mixins on both engines' jigsaw types, so its spacing and biome settings would reach the pack's own structures too, which can help or surprise.[^structurify]

### What the pack can't do

- **No loops by design.** Jigsaw grows a tree: each piece hangs off one parent. Two branches can meet only by chance or inside a large handmade hub piece. True mazes, or the mansion's room grid, need Java.
- **No structure events in KubeJS 7.** No structure API turned up in the jar;[^kubejs-jar] "the player is inside structure X" would need calls into vanilla code from a script, untested.
- **Pieces over 48 blocks** must be split into several pieces (or merged by the tool, slice 4 below). Since 2026-11-24 [Huge Structure Blocks](/mods/hugestructureblocks.md) is installed, which raises the structure block's size, so slice 4 can save big pieces directly instead of merging (see [Structure Dev](/playbooks/structure-dev.md)).
- **Cost:** deep, wide structures slow chunk generation; it needs measuring with spark, as caves were.

## The Structure Dev world

### What the author sees

1. A world type **Structure Dev** in the Create World screen: open air (a void overworld, no features), normal Nether and End.
2. `/function faetouched:dev/<structure>/layout` draws that structure's **plan**: a connected sample layout of boxes (entrance, then corridor, then junction, then rooms), each box a structure block in save mode showing its outline, named `faetouched:<structure>/<kind>/<variant>`, with the jigsaw blocks already in its doorways (name, target and pool filled in), a glass plate under it to stand on, and a sign naming it. Extra **variants** of each kind sit in a row beside the plan, each with its own size and connectors in the same places relative to its doorways.
3. The author builds inside the boxes, and may resize a box in the structure block's screen or move a jigsaw block; the world is the source of truth for pieces.
4. `/function faetouched:dev/<structure>/save_all` powers every structure block, which saves each box to its `.nbt`.
5. Claude runs the export; after `/reload`, `/place structure faetouched:<structure>` (or the jigsaw block's own Generate button) shows real generations next to the plan.

### What the tool does

A Node tool, `tools/structure-dev.js`, on the pattern of `mbd2-gen.js` (a JSON spec in git, generated output, a `--check` mode, tests):

- **Spec**: one file per structure (`structures/<structure>/spec.json`) holding what the world can't: kinds, variants and their starting sizes, **connector types** (for example `door_3x3`, a three-wide, three-tall doorway, rigid), which kinds connect to which, and rules (`max_count`, depth, `forced_count`, conditions, processors, placement, spawns).
- **layout**: spec to an mcfunction that draws the plan and the variant rows. The positions are computed by aligning connectors: each box's doorway jigsaw sits on its face, and the next box is placed so its matching jigsaw faces it one block away, whatever the boxes' sizes.
- **export**: reads the world's saved structures (`saves/<world>/generated/faetouched/structure/`, path to confirm in slice 1), parses the gzipped NBT, copies the pieces into `minecraft/kubejs/data/faetouched/structure/<structure>/`, and reads back each piece's size and jigsaw blocks, updating the spec's sizes and connectors from what was built.
- **check** (the math): every connector has a partner (its target name exists in its target pool, with a compatible facing and joint), every kind is reachable from the start, no doorway of a variant drifted off its face, and the declared rules can be met. Then it writes the pools, structure and structure set with `faetouched:` IDs.
- **simulate** (slice 3): assembles the structure many times from the exported pieces and reports piece counts, how often each capped or forced piece appears, dead ends, footprint against the 128-block reach, and a top-down picture of a few layouts. The game's RNG differs, so this is a statistical check; `/place` in the dev world stays the truth.

### Slices

1. **The world and the round trip**: the world preset as a Paxi global datapack (`minecraft/config/paxi/datapacks/`; Paxi hooks the pack repository, so the preset is expected to show in the Create World screen, and a KubeJS data folder may not be loaded there; both to confirm), `layout`, `save_all` and `export`, on a toy structure of three kinds with two variants each. Done when the author builds the toy pieces, saves, and the export reads every piece's size and jigsaws correctly.
2. **Wiring**: `check` and the JSON writer for both engines; done when `/place structure` builds the toy in the dev world.
3. **Simulation** and its report.
4. **Larger pieces** (several structure blocks merged into one piece) and per-biome palettes through processors.

Rough cost: slice 1 is about a session (the preset, an NBT reader of about 150 lines, the layout writer, tests); slices 2 and 3 a session each; slice 4 smaller.

## Recommendation

- **Engine:** YUNG's API by default (the richest piece rules, proven in the pack by Better Fortresses); Lithostitched for a structure that needs a piece exactly N times (`forced_count`), a floor or ceiling start, or a density-based spawn condition. One engine per structure, since each engine's rules are expected to be enforced only by its own assembler (unconfirmed; neither jar refers to the other).
- **Dev world:** build it, slice 1 first, on a toy structure, before any real structure is designed.
- **Fit with B-025:** custom structures land after the structure remap settles which existing structures stay, so the two don't fight over biomes and spacing.

## How it serves the pillars

Exploration gets structures that belong to the pack's world instead of borrowed ones, and the dev world keeps the author's builds as the source of truth, in line with the author making the final art.

## The author's answers (2026-11-23)

1. The first structure is a **fae treehouse village**: the trees themselves, the buildings, the paths between them, and several vertical levels that connect to each other, chosen to iron out problems. It replaces the toy structure in slice 1.
2. A glass plate under each box is enough.
3. Claude may make placeholder pieces by script.
4. `structures/<structure>/` is the home for the specs.

## Slice 1 as built (B-044)

How it works day to day is in the [Structure Dev playbook](/playbooks/structure-dev.md). Two things changed from the plan above:

- **Saving goes through a KubeJS command,** `/structuredev save <structure>`, not redstone: a structure block powered by redstone saves only to memory (the game's redstone trigger passes write-to-disk false; the Save button passes true).[^mc-jar]
- **The plan never rotates a piece.** Each piece is written in the orientation it has in the plan, and joins are only between jigsaws facing each other, so the box the author builds in is the piece exactly as saved and nothing has to be turned back on export.

The village spec has 17 pieces: the great tree's foot, a trunk level used for both levels, two crowns, two decks, two houses standing on decks, two rope bridges, two landing trees (one per level), two ladders down to the ground, two ground paths and a ground hut. Connectors join trunk to trunk, trunk to deck, deck to house, deck to bridge to landing tree, deck to ladder to path, and tree foot to path to path or hut. The spec gives pools a level (`decks_{level}`) so that a bridge at level 2 would only reach a level 2 landing; that works only once slice 2 writes a copy of each levelled piece per level with its pools rewritten, since a piece file stores its pools in its jigsaw blocks.

## Slice 2 as built (B-045)

The author saved the untouched placeholders in game (2026-11-23): the world type showed at Create World, `/structuredev save` wrote all 17 boxes, and the export read every one back. It also copied one by mistake: the crossroads' lantern couldn't stand on a dirt path and dropped, so the game itself had changed the piece. Placeholders must survive being placed, and export now lists what changed in each piece it copies.

`tools/structure-dev.js wire` does the "math": it reads the jigsaws from the piece files (the author's builds, not the spec), checks that every pool exists and holds only pieces that can join what draws from it, that a piece joined inside its parent's box fits there (the hall never fits the small deck, so the game always picks the cottage there; reported as a note), that every pool is used and every piece reachable within the structure's `size`, and then writes a copy of each levelled piece per level, one template pool per spec pool and the structure. The village wires into 22 placeable pieces in 14 pools, at most 5 joins deep. It uses YUNG's engine with vanilla's plains-village settings (surface projection, `beard_thin`), terrain-following ground paths, and **no structure set** yet, so it appears only through `/place structure` until the author wants it in new worlds. Lithostitched's engine and the simulation are left for later slices.

In game (the author, 2026-11-23): `/place structure faetouched:fae_treehouse_village` builds the village, and only in forest biomes, so `/place` honours the structure's biomes. Some placement quirks are left for later (B-047).

## Placement research (2026-11-24)

How structures meet terrain, why they float, slice hills or fill with leaves, and what the installed engines can do about it are now in [Structure placement](/apis/structure-placement.md), from [a research report](../../../reference/research/2026-11-24-structure-generation.md). Three findings change this plan: Structurify's flatness and biome checks already reach YUNG's structures (none is on); Better Nether Fortresses' pillar processor gives pieces legs without Java; and Dynamic Trees' branches can overwrite a structure's logs and leaves, so the treehouse village needs its trees kept away (a `lithostitched:in_structure` filter, untested). The author added three mods from the report the same day: [Huge Structure Blocks](/mods/hugestructureblocks.md), [Command Structures](/mods/command_structures.md) and [Structure Layout Optimizer](/mods/structure_layout_optimizer.md).

## Open questions

- Answered in game: 1.21.1 saves structure-block files to `generated/<namespace>/structures/`.
- Whether Create's schematic files share the structure `.nbt` format closely enough to use as pieces.
- Answered from the Structure Dev world's saved chunks (New World (39), flat, `minecraft:the_void`; 7,042 chunks read with a scratch NBT script, 2026-11-25): the pack's biome injectors leave a flat, void-biome world alone. Every chunk section past the biomes step holds only `minecraft:the_void`; plains shows only in `structure_starts` proto-chunks (the default palette).

[^litho-jar]: Lithostitched 1.8.1 jar: registry names from `LithostitchedBuiltInRegistries`, codec fields from `AlternateJigsawConfig` (size 0-128), `MaxDistanceFromCenter` (up to 128), `SurfaceSnap`, `DelegatingConfig` (pool element), `GridPlacementCondition`, `SampleDensityPlacementCondition`, the processor condition classes and the worldgen modifier classes, read with `node tools/jar.js class`.
[^yung-jar]: YUNG's API 5.1.9 jar: `YungJigsawStructure` codec (size 0-128, max_distance_from_center 1-128 and its validation messages), `YungJigsawPoolElement` and `YungJigsawSinglePoolElement` fields, `EnhancedRandomSpread`, `EnhancedExclusionZone`, `StructureConditionType`, `StructureActionType`, `EnhancedTerrainAdaptationType`; type names `yung_jigsaw`, `enhanced_random_spread` from the module classes.
[^bnf-jar]: YUNG's Better Nether Fortresses 3.1.5 jar: `fortress.json` (yung_jigsaw, size 46, max_distance_from_center 116, custom terrain adaptation, spawn overrides), `structure_set/fortress.json` (enhanced_random_spread with an exclusion zone), `template_pool/keep.json` and `halls.json`.
[^mc-jar]: Minecraft 1.21.1 client jar: the jigsaw structure codec class (constants 20 and 128 beside the `size` and `max_distance_from_center` fields), the structure block entity class (48 beside `sizeX`), and the vanilla world preset and its tag.
[^structurify]: [Structurify](/mods/structurify.md), integration points.
[^kubejs-jar]: KubeJS 2101.7.2 jar, searched for "structure": only block entity, recipe schema and package-info hits, no structure events.
