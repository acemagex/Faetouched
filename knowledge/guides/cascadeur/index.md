---
title: Cascadeur Mob Animation
summary: Authoring blocky Minecraft GeckoLib mob animations in Cascadeur 2026.3+ via glTF, Test C biped rigging, AutoPosing + AutoPhysics, one-shot moves, and audit gates.
kind: router
status: active
updated: 2026-12-20
---

# Cascadeur Mob Animation

End-to-end pipeline for animating Faetouched custom creatures in Cascadeur 2026.3+ and exporting loops and one-shot moves back into GeckoLib `4.9.6`.

| Guide | Scope |
|---|---|
| [Setup, Bridge & Test C Rigging](setup-and-rigging.md) | Cascadeur 2026.3.2 setup, CLI (`tools/cascadeur.js`) and MCP access, license rules, `.bbmodel` → `.glb`/`.qrigcasc` export, and calibrated `MinecraftBiped` gait profiles (`walk`, `jog`, `quadruped_sprint`) |
| [Posing, AutoPhysics, One-Shot Moves & Export](posing-physics-and-export.md) | Sparse 2-pass AutoPosing, heel-to-toe foot beats, 4-stride tiling, waiting for full AutoPhysics, one-shot moves & overlays (`mob-overlay.js`), and converting `.glb` back to GeckoLib (`gltf-to-geckolib.js` / `mob-export.js`) |
| [Audit Gates, Failure Modes & Repair](audits-and-failure-modes.md) | Gate 1 (`cascadeur-rig-audit.py`, `cascadeur-leshy-audit.py`), Gate 2 (3-angle + foot close-up contact sheets), all 16 known failure modes, repair checklists, and UI shortcuts |

## Related Guides

- **What each version of Cascadeur added, and the twelve things worth trying:** [every update](../../../reference/research/2026-12-30-cascadeur-updates.md). Read, not tried: the tests wait for the author.
- **Source models & glowmasks:** [Blockbench Modeling](../blockbench/index.md)
- **Leshy locomotion spec & Tendon IK:** [The Leshy: Design, Locomotion & Fight](../../world/creatures/leshy-design.md), [Leshy Rig & Tendon IK](../../world/creatures/leshy-rig-and-ik.md)
