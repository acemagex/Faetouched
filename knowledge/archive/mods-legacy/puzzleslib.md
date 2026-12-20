---
type: Mod
title: Puzzles Lib
description: A shared library mod by Fuzs that several pack mods depend on.
resource: https://modrinth.com/mod/QAGBst4M
tags: [library]
mods: { puzzleslib: "21.1.66" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-28T18:22:48Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/puzzleslib-v21.1.66-mc1.21.1+neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/puzzles-lib
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A library mod by Fuzs; the jar description and Modrinth summary only joke about its name, so what its API offers is not recorded here.[^jar][^modrinth]
- No registry entries of its own.[^meta]

# Role in the pack

A library needed by [climaterivers](/mods/climaterivers.md), [cutthrough](/mods/cutthrough.md), [easyanvils](/mods/easyanvils.md), [hangglider](/mods/hangglider.md) and [leavesbegone](/mods/leavesbegone.md).[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [climaterivers](/mods/climaterivers.md), [cutthrough](/mods/cutthrough.md), [easyanvils](/mods/easyanvils.md), [hangglider](/mods/hangglider.md), [leavesbegone](/mods/leavesbegone.md).[^meta]

# Config

No config files.[^meta]

# Integration points

- None found.

# Test pack

`test`: required by [Climate Rivers](/mods/climaterivers.md), which is in the test pack.

# Open questions

- What the library provides is not documented in the sources read.

[^jar]: Installed jar puzzleslib-v21.1.66-mc1.21.1+neoforge.jar: its mod metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
