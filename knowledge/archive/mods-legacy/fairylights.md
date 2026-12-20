---
type: Mod
title: Fairy Lights
description: Decorative string lights to light up builds.
resource: https://modrinth.com/mod/OuLVx5LM
tags: [building, decoration]
mods: { fairylights: "1.2.4" }
integrates: [emi, jei]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/fairylights-neoforge-1.21.1-1.2.3.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/fairy-lights-fabric
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Decorative string lights to light up the world; a Fabric and NeoForge port.[^jar][^modrinth]
- Registers 25 items, 20 blocks and an entity type.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Config

No config files.

# Integration points

- [EMI](/mods/emi.md): a built-in EMI plugin (integration folder in the jar).[^jar]
- [JEI](/mods/jei.md): a built-in JEI plugin (integration folder in the jar).[^jar]

# Test pack

`test`: adds 25 items, 20 blocks, 1 entity type, no recipe types.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
