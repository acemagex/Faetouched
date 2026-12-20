---
title: Structure Layout Optimizer
summary: "Speeds up vanilla jigsaw layout and the placing of big structure NBT pieces, meant to leave what generates unchanged."
kind: reference
status: active
updated: 2026-12-20
---

# Structure Layout Optimizer

**Mod ID:** `structure_layout_optimizer` `1.0.13` (`structure_layout_optimizer-neoforge-1.0.13.jar`)

## What it adds

By TelepathicGrunt; its summary: optimizes the generation of jigsaw structures and NBT pieces. Every change is a mixin into a vanilla class:

- **Layout assembly** (`JigsawPlacement.addPieces` and `JigsawPlacement$Placer.tryPlacingChildren`): the free-space `VoxelShape` becomes a dummy shape holding a box octree, so a new piece is tested only against nearby pieces; a parent jigsaw facing the boundary or another piece skips rigid children; a leaner jigsaw match-up replaces `JigsawBlock.canAttach`; and pool elements already found not to fit at a spot are skipped when their weight repeats them in the shuffled list.
- **Jigsaw shuffling** (`SinglePoolElement.getShuffledJigsawBlocks`): a faster shuffle that reads `selection_priority` once.
- **Template placement** (`StructureTemplate.placeInWorld`): drops the template's blocks outside the chunk being generated before processors run, unless one of the piece's processors overrides `finalizeProcessing` (in vanilla, trail ruins' capped processor); it keeps one block so the piece isn't dropped from its structure.
- **Output:** the author's aim is that structures look the same, only faster. The one exception is the config option below (off by default); the README adds that the new shuffle might change the order jigsaws are tried, with no evidence found.

## Role in the pack

Installed by the author on 2026-11-24 from the [structure research](../../../../reference/research/2026-11-24-structure-generation.md)'s candidates (rated medium-high), for chunk-generation speed: [Now](../../../now.md) "Next" item 10 records slow generation in new land and how to measure a change (Chunky on a fixed square, same seed, twice).

## Dependencies

- **Requires:** [Resourceful Config](../../../archive/mods-legacy/resourcefulconfig.md).

## Config

- `minecraft/config/structure_layout_optimizer.jsonc` (expected: written by Resourceful Config on the first launch, as `agricraft.jsonc` and `icarus.jsonc` are; not there yet). One option, `deduplicateShuffledTemplatePoolElementList`, default `false`: true removes duplicate entries from the shuffled pool list for more speed, which changes layouts (still valid and seed-stable, but no longer vanilla's).

## Integration points

- None found: it has no code for other mods. What it reaches in this pack, from the jars:
  - **Not vanilla jigsaw structures in worldgen.** Lithostitched 1.8.1's `JigsawStructureMixin` (always applied; no config switch) redirects `JigsawStructure.findGenerationPoint`'s call to `JigsawPlacement.addPieces` into its own `AlternateJigsawGenerator`, which has its own box octree. So this mod's layout mixins never run for vanilla-type jigsaw structures (bastions, ancient cities, trial chambers, and mod structures of that type), nor for Lithostitched's own alternate type.
  - **Not YUNG's structures.** `yungsapi:yung_jigsaw` assembles with its own `JigsawStructureAssembler`, and YUNG's elements extend `StructurePoolElement`, not `SinglePoolElement`, so neither the layout nor the shuffle change reaches them.
  - **Layout changes do reach** whatever calls `JigsawPlacement.addPieces` directly: the jigsaw block's Generate button and `/place jigsaw` (through `generateJigsaw`), [Command Structures](../../../archive/mods-legacy/command_structures.md)' `/spawnstructure`, [Beautify](../../../archive/mods-legacy/beautify.md)'s sky structures and [Supplementaries](../content-and-qol/supplementaries.md)' galleon and road sign structures.
  - **The shuffle reaches** vanilla single pool elements under any assembler (Lithostitched's generator calls `getShuffledJigsawBlocks` too), and **the template-placement filter reaches** every NBT piece placed through `StructureTemplate.placeInWorld`, YUNG's elements included.

## Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (an optimization mod; only modernfix and ferritecore are light).

## Open questions

- Not yet run in game: the last game log (2026-11-23) predates the install. Its speed-up in this pack is unmeasured; given the reach above, the gain is likely mostly from the template-placement filter (inference).
- [Moonlight Lib](../../../archive/mods-legacy/moonlight.md) also injects into `JigsawPlacement$Placer.tryPlacingChildren`, at the same `getShuffledJigsawBlocks` call this mod wraps; mixins of these kinds normally stack, but check the first launch log for mixin errors.
- The template filter assumes processors that skip `finalizeProcessing` don't depend on blocks outside the chunk; a mod processor that draws from one shared random sequence, rather than a per-position random, could place differently (inference, untested).
- No known incompatibilities are listed on the mod page or in the README; 1.0.13's only change fixed a memory leak in the finalize-processor check.

## Sources

- Installed jar `structure_layout_optimizer-neoforge-1.0.13.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
