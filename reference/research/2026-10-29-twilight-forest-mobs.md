# Research: The Twilight Forest for its mobs only (2026-10-29)

Task: would adding The Twilight Forest (TF) purely for fae-ish mobs, spawned in the overworld by In Control (1.21-10.3.1) with the TF dimension disabled, be sound for Faetouched (1.21.1, NeoForge 21.1.265)? Read-only research. Source was read from a scratch clone of the `1.21.1` branch (head 9e40a75, 2026-10-13, `mod_version=4.8`). No jar was downloaded; the pack was not touched.

## 1. Latest release for 1.21.1 NeoForge

- **Version:** 4.8.3345, uploaded 2026-03-22, marked main file on CurseForge. The previous build 4.8.3344 (2026-03-21, `twilightforest-1.21.1-4.8.3344-universal.jar`) added Shika Senbei (deer food) and safer portal generation. A 1.21.1 Fabric build 4.8.796 exists (2026-10-28), not relevant. 26.1.2 builds (4.9.x) are a different Minecraft version.
- **Distribution:** official TF is on CurseForge only. Modrinth has just "The Twilight Forest Unofficial" (`1XoXkBdT`, a 1.20.1 Fabric port), which is not the real mod. The pack's mod index is Modrinth-based, so this is a CurseForge download.
- **Dependencies:** `neoforge.mods.toml` on the 1.21.1 branch requires only NeoForge `[21.1.209,)` and Minecraft `[1.21.1]`. Curios appears in `build.gradle` (not declared in mods.toml; TF ships `data/curios` files); Beanification is shaded in. CurseForge's dependency page for 4.8.3344 lists no related projects.
- **Licence:** code LGPL 2.1 (`mods.toml`, `LICENSE`); assets CC BY-NC-SA 4.0 (`ASSET_LICENSE`). CurseForge shows "Custom License". Fine for a non-commercial pack.
- **Incompatibility on the page:** OptiFine only (not installed).

## 2. Non-boss mobs (registered in `TFEntities.java`)

All IDs are `twilightforest:<name>`. Rating is for a British/Celtic fae realm.

Strong:
- `redcap` - hostile small goblin; lights TNT, holds iron pickaxe and flint and steel. Redcap is a real border-ballad goblin.
- `redcap_sapper` - hostile redcap subclass with ironwood pick.
- `kobold` - hostile small flocking goblin that steals bread. Reads as brownie/boggart.
- `skeleton_druid` - hostile ranged caster skeleton. Druid fits Celtic.
- `wraith` - hostile flying ghost, drops glowstone dust. Banshee/spectre.
- `hostile_wolf` - hostile pale wolf. Barghest / Cu Sith feel.
- `mist_wolf` - hostile larger wolf subclass. Same fit.
- `deer` - passive; stag lore. Drops leather and `raw_venison`.
- `raven` - passive bird; Morrigan. Drops `raven_feather`.

Some:
- `troll` - hostile rock thrower, drops `magic_beans`. Norse more than British, but bridge-troll folklore exists.
- `tiny_bird` - passive songbird variants; ambience.
- `boar`, `dwarf_rabbit` - passive fauna with some folklore flavour (the Hunt boar).
- `quest_ram` - passive sheep for the Quest Grove dye quest; curio only.
- `death_tome` - hostile flying book (lich tower), drops books and `magic_map_focus`.
- `hedge_spider`, `king_spider`, `swarm_spider` - hostile spiders; marginal.
- `minotaur` - hostile labyrinth mob; classical myth, but labyrinth-bound.

None: `squirrel`, `bighorn_sheep`, `penguin`, `mosquito_swarm`, `fire_beetle`, `slime_beetle`, `pinch_beetle`, `towerwood_borer`, `lower_goblin_knight`, `upper_goblin_knight`, `blockchain_goblin` (armoured fantasy goblins), `helmet_crab`, `yeti`, `winter_wolf`, `snow_guardian`, `ice_crystal`, `stable_ice_core`, `unstable_ice_core`, `maze_slime`, `carminite_broodling`, `carminite_golem`, `carminite_ghastling`, `carminite_ghastguard`, `giant_miner`, `armored_giant`, `harbinger_cube`, `adherent`, `roving_cube`, `rising_zombie`, `loyal_zombie`, `lich_minion`.

Bosses (skip): `naga`, `lich`, `hydra`, `knight_phantom`, `ur_ghast`, `snow_queen`, `minoshroom`, `alpha_yeti`, `plateau_boss`. `boggard` is commented out in `TFEntities` (not registered).

## 3. Spawn mechanics outside the dimension

Placement is registered in `events/RegistrationEvents.java` `registerSpawnPlacements` (line ~562).

