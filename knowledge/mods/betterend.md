---
type: Mod
title: "BetterEnd: New Dawn"
description: More content for the End: 27 biomes, new terrain, plants, mobs, three metals, an infusion ritual and an alloy smelter.
resource: https://modrinth.com/mod/IcERKldh
tags: [worldgen, decoration, game-mechanics]
mods: { betterend: "21.0.44" }
integrates: [emi, jade, jei, patchouli]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/BetterEnd-21.0.40.jar
    title: Installed jar, META-INF/neoforge.mods.toml, en_us.json, data files (biomes, WorldWeaver biome data, structures, recipes) and integration classes
  - id: modrinth
    resource: https://modrinth.com/mod/betterend-neoforge
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts, recipe types used)
  - id: dumps
    resource: ../../reference/dumps/
    title: Registry dumps (block.txt, item.txt, entity_type.txt, recipe_type.txt)
  - id: config
    resource: ../../minecraft/config/betterend/
    title: BetterEnd's config files as generated (biome and structure toggles, generator, portals, client)
  - id: crash1
    resource: ../../minecraft/crash-reports/crash-2026-10-29_16.23.17-fml.txt
    title: Crash report crash-2026-10-29_16.23.17-fml.txt (not in git)
  - id: crash2
    resource: ../../minecraft/crash-reports/crash-2026-10-29_16.24.23-fml.txt
    title: Crash report crash-2026-10-29_16.24.23-fml.txt (not in git)
  - id: latestlog
    resource: ../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
  - id: cl
    resource: https://modrinth.com/mod/betterend-neoforge/changelog
    title: BetterEnd 21.0.40 changelog, read 2026-11-26
files: [../../minecraft/config/betterend/biomes_toggle.json, ../../minecraft/config/betterend/client.json, ../../minecraft/config/betterend/generator.json, ../../minecraft/config/betterend/portals.json, ../../minecraft/config/betterend/structures_toggle.json]
---

# What it adds

- More content for the End dimension: biomes, plants, mobs, mechanics and terrain generation. It is an unofficially maintained continuation of BetterEnd.[^jar][^modrinth]
- **Size:** 715 blocks, 826 items, 6 entity types and 1 recipe type (`betterend:infusion`). The jar holds 869 recipes: 482 shaped, 127 shapeless, 97 stonecutting, 48 infusion, 29 smelting, 29 smithing-table upgrades, 21 BCLib anvil, 20 blasting, 8 BCLib alloying and 8 campfire.[^meta][^dumps]
- **Terrain:** a new End generator, on by default, with three layers of islands (big, medium, small), plus switches for the central island, the obsidian platform, the exit portal and the pillars.[^config]
- **Biomes:** 27, each a data file in the jar and a switch in `biomes_toggle.json`. Their WorldWeaver data places them as follows:[^jar][^config]
  - Highlands: Chorus Forest (`chorus_forest`).
  - Midlands: Dust Wastelands (`dust_wastelands`).
  - Small islands: Flower Islets (`flower_islets`), Ice Starfield (`ice_starfield`), Waterfall Ponds (`waterfall_ponds`).
  - Land (16): Amber Land (`amber_land`), Blossoming Spires (`blossoming_spires`), Crystal Mountains (`crystal_mountains`), Dragon Graveyards (`dragon_graveyards`), Dry Shrubland (`dry_shrubland`), Foggy Mushroomland (`foggy_mushroomland`), Glowing Grasslands (`glowing_grasslands`), Lantern Woods (`lantern_woods`), Megalake (`megalake`) and its sub-biome Megalake Grove (`megalake_grove`), Neon Oasis (`neon_oasis`) and Painted Mountains (`painted_mountains`), both sub-biomes of Dust Wastelands, Shadow Forest (`shadow_forest`), Sulfur Springs (`sulphur_springs`), Umbra Valley (`umbra_valley`), Umbrella Jungle (`umbrella_jungle`).
  - Caves (6): Empty End Cave (`empty_end_cave`), Empty and Lush Aurora Cave (`empty_aurora_cave`, `lush_aurora_cave`), Empty and Lush Smaragdant Cave (`empty_smaragdant_cave`, `lush_smaragdant_cave`), Jade Cave (`jade_cave`).
  - The lang file also names Eterial Grove, Nightshade Redwoods and Old Bulbis Gardens. They belong to its integration code for the old BYG mod and have no biome files.
