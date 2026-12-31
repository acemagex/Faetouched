---
title: MBD2 Machine Design
summary: Multiblocked2 patterns, filler-tier recipe modifiers, ports, recipes, scripted block effects, proxy-while-formed visuals, rendering, and lag rules.
kind: reference
status: active
updated: 2026-12-31
depends_on:
  - knowledge/decisions/0013-factories-use-mbd2.md
relates_to:
  - knowledge/gameplay/factories.md
  - knowledge/technical/mbd2/mbd2-kubejs-and-testing.md
  - knowledge/technical/mbd2/mbd2-file-format.md
---

# MBD2 Machine Design

Architecture and design rules for Multiblocked2 (`21.1.3`) machines in Faetouched, verified from the `21.1.3` source (`com/lowdragmc/mbd2/`).

## Patterns (Multiblock Frames)

- **Slot predicates (`api/pattern/predicates/`):** Match blocks, tags, partial blockstates, full blockstates, or fluids. Each slot supports optional NBT matching, overall and per-layer min/max counts, an IO direction, a recipe slot name, and restricted recipe logics (`PatternPredicate`).
- **Blockstate matching:** A plain block slot matches any blockstate; a partial-state slot checks only listed properties, so active cores or filled hoppers remain valid.
- **Repeatable slices (`aisleRepetitions`):** One multiblock definition supports variable frame sizes by repeating slices between min and max counts.
- **Rotation:** Patterns rotate with the controller's facing (per-slot `rotateFollowController`); mirroring is not supported.

## Filler Tiers (Recipe Modifiers)

- **Modifiers (`RecipeModifier`):** Scale input/output amounts (`value * multiplier + addition`), duration, and `maxParallel` whenever their conditions pass. Multiple active modifiers merge order-independently (multipliers multiply, additions add via `ContentModifier.merge`).
- **`blocksInStructure` (`BlockCondition`):** Counts matching blocks in the formed structure between min and max bounds. **Takes explicit block lists, not tags** — machine definitions load before tags, so tier block lists must be written or generated ahead of time (e.g., from `reference/dumps/full/tags.txt`).
- **Threshold vs per-slot tiers:** Threshold tiers ("≥ 8 tier-2 fillers: duration × 0.8") and minimum-tier gates run natively with zero script. Per-slot linear scaling requires an `onBeforeRecipeModify` or `onAfterRecipeModify` script counting blocks and applying a modifier.
- **Upgrade parts:** MBD2 part blocks can attach recipe modifiers directly to themselves or their controller.

## Ports & Logistics

- Ports are separate MBD2 part definitions carrying capability traits (item slots, fluid tanks, Forge energy, entity handler) placed in pattern slots with configured IO directions.
- `ItemSlotCapabilityTrait` supports configurable neighbor auto-IO (`handleAutoIO`) for bus-to-core-to-bus factory loops (untested in game).

## Recipes, Conditions & Block Effects

- **Built-in content (`MBDRecipeSchema`):** Items (`inputItems`/`outputItems` + durability), fluids, Forge energy, entities (`EntityHandlerTrait` scans an AABB around the machine; consumption untested), Create stress, and Create RPM — with `perTick`, `chance`, `tierChanceBoost`, `priority`, `duration`, `slotName`, `uiName`, custom data fields, and viewer-hiding flags.
- **Item output data components:** A script can write them on a finished run's outputs (seen working: spike B2, Qualia's carry rules). Whether components written in the recipe's own output survive is untested, and the default Java builder strips them. **Graded outputs can stop a machine:** an output slot takes only the same item with the same components, so a run whose value differs from what lies there waits and uses nothing up, and nothing says why (read in its code; a tank was seen to do it with a fluid). Empty the slot after each run, or write a value that cannot differ.
- **Built-in conditions:** `biome`, `dimension`, `dayTime`, `raining`, `thundering`, `positionY`, `light`, `redstoneSignal`, `blocksInStructure`, `machineLevel`, `machineData`, and `rotationCondition` (Create); each can be inverted or grouped as alternatives.
- **`heddle_rule` (Heddle 0.36.0):** the recipe runs only while a [Heddle rule](../../../suite/heddle/docs/rules-in-machine-recipes.md) holds at the machine, such as a full moon, a storm or a named predicate file, and says it in plain words. It is asked once per tick of work.
- **Scripted behaviors (not built in):** XP, loot-table, and command outputs, chunkload/effect requirements, and block-placing/breaking actions use machine event scripts:
  - **Block requirement:** Check offset coordinates (rotated via `getFrontFacing()` from `getPos()`) in `onBeforeRecipeWorking`; call `e.event.setCanceled(true)` to abort before starting. Recipe viewers probably don't show such a requirement (unchecked): tell the player another way.
  - **Block effect:** Call `setBlock` / `destroyBlock` in `onRecipeFinish` or `onAfterRecipeWorking` on `e.event.machine.getLevel()`. Keep target blocks outside the pattern or in slots accepting both before/after states so mutating them does not break the multiblock.
  - **Data-driven scripts:** Attach per-recipe parameters with `.addDataString`/`.addDataNumber`/`.addDataBoolean` and read `e.event.recipe.data` from one shared handler.

