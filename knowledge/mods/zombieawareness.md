---
type: Mod
title: Zombie Awareness
description: Listed mobs track players by sound, blood scent and light; adds wandering hordes and zombie speed boosts.
resource: https://modrinth.com/mod/mMTOWOaA
tags: [mobs, adventure, game-mechanics]
mods: { zombieawareness: "1.21.0-1.13.2" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-13T18:51:21Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/zombieawareness-neoforge-1.21.0-1.13.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml and the config classes (default mob list); ZombieAwareness.getPersistentData, setPersistentData and its static initialiser, and mixin.MixinEntitySerialization (javap, 2026-12-13, B-170)
  - id: modrinth
    resource: https://modrinth.com/mod/zombie-awareness
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: report
    resource: ../../reference/research/2026-11-20-born-in-chaos-zombie-awareness.md
    title: "Jar survey (2026-11-20): Born in Chaos, Zombie Awareness, CoroUtil and Citadel, section 2"
  - id: config
    resource: ../../minecraft/config/zombieawareness/
    title: The pack's Zombie Awareness configs (General, Features, MobLists and others)
  - id: dumps
    resource: ../../reference/dumps/entity_type.txt
    title: Entity type dump
files: [../../minecraft/config/zombieawareness/ClientConfig.toml, ../../minecraft/config/zombieawareness/Features.toml, ../../minecraft/config/zombieawareness/General.toml, ../../minecraft/config/zombieawareness/MobLists.toml, ../../minecraft/config/zombieawareness/PlayerRulesAndLists.toml]
---

# What it adds

- The mobs in its enhanced-mobs list notice and track players by sound (breaking and placing blocks, doors, buttons, chests, note blocks, pistons, explosions, eating, bows), by the blood scent a hurt player leaves, and by exposed light near a player; noisy zombies call others to them.[^report][^modrinth]
- Wandering hordes (a periodic wander target per player), and a random, permanent speed boost for every zombie-type mob as it spawns (husks, drowned, zombie villagers and modded subclasses of the vanilla zombie included).[^report]
- Registers one entity type, `zombieawareness:scent`, an invisible marker placed for each sense, plus three sounds and a blood particle; no blocks, items, commands or spawns.[^meta][^report][^dumps]

# Role in the pack

Added by the author on 2026-11-20 for mobs that are more interesting and difficult to deal with than stat buffs. It adds no spawns of its own; how far it is trimmed joins B-022 with the other mob mods, as in [0011](/decisions/0011-fae-and-fantasy-mobs.md).

# Dependencies

- **Requires:** [CoroUtil](/archive/mods-legacy/coroutil.md).[^meta]

# Config

- [General.toml](../../minecraft/config/zombieawareness/General.toml): the senses, ranges and tick rates (`maxPFRangeSense` 64, `tickRateAILoop` 5), `seeThroughWalls`, `omniscient`, `zombieRandSpeedBoost` and `noisyZombiesReinforceOddsTo1`.[^config]
- [Features.toml](../../minecraft/config/zombieawareness/Features.toml): `wanderingHordes`, `frequencyOfWanderingHordesPerPlayer`, `soundAlerts` and `soundInvestigates`.[^config]
- [MobLists.toml](../../minecraft/config/zombieawareness/MobLists.toml): `enhancedMobs`, the mobs it affects, and `enhanceableMobs`, a reference list only.[^config]
- [PlayerRulesAndLists.toml](../../minecraft/config/zombieawareness/PlayerRulesAndLists.toml) and [ClientConfig.toml](../../minecraft/config/zombieawareness/ClientConfig.toml) (blood rendering).[^report]
- `General-1.toml.bak` in the same folder is an older copy holding an invalid value (`trues`).[^report]
- At runtime, CoroUtil's `/coro config` command reads and sets these values.[^report]

# Integration points

- None found. The pack's `enhancedMobs` list names [Creeper Overhaul](/archive/mods-legacy/creeperoverhaul.md), [Rotten Creatures](/archive/mods-legacy/rottencreatures.md) and [Variants&Ventures](/archive/mods-legacy/variantsandventures.md) mobs, but that is pack config: the jar's default list holds seven vanilla mobs (zombie, husk, creeper, skeleton, stray, witch, zombie villager), and none of those mods is named in the jar. Its `WatutNetworking` class, copied from [Watut](/archive/mods-legacy/watut.md), is abstract and nothing calls it.[^jar]

# Test pack

`test`: adds 1 entity type (the invisible scent marker), no blocks, items or recipe types.

# Known issues

- Its save and load hooks on `Mob` (`MixinEntitySerialization`) run for every mob, not only the enhanced ones, and keep each mob's data in a static `HashMap` with no lock. A mob saved on a world-generation thread could get null back and fail its chunk; creating a world hung at "Preparing spawn area" on 2026-12-13 (an Alex's Mobs seagull). [Faetouched Fixes](../../fixes/docs/index.md) runs the map's two methods under a lock (`zombieawareness_data_lock`, B-170). The map is never emptied either.[^jarmap]

