---
title: "0013 Factories Use Multiblocked2"
summary: Replace MMR with Multiblocked2 (with LDLib2 and Photon) for recipe-shaped factory frames; interactive/unloaded blocks belong to planned Hand and Hearth.
kind: decision
status: active
supersedes: knowledge/archive/decisions/0003-factories-use-mmr.md
updated: 2026-12-20
relates_to:
  - knowledge/gameplay/factories.md
  - knowledge/technical/mbd2/mbd2-machine-design.md
  - knowledge/technical/mbd2/mbd2-file-format.md
---

# 0013 Factories Use Multiblocked2

## Context

Factory machines need state-driven custom models and animations ([factories](../gameplay/factories.md)). [Archived ADR 0003](../archive/decisions/0003-factories-use-mmr.md) chose Modular Machinery Reborn (MMR), but source inspection (2026-11-20) showed MMR only swaps static controller models with no animation support, while Custom Machinery still lacked EMI support.

## Decision

- **Adopt Multiblocked2 + LDLib2 + Photon** for recipe-shaped factory frames (superseding [ADR 0003](../archive/decisions/0003-factories-use-mmr.md); MMR and MMR Create disabled). MBD2 provides per-state block/GeckoLib animated renderers, repeatable multiblock layers, Create stress/RPM, KubeJS hooks, and EMI integration.
- **Text-generated machine definitions (amended 2026-11-21):** Define machines as JSON specs in git compiled to MBD2's plain-NBT machine files via Node generator (never hand-edited in the in-game GUI), enabling Create kinetic machines that KubeJS startup scripts cannot register directly.
- **Capability boundary (amended 2026-11-30; confirmed 2026-12-19):** Any machine that is recipe-shaped and only needs to run while loaded (including smaller machines like textile scutchers/hacklers) uses **Multiblocked2**. Any block needing multiple clickable parts, player-read physical states, or progression while unloaded goes to **`Hand and Hearth`** (a planned custom pack mod not yet built, alongside planned future mods **`Haft and Helm`** and **`Effluvia`**).

## Consequences

- Animated GeckoLib models draw every frame, so reserve full animation for showpiece machines rather than dozens of duplicate blocks.
- Filler-block tier bonuses fire on block counts (not tags), and three former MMR built-ins (block edits, XP outputs, loot/command outputs) move to KubeJS scripts ([MBD2 machines](../technical/mbd2/mbd2-machine-design.md)).
- LDLib2 is now installed as a hard dependency.

## Revisit If

- Factory slices require heavy scripting workarounds in MBD2, or LDLib2/GeckoLib/Create updates break MBD2 compatibility.

## Sources

- Archived v1 ADR: [0013-factories-use-mbd2.md](../archive/decisions-v1/0013-factories-use-mbd2.md) (source audits of MBD2 21.1.3, MMR 3.0.23/25, Custom Machinery 0.10.77).
