---
type: Mod
title: Default Options
description: Lets a modpack ship default options and keybinds without overwriting the player's options.txt.
resource: https://modrinth.com/mod/WEg59z5b
tags: [pack-tooling, management, utility]
mods: { defaultoptions: "21.1.8" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:58:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/defaultoptions-neoforge-1.21.1-21.1.8.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/default-options
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/defaultoptions-common.toml]
---

# What it adds

- Ships default options or keybinds without overwriting an existing options.txt.[^modrinth]
- Can also apply local options from any mod .cfg file.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Balm](/mods/balm.md).[^jar]

# Config

- [defaultoptions-common.toml](../../../minecraft/config/defaultoptions-common.toml)
- `minecraft/config/defaultoptions/`, which holds only an empty `extra/` folder (not kept by git)

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: management, utility).

# Open questions

- Which defaults the pack ships through it, if any, is not recorded.

[^jar]: Installed jar `defaultoptions-neoforge-1.21.1-21.1.8.jar`, META-INF/neoforge.mods.toml (description, dependencies).
[^modrinth]: Modrinth project summary for `default-options`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
