---
type: Mod
title: World Preview NeoForged
description: Client-side tab in the world creation screen that previews a seed's biomes, structures and heights before the world is made.
resource: https://modrinth.com/mod/7kyIwfie
tags: [worldgen, utility]
mods: { world_preview: "1.3.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-17T19:15:36Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/world_preview-1.3.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml, data and mixins, read 2026-11-17
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (Modrinth summary, categories, sides)
---

# What it adds

- A tab in the world creation screen to preview a seed, with biome colours, structure icons and heightmap presets for the overworld and the End.[^jar]
- Its Modrinth page calls it a port of World Preview by caeruleusDraconis to NeoForge 1.21.1; the jar's own description names a TFC port by RustySnail.[^meta][^jar]

# Role in the pack

A worldgen tool: preview seeds when judging terrain and biome mixes.

# Dependencies

- None besides NeoForge and Minecraft. Client only (unsupported on servers).[^jar][^meta]

# Config

Its configs live in the main folder's `minecraft/config/world_preview/`, not in git yet.

# Integration points

- None found. Biome colours and structure icons come from its `data/c/worldgen/` files, which other mods may add to.[^jar]

# Test pack

`full`: adds no blocks, items, fluids or entities. Its `data/c/worldgen/` files are preview colours and icons, not worldgen registries, so the worldgen rule for `test` is not meant to catch it; the author may decide otherwise.

# Open questions

- Whether modded biomes (Terralith, Biomes O' Plenty, the `faetouched:` biomes) get colours, or show as a default.

[^jar]: Installed jar `world_preview-1.3.1.jar`, read 2026-11-17.
[^meta]: `reference/mod-meta.json`: Modrinth summary, categories and sides.
