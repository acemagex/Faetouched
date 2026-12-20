---
type: Mod
title: Alex's Mobs Neo
description: Mostly realistic wildlife and some fantastical creatures in the overworld, Nether and End, with their drops and gear.
resource: https://modrinth.com/mod/uEjwLgfv
tags: [mobs]
mods: { alexsmobs: "1.22.10" }
integrates: [alexscaves, biomesoplenty, jei, terralith]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:31:56Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/alexsmobs-1.22.10.jar
    title: Installed jar, META-INF/neoforge.mods.toml, lang, animal dictionary pages and the JEI plugin classes
  - id: modrinth
    resource: https://modrinth.com/mod/alexsmobsneo
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: report
    resource: ../../../reference/research/2026-11-20-alexsmobs.md
    title: "Jar survey (2026-11-20): AlexsMobsNeo 1.22.10, its mobs, spawning, items, integration and world-changing behaviour"
  - id: config
    resource: ../../../minecraft/config/alexsmobs.toml
    title: The generated common config (general toggles, spawning weights, unique spawning rules)
  - id: share
    resource: ../../../minecraft/local/visualizer/biome-share.json
    title: Overworld biome-share export (sampled at Y 64 on 2026-11-20, before the size field was permanent), compared on 2026-11-20 with the biome IDs named in minecraft/config/alexsmobs/
  - id: dumps
    resource: ../../../reference/dumps/
    title: Registry dumps (entity_type.txt, item.txt, block.txt, recipe_serializer.txt)
files: [../../../minecraft/config/alexsmobs.toml, ../../../minecraft/config/alexsmobs/]
---

# What it adds

- An unofficial NeoForge 1.21.1 port of Alex's Mobs, built from the original's 1.21.1 branch; separate from the CurseForge port.[^report][^modrinth] Registers 116 entity types (parts, projectiles and effects among them), 290 items and 37 blocks:[^meta] mostly realistic animals in a stylised, larger-than-vanilla look, each with its own AI and drops, and some fantastical creatures.[^report]
- The creatures, by their lang names; each is registered as `alexsmobs:` plus its name in lowercase with underscores, except the Cave Centipede (`alexsmobs:centipede_head`, with body and tail parts) and the Devil's Hole Pupfish (`alexsmobs:devils_hole_pupfish`).[^report][^jar][^dumps]
  - **Overworld, hostile or aggressive:** Rocky Roller, Cave Centipede, Murmur, Skelewag, Guster, Skreecher (summons wardens), Underminer, Farseer (near the world border only), Crocodile, Alligator Snapping Turtle, Anaconda, Komodo Dragon, Tiger, Froststalker, Tusklin, Rattlesnake.
  - **Overworld, neutral:** Grizzly Bear, Elephant, Moose, Bison, Kangaroo, Gorilla, Raccoon, Rhinoceros, Snow Leopard, Emu, Anteater, Gelada Monkey, Tasmanian Devil, Skunk, Tarantula Hawk, Bald Eagle, Bunfungus, Mungus; in water Lobster, Seal, Cachalot Whale, Orca, Giant Squid, Frilled Shark, Hammerhead Shark, Mantis Shrimp, Mimic Octopus.
  - **Overworld, passive:** Crow, Blue Jay, Hummingbird, Toucan, Roadrunner, Sunbird, Capuchin Monkey, Sugar Glider, Potoo, Platypus, Terrapin, Shoebill, Seagull, Mudskipper, Caiman, Catfish, Flying Fish, Blobfish, Comb Jelly, Triops, Rain Frog, Jerboa, Gazelle, Maned Wolf, Flutter, Banana Slug, Devil's Hole Pupfish, Fly, Cockroach, Leafcutter Ant.
  - **Nether:** Dropbear, Bone Serpent, Soul Vulture, Straddler and Stradpole, Crimson Mosquito, Warped Mosco (a mosquito turns into one; never spawned), Warped Toad, Laviathan.
  - **End:** Endergrade, Enderiophage, Cosmic Cod, Cosmaw, Spectre, Mimicube.
  - **Boss:** the Void Worm (`alexsmobs:void_worm`), summoned by throwing a mysterious worm into the End's void; no natural spawn.
- No biomes, structures or ores; its only worldgen is the leafcutter anthill feature in jungles.[^report]
- Spawns go through one NeoForge biome modifier driven by a Citadel spawn file per mob in `minecraft/config/alexsmobs/`, with a weight and a roll chance per mob in `alexsmobs.toml`.[^report][^config]
- Items with mechanics: the Transmutation Table (`alexsmobs:transmutation_table`, turns a stack into one of three offered items for experience), the capsid (`alexsmobs:capsid`, an Enderiophage drop that runs its own small datapack registry of capsid recipes, four by default), new potions, gear made from drops (a tendon whip, a squid grapple, a vine lasso that leashes any mob, armour pieces with abilities, the straddleboard for lava) and the animal dictionary, given to each new player.[^report][^dumps]

# Role in the pack

Added by the author on 2026-11-20 for mobs that are more interesting and difficult to deal with than stat buffs. Spawn rules belong to B-022 (InControl), as in [0011](/decisions/0011-fae-and-fantasy-mobs.md).

# Dependencies

- **Requires:** [Citadel](/mods/citadel.md).[^meta]

# Config

