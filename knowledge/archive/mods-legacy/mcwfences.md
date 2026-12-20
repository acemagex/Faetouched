---
type: Mod
title: Macaw's Fences and Walls
description: Adds vanilla-styled fences, walls and gates in many materials.
resource: https://modrinth.com/mod/GmwLse2I
tags: [building, decoration]
mods: { mcwfences: "1.2.1" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:59:16Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/mcw-mcwfences-1.2.1-mc1.21.1neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/macaws-fences-and-walls
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- New vanilla-styled fences, walls and gates.[^modrinth]
- About 180 items and 180 blocks are registered.[^meta]
- Also ships a block tag under the `diagonalfences` namespace: compat data for the Diagonal Fences mod, not a feature of its own (see Integration points).[^jar]

# Role in the pack

No pack-specific role decided yet.

# Config

No config files.

# Integration points

- Also has compat for Diagonal Fences, which is not in the pack: a `non_diagonal_fences` block tag listing its grass-topped walls.[^jar]

# Test pack

`test`: adds 180 items, 180 blocks, no recipe types.

# Open questions

- Nothing about this mod has been playtested; check in game what it does beyond the summary.

[^jar]: Installed jar contents (metadata and data files).
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
