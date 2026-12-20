---
type: Mod
title: Connectivity Mod
description: A lightweight mod that fixes connection and packet size problems.
resource: https://www.curseforge.com/projects/470193
tags: [performance]
mods: { connectivity: "7.7" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:56:03Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/connectivity-1.21.1-7.7.jar
    title: Installed jar, mod metadata and description
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/connectivity.json]
---

# What it adds

- A lightweight mod that solves connection and packet size issues, according to the jar description.[^jar]
- Marked server-side in the pack list (Prism's CurseForge metadata; not confirmed).[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [cupboard](/mods/cupboard.md)[^meta]

# Config

- [connectivity.json](../../../minecraft/config/connectivity.json)

Only the file names were checked, not their contents.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (no Modrinth categories).

# Open questions

- The jar metadata names no Modrinth page, so only the jar description was read.

[^jar]: Installed jar `connectivity-1.21.1-7.7.jar`, its mod metadata and description.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
