# Phase 1, segment 9 research, 2026-12-03: qualia in recipes, an ingredient that requires a grade and what a recipe viewer can say

Read-only research for the systems suite's segment 9 (backlog B-108, Qualia 0.8.0). This note gives evidence and options. It is not a design. Nothing in the pack was changed and nothing was run in the game. It ends in [a menu](#the-menu) for the author to cut.

## Sources and how to read the marks

- **Minecraft 1.21.1 and NeoForge 21.1.265.** Read in bytecode with `javap` from Prism's bundled JDK, from these jars:
  - `libraries/net/neoforged/neoforge/21.1.265/neoforge-21.1.265-universal.jar`;
  - `-client.jar`, which holds the patched vanilla classes, `Ingredient` among them;
  - `libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar`, the unpatched classes under Mojang names.
- **Create 6.0.10.** The source clone `reference/source/create`, whose `gradle.properties` says 6.0.10.
- **KubeJS Create 2101.3.1.** Its schemas were read in the installed jar, because the clone builds against Create 6.0.7.
- **KubeJS 2101.7.2.** The clone `reference/source/kubejs`, which says 2101.7.2 with no build number. `IngredientWrapper` and `FluidWrapper` were checked in the installed build 381's bytecode.
- **Multiblocked2 21.1.3.** The clone `reference/source/multiblocked2` at tag `v21.1.3`, checked against the jar's `ItemRecipeCapability`.
- **EMI 1.1.24.** The clone `reference/source/emi`, whose `gradle.properties` says 1.1.24. Its `Ingredient` conversion was checked in the jar.
- **JEI 19.76.1.482.** The clone `reference/source/jei`, whose `gradle.properties` says 19.76.1; the jar's manifest says .482.
- **EMI++ 2.1.0, EmiAccelerator 1.1.4 and Polymorph 1.2.0.** Read in their jars.
- **The pack's own files:** `minecraft/config/emi.css`, `minecraft/config/jei/jei-client.ini`, the author's `minecraft/logs/latest.log` from 2026-12-03, and the pack's server scripts.
- **Qualia 0.7.0's code** on `main`.
- **Who read what.** Three researchers read the Create, MBD2/KubeJS and viewer classes. I read NeoForge's and vanilla's myself. I then checked again every point a recommendation rests on.
- **The marks:**
  - **[read]**: read in a class or a source file, named in the text.
  - **[inferred]**: follows from what was read, but was not traced to the end.
  - **[not read]**: open.

## At a glance

- **An ingredient that requires a grade is small and works almost everywhere the pack crafts.** NeoForge lets a mod register its own kind of ingredient. Every recipe type the pack uses stores a vanilla `Ingredient` or NeoForge's `SizedIngredient`, and each matches by calling the ingredient's own test on the whole stack, data included. That covers vanilla, KubeJS, Create and Multiblocked2.
- **There are two traps:**
  - The ingredient must say it is "not simple", or vanilla's shapeless matching looks at the item alone. Create's basin index also lists a simple ingredient only under its example items, though the basin still runs the real test afterwards.
  - It must list example stacks, or JEI and EMI drop the recipe. A fluid ingredient must list example fluids too, or Create's basin never considers the recipe.
- **Where it may be used is the author's call.** The settled call "a designed recipe runs only in our own places" may cover recipes that only *demand* a grade. If it does, the ingredient is used only in the pack's own recipes and machines, even though it would also work in a vanilla furnace or a Create machine (question 5).
- **A fluid ingredient works the same way** in Create and Multiblocked2, which both use NeoForge's fluid ingredients. A script can only write one through a helper that Qualia supplies, since KubeJS turns no plain object into a fluid ingredient.
- **"The first match wins" bites only when a graded recipe has an ordinary twin with the same items.** Even then it can be avoided with data: the twin asks for the opposite grade. Which recipe a station picks otherwise depends on things a pack maker cannot set, except in Multiblocked2 (a priority) and, for a player at a crafting table or furnace, Polymorph (a chooser).
- **The players see EMI.** EMI wraps every JEI plugin through its built-in JEMI layer, and that is how Create's recipes reach it. So one EMI plugin reaches every recipe, Create's included, while a JEI plugin would show nowhere in this pack.
- **EMI lets a mod draw text over any recipe** (a "recipe decorator"). The API is marked experimental, and it is switched off unless EMI's `show-recipe-decorators` setting is on. The pack ships that setting on.
- **A carry rule cannot describe itself in a viewer today.** Carry rules live on the server only, and the viewer runs on the client.

---

# The ingredient

## An item ingredient that requires a grade

### The mechanism: NeoForge's custom ingredients

- **A mod implements `net.neoforged.neoforge.common.crafting.ICustomIngredient`** and registers an `IngredientType` for it in `NeoForgeRegistries.INGREDIENT_TYPES`. **[read]**
  - `ICustomIngredient` has four methods: `test(ItemStack)`, `getItems()`, `isSimple()` and `getType()`, plus a default `toVanilla()`.
  - `IngredientType` is a record of a `MapCodec`, with an optional `StreamCodec`.
- **NeoForge patches vanilla's `Ingredient`** to hold one custom ingredient (`customIngredient`), and every recipe holds an `Ingredient`. **[read]**
  - `Ingredient.test(stack)` hands the whole stack, data components included, to `ICustomIngredient.test`.
  - `Ingredient.isSimple()` returns the custom ingredient's `isSimple()`.
- **In a recipe's JSON** the ingredient is an object with a `"type"` key. **[read]**
  - `CraftingHelper.makeIngredientMapCodec` dispatches on `INGREDIENT_TYPES.byNameCodec()` through `NeoForgeExtraCodecs.dispatchMapOrElse`, whose key string is `type`.
  - Anything without a `type` is read as an ordinary item or tag.
- **A sketch of a Qualia ingredient** (the field names are for the sketch to settle):

  ```json
  { "type": "qualia:quale", "items": "minecraft:iron_ingot", "quale": "<pack>:purity", "at_least": 90 }
  ```

- **An ingredient type is not a recipe type.** It adds no recipe, block or item, and names no pack content. I read the brief's rule ("no recipe type ... is defined in the mod") as allowing it. The author may read it otherwise; question 1 asks.

### Why NeoForge's own data ingredient does not do

NeoForge 21.1.265 already has `neoforge:components` (`DataComponentIngredient`), with three fields: `items`, `components` and `strict`. Its test is a `DataComponentPredicate`, which is component **equality**. **[read]**

- **It cannot say "at least 90".**
- **Its "exactly" does not work either:** it would compare the whole `qualia:values` map, so a second quale on the stack breaks the match.
- **Its fluid twin, `DataComponentFluidIngredient`,** has the same limit.

### Two settings an ingredient must get right

**1. It must say it is not simple (`isSimple()` false).**

