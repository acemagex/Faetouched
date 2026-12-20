---
title: Progression & Contracts
summary: Stage gating models, exclusive contract choices (M1-M7), exploit mitigations, open multiplayer/EMI decisions, and jar-verified FTB Quests/AStages internals.
kind: router
status: active
updated: 2026-12-20
---

# Progression & Contracts

Design proposals and jar-verified mechanical reference for Faetouched's four-stage progression and mutually exclusive fae contracts.

| Doc | Kind | Status | Read when you need... |
|---|---|---|---|
| [Stage Gating](stage-gating.md) | proposal | draft | Gating model comparison (Quest/AStages vs Item-Graph vs Hybrid), Stage 1–4 lock & signal candidates, Create Heat JS tie-in, and unified open progression decisions |
| [Contracts & Exclusive Choices](contracts-and-choices.md) | proposal | draft | `M1–M7` exclusive-choice mechanics, 5-row exploits & fixes table, Part 0 prototype test plan, and open design choices |
| [Stage Mechanics Reference](stage-mechanics-reference.md) | reference | active | Jar-verified bytecode & config facts for FTB Quests (`2101.1.41`), AStages (`2.5.3`), `astages_ftbquests` (`2.1.0` signature mismatch), Easy NPC (`7.22.2`), and KubeJS |

## Related Docs

- [Faetouched Vision](../../vision/pack-vision.md) — Four-stage story premise and Pillar 5 (EMI discoverability).
- [Story & Cast](../story/index.md) — Cast, plotline beats, and `C1–C10` exclusive choice pairs wired on `M1–M7`.
- [Economy (Stock Demand)](../economy.md) — Parked late-game rotating market unlocked at the end of Stage 3.
