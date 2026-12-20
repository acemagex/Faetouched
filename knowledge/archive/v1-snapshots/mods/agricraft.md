---
type: Mod
title: AgriCraft ReReloaded
description: Crop breeding on crop sticks with genetics and data-defined plants, soils, fertilizers and mutations; checked for ore-rooted crops, made soils, fertilizer-locked crops, plant modifiers and fluid-logged crops.
resource: https://www.curseforge.com/minecraft/mc-mods/agricraft-rereloaded
tags: [farming-food, game-mechanics]
mods: { agricraft: "4.0.31" }
integrates: [biomesoplenty, create, emi, farmersdelight, jade, jei]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:04Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/AgriCraft-neoforge-1.21.1-4.0.30.jar
    title: Installed jar, data files (plants, soils, fertilizers, mutations, weeds), mixin configs and classes read with javap, 2026-11-17
  - id: src
    resource: https://github.com/Vivoxti/AgriCraft-ReReloaded/tree/4.0.29
    title: Source at the installed tag 4.0.29 (commit 7bd7e61), read 2026-11-17
  - id: create
    resource: ../../minecraft/mods/create-1.21.1-6.0.10.jar
    title: Create 6.0.10, DeployerHandler read with javap, 2026-11-17
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, compat)
  - id: fl
    resource: https://github.com/no-name-provided/NNP-Fluidlogging
    title: NNP Fluidlogging source (1.21.1 branch) and Fluidloggable source (NightEpiphany/Fluidlogged-Refilled, v2-1.21-refilled), read 2026-11-17
  - id: cl4030
    resource: https://www.curseforge.com/minecraft/mc-mods/agricraft-rereloaded/files/9796674
    title: AgriCraft Re-Reloaded 4.0.30 changelog, read 2026-11-26
---

# What it adds

- Crop sticks, on which seeds are planted and cross-bred. A plant's genome holds a species gene and six stat genes: growth, gain, strength, resistance, fertility and mutativity, each 1 to 10 by default, as dominant and recessive pairs.[^src]
- Breeding: empty **cross crop sticks** between mature plants take a breeding tick. Each mature neighbour passes a fertility roll (the config's `mutation_chance_multiplier`, 1.2, scales it); with two or more, the two most fertile combine and a matching mutation may give its child; with one, it is cloned if the plant is `cloneable` and passes its `spread_chance`.[^src]
- Weeds, a rake, clippers (cuttings without harvesting), a trowel, a seed analyzer, a journal, a magnifying glass that explains what a plant lacks, irrigation (tanks, channels, sprinklers), greenhouses and decorative grates.[^jar]
- Everything is data in datapack registries: `data/<ns>/agricraft/plants/`, `soils/`, `fertilizers/`, `mutations/` and `weeds/`. Built in: 18 resource crops (`agricraft:ferranium` and the rest, growing iron, gold, diamond and other nuggets), 32 vanilla crops, 10 soils, one fertilizer (bone meal) and one weed. Bundled data and resource packs cover Biomes O' Plenty, Farmer's Delight and four mods not in the pack.[^jar]

# Role in the pack

Added by the author on 2026-11-17 for cultivation that feeds processes, not for the stat grind. Chosen uses: ore-rooted crops (phytomining), manufactured soils, fertilizer-locked crops, the plant modifiers and fluid-logged crops. Each was checked in the installed jar and its source; nothing is built and nothing has been tested in game.

## Ore-rooted crops

- A plant's `requirement.block_conditions` test the block **two below the crop**, the one under the soil, by block or tag and optional states (`"states": ["level=0"]`).[^src]
- Each condition has a `strength`: a plant whose Strength stat reaches it ignores it. Stats top out at 10, so `11` never yields (the built-in Ferranium uses it).[^jar]
- Only the **first condition the plant can't ignore** is tested: a match means fertile, a miss means infertile (the plant stalls, it doesn't die). A list is therefore a ladder, not "any of": `[{ore, strength 6}, {cheaper stone, strength 11}]` asks for real ore until the plant is bred past Strength 6. Use a tag for "any of".[^src]
- Seasons are ignored without a seasons mod, so the built-in plants that ask for spring still grow.[^src]

## Soils

- A soil names blocks or a tag in `variants`, with `humidity`, `acidity` (seven steps), `nutrients` and a `growth_modifier`. Seeds need a registered soil; crop sticks also stand on any solid top face while `crop_sticks_prevent_trampling` is on (the default), but a plant there reads no soil values and stays infertile.[^src]
- A soil's values belong to its block and never change in place, so making soils means making soil blocks (KubeJS blocks listed as soils). Sprinklers only keep vanilla farmland moist; irrigation tanks take water only.[^src]

## Fertilizers and fertilizer-locked crops

