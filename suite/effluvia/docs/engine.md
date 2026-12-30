---
title: "Effluvia Engine"
summary: "How gas moves and reacts: the queue, the order of one update, reactions and explosions, waking, settling, and the recorded runs the engine is held to."
kind: spec
status: active
updated: 2026-12-25
covers:
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/engine/**
  - suite/effluvia/src/test/java/dev/acemagex/effluvia/engine/**
  - tools/effluvia-mutants.js
depends_on:
  - suite/effluvia/docs/architecture.md
---

# Effluvia Engine

The engine moves gas between cells and carries out its reactions. It names nothing of Minecraft: it reads and writes gas through `CellAccess` and everything else through `Surroundings`, is told the game time, and is given its random numbers. `GasService` runs it in the game ([Architecture](architecture.md)).

| Class | Holds |
|---|---|
| `GasEngine` | The tick and its limits, and how one cell moves |
| `GasLevel` | One world: its queue, putting gas in and taking it out, waking, holding, settling |
| `Reactions` | Finding the reaction that fires, and carrying it out |
| `Rules`, `Rule` | Every gas, and its reactions from the [data files](data-formats.md) in the order they are tried |
| `Gas` | How one gas moves: direction, density, pace, drift, ceilings, settling |
| `DueQueue` | Cells waiting for an update, by the time they are due and by chunk |

## One Update

"Ahead" is up for a rising gas and down for a sinking one. A cell that is due does the first of these that works:

1. **Settle:** a full cell of a settling gas that has lain still long enough becomes its fluid. Never in an ultrawarm world.
2. **Go off,** if a blast has set it alight.
3. **Thin out:** at its ceiling a rising gas loses a layer. A sinking gas that reaches the bottom of the world is gone.
4. **React.**
5. **Stay,** if it is held. When the hold runs out `GasLevel.endHolds` wakes it, which the service calls before each tick; `release` ends a hold at once. Both look at the cell right away, also if it waits for its time to settle by then.
6. **Trade places** with a different gas ahead that it passes by density.
7. **Go ahead,** through up to 64 permeable blocks. Into the very next cell it may drift: half goes diagonally.
8. **Go diagonally ahead,** only along an open path, so gas never slips through a seam between wall and roof.
9. **Spread** a layer to each side that has at least two fewer. A last layer goes sideways only to where it can then go on ahead.
10. **Flow** a layer toward the nearest way ahead within 4 cells.
11. **Be pushed:** a layer goes to the nearest cell further ahead that is connected through the cloud. One search visits at most 48 cells.

A cell that does none of these leaves the queue and costs nothing until something wakes it. A full cell of a settling gas instead waits for its time to settle, and one whose reaction only missed its chance tries again after its pace, at least 10 ticks.

## Reactions

- A cell tries its reactions by `order`, those in which it is the partner gas too, so a pair of gases gets a chance from each side. The first that fires ends the update. One that misses its chance leaves the turn to the next.
- Neighbours are looked at up, down, north, east, south, west. Conditions are read once an update, at the reacting cell, and only when a rule needs them.
- **Gas is never made from nothing, and is lost only where a rule says so:** the odd layer of a `ratio`, and a product with no room in its cell, ahead of it or beside it. A product that belongs at the partner needs room for all of it. Without that the partner counts as none, or the whole cell turns with `when_full: flip`.
- A changed block takes its gas first and gives it back if the world refuses the block. `Surroundings.canPut` is asked before either.
- A firing gives one vibration: 10 for a changed block, 11 for gas made, 12 for gas used up, 13 for a fluid put in the cell. An explosion is heard by itself.

**Explosions:** two a tick from reactions, all worlds together; the rest wait a tick. What a blast reaches goes through `GasLevel.exploded`, which wakes the gas around and spares each cell of a gas that explodes. Such a cell goes off at its own next update, so a cloud burns through as a chain. A blast ignores what the rule asks for: partner, conditions, fewest layers. A product that belongs at the partner then stays in the cell.

## Limits

All worlds share 64 updates and 192 pressure visits a tick. Worlds take turns at going first. What does not fit waits.

**A huge idle cloud can use up the updates.** Random ticks wake each cell now and then. In a wide flat layer each such cell needs a full pressure search, only 4 of which fit in a tick, and every retry costs an update. In a stub world the script engine used 2.6 updates a tick for 3,600 idle cells, and all 64 for 8,100: then all gas everywhere slows down. This engine has the same limits, so expect the same. It stays for parity; the cure is a change to make after the switch.

## Closed Cells

A move writes its target before its source, and each write may tell the blocks beside it. If one of them then took gas from the source, that gas would be there twice, and what it put in there would be lost. So an update **claims** the cells it has read and has yet to write: `add` and `take` find them closed until then. All other cells are open, the new cloud among them. A change that has an update write one more cell after another must claim it too (`GasLevel.claim`), or read it again.

`GasLevel.move`, which a fan calls, closes its source in the same way, and opens that one alone afterwards: it may run in the middle of an update.

A reaction whose product goes to the partner needs room for all of it, so the cells it counted on, the emptied one among them, stay closed until the product is placed.

**Two gaps are left,** both only where another mod's block acts on gas while it is told of a change. One that is told of the product itself can fill the cells the rest of it was to go into, and that rest is lost. And if one block takes just what was put into a cell and the next one throws, the cell looks as if the write was refused, so the source keeps its gas as well.

## Waking

A cell already waiting keeps its place, even if it is woken for an earlier time. After a move the engine wakes the cells whose next move could differ, except by a pressure search: that sees up to 48 cells, waking at most 4 along a side. A cell that only pressure could free may sleep until a random tick. **A change that lets any other move see further must also let waking reach that far,** or clouds stall.

**By chunk:** before each tick `sortChunks` sets the waiting cells of chunks that do not tick aside, and brings them back when the chunk ticks again. An update there would find the cell blocked and forget it. A cell brought back is due now at the earliest, or a chunk long away would go before everything else in its world, and a day ahead (24,000 ticks) at the latest, in case the world's clock was set back.

## Held to the Script Engine

`TraceReplayTest` replays every trace in `prototypes/gases/traces/`, 332 of them with reactions, and expects the same cells, vibrations, explosions, particles, updates and random numbers after every tick. It reads the gases and reactions from the copy of the pack's data files beside the recordings. `ReactionsTest` covers what a file may ask for and none of the pack's does. So the order of writes and random numbers is part of the behaviour: a tidier order fails the test. An intended difference from the script engine is listed here, never slipped in.

**Known differences,** none of which a trace covers:

- Gas poured in at a pipe end whose own chunk is not ticking can still go into a neighbour cell whose chunk is. The script waits.
- Pipe ends that fill a layer in the same tick take their turns in the order they were first poured into. The script uses hash order.
- Gas written into the current of an idle fan does not wake the fan: fans are for another mod to run, through the [api](architecture.md).
- Gas whose hold has run out goes on by itself, and of two holds the longer counts. In the script it hangs still until something else wakes it, and the newer hold counts.
- What a blocked pipe end has saved up stops at the largest `int`.
- After half of a cell's gas has drifted sideways, the engine reads the cell ahead again, since a block told of the drift may have changed it. The script goes by what it read before.
- Gas in a chunk that stops ticking keeps its place in the queue. The script drops it, and a random tick finds it again.
- A chunk that is still being made, or has such a chunk beside it, is blocked. The script waits for it ([Architecture](architecture.md)).
- A blast sets off a rule whose product belongs at the partner too. In the script such a cell never goes off.
- A cell that a rule empties and fills with the same gas again is counted once when the room at the partner is. The script counts what was free in it twice, and loses the gas that then finds no room.
- Another mod can hear and cancel a vibration through NeoForge's `VanillaGameEvent`. The script goes past that event.
- A cell that a reaction turns into a fluid forgets how long it lay still. The script remembers it for the next gas there. No rule of the pack does this.

`node tools/effluvia-mutants.js` breaks the code one line at a time and expects the tests to notice; `node tools/jobs.js run effluvia-mutants` has GitHub do it, in four parts.
