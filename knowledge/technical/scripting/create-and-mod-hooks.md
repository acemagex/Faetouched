---
title: Create & Mod Scripting Hooks
summary: KubeJS Create, Diesel Generators, Create Heat JS functional heat API, MBD2 hook summary, Amendments/PonderJS/AgriCraft/Fan APIs, and world-interaction summary.
kind: reference
status: active
updated: 2026-12-30
relates_to:
  - knowledge/technical/scripting/kubejs-events-and-recipes.md
  - knowledge/technical/scripting/recipe-types.md
  - knowledge/technical/mbd2/index.md
---

# Create & Mod Scripting Hooks

Scripting hooks exposed by Create addons and other installed pack mods (`kubejs_create` `2101.3.1-build.18`, `dg_js` `1.21.1-1.2.8`, `create_heat_js` `1.21.1-0.0.6`, `create` `6.0.10`, `mbd2` `21.1.3`, `amendments` `1.21-2.3.6`, `ponderjs` `1.21.1-2.4.0`, `agricraft` `4.0.31`).

## KubeJS Create (`CreateEvents`)

| Hook | Purpose |
|---|---|
| `spoutHandler` | Spout over a matching **in-world block** calls `fillBlock(block, fluid, simulate)` — returns fluid consumed and can convert blocks or spawn entities. |
| `pipeFluidEffect` | Open pipe end calls `apply(level, box, fluid)` on the area ahead of it. |
| `boilerHeatHandler` | Script-defined steam boiler heat contribution for a block. |
| Recipe schema helpers | `heated()`, `superheated()`, `keepHeldItem()`, sequenced assembly `loops` (default `5`). |
| Startup item builders | Sequenced-assembly transitional items and sandpaper. |

Create has **no** script event fired when a Create machine processes a recipe.

### Create Data Options & Non-Hooks
- `keep_held_item` on deploying and item application preserves the held item without consuming it.
- Sequenced assembly supports `loops`, `heat_requirement` (`none`, `heated`, `superheated`, plus Create Heat JS named levels), and chance outputs (`ProcessingOutput` codec: `id`, `count`, `components`, `chance`).
- **Fan processing types have no data route:** Blasting, haunting, smoking, and splashing come from `AllFanProcessingTypes`, a registry. No KubeJS builder was found; KubeJS' general `createCustom` is untested.
- **Not a hook — `create:conversion`:** The recipe viewer's "mystery conversion" page reads a hardcoded static list (`MysteriousItemConversionCategory.RECIPES`), never datapack or KubeJS recipes. Document scripted conversions with `RecipeViewerEvents.addInformation` or EMI `emi:world_interaction` instead.
- **Reading Encased Fans & Nozzles from script:** `EncasedFanBlockEntity` exposes public `airCurrent` (`direction`, `pushing`, `maxDistance` truncated by first solid collision), `getSpeed()` (signed RPM), and `getMaxDistance()` (`3`–`20` blocks in pack config); a nozzle's range field is private. The gas engine reads these directly ([Gases](../../gameplay/gases/index.md)).

## KubeJS Diesel Generators (`CDGKJSEvents`)

- `fuelTypes` registers engine fuels and `oilAmount` controls oil per chunk (`fuel_type` full signature unread).
- A `heat_level` schema helper lets Diesel Generators' basin, bulk fermenting, and distillation recipes require a Create Heat JS heat level.
- **Result-rewriting trap (`modifyResult`):** `dg_js`'s `modifyResult` (`setResult`, `transfer*`, `copy*`) hooks `ProcessingRecipe.assemble`, which Create's processing machines (mixer, press, deployer, fans, saw, crusher, millstone, spout, drain, sequenced assembly) **never call** — they emit outputs via `rollResults`. Fixed component patches work directly in `ProcessingOutput`; inputs-to-output dynamic data must run in a KubeJS crafting/smithing step, a deployer right-click script, or an MBD2 machine ([MBD2 KubeJS & Testing](../mbd2/mbd2-kubejs-and-testing.md)).

## Create Heat JS (`CreateHeatJS`)

Meant for staged heat tiers ([Materials](../../gameplay/materials/index.md)) and conditional basin environments; read from `create_heat_js-1.21.1-0.0.6.jar` (untested in game).

