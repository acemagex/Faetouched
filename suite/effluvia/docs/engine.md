---
title: "Effluvia Engine"
summary: "How gas moves: the queue, the order of moves in one update, waking, settling, and the recorded runs the engine is held to."
kind: spec
status: active
updated: 2026-12-22
covers:
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/engine/**
  - suite/effluvia/src/test/java/dev/acemagex/effluvia/engine/**
  - tools/effluvia-mutants.js
depends_on:
  - suite/effluvia/docs/architecture.md
---

# Effluvia Engine

The engine moves gas between cells. It names nothing of Minecraft: it reads and writes through `CellAccess`, is told the game time, and is given its random numbers. It has no reactions yet, and nothing in the game runs it yet.

| Class | Holds |
|---|---|
| `GasEngine` | The tick and its limits, and how one cell moves |
| `GasLevel` | One world: its queue, putting gas in and taking it out, waking, holding, settling |
| `Gas` | How one gas moves: direction, density, pace, drift, ceilings, settling |
| `DueQueue` | Cells waiting for an update, by the time they are due |

## One Update

"Ahead" is up for a rising gas and down for a sinking one. A cell that is due does the first of these that works:

1. **Settle:** a full cell of a settling gas that has lain still long enough becomes its fluid. Never in an ultrawarm world.
2. **Thin out:** at its ceiling a rising gas loses a layer. A sinking gas that reaches the bottom of the world is gone.
3. **Stay,** if it is held. Nothing wakes it when the hold runs out; `GasLevel.release` does.
4. **Trade places** with a different gas ahead that it passes by density.
5. **Go ahead,** through up to 64 permeable blocks. Into the very next cell it may drift: half goes diagonally.
6. **Go diagonally ahead,** only along an open path, so gas never slips through a seam between wall and roof.
7. **Spread** a layer to each side that has at least two fewer. A last layer goes sideways only to where it can then go on ahead.
8. **Flow** a layer toward the nearest way ahead within 4 cells.
9. **Be pushed:** a layer goes to the nearest cell further ahead that is connected through the cloud. One search visits at most 48 cells.

A cell that does none of these leaves the queue and costs nothing until something wakes it. A full cell of a settling gas instead waits for its time to settle.

## Limits

All worlds share 64 updates and 192 pressure visits a tick. Worlds take turns at going first. What does not fit waits.

**A huge idle cloud can use up the updates.** Random ticks wake each cell now and then. In a wide flat layer each such cell needs a full pressure search, only 4 of which fit in a tick, and every retry costs an update. In a stub world the script engine used 2.6 updates a tick for 3,600 idle cells, and all 64 for 8,100: then all gas everywhere slows down. This engine has the same limits, so expect the same. It stays for parity; the cure is a change to make after the switch.

## Waking

A cell already waiting keeps its place, even if it is woken for an earlier time. After a move the engine wakes the cells whose next move could differ, except by a pressure search: that sees up to 48 cells, waking at most 4 along a side. A cell that only pressure could free may sleep until a random tick. **A change that lets any other move see further must also let waking reach that far,** or clouds stall.

## Held to the Script Engine

`TraceReplayTest` replays every movement trace in `prototypes/gases/traces/` and expects the same cells, updates and random numbers after every tick. So the order of writes and random numbers is part of the behaviour: a tidier order fails the test. An intended difference from the script engine is listed here, never slipped in.

**Known differences,** none of which a trace covers:

- Gas poured in at a pipe end whose own chunk is not ticking can still go into a neighbour cell whose chunk is. The script waits.
- Pipe ends that fill a layer in the same tick take their turns in the order they were first poured into. The script uses hash order.
- Gas written into the current of an idle fan does not wake the fan: there are no fans here yet.
- What a blocked pipe end has saved up stops at the largest `int`.

`node tools/effluvia-mutants.js` breaks the code one line at a time and expects the tests to notice.
