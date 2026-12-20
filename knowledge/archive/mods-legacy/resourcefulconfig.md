---
type: Mod
title: Resourceful Config
description: A library that lets mods define configs that work across multiple platforms.
resource: https://modrinth.com/mod/M1953qlQ
tags: [library]
mods: { resourcefulconfig: "3.0.11" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:24:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/resourcefulconfig-neoforge-1.21-3.0.11.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/resourceful-config
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A library for developers to build cross-platform config files.[^jar][^modrinth]
- No registry entries of its own.[^meta]
- Documentation is at [config.wiki.teamresourceful.com](https://config.wiki.teamresourceful.com/).[^modrinth]

# Role in the pack

A library needed by [creeperoverhaul](/mods/creeperoverhaul.md), [endermanoverhaul](/mods/endermanoverhaul.md) and [icarus](/mods/icarus.md).[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [creeperoverhaul](/mods/creeperoverhaul.md), [endermanoverhaul](/mods/endermanoverhaul.md), [icarus](/mods/icarus.md).[^meta]

# Config

The mod has no config file named after it. `minecraft/config/` holds `resourceful-config-web.json`, which stores credentials for Resourceful Config's local web editor; it is git-ignored and must never be committed (see CLAUDE.md).

# Integration points

- None found.

# Test pack

`test`: required by [Creeper Overhaul](/mods/creeperoverhaul.md), which is in the test pack.

# Open questions

- Which config files in the pack are written through Resourceful Config is not checked.

[^jar]: Installed jar resourcefulconfig-neoforge-1.21-3.0.11.jar: its mod metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
