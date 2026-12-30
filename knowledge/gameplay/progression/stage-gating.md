---
title: Stage Gating & Progression Scope
summary: Three gating models for Stages 1-4, item-graph vs AStages lock tradeoffs, Create Heat JS tie-in, and the unified open decisions on scope, lock mode, and EMI.
kind: proposal
status: draft
updated: 2026-12-30
depends_on:
  - knowledge/gameplay/progression/stage-mechanics-reference.md
relates_to:
  - knowledge/vision/pack-vision.md
  - knowledge/gameplay/progression/contracts-and-choices.md
  - knowledge/gameplay/story/cast-and-plotline.md
  - knowledge/technical/scripting/create-and-mod-hooks.md
---

# Stage Gating & Progression Scope

> **Implementation status:** Unbuilt (`0` KubeJS stage scripts and `0` FTB Quests chapters exist in live `minecraft/`). All progression scope, lock-mode, and EMI visibility choices below remain explicitly **open design decisions** until playtested (confirmed 2026-12-20).

## Core Mechanical Constraint

[AStages](stage-mechanics-reference.md#locks-astages-253) recipe locking intercepts **vanilla recipe types only** (crafting table, furnaces, campfire, smithing, stonecutter, vanilla Crafter). Neither Create nor [Multiblocked2](../factories.md) recipes can be stage-locked directly per player — they can only be gated by locking a machine's item/screen (`M5`), locking a dimension/region, or requiring an item/token ingredient (`M4`) in the machine recipe itself.

## Three Gating Models

| Model | How Progression Locks Work | Strengths | Tradeoffs |
|---|---|---|---|
| **1. Hard Quest + AStages Locks** | FTB Quests grants AStages stages; stages directly lock machines, items, and vanilla recipes (`M5` + `M3`). | Exact story timing; hard anti-bypass enforcement; native exclusive branches (`M1`). | Locked items cannot be held or placed by un-staged teammates (blocking hand-offs); pipes/hoppers still move gated items; default AStages hides recipes from EMI (clashing with Pillar 5). |
| **2. Pure Item-Graph Gating** | Each stage's machines require components only the previous stage's chains or patrons supply (no stage checks). | Works natively on Create and Multiblocked2 recipes; zero hand-off friction; EMI shows everything. | No stage flag for NPC offers, story dialogue, or future market pools; cannot enforce mutually exclusive A-or-B choices alone. |
| **3. Hybrid (Item-Graph + Stage Signals / Soft Tokens)** | Item chains and path tokens (`M4`) gate Create/MBD2 machines; AStages/quest stages signal offers, story state, and optionally lock token crafting (`M3`). | Reaches Create & Multiblocked2; supports exclusive choices (confirmed 2026-11-10) without locking decorative or hand-off items; keeps EMI discoverability flexible. | Two layers (recipe graph + stage definitions) to keep in sync; soft token locks allow friends on opposite paths to trade tokens unless paired with hard item locks (`M5`). |

## Candidate Stage 1–4 Lock & Signal Map

Placeholder outline derived from [Faetouched Vision](../../vision/pack-vision.md) (exact triggers await the full progression outline):

| Stage | Candidate Item-Graph Lock | Candidate Story / Stage Signal |
|---|---|---|
| **1. Survival** | Nothing locked; early standalone Create machines and local materials open | World start |
| **2. The Merchant** | Human-world components obtainable only by trading with the Merchant | Early machine milestone (draft candidate: washed-ore batch and working fan — flagged as blocking non-engineers unless progress is shared) |
| **3. The Nobility** | Factory modules require Merchant components and noble-exclusive materials | First noble contract accepted |
| **4. The War** | Largest factory modules require noble/crown-only materials | Automated selling technology built (also the historical unlock point for [Stock Demand](../economy.md)) |

- **Create Heat JS tie-in:** Heat sources in [Create Heat JS](../../technical/scripting/create-and-mod-hooks.md) (`addBlockHeatSource`, `addFluidHeatSource`) are blocks and fluids, so higher heat tiers unlock naturally via the item graph once their source block or fluid can be crafted, without requiring separate stage hooks.

## Settled: Chunk Loaders

Create: Power Loader has no limit by recipe, stage or range. The author's call, 2026-12-30: "No limit, unless we determine that is a necessary restriction to apply later, through playtesting."

## Unified Open Progression Decisions (Unsettled)

Earlier v1 docs recommended three conflicting scopes (`contracts.md`: per-player; `progression-gating.md`: world-wide; `exclusive-choices.md` & `branching-plotline.md`: per-team) and three conflicting lock/EMI modes. All three axes remain **open for playtesting**:

| Decision Axis | Candidate Options | Key Tradeoffs to Test |
|---|---|---|
| **1. Multiplayer Scope** | **Per-team** (shared FTB party) vs **World-wide** (`AStages` server stages) vs **Per-player** (`max_party_size: 1`) | **Per-team** matches FTB Quests' native `TeamData` and treats one friend group as "the engineer", but party merges combine opposite paths, and a member who joins later holds no stage of either; **World-wide** ensures casual builders receive everything unlocked with zero hand-off locks, but one player decides every fork for the server; **Per-player** lets friends pick different patrons, but weakens soft token exclusivity via trading. |
| **2. Lock Hardness** | **Soft token locks** (`M3` on token craft + `M4` token ingredient) vs **Hard item locks** (`M5`) vs **Signal-only stages** | **Soft** reaches Create/MBD2 and permits hand-offs, but friends or Create's Mechanical Crafter can bypass vanilla recipe locks; **Hard** stops hand-offs completely (risking friction for casual builders); **Signal-only** cannot restrict crafted path tokens without handed-out seals, and sets aside the author's choice of 2026-10-24 that stages gate what a player can get. |
| **3. EMI Visibility (Pillar 5)** | **Show all via token-only / `Recipe Viewer = NONE` + info lines** vs **Hide unchosen paths (AStages default)** | Showing all preserves Pillar 5 (*"one recipe viewer shows all pack content"*), but EMI can't grey a recipe out: a locked one looks craftable until the info line or a failed craft says otherwise; hiding unchosen paths strengthens story surprise at the cost of an explicit Pillar 5 exception. |

## Additional Open Questions

- Will the playgroup run one shared server world or separate saves, and how should a late-joining friend catch up on stages and story recap?
- Are any non-graph hard locks needed (for example, AStages dimension or region locks on the Nether/End)?

## Sources

- Archived proposals: [progression-gating.md](../../archive/proposals/progression-gating.md), [exclusive-choices.md](../../archive/proposals/exclusive-choices.md), [contracts.md](../../archive/wave3-v1-systems/contracts.md) (author conflict ruling 2026-12-20 keeping all three axes open).
