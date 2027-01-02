---
title: "Dwindle: Tiny Blocks"
summary: "Real blocks full of tiny ones, 16 to an edge, with small furniture: how they are kept, drawn, lit, walked on, used and carried, and the house to see them in."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/cells/**
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Flood.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/rules/Sight.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/TinyModels.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/TinyLooks.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/Flame.java
---

# Tiny Blocks

`dwindle:tiny_blocks` is one real block that holds a cube of tiny ones, 16 to an edge (4,096). Each is a real block state of the game or of any mod. It has no recipe: the first tiny block that [a tiny hand](tiny-hands.md) sets down makes one, or the first pixel it [carves](tiny-carving.md) off a real block; the last one taken up leaves air, and a large hand [takes it along](#carried) as one item.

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
| `tiny.states` | The kinds, as the game writes block states, each with a list `small` of its small pieces, which say their place in `part` (1 to 8). In `own` lies what one [carries](tiny-grades.md), which no player's computer is sent |
| `tiny.cells` | The bits |
| `chests` | The items of each chest, and its spot in `cell` |

What can't be read is air, and cells of a wrong number are none at all. Such a block can still be broken, and gives back what lay in its chests. So does a house of 1/32 blocks from before 0.7.0, which goes on shining until then; one of 1/16 is read as it is.

**One real block takes at most 1,024 block states** over all its kinds. The game reads no more than 2 MB of a block entity with its chunk, and beyond that nobody could come near it any more.

The game's own commands copy and move the block with all that is in it (`Clearable`, so nothing falls out twice).

## Carried

Whoever breaks the real block gets **all of it as one item**, chests and all, in creative too. It shows the house itself, says how many tiny blocks stand in it and what lies in its chests, and keeps a name from the anvil. Set down, it turns with you: the side you looked at when you took it faces you again, so you choose where the door goes. **A building of several real blocks** comes as one item for each, and they fit together again only when all were taken from the same side and are set down looking one way. A tiny player who was inside drops to the ground unhurt, and an open chest shuts with nothing left in it. It goes where no wall would stand in anybody: a tiny player may be in the room.

**There is always one of it,** but in creative, where the item stays in the hand as every block does. All that stands in the block leaves it in one place, `TinyBlock.onRemove`, whatever takes the block away: a hand, a blast, a drill of Create's, a command. What no hand took was seen from the south.

| What happens | What comes of it |
|---|---|
| Another mod forbids to set it down | The game puts the old block back; nothing falls, the item stays in the hand |
| A blast, fire, lava, a cactus, five minutes on the ground | The item stays. Only the void and `/kill` end it |
| A full bag in creative | It is left lying. The game would take it up and throw it away |
| A piston | Doesn't move it |
| A machine of Create's moves it | It goes along with all in it. Where something stands in its way at the end, that gives way |
| `/setblock` and `/fill` put something in its place | It is gone, as a chest is. With `destroy` it falls |
| The rule `doTileDrops` is off | What lay in the chests falls, the tiny blocks are gone |
| Somebody asks the block for its item, as Create's cannon does | There is none, or the cannon would spend a house on each empty one it sets down |
| The item can't be read | It can't be set down, and is kept |
| The block can't be read, such as a house of 1/32, and goods lie in its chests | Nobody can build over it, and broken it gives them back. With nothing in it, it can be built over |
| A hand in creative hits an item frame that holds it | It is gone, as the game does it with every item |

**It stays small.** The item holds what the block saves, packed (`Carried`, in `dwindle:tiny_blocks`). With more than 20 KB it takes no chest more: those fall out beside it. So even 90 of them, a large chest's and a bag's, fit into the 2 MB of one message. It goes into no shulker box and no bundle. Into a chest of another tiny house it goes, by the same 20 KB.

**Copied in creative** (the middle mouse button, with Ctrl too) it comes without what lies in the chests, and without grades and names: only the server knows of those.

## How They Are Drawn

`TinyModels` puts them into the terrain, each with its own model made small, so standing still they cost no draw call. A side that a solid tiny block covers is left out, also where that one stands in the next real block. So is one that a solid real block covers. The faces are made on the threads that build the terrain, once for each change, and kept for half a minute after they were last asked for: a change next door asks again, and what stands still is in the terrain already.

**Light.** To the game a real block has one light, so a closed tiny room would be as bright as the garden. `Flood` spreads light through the tiny blocks as the game does through real ones, daylight from above and from the sides, lamplight from each lamp, one level less a block. Small pieces shine but stop no light. It is written into the colours of the faces with the darkened corners, and the game's own light, which knows the hour, multiplies it. Lamplight is written as the light of the face, as much stronger as the colour is darker, so it comes out right by day and by night. A lamp also lights the large world, with a quarter of its strength. The large world's light stops at a side that solid tiny blocks fill, all 256 of them: the block state says so for each of the six, since the game works out light where no block entity can be asked.

**Not in the terrain:**

- **Chests,** since their lids move: drawn up to 24 real blocks away, by the light found with the faces.
- **The flame of a candle or a torch** (`dwindle:tiny_flame`), a speck that the block lets off now and then. The game's own is a tiny block wide.
- **The item,** with the same faces. In the bag every house stands at the same angle, so `Sight` finds once which of them are seen there, and only those are drawn; else a bag full of houses would take most of a frame.
- **The lines** round what a tiny player aims at, a whole tiny block or a small piece. For a large one they go round all of them.

## Walking on Them and Aiming

`LineShape` is the exact shape of all of them, down to a small door's panel. Every line that some box needs is found first and the grid filled once. Joining small shapes one after another, as the game's own tools do, works that grid out again each time.

**Where many odd shapes would make more than four million rooms,** all lines move to the nearest eighth of a tiny block. That always stays under the limit. An open door still lets one in, and a shut one still stops them.

A look walks from line to line; the game's own way would turn the shape into thousands of boxes at every frame. Out of whole tiny grass or a flower that the eyes are in, it sees past it, as [among real plants](tiny.md). Whoever asks for boxes gets one round all of it: the game does, as an animal beside it grows up, and joins them one by one.

- **A block's shape ends at its own top:** a fence is one block high, not one and a half.
- **What one steps over without a jump** is 0.6 by Dwindle's [`step`](body.md#the-numbers), and more where another mod raises the game's step. With Steppy, which the pack has, it is 1.25, so a tiny player walks over a fence, a table and a chest.
- Nobody suffocates in them, and nothing real stands or hangs on their sides, but on what is left of [a carved block](tiny-carving.md).
- Creatures count the real block as one that is in the way, and so do water and rain.
- Steps sound like the tiny block underfoot.

## What Works in Them

No block's own code runs in them, but for the moment one is [set down or taken up](tiny-hands.md#what-can-be-set-down). `TinyWorks` holds the short list of what does something, whole or small.

| Tiny block | What it does |
|---|---|
| Door, trapdoor, fence gate | Opens and shuts; a door takes its other leaf along |
| Lever | Switches every redstone lamp in the same real block. There are no wires |
| Candle | Lit and put out by hand |
| Chest | 27 places, kept in the block entity. No double chests |
| Ladder | [Climbed](climbing.md) where one touches it |
| Any block that shines | Lights the room, and the garden a little |

**Only tiny hands use them.** A large hand moves nothing in there, but breaks the whole real block at once and [has it as an item](#carried). A tiny hand sets tiny blocks and small furniture down and [takes them up](tiny-hands.md), one at a time.

## Other Mods' Blocks

They stand in as they are, if they have a plain model and keep their state in the block. A door is used if it is built on the game's own door, and so for the rest of the list. Looked at beside the game's own, whole and small: a door of Macaw's Doors and a lantern of Macaw's Lights.

## What It Can't Yet

- **A room across two real blocks** is lit from the seam, since each spreads its light alone.
- **Turned by a structure or a mirror,** the real block turns and the tiny ones in it don't.
- **Blocks without a model of their own** (beds, signs, heads, ender chests) stand there unseen. A trapped chest looks like a plain one.
- **Grass keeps its colour** until the next change, should the biome change under it.
- **Each change sends the whole block,** about 1 KB packed.
- **Moved by Create to where bedrock stands,** or anything else that can't be broken, it is lost: Create throws away a block that has no room.
