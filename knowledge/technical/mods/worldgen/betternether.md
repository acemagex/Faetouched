---
title: "BetterNether: New Dawn"
summary: Nether overhaul (21.0.35): 23 biomes, 7 entities, 12 woods, cincinnasite & nether ruby; processing stations are to be disabled; worldgen and items stay open.
kind: reference
status: active
updated: 2026-12-24
covers:
  - minecraft/config/betternether/**
relates_to:
  - knowledge/decisions/0016-structure-keep-list.md
  - knowledge/technical/mods/worldgen/bclib.md
  - knowledge/world/worldgen/dimensions.md
---

# BetterNether: New Dawn

**Mod ID:** `betternether` `21.0.35` (unofficial BetterNether continuation; requires [BCLib](bclib.md) `21.0.35`, [WorldWeaver](../../../archive/mods-legacy/wover.md), [WunderLib](../../../archive/mods-legacy/wunderlib.md); required by [Dynamic Trees - BetterNether](../../../archive/mods-legacy/dtbetternether.md)). Registers `660` blocks, `702` items, `7` entity types, `0` custom recipe types, and `728` recipes.

## Role in Faetouched

Retained for Nether worldgen, atmosphere, and materials:

- **Processing stations to be disabled (settled, not applied yet):** The Cincinnasite Forge (`betternether:cincinnasite_forge`) and Cincinnasite Anvil (`betternether:cincinnasite_anvil`) are to be disabled and hidden so they stay out of [Processing](../../../gameplay/processing/index.md) (no pack script or config does it yet).
- **Items, materials, crops, and mobs stay open (settled):** No final cut has been made on BetterNether metals, woods, plants, or mobs for pack chains yet ([Dimensions](../../../world/worldgen/dimensions.md)).
- **Structures ([ADR 0016](../../../decisions/0016-structure-keep-list.md)):** Only `pillars` remains enabled in `structures_toggle.json` (plus `mega_lava_lake`, which has no config switch); cities, pyramids, ghast hives, jungle temples, altars, gardens, portals, respawn points, and spawn-altar ladders are toggled off.

## Content Overview

- **Biomes (23):** All 23 currently enabled in `biomes_toggle.json`: 5 vanilla variants (`crimson_glowing_woods`, `crimson_pinewood`, `flooded_deltas`, `old_warped_woods`, `soul_plain`), 14 native biomes/sub-biomes (`bone_reef`, `sulfuric_bone_reef`, `nether_grasslands`, `poor_nether_grasslands`, `nether_mushroom_forest` + edge + `old_fungiwoods`, `nether_swampland` + terraces + `old_swampland`, `upside_down_forest` + cleared, `wart_forest` + edge), and 4 standalone (`gloomwood`, `gravel_desert`, `magma_land`, `nether_jungle`).
- **Mobs (7):** `betternether:firefly`, `hydrogen_jellyfish`, `flying_pig`, `naga` (`naga_projectile`), `jungle_skeleton`, and `skull`.
- **Ores & Materials:** WorldWeaver injects `cincinnasite_ore`, `nether_ruby_ore`, `nether_lapis_ore`, and `nether_redstone_ore` into vanilla Nether biomes. Includes 12 wood families (anchor tree, gloomwood, mushroom fir, nether mushroom, nether reed, nether sakura, rubeus, stalagnate, wart, willow), blue obsidian/basalt/soul-sandstone/bone/nether-brick building sets, Nether plants/foods, cincinnasite/nether-ruby/flaming-ruby gear, Obsidian Breaker & Rubys' Fire enchantments, and 3 music discs.
- **Recipe duplication hazard:** Ships **11 tag-based vanilla recipe duplicates** under the `bclib` namespace (bucket, cauldron, compass, hopper, minecart, piston, rail, shield, shulker box, smithing table, stonecutter). Removing vanilla recipes by ID leaves these copies active unless also removed.

## Config & Integrations

- **`minecraft/config/betternether/structures_toggle.json`:** Edited per ADR 0016 (only `pillars` enabled).
- **`biomes_toggle.json`:** All 23 biomes currently enabled.
- **`world.json`, `default_game_rules.json`, `client.json`:** `city_in_overworld` (`false`), egg-plant damage, piglin Nether-armour toggles, particle/fog/thin-armour client settings (defaults). Ores and vanilla-biome mob spawns live in WorldWeaver datapack files (`data/betternether/wover/worldgen/biome_modifications/`).
- **Integrations:** [EMI](../core-and-tooling/emi.md) & JEI (Cincinnasite Forge category), Jade (Nether plant tooltips), Patchouli intro guidebook. Note `21.0.31+` logs a harmless POI skip warning for the pig statue respawner belonging to multiple POI types.

## Test Pack

`test` — adds blocks, items, entities, and worldgen (`reference/testpack-tiers.json`).

## Open Questions

- Verify ADR 0016 structure toggles in the Nether in game (only Overworld checks were done on 2026-11-28).
- Decide Nether biome coexistence across BetterNether (23), [Biomes O' Plenty](biomesoplenty.md) (5), and [Regions Unexplored](regions_unexplored.md) (4), plus compatibility with YUNG's Better Nether Fortresses, Amplified Nether, and Hearths.
- Decide roles/ore policy for cincinnasite, nether ruby, and Nether lapis/redstone ores, and strip the 11 `bclib` vanilla recipe duplicates whenever those vanilla recipes are gated.
- Implement KubeJS/EMI removal and hiding for `cincinnasite_forge` and `cincinnasite_anvil`.

## Sources

- Installed jar `BetterNether-21.0.35.jar` (jar survey from `21.0.30`/`21.0.31`), `minecraft/config/betternether/`, `reference/mod-meta.json`, `reference/dumps/`.
- Archived full v1 note (incl. 2026-10 history): [archive/v1-snapshots/mods/betternether.md](../../../archive/v1-snapshots/mods/betternether.md).
