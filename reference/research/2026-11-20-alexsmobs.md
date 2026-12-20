# AlexsMobsNeo 1.22.10 survey for Faetouched

Jar: `minecraft/mods/alexsmobs-1.22.10.jar` (mod ID `alexsmobs`, Modrinth project uEjwLgfv). Surveyed 2026-11-20. Sources: the jar read with `tools/jar.js`; `minecraft/config/alexsmobs.toml` and `minecraft/config/alexsmobs/*.json` (generated at first launch with this jar); `reference/dumps/*.txt`; the Modrinth project body. Items marked (unconfirmed) were not verified.

## 0. What the mod is, and what the port changed

- Unofficial NeoForge 1.21.1 port by TysonTheEmber, source https://git.tysontheember.dev/TysonTheEmber/AlexsMobsNeo (Modrinth `source_url`; the repo itself was not opened). Built "off the actual 1.21.1 branch of the Alex's Mobs repo", crediting crabsatellite for that branch. Separate from the CurseForge "Alex's Mobs 1.21.1 Port"; do not install both (https://api.modrinth.com/v2/project/uEjwLgfv). The jar's `neoforge.mods.toml` still lists the original authors.
- Hard dependencies (`META-INF/neoforge.mods.toml`): neoforge [21.1,), minecraft [1.21.1,1.22), **citadel [2.7.0,)** loaded AFTER. Installed: Citadel 2.7.1. Citadel is a library; its `SpawnBiomeConfig` reads the per-mob spawn JSON (section 2).
- Data-driven in this jar (observed, not diffed against the original): the four enchantments are datapack JSON, capsid recipes are a datapack listener (`data/alexsmobs/capsid_recipes/`), loot changes are NeoForge global loot modifiers, spawns are a NeoForge biome modifier. What else differs from 1.20.1 is unconfirmed (original source not read).
- Counts from `reference/dumps`: 113 entity types (incl. projectiles and parts), 290 items, 36 blocks, 91 dictionary pages.

## 1. Mobs

Hostility is from the mod's animal dictionary (`assets/alexsmobs/book/animal_dictionary/en_us/*.txt`); MobCategory is from `AMEntityRegistry`. Per-mob biome rules are in section 2b.

### Overworld hostile or aggressive
- `rocky_roller` (MONSTER): dripstone caves; rolls into you; drops tuff, pointed dripstone, `rocky_shell` -> rocky chestplate (roll when sprinting, less fall damage, sinks in water).
- `cave_centipede` (MONSTER; parts `centipede_head/body/tail`): deep caves, poison bite; `centipede_leg` -> leggings (wall climbing), poison resistance brewing.
- `murmur` (MONSTER; `murmur_head`): deep caves (y <= -30 via `murmurSpawnHeight`), also cherry groves; neck reaches 50+ blocks, head takes half damage; drops `elastic_tendon`, rare `unsettling_kimono`. Tendon + dropbear claw = `tendon_whip`.
- `skelewag` (MONSTER): deep ocean, restricted to shipwrecks (`restrictSkelewagSpawns`); drowned riders; drops `fish_bones`, `skelewag_sword`.
- `guster` (MONSTER): deserts during storms only (`limitGusterSpawnsToWeather`); throws you and dropped items; drops `guster_eye` -> `gustmaker`, pocket sand. Red variant on badlands, soul variant on soul sand (biome tags).
- `skreecher` (CREATURE category, described as hostile but cannot fight): clings to Deep Dark ceilings, summons a warden (`skreechersSummonWarden`); drops `skreecher_soul` -> `sculk_boomer`.
- `underminer` (AMBIENT): ghost in abandoned mineshafts (`restrictUnderminerSpawns`), magic damage only, harmless unless attacked; reveals ores of a kind dropped near it (item tag `underminer_ores` = `#c:ores`); drops `ghostly_pickaxe` (stores 9 stacks when inventory is full).
- `farseer` (MONSTER): only within 100 blocks of the world border (`restrictFarseerSpawns`); armor-piercing claws and beam; drops `farseer_arm` -> `transmutation_table`.
- `crocodile`: rivers and swamps, hostile to man and beast; lunge, drag underwater, death roll (blockable); breeds on rotten flesh, lays eggs; `crocodile_scute` -> chestplate (swim speed).
- `alligator_snapping_turtle`: swamps; attacks anything near; mossy ones shearable for `spiked_scute` -> spiked turtle shell helmet.
- `anaconda` (+ `anaconda_part`): swamps, aggressive constrictor, swallows prey whole (no drops); sheds `shed_snake_skin` -> `vine_lasso` (leashes any mob including hostiles).
- `komodo_dragon`: jungles (non-dense), attacks almost anything, poison; tameable with rotten flesh stacks; saddle-ridable.
- `tiger`: bamboo jungle, cherry, sakura; hostile unless Tiger's Blessing from raw meat; pounce, near-invisibility.
- `froststalker`: ice spikes, frozen peaks; pack hunter targeting tusklin; helmet from `froststalker_horn` disguises you (pack turns on you if you misbehave); weakened in warm biomes.
- `tusklin`: cold flat biomes; hostile, short chase range; saddle-ridable; pacified by brown mushroom.
- `mimicube` (MONSTER): End cities and End outer islands; copies attacker's gear; drops `mimicream`.
- `rattlesnake`: desert/badlands; hostile once you approach the rattling snake; poison; `rattlesnake_rattle`.
- `bunfungus`: see neutral.

### Overworld neutral (retaliate if hit or approached)
- `grizzly_bear` (forest, taiga): raids beehives, honey then salmon builds trust, rideable; bear fur for knockback-resistance potion; banner pattern `bear`.
- `elephant` (savanna): herds, tusked ones charge; tame with `acacia_blossom`; chest and carpet; rideable; trader elephant carries the wandering trader.
- `moose` (snowy taiga/tundra): antlers regrow, `moose_headgear` (knockback), `moose_ribs`.
- `bison` (plains, snowy plains, meadow): charges; shearable `bison_fur`; fur block, carpet, boot upgrade for powder snow.
- `kangaroo` (savanna, badlands): tame with carrots; pouch inventory (weapon, armor, food); `kangaroo_hide`, `kangaroo_meat`, `kangaroo_burger`.
- `gorilla` (jungle): peaceful protectors, silverback leader, bananas to befriend; breaks leaves and bamboo.
- `raccoon` (forest, plains, taiga): steals from chests, barrels and villagers; tame with an egg near water; `raccoon_tail` -> `frontier_cap` (sneak speed).
- `rhinoceros` (savanna): attacks pillagers on sight, pacified by wheat; potions applied to its horn transfer to its victims.
- `snow_leopard` (snowy/mountain): not aggressive to players; hunts sheep; extra drops.
- `emu` (badlands, savanna): dodges projectiles, flock attacks, attacks skeletons; `emu_egg`, `emu_feather` -> leggings.
- `anteater` (jungle): defends with claws; eats leafcutter ants; tears anthills.
- `gelada_monkey` (meadow/plateau): territorial; wheat makes it clear grass.
- `tasmanian_devil` (temperate forest): defends itself; rotten flesh makes it howl and scare monsters.
- `skunk` (forest): flees, sprays nausea; lingering `skunk_spray` block; `stink_bottle` fuels `stink_ray` (aggro redirect).
- `tarantula_hawk` (desert; Nether variant by tag `spawns_nether_tarantula_hawks`): hunts spiders, Debilitating Sting, tame with spider eyes; `tarantula_hawk_wing` -> `tarantula_hawk_elytra`.
- `bald_eagle` (wooded hills): tameable with fish oil; falconry glove and hood (remote piloting).
- `bunfungus` (mushroom fields, rare; made by feeding rabbits `mungal_spores`): attacks monsters, neutral to players.
- `mungus` (mushroom fields, rare): passive; biome conversion on death (section 8).
- Aquatic neutrals: `lobster`, `seal`, `cachalot_whale` (cold/lukewarm/deep oceans; beached form in storms), `orca` (cold ocean, pod aggro), `giant_squid` (deep ocean), `frilled_shark` (deep ocean), `hammerhead_shark` (hot ocean), `mantis_shrimp` (hot ocean, mangrove swamp; tamed one breaks blocks), `mimic_octopus` (warm ocean; passive; copies guardian/puffer/creeper).

