---
type: Mod
title: Let Me Despawn
description: Changes despawn rules so mobs that pick up items, and mobs from spawners, can still despawn.
resource: https://modrinth.com/mod/vE2FN5qn
tags: [performance, mobs]
mods: { letmedespawn: "1.26.11.1" }
integrates: []
testpack: full
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:42:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/letmedespawn-neoforge-1.21.1-1.26.11.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml, letmedespawn.mixins.json and the file list, read 2026-12-17
  - id: index
    resource: ../../../minecraft/mods/.index/lmd.pw.toml
    title: Prism's index file for the mod (Modrinth project ID)
---

# What it adds

- By frikinjay, LGPL 3.0; the jar describes it as tweaking mob despawn rules to prevent accidental persistent mobs, for performance.[^jar]
- Mixins on mobs, armour items, endermen, monster spawners and trial spawners (`MobMixin`, `ArmorItemMixin`, `EnderManMixin`, `BaseSpawnerMixin`, `TrialSpawnerMixin`); no blocks, items or entities.[^jar]
- Its config (below) names what it changes: mobs that pick up an item no longer become persistent unless listed, items can be named that keep a mob from despawning, and mobs from monster spawners and trial spawners may despawn even when something tries to make them persistent.[^cfg]

# Role in the pack

Added by the author in his mod revamp of 2026-12-17; no pack-specific role recorded.

# Dependencies

- **Requires:** [Almanac](/mods/almanac.md), and Dungeon Config (bundled in Almanac's jar).[^jar]

# Config

Written by the first launch on 2026-12-17, in the main folder's `minecraft/config/` (not in git when this page was written):[^cfg]

- `letmedespawn/letmedespawn.json5`: `mobNames` (mobs that still become persistent on picking up an item; one entry by default, from a mod not in the pack), `persistenceEnablers` (empty), `enableStandardSpawnerDespawn` (true), `enableTrialSpawnerDespawn` (true), and the settings-menu background and music shared with Almanac.

# Integration points

- None found.

# Test pack

`full`: a gameplay tweak with no blocks, items, fluids, entities or worldgen.

# Open questions

- How it meets the pack's own mob rules (spawn rules for B-022 through InControl) and mobs the pack means to keep is untested.
- What `EnderManMixin` changes was not read.

[^jar]: Installed jar `letmedespawn-neoforge-1.21.1-1.26.11.1.jar`: neoforge.mods.toml (authors, licence, description; requires NeoForge, Minecraft, `almanac` and `dungeonconfig`) and letmedespawn.mixins.json.
[^cfg]: `minecraft/config/letmedespawn/letmedespawn.json5` as the launch of 2026-12-17 wrote it, with its own comments.
