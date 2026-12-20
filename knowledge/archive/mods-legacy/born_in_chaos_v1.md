---
type: Mod
title: Born in Chaos
description: Many hostile undead, spirits and beasts with their own abilities, plus mini-bosses, structures, weapons and seasonal events (disabled).
resource: https://modrinth.com/mod/1kcHy4de
tags: [mobs, equipment, worldgen]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:56Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/born_in_chaos_[Neoforge]_1.21.1_1.7.6.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml, lang, spawn procedures, JEI plugin class and weapon attribute data
  - id: modrinth
    resource: https://modrinth.com/mod/borninchaos
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: report
    resource: ../../../reference/research/2026-11-20-born-in-chaos-zombie-awareness.md
    title: "Jar survey (2026-11-20): Born in Chaos, Zombie Awareness, CoroUtil and Citadel, section 1"
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.7.6, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- Hostile mobs with their own abilities, made with MCreator and animated with GeckoLib.[^report][^modrinth] Registers 98 entity types (about 75 living; the rest projectiles, minions, boss phases and non-despawning copies), 240 items and 111 blocks (with their block items, 351 item IDs).[^report]
- The mobs that spawn naturally, by their lang names; each is registered as `born_in_chaos_v1:` plus its name in lowercase with underscores, except the Spirit of Chaos (`born_in_chaos_v1:spiritof_chaos`), the Missionary (`born_in_chaos_v1:missioner`) and the Spiders Mother (`born_in_chaos_v1:mother_spider`).[^report][^jar]
  - **Undead:** Decrepit Skeleton, Skeleton Demoman (explodes), Baby Skeleton, Siamese Skeletons, Skeleton Thrasher, Bonescaller and Supreme Bonescaller (summon skeletons), Fallen Chaos Knight, Decaying Zombie, Barrel Zombie, Door Knight, Zombie Clown, Zombie Bruiser, Zombie Lumberjack, Zombie Fisherman, Phantom Creeper.
  - **Spirits:** Restless Spirit, Spirit of Chaos, Spirit Guide and Spirit Guide Assistant, Seared Spirit (plains), Dark Vortex, Nightmare Stalker (from the third night); in the Nether, Firelight and Bone Imp.
  - **Beasts:** Baby Spider, Spiders Mother, Corpse Fly, Swarmer, Bloody Gadfly, Dread Hound and Dire Hound Leader, Corpse Fish and Glutton Fish (water), Thornshell Crab (shores).
  - **Mini-bosses**, from about the tenth night: Lifestealer, Krampus with Krampus Henchman, Missionary (also joins raids).
  - **Halloween** (25 October to 7 November by the server's date): Mr. Pumpkin, Mrs Pumpkin, Senor Pumpkin, Pumpkin Bruiser, Pumpkin Dunce, Sir Pumpkinhead.
- Spawning: a NeoForge biome modifier per mob adds it to every biome of every dimension, then its own placement check, which replaces vanilla's, decides: the overworld, `#minecraft:is_overworld` or Terralith's biome tag, near-darkness, and the mob's game rule. About 41 game rules switch mobs and mechanics; there is no config file.[^report][^jar]
- 31 structures (graves, towers, clown caravans, a farm, a firewell, a mound of hounds, an infernal pumpkin), black argillite stone (`born_in_chaos_v1:black_argillite`), infected diamond ore (`born_in_chaos_v1:infected_diamond_ore` and a deepslate form; breaking it releases diamond termites) and dark metal (`born_in_chaos_v1:dark_metal_ingot`; its armour is made by smithing from netherite gear).[^report][^jar]
- Weapons with Better Combat data (great reaper axe, skullbreaker hammer, nightmare scythe and more), hats with effects, 61 effects, 12 brewing recipes in code and foods; the naughtiness mechanic (killing animals and villagers, babies above all, summons Krampus's henchmen, then Krampus) and seasonal events that dress 25-35% of vanilla zombies and skeletons.[^report]

# Role in the pack

None: disabled. It was added by the author on 2026-11-20 for mobs that are more interesting and difficult to deal with than stat buffs, and removed the same day ([0011](/decisions/0011-fae-and-fantasy-mobs.md) "Addendum").

# Dependencies

- **Optional / integrates with:** [GeckoLib 4](/mods/geckolib.md), declared optional, but 311 of its classes use it, every mob renderer among them, and its Modrinth page says it requires GeckoLib, so it isn't counted as an integration; [JEI](/mods/jei.md).[^meta][^jar][^report]

# Config

- No config file of its own: mobs and mechanics are switched by game rules, which are stored per world (`/gamerule`).[^report]
- [borninconfiguration-general.toml](../../../minecraft/config/borninconfiguration-general.toml) is named after Born In Configuration, an add-on the mod's Modrinth page suggests; that mod is not in the pack. The file has been tracked since the project's first commit (`32591bb`; the file is dated January 2026).[^report]

# Integration points

- [Alex's Caves Neo](/mods/alexscaves.md): spawn checks name three of its biomes: Toxic Caves (decaying zombie, door knight), Forlorn Hollows (corpse fly, swarmer) and Abyssal Chasm (glutton fish).[^report][^jar]
- [Better Combat](/mods/bettercombat.md): 15 weapon attribute files in `data/born_in_chaos_v1/weapon_attributes/`.[^jar]
- [JEI](/mods/jei.md): an MCreator JEI plugin (`BornInChaosV1ModJeiInformation`) that adds information pages to items.[^jar]
- [Terralith](/mods/terralith.md): spawn checks accept Terralith's all-biomes tag besides `#minecraft:is_overworld`.[^report][^jar]
- Nothing for Twilight Forest, Mowzie's Mobs or Alex's Mobs.[^report]

# Why it's disabled

In the author's words, it doesn't quite suit the pack's theme, and as an MCreator mod it didn't inspire confidence that it adds value the pack can't build better itself. Removed on 2026-11-20, the day it was added; the jar is renamed `.jar.disabled`. Its other notes above describe the mod as it was read, and matter only if it comes back.

# Open questions

Born in Chaos is disabled since 2026-11-20 (the author: it doesn't suit the pack's theme): these lines stay as the record and won't be checked.

- **Scripting:** MCreator-made, so its AI goals are compiled code, and KubeJS 2101.7 has no goal API: scripts can reach its mobs only through attributes and entity events. Whether KubeJS's spawn check event can cancel its natural spawns is untested.[^report]
- **Spawn volume:** spawns are added to every biome, about 496 monster weight in all, with a code check (overworld, `#minecraft:is_overworld` or Terralith's biome tag, darkness): it may crowd out vanilla and other mods' monsters (unmeasured). Mobs are switched off by about 41 game rules, which are per world, or by [InControl](/mods/incontrol.md); how the pack would set game rules for every world is open.[^report]
- **Ores and metals:** its infected diamond ore generates in `#minecraft:is_overworld` (the game rule `generationofInfectedDiamonds` turns it off), outside the reworked ores of [materials](/systems/materials.md); its dark metal armour is made by smithing from netherite. Where the dark metal deposit generates is unconfirmed: no biome modifier places it, so probably only in structures.[^report]
- **Structures:** 31 structures name vanilla biomes and vanilla biome tags; some of those biomes are disabled by [0012](/decisions/0012-disabling-biomes.md) (unchecked which), and structures are B-025.[^report]
- **Time and date:** seasonal events follow the server's real date (Halloween mobs 25 October to 7 November; three events dress 25-35% of vanilla zombies and skeletons); the Nightmare Stalker and the mini-bosses wait for a world day-time threshold (about the third and the tenth night), so a change to day length moves them.[^report]
- Its spawn checks name three [Alex's Caves Neo](/mods/alexscaves.md) biomes.[^report]
- `borninconfiguration-general.toml` belongs to a mod that isn't installed, so it has no effect.
- Unconfirmed in the survey: the Thornshell Crab's spawn rules and hostility, and the cost of its 43 damage and 3 entity-join event handlers, which run for every matching entity.[^report]
- Not yet tested in game.

[^jar]: Installed jar `born_in_chaos_[Neoforge]_1.21.1_1.7.6.jar`: `META-INF/neoforge.mods.toml`, `en_us.json` entity names, spawn procedure classes, `BornInChaosV1ModJeiInformation`, `weapon_attributes` data and the classes that use GeckoLib.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
[^report]: `reference/research/2026-11-20-born-in-chaos-zombie-awareness.md`, section 1 and "Flags for the pack".
