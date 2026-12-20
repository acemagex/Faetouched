---
type: Mod
title: Rhino
description: A fork of Mozilla's Rhino JavaScript engine, modified for use in mods.
resource: https://modrinth.com/mod/sk9knFPE
tags: [pack-tooling, library, utility]
mods: { rhino: "2101.2.8-build.91" }
integrates: []
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T03:24:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/rhino-2101.2.8-build.91.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/rhino
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A fork of Mozilla's Rhino library, modified for use in mods.[^modrinth]

# Role in the pack

A library. [KubeJS](/mods/kubejs.md) needs it.

# Dependencies

- **Required by:** [KubeJS](/mods/kubejs.md).[^meta]

# Config

No config files.

# Integration points

- None found.

# Test pack

`light`: required by [KubeJS](/mods/kubejs.md), which is in the light pack.

# Open questions

- None recorded yet; not yet tested in game.

[^jar]: Installed jar `rhino-2101.2.8-build.91.jar`, META-INF/neoforge.mods.toml (description, dependencies).
[^modrinth]: Modrinth project summary for `rhino`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
