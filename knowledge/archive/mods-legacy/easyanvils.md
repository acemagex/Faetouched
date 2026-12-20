---
type: Mod
title: Easy Anvils
description: Anvil overhaul with items that stay put, cheaper repairs, free renaming and repairable anvils.
resource: https://modrinth.com/mod/OZBR5JT5
tags: [gear-magic, equipment, game-mechanics]
mods: { easyanvils: "21.1.0" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T05:04:34Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/EasyAnvils-v21.1.0-1.21.1-NeoForge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/easy-anvils
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/OZBR5JT5
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/easyanvils-client.toml, ../../../minecraft/config/easyanvils-common.toml, ../../../minecraft/config/easyanvils-server.toml]
---

# What it adds

- Items stay in the anvil after the screen closes and are drawn on the block in the world.[^page]
- Reduced prior-work penalties, cheaper enchanted-book costs and free renaming, with formatting codes allowed in names.[^page]
- Damaged anvils can be repaired with iron blocks, and anvils break less often.[^page]
- Needs installing on both client and server. Adds three blocks.[^page][^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Puzzles Lib](/mods/puzzleslib.md).[^meta]

# Config

- [easyanvils-client.toml](../../../minecraft/config/easyanvils-client.toml)
- [easyanvils-common.toml](../../../minecraft/config/easyanvils-common.toml)
- [easyanvils-server.toml](../../../minecraft/config/easyanvils-server.toml)

# Integration points

- None found.

# Test pack

`test`: adds 3 blocks, no recipe types.

# Open questions

- Mending Rework also changes anvil repair costs; test the two together.

[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
