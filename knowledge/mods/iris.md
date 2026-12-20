---
type: Mod
title: Iris
description: A shader pack loader compatible with most OptiFine shader packs.
resource: https://modrinth.com/mod/YL57xq9U
tags: [visuals-audio, decoration, optimization]
mods: { iris: "1.8.14-beta.1+mc1.21.1" }
integrates: [sodium]
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/iris-neoforge-1.8.14-beta.1+mc1.21.1.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/iris
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../minecraft/crash-reports/crash-2026-01-03_16.07.53-client.txt
    title: Crash report crash-2026-01-03_16.07.53-client.txt (not in git)
files: [../../minecraft/config/iris.properties, ../../minecraft/config/iris-excluded.json]
---

# What it adds

- A modern shaders mod intended to be compatible with existing OptiFine shader packs.[^jar]
- Bundles pieces of the Fabric API plus glsl-transformer and jcpp as nested jars.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [sodium](/mods/sodium.md)[^meta]
- **Bundled in the jar (plain text):** fabric_api_base, fabric_block_view_api_v2, fabric_renderer_api_v1, fabric_rendering_data_attachment_v1, glsl-transformer, jcpp[^meta]

# Config

- [iris.properties](../../minecraft/config/iris.properties)
- [iris-excluded.json](../../minecraft/config/iris-excluded.json)

Only the file names were checked, not their contents.

# Integration points

- [Sodium](/mods/sodium.md): a `compat/sodium` package with about 20 mixins into Sodium's renderer and an `IrisConfig` class for Sodium's config.[^meta][^jar]
- Also has compat for Distant Horizons, which is not enabled in the pack, and compat mixins for Immersive Engineering, Mekanism, Just Dire Things and Cable Facades, which are not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: decoration, optimization).

# Open questions

- A shader pack is installed (`minecraft/shaderpacks/ComplementaryReimagined_r5.6.1.zip`, not in git). Shaders ship off: the committed `iris.properties` has `enableShaders=false` with Complementary selected, and the tester pack ships that file (`preserve`) but no `shaderpacks` folder, so testers get no shader pack (`tools/testpack.json`). Whether a release ships Complementary on stays the author's call.
- Rendering a block entity (Amendments' wall lantern renderer, through Moonlight) crashed because the Iris Flywheel compat mod's mixin (irisflw, `MixinMeshEmitter`) found no `bufferBuilder` field in Flywheel's `MeshEmitter`. Not possible with the current mod list: irisflw is not installed.[^crash]

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
[^crash]: `minecraft/crash-reports/crash-2026-01-03_16.07.53-client.txt`, read 2026-11-03.
