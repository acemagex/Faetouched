---
title: Keeper Wisps
summary: "On death, wisps hold your inventory rows and some experience where you died until you take them back."
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/keeper_wisps.json5
---

# Keeper Wisps

**Mod ID:** `keeper_wisps` `1.0.4+1.21.1+neoforge` (`keeper-wisps-1.0.4+1.21.1+neoforge.jar`)

## What it adds

By ZipeStudio and NaffyZacky (the jar's authors field); "All Rights Reserved" in the jar, with the licence terms in the project's own LICENSE file. One entity type, `keeper_wisps:wisp`, and no items or blocks. How it plays, from its mod page (not yet tried in game):

- **Wisps instead of scattered drops.** A player who dies with at least 8 levels leaves wisps at the spot; below level 8 items drop as in vanilla. Each wisp holds one part of the inventory, and each needs one more level:

  | Wisp | Level | Holds |
  |---|---|---|
  | 1st | 8 | Hotbar |
  | 2nd | 9 | Armour and offhand, and accessories from other mods |
  | 3rd | 10 | Bottom row |
  | 4th | 11 | Middle row |
  | 5th | 12 | Top row |

  Rows without a wisp drop on the ground.
- **Experience:** the player gets back what vanilla gives (7 points a level, up to 100); the wisps hold the first 7, 9, 11, 13 and 15 points and the rest drops as orbs. Above level 12 the wisps also keep 10% of the experience vanilla would destroy.
- **Taking items back:** look a wisp in the eyes while it looks back; after about a second it grows and sparkles, and a right-click returns the items to the slots they came from. Punching a wisp kills it at once and drops everything on the ground.
- **Wisp behaviour:** they never despawn, only players can hurt them, they float through blocks and stay within 3 blocks up or down and 8 across of the death spot. Colour shows the load: orange for 1 to 5 slots, blue for 6 or more, green for experience only.
- **Limits:** Survival only, and off while the `keepInventory` game rule is on. Needed on client and server.
- Two mixins, `LivingEntity` and `ServerLevel`, both required.

## Role in the pack

One of the author's picks from the November mod-scout dry run, as a possible replacement for [Gravestone Mod](../../../archive/mods-legacy/gravestone.md) with its config to be tested ([Now](../../../now.md), "Daily mod scout"). The author installed it on 2026-11-27 and disabled Gravestone and [Gravestone Curios Compatibility](../../../archive/mods-legacy/gravestonecurioscompat.md) the same day. Whether the swap is final has not been said.

## Dependencies

- **Requires:** nothing beyond NeoForge.
- **Optional / integrates with:** [Curios](../../../archive/mods-legacy/curios.md).

## Config

- [keeper_wisps.json5](../../../../minecraft/config/keeper_wisps.json5), read at start (changes need a restart), all at defaults:
  - `excess_xp_refund` (0.1): the share of the experience above the last wisp's level that the wisps keep, 0.0 to 1.0.
  - `first_wisp_level` (8): the level needed for the first wisp.
  - `levels_per_wisp` (1): extra levels for each next wisp.
  - `require_eye_contact` (true): whether the wisp has to look back before items can be taken.

## Integration points

- [Curios](../../../archive/mods-legacy/curios.md): a `CuriosCompat` class, switched on when Curios is loaded (the log: "Enabled curios compat"); by the mod page the second wisp holds accessories with the armour.
- Also has compat for Accessories (and, by its page, Trinkets), neither in the pack.

## Test pack

`test`: adds 1 entity type.

## Open questions

- Seen in game: it loads and its Curios compat switches on (2026-11-27). No death has been tried with it.
- The level gate is the main thing to judge: with defaults a player under level 8 loses items to the ground as in vanilla, where Gravestone kept everything at any level. `first_wisp_level` and `levels_per_wisp` can lower it (whether 0 is accepted was not read).
- To test, as the scout pick asked: Curios items returning to their slots; a death in lava or the void; a death inside a [ward](../../../gameplay/index.md)'s column or under a gas cloud; wisps against the pack's mob mods (the page says only players can hurt them); what happens to the wisps of a player who dies again before collecting.
- The wisp is an entity that never despawns: whether it counts toward mob caps or shows in the visualizer's Mobs tab is unknown.
- The author still has Gravestone's and its Curios addon's jars and configs (disabled); remove or keep is the author's call.

## Sources

- Installed jar `keeper-wisps-1.0.4+1.21.1+neoforge.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/keeper_wisps.json5`.
