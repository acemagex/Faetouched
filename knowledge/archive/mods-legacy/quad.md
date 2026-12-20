---
type: Mod
title: Quad
description: Adds extra item tags that give players and pack makers more control, in a vanilla style.
resource: https://modrinth.com/mod/7jzrCiK0
tags: [library, game-mechanics, utility]
mods: { quad: "1.2.9" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T02:24:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Quad-1.2.9+1.21.1-Neo.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/quad
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- New tags for items, giving the player more power and customisation in a vanilla style.[^jar][^modrinth]
- Data under its own namespace and under `minecraft`, so it adds to vanilla data.[^meta]
- No registry entries of its own.[^meta]
- Documentation is at [lieonlion.github.io/quad-docs](https://lieonlion.github.io/quad-docs/).[^modrinth]

# Role in the pack

A library needed by [lolmcv](/mods/lolmcv.md).[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [lolmcv](/mods/lolmcv.md).[^meta]

# Config

No config files.[^meta]

# Integration points

- None found.

# Test pack

`test`: required by [More Chests Variants (MCV)](/mods/lolmcv.md), which is in the test pack.

# Open questions

- Which tags it adds, and whether the pack relies on them, is not checked.

[^jar]: Installed jar Quad-1.2.9+1.21.1-Neo.jar: its mod metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
