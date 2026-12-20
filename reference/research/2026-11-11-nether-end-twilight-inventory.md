# What Better Nether, Better End and Twilight Forest add (F3, 2026-11-11 to 2026-11-12)

Research for Fable week item 4 (new uses for this content), B-013 and B-022. An inventory read from the installed jars (data files, and bytecode through `tools/jar.js` and `javap`) and from `reference/dumps/`, with the pack's configs. Started 2026-11-11 by two scheduled runs and finished 2026-11-12. **Nothing here was run in game.** This report changes no config.

**ID check:** every item, block and entity ID in this report is in `reference/dumps/` (`item.txt`, `block.txt`, `entity_type.txt`; 148 checked by script from the notes, plus the ones added on 2026-11-12). Recipe types are in `recipe_type.txt`. Biome, structure, loot table and advancement IDs are not in the dumps; each one named here was confirmed as a file in its jar (`data/<mod>/worldgen/biome/`, `worldgen/structure/`, `loot_table/`, `advancement/`; 140 of 140 found). Bare IDs in a mod's section carry that mod's namespace.

## Versions

From `reference/modlist.csv`. Minecraft 1.21.1, NeoForge 21.1.265.

| Mod | ID | Version |
|---|---|---|
| Better Nether | `betternether` | 21.0.30 |
| Better End | `betterend` | 21.0.39 |
| The Twilight Forest | `twilightforest` | 4.8.3345 |
| BCLib (the BetterX library: alloying and anvil recipes) | `bclib` | 21.0.28 |
| YUNG's Better Nether Fortresses | `betterfortresses` | 1.21.1-NeoForge-3.1.5 |
| YUNG's Better End Island | `betterendisland` | 1.21.1-NeoForge-3.1.2 |
| Dynamic Trees add-ons | `dtbetternether`, `dtbetterend`, `dttwilightforest` | 2.2.0, 2.2.0, 1.0.0 |
| InControl | `incontrol` | 1.21-10.3.1 |

## Summary

- **The pack changes none of it yet.** All 23 Better Nether and 27 Better End biomes and all their structures are on, the Twilight Forest portal works, and InControl's spawn and loot files are empty. Decision 0012 covers overworld biomes only; decision 0011 chose Twilight Forest's mobs and left the disabling to B-022.[^cfg]
- **Mobs:** 7 Better Nether entity types (5 mobs that spawn, plus a projectile and an ambient firefly), 6 Better End, 80 Twilight Forest (about 55 living mobs, the rest projectiles and effects). Better Nether also **adds its firefly, hydrogen jellyfish and naga to every vanilla Nether biome** through data in its jar.[^bn-spawn]
- **Materials:** cincinnasite and nether ruby (Nether); thallasium, terminite, aeternium, amber, crystals and ender shards (End); ironwood, steeleaf, knightmetal, fiery ingots, carminite, arctic fur and naga scales (Twilight Forest).
- **Foods** read from code: 9 in Better Nether, 13 in Better End, about 35 in Twilight Forest. Twilight Forest's **oreberries are not foods**: they smelt to iron, gold and copper nuggets, one each. The **essence berry** is a right-click XP source.[^tf-food]
- **Stations:** the Cincinnasite Forge (a smelting furnace), the End Stone Smelter (BCLib alloying, with extra ingots from vanilla ores), the Infusion Pedestal ritual (48 recipes), BCLib anvils with hammers, Twilight Forest's Uncrafting Table, drying racks, Cinder Furnace and four magic tree cores.
- **Bosses:** only Twilight Forest has them (nine, plus an unfinished final boss). Better End keeps the vanilla dragon fight; Better Nether has none.
- **Locks:** Twilight Forest gates its own content three ways, all by advancements and all in data files: an advancement chain, biome debuffs and structure locks.
- **Risks for the pack's economy** (for item 4 and the market): renewable metal from oreberries and from the Cinder Furnace's output multiplier, extra ingots from the End Stone Smelter, gear recycled to nuggets in Better End, the Uncrafting Table, Better Nether mobs dropping wither skeleton skulls, and the essence berry's XP.

## Mobs and where they spawn now

### Better Nether

In Better Nether's own biomes (weight, group size):[^bn-spawn]

| Mob | Group | Where | Weight; size | Drops |
|---|---|---|---|---|
| `firefly` | ambient | all 23 biomes | 5 (15 in `gloomwood`, `nether_grasslands`); 1-3 | `minecraft:glowstone_dust` |
| `hydrogen_jellyfish` | ambient | all 23 | 5; 2-6 | none (no loot table) |
| `flying_pig` | ambient | `crimson_glowing_woods`, `crimson_pinewood`, `wart_forest`, `wart_forest_edge` | 20; 2-4 | `minecraft:porkchop` |
| `jungle_skeleton` | monster | `nether_jungle` | 40; 2-4 | arrows, bones |
| `naga` | monster | 19 biomes: not the two crimson woods or the wart forests | 8 (20 in `gravel_desert`); 3-5 | coal, bones, `minecraft:wither_skeleton_skull` |
| `skull` | monster | all 23 | 2; 2-4 | coal, bones, `minecraft:wither_skeleton_skull` |

In **vanilla Nether biomes**, the jar's `wover/worldgen/biome_modifications/entities.json` and `crimson_forest_entities.json` add the firefly (5; 15 in the crimson forest), hydrogen jellyfish (5) and naga (8; not in the crimson forest). Only a datapack override or InControl changes this. No Better Nether mob drops a Better Nether item, and none is a boss. `naga_projectile` is the naga's shot.

### Better End

| Mob | Group | Where (weight) | Drops |
|---|---|---|---|
| `end_slime` | monster | `amber_land` (30), `chorus_forest` (5), `megalake`, `megalake_grove` (5), `foggy_mushroomland` (3); 1-2 | `minecraft:slime_ball` |
| `shadow_walker` | monster | `shadow_forest` (80; 2-4), which also spawns phantoms (1) | nothing |
| `silk_moth` | ambient | `blossoming_spires` (5; 1-2) | `silk_fiber` |
| `dragonfly` | ambient | `foggy_mushroomland` (80), `megalake` (50), `megalake_grove` (20) | nothing |
| `end_fish` | water | `foggy_mushroomland`, `megalake`, `megalake_grove`, `sulphur_springs` | `end_fish_raw` |
| `cubozoa` | water | the same four | `gelatine` |

Endermen spawn in 20 Better End biomes, heavily (50) in `dust_wastelands`, `neon_oasis` and `painted_mountains`.[^be-spawn]

### Twilight Forest

All in its own dimension; nothing spawns in the overworld.[^tf-spawn]

