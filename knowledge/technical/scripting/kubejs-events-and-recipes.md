---
title: KubeJS Events & Recipes
summary: Core KubeJS 7 block, item, entity, level, and recipe event hooks, automation behavior, level/position traps, and recipe viewer integration.
kind: reference
status: active
updated: 2026-12-30
covers:
  - reference/dumps/recipe_type.txt
relates_to:
  - knowledge/technical/scripting/kubejs-gui-and-blocks.md
  - knowledge/technical/scripting/create-and-mod-hooks.md
  - knowledge/technical/scripting/recipe-types.md
---

# KubeJS Events & Recipes

Verified from the installed KubeJS 7 (`2101.7.2-build.381`) and NeoForge `21.1.265` jars. **Result** indicates the event is registered with `.hasResult()` so a handler can cancel or return a value.

## Block Events

| Hook | Payload | Notes |
|---|---|---|
| `BlockEvents.rightClicked` (targeted) | `player`, `block` (`LevelBlock`), `hand`, `item`, `face`, `hit` | Result. **Fires for Create's deployer:** KubeJS has no fake-player filter and `DeployerHandler` posts NeoForge's right-click event (not when facing air). Cancelling stops the deployer; `event.player.fake` is `true`. |
| `BlockEvents.leftClicked`, `placed`, `broken` | `block`, `player` | Results. `broken` fires for player breaks only (`ServerPlayerGameMode` posts `BlockEvent.BreakEvent`); Create drills (`BlockHelper.destroyBlock`), contraptions, `/setblock`, and explosions (read in the jar only) do **not** fire it. A deployer's punch likely fires it (untraced). |
| `BlockEvents.drops` | `level`, `block`, `tool`, `xp`, item list (`add`, `remove`) | Result. Mutates broken block drops. |
| `BlockEvents.randomTick` | `level`, `block`, `random` | Fires only on blocks that already tick randomly. Use `BlockEvents.modification` (`setRandomTickCallback`, `setIsRandomlyTicking`) to enable random ticking on existing blocks. |
| `BlockEvents.blockEntityTick` | `level`, `block`, `tick`, `cycle` | KubeJS-registered block entities only ([KubeJS GUIs & Block Entities](kubejs-gui-and-blocks.md)). |
| `BlockEvents.detectorChanged`, `detectorPowered`, `detectorUnpowered` | detector ID, `level`, `powered` | KubeJS detector blocks; redstone-driven and automatable. |
| `BlockEvents.farmlandTrampled`, `startedFalling`, `stoppedFalling`, `picked` | block / entity context | Select handlers support results. |

## Item, Entity, Level & Server Events

