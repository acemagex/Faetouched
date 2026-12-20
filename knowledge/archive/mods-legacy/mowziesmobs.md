---
type: Mod
title: Mowzie's Mobs
description: Fantasy creatures and bosses with their own AI and animations; the pack keeps only the Lantern, Grottol and Foliaath.
resource: https://modrinth.com/mod/BFbX9xcm
tags: [mobs, adventure, magic]
integrates: []
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/mowziesmobs-1.21.1-1.8.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml, lang, loot tables and worldgen data
  - id: modrinth
    resource: https://modrinth.com/mod/mowzies-mobs
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: survey
    resource: ../../../reference/research/2026-10-29-fae-fantasy-mob-survey.md
    title: "Researcher report (2026-10-29): fae and general fantasy mob mods for 1.21.1 NeoForge, read from their jars"
  - id: config
    resource: ../../../minecraft/config/mowziesmobs-common.toml
    title: The generated common config and its comments (per-mob biome, spawn and structure settings)
  - id: dumps
    resource: ../../../reference/dumps/
    title: Registry dumps (entity_type.txt, item.txt, block.txt)
files: [../../../minecraft/config/mowziesmobs-client.toml, ../../../minecraft/config/mowziesmobs-common.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.8.2, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

- Fantasy creatures with their own AI and animations, and bosses whose magical abilities the player can claim.[^jar][^modrinth]
- Registers 41 entity types (many are projectiles and effects), 56 items and 8 blocks.[^meta] The creatures, by their lang names:[^jar][^dumps]
  - **Kept by the pack:** `mowziesmobs:lantern` (Lantern), `mowziesmobs:grottol` (Grottol), `mowziesmobs:foliaath` and `mowziesmobs:baby_foliaath` (Foliaath).
  - **Bosses** (the config gives each a boss bar): `mowziesmobs:frostmaw` (Frostmaw), `mowziesmobs:ferrous_wroughtnaut` (Ferrous Wroughtnaut), `mowziesmobs:umvuthi` (Umvuthi, the Sunbird), `mowziesmobs:sculptor` (Tongbi, the Sculptor).[^config]
  - **Others:** `mowziesmobs:umvuthana`, `mowziesmobs:umvuthana_raptor` and `mowziesmobs:umvuthana_crane` (Umvuthana), `mowziesmobs:naga` (Naga), `mowziesmobs:bluff` (Bluff), `mowziesmobs:elokosa_howler` (Elokosa Howler).
- Four structures: the Frostmaw spawn, the monastery (with Bluff spawns), the Umvuthana grove and the wrought chamber.[^jar]
- Boss and mob gear: the Sol Visage, wrought axe and helmet, Earthrend Gauntlet, Sculptor staff, Naga fang dagger, spear, blowgun, Umvuthana masks, geomancer armour, ice crystal and Elokosa paws; decorative blocks such as the gong, painted acacia, thatch and raked sand.[^dumps][^config]
- Spawns go through one custom biome modifier driven by its own config.[^jar][^survey]

# Role in the pack

From [0011 Fae and fantasy mobs](/decisions/0011-fae-and-fantasy-mobs.md) (the author, 2026-10-29): only the Lantern (the closest thing to a will-o'-the-wisp), the Grottol and the Foliaath stay, because the author judged them to fit Minecraft's art style, unlike the rest of the mod. Every other mob and the bosses are to be switched off later through its config (backlog B-022). The bosses' four structures are already off through Structurify ([0016](/decisions/0016-structure-keep-list.md), 2026-11-28), so the bosses, which spawn only there, no longer generate; the other mobs run with their defaults until B-022.

The kept mobs' defaults and drops:[^config][^jar]

- **Lantern:** biomes that are forests, tagged by the mod as magical (its `is_magical` biome tag holds only the dark forest) and not snowy; in the dark, at y 60 and up, in groups of 2 to 4. Drops up to 2 `mowziesmobs:glowing_jelly`.
- **Grottol:** every biome but mushroom fields; underground (y 16 and below, in the dark, out of sight of the sky, on overworld stone), alone. When killed by a player it drops a `minecraft:diamond`. The mod also has a `mowziesmobs:captured_grottol` item (how it is obtained was not read).[^dumps]
- **Foliaath:** jungle biomes, in the dark, at y 60 and up, in groups of 1 to 4, away from villages and pillager outposts. Drops up to 2 `mowziesmobs:foliaath_seed`.

# Dependencies

- **Requires:** [GeckoLib 4](/mods/geckolib.md).[^meta]

# Config

- [mowziesmobs-common.toml](../../../minecraft/config/mowziesmobs-common.toml): ability-item settings under `[tools_and_abilities]`, and one `[mobs.<name>]` block per mob. The keys for switching content off:[^config]
  - `[mobs.<name>.biome_config]`: `biome_tags`, `biome_whitelist`, `biome_blacklist`. An empty `biome_tags` list means no biomes.
  - `[mobs.<name>.spawn_config]` (lantern, grottol, umvuthana, naga, foliaath, bluff, Elokosa): `spawn_rate` (the comment says 0 disables spawning), `extra_rarity` (0 prevents spawning), group sizes, `dimensions` (the overworld by default), allowed blocks, heights, darkness and sky checks, `avoid_structures`.
  - `[mobs.<boss>.generation_config]` (frostmaw, umvuthi, ferrous_wroughtnaut, sculptor): heights only still work. `generation_distance`, `generation_separation` and `avoid_structures` are marked "no longer used, use datapack instead".
  - `[mobs.<boss>.combat_config]` and boss toggles (`has_boss_bar`, healing and respawn resets).
- Structures are therefore switched off by data: the four `structure_set` files (`frostmaw_spawns`, `monasteries`, `umvuthana_groves`, `wrought_chambers`), or the biome tag in `data/mowziesmobs/tags/worldgen/biome/has_structure/has_mowzie_structure.json`, which by default holds every overworld biome.[^jar]
- [mowziesmobs-client.toml](../../../minecraft/config/mowziesmobs-client.toml): glow effect, Umvuthana footprints, camera shake, boss music and boss bar, player animations.

# Integration points

- None found.

# Test pack

`test`: adds 56 items, 8 blocks, 41 entity types, worldgen (structures), no recipe types.

# Open questions

- Answered: the bosses' four structures (`frostmaw_spawn`, `monastery`, `umvuthana_grove`, `wrought_chamber`) are off through Structurify's per-structure switch in `minecraft/config/structurify.json`, from the author's keep list ([0016](/decisions/0016-structure-keep-list.md), 2026-11-28), so none of the `structure_set`, tag or `biome_tags` routes is needed. The log of the author's new-world check that day lists all four among Structurify's 65 disabled structures (the author: "seems to be working", 2026-11-28).
- `spawn_rate = 0` passes the config check: NeoForge's range check is inclusive (min <= value <= max), and `Range: > 0` is how it prints an int range with min 0 and no max (`min_group_size` shows `> 1` with default 1). Read from the NeoForge 21.1.265 jar's `ModConfigSpec$Range.test` and `toString` (bytecode, 2026-11-25). That 0 then stops spawns rests on Mowzie's own comment, untested in game; `extra_rarity = 0.0` remains the safer switch.[^config]
- The Grottol drops diamonds when killed by a player, which may matter for the pack's reworked ores ([materials](/systems/materials.md)).
- The Lantern only spawns in the dark forest by default; where the pack wants it is part of B-022.
- Not yet tested in game.

[^jar]: Installed jar `mowziesmobs-1.21.1-1.8.2.jar`: mod metadata, `en_us.json` entity names, entity loot tables, `worldgen/structure` and `structure_set` files, the biome modifier and biome tags.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
[^survey]: `reference/research/2026-10-29-fae-fantasy-mob-survey.md`, section B and the ranking.
[^config]: `minecraft/config/mowziesmobs-common.toml` as generated by 1.8.2, with its comments.
[^dumps]: `reference/dumps/`: entity, item and block IDs.
