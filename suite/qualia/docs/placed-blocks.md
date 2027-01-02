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

A block placed from an item with qualia keeps them, and the item it drops has them again. It works for the blocks of every mod that are placed by using their item, and for every quale with the carrier `item`, with nothing to declare.

**One good block never makes two.** Where it can't be told whether a value would be lost or come twice, it is lost.

## Where They Lie

In the chunk: the attachment `qualia:placed`, a list of places and of the values each one has (`placed/Kept.java`). It is saved in the same file and at the same moment as the blocks, so a crash can't part the two. The block needs no block entity.

- **Saved form:** `{format: 1, entries: [{block, each: [values, ...]}], at: [I; ...], which: [I; ...]}`. `at` is each place in its chunk as one number, `which` the entry that belongs to it. Equal blocks with equal values share one entry. `each` holds one set of values for each item that went into the block.
- **An entry names its block,** since nothing tells a mod that a block is gone. One that doesn't fit what stands there gives nothing. It goes at the next placing there, when that place's loot is rolled, or when the chunk is loaded.
- **A list that can't be read,** saved by a newer Qualia or damaged, is refused whole, with the reason in the log, and is gone when that chunk is next saved. A block that is no longer in the game takes only its own places with it.
- **On the server alone.** Clients are sent nothing, so Jade shows no line for a placed block.

## What Happens To Them

| What | The values |
|---|---|
| Broken by hand, explosion, water, piston, Create's drill or saw | Go onto the drop, where the block's loot is rolled (`PlacedLoot`, the loot modifier `qualia:placed`). NeoForge's event for block drops would miss explosions and Create |
| Several items in one block (slabs, candles) | Each comes back with its own. A plain one stays plain. Turtle eggs break one by one: the first has its own, those of the others are lost |
| One item, several blocks | Both halves of a door, a bed or a tall plant have them, and the one item that drops gets them. Of a stretch of Create's tracks only the first block does |
| More drops than items placed (Fortune, a crop's seeds) | Only as many get values as were put in |
| The block drops another item (ore without silk touch) | Lost, unless the block is [on the list](#blocks-that-grade-all-they-drop) |
| Its loot is rolled and it stays (a crop harvested by a click) | Given once, and gone from the block |
| Stripped with an axe, waxed, weathered | Kept: the stripped log drops with them |
| Turned into another block (wet concrete powder, kelp that grows on) | Lost |
| Pushed or pulled by a piston, slime and honey too | Go along, also when the chunk is saved halfway |
| Rides on a Create contraption | Go along, with [Cotter](../../cotter/docs/contraptions.md) installed; lost without it |
| Burnt, or replaced by a command or a mod | Gone |
| Placed by Create's deployer | Kept, as by a player |
| A block whose own loot table copies its components | The drop has them already and is left alone |
| The quale's file is missing | Stay, and count again once it is back |
| The world opened without Qualia | Gone as soon as that chunk is saved |

**Not kept:** a block that falls (sand, gravel, anvils), one that an enderman carries, and one set by a dispenser, Create's schematicannon or wand of symmetry, or a building mod that sets blocks by itself. Lily pads, frogspawn and bamboo planted in the ground lose them too: the game places them another way, or as another block.

## Blocks That Grade All They Drop

The block tag `#qualia:grades_all_drops` names blocks that give their values to everything they drop: an ore's raw metal, a melon's slices. Of several items in one block the first one's values count. **It ships empty,** so each block gives its values to its own item alone: with a crop on the list, one good seed would grow a good harvest. A pack fills it in `data/qualia/tags/block/grades_all_drops.json`.

## Which Item It Was

NeoForge's event for a placed block names who placed it, not the item. Qualia notes the item from `UseItemOnBlockEvent` just before, and gives its values to the first placing that follows, and to no other.

- **The other hand lends nothing:** with bone meal in one hand and a graded moss block in the other, the moss that grows is plain.
- **Nor does the item in use, a second time:** Create's wand of symmetry sets more blocks in answer to the first and takes them out of the bag, where they may be plain.

## Pistons

A piston that draws back posts its event while its head still stands in the way, so it can't be asked what it will move. Qualia looks afterwards: from the piston's front it goes from one moving block to the next. One that has never ticked was set moving in this same tick, and one that another piston's turn has dealt with is left alone: pistons side by side all move in one tick.

## For a Mod That Moves Blocks

Two calls of `QualiaApi` (since 0.14.0), on the server's thread:

1. **`liftPlaced(level, pos)`** just before the block goes. It hands out what is kept for it as a tag, and forgets it there. Null: nothing is kept, or the chunk isn't loaded.
2. **`layPlaced(level, pos, tag)`** once the block stands at its new place. It is kept only if that block fits. With null it lets go of what an earlier block left there, so call it for plain blocks too.

The tag may be saved for as long as the block is away. What it says is Qualia's own affair: today it is the saved form above, with one place in it. One from a newer Qualia is refused, with a line in the log.

**Lay each tag down once.** Qualia can't tell a tag from its copy, and a second call would make two good blocks of one.

## For a Mod That Takes Blocks Apart

A mod that takes a placed block away and keeps it as its item for a while, as Dwindle does with one that is carved, moves the values itself by `QualiaApi` (since 0.15.0), on the server's thread. **Use up the item that you lay down from:** `layPlacedFrom` leaves its values on it, and whoever keeps it has two good blocks of one.

| Method | What it does |
|---|---|
| `liftPlacedOnto(level, pos, item)` | What is kept for the block there goes onto its plain item. Before the block goes |
| `layPlacedFrom(level, pos, item)` | The block that stands there has from now on what this item has, as if it had been placed by hand; with a plain item, nothing |
| `gradeDrops(broken, item, drops)` | What a block drops that was this item: as in the table above, the block tag included |

## What It Costs

- **A block without qualia stores nothing,** and a chunk without a graded block has no list.
- **No work by the tick:** a tick's end clears three fields.
- **A graded block** takes about 16 bytes in memory (reckoned: its number and a reference in a table that is half full).
- **One short look** when a block is placed, when any loot is rolled, when a chunk is loaded, and at up to 9 chunks when a piston moves. The row `placed-cost` measures them.
- **Nothing at all** where a mod sets blocks without using an item, as Create's schematicannon does, and while land is made: no event is posted there. A finished chunk is looked at once.

| Measured on a bare server (one run on a desktop, 2027-01-01) | Cost |
|---|---|
| A plain block's drops are rolled, with graded blocks in its chunk or without | 16 to 37 ns, where the whole roll for a block of wool takes 364 |
| A plain block is placed | 51 ns |
| A piston moves, nothing graded near by | 321 ns |
| A chunk is loaded or newly made, without a graded block | 7 ns |
| A chunk is loaded with 1,000 graded blocks | 26 µs |
| 1,000 graded blocks in the save | 8.3 KB, 1.9 KB once packed |
| An explosion takes 1,100 plain blocks | 10.6 and 11.9 ms, of which Qualia at most 0.04 |
| An explosion takes 1,100 graded blocks, and each gives its values back | 11.1 and 14.9 ms |

Create's drills, saws and harvesters ask for a block's drops one by one, so each block costs them the first line.
