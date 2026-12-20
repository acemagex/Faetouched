---
type: Mod
title: "Structure Generation Improver (SGI: Foundations!)"
description: Shapes terrain to structures before it generates, filling under them, sloping their edges and guarding them from carvers.
resource: https://www.curseforge.com/projects/1473087
tags: [worldgen, structures, terrain]
mods: { structure_generation_improver: "2.1.3" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/structure_generation_improver-2.1.0-neoforge-1.21.1.jar
    title: Installed jar, neoforge.mods.toml, structure_generation_improver.mixins.json, the mixin classes (javap -v), StructureConfigManager, StructureFilter, TerrainShaper, CarverGuard and NaturalHeights
  - id: curseforge
    resource: https://www.curseforge.com/minecraft/mc-mods/structure-generation-improver-sgi-foundations
    title: CurseForge project page, read 2026-11-26
  - id: modrinth
    resource: https://modrinth.com/project/8NXpf3Um
    title: Modrinth project page, read 2026-11-26
  - id: structblend
    resource: ../../minecraft/mods/structblend-1.0.5-neoforge-1.21.1.jar.disabled
    title: StructBlend 1.0.5, NoiseBasedChunkGeneratorMixin (javap -v)
  - id: yungsapi
    resource: ../../minecraft/mods/YungsApi-1.21.1-NeoForge-5.1.9.jar
    title: YUNG's API 5.1.9, NoiseChunkMixin and BeardifierMixin (javap -c)
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: research
    resource: ../../reference/research/2026-11-24-structure-generation.md
    title: Structures without jank (research, 2026-11-24), section 6 fix list
---

# What it adds

By Vivideru. It shapes the ground to fit each structure before the terrain is generated.[^jar][^curseforge] It changes no structure blocks and registers nothing (no blocks, items or commands).

- **Foundations and slopes.** It fills cavities under a structure and raises or cuts natural-looking slopes around it, inside an irregular outline, by wrapping the beardifier when the noise chunk is built (`NoiseBasedChunkGenerator.createNoiseChunk`, HEAD, cancellable). It also widens structure references (`ChunkGenerator.createReferences`, RETURN) so neighbouring chunks see the slope.[^jar]
- **Carver guard.** Carvers (vanilla caves, canyons, and probably Better Caves, which uses the same carving mask) can't cut through ground it raised (`applyCarvers` and `CanyonWorldCarver.carve`).[^jar]
- **Surface and biomes follow the new ground** (`ChunkAccess.fillBiomesFromNoise`, `SurfaceRules$Context.getMinSurfaceLevel`).[^jar]
- **Which structures:** any structure built from pool-element or template pieces, mod structures included, unless it sits outside the height range, floats (air gap or water ratio) or is detected as underground. By default **vanilla structures are left alone** (`minecraft.*` is blacklisted).[^jar]

# Role in the pack

Added by the author on 2026-11-26, with [StructBlend](/archive/mods-legacy/structblend.md) and [StructureOverlapless](/archive/mods-legacy/overlapless.md), for structures that sit better in the land ([the structure research](../../reference/research/2026-11-24-structure-generation.md)'s floating and sliced structures, dirt skirts and carvers undercutting fill).[^research]

**The one terrain-fit mod** (the author's call, 2026-11-26): StructBlend and StructureOverlapless were disabled the same day. **Don't install it beside another mod that wraps the beardifier in `createNoiseChunk`:** StructBlend cancels the same hook at HEAD with its own wrapper, at the same default priority, and neither mod knows the other, so in each chunk the first with work to do wins and the other is silently skipped (SGI's carver guard and surface-follow then do nothing there).[^jar][^structblend] SGI was kept because it handles mod structures, the pack's own ones included, and has the carver guard.

**The pack's structure:** SGI would process `faetouched:fae_treehouse_village` (a `yungsapi:yung_jigsaw` with `beard_thin`), since its piece check is generic. To leave it to the beard, add it to the structure blacklist; to force it past the automatic skips, the force list.[^jar]

# Dependencies

None beyond NeoForge 21.1 and Minecraft 1.21.1.[^jar][^meta] Server side; the jar has no client mixins.[^modrinth]

# Config

`minecraft/config/structure_generation_improver.json` (plain JSON, written when the first world loads, so not there yet; invalid JSON is left alone and the defaults are used), plus `structure_generation_improver.templates.txt`, a template list rewritten at every start for reference.[^jar] Defaults, from `Settings.defaults()`:

- Min and max structure height 0 and 512 (a structure whose box bottom is below Y 0 is ignored).
- Auto-skip floating structures: true (air gap 8, floating column ratio 0.8, water column ratio 0.6); treat `terrain_adaptation: none` as a floating hint: false.
- Terrain shaping: true; blend radius 16 (max 48, plus 1.5 per block of height); flat margin 4; shape irregularity 0.8; shape extra width 10.
- Structure blacklist and foundation blacklist `["minecraft.*"]`; force list `[]`. Lists take a full ID, `namespace.*`, `*` or `#namespace:tag`. The foundation blacklist names template files: the ground is still cleared around them but never raised under them.
- Shell settings `{}` (per template file: radius, vertical offset, speed).

Log lines "SGI processes" and "SGI skips" are at debug level, so hidden by default. `TerrainDump` is a developer tool that, as read from the bytecode, runs only outside a production install.[^jar]

# Integration points

No code for other mods.[^jar] What it meets in this pack:

- [YUNG's API](/mods/yungsapi.md): its `NoiseChunkMixin` links the noise chunk to the beardifier only if the beardifier is its own (`instanceof EnhancedBeardifierData`); SGI's wrapper fails that test, so in chunks SGI shapes, YUNG structures lose that link. Read from the bytecode, a piece with an `aquifer_override` then reads a missing noise chunk, a possible crash on a worldgen thread (untested).[^yungsapi]
- [C2ME](/mods/c2me.md): its caches are concurrent maps (`NaturalHeights` behind one synchronized map), the right shape for C2ME's workers; whether C2ME's compiled density functions honour a replaced beardifier is unverified.[^jar]
- Extra height sampling near structures adds cost to chunk generation, whose C2ME workers are already saturated ([the chunk generation profile](../../reference/research/2026-11-19-chunkgen-profile.md)); unmeasured.

# Test pack

`test`: it changes what worldgen produces.

# Open questions

- Not yet run in a world: the 2026-11-26 log shows it loaded with no mixin errors but stops at the main menu.
- Whether a YUNG structure with `aquifer_override` crashes in a chunk SGI shapes; the treehouse village plans `aquifer_override: solidify`.
- How SGI finds the floor of YUNG pieces, which aren't `SinglePoolElement` (its template reader covers only those; the fallback wasn't traced).
- Whether the carver guard stops Better Caves.
- Its cost under C2ME, measured with Chunky on a fixed square, same seed, twice, as the [chunk generation profile](../../reference/research/2026-11-19-chunkgen-profile.md) recommends.

[^jar]: Installed jar `structure_generation_improver-2.1.0-neoforge-1.21.1.jar`: neoforge.mods.toml, structure_generation_improver.mixins.json, the mixin classes' targets (javap -v), StructureConfigManager and its `Settings.defaults()`, StructureFilter, TerrainShaper, CarverGuard, NaturalHeights, TerrainDump.
[^curseforge]: CurseForge project page for SGI: Foundations!, read 2026-11-26.
[^modrinth]: Modrinth project page for SGI: Foundations!, read 2026-11-26 (server side, singleplayer).
[^structblend]: StructBlend 1.0.5 jar: NoiseBasedChunkGeneratorMixin, `@Inject` at HEAD of `createNoiseChunk`, cancellable (javap -v).
[^yungsapi]: YUNG's API 5.1.9 jar: NoiseChunkMixin's `instanceof EnhancedBeardifierData` check before `yungsapi_setNoiseChunk` (javap -c); EnhancedBeardifierHelper's use of `yungsapi_getNoiseChunk` for aquifer overrides.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs and registry counts.
[^research]: Structure research of 2026-11-24, section 6, the fix list.
