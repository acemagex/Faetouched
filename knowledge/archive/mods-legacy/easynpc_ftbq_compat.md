---
type: Mod
title: EasyNPC x FTB Quests Compat
description: Links Easy NPC and FTB Quests: a quest task completed by talking to an NPC, and NPC dialogues chosen by quest progress.
resource: https://modrinth.com/mod/tJfPbrsT
tags: [pack-tooling]
mods: { easynpc_ftbq_compat: "1.0.2" }
integrates: [easy_npc, easy_npc_config_ui, ftbquests]
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/easynpc-x-ftb-quests-compat-neoforge-1.21.1-1.0.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml and classes, read 2026-11-17
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, Modrinth summary)
  - id: choices
    resource: /proposals/exclusive-choices.md
    title: How exclusive choices would work (Fable week F5), the compat read in the installed jar 2026-11-12
---

# What it adds

- An FTB Quests task completed when a player opens a given dialog of a given NPC (`EasyNPCTask`).[^jar][^choices]
- Dialog rules: an NPC picks its dialog by a quest's state (completed, started, startable or not completed), by priority.[^choices]
- A per-NPC quest setup screen and a condition command for inventories.[^jar]

# Role in the pack

Installed with [Easy NPC](/mods/easy_npc_bundle.md) and [FTB Quests](/mods/ftbquests.md) for the story's NPCs. [Exclusive choices](/proposals/exclusive-choices.md) uses it to ask a choice's question through an NPC's dialog buttons.[^choices]

# Dependencies

- **Requires:** [Easy NPC: Core](/mods/easy_npc.md), [Easy NPC: Config UI](/mods/easy_npc_config_ui.md), [FTB Library](/mods/ftblibrary.md), [FTB Quests](/mods/ftbquests.md), [FTB Teams](/mods/ftbteams.md).[^meta]

# Config

None found in the jar.

# Integration points

- [FTB Quests](/mods/ftbquests.md): the NPC task type and quest-state dialog rules.[^jar]
- [Easy NPC: Core](/mods/easy_npc.md) and [Easy NPC: Config UI](/mods/easy_npc_config_ui.md): the NPCs and dialogs it reads, and its setup screen.[^jar]
- Hiding the losing button of a choice: Easy NPC's own button conditions can do it. `dialog_options.cfg`'s `buttonConditionMode=HIDE` hides a button whose condition fails (the pack has `LOCK`, so a failed condition shows a locked button; a button condition locked a button in game, the author, 2026-11-21). A button condition on a player tag the choice sets should hide the losing button in HIDE mode: untested, and HIDE is pack-wide.

# Test pack

`full`: adds no blocks, items, fluids or entities.

# Open questions

- Whether a dialog rule of this compat can hide the losing button of a choice (a button condition can, see "Integration points"); [exclusive choices](/proposals/exclusive-choices.md) leaves it to a test.

[^jar]: Installed jar `easynpc-x-ftb-quests-compat-neoforge-1.21.1-1.0.2.jar`, read 2026-11-17: class names and metadata.
[^meta]: `reference/mod-meta.json`: dependencies and description.
[^choices]: [How exclusive choices would work](/proposals/exclusive-choices.md), its `[^compat]` footnote and "Asking the question (Easy NPC)".
