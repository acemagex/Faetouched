# Hook checks for the processing techniques (2026-11-18)

Settles, from the installed jars, the open and unconfirmed points in [kubejs-hooks.md](../../knowledge/apis/kubejs-hooks.md) that code can answer. Read-only: `node tools/jar.js` and `javap -v` (for mixin annotations) on the installed jars; nothing was run in game. Written by claude-code/claude-opus-5-5 at 2026-11-18T15:06Z for the session "Creative metal processing chains", which folds these into the concepts.

Jars read: `kubejs-neoforge-2101.7.2-build.377`, `kubejs-create-neoforge-2101.3.1-build.18`, `create-1.21.1-6.0.10`, `create_heat_js-1.21.1-0.0.6`, `dg_js-1.21.1-1.2.8`, `createdieselgenerators-1.21.1-1.3.15`, `modular_machinery_reborn-1.21.1-3.0.25`, `AgriCraft-neoforge-1.21.1-4.0.29`, `emi-1.1.24+1.21.1+neoforge`, `twilightforest-1.21.1-4.8.3345` (one caller), and from Prism's libraries `neoforge-21.1.265-universal.jar` and `neoforge-21.1.265-client.jar` (the latter holds NeoForge's patched Minecraft classes under their runtime names, including `Level` and `SmithingTransformRecipe`).

## Summary

| # | Question | Answer |
|---|---|---|
| 1 | Deployer fires KubeJS `BlockEvents.rightClicked`? `ItemEvents.rightClicked`? | **Block: yes** (not on air). **Item: no.** |
| 2 | Position a Create Heat JS functional heat source receives | **The block under the basin** (`basinPos.below(1)`), and only when that block isn't air |
| 3 | dg_js `modifyResult` reaches Create's processing recipes? | **No, in practice**: it hooks `ProcessingRecipe.assemble`, which Create's machines never call |
| 4 | MMR: items with components; command output; XP; loot table | **Yes** to all four, with conditions (below) |
| 5 | KubeJS class filter lets `com.agricraft` through `Java.loadClass`? | **Yes** (default allow; nothing denies it) |
| 6 | Vanilla smithing transform copies the base's components? | **Yes**, then applies the result's own component patch on top |
| 7 | KubeJS recipe-viewer integration for in-world processes | **Partly**: info pages per item (`RecipeViewerEvents.addInformation`) but no custom entries or categories; EMI's own data files add `emi:world_interaction` and `emi:info` recipes |
| 8 | Script names for game time and moon phase; weather/lightning event | `level.time` (`getTime()`), `level.dayTime`, `level.moonPhase`; **no** weather or lightning event (spawned lightning bolts can be caught with `EntityEvents.spawned`) |

## 1. Create's deployer and KubeJS right-click events

**Block right-click: yes. Item right-click: no.**

- KubeJS hooks block right-clicks with a NeoForge listener, not a mixin: `dev.latvian.mods.kubejs.block.KubeJSBlockEventHandler.rightClick(PlayerInteractEvent$RightClickBlock)` (the class is an `@EventBusSubscriber`). It posts `BlockEvents.RIGHT_CLICKED` keyed by the clicked block's ID, and applies a script's cancel to the NeoForge event (`EventResult.applyCancel`). **There is no fake-player filter**: the only gate is `player.getCooldowns().isOnCooldown(heldItem)`.
- Create's `com.simibubi.create.content.kinetics.deployer.DeployerHandler.activateInner` calls `CommonHooks.onRightClickBlock(player, hand, pos, hitResult)` (bytecode offset 886) and then reads the event's `getUseBlock()` and `getUseItem()`. NeoForge's `CommonHooks.onRightClickBlock` posts the event on `NeoForge.EVENT_BUS`, so KubeJS's listener runs with the `DeployerFakePlayer` (which `extends net.neoforged.neoforge.common.util.FakePlayer`).
- The call sits inside `if (!state.getShape(level, pos).isEmpty())` (offsets 866-877): a deployer facing air (or a shapeless block) fires no block event.
- **A script's cancel stops the deployer**: `PlayerInteractEvent$RightClickBlock.setCanceled(true)` sets both `useBlock` and `useItem` to `TriState.FALSE` (NeoForge 21.1.265), and the deployer then skips `onItemUseFirst`, the block's `use`, and the item's `useOn`.
- Scripts can tell the deployer apart: `PlayerKJS.kjs$isFake()` is `this instanceof FakePlayer`, so `event.player.fake` is true for a deployer.
- **Item right-click: no.** KubeJS's `ItemEvents.rightClicked` comes from `KubeJSItemEventHandler` listening to `PlayerInteractEvent$RightClickItem`. The deployer calls `Item.use(level, player, hand)` directly (offset 1274) and never calls `CommonHooks.onItemRightClick`, so that NeoForge event is never posted. (The deployer does post `onInteractEntity` for entities and `onLeftClickBlock` / `fireBlockBreak` in punch mode, so `BlockEvents.broken` likely fires for deployer breaks: `tryHarvestBlock` calls `CommonHooks.fireBlockBreak`, which KubeJS's `blockBreak(BlockEvent$BreakEvent)` listens to. Not traced further.)

