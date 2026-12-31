---
title: Live Pack Recipe Types
summary: Every live recipe type in Faetouched, machine ownership, KubeJS schema vs event.custom support, disabled-station flags, and non-recipe-driven machines.
kind: reference
status: active
updated: 2026-12-31
covers:
  - reference/dumps/recipe_type.txt
  - reference/dumps/recipe_serializer.txt
relates_to:
  - knowledge/technical/scripting/kubejs-events-and-recipes.md
  - knowledge/technical/scripting/create-and-mod-hooks.md
  - knowledge/technical/mbd2/index.md
---

# Live Pack Recipe Types

Every live recipe **type** in Faetouched from `reference/dumps/recipe_type.txt` and `reference/dumps/recipe_serializer.txt`. Removed/disabled mods (`chipped`, `modestmagic`, Modular Machinery Reborn) are excluded.

- **Datapack:** On 1.21 every `RecipeSerializer` provides a `MapCodec`, so `"Yes"` means `data/<ns>/recipe/<name>.json` works. `"Special"` marks viewer-only or no-field dynamic serializers.
- **KubeJS 7:** `"schema"` means `event.recipes.<ns>.<type>(...)` works via a plugin (`kubejs.plugins.txt`) or `data/<ns>/kubejs/recipe_schema/`. Everything else works with `event.custom({...})` using datapack JSON.
- **Disabled stations:** Stations marked *(station disabled)* remain registered in mod jars because the mods stay for worldgen or mobs, but their processing machines must not be used in pack chains. The Uncrafting Table is off by its config; the three BetterEnd ones can't be made, and `server_scripts/faetouched_better_machines.js` takes out every recipe of their types ([dimensions](../../world/worldgen/dimensions.md)).

## Recipe Type Table