- A fertilizer's JSON: item `variants`, `trigger_mutation`, `trigger_weeds`, `potency` (times applied), `neutral_on` (species it leaves alone), `negative_on` with `reduce_growth` and `kill_plant`, and particles.[^src]
- Applied by right-click, so a **Create deployer** applies it and uses the item up: AgriCraft only skips the off hand, and Create fires NeoForge's right-click event for the deployer.[^src][^create] Dispensers handle only bone meal.
- With `disable_fertilizer_weeds: true` (the default) every dose advances a plant one stage, whatever its growth chance. On cross crop sticks a fertilizer with `trigger_mutation` forces one breeding tick.[^src]
- Limits: a mutation is only two parents, a child and a chance, with no tie to a fertilizer, and random ticks breed too. A broken plant always drops its seed (`CropBlock.getDrops`), and harvesting resets the plant to its `harvest_stage` instead of killing it.[^src]
- The recommended design locks growth, not seeds: `growth_chance: 0` and `growth_bonus: 0` (random ticks never grow it), `harvest_stage: 0` (each harvest costs a dose per stage), `cloneable: false` and `spread_chance: 0`, the plant listed in an override of `minecraft:bone_meal`'s `neutral_on` (or `negative_on`), and a rare mutation as its only source. The alternative, a KubeJS right-click script that swaps a crop's species through AgriCraft's API, would also fire for deployers but is untested and would need an EMI info page.

## Plant modifiers

Listed as `"modifiers": [{"id": "agricraft:<name>", "value": "<id>"}]`; only fungus, summon and tree read `value`. All 11 exist in 4.0.29.[^src][^jar]

| Modifier | What it does |
|---|---|
| `brightness` | Light that rises with growth (about 0 to 16) |
| `redstone` | **Broken:** gives light the same way and never a redstone signal; the class overrides the light method, not `getRedstonePower` (confirmed in the jar's bytecode) |
| `experience` | On harvest, one 4-XP orb plus a 50% roll for another per further point of Gain (Gain minus 1 rolls); any harvester |
| `summon` | On harvest, spawns the `value` entity, only if a player harvests (a deployer counts; Create's moving harvester doesn't) |
| `tree` | Vanilla bone meal (hard-coded) on a mature crop grows the `value` sapling's tree in its place, or puts the crop back if it can't |
| `fungus` | The same for a huge fungus; vanilla wants the fungus's own nylium below, so the soil must match (crimson nylium for crimson fungus, warped for warped) |
| `burn` | Sets touching entities alight for as many seconds as the average stat |
| `bushy` | Slows touching entities |
| `poison` | Poison for 1 s per point of average stat; sneaking players are exempt |
| `wither` | Wither for 0.5 s per point of average stat |
| `thorns` | Cactus damage of growth progress (0 to 1) times average stat; also destroys dropped items older than 5 seconds |

## Fluid-logged crops

- Up to 4.0.29 the crop block had two hard-coded fluid states, `waterlogged` and `agricraft_lavalogged`, and refused other fluids; wooden sticks burn in lava. A plant's `fluid_condition` reads the world's fluid at the crop and accepts any fluid ID or tag, so only the block stood in the way.[^src]
- **4.0.30 lifts that** (the option the author asked the developer for on 2026-11-17): fluid IDs listed in `core.fluidloggable_fluids` can fill crop sticks. A bucket of a listed fluid poured into crop sticks submerges them, and the plant's `fluid_condition` then requires it. The list is read at game start, so a change needs a restart, and a client whose list differs from the server's is disconnected with a message naming both lists. Each listed fluid adds 816 crop block states, so the list should stay short; removing a fluid later leaves the crops that held it dry.[^cl4030]
- Also in 4.0.30: a plant that requires a fluid burns in lava; a bucket poured into crop sticks that already hold a fluid, or that can't hold that fluid, pours next to them; a Create open-ended pipe drains crop sticks holding lava or a listed fluid.[^cl4030]
- The list is still empty in the pack: the quicksilver crop that motivated the request (`faetouched:quicksilver`, a fluid ID in `reference/dumps/fluid.txt`) isn't listed yet, and the earlier block-ladder workaround (quicksilver with `level=0` under the soil) is no longer needed.
- Neither fluidlogging mod for 1.21.1 reaches the crop: NNP Fluidlogging patches vanilla's `SimpleWaterloggedBlock`, which the crop doesn't implement, and Fluidloggable's tag route meets AgriCraft's own placement code. Fluidlogged-Refilled adds a map to chunk sections, which risks the pack's C2ME, ScalableLux and Sodium; NNP Fluidlogging keeps its fluids in a NeoForge chunk attachment instead, and its risk is about 30 mixins, four of them into Sodium (corrected 2026-11-27 from the block-logging plan's survey, [Gas logging and a gas mod](/gameplay/suite-roadmap/effluvia.md)).[^fl]
- **The pack's route** (the author's call, 2026-11-27): liquid crops use the loggable-fluid list (standard fluidlogging, with real liquids such as quicksilver); the [gases](/gameplay/gases/index.md) don't go in it and act on a crop from under the soil instead, as an invisible effect (a gas cloud two blocks below the crop is what `block_conditions` reads). A gas fluid could be listed, but it has no bucket, a logged gas fluid likely flows as air into the cloud cells beside it (untested), and an ordinary plant in a fluid it doesn't require shrinks back stage by stage. A mod can also add its own growth condition, since `AgriGrowthConditionRegistry.getInstance().add` is public and `CropBlockEntity.getFertilityResponse` checks every registered condition (source at tag 4.0.30).

