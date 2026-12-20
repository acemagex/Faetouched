---
type: Mod
title: "BetterNether: New Dawn"
description: Nether overhaul with 23 biomes, new woods and plants, mobs, cities and other structures, cincinnasite and nether ruby.
resource: https://modrinth.com/mod/fxX3RlL5
tags: [worldgen, decoration, game-mechanics]
mods: { betternether: "21.0.35" }
integrates: [emi, jade, jei, patchouli]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/BetterNether-21.0.31.jar
    title: Installed jar, META-INF/neoforge.mods.toml, en_us.json, data files (biomes, WorldWeaver biome data, structures, recipes, tags) and integration classes
  - id: modrinth
    resource: https://modrinth.com/mod/betternether-neoforge
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts, recipe types used)
  - id: dumps
    resource: ../../reference/dumps/
    title: Registry dumps (block.txt, item.txt, entity_type.txt)
  - id: config
    resource: ../../minecraft/config/betternether/
    title: BetterNether's config files as generated (biome and structure toggles, world, game rules, client)
  - id: crash1
    resource: ../../minecraft/crash-reports/crash-2026-10-29_16.23.17-fml.txt
    title: Crash report crash-2026-10-29_16.23.17-fml.txt (not in git)
  - id: crash2
    resource: ../../minecraft/crash-reports/crash-2026-10-29_16.24.23-fml.txt
    title: Crash report crash-2026-10-29_16.24.23-fml.txt (not in git)
  - id: cl
    resource: https://modrinth.com/mod/fxX3RlL5/changelog
    title: BetterNether 21.0.31 changelog (Modrinth), read 2026-11-26; the pig statue warning from `minecraft/logs/latest.log`
files: [../../minecraft/config/betternether/biomes_toggle.json, ../../minecraft/config/betternether/client.json, ../../minecraft/config/betternether/default_game_rules.json, ../../minecraft/config/betternether/structures_toggle.json, ../../minecraft/config/betternether/world.json]
---

# What it adds

