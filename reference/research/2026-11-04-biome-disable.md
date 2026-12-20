# Disabling the author's 107 biomes: evidence and per-biome tables (2026-11-04)

Working notes behind [decision 0012](../../knowledge/decisions/0012-disabling-biomes.md), updated for the author's final list of 107. Read from the installed jars with `javap` (Prism's bundled JDK) and from upstream source at the matching branch; nothing here was run in game.

## Sources

| Claim | Where it was read |
|---|---|
| Biome injector registry, type names, default priority 1000, JSON keys | `lithostitched-1.8.1-neoforge-21.1.jar`: `LithostitchedRegistries`, `LithostitchedBuiltInRegistries`, `BiomeInjector`, `ReplaceFully` |
| Order in `getNoiseBiome`: force placement, alternate layout, replace partially, replace fully; replaced biomes filtered from `possibleBiomes` | `InjectorBiomeSource` in the 1.8.1 jar, and upstream branch `cloche` (1.8.0 beta 1) for readable source |
| RU builds one `replace_partially` per enabled placement; `addRegion` does not check `enabled` | `regions-unexplored-0.6.3-neoforge-21.1.jar`: `RULithostitched`, `BiomeTarget` |
| BOP's fallback walks the BOP slot, then vanilla | `BiomeUtil.biomeOrFallback` in the 21.1.0.14 jar; tables from upstream branch `1.21.1` |
| BWG sends a disabled biome to `Region.DEFERRED_PLACEHOLDER` | `BWGTerraBlenderRegion`, `BWGBiomeSelectors` in the 2.6.3 jar |
| A placeholder is re-searched in the vanilla tree | TerraBlender `MixinParameterList.findValuePositional`, upstream branch `1.21.1` |
| Toggles work in this pack | `visualizer/public/data/biomes.json`: all 13 biomes already off (11 BOP, 2 BWG) have empty `dims` |

## How the slots were simulated

