---
type: Proposal
title: How the player moves between stages
description: What gates each of the vision's four stages, and whether progress is world-wide, per player or per team. Compares quest-driven stages, item-chain gating and a hybrid; recommends the hybrid, world-wide.
tags: [progression, gating, quests, multiplayer]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-25T21:38:22Z }
sources:
  - id: vision
    resource: /design/vision.md
    title: Faetouched vision (stages, audience, pillars, open questions)
  - id: contracts
    resource: /systems/contracts.md
    title: Contracts (what FTB Quests, the addon and AStages support, limits, exploits, versions)
  - id: merchant
    resource: /systems/merchant.md
    title: The merchant (stage-filtered trades, multiplayer)
  - id: stock
    resource: /systems/stock-demand.md
    title: Stock Demand (demand pool, open questions)
  - id: materials
    resource: /systems/materials.md
    title: Materials (heat tiers by stage)
  - id: draft
    resource: ../../reference/research/2026-10-24-materials-draft.md
    title: Materials draft, sections 3.8 (consignment schedule) and 6.3 (Create re-gating); a proposal, not accepted as a whole
  - id: heat
    resource: /apis/create-heat-js.md
    title: Create Heat JS API (heat sources and the heatLevel recipe function; read from the jar, untested)
  - id: astages-research
    resource: ../../reference/research/2026-10-24-astages-ftbq.md
    title: AStages and FTB Quests research (player and server scope, no team concept)
  - id: modlist
    resource: ../../reference/modlist.csv
    title: Generated mod list (AStages 2.5.3 enabled; no FTB mod listed)
---

> **Engine change (2026-11-20):** where this proposal names MMR or MMR Create, read Multiblocked2: [decision 0013](/decisions/0013-factories-use-mbd2.md) replaced them. Multiblocked2 has no built-in structure actions or experience, loot table and command outputs, which MMR had; those need scripts ([MBD2 machines](/apis/mbd2-machines.md)).

# What to decide

What moves a player from one stage of [the vision](/design/vision.md) to the next, and whose progress it is. Pick one gate: quests that grant stages, the recipe graph alone, or the graph as the lock with quests or stages carrying story and rewards. Pick one scope: world-wide, per player or per team.

# Why now

The vision lists "What gates each stage in play" as open, and says only that the merchant comes "at a certain stage".[^vision] AStages is enabled,[^modlist] but no pack script or config defines a stage yet.[^scripts] Waiting on this answer:

- [Contracts](/systems/contracts.md): what a contract's stage unlocks, and whether progress is shared.
- [The merchant](/systems/merchant.md): trades "filtered by the player's stages", and per-player or shared stock.
- [Stock Demand](/systems/stock-demand.md): "the stage that unlocks each" good, and shared or per-player demands.
- [Materials](/systems/materials.md): heat tiers by stage.
- The progression tab seed in [ideas](/ideas.md).

The key limit: AStages recipe gating covers vanilla recipe types only, so Create and MMR recipes can't be gated per player. Only the machines' items, screens, regions and dimensions can.[^contracts]

# Options

**1. Quest-driven: FTB Quests plus AStages.** The author's choice for contracts (2026-10-24), not installed.[^contracts] A completed quest grants a stage, and stages lock machines.

- For: hard locks, exact story timing, native exclusive branches.
- Against: a gated item can't be held without the stage, so a friend's hand-off fails,[^contracts] and a builder who skips contracts stays locked out (inference). Pipes still carry gated items (inferred from source).[^contracts] EMI hides gated things per player, which pulls against pillar 5 (inference). Party merges need `max_party_size` 1.
- Cost: five new jars on pinned versions, a check of the addon against FTB Quests 2101.1.37, and a stage list kept in step with the recipe rework.

**2. Item-chain gating, no stages.** Each stage's machines need a component only the stage before can supply. The materials draft already plans this: its re-gating makes the deployer "the first merchant-gated machine".[^draft]

- For: no new mod; works on Create and MMR recipes; hand-offs work, so it is world-wide by construction; EMI shows everything (inference).
- Against: nothing says which stage the world is in, so the merchant's offers and the demand pool's stage field have nothing to read (inference). No exclusive paths.
- Cost: design time inside the recipe replacement the vision already plans.

**3. Hybrid: the graph locks, a stage signals.** Option 2 does all the locking. Milestones set an AStages server stage (or quests do, if installed), which only selects offers, demands and story text.