- **Vanilla rules only (no dimension, structure, block or progression check):** `redcap`, `redcap_sapper`, `kobold`, `wraith`, `troll`, `mist_wolf`, `death_tome` use `Monster::checkMonsterSpawnRules`; `deer`, `raven`, `tiny_bird`, `squirrel`, `dwarf_rabbit`, `boar`, `bighorn_sheep`, `quest_ram` use `Animal::checkAnimalSpawnRules`.
- **Light level only:** `skeleton_druid` (`SkeletonDruid.checkDruidSpawnRules`), `hostile_wolf` (`HostileWolf.checkWolfSpawnRules`), `hedge_spider` (`HedgeSpider.canSpawn`), `swarm_spider` (`SwarmSpider.getCanSpawnHere`).
- **TF-specific, all rated none:** `winter_wolf` and `yeti` need the TF `snowy_forest` biome; `penguin` needs a TF block tag; `giant_miner` and `armored_giant` need `GIANTS_SPAWNABLE_ON`.
- **How TF spawns them itself:** biome JSON (`generated/.../worldgen/biome/*.json`) only gives deer, boar, bighorn, raven, tiny_bird, squirrel, dwarf_rabbit (forest-type biomes); `skeleton_druid` and `mist_wolf` in dark/spooky forest; `kobold` in dark forest and underground. `redcap`, `redcap_sapper`, `kobold`, `wraith`, goblin knights and beetles come only from structure `spawn_overrides`/`controlled_spawns` (`small/medium/large_hollow_hill.json`, `knight_stronghold.json`). Outside TF, In Control is therefore the only source, and the vanilla rules above apply, so it works.
- **Progression lock:** the `tfEnforcedProgression` game rule (default true) drives `ProgressionEvents` and `Enforcement.enforceBiomeProgression`, which act on players standing in TF biomes and on protected TF structure pieces. Nothing reads it for mobs or overworld biomes. No effect outside the dimension.
- **Home points:** `Wraith` implements `EnforcedHomePoint`; the home is null unless a structure sets it, and `isRestrictionPointValid` checks dimension, so the wraith just roams (`MoveTowardsHomeGoal` is a no-op).
- **Quest ram:** `QuestRam.java:143` calls `LandmarkUtil.markStructureConquered`, which does nothing when the home is null or in another dimension. Safe, but its rewards are TF items.
- **AI:** Redcap goals include `RedcapLightTNTGoal` and `RedcapShyGoal`; Kobold has `SeekBreadGoal` (steals bread); none reference TF blocks. `EntityEvents` has TF-only hooks (endermen block pickup in TF, multiplayer health adjuster, default off).

TF-only drops (swap with In Control `loot.json` or a loot table override), from `generated/.../loot_table/entities/*.json`:
- `skeleton_druid`: `twilightforest:torchberries` (plus bone).
- `troll`: `twilightforest:magic_beans`.
- `deer`: `twilightforest:raw_venison` (plus leather); `raven`: `twilightforest:raven_feather`.
- `death_tome`: `twilightforest:magic_map_focus`.
- Already vanilla: `redcap` coal, `redcap_sapper` (reuses redcap table), `kobold` gold nugget and wheat, `wraith` glowstone dust, `tiny_bird` feather, `boar` porkchop, `hostile_wolf`/`mist_wolf` nothing. `quest_ram` pays from `questing_ram_rewards` (TF items).

## 4. Disabling the dimension

- **Config** (`twilightforest-common.toml`, "Portal Settings"; `config/TFCommonConfig.java`, `ConfigComments.java`):
  - `disablePortalCreation = true`: "Disable Twilight Forest portal creation entirely" (checked in `ProgressionEvents` ~line 180).
  - `portalUnlockedByAdvancement`: advancement ID that locks the portal (empty = open). Point at a never-granted ID as a second lock.
  - `portalCreationPermission` (0-4, default 0), `originDimension` (default overworld), `allowPortalsInOtherDimensions` (false).
  - `newPlayersSpawnInTF` and `portalForNewPlayer` default false; leave.
- **Portal trigger:** an item in the `twilightforest:portal/activator` item tag (default adds `#c:gems/diamond`, `ItemTagGenerator.java:214`) dropped in a water pool surrounded by plants (`TFPortalBlock`, `ProgressionEvents` ~line 230). The tag can be emptied with a datapack/KubeJS as a backup.
- **Registration:** the dimension and dimension type are datapack entries (`data/twilightforest/dimension/twilight_forest.json`, `dimension_type/twilight_forest.json`), so they always register. Chunks only generate if something enters; operators could still `/tp` or `/execute in` there. "Present but unreachable", not removed.
- **Overworld worldgen:** none found. The generated data has no `neoforge/biome_modifier` directory; the `neoforge` folder contains only data maps, tags, damage types and a global loot modifier list (`fiery_pick_smelting`, `giant_pick_grouping`, for TF tools). The 22 biomes, 21 structures and 129 configured / 107 placed features are TF-namespaced and used by the TF generator only. `data/minecraft/tags/worldgen/biome` has a few tag additions (fog, snow golem melt, frog variants) that only list TF biomes.
- **EMI clutter (from the generated lang/data):** about 522 block, 292 item and 80 entity lang entries, 525 recipes, 530 advancements, 509 block loot tables. Trophies, uncrafting table, wood sets, armour and tool sets, food and boss items all show in EMI. Needs a namespace hide (KubeJS/EMI config). Advancement screen behaviour is not confirmed.
- **Other systems:** Uncrafting Table (config `disableUncrafting`, `disableUncraftingTable`), shield parrying, magic trees, Curios data. All disable-able or ignorable via hiding.
- **Compatibility:** nothing confirmed either way for Create 6, Sodium 0.8.13, Iris, Distant Horizons (currently disabled in the pack) or C2ME on 1.21.1. No relevant TF issue turned up in the sources read (only an old 1.18.2 Fabric C2ME threaded-features report). If the dimension is never entered, TF worldgen should not run, which sidesteps C2ME/DH worldgen conflicts, but this needs a launch test.