Stays unknown: whether the block event's `item` field is right for a deployer (KubeJS passes `null` as the item to `BlockRightClickedKubeEvent` and presumably reads the player's hand; not read).

## 2. Create Heat JS: which position a functional heat source sees

**The block directly under the basin**, and only when that block isn't air.

- `com.xiaohunao.create_heat_js.common.mixin.classes.BasinRecipeMixin.createheatjs$wrapHeatCheck(HeatCondition, HeatLevel, Operation, BasinBlockEntity, Recipe, boolean)` wraps Create's heat test inside basin recipe application. It computes `pos = basin.getBlockPos().below(1)` and `state = level.getBlockState(pos)` (offsets 41-55), then for each `HeatData` from `HeatManager.getCandidateHeatDatas(state)` calls `HeatData.matchesHeatSource(level, pos, state)`.
- `HeatData.matchesHeatSource` returns false at once if `state.isAir()` (offsets 14-22), and otherwise passes `(level, pos, state)` unchanged to each `HeatSource.matches`. `HeatSource$FunctionalHeatSource.matches` calls the script's `BiPredicate.test(level, pos)`.
- `getCandidateHeatDatas` always adds every functional heat data (`functionalHeatDatas`) to the block's own candidates, so a functional source is tested whatever the block under the basin is.

Design consequences:

- A functional source can't be "nothing under the basin": something non-air must sit there (a predicate can still look at `pos.below()`, the sky above, neighbours, weather, time).
- **A matching source overrides the blaze burner.** After the loop, if any candidate's source matched but none satisfied the recipe's requirement, the mixin returns `false` (offsets 159-165) without calling Create's original check. Only when no source matched at all does Create's own test run. So a broad predicate (say, "it is raining") that matches over a blaze burner would make heated recipes on that basin fail if its level doesn't satisfy `heated`. Write predicates that test the block under the basin too, or give the level a `satisfies` link to the stock levels.

## 3. dg_js result rewriting and Create's processing recipes

**No, in practice.** The rewrite runs only when something calls `assemble()` on a Create processing recipe, and Create's machines never do.

- `dev.bluephs.dgjs.mixin.ProcessingRecipeModifyResultMixin`: `@Mixin(com.simibubi.create.content.processing.recipe.ProcessingRecipe)`, `@Inject(method = "assemble", at = @At("RETURN"))`. It passes the returned stack to `DGJSModifyResultHandler.modifyResult(recipe, input, registries, stack)`, which posts KubeJS's own `ServerEvents.MODIFY_RECIPE_RESULT` (with a `DGJSModifyCraftingItemKubeEvent`) for recipes bound to a modify-result ID.
- `dev.bluephs.dgjs.mixin.RecipeManagerModifyResultMixin`: `@Mixin(net.minecraft.world.item.crafting.RecipeManager)`, `@Inject(method = "apply", at = @At("TAIL"))`. It collects every recipe JSON holding a `kubejs:modify_result` string and binds those recipe IDs (`DGJSModifyResultHandler.rebuildRecipeIds`, `bindLoadedRecipes`). So the feature is KubeJS's existing `modifyResult` (the `kubejs:modify_result` key) extended to Create processing recipes.
- Create's `ProcessingRecipe.assemble` just returns `getResultItem`; the machines take outputs from `ProcessingRecipe.rollResults` instead:
  - mixing and compacting: `BasinRecipe.apply` calls `rollResults(RandomSource)` (offset 583);
  - pressing, deploying and item application on belts, and the four fan types: `MechanicalPressBlockEntity`, `BeltDeployerCallbacks` and `AllFanProcessingTypes$*Type` go through `RecipeApplier.applyRecipeOn`, which calls `ProcessingRecipe.rollResults(List, RandomSource)` (offset 72);
  - sawing, crushing, milling, spout filling and item draining call `rollResults` in `SawBlockEntity`, `CrushingWheelControllerBlockEntity`, `MillstoneBlockEntity`, `FillingBySpout`, `GenericItemEmptying`.
