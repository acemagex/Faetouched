---
title: "Heddle Clocks & Curves"
summary: "TimeClock and TimeCurve: the game clock and the day clock, and values both sides work out from one of them without stepping."
kind: spec
status: active
updated: 2026-12-22
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/TimeClock.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/TimeCurve.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/CurveShape.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/clock/**
depends_on:
  - suite/heddle/docs/architecture.md
---

# Clocks and Curves

Since 0.23.0, and provisional until the first user ships: a method may still change with that mod. Java only; scripts have no part in it.

A cooling ingot, a drying hide: a value that changes by itself. Nothing has to tick for it. A mod keeps a **curve**, and whoever wants the value, server or client, works it out from a **clock** at that moment.

## Which clock

| `TimeClock` | Reads | Runs | For |
|---|---|---|---|
| `GAME` | `getGameTime()` | one a tick, on the server always forwards | how long something really took: cooling, burning, a timed window |
| `DAY` | `getDayTime()` | as the sky does | what takes days: drying, seasoning, bleaching |

Both read the same in every dimension, and both stand still while the server is stopped, paused or frozen (`/tick freeze`). The day clock may do anything between two ticks: a mod can run it at any speed and race it while everybody sleeps, it stands still without the daylight cycle, and a command or a mod can set it **back**. `TimeClock.elapsed(then, now)` is never less than 0 for that reason; use it instead of a plain difference.

**A client keeps its own copy of both.** It counts on by itself and is corrected once a second, backwards too: a few ticks as a rule, more when the server runs slowly. A drawn value can jump a little at a correction. A command that sets the day tells no client until the next correction. So a mod that settles a curve and finds the day behind it (`now < curve.at()`) calls `server.forceTimeSynchronization()` before it sends the curve; otherwise a client draws it far ahead for up to a second.

## A curve

```java
// iron out of the fire: 1,200 degrees now, towards the room's 20; about two thirds of the way in 600 ticks
TimeCurve heat = TimeCurve.from(TimeClock.GAME, level.getGameTime(), new CurveShape.Approach(1200, 20, 600));

double now = heat.value(level.getGameTime());                       // on either side, at any time
double drawn = heat.value(level.getGameTime(), partialTick);         // smooth between two ticks: never add the two yourself

// back into the fire: a new curve from where it stands
heat = TimeCurve.from(TimeClock.GAME, level.getGameTime(), new CurveShape.Approach(heat.value(level.getGameTime()), 1300, 200));
```

It is a plain value. **The mod that owns it saves and sends it:** `TimeCurve.CODEC` in a block entity or an item's component, `TimeCurve.STREAM_CODEC` in a payload. Heddle sends nothing. Send it when it changes, not when its value does: a client that has the curve works out the same number, to the last bit, for the same clock reading.

**A saved curve keeps the numbers it was made with.** Where they come from a data file (how fast a metal cools), a `/reload` would not reach the pieces that already exist. Save the last value and its tick instead, and build the curve from the file each time it is needed.

| `CurveShape` | Runs |
|---|---|
| `Approach(from, to, slow)` | fast at first, then ever slower, towards `to`, which it never quite reaches |
| `Points(points)` | through 1 to 64 `Point(after, value, ease)`, in order of time; level before the first and after the last. `ease` (`Ease`, `LINEAR` if left out) is how it comes to that point from the one before |

A shape that means nothing (a `slow` of 0, points out of order, a value that is no number, two values too far apart to subtract) is refused when it is made, and when it is read from a save as a `DataResult` error, never an exception.

## On the day clock

- **What was not settled is lost when the day is set back.** `curve = curve.settled(level.getDayTime())` changes no value, but puts what has passed behind the curve, where nothing takes it away. A hide last settled a day ago loses that day to a `/time set day`; one settled a minute ago loses a minute. Settle as often as that matters: whenever the thing is touched, and now and then in between.
- **After the day was set back, a curve stands still** until it is settled again, or until the day has caught up with its `at`. That is the other reason to settle now and then.
- **Settle on the server only.** A client's day is corrected backwards, and each settling would count the corrected ticks again.
- **Settle in `onLoad`, not in `loadAdditional`,** where a block entity has no level yet: an exception there costs the block entity.
- **Draw it with `value(level.getDayTime())`, without a partial tick.** The day may stand still or run at any speed between two ticks. At half speed it moves every other tick, so what is drawn moves in steps.

## The stored form

<!-- schema: none: how a curve is saved, not a file a pack writes -->
```json
{ "clock": "game", "at": 5000, "done": 0, "shape": { "type": "approach", "from": 1200, "to": 20, "slow": 600 } }
```

`at` is what the clock said when the curve was last settled, and `done` (0 if left out) how many ticks of it had passed by then. The other shape is `{ "type": "points", "points": [ { "after": 0, "value": 0 }, { "after": 200, "value": 10, "ease": "out_cubic" } ] }`.

## Tested

`TimeCurveTest` (plain JUnit): both shapes, a day set back with and without settling, a day counter that starts over, sleep, half speed, an old world, the far ends of a long, both stored forms, and the same value on both sides. The server row `clocks` ([testing](testing.md), section 3) runs the two clocks on a real server with the day at half speed. Nobody has seen a curve drawn on a client yet.