- **Mobs** (6 entity types; spawns from the biome files):[^jar][^dumps]
  - `betterend:end_slime` (End Slime): a monster of Amber Land, Chorus Forest, Foggy Mushroomland and the Megalake biomes.
  - `betterend:shadow_walker` (Shadow Walker): a monster of the Shadow Forest.
  - `betterend:silk_moth` (Silk Moth): ambient, in Blossoming Spires; the mod also has silk moth nests and hives (`betterend:silk_moth_nest`, `betterend:silk_moth_hive`) and `betterend:silk_fiber`.
  - `betterend:dragonfly` (Dragonfly): ambient, in Foggy Mushroomland and the Megalake biomes.
  - `betterend:end_fish` (End Fish) and `betterend:cubozoa` (Cubozoa): water mobs of Foggy Mushroomland, the Megalake biomes and Sulfur Springs.
- **Structures:** 14 with a switch each in `structures_toggle.json`: the End village, Eternal Portals, End lakes in three sizes, megalakes in two sizes, mountains and painted mountains, End bridges, giant mossy glowshrooms, giant ice stars, small islands and sulphuric caves.[^jar][^config] 21.0.40 turned the crashed ship and the biome landmarks into locatable structures with their own spacing and grounded placement: 24 more structure files, `crashed_ship` (loot in its chests, trapped chests and TNT traps) and houses, ruins, stumps, fallen trees and logs of Blossoming Spires, Chorus Forest, Foggy Mushroomland, Lantern Woods, Shadow Forest and Umbrella Jungle, plus a library, a cabin, a lantern light, a small mansion, a tree house and a jellyshroom cluster. After the first launch on 21.0.40 the toggle file still lists only the first 14, so the new ones have no switch there.[^jar40][^cl] It also reworked the megalakes (deterministic generation, mossy shores, stepped rims). A flavolite layer and thallasium and ender ore are added to vanilla End biomes through WorldWeaver biome-modification data.[^jar]
- **Materials:**[^dumps][^jar]
  - Metals: thallasium (`betterend:thallasium_ore`, `betterend:thallasium_raw`, `betterend:thallasium_ingot`); terminite (`betterend:terminite_ingot`, alloyed from an iron or thallasium ingot and `betterend:ender_dust`); aeternium (`betterend:aeternium_ingot`, alloyed from a terminite ingot and a netherite ingot).
  - Ores, gems and crystals: `betterend:ender_ore` with `betterend:ender_shard` and `betterend:ender_dust`; `betterend:amber_ore` and `betterend:amber_gem`; `betterend:aurora_crystal`, `betterend:smaragdant_crystal`, `betterend:sulphur_crystal` and `betterend:eternal_crystal`.
  - 10 wood types (dragon tree, end lotus, helix tree, jellyshroom, lacugrove, lucernia, mossy glowshroom, pythadendron, tenanea, umbrella tree), each with planks, doors, signs, chests, barrels, crafting tables, bookshelves, ladders, composters, boats, chairs, taburets and bar stools.
  - Stone families: flavolite, violecite, sulphuric rock, umbralith and azure, sandy and virid jadestone (`betterend:flavolite`, `betterend:violecite`, `betterend:sulphuric_rock`, `betterend:umbralith`, `betterend:azure_jadestone`, `betterend:sandy_jadestone`, `betterend:virid_jadestone`), with bricks, tiles, pedestals, lanterns and furnaces: 121 items in all.
  - Plants and food from its biomes, such as amber root, blossom berries, cave pumpkins, shadow berries, chorus mushrooms and hydralux petals.
