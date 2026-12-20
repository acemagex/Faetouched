---
type: Mod
title: YUNG's Better Nether Fortresses
description: Replaces vanilla Nether fortresses with redesigned ones.
resource: https://modrinth.com/mod/Z2mXHnxP
tags: [worldgen, adventure, decoration]
mods: { betterfortresses: "1.21.1-NeoForge-3.1.5" }
integrates: [create]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-24T20:53:33Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/YungsBetterNetherFortresses-1.21.1-NeoForge-3.1.5.jar
    title: Installed jar, META-INF/neoforge.mods.toml; StructureProcessorTypeModule, the pillar processor class and processor_list/main.json (read 2026-11-24)
  - id: research
    resource: ../../../reference/research/2026-11-24-structure-generation.md
    title: Structures without jank, research report, 2026-11-24 (section 5, the pillar processor)
  - id: modrinth
    resource: https://modrinth.com/mod/yungs-better-nether-fortresses
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/betterfortresses/neoforge-1_21/itemframes.json, ../../../minecraft/config/betterfortresses-neoforge-1_21.toml]
---

# What it adds

- Redesigns Minecraft's Nether fortresses.[^jar][^modrinth]

# Role in the pack

Its fortresses replace the vanilla ones. It also serves the pack's own structures in two ways:

- **A working example** of YUNG's engine at scale: `fortress.json` is `yungsapi:yung_jigsaw` at depth 46 with 169 pieces in 15 pools, and `tools/test-structure-dev.js` reads one of its pieces as a real jigsaw test case ([custom structures](/proposals/custom-structures.md)).[^jar]
- **The pillar processor**, `betterfortresses:pillar_processor` (fields `target_block`, `target_block_output`, `pillar_states`, `direction`, `pillar_length`): it swaps a marker block, then writes pillar blocks straight down through air and fluid to the first other block, in the current chunk only, so any pack structure can grow legs or stilts to the ground without Java. Its loop never reads `direction` or `pillar_length` and no depth cap was seen, so a leg can run down a cave; a structure that uses it depends on this mod. See [Structure placement](/apis/structure-placement.md), "Foundations".[^jar][^research]

# Dependencies

**Requires:** [yungsapi](/mods/yungsapi.md).

# Config

- [minecraft/config/betterfortresses/neoforge-1_21/itemframes.json](../../../minecraft/config/betterfortresses/neoforge-1_21/itemframes.json): item frame settings (by name)
- [minecraft/config/betterfortresses-neoforge-1_21.toml](../../../minecraft/config/betterfortresses-neoforge-1_21.toml): the mod's settings
- Each config folder also holds README.txt files shipped by the mod.

# Integration points

- [Create](/mods/create.md): when Create is loaded, the fortress start pool and the battle bridge pool add Create-themed pieces (the `mod_integration` keep and bridge gate templates), gated by YUNG's API `mod_loaded` conditions.[^meta][^jar]
- Also has compat for More Villagers (a structure tag for its explorer maps), which is not in the pack.[^meta][^jar]

# Test pack

`test`: adds worldgen, no recipe types.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `YungsBetterNetherFortresses-1.21.1-NeoForge-3.1.5.jar`: mod metadata and data files (template pools, `worldgen/structure/fortress.json`, `processor_list/main.json`), and `StructureProcessorTypeModule` and the pillar processor class read with `node tools/jar.js class`.
[^research]: [Structures without jank](../../../reference/research/2026-11-24-structure-generation.md), section 5, checked against the jar by a reviewer (2026-11-24).
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