- Sequenced assembly isn't a `ProcessingRecipe`; its steps run through the above, so it isn't reached either.
- dg_js's other output mixin, `ToolItemChancedOutputsMixin`, does hook `rollResults`, but for Diesel Generators' hammer and wire-cutter recipes (chanced outputs), not result rewriting.

Stays unknown: what, if anything, calls `assemble` on a Create processing recipe in this pack (a recipe viewer, or another mod treating recipes generically). The way to reach Create outputs with item data is elsewhere: a deployer step on `BlockEvents.rightClicked` (question 1), or an MMR machine (question 4).

## 4. Modular Machinery Reborn 3.0.25 outputs

- **Items with data components: yes.**
  - Recipe outputs: `RequirementItem` holds a NeoForge `SizedIngredient`. On output, when `ingredient.getItems()` has exactly one stack it copies that stack (`ItemStack.copy`, so components travel) into `ItemComponent.addToOutputs` (offsets 17-61). The class also tracks `usesDataComponents` (set when an ingredient's stack carries components). So an output written as a components ingredient (NeoForge's strict-components ingredient, or a KubeJS item with components converted to one) should come out with them. How KubeJS turns `Item.of('x', '[component=...]')` into a `SizedIngredient` for `produceItem(SizedIngredient)` wasn't read: test it.
  - Scripts: `MachineControllerJS.addItem(ItemStack)` takes a full `ItemStack` and inserts it into output slots with `ItemSlot.insertItemBypassLimit` (copies with `copyWithCount`, which keeps components). Called from `MMREvents.recipeFunction`, so any phase.
- **Command: yes, in a chosen phase, but it isn't an output and needs a block.** `RequirementCommand` has `phase` (`RequirementCommand$Phase`: `START`, `EACH_TICK`, `END`), `command`, `permissionLevel`, `log`; `getMode()` returns `IOType.NONE`. `gatherRequirements` registers it with `processOnStart`, `processEachTick` or `processOnEnd` by phase. It runs through `CommandComponent.sendCommand`, which builds a `CommandSourceStack` at the **Command Executioner** block's position (`CommandExecutionerEntity`, block `BlockCommandExecutioner`) and calls `Commands.performPrefixedCommand`; so the machine's structure must include that block. KubeJS: `runCommandOnStart`, `runCommandEachTick`, `runCommandOnEnd` (`CommandRequirementJS`), each with optional permission level and log flag.
- **Experience: yes.** `RequirementExperience(IOType mode, long required)`, so input or output; KubeJS `requireExperience(long)` and `produceExperience(long)` (`ExperienceRequirementJS`). It uses ExperienceLib's `IExperienceHandler`, so the structure needs MMR's experience input or output hatch (`BlockExperienceInputHatch`, `BlockExperienceOutputHatch`). Per-tick variant: `RequirementExperiencePerTick`.
- **Loot table: yes, it rolls the table.** `RequirementLootTable(lootTable, luck, position)`, `getMode()` is `IOType.OUTPUT`, registered with `processOnEnd`. It fetches the table from `ReloadableServerRegistries$Holder.getLootTable`, builds `LootParams` with `ORIGIN` and `BLOCK_ENTITY` and the luck, under MMR's own param set `Registration.MODULAR_MACHINERY_LOOT_PARAMETER_SET`, calls `LootTable.getRandomItems`, and puts each stack into `ItemComponent.addToOutputs`. KubeJS: `lootTable(id)`, `lootTable(id, luck)` and with slot position (`LootTableRequirementJS`). Loot tables can set components (`set_components`, `set_custom_data`), so this is a second way to output items with data. Loot conditions needing other parameters (a killer, a tool) won't apply under that param set.

## 5. KubeJS class filter and AgriCraft

**Yes: `com.agricraft` classes load.**

- `dev.latvian.mods.kubejs.plugin.ClassFilter.isAllowed0` checks, in order: exact deny, exact allow, then whether the name starts with any denied prefix; **anything else is allowed** (offset 72 returns allow). The allow-prefix list isn't consulted, so unlisted packages are open by default.
- `KubeJSPlugins.createClassFilter` reads every mod's `kubejs.classfilter.txt` (`+` allow, `-` deny). In this pack those are KubeJS's own (denies `java.lang`, `java.io`, `java.nio`, `java.net`, `sun`, `com.sun`, `io.netty`, ASM, Mixin, Nashorn, `org.lwjgl.system`, `net.neoforged.fml`, coremods, modlauncher, parts of KubeJS itself and `net.minecraft.Util`), plus FTB Library, FTB Teams, FTB XMod Compat and KubeJS Create, which only allow their own packages. None mentions AgriCraft.
- AgriCraft's API is `com.agricraft.agricraft.api.AgriApi`, so `Java.loadClass('com.agricraft.agricraft.api.AgriApi')` passes the filter.

