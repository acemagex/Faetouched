---
type: Scripting API
title: Scripting hooks for processes
description: Every hook that lets a processing step do more than a plain recipe: KubeJS events, on-craft functions and block-entity machines, Create's spout, pipe and boiler handlers, Diesel Generators' result rewriting, Create Heat JS functional heat, Multiblocked2's machine events and recipe modifiers, and data options; with what each can't do.
tags: [kubejs, recipes, machines]
mods: { kubejs: "2101.7.2-build.381", kubejs_create: "2101.3.1-build.18", dg_js: "1.21.1-1.2.8", create_heat_js: "1.21.1-0.0.6", mbd2: "21.1.3", create: "6.0.10", amendments: "1.21-2.3.6", modestmagic: "1.4.2", ponderjs: "1.21.1-2.4.0", agricraft: "4.0.31" }
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:04Z }
sources:
  - id: kjs
    resource: ../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: KubeJS 7 jar, the *Events classes, event classes, KubeRecipe, BlockBuilder and BlockEntityInfo (javap, 2026-11-18)
  - id: kjs-gui
    resource: ../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: KubeJS 7 jar, ServerPlayerKJS (openInventoryGUI, openChestGUI, captureInventory), KubeJSGUI, KubeJSMenu, KubeJSScreen, InventoryKJSSlot, InventoryAttachment and its Wrapped and Factory, InventoryKJS, ItemPredicate, kubejs.classfilter.txt, PlayerMixin with javap -v (closeContainer as closeMenu) (2026-11-21)
  - id: kjs-click
    resource: ../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: KubeJS 7 jar, BasicKubeBlock.useItemOn, PlayerKJS.kjs$isFake, KubeJSPlayerEventHandler.loggedOut and SimplePlayerKubeEvent, KubeJSBlockEventHandler.rightClick (2026-11-21)
  - id: create-deployer
    resource: ../../minecraft/mods/create-1.21.1-6.0.10.jar
    title: Create 6.0.10, DeployerFakePlayer and DeployerGameProfile.getId, DeployerHandler's CommonHooks.onRightClickBlock (a reviewer, 2026-11-21)
  - id: vanilla-chunks
    resource: ../../../../libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar
    title: Minecraft 1.21.1 with Mojang names, Level.getBlockState and Level.isLoaded, ServerChunkCache.hasChunk (reviewers, 2026-11-21)
  - id: kjsc
    resource: ../../minecraft/mods/kubejs-create-neoforge-2101.3.1-build.18.jar
    title: KubeJS Create jar, CreateEvents handlers and recipe schemas (2026-11-18)
  - id: dgjs
    resource: ../../minecraft/mods/
    title: dg_js 1.21.1-1.2.8 jar, CDGKJSEvents, DGJSModifyResultHandler and its mixins (2026-11-18)
  - id: heat
    resource: /apis/create-heat-js.md
    title: Create Heat JS API concept; HeatData$Builder signatures reread 2026-11-18
  - id: mmr
    resource: /apis/mmr-structures.md
    title: MMR structures concept; MMREvents, FunctionKubeEvent and StructureRequirementJS reread 2026-11-18 (MMR disabled 2026-11-20)
  - id: mbd2
    resource: /apis/mbd2-machines.md
    title: MBD2 machines concept, from Multiblocked2 source at 21.1.3 (2026-11-20)
  - id: create
    resource: ../../minecraft/mods/create-1.21.1-6.0.10.jar
    title: Create 6.0.10, ItemApplicationRecipe, SequencedAssemblyRecipe, HeatCondition, ProcessingOutput, FanProcessingType, DeployerHandler (2026-11-17 and 2026-11-18)
  - id: checks
    resource: ../../reference/research/2026-11-18-hook-checks.md
    title: Hook checks settled from the jars (a separate session, 2026-11-18, commit 27ac10e)
  - id: other
    resource: ../../minecraft/mods/
    title: Amendments CauldronRecipe$Serializer, Modest Magic AltarBlockEntity, PonderJS PonderEvents, AgriCraft AgriApi (2026-11-18)
---

# How to read this

Read from the installed jars on 2026-11-18 (event names are the string constants in each `*Events` class). "Result" means the handler is registered with `.hasResult()`: a script can return a value or cancel; the exact meaning per event wasn't read. Whether a hook fires for automation is marked where known. Recipe types themselves are in [recipe types](/apis/recipe-types.md).

