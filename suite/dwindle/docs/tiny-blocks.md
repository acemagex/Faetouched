---
title: "Dwindle: Tiny Blocks"
summary: "Real blocks full of tiny ones, 16 or 32 to an edge: how they are kept, drawn, lit, walked on and used, and the trial of the two sizes."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/cells/**
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Flood.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/TinyModels.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/TinyLooks.java
---

# Tiny Blocks

`dwindle:tiny_blocks` is one real block that holds a cube of tiny ones: 16 to an edge (4,096) or 32 (32,768). Each is a real block state of the game or of any mod. It has no item and no recipe: today only the trial and the tests set it down.

## The Trial of Two Sizes

`/dwindle trial` (operators) shrinks a player and sets a lawn of three by two real blocks down round them, with the same house twice: of 1/16 blocks on the left, of 1/32 on the right. `/dwindle trial away` clears it and makes them big. It needs open, level ground, goes up to six blocks higher where the ground is uneven, and takes only what may be built over, such as grass.

| | 1/16 | 1/32 |
|---|---|---|
| A tiny player (1/32) beside one block | 0.9 blocks tall | 1.8 blocks tall, as in the normal game |
| The house, 13 by 11 blocks | 0.81 by 0.69 real blocks | 0.41 by 0.34 |
| A jump at the shipped pace | 2.5 blocks | 5 blocks |
| Steps up without a jump | half a block, so stairs | a whole block, so also onto a chest |

The shipped paces are made for the large world. [`/dwindle pace snug`](body.md#paces) is the true proportion of 1/32, `stately` that of 1/16.

## What Is Kept

`TinyCells`: a list of the block states that occur, and a few bits for each cell that say which it is. It is never changed: a change makes a new one, so the threads that build the terrain read it without a lock. The block entity holds it and the contents of the chests, and never ticks. A player's computer gets the cells with the chunk and whole at each change; it is never told what lies in a chest.

What can't be read is air, and cells of a wrong number are none at all. Such a block can still be broken, and gives back what lay in its chests. One real block takes at most 512 kinds of tiny ones.

The game's own commands copy and move the block with all that is in it (`Clearable`, so nothing falls out twice).

## How They Are Drawn

`TinyModels` puts them into the terrain, each with its own model made small, so standing still they cost no draw call. A side that a solid tiny block covers is left out, also where that one stands in the next real block. So is one that a solid real block covers. The faces are made on the threads that build the terrain, once for each change, and kept for half a minute after they were last asked for: a change next door asks again, and what stands still is in the terrain already.

**Light.** To the game a real block has one light, so a closed tiny room would be as bright as the garden. `Flood` spreads light through the cells as the game does through blocks, daylight from above and from the sides, lamplight from each lamp, one level less a cell. It is written into the colours of the faces with the darkened corners, and the game's own light, which knows the hour, multiplies it. Lamplight is written as the light of the face, as much stronger as the colour is darker, so it comes out right by day and by night. A lamp also lights the large world, with a quarter of its strength.

**Not in the terrain:** chests, since their lids move (drawn up to 24 blocks away, by the light found with the faces), and the lines round the tiny block that a tiny player aims at. For a large one the lines go round all of them.

## Walking on Them and Aiming

`LineShape` is the exact shape of all of them, down to a door's panel. Every line that some box needs is found first and the grid filled once. Joining small shapes one after another, as the game's own tools do, works that grid out again each time. Where many odd shapes would make more than four million rooms, each tiny block counts as a whole one. A look walks from line to line; the game's own way would turn the shape into thousands of boxes at every frame. Out of grass or a flower that the eyes are in, it sees past it, as [among real plants](tiny.md). Whoever asks for boxes gets one round all of it: the game does, as an animal beside it grows up, and joins them one by one.

A tiny block's shape ends at its own top: a fence is one block high, not one and a half.

- Nobody suffocates in them, and nothing real stands or hangs on their sides.
- Creatures count the real block as one that is in the way, and so do water and rain.
- Steps sound like the tiny block underfoot.

## What Works in Them

No block's own code runs in the cells. `TinyWorks` holds the short list of what does something.

| Tiny block | What it does |
|---|---|
| Door, trapdoor, fence gate | Opens and shuts |
| Lever | Switches every redstone lamp in the same real block. There are no wires |
| Chest | 27 places, kept in the block entity. No double chests |
| Ladder | [Climbed](climbing.md) where one touches it |
| Any block that shines | Lights the room, and the garden a little |

**Only tiny hands use them.** A large hand gets nothing, but breaks the whole real block at once. What lay in the chests falls out; the tiny blocks are gone. A tiny hand can neither break nor place any yet.

## What It Can't Yet

- **A room across two real blocks** is lit from the seam, since each spreads its light alone.
- **Turned by a structure or a mirror,** the real block turns and the tiny ones in it don't.
- **Blocks without a model of their own** (beds, signs, heads, ender chests) stand there unseen. A trapped chest looks like a plain one.
- **Grass keeps its colour** until the next change, should the biome change under it.
- **Each change sends the whole block,** 1 to 2 KB packed. A dedicated server can send a chunk with about 300 full blocks of 1/32 and no more: they go unpacked, and the game ends a connection over 8 MB.