# Open questions

- **[Zombies Break & Build](/archive/mods-legacy/zbb.md)** is installed since 2026-11-28 with default settings, and the two stack: this mod gives its listed mobs targets through walls (`seeThroughWalls`, range 16 here), and a mob with a target is what that mod lets dig and build; its block-place sound is also one this mod turns into a sound trace. No shared mixin target; untested in game (the Zombies Break & Build concept has the detail).
- **Old config:** `minecraft/config/zombieawareness/` has been tracked since the project's first commit (`32591bb`, files dated January 2026), from before this pack's design, with non-default values: wandering hordes on every 10 s (default off, 30), see-through-walls on (default off), speed boost 0.6 (default 0.3), noisy-zombie odds 20 (default 5), sound alerts and investigation off (default on).[^report][^config] Whether those still stand is the author's call. The mod marks hordes, see-through-walls and the AI tick rate as performance-sensitive; pathfinding toward a sense reaches 64 blocks.[^report]
- **Which mobs:** it affects only the mobs in its enhanced-mobs list (vanilla zombies, skeletons, creeper and witch, plus Creeper Overhaul, Rotten Creatures and Variants&Ventures mobs); [Alex's Mobs Neo](/archive/mods-legacy/alexsmobs.md), [Alex's Caves Neo](/mods/alexscaves.md), [Mowzie's Mobs](/archive/mods-legacy/mowziesmobs.md) and [Twilight Forest](/mods/twilightforest.md) mobs aren't in it. The speed boost goes to the vanilla zombie's subclasses only.[^report][^config]
- Light awareness sends enhanced mobs toward exposed light near a player; how that meets light-giving blocks of the [gas engine](/gameplay/gases/index.md) is untested.[^report]
- A spawning config class is in the jar but nothing registers it, so its extra spawning options are probably a removed feature (inferred).[^report]
- Its mixin targets were read from signatures only, except `MixinEntitySerialization`, whose `hook` and `hook2` were read in full for B-170 (2026-12-13; the crash's stack confirms `hook` on `Mob.addAdditionalSaveData`); its tick cost is unmeasured.[^report][^jarmap]
- Not yet tested in game.

[^jar]: Installed jar `zombieawareness-neoforge-1.21.0-1.13.2.jar`: `MobListsConfig` (seven `minecraft:` defaults built in code), `WatutNetworking`, and a search of every entry for the other mods' IDs (none found).
[^jarmap]: Installed jar, read with `node tools/jar.js class` on 2026-12-13 (B-170): `ZombieAwareness.getPersistentData` and `setPersistentData` (instance methods, reached through `ZombieAwareness.instance()`) read and write `public static HashMap<UUID, CompoundTag> entityData` with no lock; the static initialiser creates it, and no class in the jar removes from it (`entityData` is used only in `ZombieAwareness`); `mixin.MixinEntitySerialization` casts `this` to `Mob` in `hook` (on save: `put("za_data", getPersistentData(mob))`) and `hook2` (on load: `setPersistentData(mob, tag.getCompound("za_data"))`). The crash: `minecraft/logs/2026-12-13-1.log.gz` at 11:28:48.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
[^report]: `reference/research/2026-11-20-born-in-chaos-zombie-awareness.md`, section 2 and "Flags for the pack".
[^config]: `minecraft/config/zombieawareness/General.toml`, `Features.toml` and `MobLists.toml` as tracked in git.
[^dumps]: `reference/dumps/entity_type.txt`.
