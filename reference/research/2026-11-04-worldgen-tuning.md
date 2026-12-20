# How far worldgen can be tuned: research notes for B-030 (2026-11-04)

Working notes behind [the proposal](../../knowledge/proposals/worldgen-tuning.md). Part 1 is what was read directly from the installed jars, the test world and the Tectonic and Terralith jars. Parts 2 and 3 are the two web surveys as written by the researchers, each claim marked CONFIRMED or UNCONFIRMED; where part 1 settles something they left open, part 1 wins (listed below). Nothing here was run in game: no terrain, biome or structure setting was changed. B-028 installed Terralith 2.6.2, Terralith: No Structures 1.1 and Dynamic Trees - Terralith 1.3.0 while this was being written, so "not installed" below means at the time of reading.

## Corrections to parts 2 and 3

| Their open point | Settled by |
|---|---|
| Does the BetterX overworld use `minecraft:overworld` noise settings? | Yes. `saves/New World (7)/level.dat`, a BetterX world: overworld generator `minecraft:noise`, settings `minecraft:overworld`, biome source `lithostitched:injector`. Only the Nether and End use `wover:betterx`, and the End's biome source is `wover:end_biome_source`. So overwriting those vanilla files does reach this pack's overworld |
| Does `kubejs/data` load worldgen registries? | Yes. Decision 0012's test: 59 injections from there, and the pack's ores load from the same folder as `placed_feature` and `neoforge/biome_modifier` |
| `set_pool_aliases` or `add_pool_aliases`? | `set_pool_aliases`: registered in `LithostitchedBuiltInRegistries`, and used by the jar's own `set_trial_chambers_pool_aliases.json` |
| Is `set_tree_decorators` real? | Yes: registered, with fields `features`, `decorators`, `append` |

## Part 1: read from the jars

### The overworld as it stands

From `level.dat` of `New World (7)` and the vanilla 1.21.1 client jar:

- `noise_settings/overworld.json`: sea level 63, min Y -64, height 384, ore veins on, aquifers on.
- The noise router's `continents`, `erosion`, `ridges` and `depth` point at registered functions (`minecraft:overworld/continents` and so on). `temperature` and `vegetation` are inline `minecraft:shifted_noise` with `xz_scale` 0.25.
- A scan of every jar in `minecraft/mods`: **no installed mod ships a `noise_settings` for the overworld** (Amplified Nether, Twilight Forest and WorldWeaver ship others). The shape of the land is still vanilla's, with Underground Rivers' four wraps on top.

Who edits worldgen by data today (counts of files in each jar):

| Mod | Route |
|---|---|
| Regions Unexplored 0.6.3 | 37 Lithostitched modifiers: `add_features` 30, `remove_features` 4, `add_processor_list_processors` 2, `add_surface_rule` 1 |
| Underground Rivers 1.0.3 | 5 modifiers: four `wrap_noise_router` (`final_density`, `barrier`, `fluid_level_floodedness`, `vegetation`) and `add_features`; 12 density functions. Priority 2000. `latest.log` shows all five applied |
| YUNG's Better Caves 3.1.6 | `neoforge:remove_carvers` for `minecraft:cave` and `minecraft:cave_extra_underground`, `neoforge:add_carvers` for two of its own, on `#minecraft:is_overworld` |
| Stony Cliffs 1.1.2, Streams Reflowing 2.15.2 | Features added by biome modifier: they react to the terrain, so a terrain change changes what they do |
| Climate Rivers 21.1.3 | Mixin into `OverworldBiomeBuilder`, three river biomes |
| TerraBlenderFix 0.0.1 | Mixins into surface rule evaluation |
| CreeperOverhaul, Enderman Overhaul, Farmer's Delight, Supplementaries and others | Plain `neoforge/biome_modifier` files for spawns and features |
| BWG, BetterEnd, BetterNether, Twilight Forest, Mowzie's, Beautify, Hearths, Supplementaries | `structure_set` files |

### Lithostitched 1.8.1: what the jar registers

From `LithostitchedBuiltInRegistries`, with fields read from each class:

**Worldgen modifiers** (`data/<ns>/lithostitched/worldgen_modifier/`): `add_biome_spawns`, `add_features`, `add_processor_list_processors`, `add_spawn_costs`, `add_structure_set_entries`, `add_structure_templates`, `add_surface_rule`, `add_template_pool_elements`, `no_op`, `remove_biome_spawns`, `remove_features`, `remove_structure_set_entries`, `replace_climate`, `replace_effects`, `set_pool_aliases`, `set_pool_element_processors`, `set_structure_spawn_condition`, `set_tree_decorators`, `stack_feature`, `wrap_density_function`, `wrap_noise_router`.

| Modifier | Fields |
|---|---|
| `wrap_density_function` | `target_function`, `wrapper_function` |
| `wrap_noise_router` | `dimension`, `target`, `wrapper_function` |
| `add_surface_rule` | `levels`, `surface_rule`, `injection_type` |
| `replace_climate` | `biomes`, `climate` |
| `replace_effects` | `biomes`, `effects` |
| `add_structure_set_entries` | `structure_sets`, `entries` |
| `remove_structure_set_entries` | `structure_sets`, `structures` |
| `set_structure_spawn_condition` | `structures`, `spawn_condition`, `append` |
| `stack_feature` | `base_features`, `stacked_feature`, `placement_type` |
| `set_tree_decorators` | `features`, `decorators`, `append` |

**Biome targets:** `any`, `holder_set`, `regex`, `biome/climate`, `biome/has_feature`. A modifier can aim at "every biome with this feature" or "every biome in this temperature range" (fields of the two `biome/` targets not read).

**Biome injectors** (`data/<ns>/lithostitched/biome_injector/`): `add_points` (`points`), `dispatch_alternate_layout` (`parameters`, `points`), `force_placement` (`biome`, `parameters`), `replace_fully`, `replace_partially` (`targets`, `replacement`, `parameters`). `parameters` is a `ParameterMap`: climate ranges, **any density function with a min and max**, and a `region`. So a biome can be placed by a condition that has nothing to do with climate. Only `replace_fully` has been tested in this pack.

**Regions** (`data/<ns>/lithostitched/region/`): `dimension`, `biomes`, `weight`. The jar ships one per dimension at weight 100. `lithostitched:region/overworld` is a cellular noise at frequency 0.002, so cells of roughly 500 blocks. `getRegionLine` adds a line to the debug screen.

**Density functions:** `axis`, `ceil`, `cos`, `fast_noise`, `floor`, `mix`, `select`, `shift`, `sin`, `sqrt`, with fast noise configs `cellular`, `perlin`, `simplex`.

**Surface rules:** rules `bandlands`, `reference`, `transient_merged`; conditions `all_of`, `any_of`, `biome`, `slope`, `sample_density`. `bandlands` is a configurable version of the badlands terracotta stripes.

**Features:** `composite`, `dungeon`, `large_dripstone`, `ore`, `placed`, `select`, `structure_template`, `weighted_selector`, `well`, `vines`; tree parts `branched_mega_pine`, `branched_jungle`, `large_mangrove`.

**Placement:** modifiers `condition`, `noise_slope`, `offset`; conditions `all_of`, `any_of`, `grid`, `height_filter`, `in_biome`, `multiple_of`, `not`, `offset`, `sample_density`, `sample_noise_router`, `true`.

**Structures:** types `delegating`, `jigsaw`; pool elements `delegating`, `guaranteed`, `limited`, `feature`; processors `apply_random`, `block_swap`, `reference`, `condition`, `discard_input`, `schedule_tick`, `set_block`.

**Load conditions:** `all_of`, `any_of`, `loader`, `mod_loaded`, `not`, `pack_format`, `true`: a file can apply only when a mod is present.

### Two things the router's structure implies (read, not tested)

The router's `continents` field and the terrain both start from `minecraft:overworld/continents`, but the terrain reaches it through the registered function, not through the router field. So:

- `wrap_density_function` on `minecraft:overworld/continents` should move land and biomes together.
- `wrap_noise_router` on target `continents` should move only what the biome source reads: biomes shift, terrain stays. That is a placement tool, not a terrain tool.

`temperature` and `vegetation` feed the biome source only, at `xz_scale` 0.25. A lower scale should mean wider climate patches, so bigger biomes, with no terrain change. `wrapped_marker` keeps the old function inside the wrapper; Underground Rivers' `wrap_final_density.json` is the pack's working example of the pattern. `rereference_noise_settings` is Lithostitched's own step to relink noise settings after wrapping.

### Tectonic 3.0.28 and Terralith 2.6.2 (jars read; neither installed at the time)

