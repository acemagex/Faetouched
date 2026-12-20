---
type: Mod
title: AStages FTB Quests
description: Adds FTB Quests rewards that grant Astages stages to a whole team or the server; a reward claim will probably fail on the installed FTB Quests.
resource: https://www.curseforge.com/projects/1565842
tags: [pack-tooling]
mods: { astages_ftbquests: "2.1.0-1.21.1" }
integrates: [astages, ftbquests, ftbteams]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-17T19:15:36Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/astages_ftbquests-2.1.0-1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml and classes, read 2026-11-17
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies)
  - id: choices
    resource: /proposals/exclusive-choices.md
    title: How exclusive choices would work (Fable week F5), the addon read in the installed jar 2026-11-12
---

# What it adds

- "AStages and FTB Quests integration": two FTB Quests reward types, "AStages Player" and "AStages Server", with an edit screen for them.[^jar]
- "AStages Player" adds or removes an [Astages](/mods/astages.md) stage for every member of the claimer's FTB team, offline members included; "AStages Server" sets a server stage.[^choices]

# Role in the pack

Installed on 2026-11-12 as the bridge from [FTB Quests](/mods/ftbquests.md) to Astages locks, for [contracts](/systems/contracts.md) and [exclusive choices](/proposals/exclusive-choices.md). **It will probably fail when a reward is claimed:** its rewards define `claim` returning nothing, while FTB Quests 2101.1.38 declares `claim` returning true or false. The game starts with it; no claim has been tested.[^choices]

# Dependencies

- **Requires:** [Astages](/mods/astages.md) 2.0.0 or later, [FTB Quests](/mods/ftbquests.md) 2101.1.0 or later.[^jar][^meta]

# Config

None found in the jar.

# Integration points

- [FTB Quests](/mods/ftbquests.md): its reward types and an edit-screen overlay.[^jar]
- [Astages](/mods/astages.md): the stages the rewards grant.[^jar]
- [FTB Teams](/mods/ftbteams.md): `AFTBTeamsUtils` walks the claimer's team to reach every member.[^jar][^choices]

# Test pack

`full`: adds no blocks, items, fluids or entities.

# Open questions

- Does a claim work on FTB Quests 2101.1.38? The test is Part 0 of `prototypes/exclusive-choices/README.md`.

[^jar]: Installed jar `astages_ftbquests-2.1.0-1.21.1.jar`, read 2026-11-17: dependency list and class names.
[^meta]: `reference/mod-meta.json`: dependencies.
[^choices]: [How exclusive choices would work](/proposals/exclusive-choices.md), its `[^addon]` footnote.
