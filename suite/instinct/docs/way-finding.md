---
title: "Instinct: Way-finding"
summary: "How a body finds and follows a way over a map of floors, without the game: the map, the body, the search, the follower, what the game must hand over, the figures."
kind: reference
status: active
updated: 2026-12-25
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/**
  - suite/instinct/src/main/java/dev/acemagex/instinct/tool/WayTrial.java
depends_on:
  - suite/instinct/docs/engine.md
relates_to:
  - knowledge/archive/proposals/state-tree.md
  - prototypes/way-finding/README.md
---

# Way-finding

The package `way` finds a way for a body of any size over land it is handed, and takes the body along it. **No creature uses it yet:** in the game `go_to` still goes in a straight line, or by the game's own way-finding ([in the game](in-the-game.md)). It names the JDK and itself alone (`ArchitectureTest`), never reads the world, and holds nothing that two threads share, but for the cubes of a map, which are never changed once made.

## The parts

| Class | What |
|---|---|
| `Floors` | the map: for each column of blocks the things in it, so every height a body can stand on and the room above. In cubes of 16, heights in sixteenths of a block. `Cube.AIR` is an empty one, `Cube.GONE` land that is not loaded: the edge of the world |
| `Body`, `Limb` | what a body says of itself: width, paces each with the height of its box, turn, stride, steep ground, limbs, ways |
| `Way`, `Ways` | the ways of going: walk, wade, drop, let itself down, climb, leap. A new kind is one more `Way`, whose `look(Here)` offers places and their ticks |
| `Search` | looks for a way, a little at a time |
| `Route`, `Leg` | what it found: straight legs, each with its way, pace, ticks, room and the ground along it; or why there is none |
| `Follower` | takes the body along a route, a tick at a time |
| `Line` | a straight way over land it is told of: what the game uses today |

## The search

- **Eight ways about, from place to place, priced in ticks.** A place is a point where the body's box covers whole columns, on one floor: floors over each other are different places.
- **Leaps are dear to look for.** They are looked for once every other way is half as long again as the straight line, or there is none; and then only toward what cuts walking short. `Body.Maker.always` looks for them everywhere.
- **A leap needs a run-up** clear behind it, but for one from where the route begins, and clear air along its arc.
- **A turn costs** a quarter of the ticks it takes on the spot (`turns`), so of two ways as long it takes the one with fewer corners.
- **`work(places)` does so much and no more,** and goes on in the next call with the same result. What counts is columns read, 32 to a place, whatever they were read for. `route()` meanwhile gives the first steps towards the nearest place so far.
- **A cube that is missing** stops it (`Now.WANTS`): give the map that cube, or `GONE`, and call again.
- **Pulled straight:** from each corner it takes the farthest place that the whole box can go straight to, no slower than the way it came by. The land is looked at wherever an edge of the box comes to another block, so no corner is cut unseen. Footing, and things that fill only a part of their block, are looked at every eighth of a block.
- **Footing:** each limb must find ground within its reach, at each place and all along a straight leg.

| No way, because | |
|---|---|
| `ADRIFT` | it stands nowhere itself: in the air, or in something |
| `TOO_HIGH` | the nearest place is right under or over the goal |
| `WALLED_IN` | every way out ends at something it cannot pass |
| `TOO_FAR` | it looked at all the places it may, or came to the end of its map |
| `NOT_LOADED` | it came to land that is not loaded |
| `CHANGED` | the land changed while it was looked for: ask again |

Such a route still has legs, to the nearest place that can be got to.

## The follower

Each tick it is told where the body is and where it looks, and says `GOES` (turn to `yaw()`, go `pace()` along `course()`, in the box of `pose()`), `CROSSES` (play `crossing()` as one move, then call `crossed()`), `THERE`, or `ASKS` for another route, with `why()`.

- **It aims four blocks ahead,** and leaves a corner early only where the whole box can go straight on.
- **It never goes faster than its turning circle allows,** nor so fast that it strays more than a quarter of a block from its line. More than 60 degrees off, it turns where it stands.
- **Every next step is looked at before it is taken,** so it goes off no edge while it turns.
- **It looks 12 blocks ahead twice a second.** Where the land is cut, `cut()` says so at once, and it goes on as far as the route leads. Before a move it looks once more whether it can stand where that ends.
- **Stuck:** a second in which it came less than a quarter of the way it was told to. It tries a step aside, then says `STUCK`.
- **`LOST`:** pushed off its route, to where it cannot go straight back.

## What the game must hand over

Nothing here is done yet.

| What | How |
|---|---|
| The land | a `Cube` for each 16 blocks asked for, made from the blocks' real shapes: what is solid, what harms this body, water; the part of its block that a thin thing fills. `GONE` for a chunk that is not loaded, which must never be loaded for it |
| Changes | another cube in place of the old one when a block changes, or a map that is thrown away after a few seconds |
| Its share of a tick | `work(places)` with what is left of one budget for all creatures |
| The body | a `Body` from the body file, whose keys for it are still to be written (`paces` and `boxes` are there) |
| The moves | the real ticks of a leap or a climb, and what plays one: from where the follower says `CROSSES`, until it is told `crossed()` |
| The movement | the body moved along `course()` at `pace()` while it looks along `yaw()`, its box as `pose()` says, and where it came to told back the next tick |
| When to ask again | on `ASKS` and `cut()`, with a longer wait after each failure, and a new route taken only if it is clearly better |

## Not built

- **The run-up itself:** a leap is offered only where there is room for one, but the follower stands and turns to it.
- **A long body's tail** at a corner. Its length makes it turn wider and no more.
- **Steep ground in the search:** its lower pace counts when the way is pulled straight and followed, not when it is chosen.
- **Pushing through leaves, felling, swimming, flying, walls.**
- **A map kept for a guardian's area, and a judgement of a place.**

## Figures

`node tools/instinct.js way` prints them: over a hundred lands of each kind, and over a piece of the pack's own land.

The rules are held by `FloorsTest`, `SearchTest`, `FollowerTest` and `WayAgreementTest`. The last one compares it with two others that share no code with it: the trial in JavaScript, on forty of its lands, and a flood over the drawn blocks in caves and under overhangs.