### Overworld passive wildlife
`crow` (steals crops, tame with pumpkin seeds, scattered by carved pumpkins), `blue_jay` (reveals monsters when fed seeds), `hummingbird` (pollinates; `hummingbird_feeder`), `toucan` (plants saplings when fed fruit), `capuchin_monkey` (tame with banana; throws stones), `sugar_glider` (head-riding slow fall; forages leaves), `potoo`, `platypus` (digs clay and `maggot` after redstone), `terrapin`, `shoebill` (fishes), `seagull` (steals food from hand/hotbar every 1-3 minutes), `mudskipper`, `caiman`, `catfish` (eats items or small mobs; bucket carries cargo), `flying_fish`, `blobfish`, `comb_jelly`, `triops`, `rain_frog`, `jerboa`, `gazelle`, `maned_wolf`, `flutter` (lush caves), `banana_slug` (old growth taiga), `devils_hole_pupfish` (one chunk within 2000 blocks of spawn), `fly` (anywhere in the Overworld; becomes `crimson_mosquito` in the Nether), `cockroach` (caves), `leafcutter_ant` (anthill feature in jungles).
- `sea_bear`: registered, has a dictionary page, but no spawn JSON and no spawn egg in the dump; joke entity (`sand_circle` / `red_sand_circle` blocks). Whether any code spawns it is unconfirmed.

### Nether
- `dropbear` (MONSTER): nether wastes (+ BOP crystalline_chasm); ceiling ambusher; claw crafts flint and steel without iron; Clinging potion.
- `bone_serpent` (MONSTER): every Nether biome except `c:no_default_monsters`; lava lakes; `neutralBoneSerpents` false; tooth -> Lava Vision.
- `soul_vulture` (MONSTER): soul sand valley; health-sapping; `soul_heart` -> Soulsteal (also tag `c:heart`); also on nether fossils (`soulVultureSpawnOnFossil`).
- `straddler` (MONSTER) + `stradpole`: basalt deltas (+ BOP withered_abyss); launches stradpoles; `straddlite` -> `straddleboard`.
- `crimson_mosquito` (MONSTER): crimson forest (+ BOP visceral_heap); latches on, drains, spits blood; `blood_sac`, `mosquito_proboscis` -> `blood_sprayer`.
- `warped_mosco` (MONSTER): not spawned by config (weight 1, rolls 1000, empty biome list); a mosquito mutates into it after feeding on fungal creatures (`warpedMoscoTransformation`); drops `warped_muscle`, `hemolymph_sac` -> `hemolymph_blaster`.
- `warped_toad` (neutral): warped forest; eats flies and mosquitoes; tame with mosquito larva.
- `laviathan` (passive): every Nether biome (`minecraft:is_nether`); rideable with straddlite saddle and tack; turns to obsidian in water.

### End
`endergrade` (passive; End biomes except the main island; rideable with `chorus_on_a_stick`), `enderiophage` (neutral, hostile to endermen; End midlands; Ender Flu effect; drops `capsid`), `cosmic_cod`, `cosmaw` (neutral; outer islands; rescues falling owner), `spectre` (passive; leadable to pull you over the void; magic damage only), `mimicube` (End cities).

### Boss
`void_worm` (MONSTER; `void_worm_part`, `void_worm_shot`, `void_portal`): no natural spawn (`voidWormSpawnWeight` 0, empty list). Summoned by throwing a `mysterious_worm` into the End void (`voidWormSummonable`, `voidWormSpawnDimensions = ["minecraft:the_end"]`, max health 160, `voidWormDamageModifier` 1.0). Homing crystals, bite, portals; splits in two when a body segment is destroyed. Drops `void_worm_eye`, two `void_worm_mandible` -> `void_worm_beak` block (redstone biter) and `dimensional_carver` (20 uses, portal to spawn; shattered version from a capsid goes 1,000,000 blocks).
## 2. How spawning is defined and controlled

