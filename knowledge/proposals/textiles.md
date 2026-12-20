---
type: Proposal
title: Textiles, from fibre to magical cloth
description: The author's textile design (2026-11-29), from a menu of 24 ideas. Every stage builds up layers of up to 8 into a block that only shears or other special tools harvest, unless a machine feeds the next machine directly. It covers water retting that sheds bog miasma, scutching and hackling multiblocks, thistledown blown off by fans as a gas, moon moths and silkworms on leaf-lined bamboo frames, fae clams growing sea silk and pearls on gas, spinning to graded thread, a rope plyer, spinning gold, warp and weft by sequenced assembly, a rune Jacquard loom, fan-washed wool and a fulling mill, glimmermist grass bleaching, and a magical woad vat whose dyes carry effects. Grade and quality ride on every product as data, not as new items. Nothing is built.
tags: [textiles, tailor, create, kubejs, mbd2, gases, data-components]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:10Z }
mods: { create: "6.0.10", kubejs: "2101.7.2-build.381", mbd2: "21.1.3", supplementaries: "1.21.1-4.1.7" }
sources:
  - id: mods
    resource: ../../reference/research/2026-11-28-textile-mods.md
    title: Create textile mods for 1.21.1 NeoForge (2026-11-28): none covers a full chain
  - id: kjs
    resource: ../../minecraft/mods/kubejs-neoforge-2101.7.2-build.381.jar
    title: KubeJS 2101.7.2 jar, dev/latvian/mods/kubejs/item/ItemTintFunction.class (getColor(ItemStack, int)), block/BlockTintFunction.class, block/entity/BlockEntityBuilder.class
---

# Textiles, from fibre to magical cloth

No Create addon on 1.21.1 NeoForge covers a textile chain, and the closest one hard-codes its recipes,[^mods] so the pack builds its own. The design below is the author's (2026-11-29), cut from a menu of 24 ideas drawn from real textile craft, fae folklore and the pack's own systems. It deepens the Tailor rows of [the profession palette](/systems/profession-palette.md).

# The core principle (the author's call, 2026-11-29)

- Every stage works in **layers**: up to 8 layers of a material condense into one block.
- The item is only gained by harvesting layers or blocks with **shears** or another specialty tool.
- A machine's output can go **straight into a compatible next machine**, skipping the harvest.
- Every product carries a **grade and a quality**, and stacks only with identical ones.

# Stages (the author's calls, 2026-11-29)

## Fibres

- **Flax retting, water only.** Retting gradually produces bog miasma. If the miasma has no space to go, the batch fouls and is destroyed. Once started, from a block or some layers, it can't be interrupted or harvested until it is done. Flax comes from Supplementaries (`supplementaries:flax`, `supplementaries:flax_seeds`).
- **Scutching and hackling** are machines: small multiblocks on Create rotation, with custom animations. They take stalks of any fibre in and give fibre and tow of that material. With no machine on the output, the result builds up as a layered block (up to 8 layers), collected only with shears.
- **Thistledown.** Thistle grows. When fully mature, a fan blows it off as a gas that is collected, and the plant drops back to its first growth stage. If a fan is blowing when a growth stage triggers, the thistle dies instead, so automation has to wait for full growth. A loom turns the gas into thistledown silk.
- **Moon moths and moon silk.**
  - The moths spawn in the wild. They eat a specific plant from time to time, which lets them lay eggs, and they lay only on one specific leaf type.
  - A horizontal bamboo frame becomes a leaf-lined frame when that leaf is used on it. The moths lay up to 16 eggs on it, each on its own timer.
  - An egg hatches into a visible moon silkworm, which eats its share of the leaves and then spins a cocoon after a while.
  - Cocoons come off by right-click, or drop through the frame when steam passes through it.
  - Cocoons boiled in heated water in a basin with a mixer become sterile cocoons (the name is open). A custom reeling machine turns them into thread, and a loom turns the thread into moon silk.
- **Fae clams and sea silk.**
  - The clams spawn underwater in clusters as a feature, and can be waterlogged. They are fragile: they can't be harvested or moved at all.
  - With the right gas under their supporting block, they consume it to grow a strand of sea silk upward, like kelp.
  - Where the strand reaches the surface, it reacts with the air and becomes a single layer of byssus. Only that layer can be harvested; the underwater part can't.
  - With a more expensive gas, a clam instead makes a valuable pearl from time to time, and opens to show it.