- **Startup event:** `CreateHeatJS.registerHeatEvent(event => ...)` (`EventGroup.startup`) provides `registerHeat(name, builder => ...)` and `modifyHeat(name, heat => ...)`.
- **Builder methods:** `color`, `catalyst`, `heatSourceSlotItem`, `addHeatSource`, `addBlockHeatSource`, `addBlockStateHeatSource`, `addBlockTagHeatSource`, `addFluidHeatSource`, `addFluidTagHeatSource`, `addFunctionalHeatSource(BiPredicate<Level, BlockPos>)`, `addHeatSourceIf(predicate, sourceId)`, `satisfies`, `satisfiesIf(level, predicate)`, `build`.
- **Recipe helper:** `.heatLevel('name')` on Create processing recipes (case-normalized to upper case; unknown names throw `IllegalArgumentException`).
- **Functional heat traps:**
  - The predicate receives the block position **directly under the basin**, and **only when that block is not air** (scripts may still inspect neighbors, sky, light, weather, or time from there).
  - **Blaze burner override:** When any registered heat source matches and none of its levels satisfies the recipe, Create Heat JS fails the recipe **without** falling back to Create's built-in blaze burner check. Always constrain predicates to the block under the basin (or declare `satisfies` for stock levels) so global predicates like "it is raining" do not break standard heated basin recipes.
  - `satisfiesIf(level, predicate)` sees only the recipe's ID and type, not inputs or world state.
  - Levels satisfy only levels they explicitly list, allowing exact-tier gating.

## Multiblocked2 Hook Summary

Factory multiblocks run on Multiblocked2 (`21.1.3`, [ADR 0013](../../decisions/0013-factories-use-mbd2.md)). See [MBD2 Reference](../mbd2/index.md) for full details.

- **Machine events (`MBDMachineEvents.<event>(id, e => ...)`):** Lifecycle hooks covering recipe work/wait/consume/finish, before/after recipe modify, state/status change, structure form/break, tick, neighbor change, placement, removal, drops, and right-click use.
- **Built-in modifiers & conditions:** Recipe modifiers scale duration, amounts, and parallelism (including `block` count conditions for filler tiers). Built-in conditions cover biome, dimension, time, rain, thunder, height, light, redstone, structure block counts, machine data, and Create rotation.
- **Data components on item outputs:** A script can write them on a run's outputs ([what is tested](../mbd2/mbd2-machine-design.md)); dynamic input-derived transforms use `onAfterRecipeModify` or `onRecipeFinish`.
- **Scripted behaviors (not built in):** Block-building/demolition actions, XP/loot-table/command outputs, and chunkload/potion-effect requirements are implemented via machine event scripts (MBD2's node graphs live in its editor, which this pack doesn't use).

## Other Installed Hooks

- **Amendments cauldron crafting (data only):** `input_fluid`, `input_items`, `output_fluid`, `output_item`, `fluid_amount_difference`, and `require_boiling`.
- **PonderJS (`Ponder.registry`):** Interactive multi-block tutorial scenes with text and controls.
- **AgriCraft (`AgriApi`):** Static Java API (`soils`, `crops`, `harvest`, `mutations`) with no KubeJS plugin; `kubejs.classfilter.txt` permits `com.agricraft`, so `Java.loadClass('com.agricraft.agricraft.api.AgriApi')` loads (script usability untested).

## World Interactions at a Glance

Processing techniques ([Processing](../../gameplay/processing/index.md)) can affect the world via: Spout `spoutHandler`, open-pipe `pipeFluidEffect`, `BlockEvents.randomTick` (with `BlockEvents.modification`), scripted block entities, MBD2 machine events, `BlockEvents.stoppedFalling`, `LevelEvents.afterExplosion`, `BlockEvents.drops`, `BlockEvents.rightClicked`, and `EntityEvents.death`/`drops`.

## Open Questions

- Verify in game: Create Heat JS blaze-burner override, `CreateHeatJS` builder argument types, and which `processing.json` schema wins at load: `kubejs_create`, `create_heat_js` and `dg_js` all ship that one file. Only the last two know `heatLevel`, each in its own way.
- Verify whether `AgriApi` methods work cleanly from KubeJS scripts.
- Confirm whether registering an open-pipe handler directly on Create (bypassing `CreateEvents.pipeFluidEffect`) crashes dedicated servers (the pack uses the wrapper).

## Sources

- Installed jars (`kubejs-create-neoforge-2101.3.1-build.18.jar`, `dg_js-1.21.1-1.2.8.jar`, `create_heat_js-1.21.1-0.0.6.jar`, `create-1.21.1-6.0.10.jar`, `Multiblocked2-1.21-1.21.1-21.1.3-all.jar`, `amendments`, `ponderjs`, `agricraft`), read 2026-10-28 to 2026-11-20; `reference/research/2026-11-18-hook-checks.md`.
- Archived v1 sources: [archive/v1-snapshots/apis/kubejs-hooks.md](../../archive/v1-snapshots/apis/kubejs-hooks.md), [archive/v1-snapshots/apis/create-heat-js.md](../../archive/v1-snapshots/apis/create-heat-js.md).
