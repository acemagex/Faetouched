---
type: Mod
title: Lithostitched
description: Worldgen library with new configurability and compatibility enhancements.
resource: https://modrinth.com/mod/XaDC71GB
tags: [library, utility, worldgen]
mods: { lithostitched: "1.8.1" }
integrates: [terrablender]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-24T19:56:07Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/lithostitched-1.8.1-neoforge-21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/lithostitched
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/lithostitched.json]
---

# What it adds

- Library with new configurability and compatibility enhancements for worldgen.[^jar]
- Bundles one nested jar, the apollib library.[^meta]
- Reading the jar: every registered type name (structure types, pool elements, placement conditions, processors, block predicates, worldgen modifiers) is in `dev/worldgen/lithostitched/api/registry/LithostitchedBuiltInRegistries.class`; `node tools/jar.js class` on most single type classes shows few or no strings, so start there (a researcher, 2026-11-24). The structure-side features the pack doesn't use yet are listed in [the structure research](../../reference/research/2026-11-24-structure-generation.md), section 5.[^jar]

# Role in the pack

Required by [Regions Unexplored](/mods/regions_unexplored.md), [Terralith](/mods/terralith.md) and [Underground Rivers](/archive/mods-legacy/underground_rivers.md).[^meta] The pack itself uses it for:

- **Biome injectors** (`minecraft/kubejs/data/faetouched/lithostitched/biome_injector/`): the disabled-biome replacements, retargets, balancer, Twilight biomes and pools of [0012](/decisions/0012-disabling-biomes.md) and [biome distribution](/archive/proposals/biome-distribution.md).
- **Density functions and noise router wraps** for the size field (`faetouched:size_field`).
- **Structures, not yet:** spawn conditions on any structure (`set_structure_spawn_condition` with `grid`, `height_filter`, `in_biome`, `sample_density`), its own jigsaw type, per-piece rules, processors, the `in_structure` block predicate (the planned way to keep Dynamic Trees out of the pack's structures) and the `structure_template` feature are listed in [Structure placement](/world/structures/tools-and-rules.md), "Lithostitched".

# Dependencies

- **Required by:** [Regions Unexplored](/mods/regions_unexplored.md), [Terralith](/mods/terralith.md), [Underground Rivers](/archive/mods-legacy/underground_rivers.md).[^meta]
- **Optional / integrates with:** [TerraBlender](/mods/terrablender.md).[^meta]
- **Bundled in the jar:** apollib.[^meta]

# Config

- [lithostitched.json](../../minecraft/config/lithostitched.json)

# Integration points

- [TerraBlender](/mods/terrablender.md): a compat mixin (`mixin/common/compat/terrablender/NoiseBasedChunkGeneratorMixin`) into the noise chunk generator, so Lithostitched's worldgen changes work alongside TerraBlender's biome regions.[^meta][^jar]

# Test pack

`test`: adds worldgen, no recipe types.

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for lithostitched, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