- **Gear:** thallasium, terminite and aeternium tools, armour and hammers, plus iron, golden, diamond and netherite hammers; crystalite armour; the armored and crystalite elytras; smithing templates for tool assembly, handles and plates; two enchantments (End Veil: look at Endermen without angering them; Resonance: a hammer also breaks the surrounding blocks); six music discs.[^dumps][^jar]
- **Machines and crafting stations:**[^jar][^meta]
  - The End Stone Smelter (`betterend:end_stone_smelter`), running BCLib's alloying recipes: the metal alloys above, plus extra ingots from vanilla copper, iron and gold ores or raw metal, and netherite scrap from ancient debris.
  - The Infusion Pedestal (`betterend:infusion_pedestal`): a ritual with the input in the centre and up to eight catalysts on the pedestals around it; 48 recipes, enchanted books among them.
  - Thallasium, terminite and aeternium anvils for BCLib's anvil recipes, which need a hammer of a given tier and an anvil of a given level and turn ingots into tool heads and plates.
  - Furnaces in each stone, and the Eternal Pedestal (`betterend:eternal_pedestal`), which with an Eternal Crystal lights an Eternal Portal; `portals.json` links them to the overworld.[^config]
- **Guide book:** a Patchouli guidebook, given on first join when Patchouli is loaded (`give_guide_book`).[^jar][^config]

# Role in the pack

