---
title: Contracts & Exclusive Choices
summary: Mutually exclusive fae contract mechanics (M1-M7), five exploit mitigations, Part 0 addon test plan, and open design choices.
kind: proposal
status: draft
updated: 2026-12-31
covers:
  - prototypes/exclusive-choices/**
  - minecraft/config/ftbteams-server.snbt
depends_on:
  - knowledge/gameplay/progression/stage-mechanics-reference.md
relates_to:
  - knowledge/gameplay/progression/stage-gating.md
  - knowledge/gameplay/story/choice-matrix.md
---

# Contracts & Exclusive Choices

## Goal

Contracts represent the player's deals with the fae (author choice, 2026-10-24 & 2026-11-10): FTB Quests quests whose completion records a deal and grants access to one patron's path while excluding the rival's path — across multiple A-or-B choice points — until every unchosen path unlocks at the endgame when all contracts dissolve. Physical contract papers were rejected as tedious and exploitable; players are assumed to try every bypass.

## The Seven Workable Mechanics (`M1–M7`)

Derived strictly from jar-verified calls in [Stage Mechanics Reference](stage-mechanics-reference.md) (**none yet run in game**):

| # | Mechanic | Reach | Scope | Known Leaks / Caveats | EMI Behavior |
|---|---|---|---|---|---|
| **M1** | **Quest fork:** `max_completable_dependents: 1` on the offer quest before two patron quests; convergence quest uses `"one completed"` | Records the A-or-B choice | FTB Team | Two players on opposite paths merging into one FTB party combine both questlines | n/a |
| **M2** | **Stage bridge:** Quest completion → AStages stage via `astages_ftbquests` reward (if Part 0 passes), KubeJS `PlayerEvents.stageAdded` bridge, or FTB Command reward (`/astages add`) | Carries `M1` into AStages locks | Team/server (addon) or player/server (script/cmd) | Addon `claim` signature currently mismatches live FTB Quests (`2101.1.41`); must test Part 0 first | n/a |
| **M3** | **Vanilla recipe lock:** AStages lock on crafting table, furnace, campfire, smithing, stonecutter, and vanilla Crafter | Vanilla recipe types only | Player or server | Create's Mechanical Crafter (`allowRegularCraftingInCrafter = true`) likely bypasses; teammate can craft and hand over | Hidden by default, or shown via `Recipe Viewer = NONE` |
| **M4** | **Path token / seal:** Patron A's Create & Multiblocked2 recipes require a seal item either handed out by quest or crafted via an `M3`-locked recipe | **Every recipe type** (Create, MBD2, vanilla) | Whoever holds the seal | Seals can be handed over unless paired with `M5` | Everything stays visible; the seal ingredient explains the lock |
| **M5** | **Item lock:** AStages lock blocking pickup, storage, placement, and use of a key item/machine | Any item | Player or server | Hoppers, belts, and pipes still move gated items (inferred from source) | Hidden unless `showInRecipeViewer()` is set |
| **M6** | **NPC choice dialog:** an Easy NPC dialog button opens a named dialog, and that completes an `EasyNPCTask` (`easynpc_ftbq_compat`) | Presents the choice in-world | Team (through `M1`) | Losing button stays visible, and a condition on it locks it (seen in the game, 2026-11-21). To hide it: `buttonConditionMode=HIDE` in Easy NPC's `dialog_options.cfg` (the pack has `LOCK`), or a `DialogRule` (both untested) | n/a |
| **M7** | **Endgame unlock:** Final quest (depending on C10 via `"one completed"`) grants every path stage and hands out or unlocks every seal | Unlocks all unchosen paths | Same as `M2` | AStages locks check one stage each, so `M7` grants every individual path stage rather than one master stage | Everything shows |

### Ruled-Out Approaches (Do Not Use)

- **Locking Create or Multiblocked2 recipes per player directly:** Unsupported by AStages; gate via path token (`M4`) or machine item/screen (`M5`).
- **FTB Quests' built-in Stage reward alone:** Writes KubeJS player tags or FTB Team stages only — never reaches AStages without `M2`.
- **Relying on `astages_ftbquests` before Part 0 passes:** Plot specs reference `M2` generically until a live reward claim is verified.

## Exploits & Mitigations

| Exploit | Mitigation |
|---|---|
| Two players pick opposite paths, then join one FTB party (`ServerQuestFile.playerChangedTeam` merges completed quests and claimed rewards) | Either set `max_party_size: 1` in `minecraft/config/ftbteams-server.snbt` (per-player scope) or enforce a single shared party from world start (per-team scope) |
| A player acquires both opposing path stages through commands, party merges, or bugs | KubeJS listener on `AStageEvents` / `PlayerEvents.stageAdded`: automatically revoke `path_x` if the player holds `path_y` (and vice versa); shared post-fork content uses a separate convergence stage |
| Repeating a contract quest for extra seals or rewards | Keep `can_repeat` disabled on all contract quests |
| Admin resets quest progress, leaving orphaned AStages stages | Pair resets with remove-stage rewards or `/astages remove` |
| Unauthorized quest editing on multiplayer servers | `/ftbquests` editing commands require operator level 2 or an explicit FTB Ranks permission node |

## Prototype Test Plan (`prototypes/exclusive-choices/`)

An unloaded KubeJS + quest prototype (`prototypes/exclusive-choices/README.md`, `server_scripts/exclusive_choices.js`, `client_scripts/exclusive_choices_info.js`) is ready for in-game testing (**never run yet**):

1. **Part 0 (Blocker check):** Claim one `astages_ftbquests` `AStages Player` reward on live FTB Quests `2101.1.41`. If it throws `AbstractMethodError` / fails due to the `void` vs `boolean` signature mismatch, drop the addon (or write a compat patch) and use the KubeJS script bridge (`M2`) instead.
2. **Part 1 (Core mechanics):** Verify top-level `AStages.addRestrictionFor...` registration and string recipe-type coercion; exact `/astages add` argument order; stage persistence across death and relog; automatic EMI refresh on stage sync; whether held gated items drop on lock; whether Create's Mechanical Crafter bypasses `M3` (step 7); offline team-member auto-claim delivery on login; and Easy NPC `DialogRule` hiding of excluded buttons.

## Open Questions

- **Multiplayer scope, lock hardness, and EMI Pillar 5 policy:** Tracked in the unified open table in [Stage Gating](stage-gating.md#unified-open-progression-decisions-unsettled).
- **Seal lifecycle:** Are path seals **consumed** per craft (running cost) or **kept** (reusable key), and are there one per side (`20` items) or one per patron (`8` items)?
- **In-person vs quest-book offers:** Should fae patrons ask via Easy NPC dialogs (`M6`) wherever an NPC exists, or start strictly in the quest book?
- **Unchecked addon note:** AStages' wiki mentions a *"Recipe Machine Stages"* companion mod (never audited for 1.21.1 NeoForge).

## Sources

- Merged from archived [contracts.md](../../archive/wave3-v1-systems/contracts.md) and [exclusive-choices.md](../../archive/proposals/exclusive-choices.md) (F5, 2026-11-12; prototype `prototypes/exclusive-choices/`).