- **Wool** is washed with a fan into washed wool and lanolin, then goes through the expected sequence.

## Thread

- A **spinning wheel**, then a **spinning frame**, with variable thread grain. No Habetrot and no hidden property (the author's cut).
- A **rope plyer** machine. No rope walk.
- **Spinning gold** stays: the endgame straw into gold thread. Its link to fae debts is still open.

## Weaving

- **Warp and weft by sequenced assembly.**
- A **Jacquard loom** multiblock whose runes correspond to patterns. Every pattern applies with every thread type to every fabric type. The author expects it may need a custom mod (see "Building it without a thousand entries").

## Finishing and colour

- A **fulling mill** as its own multiblock.
- **Grass bleaching** with the glimmermist reaction, for one specific material.
- A **magical woad vat** is the whole dye system. Specific fluid mixtures give specific dyes that apply only to the pack's textiles. The dyes are magic, not just colours: on equipment they have real effects, and on placed blocks they make a dynamic effect (an animated texture overlay or sparkle particles).

## Cut by the author (2026-11-29)

Teaseling and shearing the nap, felt (for now), the rope walk, Habetrot and moonthread, dew retting.

# Building it without a thousand entries

The variety lives in **data on a few items and blocks**, not in registry entries:

| Varies by | Becomes | Registry cost |
|---|---|---|
| material (flax, wool, thistledown, moon silk, sea silk, gold) and stage (fibre, tow, thread, fabric) | real items, and one layer block per material | about 6 x 4 items, 6 layer blocks |
| grade and quality | item data (a few discrete levels each, so stacks don't fragment) | none |
| rune pattern, thread type, dye | item data on one fabric item per material; blockstate properties on one placed cloth block per material | none extra |
| how it looks | layered models: base, pattern overlay, dye or effect overlay, each tinted at runtime | generated JSON, not entries |

What the installed jars show (2026-11-29):

- KubeJS 2101.7.2 has a per-stack item tint function, `getColor(ItemStack, int)`, so one item can colour each model layer from its own data. Blocks have the same kind of tint function.[^kjs]
- KubeJS has a block entity builder, which B-064's ward already relies on, so placed blocks can keep grade and quality.[^kjs]

What isn't checked yet (open questions below):

- Recipes that pass grade and quality from input to output.
- Whether an MBD2 recipe script can set an output's data. This decides whether the Jacquard loom needs a custom mod.

# Implementation plan

The uncertainties were researched on 2026-11-29 from the jars and source clones ([feasibility note](../../reference/research/2026-11-29-textile-feasibility.md); nothing run in game):

- MBD2 recipe scripts can rebuild outputs with data, so **the Jacquard loom needs no Java mod**.
- Create steps never carry data and have no result hook, so each Create step is generated once per grade and quality.
- KubeJS can't register new component types (`minecraft:custom_data` instead) and has no per-layer collision shape or client `animateTick`.
- Gas can't exist in water, so retting releases above the surface and the clams feed from an air pocket.

The plan, with its checks for two analysts and the author's questions, is `prototypes/textiles/plan.md`.

# Open questions

- The author's questions Q1-Q10 in the plan's section 5.
- How many grade and quality levels? Fewer keeps stacks, storage and EMI manageable.
- How do fouled retting batches, thistle deaths and dropped cocoons show in EMI (pillar 5)?
- Which gas feeds the clams' silk, and which feeds their pearls? Which leaf, plant and moon phase for the moths?
- The dye list: which fluid mixtures, which equipment effects, and which block effects (overlay or particles)?
- Spinning gold's link to fae contracts.

[^mods]: The 2026-11-28 research note: Modrinth's API filtered to 1.21.1 and NeoForge, with Create: Cotton, Create: Odds 'N Ends, Create: Lunatic's Additions and Tannery read in their jars.
[^kjs]: Read in the installed KubeJS jar with `node tools/jar.js list` and `class` on 2026-11-29: `ItemTintFunction` is an interface with `getColor(ItemStack, int)`; `BlockTintFunction` and `block/entity/BlockEntityBuilder` exist.
