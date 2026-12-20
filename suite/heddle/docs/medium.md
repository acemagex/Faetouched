---
title: "Heddle Medium Interface"
summary: "Emitting fluids/gases into world cells and reading cell contents through Heddle pluggable medium engine contract."
kind: spec
status: active
updated: 2026-12-20
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/medium/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# The medium interface: emit at a cell, with a reply

For a mod author. A suite mod that releases gas (or any fluid a gas engine takes) into the world, or asks what the world holds at a place, does it through Heddle, so it never names the engine that answers. The engine may be a Java mod or a gas engine written as server scripts ([scripts](scripts-rules.md)); the calls do not change when one replaces the other.

## Emitting and reading

```java
final Medium medium = HeddleApi.medium();

// offer a stack at a cell; the stack carries its data components (its qualities) with it
final FluidStack steam = boiler.steam();
final Emission e = medium.emit(level, vent, steam, IFluidHandler.FluidAction.EXECUTE);
boiler.drain(e.accepted());          // the rest stays with you

// ask first, change nothing
final int room = medium.emit(level, vent, steam, IFluidHandler.FluidAction.SIMULATE).accepted();

// what is there
final MediumReading r = medium.read(level, cell);
for (final FluidStack s : r.contents()) { ... }
if (!r.stored()) { /* the stacks carry default data: the engine stores none */ }

// run live, or settle when loaded?
final boolean live = medium.simulating(level, cell);
```

| Type | What it promises |
|---|---|
| `Medium` (`HeddleApi.medium()`) | `emit`, `read`, `simulating`, and `engine()` (the ID of the engine that answers now). Never null. Never throws for an engine's fault. Server thread only: a call from another thread throws `IllegalStateException` before any engine is asked |
| `Emission(accepted, vented)` | `accepted`: how much the medium took, at most what you offered; remove that much from your own store, keep the rest. `vented`: the part of `accepted` that was lost rather than kept. `0 <= vented <= accepted` always |
| `MediumReading(contents, stored)` | The stacks at the cell (unmodifiable; empty for nothing), `total()` their sum, and `stored`: whether their data components are what the engine stored, or only the defaults |

**With no engine** (no mod and no script answers): `emit` accepts and vents all of it ("all of it, vented"), `read` is empty, and `simulating` is false, so a gas-coupled process settles when loaded.

**When the engine fails** (it throws, or replies out of bounds): `emit` gives `Emission.NONE` (nothing taken: you keep everything, so nothing is lost by an engine's fault), `read` gives `MediumReading.EMPTY`, and `simulating` gives false, with one error line in the log.

**Granularity is the engine's.** An engine that holds gas in 125 mB layers, for example, takes none of an offer of 100 mB and 250 of an offer of 300. Keep what was not taken and offer it again later.

**Data passes through.** Heddle never reads a stack's components. An engine that stores qualities on its cells keeps them and reads them back with `stored` true; one that does not drops them and says `stored` false.

## Answering it (an engine)

One engine answers at a time. A Java engine is registered once, in `RegisterHeddleEvent`, and answers for the whole run, instead of any script engine:

```java
modBus.addListener(RegisterHeddleEvent.class, e ->
        e.mediumEngine(ResourceLocation.fromNamespaceAndPath("mymod", "cells"), new MyMedium()));

final class MyMedium implements MediumEngine {
    @Override public Emission emit(ServerLevel level, BlockPos cell, FluidStack stack, IFluidHandler.FluidAction action) {
        final int took = Cells.of(level).add(cell, stack, action.simulate()); // change nothing when simulating
        return Emission.stored(took);
    }
    @Override public MediumReading read(ServerLevel level, BlockPos cell) {
        return new MediumReading(Cells.of(level).stacksAt(cell), true);
    }
    @Override public boolean simulating(ServerLevel level, BlockPos cell) {
        return Holds.of(level).isLive(cell);
    }
}
```

- The engine's ID is in your mod's namespace; a second Java engine, from any mod, throws.
- Heddle calls it on the server thread only, hands `emit` a copy of the emitter's stack (never empty), and checks the reply: `accepted` above the amount offered, or a null, counts as a failure.
- With `SIMULATE`, change nothing.
- "Simulating" means the medium at this cell is being stepped now, so a process coupled to it should run live rather than settle when loaded. An engine that steps gas wherever chunks tick can answer it from whether the cell's chunk ticks (`level.shouldTickBlocksAt(cell)`).
- Conditions and quantities over the medium ("gas in this cell") are the engine's to register, as rule types in its own namespace; Heddle defines none.
