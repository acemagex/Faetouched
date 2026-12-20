---
type: Mod
title: MezzConfig
description: Simple configuration library for Minecraft mods.
resource: https://modrinth.com/mod/7tEfOcA7
tags: [library]
integrates: []
testpack: light
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-11-28T06:41:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/mezz_config-1.21.1-neoforge-0.7.1-standalone.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/mezzconfig
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/mezz_config/client/default/settings.ini]
---

# What it adds

- Simple configuration library for Minecraft mods.[^modrinth]
- This jar declares no mod ID of its own; it bundles the mezz_config jar.[^meta]

# Role in the pack

No pack-specific role decided yet. It is required by [JEI](/mods/jei.md): since 19.71 JEI no longer nests a copy, so this standalone jar (0.7.1 since 2026-11-26) is the only one; JEI 19.76.1.482's `neoforge.mods.toml` requires `mezz_config` [0.6.10,1.0.0) (read 2026-11-26). No other enabled pack mod hard-depends on it.[^meta]

# Dependencies

- **Required by:** [JEI](/mods/jei.md), which requires `mezz_config` [0.6.10,1.0.0).
- **Bundled in the jar:** mezz_config.[^meta]

# Config

- [settings.ini](../../../minecraft/config/mezz_config/client/default/settings.ini)

# Integration points

- None found.

# Test pack

`light`: required by [Just Enough Items (JEI)](/mods/jei.md), which is in the light pack.

# Open questions

- The mod list gives it no version, so no pin is recorded here. The file name says 0.6.9.

[^jar]: Installed jar mezz_config-1.21.1-neoforge-0.6.9-standalone.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for mezzconfig, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
