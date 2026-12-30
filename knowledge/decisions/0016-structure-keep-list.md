---
title: "0016 Structure Keep List"
summary: Disable all pack structures except 40 kept landmarks, remove Strongholds and wild Waystones, and track lost structure-only mobs and items for replacement.
kind: decision
status: active
updated: 2026-12-30
covers:
  - minecraft/config/structurify.json
  - minecraft/config/betterend/structures_toggle.json
  - minecraft/config/betternether/structures_toggle.json
  - minecraft/kubejs/data/minecraft/worldgen/structure_set/strongholds.json
  - minecraft/kubejs/data/faetouched/neoforge/biome_modifier/remove_structure_features_*.json
relates_to:
  - knowledge/world/structures/index.md
  - knowledge/world/structures/candidates.md
---

# 0016 Structure Keep List

## Context

The 2026-11-22 audit counted 155 structures, 17 loot-bearing feature ruins, and 169 structure-exclusive items across the pack, crowding Faerie with vanilla/off-theme architecture. On 2026-11-28 (B-025), the author established a strict whitelist.

## Decision

Disable every structure and structure-like ruin feature in the pack **except** these 40 keepers, using each mod's native toggle where available (BetterEnd, BetterNether, Waystones, Artifacts) and Structurify / NeoForge `remove_features` biome modifiers for the rest:

- **Vanilla (1):** `minecraft:nether_fossil`.
- **Alex's Caves (3):** `dino_bowl`, `forlorn_canyon`, `ocean_trench`.
- **BetterEnd (26):** `blossoming_spires_ruins`, `chorus_forest_fallen_tree`, `chorus_forest_stump`, `end_lake`, `end_lake_normal`, `end_lake_rare`, `foggy_mushroomland_fallen_tree`, `foggy_mushroomland_library`, `foggy_mushroomland_ruins`, `foggy_mushroomland_stump`, `giant_ice_star`, `giant_mossy_glowshroom`, `lantern_woods_light_1`, `lantern_woods_log`, `lantern_woods_ruins`, `lantern_woods_stump`, `megalake`, `megalake_small`, `mountain`, `painted_mountain`, `shadow_forest_fallen_log`, `shadow_forest_ruins`, `shadow_forest_stump`, `small_island`, `sulphuric_cave`, `umbrella_jungle_jellyshroom_cluster`.
- **BetterNether (2):** `mega_lava_lake`, `pillars`.
- **Hearths (1):** `netherrack_spiral`.
- **BWG (7 — 4 inert in disabled biomes):** `dripstone_arch`, `ironwood_gour_plateau`, `lush_arch`, plus inert `large_cold_lake`, `red_rock_arch`, `rugged_fossil`, `sharpened_rock` (no disabled biome is re-enabled for them).

**Explicit removals:**
- **Strongholds & End portals:** Empty the entire `strongholds` structure set (so Eyes of Ender fail immediately instead of scanning 128 ring positions) and disable BetterEnd's Eternal Portal ruin; End access will become player-earned.
- **End cities** (elytra, shulker shells), **wild Waystones** (custom placement later), and **ruin features** (dungeons, Terralith's own in its Infested Caves too, desert wells, fossils, Artifacts campsites, Supplementaries urns, Alex's Caves ruins, YUNG's Bridges, BetterEnd crashed ships).

## Consequences

- **Only new chunks change**; End portal frames have no natural or crafted source (the dragon exit portal still returns players from the End).
- **Structure-exclusive mobs & items lost (replacement routes tracked under B-078):**
  - *Mobs:* Blaze & wither skeleton (Nether fortress), guardian/elder guardian (monument), shulker (End city), evoker (mansion; still possible via player-built village raids), breeze (trial chambers), piglin brute (bastion), and Mowzie's four structure bosses.
  - *Items:* Elytra, heart of the sea, netherite upgrade template, trial chamber keys/heavy core/discs, enchanted golden apples (except Twilight lich tower), all vanilla armour trims except `rib`, pottery sherds, music discs, Artifacts chest/campsite loot (mob-worn stays), Alex's Caves cave book/tablets/diving suit, BetterNether city loot, BetterEnd chest loot (unchecked: the kept ruins may still hold some of it), and Eye Spy / The End? advancements.
- Candidate custom fae replacements live in [Custom Structure Candidates](../world/structures/candidates.md).

## Revisit If

- A progression-critical resource lacks a timely replacement route before playtesting, or custom Waystone generation is finalized.

## Sources

- Full per-item loss audit: `reference/research/2026-11-22-structures.md`, `2026-11-28-structures-overworld-disable.md`, `2026-11-28-structures-end-nether-disable.md`.
- Archived v1 ADR: [0016-structure-keep-list.md](../archive/pilot-v1-world/0016-structure-keep-list.md).
