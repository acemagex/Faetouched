---
type: Mod
title: Load My F***ing Tags
description: Small mod that makes tag loading less of a pain.
resource: https://www.curseforge.com/projects/656346
tags: [performance]
mods: { lmft: "1.1.1+1.21.9" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/lmft-1.1.1+1.21.9-neoforge.jar
    title: Installed jar, mod metadata
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
files: [../../../minecraft/config/lmft.json]
---

# What it adds

- The jar describes it as a simple mod that makes tag loading less of a pain. It touches only tags: its three mixins log bad tag entries as warnings instead of failing (`TagLoader`), reset that state on reload (`MinecraftServer`) and send every player a chat message on join and after `/reload` (`PlayerList`); `lmft.json` has both switches (`disableIngameError`, `showToOnlyPrivileged`) false. Read from the lmft 1.1.1 jar's bytecode (2026-11-25); the chat message itself not seen in game.[^jar]
- Marked as needed on both sides.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Config

- [lmft.json](../../../minecraft/config/lmft.json) - Its only config: `disableIngameError` and `showToOnlyPrivileged`, both false.

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (no Modrinth categories).

# Open questions

- The jar version string ends in 1.21.9, which suggests it was built for a newer Minecraft than 1.21.1; whether that matters is unconfirmed.
- It is a CurseForge mod with no Modrinth page.
- latest.log: 1 "It seems that some tags are a bit cooked" line (`LMFTCommon`). Still possible.[^latestlog]

[^jar]: Installed jar lmft-1.1.1+1.21.9-neoforge.jar, mod metadata.
[^meta]: reference/mod-meta.json (generated): dependencies, bundled jars, registry counts and config files.
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
