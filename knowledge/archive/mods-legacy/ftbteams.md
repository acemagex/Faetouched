---
type: Mod
title: FTB Teams
description: Player teams (parties) that FTB Quests shares progress across, with team stages of its own.
resource: https://www.curseforge.com/minecraft/mc-mods/ftb-teams-forge
tags: [library, social]
mods: { ftbteams: "2101.1.12" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-17T19:15:36Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/ftb-teams-neoforge-2101.1.12.jar
    title: Installed jar, META-INF/neoforge.mods.toml and classes, read 2026-11-17
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, required_by)
  - id: choices
    resource: /proposals/exclusive-choices.md
    title: How exclusive choices would work (Fable week F5), FTB Teams read in the installed jar 2026-11-12
---

# What it adds

- Teams of players: its description says it "adds ability to create your own teams that can be used for quests etc." Parties are made from a screen with invites, and events fire when a player joins or leaves one.[^jar]
- Team stages (`TeamStagesHelper`), a stage store separate from KubeJS stages and from [Astages](/mods/astages.md).[^jar][^choices]

# Role in the pack

[FTB Quests](/mods/ftbquests.md) keeps progress per team, so a party shares quests and choices. [Exclusive choices](/proposals/exclusive-choices.md) notes that merging parties after opposite choices would give both sides.[^choices]

# Dependencies

- **Requires:** [Architectury](/mods/architectury.md), [FTB Library](/mods/ftblibrary.md).[^meta]
- **Required by:** [FTB Quests](/mods/ftbquests.md), [EasyNPC x FTB Quests Compat](/mods/easynpc_ftbq_compat.md).[^meta]

# Config

Its server config lives in the main folder's `minecraft/config/`, not in git yet.

# Integration points

- None found with other pack mods outside the FTB set.[^jar]

# Test pack

`test`: required by [FTB Quests](/mods/ftbquests.md), which is in the test pack; it adds no content of its own.

# Open questions

- Whether solo players get a team of their own automatically, and how party merging should be limited for the choices.

[^jar]: Installed jar `ftb-teams-neoforge-2101.1.12.jar`, read 2026-11-17.
[^meta]: `reference/mod-meta.json`: dependencies and required_by.
[^choices]: [How exclusive choices would work](/proposals/exclusive-choices.md), "The three stage stores" and "Who the choice belongs to".
