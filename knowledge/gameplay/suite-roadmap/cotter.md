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

A proposal: `suite/cotter` is an empty shell, and nothing here is built. Cotter has two halves that need nothing of each other:

- **Grades** (piece CC-3 of the suite's gameplan): a washed fleece, a heated mix or an assembled cloth keeps the [Qualia](../../technical/suite-bridges/suite-qualia.md) of what went in.
- **Gas** (piece CC-1): gas leaves Create's open pipe ends, and its fans and nozzles move gas.

It requires Heddle and Create `6.0.10`. Effluvia is optional, for fans and nozzles only. Qualia is never named. All facts about Create below were read in its source for `6.0.10`; none was tried in a game.

## Grades through Create's machines

**Heddle already has the notice this needs.** A mod that makes something posts `MadeEvent` with the ID of the process, what was used up and what is about to be given; Qualia answers it with the [carry rule](../../../suite/qualia/docs/carry-rules.md) whose `target` is that ID. So Cotter posts the notice wherever Create makes a result, with **the recipe's ID**, and does no more. A pack writes one carry rule for each recipe that shall keep a grade. A recipe with no rule gives plain results, as today, so installing Cotter changes no recipe.

Create announces no result by itself and never calls a recipe's `assemble`, so each place has to be patched:

| Hook | Where in Create | Covers | What the notice says was used up |
|---|---|---|---|
| Shared | `RecipeApplier.applyRecipeOn(Level, ItemStack, Recipe, boolean)`, its returned list | Fan washing, haunting, smoking and blasting; the press on a belt, a depot or the ground; the deployer on an item; any addon that calls it | The whole stack that went in |
| Basin | `BasinRecipe.apply`, its call to `acceptOutputs` | Mixing, compacting, and crafting recipes made in a basin | The items and fluids the recipe takes from the basin |
| Assembly | `SequencedAssemblyRecipe.advance`, its returned item | Every step of a sequenced assembly | On the last step, all that went in since the first |
| Spout | `FillingBySpout.fillItem`, its call to `rollResults` | Filling recipes | One item and the fluid it takes |
| Deployer | `BeltDeployerCallbacks.activate`, its call to `applyRecipeOn` | Nothing by itself: tells the first and third hook what the deployer holds | The held item, unless the recipe keeps it |

**Left out for now:** millstone, crushing wheels, saw, item drain, applying an item to a block by hand, and a bucket or bottle filled with no recipe. Each is one more hook of the same kind.

### Details that decide whether it works

- **The recipe's ID.** `applyRecipeOn` and the basin get the recipe without its ID. Cotter keeps a table from each loaded recipe object to its ID, made on first use and dropped at every data load. A recipe that isn't in it, such as a single step inside a sequenced assembly, posts nothing: its assembly speaks for it. The spout must look there too, since Create gives it a step under the whole assembly's ID.
- **The basin rehearses.** `apply` runs its recipe twice, first without taking anything. Create also calls it with `test` set, to see whether a recipe could run. Cotter posts once, in the rehearsal of a real run, on copies (the lists hold the recipe's own stacks), and puts the answered results into the list that both runs use. So the check for room sees the graded results. A run that then finds no room takes nothing, and posts again on its next try.
- **What the basin takes** is worked out by a function of Cotter's own: Create counts wrongly when one fluid is drawn from two tanks, which is just what two grades of one fluid give.
- **A sequenced assembly forgets.** Create makes a new in-between item at each step and copies nothing onto it. Cotter keeps a list on that item, in a data component: the base item as it went in, and each item and fluid added since. The last step posts one notice, with the assembly's ID and the whole list. Items at the same step with the same things in them still stack.
- **The in-between item shows its grade.** The components in the tag `cotter:kept_in_assembly` are copied from step to step; Cotter's own file lists Qualia's as an optional entry.
- **Fluids that differ in grade don't mix** in Create's tanks and pipes, so a full output tank of one grade stops a basin that makes another. Blending them (piece CC-5) stays out.

### The first machine's limit

The author's [rule for machines](../professions/reusable-patterns.md#machines-and-handwork-settled) is a line in a carry rule, not code. This placeholder lets no result pass 60, whatever goes in:

```json
{ "quale": "mypack:evenness", "from": ["mypack:fleece"], "through": { "points": [[0, 0], [60, 60], [100, 60]] }, "to": ["*"] }
```

**Upgrades that lift it** need the notice to say which machine it was, and `applyRecipeOn` doesn't know. Once the author has picked an upgrade for a process, that machine gets a small hook that adds its place to the notice, and a Heddle quantity reads the frame, filler or module there.

## Gas from pipes, fans and nozzles

None of this patches Create.

**Open pipe ends.** Create has a public registry for what a fluid does at an open end (`OpenPipeEffectHandler.REGISTRY`). KubeJS fills the same registry, on dedicated servers too, so calling it directly is safe there.

- Cotter registers one handler for the fluid tag `c:gaseous`. That tag is empty in this pack today: the pack puts its gases in when it leaves its own gas scripts. Until then nothing changes.
- For a fluid that has no block, Create hands the handler 1 mB at a time, about one a tick at any pump speed. An open end is a slow leak: a layer (125 mB) in about 6 seconds.
- Cotter adds these up for each outlet and grade, and offers whole amounts to [Heddle's medium](../../../suite/heddle/docs/medium.md), which answers for whichever gas engine runs. What found no room waits, and is saved with the world.

**Fans and nozzles** keep today's behaviour ([the rules](../gases/machines-and-gear.md#create-fans-nozzles--filters)): pace, reach, the held current, a nozzle's search, drawing in and pushing out.

- **Finding them:** from the block entities of each loaded chunk, and from the game's notice of a changed block. Today's scan around every player goes.
- **The steps** are plain Java over a small interface to the cells, so a plain test can hold them to the cases of today's script (`prototypes/gases/`).
- **The numbers** sit in one data file, with today's values as the default.
- **They move Effluvia's gases only.** The pack's gas scripts keep moving their own until the switch.

Effluvia (`feat/effluvia-scripts`) offers `gasAt`, `layersAt`, `add` and `take`. Fans need three things more, which its engine already does inside, and Cotter asks its owner for them:

| Needed | Why |
|---|---|
| What a cell is: gas, open, let through, or blocked | `gasAt` answers null for a wall and for air |
| Move so many layers into exactly this cell | `add` spills to the sides, and grades have to blend inside the engine |
| Hold a cell until a time, and let it go | A current overrides rising and sinking |

How a nozzle hands gas to a collector is still to be agreed with that owner. The kinetic gas vent stays a Multiblocked2 machine.

## Rules for patching Create

`tools/suite.js` allows mixins in client code only, and checks their targets in Minecraft and NeoForge only. Cotter gets one exception, for itself alone:

1. Its entry carries a mark that names Create. Its patches sit in `dev.acemagex.cotter.patch`, listed under `mixins` in one config. Every other mod keeps the old rule.
2. A patch aims at a class of Create, never at Minecraft, NeoForge or another mod.
3. Every target is looked up in Create's own jar at build time.
4. `mods.toml` asks for exactly `6.0.10`, and every hook must take. After an update of Create the game then says at start that Cotter doesn't fit, instead of silently losing grades.
5. A patch only calls a method of Cotter's own, so the logic is tested without Create.
6. Each of these rules gets a deliberate break that the check must catch.

Create compiles from Maven (`maven.modrinth:LNytGWDc:UjX6dr61`, the same file as the pack's), with the three libraries nested in its jar unpacked for compiling, as Cantrip does for LDLib2. Two installed mods patch `BasinRecipe.apply` as well, Create Diesel Generators at its start and Create Heat JS at its heat check; neither touches the call Cotter wraps.

## Build order and proof

| Step | Holds | Waits for |
|---|---|---|
| `0.1.0` | Create on the compile path, open pipe ends | Nothing |
| `0.2.0` | The patching rules and their breaks, the five hooks | Question 1 for release; built as a draft before |
| `0.3.0` | Fans and nozzles | Effluvia's scripts merged, and the three calls above |

- **Plain tests:** what the basin takes, the assembly's list, the pipe ends' sums, every fan and nozzle step.
- **On a bare server with Create and Qualia:** each hook makes a real result in a real machine with a rule, with none, and with two grades at once; a basin with a full tank; an assembly of two rounds; a restart between two steps. GitHub's hand-started server job can run these, since Create comes from Maven.
- **Each hook gets a planted fault** that its rows must catch.
- **In the game:** Qualia's mark in EMI on a recipe that has a carry rule. Create's recipes have IDs, so it should show.

## Questions for the author

1. **May Cotter patch Create on the server side?**
   - A. Yes, under the rules above (recommended).
   - B. No: then grades stop at basins and assemblies, and only washing and pressing could be done, by replacing their recipes.
2. **Which processes may a machine take over?** Not picked yet, for each row. For every process: A. yes, with a limit that upgrades lift; B. yes, with no limit; C. it stays handwork.

| Process | First limit | Upgrades that lift it | Suggested |
|---|---|---|---|
| Washing (fan) | not picked yet | not picked yet | A |
| Mixing and heating (basin) | not picked yet | not picked yet | A |
| Pressing and compacting | not picked yet | not picked yet | A |
| Sequenced assembly | not picked yet | not picked yet | A |
| Filling (spout), placing on (deployer) | not picked yet | not picked yet | B: they pass a grade on, with no skill in it |

## Sources

- Create `6.0.10` source, commit `ac0c444`: `RecipeApplier`, `BasinRecipe`, `BasinBlockEntity`, `SequencedAssemblyRecipe`, `FillingBySpout`, `BeltDeployerCallbacks`, `OpenEndedPipe`, `EncasedFanBlockEntity`, `NozzleBlockEntity`.
- The gameplan's audit of 2026-12-22 (a local file of the author's), for the pieces' names.