| Type | Machine / Block | Datapack | KubeJS | Example Schema Source |
|---|---|---|---|---|
| `alexscaves:nuclear_furnace` | Nuclear Furnace *(Toxic Caves disabled; uncraftable without Brainiac drops)* | Yes | `event.custom` | `alexscaves`: `compat/jei` / jar recipes |
| `amendments:cauldron_crafting` | Cauldron with fluid (Amendments) | Yes | `event.custom` | `amendments`: `CauldronRecipe.class` (no jar recipes) |
| `bclib:alloying` | BetterEnd End Stone Smelter *(station disabled)* | Yes | `event.custom` | `betterend`: `data/betterend/recipe/additional_copper.json` |
| `bclib:smithing` | BetterEnd anvils + hammer *(station disabled)* | Yes | `event.custom` | `betterend`: `data/betterend/recipe/aeternium_axe_head.json` |
| `betterend:infusion` | BetterEnd Infusion Pedestal *(station disabled)* | Yes | `event.custom` | `betterend`: `data/betterend/recipe/aqua_affinity_book.json` |
| `create:basin` | Generic Basin recipe | Yes | schema (`kubejs_create`) | `kubejs_create`: `recipe_schema/basin.json` |
| `create:compacting` | Mechanical Press + Basin | Yes | schema (`kubejs_create`) | `create`: `compacting/diorite_from_flint.json` |
| `create:conversion` | None (hardcoded viewer mystery conversions only) | Special (viewer) | schema (`kubejs_create`) | None — added recipes never show or run |
| `create:crushing` | Crushing Wheels | Yes | schema (`kubejs_create`) | `create`: `crushing/raw_nickel.json` |
| `create:cutting` | Mechanical Saw | Yes | schema (`kubejs_create`) | `create`: `cutting/andesite_alloy.json` |
| `create:deploying` | Deployer | Yes | schema (`kubejs_create`) | `create`: `deploying/cogwheel.json` |
| `create:emptying` | Item Drain | Yes | schema (`kubejs_create`) | `create`: `emptying/honey_bottle.json` |
| `create:filling` | Spout | Yes | schema (`kubejs_create`) | `create`: `filling/honey_bottle.json` |
| `create:haunting` | Encased Fan + soul fire | Yes | schema (`kubejs_create`) | `create`: `haunting/infested_stone.json` |
| `create:item_application` | Item used on block (casings) | Yes | schema (`kubejs_create`) | `create`: `item_application/brass_casing_from_log.json` |
| `create:mechanical_crafting` | Mechanical Crafters | Yes | schema (`kubejs_create`) | `create`: `mechanical_crafting/crushing_wheel.json` |
| `create:milling` | Millstone | Yes | schema (`kubejs_create`) | `create`: `milling/short_grass.json` |
| `create:mixing` | Mechanical Mixer + Basin | Yes | schema (`kubejs_create`) | `create`: `mixing/lava_from_cobble.json` |
| `create:pressing` | Mechanical Press | Yes | schema (`kubejs_create`) | `create`: `pressing/cardboard.json` |
| `create:sandpaper_polishing` | Sand Paper | Yes | schema (`kubejs_create`) | `create`: `sandpaper_polishing/rose_quartz.json` |
| `create:sequenced_assembly` | Deployer/press/saw/spout chain | Yes | schema (`kubejs_create`) | `create`: `sequenced_assembly/precision_mechanism.json` |
| `create:splashing` | Encased Fan + water | Yes | schema (`kubejs_create`) | `create`: `splashing/industrial_iron_window_pane.json` |
| `create_mechanical_extruder:extruding_type` | Mechanical Extruder (serializer `extruding`) | Yes | schema (own plugin) | `create_mechanical_extruder`: `extruding/crimsite.json` |
| `createdieselgenerators:basin_fermenting` | Basin (fermenting) | Yes | schema (`dg_js`) | `createdieselgenerators`: `basin_fermenting/dough.json` |
| `createdieselgenerators:bulk_fermenting` | Bulk fermentation tank | Yes | schema (`dg_js`) | `createdieselgenerators`: `compat/.../redstone_acid.json` |
| `createdieselgenerators:casting` | Basin + mold + Spout | Yes | schema (`dg_js`) | `createdieselgenerators`: `compat/.../duroplast_sheet.json` |
| `createdieselgenerators:compression_molding` | Mechanical Press + mold + Basin | Yes | schema (`dg_js`) | `createdieselgenerators`: `compression_molding/chain.json` |
| `createdieselgenerators:distillation` | Distillation tower | Yes | schema (`dg_js`) | `createdieselgenerators`: `distillation/crude_oil.json` |
| `createdieselgenerators:hammering` | Hammer tool | Yes | schema (`dg_js`) | `createdieselgenerators`: `compat/.../electrum_sheet.json` |
| `createdieselgenerators:wire_cutting` | Wire cutter tool | Yes | schema (`dg_js`) | `createdieselgenerators`: `compat/.../iron_wire.json` |
| `createoreexcavation:drilling` | Drilling Machine over vein | Yes | schema (own plugin) | `createoreexcavation`: `drilling/coal.json` |
| `createoreexcavation:extracting` | Fluid Extractor over reservoir | Yes | schema (own plugin) | `createoreexcavation`: `extractor/water.json` |
| `createoreexcavation:vein` | Worldgen vein definition (not a machine) | Yes | schema (own plugin) | `createoreexcavation`: `ore_vein_type/coal.json` |
| `farmersdelight:cooking` | Cooking Pot | Yes | `event.custom` | `farmersdelight`: `cooking/apple_cider.json` |
| `farmersdelight:cutting` | Cutting Board | Yes | `event.custom` | `farmersdelight`: `cutting/acacia_log.json` |
| `framedblocks:frame` | Framing Saw | Yes | `event.custom` | `framedblocks`: `framing_saw/framed_activator_rail_slope.json` |
| `justenoughbreeding:*` (6 types) | Recipe-viewer pages only (`allay_duplication`, `breeding`, `taming`, `temper`, `transformation`, `trusting`) | Special (viewer) | `event.custom` | `justenoughbreeding`: `data/justenoughbreeding/recipe/...` |
| `minecraft:blasting` | Blast Furnace | Yes | schema (built-in) | `create`: `blasting/ingot_aluminum_compat_immersiveengineering.json` |
| `minecraft:brewing` | Brewing Stand (registered by Reliable Recipes) | Yes | `event.custom` | `reliable_recipes`: `BrewingRegistration.class` |
| `minecraft:campfire_cooking` | Campfire | Yes | schema (built-in) | `create`: `campfire_cooking/bread.json` |
| `minecraft:crafting` | Crafting Table (`crafting_shaped`, `crafting_shapeless`, `kubejs:shaped`/`shapeless`, special serializers) | Yes | schema (built-in) | `create`: `crafting/copper/...` |
| `minecraft:crafting_transmute` | Crafting Table (1.21.2 backport by Reliable Recipes) | Yes | `event.custom` | `reliable_recipes`: `TransmuteRecipe$3.class` |
| `minecraft:smelting` | Furnace | Yes | schema (built-in) | `create`: `smelting/ingot_aluminum_compat_immersiveengineering.json` |
| `minecraft:smithing` | Smithing Table (`smithing_transform`, `smithing_trim`, `sophisticatedbackpacks:smithing_backpack_upgrade`) | Yes | schema (built-in) | Vanilla / Create `smithing_transform` recipes |
| `minecraft:smoking` | Smoker | Yes | schema (built-in) | `create`: `smoking/bread.json` |
| `minecraft:stonecutting` | Stonecutter | Yes | schema (built-in) | `biomesoplenty`: `blackstone_spines_from_blackstone_stonecutting.json` |
| `multibeds:spooling` | Shaped `pattern`/`key` grid (owning block unconfirmed) | Yes | `event.custom` | `multibeds`: `embroidery_thread_spooling.json` |
| `multibeds:uncraft` | Disassembles custom beds (`minecraft:air` result) | Special (dynamic) | `event.custom` | `multibeds`: `uncraft.json` |
| `shetiphiancore:rgb16_colorize` | Recolours ShetiPhian RGB16 items | Special (no fields) | `event.custom` | `shetiphiancore`: `rgb16_item.json` |
| `twilightforest:drying` | Drying Rack (35 recipes; pauses while waterlogged) | Yes | `event.custom` | `twilightforest`: `data/twilightforest/recipe/` |
| `twilightforest:uncrafting` | Uncrafting Table *(station disabled: `disableUncraftingTable = true`)* | Yes | `event.custom` | Disabled in pack |

