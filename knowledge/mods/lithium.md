---
type: Mod
title: Lithium
description: Free and open-source game-logic optimisation mod with many performance improvements.
resource: https://modrinth.com/mod/gvQqBUqZ
tags: [performance, optimization]
mods: { lithium: "0.15.4+mc1.21.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-11-28T06:41:05Z }
sources:
  - id: mantle-at
    resource: ../../minecraft/crash-reports/crash-2026-11-27_16.27.28-client.txt
    title: Crash report of the Mantle clash; Mantle 1.12.35's access transformer read from its jar
  - id: lithium-src
    resource: https://github.com/CaffeineMC/lithium/tree/1.21.1
    title: Lithium source, 1.21.1 branch
  - id: mantle-issues
    resource: https://github.com/SlimeKnights/Mantle/issues/262
    title: Mantle issues 261 and 262, Lithium incompatibility
  - id: lithium-fix
    resource: https://github.com/CaffeineMC/lithium/commit/749edb8e
    title: Lithium commit adding conformVisibility to its mixin config
  - id: jar
    resource: ../../minecraft/mods/lithium-neoforge-0.15.4+mc1.21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/lithium
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/lithium.properties]
---

# What it adds

- Makes a wide range of performance improvements to game logic.[^jar]
- Modrinth calls it a no-compromises game logic optimisation, useful in single player and on servers; both sides are optional.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Config

- [lithium.properties](../../minecraft/config/lithium.properties) - Lithium's option toggles. One override, `mixin.chunk.no_locking=false` (4d6acbb, 2026-11-06; its comment says B-028): temporary, it brings back vanilla's lock and thread-collision check to name what corrupts chunk packets and any culprit. It needs a full restart (the log shows 1 override) and is to go once the cause is found.

# Known issues

- **Clash with Mantle** (SlimeKnights' library for Tinkers' Construct, Ceramics and others): with Mantle 1.12.35 installed, the game crashes at bootstrap. The mixin `lithium.mixins.json:block.fluid.flow.FlowingFluidMixin` fails to apply: "PRIVATE @Overwrite method canPassThrough ... cannot reduce visibiliy of PROTECTED target method". Mantle's access transformer ("Inverted fluid" section) makes nine private `FlowingFluid` methods protected, and this mixin replaces two of them, `canPassThrough` and `isWaterHole`, with private methods.[^mantle-at] No other Lithium overwrite is on Mantle's list.[^lithium-src] Mantle's developer calls it Lithium's bug.[^mantle-issues] Lithium fixed it on its 1.21.1 branch on 2026-11-12, but no release had the fix on 2026-11-27 (0.15.4 was the newest).[^lithium-fix] **Fix** until 0.15.5 is out: put `mixin.block.fluid.flow=false` in `lithium.properties`. The cost is that water and lava spread the vanilla way, so big flows cost more tick time. Found when the author tried Ceramics 1.9.0 on 2026-11-27 and passed on it because it has no config; the line was never applied.
- A server crash on 2026-11-05 (`ChunkMap.tick`, `this.wrapped` is null; a fastutil map iterated in `ChunkMap.tick`) hit 0.2 s after `/biome shots` teleported to `terralith:sakura_grove`. The responsible mod was never identified, the script's long teleports are a trigger rather than the cause, and it is why `no_locking=false` was set. Cause unknown; no recurrence in `minecraft/crash-reports/` since.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization).

# Open questions

- None recorded.

[^jar]: Installed jar lithium-neoforge-0.15.4+mc1.21.1.jar, mod metadata.
[^modrinth]: Modrinth project summary for lithium, as stored in reference/mod-meta.json.
[^mantle-at]: `META-INF/accesstransformer.cfg` in Mantle-1.21.1-1.12.35.jar, read 2026-11-27 (the jar has been disabled since, and is still in `minecraft/mods/`: [Mantle](/archive/mods-legacy/mantle.md)), and the crash report `minecraft/crash-reports/crash-2026-11-27_16.27.28-client.txt`.
[^lithium-src]: Lithium's `1.21.1` branch source: five non-public `@Overwrite`s (Brain, Entity passengers stream, EntityTickList, and the two in FlowingFluidMixin); only the fluid pair is in Mantle's access transformer.
[^mantle-issues]: SlimeKnights/Mantle issues #261 and #262 (closed: "This is a bug with lithium").
[^lithium-fix]: CaffeineMC/lithium commit 749edb8e on branch 1.21.1, "Add conformVisibility to common mixins" (adds `"overwrites": {"conformVisibility": true}` to `lithium.mixins.json`); Modrinth's version list for Lithium on NeoForge 1.21.1, checked 2026-11-27.
