---
type: Mod
title: Beautify!
description: Vanilla-styled decoration blocks such as hanging pots, book stacks, blinds and chandeliers.
resource: https://modrinth.com/mod/9BPuv4vL
tags: [building, decoration, game-mechanics, utility]
mods: { beautify: "2.0.2" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-03T19:13:37Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/beautify-neoforge-1.21.1-2.0.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/beautify
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/9BPuv4vL
    title: Modrinth project page text (body field)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../../minecraft/config/beautify-server.toml]
---

# What it adds

- A client and server decoration mod of vanilla-styled blocks with custom models.[^page]
- The page lists hanging pots, book stacks, blinds, picture frames, rope, new light sources and lattices.[^page]
- Registers 53 items and 53 blocks.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

# Config

- [minecraft/config/beautify-server.toml](../../../minecraft/config/beautify-server.toml): server settings

# Integration points

- None found.

# Test pack

`test`: adds 53 items, 53 blocks, worldgen, no recipe types.

# Open questions

- Not yet tested in game.
- latest.log: 11 of its block loot tables fail to parse (`LootDataType`, "No key value"). Still possible: those blocks may drop nothing.[^latestlog]

[^jar]: Installed jar `beautify-neoforge-1.21.1-2.0.2.jar`, mod metadata.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, summarised.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
