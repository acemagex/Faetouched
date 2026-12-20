---
type: Mod
title: Supplementaries
description: Vanilla+ blocks and items such as jars, signposts, faucets, weather vanes, spring launchers and sconces.
resource: https://modrinth.com/mod/fFEIiSDQ
tags: [building, decoration, game-mechanics, utility]
mods: { supplementaries: "1.21.1-4.1.7" }
integrates: [amendments, bettercombat, biomesoplenty, create, curios, doubledoors, dynamictreesplus, emi, farmersdelight, framedblocks, immediatelyfast, jade, jei, sodium, suppsquared, waystones, xercapaint]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:32:01Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/supplementaries-1.21.1-4.1.4-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/supplementaries
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: dumps
    resource: ../../reference/dumps/full/tags.txt
    title: Generated tag dump, with reference/dumps/item.txt and entity_type.txt
  - id: cl
    resource: https://modrinth.com/mod/fFEIiSDQ/changelog
    title: Supplementaries 4.1.0 to 4.1.4 changelogs, read 2026-11-26
files: [../../minecraft/config/supplementaries-client.toml, ../../minecraft/config/supplementaries-common.toml]
---

# What it adds

- Vanilla+ additions: jars, signposts, faucets, weather vanes, spring launchers, sconces, planters, lights and automation blocks.[^modrinth]
- 427 items, 247 blocks, 1 fluid and 16 entity types are registered (registry dumps, 2026-11-26).[^meta]
- 4.1 added a redstone lantern (`supplementaries:redstone_lantern`), cannon animations and changes (entities passed through take damage, piñatas can be fired), the whimsy and carousel enchantments for quivers and lunch baskets, soap that removes armour trims and an option to draw flags flat. Since 4.1 a feature's tags are turned off along with the feature.[^cl]
- Bundles Sable Companion (id sablecompanion) and MixinSquared inside its jar.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Moonlight Lib](/archive/mods-legacy/moonlight.md)[^meta]
- **Required by:** [Supplementaries Squared](/archive/mods-legacy/suppsquared.md)[^meta]
- **Optional / integrates with:** [Amendments](/archive/mods-legacy/amendments.md), [Create](/mods/create.md)[^meta]

# Config

- [minecraft/config/supplementaries-client.toml](../../minecraft/config/supplementaries-client.toml): client settings
- [minecraft/config/supplementaries-common.toml](../../minecraft/config/supplementaries-common.toml): common settings
- The first launch on 4.1.4 added `redstone_lantern`, the whimsy and carousel switches (with `stasis`, now under `tools.enchantments`), Environmental mud ball compat and the client's `render_2d` for flags (2026-11-26).[^cl]

# Integration points