- Vanilla's shapeless recipe keeps an `isSimple` flag. When every ingredient is simple, it matches through `StackedContents`, which counts items by kind and ignores their data. **[read]** Otherwise it uses NeoForge's `RecipeMatcher.findMatches`, which calls each test. **[read]**
- Create's basin index (`RecipeTrie.createRecipe`) treats a non-simple item ingredient as "could be anything" (`Universal`), whatever `getItems()` returns. It indexes a simple one under `getItems()`'s items, only to pick candidates: `BasinRecipe.apply` still runs `Ingredient.test` on each stack. **[read]** So in the basin, "not simple" or a complete list of example items is enough. Not simple is the safer of the two.

**2. It must list example stacks (`getItems()` not empty).**

- JEI's `CategoryRecipeValidator` drops a recipe with an ingredient whose `getItems()` is empty. **[read]**
- EMI turns an empty list into `EmiStack.EMPTY`. **[read]**
- Vanilla's `Ingredient.hasNoItems()` is true for an empty list, and KubeJS's `IngredientComponent.isEmpty` uses it. What KubeJS does with such an ingredient is **[not read]**.
- **What the examples hold is a choice.** They can be the plain items, or the items carrying the threshold value. Carrying the value lets the item tooltip, which already shows qualia in both viewers (see "Display"), show "Purity: 90" on the recipe's slot.
- **The catch with carrying the value:** `Ingredient.getItems()` computes its array once and keeps it (`itemStacks`). **[read]** Writing a value needs the quale's definition. On a client, the recipes may arrive before Qualia's definitions channel; whether they do is **[not read]**. In that case the first answer would be the plain items, and it would stay plain.

### Which tests it should offer

**Recommended: the shape's own tests, as `qualia:quale_is` has them** (`at_least`, `at_most`, `exactly`, and `has` on labels), several ANDed together in one ingredient ("purity at least 90 and cut exactly clean").

