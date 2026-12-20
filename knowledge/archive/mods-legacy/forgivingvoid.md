---
type: Mod
title: Forgiving Void
description: Players who fall into the void are brought back to safety instead of dying.
resource: https://modrinth.com/mod/1vkzEZjE
tags: [exploration, adventure, game-mechanics, magic]
mods: { forgivingvoid: "21.1.7" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T05:01:13Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/forgivingvoid-neoforge-1.21.1-21.1.7.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/forgiving-void
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/forgivingvoid-common.toml]
---

# What it adds

- Falling into the void teleports you back on top rather than killing you.[^jar][^modrinth]
- Registers no items or blocks.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Balm](/mods/balm.md)[^meta]

# Config

- [minecraft/config/forgivingvoid-common.toml](../../../minecraft/config/forgivingvoid-common.toml): common settings

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: adventure, game-mechanics, magic).

# Open questions

- Nothing about this mod has been playtested; check in game what it does beyond the summary.

[^jar]: Installed jar metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
