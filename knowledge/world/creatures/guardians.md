---
title: Territorial Boss Guardians
summary: Author design spec (B-227) for boss and miniboss area guardians — spawn validation, 48-block block-edit lock, depth caps, persistence, and anti-cheese rules.
kind: spec
status: draft
updated: 2026-12-20
relates_to:
  - knowledge/world/creatures/leshy-design.md
  - knowledge/world/creatures/index.md
---

# Territorial Boss Guardians

> **Status: Settled design, unbuilt (B-227).** Extracted from the old `systems/mobs.md` catalog so every future boss and miniboss spec can bind directly to one canonical contract.

## Invariants (Author Calls, 2026-12-17)

- **Validated placement, never random pack spawns:** Bosses and minibosses (such as [The Leshy](leshy-design.md)) first select a candidate location matching biome/world conditions, validate that the creature can actually navigate the local terrain, and only then spawn. Never place a guardian where players have already built or spent significant time.
- **Spherical defended territory (default radius ~48 blocks for Leshy):** Wider than aggro sensing (30 blocks), with a clear player message on entering and leaving the territory.
- **Anti-cheese block & machine lock:** While the guardian lives, **no player** may place blocks, break blocks, use buckets, trigger explosions, or operate machines inside the territory. Doors and chests remain usable.
- **Outside-the-ring immunity:** Attacks or projectiles hitting the guardian from *outside* its defended area deal **zero damage**, with a feedback message explaining why.
- **Vertical depth caps:**
  - **Surface guardians:** Protected volume extends only **10–20 blocks below the surface** (initial default: `15`, configurable) so underground mining is not arbitrarily blocked.
  - **Underground guardians:** Protected volume excludes the **top 5 layers of surface blocks**.
- **Guardian tree-felling:** A guardian may fell trees inside its own territory using standard breaking behaviour; felled trees do not auto-replant.
- **Permanent liberation on defeat:** Once the guardian is killed, the territory is unlocked permanently for all players.
- **Chunk persistence & leash:** Unloading chunks stores the guardian's **last standing position** (not merely its home origin). On chunk reload, it respawns at that last valid spot (falling back to home if obstructed) at **full health**. It never leaves its territory, and quickly de-aggros and regenerates whenever no player remains inside.

## Open Questions

- **Interaction with wards & claim raids:** How guardian territories interact with mob-exclusion wards (B-064) and territory claim raids (2026-11-27 concept) is unsettled.
- **Implementation vehicle:** Whether territory protection hooks live in KubeJS, a shared `suite/` module (e.g., Heddle/Instinct), or a dedicated boss helper.

## Sources

- Rescued verbatim from [mobs.md](../../archive/pilot-v1-world/mobs.md) (`## Guardians`, author answers 171A, 172, 173A, 180 on 2026-12-17).
