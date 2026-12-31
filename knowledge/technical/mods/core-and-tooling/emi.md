---
title: EMI
summary: "The pack's recipe viewer; JEI runs alongside it for compatibility."
kind: reference
status: active
updated: 2026-12-31
---

# EMI

**Mod ID:** `emi` `1.1.24+1.21.1+neoforge` (`emi-1.1.24+1.21.1+neoforge.jar`)

## Role in the pack

The recipe viewer, and a hard requirement (see the [vision](../../../vision/pack-vision.md)). A mod that breaks EMI doesn't go in.

## Setup

- JEI `19.76.1.484` is installed alongside EMI. EMI supports JEI plugins, so mods that only integrate with JEI still show their recipes in EMI. JEI's own interface needs no config change to stay out of the way: EMI's `JemiPlugin.registerRuntime` gives JEI its own ingredient list, bookmark overlay, recipe screen and filter in place of JEI's, so JEI's interface doesn't appear (verified in EMI `1.1.24` bytecode).
- Too Many Recipe Viewers would have replaced JEI, and using it would have forced several mod downgrades; it was disabled, then removed on 2026-10-28.

- **Hiding an item for good:** a file in `kubejs/assets/emi/index/stacks/` with `"disable": true` and the IDs under `"filters"` takes it out of the list, off the pages' machine icons, and drops every recipe that shows it. KubeJS's `removeEntries` only takes it out of the list. A file in `kubejs/assets/emi/recipe/filters/` hides recipes by `id` or a whole page by `category`. EMI reads both only from the namespace `emi`.

## Dependencies

- **Required by:** [EMI Enchanting](../../../archive/mods-legacy/emi_enchanting.md), [EMI Loot](../../../archive/mods-legacy/emi_loot.md), [EMI Ores](../../../archive/mods-legacy/emi_ores.md), [EMIffect](../../../archive/mods-legacy/emiffect.md), [EMI++](../content-and-qol/emixx.md), [EMI Addon: Extra Mod Integrations](../../../archive/mods-legacy/extra_mod_integrations.md).

## Integration points

- [Sodium](../performance/sodium.md): its stack batcher looks up Sodium's sprite utility by name when Sodium is present, so animated item textures keep working.
- EMI loads JEI plugins, but JEI is on this concept's `mods:` line, so it is not listed in `integrates`.
- The other direction, added 2026-10-29: [The Twilight Forest](../mobs-and-combat/twilightforest.md), [BCLib](../worldgen/bclib.md), [BetterEnd](../worldgen/betterend.md) and [BetterNether](../worldgen/betternether.md) ship EMI plugins of their own (see their concepts).

## Test pack

`light`: recipe viewer for checking recipes and Multiblocked2 previews in the light pack. Pinned, pending the author's confirmation.

## Open questions

- Which mods' JEI pages render badly in EMI? Note them here when found.

## Sources

- Installed jar `emi-1.1.24+1.21.1+neoforge.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
