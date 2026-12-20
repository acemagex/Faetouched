---
type: Mod
title: StructBlend
description: Blends terrain around vanilla-style buildings, villages and desert pyramids with foundations and irregular slopes.
resource: https://www.curseforge.com/projects/1718901
tags: [worldgen, structures, terrain]
integrates: []
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:58Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/structblend-1.0.5-neoforge-1.21.1.jar.disabled
    title: Installed jar, neoforge.mods.toml, structblend.mixins.json, the mixin classes (javap -v), Config, SurfaceBlendPlan, VillageUnderpinning and HeightQueryDiagnostics
  - id: curseforge
    resource: https://www.curseforge.com/projects/1718901
    title: CurseForge project page, read 2026-11-26
  - id: sgi
    resource: ../../../minecraft/mods/structure_generation_improver-2.1.0-neoforge-1.21.1.jar
    title: SGI 2.1.0, NoiseBasedChunkGeneratorMixin (javap -v)
  - id: yungsapi
    resource: ../../../minecraft/mods/YungsApi-1.21.1-NeoForge-5.1.9.jar
    title: YUNG's API 5.1.9, NoiseChunkMixin (javap -c)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/structblend-common.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.0.5, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

By TheFlareStar; its summary: makes structures blend better with the terrain.[^meta] It reshapes the ground around and under structures as chunks generate, never the structures' own blocks, and registers nothing.[^jar][^curseforge]

- **Foundations and slopes:** fills gaps under buildings, cuts hills that bury them, and makes irregular slopes of about 16 blocks (24 for wide foundations); supports shoreline and shallow-water buildings and gives desert pyramids a base. It does this by wrapping the beardifier when the noise chunk is built (`NoiseBasedChunkGenerator.createNoiseChunk`, HEAD, cancellable) and with batched height scans (`iterateNoiseColumn`, HEAD).[^jar]
- **Villages:** each house gets its own foundation (fill only, no cut); roads and bridges are left alone.[^curseforge][^jar]
- **Dropped starts:** decorative and marine-platform structure starts are rejected (`ChunkGenerator.tryGenerateStructure`, a redirect of `Structure.generate`).[^jar]
- **Which structures**, read from the bytecode: desert pyramids, villages (the `#minecraft:village` tag plus vanilla or Lithostitched single pool elements) and "compact rigid" jigsaw structures, whose pieces are all rigid `SinglePoolElement`s within small bounds. It skips fixed-height jigsaw structures, `terrain_adaptation: bury` and anything in `excludedStructures`.[^jar]

# Role in the pack

Added by the author on 2026-11-26 with [SGI](/mods/structure_generation_improver.md) and [StructureOverlapless](/mods/overlapless.md) (its page recommends pairing it with Overlapless).[^curseforge]

Disabled the same day, before any world ran with it (see "Why it's disabled").

# Dependencies

None beyond NeoForge and Minecraft 1.21.x.[^jar] Server side; the jar has no client mixins.[^curseforge][^jar]

# Config

`minecraft/config/structblend-common.toml`:[^jar]

- `excludedStructures = []`: structure IDs (exact match) it leaves alone.
- `slopeIrregularity = 1.0` (0 to 1): 0 is the old uniform curve, 1 full variation.

Debug: the JVM flag `-Dstructblend.heightDiagnostics=true` logs `[StructBlend Heights]` lines every 60 s; off by default. No commands.[^jar]

# Integration points

No code for other mods.[^jar] It meets [YUNG's API](/mods/yungsapi.md) the same way SGI does: YUNG links the noise chunk only to its own beardifier class, which a wrapper fails, so YUNG structures in chunks StructBlend shapes lose that link (a possible crash for pieces with `aquifer_override`, untested).[^yungsapi] Its caches are concurrent maps, a thread-local and three synchronized blocks, workable under [C2ME](/mods/c2me.md) with some lock contention possible.[^jar]

# Test pack

`test`: it changes what worldgen produces.

# Why it's disabled

The author's call, 2026-11-26, keeping [SGI](/mods/structure_generation_improver.md) instead. Both cancel `createNoiseChunk` at HEAD with their own beardifier wrapper, so with both installed only the first with work to do shapes each chunk and the other is silently skipped.[^jar][^sgi] StructBlend also reached little of this pack: [Structurify](/mods/structurify.md) turns villages off, Terralith's structures are removed, and YUNG's structures (the pack's own `faetouched:fae_treehouse_village` among them) aren't `SinglePoolElement` jigsaws, so it ignores them.

# Open questions

- None while disabled. It never ran in a world (the 2026-11-26 log loads it with no mixin errors, then stops at the main menu).

[^jar]: Installed jar `structblend-1.0.5-neoforge-1.21.1.jar`: neoforge.mods.toml, structblend.mixins.json, the mixin classes' targets (javap -v), Config, SurfaceBlendPlan's eligibility checks, VillageUnderpinning, HeightQueryDiagnostics, the cache classes.
[^curseforge]: CurseForge project page for StructBlend, read 2026-11-26.
[^sgi]: SGI 2.1.0 jar: NoiseBasedChunkGeneratorMixin, `@Inject` at HEAD of `createNoiseChunk`, cancellable (javap -v).
[^yungsapi]: YUNG's API 5.1.9 jar: NoiseChunkMixin's `instanceof EnhancedBeardifierData` check (javap -c).
[^meta]: reference/mod-meta.json: description, authors, dependencies and configs.
