---
type: Mod
title: Model Gap Fix
description: Removes small gaps in item and block models.
resource: https://modrinth.com/mod/QdG47OkI
tags: [performance, optimization, utility]
mods: { modelfix: "1.21-1.10" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:59:16Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/modelfix-1.21-1.10.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/modelfix
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/modelfix-client.toml]
---

# What it adds

- Fixes small gaps in item and block models.[^jar][^modrinth]
- Client-side only: Modrinth marks the client as required and the server as unsupported.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Config

- [modelfix-client.toml](../../../minecraft/config/modelfix-client.toml) - Client settings.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization, utility).

# Open questions

- None recorded.

[^jar]: Installed jar modelfix-1.21-1.10.jar, mod metadata.
[^modrinth]: Modrinth project summary for modelfix, as stored in reference/mod-meta.json.
