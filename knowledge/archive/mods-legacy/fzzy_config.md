---
type: Mod
title: Fzzy Config
description: Config library with automatic GUIs, validation and client-server syncing.
resource: https://modrinth.com/mod/hYykXjDp
tags: [library, game-mechanics]
mods: { fzzy_config: "0.7.7+fix1+1.21+neoforge" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-28T18:22:48Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/fzzy_config-0.7.7+fix1+1.21+neoforge.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/fzzy-config
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/fzzy_config/keybinds.toml, ../../../minecraft/config/fzzy_config/search.toml]
---

# What it adds

- Configuration engine with automatic GUI generation, client-server syncing, and validation and error handling.[^jar][^modrinth]
- Bundles the Jankson and tomlkt libraries as nested jars.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [EMI Loot](/mods/emi_loot.md) and [Immersive Paintings](/mods/immersive_paintings.md).[^meta]

# Dependencies

- **Requires:** [Kotlin for Forge](/mods/kotlin-for-forge.md).[^meta]
- **Required by:** [EMI Loot](/mods/emi_loot.md), [Immersive Paintings](/mods/immersive_paintings.md).[^meta]
- **Bundled in the jar:** jankson and tomlkt, as nested jars.[^meta]

# Config

- [keybinds.toml](../../../minecraft/config/fzzy_config/keybinds.toml)
- [search.toml](../../../minecraft/config/fzzy_config/search.toml)

# Integration points

- None found. Kotlin for Forge is a required library, not an integration.[^meta]

# Test pack

`test`: required by [Immersive Paintings](/mods/immersive_paintings.md), which is in the test pack.

# Open questions

- Whether it needs any tuning in this pack is untested.

[^jar]: Installed jar fzzy_config-0.7.7+fix1+1.21+neoforge.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for fzzy-config, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
