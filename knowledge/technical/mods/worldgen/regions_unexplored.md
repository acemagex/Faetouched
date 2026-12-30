---
title: Regions Unexplored
summary: A stack of new biomes across the Overworld and Nether.
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/regions_unexplored/client.json
  - minecraft/config/regions_unexplored/common.json
---

# Regions Unexplored

**Mod ID:** `regions_unexplored` `0.6.3` (`regions-unexplored-0.6.3-neoforge-21.1.jar`)

## What it adds

- A stack of new biomes spread across the Overworld and Nether.
- Registers about 726 items, about 830 blocks and 3 entity types.

## Role in the pack

No pack-specific role decided yet. In the overworld it replaces shares of vanilla biomes through Lithostitched `replace_partially` injectors, on top of Biomes O' Plenty's and Oh The Biomes We've Gone's TerraBlender regions ([decision 0012](../../../decisions/0012-disabling-biomes.md); [worldgen](../../../world/worldgen/index.md)). How large a share each land biome is to have: [what the layout aims at](../../../world/worldgen/biomes-and-injectors.md#what-the-layout-aims-at).

## Dependencies

- **Requires:** [Lithostitched](lithostitched.md)
- **Required by:** [Dynamic Trees for Regions Unexplored](dtru.md)
- **Bundled:** The nested jar apollib-1.2.0-neoforge-21.1.jar is bundled inside it.

## Config

- [minecraft/config/regions_unexplored/client.json](../../../../minecraft/config/regions_unexplored/client.json) - client settings
- [minecraft/config/regions_unexplored/common.json](../../../../minecraft/config/regions_unexplored/common.json) - common settings

## Integration points

- None found. Its data under `lithostitched` (worldgen tags for shipwreck palettes and trial spawner pools) goes to its hard-required library, so it is not counted as an integration.
- The other direction: [WorldWeaver](../../../archive/mods-legacy/wover.md), which BetterEnd and BetterNether need, has a compat class that reads Regions Unexplored's biome config so its disabled biomes stay out.
- 0.6.3 renamed three glowing bioshroom textures that [Dynamic Trees for Regions Unexplored](dtru.md) 1.1.2 still names the old way; the pack overrides ten of its models (2026-11-19). After updating either mod, follow that concept's "Pack overrides".

## Test pack

`test`: adds 726 items, 830 blocks, 3 entity types, worldgen, no recipe types.

## Open questions

- How it shares the Nether with the other biome mods: the biome export of 2026-11-23 lists 4 Regions Unexplored biomes among 37 Nether biomes (BetterNether 23, Biomes O' Plenty 5, vanilla 5); how its Nether biomes sit beside BetterNether's in a world is unchecked, and whether they are wanted is open (B-013). Its Nether biome weights were not read here.

## Sources

- Installed jar `regions-unexplored-0.6.3-neoforge-21.1.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/regions_unexplored/client.json`, `minecraft/config/regions_unexplored/common.json`.
