# Structures in the pack, and what only they give (B-025)

Research for [B-025](../../knowledge/backlog.md) (remap structure generation), 2026-11-22, session 255cc445. The author's aim: disable most structures. This lists every structure, whether it still generates, and the items and blocks a player can get only from structures, so nothing needed is lost by accident. Nothing in the pack was changed.

## How it was made

- **Structures:** every `data/*/worldgen/structure/*.json` and `structure_set/*.json` in the enabled jars (`reference/modlist.csv`), vanilla's client jar, and KubeJS data overrides. A set redefined by a later pack wins, as in the game, which is how Terralith: No Structures empties Terralith's seven sets.
- **What's already off:** `minecraft/config/structurify.json` (16 entries: the vanilla and BWG villages, the Beautify botanist houses, Supplementaries' road sign), structures left in no structure set (Terralith), Twilight biome tags emptied by B-035 (`minecraft/kubejs/data/twilightforest/tags/worldgen/biome/`), and Alex's Caves structures whose only biome is one of the three disabled ones (`minecraft/config/alexscaves_biome_generation/`).
- **Loot:** the game's own export of every loot table (`minecraft/local/visualizer/loot/`, exported 2026-11-22 19:18 UTC), only for namespaces the export's `meta.json` lists (removed mods' old files still sit in that folder). A table belongs to a structure when the structure's own files (templates, pools, processors) name it, or, for tables placed by code, by its name, with a hand list for Twilight and a few others. Loot that mods inject into vanilla chests (Artifacts, Sophisticated Backpacks, Farmer's Delight, Alex's Caves' cave tablets, Supplementaries) is followed through their loot modifiers.
- **Feature ruins:** some loot sits in placed features, not structures (Alex's Caves' ruins, BetterEnd's biome houses, Artifacts' campsites, vanilla's dungeons and desert wells, Twilight's wells and graveyards, Supplementaries' urns). They're listed as `feature:` rows. Structurify can't remove them; they go by taking the feature out of the biomes.
- **"Found only in structures"** means: no recipe makes it from things obtainable without it (block-ingot loops and template copying don't count), no mob, block, fishing, archaeology-outside-structures or gameplay loot table gives it, it doesn't generate in the world (configured and placed features, biome files), and it isn't a creature bucket or weathered copper.
- **"Structure-only blocks"** are blocks in the structures' templates that are craftable from nothing, drop from nothing, and generate nowhere else.

## Limits

- **Villager and wandering-trader trades aren't seen** (No Villager Trades is installed, so villagers likely give nothing), nor items got by using something on a block or mob (bottling, shearing, bone meal), nor special crafting recipes with no fixed result. Known cases are marked "likely obtainable" in the tables; others may remain. `twilightforest:steeleaf_ingot` and `alexscaves:hazmat_mask` show as structure-only because their recipes need structure-only inputs; check before relying on them.
- **Biome tags aren't resolved** (no biome tag dump exists), so a structure listed as **on** may still find no biome since decision 0012 disabled 165 biomes (B-025 names five BWG structures, the sandy waystone and the mesa mineshaft). `/locate structure` in a test world settles it.
- **Elytra:** vanilla's End ships hold their elytra in an item frame, not loot, so the scan sees only BetterEnd's chest copy.
- **Waystones** have no structure of their own here: they come through village pools, so they go with the villages.
- The match of tables to code-placed structures is by name. A table no structure claimed is listed at the end (10, all minor).

## What to do with it

- **Disabling** a structure is one entry in `minecraft/config/structurify.json` (`"is_disabled": true`), as the villages already are. BetterEnd and BetterNether also have their own `structures_toggle.json`. Feature ruins go by removing the feature from the biomes.
- **Twilight Forest's** 21 structures generate only in its dimension (or nowhere, where B-035 emptied the tag). B-022 closes the dimension, which takes them all, with their bosses and progression loot.
- **Before disabling** anything with bold items, decide whether that item gets another source (a recipe, a trade, a quest reward) or goes away (hidden in EMI).

## Counts

155 structures in 12 mods, plus 17 feature-placed ruins that carry loot (placed features, not structures: Structurify can't touch them). Already off: 60. Still generating: 98 structures (15 of them only in the Twilight dimension, which B-022 closes) and 14 features.

In the item lists, **bold** is found in this structure and nowhere else in the pack; `(+n)` is structure-only too but also in n other structures or features (the full list is in the cross-reference below).

## Alexs Caves Neo

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `alexscaves:abyssal_ruins` | Overworld | **on** | - | `alexscaves:geothermal_vent`, `alexscaves:rusty_rebar`, `alexscaves:rusty_scaffolding`, `alexscaves:rusty_scrap_metal` |
| `alexscaves:acid_pit` | Overworld | off (its biome is disabled) | - | - |
| `alexscaves:cake_cave` | Overworld | off (its biome is disabled) | - | - |
| `alexscaves:dino_bowl` | Overworld | **on** | - | - |
| `alexscaves:donut_arch` | Overworld | off (its biome is disabled) | - | - |
| `alexscaves:ferrocave` | Overworld | off (its biome is disabled) | - | - |
| `alexscaves:forlorn_bridge` | Overworld | **on** | - | - |
| `alexscaves:forlorn_canyon` | Overworld | **on** | - | `alexscaves:thornwood_log` |
| `alexscaves:gingerbread_town` | Overworld | off (its biome is disabled) | - | `alexscaves:cake_layer`, `alexscaves:licoroot_vine` |
| `alexscaves:licowitch_tower` | Overworld | off (its biome is disabled) | `alexscaves:cave_tablet` (+25), **`alexscaves:disc_fragment_tasty`**, **`alexscaves:purple_soda_bottle`**, **`alexscaves:purple_soda_bottle_rocket`** | `alexscaves:cake_layer`, `alexscaves:licoroot_vine` |
| `alexscaves:ocean_trench` | Overworld | **on** | - | - |
| `alexscaves:soda_bottle` | Overworld | off (its biome is disabled) | - | - |
| `alexscaves:underground_cabin` | Overworld | **on** | **`alexscaves:cave_book`**, `alexscaves:cave_tablet` (+25) | `alexscaves:spelunkery_table` |
| `alexscaves:volcano` | Overworld | **on** | - | - |

## Alexs Caves Neo (feature/code)

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `feature:alexscaves:candy_ruins` | feature | off (its biome is disabled) | `alexscaves:cave_tablet` (+25), **`alexscaves:sprinkles`** | - |
| `feature:alexscaves:caveman_house` | feature | on (feature) | `alexscaves:cave_tablet` (+25), **`alexscaves:dinosaur_pottery_sherd`**, **`alexscaves:footprint_pottery_sherd`**, **`alexscaves:tree_star`** | - |
| `feature:alexscaves:deep_one_ruins` | feature | on (feature) | `alexscaves:cave_tablet` (+25), **`alexscaves:diving_boots`**, **`alexscaves:diving_chestplate`**, **`alexscaves:diving_helmet`**, **`alexscaves:diving_leggings`**, **`alexscaves:game_controller`**, **`alexscaves:guardian_pottery_sherd`**, **`alexscaves:hero_pottery_sherd`** | - |
| `feature:alexscaves:forlorn_posts` | feature | on (feature) | `alexscaves:cave_tablet` (+25) | - |
| `feature:alexscaves:forlorn_ruins` | feature | on (feature) | `alexscaves:cave_tablet` (+25) | - |
| `feature:alexscaves:magnetic_ruins` | feature | off (its biome is disabled) | `alexscaves:cave_tablet` (+25), **`alexscaves:polarity_armor_trim_smithing_template`** | - |
| `feature:alexscaves:toxic_ruins` | feature | off (its biome is disabled) | `alexscaves:cave_tablet` (+25), **`alexscaves:hazmat_boots`**, **`alexscaves:hazmat_chestplate`**, **`alexscaves:hazmat_leggings`**, **`alexscaves:hazmat_mask`**, **`alexscaves:radon_bottle`** (likely obtainable: bottling radon gas) | - |

## Artifacts (feature/code)

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `feature:artifacts:campsite` | feature | on (feature) | `minecraft:enchanted_golden_apple` (+14) | - |
| `feature:artifacts:minimalist_campsite` | feature | on (feature) | `minecraft:enchanted_golden_apple` (+14) | - |

## Beautify!

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `beautify:botanist_house_desert` | Overworld | off (Structurify) | - | - |
| `beautify:botanist_house_plains` | Overworld | off (Structurify) | - | - |
| `beautify:botanist_house_savanna` | Overworld | off (Structurify) | - | - |
| `beautify:botanist_house_snowy` | Overworld | off (Structurify) | - | - |
| `beautify:botanist_house_taiga` | Overworld | off (Structurify) | - | - |

## Better End

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `betterend:end_bridge` | End | **on** | - | - |
| `betterend:end_lake` | End | **on** | - | - |
| `betterend:end_lake_normal` | End | **on** | - | - |
| `betterend:end_lake_rare` | End | **on** | - | - |
| `betterend:end_village` | End | **on** | - | - |
| `betterend:eternal_portal` | End | **on** | - | `betterend:eternal_pedestal` |
| `betterend:giant_ice_star` | End | **on** | - | - |
| `betterend:giant_mossy_glowshroom` | End | **on** | - | - |
| `betterend:megalake` | End | **on** | - | - |
| `betterend:megalake_small` | End | **on** | - | - |
| `betterend:mountain` | End | **on** | - | - |
| `betterend:painted_mountain` | End | **on** | - | - |
| `betterend:small_island` | End | **on** | - | - |
| `betterend:sulphuric_cave` | End | **on** | - | - |

## Better End (feature/code)

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `feature:betterend:biome_structures` | End | on (feature) | **`betterend:aeternium_upgrade_smithing_template`**, **`betterend:flavolite_runed_eternal`**, **`betterend:handle_attachment_smithing_template`**, **`betterend:leather_handle_attachment_smithing_template`**, **`betterend:music_disc_ender_hollow`**, **`betterend:music_disc_endseeker`**, **`betterend:music_disc_eo_dracona`**, **`betterend:music_disc_grasping_at_stars`**, **`betterend:music_disc_moonlit_undercurrents`**, **`betterend:music_disc_strange_and_alien`**, **`betterend:netherite_upgrade_smithing_template`**, **`betterend:plate_upgrade_smithing_template`**, **`betterend:terminite_upgrade_smithing_template`**, **`betterend:thallasium_axe`**, **`betterend:thallasium_hoe`**, **`betterend:thallasium_pickaxe`**, **`betterend:thallasium_shovel`**, **`betterend:thallasium_sword`**, **`betterend:thallasium_upgrade_smithing_template`**, **`betterend:tool_assembly_smithing_template`**, **`betterend:umbrella_tree_sapling`**, **`minecraft:elytra`** | - |

## Better Nether

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `betternether:altars` | Nether | **on** | - | - |
| `betternether:gardens` | Nether | **on** | - | - |
| `betternether:ghast_hive` | Nether | **on** | - | - |
| `betternether:jungle_temples` | Nether | **on** | - | `betternether:bone_mushroom`, `betternether:jungle_grass`, `betternether:stalagnate_stripped_log` |
| `betternether:mega_lava_lake` | Nether | **on** | - | - |
| `betternether:nether_city` | Nether | **on** | **`betternether:blue_crying_obsidian`**, **`betternether:blue_obsidian`**, **`betternether:blue_weeping_obsidian`**, **`betternether:bowl_upgrade_smithing_template`**, **`betternether:cincinnasite_diamond_upgrade_smithing_template`**, **`betternether:flaming_ruby_boots`**, **`betternether:flaming_ruby_chestplate`**, **`betternether:flaming_ruby_helmet`**, **`betternether:flaming_ruby_leggings`**, **`betternether:flaming_ruby_pickaxe`**, **`betternether:flaming_ruby_sword`**, **`betternether:flaming_ruby_upgrade_smithing_template`**, **`betternether:music_disc_gloom_wisps`**, **`betternether:music_disc_gloom_woods`**, **`betternether:music_disc_gloomsculk`**, **`betternether:weeping_obsidian`**, **`minecraft:netherite_pickaxe`**, `minecraft:netherite_upgrade_smithing_template` (+2) | - |
| `betternether:pillars` | Nether | **on** | - | - |
| `betternether:portals` | Nether | **on** | - | - |
| `betternether:pyramid` | Nether | **on** | `alexscaves:cave_tablet` (+25), `minecraft:diamond_horse_armor` (+17), `minecraft:enchanted_golden_apple` (+14), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16), `minecraft:netherite_upgrade_smithing_template` (+2), `minecraft:rib_armor_trim_smithing_template` (+3), `minecraft:snout_armor_trim_smithing_template` (+1) | `betternether:pig_statue_respawner` |
| `betternether:respawn_points` | Nether | **on** | - | `betternether:pig_statue_respawner` |
| `betternether:spawn_altar_ladder` | Nether | **on** | - | `betternether:pig_statue_respawner` |

## Hearths

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `hearths:crimson_tower` | Nether | **on** | `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16), `minecraft:rib_armor_trim_smithing_template` (+3) | - |
| `hearths:netherrack_spiral` | Nether | **on** | - | - |
| `hearths:warped_tower` | Nether | **on** | `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16), `minecraft:rib_armor_trim_smithing_template` (+3) | - |

## Minecraft

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `minecraft:ancient_city` | Overworld | **on** | `minecraft:diamond_horse_armor` (+17), **`minecraft:disc_fragment_5`**, `minecraft:enchanted_golden_apple` (+14), `minecraft:music_disc_otherside` (+2), **`minecraft:silence_armor_trim_smithing_template`**, `minecraft:suspicious_stew` (+7) (likely obtainable: crafted (special recipe)), **`minecraft:ward_armor_trim_smithing_template`** | `minecraft:reinforced_deepslate` |
| `minecraft:bastion_remnant` | Nether | **on** | `alexscaves:cave_tablet` (+25), `minecraft:enchanted_golden_apple` (+14), **`minecraft:music_disc_pigstep`**, `minecraft:netherite_upgrade_smithing_template` (+2), **`minecraft:piglin_banner_pattern`**, `minecraft:snout_armor_trim_smithing_template` (+1) | - |
| `minecraft:buried_treasure` | Overworld | **on** | `alexscaves:cave_tablet` (+25), **`minecraft:heart_of_the_sea`** | - |
| `minecraft:desert_pyramid` | Overworld | **on** | `minecraft:diamond_horse_armor` (+17), `minecraft:dune_armor_trim_smithing_template` (+2), `minecraft:enchanted_golden_apple` (+14), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16) | - |
| `minecraft:end_city` | End | **on** | `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16), **`minecraft:spire_armor_trim_smithing_template`** | - |
| `minecraft:fortress` | Nether | **on** | - | - |
| `minecraft:igloo` | Overworld | **on** | - | - |
| `minecraft:jungle_pyramid` | Overworld | **on** | `alexscaves:cave_tablet` (+25), `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16), `minecraft:wild_armor_trim_smithing_template` (+1), **`supplementaries:bamboo_spikes_tipped`** | - |
| `minecraft:mansion` | Overworld | **on** | `alexscaves:cave_tablet` (+25), `minecraft:enchanted_golden_apple` (+14), **`minecraft:vex_armor_trim_smithing_template`**, `supplementaries:quiver` (+4) | - |
| `minecraft:mineshaft` | Overworld | **on** | `minecraft:enchanted_golden_apple` (+14) | - |
| `minecraft:mineshaft_mesa` | Overworld | **on** | - | - |
| `minecraft:monument` | Overworld | **on** | - | - |
| `minecraft:nether_fossil` | Nether | **on** | `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16), `minecraft:rib_armor_trim_smithing_template` (+3) | - |
| `minecraft:ocean_ruin_cold` | Overworld | **on** | `alexscaves:cave_tablet` (+25), **`minecraft:blade_pottery_sherd`**, `minecraft:explorer_pottery_sherd` (+1), **`minecraft:mourner_pottery_sherd`**, **`minecraft:plenty_pottery_sherd`** | - |
| `minecraft:ocean_ruin_warm` | Overworld | **on** | `alexscaves:cave_tablet` (+25), **`minecraft:angler_pottery_sherd`**, **`minecraft:shelter_pottery_sherd`**, **`minecraft:snort_pottery_sherd`** | - |
| `minecraft:pillager_outpost` | Overworld | **on** | `minecraft:goat_horn` (+4) (likely obtainable: goats ramming), `minecraft:sentry_armor_trim_smithing_template` (+4), `supplementaries:quiver` (+4) | - |
| `minecraft:ruined_portal` | Overworld | **on** | `minecraft:bell` (+2) (likely obtainable: check), `minecraft:enchanted_golden_apple` (+14), `minecraft:golden_horse_armor` (+17) | - |
| `minecraft:ruined_portal_desert` | Overworld | **on** | - | - |
| `minecraft:ruined_portal_jungle` | Overworld | **on** | - | - |
| `minecraft:ruined_portal_mountain` | Overworld | **on** | - | - |
| `minecraft:ruined_portal_nether` | Nether | **on** | - | - |
| `minecraft:ruined_portal_ocean` | Overworld | **on** | - | - |
| `minecraft:ruined_portal_swamp` | Overworld | **on** | - | - |
| `minecraft:shipwreck` | Overworld | **on** | **`minecraft:coast_armor_trim_smithing_template`**, `minecraft:suspicious_stew` (+7) (likely obtainable: crafted (special recipe)), `supplementaries:globe` (+1) | - |
| `minecraft:shipwreck_beached` | Overworld | **on** | - | - |
| `minecraft:stronghold` | Overworld | **on** | `minecraft:diamond_horse_armor` (+17), **`minecraft:eye_armor_trim_smithing_template`**, `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16), `minecraft:music_disc_otherside` (+2) | - |
| `minecraft:swamp_hut` | Overworld | **on** | `alexscaves:cave_tablet` (+25) | - |
| `minecraft:trail_ruins` | Overworld | **on** | `alexscaves:cave_tablet` (+25), `minecraft:burn_pottery_sherd` (+6), `minecraft:danger_pottery_sherd` (+7), `minecraft:friend_pottery_sherd` (+6), `minecraft:heart_pottery_sherd` (+6), `minecraft:heartbreak_pottery_sherd` (+6), `minecraft:host_armor_trim_smithing_template` (+6), `minecraft:howl_pottery_sherd` (+6), `minecraft:music_disc_relic` (+6), `minecraft:raiser_armor_trim_smithing_template` (+6), `minecraft:shaper_armor_trim_smithing_template` (+6), `minecraft:sheaf_pottery_sherd` (+6), `minecraft:wayfinder_armor_trim_smithing_template` (+6) | - |
| `minecraft:trial_chambers` | Overworld | **on** | **`minecraft:bolt_armor_trim_smithing_template`**, `minecraft:enchanted_golden_apple` (+14), **`minecraft:flow_armor_trim_smithing_template`**, **`minecraft:flow_banner_pattern`**, **`minecraft:guster_banner_pattern`**, **`minecraft:heavy_core`**, **`minecraft:lingering_potion`** (likely obtainable: brewing), **`minecraft:music_disc_creator`**, **`minecraft:music_disc_creator_music_box`**, **`minecraft:music_disc_precipice`**, **`minecraft:ominous_trial_key`**, **`minecraft:trial_key`** | `minecraft:oxidized_copper_trapdoor`, `minecraft:waxed_oxidized_copper_door`, `minecraft:waxed_oxidized_copper_trapdoor` |
| `minecraft:village_desert` | Overworld | off (Structurify) | `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16) | - |
| `minecraft:village_plains` | Overworld | off (Structurify) | `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16) | - |
| `minecraft:village_savanna` | Overworld | off (Structurify) | `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16) | - |
| `minecraft:village_snowy` | Overworld | off (Structurify) | `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16) | - |
| `minecraft:village_taiga` | Overworld | off (Structurify) | `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16), `minecraft:large_fern` (+1) (likely obtainable: bone meal on a fern) | - |

## Mowzie's Mobs

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `mowziesmobs:frostmaw_spawn` | Overworld | **on** | - | - |
| `mowziesmobs:monastery` | Overworld | **on** | **`mowziesmobs:sand_rake`** | `mowziesmobs:gong`, `mowziesmobs:raked_sand` |
| `mowziesmobs:umvuthana_grove` | Overworld | **on** | - | - |
| `mowziesmobs:wrought_chamber` | Overworld | **on** | - | - |

## Oh The Biomes We've Gone

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `biomeswevegone:abandoned_prairie_house` | Overworld | **on** | - | - |
| `biomeswevegone:aspen_manor_1` | Overworld | **on** | `minecraft:goat_horn` (+4) (likely obtainable: goats ramming), `minecraft:sentry_armor_trim_smithing_template` (+4), `supplementaries:quiver` (+4) | - |
| `biomeswevegone:aspen_manor_2` | Overworld | **on** | `minecraft:goat_horn` (+4) (likely obtainable: goats ramming), `minecraft:sentry_armor_trim_smithing_template` (+4), `supplementaries:quiver` (+4) | - |
| `biomeswevegone:bog_trial` | Overworld | **on** | - | - |
| `biomeswevegone:dripstone_arch` | Overworld | **on** | - | - |
| `biomeswevegone:ironwood_gour_plateau` | Overworld | **on** | - | - |
| `biomeswevegone:large_cold_lake` | Overworld | **on** | - | - |
| `biomeswevegone:lush_arch` | Overworld | **on** | - | - |
| `biomeswevegone:prairie_house` | Overworld | **on** | - | - |
| `biomeswevegone:red_rock_arch` | Overworld | **on** | - | - |
| `biomeswevegone:rugged_fossil` | Overworld | **on** | - | - |
| `biomeswevegone:sharpened_rock` | Overworld | **on** | - | - |
| `biomeswevegone:village/forgotten` | Overworld | off (Structurify) | **`biomeswevegone:music_disc_pixie_club`**, `minecraft:danger_pottery_sherd` (+7), `minecraft:explorer_pottery_sherd` (+1), `minecraft:skull_pottery_sherd` (+1), `minecraft:wild_armor_trim_smithing_template` (+1) | `biomeswevegone:lush_farmland` |
| `biomeswevegone:village/pumpkin_patch` | Overworld | **on** | - | `biomeswevegone:lush_farmland` |
| `biomeswevegone:village/red_rock` | Overworld | off (Structurify) | **`biomeswevegone:chiseled_red_rock_bricks`**, **`biomeswevegone:red_rock`**, **`biomeswevegone:red_rock_bricks`** | `biomeswevegone:chiseled_red_rock_brick_slab`, `biomeswevegone:chiseled_red_rock_brick_stairs`, `biomeswevegone:chiseled_red_rock_brick_wall`, `biomeswevegone:cracked_red_rock_bricks`, `biomeswevegone:red_rock_brick_slab`, `biomeswevegone:red_rock_brick_stairs`, `biomeswevegone:red_rock_slab`, `biomeswevegone:red_rock_stairs`, `biomeswevegone:red_rock_wall` |
| `biomeswevegone:village/salem` | Overworld | off (Structurify) | `biomeswevegone:poison_ivy` (+1), `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16) | `biomeswevegone:lush_farmland`, `biomeswevegone:peat` |
| `biomeswevegone:village/skyris` | Overworld | off (Structurify) | `minecraft:bell` (+2) (likely obtainable: check), `minecraft:diamond_horse_armor` (+17), `minecraft:enchanted_golden_apple` (+14), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16) | - |
| `biomeswevegone:village/swamp` | Overworld | off (Structurify) | `biomeswevegone:poison_ivy` (+1) | `biomeswevegone:peat` |

