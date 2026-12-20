---
type: Mod
title: AI Improvements
description: Optimizes vanilla mob AI and lets some AI behaviors be turned off.
resource: https://modrinth.com/mod/DSVgwcji
tags: [performance, optimization]
mods: { aiimprovements: "0.5.3" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:53:23Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/AI-Improvements-1.21-0.5.3.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/ai-improvements
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/aiimprovements-common.toml]
---

# What it adds

- Small adjustments to AI logic focused on optimizations for server performance.[^jar]
- Can turn off certain AI behaviors.[^modrinth]
- Server-side only.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Config

- [aiimprovements-common.toml](../../../minecraft/config/aiimprovements-common.toml) (settings shared by client and server)

Only the file names were checked, not their contents.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization).

# Open questions

- Test that mobs from other mods still behave normally with the optimizations on.

[^jar]: Installed jar `AI-Improvements-1.21-0.5.3.jar`, its mod metadata and description.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