- **Both overwrite** `noise_settings/overworld.json` and the router's density functions. Whichever loads last wins, except that Tectonic ships a `terratonic` overlay that switches on when Terralith is present.
- **Tectonic** also overwrites `minecraft:overworld/temperature` and `vegetation`, so biome shares will change even with every biome left as it is. Its mixin on `NoiseBasedChunkGenerator` applies when the settings key's path is `overworld`, which matches this pack's overworld.
- **Terralith's parameter list** is 970 KB: `{"preset": "minecraft:overworld", "lithostitched:migration_biome": ..., "lithostitched:biomes": [...]}` with 1,713 points: 898 on `terralith:` biomes, 815 on `minecraft:`, 148 distinct biomes. It's a Lithostitched extension of the list, not a plain vanilla list. Decision 0012 found TerraBlender uses the datapack's list for the vanilla region alone; whether this extended form reaches that region, or the injector, or both, is **not known**. It decides how much of the world Terralith's biomes would cover: at the vanilla region's weight of 6, against 3 for YUNG's and 44 for BOP and BWG, the first case would be about a ninth of the regions.
- **Terralith's size:** 84 surface biome files and 11 cave ones, 173 structure files, about 1,400 worldgen files. Its `data/minecraft/dimension/overworld.json` applies only when Lithostitched is absent, so never here.
- **Terralith's own switches** are overlays controlled by a config: `disable.custom_structures`, `disable.skylands`, `disable.terrain_slabs`, `enable.vanilla_stone_gen`, `enable.recipe_changes`, `disable.intro_message`. `disable.skylands` works by `lithostitched:replace_fully` injectors onto `minecraft:deep_ocean`: the method decision 0012 uses.

### Structurify as installed

`minecraft/config/structurify.json`, unchanged since the project's first commit, disables 16 structures: the five vanilla villages, five Beautify botanist houses, `biomeswevegone:village/forgotten`, `red_rock`, `salem`, `skyris`, `swamp`, and `supplementaries:road_sign`. `prevent_structure_overlap` is on, and no structure has biome lists. `structure_sets` is empty. The file's `config_version` is 2.0.11; the jar is 2.0.43, and its classes still read `whitelisted_biomes` and `blacklisted_biomes`.

This bears on decision 0012, which counts vanilla villages as thinned and BWG's `village_red_rock` and `village_swamp` as lost: if Structurify's switches are working, they were never generating. `biomeswevegone:village/pumpkin_patch` is not in the file. No world was searched to check.

### Density function fields, for rare terrain zones (2026-11-05)

Read with `javap` from the 1.8.1 jar: `mix` takes `input`, `argument1`, `argument2`; `select` takes `input`, `selections`, `fallback`; `shift` takes `input`, `shift_x`, `shift_y`, `shift_z`; `cellular` takes `condition`, `grid_dimensions`, `jitter`, `return_type`, `salt`; `fast_noise` takes `config`, `xz_scale`, `y_scale`, `shift_x`, `shift_y`, `shift_z`. The fast noise library's cellular return types include `CellValue` and `Distance`. An injector's `ParameterMap` takes `parameters` and `region`. Terralith 2.6.2 overwrites `overworld/offset`, `factor` and `jaggedness`; whether Tectonic's chain still passes through them was not traced. None of this was run.

### Ore veins

`ore_veins_enabled` is true and `vein_toggle`, `vein_ridged` and `vein_gap` are router fields, so the deep iron and copper veins are noise, not features. [Materials](../../knowledge/systems/materials.md) records them as kept by the author's choice. Removing them later is a one-file `wrap_noise_router` job or a settings override. Tectonic overwrites these functions too and has an `ore_fix` overlay (what it fixes wasn't read).

## Part 2: terrain mods survey


Method: Modrinth API (project and /version filtered game_versions 1.21.1 + neoforge), GitHub API/raw (issues, trees), and the actual jars of Tectonic 3.0.28 and Terralith 2.6.2 and Continents 1.1.14 downloaded to ...\b030-terrain-tmp (sha512 matched Modrinth for Terralith and Tectonic) and unzipped. Installed pack jars (worldweaver, bclib, terrablenderfix) listed from minecraft/mods. All "CONFIRMED" = read in a primary source named alongside. Nothing in the repo was changed.

Pack facts seen in reference/modlist.csv: Feature Recycler 2.0.0 (neoforge, server), TerraBlenderFix 0.0.1, ModernFix 5.27.27 ARE ALREADY INSTALLED. Noisium, Tectonic, Terralith are not.

### Headline table (1.21.1 NeoForge)

| Mod | Latest 1.21.1 NeoForge build, date | Licence | Kind | Verdict |
|---|---|---|---|---|
| Tectonic | 3.0.28-neoforge-21.1, 2026-09-11 (3.0.32 exists only for 26.3) | MIT | mod (+datapack), needs Lithostitched + ApolLib (bundled) | Real terrain overhaul; overwrites minecraft:overworld noise settings; global config |
| Terralith | 2.6.2, 2026-06-09 | Modrinth: Stardust Labs License; jar toml says MIT (discrepancy) | mod (Lithostitched required); biomes + terrain | Overwrites minecraft:overworld noise_settings AND multi_noise parameter list; known feature-cycle crash with BWG |
| Continents | 1.1.14, 2026-07-08 | Stardust Labs License | datapack-in-jar (lowcodefml), no config | One density function file only |
| Lithosphere | 1.8.2+mod, 2026-08-28 | All Rights Reserved | mod | Replaces overworld noise settings; incompatible with Terralith/Tectonic-style packs |
| Larion | 4.3.0, 2025-03-17 | Apache-2.0 | mod | Stale; says incompatible with every density-function mod |
| Hydrological | 1.3.2, 2026-07-05 | MIT | mod (own biomes + terrain) | Beta, own continents, "don't use the continental mod" |
| WWOO | 2.6.7, 2026-05-28 (3.0.1 is 26.x only) | CC-BY-NC-ND-4.0 | mod, needs Cristel Lib | Biomes only, not terrain |
| Geophilic | 3.7, 2026-09-24 | All Rights Reserved | datapack-in-mod | Vanilla biome files only, not terrain |
| Big Globe | none | All Rights Reserved | Fabric only (latest 6.3.0, 26.1.x) | Not usable |
| Noisium | 2.3.0+mc1.21-1.21.1, 2024-08-21 (later builds only for 1.21.6) | LGPL-3.0 | perf mod | 1:1 vanilla parity claim; pairs with C2ME |
| Fast Noise | slug "fast-noise" 404 on Modrinth | n/a | n/a | Not a Modrinth project; Lithostitched has a fast_noise_config type in-house. Tectonic jar ships `lithostitched/fast_noise_config` (jungle_pillars overlay) |
| Chunky | 1.4.23, 2025-04-04 | GPL-3.0 | pregen | Fine (newest build tagged 1.21.1 neoforge) |
| spark | 1.10.124-neoforge-1.21.1, 2025-02-23 | GPL-3.0 | profiler | Fine (newer 1.10.187 not tagged 1.21.1; UNCONFIRMED whether it runs) |
| World Preview | original is fabric/forge/quilt (no neoforge). Ports: "World Preview NeoForged" 1.3.1 (2026-06-23, Apache-2.0); "World Preview (Unofficial Port)" 1.5.6 (2026-11-04, Apache-2.0); Genesis 2.1.2 (2026-10-30, own licence); Seed Viewer 1.0.0 (2026-07-06, MIT) | | previews | See below |
| Downhill Rivers | 1.0.0.3, 2026-07-02 | All Rights Reserved | Lithostitched river streams | tested by author with Tectonic 3.0.22 |
| CATTO | 0.1.4 beta, 2026-10-23 | MPL-2.0 | terrain overhaul, needs C2ME OpenCL | "Incompatible with other terrain mods" |
| Dynamic Trees - Terralith | 1.3.0, 2026-01-23 | MIT | needs Terralith + Dynamic Trees | Dynamic Trees is in the pack, so it applies if Terralith stays |
| Tectonic Mountains Add-On | 1.3.1, 2026-08-07 | MIT | needs Tectonic + Terralith + Lithostitched | optional |

Sources: https://api.modrinth.com/v2/project/<slug> and /version for each slug above (all fetched 2026-11-04). The Modrinth `updated` timestamps: Tectonic 2026-10-25, Terralith 2026-09-27, Continents 2026-09-28, Lithosphere 2026-08-28, Lithostitched 2026-10-14.

### Tectonic (most important)

Page: https://modrinth.com/mod/tectonic ; repo https://github.com/Apollounknowndev/tectonic (MIT per Modrinth and jar toml). Repo pushed 2026-09-21, 120 open issues.

