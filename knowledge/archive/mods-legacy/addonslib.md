---
type: Mod
title: Addons Lib
description: Library that eases registration between mods, in particular Macaw's bridges, roofs and fences.
resource: https://modrinth.com/mod/cl5ec0Qm
tags: [library]
mods: { addonslib: "1.21.1-1.14" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:53:23Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/addonslib-neoforge-1.21.1-1.14.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/addonslib
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/addonslib-common.toml]
---

# What it adds

- A library to facilitate registration between mods, in particular Macaw's bridges, roofs, fences and similar.[^jar][^modrinth]
- Ships data under the addonslib and neoforge namespaces.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Config

- [addonslib-common.toml](../../../minecraft/config/addonslib-common.toml) - AddonsLib's common settings.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library).

# Open questions

- No enabled pack mod declares it as a dependency; which mods actually use it (for example the Macaw's family) is unconfirmed.

[^jar]: Installed jar addonslib-neoforge-1.21.1-1.14.jar, mod metadata.
[^modrinth]: Modrinth project summary for addonslib, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
