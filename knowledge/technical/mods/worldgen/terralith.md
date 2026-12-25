---
title: Terralith
summary: "Overhauls overworld terrain and adds 95 biomes built from vanilla blocks, through Lithostitched."
kind: reference
status: active
updated: 2026-12-25
covers:
  - minecraft/config/terralith.json
---

# Terralith

**Mod ID:** `terralith` `2.6.2` (`Terralith_1.21.1_v2.6.2_Neoforge.jar`)

## What it adds

- 95 biomes: 84 on the surface and 11 under `terralith:cave/`.
- Replaces the overworld's terrain: `noise_settings/overworld`, its density functions and 16 vanilla noises. Height and sea level stay at the vanilla values (`min_y` -64, height 384, sea level 63).
- Overrides 35 vanilla biome files and 18 vanilla placed features.
- Adds no blocks or items of its own: its biomes use vanilla blocks.
- Custom structures, switched off in this pack (see below).

## Role in the pack

Added for expanded Overworld biome candidates, deserts especially. What it changes in [ADR 0012](../../../decisions/0012-disabling-biomes.md) is under Integration points.

The author's review is done (B-028, finished 2026-11-18): 49 of its 95 biomes are marked "disable" in `visualizer/biome-picks.json`, among them both alpha islands, `skylands_autumn`, the highlands, shields, Siberian and wintry forests, Yosemite and Yellowstone; 46 stay, all 11 caves among them. Terralith has no per-biome toggle, so Lithostitched injectors take out all 49: 45 by `replace_fully`, and 4 (brushland, forested highlands, highlands, yellowstone) slice by slice by `retarget_*` files ([how](../../../world/worldgen/biomes-and-injectors.md)). 0012's "Round 2" (2026-11-18), when all 49 were `replace_fully` rows, was checked in `New World (12)`: none of the 49 generates, and Terralith's kept biomes held 5.8% of land there. Five kept biomes carry `#c:is_badlands` (`painted_mountains`, `red_oasis`, `savanna_badlands`, `snowy_badlands`, `white_mesa`), so `faetouched:ore_cinnabar` has biomes again; not checked in game.

## Dependencies

- **Requires:** [Lithostitched](lithostitched.md) 1.7.7 or later; the pack has 1.8.1.
- **Add-ons in the pack:** [Terralith: No Structures](../../../archive/mods-legacy/terralith_no_structures.md), [Dynamic Trees - Terralith](dtterralith.md).

## Config

`minecraft/config/terralith.json`, written at the first launch (`ConfigHandler`). Each module switches a data overlay in `pack.mcmeta`. The defaults, from `ConfigState`:

| Module | Default | Effect |
|---|---|---|
| `custom_structures` | true | false empties its 7 structure sets, as No Structures does |
| `intro_message` | true | The chat greeting on first join |
| `skylands` | true | false replaces the 4 Skylands biomes with `minecraft:deep_ocean`, by injectors |
| `terrain_slabs` | true | Slabs in its terrain features |
| `vanilla_stone_gen` | false | true brings back the vanilla andesite, diorite and granite blobs |
| `recipe_changes` | false | Stone recipe tweaks for 5 redstone items |

The pack sets `vanilla_stone_gen` to true (the author's call, 2026-11-05); the rest stay at their defaults. It's read at game start and applies to chunks generated after that, in existing worlds too, so an old world gets a seam.

## Integration points

Read from the jars; nothing here has been seen in game yet.

- **How its biomes reach the world:** `data/minecraft/dimension/overworld.json` loads only when Lithostitched is absent, so here it's skipped. The live file is `worldgen/multi_noise_biome_source_parameter_list/overworld.json`: 1,713 climate points under `lithostitched:biomes`, which `MNBSPLMixin` puts in place of the preset's list. A BetterX world stores its overworld as `multi_noise` with `preset: minecraft:overworld`, so it resolves to this list too.
- **[TerraBlender](terrablender.md):** region index 0 builds its tree from the list's own values, so Terralith's table is the vanilla region; other regions call `addBiomes`. `DEFERRED_PLACEHOLDER` re-searches that same tree. So Terralith's biomes appear in region 0 and in BWG's fall-through, not in BOP's regions, which use the hardcoded vanilla table. `vanilla_overworld_region_weight` in `minecraft/config/terrablender.toml` sets region 0's weight.
- **Everywhere else:** the terrain, climate noises and placed features are global, so they apply under every mod's biomes.
- **[Lithostitched](lithostitched.md) injectors:** `BiomeInjectorManager` wraps any `NoiseBasedChunkGenerator`, so decision 0012's `replace_fully` files still run last. All 30 disabled vanilla biomes (round 2, 2026-11-18) are in Terralith's list, so they're still caught; the 4 round-2 vanilla biomes are in the jar's parameter list. Terralith's own Skylands switch uses the same injector type.
- **Tags:** it adds its biomes to `#minecraft:is_overworld`, `c:is_badlands`, `c:is_swamp`, `c:is_mountain` and the rest, so the pack's biome modifiers reach them. `faetouched:ore_cinnabar`, on `c:is_badlands`, returns if a Terralith badlands biome is kept.
- **Coal and iron:** its biomes list the vanilla ore features, which `remove_coal_and_iron.json` removes. `terralith:skylands/island` places `minecraft:coal_ore` itself, so that one isn't removed.
- **Stone:** with `vanilla_stone_gen` off, `ore_andesite_*`, `ore_diorite_*` and `ore_granite_*` have count 0 in every biome that uses them, not only Terralith's. On, as in this pack, the vanilla values return. Of its 95 biomes, 74 list all six features, 17 only the three lower ones (y 0 to 60), `windswept_spires` five, and 3 none. Its own stone features don't depend on the switch.

## Test pack

`test`: its jar has worldgen data.

## Open questions

- Its share of the land was measured after Round 2 of [0012](../../../decisions/0012-disabling-biomes.md): in New World (12) on 2026-11-18 Terralith's kept biomes held 5.8% of land, since they sit only in the vanilla region (see Role). B-031 steps 3 to 5 (2026-11-20 and 21) moved the shares again, so a new `/biome share` run is needed for a current number.
- Whether its surface rule chain and TerraBlender's work together on every mod's biomes: one clash was found and removed: [TerraBlenderFix](../../../archive/mods-legacy/terrablenderfix.md) (disabled 2026-11-05) merged every mod's rules, so Climate Rivers' unguarded grass rule buried Terralith's, vanilla, Regions Unexplored's and BWG's ground (`terralith:desert_canyon` went from 79% grass to 86% sand with it off; the author saw sand). Open: no top-block check of every mod's biomes since, only the author's surface re-review by shots (B-028, 2026-11-18).
- Registry counts wait for the next dump.

## Sources

- Installed jar `Terralith_1.21.1_v2.6.2_Neoforge.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/terralith.json`.