### 2a. Mechanism
- A NeoForge biome modifier `alexsmobs:am_mob_spawns` (`data/alexsmobs/neoforge/biome_modifier/am_mob_spawns.json`; class `AMMobSpawnBiomeModifier` -> `AMWorldRegistry.addBiomeSpawns`) adds each mob to the biome's spawner list (CREATURE, AMBIENT, MONSTER or WATER_CREATURE lists, per mob). The entries are ordinary biome spawner entries, so other biome modifiers and InControl can act on them.
- Matching goes through `BiomeConfig.test` -> Citadel `SpawnBiomeData.matches`. Each mob has `config/alexsmobs/<mob>_spawns.json` (`<mob>.json` for farseer, murmur, skreecher, underminer): `{"biomes": [[cond, cond], [..]]}`. **Outer list = OR, inner list = AND.** A condition is `{"type": "BIOME_TAG" or "REGISTRY_NAME", "negate": bool, "value": "<tag or id>"}`. So the lists name **both**: vanilla and `c:` biome tags for the broad rule, then exact biome IDs as extra OR rows.
- The JSON files were written on first launch (all timestamped 2026-11-20 16:50) from the class `DefaultBiomes`; if the file exists it is used, so the files are editable. The defaults carry IDs of mods not in the pack (`byg:`, `incendium:`, `autumnity:`; none in `reference/modlist.csv`); they never match.
- Weight and chance per mob in `config/alexsmobs.toml` `[spawning]` (`<mob>SpawnWeight`, `<mob>SpawnRolls`): "0 = disable spawn"; rolls = random chance to enable, higher is rarer. **Each mob can be switched off by weight 0**, or by an empty `"biomes": []` (void_worm and warped_mosco ship that way).
- `[uniqueSpawning]`: `caveCentipedeSpawnHeight`, `blobfishSpawnHeight` 25, `murmurSpawnHeight` -30, `restrictPupfishSpawns` (single chunk within 2000 of spawn), `restrictSkelewagSpawns`, `restrictFarseerSpawns` (`farseerBorderSpawnDistance` 100), `restrictUnderminerSpawns`, `beachedCachalotWhales` (chance 5, delay 24000), `leafcutterAnthillSpawnChance` 0.005. `[general]`: `soulVultureSpawnOnFossil`, `mimicubeSpawnInEndCity`, `limitGusterSpawnsToWeather`.
- Structure spawn overrides: structure modifier `alexsmobs:am_structure_spawns` (class `AMMobSpawnStructureModifier`) adds spawn overrides to end city (MONSTER; mimicube), nether fossil (MONSTER), shipwreck (MONSTER) and a fourth structure (AMBIENT; tag `alexsmobs:spawns_underminers` = `#minecraft:mineshaft`). The mob-to-structure mapping is inferred from the config keys (unconfirmed).
- Feature modifier `alexsmobs:am_leafcutter_ant_spawns` places the `alexsmobs:leafcutter_anthill` placed feature (`in_square` only; the jungle limit comes from the code, config key `leafcutterAnthillSpawnChance`).
- Spawn-surface block rules: block tag `alexsmobs:am_spawns` = `#minecraft:base_stone_overworld, #minecraft:dirt, #minecraft:sand, minecraft:gravel, #minecraft:terracotta, minecraft:mud`, plus per-mob block tags (55 block tags, e.g. `gorilla_spawns`, `tusklin_spawns`, `emu_spawns`). A spawn egg exists for every placeable mob.
- Variant biome tags shipped (presence is not controlled by these): `spawns_red_gusters` (#minecraft:is_badlands), `spawns_white_seals` (#c:is_snowy), `spawns_huge_catfish` (#c:is_swamp), `spawns_desert_crocodiles`, `spawns_white_mantis_shrimp`, `spawns_soul_gusters`, `spawns_nether_tarantula_hawks` (#minecraft:is_nether), `spawns_murmurs_ignore_height` (cherry_grove), `skreechers_can_spawn_wardens` (deep_dark).
- Unconfirmed: whether the `c:` tags used in the JSONs (`c:is_hot/overworld`, `c:is_dry/overworld`, `c:is_sandy`, `c:is_plains`, `c:is_swamp`, `c:is_snowy`, `c:is_wasteland`, `c:is_plateau`, `c:is_dense_vegetation/overworld`, `c:is_rare`, `c:is_mushroom`, `c:is_cold/overworld`, `c:is_tree/coniferous`, `c:no_default_monsters`) contain the pack's kept biomes. `reference/dumps/` has no biome tag dump, so membership was not checked.

### 2b. Per-mob spawn rules as generated in this pack
Notation: `#tag` = BIOME_TAG, `!` = negated, `&` = AND, ` | ` = OR between rows; `IDS[...]` = extra OR rows by exact ID (`t:` terralith, `bop:` biomesoplenty, `mc:` minecraft; `byg:`, `incendium:`, `autumnity:` not installed). Rows that name a plain registry ID without `#` (e.g. `minecraft:the_end`) are REGISTRY_NAME conditions. Source: `minecraft/config/alexsmobs/*.json`, flattened by a script.

```alligator_snapping_turtle_spawns :: TAGS [#minecraft:is_overworld&#c:is_swamp&!minecraft:mangrove_swamp] IDS[bop:tundra_bog,t:ice_marsh,t:orchid_swamp]
anaconda_spawns :: TAGS [#minecraft:is_overworld&#c:is_swamp] IDS[mc:mangrove_swamp,t:ice_marsh,t:orchid_swamp,t:amethyst_rainforest,t:tropical_jungle,t:skylands_summer]
anteater_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_jungle&!minecraft:bamboo_jungle] IDS[t:amethyst_canyon,t:amethyst_rainforest,t:jungle_mountains,t:rocky_jungle,t:tropical_jungle,t:skylands_summer]
bald_eagle_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_hill&#c:is_tree/coniferous] IDS[mc:grove,mc:windswept_forest,t:blooming_plateau,t:blooming_valley,t:bryce_canyon,t:skylands_autumn,t:skylands_spring,t:skylands_winter,t:lavender_forest,t:lavender_valley,t:moonlight_valley,t:moonlight_grove,t:sakura_grove,t:sakura_valley,t:haze_mountain,t:temperate_highlands,t:alpine_grove,bop:jade_cliffs]
banana_slug_spawns :: TAGS [#minecraft:is_taiga&#c:is_dense_vegetation/overworld&#c:is_rare] IDS[mc:old_growth_pine_taiga,mc:old_growth_spruce_taiga,t:forested_highlands,t:shield,t:skylands_autumn,t:yosemite_lowlands,bop:redwood_forest,bop:coniferous_forest,bop:fir_clearing,autumnity:maple_forest]
bison_spawns :: TAGS [#minecraft:is_overworld&#c:is_plains&!#minecraft:is_savanna&!#c:is_hot/overworld] IDS[mc:meadow,bop:field,bop:forested_field,bop:grassland,bop:pasture,bop:prairie,t:cold_shrubland,t:rocky_shrubland,t:steppe,t:valley_clearing]
blobfish_spawns :: TAGS [#minecraft:is_deep_ocean] IDS[]
blue_jay_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_forest&!minecraft:sparse_jungle | #minecraft:is_overworld&#minecraft:is_taiga] IDS[t:alpine_grove,t:blooming_valley,t:lavender_forest,t:lavender_valley,t:moonlight_grove,t:moonlight_valley,t:sakura_grove,t:sakura_valley,t:highlands,t:shield_clearing,t:valley_clearing,t:alpine_highlands,t:cloud_forest,t:forested_highlands,t:lush_valley,t:shield,t:snowy_maple_forest,t:snowy_shield,t:temperate_highlands,t:wintry_forest,t:yosemite_lowlands,t:bryce_canyon,t:skylands_autumn,bop:redwood_forest,mc:cherry_grove,bop:snowblossom_grove]
bone_serpent_spawns :: TAGS [!#c:no_default_monsters&#minecraft:is_nether] IDS[]
bunfungus_spawns :: TAGS [#minecraft:is_overworld&#c:is_mushroom&#c:is_rare] IDS[t:mirage_isles]
cachalot_whale_beached_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_beach] IDS[t:gravel_beach,bop:dune_beach,mc:stony_shore]
cachalot_whale_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_ocean&#c:is_cold/overworld] IDS[mc:lukewarm_ocean,mc:deep_ocean,mc:deep_lukewarm_ocean,alexscaves:abyssal_chasm]
caiman_spawns :: IDS[mc:mangrove_swamp,t:cave/underground_jungle]
capuchin_monkey_spawns :: TAGS [#minecraft:is_jungle&!minecraft:bamboo_jungle] IDS[mc:mangrove_swamp,t:amethyst_canyon,t:amethyst_rainforest,t:jungle_mountains,t:rocky_jungle,t:tropical_jungle,t:skylands_summer]
catfish_spawns :: TAGS [#minecraft:is_overworld&#c:is_swamp&!minecraft:mangrove_swamp | #minecraft:is_overworld&#minecraft:is_river&!#c:is_cold/overworld] IDS[t:orchid_swamp,t:ice_marsh,t:warm_river]
cave_centipede_spawns :: TAGS [#minecraft:is_overworld&!#c:no_default_monsters&!#minecraft:is_ocean&!#c:is_mushroom&!minecraft:deep_dark] IDS[t:cave/andesite_caves,t:cave/desert_caves,t:cave/diorite_caves,t:cave/granite_caves,t:cave/ice_caves,t:cave/infested_caves,t:cave/thermal_caves,t:cave/crystal_caves,t:cave/frostfire_caves,t:cave/mantle_caves,t:cave/deep_caves,t:cave/tuff_caves]
cockroach_spawns :: TAGS [#minecraft:is_overworld&!#minecraft:is_ocean&!#c:is_mushroom&!minecraft:deep_dark] IDS[t:cave/andesite_caves,t:cave/desert_caves,t:cave/diorite_caves,t:cave/granite_caves,t:cave/ice_caves,t:cave/infested_caves,t:cave/thermal_caves,t:cave/crystal_caves,t:cave/frostfire_caves,t:cave/mantle_caves,t:cave/deep_caves,t:cave/tuff_caves]
comb_jelly_spawns :: IDS[mc:frozen_ocean,mc:deep_frozen_ocean,alexscaves:abyssal_chasm]
cosmaw_spawns :: TAGS [#minecraft:is_end&!minecraft:the_end&!minecraft:small_end_islands] IDS[]
cosmic_cod_spawns :: TAGS [#minecraft:is_end] IDS[]
crimson_mosquito_spawns :: TAGS [!#c:no_default_monsters&minecraft:crimson_forest] IDS[byg:crimson_gardens,bop:visceral_heap,incendium:ash_barrens,incendium:infernal_dunes]
crocodile_spawns :: TAGS [#c:is_swamp | #minecraft:is_river&!#c:is_cold] IDS[mc:mangrove_swamp,bop:tropic_beach,t:orchid_swamp,t:red_oasis,t:warm_river]
crow_spawns :: TAGS [#minecraft:is_overworld&!#minecraft:is_savanna&#c:is_plains | #minecraft:is_overworld&#minecraft:is_forest | #minecraft:is_overworld&#minecraft:is_taiga] IDS[t:cold_shrubland,t:highlands,t:hot_shrubland,t:rocky_shrubland,t:shield_clearing,t:steppe,t:valley_clearing,t:alpine_grove,t:birch_taiga,t:blooming_valley,t:lavender_forest,t:lavender_valley,t:moonlight_grove,t:moonlight_valley,t:sakura_grove,t:sakura_valley,t:highlands,t:shield_clearing,t:alpine_highlands,t:forested_highlands,t:lush_valley,t:shield,t:snowy_maple_forest,t:temperate_highlands,t:wintry_forest,t:yosemite_lowlands,t:skylands_autumn,t:skylands_spring,t:skylands_winter,t:mirage_isles,t:cloud_forest,mc:cherry_grove,bop:snowblossom_grove]
devils_hole_pupfish_spawns :: TAGS [#minecraft:is_overworld] IDS[]
dropbear_spawns :: TAGS [!#c:no_default_monsters&minecraft:nether_wastes] IDS[bop:crystalline_chasm]
elephant_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_savanna] IDS[t:arid_highlands,t:brushland,t:fractured_savanna,t:savanna_badlands,t:savanna_slopes,t:shrubland,t:red_oasis]
emu_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_badlands | #minecraft:is_overworld&#minecraft:is_savanna] IDS[t:arid_highlands,t:brushland,t:fractured_savanna,t:savanna_badlands,t:savanna_slopes,t:warped_mesa,t:white_mesa,t:red_oasis,bop:lush_desert]
endergrade_spawns :: TAGS [#minecraft:is_end&!minecraft:the_end] IDS[]
enderiophage_spawns :: TAGS [#minecraft:is_end&!minecraft:the_end&!minecraft:end_barrens&!minecraft:end_highlands&!minecraft:small_end_islands] IDS[]
farseer :: TAGS [!#c:no_default_monsters&!minecraft:mushroom_fields] IDS[]
flutter_spawns :: IDS[mc:lush_caves]
fly_spawns :: TAGS [#minecraft:is_overworld] IDS[]
flying_fish_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_ocean&!#c:is_cold/overworld&!#c:is_hot/overworld&!minecraft:deep_ocean&!minecraft:deep_lukewarm_ocean] IDS[]
frilled_shark_spawns :: TAGS [#minecraft:is_deep_ocean] IDS[]
froststalker_spawns :: IDS[mc:ice_spikes,mc:frozen_peaks,t:cave/frostfire_caves,t:frozen_cliffs,t:glacial_chasm,t:snowy_badlands,t:gravel_desert]
gazelle_spawns :: TAGS [#minecraft:is_savanna] IDS[t:arid_highlands,t:brushland,t:fractured_savanna,t:savanna_badlands,t:savanna_slopes,t:shrubland,t:red_oasis]
gelada_monkey_spawns :: TAGS [#minecraft:is_overworld&#c:is_plains&#c:is_plateau] IDS[t:highlands,t:hot_shrubland,t:rocky_shrubland,t:steppe,t:valley_clearing]
giant_squid_spawns :: TAGS [#minecraft:is_deep_ocean] IDS[]
gorilla_spawns :: TAGS [#minecraft:is_jungle&!minecraft:bamboo_jungle] IDS[t:amethyst_canyon,t:amethyst_rainforest,t:jungle_mountains,t:rocky_jungle,t:tropical_jungle,t:skylands_summer]
grizzly_bear_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_forest&!minecraft:sparse_jungle | #minecraft:is_overworld&#minecraft:is_taiga] IDS[t:alpine_grove,t:blooming_valley,t:lavender_forest,t:lavender_valley,t:moonlight_grove,t:moonlight_valley,t:sakura_grove,t:sakura_valley,t:highlands,t:shield_clearing,t:valley_clearing,t:alpine_highlands,t:cloud_forest,t:forested_highlands,t:lush_valley,t:shield,t:snowy_maple_forest,t:snowy_shield,t:temperate_highlands,t:wintry_forest,t:yosemite_lowlands,t:bryce_canyon,t:skylands_autumn,bop:redwood_forest,mc:cherry_grove,bop:snowblossom_grove]
guster_spawns :: TAGS [!#c:no_default_monsters&#c:is_hot/overworld&#c:is_dry/overworld&#c:is_sandy] IDS[t:ancient_sands,t:desert_canyon,t:desert_spires,t:ashen_savanna,t:cave/desert_caves]
hammerhead_shark_spawns :: TAGS [#minecraft:is_ocean&#c:is_hot/overworld] IDS[]
hummingbird_spawns :: TAGS [#minecraft:is_jungle] IDS[mc:flower_forest,mc:sunflower_plains,mc:meadow,t:blooming_valley,t:lavender_forest,t:lavender_valley,t:moonlight_grove,t:moonlight_valley,t:sakura_grove,t:sakura_valley,t:amethyst_canyon,t:amethyst_rainforest,t:jungle_mountains,t:rocky_jungle,t:tropical_jungle,t:blooming_plateau,t:valley_clearing,t:orchid_swamp,t:skylands_autumn,t:skylands_spring,t:skylands_summer,mc:cherry_grove]
jerboa_spawns :: TAGS [#c:is_dry/overworld&#c:is_hot/overworld&#c:is_sandy&!#minecraft:is_badlands] IDS[t:ancient_sands,t:desert_canyon,t:desert_oasis,t:desert_spires,t:sandstone_valley,t:red_oasis]
kangaroo_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_badlands | #minecraft:is_overworld&#minecraft:is_savanna] IDS[t:arid_highlands,t:brushland,t:fractured_savanna,t:savanna_badlands,t:savanna_slopes,t:warped_mesa,t:white_mesa,t:red_oasis,bop:lush_desert]
komodo_dragon_spawns :: TAGS [#minecraft:is_jungle&!#c:is_dense_vegetation/overworld] IDS[t:sandstone_valley,t:red_oasis,t:skylands_summer,bop:tropics]
laviathan_spawns :: TAGS [#minecraft:is_nether] IDS[]
leafcutter_anthill_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_jungle&!minecraft:bamboo_jungle] IDS[t:amethyst_canyon,t:amethyst_rainforest,t:jungle_mountains,t:rocky_jungle,t:tropical_jungle,t:skylands_summer]
lobster_spawns :: TAGS [#minecraft:is_beach] IDS[t:gravel_beach,mc:stony_shore]
maned_wolf_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_savanna] IDS[t:arid_highlands,t:brushland,t:fractured_savanna,t:savanna_badlands,t:savanna_slopes,t:shrubland]
mantis_shrimp_spawns :: TAGS [#minecraft:is_ocean&#c:is_hot/overworld] IDS[mc:mangrove_swamp]
mimic_octopus_spawns :: TAGS [#c:is_hot/overworld&#minecraft:is_ocean&!minecraft:deep_warm_ocean] IDS[]
mimicube_spawns :: TAGS [!#c:no_default_monsters&#minecraft:is_end&!minecraft:the_end] IDS[]
moose_spawns :: TAGS [#minecraft:is_overworld&#c:is_snowy&#c:is_wasteland | #minecraft:is_overworld&#c:is_snowy&#minecraft:is_taiga] IDS[bop:snowy_coniferous_forest,bop:snowy_fir_clearing,snowy_maple_woods,t:alpine_grove,t:snowy_badlands,t:snowy_maple_forest,t:snowy_shield,t:wintry_forest,t:wintry_lowlands,t:gravel_desert,t:skylands_winter,bop:snowblossom_grove]
mudskipper_spawns :: IDS[mc:mangrove_swamp,t:cave/underground_jungle]
mungus_spawns :: TAGS [#minecraft:is_overworld&#c:is_mushroom&#c:is_rare] IDS[t:mirage_isles]
murmur :: TAGS [#minecraft:is_overworld&!#c:no_default_monsters&!#minecraft:is_ocean&!#c:is_mushroom&!minecraft:deep_dark] IDS[t:cave/andesite_caves,t:cave/desert_caves,t:cave/diorite_caves,t:cave/granite_caves,t:cave/ice_caves,t:cave/infested_caves,t:cave/thermal_caves,t:cave/crystal_caves,t:cave/frostfire_caves,t:cave/mantle_caves,t:cave/deep_caves,t:cave/tuff_caves]
orca_spawns :: TAGS [#minecraft:is_ocean&#c:is_cold/overworld] IDS[]
platypus_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_river&!#c:is_cold/overworld] IDS[bop:tundra_bog,t:warm_river]
potoo_spawns :: IDS[mc:dark_forest]
raccoon_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_forest | #minecraft:is_overworld&!#minecraft:is_savanna&#c:is_plains | #minecraft:is_overworld&#minecraft:is_taiga] IDS[t:alpine_grove,t:birch_taiga,t:blooming_valley,t:lavender_forest,t:lavender_valley,t:moonlight_grove,t:moonlight_valley,t:sakura_grove,t:sakura_valley,t:cold_shrubland,t:highlands,t:hot_shrubland,t:rocky_shrubland,t:shield_clearing,t:steppe,t:valley_clearing,t:temperate_highlands,t:skylands_autumn,t:mirage_isles,bop:redwood_forest,mc:cherry_grove,bop:snowblossom_grove]
rain_frog_spawns :: TAGS [#c:is_dry/overworld&#c:is_hot/overworld&#c:is_sandy&!#minecraft:is_badlands] IDS[t:ancient_sands,t:desert_canyon,t:desert_oasis,t:desert_spires,t:sandstone_valley,t:red_oasis]
rattlesnake_spawns :: TAGS [#minecraft:is_badlands | #c:is_dry/overworld&#c:is_hot/overworld&#c:is_sandy] IDS[t:ancient_sands,t:desert_canyon,t:desert_oasis,t:desert_spires,t:red_oasis,t:sandstone_valley,t:warped_mesa,t:white_mesa,t:red_oasis]
rhinoceros_spawns :: TAGS [#minecraft:is_savanna] IDS[t:arid_highlands,t:brushland,t:fractured_savanna,t:savanna_badlands,t:savanna_slopes,t:shrubland,t:red_oasis]
roadrunner_spawns :: TAGS [#minecraft:is_badlands | #c:is_dry/overworld&#c:is_hot/overworld&#c:is_sandy] IDS[t:ancient_sands,t:desert_canyon,t:desert_oasis,t:desert_spires,t:red_oasis,t:sandstone_valley,t:warped_mesa,t:white_mesa,t:red_oasis]
rocky_roller_spawns :: TAGS [!#c:no_default_monsters&minecraft:dripstone_caves] IDS[t:cave/andesite_caves,t:cave/diorite_caves,t:cave/granite_caves]
seagull_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_beach] IDS[t:basalt_cliffs,t:granite_cliffs,t:gravel_beach,t:white_cliffs,t:skylands_autumn,t:skylands_spring,bop:dune_beach,mc:stony_shore]
seal_spawns :: TAGS [#minecraft:is_beach | #minecraft:is_overworld&#minecraft:is_ocean&#c:is_cold/overworld] IDS[t:gravel_beach,bop:dune_beach,mc:stony_shore]
shoebill_spawns :: TAGS [#minecraft:is_overworld&#c:is_swamp&!minecraft:mangrove_swamp] IDS[t:orchid_swamp,t:red_oasis]
skelewag_spawns :: TAGS [!#c:no_default_monsters&#minecraft:is_overworld&#minecraft:is_deep_ocean] IDS[]
skreecher :: TAGS [!#c:no_default_monsters&#alexsmobs:skreechers_can_spawn_wardens] IDS[]
skunk_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_forest&!#minecraft:is_savanna&!#c:is_cold/overworld&!minecraft:sparse_jungle] IDS[t:birch_taiga,t:blooming_valley,t:mirage_isles,t:lavender_valley,t:lavender_forest,t:moonlight_grove,t:moonlight_valley,t:sakura_grove,t:sakura_valley,t:temperate_highlands,mc:cherry_grove]
snow_leopard_spawns :: TAGS [#minecraft:is_overworld&#c:is_snowy] IDS[mc:snowy_slopes,mc:frozen_peaks,mc:jagged_peaks,t:frozen_cliffs,t:glacial_chasm,t:snowy_badlands&terralith:snowy_maple_forest,t:emerald_peaks,t:rocky_mountains,t:scarlet_mountains,t:snowy_shield,t:skylands_winter]
soul_vulture_spawns :: TAGS [!#c:no_default_monsters&minecraft:soul_sand_valley] IDS[byg:warped_desert,incendium:weeping_valley]
spectre_spawns :: TAGS [#minecraft:is_end&!minecraft:the_end] IDS[]
straddler_spawns :: TAGS [!#c:no_default_monsters&minecraft:basalt_deltas] IDS[bop:withered_abyss,incendium:volcanic_deltas,incendium:withered_forest]
stradpole_spawns :: TAGS [!#c:no_default_monsters&minecraft:basalt_deltas] IDS[bop:withered_abyss,incendium:volcanic_deltas,incendium:withered_forest]
sugar_glider_spawns :: IDS[mc:birch_forest,mc:old_growth_birch_forest,t:white_cliffs]
sunbird_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_mountain] IDS[mc:snowy_slopes,mc:frozen_peaks,mc:jagged_peaks,t:blooming_valley,t:emerald_peaks,t:painted_mountains,t:rocky_mountains,t:scarlet_mountains,t:stony_spires,t:volcanic_crater,t:volcanic_peaks,t:skylands_autumn,t:skylands_spring,t:skylands_summer,t:skylands_winter,t:savanna_badlands,t:savanna_slopes,t:yellowstone,t:yosemite_cliffs,t:bryce_canyon,t:jungle_mountains,t:haze_mountain,t:windswept_spires,t:desert_spires,t:desert_canyon,t:basalt_cliffs,t:granite_cliffs,t:white_cliffs]
tarantula_hawk_spawns :: TAGS [#c:is_dry/overworld&#c:is_hot/overworld&#c:is_sandy&!#minecraft:is_badlands] IDS[t:ancient_sands,t:desert_canyon,t:desert_oasis,t:desert_spires,t:sandstone_valley,t:red_oasis]
tasmanian_devil_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_forest&!#minecraft:is_savanna&!#c:is_cold/overworld&!minecraft:sparse_jungle] IDS[t:birch_taiga,t:blooming_valley,t:mirage_isles,t:lavender_valley,t:lavender_forest,t:moonlight_grove,t:moonlight_valley,t:sakura_grove,t:sakura_valley,t:temperate_highlands]
terrapin_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_river&!#c:is_cold/overworld] IDS[bop:tundra_bog,t:warm_river]
tiger_spawns :: IDS[mc:bamboo_jungle,bop:bamboo_grove,mc:cherry_grove,t:sakura_grove,t:sakura_valley,t:amethyst_canyon,t:amethyst_rainforest,t:skylands_spring,bop:snowblossom_grove]
toucan_spawns :: TAGS [#minecraft:is_overworld&#minecraft:is_jungle&!minecraft:bamboo_jungle] IDS[t:amethyst_canyon,t:amethyst_rainforest,t:jungle_mountains,t:rocky_jungle,t:tropical_jungle,t:skylands_summer]
triops_spawns :: TAGS [#c:is_dry/overworld&#c:is_hot/overworld&#c:is_sandy&!#minecraft:is_badlands] IDS[t:ancient_sands,t:desert_canyon,t:desert_oasis,t:desert_spires,t:sandstone_valley,t:red_oasis]
tusklin_spawns :: TAGS [#minecraft:is_overworld&#c:is_snowy&#c:is_plains] IDS[mc:ice_spikes,t:snowy_badlands,t:gravel_desert,bop:snowblossom_grove]
underminer :: TAGS [#minecraft:is_overworld&!#minecraft:is_ocean&!#c:is_mushroom&!minecraft:deep_dark] IDS[t:cave/andesite_caves,t:cave/desert_caves,t:cave/diorite_caves,t:cave/granite_caves,t:cave/ice_caves,t:cave/infested_caves,t:cave/thermal_caves,t:cave/crystal_caves,t:cave/frostfire_caves,t:cave/mantle_caves,t:cave/deep_caves,t:cave/tuff_caves]
void_worm_spawns :: IDS[]
warped_mosco_spawns :: IDS[]
warped_toad_spawns :: IDS[mc:warped_forest,byg:crimson_gardens,byg:warped_desert,incendium:inverted_forest,incendium:quartz_flats]
```

Reading the table: no BWG, Regions Unexplored or Twilight Forest biome ID appears in any list, so those biomes only get these mobs through the tag rows. Terralith and BOP IDs named here were not checked against the pack's 165 disabled biomes (unconfirmed).

## 3. Biomes, worldgen, structures

- **No biomes, dimensions, structures or ores.** `data/alexsmobs/worldgen/` holds one configured and one placed feature (`leafcutter_anthill`) and nothing else (jar listing).
- Decorative blocks only: `end_pirate_anchor`, `_anchor_winch`, `_door`, `_flag`, `_ship_wheel`, `_trapdoor`, `purpur_planks` (+ slab, stairs, wall), `phantom_sail`, `spectre_sail`. No structure using them is in the data (code-side generation unconfirmed).
- Beached cachalot whales are a spawner event (`BeachedCachalotWhaleSpawner`), not a structure.
- Also: 2 painting variants (`dog_poker`, `nft`), 5 banner patterns (australia_0, australia_1, bear, brazil, new_mexico), 2 jukebox songs (`daze`, `thime`).

## 4. Machines and functional blocks

Recipe serializers registered (`reference/dumps/recipe_serializer.txt`): only `alexsmobs:bison_upgrade` and `alexsmobs:mimicream_repair`. No new recipe types. The 84 JSON recipes (`data/alexsmobs/recipe/`) are vanilla crafting, smelting, smoking and campfire types.

- `capsid` (Enderiophage drop): holds a stack; items float up into a capsid or inventory above. **Capsid recipes are a custom datapack registry**, `data/alexsmobs/capsid_recipes/` (`CapsidRecipeManager`, not a recipe type). Four ship: `mosquito_larva` -> `mysterious_worm` (120 ticks), `minecraft:cod` -> `cosmic_cod` (120), `dimensional_carver` -> `shattered_dimensional_carver` (200), any `#c:music_discs` -> `music_disc_daze` (120). Format: `ingredients` (item or tag), `result {id, count}`, `time`. JEI has a category class; no EMI plugin class is in the jar.
- `transmutation_table`: transmutes a whole stack into one of three offered items for XP levels (`transmutingExperienceCost` 3). Offers come from loot tables `gameplay/transmutation_table_common|uncommon|rare` plus items learned from use; weights shift (`transmutingWeightAddStep` 3.0, `transmutingWeightRemoveStep` 4.0). Any stackable item is accepted except `transmutationBlacklist` (default `minecraft:beacon`); `limitTransmutingToLootTables` stops it learning new items; explodes when broken (`transmutingTableExplodes`). It converts items without recipes.
- Mimicream copy: `mimicream_repair` serializer, 8 mimicream + a damageable item copies it with enchantments at zero durability; `mimicreamBlacklist` default has `blood_sprayer` and `hemolymph_blaster`; toggle `mimicreamRepair`.
- `gustmaker` (redstone gust), `sculk_boomer` (damage trap on sculk sensor), `void_worm_beak` (redstone biter), `void_worm_effigy`, `hummingbird_feeder`, `banana_slug_slime_block` + `crystalized_banana_slug_mucus` (turns adjacent water into crystal mucus: a water-draining tool), `rainbow_glass` (emits light), `bison_fur_block`, `bison_carpet`, `straddlite_block`, eggs (crocodile, caiman, platypus, terrapin, triops), `leafcutter_ant_chamber` (grows `gongylidia`), `skunk_spray`, `banana_peel`, `ender_residue`, `sand_circle`, `red_sand_circle`.
- Brewing: `ProperBrewingRecipe` plus `MixinBrewingStandBlockEntity` add potions (Clinging, Lava Vision, Poison Resistance, Soulsteal, Knockback Resistance, Bug Pheromones, Speed III from gazelle horn). Mixin internals not read.

## 5. Materials, foods, drops

- Mob drops used as materials: `bear_dust`, `bear_fur`, `bison_fur`, `kangaroo_hide` (smelts to leather), `crocodile_scute`, `rocky_shell`, `straddlite` (+ block), `elastic_tendon`, `centipede_leg`, `cockroach_wing` (+ fragment), `tarantula_hawk_wing` (+ fragment), `void_worm_eye` / `_mandible`, `farseer_arm`, `mimicream`, `warped_muscle`, `hemolymph_sac`, `blood_sac`, `mosquito_proboscis`, `mosquito_larva`, `maggot`, `shark_tooth`, `serrated_shark_tooth`, `cachalot_whale_tooth`, `ambergris` (fuel for 64 items; sells to fishermen), `lost_tentacle`, `komodo_spit`, `gongylidia`, `fish_oil`, `fish_bones`, `moose_antler`, `gazelle_horn`, `froststalker_horn`, `guster_eye`, `mungal_spores`, `rainbow_jelly`, `banana_slug_slime`, `dimensional_carver_shard_0..10`, `emu_feather`, `roadrunner_feather`, `raccoon_tail`, `rattlesnake_rattle`, `skreecher_soul`, `soul_heart`, `spiked_scute`, `shed_snake_skin`, `dropbear_claw`, `pocket_sand`, `halo`.
- Foods: `banana` (jungle leaves, `bananaChance` 200), `acacia_blossom` (acacia leaves, `acaciaBlossomChance` 130), `raw_catfish` / `cooked_catfish`, `kangaroo_meat` / `cooked_kangaroo_meat` / `kangaroo_burger`, `lobster_tail` / `cooked_lobster_tail`, `moose_ribs` / `cooked_moose_ribs`, `boiled_emu_egg`, `sopa_de_macaco`, `mosquito_repellent_stew`, `shrimp_fried_rice` (item tag `shrimp_rice_fryables`; the shipped `c:crops/rice` tag is empty), `blobfish`, `flying_fish`, `rainbow_jelly`, `lava_bottle` (`lavaBottleEnabled`).
- Tags added by the jar: `c:crops/banana`, `c:fruits/banana`, `c:eggs` (crocodile, platypus, emu, terrapin, caiman eggs), `c:heart` (soul_heart), `c:armors/helmets|chestplates|leggings|boots`, `c:tools/pickaxes` (ghostly_pickaxe), `c:music_discs`, `c:crops/rice` (empty); `minecraft:pickaxes`, `swords` (skelewag_sword), `arrows` (shark_tooth_arrow), `flowers` (acacia_blossom), `fishes` (blobfish, flying_fish, raw and cooked catfish), `bookshelf_books`, `cluster_max_harvestables`, `frog_food` (fly), `powder_snow_walkable_mobs`, `freeze_immune_entity_types`, mineable tags, `painting_variant/placeable`. Own namespace: 126 item, 55 block, 30 entity-type, 10 worldgen tags.
- `alexsmobs:underminer_ores` = `#c:ores`, so ores the pack adds to `c:ores` are what the underminer reveals.
- **No ores, no metals, no coal or iron analogue.**
- Loot: 131 entity and block drop tables plus gameplay tables (seal, anteater, pupfish, platypus, sugar glider rewards; trader elephant chest; transmutation tables).

## 6. Gear and items with mechanics

- Tools and weapons: `tendon_whip` (reach, hits 3 mobs, auto-targets), `squid_grapple` (up to 4 tentacles, grapple), `vine_lasso`, `stink_ray`, `blood_sprayer`, `hemolymph_blaster`, `skelewag_sword`, `shark_tooth_arrow`, `ghostly_pickaxe`, `dimensional_carver`, `shattered_dimensional_carver`, `falconry_glove`, `falconry_hood`, `echolocator` (finds caves, limited uses), `endolocator` (stronghold; 4 ender pearls), `pupfish_locator`, `pocket_sand`, `maraca`, `chorus_on_a_stick`, `animal_dictionary`.
- Armor: `rocky_chestplate` (rolling), `crocodile_chestplate` (swim speed), `centipede_leggings` (wall climb), `emu_leggings` (`emuPantsDodgeChance` 0.45), `roadrunner_boots` (sand speed), `flying_fish_boots`, `froststalker_helmet`, `moose_headgear`, `frontier_cap`, `spiked_turtle_shell`, `tarantula_hawk_elytra`, `straddle_helmet`, `unsettling_kimono`, `shield_of_the_deep`, hats (`fedora`, `sombrero`, `novelty_hat`).
- Mounts: `straddleboard` (lava surfing) with `straddle_saddle`; enchantments `alexsmobs:board_return`, `serpentfriend`, `straddle_jump`, `lavawax` (all `supported_items = alexsmobs:straddleboard`, empty `effects`; config `straddleboardEnchants`). `pigshoes` for tusklins via piglin bartering (`tusklinShoesBarteringChance` 0.025).
- Effect classes (`AMEffectRegistry`): Earthquake, Poison Resistance, Debilitating Sting, Soulsteal, Sunbird, Orca's Might, Tiger's Blessing, Ender Flu, Fear, Lava Vision (`lavaVisionOpacity` 0.65), Bug Pheromones, Clinging, Fleet-Footed, Oiled, Knockback Resistance, Exsanguination, Mosquito Repellent, Power Down. Registry IDs not dumped by me (unconfirmed).

## 7. Integration with other mods

- Hard: Citadel. Optional: JEI (`compat/jei/AlexMobsJEIPlugin`, capsid category). Both JEI 19.70 and EMI 1.1.24 are installed.
- Data: `data/domesticationinnovation/tags/entity_types/petstore_*` (Domestication Innovation, not installed).
- No `neoforge:mod_loaded` conditions anywhere in the data (grep: 0 hits). Spawn lists name Terralith, BOP, AlexsCaves (installed) and BYG, Incendium, Autumnity (not installed) biome IDs.
- No class or data reference found to Twilight Forest, Mowzie's Mobs, Born in Chaos, Creeper Overhaul, Enderman Overhaul or Rotten Creatures (the grep was noisy for short names; read as "not found").
- Tag-level contact: `c:` biome tags, `#c:ores` (underminer), `#c:music_discs` (capsid), `c:crops/rice`.

## 8. World-changing behaviour

Config toggles are in `alexsmobs.toml [general]` unless noted.
- **Biome conversion**: `mungusBiomeTransformationType` 2, `mungusBiomeMatches` (red/brown mushroom -> mushroom_fields + mycelium; crimson/warped fungus -> crimson/warped forest + nylium). A Mungus with 5 mushrooms explodes and rewrites the local biome; block tags `mungus_replace_mushroom` (grass block, dirt, coarse dirt, podzol, mycelium) and `mungus_replace_nether` (netherrack, warped and crimson nylium). Rabbits become Bunfungus with mungal spores (`bunfungusTransformation`).
- Block breakers: cachalot whale (`cachalotDestruction`: ice, planks, logs, wooden stairs and slabs, wool, lily pads), orca (ice, frosted ice, lily pad), gorilla (leaves, bamboo), warped mosco (leaves, nether and warped wart blocks), void worm (leaves, bamboo, chorus), leafcutter ants (leaves, `leafcutterAntBreakLeavesChance` 0.2), anteater (anthills), tamed mantis shrimp (chosen block), endergrade (chorus flowers), laviathan (lily pads), gelada monkey (grass when fed wheat), toucan (places saplings), elephant (tears leaves), bison (clears snow layers), guster (flings dropped items).
- Thieves: raccoon (`raccoonStealFromChests`; chests, barrels, villagers), crow (`crowsStealCrops`), seagull (`seagullStealing`, `seagullStealingBlacklist`), cockroach (eats dropped food), catfish (swallows items and small mobs).
- Mob-versus-vanilla: spiders attack flies, wolves attack moose, polar bears attack seals, cats and foxes attack jerboas, dolphins attack flying fish, `flyNetherConversion` (fly -> crimson mosquito), `squidLightningConversion` (squid -> giant squid), `warpedMoscoTransformation`, `emuTargetSkeletons`.
- Loot: global loot modifiers add bananas to jungle leaves, acacia blossoms to acacia leaves, ancient dart to jungle temple chests and pigshoes to piglin bartering (`addLootToChests` gates the last two; there are no other chest loot changes in the jar). `wanderingTraderOffers` adds animal-themed trades; fishermen buy ambergris. `giveBookOnStartup` = true gives each new player the animal dictionary.
- Others: `skreechersSummonWarden`, `transmutingTableExplodes`, `falconryTeleportsBack` false.
- Mixins (`alexsmobs.mixins.json`): `AbstractArrowAccessor`, `MixinBlock`, `MixinBrewingStandBlockEntity`, `NoiseBasedChunkGeneratorAccessor`, client `GUIAnimalDictionaryMixin`; plus `META-INF/accesstransformer.cfg`. Purposes of `MixinBlock` and the chunk-generator accessor were not read (unconfirmed).

## Flags for the pack

**Theme, art style, overlaps**
- 113 entity types in a stylised, larger-than-vanilla style (elephant, bison, gorilla, void worm). Spirit and fantasy creatures in the jar: `spectre`, `skreecher`, `underminer`, `murmur`, `farseer`, `guster`, `void_worm`, `mimicube`, `enderiophage`, `cosmaw`, `bunfungus`, `mungus`, `flutter`, `sunbird`, `comb_jelly`.
- Spawns are biome-modifier entries plus Citadel JSON, so InControl rules sit on top. Off switches: weight 0 or an empty `biomes` list.
- Functional overlap with other pack mods (by role only; the other mods' own mob lists were not read): crocodilians and snakes (crocodile, caiman, alligator snapping turtle, anaconda, rattlesnake); forest mammals (raccoon, skunk, grizzly, moose, bison, tasmanian devil); Nether undead and insects (soul_vulture, bone_serpent, dropbear, crimson_mosquito, straddler, laviathan, warped_toad) against Born in Chaos and Rotten Creatures; End mobs (endergrade, enderiophage, cosmaw, cosmic_cod, spectre, mimicube, void_worm, farseer) against Enderman Overhaul; birds (crow, blue_jay, bald_eagle, hummingbird, toucan, seagull, roadrunner, shoebill, emu).
- Twilight Forest: not referenced by this jar; no Twilight biome is named in any spawn list.

**Biome lists: tags versus exact IDs**
- Rows are broad vanilla and `c:` tag rules plus exact `terralith:`, `biomesoplenty:` and a few `minecraft:` and `alexscaves:` IDs; BYG, Incendium and Autumnity IDs are inert. No BWG, Regions Unexplored or Twilight ID is named.
- ID-only or near-ID-only species (no broad tag row): `tiger`, `caiman`, `mudskipper`, `sugar_glider`, `potoo` (dark_forest), `flutter` (lush_caves), `froststalker`, `comb_jelly`, `rocky_roller` (dripstone_caves tag plus 3 Terralith caves), `skunk` and `tasmanian_devil` (forest tag minus cold, plus IDs).
- Cave mobs (`cave_centipede`, `cockroach`, `murmur`, `underminer`) use `is_overworld` minus ocean, mushroom and deep dark, plus Terralith cave IDs.
- Not verified: overlap of these ID lists with the 165 disabled biomes, and whether the `c:` tags are populated for kept biomes (no biome-tag dump in `reference/dumps/`).

**Materials and recipes**
- The mod adds no ores or metals. Recipes in `data/alexsmobs/recipe/` (84 files) that use vanilla materials the pack is reworking: `flint_n_steel_dropbear_claw` (replaces the iron ingot), `endolocator` (ender pearls), `enderiophage_rocket` (iron nuggets, end stone), `dimensional_carver` (netherite), `transmutation_table` (obsidian, nether star), and tool, armor and mount recipes. Exact ingredients were not tabulated.
- Processing: no machines. The item-changing blocks are `capsid` (datapack registry `capsid_recipes`, 4 recipes; replaceable by overriding those JSON files, not through the recipe event) and `transmutation_table` (XP-priced, loot-table-weighted, accepts nearly any stackable; limited only by `transmutationBlacklist` and `limitTransmutingToLootTables`).
- Recipe viewers: capsid category exists for JEI (class in jar); EMI display of it is unconfirmed.
- `shrimp_fried_rice` depends on a `#c:crops/rice` item that this mod leaves empty.

**Gas engine, Nether, End**
- No gas or fluid system in the mod. Lava is used by `laviathan`, `straddler`, `bone_serpent`, `stradpole`, `lava_bottle` and `lavawax`.
- Nether spawn rules use `minecraft:is_nether` or vanilla Nether biome IDs (nether_wastes, crimson_forest, warped_forest, soul_sand_valley, basalt_deltas), BOP Nether IDs (`crystalline_chasm`, `visceral_heap`, `withered_abyss`), and negate `c:no_default_monsters`.
- End spawn rules use `minecraft:is_end` minus `minecraft:the_end` and `small_end_islands` (outer islands), with the Enderiophage excluded from barrens and highlands too.
- Item chains cross dimensions: Nether-sourced `mosquito_larva` (fly -> mosquito in the Nether, `crimson_mosquito` drops) -> capsid -> `mysterious_worm` -> void worm in the End; `cod` -> capsid -> `cosmic_cod` -> `cosmaw` taming; void worm drops + netherite -> `dimensional_carver`; farseer needs world-border travel.

**Unconfirmed**: mob-to-structure mapping of the four structure spawn overrides; `MixinBlock` and `NoiseBasedChunkGeneratorAccessor` purposes; whether anything spawns `sea_bear`; exact effect registry IDs; EMI display of capsid recipes; differences from the 1.20.1 original beyond section 0; overlap with the 165 disabled biomes; contents of the `c:` biome tags in this pack; the port's repository was not opened.