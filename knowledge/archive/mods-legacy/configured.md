---
type: Mod
title: Configured
description: Adds an in-game config GUI for other mods.
resource: https://www.curseforge.com/projects/457570
tags: [interface]
mods: { configured: "2.6.3" }
integrates: [jei]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:56:03Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/configured-neoforge-1.21.1-2.6.3.jar
    title: Installed jar, mod metadata and description
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/configured-client.properties]
---

# What it adds

- Creates a simple GUI config for every mod, according to the jar description.[^jar]
- Has an optional integration with JEI.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [jei](/mods/jei.md)[^meta]

# Config

- [configured-client.properties](../../../minecraft/config/configured-client.properties) (client settings)

Only the file names were checked, not their contents.

# Integration points

- [JEI](/mods/jei.md): a built-in JEI plugin (`ConfiguredJeiPlugin`) with a JEI config provider; going by its class names, it shows JEI's own settings in Configured's config screens. JEI is an optional dependency.[^meta][^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (no Modrinth categories).

# Open questions

- The jar metadata names no Modrinth page, so only the jar description was read; how much of each mod it exposes is untested.
- Does the JEI plugin really put JEI's settings into Configured's screens? Inferred from class names only; check in game.

[^jar]: Installed jar `configured-neoforge-1.21.1-2.6.3.jar`, its mod metadata, description and integration classes.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
