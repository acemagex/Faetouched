---
title: Iris
summary: A shader pack loader compatible with most OptiFine shader packs.
kind: reference
status: active
updated: 2026-12-28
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
- Also has compat for Distant Horizons, which is switched off ([what was found](../../../../reference/research/2026-12-25-distant-horizons.md); with [a fix of ours](../../../../fixes/docs/far-land-shaders.md) for Chunks Fade In beside it), and compat mixins for Immersive Engineering, Mekanism, Just Dire Things and Cable Facades, which are not in the pack.
- **Iris Flywheel compat (`irisflw`, not in the pack)** would draw Create's parts fast with shaders on. It crashed here in January 2026 (its `MixinMeshEmitter` found no `bufferBuilder`); a newer build is untried.
- **Small players:** Iris tells every shader that the picture begins 0.05 blocks from the eyes. Faetouched Fixes gives the distance of the moment ([why](../../../../fixes/docs/small-players.md)).

## Known fault: marks on flat items vanish with shaders on

Iris 1.8.14-beta.1 makes an entity's vertex 54 bytes long. The game sorts see-through faces by their middle (`MeshData.unpackQuadCentroids`) and counts in whole floats of 4 bytes, so it reads wrong places, and the layers of a flat item are drawn in any order: a mark that lies on another layer can vanish, depending on the angle. This is worked out from both sides' code and fits pictures of Haft and Helm's tools; it was not measured in a run. Any flat item of several layers may be touched.

Iris' newest source, for a much later Minecraft, has a vertex of 56 bytes, which would mend it. Its branch for 1.21.1 still has 54, and the pack's build is the newest for 1.21.1 (looked up 2026-12-24), so no mended one is on its way. Our own items avoid it by drawing each pixel in one layer only ([Haft and Helm: mending](../../../../suite/haftandhelm/docs/mending.md)).

## Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: decoration, optimization).

## Open questions

- A shader pack is installed (`minecraft/shaderpacks/ComplementaryReimagined_r5.6.1.zip`, not in git). Testers start without shaders: the tester pack ships `iris.properties` (`preserve`), which names Complementary and has `enableShaders=true`, but no `shaderpacks` folder (`tools/testpack.json`). Whoever adds that shader pack by hand has it on at once. Whether a release ships Complementary on stays the author's call.

## Sources

- Installed jar `iris-neoforge-1.8.14-beta.1+mc1.21.1.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/iris.properties`, `minecraft/config/iris-excluded.json`.
