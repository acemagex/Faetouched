# AStages + FTB Quests: mutually exclusive contract questlines (research, 2026-10-23)

> **Correction, 2026-11-17** (from the Fable week's exclusive-choices proposal, F5, `knowledge/proposals/exclusive-choices.md`, which read the installed jars on 2026-11-12):
> - The KubeJS "holder style" below (`AStages.player(player)`, `addStage(holder, ...)`) is wrong. The calls are static: `AStages.addStageToPlayer(player, stage)`, `AStages.playerHasStage(player, stage)`, `AStages.addStageToServer(stage)` and their siblings.
> - FTB Quests 2101.1.38 (not 2101.1.36) was installed on 2026-11-04, and the addon 2.1.0 on 2026-11-12. The bytecode of both confirms the claim mismatch in headline 3 (`void claim` against `abstract boolean claim`); a claim has still not been tried in game (`prototypes/exclusive-choices/README.md`, Part 0).
> - FTB Quests' own Stage reward writes KubeJS stages or FTB team stages, never AStages stages, so the bridge is the addon, a script, or a Command reward that runs `/astages add`.
>
> The rest is kept as written on 2026-10-23.

Sources: installed jar astages-2.5.3-1.21.1.jar (extracted; class strings only, no javap), AStages wiki (https://github.com/Alessandro-Casale/AStages/wiki), addon source (https://github.com/Alessandro-Casale/AStagesAddons, branch 1.21.X, addon-ftbquests/), FTB Quests source (https://github.com/FTBTeam/FTB-Quests, branch 1.21.1/main, head dc94c46 = 2101.1.37), FTB XMod Compat 21.1.13 source, FTB Teams 2101.1.11 source, CurseForge/Modrinth pages. Source clones are in the scratchpad (fq-src, addons, xmod, teams, astages-x). Nothing was run in game; "(inferred)" = derived from code/bytecode.

## Headline
1. FTB Quests 1.21.1 has NATIVE exclusive branching: quest property "Max Completable Dependents" (max_completable_dependents, since 2101.1.7).
2. FTB Quests party merge exploit: joining a party unions the joiner's solo completions into the party, so two players on opposite paths can end up with both paths.
3. Compatibility trap: addon 2.1.0 (2026-07-07) implements `void claim(ServerPlayer, boolean)`; FTB Quests commit da11611 (2026-09-28, shipped in 2101.1.37 on 2026-10-23) made it `abstract boolean claim(...)`. Expect AbstractMethodError on reward claim with Quests 2101.1.37 (inferred). Pin Quests 2101.1.36 (2026-09-15).
4. AStages recipe gating covers vanilla recipe types only (not Create/MMR). Gate access (screens, items, regions, dimensions) rather than machine recipes.

## Versions and dependencies
- AStages 2.5.3-1.21.1 installed = Modrinth latest (2026-09-09). modlist.csv says side=server; mods.toml says BOTH and there are client mixins/caches (EMI/JEI hiding), so it must be on clients too (unconfirmed why Prism recorded "server").
- Addon "AStages - FTB Quests Addon", modId astages_ftbquests, 2.1.0-1.21.1 (latest). CurseForge https://www.curseforge.com/minecraft/mc-mods/astages-ftb-quests (file 8388831); ALSO on Modrinth https://modrinth.com/mod/astages-ftb-quests. Requires astages [2.0.0,) and ftbquests [2101.1.0,). Changelog: "Support for AStages 2.3.0" (2.5.3 not stated; unconfirmed).
- FTB Quests NeoForge 1.21.1 (CurseForge only, project 289412): 2101.1.37 (2026-10-23), .36 (09-15), .35 (09-09). Required: Architectury API, FTB Library, FTB Teams; optional FTB XMod Compat. Source pins at 1.37: architectury 13.0.8, ftb-library 2101.1.36, ftb-teams 2101.1.9.
- FTB Library 2101.1.37 (2026-09-29) / .36 (2026-09-11). FTB Teams 2101.1.11 (2026-08-24). Architectury 13.0.11 already installed.
- FTB XMod Compat 21.1.13 (2026-10-20): the only source of KubeJS events for FTB Quests/Teams. Not required by the addon.
- Suggested set: Quests 2101.1.36 + Library 2101.1.36 + Teams 2101.1.11 + Architectury (installed) + addon 2.1.0 + XMod Compat 21.1.13. (Library version Quests .36 was built against: unconfirmed.)

## 1. What AStages 2.5.3 gates
Restriction kinds (13): crops, dimensions, effects, enchantments, items, loot, mobs, ores, pets, recipes, regions, screens, structures (CurseForge page; KubeJSServerUtils has an addRestrictionFor* for each, plus Item by id/tag/mod/predicate/armor).
- Items: defaults block attack, inventory storage, container storage, equip, pickup, place, mine, left/right click, block interaction (jar attributes PICKUP, EQUIPPING, STORING_IN_INVENTORY, STORING_IN_CONTAINERS, ATTACKING, *_CLICK_INTERACTIONS, BLOCK_BREAKING, BLOCK_INTERACTIONS); allow* flags relax. Placing needs setCanItemBeRightClicked(true)+setCanBePlaced(true) (wiki Q&A).
- Recipes: wiki: "only work for vanilla recipe types" (crafting, smelting/blasting/smoking, smithing, campfire); jar also hooks stonecutter and Crafter. addRestrictionForRecipe(id, stage, type, recipeId), addRestrictionForModRecipe(id, stage, modId). Wiki points to a separate "Recipe Machine Stages" mod (by Sixih) for modded machines (not checked).
- Dimensions: block, stay timers, visit caps. Mobs: spawn conditions only. Ores: per-player hide/replace. Loot: block/replace. Screens: lock a MenuType (optional setChecker to tell generic_9x3 chests apart). Structures: collision barrier. Regions: box/sphere interaction+explosion block.
- Recipe viewers: EmiItemStagesPlugin, EmiRecipeStagesPlugin, JeiItemStagesPlugin, JeiRecipeStagesPlugin, Jade handlers hide gated items/recipes/ores/mobs per player (showInRecipeViewer() overrides, 2.5.0+).
- Scope: player-scope (per player) and server-scope (global). No team concept. Stored as NeoForge attachments (player_stage, server_stage). Permanent or temporary (real-time, online only). Offline stage changes since 2.0.0. PlayerEventHandler has a PlayerEvent$Clone listener, so stages are presumably kept on death (unverified).
- KubeJS: globals `AStages` (server), `AStagesClient`, `AModels`, `ATime`. Holder style from bytecode: AStages.player(player) / AStages.server(); addStage(holder, stage, title, chat, actionbar), addStages, removeStage, removeStages, removeAllStages, getStages, hasStage, hasAtLeastOneStage, hasAllStages (alert flags 2.5.2+). Confirm exact JS spelling in game.
- KubeJS events: group `AStageEvents`: added(stage, e=>...) / removed(stage, e=>...), e.getPlayer(), e.getStage(). Only player-scope events are bridged (KubeJSEventBridge) (inferred). Stage objects: AStages.customizeStage("x").playerOnly()/serverOnly().whenGranted(...), customizeTemporaryStage.
- Commands: /astages add|remove|remove_all|info and /astages server ...; Simple restrictions stored under config/astages/simple. Current config/astages has no restrictions.

## 2. The addon (source: addon-ftbquests/ in AStagesAddons)
- Adds only TWO REWARD TYPES: "AStages Player Reward" (astages_ftbquests:player) and "AStages Server Reward" (:server), each with stage name + `remove` flag: grant AND remove both supported.
- Player Reward writes the stage to EVERY current member of the claimer's FTB Team (AFTBTeamsUtils.performForPlayerOrTeam), at claim time only; later joiners don't get it. Solo player = just that player. Server Reward = global server-scope stage (not for per-team paths).
- Autoclaim INVISIBLE, ignores reward blocking.
- NO stage task, NO stage-based quest visibility. Native FTBQ Stage Task/Reward use FTB Library StageHelper; XMod Compat sets that provider to KubeJS stages; AStages does not register a provider (no ftblibrary refs in the jar). So native stage task/reward = KubeJS stages, not AStages stages.
- To make a quest depend on an AStages stage: KubeJS FTBQuestsEvents.customTask (XMod Compat) with a check calling AStages hasStage (unverified), or treat the quest chain as the source of truth.

## 3. Mutually exclusive questlines
Sources: Quest.java, Excludable.java, TeamData.java, ServerQuestFile.java, CHANGELOG.md in FTB-Quests.
a) Native: YES. On fork quest F set max_completable_dependents = 1. Once that many of F's dependents are completed by the team, F's other uncompleted dependents are excluded: not progressable or completable (TeamData.canStartTasks), hidden or shown locked ("Hide Quests in excluded questlines" file setting, default false, since 2101.1.10). Exclusion recurses down the losing branch and works with converging branches (fixed 2101.1.10): a convergence quest with dependency_requirement one_completed (or min_required_dependencies) merges the paths. Excluded quests are optional for progression. Other options: dependency_requirement all/one completed/started, hide_until_deps_*, invisible, optional, can_repeat.
b) Pattern: Fork F (max_completable_dependents=1) -> X1 (Player Reward add path_x) / Y1 (Player Reward add path_y); can_repeat OFF; gate everything on path_x/path_y; convergence quest (one_completed of X_end/Y_end) grants `endgame` (and optionally removes path stages).
c) KubeJS: not in FTB Quests itself; via FTB XMod Compat: FTBQuestsEvents customTask, customReward, completed, started (notifications, not cancellable), FTBQuests wrapper (getData(player) etc.); FTBTeamsEvents playerJoinedParty / playerLeftParty. Cannot cancel completion or a claim from KubeJS (Java events for reward claim exist since 1.37).
d) Teams (ServerQuestFile.playerChangedTeam, TeamData.mergeData / mergeClaimedRewards):
- Quest progress is per FTB Team (each player has a solo team; parties are optional). AStages stages are per player.
- Joining a party: mergeData unions taskProgress, started, completed, claimedRewards. Exclusion only blocks UNCOMPLETED quests, so X1 and Y1 can both be completed. Claimed rewards are per player UUID, so each member can claim the reward of the quest they didn't do and obtain the other path stage (derived from source; not reproduced).
- Leaving a party: player gets their old solo data back (as when joining); only their own claimed rewards are copied back (no re-claim). AStages stages stay on the player, so leave + pick the other path solo is possible while still holding the first stage.
- Prevention: (1) FTB Teams server config max_party_size = 1 (config/ftbteams-server.snbt; ServerConfig.java, added 2101.1.11) or a party creation validator (Java); (2) KubeJS invariant: AStageEvents.added('path_x', ...) revoke if path_y held, and the reverse; (3) XMod Compat playerJoinedParty hook to audit; (4) treat stages (not quest completion) as the authoritative choice, and use a separate convergence stage for shared content.
- /ftbquests subcommands (change_progress reset/complete, editing_mode, reload, ...) need editor permission = OP level 2 or FTB Ranks node ftbquests.editor (PermissionsHelper.hasEditorPermission). /astages permission level: unconfirmed.

