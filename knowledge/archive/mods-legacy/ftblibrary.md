---
type: Mod
title: FTB Library
description: Shared code for the FTB mods (config screens, SNBT, UI, stage, currency and permission hooks); its only content is an icon item and a creative tab.
resource: https://www.curseforge.com/minecraft/mc-mods/ftb-library-forge
tags: [library]
mods: { ftblibrary: "2101.1.41" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/ftb-library-neoforge-2101.1.40.jar
    title: Installed jar, META-INF/neoforge.mods.toml and packages, read 2026-11-17
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, required_by)
  - id: choices
    resource: /proposals/exclusive-choices.md
    title: How exclusive choices would work (Fable week F5)
  - id: cl
    resource: https://www.curseforge.com/minecraft/mc-mods/ftb-library-forge/files/9650381
    title: FTB Library 2101.1.40 (CurseForge file 9650381) changelog, read 2026-11-26
---

# What it adds

- Its own description: "FTB Library adds nothing." It holds the code the FTB mods share: config screens, SNBT files, UI widgets, icons, an NBT editor and a sidebar.[^jar][^meta]
- 2101.1.40 added WebP images (animated too) and atlas-aware image discovery, which FTB Quests 2101.1.39 builds on, and config values that can only be set in the file.[^cl]
- One item (an icon item) and a creative tab of its own (`items/ModItems`).[^jar]
- Hooks other mods fill: a stage provider (falling back to entity tags), a currency provider and a permission provider.[^jar]

# Role in the pack

A library for [FTB Quests](/mods/ftbquests.md), [FTB Teams](/mods/ftbteams.md) and [FTB XMod Compat](/mods/ftbxmodcompat.md). FTB Quests' Stage reward reaches stages through its stage provider, which FTB XMod Compat sets.[^choices]

# Dependencies

- **Requires:** [Architectury](/mods/architectury.md).[^meta]
- **Optional:** [FTB XMod Compat](/mods/ftbxmodcompat.md).[^meta]
- **Required by:** [FTB Quests](/mods/ftbquests.md), [FTB Teams](/mods/ftbteams.md), [FTB XMod Compat](/mods/ftbxmodcompat.md), [EasyNPC x FTB Quests Compat](/mods/easynpc_ftbq_compat.md).[^meta]

# Config

Its client config lives in the main folder's `minecraft/config/`, not in git yet.

# Integration points

- None found with other pack mods; its provider hooks are filled by [FTB XMod Compat](/mods/ftbxmodcompat.md).[^jar]

# Test pack

`test`: required by [FTB Quests](/mods/ftbquests.md), which is in the test pack.

# Open questions

- None yet.

[^jar]: Installed jar `ftb-library-neoforge-2101.1.39.jar`, read 2026-11-17.
[^meta]: `reference/mod-meta.json`: description, dependencies and required_by.
[^choices]: [How exclusive choices would work](/proposals/exclusive-choices.md), its FTB Quests Stage reward footnote.
[^cl]: FTB Library 2101.1.40 (CurseForge file 9650381) changelog, read 2026-11-26.
