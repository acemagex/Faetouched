# Spike tier B: the APIs, read from the installed jars (2026-12-01)

Research for `knowledge/proposals/systems-suite-spike.md`, "Tier B". Read-only; nothing was run in game. Installed: KubeJS 2101.7.2-build.381, Create 6.0.10, Multiblocked2 21.1.3, FTB XMod Compat 21.1.14, FTB Quests 2101.1.39, FTB Library 2101.1.40, NeoForge 21.1.265.

**Summary (five lines).**
1. Possible from scripts as planned: B2 and B7 (stamp the output after the run in `onRecipeFinish`, read tanks through `storages[0]`), B3 (a startup block with `hardness(-1)`), B5 (a batch timing command on the headless server), B8 (a `FluidStack` with `setCustomData`, filled through `Capabilities$FluidHandler.BLOCK`), and the gate (a file in `minecraft/local/`, read with `JsonIO`).
2. Possible but with a change: B1 (`.modifyResult` plus `ServerEvents.modifyRecipeResult` works for hand and, by the code, for Create's mechanical crafter, but only for KubeJS shaped or shapeless recipes); B6 (the machine refuses a run whose output cannot merge, at its start, so "uses no input" holds; the recipe type must come from a startup script because the generator has no `.rt` writer).
3. Not possible as planned: B4's quest filter. `CustomFilterItemKubeEvent` is a client event that adds display stacks, no filter mod is installed, and FTB Quests' item task can only match data by equality; use a server `FTBQuestsEvents.customTask` that counts stacks with `custom_data` at least N.
4. B4's market half works with a command reading `LevelBlock.getInventory(...).getAllItems()`; avoid `getStackInSlot` and `setStackInSlot` (a Rhino twin-method risk the pack already met), which also touches the section 3 sketch.
5. Nothing was run; every call was read from jars, source or bytecode, and each section ends with what is not confirmed.


# 1. A gate: do nothing unless a local file exists

**Use a file under `minecraft/local/`, not `kubejs/config/`.** `.gitignore` re-includes `/minecraft/kubejs/` (line 17) and ignores only `kubejs/config/web_server.json` there (line 43); `git ls-files minecraft/kubejs/config` lists `client.json` and `common.json`, and `git check-ignore -v minecraft/kubejs/config/spike.json` prints nothing (not ignored: it would show up as untracked and count in the commit gate). `git check-ignore -v minecraft/local/spike.json` answers `.gitignore:14:/minecraft/*`, so any file directly in `minecraft/local/` (next to `visualizer/`, `cave-tests/`) is already git-ignored with no `.gitignore` edit.

## How a script tests for the file

- `JsonIO` (`dev.latvian.mods.kubejs.util.JsonIO`) is a global in every script type; the pack already uses `JsonIO.write` and `JsonIO.readString` in server scripts (`minecraft/kubejs/server_scripts/zz_biome_shots.js:102`, `BS_FILE = 'local/visualizer/biome-shots.json'`, line 23).
- Its static methods: `readJson(Path)` returns the parsed `JsonElement`, or `null` when the file does not exist or is not a regular file (bytecode: `Files.notExists || !Files.isRegularFile` then `aconst_null`); `readString(Path)` is `toString(readJson(path))`, and `Gson.toJson(null)` gives the text `"null"`, so a missing file reads as the string `null` (the pack's own comment says the same); `read(Context, Path)` returns a `Map` from `optionalMapOf(readJson(path))`; `write(Path, JsonElement)` creates parent folders and deletes the file when given null.
- **Path rules.** A string argument is converted by `MiscWrappers.wrapPath`: an empty or null string gives null; otherwise `KubeJSPaths.GAMEDIR.resolve(string)` where `GAMEDIR` is the game folder (`minecraft/` here, from `FMLPaths.GAMEDIR`), then `KubeJSPaths.verifyFilePath`, which throws "You can't access files outside Minecraft directory!" for anything that escapes it. So `'local/spike.json'` means `minecraft/local/spike.json`. `KubeJSPaths.CONFIG` (`minecraft/kubejs/config`) and `KubeJSPaths.LOCAL` (`minecraft/local/kubejs`) also exist as Path constants.
- `java.nio.file.Files` is **not** usable: `kubejs.classfilter.txt` denies `java.nio` (except `ByteOrder`) and `java.io` (except `Closeable`, `Serializable`), and all of `java.lang` except the wrappers, `String`, `Object`, `Runnable` and a few more. Use `JsonIO`.
- Invalid JSON in the file makes `readJson` throw (Gson parse error), so wrap the read in `try`.

```js
// top of each spike script (startup and server): the gate
var SPIKE_ON = (function () {
  try {
    var t = String(JsonIO.readString('local/spike.json'))
    return t != 'null' && t.length > 0     // missing file reads as the text "null"
  } catch (e) { return false }              // unreadable or invalid JSON: stay off
})()

if (SPIKE_ON) {
  console.info('[spike] gate file found')
  StartupEvents.registry('block', event => { /* ... registers only when the gate is open */ })
}
```
Put `{"on": true}` in `minecraft/local/spike.json`. A startup script reads the gate once, when the game launches, so create the file before launching; server scripts read it again on every `/reload` (and each world load).

## Does an early return register nothing?

- **Write the gate as an `if (SPIKE_ON) { ... }` wrapping every registration, not as a top-level `return`.** `ScriptFile` runs a script through `Context.evaluateString` (a plain script, not a function body); whether this Rhino fork accepts a top-level `return` was not tested, and the pack has no top-level `return` in any script (all `return`s are inside functions). Registration happens only when `StartupEvents.registry(...)` is called, so with the gate shut and the call inside the `if`, nothing is registered: no block, no item, no recipe, no command.
- With the gate shut a startup script leaves no block ID behind, so a world saved with the gate open and loaded with it shut has a missing-block entry for the test block (vanilla turns unknown blocks to air with a log line, and an unknown item to nothing). Delete the test world, or accept the warning.
- Startup-only extra: `KubeJSPaths.LOCAL_STARTUP_SCRIPTS` (`minecraft/local/kubejs/local_startup_scripts`) and `LOCAL_SERVER_SCRIPTS` (`.../local_server_scripts`) are script folders git-ignored by default-deny. `StartupScriptManager.loadFromDirectory` loads the startup one **only when `FMLLoader.getDist().isDedicatedServer()`**, so it does not run in a single-player client; the server one is loaded by `ServerScriptManager` (not read further). That makes the server one a candidate for ungated, never-committed scripts, but it is not needed.

Confirmed in: `kubejs-neoforge-2101.7.2-build.381.jar`: `dev/latvian/mods/kubejs/util/JsonIO` (bytecode of `readJson`, `readString`, `read`, `write`), `util/JsonUtils.toString`, `KubeJSPaths` (static initialiser), `plugin/builtin/wrapper/MiscWrappers` (`wrapPath`, `wrapFile`, `verifyFilePath`), `StartupScriptManager`, `kubejs.classfilter.txt`, `script/ScriptFile` (`evaluateString`); `.gitignore`; `git ls-files` and `git check-ignore`; pack script `zz_biome_shots.js`.
Not confirmed: a top-level `return` in a KubeJS 7 script (not run); that `JsonIO.readString('local/spike.json')` converts the string argument in a startup script exactly as it does in the server script that the pack uses (same wrapper, but untested in the startup scope); what a world does with the missing test block when the gate is shut.

# 2. B1: a crafting result that depends on the inputs' data

## The API in KubeJS 2101.7.2

Two parts: the recipe is flagged with `.modifyResult('<id>')`, and a targeted server event with the same string computes the result.

- `KubeRecipe.modifyResult(String)` sets `kubejs:modify_result` in the recipe JSON. `ShapedKubeRecipe.getSerializationTypeFunction` (and the shapeless twin) switches a `shaped` recipe to the special `kubejs:shaped` serializer when the JSON has `kubejs:modify_result`, `kubejs:ingredient_actions` or `kubejs:mirror`; the class is `ShapedKubeJSRecipe extends ShapedRecipe implements KubeJSCraftingRecipe`. Plain `minecraft:crafting_shaped` recipes made with `event.recipes.minecraft.crafting_shaped` (`vanillaShaped`) never run it.
- `KubeJSCraftingRecipe.kjs$assemble(CraftingInput, HolderLookup.Provider)`: copies `getResultItem`, and if the modify-result string is non-empty, posts `ServerEvents.MODIFY_RECIPE_RESULT` (script event name **`ServerEvents.modifyRecipeResult`**, a `TargetedEventHandler<String>`, server scripts) targeted at that string, with a `ModifyCraftingItemKubeEvent`, and **returns the event's result value as the recipe's result** (cast to `ItemStack`; the code has no null check, so always return a stack).
- `ModifyCraftingItemKubeEvent` fields: `grid` (`RecipeInput`: use `grid.size()` and `grid.getItem(i)`; for a `CraftingInput` also `width`, `height`), `item` (the result copy, mutable), `index` (0). Its default exit value is `item`, so mutating `event.item` and not returning anything is meant to work; returning the stack explicitly is the safe form.
- Stack data, from `ComponentFunctions` (mixed into `ItemStack`): `stack.getCustomData()` returns a **copy** as a `CompoundTag`, an empty tag when the component is missing (never null); `stack.setCustomData(tag)` writes it, and removes the component when the tag is null or empty. The pack already uses both (`faetouched_gases.js:2498-2514`: `getCustomData`, `putString`, `setCustomData`, `contains`, `getString`). On a `CompoundTag`: `contains`, `getInt`, `putInt`, `getString`, `putString` (Mojang names).

```js
// server_scripts/spike_b1.js
if (SPIKE_ON) {
  ServerEvents.recipes(event => {
    // ingredient: any raw iron whatever its data (an ingredient match ignores components)
    event.shaped(Item.of('minecraft:iron_ingot'), ['RS'], { R: 'minecraft:raw_iron', S: 'minecraft:stick' })
      .id('faetouched:spike_b1')
      .modifyResult('faetouched:spike_b1')
  })

  ServerEvents.modifyRecipeResult('faetouched:spike_b1', event => {
    var out = event.item                       // the result copy
    var grid = event.grid
    for (var i = 0; i < grid.size(); i++) {
      var s = grid.getItem(i)
      if (!s.isEmpty() && String(s.id) == 'minecraft:raw_iron') {
        var d = s.getCustomData()              // a copy; empty tag if no component
        if (d.contains('spike')) {
          var t = out.getCustomData()
          t.putInt('spike', d.getInt('spike')) // copy the mark onto the result
          out.setCustomData(t)
        }
        break
      }
    }
    return out
  })
}
```
(`event.shaped(...)` is the KubeJS 7 name; the same `.modifyResult` exists on `event.shapeless(...)`. The recipe's own ID must be set with `.id` as the pack requires; the string given to `modifyResult` is a free label, not a recipe ID, and reusing the ID string is only a convention.)

Gotchas from the pack's lessons that apply: do not redeclare `let`/`const` in loop bodies (use `var` as above); `ItemStack.id` is a `ResourceLocation`-like, so compare through `String(s.id)`; the callback must not throw (an error inside `assemble` reaches the crafting grid, not just the log).

## The pack's notes against the jar

`knowledge/apis/kubejs-hooks.md` line 88 says `.modifyResult('id')` with `ServerEvents.modifyRecipeResult('id', e => ...)` "sees the grid and returns the result stack (so it can read inputs and write data onto the output)" for KubeJS shaped and shapeless crafting: **confirmed** by the bytecode above. Its line 92, that these functions exist only for crafting-table recipes made with KubeJS, is also right: the on-craft function is on `KubeJSCraftingRecipe`, which only `ShapedKubeJSRecipe` and `ShapelessKubeJSRecipe` implement.

## Does it run when Create's mechanical crafter makes the recipe?

**Yes, by the code path, unless a config is switched off.** Read from `RecipeGridHandler.tryToApplyRecipe(Level, GroupedItems)`:
1. It builds a `MechanicalCraftingInput` (a `CraftingInput`) from the grid.
2. If `AllConfigs.server().recipes.allowRegularCraftingInCrafter` is true, it asks `RecipeManager.getRecipeFor(RecipeType.CRAFTING, input, level)`, keeps it if `isRecipeAllowed(holder, input)` and maps it with lambda `$tryToApplyRecipe$1`, which calls `CraftingRecipe.assemble(input, registryAccess)`. For a `ShapedKubeJSRecipe`, `assemble(CraftingInput, Provider)` calls `kjs$assemble`, which posts the event. If nothing results, it tries `AllRecipeTypes.MECHANICAL_CRAFTING.find(...)` and calls `Recipe.assemble` the same way.
3. `isRecipeAllowed` refuses `FireworkRocketRecipe` above `maxFireworkIngredientsInCrafter` and `AllRecipeTypes.shouldIgnoreInAutomation`, which tests the serializer tag `create:automation_ignore` (its values: `occultism:spirit_trade`, `occultism:ritual`, both optional). `kubejs:shaped` is not in it.
4. The pack's `minecraft/config/create-server.toml:33` has `allowRegularCraftingInCrafter = true`. A world can carry its own copy in `serverconfig/`: not read.

The crafter's grid has to be the recipe's size: Create crops the used region (`GroupedItems.calcStats`), so the test recipe in the grid layout `['RS']` needs two crafters in a row, each holding one item, and a third (or the end of the chain) to output. A mechanical crafter chain is the way to test it; this was not run.

**Does the grid hold the stack with its data?** `MechanicalCraftingInput.of(GroupedItems)` was not read; its items come from the crafters' `ItemStackHandler`s, which keep full stacks. Whether it copies the stacks with components was not checked.

Confirmed in: `kubejs-neoforge-2101.7.2-build.381.jar`: `recipe/special/KubeJSCraftingRecipe` (`kjs$assemble`), `recipe/special/ShapedKubeJSRecipe`, `recipe/ModifyCraftingItemKubeEvent`, `recipe/KubeRecipe` (`modifyResult`), `recipe/schema/minecraft/ShapedKubeRecipe`, `plugin/builtin/event/ServerEvents` (`MODIFY_RECIPE_RESULT`, string `modifyRecipeResult`), `component/ComponentFunctions` (`kjs$getCustomData`, `kjs$setCustomData`). `create-1.21.1-6.0.10.jar`: `content/kinetics/crafter/RecipeGridHandler` (`tryToApplyRecipe` and its three lambdas, `isRecipeAllowed`), `AllRecipeTypes.shouldIgnoreInAutomation`, `infrastructure/config/CRecipes`, `data/create/tags/recipe_serializer/automation_ignore.json`. Pack: `minecraft/config/create-server.toml`, `knowledge/apis/kubejs-hooks.md`.
Not confirmed: nothing run in game; what the handler's return does when it returns undefined (the code casts the result to `ItemStack` with no null check: return the stack); whether the recipe-book or the vanilla crafting table also calls it for the result preview (it should, `assemble` is the same call); `MechanicalCraftingInput.of`'s copying of stacks; the world-level `serverconfig` copy of Create's config; the exact arguments of `ServerEvents.modifyRecipeResult` in the script (the targeted handler takes the string first, as `ServerEvents.command('x', ...)` does; its signature was inferred from `TargetedEventHandler`, not from a call in the pack).

# 3. B2, B6, B7: a Multiblocked2 test machine whose script writes data on each run's output

Source read: `reference/source/multiblocked2` at 972c48a (the installed 21.1.3); the installed jar has the same classes (`RecipeLogic` with `consumeInputsAfterWorking` and `postingAfterWorking`, `ConfigRecipeLogicSettings` with `consumeInputsAfterWorking`, `alwaysSearchRecipe`, `alwaysModifyRecipe`). Paths below are under `src/main/java/com/lowdragmc/mbd2/`.

## (a) The smallest machine and recipe type

**The generator writes the machine but not the recipe type.** `tools/mbd2-gen.js` has kinds `create_machine` (.cm) and `machine` (.sm) only; there is no `.rt` writer. The recipe type is registered from a KubeJS startup script instead: `MBDRegistryEvents.recipeType(event => event.createRecipeType('faetouched:spike_run'))` (`integration/kubejs/events/MBDStartupEvents.java`, `MBDRecipeTypeRegistryEventJS.createRecipeType(ResourceLocation)`; `CommonProxy.registerRecipeType` posts it during `FMLConstructModEvent`, before machines load, and `register(RegisterEvent)` then registers each type as a vanilla recipe type and serializer). A machine whose `recipeType` names an unknown id silently gets `MBDRecipeType.DUMMY` (`ConfigRecipeLogicSettings.getRecipeType` uses `getOrDefault`).

The machine spec, `mbd2/machines/spike_machine.json` (validated with a scratch copy of the generator: the only errors were the three ID checks, because the scratch copy has no `reference/`; add `faetouched:spike_machine` to `reference/dumps/extra-ids.txt` for the real run, as the vent's ID was):
```json
{
  "kind": "machine",
  "name": "spike_machine",
  "definition": {
    "id": "faetouched:spike_machine",
    "blockProperties": { "rotationState": "NON_Y_AXIS" },
    "itemProperties": { "creativeTab": { "_enable": true, "value": "minecraft:redstone_blocks" } },
    "stateMachine": { "root": { "name": "base", "children": [],
      "renderer": { "_enable": true, "value": { "type": "json_model", "data": { "modelLocation": "minecraft:block/furnace" } } } } },
    "machineSettings": { "hasUI": true, "dropMachineItem": true, "traitDefinitions": [
      { "type": "item_slot",  "name": "in_item",   "slotSize": 1, "recipeHandlerIO": "IN",  "guiIO": "BOTH", "capabilityIO": { "internal": "BOTH", "frontIO": "BOTH", "backIO": "BOTH", "leftIO": "BOTH", "rightIO": "BOTH", "topIO": "BOTH", "bottomIO": "BOTH" } },
      { "type": "item_slot",  "name": "out_item",  "slotSize": 1, "recipeHandlerIO": "OUT", "guiIO": "BOTH", "capabilityIO": { "internal": "BOTH", "frontIO": "BOTH", "backIO": "BOTH", "leftIO": "BOTH", "rightIO": "BOTH", "topIO": "BOTH", "bottomIO": "BOTH" } },
      { "type": "fluid_tank", "name": "in_fluid",  "tankSize": 1, "capacity": 4000, "recipeHandlerIO": "IN",  "guiIO": "BOTH", "capabilityIO": { "internal": "BOTH", "frontIO": "BOTH", "backIO": "BOTH", "leftIO": "BOTH", "rightIO": "BOTH", "topIO": "BOTH", "bottomIO": "BOTH" } },
      { "type": "fluid_tank", "name": "out_fluid", "tankSize": 1, "capacity": 4000, "recipeHandlerIO": "OUT", "guiIO": "BOTH", "capabilityIO": { "internal": "BOTH", "frontIO": "BOTH", "backIO": "BOTH", "leftIO": "BOTH", "rightIO": "BOTH", "topIO": "BOTH", "bottomIO": "BOTH" } } ] },
    "recipeLogicSettings": { "_enable": true, "recipeType": "faetouched:spike_run", "alwaysModifyRecipe": true },
    "partSettings": { "_enable": false }
  }
}
```
Notes: (1) `.sm` output goes to `minecraft/ldlib2/assets/mbd2/machine/`, which `.gitignore` ignores (the generator warns), so the generated file stays out of git, which suits a throwaway; the spec itself is tracked until removed. (2) The recipe-logic keys written by the editor (decoded from `minecraft/ldlib2/assets/mbd2/machine/new.sm` with `--decode`) are `_enable`, `name` ("main"), `threads`, `recipeType`, `recipeDampingValue`, `consumeInputsAfterWorking`, `alwaysSearchRecipe`, `alwaysModifyRecipe`, `recipeModifiers`, `additionalRecipeLogics`; missing keys keep their Java defaults. (3) `slotSize 1` means one slot of 64; a marked stack and a plain one do not merge. (4) A machine file loads whether or not the gate is open; only scripts are gated (the recipe type is not registered with the gate shut, the machine then runs the dummy type and does nothing).

The two recipes, `server_scripts` (schema names from `integration/kubejs/MBDKubeJSPlugin.registerRecipeSchemas`, which registers `MBDRecipeSchema.SCHEMA` under each recipe type's ID; so `event.recipes.faetouched.spike_run()` with no arguments, everything chained; exact string forms of the sized ingredients are not tested):
```js
if (SPIKE_ON) {
  ServerEvents.recipes(event => {
    event.recipes.faetouched.spike_run().id('faetouched:spike_run_item').duration(40)
      .inputItems('minecraft:raw_iron').outputItems('minecraft:iron_ingot')
    event.recipes.faetouched.spike_run().id('faetouched:spike_run_fluid').duration(40)
      .inputFluids(Fluid.of('minecraft:water', 100)).outputFluids(Fluid.of('minecraft:water', 100))
  })
}
```
(`MBDRecipeJS.inputItems(SizedIngredient...)`, `outputItems`, `inputFluids(SizedFluidIngredient...)`, `outputFluids`, `duration(int)`; `SizedIngredientWrapper` and `FluidWrapper.wrapSizedIngredient` convert strings and stacks.) A data-pack recipe is the alternative: `MBDRecipeSerializer.CODEC` reads `type`, `duration`, `priority`, `inputs`/`outputs` keyed by capability name (`item`, `fluid`, `forge_energy`, `entity`, `item_durability`: the `super("...")` names in `common/capability/recipe/`), each a list of `{content: <flat sized ingredient>, chance, slotName...}`.

## (b) Which event can change a run's output; the reviewer's claims, one by one

**Event: `MBDMachineEvents.onAfterRecipeModify(id, e => ...)`**, with `onBeforeRecipeModify` before it. `MBDMachine.doModifyRecipe` posts `MachineRecipeModifyEvent.Before`, applies the machine's recipe modifiers and parallel, then posts `.After`, and returns `after.getRecipe()`; the event has a public `recipe` field and a Lombok `setRecipe`, so a script can replace the recipe (`MachineRecipeModifyEvent.java`, `MBDMachine.java:1262-1279`). The recipe it receives is **the recipe manager's shared object** (`RecipeLogic.checkMatchedRecipeAvailable` passes `match.value()`): copy it (`recipe.copy()`; `copyContents` copies the content list and the `SizedIngredient`s) and `setRecipe(copy)`; never edit it in place. Then `modified.matchRecipe(this)` (inputs and, simulated, output room) runs, then `setupRecipe(modified)`.

Confirming each of the reviewer's reads:
1. **"`MBDMachine` posts recipe events on NeoForge's bus": confirmed.** Every one is `NeoForge.EVENT_BUS.post(event.postCustomEvent())` (`MBDMachine.java:1264-1276, 1349-1403`); `postCustomEvent` also forwards to the machine's blueprints and to KubeJS (`MachineEvent.java:21-49`). Handlers are keyed by machine ID (`requiredTarget(EventTargetType.ID)`); the handler names are `onBeforeRecipeWorking`, `onRecipeWorking`, `onRecipeWaiting`, `onAfterRecipeWorking`, `onConsumeInputsAfterWorking`, `onRecipeFinish`, `onBeforeRecipeModify`, `onAfterRecipeModify`, `onRecipeStatusChanged` (`integration/kubejs/events/MBDServerEvents.java`). Cancelling is `e.event.setCanceled(true)` only (existing note).
2. **"`MBDRecipeBuilder.outputItems(ItemStack...)` and `SerializerSizedIngredient.of(ItemStack)` strip components": confirmed.** `MBDRecipeBuilder.java:175` and `:215` map each stack to `SizedIngredient.of(stack.getItem(), stack.getCount())`; `SerializerSizedIngredient.of` does the same (`api/recipe/content/SerializerSizedIngredient.java`). The fluid side too: `SerializerSizedFluidIngredient.of(FluidStack)` and `MBDRecipeBuilder.outputFluids(FluidStack...)` call `SizedFluidIngredient.of(stack)`, which NeoForge 21.1.265 builds as `FluidIngredient.single(stack)` = `single(stack.getFluid())`: the fluid alone (javap of `FluidIngredient.single`, `SizedFluidIngredient.of`). What a KubeJS-written recipe does with a stack carrying data (`SizedIngredientWrapper` turns an `ItemStack` into `Ingredient.of(ItemStack[])`) was not followed through the recipe's JSON round trip: **assume data in a recipe's output is lost, and put it on in the machine event.**
3. **"`alwaysModifyRecipe` defaults to false in `ConfigRecipeLogicSettings`, so a modified recipe is reused between runs": confirmed, with a wider catch.** Default `false` (`ConfigRecipeLogicSettings.java`, and `new.sm` decodes `alwaysModifyRecipe: 0`). `MBDMachine.alwaysTryModifyRecipe()` is true if the machine has any recipe modifier **or** that setting is on (`MBDMachine.java:1315-1318`). It matters only in `RecipeLogic.onRecipeFinish`'s immediate re-run: with it on, the logic maps `lastOriginRecipe` back to the manager's recipe and calls `doModifyRecipe` again (`RecipeLogic.java:878-892`); with it off, `lastRecipe` (modified once) is set up again unchanged. **The catch:** `findAndHandleRecipe`'s first branch (`RecipeLogic.java:643-650`) also sets up a surviving `lastRecipe` again, when it still matches and `recipeDirty` is false, **without any modify event**; `lastRecipe` is cleared only when that match fails (line 652) or on a reset. `recipeDirty` is set only by a blueprint node (`RecipeLogicActionNodes.java:133`). So a hopper that refills the input between two ticks of the same recipe can give a run the previous run's modified output even with `alwaysModifyRecipe` on. The stamp-at-finish method below does not depend on the modified recipe and avoids this.
4. **"`RecipeLogic` consumes inputs before `afterWorking()` when the output has no room": confirmed for one mode only.** Default mode: inputs are taken when the run **starts** (`setupRecipe`: `recipe.handleRecipeIO(IO.IN, this)`, line 745) and `matchRecipe` has already required output room (it checks IN, then OUT simulated: `MBDRecipe.java:215-224`), so a run whose output cannot fit **does not start and uses no input**. If the slot fills after the start, `onRecipeFinish` finds no room and `setWaiting`s every tick (lines 842-857), with the inputs already gone. With `consumeInputsAfterWorking` on, `onRecipeFinish` takes the inputs first when there is no room (`onConsumeInputsAfterWorking` fires) and then waits (lines 843-857). So B6's "uses up no input" holds when the second run is refused at its start, which is the expected case when the slot holds a stack the new output cannot merge with.
5. **Stalls repeat the modify events.** A refused match is kept in `lastFailedMatches` and `retryFailedMatches` re-runs `checkMatchedRecipeAvailable` (so `onBeforeRecipeModify` and `onAfterRecipeModify` again) on each poll, every 5 ticks per machine (`RecipeLogic.java:248-272, 297-311`): a script handler may run many times for one stalled start. Make it idempotent and cheap.

**How a script sees the units actually drained.** There is no event with the drained amount. In default mode the inputs are taken inside `setupRecipe`, after `onBeforeRecipeWorking` (which can cancel, and sees the recipe) and before `setStatus(WORKING)` (which posts `onRecipeStatusChanged`); so snapshot the input slot or tank in `onBeforeRecipeWorking` and compare in `onRecipeStatusChanged` (`newStatus` WORKING) or on the first `onRecipeWorking` tick; or read `recipe.inputs` for the nominal amounts. The drained stack is whichever slot's stack passed `SizedIngredient.test`, in slot order (`ItemSlotCapabilityTrait.java:328-341`), so with several marks in one slot group it is the first match, not the marked one. Deferred mode has `onConsumeInputsAfterWorking`, after the take.

**Recommended way to write data on the output: stamp it after it is inserted** (needs the fewest unverified calls). `onRecipeFinish` is posted after `handleRecipeIO(IO.OUT)` has put the output in the slot or tank (`RecipeLogic.java:873-874`), so the script rewrites what is there. The mark is read from the input in `onBeforeRecipeWorking` and kept per machine until the finish:
```js
// server_scripts/spike_b2.js
if (SPIKE_ON) {
  var SPIKE_ID = 'faetouched:spike_machine'
  var spikeMarks = {}                        // machine position text -> { item, fluid }, lost on /reload: fine for a test
  function spikeKey(m) { return String(m.getPos()) }
  function spikeMarkOf(stack) { var d = stack.getCustomData(); return d.contains('spike') ? d.getInt('spike') : 0 }

  MBDMachineEvents.onBeforeRecipeWorking(SPIKE_ID, e => {      // inputs not taken yet
    var m = e.event.machine
    var inItem = m.getTraitByName('in_item').storage.getStackInSlot(0)
    var inFluid = m.getTraitByName('in_fluid').storages[0].getFluid()
    spikeMarks[spikeKey(m)] = { item: spikeMarkOf(inItem), fluid: spikeMarkOf(inFluid) }
    console.info('[spike] run starts, input marks ' + JSON.stringify(spikeMarks[spikeKey(m)]))
  })

  MBDMachineEvents.onRecipeFinish(SPIKE_ID, e => {            // output already inserted
    var m = e.event.machine
    var mk = spikeMarks[spikeKey(m)]
    if (!mk) return
    var slot = m.getTraitByName('out_item').storage
    var st = slot.getStackInSlot(0)
    if (!st.isEmpty() && mk.item > 0) {
      var c = st.copy(); var t = c.getCustomData(); t.putInt('spike', mk.item); c.setCustomData(t)
      slot.setStackInSlot(0, c)
    }
    var tank = m.getTraitByName('out_fluid').storages[0]
    var fs = tank.getFluid()
    if (!fs.isEmpty() && mk.fluid > 0) {
      var f = fs.copy(); var ft = f.getCustomData(); ft.putInt('spike', mk.fluid); f.setCustomData(ft)
      tank.setFluid(f)
    }
  })
}
```
Caveat: it stamps the whole stack in the slot, so keep the output slot empty before each run (except in B6, where the slot is meant to hold a stack the new output cannot merge with, so the second run is refused). **The production-shaped alternative** is to rewrite the modified recipe's output content in `onAfterRecipeModify`: `var cp = ev.recipe.copy(); var CAP = Java.loadClass('com.lowdragmc.mbd2.common.capability.recipe.ItemRecipeCapability').CAP; ...cp.outputs.put(CAP, list of new Content(new SizedIngredient(DataComponentIngredient.of(false, stackWithData), n), ...))`; `ev.setRecipe(cp)`. Its pieces were read, not run: `net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(boolean, ItemStack)` (takes `stack.getComponents()`, so the full component map including defaults), whose `getItems()` builds `new ItemStack(holder, 1, predicate.asPatch())` (javap), and `ItemSlotCapabilityTrait`'s OUT branch inserts `sizedIngredient.getItems()[0].copyWithCount(n)` (`ItemSlotCapabilityTrait.java:350-366`), so the data would reach the slot; for fluids `DataComponentFluidIngredient.of(boolean, FluidStack)` keeps the stack in its `stacks`, and the fluid trait fills `sizedIngredient.getFluids()[0].copyWithAmount(n)` (`FluidTankCapabilityTrait.java:397-413`). Both `net.neoforged` (except `fml`, `accesstransformer`, `coremod`) and `com.lowdragmc.mbd2` are allowed by the class filter (`kubejs.classfilter.txt`, `MBDKubeJSPlugin.registerClasses`). Overload resolution of `Content`'s constructors and `DataComponentIngredient.of` from Rhino is untested (see the pack's Rhino overload lessons).

## (c) Reading a tank's fluid stack with its components

`m.getTraitByName('in_fluid')` returns the trait (`MBDMachine.java:836`); `.storages` is the public `FluidStorage[]` (`FluidTankCapabilityTrait.java:44`), and `FluidStorage extends FluidTank` (LDLib2 `misc/FluidStorage.java:16`, no `fill` override). `storages[0].getFluid()` returns the live `FluidStack`; do not change it, copy it first. KubeJS's `FluidStackKJS` (mixed into `FluidStack`) extends `MutableDataComponentHolderFunctions` and so has the same component helpers as an item: `fs.getCustomData()` (a copy, empty tag if none), `fs.setCustomData(tag)` (removes the component if the tag is empty), `fs.getComponentString()` (all components as text: the way to report a potion's `potion_contents` or any other data without knowing its key), `fs.id`, `fs.amount`. `Fluid.of(stack, amount, DataComponentMap)` and `Fluid.of(stack, DataComponentMap)` also exist (`FluidWrapper`).

**What the tank does with a second, differently marked fluid:** `FluidTank.fill` returns 0 when the tank holds a fluid and `!FluidStack.isSameFluidSameComponents` (NeoForge 21.1.265 bytecode, `fill`), and nothing in `FluidStorage` or `FluidTankCapabilityTrait`'s fill path was found to change that (the trait filter applies only when `fluidFilterSettings` is enabled). So the second potion is refused; an empty tank takes whichever comes first. Item slots likewise: `ItemStackTransfer extends ItemStackHandler` with no `insertItem` override (LDLib2 `misc/ItemStackTransfer.java`), so only same item with same components merge.

Confirmed in: Multiblocked2 source at 972c48a: `api/recipe/RecipeLogic.java` (`serverTick`, `findAndHandleRecipe`, `checkMatchedRecipeAvailable`, `setupRecipe`, `onRecipeFinish`, `retryFailedMatches`), `api/recipe/MBDRecipe.java` (`matchRecipe`, `copy`), `api/recipe/MBDRecipeBuilder.java`, `common/machine/MBDMachine.java` (`doModifyRecipe`, `alwaysTryModifyRecipe`, event posts), `common/machine/definition/config/event/*`, `ConfigRecipeLogicSettings.java`, `integration/kubejs/**` (`MBDServerEvents`, `MBDStartupEvents`, `MBDRecipeSchema`, `MBDKubeJSPlugin`), `common/CommonProxy.java`, `common/trait/item/ItemSlotCapabilityTrait.java`, `common/trait/fluid/FluidTankCapabilityTrait.java`, `common/blueprint/node/recipe/RecipeLogicActionNodes.java`; installed jar `Multiblocked2-1.21-1.21.1-21.1.3-all.jar` (class and field spot checks); LDLib2 source (`FluidStorage`, `ItemStackTransfer`); NeoForge 21.1.265 `neoforge-21.1.265-universal.jar` by `javap` (`FluidIngredient.single`, `SizedFluidIngredient`, `DataComponentIngredient`, `DataComponentFluidIngredient`, `FluidTank.fill`); KubeJS `FluidStackKJS`, `FluidWrapper`, `SizedIngredientWrapper`; the scratch run of `tools/mbd2-gen.js` on the spec; `knowledge/apis/mbd2-machines.md`, `mbd2-file-format.md`.
Not confirmed: nothing was run in game; the exact accepted string forms for `inputItems`, `inputFluids` in the KubeJS schema; whether `Content` and `DataComponentIngredient` can be built from Rhino as sketched; whether KubeJS-written recipe outputs keep components through their JSON round trip (assumed lost); whether `getTraitByName(...)` hands the script the concrete trait class so that `.storage` and `.storages` resolve (the pack's vent script does this for `storages` at `faetouched_gases.js:2628-2630`); whether the machine UI lets the author put a potion or a marked item into the slots without help (a script `setStackInSlot` or `fill` is the fallback); whether a stamped output slot change marks the logic's search dirty; the install order of the startup `recipeType` event relative to KubeJS's startup script load (MBD2's own docs assume it works).

# 4. B3: a block of hardness -1

**The simplest safe way: register a new test block in a startup script with `hardness(-1)`.** `StartupEvents.registry('block', e => e.create(id) ...)` is what the pack's gas script uses (`minecraft/kubejs/startup_scripts/faetouched_gases.js:641-645`).

```js
// startup_scripts/spike_b3.js
var SPIKE_ON = (function () { try { var t = String(JsonIO.readString('local/spike.json')); return t != 'null' && t.length > 0 } catch (e) { return false } })()
if (SPIKE_ON) {
  StartupEvents.registry('block', event => {
    event.create('faetouched:spike_unbreakable')
      .displayName('Spike test block (hardness -1)')
      .hardness(-1)        // BlockBuilder.hardness(float): the builder field; createProperties calls strength(hardness, resistance)
      .resistance(6)       // see below
  })
}
```
What the jar says (`dev/latvian/mods/kubejs/block/BlockBuilder`): `hardness(float)` stores the field; `createProperties()` calls `KubeJSBlockProperties.strength(hardness, resistance)` (or `strength(hardness)` when resistance is unset), which for -1 gives vanilla's `destroyTime = -1`; **`unbreakable()` is the same plus `resistance` 3.4028235E38** (bytecode: `hardness = -1.0f; resistance = 3.4028235E38f`), so use it only if blast immunity is wanted too. For B3 ("does anything remove a block of hardness -1"), the explosion item of the check needs a normal blast resistance (vanilla bedrock is 3,600,000 and obsidian 1,200), so set `.resistance(6)` as above to test the hardness alone; an explosion that fails to break it then proves nothing about hardness unless the explosion would break stone. The block gets an item by default (`noItem()` exists to drop it); for the author, `/give` or `/setblock faetouched:spike_unbreakable`. KubeJS generates a default model and blockstate pointing at `faetouched:block/spike_unbreakable`: with no texture it draws as the purple-and-black missing texture, fine for a test (the pack's "no uppercase names under `kubejs/assets/`" lesson does not bite).

**The alternative, `BlockEvents.modification`, is a startup event too** (`EventGroup.startup("modification")` in `BlockEvents`), and `BlockModifications.setDestroySpeed(float)` sets `kjs$setDestroySpeed` on every state of the block (bytecode loop over `kjs$getBlockStates()`), so it would change an existing block (a vanilla one, if that is the target) for the whole pack and world. Use it only to make a block from another mod unbreakable; it is not needed here, and a new block is cleaner to remove when the spike ends. Other `BlockModifications` setters present: `setExplosionResistance`, `setRequiresTool`, `setHasCollision`, `setSoundType`, `setLightEmission`, `setNameKey`, friction and speed factors.

Behaviour of -1: vanilla `getDestroyProgress` returns 0 for it, so survival players cannot mine it; creative players still break it instantly. Whether Effortless Building, Sophisticated Building or a Zombie Break & Build zombie respect it is exactly what the check asks and is not read here.

Confirmed in: `kubejs-neoforge-2101.7.2-build.381.jar`: `block/BlockBuilder` (`hardness`, `resistance`, `unbreakable`, `createProperties` bytecode, `noItem`), `block/BlockModificationKubeEvent$BlockModifications` (`setDestroySpeed` and the other setters), `plugin/builtin/event/BlockEvents` (`modification` is a startup event); pack script `faetouched_gases.js` for the registry-call shape.
Not confirmed: that Rhino converts `-1` to the `float` parameter (it does for the pack's other float calls, but not for this call); the block's default model and item model in game; the vanilla `destroyTime -1` behaviours named above (vanilla source knowledge, not read here); every item in B3's list.

# 5. B4, the quest half: "at least"

**Result: the `CustomFilterItemKubeEvent` found by the reviewer is not a filter that matches.** And there is no usable item filter here at all: neither `ftbfiltersystem` nor `itemfilters` is in `reference/modlist.csv` (searched for `"ftbfiltersystem"`, `"itemfilters"` and the word "filter": no hits).

What the jar shows (`ftb-xmod-compat-neoforge-21.1.14.jar`, `dev/ftb/mods/ftbxmodcompat/neoforge/ftbquests/kubejs/`, registered by `kubejs.plugins.txt` as the plugin `ftbquests`; the class filter allows `dev.ftb.mods.ftbquests`, `ftbchunks`, `ftbteams` and `ftbfiltersystem`):
- Event group **`FTBQuestsEvents`** (`FTBQuestsKubeJSEvents`): `customTask` (server, targeted by string, has a result), `customReward` (server, targeted, result), `completed` (server, targeted), `started` (server, targeted), and **`customFilterItem` (a `client` event, no target)**.
- `FTBQuestsEvents.customFilterItem(e => ...)` is posted from `CustomFilterDisplayItemsEvent.ADD_ITEMSTACK`; its event, `CustomFilterItemKubeEvent`, has only `addStack(ItemStack)` and `addStacks(Collection)`. It adds stacks to the **list of items a custom filter shows in the editor and recipe viewer**; it never decides whether a submitted stack matches. It runs in client scripts.
- FTB Quests' item matching (`dev/ftb/mods/ftbquests/integration/item_filtering/ItemMatchingSystem`) has a registry of `ItemFilterAdapter`s, filled only by the compat classes `FFSSetup` (FTB Filter System) and `ItemFiltersSetup`, neither mod being present; `ItemTask.matchComponents` is a `ComponentMatchType` of `NONE` (item only), `FUZZY` (every component of the task's stack must be present and equal on the submitted stack: equality, not a threshold) or `STRICT` (all components equal). `ItemMatchingSystem.registerFilterAdapter` is public, so a Java mod could add an adapter; a script cannot.
- `FFSKubeJSPlugin` and its `CustomFilterKubeEvent` (FTB Filter System's script filters) load only with `ftbfiltersystem`, which is not installed.

**What does work from a script: a custom task, server side.** In `server_scripts`:
```js
// server_scripts/spike_b4_quest.js
if (SPIKE_ON) {
  // 'abcd1234' = the custom task's code string: CustomTask.toString() is QuestObjectBase.getCodeString() (the task's 8-hex ID, as the editor shows it)
  FTBQuestsEvents.customTask('abcd1234', event => {
    event.setMaxProgress(1)          // how many items count
    event.setCheckTimer(20)          // run the check every 20 ticks for online players (autoSubmitOnPlayerTick returns checkTimer when a check is set)
    event.setEnableButton(true)      // also lets the player press the task's button, which sends SubmitTaskMessage and runs the check
    event.setCheck((data, player) => {
      var inv = player.getInventory()
      var count = 0
      for (var i = 0; i < inv.getContainerSize(); i++) {
        var st = inv.getItem(i)
        if (!st.isEmpty() && String(st.id) == 'minecraft:raw_iron') {
          var d = st.getCustomData()
          if (d.contains('spike') && d.getInt('spike') >= 2) count += st.getCount()
        }
      }
      data.setProgress(count)        // CustomTask$Data: getProgress, setProgress, addProgress; progress is clamped to the max by the task
    })
  })
}
```
Signatures read: `CustomTaskKubeEvent` has `getTask()`, `setCheck(CustomTask$Check)`, `setCheckTimer(int)`, `setEnableButton(boolean)`, `setMaxProgress(long)`; `CustomTask$Check` is the one-method interface `check(CustomTask$Data, ServerPlayer)`, so a JS arrow function converts; `CustomTask$Data` has `getProgress()`, `setProgress(long)`, `addProgress(long)`, `task()`, `teamData()`. `CustomTask.submitTask` calls the check when a check is set, the task sequence allows it and the task is not yet completed. The handler's `hasResult` form is declared but this event class has no other output. This polls and counts (the "hand in" is holding the items, or pressing the button), and it does not consume: the check could `st.shrink(n)` itself to consume. Creating the quest: in FTB Quests' editor add a task of type "Custom" to a test quest, read its ID, and put it in the handler (the string must equal the task's code string). The task is shown as a plain "custom" task with the title the author gives.

**If the author wants the test to be "the quest takes the one at or above the mark and refuses the other"** with FTB Quests' own item task, that cannot be done: `FUZZY` needs the submitted stack to equal the task's data, `NONE` ignores data. The custom task above is the way; its pass condition is that progress reaches the maximum with the mark-2 stack and stays at 0 with the mark-1 stack.

Confirmed in: `ftb-xmod-compat-neoforge-21.1.14.jar` (`FTBQuestsKubeJSEvents`, `FTBQuestsKubeJSPlugin`, `CustomFilterItemKubeEvent`, `CustomTaskKubeEvent`, `kubejs.plugins.txt`, `kubejs.classfilter.txt`, `ftbfiltersystem/kubejs/*` listing); `ftb-quests-neoforge-2101.1.39.jar` (`quest/task/CustomTask`, `CustomTask$Check`, `CustomTask$Data`, `ItemTask` fields, `integration/item_filtering/ItemMatchingSystem` and its `ComponentMatchType`, `QuestObjectBase.toString`); `reference/modlist.csv` (no filter mod).
Not confirmed: that the string target equals the task's code string as the editor shows it (`toString` is `getCodeString()`, whose format was not read); the quest-task dialog in the editor (not run); how `FUZZY`'s "all of the task's components present and equal" compares nested custom data (`fuzzyMatch` not read in full); whether `getInventory()` and `getContainerSize()`, `getItem(int)` resolve without Rhino overload trouble (they are single-signature vanilla methods); `ItemFiltersSetup`'s mod id (the `itemfilters` search found nothing either way).

# 6. B4, the market half: reading data off the stacks in a container from a server script

Everything below uses calls the pack already uses, plus three read from the KubeJS jar. The market prototype (`prototypes/stock-demand/server_scripts/market.js:101-135`) reads its own block's inventory with `entity.attachments.get('goods')` and `inv.getStackInSlot(slot)` / `inv.count(item)`, and marks the attachment lookup "UNCONFIRMED"; it was never run.

**Registering a command.** `ServerEvents.commandRegistry(function (event) { event.register(Commands.literal(...)...) })` with `var Cmds = Java.loadClass('net.minecraft.commands.Commands')` (`faetouched_gases.js:4209-4256`, `structure_dev.js:8, 66-75`, both used in game); `.requires(function (src) { return src.hasPermission(2) })`; `.executes(function (ctx) { ...; return 1 })`; `ctx.source.sendSystemMessage(Text.of(...))`, `ctx.source.sendFailure(...)`, `ctx.source.getLevel()`.

**Finding the container.** Two ways:
- *The block the player looks at:* `ctx.source.getPlayer()` (vanilla `CommandSourceStack.getPlayer()`, null from the console), then KubeJS's `player.rayTrace(distance)` (`EntityKJS.kjs$rayTrace(double)` and `(double, boolean)`), which returns a `KubeRayTraceResult` with public fields `type` (`HitResult.Type`), `block` (a `LevelBlock`), `facing`, `entity`, `hit`, `distance`; `block` is only meaningful when `type` is BLOCK (test it for null).
- *A given position:* `BlockPosArgument.blockPos()` as the argument and `BlockPosArgument.getBlockPos(ctx, 'pos')` (vanilla; both static, no overloads with two arguments besides the loaded-pos ones), then `level.getBlock(pos)` (`LevelKJS.kjs$getBlock(BlockPos)`, also `(int, int, int)`; the pack's gas script calls `level.getBlock(pos)`).
- *The inventory:* `LevelBlock.getInventory(Direction)` (and `getInventory()`, which passes `Direction.UP`) asks NeoForge's item-handler block capability, `level.getCapability(Capabilities.ItemHandler.BLOCK, pos, state, blockEntity, direction)` (bytecode of `LevelBlock.getInventory`), and returns an `InventoryKJS`: every NeoForge `IItemHandler` is one (`IItemHandlerMixin`). So a vanilla chest, a Create vault or a Create: Mobile Packages block works if it exposes the capability on that side; the result may be null for none (not read).

**Reading the stacks: use `getAllItems()`, not `getStackInSlot`.** `IItemHandlerMixin` gives every handler a second copy of `getStackInSlot`, `getSlots`, `insertItem` and `extractItem` named `kjs$...`; the pack's gas script avoided `getStackInSlot` and `setStackInSlot` on `InventoryAttachment$Wrapped` because it "wasn't settled" whether Rhino merges or rejects such a pair (`kubejs-hooks.md`, "Reading and writing an attachment's slots"), and the market prototype uses them without having been run. `InventoryKJS.getAllItems()` has no Java twin: its bytecode loops `kjs$getSlots` and `kjs$getStackInSlot` and returns the **non-empty** stacks as a `List<ItemStack>` (the live stacks, not copies; do not change them). `inv.count()`, `inv.countNonEmpty()` and `inv.find()` are also single-copy.

```js
// server_scripts/spike_b4_market.js
if (SPIKE_ON) {
  var SpikeCmds = Java.loadClass('net.minecraft.commands.Commands')
  var SpikePosArg = Java.loadClass('net.minecraft.commands.arguments.coordinates.BlockPosArgument')

  function spikeReadContainer(ctx, level, pos) {
    var block = level.getBlock(pos)
    var inv = block.getInventory(Direction.UP)
    if (inv == null) { ctx.source.sendFailure(Text.of('[spike] no item handler at ' + pos.toShortString())); return 0 }
    var stacks = inv.getAllItems()                       // non-empty stacks, live
    var lines = []
    for (var k = 0; k < stacks.size(); k++) {
      var st = stacks.get(k)
      var d = st.getCustomData()                         // a copy; empty tag if none
      var mark = d.contains('spike') ? d.getInt('spike') : 0
      lines.push(String(st.id) + ' x' + st.getCount() + ' spike=' + mark)
    }
    ctx.source.sendSystemMessage(Text.of('[spike] ' + pos.toShortString() + ': ' + (lines.length ? lines.join('; ') : 'empty')))
    return lines.length
  }

  ServerEvents.commandRegistry(function (event) {
    event.register(SpikeCmds.literal('spike_marks').requires(function (src) { return src.hasPermission(2) })
      .executes(function (ctx) {                         // the block the player looks at
        var p = ctx.source.getPlayer()
        if (p == null) { ctx.source.sendFailure(Text.of('[spike] run it as a player, or give a position')); return 0 }
        var hit = p.rayTrace(6)
        if (hit == null || hit.block == null) { ctx.source.sendFailure(Text.of('[spike] not looking at a block')); return 0 }
        return spikeReadContainer(ctx, ctx.source.getLevel(), hit.block.getPos())
      })
      .then(SpikeCmds.argument('pos', SpikePosArg.blockPos())
        .executes(function (ctx) {
          return spikeReadContainer(ctx, ctx.source.getLevel(), SpikePosArg.getBlockPos(ctx, 'pos'))
        })))
  })
}
```
The pass mark ("the command reports each stack's value correctly") needs the stacks of one container to differ only by `spike` (1 and 2): they sit in separate slots because stacks with different data do not merge.

Confirmed in: `kubejs-neoforge-2101.7.2-build.381.jar`: `core/EntityKJS` (`kjs$rayTrace`), `entity/KubeRayTraceResult` (fields), `level/LevelBlock` (`getInventory` bytecode, capability call), `core/LevelKJS` (`kjs$getBlock`), `core/InventoryKJS` (`kjs$getAllItems`, `kjs$count`, `kjs$countNonEmpty`), `core/mixin/IItemHandlerMixin`; NeoForge 21.1.265 by `javap` (`BlockPosArgument` statics); pack scripts `faetouched_gases.js` (command registration, `level.getBlock(pos)`, `getCustomData`), `structure_dev.js`, `prototypes/stock-demand/server_scripts/market.js`; `knowledge/apis/kubejs-hooks.md`.
Not confirmed: nothing run; what `getInventory` returns when no handler exists (null assumed); that `p.rayTrace(6)` reaches a block through a chest's model the way the player's own aim does (it is KubeJS's ray cast, not the interaction range); whether Rhino resolves `block.getInventory(Direction.UP)` against the one-argument and no-argument forms without trouble (they differ in argument count); that a container which hides stacks (a Create vault's multi-block handler, an Create: Mobile Packages package) lists them all through the capability.

# 7. B8: a fluid carrying data, made by a script

**Yes: KubeJS can attach a component to a `FluidStack` and fill it into a Create tank through the NeoForge capability.** The data can be put on the stack; whether Create's tank keeps it is the experiment.

- `FluidStackKJS` (mixed into `FluidStack`) extends `MutableDataComponentHolderFunctions`, which extends `ComponentFunctions` (javap headers), the same interface that gives items `getCustomData()` and `setCustomData(tag)`. So `fluidStack.getCustomData()` (a copy, never null) and `fluidStack.setCustomData(tag)` work on fluids (`FluidStack` implements NeoForge's `MutableDataComponentHolder`; `setCustomData` calls `kjs$override(CUSTOM_DATA, CustomData.of(tag))`, `FluidStackMixin implements FluidStackKJS`).
- Make the fluid with the `Fluid` global (`FluidWrapper`): `Fluid.water(1000)` (static `water(int)`), `Fluid.of('minecraft:water', 1000)` (the pack uses `Fluid.of(id, amount)` in recipes, `faetouched_gases.js:3018`), or `Fluid.of(stack, amount, DataComponentMap)`.
- Create's tank block entity (`FluidTankBlockEntity`) registers the item-style fluid capability with `registerCapabilities`: `Capabilities$FluidHandler.BLOCK` for `AllBlockEntityTypes.FLUID_TANK`, backed by a `SmartFluidTank` (`extends FluidTank`, overriding only `setFluid` and `onContentsChanged`). `FluidTank.fill` keeps the resource's components (`copyWithAmount`) and refuses a second fluid unless `FluidStack.isSameFluidSameComponents` holds (bytecode), so two differently marked waters should not mix: that is exactly what the check observes.

```js
// server_scripts/spike_b8.js
if (SPIKE_ON) {
  var SpikeCmds8 = Java.loadClass('net.minecraft.commands.Commands')
  var SpikePosArg8 = Java.loadClass('net.minecraft.commands.arguments.coordinates.BlockPosArgument')
  var SpikeFH = Java.loadClass('net.neoforged.neoforge.capabilities.Capabilities$FluidHandler')
  var SpikeAction = Java.loadClass('net.neoforged.neoforge.fluids.capability.IFluidHandler$FluidAction')

  function spikeFill(ctx, mark) {
    var pos = SpikePosArg8.getBlockPos(ctx, 'pos')
    var level = ctx.source.getLevel()
    var handler = level.getCapability(SpikeFH.BLOCK, pos, Direction.UP)      // IFluidHandler, or null
    if (handler == null) { ctx.source.sendFailure(Text.of('[spike] no fluid handler at ' + pos.toShortString())); return 0 }
    var fs = Fluid.water(1000)
    var tag = fs.getCustomData()
    tag.putInt('spike', mark)
    fs.setCustomData(tag)
    var filled = handler.fill(fs, SpikeAction.EXECUTE)
    var now = handler.getFluidInTank(0)                                      // what the tank holds now
    ctx.source.sendSystemMessage(Text.of('[spike] filled ' + filled + ' mB of mark ' + mark + '; tank now ' + now.getAmount() + ' mB, data ' + now.getComponentString()))
    return filled
  }

  ServerEvents.commandRegistry(function (event) {
    event.register(SpikeCmds8.literal('spike_fill').requires(function (src) { return src.hasPermission(2) })
      .then(SpikeCmds8.argument('pos', SpikePosArg8.blockPos())
        .then(SpikeCmds8.literal('1').executes(function (ctx) { return spikeFill(ctx, 1) }))
        .then(SpikeCmds8.literal('2').executes(function (ctx) { return spikeFill(ctx, 2) }))))
  })
}
```
Notes on the calls: `IFluidHandler.fill(FluidStack, FluidAction)` has one signature (so the pack's Rhino lesson about `drain` overloads does not apply to `fill`); `Level.getCapability(BlockCapability<T,C>, BlockPos, C)` is NeoForge's three-argument form (the 5-argument form with state and block entity also exists; a JS `null` for the context is not needed since `Direction.UP` is passed; `Direction` is a KubeJS global, used in `faetouched_gases.js:163`); `getFluidInTank(0)` and `getComponentString()` read what the tank holds with every component as text. The tank to test is a multi-block tank's controller or any of its blocks: the capability is looked up by position. Create's own handler may merge a mark-1 fill and a mark-2 fill by refusing the second (expected) or by accepting it into a different fluid slot (not expected for `SmartFluidTank`, which has one).

If a script run through the fluid tank shows the component stripped, the fluid-stack side is not the cause (`copyWithAmount` keeps it); look at `SmartFluidTank.setFluid`/`FluidTankBlockEntity`'s own sync code. If B8's later steps (mixer, spout) need the marked water as a recipe input, whether a recipe's `FluidIngredient` matches a marked water is `FluidIngredient.test`'s business, and for `SingleFluidIngredient` it compares the fluid only (NeoForge's `single(...)` ignores components: javap above), so the mixer should accept it; not read for Create's own fluid handling.

Confirmed in: KubeJS jar: `core/FluidStackKJS`, `core/mixin/FluidStackMixin`, `component/MutableDataComponentHolderFunctions`, `component/ComponentFunctions` (`kjs$setCustomData`, `kjs$getCustomData`, `kjs$getComponentString`), `fluid/FluidWrapper` (statics `water`, `of`), `kubejs.classfilter.txt` (net.neoforged allowed except fml, accesstransformer, coremod); NeoForge 21.1.265 `javap` (`FluidStack`, `FluidTank.fill`, `FluidIngredient.single`); Create 6.0.10: `content/fluids/tank/FluidTankBlockEntity.registerCapabilities`, `foundation/fluid/SmartFluidTank`; pack `faetouched_gases.js`.
Not confirmed: that `Java.loadClass` accepts the nested-class binary names with `$` (it is the Java `Class.forName` form; KubeJS's own `FluidTankAttachment` references `Capabilities$FluidHandler`, but no script was run); `Level.getCapability` overload choice from Rhino; that the tank's capability is non-null from the `UP` side for every tank block (the lambda behind `registerBlockEntity` was not read); how `SmartFluidTank.setFluid` and Create's sync treat components; what `FluidStack.getComponentString` prints for a `custom_data` component.

# 8. B5: timing

## How the pack runs a headless dedicated server

`node tools/headless-test.js run ...` (`knowledge/playbooks/testing-loop.md` "Headless server runs"; `reference/research/2026-11-13-headless-server.md`): it copies the pack's `config`, `defaultconfigs`, `kubejs`, `datapacks`, `patchouli_books` and `moonlight-global-datapacks` into a scratch server at `~/faetouched-headless` (made new each run), starts a dedicated NeoForge 21.1.265 with the tier's jars, runs checks and stops it. Useful options for B5 (top of the file): `--tier light|test|full` (the light tier keeps KubeJS and its addons; `knowledge/playbooks/test-pack.md`), `--flat` (a flat world, faster), `--overlay <dir>` (a folder copied over the scratch server after the pack: `<dir>/kubejs/server_scripts/spike_b5.js` and the gate file `<dir>/local/spike.json` land in the server's `kubejs/` and `local/`, so nothing needs to enter the pack), `--commands <file>` (a JSON list of console commands, each waiting for a console line matching `waitFor`; `failOn` and `timeoutMin` optional), `--timeout <min>`, `--memory <GB>` (default 6), `--use-working`/`--working-tree` (a run pins other sessions' uncommitted pack files to HEAD unless named). `--accept-eula` is a flag of `run`, and the playbook says the tool never gets it because the scratch server already holds the author's acceptance (`eula.txt`); **not run here, and no terms accepted**. It refuses while a client of the pack runs. The pack also has spark (`"spark"`, 1.10.124, in `reference/modlist.csv`) and `tools/spark-report.js` (reads a `.sparkprofile` saved with `/spark profiler stop --save-to-file`, with `tools/spark-systems.json` naming systems by frame).

## What a script can time with

- **No nanosecond clock.** `System` is not reachable (`kubejs.classfilter.txt` denies `java.lang` apart from the wrappers, `String`, `Object`, `Runnable` and a few more; no `nanoTime` string exists in the KubeJS jar). `Utils.getSystemTime()` (the `Utils` global is `UtilsWrapper`) is `System.currentTimeMillis()`; `Date.now()` is the same resolution. So measure **many calls in one batch** and divide, not one callback at a time.
- **Tick hook:** `ServerEvents.tick(event => ...)` runs every server tick (`event.server.tickCount` is used by the market prototype for its timers); per-level: `LevelEvents.tick`. **Timer:** there is none beyond counting ticks (`tickCount % 20`) or `server.scheduleInTicks`, which was not read.
- **A console command is the easy trigger:** commands run from `--commands` run on the server thread with permission 4 and no player, so the command must not need a player.

```js
// server_scripts/spike_b5.js: the cost of a callback for 300 sites settling once a second
if (SPIKE_ON) {
  var SpikeCmds5 = Java.loadClass('net.minecraft.commands.Commands')
  var SPIKE_SITES = 300

  // A stand-in for the real callback: read a mark off a stack, compute, write it back.
  function spikeSite(i, stack) {
    var d = stack.getCustomData()
    var v = d.contains('spike') ? d.getInt('spike') : 0
    d.putInt('spike', (v + i) % 7)
    stack.setCustomData(d)
    return v
  }

  // The batch test: the whole 300-site round, repeated; one clock read each side.
  function spikeBench() {
    var stacks = []
    for (var a = 0; a < SPIKE_SITES; a++) stacks.push(Item.of('minecraft:raw_iron'))
    for (var w = 0; w < 5; w++) for (var b = 0; b < SPIKE_SITES; b++) spikeSite(b, stacks[b])     // warm-up
    var reps = 200
    var t0 = Utils.getSystemTime()
    for (var r = 0; r < reps; r++) for (var c = 0; c < SPIKE_SITES; c++) spikeSite(c, stacks[c])
    var ms = Utils.getSystemTime() - t0
    var perCall = ms / (reps * SPIKE_SITES)
    // 300 sites once a second = 15 callbacks per tick on average
    console.info('[spike] bench done: ' + ms + ' ms for ' + (reps * SPIKE_SITES) + ' calls, ' + (perCall * 1000).toFixed(1) + ' us each, ' + (perCall * 15).toFixed(4) + ' ms per tick (budget 0.5)')
    return ms
  }

  // The live test: 15 sites a tick, summed over 1200 ticks (a minute), logged once.
  var spikeTickState = { ticks: 0, ms: 0 }
  ServerEvents.tick(function (event) {
    if (spikeTickState.ticks >= 1200) return
    var t0 = Utils.getSystemTime()
    for (var s = 0; s < 15; s++) spikeSite(s, spikeLive[s])
    spikeTickState.ms += Utils.getSystemTime() - t0
    if (++spikeTickState.ticks == 1200) console.info('[spike] live done: ' + spikeTickState.ms + ' ms over 1200 ticks = ' + (spikeTickState.ms / 1200).toFixed(4) + ' ms per tick')
  })
  var spikeLive = []
  for (var q = 0; q < 15; q++) spikeLive.push(Item.of('minecraft:raw_iron'))

  ServerEvents.commandRegistry(function (event) {
    event.register(SpikeCmds5.literal('spike_bench').requires(function (src) { return src.hasPermission(2) })
      .executes(function (ctx) { spikeBench(); return 1 }))
  })
}
```
The headless command list, `commands-spike.json`: `[{"cmd": "spike_bench", "waitFor": "\\[spike\\] bench done", "timeoutMin": 3, "failOn": "\\[spike\\].*(error|Error)"}]`, run as `node tools/headless-test.js run --tier light --flat --overlay <dir> --commands <file> --timeout 10` (exact flags per the header; not run). The batch figure answers "under half a millisecond a tick for three hundred sites once a second" if `perCall * 15 < 0.5`, i.e. under about 33 microseconds a call. The live figure sums per-tick reads with 1 ms granularity, so it is unbiased only over many ticks (1200) and is the cross-check, not the measurement. The real callback will read more (the market's reads of a container, a Create machine's output) than this stand-in; a spark profile (`/spark profiler start`, the batch, `stop --save-to-file`, then `node tools/spark-report.js report <file>`) attributes the cost by frame instead, and needs no clock in the script.

Confirmed in: `kubejs.classfilter.txt` (java.lang denied); KubeJS jar `plugin/builtin/wrapper/UtilsWrapper.getSystemTime` bytecode (`currentTimeMillis`) and a search for `nanoTime` (0 hits in 1,291 entries); `tools/headless-test.js` (options and the pinning rules), `knowledge/playbooks/testing-loop.md`, `knowledge/playbooks/test-pack.md`, `reference/research/2026-11-13-headless-server.md`, `tools/spark-report.js` and `tools/spark-systems.json` headers; `prototypes/stock-demand/server_scripts/market.js` (`server.tickCount`).
Not confirmed: the headless server was not run; that an overlay file under `local/` survives the tool's fresh-folder step as the header suggests (`local` is in its `FRESH` list and the overlay is copied after, per the header comments); whether Rhino's compiled-versus-interpreted mode makes the batch faster or slower than the live path (the warm-up pass is a guess at 5 rounds); that a console command with no player works through `--commands` for a command registered by KubeJS (the pack's `/biomesize` and `/biomeshare` do it); `server.scheduleInTicks` (not read); the sampling bias of the live test.

# Addenda and corrections (found after the sections above were written)

- **Section 2:** `ServerEvents.modifyRecipeResult` is declared with `requiredTarget(EventTargetType.STRING)` and `hasResult(ItemStack type)` (bytecode of `ServerEvents`), so the string first argument is mandatory and the handler's return value is the result; this settles the "signature inferred" item. `MechanicalCraftingInput.of` copies each stack with `ItemStack.copy()`, so components reach the recipe's `assemble` intact. In the sketch, `String(s.id)` is right because `ItemStackKJS.kjs$getId()` returns a `String` (not a `ResourceLocation`); the wording "ResourceLocation-like" above should be ignored.
- **Section 3, a risk in my sketch:** it calls `storage.getStackInSlot(0)` and `storage.setStackInSlot(0, stack)` on the MBD2 slot's `LargeItemStackTransfer` (an `ItemStackHandler`). `IItemHandlerMixin` gives every handler a second copy of these named `kjs$getStackInSlot`/`kjs$setStackInSlot`, and the pack's own gas script avoided both names on its KubeJS attachment because it was not settled how Rhino resolves the pair (`knowledge/apis/kubejs-hooks.md`, "Reading and writing an attachment's slots"; `faetouched_gases.js:2558-2564`). Fallbacks that avoid the twin for reads: `storage.getAllItems()` (non-empty live stacks, `InventoryKJS`), and for writes `storage.extractItem` / `insertItem` (also twinned) or a first test that simply tries the call and reads the error. This is the first thing the test machine's script will show.
- **Section 1:** for the headless run (section 8) put the gate in the overlay as `<overlay>/local/spike.json`; for the author's instance `minecraft/local/spike.json` (git-ignored by `/minecraft/*`).
- **Quirks of this job:** none of the sketches was run; all calls were read from jars, source and bytecode.