# KubeJS 7 core

## Block events

| Hook | Gives the script | Notes |
|---|---|---|
| `BlockEvents.rightClicked` (targeted) | player, block (`LevelBlock`), hand, item, face, hit | Result. **Fires for Create's deployer**: KubeJS listens to NeoForge's right-click event with no fake-player filter, and the deployer posts it (not when facing air); a cancel stops the deployer; `event.player.fake` is true for it[^checks] |
| `BlockEvents.leftClicked`, `placed`, `broken` | block, player | Results. `broken` is a player break; a deployer's punch probably fires it (it posts NeoForge's break event, not traced further)[^checks]; explosion breaks don't (read from the NeoForge jars 2026-11-25, untested in game)[^break] |
| `BlockEvents.drops` | level, block, tool, XP, the item list (add, remove) | Result. Changes what a broken block drops |
| `BlockEvents.randomTick` | level, block, random | Fires only for blocks that already tick randomly; `BlockEvents.modification` (`setRandomTickCallback`, `setIsRandomlyTicking`) turns ticking on for an existing block |
| `BlockEvents.blockEntityTick` | level, block, tick, cycle | For KubeJS-made block entities only (below) |
| `BlockEvents.detectorChanged`, `detectorPowered`, `detectorUnpowered` | detector ID, level, powered | KubeJS detector blocks; redstone-driven, so automatable |
| `BlockEvents.farmlandTrampled`, `startedFalling`, `stoppedFalling`, `picked` | | Some have results |

## Item, entity, level and player events

| Hook | Gives | Notes |
|---|---|---|
| `ItemEvents.rightClicked`, `entityInteracted`, `firstRightClicked` | player, hand, item, target | Results on the first two. `rightClicked` does **not** fire for the deployer, which calls `Item.use` directly[^checks] |
| `ItemEvents.crafted`, `smelted` | player, item, grid | Player events: Create crafters, deployers, furnaces fed by hoppers and MMR probably don't fire them (unconfirmed) |
| `ItemEvents.canPickUp`, `pickedUp`, `dropped`, `foodEaten`, `destroyed` | | |
| `ItemEvents.modification` (startup) | item properties, including a crafting remainder | Method names in `ItemModifications` not all read |
| `EntityEvents.death`, `beforeHurt`, `afterHurt`, `checkSpawn`, `spawned`, `drops` | entity, damage source, drops | Results on all but `afterHurt` |
| `LevelEvents.tick` (per dimension), `beforeExplosion`, `afterExplosion` | level, explosion | A per-tick poll; keep it cheap. No weather-change or lightning event: compare `level.raining` and `level.thundering` on a tick, and catch lightning with `EntityEvents.spawned('minecraft:lightning_bolt')`[^checks] |
| `PlayerEvents.tick`, `inventoryChanged`, `stageAdded` and others | | |
| `ServerEvents.tick` | server | A global per-tick poll |

## Recipe hooks

| Hook | What it does |
|---|---|
| `ServerEvents.recipes` | Adds, removes and replaces recipes; `event.custom(json)` for any type |
| `ServerEvents.afterRecipes` | Walks the final recipe set |
| `.modifyResult('id')` on a recipe, with `ServerEvents.modifyRecipeResult('id', e => ...)` | **On-craft function** for KubeJS shaped and shapeless crafting: sees the grid and sets the result stack with `event.success(stack)` (so it can read inputs and write data onto the output). A value returned from the handler is thrown away: a plain `return stack` made the recipe's `assemble` give null (run on a headless server, 2026-12-01, the spike's B1; with `event.success` it works by the recipe's own call and in a Create mechanical crafter) |
| `.customIngredientAction(slot, 'id')`, with `ServerEvents.modifyRecipeIngredient('id', ...)` | Decides per slot what stays in the grid after crafting |
| `.keepIngredient(slot)`, `.damageIngredient(slot, n)`, `.replaceIngredient(slot, stack)`, `.consumeIngredient(slot)` | Built-in grid actions: tools that wear, stencils that stay, bottles returned empty |

These functions exist only for crafting-table recipes made with KubeJS.[^kjs] The vanilla smithing table also carries data: a smithing transform copies the base item's components to the result, then applies the recipe's own.[^checks]

## Level values in scripts

