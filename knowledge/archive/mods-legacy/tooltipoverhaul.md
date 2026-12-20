---
type: Mod
title: Tooltip Overhaul
description: Restyles item tooltips to look more modern, sharper and clearer.
resource: https://modrinth.com/mod/vRFcG5n6
tags: [interface, decoration, game-mechanics, utility]
mods: { tooltipoverhaul: "2.2.0" }
integrates: [emi, glitchcore, jei, modernfix]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/tooltipoverhaul-neoforge-1.21.1-2.1.1.jar
    title: Installed jar, mod metadata and description
  - id: modrinth
    resource: https://modrinth.com/mod/tooltip-overhaul
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cl
    resource: https://modrinth.com/mod/vRFcG5n6/changelog
    title: Tooltip Overhaul 2.1.0 and 2.1.1 changelogs, read 2026-11-26
files: [../../../minecraft/config/tooltipoverhaul/custom_frames.json, ../../../minecraft/config/tooltipoverhaul/tooltipoverhaul.toml]
---

# What it adds

- Redraws every tooltip so it is clearer and cleaner.[^modrinth]
- Custom frame styles can be defined in custom_frames.json.[^meta]
- Client-side only.[^modrinth]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [emi](/mods/emi.md), [glitchcore](/mods/glitchcore.md), [jei](/mods/jei.md), [modernfix](/mods/modernfix.md)[^meta]

# Config

- [tooltipoverhaul/custom_frames.json](../../../minecraft/config/tooltipoverhaul/custom_frames.json)
- [tooltipoverhaul/tooltipoverhaul.toml](../../../minecraft/config/tooltipoverhaul/tooltipoverhaul.toml). 2.1.x added `FTB_QUESTS_ITEM_TOOLTIPS` (FTB Quests task and reward items styled like regular items) and `FRAME_BEHIND_TEXT`, both off.[^cl]

Only the file names were checked, not their contents.

# Integration points

- [EMI](/mods/emi.md): `compat/emi` reads the stack hovered in EMI's panels through the EMI API.[^meta][^jar]
- [GlitchCore](/mods/glitchcore.md): `compat/glitchcore` hooks GlitchCore's tooltip render event.[^meta][^jar]
- [JEI](/mods/jei.md): `compat/jei` holds a JEI plugin (`TooltipOverhaulJeiPlugin`) that tracks the stack hovered in JEI.[^meta][^jar]
- [ModernFix](/mods/modernfix.md): `compat/modernfix` checks ModernFix's mixin settings when ModernFix is loaded.[^meta][^jar]
- Also has compat classes for Apotheosis, FTB Library and FTB Quests, and default tooltip frames for items of Born in Chaos, Cataclysm, Celestisynth, Companions (not Critters and Companions) and Terramity, which are not in the pack.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: decoration, game-mechanics, utility).

# Open questions

- Test how tooltips look next to the EMI recipe screens.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
[^cl]: Tooltip Overhaul 2.1.0 and 2.1.1 changelogs on Modrinth, read 2026-11-26; config entries as written by the first launch on the new version.