- For: keeps option 2's reach and adds the signal; nothing to install to start; FTB Quests can join later (inference).
- Against: two layers to keep in step; milestones need scripts (the KubeJS calls were read in the AStages 2.5.3 jar: `AStages.addStageToPlayer(player, stage)`, `playerHasStage`, `addStageToServer`; [exclusive choices](/proposals/exclusive-choices.md), footnote astages-kjs; not run in game).[^contracts] It narrows the author's contracts choice: stages no longer "gate what a player can access".
- Cost: option 2 plus a small script per milestone (rough estimate).

**Scope**

| Scope | What it takes | The catch |
|---|---|---|
| World-wide | Server stages, which AStages and the addon both have[^contracts] | A late joiner arrives mid-story; an exclusive path is one group choice |
| Per player | Player stages, party size 1, one merchant per caller[^merchant] | Everyone repeats everything; under option 1, hand-offs fail |
| Team | AStages has no teams;[^astages-research] FTB parties share quests, but joining one merges progress[^contracts] | Needs scripts to mirror stages (inference); for one small group it adds little over world-wide |

# Recommendation

Option 3, world-wide.

- Only the graph reaches Create and MMR recipes, where this pack's progress happens.
- The audience is one small group with mixed goals: friends who want a technical pack and a fiance who wants to build at leisure without automation.[^vision] World-wide lets what the engineers unlock reach her, with no hand-off lock.
- It needs no new mod, so it can start before [story delivery](/proposals/story-delivery.md) is settled.
- Contracts stay, as story and rewards.

A suggested shape, from the vision and the draft:[^vision][^draft]

| Stage | What locks it | What signals it |
|---|---|---|
| 1 Survival | Nothing; basic Create stays as it is | The start |
| 2 The merchant | Human-world components come only from him | A first machine milestone; the draft suggests a washed-ore batch and a working fan |
| 3 The nobility | Modules need merchant components and noble-only materials | First noble contract accepted |
| 4 The war | The largest modules need noble-only materials | The technology that sells items automatically, which also unlocks the market |

Heat tiers fit the same way: heat sources are blocks and fluids, so a tier opens when its source can be made (inference from the API).[^heat]

# How it serves the pillars

1. **Two tracks:** locks touch technical content only, so decoration, survival tools and armour carry no stage.
2. **Factorio scale:** several components can feed one module, so growth stays a choice, not a single line (inference).
3. **One backbone:** the gate sits in Create and MMR recipes themselves.
4. **A living economy:** the signal gives the demand pool its stage field.
5. **Every recipe is discoverable:** nothing is hidden from EMI. The "earned knowledge" seed in [ideas](/ideas.md) would pull the other way.

# Questions for the author

1. Will the group play one shared world, or separate saves?
2. Are you happy for contracts to become story and rewards, with stages no longer locking access?
3. Do mutually exclusive paths stay? World-wide makes each one a single group choice. **Answered (the author, 2026-11-10): yes**, the plotline is many exclusive A-or-B choices through the pack, with everything not chosen granted at the end; whose choice it is (player, team, world) stays open in [exclusive choices](/proposals/exclusive-choices.md), question 1.
4. Should a friend who joins late land at the group's stage, with a way to read the story so far?
5. Do you want any hard lock the graph can't give, such as AStages on a dimension?

[^vision]: The vision: "Stages", "Audience", "Known pillars" and "Open questions".
[^scripts]: No file under `minecraft/kubejs/*_scripts/` mentions stages, and `minecraft/config/astages/simple/astages/` is empty (searched 2026-11-03).
[^modlist]: `reference/modlist.csv`: Astages 2.5.3-1.21.1 enabled.
[^contracts]: Contracts: "What the mods support", "Limits that shape the design", "Exploits and fixes", "Versions" and "Open questions".
[^draft]: Materials draft: section 6.3 for the re-gating table, section 3.8 for the consignment schedule (M1 opens on a washed-ore batch and a working fan; M4 on the first noble contract).
[^merchant]: The merchant: "Mechanics to settle", multiplayer.
[^astages-research]: Research file: player scope and server scope, no team concept.
[^heat]: Create Heat JS API: `addBlockHeatSource`, `addFluidHeatSource` and related builder methods; no stage hook is listed.