## Supplementaries

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `supplementaries:galleon` | Overworld | **on** | `minecraft:goat_horn` (+4) (likely obtainable: goats ramming), **`supplementaries:blast_armor_trim_smithing_template`**, `supplementaries:globe` (+1) | `moonlight:spawn_box`, `supplementaries:safe` |
| `supplementaries:road_sign` | Overworld | off (Structurify) | - | - |

## Supplementaries (feature/code)

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `feature:supplementaries:urns` | feature | on (feature) | - | - |

## Terralith

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `terralith:desert_outpost` | Overworld | off (Terralith: No Structures) | `alexscaves:cave_tablet` (+25), **`minecraft:archer_pottery_sherd`**, `minecraft:dune_armor_trim_smithing_template` (+2), `minecraft:goat_horn` (+4) (likely obtainable: goats ramming), **`minecraft:miner_pottery_sherd`**, **`minecraft:prize_pottery_sherd`**, `minecraft:sentry_armor_trim_smithing_template` (+4), `minecraft:skull_pottery_sherd` (+1) | - |
| `terralith:fortified_desert_village` | Overworld | off (Terralith: No Structures) | `minecraft:dune_armor_trim_smithing_template` (+2), `minecraft:enchanted_golden_apple` (+14), `minecraft:suspicious_stew` (+7) (likely obtainable: crafted (special recipe)) | - |
| `terralith:fortified_village` | Overworld | off (Terralith: No Structures) | `minecraft:enchanted_golden_apple` (+14), `minecraft:sentry_armor_trim_smithing_template` (+4), `minecraft:suspicious_stew` (+7) (likely obtainable: crafted (special recipe)) | `minecraft:brain_coral_fan`, `minecraft:fire_coral_fan`, `minecraft:petrified_oak_slab` |
| `terralith:glacial_hut` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:igloo` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:mage_complex` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:mage_tower` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:mage_tower_autumn` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:mage_tower_spring` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:mage_tower_summer` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:mage_tower_winter` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:rubble_desert` | Overworld | off (Terralith: No Structures) | `alexscaves:cave_tablet` (+25), `minecraft:burn_pottery_sherd` (+6), `minecraft:danger_pottery_sherd` (+7), `minecraft:friend_pottery_sherd` (+6), `minecraft:heart_pottery_sherd` (+6), `minecraft:heartbreak_pottery_sherd` (+6), `minecraft:host_armor_trim_smithing_template` (+6), `minecraft:howl_pottery_sherd` (+6), `minecraft:music_disc_relic` (+6), `minecraft:raiser_armor_trim_smithing_template` (+6), `minecraft:shaper_armor_trim_smithing_template` (+6), `minecraft:sheaf_pottery_sherd` (+6), `minecraft:wayfinder_armor_trim_smithing_template` (+6) | - |
| `terralith:rubble_forest` | Overworld | off (Terralith: No Structures) | `alexscaves:cave_tablet` (+25), `minecraft:burn_pottery_sherd` (+6), `minecraft:danger_pottery_sherd` (+7), `minecraft:friend_pottery_sherd` (+6), `minecraft:heart_pottery_sherd` (+6), `minecraft:heartbreak_pottery_sherd` (+6), `minecraft:host_armor_trim_smithing_template` (+6), `minecraft:howl_pottery_sherd` (+6), `minecraft:music_disc_relic` (+6), `minecraft:raiser_armor_trim_smithing_template` (+6), `minecraft:shaper_armor_trim_smithing_template` (+6), `minecraft:sheaf_pottery_sherd` (+6), `minecraft:wayfinder_armor_trim_smithing_template` (+6) | - |
| `terralith:rubble_jungle` | Overworld | off (Terralith: No Structures) | `alexscaves:cave_tablet` (+25), `minecraft:burn_pottery_sherd` (+6), `minecraft:danger_pottery_sherd` (+7), `minecraft:friend_pottery_sherd` (+6), `minecraft:heart_pottery_sherd` (+6), `minecraft:heartbreak_pottery_sherd` (+6), `minecraft:host_armor_trim_smithing_template` (+6), `minecraft:howl_pottery_sherd` (+6), `minecraft:music_disc_relic` (+6), `minecraft:raiser_armor_trim_smithing_template` (+6), `minecraft:shaper_armor_trim_smithing_template` (+6), `minecraft:sheaf_pottery_sherd` (+6), `minecraft:wayfinder_armor_trim_smithing_template` (+6) | - |
| `terralith:rubble_mesa` | Overworld | off (Terralith: No Structures) | `alexscaves:cave_tablet` (+25), `minecraft:burn_pottery_sherd` (+6), `minecraft:danger_pottery_sherd` (+7), `minecraft:friend_pottery_sherd` (+6), `minecraft:heart_pottery_sherd` (+6), `minecraft:heartbreak_pottery_sherd` (+6), `minecraft:host_armor_trim_smithing_template` (+6), `minecraft:howl_pottery_sherd` (+6), `minecraft:music_disc_relic` (+6), `minecraft:raiser_armor_trim_smithing_template` (+6), `minecraft:shaper_armor_trim_smithing_template` (+6), `minecraft:sheaf_pottery_sherd` (+6), `minecraft:wayfinder_armor_trim_smithing_template` (+6) | - |
| `terralith:rubble_mountain` | Overworld | off (Terralith: No Structures) | `alexscaves:cave_tablet` (+25), `minecraft:burn_pottery_sherd` (+6), `minecraft:danger_pottery_sherd` (+7), `minecraft:friend_pottery_sherd` (+6), `minecraft:heart_pottery_sherd` (+6), `minecraft:heartbreak_pottery_sherd` (+6), `minecraft:host_armor_trim_smithing_template` (+6), `minecraft:howl_pottery_sherd` (+6), `minecraft:music_disc_relic` (+6), `minecraft:raiser_armor_trim_smithing_template` (+6), `minecraft:shaper_armor_trim_smithing_template` (+6), `minecraft:sheaf_pottery_sherd` (+6), `minecraft:wayfinder_armor_trim_smithing_template` (+6) | - |
| `terralith:rubble_taiga` | Overworld | off (Terralith: No Structures) | `alexscaves:cave_tablet` (+25), `minecraft:burn_pottery_sherd` (+6), `minecraft:danger_pottery_sherd` (+7), `minecraft:friend_pottery_sherd` (+6), `minecraft:heart_pottery_sherd` (+6), `minecraft:heartbreak_pottery_sherd` (+6), `minecraft:host_armor_trim_smithing_template` (+6), `minecraft:howl_pottery_sherd` (+6), `minecraft:music_disc_relic` (+6), `minecraft:raiser_armor_trim_smithing_template` (+6), `minecraft:shaper_armor_trim_smithing_template` (+6), `minecraft:sheaf_pottery_sherd` (+6), `minecraft:wayfinder_armor_trim_smithing_template` (+6) | - |
| `terralith:spire` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:underground_cabin` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:underground/frosted_dungeon` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:underground/giant_bee_hive` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:underground/mining_outpost` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:underground/oak_cabin` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:underground/old_refinery` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:underground/sunken_tower` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:underground/witch_hut` | Overworld | off (Terralith: No Structures) | - | - |
| `terralith:valley_lodge` | Overworld | off (Terralith: No Structures) | `minecraft:large_fern` (+1) (likely obtainable: bone meal on a fern), `minecraft:suspicious_stew` (+7) (likely obtainable: crafted (special recipe)) | - |
| `terralith:witch_hut` | Overworld | off (Terralith: No Structures) | - | - |

