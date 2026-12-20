---
type: Mod
title: Underground Rivers
description: Adds rivers that run underground.
resource: https://modrinth.com/mod/Y7J94SaP
tags: [worldgen, adventure]
mods: { underground_rivers: "1.0.3" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/underground-rivers-1.0.3-neoforge-21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/underground-rivers
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Adds rivers underground.[^jar][^modrinth] Read from the jar (rechecked 2026-11-25): it has no carver. Lithostitched modifiers wrap the noise router (`final_density`, `barrier`, aquifer floodedness, `vegetation`) and add river lichen, at about Y 60-68 under low-erosion inland ground, apart from the carvers. See [Caves](/proposals/caves.md), "How caves are made in this pack".

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Lithostitched](/mods/lithostitched.md)

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Integration points

- None found.

# Test pack

`test`: adds worldgen, no recipe types.

# Open questions

- How the rivers look beside Better Caves' tunnels and the cave-biome zones: not checked in game.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `underground-rivers`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