## Proxy-While-Formed Visuals & Rendering

- **Proxy rendering (`ProxyWhileFormed`):** Formed multiblocks can swap matched blocks for `ProxyPartBlock` entities that render from their predicate's own state machine (`formed` > `working` > `waiting`, `suspend`, `unformed`) keyed by the controller's active state name, restoring the original block + block entity data when unformed. A proxied slot can also pass on the controller's capabilities (`proxyCapabilities`, untested). `tools/mbd2-gen.js` refuses `proxyWhileFormed` until something needs it.
  - **Layered models (recommended):** The controller renders the frame shell while each filler predicate renders its own formed piece, keeping model count additive (`frames + fillers × roles`) rather than multiplicative.
  - **Variant states:** An `onStructureFormed` script can pick `setMachineState('formed_<variant>')` so both controller and proxies switch together.
  - **Custom script renderer (`custom_script`):** Draws dynamically from synced custom data every frame; reserve for rare showpieces.
  - **Limit:** Proxies cannot inspect neighboring fillers, so connected textures across adjacent fillers are unsupported.
- **Renderers & VFX:** Each state configures a renderer (`json_model` baked block model or `geckolib_model` animation — MBD2 `21.1.3` compiled against GeckoLib `4.8.4`, pack runs `4.9.6`), hitbox, light level, render box, render distance, sound, and [Photon](../mods/content-and-qol/photon.md) VFX. Reserve animated block-entity renderers for showpieces; see [Blockbench Playbook](../../guides/blockbench/index.md).
- **Previews:** Built-in in-world preview renderer + gadget item (`mbd2-common.toml` defaults to `10 s` preview and error-marker durations), plus EMI/JEI plugins via [LDLib2](../mods/core-and-tooling/ldlib2.md).

## Performance Rules (GTNH-Derived)

MBD2's `RecipeLogic` already polls idle machines only every 5 ticks on a staggered offset (`getOffsetTimer() % 5`), running full recipe searches only after a notified trait change, recipe reload, or 20 quiet polls (100 ticks). Preserve that efficiency with five rules:

1. **React to events, never poll every tick:** Put logic in recipe/neighbor/structure events rather than `onTick`. When periodic work is unavoidable, gate on `machine.getOffsetTimer() % N == 0`, never raw game time.
2. **Preserve change tracking:** Only `item_slot`, `fluid_tank`, and `forge_energy_storage` implement `notifiesAllChanges() == true`; adding any other input trait (e.g., `entity_handler`) forces a full recipe search on every idle poll. Keep `alwaysSearchRecipe` off (the key in the file; a wrong key is ignored without a word) and never override `searchRecipe`.
3. **Keep idle machines silent:** Do not run world scans while idle, and do not cancel `onTick` to throttle (cancelling `onTick` skips MBD2's own recipe logic and auto-IO).
4. **Batch fast recipes:** Scale high-speed tiers with `maxParallel` and duration modifiers rather than sub-second cycles.
5. **Measure before and after:** Profile with `spark` on identical worlds across ≥ 3 runs, checking worst tick alongside average ([Testing Loop](../../guides/testing/index.md)).

## Open Questions

- Not seen in the game yet, only read in the source: cancelling a recipe from `onBeforeRecipeWorking`, block changes from recipe events, and proxy looks.
- Measure formed-structure recheck cost when Create belts, funnels, and hoppers change state inside a frame.
- Confirm whether `EntityHandlerTrait` inputs consume matched entities.
- Verify MBD2's GeckoLib renderer in game with installed GeckoLib `4.9.6`.
- Decide whether filler-tier block lists are generated from tag dumps or maintained manually.

## Sources

- Multiblocked2 `21.1.3` source (`972c48a`) and installed jar (`Multiblocked2-1.21-1.21.1-21.1.3-all.jar`).
- `reference/research/2026-11-23-gtnh-performance.md` (GTNH recipe-check and batch-mode PRs).
- Archived v1 monolith: [archive/v1-snapshots/apis/mbd2-machines.md](../../archive/v1-snapshots/apis/mbd2-machines.md).