`level.time` (KubeJS renames `getGameTime` to `getTime`, which is why `getGameTime` looks missing), `level.dayTime`, `level.moonPhase` (0 to 7; untested on the server), `level.raining`, `level.thundering`, `level.isRainingAt(pos)`; `level.spawnLightning(x, y, z, visualOnly)` calls lightning down.[^checks]

- **`getHeight` on ungenerated terrain:** `findClosestBiome3d` uses biome noise only, so the spot it returns is usually ungenerated, and `level.getHeight` reads an unloaded chunk as the world floor. Call `level.getChunk(cx, cz)` first to generate the terrain before reading heights (a comment at `zz_biome_shots.js:154-158`).
- **`BlockPos.asLong()` is not a safe key:** a JS number is a double with 53 bits of precision, and `asLong` passes 2^53 once |x| >= 32,768, so positions that far out merge as JS numbers (arithmetic from the bit layout, checked 2026-11-25; not seen in game). Key queues on `BlockPos` objects in Java collections, as `faetouched_gases.js` does.
- **`JsonIO.readJson` returns null for a missing file** and throws nothing, so check the shape of what was read (an object with the expected key) instead of relying on try/catch (read from the KubeJS 2101.7.2 jar; `zz_biome_shots.js:101`).

## Showing scripted processes in recipe viewers

`RecipeViewerEvents.addInformation` adds a text information page to an item in EMI or JEI; KubeJS 7 can't add custom recipes or categories. EMI's own data files add `emi:world_interaction` recipes (the "use this on that" layout) and `emi:info`, which fit in-world steps; their file format isn't read in full yet.[^checks]

## Block builders and script machines

- `StartupEvents.registry('block', ...)` builders take callbacks: `randomTick`, `rightClick`, `entityInside`, `steppedOn`, `fallenOn`, `exploded`, `drops`, block states.[^kjs]
- `blockEntity(info => ...)` gives a block an entity: `initialData`, `serverTicking()`, `tickFrequency(n)`, `attach(...)` for inventories and tanks, `rightClickOpensInventory`, `rightClickFillsTank`, `eventHandler`. With `BlockEvents.blockEntityTick` this is **a machine written in script**: a block that holds items or fluid, checks its surroundings on a timer and changes itself or the world.[^kjs]
- Crop, falling-block and seed builders also exist.

## Inventory screens and attachments

Read for the gas tank view (spec-tank-view, 2026-11-21).[^kjs-gui] In game, only the gas vent's and collector's screens use it so far; the author checked them, with hoppers and funnels, on 2026-11-21.

