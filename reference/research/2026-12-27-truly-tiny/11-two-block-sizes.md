---
title: "Truly tiny 11: two block sizes, tried"
summary: "The same small house in 1/16 and in 1/32 blocks, lived in by a 1/32 player: how it feels, what it costs in frames and memory, what gets hard later, the choice."
kind: reference
status: active
updated: 2027-01-01
---

# Truly Tiny 11: Two Block Sizes, Tried

Part of [Truly tiny](README.md), and the answer to its question 26. In Dwindle 0.6.0 `/dwindle trial` set the same house down twice, of 1/16 blocks and of 1/32. Measured on 2026-12-30 by [the hidden client](../../../prototypes/truly-tiny/README.md) with the pack's drawing mods, at 1280 by 720, the frame rate not held back.

**The author chose C on 2027-01-01, having walked through both: "1/16 with small furniture".** [Dwindle 0.7.0](../../../suite/dwindle/docs/tiny-blocks.md) builds it: what a hand touches is an ordinary block at half size within the 1/16 grid, so nobody has to draw a twin of it, and `/dwindle house` sets down one house. The trial and its second size are gone. What follows is the record of both.

**The pick had been 1/32.** A room of 1/32 blocks is a normal room to a tiny player, and everything the game has for hands and feet fits as it is. It costs no more for the same house.

## What Fits

The player is 0.9 blocks tall among 1/16 blocks, and 1.8 among 1/32, as in the normal game.

| | 1/16 | 1/32 |
|---|---|---|
| Door | Twice one's height; the handle is above the eyes | As in the normal game |
| Table, chest, workbench | The top is above the eyes. One sees no tool lying on it | One looks down on it |
| Stairs and slabs | With the game's own step a half block is climbed, and a whole one is a wall to the chest. With Steppy, which the pack has, one walks up 1.25 blocks, so also over a fence | As in the normal game at the true pace. At the shipped pace whole blocks are steps too |
| A ladder on the far wall, through a hole of one block | One falls back into it: the floor's edge is 1.7 bodies away, and small hands hold a ladder from one body away | As in the normal game |
| A jump at the true pace | 1.25 blocks (`stately`) | 1.25 blocks (`snug`) |
| A jump at the shipped pace | 2.5 blocks | 5 blocks: over the fence, against the ceiling |
| The same room crossed at the shipped pace | About twice as quick as at full size | About four times |
| The house, 13 by 11 blocks | 0.81 by 0.69 real blocks | 0.41 by 0.34: four to one real block |

So 1/32 needs a slower pace indoors than outdoors. That is question 27.

## What They Cost

A hundred real blocks in a square, each full: one house of 1/16, or four of 1/32. So the right column shows **four times as many houses**.

| | Bare grass | 100 houses of 1/16 | 400 houses of 1/32 |
|---|---|---|---|
| A frame, seen from above | 0.22 ms | 0.40 ms | 1.22 ms |
| A frame, from the street | 0.22 ms | 0.44 ms | 1.37 ms |
| The same two with shaders | 1.73 and 1.77 ms | 3.32 and 3.30 ms | 6.18 and 6.03 ms |
| **More for each 100 houses, without and with shaders** | | **0.2 and 1.6 ms** | **0.3 and 1.1 ms** |
| Graphics memory, without and with shaders | 2 MB | 28 and 44 MB | 107 and 169 MB |
| Faces of one house | | 3,795 | 3,763 |

The middle frame of thousands; both sizes were timed twice in turns, and the two rounds lay within 1%. At 60 frames a second a frame has 16.7 ms.

**With small furniture, measured on 2027-01-01** (Dwindle 0.7.0, one round), 100 houses of 1/16 cost the same: 0.41 ms from above and 0.43 from the street, 3.29 and 3.25 with shaders, 3,789 faces a house.

| One real block, full | 1/16 | 1/32 |
|---|---|---|
| In memory, on both sides | 2.7 KB | 22 KB |
| Saved, or sent to a player | 1.0 KB | 1.6 KB |
| Its faces while something changes near by, let go after half a minute | 0.7 MB | 3.0 MB |
| A door swings: faces anew, on a thread of its own | 0.7 ms | 2.5 ms |
| The same: a new grid, on the main thread | 0.02 ms | 0.14 ms |
| The same: a new shape, on the main thread, once somebody touches it | 0.3 ms | 0.7 ms |
| One step of a tiny player among them | 0.011 ms | 0.017 ms |
| The slowest frame while twenty doors swing in the village | 3 to 6 ms | 12 ms |

**For the same house both cost the same.** What costs is how much is in view, and 1/32 lets four times as much stand on the same ground.

## What Gets Hard Later

**With 1/32:**

- **A full, noisy real block** can have eight times the faces of one of 1/16. Large quiet walls want the [carved look](3-tiny-blocks.md#2-drawing), whose faces merge.
- **Towns seen from afar.** A 1/32 block is one pixel wide at 24 blocks, not at 48. Beyond that a plain shell of each house will do.
- **Sending changes.** Today each change sends the whole block. Before tiny hands build, only what changed must go.
- **The first door after a quiet half minute.** By then the faces near by are let go, and the whole piece of terrain, 16 blocks each way, is made anew. With a hundred full blocks in it the door is seen to move a quarter of a second late (0.07 s with 1/16); with one house nobody notices. Keeping faces longer costs memory.
- **Creatures' ways.** Instinct's map is 1/16 fine in height, so a step of one 1/32 block falls between its marks. It needs a finer map for tiny houses.
- **Stations.** A Helve surface at 1/32 is untried.

**With 1/16:**

- **Everything a hand touches needs a smaller twin:** door, table, chest, ladder, workbench, each with a model and a picture of its own by the author, and a rule for how it stands among the others. No other mod's furniture fits.
- **Rooms are large or feel low:** two blocks of height are more than twice a body, one is almost its height.
- **Fewer houses to a wall or a floor,** so a street needs twice the room each way.

**C, 1/16 with half blocks and slabs for the hand,** is 1/16 with the first of these built in. A grid of 1/32 holds every block of 1/16 as eight, so B can still have large, coarse walls; from A or C there is no way back to B without building anew.

## How Far to Trust This

One computer, a flat world, no other players. The feel of living in either is the author's to judge: that is what the command is for.
