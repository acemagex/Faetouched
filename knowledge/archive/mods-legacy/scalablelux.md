---
type: Mod
title: ScalableLux
description: Rewrites the light engine to fix lighting performance and lighting errors.
resource: https://modrinth.com/mod/Ps1zyz6x
tags: [performance, optimization]
mods: { scalablelux: "0.3.0-alpha.0.8+1.21.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:56:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/ScalableLux-neoforge-0.3.0-alpha.0.8-all.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/scalablelux
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Rewrites the light engine to fix lighting performance and lighting errors.[^jar]
- Modrinth describes it as a Fabric mod based on Starlight that improves the performance of light updates.[^modrinth]
- The installed jar is the -all NeoForge build of an alpha version.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Config

No config files.

# Integration points

- None found. Its `integration` package holds its own chunk-system hooks, not compat for another mod.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization).

# Open questions

- It is an alpha release (0.3.0-alpha); how stable it is with the rest of the pack is untested.

[^jar]: Installed jar ScalableLux-neoforge-0.3.0-alpha.0.8-all.jar, mod metadata and code.
[^modrinth]: Modrinth project summary for scalablelux, as stored in reference/mod-meta.json.
