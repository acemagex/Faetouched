---
type: Mod
title: KubeJS Diesel Generators
description: KubeJS integration for Create Diesel Generators.
resource: https://modrinth.com/mod/10UMLVgM
tags: [pack-tooling, library, technology, utility]
mods: { dg_js: "1.21.1-1.2.8" }
integrates: [create_heat_js, createdieselgenerators, jei, kubejs, kubejs_create]
testpack: light
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-03T19:13:37Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/dg_js-1.21.1-1.2.8.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/kubejs-diesel-generators
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-01-08_17.49.30-fml.txt
    title: Crash report crash-2026-01-08_17.49.30-fml.txt (not in git)
---

# What it adds

- Adds KubeJS integration for Create: Diesel Generators.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Create](/mods/create.md), [Create Diesel Generators](/mods/createdieselgenerators.md), [KubeJS](/mods/kubejs.md), [KubeJS Create](/mods/kubejs_create.md).[^jar]
- **Optional / integrates with:** [JEI](/mods/jei.md).[^jar]

# Config

No config files.

# Integration points

- [Create Diesel Generators](/mods/createdieselgenerators.md): an extension of it. Ships KubeJS recipe schemas for its basin and bulk fermenting, distillation, hammering and wire cutting recipes, events for fuel types and chunk oil amounts, and mixins into its recipes and JEI categories.[^jar]
- [Just Enough Items (JEI)](/mods/jei.md): an optional dependency with its own JEI plugin for Diesel Generators tool recipe outputs.[^jar][^meta]
- [KubeJS](/mods/kubejs.md): a KubeJS plugin (registered in `kubejs.plugins.txt`) that adds the schemas, events and item builders.[^jar]
- [KubeJS Create](/mods/kubejs_create.md): replaces KubeJS Create's base processing schemas (under the `create` namespace) and builds on its recipe components.[^jar]
- [Create Heat JS](/mods/create_heat_js.md): `DGJSHeatJSCompat` reaches its `HeatManager` by reflection, with `DGJSHeatJSJeiCompat` and eight `*HeatJSMixin` classes, so Diesel Generators recipes can use its heat levels. Both mods ship `data/create/kubejs/recipe_schema/base/processing.json`.[^jar]

# Test pack

`light`: KubeJS plugin with schemas for Create Diesel Generators.

# Open questions

- Which of its recipe schemas the pack's scripts use is not recorded.
- Whether it should also list `create` in `integrates`: its mixins reach into Create's basin and processing recipe classes, but Create is a hard dependency and the mod is an extension of Create Diesel Generators and KubeJS rather than a Create addon, so it is left out.[^jar]
- KubeJS Diesel Generators 1.21.1-1.1.5 required KubeJS Create, which was not installed. Its jar paths point to another Prism instance (Rawr goes the dinosaur xd), so it came from that instance's mod set. Not possible with the current mod list: KubeJS Create is installed.[^crash]

[^jar]: Installed jar `dg_js-1.21.1-1.2.8.jar`: META-INF/neoforge.mods.toml (description, dependencies), classes and data files.
[^modrinth]: Modrinth project summary for `kubejs-diesel-generators`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
[^crash]: `minecraft/crash-reports/crash-2026-01-08_17.49.30-fml.txt`, read 2026-11-03.
