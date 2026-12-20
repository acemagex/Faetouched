---
type: Mod
title: Explorer's Compass Enhance
description: Fork of Explorer's Compass for locating structures anywhere in the world.
resource: https://www.curseforge.com/projects/1649198
tags: [exploration]
mods: { explorerscompass: "1.21.1-neoforge-2.0.01" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-11-28T06:40:07Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Explorer's Compass Enhance-1.21.1-neoforge-2.0.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/explorerscompass/config.json, ../../../minecraft/config/explorerscompass/groups.json, ../../../minecraft/config/explorerscompass-client.toml, ../../../minecraft/config/explorerscompass-common.toml]
---

# What it adds

- Search for and locate structures anywhere in the world.[^jar]
- About 1 item is registered.[^meta]
- A fork named Explorer's Compass Enhance, taken from CurseForge; the original was disabled, then removed on 2026-10-28 (see [Explorer's Compass](/mods/explorerscompass-original.md)).[^meta]

# Role in the pack

No pack-specific role decided yet.

# Config

- [minecraft/config/explorerscompass/config.json](../../../minecraft/config/explorerscompass/config.json): main settings
- [minecraft/config/explorerscompass/groups.json](../../../minecraft/config/explorerscompass/groups.json): structure groups
- [minecraft/config/explorerscompass-client.toml](../../../minecraft/config/explorerscompass-client.toml)
- [minecraft/config/explorerscompass-common.toml](../../../minecraft/config/explorerscompass-common.toml)

# Integration points

- Also has compat for Xaero's Minimap, which is not in the pack.[^jar]

# Test pack

`test`: adds 1 item, no recipe types.

# Open questions

- How this fork differs from the original is not recorded in the jar metadata; check the CurseForge page.
- Whether it should be limited by progression or stages is not decided.
- [Just Enough Structures](/mods/justenoughstructures.md) (added 2026-11-27) has a link to Explorer's Compass, but at launch it logs that this compass "is older than the one the browser works with", so the browser can't set the compass searching and the two don't open each other. Whether this fork can ever satisfy that check, or only the original mod's newer builds do, is unknown.

[^jar]: Installed jar contents (compat code, data and metadata).
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