Every (temperature, humidity, weirdness half) cell of the middle and plateau tables counts equally, weighted by TerraBlender region weight (vanilla 6, YUNG's Cave Biomes 3, BOP 10, 8 and 2, BWG 8, 8 and 8), with RU's region shares applied on top. It ranks where area goes; it is not an area measurement, and it leaves out peaks, slopes, swamps, shores and rivers. The numbers in brackets below are those weighted cells. The in-game sample in the decision's verification replaces these numbers.

Result: with the mod toggles alone, 44.4% of inland slots land on a biome the author also disabled.

Largest shares before the change (%): `biomeswevegone:red_rock_valley` 2.7, `biomeswevegone:coconino_meadow` 2.4, `biomesoplenty:highland` 2.3, `biomeswevegone:shattered_glacier` 2.1, `biomesoplenty:cold_desert` 1.8, `biomesoplenty:scrubland` 1.8, `biomeswevegone:coniferous_forest` 1.8, `biomeswevegone:sierra_badlands` 1.8.

Largest shares with toggles and the replacements (%): `regions_unexplored:willow_forest` 7.5, `regions_unexplored:joshua_desert` 7.1, `regions_unexplored:grassland` 5.3, `minecraft:snowy_plains` 4.9, `biomeswevegone:skyris_vale` 4.4, `regions_unexplored:wisteria_grove` 4.4, `regions_unexplored:frozen_pine_taiga` 4.4, `biomesoplenty:lush_savanna` 4.1, `biomesoplenty:highland` 3.2, `regions_unexplored:baobab_savanna` 3.2, `regions_unexplored:eucalyptus_forest` 3.2, `biomeswevegone:frosted_taiga` 2.9, `biomeswevegone:atacama_outback` 2.6, `biomeswevegone:jacaranda_jungle` 2.4, `regions_unexplored:silver_birch_forest` 2.4, `regions_unexplored:highland_fields` 2.4.

## Plants and extra ores

Counted from the biome definitions in the mod jars and the 1.21.1 client jar, for biomes generating in the overworld, as substring matches on the feature names below. Features that biome modifiers add are not counted, and mod biomes often use their own feature names, so read these as a lower bound.

| Feature | Biomes before | After |
|---|---|---|
| `patch_cactus` | 9 | 2 |
| `patch_berry` | 23 | 5 |
| `patch_melon` | 12 | 5 |
| `bamboo` | 10 | 7 |
| `ore_gold_extra` | 4 | 0 |

## Replacements

| Disabled biome | Replaced by |
|---|---|
| `biomesoplenty:cold_desert` | `biomeswevegone:eroded_borealis` |
| `biomesoplenty:tundra` | `biomesoplenty:snowblossom_grove` |
| `biomeswevegone:frosted_coniferous_forest` | `biomesoplenty:snowy_maple_woods` |
| `biomeswevegone:shattered_glacier` | `biomeswevegone:frosted_taiga` |
| `minecraft:badlands` | `biomesoplenty:lush_savanna` |
| `minecraft:bamboo_jungle` | `regions_unexplored:bamboo_forest` |
| `minecraft:birch_forest` | `regions_unexplored:silver_birch_forest` |
| `minecraft:desert` | `regions_unexplored:joshua_desert` |
| `minecraft:eroded_badlands` | `biomeswevegone:atacama_outback` |
| `minecraft:forest` | `regions_unexplored:willow_forest` |
| `minecraft:grove` | `minecraft:snowy_slopes` |
| `minecraft:ice_spikes` | `minecraft:snowy_plains` |
| `minecraft:jagged_peaks` | `minecraft:frozen_peaks` |
| `minecraft:jungle` | `biomeswevegone:jacaranda_jungle` |
| `minecraft:mangrove_swamp` | `biomeswevegone:white_mangrove_marshes` |
| `minecraft:meadow` | `regions_unexplored:wisteria_grove` |
| `minecraft:old_growth_birch_forest` | `regions_unexplored:silver_birch_forest` |
| `minecraft:old_growth_pine_taiga` | `regions_unexplored:sparse_redwoods` |
| `minecraft:old_growth_spruce_taiga` | `regions_unexplored:redwoods` |
| `minecraft:plains` | `regions_unexplored:grassland` |
| `minecraft:savanna` | `regions_unexplored:baobab_savanna` |
| `minecraft:snowy_taiga` | `regions_unexplored:frozen_pine_taiga` |
| `minecraft:sparse_jungle` | `biomeswevegone:jacaranda_jungle` |
| `minecraft:stony_peaks` | `biomesoplenty:crag` |
| `minecraft:swamp` | `regions_unexplored:bayou` |
| `minecraft:taiga` | `biomeswevegone:skyris_vale` |
| `minecraft:windswept_forest` | `minecraft:windswept_hills` |
| `minecraft:windswept_gravelly_hills` | `minecraft:windswept_hills` |
| `minecraft:windswept_savanna` | `regions_unexplored:towering_cliffs` |
| `minecraft:wooded_badlands` | `regions_unexplored:eucalyptus_forest` |

## Biomes O' Plenty: what each slot becomes

| Biome | Falls to | Ends as |
|---|---|---|
| aspen_glade | meadow (16), plains (8) | `regions_unexplored:wisteria_grove`, `regions_unexplored:grassland` |
| cold_desert | toggle left on, mapped directly | `biomeswevegone:eroded_borealis` |
| forested_field | biomesoplenty:field (12) | `biomesoplenty:field` |
| grassland | dark_forest (12), biomesoplenty:shrubland (8) | `minecraft:dark_forest`, `biomesoplenty:shrubland` |
| maple_woods | taiga (16), old_growth_spruce_taiga (16), biomesoplenty:highland (8) | `biomeswevegone:skyris_vale`, `regions_unexplored:redwoods`, `biomesoplenty:highland` |
| marsh | swamp slot, per BOP SWAMP table: swamp, mangrove_swamp | `regions_unexplored:bayou`, `biomeswevegone:white_mangrove_marshes` |
| moor | biomesoplenty:highland (20) | `biomesoplenty:highland` |
| muskeg | snowy_plains (16) | `minecraft:snowy_plains` |
| old_growth_dead_forest | taiga (8), snowy_taiga (8) | `biomeswevegone:skyris_vale`, `regions_unexplored:frozen_pine_taiga` |
| old_growth_woodland | forest (28) | `regions_unexplored:willow_forest` |
| orchard | forest (16), meadow (8) | `regions_unexplored:willow_forest`, `regions_unexplored:wisteria_grove` |
| origin_valley | island slot, per BOP ISLAND table: mushroom_fields | `minecraft:mushroom_fields` |
| overgrown_greens | birch_forest (20), dark_forest (12), biomesoplenty:highland (10) | `regions_unexplored:silver_birch_forest`, `minecraft:dark_forest`, `biomesoplenty:highland` |
| pasture | flower_forest (24), cherry_grove (12) | `minecraft:flower_forest`, `minecraft:cherry_grove` |
| prairie | plains (24), meadow (24), cherry_grove (12) | `regions_unexplored:grassland`, `regions_unexplored:wisteria_grove`, `minecraft:cherry_grove` |
| redwood_forest | forest (24), biomesoplenty:highland (12) | `regions_unexplored:willow_forest`, `biomesoplenty:highland` |
| rocky_rainforest | biomesoplenty:rainforest (22), jungle (20), forest (8) | `biomesoplenty:rainforest`, `biomeswevegone:jacaranda_jungle`, `regions_unexplored:willow_forest` |
| rocky_shrubland | biomesoplenty:shrubland (8), meadow (8), birch_forest (8) | `biomesoplenty:shrubland`, `regions_unexplored:wisteria_grove`, `regions_unexplored:silver_birch_forest` |
| scrubland | savanna (48), savanna_plateau (48) | `regions_unexplored:baobab_savanna`, `minecraft:savanna_plateau` |
| seasonal_forest | plains (24), forest (8), meadow (8), cherry_grove (8) | `regions_unexplored:grassland`, `regions_unexplored:willow_forest`, `regions_unexplored:wisteria_grove`, `minecraft:cherry_grove` |
| snowy_coniferous_forest | snowy_taiga (36), snowy_plains (12), taiga (12) | `regions_unexplored:frozen_pine_taiga`, `minecraft:snowy_plains`, `biomeswevegone:skyris_vale` |
| snowy_fir_clearing | snowy_plains (36), snowy_taiga (36) | `minecraft:snowy_plains`, `regions_unexplored:frozen_pine_taiga` |
| tundra | toggle left on, mapped directly | `biomesoplenty:snowblossom_grove` |
| wetland | swamp slot, per BOP SWAMP table: swamp, mangrove_swamp | `regions_unexplored:bayou`, `biomeswevegone:white_mangrove_marshes` |
| wintry_origin_valley | island slot, per BOP ISLAND table: mushroom_fields | `minecraft:mushroom_fields` |
| woodland | forest (52) | `regions_unexplored:willow_forest` |

## Oh The Biomes We've Gone: what each slot becomes

| Biome | Falls to | Ends as |
|---|---|---|
| aspen_boreal | birch_forest (16), forest (8) | `regions_unexplored:silver_birch_forest`, `regions_unexplored:willow_forest` |
| black_forest | forest (8), taiga (8), old_growth_spruce_taiga (8) | `regions_unexplored:willow_forest`, `biomeswevegone:skyris_vale`, `regions_unexplored:redwoods` |
| canadian_shield | slope slot, deferred to the vanilla tree: snowy_slopes, grove | `minecraft:snowy_slopes` |
| cika_woods | old_growth_spruce_taiga (16), forest (8), taiga (8) | `regions_unexplored:redwoods`, `regions_unexplored:willow_forest`, `biomeswevegone:skyris_vale` |
| coconino_meadow | meadow (64), plains (64) | `regions_unexplored:wisteria_grove`, `regions_unexplored:grassland` |
| coniferous_forest | taiga (48), snowy_taiga (48) | `biomeswevegone:skyris_vale`, `regions_unexplored:frozen_pine_taiga` |
| crimson_tundra | snowy_plains (40) | `minecraft:snowy_plains` |
| cypress_swamplands | region swapper, deferred to the vanilla tree: swamp, mangrove_swamp | `regions_unexplored:bayou`, `biomeswevegone:white_mangrove_marshes` |
| cypress_wetlands | region swapper, deferred to the vanilla tree: swamp | `regions_unexplored:bayou` |
| dacite_ridges | taiga (16), dark_forest (8), old_growth_spruce_taiga (8) | `biomeswevegone:skyris_vale`, `minecraft:dark_forest`, `regions_unexplored:redwoods` |
| firecracker_chaparral | savanna_plateau (32), savanna (16) | `minecraft:savanna_plateau`, `regions_unexplored:baobab_savanna` |
| frosted_coniferous_forest | toggle left on, mapped directly | `biomesoplenty:snowy_maple_woods` |
| maple_taiga | forest (32) | `regions_unexplored:willow_forest` |
| mojave_desert | desert (64) | `regions_unexplored:joshua_desert` |
| orchard | plains (16), forest (16) | `regions_unexplored:grassland`, `regions_unexplored:willow_forest` |
| overgrowth_woodlands | meadow (16) | `regions_unexplored:wisteria_grove` |
| pumpkin_valley | plains (32) | `regions_unexplored:grassland` |
| red_rock_peaks | peak and slope slots, deferred to the vanilla tree: frozen_peaks, stony_peaks, badlands | `minecraft:frozen_peaks`, `biomesoplenty:crag`, `biomesoplenty:lush_savanna` |
| red_rock_valley | wooded_badlands (96), desert (48) | `regions_unexplored:eucalyptus_forest`, `regions_unexplored:joshua_desert` |
| redwood_thicket | forest (48) | `regions_unexplored:willow_forest` |
| rugged_badlands | desert (32) | `regions_unexplored:joshua_desert` |
| shattered_glacier | toggle left on, mapped directly | `biomeswevegone:frosted_taiga` |
| sierra_badlands | badlands (96) | `biomesoplenty:lush_savanna` |
| temperate_grove | meadow (48), dark_forest (16), birch_forest (8), old_growth_birch_forest (8) | `regions_unexplored:wisteria_grove`, `minecraft:dark_forest`, `regions_unexplored:silver_birch_forest` |
| tropical_rainforest | jungle (24) | `biomeswevegone:jacaranda_jungle` |
| windswept_desert | desert (48) | `regions_unexplored:joshua_desert` |
| zelkova_forest | taiga (16), old_growth_spruce_taiga (8) | `biomeswevegone:skyris_vale`, `regions_unexplored:redwoods` |

## Regions Unexplored: what each slot becomes

The vanilla target shows through in the disabled biome's region share.

| Biome | Vanilla target | Ends as |
|---|---|---|
| alpha_grove | mushroom_fields | `minecraft:mushroom_fields` |
| autumnal_maple_forest | birch_forest | `regions_unexplored:silver_birch_forest` |
| blackwood_taiga | dark_forest | `minecraft:dark_forest` |
| boreal_taiga | taiga | `biomeswevegone:skyris_vale` |
| cold_boreal_taiga | snowy_taiga | `regions_unexplored:frozen_pine_taiga` |
| dry_bushland | savanna, savanna_plateau | `regions_unexplored:baobab_savanna`, `minecraft:savanna_plateau` |
| fen | swamp | `regions_unexplored:bayou` |
| gravel_beach | beach | `minecraft:beach` |
| icy_heights | ice_spikes, snowy_plains, snowy_taiga | `minecraft:snowy_plains`, `regions_unexplored:frozen_pine_taiga` |
| maple_forest | forest | `regions_unexplored:willow_forest` |
| marsh | swamp | `regions_unexplored:bayou` |
| old_growth_bayou | swamp | `regions_unexplored:bayou` |
| old_growth_boreal_taiga | old_growth_spruce_taiga | `regions_unexplored:redwoods` |
| old_growth_forest | forest | `regions_unexplored:willow_forest` |
| old_growth_golden_boreal_taiga | old_growth_pine_taiga | `regions_unexplored:sparse_redwoods` |
| orchard | sunflower_plains, flower_forest | `minecraft:sunflower_plains`, `minecraft:flower_forest` |
| outback | desert | `regions_unexplored:joshua_desert` |
| pine_slopes | grove | `minecraft:snowy_slopes` |
| pine_taiga | taiga | `biomeswevegone:skyris_vale` |
| prairie | savanna, savanna_plateau | `regions_unexplored:baobab_savanna`, `minecraft:savanna_plateau` |
| rainforest | jungle | `biomeswevegone:jacaranda_jungle` |
| saguaro_desert | desert | `regions_unexplored:joshua_desert` |
| shrubland | plains | `regions_unexplored:grassland` |
| sparse_rainforest | sparse_jungle | `biomeswevegone:jacaranda_jungle` |
| spires | frozen_river, ice_spikes, snowy_plains, snowy_taiga, taiga | `minecraft:frozen_river`, `minecraft:snowy_plains`, `regions_unexplored:frozen_pine_taiga`, `biomeswevegone:skyris_vale` |
| tropics | mushroom_fields | `minecraft:mushroom_fields` |
| tundra | snowy_plains | `minecraft:snowy_plains` |
| windswept_maple_forest | windswept_forest | `minecraft:windswept_hills` |
