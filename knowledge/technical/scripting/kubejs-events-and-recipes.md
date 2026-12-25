---
title: KubeJS Events & Recipes
summary: Core KubeJS 7 block, item, entity, level, and recipe event hooks, automation behavior, level/position traps, and recipe viewer integration.
kind: reference
status: active
updated: 2026-12-20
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
| `BlockEvents.leftClicked`, `placed`, `broken` | `block`, `player` | Results. `broken` fires for player breaks only (`ServerPlayerGameMode` posts `BlockEvent.BreakEvent`); Create drills (`BlockHelper.destroyBlock`), contraptions, `/setblock`, and explosions do **not** fire it. A deployer's punch likely fires it (untraced). |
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
| `EntityEvents.death`, `beforeHurt`, `afterHurt`, `checkSpawn`, `spawned`, `drops` | `entity`, damage source, drops | Results on all except `afterHurt`. |
| `LevelEvents.tick` (per dimension), `beforeExplosion`, `afterExplosion` | `level`, `explosion` | Keep per-tick polls cheap. No native weather-change or lightning event: compare `level.raining` / `level.thundering` on tick and catch lightning via `EntityEvents.spawned('minecraft:lightning_bolt')`. |
| `PlayerEvents.tick`, `inventoryChanged`, `loggedOut`, `stageAdded` | `player` | `loggedOut` fires `SimplePlayerKubeEvent` (`e.player`); always clear held references to block entities on logout. |
| `ServerEvents.tick` | `server` | Global per-tick poll. Fires as `MinecraftServer.tickServer` returns, after every `ServerTickEvent.Post` listener, so a timer in such a listener misses all scripts. |

## Recipe Hooks

| Hook | Purpose |
|---|---|
| `ServerEvents.recipes` | Add, remove, and replace recipes; use `event.custom(json)` for any serializer without a KubeJS schema ([Live Pack Recipe Types](recipe-types.md)). |
| `ServerEvents.afterRecipes` | Inspect the finalized recipe set after modifications. |
| `.modifyResult('id')` + `ServerEvents.modifyRecipeResult('id', e => ...)` | **On-craft dynamic function** for KubeJS shaped/shapeless crafting. Reads the grid and sets the output with **`event.success(stack)`** (a plain `return stack` is discarded and returns `null`; verified headless 2026-12-01 in spike B1, works in crafting tables and Create mechanical crafters). |
| `.customIngredientAction(slot, 'id')` + `ServerEvents.modifyRecipeIngredient('id', ...)` | Per-slot custom remainder logic after crafting. |
| `.keepIngredient(slot)`, `.damageIngredient(slot, n)`, `.replaceIngredient(slot, stack)`, `.consumeIngredient(slot)` | Built-in grid actions for durable tools, stencils, and empty containers. |

These callbacks apply only to crafting-table recipes registered through KubeJS. Vanilla smithing transforms (`minecraft:smithing_transform`) automatically copy the base item's data components to the result before applying recipe patches.

## Level Values & Runtime Traps

- **Time & weather:** `level.time` (KubeJS remaps `getGameTime` to `getTime`), `level.dayTime`, `level.moonPhase` (`0`–`7`, untested on dedicated server), `level.raining`, `level.thundering`, `level.isRainingAt(pos)`, and `level.spawnLightning(x, y, z, visualOnly)`.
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