- [alexsmobs.toml](../../../minecraft/config/alexsmobs.toml): `[general]` holds the world-changing toggles (`mungusBiomeTransformationType`, `raccoonStealFromChests`, `crowsStealCrops`, `seagullStealing`, `cachalotDestruction`, `skreechersSummonWarden`), the Transmutation Table (`transmutationBlacklist`, only the beacon; `limitTransmutingToLootTables`), loot and trades (`addLootToChests`, `wanderingTraderOffers`), `voidWormSummonable` and `giveBookOnStartup`; `[spawning]` has `<mob>SpawnWeight` (0 disables) and `<mob>SpawnRolls` per mob; `[uniqueSpawning]` the height limits and the restricted spawns (pupfish, skelewag, farseer, underminer).[^config]
- [alexsmobs/](../../../minecraft/config/alexsmobs/) (90 files): one spawn file per mob, `{"biomes": [[...], [...]]}`, the outer list OR and each inner list AND, of conditions that test a biome tag or an exact biome ID and may be negated; an empty list turns the mob off. The files are written at first launch from defaults in code, and an existing file is used as it stands.[^report]

# Integration points

- [Alex's Caves Neo](/mods/alexscaves.md): its default spawn lists put the Cachalot Whale and the Comb Jelly in Abyssal Chasm.[^report]
- [Biomes O' Plenty](/mods/biomesoplenty.md): its default spawn lists name Biomes O' Plenty biomes as extra rows for many mobs (the tiger's bamboo grove, the dropbear's crystalline chasm, among others).[^report]
- [Terralith](/mods/terralith.md): its default spawn lists name many Terralith biomes, its cave biomes among them, as extra rows.[^report]
- [JEI](/mods/jei.md): a JEI plugin (`compat/jei/AlexMobsJEIPlugin`) with a capsid recipe category; there is no EMI plugin.[^jar][^report]
- Outside the pack: its spawn lists also name Oh The Biomes You'll Go, Incendium and Autumnity biomes, which never match, and it ships pet-store entity tags for Domestication Innovation.[^report]

# Test pack

`test`: adds 290 items, 37 blocks, 116 entity types and one worldgen feature, no recipe types.

# Why it's disabled

Switched off by the author in his mod revamp of 2026-12-17 (its jar now ends in `.disabled`); he gave no reason beyond finalising the mod list.

# Open questions

- 116 entity types (the survey counted 113), mostly realistic wildlife, against 0011's fae and art-style picks.[^meta][^report] They overlap by role with other pack mobs, such as its crow against [Twilight Forest](/mods/twilightforest.md)'s raven; the survey lists the roles (crocodilians and snakes, forest mammals, birds, Nether mobs against Rotten Creatures, End mobs against Enderman Overhaul) without reading the other mods' lists, so the role-by-role comparison is still open; [the mob catalogue](/systems/mobs.md) has the overlap note.[^report]
- **Spawns:** one biome modifier driven by the Citadel spawn files (rows of biome tags or exact biome IDs; weight 0 in `alexsmobs.toml` or an empty list turns a mob off). Checked against the biomes in the overworld biome-share export (sampled at Y 64 before the size field was permanent), 96 of the 152 named biome IDs don't appear: disabled by [0012](/decisions/0012-disabling-biomes.md), from mods not installed, or Nether and cave biomes the sample can't see. No overworld mob loses every spawn, but the froststalker keeps 3 of its 7 named biomes, the tiger 6 of 9, the sugar glider 1 of 3, the caiman and the mudskipper 1 of 2, and the banana slug and gelada monkey are left with only their tag rows.[^share] In the biome export of 2026-11-23 (`minecraft/local/visualizer/biomes/`, spawns after biome modifiers), all 26 generated [Oh The Biomes We've Gone](/mods/biomeswevegone.md) biomes have Alex's Mobs spawns (44 mobs) and all 33 [Regions Unexplored](/mods/regions_unexplored.md) biomes (46); the 22 Twilight Forest biomes get only 6 (the farseer; the centipede, murmur, fly, cockroach and devil's hole pupfish in the 12 overworld ones), none of its forest wildlife.[^report]
- The Transmutation Table turns a stack of almost any item into another for experience, outside recipes (`transmutationBlacklist` holds only the beacon by default): against the reworked [materials](/systems/materials.md) and [Stock Demand](/systems/stock-demand.md) prices.[^report][^config]
- **World-changing mobs**, each with a toggle in `alexsmobs.toml`: the mungus converts biomes and ground, several mobs break blocks (the cachalot whale, orca, gorilla, leafcutter ants and others), raccoons, crows, seagulls and catfish steal items, and skreechers can summon wardens.[^report][^config]
- Its recipes use vanilla materials the pack reworks (iron, ender pearls, netherite), and its Nether and End mobs, the void worm's item chain among them, meet the rework of those dimensions the vision leans toward (B-013; proposed as the hostile Unseelie lands and the edge of the realm, [the vision](/design/vision.md)).[^report]
- Its recipe viewer plugin is JEI only (the capsid category); whether EMI shows capsid recipes is unconfirmed.[^report]
- Unconfirmed in the survey: which structure each of its four structure spawn overrides serves, what its `MixinBlock` does, whether anything spawns the sea bear (registered, no spawn file), and what the port changed from the original beyond the data layout.[^report]
- Not yet tested in game.

[^jar]: Installed jar `alexsmobs-1.22.10.jar`: `META-INF/neoforge.mods.toml`, `en_us.json` entity names, animal dictionary pages, `compat/jei` classes.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
[^report]: `reference/research/2026-11-20-alexsmobs.md`, sections 0 to 8 and "Flags for the pack".
[^config]: `minecraft/config/alexsmobs.toml` as generated by 1.22.10.
[^share]: A script comparing the non-negated exact biome IDs in `minecraft/config/alexsmobs/*.json` with `minecraft/local/visualizer/biome-share.json` (161 biomes, sampled at Y 64), run 2026-11-20.
[^dumps]: `reference/dumps/`: entity, item and block IDs.
