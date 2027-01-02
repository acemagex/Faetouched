---
title: Cotter, the Create Compatibility Mod
summary: "Design of Cotter: grades carried through Create's machines, gas from its pipes, fans and nozzles, and the rules for patching Create."
kind: proposal
status: draft
date: 2026-12-24
updated: 2027-01-01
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

A proposal. Of it, three pieces are built: [grades through Create's machines](../../../suite/cotter/docs/grades.md), [graded blocks on contraptions](../../../suite/cotter/docs/contraptions.md) and [gas from open pipe ends](../../../suite/cotter/docs/pipe-ends.md). Cotter has two halves that need nothing of each other:

- **Grades** (piece CC-3 of the suite's gameplan): a washed fleece, a heated mix or an assembled cloth keeps the [Qualia](../../technical/suite-bridges/suite-qualia.md) of what went in.
- **Gas** (piece CC-1): gas leaves Create's open pipe ends, and its fans and nozzles move gas.

It requires Heddle and Create `6.0.10`. Effluvia is optional, for fans and nozzles only. Qualia is optional, for graded blocks on contraptions only. All facts about Create below were read in its source for `6.0.10`; none was tried in a game.

## Grades through Create's machines

**Heddle already has the notice this needs.** A mod that makes something posts `MadeEvent` with the ID of the process, what was used up and what is about to be given; Qualia answers it with the [carry rule](../../../suite/qualia/docs/carry-rules.md) whose `target` is that ID. Cotter posts the notice where Create makes a result, and does no more. A recipe with no rule gives plain results, so installing Cotter changes no recipe. The IDs, the basin, assemblies and what is left out are in [the spec](../../../suite/cotter/docs/grades.md).

Create announces no result, so each place is patched:

| Hook | Where in Create | Covers | What the notice says was used up |
|---|---|---|---|
| Shared | `RecipeApplier.applyRecipeOn(Level, ItemStack, Recipe, boolean)`, its returned list | Fan washing, haunting, smoking and blasting; the press on a belt, a depot or the ground; the deployer on an item | What Create worked on at once: a fan's whole stack, one item under a press |
| Basin | `BasinRecipe.apply`, its call to `acceptOutputs` | Mixing, compacting, and crafting recipes made in a basin | The items and fluids the recipe takes from the basin |
| Assembly | `SequencedAssemblyRecipe.getRecipe` and `getRecipes`, their calls to `enforceNextResult` | Every step of a sequenced assembly. The method that makes the item (`advance`) knows no level; these two do | On the last step, all that went in since the first |
| Spout | `FillingBySpout.fillItem`, its call to `rollResults` | Filling recipes; tells the assembly hook its fluid | One item and the fluid it takes |
| Deployer | `BeltDeployerCallbacks.activate`, its call to `applyRecipeOn` | Nothing by itself: tells the shared and the assembly hook what it holds | The held item, unless the recipe keeps it or only wears it |

**What Create does that the hooks have to meet:**

- The shared hook and the basin get a recipe without its ID. Cotter looks it up by the recipe object, and keeps it for as long as something holds that object, since a mixer that runs across a `/reload` finishes with the old one.
- A basin checks room for each result by itself. Of two that need one free slot the second is lost with its ingredients, so Cotter checks them together, graded or plain.
- A basin's rehearsal doesn't count what an earlier ingredient took of the same fluid. A recipe that names one fluid twice passes it with too little in the tank, and then fails in the real run with its items gone. Cotter counts, and posts nothing for such a run.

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
- **Gas that finds no room waits**, and is saved with the world. The pipe can't be told to stop, so only so much may wait: [a number in data](../../../suite/cotter/docs/pipe-ends.md#the-numbers), and a [placeholder](#settled-and-still-a-placeholder).

**Fans and nozzles** keep today's behaviour ([the rules](../gases/machines-and-gear.md#create-fans-nozzles--filters)): pace, reach, the held current, a nozzle's search, drawing in and pushing out.

- **Finding them:** from the block entities of each ticking chunk, looked through again every few seconds, and at once from the game's notice of a changed block. The notice alone isn't enough: a schematic places blocks without one. Today's scan of the blocks around every player goes.
- **The steps** are plain Java over a small interface to the cells, so a plain test can hold them to the cases of today's script (`prototypes/gases/`).
- **The numbers** sit in one data file, with today's values as the default.
- **They move Effluvia's gases only.** The pack's gas scripts keep moving their own until the switch.

Effluvia's `EffluviaApi` has a call for each thing a fan does. Cotter lists Effluvia as optional and names that api from `compat/effluvia/` alone, so Effluvia joins `SUITE_OPTIONAL` in `tools/suite.js` with this step.

| Needed | Call | Why not the older ones |
|---|---|---|
| What a cell is: gas, open, let through, or blocked | `cellAt`, which gives a `GasCell`; `roomAt` says how many layers of a gas fit | `gasAt` answers null for a wall and for air |
| Move so many layers into exactly this cell, with their grade | `move`, over any distance; it wakes what the gas's going frees | `add` spills to the sides |
| Hold a cell for so many ticks, and let it go | `hold` and `release`. A hold that runs out lets the gas go on by itself, so a fan whose chunk unloads leaves nothing hanging | A current overrides rising and sinking |

**A nozzle hands gas to a collector** with `move` as well: with a collector at the target the gas goes into its tank, as far as its filter and the tank let it, and `move` says how much. To gas a collector is a blocked cell, so the nozzle tries its blocked outlets first, in turn, and then the open ones. A pipe's fill can't stand in for this: it goes past the filter. The kinetic gas vent stays a Multiblocked2 machine; one of our own (piece CC-2) is optional and no part of this design.

## Rules for patching Create

`tools/suite.js` allows mixins in client code only. Cotter has the one exception, for itself alone: [the rules](../../../suite/cotter/docs/grades.md#the-patches), each with a deliberate break that the check must catch.

Create compiles from Maven (`maven.modrinth:LNytGWDc:UjX6dr61`, the same file as the pack's), with the three libraries nested in its jar unpacked for compiling, as Cantrip does for LDLib2. Two installed mods patch `BasinRecipe.apply` as well, Create Diesel Generators at its start and Create Heat JS at its heat check; neither touches the call Cotter wraps.

## Build order and proof

| Step | Holds | Waits for |
|---|---|---|
| `0.1.0` | Create on the compile path, open pipe ends | Nothing |
| `0.2.0` | The patching rules and their breaks, the five hooks | Nothing |
| `0.3.0` | Graded blocks on contraptions | Nothing |
| `0.4.0` | Fans and nozzles | Nothing |

- **Built pieces:** their tests are listed in [grades](../../../suite/cotter/docs/grades.md#tests) and [pipe ends](../../../suite/cotter/docs/pipe-ends.md#tests). GitHub's server jobs run the rows and the planted faults, since Create comes from Maven.
- **Not shown by a row yet:** a crafting recipe in a running mixer, a basin whose tanks are full, and a restart of the server between two steps of an assembly. Plain tests hold the sums behind the last two.
- **Fans and nozzles:** a plain test for every step, and a row with a fan placed by a schematic.
- **In the game:** Qualia's mark in EMI on a Create recipe that has a carry rule.

## Settled, and still a placeholder

- **Patching Create: yes** (the author, 2026-12-24). Cotter may patch Create on the server side, under the rules above, and grades there are for stock alone.
- **Placeholder: one bucket of gas may wait at each blocked pipe end,** and the rest is lost. Without a limit a blocked end is an endless tank, as it is with [today's gases](../gases/testing-and-open-items.md). The author can pick another amount, or none, as a number in data.

## Sources

- Create `6.0.10` source, commit `ac0c444`: `RecipeApplier`, `BasinRecipe`, `BasinBlockEntity`, `SequencedAssemblyRecipe`, `FillingBySpout`, `BeltDeployerCallbacks`, `OpenEndedPipe`, `EncasedFanBlockEntity`, `NozzleBlockEntity`, `BlockHelper`.
- The gameplan's audit of 2026-12-22 (a local file of the author's), for the pieces' names.
