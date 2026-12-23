---
title: "Faetouched Fixes: Immersive Portals"
summary: "Five client fixes that run Immersive Portals 6.0.7 beside Sodium 0.8, Flywheel, Entity Culling and BadOptimizations, and what they cannot mend."
kind: reference
status: active
updated: 2026-12-22
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/immersiveportals/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/immersiveportals/**
  - fixes/src/main/java/net/faetouched/fixes/core/MixinRemoval.java
depends_on:
  - fixes/docs/architecture.md
relates_to:
  - knowledge/technical/mods/performance/immersive_portals.md
---

# Immersive Portals Fixes

Immersive Portals `6.0.7` is built for Sodium 0.6 and stops the game beside Sodium `0.8.15`. These five fixes are client-only and every one is gated on `immersive_portals_core 6.0.7`, so nothing changes in a game without the mod.

**The common cause:** a portal draws the world several times in one frame, from different places and dimensions. Sodium, Flywheel, Entity Culling and BadOptimizations each keep one answer for the one view they expect.

## `immersive_portals_sodium`

- **Targets:** `sodium 0.8.15+mc1.21.1`.
- **Problem:** Two mixins of `imm_ptl_compat.mixins.json` (`MixinSodiumOcclusionCuller`, `MixinSodiumViewport`) aim at code Sodium 0.8 no longer has, and the game stops. Sodium 0.8 also caches draw commands per region, so a portal into the same dimension erases terrain from the portal and from the player's own view.
- **Fix:** `MixinRemoval` takes the two entries out of the config while Mixin selects configs; `OcclusionCullerMixin` and `ViewportMixin` replace them. `MultiDrawBatchMixin` and `DefaultChunkRendererMixin` rebuild a cached batch when another view's render list filled it (`ViewOwner`). The owner sits on the batch because Iris swaps batches for its shadow pass every frame.
- **Difference from the original:** Outside portal views Sodium's own cave culling stays on. `6.0.7` turns it off for the whole game. At one spot in a generated world the game draws 654 sections instead of 966 in the air, and 676 instead of 763 in a sealed room underground.

## `immersive_portals_nested`

- **Problem:** `6.0.7` blocks `LevelRenderer.allChanged` while a portal is drawn, also for a dimension created at that moment. A portal seen through a portal into a dimension not visited yet crashes (`getSectionRenderDispatcher()` is null).
- **Fix:** `WorldRenderInfo.isRendering()` answers false while a client world is being created.

## `immersive_portals_flywheel`

- **Targets:** `flywheel 1.0.6` (nested in Create `6.0.10`).
- **Problem:** Flywheel draws one level from one view, and takes machines off the ordinary draw list when a chunk is built. Create's moving parts are missing through portals.
- **Fix:** Views through portals use Create's ordinary renderers, machines stay listed, and Flywheel keeps the player's own view.

## `immersive_portals_culling`

- **Targets:** `entityculling 1.12.3`.
- **Problem:** Entity Culling judges each entity and block entity from the player's own eyes. What a wall hides from the player is missing through a portal too.
- **Fix:** What a portal view draws is marked visible with Entity Culling's own `setCulled(false)`, which lapses after one second. The two mixins have priority 500 to run ahead of its check.

## `immersive_portals_lightmap`

- **Targets:** `badoptimizations 3.0.1`.
- **Problem:** One static record (`CommonColorFactors`) says whether light or sky colour changed, and the first dimension to ask uses it up. Other dimensions keep their first value: a full-bright room, a dim overworld or a black sky.
- **Fix:** While several dimensions are loaded, and during and just after a portal view (`SharedColors`), the record always answers "changed", as the game does without BadOptimizations.
- **Limit:** Rain in the sky colour comes from the player's own dimension.

## What Stays Broken

- **Unium's distant terrain previews are off** in every world while Immersive Portals is installed. It replaces the client's chunk store (`ImmPtlClientChunkMap`), which the previews are built into.
- **A portal cannot show another save or another server.** Both sides must be dimensions of the world the player is in.
- **`Chunk loading failure` in the log** comes from Immersive Portals while new chunks generate. Seen 9 to 97 times a run with C2ME, not at all in the one run without it; the terrain looked at is complete. The code path is not traced.
- **Shader packs draw a whole extra view per portal.** Immersive Portals warns that Complementary may break; the views tested draw correctly.
- **A contraption or minecart halfway through a portal** may be drawn whole on both sides: Flywheel does not cut at the portal's plane. From source, not observed. Immersive Portals CE falls back to ordinary renderers there.

## Checked and Not Checked

- **In a scripted single-player client:** portals in one dimension, to the nether and nested to the End; walking through; a flat and a generated world; Complementary Reimagined `r5.6.1` on, off and toggled with portals loaded. Checked on an Nvidia card only; `6.0.7` picks another depth format on AMD and Intel.
- **On a dedicated server:** the mod loads with the full pack. No player and no portal.
- **Not checked:** multiplayer, mirrors, scaled or rotating portals, moving contraptions, long sessions, and two repairs of Immersive Portals CE that are not adopted (block updates arriving while a section is first built, chunk events pending over a renderer reload).

## Cost

Mean frame time of 600 frames in a flat world, 1280×720 on an RTX 3060, in two runs. The times move a lot with whatever else the computer does, so read them as a rough size only:

| Scene | No portal in view | One portal in view |
|---|---|---|
| Shaders off | 0.86 and 0.95 ms | 1.54 and 1.80 ms |
| Complementary | 3.44 and 8.42 ms | 6.02 and 8.90 ms |

A portal seen through a portal with Complementary takes about 25 ms (one run).

## Remove When

The pack moves to a release or fork that supports Sodium 0.8, or drops Immersive Portals. A changed version of any target switches its fix off; without `immersive_portals_sodium` the game does not start beside Immersive Portals.

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java). The Sodium and Flywheel approaches are adapted from Immersive Portals and Immersive Portals CE under the Apache License 2.0: [licence and notice](../src/main/resources/META-INF/licenses/immersive_portals.txt).