- **Open biomes:** `deer`, `boar`, `bighorn_sheep`, `dwarf_rabbit`, `squirrel`, `tiny_bird` and `raven` in the 11 forest-type biomes (`forest`, `dense_forest`, `firefly_forest`, `enchanted_forest`, `clearing`, `oak_savannah`, `mushroom_forest`, `dense_mushroom_forest`, `highlands`, `lake`, `stream`); `kobold` in `dark_forest`, `underground`, `highlands_underground` (10; 1-3); `skeleton_druid` in `spooky_forest` and `dark_forest` (5); `mist_wolf` and `king_spider` in `dark_forest`; `mosquito_swarm` in `swamp`; `yeti` and `winter_wolf` in `snowy_forest`; `penguin` in `glacier`.
- **Inside structures only** (`controlled_spawns` in the structure files): small hollow hill: `redcap`, `kobold`, `swarm_spider`; medium: plus `redcap_sapper`, `fire_beetle`, `slime_beetle`; large: `redcap`, `redcap_sapper`, `wraith`, the three beetles (`pinch_beetle` too); `lich_tower`: `rising_zombie`, `death_tome`; `labyrinth`: `minotaur`, `maze_slime`, beetles; `knight_stronghold`: `blockchain_goblin`, `lower_goblin_knight`, `helmet_crab`, `redcap_sapper`, `kobold`; `dark_tower`: `carminite_golem`, `carminite_ghastling`, `carminite_ghastguard`, `carminite_broodling`; `troll_cave`: `troll`, `giant_miner`, `armored_giant`; `giant_house`: both giants; `yeti_cave`: `yeti`; `aurora_palace`: `snow_guardian`, `stable_ice_core`, `unstable_ice_core`.
- **Drops with Twilight Forest items** (beyond the bosses): `winter_wolf`, `yeti`: `arctic_fur`; goblin knights, `blockchain_goblin`, `helmet_crab`: `armor_shard`; `minotaur`: `raw_meef`, `maze_map_focus`; `maze_slime`: `maze_slime_ball`, `charm_of_keeping_1`; `towerwood_borer`: `borer_essence`; giants: `giant_pickaxe`, `giant_sword`; `carminite_golem`: `towerwood`; `deer`: `raw_venison`, `minecraft:leather`; `raven`: `raven_feather`.[^tf-loot]
- **Transformation powder** (`transformation_powder`, `data_maps/entity_type/transformation_powder.json`) converts vanilla mobs to Twilight Forest ones and back: bat and raven, cow and deer, pig and boar, rabbit and dwarf rabbit, sheep and bighorn sheep, parrot and tiny bird, wolf and hostile wolf, vex and wraith, witch and skeleton druid, spider and hedge spider, cave spider and swarm spider, slime and maze slime, silverfish and towerwood borer, chicken and penguin, ghast and carminite ghastguard, zombified piglin and minotaur. It gives the pack's chosen mobs with no spawn rule at all, and it is chest loot only (hollow hills, graveyard).[^tf-loot]

## Materials

| Mod | Material | Source | Tags |
|---|---|---|---|
| Better Nether | `cincinnasite` (shard), `cincinnasite_ingot`, `cincinnasite_forged` | ore; smelt or blast the shard or ore | none `c:` found |
| Better Nether | `nether_ruby`, `nether_ruby_block` | ore; city chest loot | `c:gems/ruby`, `c:ores/ruby`, `c:storage_blocks/ruby` |
| Better Nether | blue obsidian, crying and weeping obsidian, quartz glass | blocks, blasting | |
| Better End | `thallasium_raw`, `thallasium_ingot`, `thallasium_nugget` | ore, smelting | |
| Better End | `terminite_ingot`, `terminite_nugget` | alloying (iron or thallasium with ender dust) | |
| Better End | `aeternium_ingot` | alloying | |
| Better End | `amber_gem`, `raw_amber`, `crystal_shards`, `aurora_crystal`, `ender_shard`, `ender_dust`, `crystalline_sulphur`, `eternal_crystal` | ores, plants, anvil (shard to dust), infusion | |
| Better End | `silk_fiber`, `gelatine`, `hydralux_petal`, `leather_stripe` | mobs, plants, crafting | |
| Twilight Forest | `raw_ironwood`, `ironwood_ingot` | crafted from `minecraft:raw_iron`, `liveroot` and a gold nugget, then smelted; loot | `c:raw_materials/ironwood`, `c:ingots/ironwood` |
| Twilight Forest | `steeleaf_ingot` | chest loot only in the jar's data (hollow hills, labyrinth, stronghold, dark tower; no recipe or block drop makes it) | `c:ingots/steeleaf` |
| Twilight Forest | `armor_shard`, `armor_shard_cluster`, `knightmetal_ingot` | knight stronghold mobs | `c:raw_materials/knightmetal`, `c:ingots/knightmetal` |
| Twilight Forest | `fiery_blood`, `fiery_tears`, `fiery_ingot` | hydra, ur-ghast | `c:ingots/fiery` |
| Twilight Forest | `carminite` | ur-ghast, dark tower | `c:gems/carminite` |
| Twilight Forest | `wrought_iron_bar`, `copper_nugget` | crafting | `c:ingots/wrought_iron`, `c:nuggets/copper` |
| Twilight Forest | `arctic_fur`, `alpha_yeti_fur`, `naga_scale`, `raven_feather`, `borer_essence`, `tanned_leather`, `tannin` | mobs, bosses, drying | |

Each Twilight Forest metal also has a storage block (`ironwood_block`, `steeleaf_block`, `knightmetal_block`, `fiery_block`, `carminite_block`, `arctic_fur_block`). The Better End metal recipes are BCLib `alloying` (8 recipes) and `smithing` (21, the anvil); their formats were not read.[^be-recipes]

## Crops and growing plants

- **Better Nether:** plants with an `age` state: `agave`, `barrel_cactus`, `black_apple`, `bone_mushroom`, `feather_fern`, `ink_bush`, `magma_flower`, `orange_mushroom`; seeds `black_apple_seed`, `eye_seed`, `golden_lumabus_seed`, `ink_bush_seed`, `lucis_spore`, `lumabus_seed`.[^bn-data]
- **Better End:** `amber_root_seed`, `blossom_berry_seed`, `blue_vine_seed`, `bulb_vine_seed`, `cave_pumpkin_seed`, `chorus_mushroom_seed`, `end_lily_seed`, `end_lotus_seed`, `glowing_pillar_seed`, `lanceleaf_seed`, `lumecorn_seed`, `shadow_berry`, `hydralux_sapling`, `sulphur_crystal` (grows in 3 stages), and its own chorus flower.[^be-data]
- **Twilight Forest:** eight berry bushes (`raspberry_bush`, `blackberry_bush`, `blueberry_bush`, `maloberry_bush`, `duskberry_bush`, `skyberry_bush`, `blightberry_bush`, `stingberry_bush`) and torchberries; four **oreberry** bushes (`iron_oreberry`, `gold_oreberry`, `copper_oreberry`, `essence_oreberry`) giving `iron_berry`, `gold_berry`, `copper_berry` and `essence_berry`. Each metal berry smelts (200 ticks) or blasts (100 ticks) to **one nugget**: `minecraft:iron_nugget`, `minecraft:gold_nugget`, `twilightforest:copper_nugget`.[^tf-oreberry] Magic saplings (`time_sapling`, `transformation_sapling`, `mining_sapling`, `sorting_sapling`) are loot only (`tree_cache`); `magic_beans` (troll cave loot) grow the beanstalk the `beanstalk` advancement names.

## Foods

Edibility and values are set in code, so each line below was read from bytecode (the item registry classes, `ItemBlackApple`, `StackableEffectItem`, `EssenceBerryItem`). Values are hunger points and the saturation modifier; effect durations in ticks where the code gives ticks.[^food-code]

**Better Nether** (`NetherItems.registerFood`, `registerMedicine`, `ItemBowlFood`):
- `black_apple`: 6, 0.5, Regeneration 60 ticks.
- `hook_mushroom_cooked`: 4, 0.4.
- `stalagnate_bowl_wart`: cooked chicken's values; `stalagnate_bowl_mushroom`: mushroom stew's; `stalagnate_bowl_apple`: apple's (vanilla `Foods` constants). `stalagnate_bowl` is the empty bowl.
- `agave_medicine`, `herbal_medicine`: no hunger, Regeneration, stack to 16 (arguments 40, 2 and 10, 5; which is duration and which level was not read).
- Not foods: `agave_leaf` (a plain item).
- Brewing: the `nether_brewing_stand` and a brewing registry using `barrel_cactus` and `hook_mushroom` with Awkward potions; Healing is the only result named in the class (the exact pairs were not read).