**Stays for the End's worldgen** (the author's call, 2026-11-18, clarified that day): only its machines are to be disabled and hidden, its infusion ritual, anvils and End Stone Smelter, so they stay out of the [processing techniques](/gameplay/processing/index.md). Structures follow [0016 Structure keep list](/decisions/0016-structure-keep-list.md) (B-025, 2026-11-28): 26 stay; `end_bridge`, `eternal_portal` and `end_village` are off in `structures_toggle.json`, the other nine through Structurify, and the crashed ship's placed feature (added to End biomes by `wover/worldgen/biome_modifications/defaults.json`) through a `remove_features` biome modifier. Whether a NeoForge biome modifier reaches a feature WorldWeaver adds is untested. Turning off the Eternal Portal ruin removes the only source of eternal pedestals, so the Eternal Portal ritual, which opens a portal to the End from any other dimension, can't be built; the `eternal_crystal` recipe stays for now (the author's call). Not done yet: all 27 biomes are on and the machines are visible. The history below is kept for the record.

Earlier: the vision's open question on other dimensions (B-013): the author leaned toward keeping them, reworked rather than just renamed, probably with BetterNether and BetterEnd with many biomes and much content disabled. Claude proposed the Nether as the hostile Unseelie lands and the End as the edge of the realm where the Veil is thinnest; the author doesn't dislike reworking them to fit that (2026-10-24). See [the vision](/vision/pack-vision.md) and [worldgen](/world/worldgen/index.md), which lists "BetterEnd trimmed to its eerie biomes" among the End candidates; no worldgen mod is settled (B-010).

# Dependencies

- **Requires:** [BCLib: New Dawn](/mods/bclib.md), [WorldWeaver: New Dawn](/archive/mods-legacy/wover.md), [WunderLib: New Dawn](/archive/mods-legacy/wunderlib.md).[^meta]
- **Required by:** [Dynamic Trees - BetterEnd](/archive/mods-legacy/dtbetterend.md).[^meta]
- **Optional / integrates with:** [EMI](/mods/emi.md), [JEI](/archive/mods-legacy/jei.md), [Jade](/mods/jade.md), [Patchouli](/archive/mods-legacy/patchouli.md) (see below).

# Config

Everything below is at its defaults. These files are where content gets switched off:[^config]

- [biomes_toggle.json](../../minecraft/config/betterend/biomes_toggle.json): one `true`/`false` per biome, all 27.
- [structures_toggle.json](../../minecraft/config/betterend/structures_toggle.json): one switch for each of the 14 original structures. The 24 structures added in 21.0.40 have none there (checked after its first launch, 2026-11-26).
- [generator.json](../../minecraft/config/betterend/generator.json): `structure` (central island, obsidian platform, exit portal and pillars, each kept or replaced; cave biome size; End city fail chance), `generator` (`use_new_generator` and the three island layers' distance, scale, height and coverage), `entity` (`has_dragon_fights`, a fixed spawn point, `give_guide_book`) and `cosmetic` (`change_chorus_plant`).
- [portals.json](../../minecraft/config/betterend/portals.json): Eternal Portal destinations; one entry, the overworld, keyed by `betterend:eternal_crystal`.
- [client.json](../../minecraft/config/betterend/client.json): custom sky, sulfur water colour, blended biome music.
- Features and ores added to vanilla End biomes are WorldWeaver biome-modification data in the jar (`data/betterend/wover/worldgen/biome_modifications/`), so they change by datapack, not config.[^jar]

# Integration points

- [EMI](/mods/emi.md): an EMI plugin with alloying (with blasting) and infusion recipe categories.[^jar][^meta]
- [JEI](/archive/mods-legacy/jei.md): a JEI plugin with alloying, anvil and infusion categories.[^jar][^meta]
- [Jade](/mods/jade.md): a Jade plugin for its End plants.[^jar][^meta]
- [Patchouli](/archive/mods-legacy/patchouli.md): a guidebook under `patchouli_books/`, handed out only when Patchouli is loaded.[^jar]
- Outside the pack: integration code for the old BYG mod, Flamboyant Refabricated and Dye Depot, and data for Trinkets and Nourish.[^jar][^meta]

# Test pack

`test`: adds 826 items, 715 blocks, 6 entity types and worldgen; its recipe type `betterend:infusion` is not on the closed light list.

# History

Disabled in commit 5eb630f (2026-10-09) together with its libraries and its Dynamic Trees addon, with no reason recorded. Re-enabled by the author on 2026-10-29, at 21.0.39, together with its libraries BCLib, WorldWeaver and WunderLib.

# Open questions

- The mod stays for the End's worldgen and only its machines are to be hidden (not done: see "Role in the pack"). Structures follow the author's keep list ([0016](/decisions/0016-structure-keep-list.md), 2026-11-28; the author's new-world check that day, "seems to be working", was in the overworld: not yet seen in the End). Open: whether any biome or item beyond the machines is trimmed for the "edge of the realm" (B-013). Biomes switch off in the config; items and recipes would need hiding or removing with KubeJS and EMI.
- Ore overlap with [materials](/gameplay/materials/index.md): thallasium and ender ore still generate in the End, and its metals (thallasium, terminite, aeternium, amber, ender ore) are outside the pack's catalogue. Whether they get a role (the nether-end-twilight-uses proposal has no verdict) or are hidden is open. The End Stone Smelter's extra vanilla ingots go once its machine is hidden.
- [YUNG's Better End Island](/archive/mods-legacy/betterendisland.md) also reworks the central island; which one wins with `generate_central_island`, `replace_portal` and `replace_pillars` on is untested.
- WorldWeaver has open NeoForge 1.21.1 issues with other biome mods ([worldgen](/world/worldgen/index.md)); not yet tested in game at 21.0.39.
- The mod was re-enabled before its libraries: it required WorldWeaver and WunderLib (the second crash only WorldWeaver), neither installed. Not possible with the current mod list: WorldWeaver 21.0.30 and WunderLib 21.0.11 are installed.[^crash1][^crash2]
- latest.log: Patchouli failed to load BetterEnd's guide book and skipped it. Still possible.[^latestlog]

[^jar]: Installed jar `BetterEnd-21.0.39.jar`: mod metadata, `en_us.json`, `data/betterend/worldgen/` (biomes, structures), `data/betterend/wover/worldgen/` (biome data, biome modifications), recipes and `integration/` classes.
[^jar40]: Installed jar `BetterEnd-21.0.40.jar`, `data/betterend/worldgen/structure/` (38 files), compared with the 14 keys of `structures_toggle.json`, 2026-11-26.
[^cl]: BetterEnd 21.0.40 changelog on Modrinth, read 2026-11-26.
[^modrinth]: Modrinth project summary for `betterend-neoforge`, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, compat folders, configs, registry counts and recipe types used.
[^dumps]: `reference/dumps/`: block, item, entity type and recipe type IDs.
[^config]: `minecraft/config/betterend/`, the five files as generated by 21.0.36 and 21.0.39.
[^crash1]: `minecraft/crash-reports/crash-2026-10-29_16.23.17-fml.txt`, read 2026-11-03.
[^crash2]: `minecraft/crash-reports/crash-2026-10-29_16.24.23-fml.txt`, read 2026-11-03.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
