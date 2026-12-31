---
title: Dimensions
summary: Roles, active mods, applied cuts, open BetterNether/BetterEnd material hooks, and pending work across Overworld, Nether, End, and closed Twilight Forest.
kind: spec
status: active
updated: 2026-12-31
covers:
  - minecraft/config/betterend/**
  - minecraft/config/betternether/**
  - minecraft/config/twilightforest-common.toml
  - minecraft/kubejs/data/twilightforest/twilight/restrictions/**
depends_on:
  - knowledge/decisions/0011-fae-and-fantasy-mobs.md
  - knowledge/decisions/0016-structure-keep-list.md
relates_to:
  - knowledge/world/worldgen/biomes-and-injectors.md
  - knowledge/world/creatures/roster-and-spawns.md
---

# Dimensions

## Invariants

- **Overworld = Faerie:** Curated 151-biome pool across Terralith, BOP, BWG, RU, vanilla, and 12 rebuilt Twilight Forest biomes (with Twilight progression locks dropped on swamp, dark forest, and fire swamp; untested in game: stand a minute in the swamp in survival and see that no debuff or message comes).
- **Twilight Forest dimension = closed (author, 2026-12-23):** no new portal can be made (`disablePortalCreation = true`; portals made before still work), bosses are unused, items with no source left that no design names are hidden in EMI, and the Uncrafting Table is disabled. How it is done: [The Twilight Forest](../../technical/mods/mobs-and-combat/twilightforest.md).
- **BetterNether & BetterEnd machines = gone and hidden (author, 2026-11-18):** nobody can make the Infusion Pedestal, the End Stone Smelter, BetterEnd's three anvils, or BetterNether's Cincinnasite Anvil and Forge, and the recipes that only they ran are gone (`server_scripts/faetouched_better_machines.js`; EMI hides them by two files in `assets/emi/`). A machine that already stands keeps its place and its contents; the smelter and the forge still do furnace recipes.
- **BetterNether & BetterEnd items/materials remain open for pack chains (author, confirmed 2026-12-30):** Do not bulk-hide their materials, crops, or foods yet; final per-mod item curation happens later once pack chains settle.
- **Twilight Drying Rack = early hand route only:** A second, optional way to a result in Stage 1, never a step in a processing chain (2026-11-18).
- **No End strongholds or vanilla End portals:** Strongholds are disabled ([ADR 0016](../../decisions/0016-structure-keep-list.md)); End access will be player-earned.
- **Builder sets stay:** Wood, stone, and plant sets across BetterNether, BetterEnd, and Twilight Forest remain available for builders.

## Dimension Framing

| Dimension | Narrative Frame | Worldgen Stack | Current State |
|---|---|---|---|
| **Overworld** | Main realm of Faerie | Terralith + BOP + BWG + RU + 12 Twilight biomes (Lithostitched) | Active; 165 biomes disabled |
| **Nether** | Hostile Unseelie lands *(open framing)* | BetterNether + WorldWeaver (`wover:betterx`) + Amplified Nether | Worldgen active; biome/mob/cut cleanup pending |
| **End** | Veil's edge — quiet and uncanny *(open framing)* | BetterEnd + WorldWeaver (`wover:betterx`) | Worldgen active; biome/mob/cut cleanup pending |
| **Twilight Forest** | Closed — biomes & select mobs moved out | Twilight Forest 4.8.3345 | Portal creation and uncrafting off; 12 biomes in Overworld |

**Where the author leans:** rework both the Nether and the End, probably with many of their biomes off (2026-10-24). The author's notes make the Unseelie the Nether's nobility: aggressive, not to be spoken with, in dungeons that can't be broken through ([notes](../../../reference/research/2026-12-14-author-cast-and-places.md)). Whether that holds for all of them is undecided ([cast](../../gameplay/story/cast-and-plotline.md)).

## Open Material, Crop & Economy Hooks (Unfinalized)

Candidate inputs from BetterNether, BetterEnd, and Twilight Forest kept open for pack chains, Create processing, and Merchant/Noble/Market goods:

- **Metals & gems:** `betternether:nether_ruby` (clockwork bearings), `betternether:cincinnasite_ingot` (orichalcum), `betterend:amber_gem` / `aurora_crystal` / `crystal_shards` (lenses/jewellery), `betterend:crystalline_sulphur` (chemistry/powder), `betterend:thallasium`/`terminite`/`aeternium` (late Veil metals), `twilightforest:ironwood_ingot` (candidate realm-tolerated iron alongside bog iron).
- **Organics & medicine:** `betterend:silk_fiber`, `betternether:agave_leaf`, `twilightforest:raven_feather`, `twilightforest:tannin` / `tanned_leather`, `betternether:agave_medicine` / `herbal_medicine` / `black_apple`, `betterend:gelatine`, Twilight stacking-effect berries, and BetterEnd jellies (`sweet_berry`, `blossom_berry`, `shadow_berry`).
- **Noble-exclusive payments (stranded by closed Twilight dimension):** `steeleaf_ingot`, `knightmetal_ingot`, `fiery_ingot`, `carminite`, `naga_scale`, `arctic_fur`. EMI still lists them. Where they come from is left for later (the author, 2026-12-23): progression, materials, how they are obtained and processing recipes are a separate later task, and until then the pack runs on placeholder content.
- **No way to make them since the machines went (for the later recipe task):** Thallasium Boots, Chestplate, Helmet and Leggings, thallasium tool heads and Forged Plate; Terminite Axe, Hoe, Pickaxe and Shovel with their heads; the aeternium tool heads and Forged Plate; the four pieces of Crystalite armour; `betterend:ender_dust`, `enchanted_petal`, `enchanted_membrane`, `eternal_crystal` and with it `respawn_obelisk`. **Only as loot now:** `betterend:terminite_ingot`, `aeternium_ingot` and `flavolite_runed` and the thallasium tools (chests of three End ruins), `terminite_forged_plate` and `terminite_sword_blade` (fishing in the End). `betterend:thallasium_ingot` still comes from its ore.
- **Create & utility hooks:** `create:haunting` (Unseelie corruption) / `splashing` (cleansing), `create:crushing` (cincinnasite/BetterEnd ores), `create:milling` (dye plants), `twilightforest:fiery_block` passive boiler heater, Create Ore Excavation dimensional veins, and `twilightforest:transformation_powder` as a Merchant gift (trimmed entity data map).

## Confirmed Technical Hooks (Read in Jars, Untested in Game)

- **Twilight biome restrictions work in any dimension:** `twilightforest:twilight/restrictions/` is keyed by biome ID and enforced globally whenever gamerule `tfEnforcedProgression` is true.
- **InControl + AStages:** InControl `gamestage` reads player AStages via `AModRuleCompatibilityLayer` (server-wide stages unverified).
- **Spawn overrides:** `neoforge:add_spawns` or InControl `spawner.json` / `spawn.json` / `loot.json` place mobs across dimensions. Note: BetterNether injects `betternether:naga` into vanilla Nether biomes via `data/betternether/wover/worldgen/biome_modifications/entities.json`.

## Pending Economy-Leak Cuts (B-013 / B-022)

- **Applied:** `twilightforest` Uncrafting Table disabled (`disableUncraftingTable = true`); structure keep-list applied ([ADR 0016](../../decisions/0016-structure-keep-list.md)); Twilight portal creation off, stranded Twilight items hidden, magic trees removed; the machines of BetterEnd and BetterNether gone, with the 4 `additional_*` ingot recipes of the End Stone Smelter.
- **Pending cuts (needs final item-curation sign-off):**
  - Remove the 36 recipes that melt BetterEnd gear to nuggets.
  - Remove 6 Twilight oreberry smelting/blasting recipes: the bushes grow in four of the rebuilt Overworld biomes (clearing, dense forest, dense mushroom forest, enchanted forest), so they give iron, gold and copper that grows back; hide `essence_berry` (or keep it rare).
  - Replace or remove `wither_skeleton_skull` drops on `betternether:naga` and `betternether:skull`.

## Open Questions

- **Nether/End biome trim:** Which BetterNether and BetterEnd biomes stay enabled in their config toggles (B-013)?
- **Cross-dimension mob placement:** Before any design rests on it, test with two or three InControl rules whether such creatures pass their own spawn checks in the Nether and the End. Then confirm Unseelie Nether (`redcap`, `wraith`, `skeleton_druid`, `hostile_wolf`) and Veil's-Edge End (`mist_wolf`, `wraith`, `raven`) spawns, fate of BetterNether `naga`/`skull`, and whether BetterEnd/BetterNether wildlife (`silk_moth`, `dragonfly`, `firefly`) pass spawn checks in the Overworld.
- **Mood of the End:** quiet and uncanny only, or dangerous too?
- **Gear families & transport:** Keep or trim the 12 Nether / 18 End armour pieces and 38 tools; verify whether Create 6.0.10 trains traverse Nether portals.

## Sources

- Archived v1 snapshots: [nether-end-twilight-uses.md](../../archive/pilot-v1-world/nether-end-twilight-uses.md), [worldgen.md](../../archive/pilot-v1-world/worldgen.md).
- Item/mob/recipe inventory: `reference/research/2026-11-11-nether-end-twilight-inventory.md`.
- Which Nether and End terrain mods can't run together: [biome survey](../../../reference/research/2026-10-24-biome-survey.md). Read it before adding one: Amplified Nether, which is installed, rules out Incendium.
