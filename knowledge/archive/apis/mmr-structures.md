---
type: Scripting API
title: MMR structures
description: How Modular Machinery Reborn machines and structures were defined, for the record (MMR disabled 2026-11-20; see MBD2 machines).
tags: [factories, multiblock, kubejs, datapack]
mods: { kubejs: "2101.7.2-build.381", create: "6.0.10", emi: "1.1.24+1.21.1+neoforge" }
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:23:09Z }
sources:
  - id: f8
    resource: ../../reference/research/2026-11-11-stack-limits.md
    title: Stack limits research report (F8, 2026-11-11), section 1d
  - id: mmr-jar
    resource: ../../minecraft/mods/modular_machinery_reborn-1.21.1-3.0.25.jar.disabled
    title: Installed MMR 3.0.25 jar (MMRWorldSavedData bytecode)
  - id: mmr-src
    resource: https://github.com/alec016/modular-machinery-reborn
    title: MMR source, detached checkout at 828278c (mod_version 3.0.23; the installed jar is 3.0.25; upstream 1.21-NeoForge has moved on); clone in reference/source/mmr-src
  - id: mmrc-src
    resource: https://github.com/marcin212/MMR-Create
    title: MMR Create source at dc44977 (mod_version 0.1.1); clone in reference/source/mmr-create-src
  - id: mmr-examples
    resource: ../../reference/source/mmr-src/kubejsExample/server_scripts/Structures/
    title: MMR's own KubeJS examples
  - id: create-jar
    resource: ../../minecraft/mods/create-1.21.1-6.0.10.jar
    title: Create 6.0.10 jar (MillstoneBlockEntity and ChuteBlockEntity bytecode)
---

> **Deprecated on 2026-11-20:** [decision 0013](/decisions/0013-factories-use-mbd2.md) replaced MMR and MMR Create with Multiblocked2, and both are disabled. The current notes are in [MBD2 machines](/apis/mbd2-machines.md). This page stays as the record of what MMR could do, for comparison if the choice is revisited.

# Summary

Read from the source at the installed version by a researcher on 2026-10-23; the key points (tag matching, the rematch hook, the LDLib2 gate) were spot-checked in the source. Nothing here is tested in game yet. Java paths are relative to `src/main/java/es/degrassi/mmreborn/` in the MMR clone.[^mmr-src]

# Where machines live

- Datapack JSON at `data/<namespace>/machines/<name>.json`; the ID comes from the path. Keep config `machine_directory` at its default `machines`: the reload listener reads it, but `getMachineLocation` hardcodes `machines/` (`common/machine/MachineJsonReloadListener.java:90`). The listener recognises KubeJS pack sources, so `kubejs/data/` should work (untested). Machines reload with `/reload`.
- KubeJS 7: `MMREvents.machines(e => e.create("ns:id").name(..).structure(MMRStructureBuilder.create().pattern([[..]]).keys({..})).addModifier(..))`. Recipes: `event.recipes.modular_machinery_reborn.machine_recipe(machineId, ticks)`. JSON and KubeJS machines coexist.[^mmr-examples]
- There is one controller block, `modular_machinery_reborn:controller`; which machine it is sits in an item data component.

# Structure format

- `structure.pattern`: layers bottom to top (Y), rows are Z, columns X, written for a controller facing north. All layers the same size; no size cap in code.
- `structure.keys`: one character per ingredient. Reserved: `m` the controller (exactly one), space matches anything, `_` anything except a controller.
- An ingredient is a block ID, a `#tag`, a `!negation`, a list `"[#a, minecraft:stone]"` (split on comma-space), or `{ "ingredient": [..], "not": false }` (`api/BlockIngredient.java`).
- Rotation: the four horizontal facings. No mirroring, no vertical rotation.

# What a slot matches

- **Tags and lists: yes**, unioned. Matching is live (`state.is(tag)`).
- **Blockstate: only properties you write.** A hopper's `enabled`, a funnel's state or a belt's slope are ignored unless listed (`api/PartialBlockState.java`).
- **Block entity data: ignored unless NBT is written.** A running millstone or a full hopper still matches.
- **Don't write `axis` properties, nor `facing` on vanilla blocks**: axis properties never rotate with the controller, and listed facings rotate only on non-vanilla blocks (`PartialBlockState.rotate`).
- `min_blocks` caps or floors block counts. Suspected bug: any `min` above 1 may fail during counting (`MinBlocksPredicate.compute`); `max` alone looks safe. Test before relying on it.