**Better End** (`EndItems.registerEndFood`, `registerEndDrink`):
- `shadow_berry_raw` 4, 0.5; `shadow_berry_cooked` 6, 0.7; `shadow_berry_jelly` 6, 0.8, Night Vision 400 ticks.
- `sweet_berry_jelly` 8, 0.7; `blossom_berry_jelly` 8, 0.7; `blossom_berry`: apple's values.
- `amber_root_raw` 2, 0.8; `chorus_mushroom_raw` 3, 0.5; `chorus_mushroom_cooked` and `bolux_mushroom_cooked`: mushroom stew's values; `cave_pumpkin_pie`: pumpkin pie's.
- `end_fish_raw`: salmon's values; `end_fish_cooked`: cooked salmon's.
- `umbrella_cluster_juice`: a drink, 5, 0.7.
- Not foods by these registries: `lumecorn_rod`, `raw_amber`, `gelatine`, `hydralux_petal`, `end_lily_leaf`.

**Twilight Forest** (`TFItems`):
- Meat: `raw_venison` 2, 0.3; `cooked_venison` 6, 0.6; `raw_meef` 2, 0.2; `cooked_meef` 7, 0.6; `hydra_chop` 18, 2.0, Regeneration 100 ticks; `meef_stroganoff` 14, 1.2, always edible, Fire Resistance 3600 and Strength 2400 ticks (eating it completes `progress_labyrinth`).
- Jerky (made on the drying rack): `beef_jerky`, `pork_jerky`, `venison_jerky`, `meef_jerky` 6, 1.18; `mutton_jerky`, `salmon_jerky` 4, 1.35; `chicken_jerky` 4, 1.075; `rabbit_jerky` 4, 0.925; `cod_jerky` 4, 0.875; `monster_jerky` 4, 0.275; `tropical_fish_jerky`, `fugu_jerky` 2, 0.6.
- Other: `maze_wafer` 4, 0.6; `experiment_115` 4, 0.3 (a placed cake); `berry_medley` 5, 0.6; `moss_soup` 5, 0.6; `shika_senbei` 4, 1.0; `gelatinous_slime_drop` 1, 0.2, Speed 600 ticks; `gelatinous_maze_slime_drop` 2, 0.3, Resistance 600 ticks.
- Berries (`StackableEffectItem`: 1, 0.4, fast to eat; effects stack with repeated eating): `raspberry`, `blueberry`, `blackberry`, `maloberry` plain; `blightberry` Regeneration, Poison, Wither; `duskberry` Night Vision, Blindness; `skyberry` Jump Boost, Slowness; `stingberry` Strength, Mining Fatigue (the numbers in the code, 3 to 15, are in the class's own units, not read).
- `torchberries`: 0 hunger, always edible, Glowing (75% chance).
- **Not foods:** `iron_berry`, `gold_berry`, `copper_berry` (plain items, smelted to nuggets); `essence_berry` (right-click: consumes one and drops an XP orb worth 6 to 19).[^tf-food]

## Working blocks and machines

Sorted from the appendix's name-matched lists using the mod concepts and the classes. Wood-type crafting tables, chests, barrels and trapped chests are plain vanilla equivalents and are left out; so are metal storage blocks and stone or wood pedestals (Better End's `*_pedestal` family holds and shows an item; `cincinnasite_pedestal` is decoration).[^stations]

**Better Nether**
- `cincinnasite_forge`: a furnace that runs vanilla **smelting** recipes (`BlockEntityForge` extends the furnace block entity with `RecipeType.SMELTING`), with its own EMI and JEI category.
- `cincinnasite_anvil`: an anvil (whether it takes BCLib anvil recipes was not read).
- `nether_brewing_stand`: a brewing stand with Better Nether's brews.
- `pig_statue_respawner`: sets the player's respawn point (`setRespawnPosition`), charged with glowstone; a Nether respawn alternative to the respawn anchor.
- `netherrack_furnace`, `basalt_furnace`, `blackstone_furnace`: furnaces in Nether stones.
- `smoker` (`betternether:smoker`): by name only; not read.

**Better End**
- `end_stone_smelter`: runs BCLib **alloying**: terminite, aeternium and thallasium alloys, and extra copper, iron and gold ingots from vanilla ores or raw metal, and netherite scrap from ancient debris.
- `infusion_pedestal`: a ritual, the input in the centre and up to eight catalysts on pedestals around it; 48 `betterend:infusion` recipes (about 38 enchanted books, crystalite armour and elytra, eternal crystal, runed flavolite, enchanted petal and membrane).
- `thallasium_anvil`, `terminite_anvil`, `aeternium_anvil`: BCLib anvil recipes (21) that need a hammer of a given tier (`iron_hammer` to `aeternium_hammer`) and turn ingots into tool heads and plates.
- `eternal_pedestal`: with an `eternal_crystal`, lights an Eternal Portal to the overworld.
- Furnaces: `end_stone_furnace`, `flavolite_furnace`, `violecite_furnace`, `sulphuric_rock_furnace`, `umbralith_furnace`, `azure_jadestone_furnace`, `sandy_jadestone_furnace`, `virid_jadestone_furnace`.
- Smithing-table upgrades (29) assemble tools from heads and handles; smelting also **recycles Better End gear to nuggets**.

**Twilight Forest**
- `uncrafting_table`: reverses crafting recipes for XP (`uncraftingXpCostMultiplier = 1.0`), and holds special uncrafting recipes (3, `twilightforest:uncrafting`) and repairs; a ban list and a `twilightforest:banned_uncraftables` tag control it. Chest loot in hollow hills and the graveyard.
- Drying racks, one per wood (`oak_drying_rack` to `warped_drying_rack`, 18 in all): `twilightforest:drying`, 20 recipes: the jerkies, `tanned_leather`, `stale_bread`, the gelatinous drops, kelp, sponge, mud to clay, sapling to dead bush.
- `cinder_furnace`: a furnace whose **output multiplies with nearby logs** (`getCurrentSmeltMultiplier`, `countNearbyLogs`, `canMultiply`), turning them into `cinder_log` and `cinder_wood` as it works. The multiplier's size and which inputs qualify were not read.
- Magic tree cores, each with a range of 16 in the common config: `time_log_core` speeds up ticking blocks around it (a `TIME_CORE_EXCLUDED` tag opts blocks out); `transformation_log_core` turns the biome around it into `enchanted_forest`; `mining_log_core` pulls ores toward itself like the `ore_magnet`; `sorting_log_core` moves items between nearby inventories by matching items.
- `trophy_pedestal`: placing a trophy on it completes `progress_trophy_pedestal` (trigger `twilightforest:placed_on_trophy_pedestal`).
- Dark tower mechanisms (structure blocks, behaviour from names and block entity classes, not read in detail): `carminite_builder`, `carminite_reactor`, `ghast_trap` (part of the ur-ghast fight), `antibuilder`, `vanishing_block`, `reappearing_block`, `locked_vanishing_block` (probably opened by `tower_key`; not read), `fire_jet`, `encased_fire_jet`, `encased_smoker`, `smoker`.
- Boss spawners: `naga_boss_spawner`, `lich_boss_spawner`, `minoshroom_boss_spawner`, `hydra_boss_spawner`, `knight_phantom_boss_spawner`, `ur_ghast_boss_spawner`, `alpha_yeti_boss_spawner`, `snow_queen_boss_spawner`, `final_boss_boss_spawner`.

## Bosses and loot

