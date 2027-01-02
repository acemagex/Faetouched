---
title: "Dwindle: Carving"
summary: "A tiny hand carves plain full blocks pixel by pixel: which ones, what a pixel gives, what the rest still is to the large world, and its limits."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/cells/Yield.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/cells/AsBefore.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/cells/Kinds.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/hands/Carving.java
depends_on:
  - suite/dwindle/docs/tiny-hands.md
  - suite/dwindle/docs/tiny-blocks.md
---

# Carving

A tiny player holds the button on a real block for a quarter of a second, and one pixel of it comes off: a sixteenth of its edge, as large as a tiny block. 4,096 pixels are the whole block. They go into the bag as [tiny blocks](tiny-hands.md) do, in heaps or in the pouch, and can be set down anywhere, or back into the hole.

**With the last pixel back it is the real block again,** lying as it lay. With the last one gone there is air.

## Which Blocks

**Every plain full block, natural ones too.** Plain means that it can be [set down tiny](tiny-hands.md#what-can-be-set-down): it has an item, holds nothing and does nothing. Full means that it fills its whole space, and that one item was set down for it. Stairs, slabs, chests, workbenches, farmland, slime and bedrock stay as they are, with the [sign](tiny.md#refused-while-tiny) that one is too small.

## What a Pixel Gives

**What the same tool gives a large hand,** in 4,096 parts. The block's own drop table is asked, so blocks of other mods need no list.

| The large hand gets | The tiny hand |
|---|---|
| The block itself | Carves it: planks, sand, and anything with Silk Touch |
| Another plain full block | Carves that: cobblestone from stone, earth from grass |
| Anything else or nothing: ore, glass, leaves, clay without Silk Touch | Gets nothing off. "It would crumble. Silk Touch keeps it whole" |
| Nothing, for want of a better tool | Gets nothing off. "It takes a better tool to carve that" |

- **The words come once** while the button is held, and again only when it was let go for a second.
- **Luck counts for nothing:** the table is asked until one answer leads all others together by twelve, and that is what the block gives. So gravel gives gravel and no flint.
- **Where the game's rule says that blocks leave nothing** (`doTileDrops`), a pixel leaves nothing either.
- **No experience, no felled trees:** other mods hear that a block of tiny ones was touched, and may forbid it. They hear of no ore and no log that broke.
- **A tool wears** by one use for each 4,096 pixels, by chance.
- **In creative** every block can be carved, one pixel a click, and gives nothing.

## What Is Left Is Still That Block

The real block becomes `dwindle:tiny_blocks`, in which each pixel that is left carries the mark `rest` (`Cell`). `TinyCells` keeps them, as it keeps every tiny block, and the large world goes on as if the old block stood there:

| | |
|---|---|
| A large hand | Breaks it as slowly as before and by the same tool, and gets what that tool gives of a whole one, hole and all, as one item: "Carved Stone", without Silk Touch "Carved Cobblestone". Where it would get no plain block, what is left crumbles, and what else stands in the hole comes as [a house does](tiny-blocks.md#carried) |
| A blast, a drill, a command that breaks it | The same, as with an empty hand that is strong enough |
| Torches, rails, wire, a door on it | Stay as long as the pixels they need are there, by the game's own rule, and fall when those go |
| Flowers, saplings, sugar cane, bamboo | Stay as long as the middle of their ground is there, if the whole block would hold them: each plant is asked by its own rule, in the world as it was before (`AsBefore`) |
| Redstone | Goes through it while three quarters of it are solid |
| Ice, a fire on netherrack, the frame of a portal or of a conduit, bookshelves round an enchanting table, what the dragon can't break | As before |
| Light | Keeps out of every side on which no pixel is missing. So a cave stays dark behind a wall that is carved from one side |
| A block that shines | Shines by as much as is left of it |
| Rough blocks | Are [climbed](climbing.md) where they are left |
| A map, the sound of steps, glass whose picture runs on | As before |

**A tiny block of the same kind in the hole becomes a part of it.** One of another kind stays what it is, and comes out again as such.

## How It Is Drawn

What is left keeps the block's own picture: each cut shows the piece of the side that looks the same way, so one pixel of the block is one pixel of its picture, in every resource pack. Where the light is even, many pixels are one face: an untouched side is a single one. The outside has the game's own soft shadows, the hole those of [tiny blocks](tiny-blocks.md#how-they-are-drawn).

## Limits

- **Light knows sides, not ways through.** A block carved from two sides lets light through, though the two holes may not meet. Behind a wall carved from one side the floor is a little lit, though the room is dark: the soft shadows take in the light that stands in the hole.
- **What the game asks of a block by its name alone, a carved one no longer is:** no log that holds leaves, no soul sand that slows, no base of a beacon. It doesn't burn either.
- **Sand and gravel don't fall** once carved, until they are whole again.
- **A block that was set down with a grade or a name** gives plain pixels. Made whole again in its place it has its grade back only if the chunk stayed loaded meanwhile: [Qualia](../../qualia/docs/placed-blocks.md) forgets a place as soon as it finds another block there. Carried off or carved away, the grade is gone.
- **Machines** that ask how hard a block is, such as Create's drills, take a carved one as quickly as a house.
- **Grass shows grass** on the floor of a hole too, since every cut shows the side that looks the same way.

## How It Is Kept True

`Hands.take` does all of it, and [`Bag`](tiny-hands.md#how-it-is-kept-true) alone puts pixels into the bag. The block is changed silently first, so nothing beside it falls, then other mods are asked; if one forbids it, the real block stands there again, and even sand that hung in the air goes on hanging. `carve-circle` sets a stone down, shrinks, carves all 4,096 pixels, grows and sets the stone down again: without a pouch, with one, and with one thrown away on the way, counting after every pixel. `carve-sum` carves with one tool or another, fills holes and carries off at random, thousands of times. `carve-gives` tries the tools, `carve-large` the large hand and a blast, `carve-rest` what stands beside it and what is saved.
