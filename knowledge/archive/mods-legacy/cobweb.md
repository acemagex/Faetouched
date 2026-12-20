---
type: Mod
title: Cobweb
description: Crystal Nest's shared API library.
resource: https://modrinth.com/mod/dQcfqGbl
tags: [library]
mods: { cobweb: "1.4.0" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:56:03Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/cobweb-neoforge-1.21-1.4.0.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/cobweb
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A shared API library from the Crystal Nest team; the jar and Modrinth give it only that one-line description.[^jar][^modrinth]

# Role in the pack

Library needed by [Harvest with Ease](/mods/harvest_with_ease.md).

# Dependencies

- **Required by:** [Harvest with Ease](/mods/harvest_with_ease.md).[^meta]

# Config

No config files.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library).

# Open questions

- What the API provides is not described by the sources read.

[^jar]: Installed jar cobweb-neoforge-1.21-1.4.0.jar, mod metadata.
[^modrinth]: Modrinth project summary for cobweb, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