Twilight Forest only; with `bossesSpawnDropChests = true` the drops go into a chest where the boss spawned.[^cfg][^tf-loot]

| Boss | Entity | Structure | Loot |
|---|---|---|---|
| Naga | `naga` | `naga_courtyard` | `naga_scale`, trophy |
| Lich | `lich` | `lich_tower` | one of `twilight_scepter`, `lifedrain_scepter`, `zombie_scepter`, `fortification_scepter`; golden gear, ender pearls, `exanimate_essence`, trophy |
| Minoshroom | `minoshroom` | `labyrinth` | `meef_stroganoff`, `diamond_minotaur_axe`, trophy |
| Hydra | `hydra` | `hydra_lair` | `hydra_chop`, `fiery_blood`, trophy |
| Knight phantoms | `knight_phantom` | `knight_stronghold` | knightmetal sword, pickaxe and axe, `phantom_helmet`, `phantom_chestplate`, trophy |
| Ur-ghast | `ur_ghast` | `dark_tower` | `carminite`, `fiery_tears`, trophy |
| Alpha yeti | `alpha_yeti` | `yeti_cave` | `alpha_yeti_fur`, `ice_bomb`, trophy |
| Snow queen | `snow_queen` | `aurora_palace` | `triple_bow`, `seeker_bow`, trophy |
| Quest ram | `quest_ram` | `quest_grove` | `crumble_horn`, a bundle, resource blocks, trophy |
| (final boss) | `plateau_boss` | `final_castle` | empty table: unfinished upstream |

**Chest loot of note** (about 45 Twilight Forest tables): `ore_magnet`, `ore_meter`, `transformation_powder`, `magic_map`, `moonworm_queen`, `peacock_feather_fan`, `pocket_watch`, `uncrafting_table` (hollow hills, graveyard); ironwood and steeleaf ingots and gear, `maze_wafer`, `mazebreaker_pickaxe` (labyrinth, stronghold); arctic gear, `ice_bow`, `ender_bow`, `ice_sword`, `glass_sword` (aurora palace); `tower_key`, `experiment_115` (dark tower); `magic_beans`, `trollsteinn`, `lamp_of_cinders` (troll caves); charms of life and keeping; the magic saplings (`tree_cache`); jerky, `tanned_leather`, `tannin` and a drying rack (camps); `crown_splinter` and potion flasks (lich tower).

**Better Nether chests** (7 tables): cities hold blue, crying and weeping obsidian, `cincinnasite_ingot`, `nether_ruby`, the bowl and cincinnasite-diamond smithing templates and three music discs; `city_surprise` adds `nether_ruby_block` and `flaming_ruby_chestplate`; the library adds ruby pickaxes, the flaming ruby template and `nether_brewing_stand`; the wither towers hold cincinnasite, ruby and flaming ruby gear; the ghast hive holds `black_apple`. The three smithing templates appear in loot (whether they also have recipes was not checked).[^bn-data]

**Better End chests:** `common`, `biome` and one table each for `chorus_forest`, `foggy_mushroomland`, `lantern_woods`, `shadow_forest`, `umbrella_jungle`: six music discs, thallasium ingots, raw metal and tools, `terminite_ingot`, `aeternium_ingot`, `ender_shard`, `aurora_crystal`, `amber_gem`, `flavolite_runed`, the handle template, and that biome's planks, sapling and plant. The End village tables hold every smithing template, `eternal_crystal`, `flavolite_runed_eternal`, tool parts and food. Fishing adds `end_fish_raw`, junk, and treasure (`terminite_sword_blade`, `terminite_forged_plate`, `menger_sponge`).[^be-data] Better End has no boss of its own: `generator.json` keeps `has_dragon_fights = true`, so the vanilla dragon stays, on YUNG's redesigned island.

## Structures

- **Better Nether** (11): `altars`, `gardens`, `ghast_hive`, `jungle_temples`, `mega_lava_lake`, `nether_city`, `pillars`, `portals`, `pyramid`, `respawn_points`, `spawn_altar_ladder`; a `city_avoids` tag keeps other structures out of cities. YUNG's Better Nether Fortresses replaces the vanilla fortress.
- **Better End** (14): `end_bridge`, `end_lake`, `end_lake_normal`, `end_lake_rare`, `end_village`, `eternal_portal`, `giant_ice_star`, `giant_mossy_glowshroom`, `megalake`, `megalake_small`, `mountain`, `painted_mountain`, `small_island`, `sulphuric_cave`. By name and loot tables, `end_village` holds loot and `eternal_portal` is the portal ruin; the rest look like terrain features (not read further). YUNG's Better End Island redesigns the central island, and `generator.json` has Better End's own `generate_central_island`, `replace_portal` and `replace_pillars` all `true` too (the clash is an open question in the Better End concept).
- **Twilight Forest** (21): the landmarks `naga_courtyard`, `lich_tower`, `labyrinth`, `hydra_lair`, `knight_stronghold`, `dark_tower`, `yeti_cave`, `aurora_palace`, `troll_cave`, `giant_house`, `final_castle`, `small_hollow_hill`, `medium_hollow_hill`, `large_hollow_hill`, `hedge_maze`, `quest_grove`, `mushroom_tower` on its own `landmark_grid` placement; and `camp`, `hollow_tree`, `swamp_hollow_tree`, `fallen_trunk` on `avoid_landmark_grid`.[^tf-struct]

The spawn and spacing settings of the Better Nether and Better End structures beyond their type were not read.

## Twilight Forest's progression locks

Three layers, all driven by advancements and all data files a datapack can change.[^tf-lock]

1. **Advancement chain:** `root` (enter the dimension) > `progress_naga` > `progress_lich` > three branches: `progress_labyrinth` (eat `meef_stroganoff`) > `progress_hydra`; `progress_yeti` > `progress_glacier` (snow queen); `progress_trophy_pedestal` > `progress_knights` > `ghast_trap` > `progress_ur_ghast`. They meet at `progress_merge` > `beanstalk` > `giants` > `progress_troll` (hold `lamp_of_cinders`) > `progression_end` (reach `final_plateau`). A boss step counts on a kill, on hurting the boss, or on holding its trophy or drop.
2. **Biome debuffs** (`twilight/restrictions/`, nine files): without the advancement, a player takes an effect in the biome: `swamp` (hunger), `dark_forest` (darkness), `snowy_forest` (frost) need `progress_lich`; `fire_swamp` (fire) needs `progress_labyrinth`; `glacier` (frost) needs `progress_yeti`; `dark_forest_center` (darkness) needs `progress_knights`; `highlands` (acid rain) needs `progress_merge`; `thornlands` and `final_plateau` (acid rain) need `progress_troll`.
3. **Structure locks** (`advancements_required` in the structure files): `lich_tower` needs `progress_naga`; `labyrinth` and `yeti_cave` need `progress_lich`; `hydra_lair` needs `progress_labyrinth`; `knight_stronghold` needs `progress_trophy_pedestal`; `dark_tower` needs `progress_knights`; `aurora_palace` needs `progress_yeti`; `troll_cave` and `giant_house` need `progress_merge`; `final_castle` needs `progress_troll`. The `tfEnforcedProgression` game rule switches enforcement.

For item 5 (exclusive choices): this is a working model of "a boss gates content", data-driven and advancement-based, but it only acts inside the dimension.

## What the pack disables or changes now

Nothing, as of 2026-11-12.[^cfg]

