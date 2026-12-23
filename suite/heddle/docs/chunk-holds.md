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
event.chunkHolds(VATS, new HoldListener() {
    @Override public void frozen(ServerLevel level, HoldView hold) {
        vatIfLoaded(level, hold.at()).ifPresent(v -> v.workOut(hold));   // it may unload from the next tick on
    }
});

// in the block entity
@Override public void onLoad() {
    super.onLoad();
    if (!(level instanceof ServerLevel s)) return;
    loadedAt = s.getGameTime();
    if (running) workOut(ask(s));                                        // after a restart too: this confirms the saved hold
}

HoldView ask(ServerLevel s) {
    return HeddleApi.chunkHolds().request(new HoldRequest(VATS, s, worldPosition, 1, owner));   // 1: one chunk of margin
}

void workOut(HoldView hold) {
    long now = level.getGameTime();
    advance(hold.elapsed(workedOutAt, loadedAt, now));                   // never now - workedOutAt: see "Time"
    workedOutAt = now;
}

// when the process ends, and when the block is removed
HeddleApi.chunkHolds().release(VATS, serverLevel, worldPosition);
```

- **One hold per service and block.** `request` answers at once: `HELD`, or `FROZEN` with `hold.why()`, a line for the player. Heddle tells players nothing itself; the mod that owns the place does. The chunks are kept from the end of that tick on.
- **Asking again** is always allowed. It keeps the place in line and the time, and changes only the margin and the player.
- **The player** is whoever built or started it, and the hold counts under their cap. Leave it empty when nobody is known: then only the server's cap applies.
- **`release` when the block goes,** not when its chunk unloads (`setRemoved` runs for both).
- Every call is for the server's thread and is refused on another. An unregistered service throws.

## Who has room

Holds stand in one line for the whole server, in the order of their first request. Going down the line, a place is held unless its player already has `per_player` held ones before it, or the server has `per_server`. One that is frozen takes no room, so a place behind it that belongs to somebody else may still be held.

A frozen place keeps its turn: it is held as soon as one before it is released. A new place never pushes out an older one. Lowering a cap freezes the latest ones, in the same tick.

`config/heddle-server.toml`, `[chunk_holds]`, read again when the file changes:

| Setting | Default | Range | Meaning |
|---|---|---|---|
| `per_player` | 8 | 0 to 1000 | places that may count for one player |
| `per_server` | 32 | 0 to 1000 | places on the whole server, those with no known player included |
| `max_margin` | 1 | 0 to 4 | the most chunks kept on every side of a place, whatever its mod asks for |

A place with a margin of 1 has 9 ticking chunks and keeps 49 loaded, since the game loads two more rings around a ticking chunk. All 32 places, far apart, are 288 ticking and 1,568 loaded chunks.

## Time

**Held:** all of its time counts. **Frozen:** only the time its chunk is loaded counts, so a frozen place goes on while somebody is near and stops when they leave. `hold.elapsed(from, loaded, now)` is that rule. The plain difference `now - from` is wrong: a place whose turn comes while it is unloaded finds itself held when it loads, and the difference would give it all the time it was frozen.

The three times are the level's game time: when the place last worked its time out, when its chunk was loaded this time, and now. Work the time out in `frozen` too, while the chunk is still loaded; time that was held and never worked out is lost once the place unloads frozen.

## What is told

`HoldListener` hears, at the end of a tick, of every hold of its service that changed on its own, and never of the one a `request` or `release` was about:

| Method | When |
|---|---|
| `thawed` | room was found; its chunks load now if they are not loaded |
| `frozen` | it lost its room: a cap was lowered, or a hold before it was given to its player |
| `dropped` | it is forgotten (below) |

A listener may ask for and release holds. It must not load the place's chunk: read it with `getChunkNow`. One that throws is logged, and the others are still told.

## What a held place gets

- **Ticks as if somebody were near:** random ticks, scheduled ticks, block entities and entities, also in a dimension with no player in it. Mobs do not spawn naturally there.
- **No new land.** A margin chunk is kept only where it and the two rings around it exist already, so nothing is generated for a margin. It joins within about 10 seconds of somebody exploring there. The place's own chunk is kept if it exists.
- **No long pauses.** At most one chunk a tick is read from disk for all holds together, the places' own chunks first.

## Restarts

The line is saved with the world (`data/heddle_holds.dat`), frozen ones as frozen, and the held places load by themselves after a start. Each hold must then be asked for again, as `onLoad` does above. One is **dropped** when:

- its chunk has been loaded for 200 ticks and nothing asked for it: the block is gone, or no longer needs it;
- its chunk is not in the world any more;
- its service is not registered, or its dimension is gone (logged; nobody is left to tell).

An entry that cannot be read is left out with a log line. A file written by a newer Heddle is neither read nor written over.

NeoForge saves the chunk tickets as well. Heddle throws those away at each start and makes them again from its own line, so the two never disagree.

## Looking at it

`/heddle holds` lists every hold in line order, with its state, margin, player and time in that state, and how many chunks are kept; it returns how many are held ([commands](commands.md)). The server rows are in [testing](testing.md), section 3.
