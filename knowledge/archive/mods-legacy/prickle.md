---
type: Mod
title: Prickle
description: A library that lets mods use Prickle, a JSON-based configuration file format.
resource: https://modrinth.com/mod/aaRl8GiW
tags: [library]
mods: { prickle: "21.1.11" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:24:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/prickle-neoforge-1.21.1-21.1.11.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/prickle
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A library that brings Prickle, a JSON-based configuration file format, to Minecraft.[^modrinth][^jar]
- It adds no items, blocks or recipes of its own.[^meta]

# Role in the pack

A library needed by [attributefix](/mods/attributefix.md) and [enchdesc](/mods/enchdesc.md).[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [attributefix](/mods/attributefix.md), [enchdesc](/mods/enchdesc.md).[^meta]

# Config

No config files.[^meta]

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library).

# Open questions

- Which config files of the pack mods that need it use the Prickle format is not checked.

[^jar]: Installed jar prickle-neoforge-1.21.1-21.1.11.jar: its mod metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
