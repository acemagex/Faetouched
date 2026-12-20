---
type: Proposal
title: How exclusive choices would work
description: How to build "choose A or B, never both, many times, then everything at the end" (F5). FTB Quests decides and records each choice, the Astages addon's reward (or a KubeJS bridge, if the addon fails on this FTB Quests version) turns it into an Astages stage, and a path token carries the lock into Create and MMR recipes. Recommends per-team choices, soft locks and EMI showing locked recipes; lists the seven mechanics the plotline may use.
tags: [progression, gating, quests, story, emi]
status: draft
mods: { astages: "2.5.3-1.21.1", astages_ftbquests: "2.1.0-1.21.1", ftbquests: "2101.1.41", ftblibrary: "2101.1.41", ftbteams: "2101.1.12", ftbxmodcompat: "21.1.15", easy_npc: "7.22.2", easynpc_ftbq_compat: "1.0.2", kubejs: "2101.7.2-build.381", emi: "1.1.24+1.21.1+neoforge", create: "6.0.10" }
files: [../../prototypes/exclusive-choices/README.md, ../../prototypes/exclusive-choices/server_scripts/exclusive_choices.js, ../../prototypes/exclusive-choices/client_scripts/exclusive_choices_info.js]
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:09Z }
sources:
  - id: astages-jar
    resource: ../../minecraft/mods/astages-2.5.3-1.21.1.jar
    title: Installed Astages jar (KubeJSServerUtils, AKubeJSPlugin, KubeJSStageEvents, astages.mixins.json, ACraftingMenu, ACrafterBlock, AAbstractFurnaceBlockEntity, ABaseItemRestriction, EmiRecipeStagesPlugin, AInternalPlugin, AStagesClient, StageCommands, ServerCommands), read 2026-11-12
  - id: addon-jar
    resource: ../../minecraft/mods/astages_ftbquests-2.1.0-1.21.1.jar
    title: Installed AStages - FTB Quests Addon jar, added 2026-11-12 (APlayerReward, AServerReward, AGenericReward, AFTBTeamsUtils, RegisterEvents, lang file), read 2026-11-12
  - id: ftbq-jar
    resource: ../../minecraft/mods/ftb-quests-neoforge-2101.1.39.jar
    title: Installed FTB Quests jar (Quest, Excludable, TeamData, StageReward, StageTask, CommandReward, Reward, QuestObjectBase), read 2026-11-12
  - id: ftblib-jar
    resource: ../../minecraft/mods/ftb-library-neoforge-2101.1.40.jar
    title: Installed FTB Library jar (StageHelper, EntityTagStageProvider), read 2026-11-12
  - id: ftbteams-jar
    resource: ../../minecraft/mods/ftb-teams-neoforge-2101.1.12.jar
    title: Installed FTB Teams jar (TeamStagesHelper), read 2026-11-12
  - id: xmod-jar
    resource: ../../minecraft/mods/ftb-xmod-compat-neoforge-21.1.14.jar
    title: Installed FTB XMod Compat jar (StagesSetup, KubeJSStageProvider, FTBXModConfig, FTBQuestsKubeJSEvents, FTBQuestsKubeJSPlugin, QuestObjectCompletedKubeEvent), read 2026-11-12
  - id: easynpc-jar
    resource: ../../minecraft/mods/easy_npc-neoforge-1.21.1-7.21.0.jar
    title: Installed Easy NPC Core jar (ActionDataType, ConditionType, PlayerTagCondition, CommandExecutor, ActionDataEntry), read 2026-11-12
  - id: compat-jar
    resource: ../../minecraft/mods/easynpc-x-ftb-quests-compat-neoforge-1.21.1-1.0.2.jar
    title: Installed EasyNPC x FTB Quests Compat jar (EasyNPCTask, DialogRule, RuleCondition), read 2026-11-12
  - id: kubejs-jar
    resource: ../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: Installed KubeJS jar (Stages, TagWrapperStages, PlayerEvents, StageChangedEvent, KubeJSCommands, AddInformationKubeEvent, integration/emi), read 2026-11-12
  - id: configs
    resource: ../../minecraft/config/create-server.toml
    title: Pack configs read 2026-11-12 (create-server.toml here; ftbxmodcompat.snbt, ftbteams-server.snbt and easy_npc/security.cfg in the main folder, not yet in git)
  - id: vision
    resource: /design/vision.md
    title: Faetouched vision (stages, audience, pillar 5, the contracts open question)
  - id: contracts
    resource: /systems/contracts.md
    title: Contracts (the author's choice, exploits, the addon that is not installed)
  - id: gating
    resource: /proposals/progression-gating.md
    title: How the player moves between stages (the graph locks, a stage signals; world-wide)
---

> **Engine change (2026-11-20):** where this proposal names MMR or MMR Create, read Multiblocked2: [decision 0013](/decisions/0013-factories-use-mbd2.md) replaced them. Multiblocked2 has no built-in structure actions or experience, loot table and command outputs, which MMR had; those need scripts ([MBD2 machines](/apis/mbd2-machines.md)).

# What to decide

How a choice between two recipe sets is recorded, enforced and shown, so that the branching plotline (F6, not yet written) can be written only from mechanics that work. Three things: what carries the choice, how hard the lock is, and whether EMI shows what a player has not chosen. Everything below was read in the installed jars on 2026-11-12. **Nothing was run in game**; the [prototype](../../prototypes/exclusive-choices/README.md) is the test.

# Why now

The vision wants mutually exclusive questlines that converge at the endgame,[^vision] and the mods for it are now installed. Two things in [contracts](/systems/contracts.md) no longer hold and change the design:

- **The Astages - FTB Quests addon (2.1.0) was installed on 2026-11-12, and will probably fail when a reward is claimed.** Its two rewards define `claim` returning nothing; FTB Quests 2101.1.38 declares `claim` returning true or false, so the addon's classes don't supply the method the quest book calls (read in both jars; the game starts with it, and no reward has been claimed yet).[^addon] Contracts predicted this for 2101.1.37 and later.[^contracts] Until a claim is tested, the design can't rest on it.
- **FTB Quests' own Stage reward does not reach Astages** (see "The three stage stores"), so it is no substitute.
- **The KubeJS calls are now confirmed** and are not the ones the earlier research guessed: they are `AStages.addStageToPlayer(player, stage)`, `AStages.playerHasStage(player, stage)`, `AStages.addStageToServer(stage)` and so on, not a holder object.[^astages-kjs]

# What the jars show

## The three stage stores

"Stage" means three different things in this pack, and only one of them locks anything.

| Store | Who writes it | Who reads it | Scope |
|---|---|---|---|
| Astages stages | `/astages`, the `AStages` binding | Every Astages lock; EMI hiding | Player, or the whole server |
| KubeJS stages, which are vanilla player tags[^kjs-stages] | FTB Quests' Stage reward (FTB XMod Compat picks "KubeJS Stages" by default),[^xmod] `/kubejs stages add`, `/tag` | FTB Quests' Stage task, Easy NPC's player-tag condition,[^easynpc] `PlayerEvents.stageAdded` | Player |
| FTB Teams team stages | A Stage reward marked "team reward"[^ftbq-stage] | A Stage task marked "team stage" | FTB team |

So an FTB Quests Stage reward sets a player tag, and Astages never hears of it. FTB XMod Compat does not bridge to Astages: its stage choices are `kubejs`, `gamestages` and `vanilla`.[^xmod] There are three bridges:

- **The addon's rewards, if they work:** "AStages Player" adds or removes an Astages stage for **every member of the claimer's FTB team, offline members included** (it walks the team's member list by ID); "AStages Server" sets a server stage.[^addon] On paper it is the best bridge: the only one that gives a whole team its stage in one claim. It adds no task and no stage-based visibility.
- **A script bridge:** `PlayerEvents.stageAdded` fires when a KubeJS stage is added through KubeJS,[^kjs-stages] and the handler calls `AStages.addStageToPlayer`. The prototype does this.
- **A command reward:** FTB Quests' Command reward runs a command with a set permission level and swaps `{p}` for the player's name,[^ftbq-cmd] so it can run `/astages add` directly.

## Exclusive branches (FTB Quests)

- A quest has `max_completable_dependents`. `TeamData.isExcludedByOtherQuestline` then marks the losing quests, and a locked quest reports "excluded".[^ftbq-excl] The quest file has a setting to hide excluded quests.
- Quest progress belongs to an FTB team (`TeamData`), so **a choice made in the quest book is per team by nature**. A player alone is a team of one.
- A reward that is not a team reward is claimed by each member, so each member can run their own Command or Stage reward.[^ftbq-stage] An auto-claim reward that is not a team reward is claimed at completion for online members only (`TeamData.checkAutoCompletion`), and `ServerQuestFile.checkQuestBookOnLogin` reruns that for every quest at login, so an offline member gets it on their next login (read in the FTB Quests 2101.1.38 jar, 2026-11-25, not run in game; Part 1 of the prototype with a second account would confirm it).
- `FTBQuestsEvents.completed` reaches KubeJS with the quest's ID or its tags as the target, and gives the online team members.[^xmod-kjs]

## Locks (Astages)

- **Recipe locks cover vanilla recipe types only.** The mixins are on the crafting menu, furnaces, campfire, smithing, stonecutter and the vanilla Crafter.[^astages-mixins] There is none for Create or MMR.
- A lock is checked against the server's stages and the player's together (`serverAndPlayer`),[^astages-check] so the same lock serves per-player and world-wide play.
- Blocks with no player (a furnace, a vanilla Crafter) are checked against the stages of the player recorded as the block's owner.[^astages-check]
- **A likely leak:** Create's Mechanical Crafter also makes ordinary crafting recipes (`allowRegularCraftingInCrafter = true` in the pack's config),[^configs] and Astages has no hook on it, so a locked crafting recipe can probably be made there (inference; step 7 of the test).
- **Item locks are hard:** by default a locked item can't be picked up, kept, equipped, placed or used, and each of those can be allowed again per lock (`allowPickup()`, `allowInventoryStorage()`, `showInRecipeViewer()` and others).[^astages-item]
- One lock names one stage. "Everything at the end" therefore means granting every path stage, not adding a master stage.

## Asking the question (Easy NPC)

- A dialog button can run a command (with a permission level, and a config that blocks unsafe commands), open another named dialog, or change a scoreboard; a button or dialog can carry conditions, among them player tag, scoreboard and an execution limit.[^easynpc]
- The compat mod adds an FTB Quests task that completes when a named dialog of a given NPC is opened, and rules that pick an NPC's dialog from a quest's state: completed, started, startable or not completed.[^compat]
- So an NPC can ask, and the quest book can record: the button opens dialog `smith_a`, the task completes quest "Smith A", and FTB Quests excludes "Smith B".

## EMI

- With Astages' viewer integration on, locked recipes are removed from EMI and locked items hidden, and EMI reloads when a stage with recipe locks arrives.[^astages-emi]
- A recipe lock has no "show anyway" setting; items have `showInRecipeViewer()`.[^astages-item] The client setting `Recipe Viewer = NONE` switches all hiding off.[^astages-emi]
- KubeJS can add information lines to an item's EMI page (`AddInformationKubeEvent.add`).[^kjs-emi] They are fixed text, not per player.

# The mechanics the plotline may use

Each is built from calls read in the jars. "Reach" is which recipes it can gate.

| # | Mechanic | Reach | Scope | Leaks | EMI |
|---|---|---|---|---|---|
| M1 | **Quest fork:** `max_completable_dependents` 1 on the quest before the two options | The choice itself | Team | Two players on opposite paths merging into one party[^contracts] | n/a |
| M2 | **Stage bridge:** quest reward to Astages stage. By the addon's reward if a claim works (then the whole team gets it); otherwise by script or Command reward | Carries M1 to the locks | Team or server (addon); player or server (script) | None found | n/a |
| M3 | **Recipe lock:** Astages lock on crafting-table, furnace, smithing and stonecutter recipes | Vanilla types only | Player or server | Mechanical Crafter (probable); a friend crafts it for you | Hidden, or shown with `NONE` |
| M4 | **Path token:** set A's Create and MMR recipes need an item that only path A can make (its recipe is M3-locked) or that only the path's quest hands out | Every recipe type | Whoever holds tokens | Tokens can be handed over | Everything shows; the token in the recipe explains the lock |
| M5 | **Item lock:** Astages lock on a set's key machine or item | Any item | Player or server | Pipes and belts still move it (inferred)[^contracts] | Hidden unless `showInRecipeViewer()` |
| M6 | **NPC question:** Easy NPC dialog buttons completing an Easy NPC quest task | The choice itself | Team, through M1 | The losing button stays visible unless a dialog rule hides it (to test) | n/a |
| M7 | **End unlock:** one last quest whose reward grants every path stage and hands out or unlocks every token | All of the above | As M2 | None | Everything shows |

Not workable, so not for the plotline:

- Locking a Create or MMR **recipe** per player. Nothing installed can; only the machine's item (M5) or an ingredient (M4) can be gated.
- Using FTB Quests' Stage reward **alone** to unlock anything in Astages.
- FTB team stages as locks. Astages has no team scope; a team choice has to be turned into player stages (the addon's player reward does it for the whole team; without it, M2 with each member claiming) or a server stage.
- The addon's rewards, **until one claim has been seen to work** on FTB Quests 2101.1.38. F6 should write "M2" and not name the bridge.

# Options

## Who the choice belongs to

| Scope | How | The catch |
|---|---|---|
| Per player | Party size 1 (`max_party_size` is 0, no limit, today);[^configs] Astages player stages | Friends who build together hold different halves, and with soft locks hand each other everything, so "never both" holds only on paper |
| Per team | One FTB party per group; M1 decides once; the addon's player reward gives every member the stage at once, or without it each member's own claim does | Merging parties after choosing opposite paths gives both;[^contracts] a member who joins the party later holds no stage either way; without the addon an offline member gets the stage on their next claim (to test) |
| World-wide | Server stages (`AStages.addStageToServer`); the first pick decides for all | One player can decide for everyone; the script must refuse a second pick, since quest books of separate teams don't know about each other |

## How hard the lock is

- **Soft (M3 + M4):** you can't make the other set's things, but you can use and hold them. A friend on the other path, or the Mechanical Crafter, gets round it.
- **Hard (M5 added):** you can't even hold the other set's key items. Nothing leaks by hand, but a builder can't be handed a block, which [progression gating](/proposals/progression-gating.md) already counted against stages.[^gating]

## What EMI shows (pillar 5)

- **Hide:** Astages' default. A player sees only their own path until the end. It is the stronger story (the road not taken is unknown) and it breaks pillar 5 as written: "one recipe viewer shows all pack content".[^vision]
- **Show locked:** `Recipe Viewer = NONE` in the pack's Astages client config, with an EMI info line on each path item naming its path. Everything is discoverable; the lock is explained, not hidden. The cost is that EMI can't grey a recipe out, so a locked recipe looks craftable until the info tab or a failed craft says otherwise.
- **Token only (M4 with no Astages lock on the final recipes):** nothing is hidden or marked specially; the token in the ingredients is the explanation. This needs no viewer setting at all.

# Recommendation

1. **FTB Quests holds every choice (M1), per team.** It is the only installed piece that records "one of these, not both" natively, and the group this pack is for is one small party.[^vision] Set a rule that the group plays as one party from the start; the merge exploit then has nothing to merge.
2. **Test one addon reward claim first; it decides the bridge (M2).** If the claim works, use "AStages Player" rewards: no script is needed for the grant, and the whole team gets its stage. Keep only the script's guard (it takes back a second side however it arrived) and its end unlock. If the claim fails, as the bytecode says it will, use the script bridge and remove the addon or pin FTB Quests to 2101.1.36, the set contracts suggested (a mod change, the author's call). Command rewards are the last fallback.
3. **Lock softly: the path token (M4), with M3 on the token's own recipe.** It is the only mechanic that reaches Create and MMR recipes, where the pack's progress happens, and it is the same shape as "the graph locks, a stage signals".[^gating] Keep item locks (M5) for the rare thing that must not be handed over.
4. **Show locked recipes.** With tokens, almost nothing needs hiding, so pillar 5 holds without an exception. If the author wants the unchosen path to be a surprise, hide only the token recipes and say so in the pillar.
5. **Let NPCs ask (M6) only where an NPC already exists.** It adds two mods' worth of moving parts per choice; a quest-book fork is enough to start.

Rough cost: the prototype test, about an hour. Then per choice: three quests, one line in the script's table, one token item (art from the author, or a placeholder) and the recipes of the two sets. The end unlock is one quest.

# How it serves the pillars

1. **Two tracks:** tokens sit in technical recipes only; a soft lock lets a builder be handed anything.
2. **Factorio scale:** a token is one more input to a factory, so a path costs throughput, not just a click (if tokens are consumed; a design choice for F6).
3. **One backbone:** the lock lives in Create and MMR recipes themselves.
4. **A living economy:** sets that differ by path give the market goods that only some groups can make.
5. **Every recipe is discoverable:** kept in full by "show locked" or "token only"; broken, by choice, by "hide".

# Questions for the author

1. Does the group play as one party, so a choice is the group's? Or should each player choose alone?
2. Should a friend on the other path be able to hand you their set's goods (soft), or is that against the spirit (hard)?
3. May EMI hide the path not taken until the end, as an exception to pillar 5? Or must it always show, marked as locked?
4. Is a path token consumed by each craft (a running cost) or kept (a key)?
5. Should the fae ask in person (Easy NPC dialogs), or is the quest book enough?
6. May a session run the prototype's Part 1 in a test world?

# Open questions

All to be settled by the prototype; none was run.

- **Whether an addon reward can be claimed at all** on FTB Quests 2101.1.38 (Part 0 of the test plan; expected to fail).
- Whether script calls to `AStages.addRestrictionFor...` belong at the top level of a server script, and whether the recipe type converts from a string.
- The exact argument order of `/astages add`.
- Whether stages survive death and relog, and whether EMI refreshes by itself when a stage arrives.
- Whether the Mechanical Crafter makes a locked crafting recipe.
- Answered from the FTB Quests 2101.1.38 jar (2026-11-25, not run in game): offline members get non-team auto-claim rewards on their next login (`TeamData.checkAutoCompletion`, `ServerQuestFile.checkQuestBookOnLogin`); see "Exclusive branches" above.
- Whether an Easy NPC dialog rule can hide the button for an excluded quest.
- `reference/modlist.csv` lists Astages and the FTB mods as server-side; Astages has client parts and must be on clients.[^contracts]
- The addon is not in `reference/modlist.csv` yet: the mod list and dumps have not been regenerated since it was added, so this concept's `mods` key leaves it out.

[^vision]: The vision: "Audience", pillar 5 and the contracts line under "Open questions".
[^contracts]: Contracts: "Goal", "What the mods support", "Exploits and fixes", "Versions" and "Open questions".
[^addon]: `astages_ftbquests-2.1.0-1.21.1.jar` (in `minecraft/mods/` since 2026-11-12 11:01; mod ID `astages_ftbquests`, needs astages 2.0.0 and ftbquests 2101.1.0 or newer). `APlayerReward` and `AServerReward` declare `public void claim(ServerPlayer, boolean)`; `Reward` in FTB Quests 2101.1.38 declares `public abstract boolean claim(ServerPlayer, boolean)`. `APlayerReward.claim` calls `AFTBTeamsUtils.performForPlayerOrTeam`, which runs `AStagesUtils.addStage` or `removeStage` on `AHolder.player(uuid)` for each of `Team.getMembers()`; `AServerReward.claim` uses `AHolder.server()`. `RegisterEvents` registers the reward types `player` and `server`; the lang file names them "AStages Player" and "AStages Server". Its mixin list is empty. `minecraft/logs/latest.log` of the 11:02 launch shows the mod loaded and no error.
[^gating]: Progression gating: option 1's "Against" and the recommendation.
[^astages-kjs]: `AKubeJSPlugin.registerBindings` adds `AStages` (server and startup scripts) and `AStagesClient`; `KubeJSServerUtils` has the static methods named here and `addRestrictionForRecipe(id, stage, RecipeType, ResourceLocation...)`, `addRestrictionForItem(id, stage, Item...)`. `KubeJSStageEvents` registers the group `AStageEvents` with `added` and `removed`, bridged from player events only.
[^kjs-stages]: `TagWrapperStages` calls `Player.addTag`, `removeTag` and `getTags`. `Stages.add` posts `PlayerEvents.stageAdded` (`StageChangedEvent`: `getPlayer`, `getStage`). `KubeJSCommands` has the literals `stages`, `add`, `remove`, `clear`, `list`.
[^xmod]: `StagesSetup.init` and `FTBXModConfig` (`stage_selector`: "DEFAULT: use KubeJS, Game Stages, vanilla in preference order"); `KubeJSStageProvider` calls `kjs$getStages().add`. The pack's `ftbxmodcompat.snbt` has `stage_selector: "default"`. FTB Library's fallback, `EntityTagStageProvider`, also uses player tags.
[^ftbq-stage]: `StageReward.claim`: a team reward calls `TeamStagesHelper.addTeamStage`, otherwise `StageHelper.getProvider().add(player, stage)`. `StageTask.canSubmit` reads `team_stage` the same way. `Reward` has `team_reward`, `autoclaim` and `exclude_from_claim_all`.
[^ftbq-cmd]: `CommandReward`: fields `command`, `permission_level`, `silent`; `claim` fills `p`, `x`, `y`, `z`, `chapter`, `quest`, `team` and runs `performPrefixedCommand` on a source `withPermission(level)`.
[^ftbq-excl]: `Quest` implements `Excludable` and stores `max_completable_dependents`; `TeamData.isExcludedByOtherQuestline`; the string `ftbquests.quest.locked.excluded`; `BaseQuestFile.isHideExcludedQuests`.
[^xmod-kjs]: `FTBQuestsKubeJSEvents`: group `FTBQuestsEvents` with `customTask`, `customReward`, `completed`, `started`. `FTBQuestsKubeJSPlugin.onCompleted` posts with `QuestObject.toString()` and `getTags()`; `QuestObjectCompletedKubeEvent` has `getOnlineMembers`, `getPlayer`, `getObject`, `getData`.
[^astages-mixins]: `astages.mixins.json`, the `recipe.minecraft` entries: `AAbstractFurnaceBlockEntity`, `ACampfireBlock`, `ACrafterBlock`, `ACrafterMenu`, `ACraftingMenu`, `AServerPlayer`, `ASmithingMenu`, `AStonecutterMenu`. The only integration mixins are for FastWorkbench, InControl and KubeJS.
[^astages-check]: `ACraftingMenu` asks `ARecipeManager.getRestriction(AHolder.serverAndPlayer(player), recipe)` and clears the result slot. `ACrafterBlock` and `AAbstractFurnaceBlockEntity` read `BlockOwner.getOwner()` from the block entity and check that player; `recipe.minecraft.AServerPlayer` sets the owner when a menu is opened.
[^astages-item]: `ABaseItemRestriction`: `allowPickup`, `allowInventoryStorage`, `allowEquip`, `allowPlacement`, `allowRightClick`, `allowContainerStorage`, `showInRecipeViewer`, `setHideInJEI` and message setters. `ARecipeRestriction` has none of them.
[^astages-emi]: `EmiRecipeStagesPlugin.register` calls `EmiRegistry.removeRecipes` for recipes with a restriction for the client's holder; `AInternalPlugin.invokeOnClientReloadFinished` calls `EmiReloadManager.reload` when the synced stages have recipe restrictions. `AStagesClient`: "Recipe Viewer", "NONE disables all recipe viewer integrations".
[^easynpc]: `ActionDataType`: `COMMAND`, `OPEN_NAMED_DIALOG`, `OPEN_NAMED_DIALOG_CONDITIONAL`, `SCOREBOARD`, `OPEN_TRADING_SCREEN` and others. `ConditionType`: `PLAYER_TAG`, `SCOREBOARD`, `EXECUTION_LIMIT`, `ADVANCEMENT`, `TEAM` and others; `PlayerTagCondition` reads `ServerPlayer.getTags()`. `ActionDataEntry` has `permissionLevel` and `executeAsUser`; `CommandExecutor` applies `blockUnsafeNpcCommands` from `security.cfg`.
[^compat]: `EasyNPCTask` (fields `npcUuid`, `dialogId`; `onDialogOpened`), `DialogRule` (`questId`, `dialogId`, `priority`, `condition`), `RuleCondition`: `COMPLETED`, `STARTED`, `STARTABLE`, `NOT_COMPLETED`.
[^kjs-emi]: `dev/latvian/mods/kubejs/integration/emi/` (`EMIAddInformationKubeEvent`, `KubeJSEMIPlugin`) and `AddInformationKubeEvent.add(Ingredient, List<Component>)`. The event's registered name was not run.
[^configs]: `minecraft/config/create-server.toml` line 33; `ftbteams-server.snbt`: `max_party_size: 0`, "If 0, there is no limit to team sizes".
