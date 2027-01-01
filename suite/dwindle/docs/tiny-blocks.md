---
title: "Dwindle: Tiny Blocks"
summary: "Real blocks full of tiny ones, 16 to an edge, and small furniture at half that size: how they are kept, drawn, lit, walked on and used, and the house to see them in."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/cells/**
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Flood.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/TinyModels.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/TinyLooks.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/Flame.java
---

# Tiny Blocks

`dwindle:tiny_blocks` is one real block that holds a cube of tiny ones, 16 to an edge (4,096). Each is a real block state of the game or of any mod. It has no item and no recipe: today only the command and the tests set it down.

**Small pieces.** A tiny block is as tall as a whole tiny player, so what a hand is laid on is half as large. One tiny block can hold up to eight small pieces, each an ordinary block state at half size, beside or on top of the whole block that stands there: a lantern stands on a slab within one tiny block. No model and no picture is made for them.

**Lengths on this page are in tiny blocks,** 1/16 of a real one, unless it says "real". A tiny player (1/32) is 0.9 tall and 0.3 wide, their eyes at 0.81. They jump 2.5 high.

## The House

`/dwindle house` (operators) shrinks a player, sets a small house down before them in one real block, and stands them in its front garden, which is another. `/dwindle house away` takes away the tiny blocks nearest to them, within six real blocks, with all that touch those, and makes them big. A new house needs two real blocks of open, level ground, goes up to six higher where the ground is uneven, and takes only what may be built over, such as grass. Where there is room for it, an older one near by goes first, and what lay in its chests stays on the ground.

| Piece | In the house | Size |
|---|---|---|
| Door | Two small leaves side by side, which fill one tiny block | 1 wide, 1 high, 0.8 clear when open |
| Chest | A small one in the room and one in the loft | 0.44 wide and high: one looks down on it |
| Ladder | Eight small ones, one above the other, on a post at the loft's edge | 0.5 wide |
| Lever | On the upper half of the wall beside the door | 0.25 |
| Lamps | Small lanterns, one standing and one hanging; a small candle; a whole redstone lamp in the ceiling | 0.28 high, the candle 0.19 |
| Table | A slab, whole. Also a small workbench, which does nothing yet | 0.5 high |

**A ladder must lead up to an edge.** Through a hole of one tiny block in the floor one falls back: the hole is three bodies wide.

## What Is Kept

`TinyCells`: a list of the kinds of tiny block that occur (`Cell`: a whole block state, and eight small ones or none), and a few bits for each tiny block that say which it is. It is never changed: a change makes a new one, so the threads that build the terrain read it without a lock. The block entity holds it and the contents of the chests, and never ticks. A player's computer gets the cells with the chunk and whole at each change; it is never told what lies in a chest.

**A `Spot`** is where a block can stand: a plain number, the tiny block's own for a whole one, and 4,096 more for each of the eight small places in it. Chests are kept by it.

| Saved | What it holds |
|---|---|
| `tiny.states` | The kinds, as the game writes block states, each with a list `small` of its small pieces, which say their place in `part` (1 to 8) |
| `tiny.cells` | The bits |
| `chests` | The items of each chest, and its spot in `cell` |

What can't be read is air, and cells of a wrong number are none at all. Such a block can still be broken, and gives back what lay in its chests. So does a house of 1/32 blocks from before 0.7.0, which goes on shining until then; one of 1/16 is read as it is.

**One real block takes at most 1,024 block states** over all its kinds. The game reads no more than 2 MB of a block entity with its chunk, and beyond that nobody could come near it any more.

The game's own commands copy and move the block with all that is in it (`Clearable`, so nothing falls out twice).

## How They Are Drawn

`TinyModels` puts them into the terrain, each with its own model made small, so standing still they cost no draw call. A side that a solid tiny block covers is left out, also where that one stands in the next real block. So is one that a solid real block covers. The faces are made on the threads that build the terrain, once for each change, and kept for half a minute after they were last asked for: a change next door asks again, and what stands still is in the terrain already.

**Light.** To the game a real block has one light, so a closed tiny room would be as bright as the garden. `Flood` spreads light through the tiny blocks as the game does through real ones, daylight from above and from the sides, lamplight from each lamp, one level less a block. Small pieces shine but stop no light. It is written into the colours of the faces with the darkened corners, and the game's own light, which knows the hour, multiplies it. Lamplight is written as the light of the face, as much stronger as the colour is darker, so it comes out right by day and by night. A lamp also lights the large world, with a quarter of its strength.

**Not in the terrain:**

- **Chests,** since their lids move: drawn up to 24 real blocks away, by the light found with the faces.
- **The flame of a candle** (`dwindle:tiny_flame`), a speck that the block lets off now and then. The game's own is a tiny block wide.
- **The lines** round what a tiny player aims at, a whole tiny block or a small piece. For a large one they go round all of them.

## Walking on Them and Aiming

`LineShape` is the exact shape of all of them, down to a small door's panel. Every line that some box needs is found first and the grid filled once. Joining small shapes one after another, as the game's own tools do, works that grid out again each time.

**Where many odd shapes would make more than four million rooms,** all lines move to the nearest eighth of a tiny block. That always stays under the limit. An open door still lets one in, and a shut one still stops them.

A look walks from line to line; the game's own way would turn the shape into thousands of boxes at every frame. Out of whole tiny grass or a flower that the eyes are in, it sees past it, as [among real plants](tiny.md). Whoever asks for boxes gets one round all of it: the game does, as an animal beside it grows up, and joins them one by one.

- **A block's shape ends at its own top:** a fence is one block high, not one and a half.
- **What one steps over without a jump** is 0.6 by Dwindle's [`step`](body.md#the-numbers), and more where another mod raises the game's step. With Steppy, which the pack has, it is 1.25, so a tiny player walks over a fence, a table and a chest.
- Nobody suffocates in them, and nothing real stands or hangs on their sides.
- Creatures count the real block as one that is in the way, and so do water and rain.
- Steps sound like the tiny block underfoot.

## What Works in Them

No block's own code runs in them. `TinyWorks` holds the short list of what does something, whole or small.

| Tiny block | What it does |
|---|---|
| Door, trapdoor, fence gate | Opens and shuts; a door takes its other leaf along |
| Lever | Switches every redstone lamp in the same real block. There are no wires |
| Candle | Lit and put out by hand |
| Chest | 27 places, kept in the block entity. No double chests |
| Ladder | [Climbed](climbing.md) where one touches it |
| Any block that shines | Lights the room, and the garden a little |

**Only tiny hands use them.** A large hand gets nothing, but breaks the whole real block at once. What lay in the chests falls out; the tiny blocks are gone. A tiny hand can neither break nor place any yet.

## Other Mods' Blocks

They stand in as they are, if they have a plain model and keep their state in the block. A door is used if it is built on the game's own door, and so for the rest of the list. Looked at beside the game's own, whole and small: a door of Macaw's Doors and a lantern of Macaw's Lights.

## What It Can't Yet

- **A room across two real blocks** is lit from the seam, since each spreads its light alone.
- **Turned by a structure or a mirror,** the real block turns and the tiny ones in it don't.
- **Blocks without a model of their own** (beds, signs, heads, ender chests) stand there unseen. A trapped chest looks like a plain one.
- **Grass keeps its colour** until the next change, should the biome change under it.
- **Each change sends the whole block,** about 1 KB packed.
