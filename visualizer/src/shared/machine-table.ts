// The blocks or items that run each recipe type: the table behind the machine
// icons (src/lib/machines.ts) and the recipe graph's machine requirements
// (src/shared/recipe-graph.ts, tools/recipe-graph.js). Every item ID here is
// confirmed in reference/dumps/item.txt (2026-10-28, 2026-10-30). The first
// machine is the one a type needs; Create's basin types need the basin too
// ("with"), and "also" lists machines that can run the type besides, per the
// pack's minecraft/config/create-server.toml (allowRegularCraftingInCrafter,
// allowShapelessInMixer: both true). No imports: Node and the app both load it.

export interface MachineSpec {
  machine: string
  /** What the machine needs besides, for one type (the fan's water or soul fire). */
  note?: string
  /** Blocks it works with, all needed. */
  with?: string[]
  /** Other machines that can run it. */
  also?: string[]
}

export const MACHINES: Record<string, MachineSpec> = {
  'minecraft:crafting': { machine: 'minecraft:crafting_table', also: ['create:mechanical_crafter'] },
  'minecraft:smelting': { machine: 'minecraft:furnace' },
  'minecraft:blasting': { machine: 'minecraft:blast_furnace' },
  'minecraft:smoking': { machine: 'minecraft:smoker' },
  'minecraft:campfire_cooking': { machine: 'minecraft:campfire' },
  'minecraft:stonecutting': { machine: 'minecraft:stonecutter' },
  'minecraft:smithing': { machine: 'minecraft:smithing_table' },
  'minecraft:brewing': { machine: 'minecraft:brewing_stand' },
  'amendments:cauldron_crafting': { machine: 'minecraft:cauldron' },
  'bclib:alloying': { machine: 'betterend:end_stone_smelter' },
  'betterend:infusion': { machine: 'betterend:infusion_pedestal' },
  'create:basin': { machine: 'create:basin' },
  'create:compacting': { machine: 'create:mechanical_press', with: ['create:basin'] },
  'create:crushing': { machine: 'create:crushing_wheel' },
  'create:cutting': { machine: 'create:mechanical_saw' },
  'create:deploying': { machine: 'create:deployer' },
  'create:emptying': { machine: 'create:item_drain' },
  'create:filling': { machine: 'create:spout' },
  'create:haunting': { machine: 'create:encased_fan', note: 'soul fire' },
  'create:splashing': { machine: 'create:encased_fan', note: 'water' },
  'create:mechanical_crafting': { machine: 'create:mechanical_crafter' },
  'create:milling': { machine: 'create:millstone' },
  'create:mixing': { machine: 'create:mechanical_mixer', with: ['create:basin'] },
  'create:pressing': { machine: 'create:mechanical_press' },
  'create:sandpaper_polishing': { machine: 'create:sand_paper' },
  // The extruder's recipes carry no recipe type, so the build groups them by serializer.
  'create_mechanical_extruder:extruding_type': { machine: 'create_mechanical_extruder:mechanical_extruder' },
  'create_mechanical_extruder:extruding': { machine: 'create_mechanical_extruder:mechanical_extruder' },
  'createdieselgenerators:basin_fermenting': { machine: 'create:basin' },
  'createdieselgenerators:bulk_fermenting': { machine: 'createdieselgenerators:bulk_fermenter' },
  'createdieselgenerators:compression_molding': { machine: 'create:mechanical_press' },
  'createdieselgenerators:distillation': { machine: 'createdieselgenerators:distillation_controller' },
  'createdieselgenerators:hammering': { machine: 'createdieselgenerators:hammer' },
  'createdieselgenerators:wire_cutting': { machine: 'createdieselgenerators:wire_cutters' },
  'createoreexcavation:drilling': { machine: 'createoreexcavation:drilling_machine' },
  'createoreexcavation:extracting': { machine: 'createoreexcavation:extractor' },
  'farmersdelight:cooking': { machine: 'farmersdelight:cooking_pot' },
  'farmersdelight:cutting': { machine: 'farmersdelight:cutting_board' },
  'framedblocks:frame': { machine: 'framedblocks:framing_saw' },
}