- `minecraft/config/betternether/biomes_toggle.json`, `structures_toggle.json` and Better End's two toggle files have no `false` entry.
- `minecraft/config/twilightforest-common.toml`: `disablePortalCreation = false`, `portalUnlockedByAdvancement = ""`, `disableUncrafting = false`, `disableUncraftingTable = false`; magic core ranges at their default 16.
- `minecraft/config/incontrol/spawn.json` and `loot.json` are empty. No file under `minecraft/kubejs/`, `minecraft/datapacks/` or `defaultconfigs/` names any of the three mods.
- Decision 0012 (107 biomes off) names none of these mods' biomes; decision 0011 chose Twilight Forest's mobs and deferred the disabling to B-022.
- `minecraft/config/everycomp-entries.toml` has entries for all three mods' wood and stone types, `true` where read.
- `minecraft/config/betterend/generator.json`: `generate_central_island`, `replace_portal`, `replace_pillars` and `has_dragon_fights` all `true`.

## Points for item 4 and the economy

Not decisions; things the inventory turned up that item 4 should weigh.

- **Renewable metal:** oreberry bushes give iron, gold and copper nuggets at one per berry; the Cinder Furnace multiplies smelting output; the End Stone Smelter makes extra ingots from vanilla ores; Better End gear smelts back to nuggets. Each can sidestep the pack's processing chains and a rate-based market.
- **Free value:** the Uncrafting Table reverses any crafting recipe for XP; the essence berry gives XP; the naga and skull drop wither skeleton skulls in every Nether biome (the naga is injected into vanilla biomes).
- **Mobs without spawn rules:** transformation powder already maps 16 vanilla mobs to Twilight Forest ones.
- **Station overlap with Create** (pillar 3): the forge, smelter, infusion ritual, anvils, drying rack and Cinder Furnace all sit beside Create; none of the three mods integrates with Create's machines, though Twilight Forest tags its magic cores as `create:tree_attachments` and its fiery block as a passive boiler heater.
- **Locks to reuse:** Twilight Forest's advancement, biome and structure locks are data and can be edited, kept or removed by datapack.

## Not confirmed or not read

- BCLib's `alloying` and `smithing` recipe formats; the exact alloying inputs and ratios.
- Better Nether brewing pairs beyond the two ingredients; `registerMedicine`'s argument meanings; whether `cincinnasite_anvil` takes BCLib anvil recipes; what `betternether:smoker` and `twilightforest:smoker` do.
- Better Nether and Better End structure spawn and spacing settings.
- The Cinder Furnace's multiplier size and the qualifying inputs; the berry effect units in `StackableEffectItem`; the dark tower blocks' behaviour in detail.
- Where oreberry bushes generate (worldgen features were not read).
- What the three Dynamic Trees add-ons change beyond replacing these mods' trees (see their concepts), and YUNG's two mods beyond their concepts.
- Better End's `smithing templates` and Better Nether's three templates: recipes not checked.

## Appendix: IDs by mod, from `reference/dumps/`

Every ID here is in `entity_type.txt`, `item.txt` or `block.txt` (written without its namespace, which is the heading). Items that are also blocks are counted but not listed: read them in `block.txt`. Groups are a first sort by name pattern from a script, not a reading of what each item does.

### `betternether`

Counts: 7 entity types, 687 items (81 with no block of the same ID), 648 blocks, 0 fluids.

**Entity types (7):** `firefly`, `flying_pig`, `hydrogen_jellyfish`, `jungle_skeleton`, `naga`, `naga_projectile`, `skull`

**Armour (12):** `cincinnasite_boots`, `cincinnasite_chestplate`, `cincinnasite_helmet`, `cincinnasite_leggings`, `flaming_ruby_boots`, `flaming_ruby_chestplate`, `flaming_ruby_helmet`, `flaming_ruby_leggings`, `nether_ruby_boots`, `nether_ruby_chestplate`, `nether_ruby_helmet`, `nether_ruby_leggings`

**Tools and weapons (16):** `cincinnasite_axe`, `cincinnasite_hoe`, `cincinnasite_pickaxe`, `cincinnasite_shears`, `cincinnasite_shovel`, `cincinnasite_sword`, `flaming_ruby_axe`, `flaming_ruby_hoe`, `flaming_ruby_pickaxe`, `flaming_ruby_shovel`, `flaming_ruby_sword`, `nether_ruby_axe`, `nether_ruby_hoe`, `nether_ruby_pickaxe`, `nether_ruby_shovel`, `nether_ruby_sword`

**Smithing and upgrades (3):** `bowl_upgrade_smithing_template`, `cincinnasite_diamond_upgrade_smithing_template`, `flaming_ruby_upgrade_smithing_template`

**Food and drink (13):** `agave_leaf`, `agave_medicine`, `hook_mushroom_cooked`, `mushroom_fir_boat`, `mushroom_fir_chest_boat`, `nether_mushroom_boat`, `nether_mushroom_chest_boat`, `spawn_egg_hydrogen_jellyfish`, `stalagnate_bowl_apple`, `stalagnate_bowl_mushroom`, `stalagnate_bowl_wart`, `wart_boat`, `wart_chest_boat`

**Metals, gems and dusts (9):** `cincinnasite`, `cincinnasite_axe_diamond`, `cincinnasite_hoe_diamond`, `cincinnasite_ingot`, `cincinnasite_pickaxe_diamond`, `cincinnasite_shovel_diamond`, `cincinnasite_sword_diamond`, `lapis_pile`, `nether_ruby`

**Music discs and trophies (3):** `music_disc_gloom_wisps`, `music_disc_gloom_woods`, `music_disc_gloomsculk`

**Other items with no block (25):** `anchor_tree_boat`, `anchor_tree_chest_boat`, `crimson_boat`, `crimson_chest_boat`, `gloomwood_boat`, `gloomwood_chest_boat`, `glowstone_pile`, `herbal_medicine`, `nether_reed_chest_raft`, `nether_reed_raft`, `nether_sakura_boat`, `nether_sakura_chest_boat`, `rubeus_boat`, `rubeus_chest_boat`, `spawn_egg_firefly`, `spawn_egg_flying_pig`, `spawn_egg_jungle_skeleton`, `spawn_egg_naga`, `spawn_egg_skull`, `stalagnate_boat`, `stalagnate_chest_boat`, `warped_boat`, `warped_chest_boat`, `willow_boat`, `willow_chest_boat`

**Blocks whose names suggest a working block (53; by name only, unchecked):** `anchor_tree_barrel`, `anchor_tree_chest`, `anchor_tree_crafting_table`, `basalt_furnace`, `blackstone_furnace`, `bone_block`, `cincinnasite_anvil`, `cincinnasite_block`, `cincinnasite_forge`, `cincinnasite_forged`, `cincinnasite_pedestal`, `crimson_barrel`, `crimson_chest`, `crimson_crafting_table`, `gloomwood_barrel`, `gloomwood_chest`, `gloomwood_crafting_table`, `gloomwood_dark_barrel`, `gloomwood_dark_chest`, `gloomwood_dark_crafting_table`, `mushroom_fir_barrel`, `mushroom_fir_chest`, `mushroom_fir_crafting_table`, `mushroom_fir_trimmed_chest`, `nether_brewing_stand`, `nether_mushroom_barrel`, `nether_mushroom_chest`, `nether_mushroom_crafting_table`, `nether_reed_barrel`, `nether_reed_chest`, `nether_reed_crafting_table`, `nether_ruby_block`, `nether_sakura_barrel`, `nether_sakura_chest`, `nether_sakura_crafting_table`, `netherrack_furnace`, `pig_statue_respawner`, `rubeus_barrel`, `rubeus_chest`, `rubeus_crafting_table`, `smoker`, `stalagnate_barrel`, `stalagnate_chest`, `stalagnate_crafting_table`, `warped_barrel`, `warped_chest`, `warped_crafting_table`, `wart_barrel`, `wart_chest`, `wart_crafting_table`, `willow_barrel`, `willow_chest`, `willow_crafting_table`

