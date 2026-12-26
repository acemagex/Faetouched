---
title: Zombie Awareness
summary: "Listed mobs track players by sound, blood scent and light; adds wandering hordes and zombie speed boosts."
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/zombieawareness/ClientConfig.toml
  - minecraft/config/zombieawareness/Features.toml
  - minecraft/config/zombieawareness/General.toml
  - minecraft/config/zombieawareness/MobLists.toml
  - minecraft/config/zombieawareness/PlayerRulesAndLists.toml
---

# Zombie Awareness

**Mod ID:** `zombieawareness` `1.21.0-1.13.2` (`zombieawareness-neoforge-1.21.0-1.13.2.jar`)

## What it adds

- The mobs in its enhanced-mobs list notice and track players by sound (breaking and placing blocks, doors, buttons, chests, note blocks, pistons, explosions, eating, bows), by the blood scent a hurt player leaves, and by exposed light near a player; noisy zombies call others to them.
- Wandering hordes (a periodic wander target per player), and a random, permanent speed boost for every zombie-type mob as it spawns (husks, drowned, zombie villagers and modded subclasses of the vanilla zombie included).
- Registers one entity type, `zombieawareness:scent`, an invisible marker placed for each sense, plus three sounds and a blood particle; no blocks, items, commands or spawns.

## Role in the pack

Added by the author on 2026-11-20 for mobs that are more interesting and difficult to deal with than stat buffs. It adds no spawns of its own; how far it is trimmed joins B-022 with the other mob mods, as in [0011](../../../decisions/0011-fae-and-fantasy-mobs.md).

## Dependencies

- **Requires:** [CoroUtil](../../../archive/mods-legacy/coroutil.md).

## Config

- [General.toml](../../../../minecraft/config/zombieawareness/General.toml): the senses, ranges and tick rates (`maxPFRangeSense` 64, `tickRateAILoop` 5), `seeThroughWalls`, `omniscient`, `zombieRandSpeedBoost` and `noisyZombiesReinforceOddsTo1`.
- [Features.toml](../../../../minecraft/config/zombieawareness/Features.toml): `wanderingHordes`, `frequencyOfWanderingHordesPerPlayer`, `soundAlerts` and `soundInvestigates`.
- [MobLists.toml](../../../../minecraft/config/zombieawareness/MobLists.toml): `enhancedMobs`, the mobs it affects, and `enhanceableMobs`, a reference list only.
- [PlayerRulesAndLists.toml](../../../../minecraft/config/zombieawareness/PlayerRulesAndLists.toml) and [ClientConfig.toml](../../../../minecraft/config/zombieawareness/ClientConfig.toml) (blood rendering).
- `General-1.toml.bak` in the same folder is an older copy holding an invalid value (`trues`).
- At runtime, CoroUtil's `/coro config` command reads and sets these values.

## Integration points

- None in the jar itself (the jar's default `enhancedMobs` list holds seven vanilla mobs: zombie, husk, creeper, skeleton, stray, witch, zombie villager). The pack's tracked `MobLists.toml` currently names [Creeper Overhaul](../../../archive/mods-legacy/creeperoverhaul.md) alongside stale IDs from removed mods (`Rotten Creatures`, `Variants&Ventures`). Its abstract `WatutNetworking` class is unused.

## Test pack

`test`: adds 1 entity type (the invisible scent marker), no blocks, items or recipe types.

## Known issues

- Its save and load hooks on `Mob` (`MixinEntitySerialization`) run for every mob, not only the enhanced ones, and keep each mob's data in a static `HashMap` with no lock. A mob saved on a world-generation thread could get null back and fail its chunk; creating a world hung at "Preparing spawn area" on 2026-12-13 (an Alex's Mobs seagull). [Faetouched Fixes](../../../../fixes/docs/index.md) runs the map's two methods under a lock (`zombieawareness_data_lock`, B-170). The map is never emptied either.
- **Rare start crash:** it registers its renderer from the parallel client setup event, and the game's renderer map has no lock. One launch of nine in a test client (2026-12-22) stopped with `ArrayIndexOutOfBoundsException` in `EntityRenderers.register`, naming Zombie Awareness. That two threads collided is inferred from the trace. On 2026-12-26 another test client stopped the same way, naming Gravestone, which registers its renderer from the same event (`Main.clientSetup`). Starting again works. A lock around the map would mend it for every mod; nobody has built one.

## Open questions

- **Open pack-config decision (legacy pre-design values):** `minecraft/config/zombieawareness/` carries non-default values from the initial repository commit (`32591bb`, Jan 2026): wandering hordes every `10 s` (default off / `30`), `seeThroughWalls=true` (default off), `zombieRandSpeedBoost=0.6` (default `0.3`), `noisyZombiesReinforceOddsTo1=20` (default `5`), and `soundAlerts`/`soundInvestigates` off (default on), plus removed-mod entries (`Rotten Creatures`, `Variants&Ventures`) in `MobLists.toml`. Decide whether to reset to defaults or tune intentionally in a dedicated config PR. Hordes, see-through-walls, and AI tick rate are performance-sensitive (pathfinding sense range `64` blocks).
- **Mob coverage:** Only affects mobs listed in `enhancedMobs` (vanilla zombies, skeletons, creeper, witch, plus Creeper Overhaul); [Alex's Caves Neo](alexscaves.md), [Twilight Forest](twilightforest.md), and currently-disabled [Alex's Mobs Neo](../../../archive/mods-legacy/alexsmobs.md) mobs are excluded. Speed boosts apply only to vanilla `Zombie` subclasses.
- Light awareness sends enhanced mobs toward exposed light near a player; how that meets light-giving blocks of the [gas engine](../../../gameplay/gases/index.md) is untested.
- A spawning config class is in the jar but nothing registers it, so its extra spawning options are probably a removed feature (inferred).
- Its mixin targets were read from signatures only, except `MixinEntitySerialization`, whose `hook` and `hook2` were read in full for B-170 (2026-12-13; the crash's stack confirms `hook` on `Mob.addAdditionalSaveData`); its tick cost is unmeasured.
- Not yet tested in game.

## Sources

- Installed jar `zombieawareness-neoforge-1.21.0-1.13.2.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/zombieawareness/ClientConfig.toml`, `minecraft/config/zombieawareness/Features.toml`, `minecraft/config/zombieawareness/General.toml`, `minecraft/config/zombieawareness/MobLists.toml`, `minecraft/config/zombieawareness/PlayerRulesAndLists.toml`.
