---
type: Mod
title: Aileron
description: Overhaul of the elytra with expanded flight mechanics.
resource: https://modrinth.com/mod/b8kG1VGq
tags: [exploration, adventure, equipment, utility]
mods: { aileron: "1.21.1-neoforge-1.1.4" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:53:23Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/aileron-1.21.1-neoforge-1.1.4.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/aileron
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/aileron.json]
---

# What it adds

- An expansive overhaul of the vanilla elytra.[^jar][^modrinth]
- Bundles MidnightLib (midnightlib) inside its jar.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Config

- [minecraft/config/aileron.json](../../../minecraft/config/aileron.json): mod settings

# Integration points

- None found.

# Test pack

`test`: adds 2 enchantments (data-driven content, not in the registry counts).

# Open questions

- Overlaps in purpose with Do a Barrel Roll, Icarus and Hang Glider. Whether they conflict or complement each other is untested.

[^jar]: Installed jar metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