## Terralith (feature/code)

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `feature:minecraft:desert_well` | feature | on (feature) | `alexscaves:cave_tablet` (+25), **`minecraft:arms_up_pottery_sherd`**, **`minecraft:brewer_pottery_sherd`**, `minecraft:suspicious_stew` (+7) (likely obtainable: crafted (special recipe)) | - |
| `feature:minecraft:monster_room` | feature | on (feature) | `minecraft:diamond_horse_armor` (+17), `minecraft:enchanted_golden_apple` (+14), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16), `minecraft:music_disc_otherside` (+2), `supplementaries:quiver` (+4) | - |

## The Twilight Forest

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `twilightforest:aurora_palace` | Twilight dim. | on (Twilight dim. only) | **`twilightforest:aurora_block`**, `twilightforest:charm_of_life_1` (+9), **`twilightforest:ender_bow`**, **`twilightforest:glass_sword`**, **`twilightforest:ice_bow`**, **`twilightforest:ice_sword`**, `twilightforest:maze_wafer` (+2) | - |
| `twilightforest:camp` | Twilight dim. | on (Twilight dim. only) | - | - |
| `twilightforest:dark_tower` | Twilight dim. | on (Twilight dim. only) | `twilightforest:charm_of_life_1` (+9), **`twilightforest:experiment_115`**, `twilightforest:steeleaf_ingot` (+4), **`twilightforest:tower_key`** | - |
| `twilightforest:fallen_trunk` | Twilight dim. | on (Twilight dim. only) | `twilightforest:charm_of_life_1` (+9), **`twilightforest:music_disc_superstitious`**, `twilightforest:shika_senbei` (+1) | - |
| `twilightforest:final_castle` | Twilight dim. | on (Twilight dim. only) | - | `twilightforest:castle_brick`, `twilightforest:violet_force_field` |
| `twilightforest:giant_house` | Twilight dim. | on (Twilight dim. only) | - | - |
| `twilightforest:hedge_maze` | Twilight dim. | on (Twilight dim. only) | **`twilightforest:emperors_cloth`**, **`twilightforest:music_disc_motion`** | - |
| `twilightforest:hollow_tree` | Twilight dim. | on (Twilight dim. only) | `twilightforest:charm_of_life_1` (+9) | - |
| `twilightforest:hydra_lair` | Twilight dim. | off (biome tag emptied, B-035) | - | - |
| `twilightforest:knight_stronghold` | Twilight dim. | off (biome tag emptied, B-035) | `twilightforest:charm_of_life_1` (+9), `twilightforest:maze_wafer` (+2), `twilightforest:steeleaf_ingot` (+4) | - |
| `twilightforest:labyrinth` | Twilight dim. | off (biome tag emptied, B-035) | `twilightforest:maze_wafer` (+2), **`twilightforest:mazebreaker_pickaxe`**, **`twilightforest:red_thread`**, `twilightforest:steeleaf_ingot` (+4) | - |
| `twilightforest:large_hollow_hill` | Twilight dim. | on (Twilight dim. only) | `twilightforest:charm_of_life_1` (+9), `twilightforest:moonworm_queen` (+1), **`twilightforest:music_disc_maker`**, `twilightforest:ore_magnet` (+2), `twilightforest:steeleaf_ingot` (+4), `twilightforest:transformation_powder` (+6) | - |
| `twilightforest:lich_tower` | Twilight dim. | on (Twilight dim. only) | `minecraft:bell` (+2) (likely obtainable: check), `minecraft:enchanted_golden_apple` (+14), `minecraft:suspicious_stew` (+7) (likely obtainable: crafted (special recipe)), **`twilightforest:brittle_potion_flask`**, `twilightforest:charm_of_life_1` (+9), **`twilightforest:crown_splinter`**, **`twilightforest:greater_potion_flask`**, `twilightforest:moonworm_queen` (+1), **`twilightforest:music_disc_home`**, **`twilightforest:music_disc_radiance`**, `twilightforest:peacock_feather_fan` (+1), `twilightforest:shika_senbei` (+1), `twilightforest:transformation_powder` (+6) | `twilightforest:coronation_carpet`, `twilightforest:keepsake_casket`, `twilightforest:lich_boss_spawner`, `twilightforest:sinister_spawner` |
| `twilightforest:medium_hollow_hill` | Twilight dim. | on (Twilight dim. only) | `twilightforest:charm_of_life_1` (+9), **`twilightforest:music_disc_wayfarer`**, `twilightforest:ore_magnet` (+2), `twilightforest:peacock_feather_fan` (+1), **`twilightforest:pocket_watch`**, `twilightforest:transformation_powder` (+6), `twilightforest:uncrafting_table` (+1) | - |
| `twilightforest:mushroom_tower` | Twilight dim. | off (biome tag emptied, B-035) | `minecraft:suspicious_stew` (+7) (likely obtainable: crafted (special recipe)) | - |
| `twilightforest:naga_courtyard` | Twilight dim. | on (Twilight dim. only) | - | `twilightforest:etched_nagastone`, `twilightforest:naga_boss_spawner` |
| `twilightforest:quest_grove` | Twilight dim. | off (biome tag emptied, B-035) | - | - |
| `twilightforest:small_hollow_hill` | Twilight dim. | on (Twilight dim. only) | **`twilightforest:music_disc_findings`**, `twilightforest:ore_magnet` (+2), **`twilightforest:ore_meter`**, `twilightforest:steeleaf_ingot` (+4), `twilightforest:transformation_powder` (+6) | - |
| `twilightforest:swamp_hollow_tree` | Twilight dim. | off (KubeJS: no biomes) | - | - |
| `twilightforest:troll_cave` | Twilight dim. | on (Twilight dim. only) | **`twilightforest:lamp_of_cinders`**, **`twilightforest:trollsteinn`**, **`twilightforest:uberous_soil`** | - |
| `twilightforest:yeti_cave` | Twilight dim. | on (Twilight dim. only) | - | - |