# Modifiers (filler tiers)

- `structure.modifiers`: `{ "replacement": <ingredient>, "position": [x,y,z], "modifiers": [ { "requirement", "mode", "operation", "modifier", "chance"?, "min"?, "max"? } ] }`. The replacement is merged into what the pattern allows at that position, so it can be an optional or alternative block.
- Several entries can share a position (one per tier tag); only those matching the placed block apply. Each matched modifier is applied in turn to the running value (`api/crafting/CraftingContext.java`, `getModifiedValue`), so additions add up across slots and multiplications compound. Rewarding each better filler is native; "every slot at least tier 2" is not (use a recipe structure requirement, a function requirement, or `min_blocks` once its suspected bug is tested).
- Targets: speed, item, fluid, energy, experience, durability, loot table, fuel and others; world-state types are blacklisted.
- Speed acts on recipe time: `multiplication 0.5` doubles speed. MMR's own example comment has it backwards (`kubejsExample/server_scripts/Structures/modifiers.js`, lines 129-131 against 185-190: netherite's multiply 1.2 lengthens recipe time). Use one operation per target; mixed addition and multiplication apply in undefined order.
- Modifiers can't unlock recipes. Recipes belong to a machine ID only.

# Sizes and parallelism

- One structure per machine: each frame size is its own machine ID, with recipes duplicated by a KubeJS loop. Alternatively one pattern with optional slots.
- Parallel hatches (`modular_machinery_reborn:parallel_hatch_basic`, `_medium`, `_advanced`, `_ultimate`, `_max`) in the structure set concurrent recipes: 2, 25, 50, 100, 256 by default (`config/modular_machinery_reborn/base/parallel_hatch.toml`). Without one, a machine runs one recipe.

# Recipe requirements and world interaction

- Types: item, fluid, energy (and per-tick forms), speed, durability, experience, fuel, loot table, dimension, biome, weather, time, height, chunkload, redstone, command, entity types, function, structure. World-state types each need a sensor block in the structure.
- **Structure requirement**: a sub-pattern anchored at a `modular_machinery_reborn:structure_checker` block, checked per recipe, and able to place or break blocks as a recipe effect.
- **Function requirement**: calls `MMREvents.recipeFunction('id', e => ..)` with the controller and level, so a script can read or write neighbouring blocks. The escape hatch, script-heavy.
- **A recipe can't push its outputs into an arbitrary block**; only a function-requirement script can. Item buses move items each tick between themselves and adjacent item handlers: output buses push (`common/entity/ItemOutputBusEntity.java`), input buses pull (`common/entity/ItemInputBusEntity.java`). Every side starts disabled (`IOSideConfig.Template.DEFAULT_ALL_DISABLED` in `common/entity/base/TileItemBus.java`) and is turned on per side in the bus GUI. Create's millstone registers a block item handler,[^create-jar] so an output bus to millstone to input bus loop should work, and Create chutes also register an item handler[^create-chute]. Untested; the recipe's timing stays MMR's. An input bus pulls from every adjacent inventory on its enabled sides, so keep those neighbours clean.

# mmrcreate 0.1.1

- Requirement `mmrcreate:kinetic`: `{ "type": "mmrcreate:kinetic", "mode": "input", "rmp": 0, "stress": 1024 }`. The field really is `rmp` (upstream typo) and is required even for input.[^mmrc-src]
- Input hatches in 8 tiers by 3 speeds (slow, medium, fast) plus one output hatch. Available stress is speed times the tier's impact (1 to 128 by default); the recipe errors any tick it falls short. Stress gates, it doesn't scale speed.
- KubeJS: `requireKinetic(stress)` and `produceKinetic(rpm, stress)`.
- Rotation of the hatches (axis blocks) and rendering in Create 6.0.10 are unverified.

# Previews

