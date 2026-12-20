---
type: Mod
title: "Easy NPC: Config UI"
description: The in-game editor screens for Easy NPC (dialogs, actions, skins, presets), with an NPC wand and a preset browser item.
resource: https://modrinth.com/mod/uTGjf7vA
tags: [pack-tooling]
mods: { easy_npc_config_ui: "7.22.2" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/easy_npc_config_ui-neoforge-1.21.1-7.21.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml and packages, read 2026-11-17 and 2026-11-20
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, required_by, Modrinth summary)
---

# What it adds

- A configuration UI for [Easy NPC: Core](/mods/easy_npc.md), so players and pack makers set NPCs up in game; its packages hold editor, preset, custom and screen code.[^meta][^jar]
- Two items: an Easy NPC wand and a preset browser (`configui/item/ModItems`, with models and textures).[^jar]

# Role in the pack

Part of the Easy NPC set; see [Easy NPC: Core](/mods/easy_npc.md).

# Dependencies

- **Requires:** [Easy NPC: Core](/mods/easy_npc.md).[^meta]
- **Required by:** [Easy NPC](/mods/easy_npc_bundle.md) (the bundle), [EasyNPC x FTB Quests Compat](/mods/easynpc_ftbq_compat.md).[^meta]
- **Optional / integrates with:** [Easy Model Entities](/mods/easy_model_entities.md) `[2.6.0,3.0.0)`, loaded after it; with it, the model screen for Easy Model NPCs lists EME's profiles.[^meta][^jar]

# Config

None of its own found.

# Integration points

- None found outside the Easy NPC set.[^jar] Its Easy Model Entities screen (`EasyModelEntitiesModelConfigurationScreen`) reaches EME only through Easy NPC: Core and calls no EME class, so `integrates` stays empty.[^jar]

# Test pack

`test`: adds items.

# Open questions

- Who may open the editor on a server (operators only, or any player) was not checked.

[^jar]: Installed jar `easy_npc_config_ui-neoforge-1.21.1-7.18.0.jar`, read 2026-11-17. 2026-11-20: `META-INF/neoforge.mods.toml` declares `easy_model_entities` optional `[2.6.0,3.0.0)`, ordering AFTER; `EasyModelEntitiesModelConfigurationScreen` calls Core's `IntegrationRegistry.getModels("easy_model_entities")` and no `de/markusbordihn/easymodelentities/` class.
[^meta]: `reference/mod-meta.json`: dependencies, required_by and Modrinth summary.
