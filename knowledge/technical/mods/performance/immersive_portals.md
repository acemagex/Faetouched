---
title: Immersive Portals
summary: See-through portals between dimensions (6.0.7). Needs Faetouched Fixes 1.18.0; 1.20.0 for far land, 1.26.0 for crossing events, 1.30.0 for Photon.
kind: reference
status: active
updated: 2026-12-31
relates_to:
  - fixes/docs/immersive-portals.md
  - knowledge/technical/mods/performance/sodium.md
  - knowledge/technical/mods/performance/unium.md
---

# Immersive Portals

**Mod IDs:** `immersive_portals_core`, `imm_ptl`, `q_misc_util`, all `6.0.7` (Modrinth `immersive-portals-neoforge`, Apache-2.0, client and server). In the pack for good, the author's decision of 2026-12-23. It needs Cloth Config, which its own file does not declare: without it the game stops at load. The author built a portal of their own in the game (pass AA, 2026-12-23): "Immersive portals work. Very cool. Cogs rendered correctly."

## Role in Faetouched

A candidate for the lobby world: a see-through portal the player walks through ([ideas](../../../ideas.md)). It shows other dimensions of the **same** world only, never another save or a server not yet joined, so a lobby portal needs the lobby to be a dimension of the chosen world.

## Beside the Pack's Mods

| Mod | Beside 6.0.7 | State |
|---|---|---|
| Sodium `0.8.15` | Stops the game; loses terrain with a portal into the same dimension | Mended |
| Create / Flywheel `1.0.6` | Moving parts missing through portals | Mended; a contraption halfway through a portal is not checked |
| Entity Culling `1.12.3` | Entities and chests missing through portals | Mended |
| BadOptimizations `3.0.1` | Wrong light and sky colour through portals | Mended |
| Iris `1.8.14-beta.1` | Draws portals; one extra world view per portal | Works, costs frame rate |
| Unium `2.1` | The far land disappears in every world | Mended for the dimension the player stands in (`1.20.0`); needs `distantPreviews = true` |
| Mods that listen for a change of dimension | Told nothing when a player or a mob crosses a portal: dimension quests and stage locks miss it | Mended (`1.26.0`) |
| C2ME `0.4.0-alpha.0.124` | Immersive Portals logs `Chunk loading failure` while new chunks generate; so it does without C2ME; no gap seen in the terrain | A false alarm: the chunks named had all loaded, and those near the player were ticking |
| Lithium `0.15.4` | No failure seen | Lightly tested |
| Heddle | Beside a portal, GeckoLib props restarted their animation every frame, guides on blocks vanished, and outlines showed through the portal | Mended in Heddle `0.26.4`; a portal within one dimension can still draw an x-ray guide wrong |

The fixes, their causes and their limits are in [Faetouched Fixes: Immersive Portals](../../../../fixes/docs/immersive-portals.md).

**Jade** passes over `immersive_portals:loading_indicator`, the text in a portal that still loads, since it has no name (`minecraft/config/jade/hide-entities.json`). If an update removes or names the entity, take the line out.

## Other Versions

The official NeoForge port has had no release since `6.0.7` (2025-06-18). Two forks state support for Sodium 0.8; neither is tested in the pack:

- **Immersive Portals CE** (UpperMoon0, Apache-2.0): Sodium `0.8.12`, Iris `1.8.14-beta.1`, Create `6.0.10`.
- **Immersive Portals Revamped** (Alex-Guha, PolyForm Shield 1.0.0): actively maintained. Its licence does not allow copying its code into `fixes/`.

## Sources

- [Official repository](https://github.com/iPortalTeam/ImmersivePortalsModForNeo), its open pull request 71 (Sodium 0.8), and the [CE repository](https://github.com/UpperMoon0/ImmersivePortals), read 2026-12-22.
