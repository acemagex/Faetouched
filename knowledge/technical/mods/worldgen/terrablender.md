---
title: TerraBlender
summary: A library for adding biomes in a simple way that stays compatible with other biome mods.
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/terrablender.toml
---

# TerraBlender

**Mod ID:** `terrablender` `4.1.0.8` (`TerraBlender-neoforge-1.21.1-4.1.0.8.jar`)

## What it adds

- A library for adding biomes in a simple and compatible manner with Minecraft's biome and terrain system.
- Data under its own namespace; no registry entries.
- Documentation is on the [TerraBlender wiki](https://github.com/Glitchfiend/TerraBlender/wiki).

## Role in the pack

A library needed by [biomesoplenty](biomesoplenty.md), [biomeswevegone](biomeswevegone.md), [climaterivers](../../../archive/mods-legacy/climaterivers.md), [terrablenderfix](../../../archive/mods-legacy/terrablenderfix.md) and [yungscavebiomes](../../../archive/mods-legacy/yungscavebiomes.md). No pack-specific role decided yet.

## Dependencies

**Required by:** [biomesoplenty](biomesoplenty.md), [biomeswevegone](biomeswevegone.md), [climaterivers](../../../archive/mods-legacy/climaterivers.md), [terrablenderfix](../../../archive/mods-legacy/terrablenderfix.md), [yungscavebiomes](../../../archive/mods-legacy/yungscavebiomes.md).

## Config

- [terrablender.toml](../../../../minecraft/config/terrablender.toml): TerraBlender's settings. The pack changes three `[general]` values from 4.1.0.8's defaults: `overworld_region_size` 6 (default 3, range 2-6, so the maximum; 4 at the first commit, 6 since 3aef5b7 on 2026-11-20 for B-031's size field), `vanilla_overworld_region_weight` 6 (default 10) and `vanilla_nether_region_weight` 8 (10); `nether_region_size` and every `[end]` value are defaults. Defaults and range read from `TerraBlenderConfig.class` in the jar (2026-11-25); the +23% that enlarging regions alone gave typical biomes is in [biome distribution](../../../archive/proposals/biome-distribution.md).

## Integration points

- None found in its own jar.
- The other direction: [WorldWeaver](../../../archive/mods-legacy/wover.md), which BetterEnd and BetterNether need, imports TerraBlender's region and End biomes when TerraBlender is loaded and sets TerraBlender's surface-rule category (see its concept).

## Test pack

`test`: adds worldgen, no recipe types.

## Open questions

- None open.

## Sources

- Installed jar `TerraBlender-neoforge-1.21.1-4.1.0.8.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/terrablender.toml`.
