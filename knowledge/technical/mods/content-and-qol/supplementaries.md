---
title: Supplementaries
summary: "Vanilla+ blocks and items such as jars, signposts, faucets, weather vanes, spring launchers and sconces."
kind: reference
status: active
updated: 2026-12-31
covers:
  - minecraft/config/supplementaries-client.toml
  - minecraft/config/supplementaries-common.toml
  - minecraft/kubejs/assets/supplementaries/sounds.json
---

# Supplementaries

**Mod ID:** `supplementaries` `1.21.1-4.1.8`

## What it adds

- Vanilla+ additions: jars, signposts, faucets, weather vanes, spring launchers, sconces, planters, lights and automation blocks.
- 427 items, 247 blocks, 1 fluid and 16 entity types are registered (registry dumps, 2026-11-26).
- 4.1 added a redstone lantern (`supplementaries:redstone_lantern`), cannon animations and changes (entities passed through take damage, piñatas can be fired), the whimsy and carousel enchantments for quivers and lunch baskets, soap that removes armour trims and an option to draw flags flat. Since 4.1 a feature's tags are turned off along with the feature.
- Bundles Sable Companion (id sablecompanion) and MixinSquared inside its jar.

## Role in the pack

No pack-specific role decided yet.

**A parrot near a Plunderer** imitates it. The mod's `sounds.json` names the sound without `supplementaries:`, so nothing was heard; the pack's `minecraft/kubejs/assets/supplementaries/sounds.json` repeats that one entry with the whole name. **When the mod is updated:** if its own entry `entity.parrot.imitate.plunderer` has the whole name, recycle ours.

## Dependencies

- **Requires:** [Moonlight Lib](../../../archive/mods-legacy/moonlight.md)
- **Required by:** [Supplementaries Squared](../../../archive/mods-legacy/suppsquared.md)
- **Optional / integrates with:** [Amendments](../../../archive/mods-legacy/amendments.md), [Create](../core-and-tooling/create.md)

## Config

- [minecraft/config/supplementaries-client.toml](../../../../minecraft/config/supplementaries-client.toml): client settings
- [minecraft/config/supplementaries-common.toml](../../../../minecraft/config/supplementaries-common.toml): common settings
- The first launch on 4.1.4 added `redstone_lantern`, the whimsy and carousel switches (with `stasis`, now under `tools.enchantments`), Environmental mud ball compat and the client's `render_2d` for flags (2026-11-26).

## Integration points

- [Amendments](../../../archive/mods-legacy/amendments.md): an optional dependency; `AmendmentsCompat` works with Amendments' cauldrons, falling lanterns and configs, so the two share those features.
- [Better Combat](../mobs-and-combat/bettercombat.md): weapon attributes for the wrench (`data/supplementaries/weapon_attributes/wrench.json`, parent `bettercombat:dagger`), so Better Combat treats it as a dagger.
- [Biomes O' Plenty](../worldgen/biomesoplenty.md): optional entries in its `flower_box_plantable` item tag let Biomes O' Plenty plants such as `biomesoplenty:bush` and `biomesoplenty:cattail` go in flower boxes.
- [Dynamic Trees Plus](../../../archive/mods-legacy/dynamictreesplus.md): its `flower_box_plantable` item tag also lists Dynamic Trees Plus's pillar, pipe and saguaro cactus seeds, so they can go in flower boxes.
- [Create](../core-and-tooling/create.md): an optional dependency; display sources and targets (notice board, blackboard, clock, globe, wind vane, speaker block, item display), contraption behaviours (bamboo spikes, flint block, hourglass), schematic requirements, `create:` block and item tags, and haunting, mixing and splashing recipes loaded only with Create.
- [Critters and Companions](../../../archive/mods-legacy/crittersandcompanions.md) *(disabled in pack)*: catchable-mob data (`data/supplementaries/catchable_mobs_properties/crittersandcompanions_*.json`) for jar catching remains dormant while that mod is disabled.
- [Curios](../../../archive/mods-legacy/curios.md): the quiver and keys go in the Curios belt slot (`curios:belt` tag), and `CuriosCompat` finds them there.
- [Double Doors](../../../archive/mods-legacy/doubledoors.md): its gold door (`GoldDoorBlock`) opens double doors when Double Doors is loaded, checked through `CompatHandler.DOUBLEDOORS`.
- [EMI](../core-and-tooling/emi.md): an EMI plugin with its crafting and world-interaction recipes.
- [Farmer's Delight](../../../archive/mods-legacy/farmersdelight.md): cutting-board salvaging recipes, pancake and rich-soil planter recipes, its soups and drinks as jar fluids, straw from flax, and `farmersdelight:` tags (knife-mineable, ropes, tray heat sources), all loaded only with Farmer's Delight.
- [FramedBlocks](../../../archive/mods-legacy/framedblocks.md): a framed sign post (`integration/framedblocks`).
- [ImmediatelyFast](../../../archive/mods-legacy/immediatelyfast.md): compat mixins `mixins/neoforge/compat/CompatIFMapAtlasTextureMixin` and `CompatIFMapTextureMixin2` patch ImmediatelyFast's map atlas textures.
- [Jade](../../../archive/mods-legacy/jade.md): a Jade plugin (`JadeCompat`, annotated `@WailaPlugin`) for the hat stand and for hiding what safes and presents hold.
- [JEI](../../../archive/mods-legacy/jei.md): a JEI plugin with its crafting recipes.
- [Joy of Painting](../../../archive/mods-legacy/xercapaint.md): an optional entry in its `rotatable` entity-type tag marks the `xercapaint:easel` entity as rotatable.
- [Sodium](../performance/sodium.md): compat mixin `mixins/neoforge/compat/CompatSodiumFluidRendererMixin` patches Sodium's fluid renderer where it lights fluid quads.
- [Supplementaries Squared](../../../archive/mods-legacy/suppsquared.md): when its add-on is loaded, the item shelf recipe is switched off and the red merchant gains lantern trades.
- [Waystones](../../../archive/mods-legacy/waystones.md): a waystone map-marker type (`moonlight/map_marker/waystone.json`, loaded only with Waystones), backed by Waystones' API.
- An `integration/flywheel` package renders the bellows through Flywheel, which ships inside Create rather than as a separate mod.
- Its AppleSkin and Dynamic Trees compat classes are empty stubs in this NeoForge build, so neither is listed.
- Its tags also have optional entries for Beautify! (a hanging-pots tag in the wall-lantern blacklist) and Create Deco (brick items in `throwable_bricks`), but neither mod defines them at the installed version, so the entries match nothing and neither mod is listed.
- Also has compat for many mods that are not in the pack, among them Quark, Twilight Forest, Tetra, Trinkets, REI, Map Atlases, Shulker Box Tooltip, Sable, Serene Seasons, Neapolitan and JEED (recipes of its types).

## Test pack

`test`: adds 427 items, 247 blocks, 1 fluid, 16 entity types, worldgen, no recipe types.

## Open questions

- Several integration namespaces (Quark, Serene Seasons, Neapolitan, Trinkets, Sable) belong to mods that are not in the pack, so that integration stays inactive.

## Sources

- Read in `4.1.4` and the changelogs up to it (2026-11-26), not reread since; installed version: `reference/modlist.csv`.
- Tracked pack files: `minecraft/config/supplementaries-client.toml`, `minecraft/config/supplementaries-common.toml`.
