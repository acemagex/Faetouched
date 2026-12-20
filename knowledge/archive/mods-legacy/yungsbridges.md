---
type: Mod
title: YUNG's Bridges
description: Adds naturally generated bridges throughout the world.
resource: https://modrinth.com/mod/Ht4BfYp6
tags: [worldgen, adventure, decoration]
mods: { yungsbridges: "1.21.1-NeoForge-5.1.1" }
integrates: [biomesoplenty]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T05:41:24Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/YungsBridges-1.21.1-NeoForge-5.1.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/yungs-bridges
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Adds bridges that generate naturally across the world.[^jar][^modrinth]
- Registers no items or blocks of its own in the dumps.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [yungsapi](/mods/yungsapi.md).

# Config

No config files.

# Integration points

- [Biomes O' Plenty](/mods/biomesoplenty.md): its taiga biome collection tag (`data/yungsbridges/tags/worldgen/biome/collections/taiga.json`) lists Biomes O' Plenty biomes, and its template processor (`ITemplateFeatureProcessor`) checks that collection when it builds bridges.[^jar]
- Also lists Terralith, Oh The Biomes You'll Go and Project Vibrant Journeys biomes in its badlands, savanna and taiga collection tags, which are not in the pack.[^jar]

# Test pack

`test`: adds worldgen, no recipe types.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `YungsBridges-1.21.1-NeoForge-5.1.1.jar`: mod metadata, classes and data.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
