---
type: Mod
title: Almanac
description: Library for frikinjay's mods (here Let Me Despawn); bundles Dungeon Config, a settings-menu mod.
resource: https://modrinth.com/mod/Gi02250Z
tags: [library]
mods: { almanac: "1.26.11.1" }
integrates: []
testpack: full
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:42:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/almanac-neoforge-1.21.1-1.26.11.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml, almanac.mixins.json and the file list, read 2026-12-17
  - id: index
    resource: ../../../minecraft/mods/.index/almanac.pw.toml
    title: Prism's index file for the mod (Modrinth project ID)
---

# What it adds

- By frikinjay, LGPL 3.0; the jar describes it as a loader-independent library for frikinjay's mods.[^jar]
- Mixins on commands, item stacks, mob persistence and inventory slots (`CommandsMixin`, `ItemStackMixin`, `MobPersistenceMixin`, `SlotMixin`); no blocks, items or entities.[^jar]
- Bundles Dungeon Config 1.26.11.1 (mod ID `dungeonconfig`) inside its jar and requires it; Dungeon Config has no row of its own in the mod list.[^jar]

# Role in the pack

Added by the author in his mod revamp of 2026-12-17; no pack-specific role recorded.

# Dependencies

- **Requires:** Dungeon Config (bundled in this jar).[^jar]
- **Required by:** [Let Me Despawn](/mods/letmedespawn.md).[^lmd]

# Config

Written by the first launch on 2026-12-17, in the main folder's `minecraft/config/` (not in git when this page was written):[^cfg]

- `almanac/almanac.json5`: `enableNbtFix` (false), described as a switch for an empty-NBT bug fix; a list of items Almanac leaves alone (five patterns by default, one from Alex's Caves); and a background picture and music for its settings menu.
- `dungeonconfig/dungeonconfig.json5` (the bundled Dungeon Config): `titleScreenButton` (true), a "Dungeon Configs" button beside Singleplayer on the title screen, and the same menu background and music settings.

# Integration points

- None found.

# Test pack

`full`: a library with no blocks, items, fluids, entities or worldgen; Let Me Despawn, which requires it, is `full` too.

# Open questions

- What `MobPersistenceMixin` and the empty-NBT fix change was not read from the classes.
- Whether the author wants the title-screen "Dungeon Configs" button (on by default) has not been asked.

[^jar]: Installed jar `almanac-neoforge-1.21.1-1.26.11.1.jar`: neoforge.mods.toml (authors, licence, description, dependencies on NeoForge, Minecraft and `dungeonconfig`), almanac.mixins.json, and `META-INF/jarjar/DungeonConfig-1.21.1-neoforge-1.26.11.1.jar`.
[^lmd]: Let Me Despawn's jar, neoforge.mods.toml: `almanac` and `dungeonconfig` required.
[^cfg]: `minecraft/config/almanac/almanac.json5` and `minecraft/config/dungeonconfig/dungeonconfig.json5` as the launch of 2026-12-17 wrote them, with their own comments.
