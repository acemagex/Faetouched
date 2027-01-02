---
title: "Dwindle: Grades on Tiny Blocks"
summary: "Tiny blocks carry what their real block had of its own, such as a grade or a name, and 4,096 that are alike are that real block again."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/cells/Own.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/cells/Piece.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/cells/Kind.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/cells/Keeper.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/compat/**
depends_on:
  - suite/dwindle/docs/tiny-hands.md
  - suite/dwindle/docs/tiny-carving.md
  - suite/qualia/docs/placed-blocks.md
---

# Grades on Tiny Blocks

A block may have something of its own: a name, or a grade of [Qualia](../../qualia/docs/placed-blocks.md). [Opened](tiny-hands.md) or [carved](tiny-carving.md), it gives tiny blocks that carry the same, all of it, in the bag and where they stand.

## A Kind Is the Block and What It Carries

**Fine planks and poor ones are two kinds,** and never one number: two heaps, and two entries in the pouch, each with its grade beside its name. So nothing is mixed, and no poor one ends up in a fine block.

| What happens | What comes of it |
|---|---|
| A graded block is opened | 4,096 tiny ones of that grade |
| One is set down, and taken up again | It comes back with its grade |
| 4,096 alike are together in the bag | One real block with that grade, or that name |
| A real block in the world is carved | Its pixels have its grade, and so has what is left of it, carried off too |
| The same tool gives something else, such as cobblestone | What that block's drops get of the grade, by [Qualia's rule](../../qualia/docs/placed-blocks.md): cobblestone of a fine stone is plain |
| Two that share one place: a slab on a slab, a candle beside a candle | Must be alike. Otherwise: "Two in one place must be alike" |
| A flower goes into a pot | The pot keeps what it carries. The flower must be a plain one, since the two are one piece from then on |

## A Real Block Again

**4,096 tiny blocks that are alike in every way are the real block, as soon as the last one stands:** the same block, lying the same way, with the same grade or name. It doesn't matter who set them down, whether they were carved from one block or built one by one, or how often the land was unloaded in between.

- **One that is different keeps them tiny,** also when it only has another grade.
- **Only what can be carved turns back:** [plain full blocks](tiny-carving.md#which-blocks). A room full of tiny slabs stays one of tiny slabs.
- **What a block has of its neighbours doesn't count,** such as the snow on grass, or how far leaves are from a log.
- **It is a real block in every way.** A full cube of tiny glass is glass, and a pixel comes out of it only with Silk Touch.

## Limits

- **A real block that stands in the world has no name,** since the game keeps none there. Its grade is kept, by Qualia. In the bag 4,096 with a name are the block with that name.
- **More than 1 KB of its own** is more than a tiny block can carry: such a block stays whole, with words. So does one with a great many small parts, since those weigh far more when they are read.
- **One real block holds at most 8 KB of different grades and names,** about a hundred. One more is refused, with words: a carried house has to [stay small](tiny-blocks.md).
- **One that carries something counts as two** toward [how many kinds](tiny-blocks.md#what-is-kept) fit into a real block.
- **A player's own computer isn't told** what a tiny block that stands somewhere carries: nothing shows it until it is taken up.
- **Without Qualia** there are no grades, and names work the same.

## How It Is Kept True

`Own` holds what an item had beyond its kind, as the game saves it, and nothing of this mod reads it. `Kind` is a block's item with its `Own`, and `Piece` is a block state with one: a door that opens keeps it, and what becomes another block loses it. `TinyCells.all` says whether a real block is full of one kind.

Who keeps the values of a real block in the world is asked through `Keeper`: with Qualia that is `QualiaKeeper`, by the three functions that Qualia has for it. Dwindle lifts a grade off before the block goes, and throws away the item that it lays one down from. So a grade is either in the chunk or in the pixels.

The rows `own-opens`, `own-whole` and `own-sum` take names and run everywhere. With Qualia (`testing/world-qualia.json`) `grade-carves` looks at a grade on its way out and back, and that nothing of it stays where the block stood. `grade-whole` has the last one set down by somebody else, and after the land was read again from the disk. `grade-circle` is [the whole circle](tiny-carving.md#how-it-is-kept-true) with a fine stone. `grade-sum` carves, builds, fills and carries fine, poor and plain planks at random, thousands of times, and counts each after every step.
