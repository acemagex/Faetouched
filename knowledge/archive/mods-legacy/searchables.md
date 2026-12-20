---
type: Mod
title: Searchables
description: A client-side library for search bars with auto-complete and search types.
resource: https://modrinth.com/mod/fuuu3xnx
tags: [library, utility]
mods: { searchables: "1.0.2" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:56:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Searchables-neoforge-1.21.1-1.0.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/searchables
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A library with helpers for searching and filtering elements by components, plus built-in auto-complete.[^modrinth][^jar]
- Client only: the server side is unsupported.[^modrinth]
- No registry entries of its own.[^meta]

# Role in the pack

A library needed by [controlling](/mods/controlling.md).[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [controlling](/mods/controlling.md).[^meta]

# Config

No config files.[^meta]

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library, utility).

# Open questions

- None recorded yet; not yet tested in game.

[^jar]: Installed jar Searchables-neoforge-1.21.1-1.0.2.jar: its mod metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