### `betterend`

Counts: 6 entity types, 826 items (143 with no block of the same ID), 715 blocks, 0 fluids.

**Entity types (6):** `cubozoa`, `dragonfly`, `end_fish`, `end_slime`, `shadow_walker`, `silk_moth`

**Armour (18):** `aeternium_boots`, `aeternium_chestplate`, `aeternium_helmet`, `aeternium_leggings`, `crystalite_boots`, `crystalite_chestplate`, `crystalite_helmet`, `crystalite_leggings`, `elytra_armored`, `elytra_crystalite`, `terminite_boots`, `terminite_chestplate`, `terminite_helmet`, `terminite_leggings`, `thallasium_boots`, `thallasium_chestplate`, `thallasium_helmet`, `thallasium_leggings`

**Tools and weapons (22):** `aeternium_axe`, `aeternium_hammer`, `aeternium_hoe`, `aeternium_pickaxe`, `aeternium_shovel`, `aeternium_sword`, `diamond_hammer`, `golden_hammer`, `iron_hammer`, `netherite_hammer`, `terminite_axe`, `terminite_hammer`, `terminite_hoe`, `terminite_pickaxe`, `terminite_shovel`, `terminite_sword`, `thallasium_axe`, `thallasium_hammer`, `thallasium_hoe`, `thallasium_pickaxe`, `thallasium_shovel`, `thallasium_sword`

**Smithing and upgrades (10):** `aeternium_upgrade_smithing_template`, `enchanted_membrane`, `enchanted_petal`, `handle_attachment_smithing_template`, `leather_handle_attachment_smithing_template`, `netherite_upgrade_smithing_template`, `plate_upgrade_smithing_template`, `terminite_upgrade_smithing_template`, `thallasium_upgrade_smithing_template`, `tool_assembly_smithing_template`

**Food and drink (20):** `blossom_berry`, `blossom_berry_jelly`, `bolux_mushroom_cooked`, `bucket_cubozoa`, `bucket_end_fish`, `cave_pumpkin_pie`, `chorus_mushroom_cooked`, `chorus_mushroom_raw`, `end_fish_cooked`, `end_fish_raw`, `jellyshroom_boat`, `jellyshroom_chest_boat`, `lumecorn_rod`, `raw_amber`, `shadow_berry_cooked`, `shadow_berry_jelly`, `shadow_berry_raw`, `spawn_egg_end_fish`, `spawn_egg_shadow_walker`, `sweet_berry_jelly`

**Metals, gems and dusts (35):** `aeternium_axe_head`, `aeternium_forged_plate`, `aeternium_hammer_head`, `aeternium_hoe_head`, `aeternium_ingot`, `aeternium_pickaxe_head`, `aeternium_shovel_head`, `aeternium_sword_blade`, `aeternium_sword_handle`, `amber_gem`, `amber_root_raw`, `crystal_shards`, `crystalline_sulphur`, `ender_dust`, `ender_shard`, `eternal_crystal`, `terminite_axe_head`, `terminite_forged_plate`, `terminite_hoe_head`, `terminite_ingot`, `terminite_nugget`, `terminite_pickaxe_head`, `terminite_shovel_head`, `terminite_sword_blade`, `terminite_sword_handle`, `thallasium_axe_head`, `thallasium_forged_plate`, `thallasium_hoe_head`, `thallasium_ingot`, `thallasium_nugget`, `thallasium_pickaxe_head`, `thallasium_raw`, `thallasium_shovel_head`, `thallasium_sword_blade`, `thallasium_sword_handle`

**Music discs and trophies (6):** `music_disc_ender_hollow`, `music_disc_endseeker`, `music_disc_eo_dracona`, `music_disc_grasping_at_stars`, `music_disc_moonlit_undercurrents`, `music_disc_strange_and_alien`

**Other items with no block (32):** `dragon_tree_boat`, `dragon_tree_chest_boat`, `end_lily_leaf`, `end_lily_leaf_dried`, `end_lotus_chest_raft`, `end_lotus_raft`, `gelatine`, `glowing_bulb`, `helix_tree_boat`, `helix_tree_chest_boat`, `hydralux_petal`, `lacugrove_boat`, `lacugrove_chest_boat`, `leather_stripe`, `leather_wrapped_stick`, `lucernia_boat`, `lucernia_chest_boat`, `mossy_glowshroom_boat`, `mossy_glowshroom_chest_boat`, `pythadendron_boat`, `pythadendron_chest_boat`, `silk_fiber`, `silk_moth_matrix`, `spawn_egg_cubozoa`, `spawn_egg_dragonfly`, `spawn_egg_end_slime`, `spawn_egg_silk_moth`, `tenanea_boat`, `tenanea_chest_boat`, `umbrella_cluster_juice`, `umbrella_tree_boat`, `umbrella_tree_chest_boat`

**Blocks whose names suggest a working block (83; by name only, unchecked):** `aeternium_anvil`, `aeternium_block`, `amber_block`, `andesite_pedestal`, `azure_jadestone_furnace`, `azure_jadestone_pedestal`, `charcoal_block`, `diorite_pedestal`, `dragon_bone_block`, `dragon_tree_barrel`, `dragon_tree_chest`, `dragon_tree_crafting_table`, `end_lotus_barrel`, `end_lotus_chest`, `end_lotus_crafting_table`, `end_portal_block`, `end_stone_furnace`, `end_stone_smelter`, `ender_block`, `eternal_pedestal`, `flavolite_furnace`, `flavolite_pedestal`, `granite_pedestal`, `helix_tree_barrel`, `helix_tree_chest`, `helix_tree_crafting_table`, `hydralux_petal_block`, `hydralux_petal_block_black`, `hydralux_petal_block_blue`, `hydralux_petal_block_brown`, `hydralux_petal_block_cyan`, `hydralux_petal_block_gray`, `hydralux_petal_block_green`, `hydralux_petal_block_light_blue`, `hydralux_petal_block_light_gray`, `hydralux_petal_block_lime`, `hydralux_petal_block_magenta`, `hydralux_petal_block_orange`, `hydralux_petal_block_pink`, `hydralux_petal_block_purple`, `hydralux_petal_block_red`, `hydralux_petal_block_white`, `hydralux_petal_block_yellow`, `infusion_pedestal`, `jellyshroom_barrel`, `jellyshroom_chest`, `jellyshroom_crafting_table`, `lacugrove_barrel`, `lacugrove_chest`, `lacugrove_crafting_table`, `lucernia_barrel`, `lucernia_chest`, `lucernia_crafting_table`, `mossy_glowshroom_barrel`, `mossy_glowshroom_chest`, `mossy_glowshroom_crafting_table`, `neon_cactus_block`, `purpur_pedestal`, `pythadendron_barrel`, `pythadendron_chest`, `pythadendron_crafting_table`, `quartz_pedestal`, `sandy_jadestone_furnace`, `sandy_jadestone_pedestal`, `smaragdant_crystal_pedestal`, `sulphuric_rock_furnace`, `sulphuric_rock_pedestal`, `tenanea_barrel`, `tenanea_chest`, `tenanea_crafting_table`, `terminite_anvil`, `terminite_block`, `thallasium_anvil`, `thallasium_block`, `umbralith_furnace`, `umbralith_pedestal`, `umbrella_tree_barrel`, `umbrella_tree_chest`, `umbrella_tree_crafting_table`, `violecite_furnace`, `violecite_pedestal`, `virid_jadestone_furnace`, `virid_jadestone_pedestal`