- **`player.openInventoryGUI(inv, title, w, h)`** opens a `KubeJSMenu` with real slots backed by `inv` (any `InventoryKJS`: an inventory attachment, or any NeoForge item handler). It **doesn't take the player's inventory**. It throws when `inv` has more slots than `w x h`. The client draws vanilla's chest background (`generic_54`) at 176 px wide with `h` rows, whatever `w` is, so a 1 x 1 screen shows a full row of slot outlines with one real slot in the middle. **With 0 slots the menu adds no player slots either**, so a screen with just a title doesn't work: give it one slot that refuses everything.
- **`player.openChestGUI(...)`** (the `ChestMenuData` form) **captures the player's inventory**: it empties it while the screen is open and restores it every tick, on logout, and from the level save (`__restore_inventories`). Avoid it for blocks players open often: a crash or death while it's open goes through that restore path.
- **A screen opened from `BlockEvents.rightClicked` doesn't stop the held item being used, unless the block has a `rightClick` callback.** A KubeJS block without one passes the click on the client, so the client doesn't know the server consumed it: it predicts placing a held block and sends an item use straight after (a bucket pours, a pearl is thrown). The fix is a `rightClick` callback in the block's builder, even an empty one: `BasicKubeBlock.useItemOn` then answers `SUCCESS` on both sides (the callback runs only on the server), so the client doesn't predict placing a held block (a placement sound with nothing placed, seen in game 2026-11-21) or use the item; without one it answers `PASS_TO_DEFAULT_BLOCK_INTERACTION`.[^kjs-click] Sneaking with an item skips the block's use in vanilla, so placing against it still works. As a guard (or for a block without a callback), cancel `ItemEvents.rightClicked` (untargeted, `ItemEvents.rightClicked(e => ...)`: its target is optional) for that player in the same tick or the next, as the gas script does.
- **A screen outlives a block removed without a player**: a drill, an explosion, `/setblock` or a contraption fires no `BlockEvents.broken` (Create 6.0.10's `BlockHelper.destroyBlock` passes no player, and only `ServerPlayerGameMode` posts NeoForge's `BlockEvent.BreakEvent`, which KubeJS's `BlockBrokenKubeEvent` is built on; read from the jars 2026-11-25, explosions untested in game),[^break] and a removed block entity stops ticking, so record what each player opened and sweep from `ServerEvents.tick` (seen in game 2026-11-21: a Create drill left a gas screen open). In the sweep, check `level.isLoaded(pos)` and the player's distance before reading the block: `getBlockState` loads an unloaded chunk on the server thread, while `isLoaded` only reads the chunk's ticket level.[^vanilla-chunks] Forget a player's record on `PlayerEvents.loggedOut`, since a slot object holds its block entity and level. `BlockEvents.rightClicked` also fires for fake players (a Create deployer, whose UUID is its owner's): check `player.isFake()` before keying anything by UUID.[^kjs-click][^create-deployer]
- Neither menu closes itself: `stillValid` is always true, so the script closes it, e.g. by distance, on a tick. `player.getOpenInventory()` is the open menu; a KubeJS one has `guiData.inventory`, the handler it was opened with. `Player.closeContainer()` is **`player.closeMenu()`** in scripts (`@RemapForJS` in `PlayerMixin`).
- **Inventory attachments**: `be.inventory(id, sides, w, h[, predicate])`. The predicate is an `ItemPredicate`, and **in a block builder it should be a JS function of the stack** (`st => false` for a slot that takes nothing). `ItemPredicate.wrap` turns a function into an interface adapter and reads nothing; null and the strings `*` (ALL), `-` and blank (NONE) also skip the registry, and anything else goes through KubeJS's Ingredient path. Even `ItemPredicate.NONE` does: it builds `ItemWrapper.getList()`, a global list cached until scripts reload, from the item registry as it stands, and during block registration that has no pack items. A multiplayer client keeps that vanilla-only list until its client scripts reload (F3+T, `/kubejs reload`); it feeds KubeJS's own ingredient types (`@mod`, regex) and `.stacks`/`.itemIds`. **A string naming a pack item fails here**: `blockEntity(...)` runs its callback at once, inside the block registry event, and `ItemPredicate.wrap` reads a string through the item registry straight away (`IngredientWrapper.wrap`, then `ItemWrapper.findItem`), while blocks register before items. So the item doesn't exist yet, and the startup script throws there, leaving the block with no attachments and no tick. Use a function (`st => String(st.id) == '<id>'`), which runs only when an item is tested; vanilla IDs are registered by then, and a tag string isn't confirmed either way.[^kjs-gui] The predicate decides what the slot accepts, from hoppers and from the screen. `sides` has no "none" setting: `Direction.EMPTY_SET` is every side plus the null side (which Jade asks with), and any other set is served on its sides only, so Jade can't see it (`KubeEntityCapabilityProvider` serves any side when the set is empty, else only the listed directions, and the null side gets nothing; read from the KubeJS 2101.7.2 jar 2026-11-25). Build a set as a `java.util.HashSet` filled with `add`. Breaking the block drops the contents (`onRemove`).
- **Reading and writing an attachment's slots**: its class (`InventoryAttachment$Wrapped`) has `getStackInSlot`, `setStackInSlot`, `insertItem` and `extractItem` twice for scripts: `ItemStackHandler`'s, and `InventoryKJS`'s `kjs$` copies with the same name and arguments. Whether Rhino merges or rejects such a pair wasn't settled, so the gas script uses `inv.stacks()` (`get`, `set`), which only that class has, and saves the block entity itself, since a `stacks()` write fires no change event.

# KubeJS Create (`CreateEvents`)

| Hook | What it does |
|---|---|
| `spoutHandler` | A Spout over a matching **block in the world** runs a script: `fillBlock(block, fluid, simulate)` returns the fluid used, and can change the block or spawn things |
| `pipeFluidEffect` | A pipe's **open end** runs a script on the area in front of it: `apply(level, box, fluid)` |
| `boilerHeatHandler` | A block's heat for Create's steam boiler, from a script |
| Schema functions | `heated()`, `superheated()`, `keepHeldItem()`; sequenced assembly `loops` (default 5) |
| Item builders | Sequenced-assembly transitional items, sandpaper |

There is no event for a Create machine processing a recipe.[^kjsc]

# KubeJS Diesel Generators (`CDGKJSEvents`)

- `fuelTypes` (engine fuels) and `oilAmount` (oil per chunk); `fuel_type`'s signature unread.
- A `heat_level` schema function lets Diesel Generators' basin, bulk fermenting and distillation recipes require a Create Heat JS level.
- **Result rewriting:** `modifyResult` with `setResult`, `transfer*` and `copy*` hooks `ProcessingRecipe.assemble`, but Create's machines (mixer, press, deployer, fans, saw, crusher, millstone, spout, drain, sequenced assembly) take outputs from `rollResults` and never call `assemble`, so **in practice it doesn't reach Create's machines**.[^dgjs][^checks] A Create recipe can still give its output fixed data (`ProcessingOutput` holds a components patch);[^create] data computed from the inputs goes on at a crafting, smithing or deployer-script step instead, or a Multiblocked2 step if its outputs keep components (unchecked).

# Create Heat JS: functional heat

- `addFunctionalHeatSource(BiPredicate<Level, BlockPos>)` and `addHeatSourceIf(predicate, sourceId)`: a heat level supplied by **any condition a script can test** at that position (neighbouring blocks, sky, light, time, weather), not only by a block. So a named "heat" can stand for a surrounding arrangement or a world state, and any basin recipe can require it.[^heat]
- **The predicate receives the block under the basin**, and only when that block isn't air (a script can still look at neighbours, the sky, weather, time from there).[^checks]
- **A matching source overrides the blaze burner:** when sources match and none of their levels satisfies the recipe, the recipe fails without Create's own heat check (only when no source matches does Create's check run). So every predicate should also test the block under the basin (or its level should `satisfies` the stock levels), or a broad one like "it's raining" breaks heated recipes on that basin.[^checks]
- `satisfiesIf(level, predicate)` sees only the recipe's ID and type, not inputs or the world.
- Levels satisfy only the levels they list, so a step can demand one exact level.

# Multiblocked2

Factory machines run on Multiblocked2 since 2026-11-20 ([decision 0013](/decisions/0013-factories-use-mbd2.md)); full notes in [MBD2 machines](/apis/mbd2-machines.md).[^mbd2] Read from source, not tested in game.

- **Machine events**, keyed by machine ID (`MBDMachineEvents.<event>(id, e => ...)`): before, during, waiting and after a recipe works, on inputs consumed, on finish, before and after the recipe is modified, on status and state changes, on the structure forming or breaking, each tick, on neighbour changes, placement, removal, drops and use. So a script can check neighbours, change the recipe, place or break blocks, or add outputs at any of these points.
- **Recipe modifiers** change amounts, duration and parallelism when their conditions pass, the `block` count condition among them: the basis of filler tiers.
- **World conditions** with no script: biome, dimension, time of day, rain, thunder, height, light, redstone, block counts in the structure, machine level and data, Create rotation.
- **Content:** items, fluids, Forge energy, entities, Create stress and RPM, with chance and per-tick forms.
- **Not built in, unlike MMR:** recipes that build, use up or demolish blocks (MMR's structure actions); experience, loot table and command outputs; chunkload and effect requirements. Each needs a machine event script (or the node graph).
- **Outputs keeping data components:** not checked. MMR's outputs kept them; if Multiblocked2's don't, an `onRecipeFinish` or `onAfterRecipeModify` script has to set them.

What MMR offered, for comparison, is in [MMR structures](/apis/mmr-structures.md) and the hook checks.[^mmr][^checks]

# Create data options

- `keep_held_item` on deploying and item application: the held item is never used up.[^create]
- Sequenced assembly `loops`; `heat_requirement` (none, heated, superheated; Create Heat JS adds named levels); chance outputs.
- Fan processing types are a registry with Java code only (blasting, haunting, smoking, splashing): no new fan types from data, and no KubeJS builder was found.[^create]

# Other installed hooks

- **Amendments cauldron crafting** (data only): `input_fluid`, `input_items`, `output_fluid`, `output_item`, `fluid_amount_difference`, and `require_boiling`, so a recipe can demand a boiling cauldron.[^other]
- **Modest Magic altar:** no script hooks or extra conditions; infusing picks one of its results at random and clears the pedestals (see [processing techniques](/gameplay/processing/index.md), Exaltation).
- **PonderJS** (`Ponder.registry`): scenes that show a structure, text and controls, to teach a multi-block process.
- **AgriCraft:** a static Java API (`AgriApi`: soils, crops, harvest, mutations) with no KubeJS plugin; KubeJS 7's class filter allows `com.agricraft`, so `Java.loadClass('com.agricraft.agricraft.api.AgriApi')` loads it (whether its methods are usable from a script is untested).[^checks]
- **Create fans and nozzles, read from a script** (not a hook: a block entity a script reads; B-034, 2026-11-20): `EncasedFanBlockEntity` has a public field `airCurrent` (an `AirCurrent`: public `direction`, the fan's front face, `pushing` and `maxDistance`, the reach cut by the first block with collision), `getSpeed()` (signed RPM) and the default `getMaxDistance()` (3 to 20 blocks with the pack's config); a nozzle's range is private. The gas engine moves gas along a current and through a nozzle with them (see [Gases](/gameplay/gases/index.md), Fans, nozzles and filters).[^create]

# World interactions at a glance

The ways a process can touch the world, from the hooks above: a Spout pouring onto a block (`spoutHandler`); a pipe's open end acting on an area (`pipeFluidEffect`); random-tick conversion (`randomTick`, with `BlockEvents.modification` for blocks that don't tick); script blocks that place, break or move blocks (block entities); Multiblocked2 machine events that build, use up or demolish blocks (scripted; MMR had this built in); a falling block landing on something (`BlockEvents.stoppedFalling`); an explosion converting blocks (`LevelEvents.afterExplosion`); drops that depend on the tool (`BlockEvents.drops`); right-clicks on placed blocks (`BlockEvents.rightClicked`); a creature's death or drops (`EntityEvents.death`, `drops`). The [processing techniques](/gameplay/processing/index.md) use these.

# Not a hook: `create:conversion`

The recipe viewer's "mystery conversion" page is filled from a list in Create's code (`MysteriousItemConversionCategory.RECIPES`), not from recipes of the type, so datapack or KubeJS conversion recipes show nowhere and run nothing. It can't document scripted processes; use information pages or EMI's world-interaction recipes (above).[^create]

# Open questions

The questions this page used to list are answered from the jars in `reference/research/2026-11-18-hook-checks.md`;[^checks] none of it was run in game. Still open:

- In game: the heat override, components through Multiblocked2 item outputs, `level.moonPhase` on the server.
- The file format of EMI's `emi:world_interaction` data recipes.
- Whether `AgriApi`'s methods are usable from a script.
- Whether `ItemEvents.crafted` and `smelted` fire for automation.
- Does registering a handler on Create's open pipe ends directly, not through `CreateEvents.pipeFluidEffect`, crash a server? (Claim b13-004, unconfirmed; the pack uses the wrapper, see [Gases](/gameplay/gases/index.md).)

[^kjs]: The KubeJS 2101.7.2 jar: `BlockEvents`, `ItemEvents`, `EntityEvents`, `LevelEvents`, `PlayerEvents`, `ServerEvents`, `KubeRecipe`, `BlockBuilder`, `BlockEntityInfo`, `BlockModificationKubeEvent`.
[^kjs-click]: The KubeJS 2101.7.2 jar (2026-11-21): `BasicKubeBlock.useItemOn` returns `SUCCESS` on both sides when the builder's `rightClick` consumer is set and calls it only on the server, else `PASS_TO_DEFAULT_BLOCK_INTERACTION`; `PlayerKJS.kjs$isFake` is `instanceof FakePlayer`; `KubeJSPlayerEventHandler.loggedOut` posts a `SimplePlayerKubeEvent`, whose `getPlayer()` is `e.player`; `KubeJSBlockEventHandler.rightClick` has no fake-player check (only an item-cooldown one), so `BlockEvents.rightClicked` fires for fake players.
[^create-deployer]: Create 6.0.10 jar (a reviewer, 2026-11-21): `DeployerFakePlayer` extends `FakePlayer`, its `DeployerGameProfile.getId()` is the owner's UUID when one is set, and `DeployerHandler` posts the click through `CommonHooks.onRightClickBlock`.
[^vanilla-chunks]: Minecraft 1.21.1 with Mojang names (reviewers, 2026-11-21): `Level.getBlockState` reaches `getChunk(x, z, FULL)`, which loads the chunk; `Level.isLoaded(BlockPos)` asks `ChunkSource.hasChunk`, and `ServerChunkCache.hasChunk` reads only the chunk holder's ticket level.
[^kjs-gui]: The KubeJS 2101.7.2 jar, read with `tools/jar.js` and `javap -v` (2026-11-21): `ServerPlayerKJS.openInventoryGUI` (the slot-count check, then `openChestGUI(Consumer<KubeJSGUI>)`, which opens a `KubeJSMenu` with no capture), `openChestGUI(Component, int, Consumer<ChestMenuData>)` and `captureInventory`, `KubeJSMenu`'s constructor (no slots at all when the inventory has none), `KubeJSScreen.renderBg` (the chest background at the default 176 px), `InventoryKJSSlot.mayPlace`/`mayPickup`, `InventoryAttachment` (`onRemove` drops), its `Wrapped` and `Factory`, `InventoryKJS`, `ItemPredicate.wrap` (a string through `IngredientWrapper.wrap` and `ItemWrapper.findItem`, read at once; a function becomes an interface adapter), `BlockBuilder.blockEntity` (runs its callback at once), `ItemEvents` (`rightClicked` with `supportsTarget`, so the item is optional), `kubejs.classfilter.txt` (`java.util` and `net.neoforged` allowed), and `PlayerMixin` (`@RemapForJS("closeMenu")` on `closeContainer`).
[^kjsc]: The KubeJS Create jar: `SpecialSpoutHandlerEvent`, `SpecialFluidHandlerEvent`, `BoilerHeaterHandlerEvent`, `data/create/kubejs/recipe_schema/`.
[^dgjs]: The dg_js jar: `DGJSPlugin`, `FuelTypeEventJS`, `GetChunkOilAmountEventJS`, `DGJSModifyResultHandler`, `ProcessingRecipeModifyResultMixin`.
[^heat]: [Create Heat JS API](/apis/create-heat-js.md) and `HeatData$Builder`, `HeatSource$FunctionalHeatSource`, `HeatRecipeContext` in the jar.
[^mmr]: [MMR structures](/apis/mmr-structures.md) and `FunctionKubeEvent`, `FunctionRequirementJS`, `MachineControllerJS`, `StructureRequirementJS` in the MMR jar (disabled 2026-11-20).
[^mbd2]: [MBD2 machines](/apis/mbd2-machines.md): `MBDServerEvents`, `MBDRecipeSchema`, `RecipeModifier` and the conditions in `common/recipe/`, Multiblocked2 source at 21.1.3.
[^create]: Create 6.0.10: `EncasedFanBlockEntity`, `AirCurrent`, `IAirCurrentSource` and `NozzleBlockEntity` (fans, 2026-11-20), `ItemApplicationRecipe`, `SequencedAssemblyRecipe`, `ProcessingOutput` (codec `id`, `count`, `components`, `chance`), `HeatCondition`, `FanProcessingType`, `AllFanProcessingTypes`, `DeployerHandler`, `MysteriousItemConversionCategory`, `CreateJEI`.
[^other]: `CauldronRecipe$Serializer` (Amendments), `AltarBlockEntity` (Modest Magic), `PonderEvents` (PonderJS), `AgriApi` (AgriCraft).
[^break]: NeoForge 21.1.265 jars and KubeJS 2101.7.2 (read 2026-11-25): `ServerPlayerGameMode` calls `CommonHooks.fireBlockBreak`, the only poster of `BlockEvent.BreakEvent`; `BlockBrokenKubeEvent` is built on that event; Create 6.0.10's `BlockHelper.destroyBlock` passes no player. The author's Create drill test (2026-11-21) left a gas screen open.
[^checks]: `reference/research/2026-11-18-hook-checks.md` (commit 27ac10e): `KubeJSBlockEventHandler`, `DeployerHandler.activateInner`, Create Heat JS `BasinRecipeMixin` and `HeatData.matchesHeatSource`, dg_js `ProcessingRecipeModifyResultMixin`, MMR `RequirementItem`, `RequirementCommand`, `RequirementExperience`, `RequirementLootTable`, KubeJS `ClassFilter`, NeoForge's `SmithingTransformRecipe.assemble`, `RecipeViewerEvents`, EMI `EmiData`, KubeJS `LevelMixin`, read from the bytecode 2026-11-18.
