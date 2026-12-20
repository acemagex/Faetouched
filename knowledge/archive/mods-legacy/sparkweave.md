---
type: Mod
title: Sparkweave Engine
description: A library that shares code and functionality between Up's mods.
resource: https://modrinth.com/mod/nf68xfAw
tags: [library]
mods: { sparkweave: "0.510.0" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T03:24:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Sparkweave-NeoForge-0.510.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/sparkweave
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A library to share code and functionality between all of Up's mods.[^jar][^modrinth]
- A bundled `appdirs` jar, nested inside this jar.[^meta]
- No registry entries of its own.[^meta]
- Documentation is at [mods.upcraft.dev](https://mods.upcraft.dev/wiki/books/sparkweave-engine).[^modrinth]

# Role in the pack

A library needed by [Icarus](/mods/icarus.md).[^meta] No pack-specific role decided yet.

# Dependencies

- **Required by:** [Icarus](/mods/icarus.md).[^meta]
- **Bundled in the jar:** appdirs 1.2.1.[^meta]

# Config

No config files.[^meta]

# Integration points

- None found. Its `api/compat` package is a generic helper for the mods built on it. Its nested jars are `appdirs` 1.2.1, a third-party library bundled jar-in-jar, and its own RenderDoc loader (`sparkweave-renderdoc-loader`); neither is an integration.[^jar]

# Test pack

`test`: required by [Icarus](/mods/icarus.md), which is in the test pack.

# Open questions

- Its jar has a commented-out Resourceful Config dependency; nothing else is recorded. Not yet tested in game.

[^jar]: Installed jar Sparkweave-NeoForge-0.510.0.jar: its mod metadata (description, authors, license, dependencies), plus its code and nested jars.
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
