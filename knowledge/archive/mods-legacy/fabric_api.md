---
type: Mod
title: Forgified Fabric API
description: Fabric API implemented on top of NeoForge, with key hooks and intercompatibility features.
resource: https://modrinth.com/mod/Aqlf1Shp
tags: [library]
mods: { fabric_api: "0.116.15+2.3.6+1.21.1", forgified_fabric_api: "0.116.15+2.3.6+1.21.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-03T19:13:37Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/forgified-fabric-api
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-10-26_18.16.58-fml.txt
    title: Crash report crash-2026-10-26_18.16.58-fml.txt (not in git)
files: [../../../minecraft/config/fabric/indigo-renderer.properties]
---

# What it adds

- Implements the Fabric API on NeoForge, providing key hooks and intercompatibility features.[^modrinth][^jar]
- Bundles 44 mod IDs for the individual Fabric API modules, such as the lifecycle events, networking, rendering and registry sync APIs, in 45 nested jars.[^meta]
- Its bundled Indigo renderer has a config file, `fabric/indigo-renderer.properties` (found in the config folder; not matched by name in the metadata).

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Do a Barrel Roll](/mods/do_a_barrel_roll.md), [Surveyor Map Framework](/mods/surveyor.md) and [Terrastorage](/mods/terrastorage.md).[^meta]

# Dependencies

- **Required by:** [Do a Barrel Roll](/mods/do_a_barrel_roll.md), [Surveyor Map Framework](/mods/surveyor.md), [Terrastorage](/mods/terrastorage.md).[^meta]
- **Bundled in the jar (not separate mods):** the Fabric API modules and the forgified Fabric loader, as 45 nested jars.[^meta]

# Config

- [indigo-renderer.properties](../../../minecraft/config/fabric/indigo-renderer.properties)

# Integration points

- None found. It is a library: the bundled Fabric API modules are its own, not integrations.[^meta]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library).

# Open questions

- The bundled module IDs aren't pinned in this concept, because the mod list gives no separate versions for them.
- Forgified Fabric API 0.116.15's 40 nested modules required NeoForge 21.1.262 or later; 21.1.256 was installed. Not possible with the current mod list: the pack runs NeoForge 21.1.265.[^crash]

[^jar]: Installed jar forgified-fabric-api-0.116.15+2.3.6+1.21.1.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for forgified-fabric-api, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
[^crash]: `minecraft/crash-reports/crash-2026-10-26_18.16.58-fml.txt`, read 2026-11-03.
