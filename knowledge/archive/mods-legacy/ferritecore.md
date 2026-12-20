---
type: Mod
title: Ferrite Core
description: Reduces memory usage.
resource: https://modrinth.com/mod/uXXizFIs
tags: [performance, optimization, utility]
mods: { ferritecore: "7.0.3" }
integrates: []
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-28T23:19:35Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/ferritecore-7.0.3-neoforge.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/ferrite-core
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/ferritecore-mixin.toml]
---

# What it adds

- Reduces Minecraft's memory usage.[^jar]
- Modrinth describes it as memory usage optimisations; both sides are optional.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [Lean Object](/mods/leanobject.md) (removed 2026-10-28) lists FerriteCore as an optional dependency.[^meta]

# Config

- [ferritecore-mixin.toml](../../../minecraft/config/ferritecore-mixin.toml) - FerriteCore's mixin toggles.

# Integration points

- None found.

# Test pack

`light`: cuts memory use and load time.

# Open questions

- None recorded.

[^jar]: Installed jar ferritecore-7.0.3-neoforge.jar, mod metadata.
[^modrinth]: Modrinth project summary for ferrite-core, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