CONFIRMED (jar tectonic-3.0.28-neoforge-21.1.jar, unzipped):
- Technique: it is a bundled datapack (`resourcepacks/tectonic/`) that OVERWRITES vanilla files: `data/minecraft/worldgen/noise_settings/overworld.json`, all `density_function/overworld/noise_router/*` (barrier, continents, depth, erosion, final_density, ridges, temperature, vegetation, vein_*...), plus `minecraft:overworld/temperature` and `vegetation`. The noise router points at those, so continents, erosion, ridges, temperature, vegetation (the climate parameters multi_noise biomes are chosen from), terrain height and caves (tectonic:cave/cheese, noodle) are all replaced.
- Lithostitched use is NARROW: a custom worldgen modifier `tectonic:set_height_limits` (target dimension_type minecraft:overworld + noise_settings minecraft:overworld) that mutates min_y/height when Increased Height is on (y640), plus Lithostitched modifiers for river lichen/lanterns/ice, removing islands and frozen ocean ice, and `fast_noise_config`. It does not use the biome injector or wrap_noise_router. Source: SetHeightLimitsModifier.java at https://github.com/Apollounknowndev/tectonic/blob/HEAD/src/common/main/java/dev/worldgen/tectonic/lithostitched/SetHeightLimitsModifier.java
- Mixins (tectonic.mixins.json): BiomeMixin, BlendingDataMixin, ChunkAccessMixin, ChunkDataMixin, DimensionTypeAccessor, HeightmapMixin, IOWorkerMixin, NoiseBasedChunkGeneratorMixin (replaces fluid picker only when the noise settings key path is `overworld`), NoiseSettingsAccessor, NoisesMixin, StructurePieceMixin, TemperatureModifierMixin, client WorldCreationUiStateMixin.
- Terralith: pack.mcmeta has a `neoforge:overlays` entry `overlay.terratonic` active when `neoforge:mod_loaded terralith`; that overlay carries its own `noise_settings/overworld.json`. So with Terralith loaded Tectonic swaps in its Terralith variant. Modrinth page says the same: "Tectonic has a special version with Terralith compatibility ... shipped in the mod version" and Terralith's page says "Terralith is fully compatible with the mod version of Tectonic". https://modrinth.com/mod/tectonic , https://modrinth.com/mod/terralith
- Biome mods: page says "compatible with mods that rely on Terrablender or Biolith ... Biomes O Plenty, Regions Unexplored, Nature's Spirit" and lists "BOP, RU, NS, BWG" in its heading. YUNG's/Climate Rivers not mentioned.
- World types: tag `tectonic:worldgen/world_preset/incompatible` = [minecraft:large_biomes, minecraft:amplified]. BetterX world type: not named anywhere in the jar.
- Config: single file `config/tectonic.json` (ApolLib config holder, path read from HEAD Tectonic.java; 1.21.1 backport "config file improvements" per 3.0.26 changelog), edited via a config screen (needs the mod on the client, opened from the mod menu) per the wiki https://github.com/Apollounknowndev/tectonic/wiki/Config . It is GLOBAL, not per world: issue #540 (open, 2026-10-17, 26.x-era) "Changing terrain height settings in the mod menu affects existing worlds" (y_min -128 to -64 deleted terrain below -64).
- Documented keys (wiki): general.mod_enabled, snow start offset; global terrain: vertical_scale, increased height (min_y/height limits), ultrasmooth; continents: ocean_offset ("Above -0.45 no deep oceans; above -0.2 no oceans"), continents_scale, erosion_scale (mountain range width), ridge_scale (rivers), underground_rivers, river_lanterns, flat_terrain_skew, rolling_hills, jungle_pillars; islands: enabled, noise_scale, noise_multiplier, noise_offset; oceans: ocean_depth, deep_ocean_depth (0 = sea level, -0.5 = 64 below), ocean_monument_offset, remove_frozen_ocean_ice; biomes: temperature/vegetation multiplier, scale, offset; caves: depth cutoff start/size, cheese/noodle/spaghetti enabled+additive, carvers_enabled, lava tunnels. Overlay config keys seen in pack.mcmeta: improved_jungle_pillars, no_carvers, ore_fix, ultrasmooth.
- Does it work on an existing world? New chunks use the new noise router; Tectonic stores a `tectonic:blending_version` in chunks and has BlendingData mixins to blend old and new chunks (HEAD Tectonic.java) . It is NOT a safe add to an existing explored world; and a datapack-time overwrite hits every world of the instance. UNCONFIRMED how clean the blend is.
- Dependencies: jar toml requires only minecraft [1.21,1.21.1] and `apollib >=1.1.6` (apollib-1.1.6 is jar-in-jar). The toml does NOT declare Lithostitched, though Modrinth lists lithostitched as required for 3.0.28 and the 3.0.22 changelog says "Lithostitched is now correctly marked as a dependency". Issue #534 (open, 2026-09-30) "Lithostitched dependency only declared for fabric, not for neoforge" -> maintainer "will fix"; #546 (open, 2026-11-01) "NeoForge dependencies missing". So Lithostitched must be installed by hand (it is).
- Performance: Terratonic changelog 3.0.14 states "Chunk generation speeds improved, although likely by less than base Tectonic's 30%". Contradicting reports: #395 (open, 2025-08-04, Tectonic v3 Forge 1.20.1 and Fabric 1.21.1 3.0.5) slow chunk gen, 1-4 FPS and ~10 minutes at world start, fixed for the reporters by v2.4.3; later comments up to 2025-12-23. #257 (open, 2024-12-02, v2.x, BCLib present) worldgen freeze at ~1000 blocks, reporter says adding C2ME stopped it. Lithostitched 1.8.0 changelog: "optimization to density function caching ... most noticeable when playing with heavy worldgen packs like Tectonic or Lithosphere" https://modrinth.com/mod/lithostitched/version/1.8.0-neoforge-21.1 (changelog via API).
- Changelog 3.0.28: only "Fixed crashing when opening the config presets screen." 3.0.26: config file improvements backported to 1.21.1, mountain jaggedness fix. 3.0.22: ore_fix config, Clifftree surface rule fix.

Tectonic issues relevant here (all github.com/Apollounknowndev/tectonic/issues/N):
- #448 (open) "v3 and up does not work with BetterX (i just use it for betternether)": reporter later found the cause was Road Architect; maintainer was skeptical. So NOT evidence of a BetterX conflict. CONFIRMED text, inconclusive.
- #516 (open, 2026-07-12) "Tectonic compatibility with Terralith leads to extremely small biomes (1.21.1)": biomes ~50 blocks wide when both run; no maintainer reply seen. Highly relevant. 1.21.1, version unspecified.
- #509 (open, 2026-06-25) [3.0.22+1.21.1+Neo] broken surface rule in Nature's Spirit red peaks at high altitude (TerraBlender-matched search hit).
- #415 (open) Alex's Caves magnetic/forlorn biomes do not generate: they need continentalness 0.6; fix is lower biome continentalness or raise Tectonic continentalness. Shows that biome mods whose points assume vanilla climate ranges can go missing: relevant to TerraBlender biomes of BOP/BWG/RU.
- #450 open suggestion: limit biome count per climate region (TerraBlender-related).
- #540 config affects existing worlds (above). #519 (open) deep-ocean depth setting leaves air pockets under roof (26.2). #300 (open) "tectonic installed but vanilla world gen" (needs mod enabled / Lithostitched).

### Terralith 2.6.2 (NeoForge 1.21.1)

