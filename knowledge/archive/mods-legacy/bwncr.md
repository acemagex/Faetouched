---
type: Mod
title: Bad Wither No Cookie Reloaded
description: Makes the wither and dragon death sounds local and lets other sounds be silenced.
resource: https://modrinth.com/mod/lL2MtE37
tags: [visuals-audio, game-mechanics]
mods: { bwncr: "3.20.4" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:56:03Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/bwncr-neoforge-1.21.1-3.20.4.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/bad-wither-no-cookie
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/bwncr-common.toml]
---

# What it adds

- Localizes the wither and dragon death sounds.[^modrinth]
- The jar description says it silences server-level sounds by making them local, and other sounds such as animal noises can be silenced further.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Config

- [bwncr-common.toml](../../../minecraft/config/bwncr-common.toml) (settings shared by client and server)

Only the file names were checked, not their contents.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: game-mechanics).

# Open questions

- Which sounds are silenced is set in bwncr-common.toml; the pack has not chosen any.

[^jar]: Installed jar `bwncr-neoforge-1.21.1-3.20.4.jar`, its mod metadata and description.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