KubeJS's bundled schemas also cover `kubejs:shaped`, `kubejs:shapeless`, and vanilla `crafting_special_*` serializers.

## Serializers With No Fields

Special crafting serializers under `minecraft:crafting` take only `"type"` and run hardcoded Java logic (do not build factory chains around them): `fairylights` `crafting_special_*`, most `supplementaries` specials, `sophisticatedbackpacks` / `sophisticatedcore`, `xercapaint`, `amendments:dye_bottle`, `create:item_copying`, `create:toolbox_dyeing`, `framedblocks:apply_camo`, `framedblocks:rotate_shape`, `jei:jei_shaped`, and `jei:jei_smelting`.

## Non-Recipe-Driven Machines & Data Maps

- **Create Cobblestone (`createcobblestone`):** Mechanical Generator outputs come from datapack `data/createcobblestone/generator_types/` (`cobblestone`, `stone`, `basalt`, `limestone`, `scoria`), with stress/RPM defaults in `minecraft/config/createcobblestone-common.toml`.
- **Create Diesel Generators (`createdieselgenerators`):** Engine fuels live in `data/createdieselgenerators/createdieselgenerators/fuel_type/`; `CDGKubeJSPlugin`/`dg_js` add fuel types, molds, and chunk oil. Its hammer yields one output and its distillation tower accepts fluids only.
- **Create: Liquid Fuel (`createliquidfuel`):** Blaze burner liquid fuels use data map `data/createliquidfuel/data_maps/fluid/liquid_fuel.json`.
- **Create:** Superheated fuels use `data/create/data_maps/item/superheated_blaze_burner_fuels.json`; potato cannon ammo uses `data/create/create/potato_projectile/type/`.
- **Create Ore Excavation (`createoreexcavation`):** Veins are `createoreexcavation:vein` recipes placed by `spacing`/`separation`/`salt`; global finiteness and extractor caps live in `minecraft/config/createoreexcavation-server.toml`, for every world ([why](../mods/core-and-tooling/createoreexcavation.md#config)).
- **Multiblocked2 (`mbd2`):** Custom factory recipe types are defined per pack via `.rt` projects (`minecraft/ldlib2/assets/mbd2/`) or KubeJS (`MBDRegistryEvents.recipeType`), each registering its own KubeJS recipe schema, `event.recipes.<namespace>.<path>()` ([how to write one](../mbd2/mbd2-kubejs-and-testing.md)).
- **Create: Power Loader & transport/logistics addons:** Config and code only (no recipe types).

## Open Questions

- Identify the owning block for `multibeds:spooling` and whether any Create machine executes generic `create:basin`.
- Confirm whether Farmer's Delight or FramedBlocks register KubeJS schemas outside `kubejs.plugins.txt` / `recipe_schema/` (until then use `event.custom`).

## Sources

- `reference/dumps/recipe_type.txt`, `reference/dumps/recipe_serializer.txt`, `reference/mod-meta.json` (`recipe_types_used`).
- Installed mod jars (`betterend` `21.0.44`, `bclib` `21.0.35`, `twilightforest` `4.8.3345`, `alexscaves` `2.0.4`, `create` `6.0.10`, `mbd2` `21.1.3`).
- Archived v1 snapshot: [archive/v1-snapshots/apis/recipe-types.md](../../archive/v1-snapshots/apis/recipe-types.md).
