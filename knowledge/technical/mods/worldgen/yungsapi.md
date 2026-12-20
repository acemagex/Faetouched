---
title: "YUNG's API"
summary: "Shared library for YUNG's worldgen and structure mods."
kind: reference
status: active
updated: 2026-12-20
---

# YUNG's API

**Mod ID:** `yungsapi` `1.21.1-NeoForge-5.1.9` (`YungsApi-1.21.1-NeoForge-5.1.9.jar`)

## What it adds

- An API library for YUNG's Minecraft mods.
- Data under its own namespace; no registry entries.

## Role in the pack

A library needed by [bettercaves](../../../archive/mods-legacy/bettercaves.md), [betterendisland](../../../archive/mods-legacy/betterendisland.md), [betterfortresses](../../../archive/mods-legacy/betterfortresses.md), [paxi](../../../archive/mods-legacy/paxi.md), [yungsbridges](../../../archive/mods-legacy/yungsbridges.md) and [yungscavebiomes](../../../archive/mods-legacy/yungscavebiomes.md).

It is also the engine of the pack's own jigsaw structures (`yungsapi:yung_jigsaw`, written by `tools/structure-dev.js wire`; [Structure Dev](../../../guides/structure-dev/index.md)). What the pack uses or can use, all detailed in [Structure placement](../../../world/structures/tools-and-rules.md), "YUNG's API":

- `enhanced_terrain_adaptation` instead of vanilla's (never both): `yungsapi:none`, `carved_top_no_beard_small` and `_large`, or `yungsapi:custom` (`kernel_size`, `kernel_distance`, `top`, `bottom`, optional `bottom_offset`, `padding`, `aquifer_override` with `yungsapi:solidify`), on the structure or per piece. Undocumented online; everything is from the bytecode.
- Piece rules (`max_count`, depth limits, `is_priority`, `ignore_bounds`, `deadend_pool`, conditions such as `altitude`, `biome`, `piece_in_range`) and `enhanced_random_spread` placement with an exclusion zone.
- Structure tags that cancel vanilla vines, magma, basalt columns and deltas inside tagged structures (`yungsapi:remove_vines_feature_in` and three more); none for trees.
- No processors of its own: legs come from [Better Nether Fortresses](../../../archive/mods-legacy/betterfortresses.md)' pillar processor.

## Dependencies

**Required by:** [bettercaves](../../../archive/mods-legacy/bettercaves.md), [betterendisland](../../../archive/mods-legacy/betterendisland.md), [betterfortresses](../../../archive/mods-legacy/betterfortresses.md), [paxi](../../../archive/mods-legacy/paxi.md), [yungsbridges](../../../archive/mods-legacy/yungsbridges.md), [yungscavebiomes](../../../archive/mods-legacy/yungscavebiomes.md).

## Config

No config files named after it.

## Integration points

- None found.

## Test pack

`test`: required by [YUNG's Better Caves](../../../archive/mods-legacy/bettercaves.md), which is in the test pack.

## Open questions

- Whether its data namespace carries shared structure settings the pack relies on is not checked.
- Whether a vanilla `terrain_adaptation` on a structure and a YUNG adaptation on one of its pieces add up is unconfirmed (the codec refuses both on the structure itself).

## Sources

- Installed jar `YungsApi-1.21.1-NeoForge-5.1.9.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
