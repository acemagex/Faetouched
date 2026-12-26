---
title: "Instinct: Going by Its Own Way-finding"
summary: "How a creature whose body file has a way goes: it sets out on the best way so far, puts itself right, goes as near as it can, and what it can't do yet."
kind: reference
status: active
updated: 2026-12-26
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Journey.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Joins.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Walks.java
depends_on:
  - suite/instinct/docs/way-finding.md
  - suite/instinct/docs/in-the-game.md
---

# Going by Its Own Way-finding

A creature whose body file has a `way` ([data formats](data-formats.md#the-body)) does its `go_to` by Instinct's own [way-finding](way-finding.md), and not by the game's. **No creature of the pack has one;** the rows' test creature does. Every other creature goes as [the game page](in-the-game.md#tasks-and-aspects) says, and nothing here touches it.

`way.Journey` holds the rules below and names no game class. `world.Walks` is the task in the game: it moves the creature.

## From the look to the goal

1. **It looks.** The search shares [one sum of time](way-finding-cost.md) in a tick with all others, so an answer comes in the next tick, or after some seconds in a crowd or over hard land.
2. **After 4 ticks without an answer it sets out on the best way so far:** the first steps toward the nearest place found up to then. It needs to have looked at 20 places by then, else it waits for those. Once for each look, and only on foot: before a drop, which it might not get back up, it stands and waits. Less than a block is not worth the going, and after a look that found no way it waits for the answer where it is.
3. **Once the answer is there it goes over to it from where it is by then** (`way.Joins`): straight to the farthest point of it that its whole box can go straight to, else back by the way it came until it can. So a start that was wrong costs the way back, and no second look. Where neither works, it looks once more from there.
4. **It looks again** while it goes on as it went: when its goal has moved half a block and a tenth of what is left of the way, when the land ahead is cut, or when its pace is another. Never twice within 10 ticks, but for the last steps to a goal that goes on: then after 2.
5. **Near its goal it needs no look:** within 8 blocks it goes straight there, if its whole box can, over the land it knows already, and no slower than on open ground. So a chase does not falter at its end, and costs least there.
6. **Where no way leads there** it goes to the nearest place that can be got to, if that is a block nearer than where it stands, and says `no_way`. There it stands and looks again after 1 second, then 2, 4 and at the most 8. It begins anew with 1 as soon as its goal is 3 blocks elsewhere.
7. **A way that ends at land not loaded,** or where the search came to its limit, is gone to its end, and it looks on from there.
8. **It cannot get on** (stuck, or pushed to where it does not see its way): it looks anew. The third time within 2 blocks counts as no way.
9. **Before something that no map knows,** such as another mod's solid creature, it is told to go and does not come on. Then no other look begins for up to 60 ticks, however its goal moves, so that it can take its step aside. That mostly gets it past; behind three such blocks with its goal close behind them, it may not.

**There** is within the distance asked and less than 2 blocks above or below; or right over or under the goal, where no way leads nearer. It stays there until the goal is a block farther off, or it has fallen away from where it stood. All these numbers are placeholders at the top of `Journey`.

## What a tree sees

| Fact | |
|---|---|
| `going` | `looking` until it sets out, `under_way` on the best way so far too, `arrived`, `no_way` until a look finds one, `idle` with nowhere to go |
| `ahead` | `steep` as the body file's `steep` says; `round` where its way bends by 20 degrees or more within the blocks it knows ahead (12 without `steep`); else `open` |

**A state that is left takes its way with it.** A tree that goes from `chase` to `stuck` and back begins to look anew each time, with no wait but its own. One `go_to` on the state around both keeps the way and the waits, as the test creature's `come` does.

## How it is moved

- **It goes exactly its pace** in blocks a tick, and turns no faster than its body does, where the game's way-finding slows it at each corner. A potion of slowness or soul sand caps it, and it doesn't take that for being stuck. Nothing makes it faster than its pace.
- **Its box is the one that is laid about it,** and it takes the steps the game lets it take. When either changes it looks anew, with the body it has now.
- **Its way says where it faces.** A `face` in the same state turns it only while it stands.
- **At a pace of 0** it stands, and looks for no other way until it may go.
- **What pushes it still does:** a blow, a crowd, a current. One that lifts it off the ground, or throws it while it is in the air, has it for itself: it steers again once it has landed, and goes on from there.
- **While it rides,** or its task is paused, it goes nowhere, and has a new look afterwards.

## What it cannot do yet

- **No leaping and climbing:** a tree that allows them for a body with a `way` is refused as it loads.
- **No jumping.** A common creature's own step is 0.6 blocks, so it goes up slabs and stairs but no full block. It needs a step height of 1 for that, by its attribute or by a jump that is still to be built.
- **No swimming.** It wades as deep as its body file says, and from deeper water it finds no way.
- **`wander` and `stroll`** still go by the game's.
- **No keeping to an area.** Its ways are not asked whether they lead out: only [the edge](area.md#what-holds-it) holds it, and it would walk against that. So give no `way` to a creature with an `area` yet.
- **A box lower than the one it has now** is not thought of: a way that could be gone crouching is none.

## Tests

`JourneyTest` moves drawn bodies over drawn lands, with looks as slow as each test wants. On a server the rows are `way-own` (round walls, at its pace, and after a blow), `way-start` (a start that turns out wrong) and `way-none` (no way there, until a bridge is laid). `way-start` hands the search a clock of its own, so that its look takes as long on every computer.