# Dependencies

- **Requires:** [Resourceful Config](/archive/mods-legacy/resourcefulconfig.md).[^meta]
- **Optional / integrates with:** [Create](/mods/create.md), [EMI](/mods/emi.md), [JEI](/archive/mods-legacy/jei.md), [Jade](/mods/jade.md), [Farmer's Delight](/mods/farmersdelight.md), [Biomes O' Plenty](/mods/biomesoplenty.md).[^meta][^jar]
- **Required by:** [AgriCraft Create Compat](/archive/mods-legacy/agcraftcompat.md).[^meta]

# Config

`minecraft/config/agricraft.jsonc`.[^meta] Defaults worth deciding (the author's call):

- `override_vanilla_farming: true` turns vanilla seeds into AgriCraft seeds when planted, which reaches the builder track. Suggested: `false`.
- `load_default_plants: true` loads the resource crops, which grow metals and gems outside the pack's progression. Suggested: `false`, then define the pack's own plants.
- `disable_fertilizer_weeds: true` and `allow_fertilizer_mutation: true` are what the fertilizer design above needs; `create_harvester_reverts_growth: true` sets back crops a harvester passes before they're ripe.
- `fluidloggable_fluids: []` (added by 4.0.30, empty): the extra fluids crop sticks can hold (see "Fluid-logged crops"). Server and clients must match.[^cl4030]

# Integration points

- [Create](/mods/create.md): a mixin on the harvester's `visitNewPosition` harvests crops with AgriCraft's rules, and a second patch lets contraptions pass crop sticks. The first is the code of [AgriCraft Create Compat](/archive/mods-legacy/agcraftcompat.md), built in (its source credits Kuki2008).[^src]
- [EMI](/mods/emi.md) and [JEI](/archive/mods-legacy/jei.md): mutation and growth-requirement pages; [Jade](/mods/jade.md): a plugin.[^jar]
- [Farmer's Delight](/mods/farmersdelight.md) and [Biomes O' Plenty](/mods/biomesoplenty.md): bundled packs that make their crops AgriCraft plants.[^jar]
- [Dynamic Trees](/mods/dynamictrees.md) logs "Found Tree Pack for mod agricraft" at startup, as it does for many mods.

# Test pack

`test`: adds blocks and items.

Prism's metadata marks the jar `side = 'server'` while CurseForge lists it for client and server: a metadata error with no effect (Prism's CurseForge sides are wrong for FTB Quests and Twilight Forest too). The mod adds blocks and items, so it needs both sides; a single-player client runs both, and the tester pack ships every mod as `both` ([decision 0014](/decisions/0014-tester-pack-on-packwiz.md)).

# Open questions

- Does `kubejs/data/faetouched/agricraft/...` load AgriCraft's registries? Likely (the pack's biome modifiers are datapack registries loaded that way), unconfirmed.
- Does the `tree` modifier grow on farmland, and how does it behave with [Dynamic Trees](/mods/dynamictrees.md)?
- A mutation's child is planted whether or not it can grow there; does an infertile child just stall, and which responses kill it?
- The fork is about four months old and releases often (8 in the month to 2026-11-17): pin and test each update.
- Can the pack's [gases](/gameplay/gases/index.md) use the loggable-fluids list, or must a gas be a fluid inside the crop sticks? Answered 2026-11-27: gases stay out of the list and act from under the soil ([Gas logging and a gas mod](/gameplay/suite-roadmap/effluvia.md)).

[^jar]: The installed jar, read 2026-11-17.
[^src]: The source at tag 4.0.29: `CropBlock`, `CropBlockEntity`, `AgriFertilizer`, `AgriCrossBreedEngine`, `AgriGrowthConditionRegistry`, `AgriPlant`, `MinecraftPlantModifiers`, `SimpleFluidloggedBlock`, `CoreConfig`, `HarvesterMovementBehaviourMixin`, `IrrigationTankFluidHandler`.
[^create]: `DeployerHandler` in Create 6.0.10 calls `CommonHooks.onRightClickBlock`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and compat.
[^fl]: NNP Fluidlogging's `FFluidlogging_SimpleWaterloggedBlock` and `FFluidlogging_LevelChunk`; Fluidloggable's tree and its NeoForge `BucketItemMixin`.
[^cl4030]: AgriCraft Re-Reloaded 1.21.1-4.0.30 changelog on CurseForge (file 9796674, 2026-11-24), read 2026-11-26; the empty `fluidloggable_fluids` entry in `minecraft/config/agricraft.jsonc` after the first launch on 4.0.30.
