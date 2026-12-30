---
title: "BetterEnd: New Dawn"
summary: End dimension overhaul (21.0.44): 27 biomes, 6 mobs, 10 woods, 3 metals; stations are to be disabled; worldgen and items stay open.
kind: reference
status: active
updated: 2026-12-24
covers:
  - minecraft/config/betterend/**
relates_to:
  - knowledge/decisions/0016-structure-keep-list.md
  - knowledge/technical/mods/worldgen/bclib.md
  - knowledge/world/worldgen/dimensions.md
---

# BetterEnd: New Dawn

**Mod ID:** `betterend` `21.0.44` (unofficial BetterEnd continuation; requires [BCLib](bclib.md) `21.0.35`, [WorldWeaver](../../../archive/mods-legacy/wover.md), [WunderLib](../../../archive/mods-legacy/wunderlib.md); required by [Dynamic Trees - BetterEnd](../../../archive/mods-legacy/dtbetterend.md)). Registers `725` blocks, `839` items, `6` entity types, `1` recipe type (`betterend:infusion`), and `869` recipes.

## Role in Faetouched

Retained for End worldgen, atmosphere, and materials:

- **Stations to be disabled (settled, not applied yet):** The Infusion Pedestal (`betterend:infusion_pedestal`), End Stone Smelter (`betterend:end_stone_smelter`), and BetterEnd anvils are to be disabled and hidden so they stay out of [Processing](../../../gameplay/processing/index.md) (no pack script or config does it yet).
- **Items, materials, crops, and mobs stay open (settled):** No final cut has been made on BetterEnd metals, woods, stones, flora, or mobs for pack chains yet ([Dimensions](../../../world/worldgen/dimensions.md)).
- **Structures ([ADR 0016](../../../decisions/0016-structure-keep-list.md)):** 26 structures kept; `end_bridge`, `eternal_portal`, and `end_village` are disabled in `structures_toggle.json`, 9 more via [Structurify](structurify.md), and `crashed_ship`'s WorldWeaver placed feature via a `remove_features` biome modifier. Turning off Eternal Portal ruins removes the only source of `betterend:eternal_pedestal`, so the Eternal Portal ritual can't be built. It opens a portal **into the End from any other dimension** (and from the End to the overworld), so give pedestals no other source while the way to the End is meant to be earned. `betterend:eternal_crystal` stays craftable for now.

## Content Overview

- **Terrain & Biomes (27):** Custom three-layer island End generator (`generator.json`) with 27 biomes toggled in `biomes_toggle.json`: Highlands (`chorus_forest`), Midlands (`dust_wastelands`), Small Islands (`flower_islets`, `ice_starfield`, `waterfall_ponds`), 16 Land biomes (`amber_land`, `blossoming_spires`, `crystal_mountains`, `dragon_graveyards`, `dry_shrubland`, `foggy_mushroomland`, `glowing_grasslands`, `lantern_woods`, `megalake`, `megalake_grove`, `neon_oasis`, `painted_mountains`, `shadow_forest`, `sulphur_springs`, `umbra_valley`, `umbrella_jungle`), and 6 Caves (`empty_end_cave`, `empty/lush_aurora_cave`, `empty/lush_smaragdant_cave`, `jade_cave`). WorldWeaver also injects flavolite, thallasium, and ender ore into vanilla End biomes; no config key turns that off, only a data pack over `data/betterend/wover/worldgen/biome_modifications/defaults.json`.
- **Mobs (6):** `betterend:end_slime`, `shadow_walker`, `silk_moth` (with nests/hives/silk fiber), `dragonfly`, `end_fish`, and `cubozoa`.
- **Structures (38):** 14 original structures toggled in `structures_toggle.json` plus 24 locatable biome landmarks/crashed ship added in `21.0.40` (no toggle entries in `structures_toggle.json`; controlled via Structurify/datapacks).
- **Materials & gear:** Metals (`thallasium`, `terminite`, `aeternium`), ores/crystals (`ender_ore`, `amber_ore`, `aurora_crystal`, `smaragdant_crystal`, `sulphur_crystal`, `eternal_crystal`), 10 wood sets, 7 stone families (`flavolite`, `violecite`, `sulphuric_rock`, `umbralith`, 3 jadestones), End foods/flora, hammers, crystalite armour/elytras, End Veil & Resonance enchantments, 6 music discs, and a Patchouli guide book (`give_guide_book`).

## Config & Integrations

- **`minecraft/config/betterend/structures_toggle.json`:** Edited per ADR 0016 (`end_bridge`, `eternal_portal`, `end_village` off).
- **`biomes_toggle.json`:** All 27 biomes currently enabled.
- **`generator.json`:** Island layers, central island/obsidian platform/exit portal/pillar switches, `has_dragon_fights`, `give_guide_book`, `change_chorus_plant` (defaults).
- **`portals.json` & `client.json`:** Eternal Portal destinations (overworld via `eternal_crystal`) and custom sky/water/music (defaults).
- **Integrations:** [EMI](../core-and-tooling/emi.md) & JEI (alloying, anvil, infusion categories — hide once stations are stripped), Jade (End plant tooltips), Patchouli guidebook (previously logged load error and skipped).

## Test Pack

`test` — adds blocks, items, entities, and worldgen (`betterend:infusion` excluded from light list; `reference/testpack-tiers.json`).

## Open Questions

- Verify End worldgen and ADR 0016 structure removals in game (especially whether NeoForge's `remove_features` biome modifier removes WorldWeaver's `crashed_ship` feature).
- Test interaction between BetterEnd's central island generator switches and [YUNG's Better End Island](../../../archive/mods-legacy/betterendisland.md).
- Decide biome trimming and pack roles for thallasium, terminite, aeternium, amber, and ender ore ([Materials](../../../gameplay/materials/index.md)) once End progression is designed.
- Implement KubeJS/EMI removal and hiding for the disabled stations (`infusion_pedestal`, `end_stone_smelter`, anvils).

## Sources

- Installed jar `BetterEnd-21.0.44.jar` (jar survey from `21.0.39`/`21.0.40`), `minecraft/config/betterend/`, `reference/mod-meta.json`, `reference/dumps/`.
- Archived full v1 note (incl. 2026-10 history): [archive/v1-snapshots/mods/betterend.md](../../../archive/v1-snapshots/mods/betterend.md).
