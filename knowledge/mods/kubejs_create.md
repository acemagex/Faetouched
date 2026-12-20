---
type: Mod
title: KubeJS Create
description: The KubeJS integration for Create.
resource: https://modrinth.com/mod/T38eAZQC
tags: [pack-tooling, utility]
mods: { kubejs_create: "2101.3.1-build.18" }
integrates: [create, kubejs]
testpack: light
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/kubejs-create-neoforge-2101.3.1-build.18.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/kubejs-create
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A KubeJS integration for Create.[^jar]

# Role in the pack

Covered by the [KubeJS](/mods/kubejs.md) concept, which describes the pack's scripting. It needs [Create](/mods/create.md) and KubeJS.

# Dependencies

- **Requires:** [Create](/mods/create.md), [KubeJS](/mods/kubejs.md).[^jar]
- **Required by:** [Create Heat JS](/archive/mods-legacy/create_heat_js.md), [KubeJS Diesel Generators](/archive/mods-legacy/dg_js.md).[^meta]

# Config

No config files.

# Integration points

- [KubeJS](/mods/kubejs.md): a KubeJS add-on; it plugs Create support into KubeJS scripts.[^jar]
- [Create](/mods/create.md): KubeJS recipe schemas under Create's namespace (`data/create/kubejs/recipe_schema/`), so scripts can write Create recipes: compacting, conversion, crushing, cutting, deploying, emptying, filling, haunting, item application, mechanical crafting, milling, mixing, pressing, sandpaper polishing, sequenced assembly and splashing, plus a basin schema.[^meta][^jar]

# Test pack

`light`: KubeJS plugin with schemas for Create's recipe types.

# Open questions

- The schema files are named after Create's recipe types; each schema's full field list has not been read. [KubeJS hooks](/apis/kubejs-hooks.md) records the schema functions (2026-11-18: `heated`, `superheated`, `keepHeldItem`; sequenced assembly loops, default 5), and the pack's scripts use the compacting, pressing, cutting and crushing schemas.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `kubejs-create`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
