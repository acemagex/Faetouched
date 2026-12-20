# Structures without jank (research, 2026-11-24)

The author's question: how do we make the pack's own structures sit naturally in terrain? That means how terrain flows around a structure, how polished mods (Better Villages is the author's reference) avoid janky generation, how to keep terrain and features (above all Dynamic Trees) from being cut off around and inside a structure, what players nitpick, and which mods for 1.21.1 NeoForge modulate structure generation. Five researchers read the installed jars' bytecode, vanilla 1.21.1 data, mod source on GitHub, Modrinth and CurseForge, and issue trackers. Nothing was tested in game; numbers marked "computed" come from a script that re-implements the bytecode maths, not from measurement. Written by claude-code/claude-opus-5-5.

## The short answer

1. **Terrain doesn't flow around a structure; it gets nudged.** The layout is planned on bare noise heights (no trees, caves or surface yet) and hung from one height sample. Terrain adaptation (the "beard") adds a density term with a useful reach of about 4-6 blocks. Past that reach you get the jank: dirt skirts, cut walls, floating corners, buried doors.
2. **Polished mods work around the beard.** They refuse bad sites (flatness, height, biome, liquid checks), build the ground into the piece (buried anchors, drawn foundations, legs extended by a processor) and keep the beard's job small. Better Villages (JTorLeon Studios) only replaces templates; plank bridges, lamp posts and stilt houses belong to Hearthstead and CTOV.
3. **Trees get cut because of generation order, and nothing checks for structures.** Neighbouring chunks' trees land before a structure (it slices them) or after it (leaves fill rooms), and Dynamic Trees overwrites logs and leaves. The one data-only fix is a `lithostitched:in_structure` filter on Dynamic Trees' placed feature (untested, cost unknown).
4. **The top nitpick is floating or sliced structures on slopes**, then paths floating on water, plants inside buildings, flooding, clusters at spawn, loot creep and `/locate` hangs.
5. **The pack already has the tools and uses almost none:** Structurify's checks (none on), Lithostitched's structure features, YUNG's per-piece adaptation and aquifer override, Better Nether Fortresses' leg processor. Worth adding: Huge Structure Blocks, Command Structures, Structure Layout Optimizer, WorldEdit 7.3.8.
6. **For the treehouse village (B-047)**, cheapest first: Structurify checks, a water rule on paths, structure void where no clearance is needed, YUNG adaptation with `none` on elevated pieces, legs by processor, then the Dynamic Trees filter. All untested.

## 1. How terrain meets a structure

### Generation order

From `ChunkStatus`, `ChunkPyramid` and `ChunkGenerator.applyBiomeDecoration` (vanilla classes):

| Status | What happens | Why it matters |
|---|---|---|
| `structure_starts` | Whole jigsaw layout planned | Heights from the bare noise column only |
| `structure_references` | Chunks record starts within 8 chunks | Source of the 128-block limit |
| `noise` | Terrain density, **beard included** | The only point where terrain adapts |
| `surface` | Grass, dirt, sand painted | Beard fill looks like natural ground |
| `carvers` | Caves, ravines | Ignore structures |
| `features` | 11 steps; each places its structures, then its features | The village (step 4, `surface_structures`) lands before trees (step 9) in its own chunk |

Each chunk writes only its own 16x16 slice of each piece (`ChunkGenerator.getWritableArea`). Features may write into the 8 neighbouring chunks; structures may not.

### The beard is a density term

The noise router gives each block a density: above zero is solid, zero or below is air (or water or lava, if the aquifer says so). The **Beardifier**, named for the beard of ground it grows under structures, adds one more term per block, after everything else including noise caves (`NoiseChunk`, `Beardifier`). It never places blocks.

Its shape is a **kernel** (a precomputed 3D table of weights): 24x24x24 values of e^(-(x² + (y+0.5)² + z²)/16), radius 12. The curve falls off fast, so the real reach is 4-6 blocks. Only **rigid** pieces get a beard, plus every **jigsaw junction** (connection between pieces) at 0.4 weight. The "ground" is template layer y=1 (`getGroundLevelDelta()` returns 1): layer 0 and below get fill, layer 1 and up get carve.

Computed strengths:

| `terrain_adaptation` | Below the floor | At and above the floor | Sideways | Vanilla users |
|---|---|---|---|---|
| `beard_thin` | +0.557 at −1, +0.263 at −4, +0.085 at −6, +0.017 at −8 | −0.557 at 0, −0.160 at +4, −0.040 at +6 | At −1: 0.557, 0.234, 0.105, 0.052, 0.025 at 0-4 out (a 45° skirt) | Villages, outposts |
| `beard_box` | Same fill | Whole piece height at −0.557, plus 4-6 around | Same | Ancient cities |
| `bury` | Fill 1.0 at the floor, 0.5 at ±6, 0 at ±12 | | 0 at 6 out | Strongholds, trail ruins |
| `encapsulate` | 0.8 inside the box, 0 at 12 out on every axis | | 12 | Trial chambers |
| junction | 0.278 at the joint, 0.053 at 2, 0.013 at 4 | | | Every connection |

How many blocks a given density flips depends on the terrain's own density gradient, which nobody measured, so "4-6 blocks" is a guide. What it looks like (inference): with `beard_thin` on a slope, downhill gets a skirt only 3-4 blocks deep, then overhang; uphill, the template's air empties its box and the hill stands as a near-vertical wall, softened over 2-4 blocks, with doors opening into dirt. Over a deep drop the fill hangs in the air. Elevated rigid pieces grow mounds wherever ground comes within about 6 blocks. `beard_box` gives cleaner, but box-shaped, cuts.

**The 116 cap:** any adaptation inflates the start's box by 12 (`Structure.adjustBoundingBox`), and `JigsawStructure.verifyRange` rejects reach + 12 above 128, because the Beardifier only sees starts its chunk references (8 chunks). So reach is 116 with adaptation, 128 without.

### Projection and heightmaps

A **heightmap** is the per-column top block the game tracks. `WORLD_SURFACE_WG` stops at the first non-air block, so **water counts as ground**; `OCEAN_FLOOR_WG` skips water (`Heightmap$Types`). A **jigsaw pool** is the list of pieces a connector can pick from; each piece is `rigid` (placed as built) or `terrain_matching` (the `gravity` processor drops each column onto `WORLD_SURFACE_WG`). A **processor** is a rule applied to each template block as it is placed.

Heights (`JigsawPlacement`, `JigsawPlacement$Placer`): the start piece is snapped at **one column**, its centre, to `start_height` plus the first free height. A rigid child of a rigid parent keeps its relative height; any other child is snapped at one column, the parent's jigsaw. So a start on a cliff lip or riverbank sets the height for the whole rigid assembly, and a rigid house on a terrain-matching street floats or buries on its far side.

Vanilla villages use terrain-matching streets with the `street_plains` rule processor (dirt path over water becomes planks), rigid houses, `beard_thin`, size 6, reach 80. But an element's processors run **before** gravity (`SinglePoolElement.getSettings`), so a rule testing the world block sees the pre-gravity position: probably why vanilla's rule misses shallow water ([MC-200492](https://mojira.dev/MC-200492)) and why [lithostitched #61](https://github.com/Apollounknowndev/lithostitched/issues/61) is open. Inference; test it.

### Why pieces get cut off

- **Old-world borders:** chunks already `full` never place their slice, so a structure added by an update stops at the edge of explored land.
- **Height limits:** pieces near the world's top or bottom get clipped, as packs report for tall structures on high ground ([FTB #8255](https://github.com/FTBTeam/FTB-Modpack-Issues/issues/8255)); `dimension_padding` keeps them clear.
- **Features past 3x3:** writes further than one chunk are dropped, logged at ERROR as "Detected setBlock in a far chunk" (`WorldGenRegion.ensureCanWrite`). The pack's January 2026 logs show it 22 times for `ctov:small/village_plains` (CTOV is gone) and once for `biomeswevegone:swamp_grass_block_delta`; current logs have none.
- **Template air** is placed as air and erases whatever is there, including trees a neighbour wrote earlier. `structure_void` isn't saved, so it keeps the world's blocks (`StructureBlockEntity`, `SinglePoolElement`; YUNG's elements behave the same).

### Aquifers and carvers

Carvers ignore structures and run after the beard, so they can undercut fill, though TelepathicGrunt skipped pillars under overworld villages since the "overworld doesn't really have 'carvers' anymore" ([RS #237](https://github.com/TelepathicGrunt/RepurposedStructures/issues/237)). Aquifers fill any space with density zero or below (`Aquifer$NoiseBasedAquifer`), so carving below the local water level floods. YUNG's `aquifer_override` handles that; `liquid_settings: ignore_waterlogging` (1.21) stops template stairs and slabs becoming waterlogged ([Minecraft Wiki](https://minecraft.wiki/w/Structure/JSON_format)).

## 2. How polished mods do it

### Which Better Villages, and what it really does

Almost certainly **Better Villages by JTorLeon Studios**: the only big, maintained mod of the name, NeoForge 1.21.1 build 3.3.1, about 34 million CurseForge downloads ([Modrinth](https://modrinth.com/mod/better-village)). No Lunade village mod exists. It replaces vanilla's village templates; its developer says the code does "not touch world generation in any way" ([#173](https://github.com/jtorleon-studios-team/better-villages/issues/173)), and a datapack edition exists. The cleaner look comes from **foundations drawn into the templates** (a user asked for less square "padded" taiga undersides, [#129](https://github.com/jtorleon-studios-team/better-villages/issues/129)), so the beard has less to do. It keeps vanilla's flaws: villages inside mountains ([#77](https://github.com/jtorleon-studios-team/better-villages/issues/77)), stray dirt ([#131](https://github.com/jtorleon-studios-team/better-villages/issues/131)).

Bridges, lamp posts, footings and stilt houses match **Hearthstead: Biome Villages** (NeoForge 1.21.1, [CurseForge](https://www.curseforge.com/minecraft/mc-mods/hearthstead-biome-villages)), created 2026-10-18 with 2,310 files already, which suggests generated content: a visual reference until tested. The planks-over-water road is CTOV's. Worth asking the author which screenshots they meant.

### Technique catalogue

| Technique | Who | Real values |
|---|---|---|
| **Check the site** | Repurposed Structures (RS), Moog's Voyager Structures (MVS), Formations | RS villages: height range 22 within 2 chunks ([RS](https://github.com/TelepathicGrunt/RepurposedStructures)). MVS barn: range **3** within 1 chunk, at most 25% in liquid ([MVS](https://github.com/Moog-s-Mods/MoogsVoyagerStructures)). Formations: corners and centre solid, none over 10 blocks off the average ([Formations](https://modrinth.com/mod/formations)) |
| **Place at average or lowest** | RS, Moog's Structure Lib (MSL), Integrated API | `burying_type` `LOWEST_CORNER`, `AVERAGE_LAND`, `LOWEST_SIDE` |
| **Buried anchor** | YUNG temples, RS jungle pyramid | Jungle temple `start_height` −30 to −25 with `yungsapi:none`; desert temple −24 to −4. Only the top shows ([YUNG-GANG](https://github.com/YUNG-GANG)) |
| **Legs by marker processor** | YUNG Witch Huts, Better Mineshafts, RS, MSL, BNF | A marker block becomes a log, then logs go down through air or fluid to ground, in the current chunk only; the huts use no adaptation. Better Mineshafts caps legs at 20 |
| **Adaptation by shape** | All of the above | `none` for stilted or buried, `beard_thin` for small checked footprints, `beard_box` for pits ("still ugly if it spawns on a high hill", [CTOV #338](https://github.com/ChoiceTheorem/ChoiceTheorem-s-overhauled-village/issues/338)) |
| **Rigid buildings, terrain-matching roads, fallback** | Vanilla, CTOV | CTOV plains: 19 rigid houses, 7 terrain-matching roads, a `deco` pool if a house won't fit; size 6, reach 80 |
| **Water processor on roads** | CTOV, vanilla | `lithostitched:condition`: cobblestone becomes oak planks where the world block is water |
| **Feature suppression by tag** | YUNG's API, RS, MSL, Integrated API | Vines, lakes, bamboo, geodes, basalt, snow layers cancelled in tagged structures |

The counterexample is When Dungeons Arise: fixed start heights, no checks, often no adaptation, and temples floating on mountainsides ([WDA #4](https://github.com/Aureljz/WhenDungeonsArise--Forge/issues/4)). CTOV's jungle tree village, the nearest thing to a treehouse village, is all rigid and slices terrain with Terralith ([CTOV #357](https://github.com/ChoiceTheorem/ChoiceTheorem-s-overhauled-village/issues/357)).

### Shared design rules

Each backed by two or more mods: (1) check the whole footprint first; (2) sample corners and centre, place at the average; (3) make the ground part of the piece; (4) legs by marker processor, current chunk only, capped over caves; (5) adaptation per piece shape; (6) rigid buildings on terrain-matching paths; (7) fix water crossings with a processor; (8) suppress harmful features by tag; (9) keep structures apart; (10) keep pieces small (size 6-8, reach about 80), each child fully inside or outside its parent ([StructureTutorialMod](https://github.com/TelepathicGrunt/StructureTutorialMod)). RS and YUNG are the sources others copy.

## 3. Trees and features

**Write radius.** A feature may write only into its own chunk and the 8 around it (`blockStateWriteRadius(1)`), so its guaranteed reach is 16 blocks. Dynamic Trees clamps disc radius to 2-8 and grows only discs centred in the chunk (`BiomeRadiusCoordinator`, `DynamicTreeFeature`), so its trees fit; giant modded trees DT doesn't replace might not (a log grep after a Chunky run would name them).

**Two kinds of tree jank.** In a structure's own chunks, trees (step 9) follow the structure (step 4), but neighbours decorate in no fixed order (even less predictable under C2ME):
- **Neighbour first:** its tree writes into the structure's chunk, then the slice's template air erases it. Sliced trunks, floating canopies.
- **Neighbour after:** logs stop at solid blocks, but leaves fill every reachable air block: rooms, under decks, doorways.

Vanilla trees write only into air or `#minecraft:replaceable_by_trees` (which includes leaves and water), and their placement needs dirt that keeps a sapling alive, so they can't root on roofs, planks or `dirt_path` but do root in gaps and reach in with leaves. **No vanilla 1.21.1 feature checks for structures.** Mojang's tickets for leaves in village houses ([MC-202198](https://mojira.dev/MC-202198)) and decorations inside structures ([MC-140727](https://mojira.dev/MC-140727), 29 duplicates) are still open.

### Dynamic Trees 1.7.2

From `dynamictrees-neoforge-1.21.1-1.7.2.jar`:
- **Two placed features** in vegetal decoration (`AddDynamicTreesBiomeModifier`): `dynamictrees:dynamic_tree`, which grows the forest, and `dynamictrees:cave_rooted_tree`. `dynamic_tree` has an **empty placement list** and is in every biome. It runs once per chunk at the chunk's minimum corner, at the bottom of the world. Ground comes from `WORLD_SURFACE` (counts planks), so discs under decks fail on soil.
- **Branches overwrite** `#minecraft:logs`, any block holding fluid and leaves; **leaves overwrite** `#minecraft:leaves` (`JoCode.isFreeToSetBlock`). Vanilla trees can't replace logs, so DT is harsher on a treehouse of spruce logs with a persistent-leaf crown, and on any log-built or waterlogged structure near DT forest.
- **No structure check.** The maintainers' issue on structures leaving floating tree parts ([DT #493](https://github.com/DynamicTreesTeam/DynamicTrees/issues/493)) has no fix in 1.7.2.
- Extras: `dynamictrees:tree_pool_element` (fields inferred: `species`, `offset`) plants a DT sapling from a jigsaw; `debug = true` marks each tree attempt with a coloured concrete circle.

### Fixes without Java

| Fix | How | Risk / status |
|---|---|---|
| **Filter DT near structures** | Override DT's `dynamic_tree.json` with `not lithostitched:in_structure` (section 6) | Runs in every chunk; each test reads up to 16 chunks via `ServerLevel.getChunk` from a worldgen thread, stalls possible under C2ME. Untested; KubeJS override of DT's file untested |
| **`structure_void` instead of air** | Void wherever pieces need no clearance | Keeps neighbours' canopies whole, inside the box too. Untested |
| **Rule: air to void over logs and leaves** | `minecraft:rule` with a `location_predicate`, then `block_ignore` | Trees stay inside the piece. Untested idea |
| **YUNG vine tag** | `#yungsapi:remove_vines_feature_in` | Vines only; no tree tag exists |
| **Move to `top_layer_modification`** | Placed after same-chunk plants | Slices trees at box faces. Not recommended |

Biome modifiers remove a feature from a whole biome, not around a structure ([NeoForge docs](https://docs.neoforged.net/docs/1.21.1/worldgen/biomemodifier/)), and no 1.21.1 NeoForge mod that keeps trees out of structures was found. Trees cut after reloads are a separate, disputed bug: Mojira marks it resolved without a fix version ([MC-224729](https://mojira.dev/MC-224729)); ChunkTreeFix (beta) says it persists on NeoForge 1.21.1 ([CurseForge](https://www.curseforge.com/minecraft/mc-mods/chunktreefix)).

## 4. What players nitpick

Reddit couldn't be read, so "how common" is GitHub issue counts and reactions and Mojira duplicates.

| Complaint | How common | Cause | Fix |
|---|---|---|---|
| Floating, off cliffs, slicing slopes | Top complaint: [MC-140383](https://mojira.dev/MC-140383) 18 duplicates since 2018; every mod tracker; [Tectonic #217](https://github.com/Apollounknowndev/tectonic/issues/217) open since 2024 | One start height, short beard; missing checks (only 56 of 130 MVS structures had them, [MVS #92](https://github.com/Moog-s-Mods/MoogsVoyagerStructures/issues/92)) | Checks, legs, buried anchors |
| On water, paths on rivers | [MC-214795](https://mojira.dev/MC-214795), [MC-200492](https://mojira.dev/MC-200492), open for years | `WORLD_SURFACE_WG` counts water | Water rule, biome check |
| Dirt blobs, shelves | Few, but [Better Villages #131](https://github.com/jtorleon-studios-team/better-villages/issues/131) ran 13 comments | Fill under overhangs | Carve-only or `none` plus legs |
| Plants, leaves inside | [MC-140727](https://mojira.dev/MC-140727) 29 duplicates; 78 DT issues mention structures | Generation order, void | Filter, air where needed, tags |
| Flooding | [CTOV #238](https://github.com/ChoiceTheorem/ChoiceTheorem-s-overhauled-village/issues/238), [YUNG BM #91](https://github.com/YUNG-GANG/YUNGs-Better-Mineshafts/issues/91) | Waterlogging, aquifers | `ignore_waterlogging`, `solidify` |
| Clusters at spawn, touching | [Structurify #85](https://github.com/Faboslav/structurify/issues/85), [#77](https://github.com/Faboslav/structurify/issues/77) | Duplicate salts, all sets try 0,0 | Unique salts, min distance, padding |
| Lag from broken pools | [CTOV #239](https://github.com/ChoiceTheorem/ChoiceTheorem-s-overhauled-village/issues/239), CTOV's most discussed (26 comments) | Jigsaws targeting missing pools | `minecraft:empty` dead ends |
| Loot creep | [CTOV #253](https://github.com/ChoiceTheorem/ChoiceTheorem-s-overhauled-village/issues/253), [WDA #10](https://github.com/Aureljz/WhenDungeonsArise--Forge/issues/10) | Generous tables | Own tables |
| `/locate`, maps hang | [MC-269520](https://mojira.dev/MC-269520) 9 duplicates; [Structurify #31](https://github.com/Faboslav/structurify/issues/31) | Searching for disabled structures | Structurify blocks it; test |
| Stall with C2ME | One report, [C2ME #609](https://github.com/RelativityMC/C2ME-fabric/issues/609) | Structurify checks behind a lock | spark during `/locate` |

Praise goes to structures that match terrain and biome, familiar ideas with a twist, rarity worth the trip, payoffs that lead on, landmarks seen from afar and small storytelling inside ([CurseForge blog](https://blog.curseforge.com/top-minecraft-exploration-mods/)): good design targets for fae sites.

## 5. Mods and tools for 1.21.1 NeoForge

### Structurify 2.0.43 (installed)

Its checks hook vanilla `Structure.generate` (`StructureMixin`), so they cover every structure type, YUNG's and Lithostitched's included ([source](https://github.com/Faboslav/structurify), `master` is 2.0.43). Order: overlap, biome, flatness. **An exception in a check counts as a pass.**

**What the pack sets** (`minecraft/config/structurify.json`): `prevent_structure_overlap: true` with padding 0, and 16 structures disabled (vanilla, BWG and Beautify villages or houses, Supplementaries' road sign). **No flatness, biome or distance check is on anywhere**, and no structure set is changed.

| Key | Default | What it does |
|---|---|---|
| `enable_flatness_check`, `flatness_check_mode` | off, `auto` | Auto limit = clamp(round(√area × 0.35), 3, 32) over the main pieces' area (one 20x20 piece: 7) |
| `flatness_check_max_height_difference` | 21 | Manual limit, highest minus lowest sample on `OCEAN_FLOOR_WG` |
| `flatness_check_allow_non_solid_blocks` | false | Fails once water columns reach max(1, ⌊n × 0.33 × min(1, n/100)^0.33⌋): 1 of 10 samples, 13 of 50, 33 of 100 |
| `enable_biome_check`, `biome_check_mode` | off, `blacklist` | `strict`: every sample in the structure's biome list; `blacklist`: none in rivers or oceans by default |
| `overlap_padding` (with its override flag) | 2 chunks | Gap around this structure |
| `step`, `terrain_adaptation`, jigsaw overrides | own | Retune any structure; `size` capped at 20 |
| `structure_sets[]`: `placement_attempts`, `salt`, `spacing`, `separation` | 1 attempt | Up to 9 retries in the same region; warns on duplicate salts |

Sampling takes 5 points (corners and centre) from each piece wider than 2 blocks: **not a grid**, so a narrow river can slip between samples, and biomes are read at **one Y**. For a big village the water allowance grows with sample count, so the strict biome check is the better river guard (inference). Heightmaps also differ from final blocks because of carvers ([#95](https://github.com/Faboslav/structurify/issues/95)). `/structurify debug enable` with `debug_mode flatness|biome|overlap` draws every sample's result in the world.

### Lithostitched 1.8.1 (installed): the unused structure side

The pack uses Lithostitched only for biome injectors and density functions. From `LithostitchedBuiltInRegistries` and the [wiki](https://github.com/Apollounknowndev/lithostitched/wiki) (which also covers newer versions):

| Feature | What it gives |
|---|---|
| `set_structure_spawn_condition`, `delegating` structure | A spawn condition on any structure, other mods' included, as data |
| Conditions `grid`, `height_filter`, `in_biome`, `sample_density` | A true grid check (wiki example: no `#minecraft:is_river` within 80 at spacing 16), heightmap-relative Y ranges, noise-level flatness |
| `lithostitched:jigsaw` | `start_projection` `floor`/`ceiling` for caves, split horizontal and vertical reach, `fixed_rotation` |
| `delegating` pool element | `max_count`, `allowed_depth`, per-piece `condition` and `override_terrain_adaptation` (open bugs [#102](https://github.com/Apollounknowndev/lithostitched/issues/102) and [#138](https://github.com/Apollounknowndev/lithostitched/issues/138), which its author thinks "likely persists") |
| Processors `condition`, `discard_input`, `block_swap`, `apply_random`; `matching_biomes` | Keep the world's block, per-biome palettes, random variants |
| `in_structure` predicate, `structure_template` feature | Feature filters near structures; one NBT placed as a feature |

Cautions: `JigsawStructureMixin` appears to route vanilla jigsaw structures through Lithostitched's generator (scope unconfirmed), and both YUNG's API and Lithostitched hook the Beardifier.

### YUNG's API 5.1.9 (installed)

The village already uses `yungsapi:yung_jigsaw`. `enhanced_terrain_adaptation` replaces vanilla's (never both; then reach + kernel_size/2 ≤ 128) and can be set **per piece** (`YungJigsawStructure`, `CustomAdaptation`, `EnhancedBeardifierHelper`; undocumented, all from bytecode):
- Types: `yungsapi:none`, `carved_top_no_beard_small` (kernel 12, distance 6, carve only), `_large` (24, 16), and `yungsapi:custom` with `kernel_size`, `kernel_distance`, `top`/`bottom` (`carve`, `bury`, `none`), `bottom_offset`, `padding`, `aquifer_override`.
- `top: carve` clears the piece's whole height plus a margin; a larger `kernel_distance` gives softer slopes (one block above ground, the small preset is nearly gone 3-4 blocks out, the large about 6, computed). `aquifer_override: solidify` turns fluid in carved space into stone.
- Also: feature tags `remove_vines_feature_in` (and basalt, delta, magma), piece conditions (`altitude`, `depth`, `piece_in_range`), `enhanced_exclusion_zone`.
- YUNG's API has **no processors**, but Better Nether Fortresses has `betterfortresses:pillar_processor` (`target_block`, `target_block_output`, `pillar_states`, `direction`, `pillar_length`): it swaps a marker block, then writes pillar blocks down through air and fluid to the first other block, in the current chunk only. No use of `direction` or `pillar_length` was seen in its loop.

Unconfirmed: vanilla `beard_thin` plus per-piece YUNG settings probably add up.

### Candidates

Newest NeoForge 1.21.1 builds on 2026-11-24:

| Mod | Version (date) | Side | What it does | Fit |
|---|---|---|---|---|
| [Huge Structure Blocks](https://modrinth.com/mod/huge-structure-blocks) | 1.1.6 (2025-10-04) | Both | Structure blocks to 512 (vanilla's 48 limits the custom-structures plan); also lifts jigsaw depth and 128 limits | **High** for Structure Dev; clash with YUNG or Structurify range checks unknown |
| [Structure Expansion](https://modrinth.com/mod/structure-expansion) | 88.0.1 (2025-07-10) | Both | Structure blocks to 256, `/structure clean` | Medium, conservative |
| [Command Structures](https://modrinth.com/mod/commandstructures) | 4.4.2 (2025-04-16) | Server | `/spawnstructure` from a pool, `/spawnpieces` lays out a pool | **High** for testing; YUNG elements unconfirmed |
| [Structure Layout Optimizer](https://modrinth.com/mod/structure-layout-optimizer) | 1.0.13 (2026-11-14) | Server | Faster jigsaw and big-NBT placement | Medium-high; needs Resourceful Config (installed) |
| [WorldEdit](https://modrinth.com/mod/worldedit) | 7.3.8 (2024-10-21) | Server | Building tools | High; line frozen |
| [Structure Voidable](https://modrinth.com/mod/structurevoidable) | 1.0.4 (2026-11-12) | Client | Shows structure voids | Medium once pieces use void |
| [Moog's Structure Lib](https://modrinth.com/mod/moogs-structure-lib) | 3.4.2 (2026-10-03) | Server | RS-style checks, pillar processor | Medium: a third jigsaw engine |
| [Improved Village Placement](https://modrinth.com/mod/improved-village-placement), Integrated API, Sparse Structures, No Structure Overlap | | | Village flatness, engines, spread | Low: villages are off, or redundant with Structurify |

Installed and useful for spread tests: Chunky 1.4.23 and World Preview 1.3.1 (`sampleStructures: false` now). **Not on NeoForge 1.21.1:** Structure Gel API, Axiom ([Connector #2190](https://github.com/Sinytra/Connector/issues/2190)), FastAsyncWorldEdit, Bounding Box Outline Reloaded.

## 6. What this means for the fae treehouse village (B-047)

**Where it stands** (`minecraft/kubejs/data/faetouched/worldgen/structure/fae_treehouse_village.json`, `structures/fae_treehouse_village/spec.json`): `yungsapi:yung_jigsaw` in `#minecraft:is_forest`, `surface_structures`, `beard_thin`, size 8, `start_height` 0, reach 80, `WORLD_SURFACE_WG`, `minecraft:empty` processors, no structure set yet. Rigid trunks, decks, houses, bridges, landings and ladders hang from one sample at the 13x13 tree base's centre; paths and the hut follow the ground.

**Predicted problems** (from the mechanics), to compare with the author's B-047 list:
- **Slopes:** on a 1:1 slope the base's corners sit about 6 blocks off the sample. Landing doors and ladder feet sit at the base's height, hanging in air downhill and facing dirt uphill; the hut floats or buries. Paths snap to local ground, leaving steps at doors.
- **Mounds under decks** where a hill comes within about 6 blocks; tunnels where it passes through a box.
- **Water:** a start on a river sits on a dirt island; paths on water stay dirt strips; stairs get waterlogged.
- **Forest:** neighbours' leaves in rooms, sliced canopies, DT branches replacing trunk logs.

**Changes, cheapest first. All untested.**

1. **Structurify gates** (config only): a manual flatness check with non-solid blocks disallowed, and a `strict` biome check (rivers aren't in `#minecraft:is_forest`; whether every modded forest is wasn't checked). Samples span the whole village, so a low limit (4-6 was suggested) makes it rare: start nearer 6-8 and tune with the overlay. With the structure set: `placement_attempts` 3-9, a unique salt, padding 1-2, a minimum distance from 0,0.
2. **Water rule** on paths and the hut, copying `street_plains`: `minecraft:dirt_path` at water becomes planks or a fae bridge block, dirt at water becomes water; plus `liquid_settings: ignore_waterlogging` and `#yungsapi:remove_vines_feature_in`. Expect gaps (pre-gravity reads), so the biome check stays the main guard.
3. **Air only where needed:** the author saves `structure_void` under high decks and around the crown, air in rooms and 2-3 blocks above walkways.
4. **YUNG adaptation:** remove `terrain_adaptation`; set something like `{"type":"yungsapi:custom","kernel_size":16,"kernel_distance":8,"top":"carve","bottom":"bury","aquifer_override":{"type":"yungsapi:solidify"}}` (illustrative); put `{"type":"yungsapi:none"}` on every elevated element; keep the kernel or `carved_top_no_beard_small` on ground pieces. `tools/structure-dev.js wire` must learn to emit per-element adaptation and processor lists. Safer than Lithostitched's buggy per-piece override.
5. **Legs:** `betterfortresses:pillar_processor` with a marker block (a confirmed ID the pieces never use) under landing posts, ladder feet and roots. Legs reach ground through water, but stop at leaves, may run down caves (no cap seen) and make BNF a dependency. (One set of notes assumed legs need Java or a new library; BNF's processor avoids both, if it behaves as read.) Or drop the landings' ground doors and give ladders pillar feet.
6. **Sink and root:** `start_height` −1 or −2 with roots below the floor, surrounded by void.
7. **Clear DT around it** (path to try: `minecraft/kubejs/data/dynamictrees/worldgen/placed_feature/dynamic_tree.json`):

   ```json
   {"feature":"dynamictrees:dynamic_tree","placement":[{"type":"minecraft:block_predicate_filter","predicate":{"type":"minecraft:not","predicate":{"type":"lithostitched:in_structure","structure":"faetouched:fae_treehouse_village","search_range":{"horizontal":24,"vertical":384}}}}]}
   ```

   The test point is the chunk's corner at the world's bottom, so `vertical` 384 covers the overworld and `horizontal` 24 adds at least 8 blocks around the chunk, enough for canopies of radius 8. The clearing is chunk-shaped. Add no `heightmap` modifier (DT reads the origin's Y). This covers only `dynamic_tree`; `cave_rooted_tree` would need the same filter if its trees show up near the village (not read further). Measure pregeneration with spark first.
8. **Own trees** around the clearing edge: author-built near buildings, DT saplings further out.

**Test plan:** `/place` on a slope, by a river and in dense BOP or Terralith forest with DT `debug = true`; once a set exists, natural copies too (`/place` builds into finished chunks, so it doesn't reproduce generation order). Then Chunky, a log grep for "Detected setBlock in a far chunk" and "Couldn't find template pool", spark, and Structurify's overlay. A placement failing for no visible reason may be Structurify checking `/place` (unconfirmed).

## 7. Other finds for the pack

- YUNG's feature tags work on any structure (vines in jungle structures, basalt in Nether ones), and `set_structure_spawn_condition` can keep BWG or Regions Unexplored structures off rivers and slopes, as data in git.
- `lithostitched:structure_template` places single-NBT fairy rings or shrines as features, and a positive `in_structure` filter can scatter fae flowers near fae sites (features get no `/locate`, checks or overlap). Relevant to `knowledge/proposals/fae-places.md`.
- Give every pack structure set a unique salt and a minimum distance from 0,0 from day one.
- With villages off, test a map or Explorer's Compass Enhance search for a disabled village on a server; that case once hung servers.
- Save pack NBT from 1.21.1: ModernFix's upgrade cache is off on 1.21 ([ModernFix wiki](https://github.com/embeddedt/ModernFix/wiki/Outdated-Structures)). Write the pack's own loot tables ([rebalanced-loot](https://github.com/Apollounknowndev/rebalanced-loot) is a reference).
- Ideas: Integrated API's `ceiling_structure` and `biome_facing_structure` ([README](https://github.com/craisinlord/IntegratedAPI/blob/master/README.md)); road mods such as RoadArchitect ([Modrinth](https://api.modrinth.com/v2/project/dLRvLyY3)); Folkhold's stilt village notes ([#100](https://github.com/Nicolas-s-minecraft-mods/Folkhold/issues/100)). The [B-025 inventory](2026-11-22-structures.md) lists what still generates.

## 8. Untested and open

**Needs a game test or a profile:** everything in section 6; the computed beard numbers and how many blocks they flip; whether vanilla and YUNG per-piece beards stack; whether KubeJS data overrides DT's placed feature, and what `in_structure` costs under C2ME; whether Structurify checks `/place` and the KubeJS-defined YUNG structure (the source says it hooks all structures); pre- or post-gravity reads in rule processors; BNF's `direction` and `pillar_length`; DT growth into structures after worldgen; Lithostitched's per-piece adaptation bugs and whether it reroutes vanilla jigsaws; whether MC-224729 persists on 1.21.1.

**Settled after the report (B-055, 2026-11-24):** Lithostitched's `JigsawStructureMixin` always reroutes vanilla `minecraft:jigsaw` structures through its own generator, with no config switch (`javap -v`); Command Structures' `/spawnstructure` places through vanilla's `JigsawPlacement`, with no structure start, beard or checks, so it is no test of a YUNG structure; Huge Structure Blocks raises the structure block to 512 and lifts vanilla's jigsaw limits but not YUNG's. Details in [Structure placement](../../knowledge/apis/structure-placement.md) and the three Mod concepts.

**Gaps:** the structure JSON of Better Villages, Hearthstead and other closed-source mods wasn't read (their jars need downloading, which needs the author's approval); non-DT modded tree sizes weren't measured; KubeJS 7 custom processors weren't researched.

### Problems during the research

- Reddit couldn't be read (WebSearch refused the domain filter, WebFetch refused `old.reddit.com`); frequency comes from GitHub and Mojira counts instead.
- `feedback.minecraft.net` returned 403 and `bugs-legacy.mojang.com` refused connections (cause unknown, not retried), so tickets seen only as snippets (MC-260561, MC-243637) aren't relied on.
- YUNG's API has no documentation for `enhanced_terrain_adaptation`; everything comes from bytecode. Dungeons and Taverns was read from a third-party copy at pack format 32.

## Sources

Jar sources are named by class. Vanilla classes are in Prism's `libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar`, vanilla data in `libraries/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar`, mod jars in `minecraft/mods/`.

- **Installed jars:** YUNG's API 5.1.9, Lithostitched 1.8.1, Structurify 2.0.43, Dynamic Trees 1.7.2, YUNG's Better Nether Fortresses 3.1.5 (classes named in the text).
- **Vanilla 1.21.1:** `Beardifier`, `NoiseChunk`, `JigsawPlacement`, `ChunkPyramid`, `ChunkGenerator`, `WorldGenRegion`, `StructureTemplate`, `SinglePoolElement`, `TreeFeature`; data `worldgen/structure/*.json`, `processor_list/street_plains.json`.
- **Pack files:** configs, worldgen data and logs named in the text.
- **GitHub source and issues:** Structurify, Lithostitched (wiki), Repurposed Structures, YUNG-GANG, CTOV, Moog's mods, Integrated API, Better Villages, Dynamic Trees (linked inline).
- **Docs, trackers, mod pages:** [mojira.dev](https://mojira.dev/MC-140727), [Minecraft Wiki](https://minecraft.wiki/w/Structure/JSON_format), [NeoForge docs](https://docs.neoforged.net/docs/1.21.1/worldgen/biomemodifier/); Modrinth and CurseForge pages for every mod named.