### `twilightforest`

Counts: 80 entity types, 660 items (265 with no block of the same ID), 523 blocks, 0 fluids.

**Entity types (80):** `adherent`, `alpha_yeti`, `armored_giant`, `bighorn_sheep`, `blockchain_goblin`, `boar`, `carminite_broodling`, `carminite_ghastguard`, `carminite_ghastling`, `carminite_golem`, `chain_block`, `charm_effect`, `cube_of_annihilation`, `death_tome`, `deer`, `dwarf_rabbit`, `falling_ice`, `fire_beetle`, `giant_miner`, `harbinger_cube`, `hedge_spider`, `helmet_crab`, `hostile_wolf`, `hydra`, `hydra_mortar`, `ice_arrow`, `ice_crystal`, `ice_snowball`, `king_spider`, `knight_phantom`, `kobold`, `lich`, `lich_bolt`, `lich_bomb`, `lich_minion`, `lower_goblin_knight`, `loyal_zombie`, `magic_painting`, `maze_slime`, `minoshroom`, `minotaur`, `mist_wolf`, `moonworm_shot`, `mosquito_swarm`, `naga`, `nature_bolt`, `penguin`, `pinch_beetle`, `plateau_boss`, `protection_box`, `quest_ram`, `raven`, `redcap`, `redcap_sapper`, `rising_zombie`, `roving_cube`, `seeker_arrow`, `skeleton_druid`, `slider`, `slime_beetle`, `slime_blob`, `snow_guardian`, `snow_queen`, `squirrel`, `stable_ice_core`, `swarm_spider`, `thrown_block`, `thrown_ice`, `thrown_wep`, `tiny_bird`, `tome_bolt`, `towerwood_borer`, `troll`, `unstable_ice_core`, `upper_goblin_knight`, `ur_ghast`, `wand_bolt`, `winter_wolf`, `wraith`, `yeti`

**Spawn eggs (51):** `alpha_yeti_spawn_egg`, `armored_giant_spawn_egg`, `bighorn_sheep_spawn_egg`, `blockchain_goblin_spawn_egg`, `boar_spawn_egg`, `carminite_broodling_spawn_egg`, `carminite_ghastguard_spawn_egg`, `carminite_ghastling_spawn_egg`, `carminite_golem_spawn_egg`, `death_tome_spawn_egg`, `deer_spawn_egg`, `dwarf_rabbit_spawn_egg`, `fire_beetle_spawn_egg`, `giant_miner_spawn_egg`, `hedge_spider_spawn_egg`, `helmet_crab_spawn_egg`, `hostile_wolf_spawn_egg`, `hydra_spawn_egg`, `ice_crystal_spawn_egg`, `king_spider_spawn_egg`, `knight_phantom_spawn_egg`, `kobold_spawn_egg`, `lich_spawn_egg`, `lower_goblin_knight_spawn_egg`, `maze_slime_spawn_egg`, `minoshroom_spawn_egg`, `minotaur_spawn_egg`, `mist_wolf_spawn_egg`, `mosquito_swarm_spawn_egg`, `naga_spawn_egg`, `penguin_spawn_egg`, `pinch_beetle_spawn_egg`, `quest_ram_spawn_egg`, `raven_spawn_egg`, `redcap_sapper_spawn_egg`, `redcap_spawn_egg`, `skeleton_druid_spawn_egg`, `slime_beetle_spawn_egg`, `snow_guardian_spawn_egg`, `snow_queen_spawn_egg`, `squirrel_spawn_egg`, `stable_ice_core_spawn_egg`, `swarm_spider_spawn_egg`, `tiny_bird_spawn_egg`, `towerwood_borer_spawn_egg`, `troll_spawn_egg`, `unstable_ice_core_spawn_egg`, `ur_ghast_spawn_egg`, `winter_wolf_spawn_egg`, `wraith_spawn_egg`, `yeti_spawn_egg`

**Armour (29):** `arctic_boots`, `arctic_chestplate`, `arctic_helmet`, `arctic_leggings`, `fiery_boots`, `fiery_chestplate`, `fiery_helmet`, `fiery_leggings`, `ironwood_boots`, `ironwood_chestplate`, `ironwood_helmet`, `ironwood_leggings`, `knightmetal_boots`, `knightmetal_chestplate`, `knightmetal_helmet`, `knightmetal_leggings`, `naga_chestplate`, `naga_leggings`, `phantom_chestplate`, `phantom_helmet`, `steeleaf_boots`, `steeleaf_chestplate`, `steeleaf_helmet`, `steeleaf_leggings`, `travellers_boots`, `yeti_boots`, `yeti_chestplate`, `yeti_helmet`, `yeti_leggings`

**Tools and weapons (52):** `block_and_chain`, `charm_of_keeping_1`, `charm_of_keeping_2`, `charm_of_keeping_3`, `charm_of_life_1`, `charm_of_life_2`, `crumble_horn`, `cube_of_annihilation`, `diamond_minotaur_axe`, `ender_bow`, `fiery_pickaxe`, `fiery_sword`, `filled_magic_map`, `filled_maze_map`, `filled_ore_map`, `fortification_scepter`, `giant_pickaxe`, `giant_sword`, `glass_sword`, `gold_minotaur_axe`, `ice_bow`, `ice_sword`, `ironwood_axe`, `ironwood_hoe`, `ironwood_pickaxe`, `ironwood_shovel`, `ironwood_sword`, `knightmetal_axe`, `knightmetal_pickaxe`, `knightmetal_shield`, `knightmetal_sword`, `lamp_of_cinders`, `lifedrain_scepter`, `magic_map`, `magic_map_focus`, `maze_map`, `maze_map_focus`, `mazebreaker_pickaxe`, `moon_dial`, `ore_magnet`, `ore_map`, `ore_meter`, `peacock_feather_fan`, `seeker_bow`, `steeleaf_axe`, `steeleaf_hoe`, `steeleaf_pickaxe`, `steeleaf_shovel`, `steeleaf_sword`, `triple_bow`, `twilight_scepter`, `zombie_scepter`

**Food and drink (28):** `berry_medley`, `blackberry`, `blightberry`, `blueberry`, `brittle_potion_flask`, `cooked_meef`, `cooked_venison`, `copper_berry`, `duskberry`, `essence_berry`, `gold_berry`, `greater_potion_flask`, `hydra_chop`, `iron_berry`, `maloberry`, `meef_jerky`, `meef_stroganoff`, `moss_soup`, `raspberry`, `raw_ironwood`, `raw_meef`, `raw_venison`, `skyberry`, `stale_bread`, `stingberry`, `torchberries`, `tropical_fish_jerky`, `venison_jerky`

**Metals, gems and dusts (15):** `alpha_yeti_banner_pattern`, `alpha_yeti_fur`, `arctic_fur`, `armor_shard`, `armor_shard_cluster`, `carminite`, `copper_nugget`, `fiery_blood`, `fiery_ingot`, `fiery_tears`, `ironwood_ingot`, `knightmetal_ingot`, `knightmetal_ring`, `naga_scale`, `steeleaf_ingot`

**Music discs and trophies (17):** `hydra_banner_pattern`, `knight_phantom_banner_pattern`, `lich_banner_pattern`, `minoshroom_banner_pattern`, `music_disc_findings`, `music_disc_home`, `music_disc_maker`, `music_disc_motion`, `music_disc_radiance`, `music_disc_steps`, `music_disc_superstitious`, `music_disc_thread`, `music_disc_wayfarer`, `naga_banner_pattern`, `quest_ram_banner_pattern`, `snow_queen_banner_pattern`, `ur_ghast_banner_pattern`

