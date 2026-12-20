---
type: Pack System
title: Contracts
description: Deals with the fae as FTB Quests quests that grant AStages stages, with mutually exclusive questlines; what the mods support, the exploits and their fixes, and what the exclusive-choices proposal (F5) corrected on 2026-11-12.
tags: [progression, quests, gating, story]
status: draft
mods: { astages: "2.5.3-1.21.1", astages_ftbquests: "2.1.0-1.21.1", kubejs: "2101.7.2-build.381", ftbquests: "2101.1.41", ftbteams: "2101.1.12", ftblibrary: "2101.1.41", ftbxmodcompat: "21.1.15" }
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:10Z }
sources:
  - id: choices
    resource: /proposals/exclusive-choices.md
    title: How exclusive choices would work (Fable week F5), read in the installed AStages, addon, FTB Quests, FTB Teams and KubeJS jars 2026-11-12
  - id: astages-jar
    resource: ../../minecraft/mods/astages-2.5.3-1.21.1.jar
    title: Installed AStages jar (restriction kinds, KubeJS plugin, EMI/JEI/Jade plugins, mods.toml)
  - id: ftbq-src
    resource: https://github.com/FTBTeam/FTB-Quests
    title: FTB Quests source for 1.21.1 (Quest.java, Excludable.java, TeamData.java, ServerQuestFile.java; commit da11611)
  - id: addon
    resource: https://modrinth.com/mod/astages-ftb-quests
    title: AStages - FTB Quests Addon 2.1.0-1.21.1 (2026-07-07) and its source
  - id: astages-wiki
    resource: https://github.com/Alessandro-Casale/AStages/wiki
    title: AStages wiki (recipe gating covers vanilla recipe types only)
  - id: ftbteams-src
    resource: https://github.com/FTBTeam/FTB-Teams
    title: FTB Teams source at 2101.1.11 (ServerConfig.java, max_party_size)
---

# Goal

Contracts are the player's deals with the fae (see [the vision](/design/vision.md)). The author's choice (2026-10-24): FTB Quests quests whose completion grants AStages stages through the AStages - FTB Quests addon, not physical contract items, which would be tedious and exploitable. Stages gate what a player can access. Questlines can be mutually exclusive: a player picks path X or Y until they converge at the endgame. Players will try every exploit.

# Corrections (2026-11-12)

[How exclusive choices would work](/proposals/exclusive-choices.md) (F5) read the installed jars and found three things below wrong; the lines are corrected in place:[^choices]