- Improves the Nether (the jar's description reads "Mod that improves Nether"). It is an unofficially maintained continuation of BetterNether, with expanded Nether world generation.[^jar][^modrinth]
- **Size:** 648 blocks, 687 items and 7 entity types; no recipe types of its own. The jar holds 728 recipes: 542 shaped, 91 stonecutting, 63 shapeless, 16 smithing-table upgrades, 10 smelting, 3 blasting and 3 Tech Reborn grinder recipes. Eleven of them sit under `bclib`'s namespace and repeat vanilla recipes (bucket, cauldron, compass, hopper, minecart, piston, rail, shield, shulker box, smithing table, stonecutter) with tag ingredients.[^meta][^dumps][^jar]
- 21.0.31 (2026-11-22) rebalanced Nether City loot and lowered the default city generation height, fixed Ruby Fire lasting 100 s instead of 5 s, and put its furnaces in the shared workstation tags. Since then the log notes that the pig statue respawner's point of interest is skipped because its block is in more than one point-of-interest type (2026-11-26).[^cl]
- **Biomes:** 23, each a data file in the jar and a switch in `biomes_toggle.json`. By their WorldWeaver data:[^jar][^config]
  - Variants of vanilla biomes: Crimson Glowing Woods (`crimson_glowing_woods`) and Crimson Pinewood (`crimson_pinewood`) of the crimson forest; Flooded Deltas (`flooded_deltas`) of the basalt deltas; Old Warped Woods (`old_warped_woods`) of the warped forest; Soul Plain (`soul_plain`) of the soul sand valley.
  - Its own biomes and their sub-biomes and edges: Bone Reef (`bone_reef`) with Sulfuric Bone Reef (`sulfuric_bone_reef`); Nether Grasslands (`nether_grasslands`) with Poor Nether Grasslands (`poor_nether_grasslands`); Nether Mushroom Forest (`nether_mushroom_forest`) with its edge (`nether_mushroom_forest_edge`) and Old Fungiwoods (`old_fungiwoods`); Nether Swampland (`nether_swampland`) with its terraces (`nether_swampland_terraces`) and Old Swampland (`old_swampland`); Upside Down Forest (`upside_down_forest`) with the Dead Upside Down Forest (`upside_down_forest_cleared`); Wart Forest (`wart_forest`) with its edge (`wart_forest_edge`).
  - Standalone: Gloomwood (`gloomwood`), Gravel Desert (`gravel_desert`), Magma Land (`magma_land`), Nether Jungle (`nether_jungle`).
  - The lang file also names a Poor Grasslands biome with no biome file.
- **Mobs** (7 entity types; spawns from the biome files, plus WorldWeaver modifications that add some to vanilla Nether biomes):[^jar][^dumps]
  - `betternether:firefly` (Firefly): ambient, in every BetterNether biome and the vanilla Nether biomes, with a higher weight in the crimson forest.
  - `betternether:hydrogen_jellyfish` (Hydrogen Jellyfish): ambient, in every BetterNether biome and the vanilla Nether biomes.
  - `betternether:flying_pig` (Flying Pig): ambient, in the two crimson woods and the wart forests.
  - `betternether:naga` (Naga): a monster in groups of 3 to 5, in most BetterNether biomes and the vanilla Nether biomes; `betternether:naga_projectile` is its projectile.
  - `betternether:jungle_skeleton` (Jungle Skeleton): a monster of the Nether Jungle.
  - `betternether:skull` (Skull): a rare monster in every BetterNether biome.
- **Structures** (11): Nether cities (with city, library and wither tower loot), pyramids, ghast hives, jungle temples, mega lava lakes, altars, gardens, pillars, portals, respawn points and spawn-altar ladders. All but the mega lava lake have a switch in `structures_toggle.json`. Cities keep away from vanilla fortresses and bastions.[^jar][^config]
- **Ores:** cincinnasite, rare nether ruby, nether lapis and nether redstone ore are added to vanilla Nether biomes, and nether ruby ore to the crimson and warped forests, through WorldWeaver biome-modification data (`betternether:cincinnasite_ore`, `betternether:nether_ruby_ore`, `betternether:nether_lapis_ore`, `betternether:nether_redstone_ore`).[^jar][^dumps]
- **Materials:**[^dumps][^jar]
  - Cincinnasite: the ore gives shards (`betternether:cincinnasite`), which smelt to `betternether:cincinnasite_ingot`; a forged block, and a building family of bricks, tiles, pillars, frames, lanterns, chains, bars, fire bowls, pots and a pedestal.
  - Nether ruby: the ore drops `betternether:nether_ruby`; also `betternether:nether_ruby_block`.
  - 12 wood types: anchor tree, gloomwood (with dark and transition variants), mushroom fir, nether mushroom, nether reed, nether sakura, rubeus, stalagnate, wart and willow, with the usual sets plus chairs, taburets and bar stools.
  - Stone and building blocks: blue obsidian (with crying and weeping forms), obsidian bricks, tiles and glass, basalt bricks, soul sandstone, bone blocks and tiles, nether brick tiles.
  - Plants and food: black apples, agave, the egg plant, hook mushrooms, ink bushes, nether cactus, filled stalagnate bowls, lucis spores; gloomsculk crystals, geodes and lamps.
- **Gear:** cincinnasite tools and armour, cincinnasite-diamond tools (an upgrade template plus a diamond), nether ruby tools and armour, flaming ruby tools and armour (an upgrade template plus a sculk catalyst) and cincinnasite shears; two enchantments (Obsidian Breaker: faster obsidian mining; Rubys' Fire: a pickaxe auto-smelts ores, extra knockback, and it burns and repels attackers); three music discs.[^dumps][^jar]
- **Machines and crafting stations:** the Cincinnasite Forge (`betternether:cincinnasite_forge`), a smelting block with its own EMI and JEI category ("Forges"); the Cincinnasite Anvil (`betternether:cincinnasite_anvil`); furnaces of netherrack, basalt and blackstone.[^jar][^dumps]
- **Guide book:** a small Patchouli book (`patchouli_books/betternether_book`, an intro entry).[^jar]

# Role in the pack

**Stays for the Nether's worldgen** (the author's call, 2026-11-18, clarified that day): only its processing machines, the Cincinnasite Forge and anvil, are to be disabled and hidden, not the mod. Structures follow [0016 Structure keep list](/decisions/0016-structure-keep-list.md) (B-025, 2026-11-28): only `pillars` stays on in `structures_toggle.json`, and the mega lava lake, which has no switch, stays too. Not done yet: every biome toggle is on. The history below is kept for the record.

Earlier: the vision's open question on other dimensions (B-013): the author leaned toward keeping them, reworked rather than just renamed, probably with BetterNether and BetterEnd with many biomes and much content disabled. Claude proposed the Nether as the hostile Unseelie lands and the End as the edge of the realm where the Veil is thinnest; the author doesn't dislike reworking them to fit that (2026-10-24). See [the vision](/vision/pack-vision.md) and [worldgen](/world/worldgen/index.md), which lists BetterNether among the Nether candidates; no worldgen mod is settled (B-010).

# Dependencies

- **Requires:** [BCLib: New Dawn](/mods/bclib.md), [WorldWeaver: New Dawn](/archive/mods-legacy/wover.md), [WunderLib: New Dawn](/archive/mods-legacy/wunderlib.md).[^meta]
- **Required by:** [Dynamic Trees - BetterNether](/archive/mods-legacy/dtbetternether.md).[^meta]
- **Optional / integrates with:** [EMI](/mods/emi.md), [JEI](/archive/mods-legacy/jei.md), [Jade](/mods/jade.md), [Patchouli](/archive/mods-legacy/patchouli.md) (see below).

# Config

Everything below is at its defaults. These files are where content gets switched off:[^config]

- [biomes_toggle.json](../../minecraft/config/betternether/biomes_toggle.json): one `true`/`false` per biome, all 23.
- [structures_toggle.json](../../minecraft/config/betternether/structures_toggle.json): switches for cities, pyramids, ghast hives, spawn-altar ladders, respawn points, pillars, gardens, portals, altars and jungle temples.
- [world.json](../../minecraft/config/betternether/world.json): `city_in_overworld` (false); when true, a WorldWeaver modification in the jar also places Nether cities in the overworld.[^jar]
- [default_game_rules.json](../../minecraft/config/betternether/default_game_rules.json): whether the egg plant damages mobs and players, and two piglin switches for its Nether armour (`ignore_nether_armor`, `wear_nether_armor`).
- [client.json](../../minecraft/config/betternether/client.json): lavafall and weeping-obsidian particles, fog density, thin armour.
- Ores and mob spawns added to vanilla Nether biomes are WorldWeaver biome-modification data in the jar (`data/betternether/wover/worldgen/biome_modifications/`), so they change by datapack, not config.[^jar]

# Integration points

- [EMI](/mods/emi.md): an EMI plugin with the Forge recipe category.[^jar][^meta]
- [JEI](/archive/mods-legacy/jei.md): a JEI plugin with a Cincinnasite Forge category.[^jar][^meta]
- [Jade](/mods/jade.md): a Jade plugin for its Nether plants.[^jar][^meta]
- [Patchouli](/archive/mods-legacy/patchouli.md): a small guide book under `patchouli_books/`.[^jar]
- Outside the pack: integration code for Vanilla Hammers, Vanilla Excavators, Blockus and WTHIT, and data for Tech Reborn, Nourish and EnvironmentZ.[^jar][^meta]

# Test pack

`test`: adds 687 items, 648 blocks, 7 entity types, worldgen, no recipe types.

# History

Disabled in commit 5eb630f (2026-10-09) together with its libraries and its Dynamic Trees addon, with no reason recorded. Re-enabled by the author on 2026-10-29, at 21.0.30, together with its libraries BCLib, WorldWeaver and WunderLib.

# Open questions

- The mod stays for the Nether's worldgen and only its machines are to be hidden (not done: see "Role in the pack"). Structures follow the author's keep list ([0016](/decisions/0016-structure-keep-list.md), 2026-11-28: only `pillars` and the mega lava lake stay; the author's new-world check that day, "seems to be working", was in the overworld: not yet seen in the Nether). Open: whether any biome or item beyond the machines is trimmed for the "hostile Unseelie lands" (B-013). Biomes switch off in the config; items and recipes would need hiding or removing with KubeJS and EMI.
- Ore overlap with [materials](/gameplay/materials/index.md): cincinnasite and nether ruby are not in the pack's catalogue, and nether lapis and redstone ores add vanilla resources to the Nether.
- Its eleven tag-based copies of vanilla recipes survive if the pack removes the vanilla recipes by ID; they need removing too when those items are reworked.
- [YUNG's Better Nether Fortresses](/archive/mods-legacy/betterfortresses.md), [Amplified Nether](/archive/mods-legacy/amplified_nether.md) and [Hearths](/archive/mods-legacy/hearths.md) also change the Nether; how they combine is untested.
- WorldWeaver has open NeoForge 1.21.1 issues with other biome mods, among them other mods' biomes appearing in the Nether ([worldgen](/world/worldgen/index.md)). It ran in game at 21.0.30: shots of all 23 of BetterNether's biomes (2026-10-30). The biome export of 2026-11-23 lists 37 Nether biomes, none also listed in the overworld: 23 BetterNether, 5 BOP, 4 Regions Unexplored and 5 vanilla. Open: whether BOP's and RU's Nether biomes are wanted beside BetterNether's (B-013).
- The mod was re-enabled before its libraries: it required WorldWeaver and WunderLib (the second crash only WorldWeaver), neither installed. Not possible with the current mod list: WorldWeaver 21.0.30 and WunderLib 21.0.11 are installed.[^crash1][^crash2]

[^jar]: Installed jar `BetterNether-21.0.30.jar`: mod metadata, `en_us.json`, `data/betternether/worldgen/` (biomes, structures), `data/betternether/wover/worldgen/` (biome data, biome modifications), recipes, structure tags and `integrations/` classes.
[^modrinth]: Modrinth project summary for `betternether-neoforge`, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, compat folders, data namespaces, configs, registry counts and recipe types used.
[^dumps]: `reference/dumps/`: block, item and entity type IDs.
[^config]: `minecraft/config/betternether/`, the five files as generated by 21.0.27.
[^crash1]: `minecraft/crash-reports/crash-2026-10-29_16.23.17-fml.txt`, read 2026-11-03.
[^crash2]: `minecraft/crash-reports/crash-2026-10-29_16.24.23-fml.txt`, read 2026-11-03.
[^cl]: BetterNether 21.0.31 changelog (Modrinth), read 2026-11-26; the pig statue warning from `minecraft/logs/latest.log`.
