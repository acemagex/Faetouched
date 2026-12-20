---
type: Mod
title: Create Heat JS
description: KubeJS API for custom Create heat levels and heat sources, so basin recipes can require a named heat tier.
resource: https://www.curseforge.com/projects/1034948
tags: [pack-tooling]
mods: { create_heat_js: "1.21.1-0.0.6" }
integrates: [create, jei, kubejs, kubejs_create]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-28T23:19:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/create_heat_js-1.21.1-0.0.6.jar
    title: Installed jar, META-INF/neoforge.mods.toml, mixin config and classes (com/xiaohunao/create_heat_js), read with javap on 2026-10-28
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Named heat levels for Create's basin, each with the blocks, block states, block tags, fluids or functions that supply it and the lower levels it satisfies, defined from KubeJS startup scripts.[^jar]
- A recipe function, `.heatLevel('name')`, on Create processing recipes written in KubeJS.[^jar]
- It registers no items or blocks and does nothing without scripts.[^jar]

# Role in the pack

Added on 2026-10-28 for heat tiers by stage ([materials](/systems/materials.md)): different heat sources open at different stages, which answers "heat before the Nether" without a Blaze Burner. Not used by any script yet. Its API: [Create Heat JS API](/apis/create-heat-js.md).

# Dependencies

- **Requires:** [Create](/mods/create.md), [KubeJS](/mods/kubejs.md), [KubeJS Create](/mods/kubejs_create.md).[^meta]
- **Optional / integrates with:** [JEI](/mods/jei.md).[^jar]

# Config

No config files.

# Integration points

- [Create](/mods/create.md): mixins into Create's `BasinRecipe`, `HeatCondition` and `BlazeBurnerBlock$HeatLevel` add the custom heat levels to basin processing.[^jar]
- [KubeJS](/mods/kubejs.md): a KubeJS plugin (`HeatJSKubeJSPlugin`, registered in `kubejs.plugins.txt`) adds the startup event and the recipe function.[^jar]
- [KubeJS Create](/mods/kubejs_create.md): replaces its base processing schema, `data/create/kubejs/recipe_schema/base/processing.json`; [KubeJS Diesel Generators](/mods/dg_js.md) ships a third copy at the same path.[^jar]
- [JEI](/mods/jei.md): `BasinRecipeCategoryMixin` and related mixins change Create's JEI basin, mixing and packing categories to show heat levels; it adds no category of its own.[^jar]

# Test pack

`light`: a scripting plugin with no content of its own.

# Open questions

- Which of the three `processing.json` schemas wins at load? KubeJS Create's has no `heatLevel`; Diesel Generators' has its own `heatLevel` function. Check when the first heat tier is scripted.
- Do the changed JEI basin categories show heat levels in EMI too?

[^jar]: The installed jar, read 2026-10-28.
[^meta]: `reference/mod-meta.json`: dependencies.