Stays unknown: a KubeJS plugin can also deny classes in Java code (`registerClasses`); none was read, though no addon here has a reason to. Whether `AgriApi`'s methods are usable from a script (static methods returning `Optional`s and AgriCraft types) is a separate test.

## 6. Vanilla 1.21.1 smithing transform

**Yes.** `net.minecraft.world.item.crafting.SmithingTransformRecipe.assemble(SmithingRecipeInput, HolderLookup$Provider)` (NeoForge 21.1.265's patched class):

```
result = input.base().transmuteCopy(this.result.getItem(), this.result.getCount());
result.applyComponents(this.result.getComponentsPatch());
return result;
```

`transmuteCopy` carries the base stack's components to the new item, then the recipe result's own component patch is applied over them. So a smithing step keeps custom data, enchantments, damage, trims and name from the base, and a recipe can add or overwrite components.

## 7. Recipe viewers and in-world processes

**Partly.**

- KubeJS 7's `RecipeViewerEvents` (in `dev.latvian.mods.kubejs.plugin.builtin.event.RecipeViewerEvents`) has: `addEntries`, `removeEntries`, `removeEntriesCompletely`, `groupEntries`, `addInformation`, `registerSubtypes`, `removeCategories`, `removeRecipes`. It's implemented for JEI, EMI and REI (`integration/jei`, `integration/emi`, `integration/rei`); JEI and EMI are both installed.
- `addInformation` is the only way to *add* recipe-like content: `AddInformationKubeEvent.add(ingredient, List<Component>)`. On EMI it becomes an `EmiInfoRecipe` (`EMIAddInformationKubeEvent.add`), on JEI an information page. One page per ingredient set, text only.
- `addEntries` adds stacks to the item list, not recipes. KubeJS 7 has **no event for custom recipes or categories**.
- **EMI's own data route:** `dev.emi.emi.data.EmiData` loads `recipe/additions` files from resource packs, with types `emi:info` and `emi:world_interaction` (strings in the class; keys seen include `left`, `right`, `output`, `stacks`, `text`, `id`). `emi:world_interaction` is EMI's "use this on that to get this" layout, which fits in-world processes. The file format (folder under `assets/emi/`, exact keys) wasn't read in full: read `EmiData`'s loader lambdas or EMI's docs before writing one. These show in EMI only, not JEI.

## 8. Game time, moon phase, weather and lightning in KubeJS 7

- **Game time:** `LevelMixin` shadows `Level.getGameTime()` with `@RemapForJS("getTime")`, so scripts read `level.time` / `level.getTime()`. (The name `getGameTime` is remapped away, which is why it looked hidden.) `level.levelData.gameTime` also works, as another session found.
- **Day time:** `Level.getDayTime()` isn't remapped: `level.dayTime`.
- **Moon phase:** `getMoonPhase()` isn't declared on `Level` itself; it's inherited (Twilight Forest calls it as `ClientLevel.getMoonPhase()I`), and KubeJS remaps nothing called that, so `level.moonPhase` / `level.getMoonPhase()` (0-7) should work on server levels too. Not tested in game.
- **Weather:** `level.raining` (`isRaining`), `level.thundering` (`isThundering`), `level.isRainingAt(pos)`, `level.getRainLevel(partial)`.
- **No weather-change or lightning event.** `LevelEvents` has `loaded`, `saved`, `unloaded`, `tick`, `beforeExplosion`, `afterExplosion`; `EntityEvents` has `death`, `beforeHurt`, `afterHurt`, `checkSpawn`, `spawned`, `drops`; nothing on weather in `ServerEvents` either. Workarounds:
  - Lightning: `EntityEvents.spawned('minecraft:lightning_bolt', e => ...)`. KubeJS posts `spawned` from NeoForge's `EntityJoinLevelEvent` (server levels only), keyed by entity type (`KubeJSEntityEventHandler`), so a bolt joining the level fires it, with its position.
  - Weather change: compare `level.raining` / `level.thundering` in `LevelEvents.tick` (or `ServerEvents.tick` at an interval) against a stored value.
  - Scripts can call lightning down: `level.spawnLightning(x, y, z, visualOnly[, player])` (`LevelKJS.kjs$spawnLightning`).

## Not checked

- Anything needing the game: all of the above is read from bytecode, so each design should still get one in-game test, above all the heat override (question 2), components through MMR's `produceItem` (question 4) and `level.moonPhase` (question 8).
- The two "probably" lines in kubejs-hooks.md's event table (machine breaks firing `BlockEvents.broken`; `ItemEvents.crafted`/`smelted` from automation) weren't part of this task beyond the deployer note in question 1.
