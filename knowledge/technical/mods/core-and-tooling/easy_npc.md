---
title: "Easy NPC: Core"
summary: "NPC entities with dialogs, actions, trades and conditions, set up in game; the core of the Easy NPC set."
kind: reference
status: active
updated: 2026-12-30
---

# Easy NPC: Core

**Mod ID:** `easy_npc` `7.25.0` (`easy_npc-neoforge-1.21.1-7.25.0.jar`)

## What it adds

- NPC entities that look like players or many vanilla mobs (allay to zombie), with skins, poses and equipment: 76 `easy_npc:` entity types (75 without Easy Model Entities), among them `fairy`, `humanoid`, `villager`, `orc` and `doppler` (which borrows another entity's model).
- Presets: a whole NPC as one `.npc.snbt` text file, exported by command and loaded from data packs under `easy_npc/preset`.
- Dialogs with buttons; a button can run a command (with a permission level, and a config that blocks unsafe commands), open another named dialog, change a scoreboard or open a trading screen. Buttons and dialogs can carry conditions, among them player tag, scoreboard, advancement, team and an execution limit.
- Default presets in `data/easy_npc/default_preset/`, among them humanoid, villager, skeleton, orc, piglin, illusioner and **fairy** ones.
- 7.19 to 7.21: `SET_SKIN` and `OPEN_INVENTORY_SCREEN` actions and `/easy_npc skin set custom`; an Auto choice on the attack screen; NPCs no longer turn into vanilla mobs (lightning, drowning, freezing, zombie attacks) or spawn with random gear, babies or riders; right-clicking an NPC that has no actions while holding a gun fires the gun.

## Role in the pack

The author's choice for the pack's NPCs, as text presets (2026-11-21); whether the Merchant himself is one is open. It comes with [EasyNPC x FTB Quests Compat](../../../archive/mods-legacy/easynpc_ftbq_compat.md) tying their dialogs to [FTB Quests](ftbquests.md); see [story delivery](../../../gameplay/story/merchant-and-delivery.md) and [exclusive choices](../../../gameplay/progression/contracts-and-choices.md). How to build and ship them: [custom NPCs](../../../guides/custom-npcs/index.md).

## Dependencies

- **Optional:** [Easy Model Entities](../../../archive/mods-legacy/easy_model_entities.md) `[2.6.0,3.0.0)`, installed 2026-11-20 (2.6.0); with it, Easy NPC adds an Easy Model NPC type that renders Blockbench models.
- **Required by:** [Easy NPC](../../../archive/mods-legacy/easy_npc_bundle.md) (the bundle), [Easy NPC: Config UI](../../../archive/mods-legacy/easy_npc_config_ui.md), [EasyNPC x FTB Quests Compat](../../../archive/mods-legacy/easynpc_ftbq_compat.md).

## Config

Its configs live in `minecraft/config/easy_npc/`, in git since `2533dbf`: `security.cfg`, `spawner_type.cfg`, `dialog_options.cfg`, `render_entity_type_support.cfg`, `remote_texture.cfg`, `npc_base.cfg`, `storage.cfg` and the client's `dialog_client.cfg`, `highlight_client.cfg`, `name_tag_client.cfg` and `speech_bubble_client.cfg`, read only at startup. Custom skins go in `skin/<type>/` (its templates are tracked too) and custom presets in `preset/` there. 7.21.0 added an `OPEN_INVENTORY_ACTION` permission to `security.cfg`, written as `CREATIVE_PLAYER` by the first launch on 7.21.0 (2026-11-26), and a new `custom_skin.cfg` that shares the server's custom skins with players who lack them (`shareServerSkins`, `downloadServerSkins`, kept in memory only, and `serverSkinCompressionLevel` 9).

## Integration points

- [Iris](../performance/iris.md): a compat package for Iris. `IrisManager` asks Iris's API by reflection whether a shader pack is in use; only `SpeechBubbleRenderer.drawBubble` calls it, and then draws the speech bubble depth-tested instead of the normal way. Read from the easy_npc 7.18.0 jar's bytecode (2026-11-25), not seen in game.
- [Easy Model Entities](../../../archive/mods-legacy/easy_model_entities.md): compat classes add the Easy Model NPC type when it is loaded.
- Also has compat for Cobblemon, and data for Armourer's Workshop and Easy Mob Farm, none of which are in the pack.

## Test pack

`test`: adds entities.

## Open questions

- None open.

## Sources

- Read in `7.18.0` (2026-11-17 and -20) and the changelogs up to `7.21.0`, not reread since; installed version: `reference/modlist.csv`.
