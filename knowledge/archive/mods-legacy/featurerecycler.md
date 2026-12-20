---
type: Mod
title: Feature Recycler
description: Fixes the Feature order cycle crash caused by worldgen mods adding features in different orders.
resource: https://modrinth.com/mod/IAzu52kG
tags: [worldgen, utility]
mods: { featurerecycler: "2.0.0" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Feature-Recycler-neoforge-2.0.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/feature-recycler
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Prevents the "Feature order cycle" error by re-sorting biome features so they follow the order set by an earlier biome with the same two elements.[^jar][^modrinth]
- Marked server-side in the pack list.[^meta]

# Role in the pack

Guards B-035's Twilight biomes: it handles the feature-order cycles that arise when they join the overworld biome source.

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Integration points

- None found. It works on whatever biome features other worldgen mods add, without code for any one mod.[^jar][^modrinth]

# Test pack

`test`: prevents feature-order crashes between worldgen mods, which the test pack keeps.

# Open questions

- Answered, kept: it is fixing cycles in this pack. Every world load logs about 92-99 "Just prevented a crash" warnings, all for the overworld Twilight biomes (latest.log of 2026-11-23: 106, 2 of them with terralith; counts read in `minecraft/logs`, 2026-11-20 to 23, none involving BWG), so keep it.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `feature-recycler`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
