---
type: Mod
title: BaguetteLib
description: Library that adds more events to the modding API, such as proper death handling and inventory tracking.
resource: https://modrinth.com/mod/OfKzpbRU
tags: [library]
mods: { baguettelib: "2.0.7" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T03:04:26Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/baguettelib-1.21.1-NeoForge-2.0.7.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/baguettelib
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A library mod about adding more events to the modding API.[^jar]
- Modrinth pitches it for mods that need proper death handling or inventory tracking, which it says NeoForge's own events handle poorly.[^modrinth]
- Server-side: Modrinth marks the server as required and the client as unsupported.[^modrinth]

# Role in the pack

Library needed by [Gravestone Curios Compat](/mods/gravestonecurioscompat.md), which the author disabled on 2026-11-27; no enabled mod needs it now, though it is still enabled itself. Whether it goes is the author's call (it follows Gravestone).

# Dependencies

- **Required by:** no enabled mod; [Gravestone Curios Compat](/mods/gravestonecurioscompat.md) (disabled 2026-11-27) needs it.[^meta]

# Config

No config files.

# Integration points

- None found.

# Test pack

`test`: required by [Gravestone Curios Compatibility](/mods/gravestonecurioscompat.md), which is in the test pack.

# Open questions

- None recorded.

[^jar]: Installed jar baguettelib-1.21.1-NeoForge-2.0.7.jar, mod metadata.
[^modrinth]: Modrinth project summary for baguettelib, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
