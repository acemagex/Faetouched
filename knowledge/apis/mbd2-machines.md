---
type: Scripting API
title: MBD2 machines
description: How Multiblocked2 machines and multiblocks are defined (generated machine files or KubeJS), what pattern slots match, recipes, conditions, modifiers for filler tiers, KubeJS events and data, names and recipe viewers, Create power, rendering and previews.
tags: [factories, multiblock, kubejs, rendering]
mods: { mbd2: "21.1.3", ldlib2: "2.2.51", kubejs: "2101.7.2-build.381", create: "6.0.10", geckolib: "4.9.6" }
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:04Z }
sources:
  - id: src
    resource: https://github.com/Low-Drag-MC/Multiblocked2
    title: Multiblocked2 source, branch 1.21 at 972c48a (mod_version 21.1.3, the installed version), shallow clone read 2026-11-20
  - id: jar
    resource: ../../minecraft/mods/Multiblocked2-1.21-1.21.1-21.1.3-all.jar
    title: Installed Multiblocked2 21.1.3 jar, META-INF/neoforge.mods.toml
  - id: page
    resource: https://api.modrinth.com/v2/project/multiblocked2
    title: Modrinth project page body (features, compatibility list), read 2026-11-20
  - id: gtnh
    resource: ../../reference/research/2026-11-23-gtnh-performance.md
    title: How GTNH got its performance, research report with links to GTNH's PRs, 2026-11-23
---

# Summary

Read from the source at the installed version on 2026-11-20 for [decision 0013](/decisions/0013-factories-use-mbd2.md). Multiblocked2 loads with the pack and a world opens (2026-11-20, `minecraft/logs/latest.log`); one editor test machine (`mbd2:new_machine`, 2026-11-21) registers and can be given (the author, in game), and the first pack machine, the kinetic gas vent (2026-11-21), is generated but not yet run in game, so nothing below is tested in game, and KubeJS syntax is read from the binding classes, not from running scripts. Java paths are relative to `src/main/java/com/lowdragmc/mbd2/` in the source.[^src] [Multiblocked2](/mods/mbd2.md) is the engine for [factories](/systems/factories.md); it requires LDLib2 and bundles KilaGraph for its node-graph logic.[^jar]

# Where machines live

