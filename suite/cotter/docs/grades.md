---
title: "Grades Through Create's Machines"
summary: "How Cotter carries grades through Create's fans, presses, basins, deployers, spouts and assemblies: what each tells, under which ID, and the patches."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/cotter/src/main/java/dev/acemagex/cotter/grade/**
  - suite/cotter/src/main/java/dev/acemagex/cotter/patch/**
  - suite/cotter/src/main/resources/cotter.mixins.json
  - suite/cotter/src/main/resources/data/cotter/tags/data_component_type/kept_in_assembly.json
  - tools/suite-patches.js
depends_on:
  - suite/qualia/docs/carry-rules.md
---
# Grades through Create's machines

A mod that makes something posts Heddle's `MadeEvent`: which process it was, what was used up, and what is about to be given. Whoever listens may change what is given, as [Qualia](../../qualia/docs/carry-rules.md) does with a carry rule whose `target` is the process. Create's machines post no such notice, so Cotter posts it for them.

**That is all it does.** It names no quale, holds no rule and changes no recipe. A machine whose process has no rule gives plain results, as Create makes them. Two things differ even then: a basin runs nothing whose results don't all fit ([below](#the-basin)), and two in-between items of an assembly stack only if the same went into both ([below](#a-sequenced-assembly)). Which processes keep a grade, how good one a machine can make, and what stays handwork is for a pack to say, in its rules.

## Which machines

| Machine | The notice says was used up |
|---|---|
| **Fan** (washing, haunting, smoking, blasting), **press** (on a belt, a depot or the ground) | What went in at once: a fan's whole stack, and one item under a press, unless Create's config lets presses work in bulk |
| **Deployer** on an item on a belt or a depot | The item, and one of what the deployer holds, unless the recipe keeps it or only wears it |
| **Spout** with a filling recipe | One item, and the fluid it takes |
| **Basin** (mixing, compacting, and crafting recipes made in it) | The items and fluids that this run takes from the basin |
| **Sequenced assembly** | At its last step: everything that went in since the first |

**Not covered:** millstone, crushing wheels, saw, item drain, mechanical crafter, a deployer or a hand that applies an item to a block, sandpaper by hand, potions brewed in a basin (they have no ID), and a bucket or bottle that a spout fills with no recipe.

## The ID a machine posts

| Recipe | `target` of its rule |
|---|---|
| One of Create's own kinds, a sequenced assembly included | The recipe's ID |
| Any other kind (crafting in a basin, smoking and blasting at a fan) | `cotter:machine/<namespace>/<path>` of the recipe's ID |

The second kind is made by hands and furnaces too. With one ID for both, the hand's rule would give the machine every grade, or the machine's limit would hold the hand down. So `minecraft:leather` made in a basin posts `cotter:machine/minecraft/leather`. Qualia's mark in a recipe viewer doesn't show for such an ID, since no recipe has it.

This rule lets a fan pass a grade on up to 60, whatever goes in:

<!-- schema: carry -->
```json
{
  "format": 1,
  "target": "mypack:washed_fleece",
  "carry": [
    { "quale": "mypack:evenness", "from": ["mypack:fleece"], "aggregate": "lowest", "through": { "points": [[0, 0], [60, 60], [100, 60]] }, "to": ["mypack:washed_fleece"] }
  ]
}
```

## The basin

Create runs a recipe twice, a rehearsal and then the real run. It also rehearses alone, to see whether a recipe could run.

- **One notice for a run,** in the rehearsal before it. A look alone posts none. So a notice may be about a run that is then refused: a listener that counts what was made must not count there.
- **What was answered is kept,** for each recipe by itself, until the basin takes it, something else would go in, or the data is loaded anew. A run that is refused, since the basin is full, asks nobody again and throws no new dice. Where nobody answered, Create throws its dice at each try, as always, and only another result is asked about.
- **All results must fit together.** Create asks for each by itself, so two that need the same free slot would both pass, and the second would be lost with its ingredients. Every grade needs a slot of its own, so this would be common.
- **A recipe may start beside another grade.** Where the same thing lies in the only place, nobody knows yet whether the new one will be like it. The recipe starts, and if the grades differ it is refused, and does not start again for the same ingredients. Two such recipes in one basin start once each.
- **Two grades of one fluid don't mix.** They fill both of the basin's tanks, and a second fluid finds no place: send one grade down a pipe at a time.

A basin with a spout at its side gives its items away, so only what it keeps is counted.

## A sequenced assembly

Create makes a new in-between item at each step and copies nothing onto it. Cotter adds two things to it:

- **What went in so far,** in the data component `cotter:went_in`, which is saved with the item. Two in-between items stack only if it is the same: tracks begun with two kinds of slab don't, though they did without Cotter. An in-between item from before Cotter has none, and counts as the first item itself.
- **What shows its grade.** The components in the tag `cotter:kept_in_assembly` (`data/<namespace>/tags/data_component_type/kept_in_assembly.json`) are copied from step to step. Cotter puts `qualia:values` there, as an entry that may be missing.

## If a listener throws

The machine gives its plain result. Otherwise it would throw again whenever the world is loaded. Cotter's own line in the log comes once for each process; NeoForge's event bus writes one each time.

## The patches

Create has no event for any of this, so `dev.acemagex.cotter.patch` holds seven mixins, one for each of its classes: `RecipeApplier`, `BasinRecipe`, `SequencedAssemblyRecipe`, `FillingBySpout` and `BeltDeployerCallbacks` for grades, `Contraption` and `AbstractContraptionEntity` for [placed blocks](contraptions.md). They work on the server alone. No other suite mod may patch another mod, and `node tools/suite.js check` holds Cotter to these rules (`tools/suite-patches.js`):

1. **Create alone.** A patch aims at one class of Create's, never at Minecraft, NeoForge or another mod, and names it as a class, not as a string.
2. **It leaves room for others.** Only `@WrapOperation` and `@ModifyReturnValue`, which several mods can use at one place, and a wrap goes on to what it wraps.
3. **It only hands on** to a class of Cotter's own. No field, no lambda, no other call, and no method without one of those two marks: Mixin would put it in the place of Create's own.
4. **It fits this Create.** Each selector names exactly one method in Create's own jar, and that method makes the call that is wrapped. `mods.toml` asks for exactly the version of that jar.
5. **None goes missing in silence.** Every patch is required, and stands in `cotter.mixins.json`. `Cotter` loads each patched class at start, so one that doesn't fit stops the start and not a mixer an hour later.

To follow Create to a new version, change the jar's coordinate in `suite/gradle.properties` and the version in `mods.toml`, run the check, and reread the patched methods: the check sees that a call is still there, not that it still means the same.

## Tests

- **Plain tests** (every build): what a basin takes from its slots and tanks, whether several results fit, and the list on an assembly's item.
- **Server rows** (`testing/world.json`): `/cotter test row <name>`, as for the [pipes](pipe-ends.md#tests). A number the game keeps on any stack stands in for a grade, and a listener of the rows' own for Qualia. `furnace`, `deployer` and `assembly` build a real motor, fan, deployer and depot. The spout and the basin are asked as their machines would ask them. `qualia` uses the real Qualia with two carry rules; on a server without it the row asks nothing, and says so in the log.
- **Planted faults** (`testing/world-faults.json`): each caught by its own row.
- **Broken on purpose** (`node tools/suite.js mutants`): each rule for patches, and the check must notice.

No row has a client, and none runs a mixer, a mechanical press or a line of belts.
