---
type: Mod
title: Architectury
description: Intermediary API that eases developing multiplatform mods.
resource: https://modrinth.com/mod/lhGA9TYQ
tags: [library]
mods: { architectury: "13.0.12" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/architectury-13.0.12-neoforge.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/architectury-api
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- An intermediary API aimed at easing the development of multiplatform mods.[^jar][^modrinth]
- A library only; it adds no gameplay of its own in the sources read.[^modrinth]

# Role in the pack

Library needed by [Critters and Companions](/mods/crittersandcompanions.md).

# Dependencies

- **Required by:** [Critters and Companions](/mods/crittersandcompanions.md), [FTB Library](/mods/ftblibrary.md), [FTB Quests](/mods/ftbquests.md), [FTB Teams](/mods/ftbteams.md), [FTB XMod Compat](/mods/ftbxmodcompat.md).[^meta]

# Config

No config files.

# Integration points

- None found.

# Test pack

`test`: required by [Critters and Companions](/mods/crittersandcompanions.md), which is in the test pack.

# Open questions

- None recorded.

[^jar]: Installed jar architectury-13.0.11-neoforge.jar, mod metadata.
[^modrinth]: Modrinth project summary for architectury-api, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