- [Amendments](/archive/mods-legacy/amendments.md): an optional dependency; `AmendmentsCompat` works with Amendments' cauldrons, falling lanterns and configs, so the two share those features.[^meta][^jar]
- [Better Combat](/mods/bettercombat.md): weapon attributes for the wrench (`data/supplementaries/weapon_attributes/wrench.json`, parent `bettercombat:dagger`), so Better Combat treats it as a dagger.[^jar]
- [Biomes O' Plenty](/mods/biomesoplenty.md): optional entries in its `flower_box_plantable` item tag let Biomes O' Plenty plants such as `biomesoplenty:bush` and `biomesoplenty:cattail` go in flower boxes.[^jar][^dumps]
- [Dynamic Trees Plus](/archive/mods-legacy/dynamictreesplus.md): its `flower_box_plantable` item tag also lists Dynamic Trees Plus's pillar, pipe and saguaro cactus seeds, so they can go in flower boxes.[^dumps][^jar]
- [Chipped](/archive/mods-legacy/chipped.md): optional entries in its `un_rotatable` block tag mark Chipped's four workbenches (`chipped:tinkering_table` and the carpenter's, loom and mason tables) as not rotatable.[^jar][^dumps]
- [Create](/mods/create.md): an optional dependency; display sources and targets (notice board, blackboard, clock, globe, wind vane, speaker block, item display), contraption behaviours (bamboo spikes, flint block, hourglass), schematic requirements, `create:` block and item tags, and haunting, mixing and splashing recipes loaded only with Create.[^meta][^jar]
- [Critters and Companions](/archive/mods-legacy/crittersandcompanions.md): catchable-mob data (`data/supplementaries/catchable_mobs_properties/crittersandcompanions_*.json`) for its dragonfly, ferret, leaf insect, otter and red panda, so they can be caught in jars.[^jar]
- [Curios](/mods/curios.md): the quiver and keys go in the Curios belt slot (`curios:belt` tag), and `CuriosCompat` finds them there.[^meta][^jar]
- [Double Doors](/archive/mods-legacy/doubledoors.md): its gold door (`GoldDoorBlock`) opens double doors when Double Doors is loaded, checked through `CompatHandler.DOUBLEDOORS`.[^jar]
- [EMI](/mods/emi.md): an EMI plugin with its crafting and world-interaction recipes.[^meta][^jar]
- [Farmer's Delight](/mods/farmersdelight.md): cutting-board salvaging recipes, pancake and rich-soil planter recipes, its soups and drinks as jar fluids, straw from flax, and `farmersdelight:` tags (knife-mineable, ropes, tray heat sources), all loaded only with Farmer's Delight.[^meta][^jar]
- [FramedBlocks](/archive/mods-legacy/framedblocks.md): a framed sign post (`integration/framedblocks`).[^meta][^jar]
- [ImmediatelyFast](/archive/mods-legacy/immediatelyfast.md): compat mixins `mixins/neoforge/compat/CompatIFMapAtlasTextureMixin` and `CompatIFMapTextureMixin2` patch ImmediatelyFast's map atlas textures.[^jar]
- [Jade](/mods/jade.md): a Jade plugin (`JadeCompat`, annotated `@WailaPlugin`) for the hat stand and for hiding what safes and presents hold.[^jar]
- [JEI](/archive/mods-legacy/jei.md): a JEI plugin with its crafting recipes.[^meta][^jar]
- [Joy of Painting](/archive/mods-legacy/xercapaint.md): an optional entry in its `rotatable` entity-type tag marks the `xercapaint:easel` entity as rotatable.[^jar][^dumps]
- [Rotten Creatures](/archive/mods-legacy/rottencreatures.md): catchable-mob data (`data/supplementaries/catchable_mobs_properties/rottencreatures_*.json`), so its scarab can be caught in jars.[^jar][^dumps]
- [Sodium](/mods/sodium.md): compat mixin `mixins/neoforge/compat/CompatSodiumFluidRendererMixin` patches Sodium's fluid renderer where it lights fluid quads.[^jar]
- [Supplementaries Squared](/archive/mods-legacy/suppsquared.md): when its add-on is loaded, the item shelf recipe is switched off and the red merchant gains lantern trades.[^meta][^jar]
- [Waystones](/mods/waystones.md): a waystone map-marker type (`moonlight/map_marker/waystone.json`, loaded only with Waystones), backed by Waystones' API.[^meta][^jar]
- An `integration/flywheel` package renders the bellows through Flywheel, which ships inside Create rather than as a separate mod.[^meta][^jar]
- Its AppleSkin and Dynamic Trees compat classes are empty stubs in this NeoForge build, so neither is listed.[^jar]
- Its tags also have optional entries for Beautify! (a hanging-pots tag in the wall-lantern blacklist) and Create Deco (brick items in `throwable_bricks`), but neither mod defines them at the installed version, so the entries match nothing and neither mod is listed.[^jar][^dumps]
- Also has compat for many mods that are not in the pack, among them Quark, Twilight Forest, Tetra, Trinkets, REI, Map Atlases, Shulker Box Tooltip, Sable, Serene Seasons, Neapolitan and JEED (recipes of its types).[^meta][^jar]

# Test pack

`test`: adds 427 items, 247 blocks, 1 fluid, 16 entity types, worldgen, no recipe types.

# Open questions

- Several integration namespaces (Quark, Serene Seasons, Neapolitan, Trinkets, Sable) belong to mods that are not in the pack, so that integration stays inactive.

[^jar]: Installed jar metadata (description, authors, license, dependencies), plus its integration code, compat mixins and data.
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
[^dumps]: `reference/dumps/full/tags.txt` (Supplementaries' tags as resolved in game), `item.txt` and `entity_type.txt`, checked on 2026-10-20.
[^cl]: Supplementaries 4.1.0 to 4.1.4 changelogs on Modrinth, read 2026-11-26; config entries as written by the first launch on the new version.
