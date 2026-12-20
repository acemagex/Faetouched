---
type: Mod
title: Enderman Overhaul
description: Adds over 20 enderman variants with their own sounds, models and animations.
resource: https://modrinth.com/mod/Lq6ojcWv
tags: [mobs]
integrates: [biomesoplenty, regions_unexplored]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/endermanoverhaul-neoforge-1.21.1-2.0.3.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/enderman-overhaul
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/endermanoverhaul.jsonc, ../../../minecraft/config/endermanoverhaul-client.jsonc]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 2.0.3, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

- Adds over 20 new enderman variants, each with its own sounds, models and animations.[^jar][^modrinth]
- Registers 32 entity types and 35 items.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [geckolib](/mods/geckolib.md), [resourcefulconfig](/mods/resourcefulconfig.md), [resourcefullib](/mods/resourcefullib.md).

# Config

- [minecraft/config/endermanoverhaul.jsonc](../../../minecraft/config/endermanoverhaul.jsonc): common settings
- [minecraft/config/endermanoverhaul-client.jsonc](../../../minecraft/config/endermanoverhaul-client.jsonc): client settings

# Integration points

- [Biomes O' Plenty](/mods/biomesoplenty.md) and [Regions Unexplored](/mods/regions_unexplored.md): its biome spawn tags (`desert_spawns`, `flower_fields_spawns`, `dark_oak_spawns`) list their biomes, so its endermen spawn there.[^jar]
- Also has client compat for Mekanism (`client/compat/mekanism`), and its spawn tags name biomes from Terralith, BYG, Wythers, Project Vibrant Journeys, Cinderscapes, Gardens of the Dead, Incendium, Vampirism and Pyromancer, none of which is in the pack, and from BetterEnd and BetterNether, which are in the pack (re-enabled 2026-10-29).[^jar]

# Test pack

`test`: adds 35 items, 1 block, 32 entity types, no recipe types.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar `endermanoverhaul-neoforge-1.21.1-2.0.3.jar`, mod metadata, compat classes and worldgen biome tags.
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
