---
type: Mod
title: Structure Layout Optimizer
description: Speeds up vanilla jigsaw layout and the placing of big structure NBT pieces, meant to leave what generates unchanged.
resource: https://modrinth.com/mod/ayPU0OHc
tags: [performance, optimization]
mods: { structure_layout_optimizer: "1.0.13" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/structure_layout_optimizer-neoforge-1.0.13.jar
    title: Installed jar, META-INF/neoforge.mods.toml, structure_layout_optimizer.mixins.json, the mixin classes (javap -v), SloConfig and the language file
  - id: source
    resource: https://github.com/TelepathicGrunt/StructureLayoutOptimizer/tree/1.21.1
    title: Source on the 1.21.1 branch (gradle.properties mod_version 1.0.13), README, CHANGELOG, the mixins, GeneralUtils and StructureTemplateOptimizer, read 2026-11-24
  - id: lithostitched
    resource: ../../minecraft/mods/lithostitched-1.8.1-neoforge-21.1.jar
    title: Lithostitched 1.8.1, lithostitched.mixins.json, JigsawStructureMixin (javap -v) and AlternateJigsawGenerator
  - id: yungsapi
    resource: ../../minecraft/mods/YungsApi-1.21.1-NeoForge-5.1.9.jar
    title: YUNG's API 5.1.9, JigsawStructureAssembler, YungJigsawPoolElement and YungJigsawSinglePoolElement
  - id: moonlight
    resource: ../../minecraft/mods/moonlight-1.21.1-3.8.5-neoforge.jar
    title: Moonlight Lib 3.7.2, JigsawPlacementMixin (javap -v)
  - id: callers
    resource: ../../tools/jar.js
    title: "node tools/jar.js grep --all for JigsawPlacement over every jar (284 jars, 0 skipped), 2026-11-24: direct callers in Beautify, Supplementaries and Command Structures"
  - id: modrinth
    resource: https://modrinth.com/mod/structure-layout-optimizer
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: modrinth-page
    resource: https://api.modrinth.com/v2/project/ayPU0OHc
    title: Modrinth project page body, read 2026-11-24
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: research
    resource: ../../reference/research/2026-11-24-structure-generation.md
    title: Structures without jank (research, 2026-11-24), section 5 "Candidates"
---

# What it adds

By TelepathicGrunt; its summary: optimizes the generation of jigsaw structures and NBT pieces.[^jar][^modrinth] Every change is a mixin into a vanilla class:[^jar][^source]

- **Layout assembly** (`JigsawPlacement.addPieces` and `JigsawPlacement$Placer.tryPlacingChildren`): the free-space `VoxelShape` becomes a dummy shape holding a box octree, so a new piece is tested only against nearby pieces; a parent jigsaw facing the boundary or another piece skips rigid children; a leaner jigsaw match-up replaces `JigsawBlock.canAttach`; and pool elements already found not to fit at a spot are skipped when their weight repeats them in the shuffled list.
- **Jigsaw shuffling** (`SinglePoolElement.getShuffledJigsawBlocks`): a faster shuffle that reads `selection_priority` once.
- **Template placement** (`StructureTemplate.placeInWorld`): drops the template's blocks outside the chunk being generated before processors run, unless one of the piece's processors overrides `finalizeProcessing` (in vanilla, trail ruins' capped processor); it keeps one block so the piece isn't dropped from its structure.
- **Output:** the author's aim is that structures look the same, only faster. The one exception is the config option below (off by default); the README adds that the new shuffle might change the order jigsaws are tried, with no evidence found.[^source][^modrinth-page]

# Role in the pack

Installed by the author on 2026-11-24 from the [structure research](../../reference/research/2026-11-24-structure-generation.md)'s candidates (rated medium-high),[^research] for chunk-generation speed: [Now](/now.md) "Next" item 10 records slow generation in new land and how to measure a change (Chunky on a fixed square, same seed, twice).

# Dependencies

- **Requires:** [Resourceful Config](/archive/mods-legacy/resourcefulconfig.md).[^jar][^meta]

# Config

- `minecraft/config/structure_layout_optimizer.jsonc` (expected: written by Resourceful Config on the first launch, as `agricraft.jsonc` and `icarus.jsonc` are; not there yet). One option, `deduplicateShuffledTemplatePoolElementList`, default `false`: true removes duplicate entries from the shuffled pool list for more speed, which changes layouts (still valid and seed-stable, but no longer vanilla's).[^jar][^source]

# Integration points

- None found: it has no code for other mods. What it reaches in this pack, from the jars:[^jar][^lithostitched][^yungsapi][^callers]
  - **Not vanilla jigsaw structures in worldgen.** Lithostitched 1.8.1's `JigsawStructureMixin` (always applied; no config switch) redirects `JigsawStructure.findGenerationPoint`'s call to `JigsawPlacement.addPieces` into its own `AlternateJigsawGenerator`, which has its own box octree. So this mod's layout mixins never run for vanilla-type jigsaw structures (bastions, ancient cities, trial chambers, and mod structures of that type), nor for Lithostitched's own alternate type.
  - **Not YUNG's structures.** `yungsapi:yung_jigsaw` assembles with its own `JigsawStructureAssembler`, and YUNG's elements extend `StructurePoolElement`, not `SinglePoolElement`, so neither the layout nor the shuffle change reaches them.
  - **Layout changes do reach** whatever calls `JigsawPlacement.addPieces` directly: the jigsaw block's Generate button and `/place jigsaw` (through `generateJigsaw`), [Command Structures](/archive/mods-legacy/command_structures.md)' `/spawnstructure`, [Beautify](/archive/mods-legacy/beautify.md)'s sky structures and [Supplementaries](/mods/supplementaries.md)' galleon and road sign structures.
  - **The shuffle reaches** vanilla single pool elements under any assembler (Lithostitched's generator calls `getShuffledJigsawBlocks` too), and **the template-placement filter reaches** every NBT piece placed through `StructureTemplate.placeInWorld`, YUNG's elements included.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (an optimization mod; only modernfix and ferritecore are light).

# Open questions

- Not yet run in game: the last game log (2026-11-23) predates the install. Its speed-up in this pack is unmeasured; given the reach above, the gain is likely mostly from the template-placement filter (inference).
- [Moonlight Lib](/archive/mods-legacy/moonlight.md) also injects into `JigsawPlacement$Placer.tryPlacingChildren`, at the same `getShuffledJigsawBlocks` call this mod wraps; mixins of these kinds normally stack, but check the first launch log for mixin errors.[^moonlight]
- The template filter assumes processors that skip `finalizeProcessing` don't depend on blocks outside the chunk; a mod processor that draws from one shared random sequence, rather than a per-position random, could place differently (inference, untested).
- No known incompatibilities are listed on the mod page or in the README; 1.0.13's only change fixed a memory leak in the finalize-processor check.[^source]

[^jar]: Installed jar `structure_layout_optimizer-neoforge-1.0.13.jar`: neoforge.mods.toml (author, Resourceful Config dependency), structure_layout_optimizer.mixins.json, the mixins' targets and injection points (javap -v), SloConfig (Resourceful Config `@Config("structure_layout_optimizer")`, the one entry, default false).
[^source]: StructureLayoutOptimizer source, branch 1.21.1 (version 1.0.13): README, CHANGELOG, mixins, GeneralUtils.shuffleAndPrioritize, StructureTemplateOptimizer.
[^lithostitched]: Lithostitched 1.8.1 jar: lithostitched.mixins.json (no mixin plugin), JigsawStructureMixin's `@Redirect` of `JigsawPlacement.addPieces` in `findGenerationPoint`, AlternateJigsawGenerator's calls (no call back into JigsawPlacement).
[^yungsapi]: YUNG's API 5.1.9 jar: YungJigsawStructure assembles through YungJigsawManager, JigsawManager and JigsawStructureAssembler, and no YUNG class references vanilla JigsawPlacement; YungJigsawSinglePoolElement extends YungJigsawPoolElement extends StructurePoolElement, and its `place` calls `StructureTemplate.placeInWorld`.
[^moonlight]: Moonlight Lib 3.7.2 jar: JigsawPlacementMixin, an `@Inject` into `JigsawPlacement$Placer.tryPlacingChildren` at `StructurePoolElement.getShuffledJigsawBlocks`.
[^callers]: `node tools/jar.js grep --all` for `levelgen/structure/pools/JigsawPlacement` over every mod jar, 2026-11-24: direct `addPieces` calls in Beautify (SkyStructures), Supplementaries (GalleonStructure, RoadSignStructure) and Command Structures; mixins in Huge Structure Blocks, Lithostitched, Moonlight Lib and this mod.
[^modrinth]: Modrinth project summary for structure-layout-optimizer, as stored in reference/mod-meta.json.
[^modrinth-page]: Modrinth project page body for structure-layout-optimizer, read 2026-11-24.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs and registry counts.
[^research]: Structure research of 2026-11-24, section 5, "Candidates" table.