- **The addon is installed** (2.1.0, since 2026-11-12; FTB Quests 2101.1.38 since 2026-11-04), and its rewards will probably fail when claimed: they define `claim` returning nothing where FTB Quests 2101.1.38 expects true or false. Not yet tested in game (the prototype's test plan, Part 0).
- **The KubeJS calls are static calls on `AStages`** (`AStages.addStageToPlayer(player, stage)`, `AStages.playerHasStage(player, stage)`, `AStages.addStageToServer(stage)`), not a holder object.
- **A team choice can reach AStages, if an addon claim works:** the addon's "AStages Player" reward grants the stage to every member of the claimer's FTB team, offline members included. Until a claim has been seen to work, the bridge is a script or a Command reward running `/astages add`. FTB Quests' own Stage reward writes KubeJS stages or FTB team stages, never AStages stages.

# What the mods support (research, 2026-10-24)

Read from source and jars; nothing run in game.

- **Exclusive branching is native in FTB Quests** (from 2101.1.7): the quest setting `max_completable_dependents` set to 1 on a fork quest means once one following quest is completed, the others can't progress or complete, recursively down the losing branch. A file setting hides excluded questlines (off by default). A convergence quest whose dependency mode is "one completed" merges the paths again.[^ftbq-src]
- **The addon** adds two reward types, player and server stage, each able to grant or remove a stage; the player reward acts on every member of the claimer's FTB team, if a claim works at all.[^choices] It adds no stage task and no stage-based visibility: the quest chain is the source of truth, or a KubeJS custom task checks a stage.[^addon]
- **AStages** gates 13 kinds of thing: crops, dimensions, effects, enchantments, items, loot, mobs, ores, pets, recipes, regions, screens and structures. EMI, JEI and Jade hide gated things per player. Stages belong to a player or the whole server; AStages itself has no team scope (the addon's player reward, if a claim works, gives each team member their own player stage).[^choices] A gated item can't be picked up, stored, used or placed by a player without the stage, so a friend's hand-off doesn't help.[^astages-jar]
- **KubeJS:** AStages exposes static add, remove and check calls (`AStages.addStageToPlayer`, `AStages.playerHasStage`, `AStages.addStageToServer` and their siblings), and stage added and removed events.[^choices] FTB Quests gets KubeJS events (custom tasks and rewards, completed, started) only through FTB XMod Compat; completion and claims can't be cancelled from a script.

# Limits that shape the design

- **AStages recipe gating covers vanilla recipe types only** (crafting, furnaces, smithing, campfire, stonecutter, crafter).[^astages-wiki] Create and Multiblocked2 machine recipes aren't gated by stage. In an automation pack, gate the machines instead: their items, screens, regions and dimensions. Its wiki names a "Recipe Machine Stages" mod, not checked.
- **Pipes carry gated items:** hoppers, belts and pipes still move them (inferred from source).

# Exploits and fixes

| Exploit | Fix |
|---|---|
| Two players on opposite paths join one FTB party: joining merges completed quests and claimed rewards, giving the team both paths, and each member can claim the path they skipped (from source, not reproduced) | Set FTB Teams `max_party_size` to 1 in `config/ftbteams-server.snbt` (from Teams 2101.1.11)[^ftbteams-src] |
| A player gains both path stages some other way | A KubeJS rule on stage added: revoke `path_x` if the player holds `path_y`, and the reverse; shared content uses a separate convergence stage |
| Repeating a contract for its reward | Keep "can repeat" off on contract quests |
| An admin resets quest progress, but the stage stays | Remove stages with a remove-stage reward or the AStages command |
| Editing quests | `/ftbquests` commands need operator level 2 or an FTB Ranks node |

# Versions

FTB Quests is on CurseForge only. FTB Quests 2101.1.37 (2026-10-23) changed the reward claim method the addon overrides, so the addon will probably fail when a stage reward is claimed (inferred from the source change; the bytecode of the installed 2101.1.38 and addon 2.1.0 confirms the signature mismatch on 2026-11-12, and a claim has not been tried in game).[^choices] Installed now: FTB Quests 2101.1.38, FTB Library 2101.1.39, FTB Teams 2101.1.12, FTB XMod Compat 21.1.14 (since 2026-11-04) and the addon 2.1.0 (since 2026-11-12). If a claim fails, one fallback is pinning FTB Quests to 2101.1.36 (with FTB Library 2101.1.36, FTB Teams 2101.1.11, FTB XMod Compat 21.1.13), which now means downgrading four installed mods: unchecked, and a mod change for the author to approve.[^choices]

**Sides.** `reference/modlist.csv` lists AStages as server-side, but its jar declares both sides and has client parts, so it must be on clients. That side comes from Prism's CurseForge metadata, which is wrong in general (FTB Quests and Twilight Forest say server too); the tester pack writes every mod as side both, so AStages reaches clients ([decision 0014](/decisions/0014-tester-pack-on-packwiz.md), 2026-11-23). Real sides matter only for a future server release.

# Open questions

- Does an addon reward claim actually fail on FTB Quests 2101.1.38? Test it first (`prototypes/exclusive-choices/README.md`, Part 0).
- Whether stages survive death; whether gated items already held are dropped.
- Per-player progress only (party size 1), or shared progress some other way for friends who play together?
- How to gate Create and Multiblocked2 machine recipes per player, if machine gating isn't enough.

[^ftbq-src]: `Quest.java`, `Excludable.java`, `TeamData.java`; convergence fix in 2101.1.10; party merge in `ServerQuestFile.playerChangedTeam`.
[^addon]: Full report in the [research file](../../reference/research/2026-10-24-astages-ftbq.md). Addon source: `astages_ftbquests`, requires astages 2.0.0 or newer and ftbquests 2101.1.0 or newer.
[^astages-jar]: Restriction classes, KubeJS plugin and integration plugins in the jar; item restriction defaults.
[^astages-wiki]: AStages wiki, recipe section.
[^choices]: [How exclusive choices would work](/proposals/exclusive-choices.md): "Why now", "The three stage stores", "Recommendation" and its footnotes `addon`, `astages-kjs` and `ftbq-stage` (sources `addon-jar`, `astages-jar`, `ftbq-jar`).
[^ftbteams-src]: `ServerConfig.java` in the FTB Teams 2101.1.11 source.
