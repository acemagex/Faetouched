---
type: Mod
title: Strut Your Stuff (Struts)
description: A library for strut blocks that span between two positions, with rendering and collision.
resource: https://modrinth.com/mod/sHO3MhQx
tags: [library, decoration]
mods: { struts: "1.3.1" }
integrates: [create]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:56:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/struts-1.3.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/strut-your-stuff
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A library for strut blocks that span between two positions, with polished rendering, collision and interaction systems.[^modrinth]
- The jar description calls it an extracted girder strut library.[^jar]
- One block under its namespace.[^meta]
- A bundled `sablecompanion` mod (plain text, nested inside this jar).[^meta]

# Role in the pack

A library needed by [bits_n_bobs](/mods/bits_n_bobs.md).[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [bits_n_bobs](/mods/bits_n_bobs.md).[^meta]

**Optional / integrates with:** the jar has compat folders for [create](/mods/create.md) and flywheel (bundled in [Create](/mods/create.md), and also in Mechanicals Lib and Ponder for KubeJS).[^meta]

Bundled jar (plain text): sable-companion-common 1.5.0, which declares `sablecompanion`.[^meta]

# Config

No config files.[^meta]

# Integration points

- [Create](/mods/create.md): mixins (`mixin/compat/create`, `StrutTransformCompat` and `StrutWrenchCompat`) hook Create's structure transforms and its wrench for struts.[^meta][^jar]
- A `compat/flywheel` package renders struts through Flywheel, which ships inside Create rather than as a separate mod.[^meta][^jar]
- The bundled `sablecompanion` is for Sable, which is not in the pack.[^meta]

# Test pack

`test`: adds 1 block, no recipe types.

# Open questions

- How the Create and Flywheel compat is used is not tested.

[^jar]: Installed jar struts-1.3.1.jar: its mod metadata (description, authors, license, dependencies), plus its compat code and mixins.
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
