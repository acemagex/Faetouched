---
type: Mod
title: LambDynamicLights
description: Adds dynamic lighting so held and dropped light sources illuminate their surroundings.
resource: https://modrinth.com/mod/yBW8D80W
tags: [visuals-audio, adventure, decoration, utility]
mods: { lambdynlights: "4.8.12+1.21.1" }
integrates: [curios, sodium]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/lambdynamiclights-4.8.11+1.21.1.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/lambdynamiclights
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/lambdynlights.toml]
---

# What it adds

- Adds dynamic lights to Minecraft, billed as the most feature-complete and optimized dynamic lighting mod.[^modrinth]
- Bundles its runtime as a nested jar (lambdynlights_runtime).[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Bundled in the jar (plain text):** lambdynlights_runtime[^meta]

# Config

- [lambdynlights.toml](../../../minecraft/config/lambdynlights.toml)

Only the file names were checked, not their contents.

# Integration points

The compat code sits in the bundled runtime jar (`lambdynlights_runtime`, package `dev/lambdaurora/lambdynlights/compat/`), which is part of this mod.[^jar]

- [Curios API](/mods/curios.md): light-emitting items worn in Curios slots give their wearer dynamic light.[^jar]
- [Sodium](/mods/sodium.md): registers as a Sodium config-API user and mixes into Sodium's options screen, so its settings appear there.[^jar]
- Also has compat for Accessories and Trinkets, which are not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: adventure, decoration, utility).

# Open questions

- Test performance with shaders on, once a shader pack is picked.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
