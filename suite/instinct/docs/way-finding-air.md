---
title: "Instinct: Flying"
summary: "How a creature whose body file says fly goes through the air: its numbers, its height and pace, the search through free space, its area, what it can't do yet."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Air.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/AirRoute.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/AirSearch.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Soar.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Aloft.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Soars.java
  - suite/instinct/testing/fly-cost.json
depends_on:
  - suite/instinct/docs/way-finding.md
relates_to:
  - suite/instinct/docs/data-formats.md
  - suite/instinct/docs/not-built.md
---

# Flying

Since 0.33.0 a creature flies whose [body file](data-formats.md) has a `fly` in its `way`. `go_to`, `wander` and `stroll` then go through the air. It moves itself: none of the game's flying or walking navigation has a part in it. In the pack the [Sheerie](../../../knowledge/world/creatures/sheerie.md) flies by it.

## What the body file says

`"way": { "fly": {} }` is enough. **Every number is a placeholder** until a creature is tuned by it.

| In `fly` | What | Left out |
|---|---|---|
| `over` | blocks over ground or water at which it is where it goes to | 2 |
| `up`, `down` | blocks a tick that it rises and sinks at the most | 0.1 each |
| `gather` | how much faster it gets in a tick, in blocks a tick; it slows down as much before it stops, and for a corner | 0.02 |
| `search` | places it looks at before it is content with the nearest, 100 to 100000 | 4000 |

Beside `fly` only `turn` (degrees a tick; left out, 8 divided by its width, from 3 to 30) and `precision` (0.75, of which [the server](way-finding-walk.md#what-makes-it-quicker) leaves it a share) may stand. What is for walking, such as `drop` or `leap`, is refused there. Its paces are blocks a tick over the ground, and it goes at the one its state holds: with none, at its fastest; at 0 it stays where it is. On a steep line the slower of its two paces holds it back, so it keeps to the line.

## Its weight

- **It has none as long as its tree runs,** also where no task takes it anywhere: then it comes to rest where it is. It takes no harm from sinking to the ground.
- **It has it again** when the tree is put away, stands still after faults or is reloaded without `fly`, and when the creature dies. It then falls as any other.
- **Nothing of that is saved.** The weight is taken by a modifier on the game's gravity that lasts only while the server runs, so no creature is left hanging in the air by an unloading, a crash or a game without Instinct.
- **A push** moves it as it moves any creature. Up and down it is soon spent; pushed by more than 0.2 blocks a tick it does not steer until that has worn off.

## How it finds its way

It reads the same [cubes of land](way-finding.md#the-parts) as one that walks, and its looks stand in the same line for [the one sum of time](way-finding-cost.md#one-sum-for-all). Ground, water and what harms are all walls to it.

1. **The goal is raised** to `over` blocks above the ground or water under it, as far as there is room. One that is in the air already stays where it is. A spot that it wanders to is lowered to that too, from up to 32 blocks, and lies up to twice as high.
2. **Straight,** if its whole box is free all along the line and that is no longer than 64 blocks. The box is held against each thing beside the line, so nothing thin is passed over.
3. **Else from place to place:** whole blocks, eight sides and up and down, priced by the ticks they take. After 100 places it tries whether it can go up, across and down again, to 32 blocks over both ends. From each corner it then goes straight to the farthest place that it can.
4. **Where no way leads there** it goes to the nearest place that it found, if that is a block nearer, and says `no_way` there. It looks again after 20 ticks, then after twice as long each time, up to 320, or once its goal is 4 blocks elsewhere.

- **`within` counts from the raised goal,** up and down too, and only where nothing lies between: behind a wall it is not there yet.
- **Land that is not loaded is the end,** and it loads none.
- **Its [area](area.md):** no place or line of its way lies outside. To a goal beyond the edge it goes as near as a block from it, and says `no_way`. One that is outside comes in by a way that leads toward home.
- **In water, or in what harms it,** it first goes the short way out: straight up to 16 blocks, or up to 2 aside.
- **On its way** it looks 6 blocks ahead in every tick, and keeps clear of edges as the game moves it: up or down first, then along each side. Where the land has changed, or something has pushed it off its line to where it cannot go on, it looks anew. For a goal that moves it looks every 10 ticks at the most, and goes on by the old way meanwhile.
- **`going` answers as for one that walks:** `looking`, `under_way`, `arrived`, `no_way`, `idle`. `ahead` is `round` within 8 blocks of a corner (or as `steep` has it), else `open`.

## What it cannot do yet

- **Its height counts only where it goes to.** On the way there it goes as low as its box fits.
- **A place is whole blocks high,** so through a gap one block high whose floor is a slab it finds no way, unless a straight line leads there.
- **It does not see other creatures,** nor keep apart from others that fly.
- **What slows a creature** (a potion, cobwebs) does not change the pace that it means to go at.
- **It can't be a guardian:** [why](not-built.md).
- **[The debug view](debug-view.md) shows neither its way nor its search.**

## What it costs

Every look is paid out of the one sum, the straight line too, and gets no more than its turn. What it does each tick beside that is to look along the next 6 blocks and to steer. One creature, on a bare server with 20 of a kind, over 200 ticks:

| | Stays where it is | Goes to and fro over a wall 3 high, looks included | Looks alone |
|---|---|---|---|
| flies | 5.7 µs a tick | 18.6 µs a tick | 2.9 µs a tick |
| walks by [its own way](way-finding-walk.md) | 3.9 µs a tick | 28.3 µs a tick | 6.2 µs a tick |

A place takes about 0.8 µs, measured on drawn land:

| What stands between | Places | Milliseconds |
|---|---|---|
| nothing | 0 | - |
| a wall, 4 or 16 blocks over both ends | 100 | 0.1 |
| what harms, with its end 9 blocks aside | 600 | 0.5 |
| a wall with one hole, 6 aside and 4 up | 1,100 | 1.0 |
| what harms, with its end 19 blocks aside | 4,600 | 4.0 |
| a wall with one hole, 17 aside and 12 up | 16,000 | 12 |

So the 4000 places it has reach some 18 blocks aside, and one that must find small holes far off needs more. `fly-cost.json` measures the first table again.

`AirTest` holds the rules on drawn land, and the rows `way-flies` and `way-flies-area` on a server.