## 4. Exploit review
- Reward twice: claimedRewards per (player, reward); leaving a party copies claims back; repeatable quests re-grant, so keep can_repeat off.
- Re-pick: native exclusion blocks the second while the first is completed. Admin reset (/ftbquests change_progress) does not by itself remove the stage granted; add a remove-stage step (reward or /astages remove).
- Death: see 1 (Clone listener, unverified). Team change: stages remain on the player.
- Item hand-off: AStages item restrictions are checked on the holder: by default gated items can't be picked up, stored in inventory/containers, equipped, used, placed. Whether already-held items are dropped when a stage is lost is unverified. Hoppers/belts/pipes are not player actions, so automation can still carry gated items (inferred).
- Automation crafting (critical): recipe hooks exist only for vanilla CraftingMenu, SmithingMenu, StonecutterMenu, CrafterMenu, furnace-family block entity tick, campfire use, and Crafter dispense. Furnaces and Crafter use a BlockOwner attachment (set by an AServerPlayer mixin when a player opens the menu; looked up via getOwner -> AHolder.serverAndPlayer), so vanilla machines are gated by the owner's stages, not by who is nearby (who becomes owner when several players open it: unverified). Create and MMR machines are not hooked (wiki: vanilla recipe types only). Gating options: screen restrictions on machine MenuTypes, item restrictions on the machine blocks (can't place/use without stage), region/dimension/structure gating, gating key ingredients, and KubeJS recipe removal for pack-wide (not per-player) locks.
- Mobs: restriction blocks spawning by conditions; eggs/spawners/pre-existing mobs unverified.
- Core hazard: FTB Quests data is per team, AStages per player; the addon bridges them only by writing to current team members at claim.

## 5. Verdict
Supported: exclusive branching natively; per-player gating of items, blocks, screens, dimensions, mobs (spawn), loot, ores, regions; EMI/JEI/Jade hiding.
Conditions: (1) pin Quests 2101.1.36 or wait for an addon update, and test claim in game; (2) neutralize party merge with max_party_size = 1 and an AStages mutual-exclusion invariant script; (3) don't rely on AStages recipe gating for Create/MMR.
Missing: AStages stage task/visibility in FTB Quests; KubeJS cancel of quest completion; server-scope stage events in KubeJS; per-player modded-machine recipe gating (Recipe Machine Stages mod named on wiki, unverified for 1.21.1).
Recommended set: see Versions. Define restrictions in KubeJS server scripts (versionable in git) rather than the in-game simple command store.

## Could not confirm
- Exact JS call spelling for holder-style stage calls and event fields; whether /astages needs OP.
- Whether addon 2.1.0 really fails on Quests 2101.1.37 (source diff only).
- Stage retention on death; BlockOwner rules with multiple openers; dropping of gated held items; mob restriction vs spawners/eggs.
- FTB Library version matching Quests 2101.1.36; XMod Compat CurseForge file name.