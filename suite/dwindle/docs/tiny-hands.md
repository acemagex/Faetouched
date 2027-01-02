---
title: "Dwindle: Tiny Hands"
summary: "Tiny players set tiny blocks and small furniture down and take them up: what one real block makes, heaps, the pouch, what is refused, how numbers stay true."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/hands/**
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/client/TinyHands.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/net/TakeMessage.java
  - suite/dwindle/src/main/java/dev/acemagex/dwindle/net/ChooseMessage.java
depends_on:
  - suite/dwindle/docs/tiny-blocks.md
  - suite/dwindle/docs/tiny.md
---

# Tiny Hands

A tiny player builds with [tiny blocks](tiny-blocks.md) as a large one does with real ones: a click sets one down, and the button held for a quarter of a second takes one up. They go into empty air and beside other tiny ones, and [small furniture](#small-furniture) goes with them. Held on a real block, the button [carves](tiny-carving.md) a pixel off it.

## The One Rule

**A number in the bag never changes because somebody shrinks or grows.** Real blocks and tiny ones are two amounts. Three things change them, each by true size: setting down, taking up, and as many tiny ones of a kind as make a real one becoming it.

**One real block makes 4,096 tiny ones of its own kind,** [grade and name](tiny-grades.md) included, whatever its shape: a tiny slab is half of a tiny block, as a real slab is half of a real one. What takes two gives two back, such as a double slab. **Small furniture makes 32,768,** since it stands at half the size: eight doors fill the room of one tiny block.

| What happens | What comes of it |
|---|---|
| One is set down from a stack of 64 real ones | 63 real ones, and 4,095 tiny ones left over. Those are used first from then on, with the real ones in the hand too |
| One is taken up, or falls since what held it is gone | It goes to its kind. With no room it lies on the ground, on one heap with its like |
| 4,096 of a kind are together, in heaps and pouches, or 32,768 of small furniture | They become a real block as soon as the bag has room, at either size |
| 4,096 of a plain full block stand together and fill a real one | They [are that block](tiny-grades.md#a-real-block-again) |
| What is left of a real block would have no room | Nothing is set down, and words say so |
| Creative | Costs nothing and gives nothing |

## Heaps and the Pouch

**A heap** (`dwindle:heap`) is "Tiny Stone" with its number: one slot for a kind. It shows a few small ones of its block.

**The pouch** (`dwindle:pouch`) takes what is tiny of every kind into its one slot, from wherever it lies in the bag, up to 256 kinds.

| In the bag | |
|---|---|
| A heap laid on the pouch, or the pouch held over a heap with the right button | Goes in |
| The right button on the pouch, with an empty hand | Takes out the kind it is set to |
| A heap laid on one of its kind | One heap. The right button lays down a single one |
| The right button on a heap, with an empty hand | Takes half |

- **With the pouch in the hand,** either one, a tiny player sets down the kind it is set to. Sneaking and the mouse wheel choose another; its name and number stand over the hotbar. A real block that was just opened is chosen by itself.
- **Gone with the pouch is what is in it:** thrown away, laid into a chest, lost in death. From then on left-overs lie in heaps. Picked up again, it takes in the heaps of the bag.
- **A large hand** keeps both, gives them away and lays them into chests, and sets none down. No recipe and no furnace takes them.
- **A mod that is gone** takes none of them along: its kinds stay in heaps and pouches, and can be set down once it is back.

**Placeholders:** the pouch is made of leather and string (`dwindle:pouch`), and has the picture of the game's bundle. Where it comes from, and its picture (`assets/dwindle/textures/item/pouch.png`), are the author's.

## What Can Be Set Down

Every block that has an item, is whole by itself, and neither holds nor does anything. Refused with words:

- what holds something (any block entity) but a chest, and what gives redstone power but a lever
- what stands in several blocks at once, such as tall flowers and another mod's doors of three
- powder snow, whose bucket would be gone
- a real block with more than 1 KB of its own. With less, such as a name or a grade, its tiny ones [carry it](tiny-grades.md)
- what would stand there and not do its work: the block tag `dwindle:not_tiny_yet`, with workbenches, TNT, rails and pistons. A pack may add to it

**It stands as a real one would.** Each block's own code says which way it faces, what it joins and whether it holds, in a small world of its own (`TinyLevel`) where a tiny block counts as a block. Over the edge of its real block it finds the next tiny ones, and real blocks as they are: a tiny fence joins a real wall, and a tiny flower grows on real earth. What needs its neighbour falls with it, into the bag of whoever took that: flowers and carpets, and cactus and vines at once too, which fall a tick later in the game. Nothing else happens in that world: sand doesn't fall, water doesn't flow, nothing grows, and nothing becomes another block, such as powder beside water.

Refused too: a place where something real stands, grass included; where somebody stands; and a kind more than [one real block can hold](tiny-blocks.md#what-is-kept), which taking one piece out of several can make too.

## Small Furniture

Doors, chests, ladders, levers, torches, lanterns, candles and flower pots stand at [half the size](tiny-blocks.md) of a tiny block, each in one of the eight small places of it: the block tag `dwindle:small`, to which a pack may add what holds nothing. It should do so before anybody has tiny ones of that kind: a heap of them is then worth an eighth of what it was. They go where a real one would go: on the ground, on a wall, real or tiny, in a hole that was carved, and on a tiny slab, in the upper half of the same tiny block. They cost and come back like all else, and fall into the bag of whoever takes away what they hold to, over the edge of the real block too, or opens the trapdoor they stand on.

| Piece | What is its own |
|---|---|
| Door | One piece with two halves. It needs room for both, in two real blocks if need be, and goes into both or none. Taken by either half it is gone whole. Two side by side open together |
| Chest | Stays single. Taken up, what lies in it comes along into the bag, at its real size; what has no room there lies on the ground |
| Candle | A click with one more sets it beside the first, up to four. Any other click lights them |
| Flower pot | A click with a flower puts it in, and costs one of the flower's own 4,096. Taken up, both come back |
| Torch | Burns with a flame of its size, a soul torch with a blue one. It doesn't stand on a tiny fence, whose post is not where the torch is |

- **Nothing is set down over a small piece,** and a small piece takes nobody's place, tiny grass included.
- **Candles stay** when the floor under them goes, as the game's own do.
- **Iron doors open by hand** like every other: there are no wires in there.
- **The small workbench of [the house](tiny-blocks.md#the-house)** does nothing yet and can't be taken up.

**Real blocks tell tiny ones nothing:** when a real wall goes, the tiny fence that joined it reaches out until something tiny changes beside it, and a tiny flower stays over the hole.

## Who May

Each setting down and each taking up asks as for a real block: whether the player may build there, Heddle's [touch guards](../../heddle/docs/actions-and-guards.md), and other mods by NeoForge's events for placing and breaking. The player's computer only says which tiny block was aimed at; the server looks whether they are tiny, near enough, and no faster than the button.

## How It Is Kept True

`Bag` alone takes tiny blocks out of somebody's bag and puts them in. Clicks in the open bag only move them (`Heap`, `Pouch`), and what has no room goes onto a heap on the ground (`Hands`). The bag is asked first, then the block is set, then the bag pays; when somebody forbids it in between, the block goes back. A piece that is two blocks in one is counted once, by its lower half. The row `tiny-circle` opens one stone, sets all 4,096 down and takes them up again, without a pouch, with one, and with one thrown away on the way, and counts after every step. `tiny-sum` does thousands of steps at random, with a full bag, refused places, clicks in the bag and deaths. `tiny-same` looks that a thing comes back as what it was, and that a backpack beside the bag gets no heap a second time. `small-takes` and `small-sum` do the same with small furniture.
