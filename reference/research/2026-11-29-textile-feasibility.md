# Textile system: feasibility of each uncertainty (2026-11-29)

Four `model-router:researcher` runs, read from the installed jars, the source clones in `reference/source/` and the pack's scripts. Nothing was run in game. These are the findings behind `prototypes/textiles/plan.md`.

Abbreviations: **S** is `minecraft/kubejs/startup_scripts/faetouched_gases.js` and **V** is its server twin.

## Verdicts

| # | Question | Verdict | Evidence |
|---|---|---|---|
| C1 | Create recipe inputs matching on components | works | `ProcessingRecipeParams.ingredients` is a vanilla `Ingredient`, so `neoforge:components` (strict or partial) is accepted. Basin, deployer, sequenced-assembly step 0 and fan all call `Ingredient.test`. KubeJS: `Ingredient.withData(...)`, `'item[components]'` strings. |
| C2 | Create outputs keeping components | works | `ProcessingOutput` stores a `DataComponentPatch`. The new codec has `id, count, components, chance`; the old `item` codec drops components. KubeJS Create wraps it through `ProcessingOutput(ItemStack, chance)`, which keeps the patch. |
| C3 | Create carrying input data to its output | **doesn't** | Fan: `RecipeApplier.applyRecipeOn` rolls fresh stacks. Basin: fresh `getStack()`. Sequenced assembly: `advance()` copies the transitional item and sets only `SEQUENCED_ASSEMBLY`; the result is a fresh roll. |
| C4 | A hook to change a Create result at completion | **doesn't exist** | `modifyResult` is crafting-table only. KubeJS Create's `CreateEvents` has only `pipeFluidEffect`, `spoutHandler` and `boilerHeatHandler`. NeoForge and Create API events weren't checked. |
| C5 | EMI and component variants | recipes work; index unknown | Per-grade recipes are valid. EMI's `Comparison` is set only through the Java plugin API. Whether its index lists variants separately is unread. |
| C6 | Detecting a fan current at a block | works | `EncasedFanBlockEntity.airCurrent` (`direction`, `pushing`, `maxDistance`, `bounds`) and `getSpeed()`. V already reads it: `gasFanRead` (2060), `gasFanLine` (2139). |
| M1 | MBD2 outputs with data set at run time | works, caveats | Outputs are `SizedIngredient`. Static `DataComponentIngredient` outputs insert `getItems()[0]` (components kept; `getItems()` bytecode not fully read). `onAfterRecipeModify` can `copy()` the recipe, rebuild its outputs and `setRecipe(copy)`; never mutate the shared recipe. Modify runs for every candidate in a search, so it must be side-effect free. Re-runs reuse the old modified recipe unless `alwaysTryModifyRecipe` is on. `onAfterRecipeWorking` with consume-after-working on sees the real stacks before they're consumed. Partial inputs consume the first matching slot. |
| M2 | Scripts reading and writing machine slots; recipe-free machines | works | `getTraitByName(name).storage` (`getStackInSlot`, `setStackInSlot`, `insertItem`, `extractItem`). `onTick` costs every tick. |
| M3 | Kinetic RPM | works | `getHolder().getSpeed()`. The `create_rotation` condition gates on an RPM band, and duration modifiers can key on it. Values are fixed when a recipe starts. |
| M4 | Handing on vs placing a block | works, caveats | Auto IO uses `insertItemStacked`, so components are kept. A script in `onRecipeFinish` can insert into a neighbour's capability or `setBlock` a layer block. For the layer path, declare no item output, or MBD2 fills the slot first. |
| M5 | Animation | works, caveats | A GeckoLib renderer per state, with animations named by state when `scheduleStateAnimation` is on. No RPM-linked speed. `tools/mbd2-gen.js` doesn't yet write GeckoLib renderer data; one editor-saved example is needed for the layout. |
| M6 | EMI for MBD2 | static yes, computed no | One EMI recipe per registered recipe. A computed output shows only as its template; the `onRecipeUI` client event can add a label. |
| K1 | KubeJS block entities | works | `be.data` (CompoundTag), `save()`, `sync()` with `enableSync()` (not yet used in the pack). Placed stacks' components persist in `BlockEntity.components`, and `copy_components` (source `block_entity`) or `copy_custom_data` returns them. No practical renderer. |
| K2 | Tint | works | Block: `.color(0, (state, level, pos, i) => ...)`, which can read a synced block entity. Item: `.color(i, (stack, i) => ...)`. `display_color_nbt` probably reads `dyed_color` (unconfirmed). |
| K3 | Models by data | works | `custom_model_data` overrides, or `ItemEvents.modelProperties` with a JS function reading `custom_data` (cheaper; untested). |
| K4 | New component types | **no** | Use `minecraft:custom_data` with fixed tag types (`3` and `3b` differ), and `ItemEvents.dynamicTooltips` / `modifyTooltips` for display. Stacking compares the whole component patch. |
| K5 | Layer blocks | works, caveat | `BlockProperties.LAYERS` and pre-built state arrays (V 837). Shears-only through hand-written loot with `match_tool`. **No per-layer collision shape**: one fixed shape or `noCollision`. |
| K6 | Particles and animated textures | partly | No `animateTick`. Use server `spawnParticles` from a random tick or block-entity tick. A custom particle registry exists (untested). `.mcmeta` should work (no pack example). |
| K7 | Many-valued properties | works (untested) | `Java.loadClass('...IntegerProperty').create('pattern', 0, 15)`, `.property(...)`. Hand-written or generated multipart blockstates (`gen.multipartState`). |
| G1 | New gases | easy | One `GAS_TABLE` row (S 60-161) plus a blockstate and layer models; reactions in `GAS_REACTIONS` (S 237-407). |
| G2 | Gas emitters and "no room" | pieces exist | `gasAdd(level, pos, gi, layers)` (V 988) returns the leftover. `gasAddRoom` (V 982) returns what fits. Startup blocks reach V through a `global` queue (S 680 `GAS_INBOX`, drained at V 1702). **Gas can't exist in water** (`gasCell` returns `GAS_BLOCKED`). |
| G3 | Gas in a permeable block | no | Permeable blocks are skipped. A `GAS_SENSORS` entry (S 446, empty) on a block-entity block's faces reads adjacent cells, polled every 20 ticks or more. |
| G4 | Gas for machines | works | Every gas is a fluid `faetouched:<key>` tagged `#faetouched:gases`; the collector tank is 4000 mB. |
| G5 | Querying a cell | works | `gasCell(level, pos)` (V 774): gas is `code >> 4`, layers `code & 15`. `gasWrite` (V 821). |
| G6 | Growth-by-rule | no | Block results exist only as reaction results; a kelp-like strand is plain random-tick logic. |
| E1 | EntityJS moths | works | `customGoal` / `arbitraryGoal` (`AddGoalSelectorsEventJS`). No move-to-block goal (commented out at line 323), so script it as `smoke_goals.js` 149-181 does. `biomeSpawn` and `spawnPlacement` builder methods exist; natural spawning is untested in the pack. The pack's flyer uses Alex's Mobs' `FlightMoveController`. |
| W1 | Clam worldgen | works (unverified JSON) | The pack injects features with NeoForge `neoforge:add_features` biome modifiers (`kubejs/data/faetouched/neoforge/biome_modifier/add_ore_bog_iron_swamp.json`). `random_patch` with a waterlogged `simple_block` is unconfirmed; nothing in the pack to copy. `unbreakable()` exists and stops pistons too. |
| X1 | Crop growth hooks | caveat | `CropBlockBuilder`: `age`, `growTick(cb => chance)`, `randomTick`. The order of the callback vs the growth decision is unread. |

## Unconfirmed

To test in game:

- `getItems()` keeping components on MBD2 outputs.
- Rhino call shapes for MBD2's `Content` and `setRecipe`.
- `enableSync` and tint refresh.
- `copy_components` on KubeJS block entities.
- `IntegerProperty.create` from a startup script.
- `.mcmeta` animation.
- `modelProperties` callbacks.
- EMI's index of variants.
- EntityJS natural spawning and vanilla flying controls.
- The `random_patch` JSON.
- Whether `#c:tools/shear` exists.
