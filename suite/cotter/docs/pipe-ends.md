---
title: "Gas from Open Pipe Ends"
summary: "How Cotter lets gas out of an open end of Create's pipes: which fluids, whole layers to Heddle's medium, what waits, the settings file, and its tests."
kind: spec
status: active
updated: 2026-12-25
covers:
  - suite/cotter/src/main/java/dev/acemagex/cotter/pipe/**
  - suite/cotter/src/main/java/dev/acemagex/cotter/test/**
  - suite/cotter/schemas/pipe_ends.schema.json
  - suite/cotter/testing/**
depends_on:
  - suite/heddle/docs/medium.md
---
# Gas from open pipe ends

Gas that runs out of an open end of Create's pipes goes into the world at the cell in front of it. Cotter counts it there and offers it to [Heddle's medium](../../heddle/docs/medium.md), so it works with any gas engine and names none.

## Which fluids

A fluid in the tag `c:gaseous` that has no block. A fluid with a block is left to Create, which places the block, whatever its tags say. Create lets nothing out of an open end whose fluid is not a `FlowingFluid`, so a gas has to be one, as NeoForge's `BaseFlowingFluid` is.

Create keeps a public list of what fluids do at an open end (`OpenPipeEffectHandler.REGISTRY`), and Cotter answers there. Create takes a handler registered for one fluid by itself first, and else the newest one that answers, so another mod or a script that registers later for the same fluid wins over Cotter.

## What happens

1. **Create hands over 1 mB a tick,** at any pump speed: that is its own rule for a fluid with a handler and no block. The Create pipe refuses by itself where the cell in front holds a block that nothing can replace, except one that can hold water: gas runs out into a fence, a ladder or leaves.
2. **Cotter adds it up** for each cell and each grade. Two grades of one gas (the same fluid with other data) never mix: each fills a layer of its own and comes out with its data.
3. **Once a second each end offers its whole layers,** if its chunk ticks. What the engine takes is gone from the pipe end.
4. **What finds no room waits,** is offered again each second, and is saved with the world (`data/cotter_pipe_ends.dat` of the dimension).
5. **Past the most, gas is lost:** Create's pipe can't be told to stop. Where a new gas finds no room, what other grades have left of less than a layer goes first, the oldest first. Otherwise a dozen leavings would shut the end for good. They stay where even that makes no room.
6. **`/tick freeze` stops it all,** as it does the pipes.

With no gas engine Heddle's medium lets all of it go, so the gas is gone.

Less than a layer stays noted for its cell, even once the pipe is gone: the next gas there goes on from it.

## The numbers

One file, `data/cotter/cotter/pipe_ends/settings.json`. A pack replaces it with its own at the same place, and `/reload` reads it anew. A file that is refused changes nothing and says why in the log.

<!-- schema: cotter_pipe_ends -->
```json
{ "format": 1, "layer": 125, "waits": 1000 }
```

| Key | Means |
|---|---|
| `layer` | How many mB are offered at a time. It should be what the gas engine calls a layer |
| `waits` | How many mB may wait at one end, all grades together; at least one layer. The largest number there is, 2147483647, is as good as no limit; the leavings of every grade that ever came then stay too, and are saved with the world |

Lowering `waits` throws nothing away: an end with more than that takes no more until enough has left.

## Tests

- **Plain tests** (every build): the sums of an end, over fixed cases and 200 random runs, and the settings file.
- **Server rows** (`testing/world.json`): `/cotter test row <name>`, on a bare server with Create, under Cotter's own switch (`-Dcotter.test=true`). Heddle's test switch alone adds nothing of Cotter's, since it is also on in worlds that are played in. All but `engine` and `heddle` fill the end of a pipe of Create's own, as its pipes do each tick. The rows bring a data pack that puts milk, which has no block, and Create's chocolate, which has one, into `c:gaseous`, and has a settings file with other numbers than the mod's own. No row registers a gas engine: Heddle takes one from a mod, and then refuses a script's. The row `engine` checks that Cotter never holds that place.
- **With a real engine** (`testing/world-effluvia.json`): the row `heddle` runs with Effluvia beside, which takes the layers that wait at a pipe end and has them in its cell. They are put there without a pipe, since Effluvia's test gases are fluids with a block.
- **Planted faults** (`testing/world-faults.json`): each caught by its own row.

No row builds a pump and a line of pipes: how fast a real line runs is Create's.