- **In world**: right-click a placed controller with `modular_machinery_reborn:blueprint`, or use the controller GUI's structure tab. Ghost blocks show for at least 10 s (longer for slots whose tag has many blocks), tags cycle each second, wrong blocks get a red overlay. The tab can also place the structure from inventory.
- **EMI and JEI**: each machine gets a recipe category. The 3D structure view in both needs LDLib2 (`common/util/Mods.java`, checked in `common/integration/emi/MMREmiPlugin.java` and `common/integration/jei/MMRJeiPlugin.java`). LDLib2 wasn't installed while MMR was in use; it came in with Multiblocked2 on 2026-11-20, after MMR was disabled.

# Performance

Corrected 2026-11-11 from the [stack limits report](../../reference/research/2026-11-11-stack-limits.md) (section 1d), which has the code paths.[^f8] Nothing here is measured.

- **Unformed controllers are checked on real time, not game ticks.** A background thread wakes every 250 ms and counts `check_structure_ticks` (5) of those periods, so each unformed controller gets a full pattern match about every 1.25 seconds, run on the server thread (`api/controller/MMRWorldSavedData.java`; the 250 ms schedule is in the 3.0.25 jar[^mmr-jar]). An earlier version of this page said "every 5 ticks".
- **Formed controllers don't poll.** A mixin on block updates reruns the full match whenever a blockstate changes at any pattern position, including "anything" cells (`mixin/LevelMixin.java`). Block entity changes don't trigger it. The hook itself runs for every such block change in the world.
- So logistics blocks that flip blockstate (hoppers, funnels, belts) trigger a full rematch each time. Unmeasured on big frames.
- **Every controller holds 256 processor cores**, formed or not: the larger of `maxParallel` (256) and the biggest parallel hatch's `max` (256). All are looped each tick and all are saved (`common/manager/crafting/MachineProcessor.java`). To shrink them, both settings have to come down.
- `check_recipe_ticks` is 20 game ticks in code and in the pack's config; the config file's own comment says 80.

# Open questions

MMR and MMR Create are disabled since 2026-11-20 (decision 0013: Multiblocked2 replaced them): these lines stay as the record and won't be checked.

- Does `min_blocks` with `min` above 1 fail in game?
- Do tag slots show in the ghost preview and auto-place (tag contents may be cached before tags bind)?
- Answered, read from the Create 6.0.10 jar (`MillstoneBlockEntity`), not tested in game: every side accepts the same handler; insertion goes only to the input slot and only for items the millstone can process, and extraction comes only from the output slots.[^create-jar]
- Real cost of rematches on a large frame with busy logistics.
- mmrcreate's kinetic hatches in game: rotation, rendering, Create 6.0.10.
- Whether `minecraft:cave_air` matches a `minecraft:air` key.

[^f8]: `reference/research/2026-11-11-stack-limits.md`, section 1d and its footnotes: read from the 3.0.23 source and checked method by method in the 3.0.25 jar.
[^mmr-jar]: `es/degrassi/mmreborn/api/controller/MMRWorldSavedData` in the installed jar: `scheduleAtFixedRate` with a period of 250 milliseconds (bytecode, reread 2026-11-11).
[^mmr-src]: MMR source at the 3.0.23 commit, paths as given in each section.
[^mmrc-src]: Under `src/main/java/com/bymarcin/mmrcreate/`: `data/RequirementKinetic.java`, `Config.java`; and the README.
[^create-jar]: `MillstoneBlockEntity` registers `Capabilities.ItemHandler.BLOCK` with a per-side provider and an inner `MillstoneInventoryHandler`; read from the installed jar's bytecode on 2026-11-25, not tested in game: the capability provider ignores the direction and returns one handler, insertion goes only to the input slot and only for items it can process, and extraction comes only from the output slots.
[^mmr-examples]: `MMRKubeJSPlugin.java` and the example scripts.
[^create-chute]: Create 6.0.10 jar: `com/simibubi/create/content/logistics/chute/ChuteBlockEntity.class` registers `Capabilities.ItemHandler.BLOCK` (called from `CommonEvents$ModBusEvents`); no funnel class references it.