- **Such a test reads only the stack and the definitions, so it is a pure function of the stack.**
  - Qualia's `QualiaCore.read(stack, quale)` needs no level. **[read]**
  - `QualiaCore` already picks the server's or the client's definitions by the calling thread (`threadIsClient`, NeoForge's `EffectiveSide`). **[read]**
  - So the same stack gets the same answer on the server, on a client and at any time.

**Not sound: "any Heddle condition on the stack".**

- **A Heddle condition needs a level.** It runs in a `RuleContext`, built with `RuleContext.of(Level)`, while `Ingredient.test(ItemStack)` is handed no level. **[read]**
- **Its answer would change with the world.** A condition can ask the time, the weather or a biome, through 0.5.0's vanilla bridge. A recipe would then match or not from tick to tick.
- **Client and server would disagree.** Viewers and the recipe book test on the client, with their own level.
- **Several places keep the last recipe and try it first,** so a stale answer would stick:
  - vanilla's crafting table (`RecipeManager.getRecipeFor` with a hint **[read]**);
  - the furnace (`RecipeManager.createCheck` **[read]**);
  - Create's millstone (`lastRecipe` **[read]**).
- **The safe home for such conditions is elsewhere:** a carry rule, an outcome, or a machine's script. Each runs once, on the server, with a level.

**One test should be added: a plain-stack test.** It would match a stack that stores no value for the quale, or one below a value. It is what an ordinary twin needs (see "The first match wins"). `at_most` already does it for ordered shapes. A labels quale has no "lacks" test today.

**Edge cases:**

- An ingredient naming a quale that is not declared should match nothing and log once, as `quale_is` does.
- A client whose definitions have not arrived yet would see no match. That affects only the client's own checks, such as the recipe book's highlight. **[inferred]**

### Sync, and a game without Qualia

- **The registry is synced.** `INGREDIENT_TYPES` is built with `RegistryBuilder.sync(true)`. **[read]**
  - A client without Qualia cannot join a server with it. That is already true today through Qualia's network version.
  - An `IngredientType` built with only a codec has its stream form made from the codec. **[inferred** from the record's two constructors**]**
- **A server without Qualia** cannot parse a recipe that uses the ingredient, and drops it with an error in the log. **[inferred]**
  - A pack that may run without Qualia wraps such a recipe in NeoForge's `neoforge:conditions` with `neoforge:mod_loaded`.
  - In a KubeJS script, `Ingredient.CODEC` throws when the script runs.

### In a KubeJS script

- **A plain object is read as a custom ingredient.** `IngredientWrapper.wrapResult` turns it into a map and parses it with `Ingredient.CODEC` (installed bytecode). **[read]** So `{type: 'qualia:quale', ...}` works anywhere a schema field is an `ingredient`:
  - vanilla `cooking`, `crafting_shaped` and `smithing_transform`, read in the clone's schema files **[read]**;
  - `crafting_shapeless` **[inferred**: not opened**]**;
  - every Create schema **[read**, KubeJS Create jar**]**.
- **Multiblocked2's builder** takes a `SizedIngredient` (`inputItems(SizedIngredient...)`). Whether KubeJS's `SizedIngredientWrapper` turns an object with `type` and `count` into one is **[not read]**. `Ingredient.of(ingredient, count)` makes one from an ingredient. **[read]**
- **Optional helper:** `Qualia.ingredient(item, quale, test, value)` in scripts. It is a convenience for items, and the only way for fluids (next section).

**Cost: small.** One class with its codec, registered in Qualia's constructor, plus JUnit tests of the test. The test world's H12 needs a row per recipe type claimed.

## The same for a fluid ingredient

- **Fluid ingredients are an abstract class, not an interface.** `net.neoforged.neoforge.fluids.crafting.FluidIngredient` has `test(FluidStack)`, `generateStacks()`, `isSimple()`, `getType()`, `hashCode()` and `equals()`.
  - A mod subclasses it and registers a `FluidIngredientType` in `NeoForgeRegistries.FLUID_INGREDIENT_TYPES`, which is also synced. **[read]**
  - It reaches recipes as `SizedFluidIngredient(FluidIngredient, amount)`, whose `test` is the ingredient's test plus an amount check, on the whole `FluidStack`. **[read]**
- **Vanilla has no fluid recipes.**
- **Create** holds `SizedFluidIngredient`s. Its flat form carries `type`, the type's fields and `amount` in one object (`CreateCodecs.FLAT_SIZED_FLUID_INGREDIENT_WITH_TYPE`), so a custom type parses. **[read]**
  - The basin (`BasinRecipe.apply`) tests each tank's whole stack. **[read]**
  - The spout (`FillingBySpout`) tests the fluid it holds. **[read]**
- **Multiblocked2** holds `SizedFluidIngredient`s (`FluidRecipeCapability`, `FLAT_CODEC`) and tests each tank's stack (`FluidTankCapabilityTrait`). **[read]**
- **One trap: `generateStacks()` must list the fluids it accepts.** Create's basin index builds a fluid's entry from those stacks without asking `isSimple()`. An empty list means the recipe is never a candidate. **[read]**
- **Scripts cannot write it as an object.** KubeJS's `FluidWrapper` turns only a fluid stack, a fluid, a fluid ingredient object, a sized one, or a string into a fluid ingredient; it has no map or codec path (installed bytecode). **[read]** So the ways in are:
  - a Qualia helper that returns a Java `FluidIngredient`;
  - or `event.custom({...})` with the recipe's raw JSON.
- **Viewers show no data on fluids.** Neither EMI's nor JEI's fluid tooltip draws a component line, and NeoForge has no fluid tooltip event. **[read]** So a fluid's demand can be told only by the viewer text in the second half.

**Cost: small** for the type. **Small** for the script helper.

## In which recipe types it works as written

"Works" means: the recipe parses with the ingredient, and its match calls the ingredient's own test on the whole stack.

| Recipe type | Works | How I know |
|---|---|---|
| Vanilla shaped crafting (and the crafter block) | Yes | `ShapedRecipePattern.matches` calls `Ingredient.test` per cell **[read]**; the crafter uses the same lookup **[inferred]** |
| Vanilla shapeless crafting | Yes, if not simple | `ShapelessRecipe`: `RecipeMatcher.findMatches` when any ingredient is not simple, `StackedContents` (items only) otherwise **[read]** |
| Smelting, blasting, smoking, campfire | Yes | `AbstractCookingRecipe.matches` calls `Ingredient.test` **[read]** |
| Smithing (transform) | Yes, for the template, base and addition | `SmithingTransformRecipe.matches`: three `Ingredient.test` calls **[read]** |
| Stonecutting | Yes | `SingleItemRecipe` holds one `Ingredient` **[read]**; the stonecutter's `matches` **[inferred]** |
| KubeJS `event.shaped`, `event.shapeless` and `.modifyResult` (`kubejs:shaped`, `kubejs:shapeless`) | Yes | Their ingredient fields are KubeJS's `ingredient` component (`Ingredient.CODEC_NONEMPTY`) **[read]**; the KubeJS classes extend the vanilla ones **[inferred]** |
| Create pressing, milling, crushing, cutting, splashing, haunting, emptying, sandpaper polishing | Yes | Each `matches` is `ingredients.get(0).test(stack)` **[read]**: `PressingRecipe`, `MillingRecipe`, `CrushingRecipe`, `CuttingRecipe`, `SplashingRecipe`, `HauntingRecipe`, `EmptyingRecipe`, `SandPaperPolishingRecipe`, all storing `ProcessingRecipeParams.ingredients` read with `Ingredient.CODEC` |
| Create fan smoking and blasting | Yes | They look up the vanilla cooking recipes **[read]** |
| Create deploying, item application (deployer and by hand) | Yes, target and held item | `ItemApplicationRecipe.matches`; `ManualApplicationRecipe` **[read]** |
| Create filling (spout) | Yes, item and fluid | `FillingRecipe.matches`, `FillingBySpout` **[read]** |
| Create mixing, compacting, basin | Yes, if not simple (or with complete example items); a fluid ingredient needs example fluids | `BasinRecipe.match` tests each slot's stack; the index rules above **[read]** |
| Create mechanical crafting | Yes | `MechanicalCraftingRecipe.matchesSpecific` calls `Ingredient.test` per cell **[read]** |
| Create sequenced assembly | Only the first step's ingredient | Later steps match the transitional item and the recipe ID (`SequencedAssemblyRecipe.appliesTo`), and the input's data is lost at the first step **[read]** |
| Create conversion | Unknown | **[not read]** |
| Multiblocked2 items and fluids | Yes | `ItemSlotCapabilityTrait` and `FluidTankCapabilityTrait` call `ingredient().test(stack)` **[read]**; its lookup index skips a custom ingredient, so such a recipe is always tried **[read]** |
| The pack's scripts today | Covered | `server_scripts` write shaped, shapeless, smelting, blasting, and Create crushing, mixing, pressing, cutting and compacting (counted 2026-12-03) |

## Works there, but may it be used there?

The table above says where the ingredient works. Where the pack may *use* it is a settled call, not a mechanism:

- **The call:** "A designed recipe runs only in our own places" (the gameplan, "What those calls opened", 1). Our own places are Hand and Hearth, a stint, a Multiblocked2 script, and a KubeJS callback on a crafting-grid recipe of the pack's own. "A vanilla furnace, the crafting grid and Create's machines give plain results," and a hook into Create is written only in the Create compatibility mod.
- **One reading: the call is about results.** A recipe that only demands a grade still gives a plain result, so it breaks nothing the call protects. On this reading, a vanilla smelting recipe or a Create pressing recipe that needs purity 90 is allowed. It keeps nothing, and its viewer text says so.
- **The other reading: any recipe that reads a quale is "designed for Qualia".** Then the ingredient is used only in the pack's own places (KubeJS crafting-grid recipes, Multiblocked2 machines, later Hand and Hearth). In Create it waits for the Create compatibility mod.
- **The session's lean: the first reading.** It is the one that fits a pack maker's expectations ("needs a good ingot" anywhere), and it costs nothing extra, since the ingredient works everywhere already. But the call is the author's, so it is question 5.
- **It decides the tests.** H12 tests the ingredient only in the places it may be used. Under the second reading, that is the crafting grid (vanilla and KubeJS recipe types) and Multiblocked2, for items and fluids.

## The first match wins

"The ordinary recipe matches a graded stack too" (the gameplan's second round). It matters only when the pack has **two recipes of one type that accept the same items**, a graded one and an ordinary twin. A recipe that requires a grade and has no twin never loses: a stack below the grade simply makes nothing.

Who wins, by station:

| Station | Who wins | Evidence |
|---|---|---|
| Vanilla crafting table, crafter | The recipe used last, if it still matches. Otherwise the first in the recipe manager's list | `RecipeManager.getRecipeFor(type, input, level, hint)` tries the hint, then `byType(type).stream().filter(matches).findFirst()` **[read]**. The list comes from a `HashMap` of recipe IDs, so its order is stable but no pack maker sets it (`SimpleJsonResourceReloadListener` fills a `HashMap` **[read]**; the order that follows **[inferred]**) |
| Furnaces | The last recipe, then the first in the list | `RecipeManager.createCheck` **[read]** |
| With Polymorph (installed) | The player chooses, at a crafting table, a smithing table and furnaces | Its mixins on `CraftingMenu` and `SmithingMenu`, and a furnace accessor **[read**: class names only**]** |
| Create's single-input machines, fans, deployers, spout, sequenced assembly | The first in the list | Through `RecipeManager` **[read]**. The deployer ranks sequenced assembly (100) over deploying and application (50) **[read]** |
| Create's basin (mixer, compactor) | The recipe with the most item ingredients; ties unspecified | `getMatchingRecipes` sorts by item ingredient count, descending, and takes the first **[read]** |
| Create's saw | The player cycles through the matches | `recipeIndex` **[read]** |
| Multiblocked2 | The lowest `priority`; ties in load order | `RecipeLookup` sorts by `priority` **[read]** |

**What a pack maker does about it.** Give the twin the opposite test: graded recipe `purity at_least 90`, twin `purity at_most 89`. Then no stack matches both, at every station, with no ordering needed.

- Multiblocked2's `priority` is a second way. It works on no other station.
- **One point for the author (question 2).** A twin that refuses a high-grade stack is a recipe *designed* for Qualia, so the contract's "a recipe not designed for Qualia still accepts a graded input" is not broken. But the plain recipe no longer takes every grade.

**The basin is greedy.** `BasinRecipe.apply` takes, for each ingredient in turn, the first slot that passes, and never backtracks. **[read]** A plain "iron ingot" listed before a graded one can take the graded ingot. Write the strictest ingredient first.

## Automation: feeding a machine a stack that will not match

| Station | A stack its recipe refuses | Evidence |
|---|---|---|
| Hopper into a furnace | Taken into the input slot, which accepts any item, and sits there, blocking the furnace | `AbstractFurnaceBlockEntity.canPlaceItem` **[read]** |
| Create millstone | Refused at intake | `isItemValid` runs the full recipe test **[read]** |
| Create press, deployer, fan on a belt | Passes by untouched | Their belt callbacks look the recipe up first **[read]** |
| Create basin, saw | Accepted, then sits | **[read]** |
| Create crushing wheels | **Accepted and deleted** when no recipe matches | `CrushingWheelControllerBlockEntity.applyRecipe` clears the inventory **[read]** |
| Create filter | "Respect data" off: the item alone. On: exact component equality. No attribute reads a quale | `FilterItemStack` **[read]** |
| Create funnel | Moves whatever its filter slot passes, by the same filter test; it knows nothing of the recipe downstream | `FunnelBlockEntity` holds a `FilteringBehaviour`, whose `test(stack)` uses the filter **[read]**; that it calls `FilterItemStack` **[inferred]** |
| Multiblocked2 input | Takes anything its slot filter allows; the filter is items or tags, not the recipe | `ItemFilterSettings` **[read]** |

- **So a station fed from mixed stock stalls on the first stack its recipe refuses,** or, at Create's crushing wheels, destroys it.
- **This is not new.** A plain recipe meeting the wrong item does the same.
- **The fix is routing.** The filter that reads "this quale at least X" is the compatibility hook the contract already places in phase 2b. Until then, a Create filter set to respect data matches one exact value.
- **Not this segment's.**

---

# What a recipe keeps and demands, shown

## Which viewer the players open

**EMI is the one players see.** **[read]**

- **EMI 1.1.24 contains JEMI** (`dev.emi.emi.jemi.JemiPlugin`, both a JEI and an EMI plugin):
  - It replaces JEI's screens with EMI's own.
  - It turns every JEI recipe category into an EMI one, except where a mod has its own EMI plugin.
- **The author's log of 2026-12-03** shows `[EMI] Loading plugin from jemi` and 162 `[JEMI] Collecting data for ...` lines, Create's categories among them.
- **Create ships a JEI plugin and no EMI plugin,** so its recipes reach the player only through JEMI.

## What each viewer lets a mod add to a recipe it does not own

### EMI

- **A recipe decorator, the one fitting hook.** Interface `dev.emi.emi.api.recipe.EmiRecipeDecorator`, `decorateRecipe(EmiRecipe recipe, WidgetHolder widgets)`, registered from an `EmiPlugin` with `EmiRegistry.addRecipeDecorator(...)` (every category, or one). **[read]**
  - It runs after the recipe's own widgets, for every recipe, JEMI's wrapped Create recipes included (`RecipeDisplay`). **[read]**
  - It can add text, a tooltip over an area, a texture or a drawing.
  - It sees the recipe, so it can write per recipe: "Keeps purity", "Needs purity 90 or more".
  - The real recipe ID comes from `getBackingRecipe().id()`, because a JEMI recipe's own `getId()` is rewritten to `jei:/...`. **[read]**
  - **Two limits:**
    - It is marked `@ApiStatus.Experimental`.
    - It runs only when `EmiConfig.showRecipeDecorators` is on, whose default is "in a development environment only" (`RecipeDisplay` checks it **[read]**). The pack's tracked `minecraft/config/emi.css` sets `show-recipe-decorators: true` (line 478) **[read]**. A player of Qualia outside this pack would see nothing unless they turn it on.
- **A tooltip line on an existing slot** has no API. A decorator could cast `WidgetHolder` to EMI's internal `WidgetGroup` and append to its `SlotWidget`s. **[inferred**, not run**]** It is internal, so it is fragile.
- **An icon on a slot** has no API either. The decorator draws at coordinates it works out itself.

### JEI

- **A category decorator.** `IRecipeCategoryDecorator<T>` (`draw`, `decorateTooltips`) is registered per recipe type in `registerAdvanced`. There is no form for every type. **[read]**
  - Its tooltip hook is not called while a slot is hovered.
  - Create's recipe types would need Create's classes named.
- **In this pack it never shows:** JEMI draws JEI categories itself and calls no JEI decorator (no `decorat` in `jemi/`). **[read**, a grep; **inferred** from code, not seen in game**]**
- **It would matter only to a player with JEI and no EMI.**

### What a custom ingredient shows by default

**Both viewers show the stacks `Ingredient.getItems()` returns, data components kept:**

- EMI's `EmiIngredient.of(Ingredient)` makes an `ItemEmiStack` with the stack's component patch and keeps distinct stacks as a list. **[read]**
- JEI adds every stack. **[read]**
- Create's own JEI layout merges ingredients with identical `getItems()` into one slot with a count (`ItemHelper.condenseIngredients`), so two thresholds over the same items look like one. **[read]**
- Multiblocked2's slots show `getItems()`. **[read]**

**The item tooltip already flows through Qualia.** In both viewers a slot's item tooltip is `ItemStack.getTooltipLines`, which fires NeoForge's `ItemTooltipEvent`, where Qualia adds its lines. **[read]**
- So example stacks that carry the threshold value would show "Purity: 90 ▲" in the slot for free.
- What that line cannot say is "or more". The tooltip sees the stack, not the recipe.

**Fluids show no qualia in either viewer** (above).

**A graded ingot and a plain one are one entry by default** in both viewers' lookups. Pressing U on either lists the same recipes.
- EMI: `ItemEmiStack.getKey()` is the item and its default comparison ignores data. **[read]**
- JEI: no subtype interpreter for an ingot. **[read]**
- Splitting them (`EmiRegistry.setDefaultComparison`, a JEI `ISubtypeInterpreter`) would apply to every recipe of that item, so a plain recipe would stop listing a graded ingot as a use. Not recommended.

## How a carry rule would describe itself

- **Carry rules are not on the client.** They load from `data/` on the server. Qualia's two sync channels carry the quale files (`qualia:definitions`) and the item effect files (`qualia:effect_files`), not carry rules. **[read]** A viewer runs on the client, so it needs a third channel. One way: per recipe ID, the rule's source, or lines already made, which would come out in the server's language.
- **Third channel = network version 4,** so a 0.7.0 client could not join a 0.8.0 server.
- **The text is generated from the rule** by one new function in `display/Lines.java`, beside the value lines, so there is still one formatter. Examples:
  - "Purity: lowest of the raw iron, less 5";
  - "Grit: set to fine";
  - "Purity: from the ore".
- **A demand line** ("Purity: 90 or more") is made by the same function from an ingredient's test. It uses the threshold's band colour and triangle, so a demand reads like a value.
- **Matching rules to recipes:** a carry rule's `target` is a recipe ID, and the decorator gets the recipe ID from `getBackingRecipe().id()`.
  - Multiblocked2's own EMI category (`MBDRecipeTypeEmiCategory`) is **[not read]** for what `getBackingRecipe` gives. EMI's default looks the ID up in the recipe manager. **[inferred]**
- **Finding a recipe's demands:**
  - **Item ingredients:** `Recipe.getIngredients()` lists them, for vanilla and Create alike. **[inferred**: vanilla's is standard; Create's `ProcessingRecipe` keeps them there **[read]]**
  - **Fluid ingredients** sit in each mod's own fields (Create's `fluidIngredients`, Multiblocked2's capability map), so reading them by name would name those mods.
  - **A way that names no mod:** encode the recipe with its own serializer's codec to JSON and look for `"type": "qualia:..."` objects.
    - Clients already hold every recipe (vanilla 1.21.1 sends them), so this can run on the client when recipes arrive. **[inferred]**
    - The risk is a serializer whose codec fails to encode. That recipe would get no line and a log entry.

## Is supporting both viewers worth it?

**No, EMI only.** The pack's players see EMI, and JEMI calls no JEI decorator, so a JEI plugin here would be code nobody sees.

- For publishing, a JEI-only player is a real audience. A JEI decorator must be registered per recipe type, and naming Create's types would put Create's classes into Qualia.
- So JEI support, if wanted, is a later item. I recommend it waits until a publish is in view.

## Where the code lives

**In Qualia, behind an optional dependency, as its KubeJS and Jade code is.** By the gameplan, separate compatibility mods are only for code with mixins, and for Create, Dynamic Trees and AgriCraft. An EMI plugin has no mixin and names no pack content.

- **The plugin is found by EMI's own scan:** EMI on NeoForge loads every class marked `@EmiEntrypoint` from the mods' scan data. **[read]** Without EMI the class is never loaded.
- **Its classes go under `dev/acemagex/qualia/compat/emi/`,** and nothing outside that package names them (the suite's rule 4).
- **`tools/suite.js` gains EMI** in Qualia's optional mods, and the build compiles against the installed EMI jar, as Heddle does against KubeJS's.
- **Open for the sketch:** the decorator draws with client classes (`GuiGraphics`). The suite's rule puts client-only code under a `client` package, and optional-mod code under `compat/<mod>/`. Whether `tools/suite.js` accepts a `compat/emi/` that is all client code, or needs `compat/emi/client/`, is **[not read]**. If the tool needs changing, that change goes to its own item, not onto B-108's branch.
- **It needs a first-load test** like every client entry point. A headless server never loads it.

---

# What else a pack maker would ask of qualia in recipes

| Ask | Already covered by | Whose |
|---|---|---|
| A result whose grade depends on the inputs' beyond keeping one value (a formula, two qualia mixed) | A carry rule's `number` formula and named inputs (0.4.0) | Built |
| A recipe that consumes more of a poor input | Two recipes with opposite tests and different counts, using this segment's ingredient | This segment (no extra mechanism) |
| A chance by grade (a better ore, more nuggets) | A Multiblocked2 machine's script with Heddle's chance; Create's chances are fixed numbers | Hand and Hearth, phase 3b, for the pack's own stations; nothing in Qualia |
| A catalyst that must be of a grade but is not consumed | This segment's ingredient, where the station has unconsumed inputs: Create's deploying with `keepHeldItem`; Multiblocked2's inputs with a chance of 0 **[inferred]** | This segment |
| A recipe whose result is graded by a score (how well the player did) | Stint, and Hand and Hearth's processes | Phases 2b and 3b |
| A price by grade | The prices hook | Phase 2b |
| A Create filter that reads "this quale at least X" | The compatibility hook the contract names | Phase 2b at the earliest |
| A carry rule on vanilla crafting without a KubeJS callback | Not covered. Today the crafting route is KubeJS's `modifyResult`. A listener on NeoForge's crafted event would grade the result only after it is taken, so the preview would lie **[inferred]** | Not proposed |

---

# The menu

Each item is one line, with its cost and its risk. The author strikes and adds; nothing is designed until then.

## The ingredient

| # | Mechanism | Gives | Cost | Risk |
|---|---|---|---|---|
| **I1** | An item ingredient type (`qualia:quale` or another name), not simple, testing the shape's own tests, several ANDed | "Needs purity 90 or more" in every recipe type the table lists | Small | Low: NeoForge's documented mechanism |
| **I2** | A fluid ingredient type with the same tests | The same in Create's and Multiblocked2's fluid inputs | Small | Low: `generateStacks()` must list the fluids |
| **I3** | A plain-stack test (stores no value / below a value), and `lacks` on labels | The opposite test an ordinary twin needs, so "the first match wins" never bites | Small | Low |
| **I4** | Script helpers `Qualia.ingredient(...)` and `Qualia.fluidIngredient(...)` | Fluid ingredients in KubeJS at all; neater item ones | Small | Low |
| **I5** | Example stacks carry the threshold value | The slot's tooltip shows "Purity: 90" in both viewers with no plugin | Small | Medium: `getItems()` is computed once, and on a client it may run before the definitions arrive, leaving plain examples |
| **I6** | An ingredient that runs any Heddle condition | Time, weather, biome... in an ingredient | Small | **High:** answers change with the world and between client and server, and stations keep the last recipe. Not recommended |
| **I7** | NeoForge's own `neoforge:components` (`DataComponentIngredient`) instead of a Qualia type | Nothing to build | None | **Does not do the job:** equality only, so no "at least", and a second quale breaks "exactly". Not recommended |
| **I8** | Multiblocked2's `priority` to order a graded recipe before its twin | An ordering instead of I3's opposite test, in Multiblocked2 only | None (a recipe field) | Low, but it works at no other station, and among equal priorities Multiblocked2 falls back to load order, which no pack maker sets. Documented beside I3 |
| **I9** | Polymorph (installed) as the player's chooser between a graded recipe and its twin | A player at a crafting table, smithing table or furnace picks the result | None | Low; it covers no machine and no automation. A note in the docs |
| **I10** | `event.custom({...})` with a recipe's raw JSON, as the script route for a fluid ingredient | Fluid ingredients in scripts with no helper | None | Medium: the whole recipe is written by hand, so it skips KubeJS's checks. The fallback if I4 is struck |

## The display

| # | Mechanism | Gives | Cost | Risk |
|---|---|---|---|---|
| **D1** | An EMI recipe decorator that writes a recipe's demands under it, found by encoding the recipe through its codec (no mod named), made by the one formatter | "Needs purity 90 or more" on any recipe, Create's included, for items and fluids | Medium | Medium: experimental API; shows only with `show-recipe-decorators` on (the pack has it on) |
| **D2** | A sync channel for carry rules, and the decorator writing what each keeps | "Purity: lowest of the raw iron, less 5" on the recipe the rule targets | Medium | Low; network version 4 |
| **D3** | Slot tooltips through EMI's internal widget list | The demand on the slot itself | Small | High: internal classes, breaks silently in an EMI update |
| **D4** | Grades as separate entries in EMI's and JEI's lookups | Pressing U on a graded ingot lists only its recipes | Small | High: a plain recipe stops listing graded ingots as uses |
| **D5** | A JEI plugin (decorators per recipe type) | The same for a JEI-only player | Medium (large with Create's types) | Never seen in this pack |
| **D6** | An EMI info page per graded item ("Purity is kept only by the pack's own recipes") | A page the player can open from the item | Small | Low; overlaps the F3+H tooltip line |

## The recommended cut

- **In:**
  - **I1, I2 and I3:** the ingredient for items and fluids, with the opposite test.
  - **I4**, because fluids need it in scripts.
  - **D1 and D2**, as one EMI plugin in Qualia behind an optional dependency, drawing every line through the one formatter.
- **Left out:**
  - **I5:** the decorator says the demand without it, and it carries a caching risk.
  - **I6:** unsound.
  - **I7:** cannot test "at least".
  - **I8, I9 and I10** need nothing built. They go into the docs as notes beside I3 and I4.
  - **D3 and D4:** fragile or harmful.
  - **D5:** unseen in this pack. If publishing needs it, it comes later.
  - **D6:** the tooltip line already says where qualia are lost.
- **Tests:**
  - The ingredient is tested headless in H12 in every recipe type where the author allows it (question 5).
    - Under the first reading: a vanilla shaped, shapeless, smelting and smithing recipe; Create pressing, mixing with a fluid, and filling; a Multiblocked2 recipe with an item and a fluid.
    - Under the second: the crafting grid's recipe types and the Multiblocked2 recipe only.
  - The plugin gets a first-load test and the play stop.

## Questions for the author with the cut

1. **Is an ingredient type allowed in the mod?** It defines no recipe, block or item. It is a new kind of ingredient a pack's recipes may use.
2. **May a twin refuse the grade?** A plain recipe beside a graded one would refuse the high grade (I3), so "a plain recipe accepts any grade" holds only for recipes with no graded twin.
3. **EMI only?** JEI waits until publishing.
4. **Network version 4 for D2?** A 0.7.0 client cannot join a 0.8.0 server.
5. **Where may a recipe demand a grade?** The settled call "a designed recipe runs only in our own places" could mean either of two things:
   - It is about results, so a vanilla furnace or a Create machine may demand a grade and still give a plain result. This is the session's lean.
   - It covers any recipe that reads a quale, so a demand lives only in the pack's own places, and in Create only through the Create compatibility mod.

   The ingredient works everywhere either way. The answer decides which places H12 tests and the docs name.

---

# Addendum, 2026-12-03: I5 solved for real, I6 limited to safe places, and D6

## Why this addendum

The author cut the menu. The plan's session relayed the cut on 2026-12-03:

- **In:** I1, I2, I3, I4, D1 and D2, plus **D6**, which the author added: "Accessible info is good, and d6 adds that easily."
- **Out:** I7 and D4.
- **Notes in the docs only:** I8 and I9.
- **Not now:** I10.
- **Left for later:** D5, the JEI plugin. This also answers question 3 (EMI only) with a yes.
- **Later, as a compatibility mod's feature:** D3.

Two items the author did not accept as out need more evidence before the sketch:

- **On I5:** "Look into how hard it would be to really solve l5. I reckon there's a performant way to keep things in sync and achieve the functionality."
- **On I6:** "Can we not circumvent l6 by limiting it to recipe types that would not have the concerns?"

Questions 1, 2, 4 and 5 are still open with the author.

The sources and marks are the same as in the note above. The new reads are:

- **Vanilla and NeoForge** in bytecode:
  - `PlayerList.placeNewPlayer` and `reloadResources`;
  - `Connection.configureSerialization`;
  - `DataComponentType$Builder` and `DataComponentPatch`;
  - the crafting, smithing and stonecutter menus;
  - `CrafterBlock` and `RecipeCache`;
  - the furnace and campfire block entities.
- **Heddle's** `sync/SyncService.java`.
- **Create 6.0.10's stations**, **Multiblocked2's recipe conditions** and **KubeJS's result callback**.
- **EMI's and JEI's reload triggers** and **EmiAccelerator's cache**.

Three researchers read the mods' parts again. I checked every point a recommendation rests on.

## A. I5: example stacks that show the grade

### A1. Do recipes reach a client before Qualia's definitions?

**No. The definitions arrive first, both at login and after `/reload`.** **[read]**

- **At login,** `PlayerList.placeNewPlayer` does three things in this order:
  1. posts NeoForge's `OnDatapackSyncEvent` (bytecode offset 470-490);
  2. builds the recipe packet (`new ClientboundUpdateRecipesPacket(recipeManager.getOrderedRecipes())`, offset 495-501);
  3. sends that packet.
- **After `/reload`,** `PlayerList.reloadResources` posts the same event, then sends the tags packet, then the recipe packet.
- **Heddle sends during that event.** `SyncService.onDatapackSync` sends every channel, `qualia:definitions` among them, at once inside the event handler, through `PacketDistributor.sendToPlayer`. So the definitions are queued on the player's connection before the recipe packet.
- **The client handles them in that order. [inferred]** One connection delivers its packets in order. Vanilla's game packets are handled on the client's main thread. Heddle registers its payload with NeoForge's default handler thread, which I take to be the main thread too; I did not read that default.
- **Single-player is the same.** The in-memory connection also puts `PacketEncoder` and `PacketDecoder` in its pipeline (`Connection.configureSerialization`, reached from `configureInMemoryPipeline`). **[read]** So the client decodes its own copies of the recipes, with fresh `Ingredient` objects, after the definitions. **[inferred** from the encoders being present**]**
- **The viewers build after the recipes arrive:**
  - EMI rebuilds once both `RecipesUpdatedEvent` and `TagsUpdatedEvent` have arrived (`EmiClientNeoForge`, `EmiReloadManager`).
  - JEI starts or restarts on `RecipesUpdatedEvent` (`StartEventObserver`).
  - Both call `Ingredient.getItems()` during that build. **[read]**
- **EmiAccelerator caches only EMI's index list,** keyed by the mod list. Recipe ingredients' example stacks are never cached. **[read]**

So the risk the first note named does not occur on the client in the normal paths. The first `getItems()` on the client runs after the definitions are in place. Three cases remain:

1. **The server's own copies may compute their examples early.**
   - KubeJS's `IngredientComponent.isEmpty` calls `hasNoItems`, and so `getItems`, while a script writes the recipe. That happens during the recipe load, before Qualia's own reload listener has read the quale files. Qualia adds its listener through `AddReloadListenerEvent`, which runs after vanilla's recipe manager. **[inferred** order**]**
   - On the server, nothing shows those examples. Create's basin treats a non-simple ingredient as `Universal`, and Multiblocked2's index skips custom ingredients. So the stale examples are harmless there.
2. **If the definitions channel fails** (over 64 KiB, or a decoding error), the examples are plain. The same failure also takes away every other qualia line.
3. **If NeoForge changed this order** in a later version, the examples would fall back to plain, a soft failure.

### A2. Making the examples right whatever the order

| Way | How | Cost | Risk |
|---|---|---|---|
| **a. Build the examples on demand from the client's definitions** | `getItems()` writes each example's value with the client's definitions, which A1 shows are already there | None | Rests on the order read in A1; plain examples if it ever changes |
| **b. Work out the stored form from the ingredient's own JSON** | `percentage`: the stored value is the written number. `number` needs the decimals from the quale file; `levels` and `labels` need the file's list | Small | **Not general:** only `percentage` can do without the definition |
| **c. Send the resolved value with the ingredient** | The ingredient's stream codec carries one stored whole number per test. The server works it out when it sends the packet, after its own definitions are loaded. The client builds the examples from those numbers and needs no definitions at all | Small: one number per test, in the packet | Low. It removes the order question entirely. The client writes the component directly; Qualia is still its only writer |
| **d. Send the definitions earlier, in the configuration phase** | A NeoForge configuration task carries the definitions before play starts | Medium | **Changes Heddle,** whose channel sends them, which this segment may not do. And `/reload` has no configuration phase, so it would still need the current path. Not recommended |
| **e. Throw away the vanilla cache when the definitions change** | Clear `Ingredient.itemStacks` | Small | **Needs reflection or an access transformer:** the field is private in NeoForge's patched `Ingredient`, which has no method to clear it (no `invalidate` in 21.1.265's method list **[read]**). Not needed after A1 |
| **f. Ask the viewers to reload** | `EmiReloadManager.reload()` is `public static`, but not in EMI's API package; JEI's API has no reload | Small | It rebuilds everything, and it is not API. Not needed after A1 |

### A3. What the tooltip can then say

**With ways a or c, the example carries the value, so the tooltip shows "Purity: 90 ▲".** That is the value itself, not "or more".

**For "90 or more", the example can carry a marker the tooltip reads instead: a second data component, `qualia:demand`.**

- **What the marker holds:** the ingredient's tests, each as its quale, its test name and its value as written. That is enough to draw "Purity: 90 or more ▲" through the one formatter, with the band colour and triangle of 90.
- **It is never saved.**
  - `DataComponentType.Builder` sets `persistent(codec)` and `networkSynchronized(streamCodec)` separately. **[read]** A component built with only the second is "transient".
  - `DataComponentPatch`'s codec skips transient types when it saves. **[read]**
  - So the marker reaches clients in packets, but it never reaches a save file.
- **It needs no definitions when the examples are made,** only the ingredient's own JSON. The definitions are read when the tooltip is drawn, when the player hovers, long after login. The order question goes away without way c.
- **Where it can leak into real stacks:** a player in creative mode, or with EMI's cheat mode on, can take an example stack from the viewer. That stack carries the marker, so it shows a "needs" line. It also stacks apart from plain ingots, because the components differ. Since the marker is transient, it is gone the next time the world loads; within the session it stays.
  - With the marker alone, and no value on the example, the cheated stack is a plain ingot in every rule.
  - Qualia could also strip the marker from a stack entering a player's inventory. That is one more listener, and it is probably not worth it.
- **Fluids gain nothing from it:** neither viewer draws a component line on a fluid. A fluid's demand stays with D1.

### A4. Recommendation

**Examples that carry the marker alone (way A3).** The tooltip says what the recipe demands ("Purity: 90 or more") rather than an example value. Building the examples needs no definitions, so it does not depend on the order in A1, and the marker never reaches a save file.

- Way c is the fallback if the author would rather have the value itself on the example.
- **What it adds to the tests:**
  - plain Java tests of the marker's codec, and that the type is transient;
  - in H12, one row reading an ingredient's examples and finding the marker;
  - in H12, one row that saves a marked stack and loads it back plain.
- **What it adds to the play stop:**
  - hover an item demand's slot in EMI and read "90 or more";
  - take an example stack in creative, leave and rejoin the world, and see the marker gone.

## B. I6: a Heddle condition, only where it is safe

The three concerns from the first note were:

- **(a)** `Ingredient.test` gets no level;
- **(b)** clients test recipes with their own level;
- **(c)** some stations keep a recipe or an answer and never test it again.

Concern (a) rules out an ingredient as the home for a Heddle condition everywhere: an ingredient never gets a level. So the question becomes whether some other part of a recipe or a station can carry a condition.

### B1. Station by station

| Station | Does the match get a level? | Server only? | Keeps a recipe or answer without testing again | Tested on a client |
|---|---|---|---|---|
| Vanilla crafting table | Yes, `Recipe.matches(input, level)` | The result is worked out on the server only (`slotChangedCraftingGrid` checks `isClientSide`) **[read]** | The result is worked out when the grid changes and stays until it changes again, so a condition that turns false leaves the result takeable **[read]** | EMI's `CraftingResultSlotMixin` runs `getFirstMatch` on the client after a craft, for its history **[read]** |
| Vanilla crafter block | Yes | Server | **Yes:** `CrafterBlock.RECIPE_CACHE` returns a cached recipe whenever the input stacks equal an earlier input, without calling `matches` (`RecipeCache.get`, `Entry.matches` compares stacks) **[read]** | No |
| Furnaces, campfire | Yes | Yes (`serverTick`, `cookTick`) | No: `CachedCheck.getRecipeFor` runs `matches` again on every tick it is asked **[read]** | No |
| Smithing table | Yes | **No:** `SmithingMenu.createResult` has no client check, so the client predicts the result with its own level **[read]** | No | Yes |
| Stonecutter | Yes | **No:** `StonecutterMenu.setupRecipeList` runs on both sides **[read]** | No | Yes, and EMI's stonecutter + button too |
| Create press, millstone, crushing wheels, mechanical crafter | Yes, but Create's own `matches` ignores the level | Yes | The crushing wheel sets its duration once; the crafter decides once when its countdown ends | No |
| Create saw | No: it tests only `ingredients.get(0).test(stack)` | Mostly; `start()` may run on the client | `recipeIndex` is saved | Maybe |
| Create fans | Yes | Yes | **Yes:** once an item has started, `FanProcessing` skips the test (`Time >= 0`), and a belt item's `-1` stays | No |
| Create deployer | Yes, through `DeployerRecipeSearchEvent` | Yes | No | No |
| Create manual item application, item drain, sandpaper | Application: no `matches` and no level. Drain and sandpaper: yes | **No:** each runs on the client too (the click event, the drain's belt crossing and its renderer, `SandPaperItem`) | No | Yes |
| Create spout | Yes | Yes | Tested at the start and the finish only | No |
| Create mixer, compactor (basin) | **No:** `BasinRecipe.matches` returns false; the basin tests ingredients, heat and the filter only | Yes | **Yes:** `currentRecipe` is kept for the whole run, and at the end only the ingredients and heat are checked again | No |
| Multiblocked2 machine | Through its recipe conditions (below) | Yes: conditions are tested in `RecipeLogic.serverTick` | No: tested at the start, on every tick of a run, and before a recipe repeats | None found |

### B2. Is the right home a condition on the recipe or the machine, not an ingredient?

**Yes, and only Multiblocked2 has one built in.**

- **Multiblocked2: a recipe condition. Clean.**
  - A condition is a subclass of `com.lowdragmc.mbd2.api.recipe.RecipeCondition`. Its `test(MBDRecipe, RecipeLogic)` reaches the machine, and so its level and position, through the logic (`RainingCondition` does). **[read]**
  - It is tested when a run starts, on every tick of the run, and before a recipe repeats (`MBDRecipe.checkConditions`, from `RecipeLogic`). When it fails mid-run, the machine waits; it does not abort. **[read]**
  - A mod adds one with LDLib2's `@LDLRegister(name = ..., registry = "mbd2:recipe_condition")`. LDLib2 finds the class in every mod's scan data. **[read]**
  - A recipe lists it under `recipeConditions`, and a KubeJS script adds it with `MBDRecipeJS.addCondition(...)`. **[read]**
  - Multiblocked2's own recipe screen draws each condition's `getTooltips()`, if the recipe type's layout has a `@condition` element. Whether the default layout has one is **[not read]**.
  - **"Requires a Heddle condition" there** would be one condition type holding a Heddle rule, run with a context of the machine's level, position and stored inputs.
  - **Three risks:**
    - The codec turns an unknown condition type into a day-time condition without a word (`createCodec`'s `orElseGet(DayTimeCondition::new)` **[read]**). A misspelled type is silently wrong.
    - LDLib2 is also present without Multiblocked2 in some packs: Photon uses it, and this pack has both. If LDLib2's scanner loads a class that extends a Multiblocked2 class while Multiblocked2 is absent, the class fails to load. Whether the scanner filters by the registry name before loading the class is **[not read]**.
    - It names Multiblocked2's classes. By the suite's rules that means an optional dependency in a `compat/mbd2/` package; Qualia's KubeJS and Jade code sit the same way.
- **A KubeJS callback on a crafting-grid recipe of the pack's own: not clean.**
  - `ServerEvents.modifyRecipeResult` runs after the recipe has already matched. It can return an empty stack, but its event holds only the grid: no level, no player and no position (`ModifyCraftingItemKubeEvent`). **[read]**
  - A script could read the overworld's time through the server, but not where the crafting happens.
- **Create: nothing per recipe.**
  - Beyond its ingredients, a Create recipe has only a heat requirement (basin recipes only, read from the burner), `processing_time`, `keep_held_item`, and the "not in automation" markers (`_manual_only`, `create:automation_ignore`). **[read]**
  - The hooks a mod could use are `DeployerRecipeSearchEvent` (the deployer only) and new fan processing types (`FanProcessingType.canProcess(stack, level)`). Both belong to the Create compatibility mod.
- **Vanilla: nowhere.** Only a recipe's own `matches` sees a level, and only for a recipe class of its own, that is, a new recipe type. The rules keep recipe types out of the suite's mods.

### B3. What the viewer can say about such a recipe

D1 can describe a condition the client cannot run, if the condition can describe itself ("only at night").

- **Heddle has no describer today.** Its `Condition` has `test` and `source`, and its `Verdict` carries a reason only when a test fails. Neither gives text without running the rule. **[read]**
- So "only at night" needs a describer per rule type in Heddle, the same gap Qualia's contract already names for other mods drawing qualia lines ("How do other mods draw qualia lines without naming Qualia?").
- **On Multiblocked2's own screen,** a condition type's `getTooltips()` would show its text, whatever Heddle can say.

### B4. Which places are clean, and the recommendation

- **Clean:** Multiblocked2 machines, through a recipe condition. It gets a level and a position, runs on the server only, is tested every tick of a run, and is not cached.
- **Clean but out of reach:** vanilla furnaces and campfires get a level on every test, but a condition there could only sit in the recipe's own `matches`, which needs a recipe type of the mod's own.
- **Not clean:**
  - the crafting table (its result goes stale) and the crafter (cached);
  - the smithing table and the stonecutter (tested on the client);
  - every Create station: no level in the basin; caches in the fans and the basin; client tests in the drain, sandpaper and manual application; nothing per recipe.

**Recommendation: not in this segment.**

- **The one clean home is not an ingredient, and not really Qualia's.** It is a Multiblocked2 recipe condition that runs any Heddle rule, and it is useful for conditions with no quale in them at all.
- **It needs a Heddle describer before a viewer can show it,** and Heddle stays as it is in this segment.
- **Its natural times:**
  - Hand and Hearth's processes in phase 3b, which own their conditions;
  - or a small item after the review round: a Multiblocked2 condition type, with the describer added to Heddle beside it.
- **Cost:** medium. **Risk:** low, once the LDLib2 scanner's behaviour without Multiblocked2 is read.
- **For a quale on a Multiblocked2 recipe,** I1 and I2 already cover it, since Multiblocked2's ingredients test the whole stack.

## The recommended cut, after the author's first answers

**The ingredient:**

- **I1 and I2.**
- **I3.**
- **I4.**
- **I5 as the demand marker (A4):**
  - examples that carry a transient `qualia:demand` component;
  - the tooltip draws "Purity: 90 or more" from it, through the one formatter;
  - no definitions needed when the examples are built;
  - way c is the fallback, if the value itself should be on the example.

**The display:**

- **D1 and D2,** as before.
- **D6, an EMI info page per graded item.**
  - EMI's `EmiInfoRecipe(List<EmiIngredient>, List<Text>, id)` makes a text page for chosen items, registered from the same plugin as D1 (`EmiRegistry.addRecipe`). **[read]**
  - **Which items:** every item a Qualia ingredient names, found by D1's scan of the recipes, and every item a carry rule's output names (from D2's synced rules). A carry output given by tag counts every item in the tag.
  - **What each page says, one block per quale that the item can carry:**
    - The quale's name in its colour, through the one formatter.
    - Its shape in words, such as "a percentage, 0 to 100" or "rough, fair, clean".
    - Its bands, each range in its colour and with its triangle.
    - "Kept only by the pack's own recipes", followed by the recipes that keep it, from D2.
  - **The quale's own description, if the author wants one:** quale files have `name` and no `description` today (`QualeReader`). An optional `description` key would be a new key that every format 1 file still loads without, so the format number would not change. For the author: question 6.
  - **Cost:** small, beside D1.

**Left for later:**

- **I6, as a Multiblocked2 condition running a Heddle rule:** a later item, with the describer it needs in Heddle (B4).
- **D3:** the Create compatibility mod.
- **D5.**

## Questions for the author, added

6. **Should a quale's file gain an optional `description`,** shown on D6's page? It is a new optional key, so every existing file still loads.
7. **On I5: the demand marker or the value?**
   - The marker makes the slot's tooltip say "Purity: 90 or more". It needs nothing synced, and a stack taken from the viewer in creative keeps a "needs" line until the world reloads.
   - The value (way c) makes it say "Purity: 90". It needs one number per test in the recipe packet.
8. **On I6: a later item?** A Multiblocked2 condition that runs any Heddle rule, with a describer in Heddle for the viewer text, after the review round or with Hand and Hearth.
