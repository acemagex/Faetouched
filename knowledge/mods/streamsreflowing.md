---
type: Mod
title: Streams Reflowing
description: Adds flowing streams, rivers and lakes to any terrain.
resource: https://modrinth.com/mod/oLS8HdJ1
tags: [worldgen, adventure]
mods: { streamsreflowing: "2.17.5" }
integrates: [biomeswevegone, c2me, create, dynamictrees, iris, sodium, waystones]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/StreamsReflowing-1.21.1-neoforge-2.17.5.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/streams-reflowing
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cl
    resource: https://modrinth.com/mod/streams-reflowing/changelog
    title: Changelogs of 2.16.0 to 2.17.5, read 2026-11-26
files: [../../minecraft/config/streamsreflowing/, ../../minecraft/config/streamsreflowing-client.properties, ../../minecraft/config/streamsreflowing.properties]
---

# What it adds

- Adds flowing streams, rivers and lakes to any terrain.[^jar]
- Registers 1 block and 2 fluids.[^meta]
- **Wands** (since 2.16.1 and 2.17.0): the Flow Wand draws currents by hand, like a pen tool, with a still mode that calms water; the Carve Wand lays out a path with a width and height at each point and carves it into the ground as a real stream with banks and a current. Ctrl+Z undoes the last wand action, ground dug included. Both are a vanilla `minecraft:brush` with custom data, crafted from two sticks over a nautilus shell (Flow) or a Heart of the Sea (Carve); the two recipes load only while the `wands` setting is on.[^cl][^recipes]
- **Commands:** `/streams reflow radius <blocks>` (or `all`) gives water already in a world a current that runs downhill; `/streams reflow carve radius <blocks>` carves streams into land generated without the mod, leaving lived-in places and villages alone, with a preview first and `/streams reflow carve undo`; `/streams wand` hands out a Flow Wand.[^cl]

# Role in the pack

