# Alex's Caves Neo 2.0.4: review list for the three disabled biomes

Biomes: `alexscaves:magnetic_caves`, `alexscaves:toxic_caves`, `alexscaves:candy_cavity`. Source: `minecraft/mods/alexscaves-2.0.4.jar` (all 1,619 data files read, plus the Java classes), IDs checked against `reference/dumps/item.txt` and `block.txt` (entity IDs against `entity_type.txt`). Generated 2026-11-21.

Status of the biomes in this pack: `minecraft/config/alexscaves_biome_generation/{magnetic_caves,toxic_caves,candy_cavity}.json` already say `"disabled_completely": true`, so the three biomes should not generate now. `abyssal_chasm`, `forlorn_hollows` and `primordial_caves` have Lithostitched cave-zone injectors in `minecraft/kubejs/data/faetouched/lithostitched/biome_injector/cave_zone/`; the three disabled ones do not.

## How "only from" and "also from" were decided
- Sources modelled from the jar: biome features (JSON and the Java feature/structure classes' `ACBlockRegistry` references), structure NBT block palettes, surface rules (`ACSurfaceRules`), block loot tables, entity loot tables, chest loot tables, gameplay loot, and all 465 recipes with a `result` (shaped, shapeless, smelting, stonecutting, smithing, trims).
- An item is "also from X" when it is still obtainable with only the non-disabled sources (Primordial, Abyssal, Forlorn, cabins, loot elsewhere, recipes from other inputs) after a fixed-point pass over those recipes. "only from" means it vanishes when all three biomes are gone. Items that need materials from two disabled biomes are under "Shared".
- Not checked (unconfirmed): other mods' loot tables or trades that might hand out AC items (no pack KubeJS or datapack references `alexscaves:` apart from the Lithostitched injectors); villager/wandering trader trades beyond the cabin map; items whose source is Java-only (listed at the end as "source not traced"). Mobs spawn only from these biomes' spawners or structure `spawn_overrides`; spawn eggs (`alexscaves:spawn_egg_*`) exist for all of them (creative only, not checked for crafting).
- `alexscaves:magnet` appears in the magnetic_ruins NBT but is not in `block.txt` or `item.txt` (old block name), so it is left out.

## Magnetic Caves (`alexscaves:magnetic_caves`)

### 1. Blocks that generate here
- structure `alexscaves:ferrocave` (random_spread spacing 6, separation 3, step raw_generation): hollow galena shell cave; blocks `alexscaves:galena` (plus vanilla bedrock and cave air).
- feature `alexscaves:magnetic_ruins` (underground_ruins, 9 NBT pieces `magnetic_ruins_0..9` minus 4, chest `alexscaves:chests/magnetic_ruins`): blocks galena, galena_bricks/slab/stairs/wall, galena_pillar, packed_galena, galena_iron_ore, energized_galena_scarlet/azure, scarlet_/azure_magnet, scarlet_/azure_neodymium_node and _pillar, magnetic_activator, metal_barrel, metal_rebar, metal_scaffolding, scrap_metal, scrap_metal_plate, plus vanilla iron blocks/bars/doors, redstone parts, concrete, obsidian, lava.
- biome features: `alexscaves:galena_iron_ore` (ore vein size 14 in `#alexscaves:galena_gen_replaceables`), `alexscaves:metal_swarf` (size 50), `alexscaves:scarlet_magnetic_node` and `azure_magnetic_node` (pillar + node blocks), `alexscaves:tesla_bulb` (also `galena_spire`).
- surface rules (`createMagneticCavesRules`): `alexscaves:galena`, `energized_galena_scarlet`, `energized_galena_azure`, `energized_galena_neutral`.

### 2. Mobs that spawn here (biome spawners) and their drops
- `alexscaves:notor` Notor: ambient weight 20 count 1-4; only from Magnetic Caves (no other biome lists it; spawn egg exists); drops: `notor_gizmo` (only from Magnetic Caves)
- `alexscaves:magnetron` Magnetron: monster weight 80 count 1-1; only from Magnetic Caves (no other biome lists it; spawn egg exists); drops: its loot table is empty, but it drops `alexscaves:heart_of_iron` from code (see below)
- `alexscaves:teletor` Teletor: monster weight 225 count 1-1; only from Magnetic Caves (no other biome lists it; spawn egg exists); drops: `raw_azure_neodymium` (only from Magnetic Caves), `raw_scarlet_neodymium` (only from Magnetic Caves), `telecore` (only from Magnetic Caves)
- `alexscaves:boundroid` Boundroid: monster weight 350 count 1-2; only from Magnetic Caves (no other biome lists it; spawn egg exists); drops: `heavyweight` (only from Magnetic Caves), `mc:chain` (vanilla)
- `alexscaves:ferrouslime` Ferrouslime: monster weight 200 count 1-2; only from Magnetic Caves (no other biome lists it; spawn egg exists); drops: `ferrouslime_ball` (only from Magnetic Caves)

### 3. Items and blocks (raw materials and drops from the biome, then crafted from them)
Direct (generated or dropped here):
- `alexscaves:azure_magnet` Azure Magnet: block in magnetic_ruins; only from Magnetic Caves
- `alexscaves:azure_neodymium_ingot` Azure Neodymium Ingot: chest magnetic_ruins; only from Magnetic Caves; used in `azure_magnet`, `block_of_azure_neodymium`, `holocoder`, `magnetic_levitation_rail`, `quarry`, `quarry_smasher`, `resistor_shield`
- `alexscaves:azure_neodymium_node` Azure Neodymium Node: block in magnetic_ruins; block in biome feature; only from Magnetic Caves
- `alexscaves:azure_neodymium_pillar` Azure Neodymium Pillar: block in magnetic_ruins; block in biome feature; only from Magnetic Caves
- `alexscaves:energized_galena_azure` Azure Energized Galena: block in magnetic_ruins; block in surface rule/ferrocave; only from Magnetic Caves; used in `energized_galena_neutral`
- `alexscaves:energized_galena_neutral` Energized Galena: block in surface rule/ferrocave; only from Magnetic Caves; used in `tesla_bulb`
- `alexscaves:energized_galena_scarlet` Scarlet Energized Galena: block in magnetic_ruins; block in surface rule/ferrocave; only from Magnetic Caves; used in `energized_galena_neutral`
- `alexscaves:ferrouslime_ball` Ferrouslimeball: drop of mob ferrouslime; only from Magnetic Caves; used in `galena_gauntlet`, `metal_swarf`
- `alexscaves:galena` Galena: block in magnetic_ruins; block in surface rule/ferrocave; only from Magnetic Caves; used in `energized_galena_azure`, `energized_galena_scarlet`, `galena_bricks`, `galena_pillar`, `galena_slab`, `galena_spire`, `galena_stairs`, `galena_wall`
- `alexscaves:galena_brick_slab` Galena Brick Slab: block in magnetic_ruins; only from Magnetic Caves; used in `galena_bricks`
- `alexscaves:galena_brick_stairs` Galena Brick Stairs: block in magnetic_ruins; only from Magnetic Caves
- `alexscaves:galena_brick_wall` Galena Brick Wall: block in magnetic_ruins; only from Magnetic Caves
- `alexscaves:galena_bricks` Galena Bricks: block in magnetic_ruins; only from Magnetic Caves; used in `galena_brick_slab`, `galena_brick_stairs`, `galena_brick_wall`
- `alexscaves:galena_iron_ore` Galena Iron Ore: block in magnetic_ruins; block in biome feature; only from Magnetic Caves; used in `mc:iron_ingot`
- `alexscaves:galena_pillar` Galena Pillar: block in magnetic_ruins; only from Magnetic Caves
- `alexscaves:galena_slab` Galena Slab: block in magnetic_ruins; only from Magnetic Caves; used in `galena`
- `alexscaves:galena_spire` Galena Spire: block in biome feature; only from Magnetic Caves
- `alexscaves:galena_stairs` Galena Stairs: block in magnetic_ruins; only from Magnetic Caves
- `alexscaves:heart_of_iron` Heart of Iron: drop of mob magnetron; only from Magnetic Caves; used in `quarry`, `resistor_shield`
- `alexscaves:heavyweight` Heavyweight: drop of mob boundroid; only from Magnetic Caves; used in `quarry_smasher`
- `alexscaves:magnetic_activator` Magnetic Activator: block in magnetic_ruins; also from block generated in other-biome source abyssal_ruins; directly in Magnetic Caves
- `alexscaves:notor_gizmo` Notor Gizmo: drop of mob notor; chest magnetic_ruins; only from Magnetic Caves; used in `holocoder`, `hologram_projector`, `magnetic_light`
- `alexscaves:packed_galena` Packed Galena: block in magnetic_ruins; only from Magnetic Caves; used in `mc:iron_nugget`, `galena_gauntlet`
- `alexscaves:polarity_armor_trim_smithing_template` Polarity Armor Trim Smithing Template: chest magnetic_ruins; only from Magnetic Caves; used in `polarity_armor_trim_smithing_template`
- `alexscaves:raw_azure_neodymium` Raw Azure Neodymium: drop of mob teletor; chest magnetic_ruins; only from Magnetic Caves; used in `azure_neodymium_ingot`, `azure_neodymium_node`, `azure_neodymium_pillar`, `energized_galena_azure`
- `alexscaves:raw_scarlet_neodymium` Raw Scarlet Neodymium: drop of mob teletor; chest magnetic_ruins; only from Magnetic Caves; used in `energized_galena_scarlet`, `scarlet_neodymium_ingot`, `scarlet_neodymium_node`, `scarlet_neodymium_pillar`
- `alexscaves:scarlet_magnet` Scarlet Magnet: block in magnetic_ruins; only from Magnetic Caves
- `alexscaves:scarlet_neodymium_ingot` Scarlet Neodymium Ingot: chest magnetic_ruins; only from Magnetic Caves; used in `block_of_scarlet_neodymium`, `galena_gauntlet`, `quarry_smasher`, `resistor_shield`, `scarlet_magnet`, `seeking_arrow`
- `alexscaves:scarlet_neodymium_node` Scarlet Neodymium Node: block in magnetic_ruins; block in biome feature; only from Magnetic Caves
- `alexscaves:scarlet_neodymium_pillar` Scarlet Neodymium Pillar: block in magnetic_ruins; block in biome feature; only from Magnetic Caves
- `alexscaves:seeking_arrow` Seeking Arrow: chest magnetic_ruins; only from Magnetic Caves
- `alexscaves:telecore` Telecore: drop of mob teletor; chest magnetic_ruins; only from Magnetic Caves; used in `galena_gauntlet`, `holocoder`, `tesla_bulb`
- `alexscaves:tesla_bulb` Tesla Bulb: block in biome feature; only from Magnetic Caves

Crafted from the biome's materials:
- `alexscaves:block_of_azure_neodymium` Block of Azure Neodymium: crafted (block_of_azure_neodymium: azure_neodymium_ingot); only from Magnetic Caves (derived); used in `azure_neodymium_ingot`
- `alexscaves:block_of_scarlet_neodymium` Block of Scarlet Neodymium: crafted (block_of_scarlet_neodymium: scarlet_neodymium_ingot); only from Magnetic Caves (derived); used in `scarlet_neodymium_ingot`
- `alexscaves:galena_gauntlet` Galena Gauntlet: crafted (galena_gauntlet: ferrouslime_ball + packed_galena + telecore + scarlet_neodymium_ingot); only from Magnetic Caves (derived)
- `alexscaves:galena_wall` Galena Wall: crafted (galena_wall: galena); only from Magnetic Caves (derived)
- `alexscaves:holocoder` Holocoder: crafted (holocoder: notor_gizmo + azure_neodymium_ingot + telecore); only from Magnetic Caves (derived)
- `alexscaves:hologram_projector` Hologram Projector: crafted (hologram_projector: notor_gizmo + #c:glass_blocks/colorless + #c:ingots/iron); only from Magnetic Caves (derived)
- `alexscaves:magnetic_levitation_rail` Magnetic Levitation Rail: crafted (magnetic_levitation_rail: azure_neodymium_ingot + #c:ingots/iron + #c:rods/wooden); only from Magnetic Caves (derived)
- `alexscaves:magnetic_light` Magnetic Light: crafted (magnetic_light: notor_gizmo + #c:ingots/iron); only from Magnetic Caves (derived)
- `alexscaves:quarry` Magnetic Quarry: crafted (magnetic_quarry: azure_neodymium_ingot + scrap_metal_plate + #c:gems/diamond + heart_of_iron); only from Magnetic Caves (derived)
- `alexscaves:quarry_smasher` Magnetic Quarry Smasher: crafted (quarry_smasher: mc:chain + azure_neodymium_ingot + scarlet_neodymium_ingot + heavyweight); only from Magnetic Caves (derived)
- `alexscaves:resistor_shield` Resistor Shield: crafted (resistor_shield: azure_neodymium_ingot + heart_of_iron + scarlet_neodymium_ingot); only from Magnetic Caves (derived)

## Toxic Caves (`alexscaves:toxic_caves`)

### 1. Blocks that generate here
- structure `alexscaves:acid_pit` (spacing 6, separation 3, underground_structures): acid pit, blocks `alexscaves:acid` (fluid block `acid` source), `alexscaves:radrock`, vanilla `mud`.
- feature `alexscaves:toxic_ruins` (12 NBT pieces, chest `alexscaves:chests/toxic_ruins`): radrock, acidic_radrock, radrock_bricks/slab/stairs/chiseled, waste_drum, cinder_block/slab/stairs, geothermal_vent(_medium/_thin), radon_lamp_green/lime/white, metal_barrel, rusty_barrel, metal_rebar, rusty_rebar, metal_scaffolding, rusty_scaffolding, scrap_metal(_plate), rusty_scrap_metal(_plate), acid.
- biome features: `acid_lake` (mud barrier, acid fluid), `spring_acid` (acid spring on radrock), `acid_vent` (acid, geothermal vents, mud, tuff), `sulfur_stack` (sulfur, sulfur_bud_small/medium/large, sulfur_cluster, acidic_radrock, radrock), `nuclear_siren` (nuclear_siren, cinder_block, cinder_block_wall, vanilla dark oak fence), `radrock_uranium_ore` (size 17 in radrock, count 30), `metal_swarf_replace_mud`, `unrefined_waste_replace_mud`, `underweed` (also used by Forlorn Hollows).
- surface rule (`createToxicCavesRules`): `alexscaves:radrock`.

### 2. Mobs that spawn here (biome spawners) and their drops
- `alexscaves:gammaroach` Gammaroach: ambient weight 55 count 8-8; only from Toxic Caves (no other biome lists it; spawn egg exists); drops: `toxic_paste` (only from Toxic Caves)
- `alexscaves:raycat` Raycat: alexscaves:cave_creature weight 10 count 1-1; only from Toxic Caves (no other biome lists it; spawn egg exists); drops: `mc:bone` (vanilla)
- `alexscaves:brainiac` Brainiac: monster weight 160 count 1-2; only from Toxic Caves (no other biome lists it; spawn egg exists); drops: `green_soylent` (only from Toxic Caves), `mc:rotten_flesh` (vanilla), `charred_remnant` (only from Toxic Caves)
- `alexscaves:nucleeper` Nucleeper: monster weight 45 count 1-1; only from Toxic Caves (no other biome lists it; spawn egg exists); drops: `fissile_core` (only from Toxic Caves), `mc:gunpowder` (vanilla)
- `alexscaves:radgill` Radgill: water_ambient weight 10 count 1-3; only from Toxic Caves (no other biome lists it; spawn egg exists); drops: `radgill` (only from Toxic Caves)

### 3. Items and blocks (raw materials and drops from the biome, then crafted from them)
Direct (generated or dropped here):
- `alexscaves:acid` Acid: block in toxic_ruins; block in acid_vent feature; block in biome features/acid_pit/surface rule; only from Toxic Caves
- `alexscaves:acid_bucket` Bucket of Acid: drop of mob radgill / acid; only from Toxic Caves; used in `acidic_radrock`
- `alexscaves:acidic_radrock` Acidic Radrock: block in toxic_ruins; block in biome features/acid_pit/surface rule; only from Toxic Caves
- `alexscaves:charred_remnant` Charred Remnant: drop of mob brainiac; only from Toxic Caves; used in `nuclear_furnace_component`, `nuclear_siren`
- `alexscaves:cinder_block` Cinder Block: block in toxic_ruins; block in biome features/acid_pit/surface rule; chest toxic_ruins; also from craftable from non-disabled inputs (recipe:cinder_block); directly in Toxic Caves; used in `cinder_block_slab`, `cinder_block_stairs`, `cinder_block_wall`
- `alexscaves:cinder_block_slab` Cinder Block Slab: block in toxic_ruins; also from craftable from non-disabled inputs (recipe:cinder_block_slab); directly in Toxic Caves
- `alexscaves:cinder_block_stairs` Cinder Block Stairs: block in toxic_ruins; also from craftable from non-disabled inputs (recipe:cinder_block_stairs); directly in Toxic Caves
- `alexscaves:cinder_block_wall` Cinder Block Wall: block in biome features/acid_pit/surface rule; also from craftable from non-disabled inputs (recipe:cinder_block_wall); directly in Toxic Caves
- `alexscaves:cinder_brick` Cinder Brick: chest toxic_ruins; also from craftable from non-disabled inputs (recipe:cinder_brick); directly in Toxic Caves; used in `cinder_block`
- `alexscaves:disc_fragment_fusion` Disc Fragment: drop of mob nucleeper; only from Toxic Caves; used in `music_disc_fusion`
- `alexscaves:fissile_core` Fissile Core: drop of mob nucleeper; only from Toxic Caves; used in `nuclear_bomb`, `raygun`, `remote_detonator`
- `alexscaves:geothermal_vent` Geothermal Vent: block in toxic_ruins; block in acid_vent feature; also from block generated in other-biome source BlackVentFeature; directly in Toxic Caves; used in `geothermal_vent_medium`
- `alexscaves:geothermal_vent_medium` Medium Geothermal Vent: block in toxic_ruins; block in acid_vent feature; also from block generated in other-biome source BlackVentFeature; directly in Toxic Caves; used in `geothermal_vent_thin`
- `alexscaves:geothermal_vent_thin` Thin Geothermal Vent: block in toxic_ruins; block in acid_vent feature; also from block generated in other-biome source BlackVentFeature; directly in Toxic Caves
- `alexscaves:green_soylent` Green Soylent: drop of mob brainiac; chest toxic_ruins; only from Toxic Caves
- `alexscaves:hazmat_boots` Hazmat Boots: chest toxic_ruins; only from Toxic Caves
- `alexscaves:hazmat_chestplate` Hazmat Chestplate: chest toxic_ruins; only from Toxic Caves
- `alexscaves:hazmat_leggings` Hazmat Leggings: chest toxic_ruins; only from Toxic Caves
- `alexscaves:hazmat_mask` Hazmat Mask: chest toxic_ruins; only from Toxic Caves
- `alexscaves:nuclear_siren` Nuclear Siren: block in biome features/acid_pit/surface rule; only from Toxic Caves
- `alexscaves:radgill` Radgill: drop of mob radgill; only from Toxic Caves; used in `cooked_radgill`
- `alexscaves:radgill_bucket` Bucket of Radgill: drop of mob radgill / acid; only from Toxic Caves
- `alexscaves:radon_bottle` Bottle of Radon: chest toxic_ruins; only from Toxic Caves; used in `polymer_plate`, `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`
- `alexscaves:radon_lamp_green` Green Radon Lamp: block in toxic_ruins; only from Toxic Caves; used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_lime` Lime Radon Lamp: block in toxic_ruins; only from Toxic Caves; used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_white` White Radon Lamp: block in toxic_ruins; only from Toxic Caves; used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radrock` Radrock: block in toxic_ruins; block in biome features/acid_pit/surface rule; only from Toxic Caves; used in `acidic_radrock`, `radrock_bricks`, `radrock_slab`, `radrock_stairs`, `radrock_wall`, `radrock_brick_slab`, `radrock_brick_stairs`, `radrock_brick_wall`
- `alexscaves:radrock_brick_slab` Radrock Brick Slab: block in toxic_ruins; only from Toxic Caves
- `alexscaves:radrock_brick_stairs` Radrock Brick Stairs: block in toxic_ruins; only from Toxic Caves
- `alexscaves:radrock_bricks` Radrock Bricks: block in toxic_ruins; only from Toxic Caves; used in `radrock_brick_slab`, `radrock_brick_stairs`, `radrock_brick_wall`, `radrock_chiseled`
- `alexscaves:radrock_chiseled` Chiseled Radrock: block in toxic_ruins; only from Toxic Caves
- `alexscaves:radrock_slab` Radrock Slab: block in toxic_ruins; only from Toxic Caves; used in `radrock_chiseled`
- `alexscaves:radrock_stairs` Radrock Stairs: block in toxic_ruins; only from Toxic Caves
- `alexscaves:radrock_uranium_ore` Radrock Uranium Ore: block in biome features/acid_pit/surface rule; only from Toxic Caves; used in `uranium`
- `alexscaves:rusty_barrel` Rusty Barrel: block in toxic_ruins; also from block generated in other-biome source abyssal_ruins; directly in Toxic Caves
- `alexscaves:rusty_rebar` Rusty Rebar: block in toxic_ruins; only from Toxic Caves
- `alexscaves:rusty_scaffolding` Rusty Scaffolding: block in toxic_ruins; also from block generated in other-biome source abyssal_ruins; directly in Toxic Caves
- `alexscaves:rusty_scrap_metal` Rusty Scrap Metal: block in toxic_ruins; also from block generated in other-biome source abyssal_ruins; directly in Toxic Caves; used in `rusty_scrap_metal_plate`
- `alexscaves:rusty_scrap_metal_plate` Rusty Scrap Metal Plate: block in toxic_ruins; also from block generated in other-biome source abyssal_ruins; directly in Toxic Caves
- `alexscaves:slam` Slam: chest toxic_ruins; only from Toxic Caves
- `alexscaves:spelunkie` Spelunkie: chest toxic_ruins; only from Toxic Caves
- `alexscaves:sulfur` Sulfur: block in biome features/acid_pit/surface rule; only from Toxic Caves
- `alexscaves:sulfur_bud_large` Large Sulfur Bud: block in biome features/acid_pit/surface rule; only from Toxic Caves
- `alexscaves:sulfur_bud_medium` Medium Sulfur Bud: block in biome features/acid_pit/surface rule; only from Toxic Caves
- `alexscaves:sulfur_bud_small` Small Sulfur Bud: block in biome features/acid_pit/surface rule; only from Toxic Caves
- `alexscaves:sulfur_cluster` Sulfur Cluster: block in biome features/acid_pit/surface rule; only from Toxic Caves
- `alexscaves:sulfur_dust` Sulfur Dust: drop of sulfur; drop of sulfur_bud_large; drop of sulfur_bud_medium; drop of sulfur_bud_small; drop of sulfur_cluster; only from Toxic Caves; used in `mc:gunpowder`, `polymer_plate`, `slam`, `spelunkie`, `sulfur`
- `alexscaves:toxic_paste` Toxic Paste: drop of mob gammaroach; only from Toxic Caves; used in `polymer_plate`, `radrock`, `unrefined_waste`
- `alexscaves:unrefined_waste` Unrefined Waste: block in biome features/acid_pit/surface rule; only from Toxic Caves; used in `uranium_shard`, `waste_drum`
- `alexscaves:uranium` Uranium: drop of radrock_uranium_ore; also from drop of mob tremorzilla; directly in Toxic Caves; used in `block_of_uranium`, `nuclear_furnace_component`, `nuclear_siren`, `uranium_rod`, `uranium_shard`
- `alexscaves:uranium_rod` Uranium Rod: chest toxic_ruins; also from craftable from non-disabled inputs (recipe:uranium_rod); directly in Toxic Caves; used in `nuclear_bomb`, `raygun`
- `alexscaves:waste_drum` Waste Drum: block in toxic_ruins; chest toxic_ruins; only from Toxic Caves

Crafted from the biome's materials:
- `alexscaves:cooked_radgill` Cooked Radgill: crafted (cooked_radgill_campfire: radgill); only from Toxic Caves (derived)
- `alexscaves:hazmat_block` Hazmat Block: crafted (hazmat_block: polymer_plate); only from Toxic Caves (derived); used in `hazmat_skull_block`, `hazmat_warning_block`
- `alexscaves:hazmat_skull_block` Hazmat Skull Block: crafted (hazmat_skull_block: hazmat_block + mc:skeleton_skull); only from Toxic Caves (derived)
- `alexscaves:hazmat_warning_block` Hazmat Warning Block: crafted (hazmat_warning_block: hazmat_block); only from Toxic Caves (derived)
- `alexscaves:music_disc_fusion` Music Disc: crafted (music_disc_fusion: disc_fragment_fusion); only from Toxic Caves (derived)
- `alexscaves:nuclear_bomb` Nuclear Bomb: crafted (nuclear_bomb: uranium_rod + #c:storage_blocks/uranium + fissile_core + #c:storage_blocks/iron); only from Toxic Caves (derived)
- `alexscaves:nuclear_furnace_component` Nuclear Furnace Component: crafted (nuclear_furnace_component: charred_remnant + #c:raw_materials/uranium + mc:blast_furnace); only from Toxic Caves (derived)
- `alexscaves:polymer_plate` Polymer Plate: crafted (polymer_plate: toxic_paste + radon_bottle + sulfur_dust + #c:ingots/iron); only from Toxic Caves (derived); used in `hazmat_block`, `hazmat_boots`, `hazmat_chestplate`, `hazmat_leggings`, `hazmat_mask`, `raygun`, `remote_detonator`
- `alexscaves:radon_lamp_black` Black Radon Lamp: crafted (radon_lamp_black: radon_bottle + mc:glowstone + #c:dyes/black); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_blue` Blue Radon Lamp: crafted (radon_lamp_blue: radon_bottle + mc:glowstone + #c:dyes/blue); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_brown` Brown Radon Lamp: crafted (radon_lamp_brown: radon_bottle + mc:glowstone + #c:dyes/brown); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_cyan` Cyan Radon Lamp: crafted (radon_lamp_cyan: radon_bottle + mc:glowstone + #c:dyes/cyan); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_gray` Gray Radon Lamp: crafted (radon_lamp_gray: radon_bottle + mc:glowstone + #c:dyes/gray); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_light_blue` Light Blue Radon Lamp: crafted (radon_lamp_light_blue: radon_bottle + mc:glowstone + #c:dyes/light_blue); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_light_gray` Light Gray Radon Lamp: crafted (radon_lamp_light_gray: radon_bottle + mc:glowstone + #c:dyes/light_gray); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_magenta` Magenta Radon Lamp: crafted (radon_lamp_magenta: radon_bottle + mc:glowstone + #c:dyes/magenta); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_orange` Orange Radon Lamp: crafted (radon_lamp_orange: radon_bottle + mc:glowstone + #c:dyes/orange); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_pink` Pink Radon Lamp: crafted (radon_lamp_pink: radon_bottle + mc:glowstone + #c:dyes/pink); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_purple` Purple Radon Lamp: crafted (radon_lamp_purple: radon_bottle + mc:glowstone + #c:dyes/purple); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_red` Red Radon Lamp: crafted (radon_lamp_red: radon_bottle + mc:glowstone + #c:dyes/red); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radon_lamp_yellow` Yellow Radon Lamp: crafted (radon_lamp_yellow: radon_bottle + mc:glowstone + #c:dyes/yellow); only from Toxic Caves (derived); used in `radon_lamp_black`, `radon_lamp_blue`, `radon_lamp_brown`, `radon_lamp_cyan`, `radon_lamp_gray`, `radon_lamp_green`, `radon_lamp_light_blue`, `radon_lamp_light_gray`
- `alexscaves:radrock_brick_wall` Radrock Brick Wall: crafted (radrock_brick_wall: radrock_bricks); only from Toxic Caves (derived)
- `alexscaves:radrock_wall` Radrock Wall: crafted (radrock_wall: radrock); only from Toxic Caves (derived)
- `alexscaves:raygun` Raygun: crafted (raygun: polymer_plate + uranium_rod + fissile_core); only from Toxic Caves (derived)
- `alexscaves:remote_detonator` Remote Detonator: crafted (remote_detonator: fissile_core + #c:storage_blocks/redstone + polymer_plate); only from Toxic Caves (derived)
- `alexscaves:siren_light` Siren Light: crafted (siren_light: mc:redstone + radon_bottle + #c:glass_blocks/colorless + #c:ingots/iron); only from Toxic Caves (derived)

## Candy Cavity (`alexscaves:candy_cavity`)

### 1. Blocks that generate here
- structure `alexscaves:cake_cave` (spacing 6, separation 5, raw_generation): rock_candy_red/purple/yellow/light_blue/orange/lime/white, block_of_chocolate, block_of_frosted_chocolate, cake_layer, gingerbread_block, gingerbread_bricks, purple_soda (fluid block).
- structure `alexscaves:licowitch_tower` (spacing 21, separation 16): licoroot, licoroot_sprout, licoroot_vine, cake_layer, candy_cane, candy_cane_pole, rock_candy_pink/purple, sweet_puff, small_/large_peppermint, conversion_crucible; vanilla spruce/oak/brick parts, cakes, lanterns, smoker, brewing stand, lectern, chests. Spawns `alexscaves:licowitch` (weight 70) and `minecraft:witch` (30) in the tower. Chests `alexscaves:chests/licowitch_tower` and `licowitch_tower_secret`.
- structure `alexscaves:donut_arch` (spacing 11, separation 7): dough_block, block_of_frosting, block_of_vanilla_frosting, block_of_chocolate_frosting, rock_candy_* in 10 colours.
- structure `alexscaves:soda_bottle` (spacing 8, separation 3): sugar_glass, purple_soda (processor), vanilla purple/orange concrete.
- structure `alexscaves:gingerbread_town` (spacing 13, separation 11; houses `gingerbread_house_0..9`, `gingerbread_town_center`, road pieces; chest `alexscaves:chests/gingerbread_town`): wafer_cookie_block/stairs/slab/wall, gingerbread_block/stairs/bricks/brick_slab/brick_wall/door, frosted_gingerbread_* (block, bricks, doors, stairs, walls), block_of_vanilla_frosting, chiseled_candy_cane_block, sweetberry_ice_cream, candy_cane, candy_cane_pole, large_/small_peppermint, sundrop, licoroot_vine, gingerbarrel, cake_layer. Spawns `alexscaves:gingerbread_man` x4 (weight 100) inside pieces.
- biome features: `candy_ruins` (chocolate_bar_0/1 NBT: block_of_polished_chocolate, block_of_chiseled_chocolate; chest `chests/gingerbread_town`), `gobstopper_geode` (9 rock candies), ice cream scoops (chocolate_, vanilla_, sweetberry_ice_cream), `ceiling_ice_cream_cone`, `spilled_ice_cream_cone` (wafer_cookie_*), `cookie_shelf` (cookie_block), `lollipop` (big/small tops: rock_candy_black/white/gray/light_gray; stripped_candy_cane_block), `licoroot_tree_with_sprouts`, `floating_gummy_ring` (gummy_ring_blue/green/pink/red/yellow, purple_soda), `peppermint_patch` (small/large_peppermint), `sprinkles_pile` (sprinkles), `sweet_puff` (sweet_puff, lollipop_bunch), `sundrop_patch` (sundrop), `candy_cane` (candy_cane, candy_cane_pole), `encrusted_peppermint`, `ceiling_frostmint` (frostmint, rock candies, purple_soda), `giant_sweetberry`.
- surface rule (`createCandyCavityRules`): `alexscaves:block_of_chocolate`, `block_of_frosted_chocolate`, `cake_layer` (plus chocolate bands).

### 2. Mobs that spawn here (biome spawners and structure spawn overrides) and their drops
- `alexscaves:caniac` Caniac: monster weight 100 count 1-1; only from Candy Cavity (no other biome lists it; spawn egg exists); drops: `candy_cane` (only from Candy Cavity), `sharpened_candy_cane` (only from Candy Cavity)
- `alexscaves:gumbeeper` Gumbeeper: monster weight 100 count 1-2; only from Candy Cavity (no other biome lists it; spawn egg exists); drops: `gumball_pile` (only from Candy Cavity), `mc:gunpowder` (vanilla)
- `alexscaves:gum_worm` Gum Worm: monster weight 80 count 1-1; only from Candy Cavity (no other biome lists it; spawn egg exists); drops: `sweet_tooth` (only from Candy Cavity)
- `alexscaves:caramel_cube` Caramel Cube: monster weight 40 count 2-3; only from Candy Cavity (no other biome lists it; spawn egg exists); drops: `caramel` (only from Candy Cavity)
- `alexscaves:sweetish_fish` Sweetish Fish: water_ambient weight 10 count 1-3; only from Candy Cavity (no other biome lists it; spawn egg exists); drops: `sweetish_fish_red` (only from Candy Cavity)
- `alexscaves:candicorn` Candicorn: alexscaves:cave_creature weight 100 count 4-6; only from Candy Cavity (no other biome lists it; spawn egg exists); drops: `sweet_puff` (only from Candy Cavity)
- `alexscaves:gummy_bear` Gummy Bear: alexscaves:cave_creature weight 100 count 1-3; only from Candy Cavity (no other biome lists it; spawn egg exists); drops: `gelatin_red` (only from Candy Cavity), `sweetish_fish_red` (only from Candy Cavity)
- `alexscaves:licowitch` Licowitch: structure licowitch_tower weight 70 count 1-1; only from Candy Cavity (no other biome lists it; spawn egg exists); drops: `radiant_essence` (only from Candy Cavity), `sugar_staff` (only from Candy Cavity), `vanilla_ice_cream_scoop` (only from Candy Cavity), `chocolate_ice_cream_scoop` (only from Candy Cavity), `sweetberry_ice_cream_scoop` (only from Candy Cavity)
- `alexscaves:gingerbread_man` Gingerbread Man: structure gingerbread_town weight 100 count 4-4; only from Candy Cavity (no other biome lists it; spawn egg exists); drops: `gingerbread_crumbs` (only from Candy Cavity) (also spawned by the confection oven, which needs candy items, so it is lost too)

### 3. Items and blocks (raw materials and drops from the biome, then crafted from them)
Direct (generated or dropped here):
- `alexscaves:alex_meal` Alex Meal: chest licowitch_tower_secret; only from Candy Cavity
- `alexscaves:block_of_chiseled_chocolate` Block of Chiseled Chocolate: block in chocolate_bar; only from Candy Cavity
- `alexscaves:block_of_chocolate` Block of Chocolate: block in LicowitchTowerStructurePiece; block in GingerbreadHousePiece; block in CandyRuinsFeature; block in LicorootTreeFeature; block in CeilingIceCreamConeFeature; block in CakeCaveStructurePiece; only from Candy Cavity; used in `block_of_chocolate_frosting`, `block_of_frosted_chocolate`, `block_of_polished_chocolate`, `hot_chocolate_bottle`
- `alexscaves:block_of_chocolate_frosting` Block of Chocolate Frosting: block in DonutArchStructurePiece; only from Candy Cavity; used in `mc:cake`
- `alexscaves:block_of_frosted_chocolate` Block of Frosted Chocolate: block in SweetPuffFeature; block in SpilledIceCreamConeFeature; block in CandyCaneFeature; block in LicorootTreeWithSproutsFeature; block in SundropPatchFeature; block in PeppermintPileFeature; only from Candy Cavity
- `alexscaves:block_of_frosting` Block of Frosting: block in DonutArchStructurePiece; only from Candy Cavity; used in `block_of_chocolate_frosting`, `block_of_frosted_chocolate`, `block_of_vanilla_frosting`, `mc:cake`
- `alexscaves:block_of_polished_chocolate` Block of Polished Chocolate: block in chocolate_bar; only from Candy Cavity; used in `block_of_chiseled_chocolate`
- `alexscaves:block_of_vanilla_frosting` Block of Vanilla Frosting: block in gingerbread_house; block in gingerbread_town; block in DonutArchStructurePiece; only from Candy Cavity; used in `mc:cake`, `frosted_gingerbread_block`
- `alexscaves:cake_layer` Cake Layer: block in gingerbread_house; block in licowitch_tower; block in LicowitchTowerStructurePiece; block in GingerbreadHousePiece; block in LicorootTreeFeature; block in CeilingIceCreamConeFeature; only from Candy Cavity; used in `mc:cake`
- `alexscaves:candy_cane` Candy Cane: block in gingerbread_town; block in licowitch_tower; block in CandyCaneFeature; drop of mob caniac; chest gingerbread_town; chest licowitch_tower; only from Candy Cavity; used in `biome_treat`, `candy_cane_block`, `candy_cane_pole`, `confection_oven`, `frostmint_spear`, `peppermint_powder`, `sundae`
- `alexscaves:candy_cane_pole` Candy Cane Pole: block in gingerbread_house; block in gingerbread_town; block in licowitch_tower; block in CandyCaneFeature; only from Candy Cavity; used in `candy_cane_hook`
- `alexscaves:caramel` Caramel: drop of mob caramel_cube; only from Candy Cavity; used in `caramel_apple`, `sundae`, `sundrop`
- `alexscaves:caramel_apple` Caramel Apple: chest gingerbread_town; chest licowitch_tower; only from Candy Cavity
- `alexscaves:chiseled_candy_cane_block` Chiseled Candy Cane Block: block in gingerbread_town; only from Candy Cavity
- `alexscaves:chocolate_ice_cream` Chocolate Ice Cream: block in SpilledIceCreamConeFeature; block in CeilingIceCreamConeFeature; block in biome feature/surface rule; only from Candy Cavity
- `alexscaves:chocolate_ice_cream_scoop` Chocolate Ice Cream Scoop: drop of mob licowitch; chest gingerbread_town; chest licowitch_tower; only from Candy Cavity; used in `chocolate_ice_cream`, `sundae`
- `alexscaves:conversion_crucible` Conversion Crucible: block in licowitch_tower; only from Candy Cavity
- `alexscaves:cookie_block` Cookie Block: block in CookieShelfFeature; also from craftable from non-disabled inputs (recipe:cookie_block); directly in Candy Cavity; used in `wafer_cookie_block`
- `alexscaves:disc_fragment_tasty` Disc Fragment: chest licowitch_tower; chest licowitch_tower_secret; only from Candy Cavity; used in `music_disc_tasty`
- `alexscaves:dough_block` Dough Block: block in DonutArchStructurePiece; only from Candy Cavity
- `alexscaves:frosted_gingerbread_block` Frosted Gingerbread Block: block in gingerbread_house; block in gingerbread_town; only from Candy Cavity; used in `frosted_gingerbread_bricks`, `frosted_gingerbread_door`, `frosted_gingerbread_slab`, `frosted_gingerbread_stairs`, `frosted_gingerbread_wall`
- `alexscaves:frosted_gingerbread_brick_slab` Frosted Gingerbread Brick Slab: block in gingerbread_house; block in gingerbread_town; only from Candy Cavity
- `alexscaves:frosted_gingerbread_brick_stairs` Frosted Gingerbread Brick Stairs: block in gingerbread_house; only from Candy Cavity
- `alexscaves:frosted_gingerbread_brick_wall` Frosted Gingerbread Brick Wall: block in gingerbread_town; only from Candy Cavity
- `alexscaves:frosted_gingerbread_door` Frosted Gingerbread Door: block in gingerbread_house; block in gingerbread_town; only from Candy Cavity
- `alexscaves:frostmint` Frostmint: block in CeilingFrostmintFeature; only from Candy Cavity; used in `frostmint_spear`, `purple_soda_bottle_rocket`
- `alexscaves:frostmint_spear` Frostmint Spear: chest licowitch_tower; only from Candy Cavity
- `alexscaves:gelatin_red` Red Gelatin: drop of mob gummy_bear; only from Candy Cavity; used in `gobthumper`, `gummy_ring_red`, `rainbounce_boots`, `sack_of_sating`, `sundrop`
- `alexscaves:giant_sweetberry` Giant Sweetberry: block in IceCreamScoopFeature; only from Candy Cavity; used in `mc:cake`, `sundae`
- `alexscaves:gingerbarrel` Gingerbarrel: block in gingerbread_house; block in gingerbread_town; only from Candy Cavity
- `alexscaves:gingerbread_block` Gingerbread Block: block in gingerbread_house; block in gingerbread_town; block in CakeCaveStructurePiece; only from Candy Cavity; used in `frosted_gingerbread_block`, `gingerbread_bricks`, `gingerbread_door`, `gingerbread_slab`, `gingerbread_stairs`, `gingerbread_wall`
- `alexscaves:gingerbread_brick_slab` Gingerbread Brick Slab: block in gingerbread_house; block in GingerbreadRoadPiece; only from Candy Cavity
- `alexscaves:gingerbread_brick_wall` Gingerbread Brick Wall: block in gingerbread_town; only from Candy Cavity
- `alexscaves:gingerbread_bricks` Gingerbread Bricks: block in GingerbreadHousePiece; block in GingerbreadRoadPiece; block in CakeCaveStructurePiece; only from Candy Cavity; used in `gingerbread_brick_slab`, `gingerbread_brick_stairs`, `gingerbread_brick_wall`
- `alexscaves:gingerbread_crumbs` Gingerbread Crumbs: drop of mob gingerbread_man; chest gingerbread_town; only from Candy Cavity; used in `alex_meal`, `confection_oven`, `gingerbarrel`, `gingerbread_block`
- `alexscaves:gingerbread_door` Gingerbread Door: block in gingerbread_house; only from Candy Cavity
- `alexscaves:gingerbread_stairs` Gingerbread Stairs: block in gingerbread_house; block in gingerbread_town; only from Candy Cavity
- `alexscaves:gumball_pile` Gumball Pile: drop of mob gumbeeper; chest licowitch_tower; only from Candy Cavity; used in `gobthumper`, `shot_gum`
- `alexscaves:gummy_ring_blue` Blue Gummy Ring: block in FloatingGummyRingFeature; only from Candy Cavity
- `alexscaves:gummy_ring_green` Green Gummy Ring: block in FloatingGummyRingFeature; only from Candy Cavity
- `alexscaves:gummy_ring_pink` Pink Gummy Ring: block in FloatingGummyRingFeature; only from Candy Cavity
- `alexscaves:gummy_ring_red` Red Gummy Ring: block in FloatingGummyRingFeature; only from Candy Cavity
- `alexscaves:gummy_ring_yellow` Yellow Gummy Ring: block in FloatingGummyRingFeature; only from Candy Cavity
- `alexscaves:hot_chocolate_bottle` Hot Chocolate Bottle: chest licowitch_tower; only from Candy Cavity
- `alexscaves:jelly_bean` Jelly Bean: drop of mob gummy_bear; only from Candy Cavity
- `alexscaves:large_peppermint` Large Peppermint: block in gingerbread_house; block in gingerbread_town; block in licowitch_tower; block in PeppermintPileFeature; block in EncrustedPeppermintFeature; only from Candy Cavity; used in `chiseled_candy_cane_block`
- `alexscaves:licoroot` Licoroot: block in licowitch_tower; block in LicorootTreeFeature; only from Candy Cavity
- `alexscaves:licoroot_sprout` Licoroot Sprout: block in licowitch_tower; block in LicorootTreeWithSproutsFeature; block in PeppermintPileFeature; block in LicorootTreeFeature; only from Candy Cavity
- `alexscaves:licoroot_vine` Licoroot Vine: block in gingerbread_house; block in gingerbread_town; block in licowitch_tower; block in LicorootTreeFeature; only from Candy Cavity; used in `candy_cane_hook`, `licoroot`, `licoroot_sprout`, `sack_of_sating`
- `alexscaves:lollipop_bunch` Lollipop Bunch: block in SweetPuffFeature; only from Candy Cavity
- `alexscaves:peppermint_powder` Peppermint Powder: chest gingerbread_town; chest licowitch_tower; only from Candy Cavity; used in `frostmint`, `large_peppermint`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`
- `alexscaves:purple_soda` Purple Soda: block in SodaBottleProcessor; block in CakeCaveStructurePiece; block in CeilingFrostmintFeature; block in biome feature/surface rule; only from Candy Cavity
- `alexscaves:purple_soda_bottle` Purple Soda Bottle: chest licowitch_tower; only from Candy Cavity; used in `purple_soda_bottle_rocket`
- `alexscaves:purple_soda_bottle_rocket` Purple Soda Bottle Rocket: chest licowitch_tower; only from Candy Cavity
- `alexscaves:purple_soda_bucket` Bucket of Purple Soda: drop of mob sweetish_fish / purple soda; only from Candy Cavity
- `alexscaves:radiant_essence` Radiant Essence: drop of mob licowitch; chest licowitch_tower; chest licowitch_tower_secret; only from Candy Cavity; used in `biome_treat`, `confection_oven`, `conversion_crucible`, `sundrop`
- `alexscaves:rock_candy_black` Black Rock Candy: block in big_lollipop; block in small_lollipop; block in LollipopProcessor; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_blue` Blue Rock Candy: block in LollipopProcessor; block in DonutArchStructurePiece; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_cyan` Cyan Rock Candy: block in LollipopProcessor; block in GobstopperGeodeFeature; block in CeilingFrostmintFeature; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_gray` Gray Rock Candy: block in big_lollipop; block in small_lollipop; block in LollipopProcessor; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_green` Green Rock Candy: block in LollipopProcessor; block in DonutArchStructurePiece; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_light_blue` Light Blue Rock Candy: block in LollipopProcessor; block in DonutArchStructurePiece; block in CakeCaveStructurePiece; block in GobstopperGeodeFeature; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_light_gray` Light Gray Rock Candy: block in big_lollipop; block in small_lollipop; block in LollipopProcessor; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_lime` Lime Rock Candy: block in LollipopProcessor; block in DonutArchStructurePiece; block in CakeCaveStructurePiece; block in GobstopperGeodeFeature; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_magenta` Magenta Rock Candy: block in LollipopProcessor; block in DonutArchStructurePiece; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_orange` Orange Rock Candy: block in LollipopProcessor; block in DonutArchStructurePiece; block in CakeCaveStructurePiece; block in GobstopperGeodeFeature; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_pink` Pink Rock Candy: block in licowitch_tower; block in LollipopProcessor; block in DonutArchStructurePiece; block in GobstopperGeodeFeature; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_purple` Purple Rock Candy: block in licowitch_tower; block in LollipopProcessor; block in DonutArchStructurePiece; block in CakeCaveStructurePiece; block in GobstopperGeodeFeature; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_red` Red Rock Candy: block in LollipopProcessor; block in DonutArchStructurePiece; block in CakeCaveStructurePiece; block in GobstopperGeodeFeature; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_white` White Rock Candy: block in big_lollipop; block in small_lollipop; block in LollipopProcessor; block in CakeCaveStructurePiece; block in GobstopperGeodeFeature; block in CeilingFrostmintFeature; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:rock_candy_yellow` Yellow Rock Candy: block in LollipopProcessor; block in DonutArchStructurePiece; block in CakeCaveStructurePiece; block in GobstopperGeodeFeature; only from Candy Cavity; used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:sharpened_candy_cane` Sharpened Candy Cane: drop of mob caniac; only from Candy Cavity; used in `candy_cane_hook`, `gobthumper`, `peppermint_powder`
- `alexscaves:small_peppermint` Small Peppermint: block in gingerbread_house; block in gingerbread_town; block in licowitch_tower; block in PeppermintPileFeature; block in EncrustedPeppermintFeature; only from Candy Cavity
- `alexscaves:sprinkles` Sprinkles: block in SprinklesPileFeature; chest gingerbread_town; only from Candy Cavity
- `alexscaves:stripped_candy_cane_block` Stripped Candy Cane Block: block in LollipopFeature; only from Candy Cavity
- `alexscaves:stripped_candy_cane_pole` Stripped Candy Cane Pole: strip candy_cane_pole with an axe; only from Candy Cavity
- `alexscaves:sugar_glass` Sugar Glass: block in soda_bottle; only from Candy Cavity; used in `shot_gum`
- `alexscaves:sugar_staff` Sugar Staff: drop of mob licowitch; only from Candy Cavity
- `alexscaves:sundrop` Sundrop: block in gingerbread_house; block in gingerbread_town; block in SundropPatchFeature; chest licowitch_tower; only from Candy Cavity; used in `rainbounce_boots`
- `alexscaves:sweet_puff` Sweet Puff: block in licowitch_tower; block in SweetPuffFeature; drop of mob candicorn; only from Candy Cavity; used in `block_of_frosting`
- `alexscaves:sweet_tooth` Sweet Tooth: drop of mob gum_worm; only from Candy Cavity; used in `sack_of_sating`
- `alexscaves:sweetberry_ice_cream` Sweet Berry Ice Cream: block in gingerbread_town; block in SpilledIceCreamConeFeature; block in CeilingIceCreamConeFeature; block in biome feature/surface rule; only from Candy Cavity
- `alexscaves:sweetberry_ice_cream_scoop` Sweetberry Ice Cream Scoop: drop of mob licowitch; chest gingerbread_town; chest licowitch_tower; only from Candy Cavity; used in `sundae`, `sweetberry_ice_cream`
- `alexscaves:sweetish_fish_blue` Blue Sweetish Fish: drop of mob gummy_bear; only from Candy Cavity; used in `gelatin_blue`
- `alexscaves:sweetish_fish_blue_bucket` Bucket of Sweetish Fish: drop of mob sweetish_fish / purple soda; only from Candy Cavity
- `alexscaves:sweetish_fish_green` Green Sweetish Fish: drop of mob gummy_bear; only from Candy Cavity; used in `gelatin_green`
- `alexscaves:sweetish_fish_green_bucket` Bucket of Sweetish Fish: drop of mob sweetish_fish / purple soda; only from Candy Cavity
- `alexscaves:sweetish_fish_pink` Pink Sweetish Fish: drop of mob gummy_bear; only from Candy Cavity; used in `gelatin_pink`
- `alexscaves:sweetish_fish_pink_bucket` Bucket of Sweetish Fish: drop of mob sweetish_fish / purple soda; only from Candy Cavity
- `alexscaves:sweetish_fish_red` Red Sweetish Fish: drop of mob gummy_bear; drop of mob sweetish_fish; only from Candy Cavity; used in `gelatin_red`
- `alexscaves:sweetish_fish_red_bucket` Bucket of Sweetish Fish: drop of mob sweetish_fish / purple soda; only from Candy Cavity
- `alexscaves:sweetish_fish_yellow` Yellow Sweetish Fish: drop of mob gummy_bear; only from Candy Cavity; used in `gelatin_yellow`
- `alexscaves:sweetish_fish_yellow_bucket` Bucket of Sweetish Fish: drop of mob sweetish_fish / purple soda; only from Candy Cavity
- `alexscaves:vanilla_ice_cream` Vanilla Ice Cream: block in SpilledIceCreamConeFeature; block in CeilingIceCreamConeFeature; block in biome feature/surface rule; only from Candy Cavity
- `alexscaves:vanilla_ice_cream_scoop` Vanilla Ice Cream Scoop: drop of mob licowitch; chest gingerbread_town; chest licowitch_tower; only from Candy Cavity; used in `sundae`, `vanilla_ice_cream`
- `alexscaves:wafer_cookie_block` Wafer Cookie Block: block in gingerbread_house; block in gingerbread_town; block in SpilledIceCreamConeFeature; block in CeilingIceCreamConeFeature; also from craftable from non-disabled inputs (recipe:wafer_cookie_block); directly in Candy Cavity; used in `wafer_cookie_slab`, `wafer_cookie_stairs`, `wafer_cookie_wall`
- `alexscaves:wafer_cookie_slab` Wafer Cookie Slab: block in gingerbread_town; also from craftable from non-disabled inputs (recipe:wafer_cookie_slab); directly in Candy Cavity
- `alexscaves:wafer_cookie_stairs` Wafer Cookie Stairs: block in gingerbread_house; block in gingerbread_town; block in SpilledIceCreamConeFeature; block in CeilingIceCreamConeFeature; also from craftable from non-disabled inputs (recipe:wafer_cookie_stairs); directly in Candy Cavity
- `alexscaves:wafer_cookie_wall` Wafer Cookie Wall: block in gingerbread_house; block in gingerbread_town; block in SpilledIceCreamConeFeature; also from craftable from non-disabled inputs (recipe:wafer_cookie_wall); directly in Candy Cavity

Crafted from the biome's materials:
- `alexscaves:biome_treat` Biome Treat: crafted (biome_treat: #rock_candies + radiant_essence + candy_cane); only from Candy Cavity (derived)
- `alexscaves:candy_cane_block` Candy Cane Block: crafted (candy_cane_block: candy_cane); only from Candy Cavity (derived)
- `alexscaves:candy_cane_hook` Candy Cane Hook: crafted (candy_cane_hook: sharpened_candy_cane + licoroot_vine + candy_cane_pole); only from Candy Cavity (derived)
- `alexscaves:confection_oven` Confection Oven: crafted (confection_oven: gingerbread_crumbs + radiant_essence + mc:redstone + mc:smoker + candy_cane); only from Candy Cavity (derived)
- `alexscaves:frosted_gingerbread_bricks` Frosted Gingerbread Bricks: crafted (frosted_gingerbread_bricks: frosted_gingerbread_block); only from Candy Cavity (derived); used in `frosted_gingerbread_brick_slab`, `frosted_gingerbread_brick_stairs`, `frosted_gingerbread_brick_wall`
- `alexscaves:frosted_gingerbread_slab` Frosted Gingerbread Slab: crafted (frosted_gingerbread_slab: frosted_gingerbread_block); only from Candy Cavity (derived)
- `alexscaves:frosted_gingerbread_stairs` Frosted Gingerbread Stairs: crafted (frosted_gingerbread_stairs: frosted_gingerbread_block); only from Candy Cavity (derived)
- `alexscaves:frosted_gingerbread_wall` Frosted Gingerbread Wall: crafted (frosted_gingerbread_wall: frosted_gingerbread_block); only from Candy Cavity (derived)
- `alexscaves:gelatin_blue` Blue Gelatin: crafted (gelatin_blue_campfire: sweetish_fish_blue); only from Candy Cavity (derived); used in `gobthumper`, `gummy_ring_blue`, `rainbounce_boots`, `sack_of_sating`, `sundrop`
- `alexscaves:gelatin_green` Green Gelatin: crafted (gelatin_green_campfire: sweetish_fish_green); only from Candy Cavity (derived); used in `gobthumper`, `gummy_ring_green`, `rainbounce_boots`, `sack_of_sating`, `sundrop`
- `alexscaves:gelatin_pink` Pink Gelatin: crafted (gelatin_pink_campfire: sweetish_fish_pink); only from Candy Cavity (derived); used in `gobthumper`, `gummy_ring_pink`, `rainbounce_boots`, `sack_of_sating`, `sundrop`
- `alexscaves:gelatin_yellow` Yellow Gelatin: crafted (gelatin_yellow_campfire: sweetish_fish_yellow); only from Candy Cavity (derived); used in `gobthumper`, `gummy_ring_yellow`, `rainbounce_boots`, `sack_of_sating`, `sundrop`
- `alexscaves:gingerbread_brick_stairs` Gingerbread Brick Stairs: crafted (gingerbread_brick_stairs: gingerbread_bricks); only from Candy Cavity (derived)
- `alexscaves:gingerbread_slab` Gingerbread Slab: crafted (gingerbread_slab: gingerbread_block); only from Candy Cavity (derived)
- `alexscaves:gingerbread_wall` Gingerbread Wall: crafted (gingerbread_wall: gingerbread_block); only from Candy Cavity (derived)
- `alexscaves:gobthumper` Gobthumper: crafted (gobthumper: #gelatins + gumball_pile + sharpened_candy_cane); only from Candy Cavity (derived)
- `alexscaves:music_disc_tasty` Music Disc: crafted (music_disc_tasty: disc_fragment_tasty); only from Candy Cavity (derived)
- `alexscaves:rainbounce_boots` Rainbounce Boots: crafted (rainbounce_boots: #gelatins + sundrop); only from Candy Cavity (derived)
- `alexscaves:rock_candy_brown` Brown Rock Candy: crafted (rock_candy_brown: mc:sugar + peppermint_powder + #c:dyes/brown); only from Candy Cavity (derived); used in `biome_treat`, `rock_candy_black`, `rock_candy_blue`, `rock_candy_brown`, `rock_candy_cyan`, `rock_candy_gray`, `rock_candy_green`, `rock_candy_light_blue`
- `alexscaves:sack_of_sating` Sack of Sating: crafted (sack_of_sating: #gelatins + licoroot_vine + sweet_tooth); only from Candy Cavity (derived)
- `alexscaves:shot_gum` Shot Gum: crafted (shot_gum: sugar_glass + gumball_pile + #c:ingots/iron + #c:nuggets/iron); only from Candy Cavity (derived)
- `alexscaves:sundae` Sundae: crafted (sundae: candy_cane + caramel + #sweet_berries + vanilla_ice_cream_scoop + chocolate_ice_cream_scoop + sweetberry_ice_cream_scoop + mc:bowl); only from Candy Cavity (derived)

## Shared between disabled biomes
- `alexscaves:cave_book` Cave Compendium: chest underground_cabin_magnetic_caves; also from chest loot underground_cabin_abyssal_chasm; directly in Magnetic Caves + Toxic Caves + Candy Cavity
- `alexscaves:cave_tablet` Cave Tablet: chest magnetic_ruins; chest underground_cabin_magnetic_caves; also from chest loot abyssal_ruins; directly in Magnetic Caves + Toxic Caves + Candy Cavity; used in `cave_book`
- `alexscaves:metal_barrel` Metal Barrel: block in magnetic_ruins; also from block generated in other-biome source abyssal_ruins; directly in Magnetic Caves + Toxic Caves; used in `waste_drum`
- `alexscaves:metal_rebar` Metal Rebar: block in magnetic_ruins; also from craftable from non-disabled inputs (recipe:metal_rebar); directly in Magnetic Caves + Toxic Caves; used in `metal_scaffolding`
- `alexscaves:metal_scaffolding` Metal Scaffolding: block in magnetic_ruins; also from craftable from non-disabled inputs (recipe:metal_scaffolding); directly in Magnetic Caves + Toxic Caves
- `alexscaves:metal_swarf` Metal Swarf: block in biome feature; chest magnetic_ruins; only from Magnetic Caves + Toxic Caves; used in `scrap_metal`
- `alexscaves:scrap_metal` Scrap Metal: block in magnetic_ruins; chest magnetic_ruins; also from drop of mob hullbreaker; directly in Magnetic Caves + Toxic Caves; used in `copper_valve`, `magnetic_activator`, `metal_barrel`, `metal_rebar`, `metal_scaffolding`, `scrap_metal_plate`
- `alexscaves:scrap_metal_plate` Scrap Metal Plate: block in magnetic_ruins; also from craftable from non-disabled inputs (recipe:scrap_metal_plate); directly in Magnetic Caves + Toxic Caves; used in `quarry`

## 4. Structure loot, cave tablets, cave maps, codex entries, advancements

### Chest loot tables (items checked against the rest of the pack data)
- `alexscaves:chests/magnetic_ruins` (Magnetic Caves) (8-10 rolls per chest; structure feature `magnetic_ruins`): `cave_tablet` [also from other sources], `mc:book`, `mc:iron_ingot`, `mc:iron_boots`, `mc:name_tag`, `azure_neodymium_ingot` [only from Magnetic Caves], `scarlet_neodymium_ingot` [only from Magnetic Caves], `raw_azure_neodymium` [only from Magnetic Caves], `raw_scarlet_neodymium` [only from Magnetic Caves], `scrap_metal` [also from other sources], `notor_gizmo` [only from Magnetic Caves], `metal_swarf` [only from Magnetic Caves+Toxic Caves], `mc:raw_iron`, `mc:arrow`, `seeking_arrow` [only from Magnetic Caves], `mc:tnt`, `telecore` [only from Magnetic Caves], `polarity_armor_trim_smithing_template` [only from Magnetic Caves]
- `alexscaves:chests/underground_cabin_magnetic_caves` (Magnetic Caves): `cave_book` [also from other sources], `cave_tablet` [also from other sources]
- `alexscaves:chests/toxic_ruins` (Toxic Caves) (structure feature `toxic_ruins`): `cave_tablet` [also from other sources], `mc:bone`, `spelunkie` [only from Toxic Caves], `slam` [only from Toxic Caves], `green_soylent` [only from Toxic Caves], `cinder_brick` [also from other sources], `mc:poisonous_potato`, `mc:rotten_flesh`, `waste_drum` [only from Toxic Caves], `mc:music_disc_11`, `uranium_rod` [also from other sources], `radon_bottle` [only from Toxic Caves], `cinder_block` [also from other sources], `hazmat_mask` [only from Toxic Caves], `hazmat_chestplate` [only from Toxic Caves], `hazmat_leggings` [only from Toxic Caves], `hazmat_boots` [only from Toxic Caves]
- `alexscaves:chests/underground_cabin_toxic_caves` (Toxic Caves): `cave_book` [also from other sources], `cave_tablet` [also from other sources]
- `alexscaves:chests/gingerbread_town` (Candy Cavity) (also the chest of the `candy_ruins` chocolate bars): `cave_tablet` [also from other sources], `candy_cane` [only from Candy Cavity], `gingerbread_crumbs` [only from Candy Cavity], `mc:bread`, `mc:cookie`, `peppermint_powder` [only from Candy Cavity], `vanilla_ice_cream_scoop` [only from Candy Cavity], `chocolate_ice_cream_scoop` [only from Candy Cavity], `sweetberry_ice_cream_scoop` [only from Candy Cavity], `caramel_apple` [only from Candy Cavity], `sprinkles` [only from Candy Cavity]
- `alexscaves:chests/licowitch_tower` (Candy Cavity): `cave_tablet` [also from other sources], `disc_fragment_tasty` [only from Candy Cavity], `candy_cane` [only from Candy Cavity], `peppermint_powder` [only from Candy Cavity], `gumball_pile` [only from Candy Cavity], `purple_soda_bottle` [only from Candy Cavity], `caramel_apple` [only from Candy Cavity], `sundrop` [only from Candy Cavity], `frostmint_spear` [only from Candy Cavity], `radiant_essence` [only from Candy Cavity], `mc:name_tag`, `mc:cookie`, `vanilla_ice_cream_scoop` [only from Candy Cavity], `chocolate_ice_cream_scoop` [only from Candy Cavity], `sweetberry_ice_cream_scoop` [only from Candy Cavity], `hot_chocolate_bottle` [only from Candy Cavity], `purple_soda_bottle_rocket` [only from Candy Cavity], `mc:book`
- `alexscaves:chests/licowitch_tower_secret` (Candy Cavity): `cave_tablet` [also from other sources], `candy_cane` [only from Candy Cavity], `disc_fragment_tasty` [only from Candy Cavity], `radiant_essence` [only from Candy Cavity], `mc:diamond`, `mc:gold_ingot`, `alex_meal` [only from Candy Cavity], `mc:book`
- `alexscaves:chests/underground_cabin_candy_cavity` (Candy Cavity): `cave_book` [also from other sources], `cave_tablet` [also from other sources]
- `alexscaves:chests/underground_cabin_*` (all six biome variants) add `alexscaves:cave_book` and `alexscaves:cave_tablet` for that cabin's biome plus the generic `alexscaves:chests/underground_cabin` loot. The cabins are not inside AC biomes (the `underground_cabin` structure excludes them), so they keep generating; the magnetic, toxic and candy variants keep handing out tablets for biomes that no longer exist.

### Cave tablets and cave maps
- `alexscaves:cave_tablet` is one item with a `CaveBiome` data tag (custom data), not three items. The three disabled biomes' tablets: `{"CaveBiome":"alexscaves:magnetic_caves"}`, `"alexscaves:toxic_caves"`, `"alexscaves:candy_cavity"`. The generic item is also available from other biomes (Abyssal ruins chests, other cabins), so it is "also from"; only the three tagged tablets are tied to the disabled biomes.
- Where each disabled-biome tablet comes from: magnetic: `chests/magnetic_ruins`, cabin variant, and a global loot modifier on bastion chests (`bastion_treasure`, `bastion_other`, `bastion_bridge`, configured chance `magnetic_tablet_loot_chance = 0.45`); toxic: `chests/toxic_ruins`, cabin variant, jungle temple chests (`toxic_tablet_loot_chance = 0.5`); candy: `gingerbread_town`, `licowitch_tower`(+secret), cabin variant, and witch-hut loot (`alexscaves:chests/witch_hut`, `betterwitchhuts:chests/hut_0`, `nova_structures:chests/mangrove_witchhud`). `CaveTabletLootModifier` ORs its conditions (`orConditions`) and calls `BiomeGenerationConfig.isBiomeDisabledCompletely` on its biome key, so disabled biomes probably stop receiving tablet drops (the call is in the chance lookup; effect not run in-game, unconfirmed).
- Cave maps: recipe serializer `alexscaves:cave_map` (Spelunkery Table: tablet + map). Per the earlier survey, maps search the world for the named biome with `BiomeSampler` (`cave_map_search_attempts = 128000`); a tablet for a disabled biome cannot lead anywhere. Item `alexscaves:cave_map` is not in the data recipes (Java-handled).
- Tablets also feed `alexscaves:cave_book`: the Cave Compendium (`alexscaves:cave_book`) recipe uses `cave_tablet`; the compendium chapter pages for the three biomes become dead reading.

### Codex (Cave Compendium) pages tied to these biomes (assets/alexscaves/books/<biome>/*.json, English book)
- `magnetic_caves/`: 9 pages: chapter, general, resources, utilities, and mobs boundroid, ferrouslime, magnetron, notor, teletor.
- `toxic_caves/`: 10 pages: chapter, general, resources, utilities, and mobs brainiac, gammaroach, nucleeper, radgill, raycat, tremorzilla (the tremorzilla page lives under Toxic Caves although the mob does not spawn there).
- `candy_cavity/`: 13 pages: chapter, general, resources, utilities, and mobs candicorn, caniac, caramel_cube, gingerbread_man, gum_worm, gumbeeper, gummy_bear, licowitch, sweetish_fish.
- Total: 32 pages (counted from the JSON files in the jar; the jar also holds other-language copies). The item `alexscaves:cave_codex` is Java-created; how it records unlocked pages was not read.

### Advancements (data/alexscaves/advancement/alexscaves/*.json; 148 files total)
Counted by files that mention a disabled-biome ID, mob, or item that is only obtainable via those biomes: magnetic 13, toxic 19, candy 27 (59 total; a few overlap). A handful stay unobtainable or become unreachable chains. Examples:
- Magnetic: `discover_magnetic_caves`, `defeat_magnetron`, `defeat_boundroid`, `defeat_notor`, `neodymium`, `neodymium_ingot`, `magnet`, `magnetic_levitation_rail`, `finished_quarry`, `galena_gauntlet_challenge`, `hologram_projector`, `seeking_arrow`, `telecore`.
- Toxic: `discover_toxic_caves`, `defeat_brainiac`, `defeat_nucleeper`, `nuclear_bomb`, `defuse_nuclear_bomb`, `ride_nuclear_bomb`, `remote_detonation`, `raygun`, `hazmat_armor`, `polymer_plate`, `radon_bottle`, `nuclear_furnace_component`, `stop_nuclear_furnace_meltdown`, `sulfur_dust`, `toxic_paste`, `tame_raycat`, `eat_radiation_foods`, `feed_gammaroach`, `tame_tremorzilla` (its trigger mentions `waste_drum`).
- Candy: `discover_candy_cavity`, `gingerbread_town`, `licowitch_tower`, `defeat_caniac`, `defeat_gumbeeper`, `defeat_gum_worm`, `tame_candicorn`, `feed_gummy_bear`, `confection_oven`, `conversion_crucible`, `gobthumper`, `candy_cane_hook`, `rainbounce_boots`, `sack_of_sating`, `shot_gum`, `sundae`, `eat_candy_cane`, `eat_block_of_chocolate`, `walk_on_rock_candy`, `enter_purple_soda`, `frostmint_spear`, `frostmint_explosion`, `gummy_rings`, `radiant_essence`, `sugar_rush`.
- Also related: `convert_biome` and `convert_nether_biome` (Conversion Crucible, which needs `radiant_essence`) and `cave_tablet` / `cave_map` / `cave_book` / `cave_codex`.

## 5. Machines and blocks that lose their purpose
Statuses come from the recipe graph above ("lost" = cannot be crafted or found once the three biomes are gone).
- Nuclear Furnace (`alexscaves:nuclear_furnace`, multiblock; no recipe of its own): assembled from `alexscaves:nuclear_furnace_component` (recipe: charred_remnant + `#c:raw_materials/uranium` + blast furnace), and `charred_remnant` only comes from the brainiac. Fuel is `alexscaves:uranium_rod` (uranium + blaze rod + iron). With Toxic Caves gone: component lost, rod only via Tremorzilla uranium (see below), `alexscaves:waste_drum` lost, `unrefined_waste` only from the furnace itself.
- Nuclear bomb chain: `nuclear_bomb` (uranium_rod + block of uranium + fissile_core from nucleepers + iron block), `remote_detonator`, `raygun` (polymer_plate + uranium_rod + fissile_core), siren/lamps (`nuclear_siren` generated only; `siren_light`, 16 `radon_lamp_*`), `hazmat_*` armor (chest-only in toxic_ruins; polymer_plate recipe needs toxic_paste + radon_bottle + sulfur_dust), `radon_bottle` is chest-only.
- Acid fluid (`alexscaves:acid`, `acid_flowing`): only Toxic Caves (lakes, springs, vents, acid_pit); `acid_bucket`/`radgill_bucket` reference radgill. Create tags `bottomless/allow` list acid and purple_soda but nothing else in the pack uses them.
- Magnetic: `quarry` (Magnetic Quarry: azure neodymium ingot + scrap_metal_plate + diamond + `heart_of_iron`, a coded drop of the magnetron), `quarry_smasher`, `magnetic_levitation_rail`, `scarlet_magnet`/`azure_magnet` (move up to 27 metal blocks), `magnetic_activator` (still obtainable from Abyssal ruins/scrap metal), `hologram_projector`, `holocoder`, `magnetic_light`, `tesla_bulb` (generated only), `galena_gauntlet`, `resistor_shield`, `seeking_arrow`, `polarity` armor trim. Raw neodymium is only from teletor drops, magnetic ruins chests and neodymium nodes/pillars; neodymium recipes need the ingots.
- Candy: `confection_oven` (needs gingerbread_crumbs + radiant_essence + candy_cane), `conversion_crucible` (radiant_essence; also generated in licowitch tower) and `biome_treat` (converts local biomes; the crucible is therefore a way to make biomes, but needs rock candy/radiant essence), `gobthumper`, `candy_cane_hook`, `rainbounce_boots`, `sack_of_sating`, `shot_gum`, `sundae`, `music_disc_tasty`, purple soda fluid (`alexscaves:purple_soda`, `purple_soda_flowing`, bottle, rocket), `frostmint_spear` and `frostmint`.
- Surviving machines that merely lose inputs: `spelunkery_table` (maps for disabled biomes are pointless), `alexscaves:cave_codex` pages.

## 6. Obtainable elsewhere, but only by a long way (worth a decision)
- `alexscaves:uranium`, `uranium_shard`, `block_of_uranium`, `uranium_rod`: ore is Toxic only (`radrock_uranium_ore`). Remaining route: kill a Tremorzilla (loot `uranium` 20-40, `uranium_shard` 10-20). The egg recipe is `tectonic_shard` (luxtructosaurus drop) + `immortal_embryo` (hullbreaker drop, Abyssal Chasm) + `tremorsaurus_egg` (Primordial); the tremorzilla also has its own beam/griefing config. Treated here as "also from", but practically a boss-tier route.
- `alexscaves:scrap_metal` (and so scrap_metal_plate, metal_scaffolding, metal_rebar, metal_barrel via recipes): still from `hullbreaker` drops (Abyssal Chasm); `metal_barrel`, `magnetic_activator`, rusty scrap parts also generate in `abyssal_ruins`.
- Gummy rings, wafer cookies, `cookie_block`, `cinder_block` family: craftable from vanilla-ish ingredients per the recipes, so not lost.

## 7. Items I could not trace to a source (unmodelled) and may be tied to these biomes
- `alexscaves:gingerbread_helmet`, `gingerbread_chestplate`, `gingerbread_leggings`, `gingerbread_boots` (advancement `gingerbread_armor`): no recipe, loot table or class reference found; likely dropped by gingerbread men or found via Java; unconfirmed.
- `alexscaves:licowitch_radiant_essence`: item exists; licowitch loot lists `radiant_essence`; its use unconfirmed.
- `alexscaves:cave_codex`, `cave_map` (and `cave_map_filled`): Java-created (codex via cave book/tablets, map via the spelunkery table).
- `alexscaves:advancement_tab_icon`, `dinosaur_train`, `submarine`, egg items and the other-biome buckets are unrelated to the three biomes.

## Counts
- Magnetic Caves: 5 mobs, 44 item/block lines (43 only-from, 1 also-from).
- Toxic Caves: 5 mobs, 78 item/block lines (64 only-from, 14 also-from).
- Candy Cavity: 9 mobs (7 biome spawns, licowitch and gingerbread_man from structures), 121 item/block lines (116 only-from, 5 also-from).
- Shared between biomes: 8 lines (1 only-from: metal_swarf; 7 also obtainable via Abyssal Chasm sources or recipes).
- Advancements tied to them: about 59 of 148. Codex pages: 32.