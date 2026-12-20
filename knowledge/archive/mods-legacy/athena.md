---
type: Mod
title: Athena
description: Cross-platform baked model loader that provides connected block textures.
resource: https://modrinth.com/mod/b1ZV3DIJ
tags: [library, decoration]
mods: { athena: "4.0.6" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-20T16:47:31Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/athena-neoforge-1.21.1-4.0.6.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/athena-ctm
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A cross-platform baked model loader.[^jar]
- Modrinth describes it as a Forge/Fabric solution to connected block textures for 1.19.4 and later.[^modrinth]

# Role in the pack

Kept for [FramedBlocks](/mods/framedblocks.md)' connected textures (the author's call, 2026-11-20). The two mods that required it, [Chipped](/mods/chipped.md) and [Modular Machinery Reborn](/mods/modular-machinery-reborn.md), are disabled, so no enabled mod requires it now.[^meta]

# Dependencies

- **Optional for:** [FramedBlocks](/mods/framedblocks.md).[^meta]
- **Required by (disabled):** [Chipped](/mods/chipped.md), [Modular Machinery Reborn](/mods/modular-machinery-reborn.md).[^meta]

# Config

No config files.

# Integration points

- None found.

# Test pack

`full`: connected textures only; no enabled mod requires it.

# Open questions

- None recorded.

[^jar]: Installed jar athena-neoforge-1.21.1-4.0.6.jar, mod metadata.
[^modrinth]: Modrinth project summary for athena-ctm, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
