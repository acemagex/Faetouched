---
type: Mod
title: TerraBlenderFix
description: Fixes a performance issue in TerraBlender's surface rule API.
resource: https://modrinth.com/mod/t2pgJYye
tags: [performance, optimization, worldgen]
integrates: []
testpack: full
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:58Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/terrablenderfix-neoforge-1.21.1-0.0.1.jar.disabled
    title: Installed jar, mod metadata and mixins, read with javap
  - id: cr
    resource: ../../../minecraft/mods/ClimateRivers-v21.1.3-1.21.1-NeoForge.jar
    title: "Climate Rivers jar: SurfaceRuleBuilder.overworldLike, read with javap"
  - id: tb
    resource: ../../../minecraft/mods/TerraBlender-neoforge-1.21.1-4.1.0.8.jar
    title: "TerraBlender jar: SurfaceRuleManager.getNamespacedRules, read with javap"
  - id: modrinth
    resource: https://modrinth.com/mod/terrablenderfix
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 0.0.1, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- Fixes a performance issue related to TerraBlender's surface rule API.[^modrinth]
- Server-side: Modrinth marks the server as required and the client as unsupported.[^modrinth]

# Role in the pack

Disabled by the author on 2026-11-05: its merged rules buried the ground of Terralith, vanilla, Regions Unexplored and BWG biomes, see below.

# Dependencies

- **Requires:** [TerraBlender](/mods/terrablender.md).[^meta]

# Config

No config files.

# Integration points

- None found. It patches [TerraBlender](/mods/terrablender.md) (a mixin into `terrablender.api.SurfaceRuleManager`), a library it requires, rather than integrating with it.[^meta][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization, worldgen).

# Why it's disabled

Read from the jars and saved chunks, and tested in `New World (10)` with this mod off on 2026-11-05: `terralith:desert_canyon` went from 79% grass to 86% sand, and the author confirmed sand in game.

- Plain TerraBlender keeps a map from namespace to rules, so a biome gets its own mod's rules and any other biome gets the default set.[^tb] This mod replaces that with one sequence of every mod's rules, then the default.[^jar]
- [Climate Rivers](/mods/climaterivers.md) registers a rule with no biome check on its grass: above the preliminary surface, a floor above water becomes `grass_block` or `dirt`, and any other floor `gravel`, apart from its river cases.[^cr] That's safe when only its own biomes reach it. Here it reaches every biome, ahead of the default set, where [Terralith](/mods/terralith.md)'s and vanilla's surfaces live.
- In `New World (9)`, by top block over 151,328 chunks: `terralith:ancient_sands` 86% grass and 1% sand or sandstone, `terralith:desert_canyon` 79% grass, `terralith:volcanic_crater` 89%, `regions_unexplored:joshua_desert` 68%. `biomesoplenty:wasteland` keeps 74% dried salt.
- BOP's ground survived, so its rules ran first. Regions Unexplored, BWG, vanilla and Terralith biomes lost theirs.
- [ModernFix](/mods/modernfix.md) has its own `optimize_surface_rules` patch for the namespaced rules, so this mod may add little speed. Not measured.

# Open questions

- The jar's own description says it is a continuation of TerraForged, which does not match the Modrinth summary; this concept follows the Modrinth summary.

[^jar]: Installed jar contents (compat code, data and metadata).
[^cr]: `SurfaceRuleBuilder.overworldLike` in the installed Climate Rivers jar.
[^tb]: `SurfaceRuleManager.getNamespacedRules` and `NamespacedSurfaceRuleSource` in the installed TerraBlender jar.
[^modrinth]: Modrinth project summary for terrablenderfix, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
