---
type: Mod
title: Paxi
description: Loads global data packs and resource packs from the config folder.
resource: https://modrinth.com/mod/CU0PAyzb
tags: [pack-tooling, management, utility]
mods: { paxi: "1.21.1-NeoForge-5.1.3" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-03T19:13:37Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Paxi-1.21.1-NeoForge-5.1.3.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/paxi
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../../minecraft/config/paxi-neoforge-1_21.toml, ../../../minecraft/config/paxi/]
---

# What it adds

- Automatic data and resource pack loading: drop packs into a folder and Paxi loads them globally.[^modrinth]
- The config folder has datapack and resourcepack load-order files and a datapacks/ folder containing a pack named adeptcraft_machines.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [YUNG's API](/mods/yungsapi.md).[^jar]

# Config

- [paxi-neoforge-1_21.toml](../../../minecraft/config/paxi-neoforge-1_21.toml)
- [paxi/](../../../minecraft/config/paxi/), with datapack_load_order.json, resourcepack_load_order.json, datapacks/ and resourcepacks/

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: management, utility).

# Open questions

- The adeptcraft_machines pack contains a test machine and test recipe. Whether it is a leftover is not recorded.
- latest.log: 1 "Unable to find Paxi repository source when removing duplicates from available packs". Still possible.[^latestlog]

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `paxi`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
