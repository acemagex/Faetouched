# Born in Chaos, Zombie Awareness, CoroUtil, Citadel: jar survey

Jars read 2026-11-20: `born_in_chaos_[Neoforge]_1.21.1_1.7.6.jar` (born_in_chaos_v1), `zombieawareness-neoforge-1.21.0-1.13.2.jar`, `coroutil-neoforge-1.21.0-1.3.8.jar`, `citadel-2.7.1-1.21.1.jar`. Primary sources are the jars (via `tools/jar.js`), the pack's `minecraft/config/`, and the two Modrinth project pages (1kcHy4de, mMTOWOaA). "Inferred" marks reading from class/field names without running the game; "unconfirmed" marks anything not established.

Scratch data (jar listings, per-mob spawn dump): `C:\Users\Ace\AppData\Local\Temp\claude\7f23f85d820ce32e\ad3f34a5-e4cb-49e8-be92-a1ab2dbe14bc\scratchpad\bic-za\` (spawn-summary.txt, recipes.txt, events.txt).

---

## 1. Born in Chaos 1.7.6 (born_in_chaos_v1)

### What it is
- MCreator-generated: packages `net/mcreator/borninchaosv/{block,entity,item,potion,procedures,init,...}` (515 `procedures` classes, 368 entity classes). Authors Mongoose_artist + MCreator. Required dep: NeoForge >=21.1.65, Minecraft 1.21.1. Optional (declared): geckolib, jei. Animations use GeckoLib (installed: geckolib 4.9.3), so treat GeckoLib as effectively required (Modrinth says "Requires GeckoLib"). [jar META-INF/neoforge.mods.toml; Modrinth 1kcHy4de]
- No config file (nothing in `minecraft/config/` for it). All switches are world game rules (below) and datapack JSON.
- Content: 98 entity types (about 75 living, rest projectiles/minions/phase variants), 240 items, 111 blocks, 61 mob effects, 12 brewing recipes (code: `recipe/brewing/*`), 31 structures, 5 worldgen features, ~124 advancements, 2 jukebox songs, 2 damage types (piercing, punishment). Spawn-egg-only/boss/phase entities are many.

### Entity types
Registered in `BornInChaosV1ModEntities` (all `born_in_chaos_v1:<id>`). Category from the jar: MONSTER unless noted.

Natural spawners (each has a `neoforge:add_spawns` biome modifier; weight, min-max group):
- Undead/zombie line: decrepit_skeleton (20, 1), skeleton_demoman (12, 1; explodes), decaying_zombie (30, 1), baby_skeleton (25, 1-2), siamese_skeletons (16, 1), barrel_zombie (25, 1), door_knight (13, 1), skeleton_thrasher (8, 1), zombie_clown (8, 1), zombie_bruiser (16, 1), zombie_lumberjack (25, 1), zombie_fisherman (30, 1), phantom_creeper (8, 1), fallen_chaos_knight (5, 1), bonescaller (11, 1; summons skeletons), supreme_bonescaller (1, 1; mini-boss, has stage_2).
- Spirits: restless_spirit (20, 1; flier), spirit_of_chaos (8, 1), spirit_guide (16, 1) and spirit_guide_assistant (9, 2), seared_spirit (5, 1; plains/sunflower_plains only), dark_vortex (14, 1), nightmare_stalker (4, 1; follow range 80), firelight (15, 1-3; crimson_forest, nether_wastes), bone_imp (25, 1-2; basalt_deltas, nether_wastes).
- Arthropods/animals: baby_spider (16, 3-5), mother_spider (13, 1), corpse_fly (12, 1-3), swarmer (11, 1), bloody_gadfly (15, 1), dread_hound (15, 3-5), dire_hound_leader (4, 1), corpse_fish (7, 3-5; WATER_CREATURE), glutton_fish (2, 1; WATER_CREATURE), thornshell_crab (8, 1; CREATURE; beach, frozen_river, mangrove_swamp, river, stony_shore, swamp).
- Mini-bosses: lifestealer (3), krampus (2) with krampus_henchman (9, 2-3), missioner (Missionary, 4), dire_hound_leader.
- Halloween set: mr_pumpkin (15, 1-3), mrs_pumpkin (13), senor_pumpkin (10, 1-2), pumpkin_bruiser (10), pumpkin_dunce (16, 3), sir_pumpkinhead (4; boss).
- Total add_spawns weight in "any biome" lists is about 496 across ~39 MONSTER entries (computed from the modifier JSONs; vanilla MONSTER weights in a biome sum to roughly 400). My reading: it roughly doubles the monster pool per biome, though many entries then fail their own predicates (see below). Unconfirmed in game.

Non-natural (spawn egg, summon, boss phases, minions): baby_skeleton_minion, controlled_baby_skeleton, controlled_spiritual_assistant, baby_spider_controlled (CREATURE), bone_imp_minion, supreme_bonescaller_stage_2, phantom_creeper_copy, phantom_bomb_entity, pumpkin_spirit, pumpkin_bomb, infernal_spirit, felsteed / riding_felsteed / lords_felsteed / riding_lords_felsteed, sir_pumpkinhead_without_horse, sir_the_headless, pumpkinhead, lord_pumpkinhead (+ _withouta_horse, lord_the_headless, lord_pumpkinhead_head), scarlet_persecutor, diamond_termite, maggot (corpse maggot), lifestealer_true_form, missionary_raider (extends the raid: adds `Raid$RaiderType` entry via `enumextensions.json`), `*_not_despawn` variants (decaying_zombie, door_knight, bonescaller, supreme_bonescaller, skeleton_thrasher, dread_hound, firelight, zombie_clown, seared_spirit), and 14 MISC projectiles (staff, easter eggs, bombs, pistol bullets, missionary_charge).
Tags: `minecraft:entity_type/{undead,aquatic,arthropod,illager,raiders}` additions; `forge:entity_types/spirit` (spirit weapons).

Sample stats (attributes in `createAttributes`): decrepit skeleton 15 HP; decaying zombie 25 HP/4 dmg; door knight 30 HP/armor 7/6 dmg; fallen chaos knight 40 HP/armor 20; skeleton thrasher 50 HP/armor 10/8 dmg; zombie bruiser 60 HP; seared spirit 50 HP/10 dmg; dread hound 17 HP/5 dmg; dire hound leader 100 HP/10 dmg; mother spider 90 HP; glutton fish 90 HP/12 dmg; nightmare stalker 70 HP/7 dmg; lifestealer 100 HP/armor 16; missionary 150 HP/9 dmg; sir pumpkinhead 160 HP; pumpkin bruiser 90 HP; krampus 250 HP/armor 10/14 dmg.

### How and when they spawn
- Biome modifiers: 50 files in `data/born_in_chaos_v1/neoforge/biome_modifier/`. Most use `"biomes": {"type":"neoforge:any"}`, i.e. every biome of every dimension (Overworld, Nether, End, Twilight Forest). Explicit lists only for: bone_imp, firelight (Nether), seared_spirit (plains), thornshell_crab (water/beach), plus features.
- The real filter is the spawn placement predicate: each entity's `init(RegisterSpawnPlacementsEvent)` registers ON_GROUND (or water) with Operation.REPLACE, calling a `...Natural...Procedure` (so vanilla `checkMonsterSpawnRules` is replaced; inferred consequence: no vanilla peaceful/light-7 check, the mob's own rules decide).
- Common rule (decrepit_skeleton, decaying_zombie, etc.): the mob's game rule is true; light: (sees sky and block+sky light <= 4) or (no sky and light 0); biome is not `minecraft:deep_dark`, not `minecraft:mushroom_fields`; dimension is the Overworld; biome is in `#minecraft:is_overworld` OR `#terralith:all_terralith_biomes` (some add extra exact biome IDs, e.g. `plains`, `alexscaves:toxic_caves`). [e.g. `DecayingZombieNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure`]
- Water-edge mobs (barrel_zombie, bloody_gadfly, zombie_fisherman, corpse_fish, glutton_fish): tag/structure based (`#is_river`, `#is_beach`, `#is_swamp`, `#is_ocean`, `has_structure/swamp_hut`, ocean ruins, shipwreck, ocean monument, `deep_ocean`, `mangrove_swamp`). Spirit guide(s): desert/badlands/savanna, `#sandy/#hot/#dry`, `has_structure/mineshaft_mesa`. zombie_lumberjack: `#is_forest`/`#is_taiga`. seared_spirit: plains and `has_structure/village_plains`, no game rule. firelight and bone_imp: game rule only (biome list does the filtering, Nether). thornshell_crab: no procedure found (cause: not looked further).
- Time gates (uses `LevelAccessor.dayTime()`, so it follows the world clock): nightmare_stalker needs dayTime >= 61000 (3rd night; also `theappearanceoftheNightmareStalker` rule); lifestealer, krampus (+henchman) and missioner need dayTime >= 228400 (about the 10th night). Modrinth text agrees ("third night", "tenth night").
- Halloween set (`SerPumpkinheadSpavnProcedure`): needs `serPumpkinheadSpawn` and `seasonalEvents` true and the server's real calendar date in Oct 25 - Nov 7 (Calendar month 9 day 25-31, or month 10 day 1-7), or `halloweenEvent` true; same light/biome rule. Modrinth says "Oct 25 - Nov 5"; the jar says Nov 7.
- Night-time/dark only in effect (light rule), not an explicit "night" check.
- Seasonal events: three `EntityJoinLevelEvent` handlers act on vanilla `Zombie` and `Skeleton` instances (Zombie covers husk, drowned, zombie villager, modded subclasses). When `seasonalEvents` is on (default true) and the date matches (or the constant-event rule is true), 25-35% of them are given event headgear/weapons, and a matching LivingDeath handler adds event drops:
  - Halloween Oct 25 - Nov 7: pumpkin/infernal-pumpkin heads, sweet sword/axe, candy.
  - Chilling Horror Dec 21 - Jan 10 (Calendar month 11 day 21-31, or month 0 day 1-10): creepy nutcracker or spooky snowman head, nut hammer, snow-themed drops.
  - Chaotic Spring Apr 10 - 22 (month 3): killer rabbit ears helmet, carrot sword, easter eggs.
  This modifies vanilla mobs, not only BIC mobs.
- Spawners/structures: 31 structures use `random_spread` in surface structure sets (graves of named people, dark/observation towers, clown caravans, farm, firewell, mound of hounds, infernal pumpkin, spacing 36 to 200 chunks). Biomes use bare names (`plains`, `dark_forest`...) and vanilla tags (`#is_forest`, `#is_taiga`, `#is_savanna`, `#stronghold_biased_to`), so vanilla-biome-only except where other mods add to those tags. Chest tables are `minecraft:chests/{basic_chest,chest_level_1..3,farm_drop,firewell_d,shater}` (custom names in the minecraft namespace).

### Switching spawns off
- 41 boolean game rules (category SPAWNING), all default true except `halloweenEvent`, `chillingHorrorEvent`, `chaoticSpringEvent` (default false, "constant event" overrides). Per-mob: decrepitSkeletonSpawn, skeletonBombSpawn (demoman), decayingZombieSpawn, babySkeletonSpawn (also siamese), zombiesinaBarrelSpawn, phantomCreeperSpawn, doorKnightSpawn, restlessSpiritSpawn, skeletonThrasherSpawn, firelightSpawn, bonescallerSpawn (also supreme), boneImpSpawn, darkVortexSpawn, dreadHoundSpawn (also dire hound leader), fallenChaosKnightSpawn, serPumpkinheadSpawn (all Halloween set), zombieClownSpawn, spiritGuideSpawn (and assistant), corpseFlySpawn (also swarmer), bloodyGadflySpawn, corpseFishSpawn, zombieFishermanSpawn, thornshellCrabSpawn, gluttonFishSpawn, zombieBruiserSpawn, zombieLumberjackSpawn, missionarySpawn, spiritOfChaosSpawn, lifestealerSpawn, babySpiderSpawn, motherSpiderSpawn, krampusSpawn (henchman too), theappearanceoftheNightmareStalker. Other rules: generationofInfectedDiamonds, disappearanceofSpiritsUndertheSun, soulStratificationEffect, maggotsAppearance, naughtinessMechanics, seasonalEvents. Seared spirit has no spawn rule.
- Game rules are per world (level data), not datapack-settable; set with `/gamerule` or a server-start script (unconfirmed how the pack would apply them to every world).
- Datapack route: a datapack file with the same path overrides a biome modifier (e.g. empty/`neoforge:none`); InControl spawn rules also apply (the author's plan). The mod itself suggests In Control, Bad Mobs, Born In Configuration (Modrinth).
- Per-mob KubeJS route: installed KubeJS 2101.7.2 has `EntityEvents` fields TARGET, DEATH, BEFORE_HURT, AFTER_HURT, CHECK_SPAWN (event class `CheckLivingEntitySpawnKubeEvent`, exposes entity, level, xyz, MobSpawnType, spawner), SPAWNED, ENTITY_DROPS. Whether CHECK_SPAWN can cancel BIC's natural spawns was not tested (inferred yes: vanilla position-check event fires after the placement predicate).

### Mechanics (what plays differently)
- Death/health: Dark Ward effect (item dark_atrium) and Bone Barrier (item bone_heart) negate lethal/one hit; Death Totem variant saves from death in exchange for hunger.
- Naughtiness (game rule naughtinessMechanics): killing animals and villagers (especially babies) adds hidden points; high points summon krampus_henchman then krampus. Reduced by fertilising plants/taming animals; `evilometer` shows points; creepy cookies -3, spiritual gingerbread +3.
- Dark metal: ingot from `pieceofdarkmetal` (dark_metal_deposit drops pieceofdarkmetal, Fortune applies, Silk Touch keeps block) via vanilla crafting/blasting; dark metal armour via smithing_transform (Netherite equipment + armour plate); full set: rampage at low health, Wither resistance. Where the deposit generates: no biome modifier places it, so likely only in structures (inferred).
- Infected diamond ore (2 blocks): features at Y 0..16 (stone) and Y -128..-8 (deepslate), count 1 per chunk in `#is_overworld`; breaking releases diamond_termite (block loot table is empty; inferred). Also `black_argillite` stone (3 veins/chunk, Y -17..17, replaces stone/granite/diorite/andesite in `#is_overworld`), marigolds (8 vanilla flower biomes) and river_mint (beach/river/stony_shore).
- Weapons (all with data in `weapon_attributes/`, Better Combat 2.4.0 is installed): great_reaper_axe (kill chain = Rampage up to 5 stacks), skullbreaker_hammer (jump attack stuns), nightmare_scythe (lifesteal + wither + blocks abilities), frostbitten_blade (stacking slow, ice splash on use), soul_cutlass/soulbane (soul stratification: slow then damage at end), dark_ritual_dagger (sacrifice animals/minions), intoxicating_dagger, sharpened_dark_metal_sword (+undead), spiritual_sword (+spirits), shell_mace (+wet targets), spider_bite_sword (infect, baby spiders), nut_hammer (knocks off headgear), darkwarblade (very heavy; needs Strength), staffs (magic arrows, blindness, pumpkin, bonescaller staff), pumpkin pistol. Hats with effects: damned demoman hat (cannot remove, detonates at low HP), missionary hat, lord pumpkinhead hat, spiritual guide sombrero, nightmare mantle (faster in the dark), spiny shell armour (reflect damage).
- Effects (61): Rampage tiers, Stun, Intoxication, Myiasis, Infernal Flame, Soul Stratification, Vampiric Touch, Lifesteal, Dark Ward, Bone Barrier, Ice Barrier, Magic Depletion, Rotten Stink, Sweet Madness, Snow Storm, Stranglehold, Living Cocoon, Terrifying Presence and others. Brewing recipes use `BrewingRecipeRegistry` code (12 recipes). "Ethereal Spirit" item gates the five charms.
- Foods: candy (holiday, magical holiday, mint, coffee, caramel pepper, gummy vampire teeth, chocolate heart, eternal candy), monster flesh (+smoked), fried maggot, rotten/smoked fish, sea terror eye/stomach, creepy cookies, mint ice cream.
- Recipes: only vanilla types (96 shaped, 31 shapeless, 16 stonecutting, 6 smithing_transform, smelting 3, blasting 2, smoking 4, campfire_cooking 2); no custom machine or recipe type. `neoforge:data_maps` compostables. One recipe outputs `minecraft:campfire` (fire_dust_k_4).
- Other: warning sound / chat messages for stalker and mini-boss arrival (`stalkerwarning`, `minibosseswarning`); `LivingIncomingDamageEvent` handlers (43) implement most attack side effects, so they alter damage globally for matching attackers.

### Scriptability (MCreator)
- Goals are hard-coded Java (anonymous goal classes in each entity class). Health/damage/armour are plain attributes, so KubeJS attribute modification and `EntityEvents` apply; there is no data-driven brain/goal definition and KubeJS 2101.7.2 has no goal-selector API (grep for `goalSelector` found nothing in the KubeJS jar). Deep changes need a mixin or an own mod.

### Integration with other mods
- Hard-coded Alex's Caves biome IDs in spawn predicates: `alexscaves:toxic_caves` (decaying_zombie, door_knight), `alexscaves:forlorn_hollows` (corpse_fly, swarmer), `alexscaves:abyssal_chasm` (glutton_fish).
- `terralith:all_terralith_biomes` tag in spawn predicates.
- Better Combat weapon attributes (data), GeckoLib (rendering), optional JEI info page.
- Nothing for Twilight Forest, Mowzie's, Alex's Mobs, InControl (beyond generic spawn systems).

---

## 2. Zombie Awareness 1.21.0-1.13.2 (zombieawareness) and CoroUtil

### What it changes
- Author Corosus. Deps: NeoForge, Minecraft 1.21.x, CoroUtil >=1.21.0-1.3.7 (mandatory, both sides). Mixins (15, mojmap): finalizeSpawn, LivingEntity.tick, Mob target/stroll/path-recompute hooks, Player destroy speed, ServerPlayerGameMode block break, Explosion, level events, playSeededSound, NoteBlock, entity NBT, server start. Exact targets are inferred from signatures (no annotations visible).
- Applies only to mobs in the `enhancedMobs` list (MobLists.toml), not all hostiles. Pack file contents: minecraft zombie, husk, creeper, skeleton, stray, witch, zombie_villager; creeperoverhaul badlands/cave/dark_oak/desert/dripstone/hills/jungle/swamp creepers; rottencreatures undead_miner, frostbitten, glacial_hunter, mummy; variantsandventures gelid, thicket, verdant (all those mods are installed). Not BIC, Mowzie's, Alex's or Twilight mobs. `enhanceableMobs` is a reference list of vanilla mobs only.
- Senses, each an `zombieawareness:scent` entity (MISC category, invisible sense node) spawned at a position:
  - Sound: block break/hit, placing blocks (`.place`), doors, buttons, levers, pressure plates, tripwire, chests/barrels, note blocks, pistons, explosions, eating (`player.burp`), bows, other noisy zombies. Tunable by `soundStrength`, `frequentSoundThreshold`, `blockBreakEvent_*`, `blockHittingEvent_*`.
  - Scent/blood: damaged players leave blood (client renders `bloodx64` texture, `client_renderBlood`); low health bleeds; mobs follow it.
  - Light: enhanced mobs walk to exposed light near a player (`awareness_Light`; `awareness_Light_OnlyZombies` limits to zombies).
  - Noisy zombies growl to attract others (`noisyZombies`, `noisyZombiesReinforceOddsTo1`).
  - Wandering hordes: periodic random wander target per player (`wanderingHordes`).
  - Speed boost: on spawn, every `net.minecraft.world.entity.monster.Zombie` instance (incl. husk, drowned, zombie villager, modded subclasses) gets a permanent random MOVEMENT_SPEED modifier (ADD_MULTIPLIED_BASE, 0 to `zombieRandSpeedBoost`; babies negative). BIC zombies extend Monster, so not affected.
- Adds: entity `zombieawareness:scent` (invisible, MISC), 3 sounds/subtitles (alert, target, investigate; used only when the sound options are on), blood particle atlas/texture. No blocks, items or commands. No spawn changes: `ZAConfigSpawning` (extra surface/cave spawning options) exists in the jar but nothing registers it and there is no Spawning.toml (inferred: removed feature).
- Performance: mobs run `tickAI` every `tickRateAILoop` ticks; pathfinds toward senses up to `maxPFRangeSense` (64) blocks, rate-limited by `tickCooldownBetweenPathfinds` (300 ticks) and `findSense_PercentChance`; config comments mark performance-sensitive: `omniscient`, `seeThroughWalls`, `tickRateAILoop`, `findSense_PercentChance`, `extraScentCutoffRange`, and `frequencyOfWanderingHordesPerPlayer` ("dont use if you have TPS performance issues"). No numbers published; unmeasured.

### Pack config vs mod defaults (defaults read from the config classes)
`minecraft/config/zombieawareness/*.toml` is tracked in git (first commit 2026-10-09). Differences from the jar defaults:
- General: `zombieRandSpeedBoost = 0.6` (default 0.3), `noisyZombiesReinforceOddsTo1 = 20` (default 5), `seeThroughWalls = true` (default false; a `General-1.toml.bak` shows an invalid earlier value `trues`).
- Features: `wanderingHordes = true` (default false), `frequencyOfWanderingHordesPerPlayer = 10` (default 30), `soundAlerts = false` (default true), `soundInvestigates = false` (default true).
- All else default (maxPFRangeSense 64, sightRange 16, scentStrength/soundStrength 60, tickRateAILoop 5, tickRatePlayerLoop 20, tickCooldownBetweenPathfinds 300, omniscient false, daysBeforeFeaturesActivate 0, blockBreak/hitting events true, findSense_PercentChance 10, awareness_Sound/Scent/Light/noisyZombies/noisyPistons true, awareness_Sound_OverworldOnly false). Who changed them and why is unknown.

### CoroUtil 1.21.0-1.3.8
- Library only: utils (path, physics, particles, attributes, reflection, ColorThief repack), a config framework (`com.corosus.modconfig`), no entities, blocks, items, AI goals or mixins (its mixin list is empty). Only player-visible piece: command `/coro config <get|set|reload|save> ...` (plus a client command) and `config/CoroUtil/General.toml` (three logging switches). The "own AI/config" of older CoroUtil versions is not in this build. Required by Zombie Awareness and Watut.

### Integration/dependencies
- ZA hard-depends on CoroUtil; `WatutNetworking` class exists (Watut integration code) though Watut is not a declared dependency of ZA.
- Config mob list names Creeper Overhaul, Rotten Creatures, Variants & Ventures mobs.

---

## 3. Citadel 2.7.1 (citadel)

- Shared library for Alexthe666's mods (Alex's Mobs, Alex's Caves); required by them. Deps: NeoForge, Minecraft 1.21.x. LGPL.
- Player-visible: items `citadel:debug` (Citadel Debugger), `citadel_book` (a Patchouli-like in-house book GUI), `effect_item`, `fancy_item`, `icon_item` (utility/display items), block `citadel:lectern` (lectern for Citadel books), Patreon cape/customisation GUI (client; fetches `patreon.txt` from GitHub raw, "Failed to load patreon contributor perks" on failure), April-fools content (config). No mobs, no worldgen content of its own.
- Config `citadel-common.toml`: `Track Entities` true (server-side entity property tracking: freezing, stone mobs; "turn to false to solve some server lag"), `Skip Datapack Warnings` true, `chunkGenSpawnModifier` 1.0 (multiplies mobs added at chunk generation; 0 = none), `April Fools Content` true.
- Frameworks: custom pathfinding (`server/entity/pathfinding/raycoms/`, an `AdvancedPathNavigate` with its own thread pool `Pathfinding`), custom-collision mob movement, `ICitadelDataEntity`, `IComandableMob`, `IModifiesTime`; tick-rate system (`ServerTickRateTracker`, local/global/celestial tick-rate modifiers, used e.g. for slow-down zones; mixin `LevelMixin`/`ServerLevelMixin` change entity ticking and day-time increments); datapack-driven spawn config (`SpawnBiomeConfig`, biome modifier `citadel:mob_spawn_probability`, `data/citadel/neoforge/biome_modifier/mob_spawn_modifier.json`); `EventMergeStructureSpawns` (ChunkGenerator mixin) and `SurfaceRulesManager.mergeOverworldRules` (NoiseBasedChunkGenerator mixin) for modded surface rules/structure spawns; `CitadelRecipes.getSmithingRecipes` (SmithingMenu mixin); village house manager; ~16 mixins (8 common, 8 client) including HumanoidModel, LivingEntityRenderer, SoundEngine, SplashRenderer, LevelRenderer.
- Bundles JAAD (AAC) and JCodec (video) for in-game video playback in Alex's mods.
- Integration code/data for other pack mods: none beyond serving Alex's mods (the Alex's configs `alexsmobs/`, `alexscaves_biome_generation/` in the pack folder are in git status as untracked).

---

## Flags for the pack

Mob theme and art style
- Born in Chaos is an MCreator mod with its own models/textures (GeckoLib animated, 98 entity types). It is not neutral-art vanilla-like; decision 0011 context applies (not checked against decision text). It also edits vanilla mobs (Zombie/Skeleton equipment) during date-based events.
- Zombie Awareness only enhances mobs in its list; the pack's list covers vanilla undead plus Creeper Overhaul, Rotten Creatures, Variants & Ventures mobs, none of BIC/Mowzie's/Alex's/Twilight.

Spawning and InControl
- BIC's biome modifiers add spawn entries to every biome of every dimension (`neoforge:any`); the real filtering is in code (placement predicate with REPLACE). InControl rules would act on top; to remove a mob without InControl: game rule false, or datapack override of its biome modifier file.
- Predicates require Overworld dimension plus `#minecraft:is_overworld` or `#terralith:all_terralith_biomes` (or listed exact IDs). Twilight Forest dimension spawns: none from these mobs. Biomes from BOP/BWG/Regions Unexplored qualify only if they are in `#minecraft:is_overworld` (not checked per biome). Mob-specific lists use bare vanilla biome names and vanilla tags (`#is_river`, `#is_swamp`, `#is_forest`...), which other biome mods extend only through those tags.
- Disabled overworld biomes: spawns are not biome-name based for most mobs; the structure biome lists are vanilla-name based (`plains`, `dark_forest`, `snowy_plains`, `cherry_grove`, `old_growth_*`...), so structures only appear in whichever of those vanilla biomes still exist; not cross-checked against the 165 disabled biomes. Features `black_argillite` and infected diamond ores use `#is_overworld`.
- Time gates use the world day time (>=61000 stalker, >=228400 lifestealer/krampus/missionary): any change to day length or a stopped day-night cycle changes when they appear. Seasonal behaviour depends on the server's real-world date, and it edits vanilla zombies/skeletons.
- Monster pool weight roughly doubles per biome (about 496 added) with in-code failures; the extra rejected attempts may reduce vanilla spawn throughput (unmeasured). Group sizes up to 5.

Materials/recipes
- BIC adds dark metal (ingot/nugget/block/deposit, armour via smithing_transform with Netherite items), black argillite stone set, scorched wood set, infected diamond ore (releases termites, drops nothing), `minecraft:campfire` recipe, fire dust. All recipes are vanilla types (shaped, shapeless, smelting, blasting, smoking, campfire_cooking, stonecutting, smithing_transform): no custom machine or recipe type to disable. Infected diamond ore is placed in `#is_overworld` regardless of the pack's coal/ore rework (game rule `generationofInfectedDiamonds` turns it off). Armour plates and Netherite upgrades are the points where the reworked metals intersect.
- EMI will show all 240 items/111 blocks and the 31 structure loot tables are `minecraft:chests/...` names.

Performance
- Chunk generation: BIC adds 5 features (3 ore-style per chunk, 2 flower patches) and 31 random_spread structures (spacing 36-200); Citadel adds mixins on `ChunkGenerator` and `NoiseBasedChunkGenerator` (surface-rule merge, structure spawn merge) at world generation. Citadel `chunkGenSpawnModifier` multiplies chunk-gen mob spawns (1.0 now, can be lowered). All unmeasured.
- Server ticks: ZA runs `tickAI` per enhanced mob every 5 ticks and a player loop every 20; pathfinding up to 64 blocks, with wanderingHordes on at 10 s per player and seeThroughWalls on (both marked performance-sensitive by the mod). Citadel `Track Entities` runs per-entity data tracking (mod says it may cause lag); Citadel's own pathfinding thread pool serves Alex's mobs.
- BIC runs 43 `LivingIncomingDamageEvent` handlers and 3 `EntityJoinLevelEvent` handlers (event dates) on every entity join/damage. Cost unmeasured.

KubeJS (2101.7.2) control
- Available: `EntityEvents` TARGET, DEATH, BEFORE_HURT, AFTER_HURT, CHECK_SPAWN, SPAWNED, ENTITY_DROPS; attributes can be altered on spawn. Not available in KubeJS itself: AI goals/brain edits. BIC and Alex's goals are Java; ZA's behaviour is config-only (`enhancedMobs`, rates, ranges) plus `/coro config set` at runtime.
- The gas engine: ZA's senses create `zombieawareness:scent` entities and hook sound/block events; no gas/light interaction was found in code, but `awareness_Light` makes enhanced mobs path to exposed light sources (relevant to any light-emitting gas blocks; behaviour with custom blocks untested).

Not confirmed
- Exact mixin targets in ZA/Citadel (signatures only), whether KubeJS CHECK_SPAWN can veto BIC placements, thornshell_crab spawn rules and hostility, where dark_metal_deposit generates, exact branch meaning for nether/end biome strings in some BIC predicates (soul_sand_valley, end_midlands, warped_forest), who changed the ZA config from defaults, and any runtime or TPS cost.