## 5. Bottom line

"TF for mobs only" is technically sound for the shortlist: spawn rules are vanilla and nothing is tied to the TF dimension, structures or progression, so In Control can spawn them anywhere. The cost is roughly 520 blocks, 290 items, 525 recipes and 530 advancements to hide, a CurseForge-only download, and assets under CC BY-NC-SA. It pays off only if the shortlist matters: redcap, redcap sapper, kobold, skeleton druid, wraith, hostile wolf, mist wolf, deer, raven (and tiny_bird, boar, dwarf_rabbit as colour). The author must judge whether that is worth the clutter; mobs from a lighter mod might do it cheaper (not researched).

Work list:
1. Install 4.8.3345 from CurseForge via Prism; then modlist, dumps and the mod concept per CLAUDE.md.
2. `twilightforest-common.toml`: `disablePortalCreation = true`, `portalUnlockedByAdvancement` set to a nonexistent advancement; empty the `portal/activator` tag via KubeJS as a backup.
3. In Control `spawn.json`: rules per biome for the shortlist (light, weight, group size; kobold clusters up to 3, redcaps singly).
4. Loot: replace torchberries, magic beans, raven feather, venison, magic_map_focus drops (or keep a few and hide nothing).
5. EMI: hide the `twilightforest:` namespace except kept items and spawn eggs; check EMI Loot/Ores for noise; decide about the advancement tab.
6. Test in a throwaway world: summon each mob, check sounds/models/log errors; confirm portal creation fails; launch with Create, Sodium, Iris, C2ME.

## Sources read

- https://www.curseforge.com/minecraft/mc-mods/the-twilight-forest (file list, dates, licence label, OptiFine note)
- https://www.curseforge.com/minecraft/mc-mods/the-twilight-forest/files/7791610/dependencies (4.8.3344 jar name, no declared dependencies)
- Web search summaries of CurseForge file pages for 4.8.3281, 4.8.3287, 4.8.3344 (partial changelog)
- https://github.com/TeamTwilight/twilightforest, branch `1.21.1` (cloned to the scratch folder; head 9e40a75): `gradle.properties`, `LICENSE`, `ASSET_LICENSE`, `META-INF/neoforge.mods.toml`, `build.gradle`, `init/TFEntities.java`, `entity/TFEntityNames.java`, `events/RegistrationEvents.java`, `events/ProgressionEvents.java`, `util/Enforcement.java`, `util/landmarks/LandmarkUtil.java`, `entity/EnforcedHomePoint.java`, `entity/monster/*`, `entity/passive/*`, `config/TFCommonConfig.java`, `config/ConfigComments.java`, `block/TFPortalBlock.java`, `data/tags/ItemTagGenerator.java`, `init/TFGameRules.java`, and `src/generated/resources/data/{twilightforest/worldgen/biome, worldgen/structure, loot_table/entities, loot_modifiers; neoforge}` plus `assets/twilightforest/lang/en_us.json`
- https://github.com/TeamTwilight/twilightforest/branches (`1.21.x` is the 1.21.4 line)
- Modrinth search API for "twilight forest" (only unofficial ports)
- Pack: `knowledge/mods/incontrol.md`, `reference/modlist.csv`

## Unconfirmed

- Whether a build newer than 4.8.3345 exists for 1.21.1 NeoForge (branch head is dated 2026-10-13; CurseForge showed 4.8.3345 as the latest NeoForge 1.21.1 file).
- The CurseForge "Custom License" text beyond the repo's LGPL / CC BY-NC-SA files.
- Whether Curios is optional at runtime (not a declared dependency; not tested).
- Exact spawn sources of `hedge_spider`, `king_spider`, `hostile_wolf`, `mosquito_swarm`, `skeleton_druid` in structures (not found in structure JSON `type` fields; may be hedge-maze code or other mechanisms; `skeleton_druid` and `mist_wolf` do appear in biome lists).
- That the TF advancements, recipes and items hide cleanly in EMI and the advancement screen.
- Compatibility with Create 6, Sodium 0.8.13, Iris, Distant Horizons 3.3.3 and C2ME 0.4.0-alpha.0.123.
- Behaviour of In Control's spawn conditions for these modded mobs in practice (placement rules were read, not run).
- Side effects of the always-registered TF dimension in other mods' dimension lists.