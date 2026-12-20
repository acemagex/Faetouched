---
title: "Oh The Biomes We've Gone"
summary: "Sequel to Oh The Biomes You'll Go, with 50+ new biomes."
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/biomeswevegone/misc.json
  - minecraft/config/biomeswevegone/mob_spawn.json
  - minecraft/config/biomeswevegone/trades.json
  - minecraft/config/biomeswevegone/world_generation.json
---

# Oh The Biomes We've Gone

**Mod ID:** `biomeswevegone` `2.6.4` (`Oh-The-Biomes-Weve-Gone-NeoForge-2.6.4.jar`)

## What it adds

- Sequel to Oh The Biomes You'll Go, adding a variety of new biomes, with over 50 biomes in the Modrinth summary.
- Registers about 930 items, about 1,020 blocks and 6 entity types.

## Role in the pack

No pack-specific role decided yet. It shares the overworld with Biomes O' Plenty and Regions Unexplored through TerraBlender regions, with RU replacing parts of vanilla's slots by Lithostitched injectors ([decision 0012](../../../decisions/0012-disabling-biomes.md), "Context"; [worldgen](../../../world/worldgen/index.md)). In the `/biome share` run of 2026-11-20 (radius 50,000, Y 64, all samples, oceans included: `minecraft:ocean` alone 7.4%) the shares were vanilla 35.9%, Regions Unexplored 19.1%, Oh The Biomes We've Gone 18.6% and Biomes O' Plenty 12.7%; `biome-share.json` is rewritten by every `/biome share` run, so rerun before citing.

## Dependencies

- **Requires:** [CorgiLib](../../../archive/mods-legacy/corgilib.md), [GeckoLib 4](../core-and-tooling/geckolib.md), [Oh The Trees You'll Grow](../../../archive/mods-legacy/ohthetreesyoullgrow.md), [TerraBlender](terrablender.md)
- **Required by:** [Dynamic Trees - Oh The Biomes We've Gone](../../../archive/mods-legacy/dtbwg.md)

## Config

- [minecraft/config/biomeswevegone/misc.json](../../../../minecraft/config/biomeswevegone/misc.json) - miscellaneous settings
- [minecraft/config/biomeswevegone/mob_spawn.json](../../../../minecraft/config/biomeswevegone/mob_spawn.json) - mob spawn settings
- [minecraft/config/biomeswevegone/trades.json](../../../../minecraft/config/biomeswevegone/trades.json) - trade settings
- [minecraft/config/biomeswevegone/world_generation.json](../../../../minecraft/config/biomeswevegone/world_generation.json) - generation settings

## Integration points

- Also has compat for Serene Seasons (crop season and biome tags) and WTHIT (a tooltip plugin), which are not in the pack.

## Test pack

`test`: adds 934 items, 1016 blocks, 6 entity types, worldgen, no recipe types.

## Open questions

- None open.

## Sources

- Installed jar `Oh-The-Biomes-Weve-Gone-NeoForge-2.6.4.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/biomeswevegone/misc.json`, `minecraft/config/biomeswevegone/mob_spawn.json`, `minecraft/config/biomeswevegone/trades.json`, `minecraft/config/biomeswevegone/world_generation.json`.
