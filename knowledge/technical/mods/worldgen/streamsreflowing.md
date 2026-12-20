---
title: Streams Reflowing
summary: "Adds flowing streams, rivers and lakes to any terrain."
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/streamsreflowing/**
  - minecraft/config/streamsreflowing-client.properties
  - minecraft/config/streamsreflowing.properties
---

# Streams Reflowing

**Mod ID:** `streamsreflowing` `2.17.5` (`StreamsReflowing-1.21.1-neoforge-2.17.5.jar`)

## What it adds

- Adds flowing streams, rivers and lakes to any terrain.
- Registers 1 block and 2 fluids.
- **Wands** (since 2.16.1 and 2.17.0): the Flow Wand draws currents by hand, like a pen tool, with a still mode that calms water; the Carve Wand lays out a path with a width and height at each point and carves it into the ground as a real stream with banks and a current. Ctrl+Z undoes the last wand action, ground dug included. Both are a vanilla `minecraft:brush` with custom data, crafted from two sticks over a nautilus shell (Flow) or a Heart of the Sea (Carve); the two recipes load only while the `wands` setting is on.
- **Commands:** `/streams reflow radius <blocks>` (or `all`) gives water already in a world a current that runs downhill; `/streams reflow carve radius <blocks>` carves streams into land generated without the mod, leaving lived-in places and villages alone, with a preview first and `/streams reflow carve undo`; `/streams wand` hands out a Flow Wand.

## Role in the pack

No pack-specific role decided yet. **The wands stay on for now** (the author's call, 2026-11-26): `wands=true`, so both recipes load.

## Config

- [minecraft/config/streamsreflowing/](../../../../minecraft/config/streamsreflowing/)
- [minecraft/config/streamsreflowing-client.properties](../../../../minecraft/config/streamsreflowing-client.properties) - client settings
- [minecraft/config/streamsreflowing.properties](../../../../minecraft/config/streamsreflowing.properties) - world settings. 2.17.3 added `wands` (true: the wand recipes load), `streamDimensions` (`minecraft:overworld`: the only dimension that gets streams and lakes) and `alignReadPoints` (true); the first launch on 2.17.5 wrote them with these defaults (2026-11-26).
- `streamsreflowing/bank_styles/` holds the bank style guide and examples, rewritten by 2.17.x: each ring now has a single reach (out from the water plus up), older files still load, and new fields include `steepness`, `wander_across`, `wander_along`, `shore_reach`, `claims_banks` and `blob_size`. Bank and stream changes reach new land only.
- **Proposed, not applied:** `adaptiveGridRead=true` -> `false` (the log showed it reading 64-100% of the blended grid nodes for real on Terralith's rugged terrain, so its saving mostly vanishes) and `terrainAccuracyLevel` MEDIUM -> LOW (about 64% as many points, inferred from bytecode); both apply to new land only ([findings](../../../../reference/research/2026-11-19-chunkgen-profile.md)). The config still has `adaptiveGridRead=true` and `terrainAccuracyLevel=MEDIUM`.

## Integration points

- [Concurrent Chunk Management Engine](../performance/c2me.md): `worldgen/ChunkStepDefer` checks whether C2ME is loaded.
- [Create](../core-and-tooling/create.md): a mixin, `neoforge/mixin/CreateDrainMixin`, patches Create's `FluidDrainingBehaviour`.
- [Dynamic Trees](dynamictrees.md): `compat/DynamicTreesCompat` hooks Dynamic Trees' ground finder during worldgen so its trees are not planted in stream and lake water.
- [Iris](../performance/iris.md): a mixin, `WorldRenderingSettingsMixin`, references Iris's `WorldRenderingSettings`.
- [Oh The Biomes We've Gone](biomeswevegone.md): `worldgen/StreamsWorldgen` names its noise-sphere feature, and the NeoForge config's default stream biome blacklist includes `biomeswevegone:crag_gardens`, so no streams are carved there (the pack's [world config](../../../../minecraft/config/streamsreflowing.properties) keeps that default).
- [Sodium](../performance/sodium.md): a mixin, `SodiumWaterFamilyMixin`, patches Sodium's `DefaultFluidRenderer`.
- [Waystones](../../../archive/mods-legacy/waystones.md): its placed-feature tag `biome_boost_excluded` lists Waystones' wild waystone features (`waystones:waystone` and its five stone variants) as optional entries, leaving them out of its biome boost.
- Also has compat for Flowing Fluids, Particular, Physics Mod, ReTerraForged, Sable and Distant Horizons, which are not in the pack (Distant Horizons is disabled).

## Test pack

`test`: adds 1 block, 2 fluids, worldgen, no recipe types.

## Open questions

- How do its streams interact with [Climate Rivers](../../../archive/mods-legacy/climaterivers.md) and [Underground Rivers](../../../archive/mods-legacy/underground_rivers.md)? Check in game.
- **Suspect in the "Network Protocol Error" disconnects** (unconfirmed; **under test since 2026-11-22 with `fastChunkLoading=false`**):
  - Repro: raising view distance to `32` in ungenerated terrain triggered `DecoderException: LongArray with size N is bigger than allowed M` in `PalettedContainer.read` (`LevelChunk.replaceWithPacketData`) without any `OutOfMemoryError` (seen 2026-11-06, 2026-11-21, and twice 2026-11-22), indicating concurrent chunk mutation during serialization.
  - Candidates: Candidate 1 is `fastChunkLoading=true` in [the world config](../../../../minecraft/config/streamsreflowing.properties) (`ChunkStepDefer` C2ME path); Candidate 2 is C2ME's `asyncSerialization` ([C2ME](../performance/c2me.md)). Already ruled out: Lithium's `mixin.chunk.no_locking=false` ([lithium.properties](../../../../minecraft/config/lithium.properties)) was active during both failures.
  - Test plan: keep `fastChunkLoading=false`, teleport repeatedly into fresh chunks, and if disconnects recur test `asyncSerialization = false`. Rejoining reloads the chunk safely with no world corruption.

## Sources

- Installed jar `StreamsReflowing-1.21.1-neoforge-2.17.5.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/streamsreflowing/**`, `minecraft/config/streamsreflowing-client.properties`, `minecraft/config/streamsreflowing.properties`.