## The Twilight Forest (feature/code)

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `feature:twilightforest:fancy_well` | feature | on (feature) | `twilightforest:charm_of_life_1` (+9), `twilightforest:music_disc_steps` (+1), `twilightforest:transformation_powder` (+6) | - |
| `feature:twilightforest:foundation` | feature | on (feature) | **`twilightforest:music_disc_thread`** | - |
| `feature:twilightforest:graveyard` | feature | on (feature) | **`twilightforest:moon_dial`**, `twilightforest:transformation_powder` (+6), `twilightforest:uncrafting_table` (+1) | - |
| `feature:twilightforest:well_placer` | feature | on (feature) | `twilightforest:charm_of_life_1` (+9), `twilightforest:music_disc_steps` (+1), `twilightforest:transformation_powder` (+6) | - |

## YUNG's Better Nether Fortresses

| Structure | Where | State | Structure-only loot | Structure-only blocks |
|---|---|---|---|---|
| `betterfortresses:fortress` | Nether | **on** | `minecraft:diamond_horse_armor` (+17), `minecraft:golden_horse_armor` (+17), `minecraft:iron_horse_armor` (+16) | - |

## Cross-reference: items found only in structures

| Item | Sources still on | Sources already off |
|---|---|---|
| `alexscaves:cave_book` | `alexscaves:underground_cabin` | - |
| `alexscaves:cave_tablet` | `alexscaves:underground_cabin`, `betternether:pyramid`, `minecraft:bastion_remnant`, `minecraft:buried_treasure`, `minecraft:jungle_pyramid`, `minecraft:mansion`, `minecraft:ocean_ruin_cold`, `minecraft:ocean_ruin_warm`, `minecraft:swamp_hut`, `minecraft:trail_ruins`, `feature:alexscaves:forlorn_posts`, `feature:alexscaves:forlorn_ruins`, `feature:alexscaves:deep_one_ruins`, `feature:alexscaves:caveman_house`, `feature:minecraft:desert_well` | `alexscaves:licowitch_tower`, `terralith:desert_outpost`, `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga`, `feature:alexscaves:magnetic_ruins`, `feature:alexscaves:candy_ruins`, `feature:alexscaves:toxic_ruins` |
| `alexscaves:dinosaur_pottery_sherd` | `feature:alexscaves:caveman_house` | - |
| `alexscaves:disc_fragment_tasty` | **none: already lost** | `alexscaves:licowitch_tower` |
| `alexscaves:diving_boots` | `feature:alexscaves:deep_one_ruins` | - |
| `alexscaves:diving_chestplate` | `feature:alexscaves:deep_one_ruins` | - |
| `alexscaves:diving_helmet` | `feature:alexscaves:deep_one_ruins` | - |
| `alexscaves:diving_leggings` | `feature:alexscaves:deep_one_ruins` | - |
| `alexscaves:footprint_pottery_sherd` | `feature:alexscaves:caveman_house` | - |
| `alexscaves:game_controller` | `feature:alexscaves:deep_one_ruins` | - |
| `alexscaves:guardian_pottery_sherd` | `feature:alexscaves:deep_one_ruins` | - |
| `alexscaves:hazmat_boots` | **none: already lost** | `feature:alexscaves:toxic_ruins` |
| `alexscaves:hazmat_chestplate` | **none: already lost** | `feature:alexscaves:toxic_ruins` |
| `alexscaves:hazmat_leggings` | **none: already lost** | `feature:alexscaves:toxic_ruins` |
| `alexscaves:hazmat_mask` | **none: already lost** | `feature:alexscaves:toxic_ruins` |
| `alexscaves:hero_pottery_sherd` | `feature:alexscaves:deep_one_ruins` | - |
| `alexscaves:polarity_armor_trim_smithing_template` | **none: already lost** | `feature:alexscaves:magnetic_ruins` |
| `alexscaves:purple_soda_bottle` | **none: already lost** | `alexscaves:licowitch_tower` |
| `alexscaves:purple_soda_bottle_rocket` | **none: already lost** | `alexscaves:licowitch_tower` |
| `alexscaves:radon_bottle` (likely obtainable: bottling radon gas) | **none: already lost** | `feature:alexscaves:toxic_ruins` |
| `alexscaves:sprinkles` | **none: already lost** | `feature:alexscaves:candy_ruins` |
| `alexscaves:tree_star` | `feature:alexscaves:caveman_house` | - |
| `betterend:aeternium_upgrade_smithing_template` | `feature:betterend:biome_structures` | - |
| `betterend:flavolite_runed_eternal` | `feature:betterend:biome_structures` | - |
| `betterend:handle_attachment_smithing_template` | `feature:betterend:biome_structures` | - |
| `betterend:leather_handle_attachment_smithing_template` | `feature:betterend:biome_structures` | - |
| `betterend:music_disc_ender_hollow` | `feature:betterend:biome_structures` | - |
| `betterend:music_disc_endseeker` | `feature:betterend:biome_structures` | - |
| `betterend:music_disc_eo_dracona` | `feature:betterend:biome_structures` | - |
| `betterend:music_disc_grasping_at_stars` | `feature:betterend:biome_structures` | - |
| `betterend:music_disc_moonlit_undercurrents` | `feature:betterend:biome_structures` | - |
| `betterend:music_disc_strange_and_alien` | `feature:betterend:biome_structures` | - |
| `betterend:netherite_upgrade_smithing_template` | `feature:betterend:biome_structures` | - |
| `betterend:plate_upgrade_smithing_template` | `feature:betterend:biome_structures` | - |
| `betterend:terminite_upgrade_smithing_template` | `feature:betterend:biome_structures` | - |
| `betterend:thallasium_axe` | `feature:betterend:biome_structures` | - |
| `betterend:thallasium_hoe` | `feature:betterend:biome_structures` | - |
| `betterend:thallasium_pickaxe` | `feature:betterend:biome_structures` | - |
| `betterend:thallasium_shovel` | `feature:betterend:biome_structures` | - |
| `betterend:thallasium_sword` | `feature:betterend:biome_structures` | - |
| `betterend:thallasium_upgrade_smithing_template` | `feature:betterend:biome_structures` | - |
| `betterend:tool_assembly_smithing_template` | `feature:betterend:biome_structures` | - |
| `betterend:umbrella_tree_sapling` | `feature:betterend:biome_structures` | - |
| `betternether:blue_crying_obsidian` | `betternether:nether_city` | - |
| `betternether:blue_obsidian` | `betternether:nether_city` | - |
| `betternether:blue_weeping_obsidian` | `betternether:nether_city` | - |
| `betternether:bowl_upgrade_smithing_template` | `betternether:nether_city` | - |
| `betternether:cincinnasite_diamond_upgrade_smithing_template` | `betternether:nether_city` | - |
| `betternether:flaming_ruby_boots` | `betternether:nether_city` | - |
| `betternether:flaming_ruby_chestplate` | `betternether:nether_city` | - |
| `betternether:flaming_ruby_helmet` | `betternether:nether_city` | - |
| `betternether:flaming_ruby_leggings` | `betternether:nether_city` | - |
| `betternether:flaming_ruby_pickaxe` | `betternether:nether_city` | - |
| `betternether:flaming_ruby_sword` | `betternether:nether_city` | - |
| `betternether:flaming_ruby_upgrade_smithing_template` | `betternether:nether_city` | - |
| `betternether:music_disc_gloom_wisps` | `betternether:nether_city` | - |
| `betternether:music_disc_gloom_woods` | `betternether:nether_city` | - |
| `betternether:music_disc_gloomsculk` | `betternether:nether_city` | - |
| `betternether:weeping_obsidian` | `betternether:nether_city` | - |
| `biomeswevegone:chiseled_red_rock_bricks` | **none: already lost** | `biomeswevegone:village/red_rock` |
| `biomeswevegone:music_disc_pixie_club` | **none: already lost** | `biomeswevegone:village/forgotten` |
| `biomeswevegone:poison_ivy` | **none: already lost** | `biomeswevegone:village/salem`, `biomeswevegone:village/swamp` |
| `biomeswevegone:red_rock` | **none: already lost** | `biomeswevegone:village/red_rock` |
| `biomeswevegone:red_rock_bricks` | **none: already lost** | `biomeswevegone:village/red_rock` |
| `minecraft:angler_pottery_sherd` | `minecraft:ocean_ruin_warm` | - |
| `minecraft:archer_pottery_sherd` | **none: already lost** | `terralith:desert_outpost` |
| `minecraft:arms_up_pottery_sherd` | `feature:minecraft:desert_well` | - |
| `minecraft:bell` (likely obtainable: check) | `twilightforest:lich_tower`, `minecraft:ruined_portal` | `biomeswevegone:village/skyris` |
| `minecraft:blade_pottery_sherd` | `minecraft:ocean_ruin_cold` | - |
| `minecraft:bolt_armor_trim_smithing_template` | `minecraft:trial_chambers` | - |
| `minecraft:brewer_pottery_sherd` | `feature:minecraft:desert_well` | - |
| `minecraft:burn_pottery_sherd` | `minecraft:trail_ruins` | `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:coast_armor_trim_smithing_template` | `minecraft:shipwreck` | - |
| `minecraft:danger_pottery_sherd` | `minecraft:trail_ruins` | `biomeswevegone:village/forgotten`, `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:diamond_horse_armor` | `betternether:pyramid`, `hearths:crimson_tower`, `hearths:warped_tower`, `betterfortresses:fortress`, `minecraft:ancient_city`, `minecraft:desert_pyramid`, `minecraft:end_city`, `minecraft:jungle_pyramid`, `minecraft:nether_fossil`, `minecraft:stronghold`, `feature:minecraft:monster_room` | `biomeswevegone:village/salem`, `biomeswevegone:village/skyris`, `minecraft:village_desert`, `minecraft:village_plains`, `minecraft:village_savanna`, `minecraft:village_snowy`, `minecraft:village_taiga` |
| `minecraft:disc_fragment_5` | `minecraft:ancient_city` | - |
| `minecraft:dune_armor_trim_smithing_template` | `minecraft:desert_pyramid` | `terralith:desert_outpost`, `terralith:fortified_desert_village` |
| `minecraft:elytra` | `feature:betterend:biome_structures` | - |
| `minecraft:enchanted_golden_apple` | `betternether:pyramid`, `twilightforest:lich_tower`, `minecraft:ancient_city`, `minecraft:bastion_remnant`, `minecraft:desert_pyramid`, `minecraft:mansion`, `minecraft:mineshaft`, `minecraft:ruined_portal`, `minecraft:trial_chambers`, `feature:artifacts:campsite`, `feature:artifacts:minimalist_campsite`, `feature:minecraft:monster_room` | `biomeswevegone:village/skyris`, `terralith:fortified_desert_village`, `terralith:fortified_village` |
| `minecraft:explorer_pottery_sherd` | `minecraft:ocean_ruin_cold` | `biomeswevegone:village/forgotten` |
| `minecraft:eye_armor_trim_smithing_template` | `minecraft:stronghold` | - |
| `minecraft:flow_armor_trim_smithing_template` | `minecraft:trial_chambers` | - |
| `minecraft:flow_banner_pattern` | `minecraft:trial_chambers` | - |
| `minecraft:friend_pottery_sherd` | `minecraft:trail_ruins` | `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:goat_horn` (likely obtainable: goats ramming) | `biomeswevegone:aspen_manor_1`, `biomeswevegone:aspen_manor_2`, `supplementaries:galleon`, `minecraft:pillager_outpost` | `terralith:desert_outpost` |
| `minecraft:golden_horse_armor` | `betternether:pyramid`, `hearths:crimson_tower`, `hearths:warped_tower`, `betterfortresses:fortress`, `minecraft:desert_pyramid`, `minecraft:end_city`, `minecraft:jungle_pyramid`, `minecraft:nether_fossil`, `minecraft:ruined_portal`, `minecraft:stronghold`, `feature:minecraft:monster_room` | `biomeswevegone:village/salem`, `biomeswevegone:village/skyris`, `minecraft:village_desert`, `minecraft:village_plains`, `minecraft:village_savanna`, `minecraft:village_snowy`, `minecraft:village_taiga` |
| `minecraft:guster_banner_pattern` | `minecraft:trial_chambers` | - |
| `minecraft:heart_of_the_sea` | `minecraft:buried_treasure` | - |
| `minecraft:heart_pottery_sherd` | `minecraft:trail_ruins` | `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:heartbreak_pottery_sherd` | `minecraft:trail_ruins` | `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:heavy_core` | `minecraft:trial_chambers` | - |
| `minecraft:host_armor_trim_smithing_template` | `minecraft:trail_ruins` | `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:howl_pottery_sherd` | `minecraft:trail_ruins` | `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:iron_horse_armor` | `betternether:pyramid`, `hearths:crimson_tower`, `hearths:warped_tower`, `betterfortresses:fortress`, `minecraft:desert_pyramid`, `minecraft:end_city`, `minecraft:jungle_pyramid`, `minecraft:nether_fossil`, `minecraft:stronghold`, `feature:minecraft:monster_room` | `biomeswevegone:village/salem`, `biomeswevegone:village/skyris`, `minecraft:village_desert`, `minecraft:village_plains`, `minecraft:village_savanna`, `minecraft:village_snowy`, `minecraft:village_taiga` |
| `minecraft:large_fern` (likely obtainable: bone meal on a fern) | **none: already lost** | `terralith:valley_lodge`, `minecraft:village_taiga` |
| `minecraft:lingering_potion` (likely obtainable: brewing) | `minecraft:trial_chambers` | - |
| `minecraft:miner_pottery_sherd` | **none: already lost** | `terralith:desert_outpost` |
| `minecraft:mourner_pottery_sherd` | `minecraft:ocean_ruin_cold` | - |
| `minecraft:music_disc_creator` | `minecraft:trial_chambers` | - |
| `minecraft:music_disc_creator_music_box` | `minecraft:trial_chambers` | - |
| `minecraft:music_disc_otherside` | `minecraft:ancient_city`, `minecraft:stronghold`, `feature:minecraft:monster_room` | - |
| `minecraft:music_disc_pigstep` | `minecraft:bastion_remnant` | - |
| `minecraft:music_disc_precipice` | `minecraft:trial_chambers` | - |
| `minecraft:music_disc_relic` | `minecraft:trail_ruins` | `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:netherite_pickaxe` | `betternether:nether_city` | - |
| `minecraft:netherite_upgrade_smithing_template` | `betternether:nether_city`, `betternether:pyramid`, `minecraft:bastion_remnant` | - |
| `minecraft:ominous_trial_key` | `minecraft:trial_chambers` | - |
| `minecraft:piglin_banner_pattern` | `minecraft:bastion_remnant` | - |
| `minecraft:plenty_pottery_sherd` | `minecraft:ocean_ruin_cold` | - |
| `minecraft:prize_pottery_sherd` | **none: already lost** | `terralith:desert_outpost` |
| `minecraft:raiser_armor_trim_smithing_template` | `minecraft:trail_ruins` | `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:rib_armor_trim_smithing_template` | `betternether:pyramid`, `hearths:crimson_tower`, `hearths:warped_tower`, `minecraft:nether_fossil` | - |
| `minecraft:sentry_armor_trim_smithing_template` | `biomeswevegone:aspen_manor_1`, `biomeswevegone:aspen_manor_2`, `minecraft:pillager_outpost` | `terralith:desert_outpost`, `terralith:fortified_village` |
| `minecraft:shaper_armor_trim_smithing_template` | `minecraft:trail_ruins` | `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:sheaf_pottery_sherd` | `minecraft:trail_ruins` | `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:shelter_pottery_sherd` | `minecraft:ocean_ruin_warm` | - |
| `minecraft:silence_armor_trim_smithing_template` | `minecraft:ancient_city` | - |
| `minecraft:skull_pottery_sherd` | **none: already lost** | `biomeswevegone:village/forgotten`, `terralith:desert_outpost` |
| `minecraft:snort_pottery_sherd` | `minecraft:ocean_ruin_warm` | - |
| `minecraft:snout_armor_trim_smithing_template` | `betternether:pyramid`, `minecraft:bastion_remnant` | - |
| `minecraft:spire_armor_trim_smithing_template` | `minecraft:end_city` | - |
| `minecraft:suspicious_stew` (likely obtainable: crafted (special recipe)) | `twilightforest:lich_tower`, `minecraft:ancient_city`, `minecraft:shipwreck`, `feature:minecraft:desert_well` | `terralith:fortified_desert_village`, `terralith:fortified_village`, `terralith:valley_lodge`, `twilightforest:mushroom_tower` |
| `minecraft:trial_key` | `minecraft:trial_chambers` | - |
| `minecraft:vex_armor_trim_smithing_template` | `minecraft:mansion` | - |
| `minecraft:ward_armor_trim_smithing_template` | `minecraft:ancient_city` | - |
| `minecraft:wayfinder_armor_trim_smithing_template` | `minecraft:trail_ruins` | `terralith:rubble_desert`, `terralith:rubble_forest`, `terralith:rubble_jungle`, `terralith:rubble_mesa`, `terralith:rubble_mountain`, `terralith:rubble_taiga` |
| `minecraft:wild_armor_trim_smithing_template` | `minecraft:jungle_pyramid` | `biomeswevegone:village/forgotten` |
| `mowziesmobs:sand_rake` | `mowziesmobs:monastery` | - |
| `supplementaries:bamboo_spikes_tipped` | `minecraft:jungle_pyramid` | - |
| `supplementaries:blast_armor_trim_smithing_template` | `supplementaries:galleon` | - |
| `supplementaries:globe` | `supplementaries:galleon`, `minecraft:shipwreck` | - |
| `supplementaries:quiver` | `biomeswevegone:aspen_manor_1`, `biomeswevegone:aspen_manor_2`, `minecraft:mansion`, `minecraft:pillager_outpost`, `feature:minecraft:monster_room` | - |
| `twilightforest:aurora_block` | `twilightforest:aurora_palace` | - |
| `twilightforest:brittle_potion_flask` | `twilightforest:lich_tower` | - |
| `twilightforest:charm_of_life_1` | `twilightforest:aurora_palace`, `twilightforest:medium_hollow_hill`, `twilightforest:lich_tower`, `twilightforest:fallen_trunk`, `twilightforest:large_hollow_hill`, `twilightforest:dark_tower`, `twilightforest:hollow_tree`, `feature:twilightforest:well_placer`, `feature:twilightforest:fancy_well` | `twilightforest:knight_stronghold` |
| `twilightforest:crown_splinter` | `twilightforest:lich_tower` | - |
| `twilightforest:emperors_cloth` | `twilightforest:hedge_maze` | - |
| `twilightforest:ender_bow` | `twilightforest:aurora_palace` | - |
| `twilightforest:experiment_115` | `twilightforest:dark_tower` | - |
| `twilightforest:glass_sword` | `twilightforest:aurora_palace` | - |
| `twilightforest:greater_potion_flask` | `twilightforest:lich_tower` | - |
| `twilightforest:ice_bow` | `twilightforest:aurora_palace` | - |
| `twilightforest:ice_sword` | `twilightforest:aurora_palace` | - |
| `twilightforest:lamp_of_cinders` | `twilightforest:troll_cave` | - |
| `twilightforest:maze_wafer` | `twilightforest:aurora_palace` | `twilightforest:knight_stronghold`, `twilightforest:labyrinth` |
| `twilightforest:mazebreaker_pickaxe` | **none: already lost** | `twilightforest:labyrinth` |
| `twilightforest:moon_dial` | `feature:twilightforest:graveyard` | - |
| `twilightforest:moonworm_queen` | `twilightforest:lich_tower`, `twilightforest:large_hollow_hill` | - |
| `twilightforest:music_disc_findings` | `twilightforest:small_hollow_hill` | - |
| `twilightforest:music_disc_home` | `twilightforest:lich_tower` | - |
| `twilightforest:music_disc_maker` | `twilightforest:large_hollow_hill` | - |
| `twilightforest:music_disc_motion` | `twilightforest:hedge_maze` | - |
| `twilightforest:music_disc_radiance` | `twilightforest:lich_tower` | - |
| `twilightforest:music_disc_steps` | `feature:twilightforest:well_placer`, `feature:twilightforest:fancy_well` | - |
| `twilightforest:music_disc_superstitious` | `twilightforest:fallen_trunk` | - |
| `twilightforest:music_disc_thread` | `feature:twilightforest:foundation` | - |
| `twilightforest:music_disc_wayfarer` | `twilightforest:medium_hollow_hill` | - |
| `twilightforest:ore_magnet` | `twilightforest:medium_hollow_hill`, `twilightforest:small_hollow_hill`, `twilightforest:large_hollow_hill` | - |
| `twilightforest:ore_meter` | `twilightforest:small_hollow_hill` | - |
| `twilightforest:peacock_feather_fan` | `twilightforest:medium_hollow_hill`, `twilightforest:lich_tower` | - |
| `twilightforest:pocket_watch` | `twilightforest:medium_hollow_hill` | - |
| `twilightforest:red_thread` | **none: already lost** | `twilightforest:labyrinth` |
| `twilightforest:shika_senbei` | `twilightforest:lich_tower`, `twilightforest:fallen_trunk` | - |
| `twilightforest:steeleaf_ingot` | `twilightforest:small_hollow_hill`, `twilightforest:large_hollow_hill`, `twilightforest:dark_tower` | `twilightforest:knight_stronghold`, `twilightforest:labyrinth` |
| `twilightforest:tower_key` | `twilightforest:dark_tower` | - |
| `twilightforest:transformation_powder` | `twilightforest:medium_hollow_hill`, `twilightforest:small_hollow_hill`, `twilightforest:lich_tower`, `twilightforest:large_hollow_hill`, `feature:twilightforest:graveyard`, `feature:twilightforest:well_placer`, `feature:twilightforest:fancy_well` | - |
| `twilightforest:trollsteinn` | `twilightforest:troll_cave` | - |
| `twilightforest:uberous_soil` | `twilightforest:troll_cave` | - |
| `twilightforest:uncrafting_table` | `twilightforest:medium_hollow_hill`, `feature:twilightforest:graveyard` | - |

169 items in all.

## Tables no structure claimed

- `biomeswevegone:chests/advancement/true_traveler/better_days_music_disc`
- `terralith:village/treasure/golem`
- `terralith:village/treasure/emerald`
- `terralith:village/treasure/diamond`
- `terralith:mage/small_common_flowers`
- `terralith:royal_jelly`
- `twilightforest:useless`
- `twilightforest:well`
- `twilightforest:chests/suspicious_stew`
- `yungscavebiomes:archaeology/sand_snapper_loot`
