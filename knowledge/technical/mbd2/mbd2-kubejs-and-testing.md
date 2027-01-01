---
title: MBD2 KubeJS & Testing
summary: Multiblocked2 KubeJS builders, MBDMachineEvents, setCanceled(true) cancellation rule, traits, recipe schemas, creative tabs, reloading, and save safety.
kind: reference
status: active
updated: 2027-01-01
relates_to:
  - knowledge/technical/mbd2/mbd2-machine-design.md
  - knowledge/technical/mbd2/mbd2-file-format.md
  - knowledge/technical/mbd2/mbd2-kinetic.md
---

# MBD2 KubeJS & Testing

Scripting bindings, reload rules, EMI registration, and world-save constraints for Multiblocked2 (`21.1.3`), verified from source (`integration/kubejs/`) and live testing of `faetouched:gas_vent` (2026-11-22).

## Machine Definition Sources

- **Generated NBT files (pack default):** `.sm`, `.mb` and `.cm` files under `minecraft/ldlib2/assets/mbd2/` generated from git-tracked JSON specs via `tools/mbd2-gen.js` ([how to write a spec](../../../mbd2/README.md), [MBD2 File Format & Generator](mbd2-file-format.md)). The generator has no recipe-type (`.rt`) kind: define recipe types with the startup builder below. Kinetic machines live in `minecraft/ldlib2/assets/mbd2/create_machine/` (tracked via `.gitignore` allow-list; e.g., `gas_vent.cm`).
- **KubeJS startup builders:** `MBDRegistryEvents.machine(e => e.create(type, id) ...)` supports `single` and `multiblock`, and `MBDRegistryEvents.recipeType(...)` defines recipe types. **The `kinetic` builder is commented out in MBD2 `21.1.3` (`CommonProxy.java:151-153`)**, so Create kinetic machines must come from `.cm` files. Script-registered machines are skipped by `/mbd2 reload_machine_projects`.

## KubeJS Machine Events (`MBDMachineEvents`)

### Server-Script Events
Keyed by machine definition ID (`MBDMachineEvents.onTick('faetouched:<id>', e => ...)`), firing for single, multiblock, and kinetic machines alike:
- **Recipe lifecycle:** `onBeforeRecipeWorking`, `onRecipeWorking`, `onRecipeWaiting`, `onAfterRecipeWorking`, `onConsumeInputsAfterWorking`, `onRecipeFinish`, `onBeforeRecipeModify`, `onAfterRecipeModify`, `onRecipeStatusChanged`, `onFuelRecipeModify`, `onFuelBurningFinish`.
- **Machine & structure lifecycle:** `onStateChanged`, `onStructureFormed`, `onStructureInvalid`, `onTick`, `onNeighborChanged`, `onPlaced`, `onRemoved`, `onLoad`, `onDrops`, `onUseWithoutItem`, `onUseCatalyst`, `onOpenUI`, `onUI`.
- **Recipe-type server event:** `MBDRecipeTypeEvents.onTransferProxyRecipe`.

### Client-Script Events
`MBDMachineEvents.onClientTick`, `onCustomDataUpdate`, `onCustomKeyframe` (GeckoLib), `MBDRecipeTypeEvents.onRecipeUI`, and `MBDClientEvents.registerCustomRenderers`.

### Critical Traps
- **A modified recipe is used again for the next run** while its inputs still match, so a script that stamps one batch's values in `onBeforeRecipeModify` puts them on the next batch too. Set `alwaysModifyRecipe` in the machine's `recipeLogicSettings`, or stamp the output when the run finishes. MBD2 does not tell a script which units it drained. (Read in the source.)

1. **Cancellation requires `e.event.setCanceled(true)`:** MBD2 registers its KubeJS handlers **without** `.hasResult()`. Calling `e.cancel()` throws an ignored KubeJS error (`"Event returned result when it's not cancellable"`), and returning `false` is discarded. For cancellable NeoForge events (`onBeforeRecipeWorking`, `onRecipeWorking`, `onBefore/AfterRecipeModify`, `onFuelRecipeModify`, `onStateChanged`, `onTick`, `onOpenUI`, `onUseCatalyst`, `onCustomDataUpdate`), call `e.event.setCanceled(true)` directly. Note that cancelling `onTick` skips MBD2's own recipe logic and trait auto-IO.
2. **Physical-side posting:** `postKubeJSEvent` dispatches to server scripts whenever `LDLib2.isClient()`, so events MBD2 also raises on the client thread (`onUseWithoutItem`) hit server scripts in singleplayer but never on a dedicated-server client. Put game logic only in server-side events (`onTick`, `onLoad`, `onOpenUI` with `ServerPlayer`, recipe events) and guard shared hooks with `machine.getLevel().isClientSide()`. There is no MBD2 KubeJS event for using an item on a machine.
3. **Machine & trait handles:** `e.event.machine` (`IMachine`) exposes `getHolder()` (block entity), `getLevel()`, `getPos()`, `getBlockState()`, `getFrontFacing()` (`Optional`, empty for `rotationState: NONE`), `getTraitByName(name)`, `getOffsetTimer()`, and `setMachineState(name)`. A fluid tank trait exposes public `storages` (`FluidStorage[]`: `getFluid()`, `fill`, `drain`, `setFluid`).
4. **Custom data sync:** `machine.getCustomData()` / `setCustomData(tag)` persists a `CompoundTag` on the block entity, syncs to clients (triggering `onCustomDataUpdate`), and feeds the `machineData` recipe condition. Build a fresh tag and pass it to `setCustomData(tag)` rather than mutating in place.

