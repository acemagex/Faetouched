---
title: Iris
summary: A shader pack loader compatible with most OptiFine shader packs.
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/iris.properties
  - minecraft/config/iris-excluded.json
---

# Iris

**Mod ID:** `iris` `1.8.14-beta.1+mc1.21.1` (`iris-neoforge-1.8.14-beta.1+mc1.21.1.jar`)

## What it adds

- A modern shaders mod intended to be compatible with existing OptiFine shader packs.
- Bundles pieces of the Fabric API plus glsl-transformer and jcpp as nested jars.

## Role in the pack

No pack-specific role decided yet.

## Dependencies

- **Optional / integrates with:** [sodium](sodium.md)
- **Bundled in the jar (plain text):** fabric_api_base, fabric_block_view_api_v2, fabric_renderer_api_v1, fabric_rendering_data_attachment_v1, glsl-transformer, jcpp

## Config

- [iris.properties](../../../../minecraft/config/iris.properties)
- [iris-excluded.json](../../../../minecraft/config/iris-excluded.json)

Only the file names were checked, not their contents.

## Integration points

- [Sodium](sodium.md): a `compat/sodium` package with about 20 mixins into Sodium's renderer and an `IrisConfig` class for Sodium's config.
- Also has compat for Distant Horizons, which is on trial ([what was found](../../../../reference/research/2026-12-25-distant-horizons.md); with [a fix of ours](../../../../fixes/docs/far-land-shaders.md) for Chunks Fade In beside it), and compat mixins for Immersive Engineering, Mekanism, Just Dire Things and Cable Facades, which are not in the pack.

## Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: decoration, optimization).

## Open questions

- A shader pack is installed (`minecraft/shaderpacks/ComplementaryReimagined_r5.6.1.zip`, not in git). Shaders ship off: the committed `iris.properties` has `enableShaders=false` with Complementary selected, and the tester pack ships that file (`preserve`) but no `shaderpacks` folder, so testers get no shader pack (`tools/testpack.json`). Whether a release ships Complementary on stays the author's call.

## Sources

- Installed jar `iris-neoforge-1.8.14-beta.1+mc1.21.1.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/iris.properties`, `minecraft/config/iris-excluded.json`.
