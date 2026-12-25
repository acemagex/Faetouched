---
title: "Hand and Hearth Stacks: Layers Laid & Lifted by Hand"
summary: "The layered stack: racks and heaps of up to eight layers, what a click and a machine may do, what a half-worked piece keeps, and how to add one."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/stack/**
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/api/Stacks.java
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/api/StackHooks.java
depends_on:
  - suite/handandhearth/docs/core.md
  - suite/handandhearth/docs/data-formats.md
---

# Hand and Hearth's Stacks

One block holds up to eight layers, one thing each, and is an eighth of a block high for each. An empty rack is a sixteenth high. Every layer is a slot of [the core](core.md) with timers of its own. Nothing opens: a stack is worked with the use key and read by its look.

| Kind | Begins | Empty |
|---|---|---|
| **Rack** (`stays` true) | It is placed like any block | Stays |
| **Heap** (`stays` false) | Its thing is laid on the ground, or a machine piles it there | Is gone. It needs ground with a full top, and falls without it |

## By Hand

The use key with the main hand:

- **With something the stack takes:** one of it is laid on top. Whoever stands there is raised with it.
- **With the stack's tool, or an empty hand where it has none:** the top layer comes off, into the hand if that is free. The tool wears by one.
- **Sneaking, with an empty main hand:** a half-worked piece comes off, whatever the stack's tool and whatever the off hand holds. It is the gesture of every station of the pack. A finished thing still wants the tool, and with nothing on the stack the click is the game's own.
- **With anything else:** nothing happens, and nothing is placed by a missed click. A line above the hotbar says why where the stack knows: it needs its tool, this piece belongs elsewhere, or the layer cannot be taken yet.

Sneaking leaves an item in the hand its own use, so string can still be placed as string. A piece that was just lifted is not placed by the same press.

A key held down goes on with what it began and never does the other thing at a stack: it lays layer after layer, or lifts, but never lays back what it lifted. Presses count as one key held while less than half a second or 10 ticks lies between them. Where an empty hand lifts, a held key lifts one layer, for the hand is then full. The last layer of a heap leaves its thing in that hand and no stack before it, so a held key then uses it as any item: give a heap a tool if what it gives can be placed or eaten.

Who may not build (adventure mode) can use a rack, as they can a chest, but not a heap.

What comes off is the `lift` of the process file's stage ([data formats](data-formats.md)):

- **A piece** is the very item laid down, name and all, with its work in the component `handandhearth:work`. Laid on a stack again it goes on from there. If nothing had happened to it yet it carries no component, and stacks with the others. Its tooltip says "Half worked".
- **A thing** is what the file gives, after Heddle's outcome (`run`) and `MadeEvent`. It is made once, for whoever asks first, and stays the same while its layer waits: the first machine that asks to take it makes it, though it may not take it then. To look at it makes nothing. An outcome or a listener that fails is logged, and the thing is given all the same. One that leaves nothing of it leaves the layer free; one that makes more than a stack of it gives all of that.
- **Refused** leaves the layer where it is.

Anyone may go on with what another began: a layer knows no owner.

## Machines

A stack offers NeoForge's item handler on every side: eight slots of one thing, filled from the bottom and emptied from the top.

- **In:** only into the first free slot, one thing at a time, and only what a hand could lay there. A machine that only asks is answered for the slots above it too, as if those below were filled by then.
- **Out:** only a finished top layer. A half-worked piece is never handed over, and a stack that takes a tool hands over nothing.
- **In parts:** a layer that gives three things may be taken one by one. What is left lies there as a layer with no work, and a hand lifts it as it is. A stage with a `then` gives all or nothing, because its layer starts over.
- **Asked every tick,** a stack that had nothing ready says so for 20 ticks without looking again. What a machine is offered is the very thing it is then handed.

Where the [station file](data-formats.md) says `"machines": false` none of this moves anything, and no machine begins a heap.

`Stacks.pile` lays things down for a machine with nothing behind it to take them, and begins a heap if need be, but not in snow more than one layer deep.

## Sending On

While the top layer is finished and takes no tool, a small arrow lies in a corner of the top. A click on it sends the thing to a station nearby ([surfaces](surface.md)). What is sent to a stack goes on top, layer by layer as far as there is room, and the rest is the player's.

## Who May

Each insert and each lift asks Heddle's `mayTouch` first, with the player, or as nobody for a machine. The one door is `HostEntity.mayTouch`. Where a heap begins, NeoForge's place event is asked too, before any neighbour hears of the block; if it is refused, the place is as it was.

## What Is Seen

The blockstate has `layers` (0 to 8) and `stands` (`too_little`, `right`, `too_much`): how the top layer stands. A stage's `shows` puts another in its place, for a stage in which the work is spoilt. Lifting the top shows the next. A comparator reads the number of layers.

Clients are sent the blockstate, and the arrow while something may be sent.

## Time

A stack has no ticker. It looks every 100 ticks through a scheduled block tick, and at every touch, neighbour change and load of its chunk. Its readings are taken at the place above it, because a full stack would shade itself. A look that found nothing new does not mark the chunk: it is written as the chunk unloads or the server stops, and every 1200 ticks for a server that is killed. As its chunk loads a stack counts the time that passed, and shows it a tick later.

## Taken Away

Whatever takes the block away, each layer falls as it stands: a thing if it is finished, else a piece. One that is `refused` falls half worked. Where the tool is missing, breaking the block loses nothing. `/setblock`, `/fill` and `/clone` empty a block before they replace it, so nothing falls, as with a chest.

A station whose file is gone lifts everything as it was laid, with its work on it.

## Adding a Stack

1. Register a block made by `Stacks.block(properties, tool, stays)`, from a mod or a startup script. It needs no block entity of its own.
2. Give it a [station file](data-formats.md) of the same ID, and process files that name it in `at`.
3. Give it a blockstate file for `layers` and `stands`. The models `handandhearth:block/template_stack_1` to `_8` have the eight heights and take two textures, `top` and `side`.
4. A rack needs an item and a loot table that drops it. A heap needs neither.

## Trying One

`/handandhearth trial` sets three racks before you: an empty one, one with a younger hide on a finished one, and one whose hide cracks within ten seconds. It hands you hides, string and shears. `/handandhearth look` says of each layer of the stack you look at what it is, its stage and its doses.

`trial_rack`, `trial_heap` and their files are placeholders: their looks, things and times are not the pack's.
