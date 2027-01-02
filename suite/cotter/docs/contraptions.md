---
title: "Placed Blocks on Create's Contraptions"
summary: "How a placed block keeps its Qualia values while it rides on a Create contraption: taken up, saved, set down, what is still lost, the cost, and tests."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/cotter/src/main/java/dev/acemagex/cotter/contraption/**
  - suite/cotter/src/main/java/dev/acemagex/cotter/compat/**
depends_on:
  - suite/qualia/docs/placed-blocks.md
---
# Placed blocks on Create's contraptions

Qualia keeps the values of a [placed block](../../qualia/docs/placed-blocks.md) in the chunk, by the block's place. A contraption takes blocks out of the world and sets them down elsewhere, so Cotter takes the values along. With Qualia installed there is nothing to set up. Without it nothing is done.

It works for everything that Create builds as a contraption: bearings, pistons, pulleys, gantries, elevators, carts and trains.

## On the way

| Moment | What happens |
|---|---|
| Create takes a block out of the world | Cotter takes its values up just before. They are gone from the chunk at once |
| The contraption is saved | The values are in its own data, under `cotter:placed`. The same goes for a cart that is picked up as an item |
| It is sent to the players | The values are left out. A cart's item carries them, as an item carries all its data |
| Create sets the blocks down, turned or not | Each block that stands where it should has its values again. A plain one that stands has none, also where a good block of its kind had left some. One that stood there all along, where a good block found no room, gets none |

**Saved form:** `{format: 1, kept: [{...}, ...], at: [I; x, y, z, which, ...]}`. `at` holds four numbers for each block: its place in the contraption, and which entry of `kept` is its own. What an entry says is Qualia's own affair. If the list is of a newer Cotter or damaged, all its blocks lose their values, with a line in the log. An entry that Qualia can't read costs only its own blocks theirs. While Qualia is missing, the values stay in a saved contraption until it is taken apart.

## What is still lost

Where it can't be told whether a value would be lost or come twice, it is lost.

- **A block that finds no room** and drops as an item: a torch where a wall stands now, or anything on bedrock. The same goes for a block that pops off because nothing holds it where it lands, and for a door, a rope or a magnet that was tipped over, by a quarter turn or more.
- **An extension pole that ends inside its piston:** Create doesn't put that one back as a block.
- **A block that is another one when it is taken up or lands,** as a shaft that a steam engine drives.

## What goes astray

None of these makes two good blocks of one, but for the crash, and all are rare.

- **A plain open gate that comes to a good closed one** finds no room and drops, with the good one's value: Create rolls its loot where the good one stands.
- **A plain block that lands where a good one of its kind burnt,** and pops off at once, drops with the burnt one's value.
- **After a crash of the server** Create can have a block both on the ground and on the contraption, since the two are saved in different files. Its value comes twice then, with the block.

## How it hooks in

Two [patches](grades.md#the-patches): `Contraption` (a block is taken, the contraption is written, and is read) and `AbstractContraptionEntity` (it is taken apart). They hand on to `Riding`, which holds what rides by the contraption object and lets go of it with that object.

`Riding` asks a `Keeper` for the values. Qualia's is the one class under `compat/qualia/`, which calls `QualiaApi.liftPlaced` and `layPlaced` and is loaded by its name from `META-INF/cotter/common-hooks.properties`, only where Qualia is installed.

## What it costs

Nothing by the tick. Once for each block when it is taken and once when it is set down:

| One block | Plain | Graded |
|---|---|---|
| Taken up | 28 ns | 1.7 µs |
| Set down | 78 ns | 3.2 µs |

For 147 graded blocks that is 0.25 of the 4.7 ms in which Create takes them up, and 0.5 ms on top of the 1.8 ms in which it sets them down. Measured 2027-01-01 on a bare server, in `ride-cost`; a run before gave up to twice as much.

## Tests

- **Plain test** (every build): the saved form, there and back, and what can't be read.
- **Server rows** (`testing/world-qualia.json`, with Qualia beside Cotter): `ride-turned` (a bearing, a quarter turn), `ride-noroom` (an open gate comes round to a closed one), `ride-pushed` (a sticky piston, out and back), `ride-saved` (through the save, and what the players are sent), `ride-cart` (through the cart's item), `ride-cost`. A stand-in player places the wool, and each row asks what it drops where it lands. Ask each place once: Qualia gives a value back with the first roll of the loot, and the second answer is plain.
- **Planted faults** (`testing/world-faults.json`): ten, each caught by its own row. Their names begin with `ride`.

No row runs:

- a pulley, a gantry, an elevator, a train, a clock's hands or a contraption that rides on another: they go through the same two classes of Create;
- the wrench that picks a cart up: the row calls what the wrench calls;
- a saved contraption while Qualia is missing;
- what is lost or goes astray, but for a block that finds no room.
