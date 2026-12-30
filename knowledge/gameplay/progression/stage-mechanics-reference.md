---
title: Stage & Quest Mechanics Reference
summary: Jar-verified internals for FTB Quests (2101.1.41), AStages (2.5.3), astages_ftbquests (2.1.0), Easy NPC (7.22.2), and KubeJS stage bridges.
kind: reference
status: active
updated: 2026-12-27
covers:
  - minecraft/config/astages/astages-*.toml
  - minecraft/config/ftbxmodcompat.snbt
  - minecraft/config/create-server.toml
relates_to:
  - knowledge/gameplay/progression/contracts-and-choices.md
  - knowledge/gameplay/progression/stage-gating.md
  - knowledge/decisions/0014-tester-pack-on-packwiz.md
---

# Stage & Quest Mechanics Reference

Bytecode- and config-verified reference for the progression stack installed in `reference/modlist.csv`. Verified against live jars via `tools/jar.js` (initial audit 2026-11-12; re-verified against live `2101.1.41` / `7.22.2` versions 2026-12-20). **Not yet executed in a live playtest.**

## Installed Stack & Live Config State

| Mod | Installed Version | Key Live Config / State |
|---|---|---|
| `astages` | `2.5.3-1.21.1` | `minecraft/config/astages/astages-client.toml` has `"Recipe Viewer" = "DEFAULT"` *(note: two stale root `astages-{client,common}.toml` copies also exist in `minecraft/config/`)* |
| `astages_ftbquests` | `2.1.0-1.21.1` | **Bytecode signature mismatch** vs FTB Quests `2101.1.42` (see below); no fix in `fixes/` |
| `ftbquests` / `ftblibrary` | `2101.1.42` / `2101.1.41` | `minecraft/config/ftbquests/` currently empty (`0` quest files) |
| `ftbteams` | `2101.1.12` | `minecraft/config/ftbteams-server.snbt` tracked in git; `max_party_size: 0` (unlimited) |
| `ftbxmodcompat` | `21.1.15` | `minecraft/config/ftbxmodcompat.snbt` tracked in git; `stage_selector: "default"` |
| `easy_npc` (+ bundle, config UI) | `7.25.0` (its internals below were read in `7.22.2`) | `minecraft/config/easy_npc/security.cfg` tracked in git; `easy_model_entities` `2.7.0` also enabled |
| `easynpc_ftbq_compat` | `1.0.2` | Bridges Easy NPC dialog openings and quest-state dialog rules to FTB Quests |
| `create` | `6.0.10` | `minecraft/config/create-server.toml` L33: `allowRegularCraftingInCrafter = true` |

**CurseForge side-metadata caveat:** `reference/modlist.csv` marks `astages`, `ftbquests`, and `twilightforest` as `"server"` due to CurseForge metadata, even though AStages ships client code and must run on both sides. The Packwiz tester pack overrides every mod to `side = "both"` ([ADR 0014](../../decisions/0014-tester-pack-on-packwiz.md)); verify real sides before any dedicated server-only export.

## The Three Stage Stores

"Stage" refers to three separate stores; **only AStages enforces gameplay locks**:

| Store | Written By | Read By | Scope |
|---|---|---|---|
| **AStages stages** | `/astages`, KubeJS `AStages.*`, `astages_ftbquests` rewards | All 13 AStages restriction kinds; EMI/JEI/Jade hiding | Player or Server |
| **KubeJS stages** (vanilla player tags via `TagWrapperStages`) | FTB Quests `StageReward` (`FTBXModConfig` defaults to `kubejs` > `gamestages` > `vanilla`), `/kubejs stages add`, `/tag` | FTB Quests `StageTask`, Easy NPC `PLAYER_TAG` condition (`ServerPlayer.getTags()`), `PlayerEvents.stageAdded` | Player |
| **FTB Teams stages** | FTB Quests `StageReward` with `team_reward: true` (`TeamStagesHelper`) | FTB Quests `StageTask` with `team_stage: true` | FTB Team |

### Bridges Into AStages

1. **`astages_ftbquests` (`2.1.0`) — MISMATCH WARNING:** Registers `player` (*AStages Player*, loops `Team.getMembers()` via `AFTBTeamsUtils.performForPlayerOrTeam`, reaching offline members) and `server` (*AStages Server*) rewards. However, live bytecode confirms `APlayerReward.claim(ServerPlayer, boolean)` and `AServerReward.claim(ServerPlayer, boolean)` return **`void`**, while FTB Quests `2101.1.42`'s `Reward.claim(ServerPlayer, boolean)` expects **`boolean`** (changed in FTB Quests `2101.1.37`). The mod loads without error, but claiming a reward is expected to fail at runtime (test via `prototypes/exclusive-choices/README.md` Part 0). Adds no stage task or quest visibility filter.
2. **KubeJS script bridge:** `PlayerEvents.stageAdded` (`StageChangedEvent`: `getPlayer`, `getStage`) calls `AStages.addStageToPlayer(player, stage)` or `AStages.addStageToServer(stage)`.
3. **FTB Quests `CommandReward`:** Executes commands at configured `permission_level` with `{p}`, `{x}`, `{y}`, `{z}`, `{chapter}`, `{quest}`, `{team}` substitutions (e.g., `/astages add`).

## FTB Quests & XMod Compat Internals