**Other items with no block (73):** `beef_jerky`, `borer_essence`, `canopy_boat`, `canopy_chest_boat`, `chicken_jerky`, `cod_jerky`, `crown_splinter`, `cube_talisman`, `dark_boat`, `dark_chest_boat`, `emperors_cloth`, `exanimate_essence`, `four_leaf_clover`, `fugu_jerky`, `gelatinous_maze_slime_drop`, `gelatinous_slime_drop`, `hollow_acacia_log`, `hollow_birch_log`, `hollow_canopy_log`, `hollow_cherry_log`, `hollow_crimson_stem`, `hollow_dark_log`, `hollow_dark_oak_log`, `hollow_jungle_log`, `hollow_mangrove_log`, `hollow_mining_log`, `hollow_oak_log`, `hollow_sorting_log`, `hollow_spruce_log`, `hollow_time_log`, `hollow_transformation_log`, `hollow_twilight_oak_log`, `hollow_vangrove_log`, `hollow_warped_stem`, `ice_bomb`, `liveroot`, `magic_beans`, `magic_painting`, `mangrove_boat`, `mangrove_chest_boat`, `maze_slime_ball`, `maze_wafer`, `mining_boat`, `mining_chest_boat`, `monster_jerky`, `moonworm_queen`, `mutton_jerky`, `mystic_crown`, `pocket_watch`, `pork_jerky`, `rabbit_jerky`, `raven_feather`, `salmon_jerky`, `shika_senbei`, `sorting_boat`, `sorting_chest_boat`, `tanned_leather`, `tannin`, `time_boat`, `time_chest_boat`, `tower_key`, `transformation_boat`, `transformation_chest_boat`, `transformation_powder`, `travellers_belt`, `travellers_gloves`, `travellers_goggles`, `travellers_vest`, `travellers_wings`, `treated_leather`, `twilight_oak_boat`, `twilight_oak_chest_boat`, `wrought_iron_bar`

**Blocks whose names suggest a working block (65; by name only, unchecked):** `alpha_yeti_boss_spawner`, `antibuilder`, `antibuilt_block`, `arctic_fur_block`, `aurora_block`, `built_block`, `canopy_chest`, `canopy_trapped_chest`, `carminite_block`, `carminite_builder`, `carminite_reactor`, `cinder_furnace`, `dark_chest`, `dark_trapped_chest`, `encased_castle_brick_pillar`, `encased_castle_brick_stairs`, `encased_castle_brick_tile`, `encased_fire_jet`, `encased_smoker`, `encased_towerwood`, `fiery_block`, `final_boss_boss_spawner`, `fire_jet`, `firefly_particle_spawner`, `ghast_trap`, `hydra_boss_spawner`, `ironwood_block`, `knight_phantom_boss_spawner`, `knightmetal_block`, `lich_boss_spawner`, `liveroot_block`, `locked_vanishing_block`, `mangrove_chest`, `mangrove_trapped_chest`, `maze_slime_block`, `mining_chest`, `mining_log_core`, `mining_trapped_chest`, `minoshroom_boss_spawner`, `naga_boss_spawner`, `reactor_debris`, `reappearing_block`, `sinister_spawner`, `skull_chest`, `smoker`, `snow_queen_boss_spawner`, `sorting_chest`, `sorting_log_core`, `sorting_trapped_chest`, `steeleaf_block`, `time_chest`, `time_log_core`, `time_trapped_chest`, `transformation_chest`, `transformation_log_core`, `transformation_trapped_chest`, `trophy_pedestal`, `twilight_oak_chest`, `twilight_oak_trapped_chest`, `twilight_portal`, `twilight_portal_miniature_structure`, `unbreakable_vanishing_block`, `uncrafting_table`, `ur_ghast_boss_spawner`, `vanishing_block`


[^cfg]: The pack's configs in the main project folder, read 2026-11-11 and rechecked 2026-11-12: `minecraft/config/betternether/`, `minecraft/config/betterend/`, `minecraft/config/twilightforest-common.toml`, `minecraft/config/incontrol/`, `minecraft/config/everycomp-entries.toml`; decisions `knowledge/decisions/0011-fae-and-fantasy-mobs.md` and `0012-disabling-biomes.md`.
[^bn-spawn]: `BetterNether-21.0.30.jar`: `data/betternether/worldgen/biome/*.json` (spawners), `data/wover/worldgen/biome_modifications/entities.json` and `crimson_forest_entities.json`, `data/betternether/loot_table/entities/`.
[^be-spawn]: `BetterEnd-21.0.39.jar`: `data/betterend/worldgen/biome/*.json`, `data/betterend/loot_table/entities/`.
[^tf-spawn]: `twilightforest-1.21.1-4.8.3345-universal.jar`: `data/twilightforest/worldgen/biome/*.json` and `controlled_spawns` in `data/twilightforest/worldgen/structure/*.json`.
[^tf-loot]: Same jar: `data/twilightforest/loot_table/` (entities, chests), `data/twilightforest/data_maps/entity_type/transformation_powder.json`.
[^tf-struct]: Same jar: `data/twilightforest/worldgen/structure/`, `worldgen/structure_set/`.
[^tf-lock]: Same jar: `data/twilightforest/advancement/`, `data/twilightforest/twilight/restrictions/`, `advancements_required` in the structure files; the game rule from the 2026-10-29 Twilight Forest report.
[^tf-oreberry]: Same jar: `data/twilightforest/recipe/material/smelted_*_nugget.json` and `blasted_*_nugget.json`.
[^tf-food]: Same jar, bytecode: `twilightforest/init/TFItems` (`javap -v -c -p`, registrations mapped to their lambdas through the BootstrapMethods table), `twilightforest/item/StackableEffectItem`, `twilightforest/item/EssenceBerryItem` (`use`: `ExperienceOrb` of 6 + random 0-13).
[^food-code]: `org/betterx/betternether/registry/NetherItems` (`registerFood`, `registerMedicine`), `org/betterx/betternether/items/ItemBlackApple`, `org/betterx/betterend/registry/EndItems` (`registerEndFood`, `registerEndDrink`), and `TFItems` as above; vanilla `Foods` constants are named, not copied.
[^bn-data]: `BetterNether-21.0.30.jar`: `data/betternether/loot_table/chests/`, `assets/betternether/blockstates/`, `data/wover/tags/item/vegetation/seeds.json`, `data/betternether/recipe/` (728 recipes), `data/betternether/worldgen/structure/`.
[^be-data]: `BetterEnd-21.0.39.jar`: `data/betterend/loot_table/`, `data/betterend/recipe/` (869 recipes), `data/betterend/worldgen/structure/`, `assets/betterend/blockstates/`.
[^be-recipes]: Recipe types `bclib:alloying`, `bclib:smithing`, `betterend:infusion`, `twilightforest:drying`, `twilightforest:uncrafting` are in `reference/dumps/recipe_type.txt`; counts from the jars' recipe folders and `knowledge/mods/betterend.md`.
[^stations]: Classes: `org/betterx/betternether/blockentities/BlockEntityForge`, `blocks/BlockStatueRespawner`, `blocks/BlockCincinnasitePedestal`, `registry/BrewingRegistry`; `twilightforest/block/TimeLogCoreBlock`, `TransLogCoreBlock`, `MineLogCoreBlock`, `SortLogCoreBlock`, `block/entity/CinderFurnaceBlockEntity`; the `["Magic Trees"]` and `["Uncrafting Table"]` sections of `minecraft/config/twilightforest-common.toml`; `knowledge/mods/betterend.md`, `betternether.md`, `twilightforest.md`.

