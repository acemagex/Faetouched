---
type: Decision
title: 0016 Structure keep list
description: Every structure in the pack is disabled except the author's keep list (40 structures across Alex's Caves, BetterEnd, BetterNether, Hearths, BWG and vanilla's nether fossil), structure-like features go too, there is no stronghold and no way into the End until a player-earned route replaces it, and every resource that dies with a structure gets an alternative route later.
tags: [worldgen, structures, progression]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-29T00:54:59Z }
files: [../../minecraft/config/structurify.json, ../../minecraft/config/betterend/structures_toggle.json, ../../minecraft/config/betternether/structures_toggle.json, ../../minecraft/config/waystones-common.toml, ../../minecraft/config/artifacts/general.toml, ../../minecraft/kubejs/data/minecraft/worldgen/structure_set/strongholds.json, ../../minecraft/kubejs/data/minecraft/tags/worldgen/structure/eye_of_ender_located.json, ../../minecraft/kubejs/data/faetouched/neoforge/biome_modifier/remove_structure_features_overworld.json, ../../minecraft/kubejs/data/faetouched/neoforge/biome_modifier/remove_structure_features_alexscaves.json, ../../minecraft/kubejs/data/faetouched/neoforge/biome_modifier/remove_structure_features_end.json, ../../reference/research/2026-11-28-structures-overworld-disable.md, ../../reference/research/2026-11-28-structures-end-nether-disable.md, ../../reference/research/2026-11-22-structures.md]
---

# Context

B-025 asked which structures stay. The [2026-11-22 inventory](../../reference/research/2026-11-22-structures.md) listed 155 structures, 17 loot-carrying feature ruins and the 169 items found only in structures. On 2026-11-28 the author gave a keep list. Two research passes then mapped each mod's intended disable route: [Overworld and other mods](../../reference/research/2026-11-28-structures-overworld-disable.md), and [End, Nether, stronghold](../../reference/research/2026-11-28-structures-end-nether-disable.md).

# Decision

The author's calls, 2026-11-28 (B-025):

- **Keep only these structures; everything else goes.**
  - Vanilla: `minecraft:nether_fossil`.
  - Alex's Caves (filed under "Minecraft" in the author's list): `alexscaves:dino_bowl`, `forlorn_canyon` and `ocean_trench`.
  - BetterEnd (26): blossoming_spires_ruins, chorus_forest_fallen_tree, chorus_forest_stump, end_lake, end_lake_normal, end_lake_rare, foggy_mushroomland_fallen_tree, foggy_mushroomland_library, foggy_mushroomland_ruins, foggy_mushroomland_stump, giant_ice_star, giant_mossy_glowshroom, lantern_woods_light_1, lantern_woods_log, lantern_woods_ruins, lantern_woods_stump, megalake, megalake_small, mountain, painted_mountain, shadow_forest_fallen_log, shadow_forest_ruins, shadow_forest_stump, small_island, sulphuric_cave, umbrella_jungle_jellyshroom_cluster.
  - BetterNether: mega_lava_lake and pillars.
  - Hearths: netherrack_spiral.
  - BWG: dripstone_arch, ironwood_gour_plateau, large_cold_lake, lush_arch, red_rock_arch, rugged_fossil, sharpened_rock.
- **No stronghold and no End portal anywhere.** The way into the End will be replaced with something player-earned and thematic. The stronghold's whole structure set is emptied, not just the structure, so eyes of ender find nothing at once instead of searching 128 ring positions. BetterEnd's Eternal Portal ruin is turned off; its `eternal_crystal` recipe stays for now.
- **Four BWG keepers stay inert.** Large Cold Lake, Red Rock Arch, Rugged Fossil and Sharpened Rock only generate in BWG biomes that [0012](/decisions/0012-disabling-biomes.md) disabled. No biome is turned back on for them.
- **Structure-like features go too:** dungeons (`monster_room`, `monster_room_deep`), desert wells, fossils, Artifacts campsites, Supplementaries urns, Alex's Caves ruin features, YUNG's Bridges and BetterEnd's crashed-ship feature.
- **Wild waystones go.** Where waystones form will be customised later.
- **End cities go**, and with them elytra and shulker shells.
- **Every resource that dies with a structure gets an alternative route later** (recipes, quests, spawns or another source). The known losses are listed below so they aren't forgotten. [B-078](/backlog.md) tracks the work.
- Each mod is disabled through its own route where it has one (BetterEnd and BetterNether toggles, Waystones, Artifacts). Everything else uses Structurify or a NeoForge `remove_features` biome modifier.

