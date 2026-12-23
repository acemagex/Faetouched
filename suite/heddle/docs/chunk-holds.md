---
title: "Heddle Chunk Holds"
summary: "Keeping a place loaded and ticking while something runs in it, within caps per player and server; past them it freezes and says so."
kind: spec
status: active
updated: 2026-12-22
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/hold/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# Heddle Chunk Holds

Since 0.22.0, and provisional until its first user ships: a method may still change with that mod. Java only; scripts have no part in it.

A mod asks Heddle to keep a place loaded and ticking with nobody near, because something runs there that cannot be worked out afterwards, such as a vat fed by live gas. The server's owner caps how many places that may be. **A place that only needs time to pass (drying, cooling, seasoning) must not ask:** work that out from the clock when it loads.

## Asking, and letting go

```java
// in RegisterHeddleEvent: one service per kind of place, in your own namespace
event.chunkHolds(VATS, new HoldListener() { });      // override what you want to be told of

// in the block entity
void start(ServerLevel s) {
    running = true;
    workedOut = ask(s).time();                       // the place's own clock, not the game time: see "Time"
    lookLater(s);
    setChanged();
}

@Override public void onLoad() {
    super.onLoad();
    if (level instanceof ServerLevel s) look(s);     // after a restart too: this confirms the saved hold
}

// from the block's tick(), and whenever somebody looks at it or touches it
void look(ServerLevel s) {
    if (!running) return;
    workOut(s);
    if (running) lookLater(s);
}

void workOut(ServerLevel s) {
    HoldView hold = ask(s);
    long ticks = hold.elapsed(workedOut);
    workedOut = hold.time();
    if (advance(ticks)) stop(s);                     // done
    setChanged();
}

// when the process ends, and when the block is removed
void stop(ServerLevel s) {
    running = false;
    HeddleApi.chunkHolds().release(VATS, s, worldPosition);
}

HoldView ask(ServerLevel s) {
    return HeddleApi.chunkHolds().request(new HoldRequest(VATS, s, worldPosition, 1, owner));   // 1: one chunk of margin
}

void lookLater(ServerLevel s) {
    s.scheduleTick(worldPosition, getBlockState().getBlock(), 200);
}
```

- **A held place must look at itself now and then,** as the scheduled tick above does. It never unloads, so `onLoad` does not come again, and nobody is near: without it a finished place is held for good, and takes the room of one that still runs. `onLoad` asks for that tick again, since a block that was moved or placed with its data comes without one; where there is one already, the second is ignored.
- **One hold per service and block.** `request` answers at once: `HELD`, or `FROZEN` with `hold.why()`, a line for the player. Heddle tells players nothing itself; the mod that owns the place does. The chunks are kept from the end of that tick on.
- **Asking again** is always allowed. It keeps the place in line and its clock, and changes only the margin and the player.
- **The player** is whoever built or started it, and the hold counts under their cap. Leave it empty when nobody is known: then only the server's cap applies.
- **`release` when the block goes,** not when its chunk unloads (`setRemoved` runs for both).
- Every call is for the server's thread and is refused on another. An unregistered service throws.

## Who has room

Holds stand in one line for the whole server, in the order of their first request. Going down the line, a place is held unless its player already has `per_player` held ones before it, or the server has `per_server`. One that is frozen takes no room, so a place behind it that belongs to somebody else may still be held.

A frozen place keeps its turn: it is held as soon as one before it that filled its cap is released. A new place never pushes out an older one. Lowering a cap freezes the latest ones, in the same tick.

`config/heddle-server.toml`, `[chunk_holds]`, read again when the file changes:

| Setting | Default | Range | Meaning |
|---|---|---|---|
| `per_player` | 8 | 0 to 256 | places that may count for one player |
| `per_server` | 32 | 0 to 256 | places on the whole server, those with no known player included |
| `max_margin` | 1 | 0 to 4 | the most chunks kept on every side of a place, whatever its mod asks for |

A place with a margin of 1 has 9 ticking chunks and keeps 49 loaded, since the game loads two more rings around a ticking chunk. All 32 places, far apart, are 288 ticking and 1,568 loaded chunks.

## Time

Each hold has a clock of its own, `hold.time()`. It runs with the game time and stands still while the place does:

| The place is | The game ticks its chunk | The game does not |
|---|---|---|
| held | runs | runs |
| frozen | runs | stands still |

The game ticks a frozen place while somebody is near, or while it stands in the margin of a held one or right beside it.

**Keep the clock's reading when you work the time out, and pass it to `hold.elapsed(workedOut)` the next time.** Never subtract game times: a place whose turn comes while it is unloaded finds itself held when it loads, and the plain difference would give it all the time it was frozen.

- **Nothing is lost by missing a moment.** The place may be frozen, thawed, unloaded or restarted in between, without having worked anything out or been told; the clock has counted it.
- **A new hold counts nothing from before it was made.** A place that let its hold go, or lost it, gets no time for the gap.
- The clock is saved with the hold. It is set at the end of each tick, so it can be a tick behind. A held place's clock stands still while its dimension is not there.

## What is told

`HoldListener` hears, at the end of a tick, of every hold of its service that changed on its own, and never of the one a `request` or `release` was about, nor of a change that was undone in the same tick:

| Method | When |
|---|---|
| `thawed` | room was found; its chunks load from now on if they are not loaded |
| `frozen` | it lost its room to one before it: the caps were changed, or that one was given to another player |
| `dropped` | it is forgotten (below) |

It is there for telling whoever is near; the time needs no attention. A listener may ask for and release holds. It must not load the place's chunk, which may be unloaded: read it with `getChunkNow`. One that throws is logged, and the others are still told.

## What a held place gets

- **Ticks as if somebody were near:** random ticks, scheduled ticks, block entities and entities, also in a dimension with no player in it. Mobs do not spawn naturally there.
- **No new land for a margin.** A margin chunk is kept only where it and the two rings around it exist already. It joins within about 10 seconds of somebody exploring there. The place's own chunk is kept if it exists; should the rings around that one be missing, which they hardly are where a player built, the game makes them.
- **No long pauses.** Heddle asks for at most one chunk a tick that is not loaded yet, each level's places before their margins. The game loads the rings around it on its own threads.

## Restarts

The line is saved with the world (`data/heddle_holds.dat`), frozen ones as frozen, and the held places load by themselves after a start. Each hold must then be asked for again, as `onLoad` does above. One is **dropped** when:

- its chunk has been loaded for 200 ticks, in a level whose blocks tick, and nothing asked for it: the block is gone, or no longer needs it;
- its chunk is not in the world any more;
- its service is not registered, or its dimension is gone (logged; nobody is left to tell).

An entry that cannot be read is left out with a log line. A file written by a newer Heddle is neither read nor written over.

NeoForge saves the chunk tickets as well. Heddle throws those away at each start and makes them again from its own line, so the two never disagree.

## Looking at it

`/heddle holds` lists the first 40 holds in line order, with their state, margin, player and time in that state, and says how many chunks are ticking for all of them; it returns how many are held ([commands](commands.md)). The server rows are in [testing](testing.md), section 3.
