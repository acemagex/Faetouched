---
title: Lithium
summary: Free and open-source game-logic optimisation mod with many performance improvements.
kind: reference
status: active
updated: 2026-12-24
covers:
  - minecraft/config/lithium.properties
---

# Lithium

**Mod ID:** `lithium` `0.15.4+mc1.21.1` (`lithium-neoforge-0.15.4+mc1.21.1.jar`)

## What it adds

- Makes a wide range of performance improvements to game logic.
- Modrinth calls it a no-compromises game logic optimisation, useful in single player and on servers; both sides are optional.

## Role in the pack

No pack-specific role decided yet.

## Config

- [lithium.properties](../../../../minecraft/config/lithium.properties) - Lithium's option toggles. One override, `mixin.chunk.no_locking=false` (4d6acbb, 2026-11-06; its comment says B-028): temporary, it brings back vanilla's lock and thread-collision check to name what corrupts chunk packets and any culprit. It needs a full restart (the log shows 1 override) and is to go once the cause is found.

## Known issues

- **Clash with Mantle** (SlimeKnights' library for Tinkers' Construct, Ceramics and others): with Mantle 1.12.35 installed, the game crashes at bootstrap. The mixin `lithium.mixins.json:block.fluid.flow.FlowingFluidMixin` fails to apply: "PRIVATE @Overwrite method canPassThrough ... cannot reduce visibiliy of PROTECTED target method". Mantle's access transformer ("Inverted fluid" section) makes nine private `FlowingFluid` methods protected, and this mixin replaces two of them, `canPassThrough` and `isWaterHole`, with private methods. No other Lithium overwrite is on Mantle's list. Mantle's developer calls it Lithium's bug. Lithium fixed it on its 1.21.1 branch on 2026-11-12, but no release had the fix on 2026-11-27 (0.15.4 was the newest). **Fix** until 0.15.5 is out: put `mixin.block.fluid.flow=false` in `lithium.properties`. The cost is that water and lava spread the vanilla way, so big flows cost more tick time. Found when the author tried Ceramics 1.9.0 on 2026-11-27 and passed on it because it has no config; the line was never applied.
- A server crash on 2026-11-05 (`ChunkMap.tick`, `this.wrapped` is null; a fastutil map iterated in `ChunkMap.tick`) hit 0.2 s after `/biome shots` teleported to `terralith:sakura_grove`. The responsible mod was never identified, the script's long teleports are a trigger rather than the cause, and it is why `no_locking=false` was set. Cause unknown; no recurrence in `minecraft/crash-reports/` since.

## Integration points

- **Solid entity parts are walked through.** NeoForge's `PartEntity` boxes sit in no entity section, and Lithium's collision mixins (`mixin.entity.collisions.movement` and `.intersection`) look for solid entities in the sections only. An entity that overrides `canCollideWith` still gets the game's own search, parts included. So a mod's solid parts hold up nothing else in the pack, though its rows on a bare server pass: run such a row once with Lithium added. Read in the jar on 2026-12-24, not tried in a game.

## Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization).

## Open questions

- None recorded.

## Sources

- Installed jar `lithium-neoforge-0.15.4+mc1.21.1.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/lithium.properties`.
