---
type: Mod
title: Resourceful Lib
description: Team Resourceful's shared library that several pack mods depend on.
resource: https://modrinth.com/mod/G1hIVOrD
tags: [library]
mods: { resourcefullib: "3.0.12" }
integrates: []
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:24:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/resourcefullib-neoforge-1.21-3.0.12.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/resourceful-lib
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Team Resourceful's library; the jar description and Modrinth summary give no detail beyond that, so what its API offers is not recorded here.[^jar][^modrinth]
- Two bundled jars, `bytecodecs` and `yabn`, nested inside this jar.[^meta]
- No registry entries of its own.[^meta]
- Documentation is at [team-resourceful.gitbook.io](https://team-resourceful.gitbook.io/resourceful-lib/highlights).[^modrinth]

# Role in the pack

A library needed by [chipped](/mods/chipped.md), [endermanoverhaul](/mods/endermanoverhaul.md), [handcrafted](/mods/handcrafted.md) and [variantsandventures](/mods/variantsandventures.md).[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [chipped](/mods/chipped.md), [endermanoverhaul](/mods/endermanoverhaul.md), [handcrafted](/mods/handcrafted.md), [variantsandventures](/mods/variantsandventures.md).[^meta]

Bundled jars (plain text, nested inside this jar): bytecodecs 1.1.2 and yabn 1.0.3.[^meta]

# Config

No config files.[^meta]

# Integration points

- None found.

# Test pack

`light`: required by [Chipped](/mods/chipped.md), which is in the light pack.

# Open questions

- What the library provides is not documented in the sources read.

[^jar]: Installed jar resourcefullib-neoforge-1.21-3.0.12.jar: its mod metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
