---
title: Alex's Caves Neo
summary: Six underground cave biomes with mobs, ores, and machines; Faetouched disables 3 biomes and places Primordial, Forlorn, and Abyssal via cave zones.
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/alexscaves-general.toml
  - minecraft/config/alexscaves_biome_generation/**
relates_to:
  - knowledge/decisions/0011-fae-and-fantasy-mobs.md
  - knowledge/world/worldgen/biomes-and-injectors.md
  - knowledge/technical/mods/mobs-and-combat/bettercombat.md
---

# Alex's Caves Neo

**Mod ID:** `alexscaves` `2.0.4` (community 1.21.1 NeoForge port; requires [Citadel](../../../archive/mods-legacy/citadel.md)). Registers `555` items, `352` blocks, `4` fluids (acid, purple soda + flowing), `83` entity types, `15` structures, and `1` recipe type (`alexscaves:nuclear_furnace`).

## Role in Faetouched

Installed for mechanically interesting mobs beyond stat buffs ([ADR 0011](../../../decisions/0011-fae-and-fantasy-mobs.md)). Cave biome placement runs through Faetouched's own Lithostitched cave zones (`minecraft/kubejs/data/faetouched/lithostitched/biome_injector/cave_zone/`) rather than the mod's multi-noise mixin (the pack's negated climate depth causes the mod's mixin depth test to fail everywhere, so `[generation]` rarity and spawn-distance keys are inactive).

### Biome Disposition
- **Enabled (3, pack-placed):**
  - **Primordial Caves** (even cave-zone slices): Subterranodon, Vallumraptor (raids chests), Grottoceratops, Tremorsaurus, Relicheirus (fells trees), Atlatitan (block-breaking stomps), Trilocaris, Luxtructosaurus boss.
  - **Forlorn Hollows** (even cave-zone slices): Underzealot, Corrodent (digs), Vesper, Gloomoth, Watcher (camera possession), Forsaken. Ores: `alexscaves:coprolith_coal_ore`, `alexscaves:guanostone_redstone_ore`.
  - **Abyssal Chasm** (every zone under deep ocean): Deep One / Knight / Mage (barter/trade), Hullbreaker, Lanternfish, Tripodfish, Sea Pig, Gossamer Worm, Mine Guardian.
- **Disabled (`"disabled_completely": true` in `alexscaves_biome_generation/`), for theme, by the author's call:**
  - **Magnetic Caves** (galena iron ore, neodymium, magnets, magnetic quarry, 5 mobs).
  - **Toxic Caves** (radrock uranium ore, acid/radiation, 6 mobs incl. Brainiac/Tremorzilla; without Brainiac's `alexscaves:charred_remnant`, the Nuclear Furnace cannot be crafted).
  - **Candy Cavity** (candy chain, Confection Oven, Conversion Crucible, 9 mobs).
- **Biome-source caveat:** `CommonEvents` appends all 6 `ACBiomeRegistry.ALEXS_CAVES_BIOMES` to the overworld biome source regardless of `disabled_completely`, so disabled biomes still appear in biome listings and biome-tag queries (read in the jar, not seen in game).
- **Disabled items:** Still visible in EMI pending item-cleanup review (`reference/research/2026-11-21-alexscaves-disabled-content.md`: uranium/Nuclear Furnace, neodymium/magnets/quarry, candy chain, 19 mobs, ~59 advancements).
- **Mob spawning:** Controllable via biome JSON overrides (`minecraft/kubejs/data/alexscaves/worldgen/biome/`), [InControl](../core-and-tooling/incontrol.md), or KubeJS `EntityEvents.checkSpawn`. Note `NaturalSpawnerMixin` also spawns cave creatures at chunk generation (`cave_creature_spawn_count_modifier = 1.75`; read in the jar, not seen in game).

## Machines, Loot & World Effects

- **Machines:** Nuclear Furnace (`alexscaves:nuclear_furnace`), Spelunkery Table (cave maps/tablets), Conversion Crucible, Confection Oven, magnetic quarry, scarlet/azure magnets, nuclear bomb, submarine.
- **Structures & loot ([ADR 0016](../../../decisions/0016-structure-keep-list.md)):** only `dino_bowl`, `forlorn_canyon` and `ocean_trench` are left. Underground cabins are off, and cave tablets have no chests to lie in. The config still lets cartographers and wandering traders sell maps to those cabins (`cartographers_sell_cabin_maps`, `wandering_traders_sell_cabin_maps`), which lead nowhere.
- **World destruction:** Nuclear bomb, Tremorzilla beam, and block-breaking mobs (Atlatitan, Luxtructosaurus, Corrodent, Relicheirus) can alter terrain; partly bounded by config keys.
- **Trees:** Pewen, ancient, and thornwood saplings/trees sit outside [Dynamic Trees](../worldgen/dynamictrees.md).

## Config & Integrations

- **`minecraft/config/alexscaves-general.toml`:** `[generation]` (unused under pack cave zones) + `warn_generation_incompatibility`, mob settings (`cave_creature_spawn_count_modifier`, `pathfinding_threads = 5`, `devastating_tremorzilla_beam`, `watcher_possession`), `nuclear_furnace_blasting_only`, nuke explosion resistance/drops, loot chances, and cabin-map trades.
- **`minecraft/config/alexscaves_biome_generation/`:** Per-biome JSON (`disabled_completely`, climate ranges, `dimensions`).
- **`minecraft/config/alexscaves-client.toml`:** Client settings.
- **Integrations:** [Better Combat](bettercombat.md) (`BetterCombatCompat` toggles player attacks); [Create](../core-and-tooling/create.md) (adds acid/purple soda to `#create:bottomless/allow` and items to `not_potion`); JEI (`compat/jei` bridges Nuclear Furnace & Spelunkery Table into [EMI](../core-and-tooling/emi.md)); [Supplementaries](../content-and-qol/supplementaries.md) cave-painting mapping; EntityCulling & Just Enough Breeding.

## Test Pack

`test` — adds 555 items, 352 blocks, 4 fluids, 83 entities, worldgen, and `alexscaves:nuclear_furnace` (not on light list; `reference/testpack-tiers.json`).

## Open Questions

- **Coal & iron ore leak (important):** `alexscaves:coprolith_coal_ore` (Forlorn Hollows) carries `#minecraft:coal_ores` / `#c:ores/coal`, and the three active biome files list vanilla coal and iron features without being in `#minecraft:is_overworld` (where `remove_coal_and_iron.json` acts). Verify in game and strip coal/iron to preserve Faetouched's coal-less overworld ([Materials](../../../gameplay/materials/index.md)).
- **Name/material overlaps:** `alexscaves:galena` is a stone while Faetouched's Galena is lead ore; sulfur and limestone overlap pack materials.
- **Machines & disabled-biome hiding:** The author goes through the disabled biomes' content and picks what to adopt elsewhere, what to hide and what to leave ([issue 19](https://github.com/acemagex/Faetouched/issues/19)); until then everything stays visible. The Spelunkery Table is open too.
- **Structure fit & performance:** Verify kept cave structures fit pack cave zones cleanly (runs with Better Caves lowered carver thresholds + Underground Rivers were played by the author, but individual structure fit and Alex's Caves' isolated chunkgen share — ore-placement mixin + `pathfinding_threads = 5` — are unmeasured).

## Sources

- Installed jar `alexscaves-2.0.4.jar`, `reference/research/2026-11-20-alexscaves.md`, `reference/research/2026-11-21-alexscaves-disabled-content.md`, `minecraft/config/alexscaves-general.toml`, `reference/dumps/`.
- Archived full v1 note: [archive/v1-snapshots/mods/alexscaves.md](../../../archive/v1-snapshots/mods/alexscaves.md).
