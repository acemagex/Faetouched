---
title: Cotter, the Create Compatibility Mod
summary: "Proposed design of Cotter: grades carried through Create's machines, gas from its pipes, fans and nozzles, the rules for patching Create, open questions."
kind: proposal
status: draft
date: 2026-12-24
updated: 2026-12-24
depends_on:
  - knowledge/gameplay/suite-roadmap/deferred-and-compat.md
relates_to:
  - knowledge/gameplay/suite-roadmap/effluvia.md
  - knowledge/gameplay/professions/reusable-patterns.md
  - knowledge/gameplay/gases/machines-and-gear.md
  - suite/qualia/docs/carry-rules.md
  - suite/heddle/docs/medium.md
---

# Cotter, the Create Compatibility Mod

A proposal. Of it, gas from open pipe ends is built ([how it works](../../../suite/cotter/docs/pipe-ends.md)). Cotter has two halves that need nothing of each other:

- **Grades** (piece CC-3 of the suite's gameplan): a washed fleece, a heated mix or an assembled cloth keeps the [Qualia](../../technical/suite-bridges/suite-qualia.md) of what went in.
- **Gas** (piece CC-1): gas leaves Create's open pipe ends, and its fans and nozzles move gas.

It requires Heddle and Create `6.0.10`. Effluvia is optional, for fans and nozzles only. No class of it names Qualia. All facts about Create below were read in its source for `6.0.10`; none was tried in a game.

## Grades through Create's machines

**Heddle already has the notice this needs.** A mod that makes something posts `MadeEvent` with the ID of the process, what was used up and what is about to be given; Qualia answers it with the [carry rule](../../../suite/qualia/docs/carry-rules.md) whose `target` is that ID. Cotter posts the notice where Create makes a result, and does no more. A recipe with no rule gives plain results in exactly Create's way, so installing Cotter changes no recipe.

Create announces no result, so each place has to be patched:

| Hook | Where in Create | Covers | What the notice says was used up |
|---|---|---|---|
| Shared | `RecipeApplier.applyRecipeOn(Level, ItemStack, Recipe, boolean)`, its returned list | Fan washing, haunting, smoking and blasting; the press on a belt, a depot or the ground; the deployer on an item | The whole stack that went in |
| Basin | `BasinRecipe.apply`, its call to `acceptOutputs` | Mixing, compacting, and crafting recipes made in a basin | The items and fluids the recipe takes from the basin |
| Assembly | `SequencedAssemblyRecipe.getRecipe` and `getRecipes`, their calls to `enforceNextResult` | Every step of a sequenced assembly. The method that makes the item (`advance`) knows no level; these two do | On the last step, all that went in since the first |
| Spout | `FillingBySpout.fillItem`, its call to `rollResults` | Filling recipes; tells the assembly hook its fluid | One item and the fluid it takes |
| Deployer | `BeltDeployerCallbacks.activate`, its call to `applyRecipeOn` | Nothing by itself: tells the shared and the assembly hook what it holds | The held item, unless the recipe keeps it or only wears it |

**Left out for now:** millstone, crushing wheels, saw, item drain, mechanical crafter, applying an item to a block, sandpaper by hand, potions brewed in a mixer (they have no ID), and a bucket or bottle filled with no recipe.

### Which ID a machine posts

- **A recipe of Create's own kinds** (washing, mixing, filling, an assembly) posts under its own ID.
- **A recipe that hands or furnaces use too** (crafting in a basin, smoking and blasting at a fan) posts under `cotter:machine/<namespace>/<path>`. With one shared ID, the hand's rule would give the machine every grade, or the machine's limit would hold the hand down. Such a machine gives plain results until a pack writes its rule. Qualia's mark in EMI doesn't show for these IDs.
- **Finding the ID:** the shared hook and the basin get a recipe without its ID, so Cotter keeps a table from each loaded recipe object to its ID, added to at every data load. Old objects stay while a running machine still holds one. A recipe that isn't in it posts nothing, such as a single step of an assembly: its assembly speaks for it. The spout looks there too, since Create gives it a step under the whole assembly's ID.

### The basin

Create runs a recipe twice, a rehearsal and then the real run. It also rehearses alone, to see whether a recipe could run.

- **Cotter posts in the rehearsal of a real run,** on copies (the lists hold the recipe's own stacks), and puts the answered results into the list both runs use.
- **It keeps the answered results** with what they were made from until the basin takes them. A try after a refusal uses them again: no second notice, no new dice.
- **A rehearsal alone** checks room for the kept results. Without any, it lets a recipe start where the same item or fluid has room, whatever its grade. So a mixer runs in vain once at most for the same ingredients, not over and over.
- **Room is checked for all graded results together.** Create checks each by itself, so two that need the same free slot both pass, and the second is lost with its ingredients. Every new grade needs a slot of its own, so grades would make that common.
- **What the basin takes** is worked out by a function of Cotter's own: Create miscounts a fluid drawn from two tanks, which is what two grades of it give.
- **Grades of one fluid don't mix.** A basin has two tanks for what goes in and two for what comes out. Two grades of one fluid fill both, and a second fluid finds no place: send one grade down a pipe at a time. Blending (piece CC-5) stays out.

### A sequenced assembly

- **It forgets:** Create makes a new in-between item at each step and copies nothing onto it. Cotter keeps a list on that item, in a data component that compares its stacks by content: the base item as it went in, and each item and fluid added since. The last step posts one notice with the assembly's ID and the whole list. An in-between item from before Cotter has no list and counts as the base item itself.
- **The in-between item shows its grade.** The components in the tag `cotter:kept_in_assembly` are copied from step to step; Cotter's own file lists `qualia:values` as an optional entry.

### What the first machines may make (settled)

The author, 2026-12-24, picked **"Only stock"**: machines make the raw shapes, and everything finished stays handmade.

- **It is a pack's data.** Machine recipes and carry rules are written for stock alone. Cotter can't tell stock from a finished thing and holds no list of either; a finished thing that some mod's own recipe lets a machine make has no rule, so it comes out plain.
- **For every process alike:** washing, mixing, pressing, filling, placing on and assemblies may all make stock, and none of them anything finished.
- **Upgrades may open more later,** each process as the author picks it. The first limit of each and the upgrades that lift it are not picked yet.
- **The bloomery's bellows** may one day be worked by a machine, with a limit. Until then no machine reaches bellows, ore or pieces. Feeding fuel is open to them.

### The first machine's limit

The author's [rule for machines](../professions/reusable-patterns.md#machines-and-handwork-settled) is a line in a carry rule, not code. This placeholder lets no result pass 60, whatever goes in:

```json
{ "quale": "mypack:evenness", "from": ["mypack:fleece"], "aggregate": "lowest", "through": { "points": [[0, 0], [60, 60], [100, 60]] }, "to": ["mypack:washed_fleece"] }
```

**Upgrades that lift it** (the grade limit) need the notice to say which machine it was, and the shared method doesn't know. Once the author has picked an upgrade for a process, that machine gets a small hook that adds its place to the notice, and a Heddle quantity reads the frame, filler or module there.

## Gas from pipes, fans and nozzles

None of this patches Create.

**Open pipe ends.** Create has a public registry for what a fluid does at an open end (`OpenPipeEffectHandler.REGISTRY`). KubeJS fills the same one, on dedicated servers too.

- Cotter registers one handler for the fluid tag `c:gaseous`, which is empty in this pack. The pack's script has a handler for its own gases, and only the newest one for a fluid answers, so the change that fills the tag also takes the script's out.
- For a fluid that has no block, Create hands over 1 mB a tick at any pump speed: a layer (125 mB) in about 6 seconds. Fluids that have a block are left alone, since Create places that block as well.
- Cotter adds these up for each outlet cell and grade, and offers whole layers to [Heddle's medium](../../../suite/heddle/docs/medium.md), which answers for whichever gas engine runs. Effluvia keeps the grade from its values branch (acemagex/Faetouched#304) on.
- **Gas that finds no room waits**, and is saved with the world. The pipe can't be told to stop, so how much may wait is question 2, [a number in data](../../../suite/cotter/docs/pipe-ends.md#the-numbers).

**Fans and nozzles** keep today's behaviour ([the rules](../gases/machines-and-gear.md#create-fans-nozzles--filters)): pace, reach, the held current, a nozzle's search, drawing in and pushing out.

- **Finding them:** from the block entities of each ticking chunk, looked through again every few seconds, and at once from the game's notice of a changed block. The notice alone isn't enough: a schematic places blocks without one. Today's scan of the blocks around every player goes.
- **The steps** are plain Java over a small interface to the cells, so a plain test can hold them to the cases of today's script (`prototypes/gases/`).
- **The numbers** sit in one data file, with today's values as the default.
- **They move Effluvia's gases only.** The pack's gas scripts keep moving their own until the switch.

Effluvia (`feat/effluvia-scripts`) offers `gasAt`, `layersAt`, `add` and `take`. Fans need three things more, which its engine can do inside, and Cotter asks its owner for them:

| Needed | Why |
|---|---|
| What a cell is: gas, open, let through, or blocked | `gasAt` answers null for a wall and for air |
| Move so many layers into exactly this cell, with their grade | `add` spills to the sides |
| Hold a cell until a time, and let it go | A current overrides rising and sinking |

How a nozzle hands gas to a collector is still to be agreed with that owner. The kinetic gas vent stays a Multiblocked2 machine; one of our own (piece CC-2) is optional and no part of this design.

## Rules for patching Create

`tools/suite.js` allows mixins in client code only, and checks their targets in Minecraft and NeoForge only. Cotter gets one exception, for itself alone:

1. Its entry carries a mark that names Create. Its patches sit in `dev.acemagex.cotter.patch`, listed under `mixins` in one config. Every other mod keeps the old rule.
2. A patch aims at a class of Create, never at Minecraft, NeoForge or another mod.
3. Every target is looked up in Create's own jar at build time, and the patched method must really make the call that is wrapped. Today's check only asks whether that call exists somewhere.
4. `mods.toml` asks for exactly `6.0.10`, every hook must take, and Cotter loads the patched classes at start. So a Create that doesn't fit stops the start, and grades never go missing in silence.
5. A patch only calls a method of Cotter's own, on the server only, and gives Create back a list of the kind it had: Create takes entries out of it.
6. Each of these rules gets a deliberate break that the check must catch.

Create compiles from Maven (`maven.modrinth:LNytGWDc:UjX6dr61`, the same file as the pack's), with the three libraries nested in its jar unpacked for compiling, as Cantrip does for LDLib2. Two installed mods patch `BasinRecipe.apply` as well, Create Diesel Generators at its start and Create Heat JS at its heat check; neither touches the call Cotter wraps.

## Build order and proof

| Step | Holds | Waits for |
|---|---|---|
| `0.1.0` | Create on the compile path, open pipe ends | Nothing |
| `0.2.0` | The patching rules and their breaks, the five hooks | Question 1 for release; built as a draft before |
| `0.3.0` | Fans and nozzles | Effluvia's scripts merged, and the three calls above |

- **Plain tests:** what the basin takes, whether several results fit, the assembly's list, the pipe ends' sums, every fan and nozzle step.
- **On a bare server with Create and Qualia:** each hook makes a real result in a real machine with a rule, with none, and with two grades at once; a basin with full tanks, and with one free slot for two results; one crafting recipe by hand and in a mixer; a running mixer across `/reload`; an assembly of two rounds with a spout step; a restart between two steps; a fan placed by a schematic. GitHub's server jobs can run these, since Create comes from Maven.
- **Each hook gets a planted fault** that its rows must catch.
- **In the game:** Qualia's mark in EMI on a Create recipe that has a carry rule.

## Questions for the author

1. **May Cotter patch Create on the server side?** The suite's [policy](index.md#surviving-suite-architecture-policies) already puts patches of Create, tied to one version, into a mod like this; no suite mod patches the server yet.
   - A. Yes, under the rules above (recommended).
   - B. No: then grades stop at basins and assemblies, and only washing and pressing could be done, by replacing their recipes.
2. **How much gas may wait at a blocked pipe end?** ([Open item](../gases/testing-and-open-items.md) of today's gases, too.)
   - A. One bucket for each end, and the rest is lost (recommended: without a limit a blocked end is an endless tank).
   - B. No limit, as today.

## Sources

- Create `6.0.10` source, commit `ac0c444`: `RecipeApplier`, `BasinRecipe`, `BasinBlockEntity`, `SequencedAssemblyRecipe`, `FillingBySpout`, `BeltDeployerCallbacks`, `OpenEndedPipe`, `EncasedFanBlockEntity`, `NozzleBlockEntity`, `BlockHelper`.
- The gameplan's audit of 2026-12-22 (a local file of the author's), for the pieces' names.
