---
type: Mod
title: YUNG's API
description: Shared library for YUNG's worldgen and structure mods.
resource: https://modrinth.com/mod/Ua7DFN59
tags: [library, worldgen]
mods: { yungsapi: "1.21.1-NeoForge-5.1.9" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-24T20:53:33Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/YungsApi-1.21.1-NeoForge-5.1.9.jar
    title: Installed jar, META-INF/neoforge.mods.toml; YungJigsawStructure, YungJigsawPoolElement, CustomAdaptation, EnhancedBeardifierHelper, StructureConditionType and the structure tags (read 2026-11-23 and 2026-11-24)
  - id: research
    resource: ../../reference/research/2026-11-24-structure-generation.md
    title: Structures without jank, research report, 2026-11-24 (section 5, YUNG's API)
  - id: modrinth
    resource: https://modrinth.com/mod/yungs-api
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- An API library for YUNG's Minecraft mods.[^jar][^modrinth]
- Data under its own namespace; no registry entries.[^meta]

# Role in the pack

A library needed by [bettercaves](/archive/mods-legacy/bettercaves.md), [betterendisland](/archive/mods-legacy/betterendisland.md), [betterfortresses](/archive/mods-legacy/betterfortresses.md), [paxi](/archive/mods-legacy/paxi.md), [yungsbridges](/archive/mods-legacy/yungsbridges.md) and [yungscavebiomes](/archive/mods-legacy/yungscavebiomes.md).[^meta]

It is also the engine of the pack's own jigsaw structures (`yungsapi:yung_jigsaw`, written by `tools/structure-dev.js wire`; [Structure Dev](/playbooks/structure-dev.md)). What the pack uses or can use, all detailed in [Structure placement](/world/structures/tools-and-rules.md), "YUNG's API":[^jar][^research]

- `enhanced_terrain_adaptation` instead of vanilla's (never both): `yungsapi:none`, `carved_top_no_beard_small` and `_large`, or `yungsapi:custom` (`kernel_size`, `kernel_distance`, `top`, `bottom`, optional `bottom_offset`, `padding`, `aquifer_override` with `yungsapi:solidify`), on the structure or per piece. Undocumented online; everything is from the bytecode.
- Piece rules (`max_count`, depth limits, `is_priority`, `ignore_bounds`, `deadend_pool`, conditions such as `altitude`, `biome`, `piece_in_range`) and `enhanced_random_spread` placement with an exclusion zone.
- Structure tags that cancel vanilla vines, magma, basalt columns and deltas inside tagged structures (`yungsapi:remove_vines_feature_in` and three more); none for trees.
- No processors of its own: legs come from [Better Nether Fortresses](/archive/mods-legacy/betterfortresses.md)' pillar processor.

# Dependencies

**Required by:** [bettercaves](/archive/mods-legacy/bettercaves.md), [betterendisland](/archive/mods-legacy/betterendisland.md), [betterfortresses](/archive/mods-legacy/betterfortresses.md), [paxi](/archive/mods-legacy/paxi.md), [yungsbridges](/archive/mods-legacy/yungsbridges.md), [yungscavebiomes](/archive/mods-legacy/yungscavebiomes.md).[^meta]

# Config

No config files named after it.[^meta]

# Integration points

- None found.

# Test pack

`test`: required by [YUNG's Better Caves](/archive/mods-legacy/bettercaves.md), which is in the test pack.

# Open questions

- Whether its data namespace carries shared structure settings the pack relies on is not checked.
- Whether a vanilla `terrain_adaptation` on a structure and a YUNG adaptation on one of its pieces add up is unconfirmed (the codec refuses both on the structure itself).

[^jar]: Installed jar YungsApi-1.21.1-NeoForge-5.1.9.jar: its mod metadata (description, authors, license, dependencies), and the structure classes named in the source title, read with `node tools/jar.js class`.
[^research]: [Structures without jank](../../reference/research/2026-11-24-structure-generation.md), section 5, checked against the jar by a reviewer (2026-11-24).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
