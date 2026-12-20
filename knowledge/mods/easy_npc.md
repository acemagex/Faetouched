---
type: Mod
title: "Easy NPC: Core"
description: NPC entities with dialogs, actions, trades and conditions, set up in game; the core of the Easy NPC set.
resource: https://modrinth.com/mod/Epm6R3P2
tags: [pack-tooling, adventure]
mods: { easy_npc: "7.22.2" }
integrates: [iris, easy_model_entities]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/easy_npc-neoforge-1.21.1-7.21.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml, classes and data, read 2026-11-17 and 2026-11-20
  - id: wiki
    resource: ../../reference/research/2026-11-20-easy-npc-wiki.md
    title: Research notes from the Easy NPC and Easy Model Entities wikis, 2026-11-20
  - id: dump
    resource: ../../reference/dumps/entity_type.txt
    title: Entity type registry dump
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, required_by, compat folders, Modrinth summary)
  - id: choices
    resource: /gameplay/progression/contracts-and-choices.md
    title: How exclusive choices would work (Fable week F5), Easy NPC Core read in the installed jar 2026-11-12
  - id: cl
    resource: https://modrinth.com/mod/Epm6R3P2/changelog
    title: Easy NPC 7.19.0 to 7.21.0 changelogs, read 2026-11-26
---

# What it adds

- NPC entities that look like players or many vanilla mobs (allay to zombie), with skins, poses and equipment: 76 `easy_npc:` entity types (75 without Easy Model Entities), among them `fairy`, `humanoid`, `villager`, `orc` and `doppler` (which borrows another entity's model).[^dump][^wiki]
- Presets: a whole NPC as one `.npc.snbt` text file, exported by command and loaded from data packs under `easy_npc/preset`.[^jar][^wiki]
- Dialogs with buttons; a button can run a command (with a permission level, and a config that blocks unsafe commands), open another named dialog, change a scoreboard or open a trading screen. Buttons and dialogs can carry conditions, among them player tag, scoreboard, advancement, team and an execution limit.[^choices]
- Default presets in `data/easy_npc/default_preset/`, among them humanoid, villager, skeleton, orc, piglin, illusioner and **fairy** ones.[^jar]
- 7.19 to 7.21: `SET_SKIN` and `OPEN_INVENTORY_SCREEN` actions and `/easy_npc skin set custom`; an Auto choice on the attack screen; NPCs no longer turn into vanilla mobs (lightning, drowning, freezing, zombie attacks) or spawn with random gear, babies or riders; right-clicking an NPC that has no actions while holding a gun fires the gun.[^cl]

# Role in the pack

The candidate for the story's NPCs (the Merchant, the nobles), with [EasyNPC x FTB Quests Compat](/archive/mods-legacy/easynpc_ftbq_compat.md) tying their dialogs to [FTB Quests](/mods/ftbquests.md); see [story delivery](/gameplay/story/merchant-and-delivery.md) and [exclusive choices](/gameplay/progression/contracts-and-choices.md). Nothing decided. How to build and ship them: [custom NPCs](/playbooks/custom-npcs.md).

# Dependencies

- **Optional:** [Easy Model Entities](/archive/mods-legacy/easy_model_entities.md) `[2.6.0,3.0.0)`, installed 2026-11-20 (2.6.0); with it, Easy NPC adds an Easy Model NPC type that renders Blockbench models.[^jar][^wiki]
- **Required by:** [Easy NPC](/archive/mods-legacy/easy_npc_bundle.md) (the bundle), [Easy NPC: Config UI](/archive/mods-legacy/easy_npc_config_ui.md), [EasyNPC x FTB Quests Compat](/archive/mods-legacy/easynpc_ftbq_compat.md).[^meta]

# Config

Its configs live in `minecraft/config/easy_npc/`, in git since `2533dbf`:[^tree] `security.cfg`, `spawner_type.cfg`, `dialog_options.cfg`, `render_entity_type_support.cfg`, `remote_texture.cfg`, `npc_base.cfg`, `storage.cfg` and the client's `dialog_client.cfg`, `highlight_client.cfg`, `name_tag_client.cfg` and `speech_bubble_client.cfg`, read only at startup. Custom skins go in `skin/<type>/` (its templates are tracked too) and custom presets in `preset/` there.[^wiki] 7.21.0 added an `OPEN_INVENTORY_ACTION` permission to `security.cfg`, written as `CREATIVE_PLAYER` by the first launch on 7.21.0 (2026-11-26), and a new `custom_skin.cfg` that shares the server's custom skins with players who lack them (`shareServerSkins`, `downloadServerSkins`, kept in memory only, and `serverSkinCompressionLevel` 9).[^cl]

# Integration points

- [Iris](/mods/iris.md): a compat package for Iris. `IrisManager` asks Iris's API by reflection whether a shader pack is in use; only `SpeechBubbleRenderer.drawBubble` calls it, and then draws the speech bubble depth-tested instead of the normal way. Read from the easy_npc 7.18.0 jar's bytecode (2026-11-25), not seen in game.[^meta][^jar]
- [Easy Model Entities](/archive/mods-legacy/easy_model_entities.md): compat classes add the Easy Model NPC type when it is loaded.[^jar]
- Also has compat for Cobblemon, and data for Armourer's Workshop and Easy Mob Farm, none of which are in the pack.[^jar]

# Test pack

`test`: adds entities.

# Open questions

- None open.

[^jar]: Installed jar `easy_npc-neoforge-1.21.1-7.18.0.jar`, read 2026-11-17: dependency list, packages and data folders; 2026-11-20: the `easy_model_entities` version range, `DataPresetDataFiles` (paths `easy_npc/preset` and `preset`).
[^wiki]: [Research notes](../../reference/research/2026-11-20-easy-npc-wiki.md) from the Easy NPC wiki at commit cc0b4003.
[^tree]: `git ls-tree HEAD minecraft/config/easy_npc/`, 2026-11-20: the eleven `.cfg` files and the `skin` folder.
[^dump]: `reference/dumps/entity_type.txt`: 76 entries in the `easy_npc` namespace since Easy Model Entities came in (2026-11-21), the 76th being `easy_npc:easy_model_entities_npc`, with the item `easy_npc:easy_model_entities_npc_spawn_egg`.
[^meta]: `reference/mod-meta.json`: required_by, compat folders and Modrinth summary.
[^choices]: [How exclusive choices would work](/gameplay/progression/contracts-and-choices.md), "Asking the question (Easy NPC)" and its `[^easynpc]` footnote.
[^cl]: Easy NPC 7.19.0 to 7.21.0 changelogs on Modrinth, read 2026-11-26; config entries as written by the first launch on the new version.
