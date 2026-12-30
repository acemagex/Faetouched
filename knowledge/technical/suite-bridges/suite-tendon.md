---
title: "Tendon (Faetouched Pack Integration)"
summary: "Faetouched pack integration notes for Tendon (0.3.1): client-only procedural IK for EntityJS/GeckoLib creatures, live Leshy rig file, and Stage 2+ notes."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/tendon/gradle.properties
  - minecraft/kubejs/assets/faetouched/tendon/**
depends_on:
  - suite/tendon/docs/index.md
relates_to:
  - knowledge/world/creatures/custom-mob-engineering.md
  - knowledge/world/creatures/leshy-rig-and-ik.md
---

# Tendon (Pack Integration)

Tendon (`tendon`, package `dev.acemagex.tendon`, version `0.3.1`, standalone client-only mod with zero suite dependencies) applies post-animation procedural inverse kinematics to GeckoLib creatures in Faetouched so feet hold uneven ground, quadrupedal palms bear weight on slopes, and arms fold clear of terrain.

> **Canonical standalone technical docs:** [suite/tendon/docs/index.md](../../../suite/tendon/docs/index.md) ([README](../../../suite/tendon/README.md)).
> **Archived v1 mod diary & IK proposal:** [archive/pilot-v1-world/tendon.md](../../archive/pilot-v1-world/tendon.md) and [archive/proposals/ik-mod.md](../../archive/proposals/ik-mod.md).

## Canonical Documentation Map (`suite/tendon/docs/`)

| Area | Canonical Docs |
|---|---|
| Render pipeline, client commands, GeckoLib/JOML traps & benchmarks | [architecture.md](../../../suite/tendon/docs/architecture.md) |
| Creature JSON schema (`schemas/creature.schema.json`), leg/arm/palm keys | [data-formats.md](../../../suite/tendon/docs/data-formats.md) |

## Faetouched Pack Usage

- **Mob architecture boundary:** Custom pack mobs are built with **EntityJS + KubeJS scripts** plus relevant `suite/` mods ([Custom Mob Engineering](../../world/creatures/custom-mob-engineering.md)). Tendon handles **client visual IK only** — it never alters hitboxes, server movement, or AI (hierarchical AI and terrain way-finding belong to **Instinct**, `suite/instinct/`, `#45`).
- **Live creature configs (`minecraft/kubejs/assets/faetouched/tendon/`):**
  - `leshy.json` — Fits the five-block Leshy's legs, pelvis sink, quadrupedal sprint palms, and arm clearance; see [Leshy Rig & IK](../../world/creatures/leshy-rig-and-ik.md) for bone pivots, palm windows, and tuning history.
- **Hot-reload & debugging:** Edit resource-pack JSON under `minecraft/kubejs/assets/faetouched/tendon/` and restart the game to see it (`F3+T` reloads it too, but hangs this pack with a world open); use `/tendon` client debug commands (`architecture.md`) to inspect ground hits, target pins, and per-frame timing (ceiling ≤ 0.5 ms/frame for 30 fitted creatures).
- **Only the pack's own creatures get a file** (the author, 2026-12-16): a vanilla leg is one stiff box, and Alex's Caves' dinosaurs have a leg solver of their own. What stages 2 and 3 are: [Deferred work](../../gameplay/suite-roadmap/deferred-and-compat.md).
