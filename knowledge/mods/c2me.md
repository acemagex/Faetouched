---
type: Mod
title: Concurrent Chunk Management Engine
description: A NeoForge mod that improves chunk loading and world generation performance (C2ME).
resource: https://modrinth.com/mod/COlSi5iR
tags: [performance, optimization]
mods: { c2me: "0.4.0-alpha.0.124+1.21.1" }
integrates: [twilightforest]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-16T22:15:38Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/c2me-neoforge-mc1.21.1-0.4.0-alpha.0.124.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/c2me-neoforge
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: config
    resource: ../../minecraft/config/c2me.toml
    title: The generated config and its comments, after the 2026-10-29 mod changes
files: [../../minecraft/config/c2me.toml]
---

# What it adds

- Designed to improve the chunk performance of Minecraft.[^modrinth]
- Ships as a base jar with about 20 bundled c2me_* modules (chunk IO, worldgen, scheduling, lighting threading and fixes), listed in bundled_ids.[^meta]
- Also bundles caffeine, exp4j, jctools, rxjava and other libraries as nested jars.[^meta]

# Role in the pack

No pack-specific role decided yet. It already threads chunk work, so no other mod that saves chunks on extra threads should be added on top: GTNH's threaded chunk saving corrupted worlds twice (Hodgepodge #1002 and #1018, in [the GTNH performance research](../../reference/research/2026-11-23-gtnh-performance.md)).

# Dependencies

- **Bundled in the jar (plain text, not separate pack mods):** the c2me_* modules named in bundled_ids, asyncutil, caffeine, exp4j, jctools-core, mixinsquared, reactive-streams and rxjava[^meta]

# Config

- [c2me.toml](../../minecraft/config/c2me.toml): every option is at `"default"` except **`threadPoolPriorityPreset = "BELOW_NORMAL"`** (the author's call, 2026-11-20): the default on a client is `LOW`, which on Windows sets the worker threads to Below Normal priority *and* turns on power throttling; `BELOW_NORMAL` keeps the priority and drops the throttling, because the spark profiles of 2026-11-19 found the 7 workers to be the bottleneck of new-chunk generation ([findings](../../reference/research/2026-11-19-chunkgen-profile.md)). Not yet measured; the author judges by feel first. Set it back to `"default"` to undo. Its comments name the mods that change a default (see below); the rest of the file was not reviewed.[^config]

# Integration points

- [The Twilight Forest](/mods/twilightforest.md): a rule defined in C2ME marks two options as incompatible with Twilight Forest 4.8.3345. The config comments say `optimizeStructureWeightSampler` (StructureWeightSampler worldgen optimizations) and `suppressGhostMushrooms` (the MC-276863 workaround) are set to false for that reason; both appear as `"default"` in the file, and the log of 2026-11-23 confirms both are disabled at load as incompatible with Twilight Forest 4.8.3345. The rule is in the bundled worldgen-vanilla and chunk-system modules' config classes.[^config][^jar]
- Its comments also mark `midTickChunkTasksInterval` incompatible with Dimensional Threading, which is not in the pack; the check is in the bundled scheduling module.[^config][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization).

# A chunk just loaded shows and ticks its entities late

C2ME finishes a chunk first, so the game counts it as loaded, and tells the game of its new state (found by searches, ticking) in a task of its own on the main thread (`TheChunkSystem.onItemUpgrade`).[^jar] A server catching up on its ticks puts such tasks off, so for a while an item or mob put into the chunk is kept but found by no search, and does not move. On a headless pack server Stint's test row `live-remains` failed 4 times in 6 on it on 2026-12-16 and `carve-collide` once in 2, as it had once on 2026-12-14 (B-194); every bare run of 2026-12-16 passed both. Mended to wait, `live-remains` passed 6 times in 6 in the pack and `carve-collide` once in 1 (B-197). So a test or a script that has just forced or loaded a chunk waits for what it expects, never for a fixed number of ticks. Nothing was lost in the runs; what a player would see was not tested.

# Open questions

- Is `chunkSystem.asyncSerialization` behind the "Network Protocol Error" disconnects (a chunk packet the client can't decode, seen 2026-11-06 and 2026-11-21 while new land generated)? Candidate 2, untested. Under test since 2026-11-22 00:23 is Streams Reflowing's `fastChunkLoading=false` (92066ec, the author's call); if the error comes back, set `chunkSystem.asyncSerialization = false` next, one suspect at a time (evidence and the test order are in [Streams Reflowing](/mods/streamsreflowing.md) "Open questions"). Seen twice more on 2026-11-22 (00:15, minutes before that change), not since (newest report in `minecraft/debug/`: 2026-11-22 00:15).
- The separate OpenCL addon is installed but disabled, see [C2ME OpenCL Acceleration Module](/archive/mods-legacy/c2me-ocl.md).

[^config]: `minecraft/config/c2me.toml`, the comments above `optimizeStructureWeightSampler`, `suppressGhostMushrooms` and `midTickChunkTasksInterval`.

[^jar]: Installed jar `c2me-neoforge-mc1.21.1-0.4.0-alpha.0.124.jar`, its mod metadata, description and nested module classes (reread 2026-11-17).
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