No pack-specific role decided yet. **The wands stay on for now** (the author's call, 2026-11-26): `wands=true`, so both recipes load.

# Config

- [minecraft/config/streamsreflowing/](../../minecraft/config/streamsreflowing/)
- [minecraft/config/streamsreflowing-client.properties](../../minecraft/config/streamsreflowing-client.properties) - client settings
- [minecraft/config/streamsreflowing.properties](../../minecraft/config/streamsreflowing.properties) - world settings. 2.17.3 added `wands` (true: the wand recipes load), `streamDimensions` (`minecraft:overworld`: the only dimension that gets streams and lakes) and `alignReadPoints` (true); the first launch on 2.17.5 wrote them with these defaults (2026-11-26).[^cl]
- `streamsreflowing/bank_styles/` holds the bank style guide and examples, rewritten by 2.17.x: each ring now has a single reach (out from the water plus up), older files still load, and new fields include `steepness`, `wander_across`, `wander_along`, `shore_reach`, `claims_banks` and `blob_size`. Bank and stream changes reach new land only.[^cl]
- **Proposed, not applied:** `adaptiveGridRead=true` -> `false` (the log showed it reading 64-100% of the blended grid nodes for real on Terralith's rugged terrain, so its saving mostly vanishes) and `terrainAccuracyLevel` MEDIUM -> LOW (about 64% as many points, inferred from bytecode); both apply to new land only ([findings](../../reference/research/2026-11-19-chunkgen-profile.md)). The config still has `adaptiveGridRead=true` and `terrainAccuracyLevel=MEDIUM`.

# Integration points

- [Concurrent Chunk Management Engine](/mods/c2me.md): `worldgen/ChunkStepDefer` checks whether C2ME is loaded.[^jar]
- [Create](/mods/create.md): a mixin, `neoforge/mixin/CreateDrainMixin`, patches Create's `FluidDrainingBehaviour`.[^jar]
- [Dynamic Trees](/mods/dynamictrees.md): `compat/DynamicTreesCompat` hooks Dynamic Trees' ground finder during worldgen so its trees are not planted in stream and lake water.[^jar]
- [Iris](/mods/iris.md): a mixin, `WorldRenderingSettingsMixin`, references Iris's `WorldRenderingSettings`.[^jar]
- [Oh The Biomes We've Gone](/mods/biomeswevegone.md): `worldgen/StreamsWorldgen` names its noise-sphere feature, and the NeoForge config's default stream biome blacklist includes `biomeswevegone:crag_gardens`, so no streams are carved there (the pack's [world config](../../minecraft/config/streamsreflowing.properties) keeps that default).[^jar]
- [Sodium](/mods/sodium.md): a mixin, `SodiumWaterFamilyMixin`, patches Sodium's `DefaultFluidRenderer`.[^jar]
- [Waystones](/mods/waystones.md): its placed-feature tag `biome_boost_excluded` lists Waystones' wild waystone features (`waystones:waystone` and its five stone variants) as optional entries, leaving them out of its biome boost.[^jar]
- Also has compat for Flowing Fluids, Particular, Physics Mod, ReTerraForged, Sable and Distant Horizons, which are not in the pack (Distant Horizons is disabled).[^jar]

# Test pack

`test`: adds 1 block, 2 fluids, worldgen, no recipe types.

# Open questions

- How do its streams interact with [Climate Rivers](/archive/mods-legacy/climaterivers.md) and [Underground Rivers](/archive/mods-legacy/underground_rivers.md)? Check in game.
- **Suspect in the "Network Protocol Error" disconnects** (not confirmed; **under test since 2026-11-22: `fastChunkLoading=false`**, the author's call). Twice more on 2026-11-22 (00:15:02 and 00:15:54, `latest.log` of that night; sizes 2086 vs 773 and 11196 vs 882), each within a second of raising the view distance from 24 (then 10) to 32, which generates a wide ring of new chunks at once; no `OutOfMemoryError` either time (12 GB heap), so not memory. That makes "raise the view distance to 32 in a world not yet generated that far" the quickest way to reproduce it. Earlier, twice (2026-11-06 10:36, `2026-11-06-2.log.gz`, and 2026-11-21 10:47) the client failed to decode a chunk packet from the integrated server, `DecoderException: LongArray with size N is bigger than allowed M` in `PalettedContainer.read` (`LevelChunk.replaceWithPacketData`), and disconnected. A wild size means the chunk buffer was misaligned, which suggests a chunk changed while it was being serialized. Both times new land was generating (a teleport into unexplored ground, the server ticks behind) with this mod's prefetch thread busy. Candidate 1 was `fastChunkLoading=true` in [the world config](../../minecraft/config/streamsreflowing.properties), the C2ME path (`ChunkStepDefer`), whose comment says to turn it off "only if chunk loading misbehaves". Candidate 2 is C2ME's `asyncSerialization` ([C2ME](/mods/c2me.md)). Test: set `fastChunkLoading=false` (applies at once), teleport into new land several times; if the error returns, try `asyncSerialization = false` instead. The world is unharmed: rejoining reloads the chunk. Already ruled out: Lithium's `mixin.chunk.no_locking=false` ([lithium.properties](../../minecraft/config/lithium.properties)), set earlier for this error, was on both times.

[^jar]: Installed jar `StreamsReflowing-1.21.1-neoforge-2.15.2.jar`, META-INF/neoforge.mods.toml (description, dependencies), plus its compat, mixin and worldgen code, config defaults and data.
[^modrinth]: Modrinth project summary for `streams-reflowing`, as stored in reference/mod-meta.json.
[^cl]: Changelogs of 2.16.0 to 2.17.5 on Modrinth, read 2026-11-26; the settings as written into `streamsreflowing.properties` by the first launch on 2.17.5.
[^recipes]: `data/streamsreflowing/recipe/flow_wand.json` and `carve_wand.json` in the 2.17.5 jar, read 2026-11-26: shaped recipes for `minecraft:brush` with `streamsreflowing_flow_wand` or `streamsreflowing_carve_wand` custom data, under the `streamsreflowing:wands` load condition.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
