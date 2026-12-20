---
type: Pack System
title: The merchant
description: The fae merchant of stage 2, who ferries human-world components for the player's products: NPC implementation options, calling and dismissing him, multiplayer and gating. Nothing chosen yet.
tags: [npc, story, trading]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-26T21:11:49Z }
sources:
  - id: kubejs-jar
    resource: ../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: KubeJS 2101.7.2 jar (VillagerProfessionBuilder, KubeJSMenus, NativeEventWrapper; no entity builder, no villager trades event)
  - id: easynpc
    resource: https://modrinth.com/mod/easy-npc
    title: Easy NPC on Modrinth (7.17.0 for 1.21.1 NeoForge, 2026-10-21) and its wiki
  - id: entityjs
    resource: https://modrinth.com/mod/entityjs
    title: EntityJS 1.5.2 (2026-09-30), dependency ranges read from its jar
---

# Goal

In stage 2 a fae merchant contacts the player and ferries human-world components in exchange for products he trades to other fae (see [the vision](/design/vision.md)). The author wants at least him as an NPC, meaningful and not shoehorned.

# Options (research, 2026-10-24)

Nothing tested in game.

1. **No new mods: a protected villager.** Summon an invulnerable, AI-less villager with a custom name, a KubeJS-built profession (skin from the resource pack, so it's the author's art in the usual place) and trades written into its offers, filtered by the player's stages. KubeJS 7 can build professions but has no trade event or entity builder.[^kubejs-jar] Limits: the vanilla trade screen (two inputs, one output, no conditions), and "No Villager Trades" empties the offers of every `minecraft:villager` that has any, every 20 ticks, so a villager merchant loses its trades unless that function is overridden (its datapack function `sinyo.nvt:20t`: read from the No Villager Trades 4 jar's datapack, not run in game). It touches only `minecraft:villager`, so Easy NPC's entities are untouched; the pack now builds its NPCs on Easy NPC 7.18.0 ([custom NPCs](/playbooks/custom-npcs.md)).
2. **Easy NPC** (7.17.0 when this was researched; 7.18.0 installed, MIT code): an in-game editor, dialogue with conditions (items, scoreboard, advancements, tags), actions (commands, open trading, messages), up to 25 trades with restock.[^easynpc] Skins live in `config/easy_npc/skin/`, not the resource pack; one player trades at a time; invulnerability, per-player limits and KubeJS or EMI support unconfirmed. It updates often, so pin the version. A compat mod links its dialogue to FTB Quests.
3. **A custom entity:** EntityJS (KubeJS addon, in the pack since B-073, 2026-11-26, after the B-046 smoke test ran it in game; see [custom mobs](/world/creatures/custom-mob-engineering.md)) or a small Java mod (rough estimate 1.5k to 4k lines). Only if 1 and 2 feel shoehorned.[^entityjs]

Also seen: Without Honor: NPCs (1.0.0 released 2026-10-23 on Modrinth, closed source,[^research] features close to the brief: per-player reputation, gated trades, branching dialogue); worth a look once it matures. AI-chat NPC mods were ruled out: unpredictable for an authored story and dependent on outside services.

# Mechanics to settle

- **Calling:** a calling card item, ringing a bell, or a shrine block; or scheduled visits like the wandering trader's.
- **Dismissing:** a timer, or using the card again. Spawning him on demand avoids keeping chunks loaded.
- **Multiplayer:** stock is shared per entity in vanilla and in Easy NPC. For per-player trades, summon one merchant per caller, tag him with the caller, and gate his offers by that player's stages.
- **Protection:** invulnerable and without AI; how Create contraptions treat him is unconfirmed.
- **Trades in EMI:** EMI trade addons read vanilla trade tables, so trades written into an entity almost certainly won't show; mirror them in a guide book or EMI info.
- **Story delivery:** his dialogue (Easy NPC), quest text (FTB Quests, see the contracts decision in [the vision](/design/vision.md)), or a ledger book.

# Prototype

About an hour, no new mod: a card summons a protected villager with three trades, tagged to the caller, who leaves after a few minutes. It tests whether No Villager Trades strips the trades (its jar suggests it will: see [story delivery](/proposals/story-delivery.md)), whether EMI shows them, and what happens when two players call him. Then compare Easy NPC in a test instance (a new mod needs the author's approval).

# Open questions

- A physical NPC who visits, a shop block, or both? Do the nobles and rulers get NPCs too?
- Per-player or shared trades and progress on the server?
- KubeJS 7 entity creation: classes exist, methods not read (the gas rig summons entities by command instead). Right-click events are in [KubeJS hooks](/apis/kubejs-hooks.md) (`BlockEvents.rightClicked` and `ItemEvents.rightClicked` work in game, the gas screens and filters, 2026-11-21); stage checks are in [exclusive choices](/proposals/exclusive-choices.md) (read in the KubeJS and AStages jars, 2026-11-12, not run in game).

[^kubejs-jar]: Class list of the installed KubeJS jar.
[^research]: [NPC research file](../../reference/research/2026-10-24-npc-research.md), from the mod's Modrinth listing.
[^easynpc]: Easy NPC Modrinth page and GitHub wiki (BOs-Easy-NPC); the full NPC research is in the [research file](../../reference/research/2026-10-24-npc-research.md).
[^entityjs]: EntityJS jar: requires kubejs 2100.7.0-build.83 or newer, geckolib 4.8.2 or newer, Minecraft 1.21.x.
