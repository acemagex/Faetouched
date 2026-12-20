---
type: Mod
title: Kotlin for Forge
description: Adds a Kotlin language loader and optional utilities for Kotlin-written mods.
resource: https://modrinth.com/mod/ordsPcFz
tags: [library]
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/kotlinforforge-5.13.0-all.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/kotlin-for-forge
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Adds a Kotlin language loader and provides some optional utilities.[^modrinth]
- This jar declares no mod ID of its own; it bundles 11 nested jars, including the Kotlin standard library and coroutines, and one of those nested jars declares the kotlinforforge ID.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Create Jetpack](/mods/create_jetpack.md), [Fzzy Config](/mods/fzzy_config.md).[^meta]

# Dependencies

- **Required by:** [Create Jetpack](/mods/create_jetpack.md), [Fzzy Config](/mods/fzzy_config.md).[^meta]
- **Bundled in the jar:** the Kotlin standard library, coroutines and serialization, and the Kotlin for Forge language loader.[^meta]

# Config

No config files found under `minecraft/config/` for this mod.

# Integration points

- None found.

# Test pack

`test`: required by [Create Jetpack](/mods/create_jetpack.md), which is in the test pack.

# Open questions

- The mod list gives it no version, so no pin is recorded here. The file name says 5.12.0.

[^jar]: Installed jar kotlinforforge-5.12.0-all.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for kotlin-for-forge, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
