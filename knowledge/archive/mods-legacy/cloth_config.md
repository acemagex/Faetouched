---
type: Mod
title: Cloth Config API
description: API and library for building mod config screens.
resource: https://modrinth.com/mod/9s6osm5g
tags: [library]
mods: { cloth_config: "15.0.166" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/cloth-config-15.0.140-neoforge.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/cloth-config
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- An API for config screens.[^jar]
- Modrinth lists it as a configuration library for Minecraft mods; both sides are optional.[^modrinth]

# Role in the pack

Library needed by [Better Combat](/mods/bettercombat.md), [BetterF3](/mods/betterf3.md) and [Steppy](/mods/steppy.md).

# Dependencies

- **Required by:** [Better Combat](/mods/bettercombat.md), [BetterF3](/mods/betterf3.md), [Steppy](/mods/steppy.md).[^meta]

# Config

No config files.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library).

# Open questions

- None recorded.

[^jar]: Installed jar cloth-config-15.0.140-neoforge.jar, mod metadata.
[^modrinth]: Modrinth project summary for cloth-config, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