Primary: Modrinth version 2.6.2 (2026-06-09) changelog + the jar. Repo https://github.com/Stardust-Labs-MC/Terralith has default branch 1.20, last push 2025-02-07 (source for 2.6.x NOT public: UNCONFIRMED how upstream builds it).
CONFIRMED from the jar Terralith_1.21.1_v2.6.2_Neoforge.jar:
- neoforge.mods.toml: required dependency lithostitched [1.7.7,) (listed twice), license = "MIT" (Modrinth says Stardust Labs License: discrepancy), mixins config is empty (no mixins). Java classes: only config (ConfigHandler/ConfigState/TerralithConfigScreen) and ConfigResourceCondition.
- Overwrites vanilla: `data/minecraft/worldgen/noise_settings/overworld.json` (size_vertical 1), `multi_noise_biome_source_parameter_list/overworld.json` (Terralith's biome placement table), density functions `overworld/erosion`, `base_erosion`, `effective_continentalness`, `factor`, `jaggedness`, `offset`, `sloped_cheese`, `temperature`, `vegetation`, `caves/entrances`, `caves/pillars` and the whole `noise_router/*` set, plus terralith:* helper functions (arches, cliffs, extra terrain). Also tags `c:is_*`.
- Changelog 2.6.2: "Now depends on Lithostitched"; compatible with Superflat, Single Biome, Large Biomes, Amplified; new world types Amplified + Large Biomes and "Oops! All Skylands"; config file toggles for intro message, recipe changes, custom structures, vanilla stone generation, Skylands, terrain slabs.
- Modrinth page notes (CONFIRMED text): "compatible with most biome-adding mods when using Terrablender or equivalent, but biome-adding datapacks are typically not compatible"; "You CANNOT remove Terralith from an existing world!"; "not recommended to add Terralith to an existing world"; mod and datapack versions differ since 2.6.0, do not swap.
- Behaviour in THIS pack (BetterX world type, BOP/BWG/RU TerraBlender regions, Lithostitched injector): UNCONFIRMED (not installed).
Known issues (CONFIRMED text, 1.21.1 NeoForge, same versions as the pack):
- Lithostitched #152 (closed 2026-11-04, today): "World generation fails with Terralith (2.6.2) and Oh The Biomes We've Gone (2.6.3)": NeoForge 21.1.265, Lithostitched 1.8.1, TerraBlender 4.1.0.8; hangs at 0% with `IllegalStateException: Feature order cycle found` involving minecraft:windswept_savanna, sunflower_plains, terralith:skylands_spring, biomeswevegone:coconino_meadow, sakura_grove. Lithostitched dev (Apollo): "known issue with Terralith, not Lithostitched ... install Feature Recycler to fix". Feature Recycler 2.0.0 NeoForge IS ALREADY in the pack; whether it covers this exact cycle in the BetterX world type is UNCONFIRMED. https://github.com/Apollounknowndev/lithostitched/issues/152
- Terralith #271 (open 2026-10-21) world stuck "preparing new world"; replies blame Lithosphere being present or another mod. Terralith #114 (closed 2024) feature order cycle with Terralith+Tectonic. Terralith #239/#234 closed 2026 (older versions): Terralith overwriting Darker Depths / Galosphere TerraBlender biomes. Not verified whether fixed in 2.6.2.
- WorldWeaver #18 (open, 2026-08-05): server crash in WoVer ChunkGeneratorHelper.rebuildFeaturesPerStep (NoSuchElementException), WW 21.0.24, NeoForge 21.1.242; the mod list in the report includes Terralith 2.6.2 and TerraBlender 4.1.0.8 (cause not established). WorldWeaver #12 (open, 2026-06-11, WW 21.0.21): crash when pressing Generate on the "custom" world type screen; mod list has Continents 1.1.13, Dynamic Trees Terralith, Lithostitched 1.7.9, Terralith 2.6.2.

### Continents 1.1.14

CONFIRMED (jar, https://modrinth.com/mod/continents): lowcodefml data-only jar, single payload `data/minecraft/worldgen/density_function/overworld/continents.json`. No mod config; configurable only by editing the datapack (DP Toolkit mentioned in the changelog). Page says "compatible with most worldgen datapacks, including Terralith", spawn is always on a medium continent (~1k blocks). Overlaps with Tectonic's own continents (Tectonic overwrites noise_router/continents; both replace the same vanilla file path, so only one wins: load order, UNCONFIRMED which). Hydrological page: "Don't use the continental mod". Do not combine with Tectonic (inference).

### Lithosphere 1.8.2+mod (All Rights Reserved, no public repo)

Page (https://modrinth.com/mod/lithosphere): continents/deep oceans, new mountains, karst, rivers/lakes, new caves, bigger temperature/humidity regions. CONFIRMED statements: "lithosphere changes the default noise_settings so worldgen datapacks that change the overworld will be incompatible"; others can be made compatible by pointing their noise_settings at Lithosphere's final_density; recommends C2ME and Noisium. Terralith #271 reply says it is "not compatible with Terralith" (hearsay, UNCONFIRMED). Lithostitched's changelog names Lithosphere as a heavy pack. Per-world/config details: not documented.

### Larion 4.3.0 (Apache-2.0, last 2025-03-17)

CONFIRMED text (https://modrinth.com/mod/larion-worldgen): changes terrain, caves, biome layout; world height -128 to 512; "if mods or datapacks modify density functions ... there will be compatibility issues"; "Basically any mod that alters terrain shape or caves is incompatible, this includes Terralith, Tectonic, Litosphere, Big Globe, Expanded Echosphere and Cascades". Updates "will break continuity with previously generated terrain". Stale (last release March 2025); the 4.3.0 NeoForge 1.21.1 tag exists. Not recommended with this stack.

### Others

- Hydrological 1.3.2 (MIT, https://github.com/Apothicon02/Hydrological): own overworld biomes and terrain "including continents", beta, non-default presets not functional; configs: cubical terrain scale, noise scale (global terrain scale) etc. Replaces the overworld; will not stack with TerraBlender biome mods in a way anyone documents (UNCONFIRMED).
- WWOO 2.6.7: biome overhaul ("good compatibility with other world-gen mods") not terrain; requires Cristel Lib. Larion's page recommends the datapack version because of load order. Biomes ids are `wythers:*`; the Feature Recycler page's own example log shows a cycle between biomeswevegone and wythers.
- Geophilic 3.7: edits only vanilla biome files; page says fully compatible with Tectonic or Lithosphere; Terralith needs Terraphilic variant.
- Big Globe: Modrinth loaders = fabric only, latest 6.3.0 (2026-10-16) for 26.1.x. No NeoForge build exists. CONFIRMED via API.
- Noisium 2.3.0+mc1.21-1.21.1 (2024-08-21, LGPL-3.0, https://github.com/Steveplays28/noisium): page claims "full 1:1 parity with vanilla world generation" and "a few seconds to a few dozen seconds faster"; suggests running with C2ME (biome multithreading removed from Noisium since 1.0.2). Compat issues listed in its tracker (label compatibility), not read.
- C2ME NeoForge 0.4.0-alpha.0.124+1.21.1 (2026-10-27, alpha, MIT). Installed. YUNG's Better Caves page: C2ME threading workaround only for 1.20.1, "not necessary on 1.21.1". Tectonic #257 suggests C2ME removed a freeze (hearsay). C2ME-fabric page carries a benchmark section "26.2 w/ Terratonic + Terralith (Aug 14th 2026)" (numbers are in images; not read).
- Underground Rivers 1.0.3: page says it relies on Lithostitched and works with BOP, NS, Terralith; "Tectonic has underground rivers as a feature, but this mod adds them to vanilla terrain". Overlap with Tectonic's own underground rivers (inference: double rivers).
- Downhill Rivers 1.0.0.3 (All Rights Reserved, Lithostitched required): page lists Tectonic 3.0.22 + Lithostitched 1.7.9 as its test set.
- CATTO 0.1.4 (MPL-2.0, beta): needs C2ME OpenCL (Java 25) for sane speed; "incompatible with other terrain mods".
- Dynamic Trees - Terralith 1.3.0: deps Terralith (required), Dynamic Trees (required), Dynamic Trees Plus (optional). Dynamic Trees 1.7.2 is in the pack, so it applies if Terralith stays.
- World Preview: original (https://github.com/caeruleusDraconis/world-preview) lists fabric/forge/quilt only, last 2024-09-05 (1.3.1.1). NeoForge 1.21.1 ports: World Preview NeoForged 1.3.1 (https://github.com/Alwis2000/world-preview-NF), World Preview (Unofficial Port) 1.5.6 released today (https://github.com/seisou123/World-Preview-Unofficial-Port-), Genesis 2.1.2 (preview + pregen, config/genesis-client.toml; "preview only runs on Create New World screen"). Whether any preview handles TerraBlender, Lithostitched injectors or the BetterX generator: UNCONFIRMED (Lithostitched 1.7.12 changelog mentions work toward "the upcoming World Preview Prime mod" for compat; that is a hint, not a result).
- "Worldgen devtools": More Density Functions (179k downloads, utility density function types for datapacks), ikbLib (density-function API), Feature Recycler (already installed). No dedicated debugger found. jacobsjo's Datapack Map (https://map.jacobsjo.eu/) is recommended by Terralith and Continents pages for seed views (a web tool; datapack only, not mod-added biomes).
- Other terrain mods found by search (all unvetted beyond metadata): Epic Terrain (MIT, 1.21.1 neoforge 0.1.4 Mar 2025), Kap's Terrain Overhaul (alpha), Terrainless World Generation, Moderner Beta, Mountain World, I love mountains.

### Lithostitched facts used above

Lithostitched 1.8.1-neoforge-21.1 (2026-10-14, MIT, https://github.com/Apollounknowndev/lithostitched). Changelog (API): 1.8.0 fixed "worlds with surface rule injections corrupt ... both RU 0.6 and Terrablender"; 1.8.0+beta6: "Fixed surface rules from Terrablender behaving incorrectly", "harmless log errors when World Weaver is installed fixed", "biome worldgen modifiers not applying on Neoforge"; 1.7.13: "Fixed the wrap_noise_router modifier applying to all dimensions". Issues: #129 (closed 2026-08-16; level.dat grew one `terrablender:merged` surface-rule wrapper per save in dimensions with both terrablender:merged and a `lithostitched:injector` biome source, on 1.7.13; the dev said fix 1.8.0) and #123 (same family). #132 (closed): 1.8.0+beta4 broke RU/BOP beach/marsh surfaces with TerraBlender, fixed in beta6. #119 (closed 2026-07-06) Biolith null with BetterEnd/WorldWeaver. #137 (open 2026-08-26) "plants can't grow" with Wover (not read). The pack runs 1.8.1, which post-dates all of these fixes (CONFIRMED by changelog dates), but whether the inlined-surface-rule save growth is fully cured for the BetterX world type is UNCONFIRMED. A pack that already has a world saved on Lithostitched <1.8.0 might carry nested terrablender:merged layers (inference).

### WorldWeaver New Dawn repo (Reijin2312/WorldWeaver-New-Dawn) issues

Searched 2026-11-04 via GitHub API for tectonic, terralith, lithostitched, terrablender, continents:
- #15 (open, 2026-07-19, WW 21.11.1 Fabric 1.21.11, NOT 1.21.1): crash with Lithostitched + Tectonic. Maintainer reply: "I fixed the crash in the latest version of WorldWeaver. It was indeed caused by an incompatibility with Lithostitched ... also let me know if you have any problems with Tectonic, since it isn't officially supported." That is the only statement about Tectonic: not officially supported. Also notes Fast Noise "can cause crashes on NeoForge".
- #20 (open, 2026-08-15, 1.21.1 NeoForge): intermittent startup ConcurrentModificationException in BlockRegistry/ItemRegistry; reporter had TerraBlender 4.1.0.8, Lithostitched 1.7.13, Tectonic 3.0.26 and noted a "Method overwrite conflict for getChunk/getStoneDepthBelow" between wover.surface mixins SurfaceRulesContextAccessor and Lithostitched SurfaceRulesContextMixin ("Skipping method", no visible terrain problems).
- #18, #12 above (Terralith in mod lists). #17 (closed 2026-07-30, 21.0.23-24): modded Nether biomes missing with BetterX nether preset; fixed in 21.0.25 per a commenter. #27 (open, today, WW 21.0.30 = pack version, BCLib 21.0.28 = pack version, TerraBlender 4.1.0.8, BOP 21.1.0.14): BOP and Jaden's Nether Expansion Nether biomes do not generate with WorldWeaver on the BetterX Nether; older 21.1.0.14 Wover had no issue. #8 (open, 2026-05-30): Biolith + TerraBlender + WorldWeaver IllegalStateException in the End; only vanilla presets, BetterX presets are fine. #7 (open): BOP `biome_toggles` config does not work with WW.
- No issue mentions Continents, Climate Rivers, Underground Rivers or YUNG's caves. No open WorldWeaver issue says Terralith itself is incompatible.

### Not confirmed / open questions

1. Whether BetterX world type's overworld uses minecraft:overworld noise settings (the Tectonic/Terralith overwrite path) or its own: the installed worldweaver jar has `data/wover/worldgen/noise_settings/amplified_nether.json` only and registers presets in Java; presets not readable as JSON. If BetterX uses its own noise settings, Tectonic and Terralith terrain would not apply in the test world (Tectonic issue #300-style "vanilla world gen"). Test needed.
2. Tectonic/Terralith + TerraBlender regions of BOP/BWG/RU on 1.21.1: only Tectonic's page says compatible; #516 shows tiny biomes for Tectonic+Terralith.
3. Lithostitched injector vs Tectonic/Terralith overwrites: no direct report; both Tectonic and Terralith rely on Lithostitched, and Terralith's own dev handles the Lithostitched repo, so they are tested together.
4. Exact current upstream 1.21.1 build for spark (1.10.187?) and Chunky (newer than 1.4.23?) -- API tags only.
5. Terralith 2.6.2 source: not public; behaviour read from the jar only.
6. C2ME + Tectonic/Terralith neoforge 1.21.1 specific bugs: none found in the searches (rate limit hit on the Tectonic issue search for c2me).


## Part 3: biome content, structure and ore tools survey


Researched 2026-11-04. Pack: Faetouched, NeoForge 21.1.265. CONFIRMED = read in a primary source (URL or path given). UNCONFIRMED = not read, or only a description was available.
Method: Modrinth API (https://api.modrinth.com/v2/project/SLUG and /version?game_versions=["1.21.1"]&loaders=["neoforge"]) for versions, dates, licences. WebFetch returns model-summarised pages, so quotes are paraphrased; where a page gave no answer I say so. Failed pages are listed at the end.

### 0. Headline table

"NF 1.21.1" = newest Modrinth file tagged neoforge + 1.21.1.

| Mod | NF 1.21.1 version, date | Licence | Installed | Controls | Verdict |
|---|---|---|---|---|---|
| Structurify | 2.0.43, 2026-10-12 | CC-BY-NC-ND-4.0 | yes | per structure: disable, biomes, step, terrain adaptation, jigsaw; per set: spacing, salt, frequency, weights | Best structure tool; YACL UI plus JSON; new chunks only |
| Featurify | 2.0.17, 2026-10-12 | CC-BY-NC-ND-4.0 | no | placed features: disable, change biomes; disable/replace biomes | Same author as Structurify; the "feature remover with UI"; early development |
| Sparse Structures | 3.0, 2025-04-23 | MIT | no | global spread factor + per-structure factor | Overlaps Structurify |
| Structure Configurator | 1.0.0, 2026-06-03 | MIT | no | search, spacing, safety configs | Tiny; details UNCONFIRMED |
| Biome Replacer | 3.1-hippo-neo, 2026-06-18 (beta) | MIT | no | swap/remove biomes by rule `old > new` or `null` | TerraBlender+Blueprint only; Lithostitched/BCLib only in unmerged PR #89 |
| Polytone | 1.21-5.3.4, 2026-10-28 | GPL-3.0-or-later | no | client resource pack: biome fog/sky/water/foliage/grass colours, particles, sounds | Visual only |
| Paxi | 1.21.1-NeoForge-5.1.3, 2025-05-01 | LGPL-3.0-only | yes | global data/resource pack loader | Delivery vehicle for worldgen JSON |
| Open Loader | 21.1.5, 2025-05-19 | LGPL-2.1-only | no | same as Paxi | Not needed |
| Universal Data Pack | 1.21.1-1.0.0, 2026-03-22 | GPL-3.0-or-later | no | same as Paxi | Not needed |
| WorldJS (KubeJS addon) | 1.1.1, 2026-10-02 | MIT | no | KubeJS registry events: configured/placed features, all NeoForge biome modifiers, biomes, world presets, noise settings | Only worldgen route from KubeJS 7; cannot edit existing objects until 1.1.2 (WIP) |
| Lithostitched | 1.8.1, 2026-10-14 | MIT | yes | datapack modifiers: spawns, climate, effects, features, structure sets, pools, surface rules, density functions; biome injectors | Data-driven answer for climate/effects |
| TerraBlender | 4.1.0.8, 2025-01-05 (beta) | LGPL-3.0-only | yes | Java-only regions and surface rules at 4.1.0.8 | Config only changes region sizes/weights |
| In Control | 1.21-10.3.1, 2026-10-25 (beta) | MIT | yes | spawn rules filter spawn events | Not a biome spawn-table editor |
| Ore Generation Disabler | 1.0.1, 2026-07-11 | MIT | no | removes overworld ore features whose block is in a tag | Simple, new chunks only |
| Reduced Ores | 1.1, 2026-02-13 | All rights reserved | no | global ore size/chance multipliers | Blunt |
| Better Biome Blend | 1.21.1-1.4.1-neoforge, 2026-07-08 | Unlicense | (Reblend 1.5.2 client is) | colour blending | Visual only |
| Serene Seasons | 10.1.0.9, 2026-09-05 (beta) | All rights reserved | no | seasons | Not a biome editor |
| Worldgen Devtools | no NF file | MIT | no | Fabric only | Rule out |
| Biome Remover | no NF 1.21.1 file (Forge only) | All rights reserved | no | Forge only | Rule out |

Surprises:
1. TerraBlender 4.1.0.8 has no data-driven regions. Upstream HEAD has `terrablender.api.data.DataDrivenRegion`/`RegionDefinition`, but it uses `Identifier` (a 26.x name) and the installed jar has no `terrablender/api/data` classes.
2. NeoForge 1.21.1 has no built-in biome modifier for climate, colours or effects; Lithostitched `replace_climate` and `replace_effects` fill that gap.
3. Biome Replacer's README names only TerraBlender and Blueprint; PR #89 ("3.2") adds Lithostitched, BCLib, Biolith but is open and unmerged. GitHub shows no releases for it.
4. Structurify is CC-BY-NC-ND. The installed `minecraft/config/structurify.json` has `config_version` 2.0.11 (2026-01-11) against jar 2.0.43; it disables all five vanilla villages and Beautify botanist houses.
5. Featurify exists (same author) and lists Lithostitched and TerraBlender as "enhanced support"; its wiki is one empty page.
6. The KubeJS 2101.7.2 jar contains no "worldgen" string at all: no built-in worldgen events in KubeJS 7.

### 1. NeoForge biome modifiers (1.21.1)

Docs: https://docs.neoforged.net/docs/1.21.1/worldgen/biomemodifier (CONFIRMED). Source: https://raw.githubusercontent.com/neoforged/NeoForge/1.21.1/src/main/java/net/neoforged/neoforge/common/NeoForgeMod.java (registration names read), .../common/world/BiomeModifiers.java and StructureModifiers.java (CONFIRMED).

Path: `data/<ns>/neoforge/biome_modifier/<name>.json` (mod resources or datapack; a datapack file at the same location overrides a mod's). CONFIRMED.

Built-in biome modifier types (CONFIRMED by register calls in NeoForgeMod):
- `neoforge:none` (disables another modifier by overriding it)
- `neoforge:add_features` (biomes, features, step)
- `neoforge:remove_features` (biomes, features, optional steps, default all)
- `neoforge:add_spawns` (biomes, spawners[type, weight, minCount, maxCount])
- `neoforge:remove_spawns` (biomes, entity_types)
- `neoforge:add_spawn_costs` (biomes, entity_types, spawn_cost{energy_budget, charge})
- `neoforge:remove_spawn_costs` (biomes, entity_types)
- `neoforge:add_carvers` (biomes, carvers, step: only air, liquid)
- `neoforge:remove_carvers` (biomes, carvers, steps: only air, liquid)

Climate, colours, effects: no built-in type. The docs say modifiers can change climate and foliage/water colour and call the MODIFY phase "Modifying single values (e.g., climate, colors)", but only through custom Java modifiers using ClimateSettingsBuilder (setTemperature, setDownfall, setHasPrecipitation, setTemperatureModifier) and BiomeSpecialEffectsBuilder. CONFIRMED (file list and ClimateSettingsBuilder methods read). Datapack route: Lithostitched `replace_climate` / `replace_effects`.

Structure modifiers (CONFIRMED in NeoForgeMod): `neoforge:none`, `neoforge:add_spawns`, `neoforge:remove_spawns`, `neoforge:clear_spawns`. They change only a structure's spawn overrides. StructureSettingsBuilder also exposes biomes and decoration step, but no built-in type uses them. Datapack path presumably `data/<ns>/neoforge/structure_modifier/` (UNCONFIRMED; https://docs.neoforged.net/docs/1.21.1/worldgen/structuremodifier returned 404).

### 2. Lithostitched

Sources: wiki https://github.com/Apollounknowndev/lithostitched/wiki (28 pages), Worldgen Modifier Types, Technical Changelog, Intro pages (CONFIRMED); installed jar minecraft/mods/lithostitched-1.8.1-neoforge-21.1.jar. Modrinth: 1.8.1-neoforge-21.1, 2026-10-14, MIT. Pack config minecraft/config/lithostitched.json: breaks_seed_parity true, enable_debug_suite false, log_debug_messages true.

Wiki version: the Technical Changelog stops at 1.6.1 (page last edited 2026-03-09); nothing documents 1.7 or 1.8. The modifier table also lists three 1.21.11+ types (set_biome_attributes, set_dimension_attributes, set_timeline_tracks) that are not in 1.21.1, consistent with your jar list.

Path: `data/<ns>/lithostitched/worldgen_modifier/<name>.json`; fields `type`, `priority` (default 1000; remove_* default 2000; ascending order), then type fields. Biome sets: a #tag is the example shown. Load Conditions have their own page (not read).

Your 21 jar names against the wiki table:
- add_biome_spawns: biomes, spawners; mob category assigned automatically.
- remove_biome_spawns: biomes, mobs.
- replace_climate: biomes, climate{temperature, downfall, has_precipitation, optional temperature_modifier}.
- replace_effects: biomes, effects (all fields optional).
- add_features / remove_features: biomes, features, step.
- stack_feature: base_features, stacked_feature (plus placement_type since 1.5.0 beta 2).
- add_structure_set_entries: structure_sets, entries. remove_structure_set_entries: structure_sets, structures.
- set_structure_spawn_condition: structures, spawn_condition, append (default true).
- set_pool_aliases: DISCREPANCY. The wiki table heading says set_pool_aliases, but the example JSON uses lithostitched:add_pool_aliases; fields structure, pool_aliases, append. Check the jar for the registered ID.
- add_structure_templates: select non-jigsaw structures; page "Adding Templates to Non-Jigsaw Structures".
- add_template_pool_elements: template_pools, elements; page "Adding Entries to Template Pools".
- set_pool_element_processors: template_pools (example uses template_pool), optional locations, processor_list, append.
- add_processor_list_processors: processor_list, processors.
- wrap_density_function: priority, target_function, wrapper_function.
- wrap_noise_router: priority, target (described as target_function), wrapper_function.
- add_surface_rule: levels, surface_rule, injection_type prepend (default) or append (added 1.6.0). 1.5.0 beta 5 added a reference surface rule type; beta 4 made it respect priority.
- no_op: does nothing; lets a datapack disable a modifier.
- set_tree_decorators: not in the wiki modifier table; UNCONFIRMED whether another page documents it.

Other Lithostitched wiki content that matters:
- Biome injectors: `data/<ns>/lithostitched/biome_injector/<name>.json`, automatic, with priority and dimension. Types add_points, force_placement, replace_fully, replace_partially, dispatch_alternate_layout (last added in 1.6.1). Work only on MultiNoiseBiomeSource (otherwise a silent failure). Parameters can be vanilla climate parameters or density functions. The jar has dev/worldgen/lithostitched/api/worldgen/biomeinjector/*, AddBiomeInjectorsEvent and tag data/lithostitched/tags/worldgen/biome_source/cannot_inject_into.json. CONFIRMED.
- Regions: `data/<ns>/lithostitched/region/<name>.json` with dimension, biomes, weight (default 100); a compat-friendly alternative to TerraBlender regions. How injectors interact with TerraBlender is not stated on any page I read (UNCONFIRMED).
- Other pages (titles only): Configured Feature Types, Placement Modifier Types, Placement Conditions, Structure Types, Template Pool Element Types, Processor Types/Conditions, Block Predicate/State Provider/Block Entity Modifier Types, Density Function Types, Fast Noise Configs, Custom Shipwreck Wood Types, Custom Trial Chamber Mobs, Load Conditions/Predicates.
- GitHub releases list only two biome-layout-beta prereleases (2026-02-06, 2026-02-18); no 1.7/1.8 notes found.

### 3. TerraBlender (installed 4.1.0.8)

Modrinth: 4.1.0.8, 2025-01-05, beta, LGPL-3.0-only. Wiki https://github.com/Glitchfiend/TerraBlender/wiki has Home and Getting started; the latter did not load, so wiki claims on surface rules are UNCONFIRMED. Installed jar read instead:
- Classes present: terrablender/api/Region, Regions, RegionType, SurfaceRuleManager (+RuleCategory, RuleStage), ParameterUtils, VanillaParameterOverlayBuilder, EndBiomeRegistry, TerrablenderOverworldBiomeBuilder, worldgen/surface/NamespacedSurfaceRuleSource. CONFIRMED.
- Data in the jar: only tags terrablender:dimension_type/overworld_regions and nether_regions, and the deferred_placeholder biome. No api/data classes. So at 4.1.0.8 regions and surface rules are Java-only (a mod calls Regions.register and SurfaceRuleManager.addSurfaceRules). CONFIRMED by listing.
- Upstream HEAD has data/DataDrivenRegion, RegionDefinition(name, type, weight, biomeMappings, condition), BiomeMapping; HEAD uses Identifier, so it is 26.x-era, not 1.21.1. CONFIRMED (raw GitHub source).
- Pack config minecraft/config/terrablender.toml (read): overworld_region_size 4, vanilla_overworld_region_weight 6, nether_region_size 2, vanilla_nether_region_weight 8, End section with sizes and vanilla weights. It tunes vanilla against modded regions in aggregate, not individual mods' regions.
- TerraBlenderFix 0.0.1 (MIT, 2024-09-19) is installed: surface-rule performance fix.
- Lithostitched add_surface_rule adds surface rules by data without TerraBlender's Java API.

### 4. Vanilla 1.21.1 datapack worldgen registries

Primary source: vanilla client jar libraries/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar under Prism. Entry counts under data/minecraft/worldgen/ (CONFIRMED by listing): biome 64, configured_carver 4, configured_feature 196, density_function 35, flat_level_generator_preset 9, multi_noise_biome_source_parameter_list 2, noise 60, noise_settings 7, placed_feature 233, processor_list 40, structure 34, structure_set 20, template_pool 186, world_preset 6. So all 14 registries you listed are datapack-driven in 1.21.1. dimension and dimension_type sit at data/minecraft/dimension/ and dimension_type/ (dimension_type confirmed). Tags exist under tags/worldgen/: biome, biome/has_structure, structure, world_preset, flat_level_generator_preset.

Not datapack-driven (code registries): feature types, placement modifier types, structure types, biome source types, chunk generator types, density function types, surface rule and condition types (the surface_rule object lives inside noise_settings), carver types, processor types. These need Java (or WorldJS custom types, or Lithostitched added types). UNCONFIRMED against a single primary page.

Biome JSON fields (CONFIRMED from swamp.json, soul_sand_valley.json, plains.json in the jar, plus NeoForge builders):
- temperature, downfall, has_precipitation (climate); optional temperature_modifier (none/frozen) per NeoForge ClimateSettingsBuilder. Drive rain/snow, default grass colours.
- effects: fog_color, water_color, water_fog_color, sky_color, optional foliage_color, grass_color, grass_color_modifier, particle{options, probability}, ambient_sound, mood_sound, additions_sound, music.
- spawners: map of mob category (ambient, axolotls, creature, misc, monster, underground_water_creature, water_ambient, water_creature) to entry lists; spawn_costs per entity type (energy_budget, charge); optional creature_spawn_probability.
- carvers: air and liquid lists of configured carvers.
- features: array of 11 lists, one per decoration step, holding placed feature IDs.
The biome JSON does NOT hold where the biome sits in the world (biome source: multi_noise list or TerraBlender regions), nor surface blocks (noise_settings surface_rule), nor structures (structure `biomes` field and structure_set).

Misode generators for 1.21.1 (https://misode.github.io/): UNCONFIRMED, not fetched.

### 5. Mod by mod

### Structurify 2.0.43 (installed)
- API: neoforge-2.0.43+mc1.21.1, 2026-10-12, release, CC-BY-NC-ND-4.0, repo https://github.com/Faboslav/structurify. Requires YACL (jar dependency yet_another_config_lib_v3 >= 3.8.1+1.21.1, side CLIENT). CONFIRMED.
- Wiki (https://github.com/Faboslav/structurify/wiki, 34 pages): global settings (disable all structures, distance from world centre, overlap prevention, flatness check, biome check); per-namespace and per-structure (biomes, generation step, terrain adaptation, jigsaw settings, template pools); structure sets (global spacing modifier; per set: disable, salt, frequency, spacing and separation, placement attempts, structure weights). CONFIRMED.
- Config `config/structurify.json`, one global file (not per world), only non-default values saved; keys config_version, config_datetime, general, structure_namespaces, structures, structure_sets, structure_template_pools. Manual edits need a restart. CONFIRMED (Configuration-file page). Installed file: prevent_structure_overlap true, disable_all_structures false, villages and Beautify houses is_disabled true. Backups in config/structurify/.
- Existing worlds: "Structure settings are applied during the world load and affect only the newly generated chunks." CONFIRMED (Troubleshooting). Server needs the file too; `/structurify config status`.
- Compat page: reads structures from Paxi, Open Loader, Global Packs, Global Datapacks; supports YUNG's API mods, Repurposed Structures, Lithostitched, Cataclysm; "Terra" worldgen biomes are added to structure biome lists. TerraBlender and BetterX/BCLib are not mentioned. CONFIRMED. The jar has modcompat/LithostitchedCompat, TerraCompat, OpenLoaderCompat, GlobalPacksCompat and mixins for lithostitched, yungsapi, repurposedstructures. TerraCompat is probably the Terra mod, not TerraBlender (UNCONFIRMED).
- Issues: keyword search found one TerraBlender issue, closed #8 "Latest version is spawning a lot of structures with 2 and 2.5" (2024-09-06); none for Lithostitched. Open issue list not reviewed.
- Scope: structures only.

### Featurify (not installed)
- API: neoforge-2.0.17+mc1.21.1, 2026-10-12, CC-BY-NC-ND-4.0, https://github.com/Faboslav/featurify. CONFIRMED.
- Modrinth page (https://modrinth.com/mod/featurify, CONFIRMED): disable all placed features; disable individual placed features; add or remove biomes for a placed feature; disable specific biomes; replace biomes with another. In-game UI (needs YACL) and config/featurify.json; /featurify dump, /featurify config status|sync. "Still in the early development phase". Enhanced support for Paxi, Open Loader, Global Packs, Lithostitched, TerraBlender, Blueprint, Biolith. Can break with mods using custom feature generation. Existing-world behaviour not stated.
- Scope: placed features only (ores are placed features). No spawns, carvers, surface or climate claimed.

### Sparse Structures 3.0
- NF 1.21.1: 3.0, 2025-04-23, release, MIT, https://github.com/MaxenceDC/sparsestructures. CONFIRMED.
- config/sparsestructures.json5: spreadFactor (default 2), idBasedSalt, customSpreadFactors[{name, spreadFactor}]; 0 disables a structure; /dumpstructuresets; removes the 4096-chunk separation cap; per-world configs not supported; ores and features unaffected; restart needed. Issue #47 with Alex's Caves. CONFIRMED (README).
- Overlaps Structurify spacing; how both combine is UNCONFIRMED.

### Structure Configurator 1.0.0 and others
- Structure Configurator: 1.0.0, 2026-06-03, MIT, https://github.com/alchemyyy/StructureConfigurator, "structure search, spacing, and safety configs". UNCONFIRMED beyond the description.
- Structure Control 1.8.5 (2025-12-27, All rights reserved, no source): portals and structures on/off. UNCONFIRMED beyond description.
- Not editors: Structure Layout Optimizer 1.0.12 (MIT), Structure Pool API 1.2.1 (MIT), Formations 1.0.4 (ARR).

### Biome Replacer 3.1-hippo-neo
- Modrinth: 3.1-hippo-neo, 2026-06-18, beta, MIT, mc 1.20.5-1.21.1 (earlier 2.1-hippo-neo, 2025-07-24, release). Repo https://github.com/WerDei/Biome-Replacer. CONFIRMED.
- README (CONFIRMED): server-side; runs once at world start; config/biome_replacer.properties; rules `old > new`, #tag allowed, `null` removes; per-dimension headers [mod:dimension]; cannot change terrain shape; "TerraBlender and Blueprint are the only supported biome libraries"; removing vanilla/datapack biomes with null can crash or disturb distribution; chat warnings for typos. Per-world vs global and existing-world behaviour: not stated.
- GitHub issues (CONFIRMED via API): #89 "3.2 - Biolith, Lithostitched, BCLib" is a PR, open and unmerged (2026-07-03); says Lithostitched was tested on NeoForge 1.21.1 replacing a Regions Unexplored biome. #82 "Biomes that are removed still generate" (open, 2026-04-01; a removed Deep Dark found in a cave). #91 conflict replacing Clifftree biomes with No Man Land (1.21.1). #98 Blooming Nature biomes deleted (1.21.1 NeoForge). #75 tick lag (1.20.1 pack, closed).
- Relevance: BOP, BWG and Regions Unexplored register through TerraBlender, so replacements should work; caves and Deep Dark are unreliable (#82). Lithostitched injectors replace_fully/replace_partially do the same by data.

### Polytone 1.21-5.3.4
- NF 1.21.1: 1.21-5.3.4, 2026-10-28, release, GPL-3.0-or-later, https://github.com/MehVahdJukaar/polytone. CONFIRMED.
- Entirely client-side resource pack (wiki). Biome file assets/NS/polytone/biome_modifiers/BIOME.json; the filename is the target; optional `targets` takes a list, a #tag or a regex; fields (all optional): fog, water fog, sky, water, foliage/grass colour, particle{options, probability}, music, ambient sounds, fog_radius/fog_fade (1.21.5 and below). Same structure as a vanilla biome effects object. CONFIRMED (Biome-Effect-Modifiers page). Also dimension effects modifiers, colormaps, fluid colormaps.
- It changes only what the client draws; the server biome JSON is unchanged. Lithostitched replace_effects changes the real biome.

### Paxi 5.1.3 (installed) and other global-pack loaders
- Paxi: NF 1.21.1 1.21.1-NeoForge-5.1.3, 2025-05-01, LGPL-3.0-only. Jar: depends on yungsapi >= 1.21.1-NeoForge-5.1.4; mixin into PackRepository; PaxiRepositorySource. README: folder config/paxi; data packs (folder with pack.mcmeta, or zip) load into any world. CONFIRMED (jar toml, README at https://raw.githubusercontent.com/YUNG-GANG/Paxi/1.21.1/README.md).
- Installed: config/paxi/datapack_load_order.json is {"loadOrder": []}; config/paxi/datapacks/adeptcraft_machines (pack_format 48, MMR test machine and recipe); no worldgen yet. paxi-neoforge-1_21.toml has the option to also load the base datapacks directory = true. CONFIRMED (files read).
- Whether a worldgen pack added to Paxi later re-applies cleanly to an already-created world: UNCONFIRMED (worldgen registries load at world load; chunks already generated do not change).
- Open Loader 21.1.5 (2025-05-19, LGPL-2.1-only, https://github.com/Darkhax-Minecraft/Open-Loader) and Universal Data Pack 1.21.1-1.0.0 (2026-03-22, GPL-3.0-or-later; folder config/universaldatapack, required server pack at highest priority, new and existing worlds, /reload, per its Modrinth page) do the same job. Not needed with Paxi. Open Loader folder name UNCONFIRMED.

### KubeJS 2101.7.2 and WorldJS
- Installed KubeJS build.377; newest NF 1.21.1 on Modrinth is 2101.7.2-build.381 (2026-11-01), LGPL-3.0-only. CONFIRMED.
- Jar has no worldgen events (no "worldgen" string in the extracted jar). The kubejs.com worldgen pages found by search are the 1.18/1.19 `worldgen.add` ones. CONFIRMED absence in this jar.
- Pack has minecraft/kubejs/data; whether KubeJS loads worldgen registries from it: UNCONFIRMED, not tested.
- WorldJS (https://modrinth.com/mod/worldjs, docs https://notenoughmail.github.io/worldjs/): 1.1.1, 2026-10-02, MIT; source requires KubeJS >= 2101.7.2-build.368 (gradle.properties, mods.toml template); Modrinth API lists no dependency for 1.1.1. Through ServerEvents.registry it adds configured features (all vanilla types plus a WorldJS type), placed features (all vanilla placement modifiers), all NeoForge biome modifiers (builder classes in the repo for none, add/remove features, spawns, spawn costs, carvers); since 1.1.0 builders for dimension types, world presets, biomes and noise generator settings; 1.0.1 custom feature types; 1.1.1 Biome Squisher series. Changelog https://raw.githubusercontent.com/Notenoughmail/WorldJS/HEAD/changelog.md: 1.1.2 W.I.P. "Add the ability to modify and remove worldgen registry objects on load", so editing existing objects is unreleased. The Modrinth example overrides minecraft:delta by registering the same ID. CONFIRMED.
- Drawback: young (first release 2026-05-29), one author, ties worldgen to KubeJS script load.

### In Control 1.21-10.3.1 (installed)
- Modrinth: 1.21-10.3.1, 2026-10-25, beta, MIT, https://github.com/McJtyMods/InControl (branch 1.21_neo). Docs link https://www.mcjty.eu/docs/mods/control-mods/ returned 404 for me. Pack: minecraft/config/incontrol/ has spawn.json (currently []), spawner.json, loot.json and others; incontrol-server.toml has only cache settings. CONFIRMED (files read).
- Source (1.21_neo rules/SpawnRule.java, CONFIRMED): hooks FinalizeSpawnEvent and EntityJoinLevelEvent, i.e. allows or denies individual spawn attempts. It does not rewrite biome spawn lists or spawn costs. A separate spawner system (spawner/SpawnerSystem.java) spawns mobs on its own schedule with position conditions. So it can filter "this mob only in this biome" but cannot change a biome spawn table or give a mob a weight in it. The spawn.json condition keys were not read from a primary page: UNCONFIRMED.

### Ore tools
- Ore Generation Disabler 1.0.1: 2026-07-11, MIT, no repo. Removes ore-generating features before chunks generate, driven by block tag #oregenerationdisabler:disabled_overworld_ores; overworld only; ores inside structures not removed; new chunks only; tag editable by datapack or KubeJS ServerEvents.tags. CONFIRMED (Modrinth page).
- Reduced Ores 1.1: 2026-02-13, All rights reserved; config ore_size_multiplier, ore_generation_chance, custom_ores, excluded_ores (0.01-1.0). Existing-world behaviour not stated. CONFIRMED (Modrinth page).
- NeoGeo 0.1.0 (MIT, 2026-05-19): new configured feature types for ore generation. UNCONFIRMED detail. No project named OreTweaker found.
- Datapack route for any ore: neoforge:remove_features or lithostitched:remove_features on the placed feature; add_features for new ones.

### Spawn control (other mods)
- Easy Mob Spawn Control (ARR), Mob Control (ARR), MobSpawnController (ARR), Visual Mobs Edit (MIT, 2026-09-25): runtime spawn filters/limits, not biome tables. UNCONFIRMED beyond descriptions.
- Datapack route: neoforge add_spawns/remove_spawns/add_spawn_costs/remove_spawn_costs, or Lithostitched add_biome_spawns/remove_biome_spawns.

### Climate and colour
- Serene Seasons 10.1.0.9 (2026-09-05, beta, All rights reserved): seasons change temperature and colours over time; not a biome editor. UNCONFIRMED beyond description.
- Better Biome Blend 1.21.1-1.4.1-neoforge (2026-07-08, Unlicense) and installed Better Biome Reblend 1.5.2 (client): colour blending only.
- Climate Ignored 1.0.0 (ARR, 2026-03-19): removes temperature/humidity clustering, works with BOP, BYG, TerraBlender. Extended Worldgen 1.0-rc3 (GPL-3.0, 2025-02-09). Neither examined. No dedicated biome-size mod found beyond TerraBlender region_size config and Lithostitched regions.

### Ruled out
- Worldgen Devtools (MIT): Fabric only, no NF file. Biome Remover (ARR): Forge only. CONFIRMED (API).
- Slugs not found on Modrinth: oretweaker, biometweaker, biome-tweaker, kubejs-worldgen, configured-structures-neoforge, global-data-pack-and-resource-pack. Configured Structures (Telepathic Grunt) not found for NF 1.21.1.
- Biolith (https://modrinth.com/mod/biolith, updated 2026-10-24) and Blueprint are other biome-placement libraries; not examined.

### 6. Building blocks (not a plan)

- Data layer: a Paxi pack (config/paxi/datapacks/NAME); Structurify and Featurify read Paxi packs.
- Biome contents by data: neoforge modifiers for features, spawns, spawn costs, carvers; Lithostitched for climate, effects, surface rules, structure sets, pools, density functions, biome swapping (injectors).
- Structures: Structurify (spread, biomes, step) or Lithostitched structure-set modifiers.
- Ores: remove via remove_features on the placed feature; add via add_features.
- Client colours only: Polytone.
- Needs Java: custom feature/structure/carver/placement types; TerraBlender regions and surface rules at 4.1.0.8 (unless the biome mod ships them).

### 7. Could not confirm / failed pages

- 404 or empty: docs.neoforged.net/docs/1.21.1/worldgen/structuremodifier; notenoughmail.github.io/worldjs/biome_modifiers/ and /biome_squisher/; www.mcjty.eu/docs/mods/control-mods/ and the in-control spawn doc path; github.com/Faboslav/featurify/wiki (one empty Home page); TerraBlender Getting started did not load.
- WebFetch answers are summaries, so exact JSON field lists for add_structure_templates and set_tree_decorators were not read verbatim.
- Not checked: Misode 1.21.1 support, Open Loader folder, Biolith, Structurify/Featurify open issue lists beyond keyword searches, how Structurify and Sparse Structures combine, whether Biome Replacer 3.2 is released, any in-game test (nothing was run).
- Lithostitched: wiki stops at 1.6.1; set_tree_decorators and the set_pool_aliases/add_pool_aliases ID need a check against the jar registrations.
