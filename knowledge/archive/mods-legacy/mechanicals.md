---
type: Mod
title: Mechanicals Lib
description: Utility library for modding, mainly but not limited to Create addons.
resource: https://modrinth.com/mod/ProvjTA7
tags: [library]
mods: { mechanicals: "1.1.6" }
integrates: [create, jade, jei, kubejs]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:15:38Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/mechanicals-1.21.1-1.1.6.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/mechanicals-lib
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Utility library for modding, mainly but not limited to Create addons.[^jar]
- Bundles Flywheel and Ponder, plus Registrate, as nested jars.[^meta]
- Registers one item.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Create Mechanical Extruder](/mods/create_mechanical_extruder.md).[^meta]

# Dependencies

- **Required by:** [Create Mechanical Extruder](/mods/create_mechanical_extruder.md).[^meta]
- **Optional / integrates with:** [JEI](/mods/jei.md), [KubeJS](/mods/kubejs.md), [Jade](/mods/jade.md).[^meta]
- **Bundled in the jar:** flywheel and ponder, plus Registrate.[^meta]

# Config

No config files found under `minecraft/config/` for this mod.

# Integration points

- [Create](/mods/create.md): its one item, a rare package, is in the `create:packages` item tag, so it counts as a Create package.[^jar]
- [Jade](/mods/jade.md): a `compat/jade` folder with a progress component provider for machine tooltips.[^meta][^jar]
- [KubeJS](/mods/kubejs.md): a KubeJS plugin (`MechanicalsJsPlugin`, listed in `kubejs.plugins.txt`) with recipe components and builders for the addons built on it.[^meta][^jar]
- [JEI](/mods/jei.md): `compat/jei` holds a JEI recipe category (`MechanicalJeiCategory`, built on JEI's `IRecipeCategory`) and a Create-style category builder and renderers.[^jar]

# Test pack

`light`: KubeJS plugin; library for the Mechanical Extruder.

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar mechanicals-1.21.1-1.1.6.jar: mod metadata, as summarised in reference/mod-meta.json, plus its compat code and data files.
[^modrinth]: Modrinth project summary for mechanicals-lib, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
