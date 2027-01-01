---
title: "Placed Blocks"
summary: "How a placed block keeps the qualia of its item and gives them back: where they lie, what moves or ends them, what it costs, and what is not kept."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/qualia/src/main/java/dev/acemagex/qualia/placed/**
  - suite/qualia/src/main/resources/data/**
depends_on:
  - suite/qualia/docs/architecture.md
---

# Placed Blocks

A block placed from an item with qualia keeps them, and the item it drops has them again. It works for every block of every mod and for every quale with the carrier `item`, with nothing to declare.

**One good block never makes two.** Where it can't be told whether a value would be lost or come twice, it is lost.

## Where They Lie

In the chunk: the attachment `qualia:placed`, a list of places and of the values each one has (`placed/Kept.java`). It is saved in the same file and at the same moment as the blocks, so a crash can't part the two. The block needs no block entity.

- **Saved form:** `{format: 1, entries: [{block, each: [values, ...]}], at: [I; ...], which: [I; ...]}`. `at` is each place in its chunk as one number, `which` the entry that belongs to it. Equal blocks with equal values share one entry. `each` holds one set of values for each item that went into the block.
- **An entry names its block,** since nothing tells a mod that a block is gone. One that doesn't fit what stands there gives nothing. It goes at the next placing there, when that place's loot is rolled, or when the chunk is loaded.
- **On the server alone.** Clients are sent nothing, so Jade shows no line for a placed block.

## What Happens To Them

| What | The values |
|---|---|
| Broken by hand, explosion, water, piston, Create's drill or saw | Go onto the drop, where the block's loot is rolled (`PlacedLoot`, the loot modifier `qualia:placed`). NeoForge's event for block drops would miss explosions and Create |
| Several items in one block (slabs, candles) | Each comes back with its own. A plain one stays plain |
| More drops than items placed (Fortune, a crop's seeds) | Only as many get values as were put in |
| The block drops another item (ore without silk touch) | Lost, unless the block is [on the list](#blocks-that-grade-all-they-drop) |
| Its loot is rolled and it stays (a crop harvested by a click) | Given once, and gone from the block |
| Stripped with an axe, waxed, weathered | Kept: the stripped log drops with them |
| Turned into another block (wet concrete powder, kelp that grows on) | Lost |
| Pushed or pulled by a piston, slime and honey too | Go along, also when the chunk is saved halfway |
| Burnt, or replaced by a command or a mod | Gone |
| Placed by Create's deployer | Kept, as by a player |
| A block whose own loot table copies its components | The drop has them already and is left alone |
| The quale's file is missing | Stay, and count again once it is back |
| The world opened without Qualia | Gone as soon as that chunk is saved |

**Not kept:** a block that falls (sand, gravel, anvils), one that an enderman carries, one that rides on a Create contraption, and one set by a dispenser, Create's schematicannon or wand of symmetry, or a building mod that sets blocks by itself.

## Blocks That Grade All They Drop

The block tag `#qualia:grades_all_drops` names blocks that give their values to everything they drop: an ore's raw metal, a melon's slices. Of several items in one block the first one's values count. **It ships empty,** so each block gives its values to its own item alone: with a crop on the list, one good seed would grow a good harvest. A pack fills it in `data/qualia/tags/block/grades_all_drops.json`.

## Which Item It Was

NeoForge's event for a placed block names who placed it, not the item. Qualia notes the item from `UseItemOnBlockEvent` just before, and gives its values to the first placing that follows, and to no other.

- **The other hand lends nothing:** with bone meal in one hand and a graded moss block in the other, the moss that grows is plain.
- **Nor does the item in use, a second time:** Create's wand of symmetry sets more blocks in answer to the first and takes them out of the bag, where they may be plain.

## Pistons

A piston that draws back posts its event while its head still stands in the way, so it can't be asked what it will move. Qualia looks afterwards: from the piston's front it goes from one moving block to the next. One that has never ticked was set moving in this same tick.

## What It Costs

- **A block without qualia stores nothing,** and a chunk without a graded block has no list.
- **No work by the tick:** a tick's end clears two fields.
- **A graded block** takes about 16 bytes in memory (its number and a reference in a table that is half full) and 8 bytes in the save before it is packed.
- **One short look** when a block is placed, when any loot is rolled, when a chunk is loaded, and at up to 9 chunks when a piston moves. The row `placed-cost` writes what each takes into the log.
- **Nothing at all** where a mod sets blocks without using an item, as Create's schematicannon does, and while land is made: no event is posted there. A finished chunk is looked at once.