## Writing MBD2 Recipes From KubeJS

Each registered recipe type gets a zero-argument fluent KubeJS schema under its ID (`MBDKubeJSPlugin`). A type is registered in a startup script (`MBDRegistryEvents.recipeType`, as `suite_test.js` does) or by an `.rt` file. In a startup script:
```js
MBDRegistryEvents.recipeType(e => { e.createRecipeType('faetouched:<path>') })
```
The form that runs in `test_world/h12_recipes.js`:
```js
event.recipes.<namespace>.<path>()
  .id('faetouched:<recipe_id>')
  .duration(10)
  .inputItems(ingredient)
  .outputItems('minecraft:iron_ingot')
```
Supported chain methods include `.duration`, `.priority`, `.inputItems`, `.outputItems`, `.inputFluids`, `.outputFluids`, `.inputStress`, `.inputRPM`, `.perTick`, `.chance`, and conditions such as `.rotationCondition(minRPM, maxRPM, minStress, maxStress)`. To let a recipe run only at night, or beside a certain block, add [Heddle's rule](../../../suite/heddle/docs/rules-in-machine-recipes.md#a-machine-recipe-that-asks-a-rule-0360).

## Names, Creative Tabs & EMI

- **Localization:** Machine definitions have no name field. Blocks and items use vanilla key `block.<namespace>.<path>` (e.g., `block.faetouched.gas_vent`) from `minecraft/kubejs/assets/faetouched/lang/en_us.json`.
- **Creative tab:** `itemProperties.creativeTab` places the machine into any registered tab ID (default `minecraft:redstone_blocks`).
- **EMI visibility:** `MBDEMIPlugin` adds only recipe/multiblock categories; machine items appear in EMI via their creative tab (`index-source: creative;` in `minecraft/config/emi.css`).
- **A script's recipe type has no page:** `createRecipeType(id)` leaves its `uiTemplate` empty, so MBD2 draws a page without slots and EMI finds no way from an item to it (seen in a client, 2026-12-30). Give it one with `setUiTemplate` on the client in `StartupEvents.postInit`, with item slots named `@item_import_0` and `@item_export_0` (`faetouched_textile_machines.js`). Its title is `recipe_type.<namespace>.<path>`. An element named `@condition` lists the recipe's conditions when it is pointed at, and hides itself where there are none; `textilePage` has none, so a page drawn with it shows no condition (read in the source).
- **LDLib2 hides calls from scripts** with `@HideFromJS` (`flexDirection`, one-argument `setText`), and Rhino then says "Cannot find function". `javap` lists them all the same: read the annotation with `javap -v` or in the source. Open are `setFlexDirection('ROW')` and `setText('', false)`. An error in `postInit` stops the rest of that handler, so catch it.

## Reloading & World-Save Safety

| Change | Required Reload |
|---|---|
| New, removed, or renamed machine file, or changed `id` | **Full game restart** (registries freeze after mod construction) |
| `blockProperties` (incl. `rotationState`), `maxStackSize`, `rarity` | **Full game restart** (baked into block/item instances) |
| States, renderers, traits, recipe logic, `kineticMachineSettings`, tooltips | `/mbd2 reload_machine_projects` (**singleplayer only**, perm level 2; skips KubeJS-registered machines; placed machines refresh live values like tank capacity/filters, but get an added or removed trait only once they are placed again or their chunk is loaded again) |
| New model ID or edited block model JSON | **Full game restart** (`F3+T` hangs this pack with a world open: [dev loop](../../guides/testing/dev-loop-and-author-checks.md)) |

### World-Save Hazards
Block entities save under `managed` using `<field>` (`customName`, `customData`, `machineState`, `runtimeValues`, `recipeLogic`) and `trait.<name>.<field>` (e.g., `trait.gas.storages`):
- **Never delete or rename a live `id`:** Placed blocks and inventory items vanish like removed mod content. Keep retired machine definitions registered if existing worlds hold them.
- **Never rename a trait `name`:** Saved tank/inventory contents become orphaned and reset to empty (trait ordering/priority does not affect save keys).
- **Shrinking tank capacity is safe** (excess fluid spills on load); changing `tankSize` on existing saves is untested.
- **Changing `rotationState`** changes blockstate properties so existing blocks fall back to default state properties.

## Open Questions

- Whether a type from an `.rt` file behaves as one registered by script (no `.rt` file is in the pack).

## Sources

- Multiblocked2 `21.1.3` source (`integration/kubejs/`, `common/machine/MBDMachine.java`, `common/ServerCommands.java`, `integration/emi/MBDEMIPlugin.java`).
- Archived v1 monoliths: [archive/v1-snapshots/apis/mbd2-machines.md](../../archive/v1-snapshots/apis/mbd2-machines.md), [archive/v1-snapshots/apis/mbd2-file-format.md](../../archive/v1-snapshots/apis/mbd2-file-format.md).
