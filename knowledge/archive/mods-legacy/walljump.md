---
type: Mod
title: Wall-Jump TXF
description: Adds wall cling, wall jump, optional double jump and fence jumping.
resource: https://modrinth.com/mod/oUoetxfR
tags: [exploration, game-mechanics, transportation]
mods: { walljump: "1.21.1-1.3.8-neoforge" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T05:23:38Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/walljump-1.21.1-1.3.8-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/wall-jump-txf
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/oUoetxfR
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/walljump.json, ../../../minecraft/config/walljump.json5]
---

# What it adds

- Wall cling: jump towards a wall and hold the wall-jump key (left shift by default).[^page]
- Wall jump: while clinging, hold forward and release shift to jump off the wall. An optional double jump works mid-air.[^page]
- Speed boost while sprinting or flying with elytra, and "steep assist" to step up while airborne and hop over fences.[^page]
- Bundles the config library `configlibtxf` inside its jar.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Bundled in the jar:** "configlibtxf" (plain text); not separate pack mods.[^meta]

# Config

- [walljump.json](../../../minecraft/config/walljump.json) - Movement options (re-clinging, double jump on fall, exhaustion per wall jump and similar).
- [walljump.json5](../../../minecraft/config/walljump.json5) - Newer config file with the same mod name; see the open question.

# Integration points

- None found. The `configlibtxf` jar nested inside it is its own config library, not another pack mod.[^meta]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: game-mechanics, transportation).

# Open questions

- Both walljump.json and walljump.json5 exist in the config folder; which one does the mod read? The .json file is older.

[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