- **Native exclusivity:** `Quest` implements `Excludable` with `max_completable_dependents`; `TeamData.isExcludedByOtherQuestline` locks losing branches (`ftbquests.quest.locked.excluded`); `BaseQuestFile.isHideExcludedQuests` optionally hides them (off by default). Convergence uses `dependency_requirement` (`one_completed`) and `min_required_dependencies`.
- **Team & offline delivery:** Quest completion lives in `TeamData` (per FTB team). Non-team auto-claim rewards trigger for online members via `TeamData.checkAutoCompletion` and rerun on login for offline members via `ServerQuestFile.checkQuestBookOnLogin` (verified in bytecode; untested in game).
- **KubeJS hooks (`FTBQuestsKubeJSEvents`):** Group `FTBQuestsEvents` (`customTask`, `customReward`, `completed`, `started`) passes `getOnlineMembers`, `getPlayer`, `getObject`, `getData`. Completion and claims cannot be cancelled from KubeJS.
- **An item task can't ask for "at least" a grade:** it matches an item's data not at all, loosely or strictly, and FTB XMod Compat's `customFilterItem` only adds stacks to look at. Such a quest needs a `customTask` ([read in the jars](../../../reference/research/2026-12-01-spike-tier-b-apis.md), 2026-12-01).

## Locks (AStages `2.5.3`)

- **13 restriction kinds:** `crops`, `dimensions`, `effects`, `enchantments`, `items`, `loot`, `mobs`, `ores`, `pets`, `recipes`, `regions`, `screens`, `structures`.
- **Vanilla-only recipe mixins (`astages.mixins.json`):** `ACraftingMenu`, `AAbstractFurnaceBlockEntity`, `ACampfireBlock`, `ACrafterBlock`, `ACrafterMenu`, `ASmithingMenu`, `AStonecutterMenu`, `AServerPlayer` (records `BlockOwner.getOwner()` when menus open). Integration mixins exist only for FastWorkbench, InControl, and KubeJS — **none for Create or Multiblocked2**.
- **Holder lookup:** `ACraftingMenu` checks `AHolder.serverAndPlayer(player)` (one restriction covers both player and server stages). Each restriction targets a single stage name.
- **Create Mechanical Crafter leak:** Because `allowRegularCraftingInCrafter = true` in `create-server.toml`, Create's Mechanical Crafter can craft vanilla recipes outside AStages' mixins.
- **Item restriction flags (`ABaseItemRestriction`):** Default denies pickup, inventory/container storage, equipping, placement, and right-click; each can be relaxed individually (`allowPickup()`, `allowInventoryStorage()`, `showInRecipeViewer()`, `setHideInJEI()`, message setters). `ARecipeRestriction` has no per-lock viewer override.
- **KubeJS bindings (`AKubeJSPlugin`):** Static methods on `AStages` (server/startup) and `AStagesClient` — e.g., `AStages.addStageToPlayer`, `playerHasStage`, `addStageToServer`, `addRestrictionForRecipe(id, stage, RecipeType, ResourceLocation...)`, `addRestrictionForItem(id, stage, Item...)`. Event group `AStageEvents` (`added`, `removed`; player events only).
- **EMI integration (`EmiRecipeStagesPlugin`):** Removes locked recipes from EMI and triggers `EmiReloadManager.reload` when synced stages carry recipe locks. Setting `"Recipe Viewer" = "NONE"` in `astages-client.toml` disables all hiding globally. KubeJS `AddInformationKubeEvent.add(Ingredient, List<Component>)` adds static (non-per-player) EMI info lines.

### Locking one item

Read in the jar, never run in a game. The call stands at the top of a server script, so each reload makes it again; whether that is the right place is [still to be tested](contracts-and-choices.md):

```js
// lock ID, stage, item
AStages.addRestrictionForItem('faetouched:lock_compass', 'example_stage', 'minecraft:compass')
```

The stage is given with `AStages.addStageToPlayer(player, 'example_stage')`, or `AStages.addStageToServer('example_stage')` for all. A trial with recipe locks, picks and test steps is ready in `prototypes/exclusive-choices/`.

## Easy NPC (`7.22.2`) & FTB Quests Compat (`1.0.2`)

- **Actions (`ActionDataType`):** `COMMAND` (guarded by `blockUnsafeNpcCommands` in `easy_npc/security.cfg`), `OPEN_NAMED_DIALOG`, `OPEN_NAMED_DIALOG_CONDITIONAL`, `SCOREBOARD`, `OPEN_TRADING_SCREEN`.
- **Conditions (`ConditionType`):** `PLAYER_TAG` (reads `ServerPlayer.getTags()`), `SCOREBOARD`, `EXECUTION_LIMIT` (verified once-per-player lock in game 2026-11-21), `ADVANCEMENT`, `TEAM`.
- **Compat (`easynpc_ftbq_compat`):** Adds `EasyNPCTask` (`npcUuid`, `dialogId` via `onDialogOpened`) and `DialogRule` (`questId`, `dialogId`, `priority`, `RuleCondition`: `COMPLETED`, `STARTED`, `STARTABLE`, `NOT_COMPLETED`).

## Sources

- Extracted from archived [exclusive-choices.md](../../archive/proposals/exclusive-choices.md) and [contracts.md](../../archive/wave3-v1-systems/contracts.md), plus 2026-12-20 live bytecode check on `ftb-quests-neoforge-2101.1.41.jar` and `astages_ftbquests-2.1.0-1.21.1.jar`.
