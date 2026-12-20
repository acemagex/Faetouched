---
type: Mod
title: EMI Ores
description: Shows ore generation information inside EMI.
resource: https://modrinth.com/mod/sG4TqDb8
tags: [recipe-info, utility, worldgen]
mods: { emi_ores: "1.3+1.21.1+neoforge" }
integrates: [emi]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T05:04:34Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/emi_ores-1.3+1.21.1+neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/emi-ores
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/emi_ores-client.json]
---

# What it adds

- Lets you view ore generation information from inside EMI.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [EMI](/mods/emi.md).[^jar]

# Config

- [emi_ores-client.json](../../../minecraft/config/emi_ores-client.json)

# Integration points

- [EMI](/mods/emi.md): an EMI integration folder and plugin class that add ore generation pages to EMI.[^meta][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: utility, worldgen).

# Open questions

- None recorded yet; not yet tested in game.

[^jar]: Installed jar `emi_ores-1.3+1.21.1+neoforge.jar`, META-INF/neoforge.mods.toml (description, dependencies).
[^modrinth]: Modrinth project summary for `emi-ores`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