- **Machine files:** `.sm` (single-block machine), `.mb` (multiblock), `.cm` (Create kinetic machine) and `.rt` (recipe type) files under `minecraft/ldlib2/assets/mbd2/`, loaded once at startup. They are **plain, uncompressed NBT** with a flat schema, not opaque binaries: the editor writes them, and so can a script. **The pack writes them with a Node generator from JSON specs kept in git, never by hand in the editor** (the author's call, 2026-11-21). The schema, what fails silently, and the reload and restart rules are in [MBD2 machine file format](/apis/mbd2-file-format.md); kinetic machines in [MBD2 kinetic machines](/apis/mbd2-kinetic.md). The folder isn't in git today (`.gitignore` is default-deny under `minecraft/`).
- **KubeJS startup scripts:** `MBDRegistryEvents.machine(e => e.create(type, id) ...)` with type `single` or `multiblock`, and `MBDRegistryEvents.recipeType(...)` for recipe types (`integration/kubejs/events/MBDStartupEvents.java`, `MBDMachineRegistryEventJS.java`). The builders are fluent: root state, block and item properties, machine, recipe-logic, part and multiblock settings (`MBDMachineDefinition.Builder`, `MultiblockMachineDefinition.Builder`). **The `kinetic` builder is commented out** (`common/CommonProxy.java:151-153`, no reason in the git history), so kinetic machines come from `.cm` files. A startup script could also parse SNBT and call the file loader's own `loadProductiveTag` and registry (`CommonProxy.getPostTask()`, `MBDRegistries.MACHINE_DEFINITIONS.register`), but that leans on internals and is untested; machines registered from scripts are skipped by `/mbd2 reload_machine_projects` (`MBDMachineDefinition.java:247-249`).

# Patterns (frames)

- A multiblock pattern is built from slot predicates (`api/pattern/predicates/`): blocks, tags, partial blockstates, full states, fluids. Each slot can also match NBT, set min and max counts (overall and per layer), an IO direction, a slot name for recipe handling and which recipe logics may use the part (`PatternPredicate.java`).
- **Blockstate:** a block slot matches the block in any state; a partial-state slot checks only the properties listed. So a running core machine or a full hopper still matches, as in MMR (from the predicate types; untested).
- **Repeatable layers:** a pattern can repeat slices between a minimum and maximum count (`api/pattern/BlockPattern.java`, `aisleRepetitions`), so one machine can come in several frame sizes. MMR needed one machine ID per size.
- **Proxy while formed:** a slot can render as a proxy block while the structure is formed, and can lend the controller's capabilities to that part (`PatternPredicate.ProxyWhileFormed`), so frame parts can look different once built. How it works and what it means for filler looks: "Frame and filler looks" below.
- Rotation follows the controller's facing, per slot if wanted (`rotateFollowController`); no mirroring was found.

# Filler tiers (recipe modifiers)

- Recipe modifiers (`common/machine/definition/config/RecipeModifier.java`) change a recipe on the fly: a content modifier (amounts, `value × multiplier + addition`) on inputs, outputs or both, a duration modifier, and a max-parallel modifier, each applied only when its recipe conditions pass. Several matching modifiers merge regardless of order: multipliers multiply and additions add (`api/recipe/content/ContentModifier.merge`). (The node graph's own "merge" node composes in order, which is a different thing.)
- The `block` condition (KubeJS `blocksInStructure`) counts how many blocks from a **block list** sit in the formed structure, between a min and a max (`common/recipe/BlockCondition.java`). It takes blocks, not tags, and machine definitions load before tags do, so each tier's block list has to be written out or generated ahead of time (for example from `reference/dumps/full/tags.txt`), not read from the tag.
- So tiers work by thresholds ("at least 8 tier-2 fillers: duration × 0.8") with no runtime script, and "every filler slot at least tier 2" is native, unlike MMR. MMR's per-slot reward (each better block adds its share) needs a script on `onBeforeRecipeModify` or `onAfterRecipeModify` that counts blocks and applies a modifier.
- Parts can carry recipe modifiers for themselves or their controller ("upgrade / plugin part"), which suits upgrade blocks that are Multiblocked2 parts, not plain filler blocks.

# Ports and logistics

- Ports are parts you define: machines with traits (item slots, fluid tanks, Forge energy, entity handler) placed in pattern slots with an IO direction (`common/trait/`).
- Item slots have auto IO to neighbouring inventories, configurable per machine and in a built-in auto IO tab (`common/trait/item/ItemSlotCapabilityTrait.java`, `handleAutoIO`). That should allow the bus to core machine to bus loop the factory design wants; untested.

# Recipes

- Each machine runs recipes of a recipe type; KubeJS registers a schema for every recipe type, so recipes are written as `event.recipes.<namespace>.<path>(...)` (`integration/kubejs/MBDKubeJSPlugin.java`, `recipe/MBDRecipeSchema.java`; exact call shape untested).
- Content (`MBDRecipeSchema`): `inputItems`/`outputItems` (and durability forms), `inputFluids`/`outputFluids`, `inputFE`/`outputFE`, `inputEntities`/`outputEntities`, `inputStress`/`outputStress`, `inputRPM`/`outputRPM`, with `perTick`, `chance`, `tierChanceBoost`, `priority`, `duration`, `slotName`, `uiName`, data fields and an option to hide a recipe from recipe viewers. Mods not in the pack add more (Mekanism, Botania, PneumaticCraft, Ars Nouveau, Astral Sorcery, Embers, Nature's Aura, GregTech).[^page]
- Conditions: `biome`, `dimension`, `dayTime`, `raining`, `thundering`, `positionY`, `light`, `redstoneSignal`, `blocksInStructure`, `machineLevel`, `machineData`, `rotationCondition` (Create); each can be reversed (clear weather is `raining` reversed) or grouped as alternatives (`common/recipe/`).
- **Not built in** (MMR had them): experience, loot table and command outputs; recipes that place, use up or break blocks (MMR's structure requirement); chunkload and potion effect requirements. These need machine events or the node graph; block changes: "Block requirements and effects" below. The nearest built-in is `blocksInStructure`, which checks that blocks are present but never uses them up.

# Block requirements and effects

Confirmed from the source on 2026-11-22 (the author's question): no recipe content or condition places, moves or destroys a block. A KubeJS server script on the recipe events does it, untested in game:

- **A block as a requirement:** an `onBeforeRecipeWorking` handler checks the block and calls `e.event.setCanceled(true)` when it's missing, which stops the recipe before it starts: `MBDMachine.beforeWorking` returns the event's cancelled flag, and `RecipeLogic.setupRecipe` abandons the recipe when it's true (`common/machine/MBDMachine.java:1349-1355`; `api/machine/IMachine.java:370-376`; `api/recipe/RecipeLogic.java:737`). Returning `false` doesn't cancel (see "KubeJS events and data").
- **A block as an effect:** `onRecipeFinish` or `onAfterRecipeWorking` call `setBlock` or `destroyBlock` on `e.event.machine.getLevel()`. A move is a destroy plus a place, copying any block entity data.
- **Where:** offsets from `getPos()`, turned with `getFrontFacing()`, so the rule follows the machine's rotation.
- **Data-driven:** recipes carry a data compound (`.addData`, `.addDataString`, `.addDataNumber`, `.addDataBoolean`; `recipe/MBDRecipeSchema.java:133-151`), and both events hand the script the recipe (`e.event.recipe`, its `data` field: `api/recipe/MBDRecipe.java:53`). One generic script can then serve every recipe, each recipe stating its own block needs.
- **Catches:** changing a block that belongs to the pattern breaks the structure, so targets sit outside the pattern or in slots that accept both the before and after block. Recipe viewers probably don't show the requirement (not checked).

# Frame and filler looks

The factory design ([factories](/systems/factories.md)) wants a formed frame with its own model whose look may change with the fillers inside, which could mean a model for every frame and filler mix. MBD2 avoids that (read 2026-11-22; untested in game):

- **Each filler draws itself.** When a structure forms, every matched block whose predicate has proxy-while-formed on is swapped for a proxy block (`ProxyPartBlock.replaceOriginalBlock`). The proxy draws from **its predicate's own state machine** (states `formed` > `working` > `waiting`, `suspend`, `unformed` by default), picks the state by the **controller's current state name** and faces the controller's front. When the structure breaks, the original block comes back with its block entity data (`common/machine/MBDMultiblockMachine.java:411-440, 495-498`; `api/blockentity/ProxyPartBlockEntity.java:147-183`; `api/pattern/predicates/PatternPredicate.java:397-441`). A slot can hold several predicates, so each filler type in a slot has its own formed look, and corner, edge and core positions can use different predicates.
- **So models add up instead of multiplying:**
  - **Layers (recommended):** the controller draws the frame shell (its render box covering the structure), and each filler type draws its own formed piece: frame looks + filler types x slot roles (usually 1-3 roles).
  - **Frame variants by rule:** an `onStructureFormed` script reads the fillers and calls `setMachineState('formed_<variant>')`; the proxies look up the same state name, so one state changes both the frame and the filler pieces. A rule (the most common filler, the lowest tier) keeps the variants few.
  - **Generated variants:** a variant that only changes textures can be written by the generator from one model template; only the textures need art.
  - **Drawn by a script:** a `custom_script` renderer (a KubeJS client renderer with a `data` compound; `client/renderer/CustomScriptRenderer.java:42-65`) can build any mix from parts at runtime from synced custom data, but draws every frame and is the most script to keep: for showpieces.
- **Limit:** a proxy knows only its predicate and the controller, not its neighbours, so looks that join across filler blocks (connected textures) aren't available this way.
- How proxy predicates are stored in a `.mb` file isn't traced yet ([file format](/apis/mbd2-file-format.md) "Open questions"), so the generator can't write them until it is.
- Entity inputs detect living entities in an area around the machine (`common/trait/entity/EntityHandlerTrait.java`); whether an input uses the entity up isn't checked.
- Whether item outputs keep data components (purity, grade, provenance) isn't checked.

# KubeJS events and data

- **Server-script events,** group `MBDMachineEvents`, each taking the machine's definition id first: `MBDMachineEvents.onTick('faetouched:<machine>', e => ...)` (`integration/kubejs/events/MBDServerEvents.java:20-138, 154-155`): `onBeforeRecipeWorking`, `onRecipeWorking`, `onRecipeWaiting`, `onAfterRecipeWorking`, `onConsumeInputsAfterWorking`, `onRecipeFinish`, `onBeforeRecipeModify`, `onAfterRecipeModify`, `onRecipeStatusChanged`, `onStateChanged`, `onStructureFormed`, `onStructureInvalid`, `onTick`, `onNeighborChanged`, `onPlaced`, `onRemoved`, `onLoad`, `onDrops`, `onUseWithoutItem`, `onUseCatalyst`, `onOpenUI`, `onUI`, `onFuelRecipeModify`, `onFuelBurningFinish`. They fire for single, multiblock and kinetic machines alike (all are `MBDMachine`s; the structure events only matter for multiblocks).
- **Client-script events:** `MBDMachineEvents.onClientTick`, `onCustomDataUpdate`, `onCustomKeyframe` (GeckoLib), `MBDRecipeTypeEvents.onRecipeUI`, and `MBDClientEvents.registerCustomRenderers` (`MBDClientEvents.java:34-64`). `MBDRecipeTypeEvents.onTransferProxyRecipe` is a server event keyed by recipe type.
- **Cancelling: only `e.event.setCanceled(true)` works** (corrected 2026-11-21 from an analyst's trace for the kinetic gas vent). MBD2 registers its machine handlers without `hasResult()` (`integration/kubejs/events/MBDServerEvents.java:151-157`), so `e.cancel()` throws an exit that KubeJS logs as "Event returned result when it's not cancellable" and ignores, a handler's return value is discarded, and the `interruptFalse()` test in `MachineEvent.postKubeJSEvent` (`MachineEvent.java:28-49`) is never true. The Java events that are cancellable (NeoForge `ICancellableEvent`: before-recipe-working, recipe working, recipe modify, fuel recipe modify, state changed, tick, open UI, use catalyst, custom data update) are cancelled by calling `setCanceled(true)` on `e.event` itself; the machine reads `isCanceled()` after the post. A cancelled tick skips MBD2's own tick (recipe logic, trait auto IO). `setCanceled` from Rhino is read from the source, not yet run in game.
- **Which side:** `postKubeJSEvent` posts to server-script handlers whenever `LDLib2.isClient()` (the physical side), so an event MBD2 also fires on the client thread (use, use without item) reaches server scripts in singleplayer but never on a client of a dedicated server. Use only events MBD2 fires on the server (`onTick`, `onOpenUI` for a `ServerPlayer`, recipe events) for game logic. There is no KubeJS event for using an item on a machine.
- **The event object:** `e.event` is the Java event and `e.event.machine` the `MBDMachine` (`MachineEvent.java:15-19`), with `getHolder()` (the block entity), `getLevel()`, `getPos()`, `getBlockState()`, `getFrontFacing()` (an Optional, empty for `rotationState` `NONE`), `getTraitByName(name)`, `getOffsetTimer()` and `setMachineState(name)` (`api/machine/IMachine.java:49-80`; `common/machine/MBDMachine.java:614, 836-875`). `onLoad` and `onTick` are raised only on the server (`MBDMachine.java:461-462, 1219-1225`); in singleplayer guard other handlers with `getLevel().isClientSide()` if the side matters.
- **Traits from scripts:** `getTraitByName('gas')` returns the trait by its `name`; a fluid tank's `storages` is a public array of LDLib `FluidStorage` (a NeoForge `FluidTank`: `getFluid()`, `fill`, `drain`, `setFluid`). The tank is also a NeoForge fluid capability on every face its `capabilityIO` opens.
- **Custom data:** `machine.getCustomData()` / `setCustomData(tag)` is a `CompoundTag` saved with the block entity and synced to clients, firing `onCustomDataUpdate` there (`MBDMachine.java:118-122, 628-629`); the `machineData` recipe condition reads it. Whether changing the tag in place is saved and synced isn't checked: build a new tag and call `setCustomData`.
- The same events drive the node graph (KilaGraph, bundled), an alternative to KubeJS that lives in editor projects; the pack doesn't use it.

# Names, creative tabs and recipe viewers

- **Names:** a definition has no name field. Machine blocks and items use vanilla description ids (no override in `MBDMachineBlock` or `common/item/MBDMachineItem.java:27-40`), so the lang key is `block.<namespace>.<path>`, for example `block.faetouched.gas_vent`, supplied from `minecraft/kubejs/assets/faetouched/lang/en_us.json`. Without one the raw key shows.
- **Creative tab:** `itemProperties.creativeTab` puts the item in the tab whose id matches, during `BuildCreativeModeTabContentsEvent` (`common/CommonProxy.java:217-229`); default `minecraft:redstone_blocks`. Any registered tab id works.
- **EMI:** MBD2's EMI plugin adds only categories (multiblock info and one per recipe type) and never adds or hides stacks (`integration/emi/MBDEMIPlugin.java:16-19`). With the pack's `index-source: creative;` (`minecraft/config/emi.css`), a machine shows in EMI through its creative tab.
- **A new machine missing from EMI is [EmiAccelerator](/archive/mods-legacy/emi_accelerator.md)'s stale cache,** not MBD2 (found 2026-11-21 for `mbd2:new_machine`): the cache was written at 00:35, the machine file at 18:20, and the next launch logged `CACHE HIT, cancelling reload, 14792 stacks`, so EMI never rebuilt its index. The cache key is only the mod list. Run `/emiacc reload --force` in game after adding machines; the fix isn't confirmed in game yet.

# Create power

- Recipes take or give stress and RPM, and `rotationCondition` checks rotation (`integration/create/`); the source is built against Create 6.0.10, the pack's version.
- The Create kinetic machine type (`.cm`) is a machine block that is itself a Create kinetic block: [MBD2 kinetic machines](/apis/mbd2-kinetic.md).

# Recipes from KubeJS

Each MBD2 recipe type gets a KubeJS schema under its id with **no constructor arguments**; everything is chained: `.duration`, `.priority`, `.inputItems`, `.outputItems`, `.inputFluids`, `.outputFluids`, `.inputStress`, `.inputRPM`, `.perTick`, `.chance`, conditions such as `.rotationCondition(minRPM, maxRPM, minStress, maxStress)` (`integration/kubejs/MBDKubeJSPlugin.java:44-48`; `recipe/MBDRecipeSchema.java:55-57, 114-548`). The expected shape, untested: `e.recipes.<namespace>.<path>().id('faetouched:…').inputItems('3x minecraft:coal').duration(100)`. It needs an `.rt` recipe type and a machine whose `recipeLogicSettings.recipeType` names it.

# Rendering

- A machine has a state machine: built-in `unformed` and `formed` (multiblocks), plus custom child states. Each state sets a renderer, hitbox, light level, render box (how far the model may draw beyond its block), whether it renders from far away and how far, and a machine sound (`common/machine/definition/config/MachineState.java`, `StateMachine.java`).
- Renderers: block models, and GeckoLib models with a model, texture and animation file per state (`integration/geckolib/`, `MachineState.Builder.geckolibRenderer`), so animations can follow the state (idle, working, formed). Built against GeckoLib 4.8.4; the pack has 4.9.3.
- Visual effects come from [Photon](/mods/photon.md) (installed 2026-11-20).
- Animated block-entity renderers draw every frame, unlike baked models: keep them for showpiece machines.
- Making the models (both kinds) in Blockbench, the limits each must meet, glow textures and where exports go: [Blockbench playbook](/playbooks/blockbench.md).

# Previews

- **In world:** a multiblock in-world preview renderer and a gadget item (`client/renderer/MultiblockInWorldPreviewRenderer.java`, `common/item/MBDGadgetsItem.java`); preview and error-marker durations are in `mbd2-common.toml` (10 s each).
- **EMI and JEI:** recipe viewer plugins (`integration/emi`, `integration/jei`), drawn with [LDLib2](/mods/ldlib2.md)'s viewer support.

# Performance

- Unformed controllers check their pattern off the server thread every few periods, with a try-lock (`api/machine/IMultiController.asyncCheckPattern`).
- How a formed structure notices changes (block updates in the pattern, polling, or both) and what busy logistics blocks cost isn't checked.
- `mbd2-common.toml` turns on asynchronous recipe search for logics the recipe index can't serve.
- **An idle machine already searches the way GTNH rebuilt GregTech to search** (read 2026-11-24): it polls only every 5 ticks, on its own offset (`getOffsetTimer() % 5`, the game time plus a per-machine offset, so machines don't all poll on the same tick), and a poll runs a full search only after one of its handlers reported a change, after a recipe reload, or after 20 quiet polls (100 ticks); other polls only re-check the recipes that matched last time but couldn't start (`api/recipe/RecipeLogic.java:126, 248-272, 314-321, 338-346`; `api/machine/IMachine.java:80-83`).[^src] A working machine re-checks its last recipe instead of searching (`RecipeLogic.java:624-643`).
- **Only item slots, fluid tanks and Forge energy report their changes** (`notifiesAllChanges()` in `common/trait/item/ItemSlotCapabilityTrait.java:302`, `fluid/FluidTankCapabilityTrait.java:350`, `forgeenergy/ForgeEnergyCapabilityTrait.java:159`); every other trait returns false (`common/trait/RecipeCapabilityTrait.java:61`), and one such trait makes the machine run a full search on every poll (`RecipeLogic.java:354-368, 317`).

## Rules for the pack's machines

What GTNH learned about machine lag ([the GTNH research](../../reference/research/2026-11-23-gtnh-performance.md)),[^gtnh] applied to MBD2, which already does the first two for idle machines:

1. **React to changes, never poll every tick.** Put machine logic in the recipe events (`onBeforeRecipeWorking`, `onRecipeFinish`), `onNeighborChanged`, `onStructureFormed` and `onStructureInvalid`, not in `onTick`. Where a script must run periodically, gate it on the machine's own offset (`if (e.event.machine.getOffsetTimer() % 20 != 0) return`), never on the plain game time, so a hundred machines don't all run on the same tick. GregTech's move from timed recipe checks to change-driven ones was one of GTNH's largest late-game TPS gains.
2. **Keep MBD2's change tracking working.** Give a machine's recipe inputs item, fluid or energy traits where the design allows, since any other trait (an entity input, for one) makes every idle poll a full search; keep such machines few. Leave `alwaysReSearchRecipe` off (it forces a full search after every finished recipe, `RecipeLogic.java:875-877`) and don't override a recipe type's `searchRecipe` (that turns the recipe index and change tracking off for the logic, `RecipeLogic.java:411-419, 315`). Whether a script writing a tank through `storages` reports the change isn't checked; if it doesn't, the machine still notices within 100 ticks.
3. **Let idle machines do nothing.** A machine with no recipe should cost one cheap poll every 5 ticks; scripts that keep checking surroundings while idle undo that. Cancelling `onTick` skips MBD2's own tick too (see "KubeJS events and data"), so it's no way to save work.
4. **Batch fast recipes.** A very short recipe on a fast machine finishes, re-checks and restarts several times a second. Prefer the max-parallel and duration modifiers ("Filler tiers") to scale output, so one run makes more instead of the machine cycling faster; GTNH added batch mode to GregTech purely as a lag measure (99% less tick time for a fast machine).
5. **Measure before and after** any change made for speed: the same world copy, the same warm-up, at least three runs, and the worst tick as well as the average (spark), as [the testing loop](/playbooks/testing-loop.md) does for worldgen.

# Open questions

- Do item outputs keep data components? Several [processing techniques](/systems/processing-techniques.md) depend on it.
- What does a formed structure cost with hoppers, funnels and belts changing state inside it?
- Do entity inputs use up the entity?
- How `.mb` pattern predicates are stored, so the generator can write multiblocks (see [file format](/apis/mbd2-file-format.md)).
- Does its GeckoLib renderer work with GeckoLib 4.9.3? (The mod loads beside it.)
- How should tier block lists be kept in step with the tier tags: generated from the tag dump by a tool, or written by hand?
- The exact KubeJS syntax for machines, recipe types and recipes, from a first working script.

[^src]: Source at the installed version, paths as given in each section.
[^jar]: `neoforge.mods.toml` in the installed jar: requires ldlib2 2.2.46 or later; kilagraph bundled; photon optional.
[^page]: Modrinth project body.
[^gtnh]: GTNH's own PRs as summarised in the research report: event-driven recipe checks (GT5-Unofficial #6893, #7141, #7185), non-ticking tile entities (#5900), batch mode (#1446), and GTNH-Dev-Doc's measuring guide.
