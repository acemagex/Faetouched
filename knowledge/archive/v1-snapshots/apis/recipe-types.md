---
type: Scripting API
title: Recipe types
description: Every recipe type in the pack, the machine that runs it, whether a datapack or KubeJS can add recipes, and where to copy a schema from; plus the machines that are not recipe-driven.
tags: [recipes, datapack, kubejs]
mods: { amendments: "1.21-2.3.6", bclib: "21.0.35", betterend: "21.0.44", twilightforest: "4.8.3345", create: "6.0.10", create_mechanical_extruder: "1.21.1-2.2.1-6.0.10", createdieselgenerators: "1.21.1-1.3.16", createoreexcavation: "1.6.8", farmersdelight: "1.3.4", framedblocks: "10.6.3", justenoughbreeding: "3.3.1", modestmagic: "1.4.2", mbd2: "21.1.3", multibeds: "1.21.1-1.0", shetiphiancore: "1.21.1-1.1", reliable_recipes: "3.9.1+1.21.1", kubejs: "2101.7.2-build.381", kubejs_create: "2101.3.1-build.18", dg_js: "1.21.1-1.2.8", createcobblestone: "1.5.1+neoforge-1.21.1-160", createliquidfuel: "3.0.0-1.21.1", biomesoplenty: "21.1.0.14", jei: "19.76.1.484", supplementaries: "1.21.1-4.1.7", sophisticatedbackpacks: "3.26.27", sophisticatedcore: "1.5.49", xercapaint: "1.21.1-2.0.1", puzzleslib: "21.1.66", fairylights: "1.2.4" }
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:23:09Z }
sources:
  - id: types
    resource: ../../reference/dumps/recipe_type.txt
    title: Registry dump of recipe types (55 entries when written; 60 by 2026-11-18, with BetterEnd's and BCLib's three types and Twilight Forest's two, added since; BetterNether adds none)
  - id: added
    resource: ../../minecraft/mods/
    title: BetterEnd 21.0.39, BCLib 21.0.28 and Twilight Forest 4.8.3345 jars, read for the five types added on 2026-11-18
  - id: serializers
    resource: ../../reference/dumps/recipe_serializer.txt
    title: Registry dump of recipe serializers
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata; recipe_types_used counts each jar's recipe files by type
  - id: jars
    resource: ../../minecraft/mods/
    title: Installed jars, read for recipe files, kubejs.plugins.txt, kubejs/recipe_schema/ and class names (2026-10-20)
files: [../../tools/mod-meta.ps1]
---

# How to read this

A recipe **type** (left column) is what a machine looks up. A recipe file's `"type"` field names a **serializer**, which belongs to one type; most types have one serializer of the same name, and the exceptions are listed. Every type here was read from the registry dump,[^types] and every serializer from its dump.[^serializers]

**Datapack:** on 1.21 every `RecipeSerializer` provides a `MapCodec`, so any type with a serializer accepts recipes from a datapack at `data/<namespace>/recipe/<name>.json`. "Yes" below means that. "Special" flags a type whose recipes have no useful fields (the code does the work) or that only feeds a recipe viewer.

**KubeJS** (2101.7, KubeJS 7): "schema" means `event.recipes.<namespace>.<type>(...)` works with named arguments. The schema comes from a plugin named in a jar's `kubejs.plugins.txt` or from JSON files under `data/<namespace>/kubejs/recipe_schema/` in a jar.[^jars] Every type without a schema can still be added with `event.custom({...})`, which takes the same JSON a datapack would.

**Copy the schema from** is one recipe file inside the mod's own jar (or another pack jar) that uses the type.[^jars] `recipe_types_used` in `mod-meta.json` lists, for every jar, how many recipes of each serializer it ships, which also shows mods that add recipes to other mods' machines.[^meta]

# Recipe types

| Type | Machine or block | Datapack | KubeJS | Copy the schema from |
|---|---|---|---|---|
| `amendments:cauldron_crafting` | Cauldron holding a fluid (Amendments) | Yes | `event.custom` | No recipe in any jar; schema in `net/mehvahdjukaar/amendments/common/recipe/CauldronRecipe.class` |
| `bclib:alloying` | BetterEnd's End Stone Smelter: two `ingredients` into one result, with `experience` | Yes | `event.custom` | betterend: `data/betterend/recipe/additional_copper.json`[^added] |
| `bclib:smithing` | BetterEnd's anvils, struck with a hammer: `allowedTools` (a tool tag), `anvilLevel`, `damage` (wear on the hammer per craft) | Yes | `event.custom` | betterend: `data/betterend/recipe/aeternium_axe_head.json`[^added] |
| `betterend:infusion` | BetterEnd's infusion ritual: an `input` on the centre pedestal and `catalysts` on pedestals named by direction | Yes | `event.custom` | betterend: `data/betterend/recipe/aqua_affinity_book.json`[^added] |
| `chipped:workbench` | Chipped's seven workbenches | Yes; one file per bench lists the block tags it converts | `event.custom` | chipped: `data/chipped/recipe/alchemy_bench.json` |
| `create:basin` | Basin (generic basin recipe) | Yes | schema (kubejs_create) | No recipe in any jar; KubeJS schema `data/create/kubejs/recipe_schema/basin.json` in kubejs_create (Create's processing format) |
| `create:compacting` | Mechanical Press over a Basin | Yes | schema (kubejs_create) | create: `data/create/recipe/compacting/diorite_from_flint.json` |
| `create:conversion` | None: the recipe viewer's "mystery conversion" page, filled from a list written into Create's code (`MysteriousItemConversionCategory.RECIPES`: empty blaze burner to blaze burner, peculiar bell to haunted bell); recipes added to the type are never shown[^added] | Special (viewer only) | schema (kubejs_create) | No recipe in any jar |
| `create:crushing` | Crushing Wheels | Yes | schema (kubejs_create) | create: `data/create/recipe/crushing/raw_nickel.json` |
| `create:cutting` | Mechanical Saw | Yes | schema (kubejs_create) | create: `data/create/recipe/cutting/andesite_alloy.json` |
| `create:deploying` | Deployer | Yes | schema (kubejs_create) | create: `data/create/recipe/deploying/cogwheel.json` |
| `create:emptying` | Item Drain | Yes | schema (kubejs_create) | create: `data/create/recipe/emptying/honey_bottle.json` |
| `create:filling` | Spout | Yes | schema (kubejs_create) | create: `data/create/recipe/filling/honey_bottle.json` |
| `create:haunting` | Encased Fan through soul fire | Yes | schema (kubejs_create) | create: `data/create/recipe/haunting/infested_stone.json` |
| `create:item_application` | Using an item on a block (casings) | Yes | schema (kubejs_create) | create: `data/create/recipe/item_application/brass_casing_from_log.json` |
| `create:mechanical_crafting` | Mechanical Crafters | Yes | schema (kubejs_create) | create: `data/create/recipe/mechanical_crafting/crushing_wheel.json` |
| `create:milling` | Millstone | Yes | schema (kubejs_create) | create: `data/create/recipe/milling/short_grass.json` |
| `create:mixing` | Mechanical Mixer over a Basin | Yes | schema (kubejs_create) | create: `data/create/recipe/mixing/lava_from_cobble.json` |
| `create:pressing` | Mechanical Press | Yes | schema (kubejs_create) | create: `data/create/recipe/pressing/cardboard.json` |
| `create:sandpaper_polishing` | Sand Paper | Yes | schema (kubejs_create) | create: `data/create/recipe/sandpaper_polishing/rose_quartz.json` |
| `create:sequenced_assembly` | Chains of deployers, presses, saws and spouts | Yes | schema (kubejs_create) | create: `data/create/recipe/sequenced_assembly/precision_mechanism.json` |
| `create:splashing` | Encased Fan through water | Yes | schema (kubejs_create) | create: `data/create/recipe/splashing/industrial_iron_window_pane.json` |
| `create_mechanical_extruder:extruding_type` | Mechanical Extruder; serializer `create_mechanical_extruder:extruding` | Yes | schema (the mod's own plugin) | create_mechanical_extruder: `data/create_mechanical_extruder/recipe/extruding/crimsite.json` |
| `createdieselgenerators:basin_fermenting` | Basin (fermenting) | Yes | schema (dg_js) | createdieselgenerators: `data/createdieselgenerators/recipe/basin_fermenting/dough.json` |
| `createdieselgenerators:bulk_fermenting` | Bulk fermentation tank | Yes | schema (dg_js) | createdieselgenerators: `data/createdieselgenerators/recipe/compat/immersiveengineering/redstone_acid.json` |
| `createdieselgenerators:casting` | Basin and mold, filled by a Spout | Yes | schema (dg_js, code) | createdieselgenerators: `data/createdieselgenerators/recipe/compat/immersiveengineering/duroplast_sheet.json` |
| `createdieselgenerators:compression_molding` | Mechanical Press with a mold over a Basin | Yes | schema (dg_js, code) | createdieselgenerators: `data/createdieselgenerators/recipe/compression_molding/chain.json` |
| `createdieselgenerators:distillation` | Distillation tower | Yes | schema (dg_js) | createdieselgenerators: `data/createdieselgenerators/recipe/distillation/crude_oil.json` |
| `createdieselgenerators:hammering` | Hammer tool | Yes | schema (dg_js) | createdieselgenerators: `data/createdieselgenerators/recipe/compat/createaddition/electrum_sheet.json` |
| `createdieselgenerators:wire_cutting` | Wire cutter tool | Yes | schema (dg_js) | createdieselgenerators: `data/createdieselgenerators/recipe/compat/electroenergetics/iron_wire.json` |
| `createoreexcavation:drilling` | Drilling Machine over a vein | Yes | schema (the mod's own plugin) | createoreexcavation: `data/createoreexcavation/recipe/drilling/coal.json` |
| `createoreexcavation:extracting` | Fluid Extractor over a reservoir | Yes | schema (the mod's own plugin) | createoreexcavation: `data/createoreexcavation/recipe/extractor/water.json` |
| `createoreexcavation:vein` | Not a machine: defines a vein type and where it generates | Yes | schema (the mod's own plugin) | createoreexcavation: `data/createoreexcavation/recipe/ore_vein_type/coal.json` |
| `farmersdelight:cooking` | Cooking Pot | Yes | `event.custom` | farmersdelight: `data/farmersdelight/recipe/cooking/apple_cider.json` |
| `farmersdelight:cutting` | Cutting Board | Yes | `event.custom` | farmersdelight: `data/farmersdelight/recipe/cutting/acacia_log.json` |
| `framedblocks:frame` | Framing Saw | Yes | `event.custom` | framedblocks: `data/framedblocks/recipe/framing_saw/framed_activator_rail_slope.json` |
| `justenoughbreeding:allay_duplication` | None: recipe-viewer page | Special (viewer only) | `event.custom` | justenoughbreeding: `data/justenoughbreeding/recipe/allay_duplication/minecraft/allay.json` |
| `justenoughbreeding:breeding` | None: recipe-viewer page | Special (viewer only) | `event.custom` | justenoughbreeding: `data/justenoughbreeding/recipe/breeding/aeather/aerbunny.json` |
| `justenoughbreeding:taming` | None: recipe-viewer page | Special (viewer only) | `event.custom` | justenoughbreeding: `data/justenoughbreeding/recipe/taming/alexscaves/candicorn.json` |
| `justenoughbreeding:temper` | None: recipe-viewer page | Special (viewer only) | `event.custom` | justenoughbreeding: `data/justenoughbreeding/recipe/temper/alexsmobs/tusklin.json` |
| `justenoughbreeding:transformation` | None: recipe-viewer page | Special (viewer only) | `event.custom` | justenoughbreeding: `data/justenoughbreeding/recipe/transformation/alexscaves/amber_atlatitian.json` |
| `justenoughbreeding:trusting` | None: recipe-viewer page | Special (viewer only) | `event.custom` | justenoughbreeding: `data/justenoughbreeding/recipe/trusting/frostrealm/crystal_fox.json` |
| `minecraft:blasting` | Blast Furnace | Yes | schema (built-in) | create: `data/create/recipe/blasting/ingot_aluminum_compat_immersiveengineering.json` |
| `minecraft:brewing` | Brewing Stand; registered by Reliable Recipes, not vanilla 1.21.1 | Yes | `event.custom` | No recipe in any jar; registered in `com/evandev/reliable_recipes/recipe/BrewingRegistration.class` |
| `minecraft:campfire_cooking` | Campfire | Yes | schema (built-in) | create: `data/create/recipe/campfire_cooking/bread.json` |
| `minecraft:crafting` | Crafting Table; serializers `minecraft:crafting_shaped`, `minecraft:crafting_shapeless`, the `crafting_special_*` ones, `kubejs:shaped`, `kubejs:shapeless` and many mods' special ones | Yes | schema (built-in) | create: `data/create/recipe/crafting/copper/waxed_oxidized_copper_tiles_from_honeycomb.json` |
| `minecraft:crafting_transmute` | Crafting Table; a 1.21.2 recipe backported by Reliable Recipes (Puzzles Lib also builds it) | Yes | `event.custom` | No recipe in any jar; `com/evandev/reliable_recipes/recipe/TransmuteRecipe$3.class` |
| `minecraft:smelting` | Furnace | Yes | schema (built-in) | create: `data/create/recipe/smelting/ingot_aluminum_compat_immersiveengineering.json` |
| `minecraft:smithing` | Smithing Table; serializers `minecraft:smithing_transform`, `minecraft:smithing_trim`, `modestmagic:tablet_smithing`, `sophisticatedbackpacks:smithing_backpack_upgrade` | Yes | schema (built-in) | Create ships 6 `smithing_transform` recipes; vanilla's are in the Minecraft jar |
| `minecraft:smoking` | Smoker | Yes | schema (built-in) | create: `data/create/recipe/smoking/bread.json` |
| `minecraft:stonecutting` | Stonecutter | Yes | schema (built-in) | biomesoplenty: `data/biomesoplenty/recipe/blackstone_spines_from_blackstone_stonecutting.json` |
| `modestmagic:enchanting` | Altar with pedestals | Yes | `event.custom` | modestmagic: `data/modestmagic/recipe/enchanting/curse_of_binding.json` |
| `modestmagic:infusing` | Altar with pedestals | Yes | `event.custom` | modestmagic: `data/modestmagic/recipe/infusing/echo_shard.json` |
| `modestmagic:summoning` | Altar with pedestals | Yes | `event.custom` | modestmagic: `data/modestmagic/recipe/summoning/iron_golem.json` |
| `multibeds:spooling` | Crafting-grid style (shaped `pattern`/`key`); the block that runs it is unconfirmed | Yes | `event.custom` | multibeds: `data/multibeds/recipe/embroidery_thread_spooling.json` |
| `multibeds:uncraft` | Turns a custom bed back into parts; result is `minecraft:air` | Special (dynamic) | `event.custom` | multibeds: `data/multibeds/recipe/uncraft.json` |
| `shetiphiancore:rgb16_colorize` | Crafting: recolours ShetiPhian's RGB16 items | Special (no fields) | `event.custom` | shetiphiancore: `data/shetiphiancore/recipe/rgb16_item.json` (only `"type"`) |
| `twilightforest:drying` | Twilight Forest's Drying Rack: items dried over time, which stops while the rack is waterlogged (35 recipes: 20 under `data/twilightforest/recipe/` (12 jerky, tanned leather, 2 slime drops, stale bread, kelp, mud to clay, sapling to dead bush, wet sponge), 15 dead coral under `data/minecraft/recipe/`) | Yes | `event.custom` | twilightforest: the `twilightforest:drying` recipes[^added] |
| `twilightforest:uncrafting` | Twilight Forest's Uncrafting Table, disabled in this pack (`disableUncraftingTable = true`) | Yes | `event.custom` | not read; the table is off |

The `kubejs` jar's own schema files also cover `kubejs:shaped`, `kubejs:shapeless` and the vanilla `crafting_special_*` serializers.[^jars]

# Serializers with no fields

Many serializers are special crafting recipes under `minecraft:crafting` that the code fills in (dyeing, copying, upgrades): all of Fairy Lights' (`fairylights`) `crafting_special_*`, most of Supplementaries' (`supplementaries`), Sophisticated Backpacks' and Sophisticated Core's (`sophisticatedbackpacks`, `sophisticatedcore`), Joy of Painting's (`xercapaint`), `amendments:dye_bottle`, `create:item_copying`, `create:toolbox_dyeing`, `framedblocks:apply_camo` and `framedblocks:rotate_shape`, `jei:jei_shaped` and `jei:jei_smelting`.[^serializers] They take a file with just a `"type"` (to enable) and nothing to configure. Don't plan factory recipes around them.

# Machines that are not recipe-driven

Checked in the jars (2026-10-20).[^jars]

- **Create cobblestone** (`createcobblestone`): the Mechanical Generator's outputs are **generator types**, datapack JSON at `data/createcobblestone/generator_types/` (cobblestone, stone, basalt, limestone, scoria), not recipes. Stress and output rate per RPM default from `minecraft/config/createcobblestone-common.toml` and can be overridden per generator type. Its only recipe is the block's own crafting recipe.
- **Create Diesel Generators** (`createdieselgenerators`): engine fuels are a datapack registry at `data/createdieselgenerators/createdieselgenerators/fuel_type/` (diesel, gasoline, biodiesel, ethanol, plant oil); KubeJS can add fuel types and molds, and change which chunks hold oil (events in `CDGKubeJSPlugin` and dg_js). Machine facts (comments in `prototypes/professions/v2/check2.js:55-59`): its hammer gives one output and its distillation tower takes fluids only; asphalt is a heated `create:mixing` recipe (`data/createdieselgenerators/recipe/mixing/asphalt_block.json`; a shaped crafting recipe with a crude oil bucket also exists).
- **Create: Liquid Fuel** (`createliquidfuel`): which fluids a blaze burner burns is a NeoForge data map, `data/createliquidfuel/data_maps/fluid/liquid_fuel.json`.
- **Create**: superheated blaze burner fuels are the data map `data/create/data_maps/item/superheated_blaze_burner_fuels.json`; potato cannon ammunition is datapack JSON at `data/create/create/potato_projectile/type/`.
- **Create Ore Excavation** (`createoreexcavation`): veins are recipes (`createoreexcavation:vein`, above), so a datapack or KubeJS adds new ones. What isn't data: vein and machine settings live in `createoreexcavation-server.toml`, which sits in `minecraft/config/` and applies to every world (NeoForge 21.1 reads server configs there; a world's `serverconfig/` copy only overrides it): vein finiteness (`defaultInfinite`), finite amounts, the extractor limit and the vein finder's settings. There is no vein chance: each vein recipe's spacing, separation and salt place it, like a vanilla structure.
- **Multiblocked2** (`mbd2`, the factory engine since 2026-11-20): the pack defines each machine's recipe types itself, as editor projects (`.rt` files under `minecraft/ldlib2/assets/mbd2/`) or from KubeJS (`MBDRegistryEvents.recipeType`), and Multiblocked2 registers a KubeJS schema for each one; the machines themselves (patterns, parts, states) are editor projects or KubeJS startup definitions, not recipes. Until the pack defines one, no Multiblocked2 recipe type is in this table. See [MBD2 machines](/apis/mbd2-machines.md).
- **Modular Machinery Reborn** (disabled 2026-11-20): its `machine_recipe` type left the pack with it; its machines were JSON or KubeJS ([MMR structures](/apis/mmr-structures.md)).
- **Create: Power Loader** and the chunk-loading, logistics and transport blocks of the Create addons: no recipe type; behaviour is code and config.

# Open questions

- Which block runs `multibeds:spooling`: its recipe is shaped like crafting, but it is its own type.
- Which Create machine processes `create:basin` recipes; no jar ships one.
- The exact KubeJS call for a Multiblocked2 recipe type and its recipes, from a first working script.
- Whether Farmer's Delight, Framed Blocks and Modest Magic register KubeJS schemas from somewhere not in their jars (no `kubejs.plugins.txt` or `recipe_schema` files there); until then use `event.custom`.

[^types]: Registry dump, `reference/dumps/recipe_type.txt`.
[^serializers]: Registry dump, `reference/dumps/recipe_serializer.txt`.
[^meta]: `reference/mod-meta.json`, field `recipe_types_used`, from `tools/mod-meta.ps1`.
[^added]: Jars read 2026-11-18: one recipe of each BetterEnd type and BCLib's `AlloyingRecipe`, `AnvilRecipe` (`craft` wears the hammer by `damage`) and `EMIAnvilRecipe` (their processing machines are to be disabled and hidden, the mods staying for worldgen: the author's call, 2026-11-18); Twilight Forest's `DryingRackBlock`, `DryingRackBlockEntity` (its tick checks only that the rack isn't waterlogged) and `DryingRecipe`; Create 6.0.10's `MysteriousItemConversionCategory` and `CreateJEI`, whose mystery-conversion category is filled from that class's static list, not from recipes of the type.
[^jars]: The installed jars in `minecraft/mods/`, read 2026-10-20: recipe files under `data/*/recipe/`, `kubejs.plugins.txt`, `data/*/kubejs/recipe_schema/`, class names and string constants.
