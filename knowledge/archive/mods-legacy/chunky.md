---
type: Mod
title: Chunky
description: Pre-generates chunks by command (radius, shape, pattern), with pause, continue and trim; the pack's tool for timing worldgen.
resource: https://modrinth.com/mod/fALzjamp
tags: [performance, worldgen, utility]
mods: { chunky: "1.4.23" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-17T19:15:36Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Chunky-NeoForge-1.4.23.jar
    title: Installed jar, META-INF/neoforge.mods.toml and command classes, read 2026-11-17
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (Modrinth summary, categories, sides)
  - id: worldgen
    resource: /systems/worldgen.md
    title: Worldgen, its performance test plan
---

# What it adds

- Pre-generates chunks "quickly, efficiently, and safely", from commands.[^jar]
- Commands set the world, centre, radius, corners, shape and pattern, then start, pause, continue, cancel, show progress or trim chunks outside the selection; it can also follow the world border or spawn.[^jar]

# Role in the pack

Installed for worldgen tests: [Worldgen](/systems/worldgen.md)'s performance plan pregenerates the same radius with Chunky and compares its "Task finished" times.[^worldgen]

# Dependencies

- None besides NeoForge and Minecraft.[^jar]

# Config

Its config lives in the main folder's `minecraft/config/chunky/`, not in git yet.

# Integration points

- None found with pack mods. It has a `BorderIntegration` interface that other mods can fill for its world-border command; nothing in its jar names a mod for it.[^jar]

# Test pack

`full`: adds no blocks, items, fluids or entities. Optional on both client and server.[^meta]

# Open questions

- None yet.

[^jar]: Installed jar `Chunky-NeoForge-1.4.23.jar`, read 2026-11-17.
[^meta]: `reference/mod-meta.json`: Modrinth summary, categories and sides.
[^worldgen]: [Worldgen](/systems/worldgen.md), its performance test section.
