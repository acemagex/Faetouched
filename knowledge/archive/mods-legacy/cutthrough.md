---
type: Mod
title: Cut Through
description: Lets melee swings pass through tall grass and other no-collision blocks to hit mobs.
resource: https://modrinth.com/mod/Dk6su9JN
tags: [gear-magic, game-mechanics]
mods: { cutthrough: "21.1.0" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:58:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/CutThrough-v21.1.0-1.21.1-NeoForge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/cut-through
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/Dk6su9JN
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/cutthrough-client.toml]
---

# What it adds

- Swinging a weapon at a mob behind grass or other blocks with no collision shape hits the mob instead of breaking the block.[^page]
- Needs installing on the client only; the page claims negligible extra cost and compatibility with mods that rely on vanilla hit targeting.[^page][^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Puzzles Lib](/mods/puzzleslib.md).[^meta]

# Config

- [cutthrough-client.toml](../../../minecraft/config/cutthrough-client.toml)

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: game-mechanics).

# Open questions

- Better Combat also has a swing-through-grass option (see [Better Combat](/mods/bettercombat.md)); do the two overlap or conflict? Test in game.

[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