| Hook | Payload | Notes |
|---|---|---|
| `ItemEvents.rightClicked`, `entityInteracted`, `firstRightClicked` | `player`, `hand`, `item`, `target` | Results on the first two. `rightClicked` does **not** fire for Create deployers (which invoke `Item.use` directly); target is optional (`ItemEvents.rightClicked(e => ...)`). |
| `ItemEvents.crafted`, `smelted` | `player`, `item`, `grid` | Player-side events; Create crafters, deployers, and hopper-fed furnaces likely skip them (unconfirmed). |
| `ItemEvents.canPickUp`, `pickedUp`, `dropped`, `foodEaten`, `destroyed` | item / player context | Standard inventory and drop lifecycle hooks. |
| `ItemEvents.modification` (startup) | item properties | Modifies properties including crafting remainder (`ItemModifications`). |
| `EntityEvents.death`, `beforeHurt`, `afterHurt`, `checkSpawn`, `spawned`, `drops` | `entity`, damage source, drops | Results on all except `afterHurt`. `checkSpawn` comes once for each creature about to appear, after the game has judged place, distance, light and room, not for each attempt; `getType()` says what kind of spawn it is. **Refusing a rider** (the skeleton that one spider in a hundred carries) leaves it on the spider without being in the world, and the spider never moves again: call `stopRiding()` on what was refused at the end of the tick ([Wards](../../world/creatures/wards.md#how-it-works)). |
| `LevelEvents.tick` (per dimension), `beforeExplosion`, `afterExplosion` | `level`, `explosion` | Keep per-tick polls cheap. No native weather-change or lightning event: compare `level.raining` / `level.thundering` on tick and catch lightning via `EntityEvents.spawned('minecraft:lightning_bolt')`. |
| `PlayerEvents.tick`, `inventoryChanged`, `loggedOut`, `stageAdded` | `player` | `loggedOut` fires `SimplePlayerKubeEvent` (`e.player`); always clear held references to block entities on logout. |
| `ServerEvents.commandRegistry` | `register` | Adds a command: [below](#adding-a-command). |
| `ServerEvents.tick` | `server` | Global per-tick poll. Fires as `MinecraftServer.tickServer` returns, after every `ServerTickEvent.Post` listener, so a timer in such a listener misses all scripts. |

## Adding a Command

In a server script, as `faetouched_vein_command.js` and `structure_dev.js` do:

```js
var MyRootCommands = Java.loadClass('net.minecraft.commands.Commands')
ServerEvents.commandRegistry(event => {
  event.register(MyRootCommands.literal('myroot')
    .requires(src => src.hasPermission(2))
    .then(MyRootCommands.literal('thing').executes(ctx => {
      ctx.source.sendSystemMessage(Text.of('Done'))
      return 1
    })))
})
```

- **Name the class in a variable that ends in `Commands`.** `tools/commands.js` finds commands by that spelling: one written with `event.commands.literal(...)` is not seen, and the check passes without it.
- **List it in `visualizer/commands.json`:** the root under `roots`, with its script, and a line for each command in a group under `groups` (the pack's own are in `pack`). `op` is the level the code asks for:

```json
"myroot": { "src": ["minecraft/kubejs/server_scripts/my_script.js"] }
{ "cmd": "/myroot thing", "does": "Says that it is done.", "side": "server", "op": 2, "use": "check" }
```

- **Then** run `node tools/commands.js`, which writes `COMMANDS.md`, and `node tools/commands.js --check`, which says what is missing. `node tools/verify.js`, with or without `--changed`, runs that check too.

## Adding an Item and Its Recipes

As `faetouched_metals.js` does, which is two files of one name:

```js
// startup_scripts/faetouched_example.js
StartupEvents.registry('item', e => {
  e.create('faetouched:example_alloy').displayName('Example Alloy')
})

// server_scripts/faetouched_example.js
ServerEvents.recipes(e => {
  e.shaped('faetouched:example_alloy', [' I ', 'IGI', ' I '], { I: 'minecraft:iron_ingot', G: 'minecraft:gold_ingot' })
    .id('faetouched:example/example_alloy')
  // Another mod's recipe, taken out by the recipe's own ID, and one in Create's mixer in its place
  e.remove({ id: 'somemod:some_recipe' })
  e.recipes.create.mixing(Item.of('somemod:thing', 2), ['3x minecraft:copper_ingot', 'faetouched:example_alloy'])
    .id('faetouched:example/thing_mixing')
})
```

- **Its picture** is `minecraft/kubejs/assets/faetouched/textures/item/example_alloy.png`; KubeJS makes the model.
- **IDs:** each recipe gets a `faetouched:` one of its own, and the item a line in `reference/dumps/extra-ids-<system>.txt`. A recipe's ID is in the mod's jar, as the path of its file under `data/<mod>/recipe/`.
- **In a mixer** the matching recipe with the most ingredients runs, so none may be a part of a bigger one's.
- **Check:** `node tools/id-check.js --changed` and `node tools/kubejs-lint.js`. An unknown name fails, and so does another mod's recipe ID that no list holds yet: once seen in the jar, it goes into an `extra-ids` file ([ID guard](../../maintainer/knowledge-tools.md)).
- **Load:** the item and its picture need a restart, the recipes `/reload` ([what needs which](../../guides/testing/dev-loop-and-author-checks.md)).

## Recipe Hooks

| Hook | Purpose |
|---|---|
| `ServerEvents.recipes` | Add, remove, and replace recipes; use `event.custom(json)` for any serializer without a KubeJS schema ([Live Pack Recipe Types](recipe-types.md)). |
| `ServerEvents.afterRecipes` | Inspect the finalized recipe set after modifications. |
| `.modifyResult('id')` + `ServerEvents.modifyRecipeResult('id', e => ...)` | **On-craft dynamic function** for KubeJS shaped/shapeless crafting. Reads the grid and sets the output with **`event.success(stack)`** (a plain `return stack` is discarded and returns `null`; verified headless 2026-12-01 in spike B1, works in crafting tables and Create mechanical crafters). |
| `.customIngredientAction(slot, 'id')` + `ServerEvents.modifyRecipeIngredient('id', ...)` | Per-slot custom remainder logic after crafting. |
| `.keepIngredient(slot)`, `.damageIngredient(slot, n)`, `.replaceIngredient(slot, stack)`, `.consumeIngredient(slot)` | Built-in grid actions for durable tools, stencils, and empty containers. |

These callbacks apply only to crafting-table recipes registered through KubeJS. Vanilla smithing transforms (`minecraft:smithing_transform`) automatically copy the base item's data components to the result before applying recipe patches.

## Taking an Item Out of Play

Twilight Forest's four magic trees are the worked example. Each part has a file of its own:

| Part | Where | Example |
|---|---|---|
| Recipes that make it | a server script | `server_scripts/faetouched_magic_trees.js` |
| Its place in EMI and JEI | a client script | `client_scripts/faetouched_twilight_hidden.js` (its list is written by `tools/twilight-closed.js`: put other items in a script of their own) |
| Loot | a copy of each table without the item, at the table's own path under `minecraft/kubejs/data/` | `data/twilightforest/loot_table/tree_cache.json` |

```js
// server_scripts: an ID, or a regex for many
ServerEvents.recipes(e => { e.remove({ output: 'somemod:thing' }) })
// client_scripts
RecipeViewerEvents.removeEntries('item', e => e.remove(['somemod:thing']))
```

- **Find the tables:** `node tools/jar.js grep <mod> somemod:thing` lists the jar's files that name the item, and `node tools/jar.js read <mod> <entry>` prints one to copy. Look under `loot_modifiers/` too: those add items to tables that don't name them. Other mods' jars can name it as well.
- **What is left:** hiding only hides. The item still exists, works and can be given, and trades, mob drops and worldgen are sources of their own.
- **Item Obliterator and Reliable Remover** are installed and can disable whole items, but the pack has no rule in either.
- **Check:** `node tools/id-check.js --changed` and `node tools/kubejs-lint.js`; in the game look the item up in EMI, and roll a changed table with `/loot give @s loot <table>`.

## Level Values & Runtime Traps

- **Time & weather:** `level.time` (KubeJS remaps `getGameTime` to `getTime`), `level.dayTime`, `level.moonPhase` (`0`–`7`, untested on dedicated server), `level.raining`, `level.thundering`, `level.isRainingAt(pos)`, and `level.spawnLightning(x, y, z, visualOnly)`.
- **The day runs apart from game time here:** BetterDays halves the speed of the day and runs sleep up to 55 times faster (`minecraft/config/betterdays-common.toml`). Measure lengths of time in game time, and use the day time only for where the sun stands.
- **`getHeight` on ungenerated chunks:** `findClosestBiome3d` queries biome noise only, so returned coordinates are usually ungenerated and `level.getHeight` returns the world floor. Call `level.getChunk(cx, cz)` first before sampling heights.
- **`BlockPos.asLong()` precision loss:** JavaScript numbers are IEEE-754 doubles (53-bit integer precision), and `BlockPos.asLong()` exceeds `2^53` once `|x| >= 32,768`, causing distant positions to collide. Key queues on `BlockPos` objects inside Java collections (as `faetouched_gases.js` does).
- **`JsonIO.readJson` silent null:** Returns `null` without throwing when a file is missing; always validate the returned object shape instead of relying on `try`/`catch`.

## Showing Scripted Processes in Recipe Viewers

- `RecipeViewerEvents.addInformation` adds a text info page to an item in EMI and JEI. KubeJS 7 cannot register custom recipe categories.
- EMI datapack recipes support `emi:world_interaction` ("use X on Y" layouts) and `emi:info` for in-world scripted processes (full JSON schema not yet documented in the pack).

## Open Questions

- Verify `level.moonPhase` on a dedicated server.
- Document the exact JSON schema for EMI's `emi:world_interaction` data recipes.
- Confirm whether `ItemEvents.crafted` and `ItemEvents.smelted` fire for automated crafting/smelting.

## Sources

- Installed jars (`kubejs-neoforge-2101.7.2-build.381.jar`, NeoForge `21.1.265`, Create `6.0.10`), inspected via `javap` (2026-11-18, 2026-11-21, 2026-11-25).
- Research report: `reference/research/2026-11-18-hook-checks.md`.
- Archived full v1 monolith: [archive/v1-snapshots/apis/kubejs-hooks.md](../../archive/v1-snapshots/apis/kubejs-hooks.md).
