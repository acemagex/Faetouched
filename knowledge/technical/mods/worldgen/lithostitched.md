---
title: Lithostitched
summary: Worldgen library with new configurability and compatibility enhancements.
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/lithostitched.json
---

# Lithostitched

**Mod ID:** `lithostitched` `1.8.1` (`lithostitched-1.8.1-neoforge-21.1.jar`)

## What it adds

- Library with new configurability and compatibility enhancements for worldgen.
- Bundles one nested jar, the apollib library.
- Reading the jar: every registered type name (structure types, pool elements, placement conditions, processors, block predicates, worldgen modifiers) is in `dev/worldgen/lithostitched/api/registry/LithostitchedBuiltInRegistries.class`; `node tools/jar.js class` on most single type classes shows few or no strings, so start there (a researcher, 2026-11-24). The structure-side features the pack doesn't use yet are listed in [the structure research](../../../../reference/research/2026-11-24-structure-generation.md), section 5.

## Role in the pack

Required by [Regions Unexplored](regions_unexplored.md), [Terralith](terralith.md) and [Underground Rivers](../../../archive/mods-legacy/underground_rivers.md). The pack itself uses it for:

- **Biome injectors** (`minecraft/kubejs/data/faetouched/lithostitched/biome_injector/`): the disabled-biome replacements, retargets, balancer, Twilight biomes and pools of [0012](../../../decisions/0012-disabling-biomes.md) and [biome distribution](../../../archive/proposals/biome-distribution.md).
- **Density functions and noise router wraps** for the size field (`faetouched:size_field`).
- **Structures, not yet:** spawn conditions on any structure (`set_structure_spawn_condition` with `grid`, `height_filter`, `in_biome`, `sample_density`), its own jigsaw type, per-piece rules, processors, the `in_structure` block predicate (the planned way to keep Dynamic Trees out of the pack's structures) and the `structure_template` feature are listed in [Structure placement](../../../world/structures/tools-and-rules.md), "Lithostitched".

## Dependencies

- **Required by:** [Regions Unexplored](regions_unexplored.md), [Terralith](terralith.md), [Underground Rivers](../../../archive/mods-legacy/underground_rivers.md).
- **Optional / integrates with:** [TerraBlender](terrablender.md).
- **Bundled in the jar:** apollib.

## Config

- [lithostitched.json](../../../../minecraft/config/lithostitched.json)

## Integration points

- [TerraBlender](terrablender.md): a compat mixin (`mixin/common/compat/terrablender/NoiseBasedChunkGeneratorMixin`) into the noise chunk generator, so Lithostitched's worldgen changes work alongside TerraBlender's biome regions.

## Test pack

`test`: adds worldgen, no recipe types.

## Open questions

- Whether it needs any tuning in this pack is untested.

## Sources

- Installed jar `lithostitched-1.8.1-neoforge-21.1.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/lithostitched.json`.