# What dies with the structures

These are the known losses on 2026-11-28, from the [2026-11-22 cross-reference](../../reference/research/2026-11-22-structures.md) (its section "Cross-reference: items found only in structures" has every item and every source) and the two 2026-11-28 reports. Twilight Forest's structures are left out: they go only if B-022 closes the dimension.

## Mobs that spawn only in structures

| Mob | Structure | What it gave |
|---|---|---|
| Blaze, wither skeleton | Nether fortress (vanilla and YUNG's) | Blaze rods (brewing stands, eyes of ender, blaze powder), wither skeleton skulls (the Wither, so the nether star and the beacon) |
| Guardian, elder guardian | Ocean monument | Prismarine shards and crystals, sponges, the tide armour trim |
| Shulker | End city | Shulker shells (shulker boxes) |
| Evoker | Woodland mansion. Evokers also come in raids, which need a village, so only one a player builds. | Totem of undying |
| Breeze | Trial chambers | Breeze rods (wind charges, the mace) |
| Piglin brute | Bastion remnant | |
| Mowzie's bosses (Frostmaw, Ferrous Wroughtnaut, Umvuthi, the monastery's boss) | Their four structures | Each boss's drops. These bosses spawn only in their structures. |

## Items found only in structures

Grouped. The exact sources per item are in the cross-reference.

- **Elytra.** End ships hold it in an item frame, not a loot table. The cross-reference also lists BetterEnd chest loot.
- **Heart of the sea** (buried treasure), so no conduit.
- **Netherite upgrade smithing template** (bastions, BetterNether city and pyramid).
- **Trial chamber loot:** trial key, ominous trial key, heavy core (the mace), flow and guster banner patterns, discs Creator, Creator (music box) and Precipice.
- **Enchanted golden apple:** every source goes (pyramids, mansions, mineshafts, ruined portals, bastions, trial chambers, dungeons, campsites). Twilight's lich tower is the exception.
- **Armour trims:** every vanilla trim template except rib (kept by the nether fossil). That is bolt, coast, dune, eye, flow, host, raiser, sentry, shaper, silence, snout, spire, tide, vex, ward, wayfinder and wild. Also Supplementaries' blast and Alex's Caves' polarity (polarity was already lost).
- **Pottery sherds:** every vanilla sherd (trail ruins, ocean ruins, desert wells, desert pyramid) and Alex's Caves' dinosaur, footprint, guardian and hero.
- **Music discs:** Otherside, Pigstep and Relic, BetterNether's three, BetterEnd's six and `disc_fragment_5`.
- **Horse armour** (iron, gold, diamond): only the nether fossil keeps them.
- **BetterNether city loot:** blue obsidian, blue crying and blue weeping obsidian, weeping obsidian, the flaming ruby armour and tools and their template, the bowl and cincinnasite-diamond templates, a netherite pickaxe.
- **BetterEnd loot** (its old chest list; whether the keepers' ruins still hold some of it is unchecked): runed eternal flavolite, the aeternium, handle, leather handle, plate, terminite, thallasium, tool assembly and netherite templates, the thallasium tools and the umbrella tree sapling. Eternal pedestals come only from the Eternal Portal ruin.
- **Alex's Caves:** the cave book (underground cabin); the cave tablet (many sources, all going); the diving suit and game controller (deep one ruins); the tree star (caveman house).
- **Artifacts' items:** they come from vanilla structure chests, suspicious sand and campsite mimics, and all of those go. Only mob-worn artifacts remain.
- **Others:** the sand rake (Mowzie's monastery), the globe (galleon and shipwreck), the quiver (mansion, outpost, dungeon, aspen manor), tipped bamboo spikes (jungle pyramid), the piglin banner pattern (bastion), goat horns (also from goats ramming).
- **Already lost before 2026-11-28:** the hazmat suit, sprinkles, purple soda, the tasty disc fragment, BWG's red rock blocks, poison ivy and the Pixie Club disc, and five sherds (archer, miner, prize, skull and the other Terralith-only ones).
- **Stronghold:** the eye trim, its library's enchanted books, and the "Eye Spy" and "The End?" advancements.

# Consequences

- Only newly generated chunks change. Testing needs a new world and `/locate structure`.
- The end portal frame has no source left in the pack: no recipe, loot table or mod structure makes one. The dragon's exit portal still takes players home from the End.
- The build (B-025, `task/B-025`) writes the Structurify entries, the mods' own toggles, the stronghold set and eye-of-ender tag files and the `remove_features` biome modifiers.
