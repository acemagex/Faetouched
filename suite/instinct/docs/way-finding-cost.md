---
title: "Instinct: What Way-finding Costs"
summary: "Way-finding measured on a real server: making a cube from the game's blocks, one search for each test body, forty at once, and what that says about the budget."
kind: reference
status: active
updated: 2026-12-26
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Cubes.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/WayCost.java
  - suite/instinct/testing/way-cost.json
depends_on:
  - suite/instinct/docs/way-finding.md
relates_to:
  - suite/instinct/docs/in-the-game.md
---

# What Way-finding Costs

[Way-finding](way-finding.md) on the game's own blocks, on a server with Heddle and Instinct alone. **No creature uses it yet:** `Cubes` makes the map and `/instinct test way-cost` measures it, and both do nothing without the test switch. The figures are of 2026-12-26, two runs taken together, with nothing else running on the computer.

## What it says

- **The search costs more than the land.** Over 70 blocks the making of cubes is a sixth of the Leshy's time, and a third of a humanoid's or a hound's. Over 20 blocks it is a third to a half.
- **Keep the cubes all the same:** over land whose cubes are there already, common creatures need a quarter to two fifths fewer ticks.
- **One budget for all creatures beats a small one for each.** With 1 ms of a tick shared by all, forty that ask at once have their answers within 47 ticks. With 0.03 ms each, the last waits up to 251 ticks, and a tick takes more: up to 1.7 ms.
- **0.03 ms is about one cube,** so the first cube it needs uses up so small a share, or overruns it.
- **The long waits are searches that find nothing.** They mostly look at two to six times as many places as those that find a way.

## Making a cube

A cube is 16 blocks each way. Air and solid rock share one ready-made cube, and take 2 to 6 µs on average to be known as such: they are seven tenths of the land about a spot. The rest, once Java has compiled the code:

| Land | mean | 99 in 100 under | size |
|---|---|---|---|
| open ground | 26 µs | 41 µs | 2.2 KB |
| village | 28 µs | 45 µs | 2.1 KB |
| dark forest | 37 µs | 110 µs | 2.4 KB |
| bamboo jungle | 30 µs | 58 µs | 2.4 KB |
| river | 24 µs | 38 µs | 2.3 KB |
| windswept hills | 29 µs | 50 µs | 2.1 KB |
| lush cave | 31 µs | 55 µs | 2.2 KB |
| dripstone cave | 29 µs | 59 µs | 2.4 KB |
| the pack's own land | 21 µs | 57 µs | 2.1 KB |

- **The largest cube** takes 10 KB, in bamboo.
- **The first ten** after the server has started take 35 to 310 µs each.
- **Blocks whose shape hangs on where they stand,** as bamboo's does, are read each time; every other state is read once and remembered.

## One search

It begins with an empty map. Milliseconds in all, and the ticks they take with 0.3 ms of a tick for the Leshy and 0.03 for the others: the mean, and in brackets the longest.

| Body, blocks to go | with a way: search | cubes | ticks | with none: search | cubes | ticks |
|---|---|---|---|---|---|---|
| Leshy, 20 | 0.49 (13.6) | 0.22 | 3 (52) | 7.99 (30.5) | 0.82 | 29 (106) |
| Leshy, 40 | 1.75 (24.9) | 0.43 | 8 (86) | 11.50 (43.5) | 1.12 | 42 (151) |
| Leshy, 70 | 4.59 (33.8) | 0.87 | 18 (118) | 25.77 (76.9) | 2.13 | 91 (264) |
| Humanoid, 20 | 0.27 (4.1) | 0.24 | 13 (157) | 0.66 (6.7) | 0.32 | 27 (230) |
| Humanoid, 40 | 0.41 (1.9) | 0.31 | 19 (79) | 1.93 (9.0) | 0.60 | 71 (317) |
| Humanoid, 70 | 1.39 (8.3) | 0.72 | 57 (293) | 3.99 (14.9) | 1.15 | 144 (514) |
| Hound, 20 | 0.38 (5.1) | 0.22 | 16 (173) | 1.77 (9.8) | 0.55 | 64 (324) |
| Hound, 40 | 1.40 (31.4) | 0.43 | 50 (873) | 2.96 (9.8) | 0.69 | 102 (308) |
| Hound, 70 | 1.13 (5.0) | 0.56 | 46 (175) | 4.79 (14.7) | 1.10 | 163 (456) |

- **Beside the drawn lands** ([figures](way-finding.md)) the Leshy's search over 70 blocks takes about 1.9 ms on open ground, hills and by a river, twice as long as on drawn hills, and 7 to 10 ms in a village, a dark forest or bamboo.
- **The longest for a common creature** was a hound's in a village: 13,000 places for a goal 40 blocks away.
- **The longest tick** is 0.49 ms with 0.3 ms given, and 0.32 ms with 0.03 given, but for two of 3.0 and 3.5 ms in which Java cleared its memory.
- **A search holds** 19 KB to 1 MB while it runs, and its cubes up to 350 KB.

## Forty at once

Forty humanoids, 40 blocks to go, begin in the same tick and share one map. The least and the most of eight kinds of land:

| Budget | the last has its answer after | longest tick |
|---|---|---|
| 0.03 ms for each | 11 to 232 ticks | 1.7 ms |
| the same, with every cube there | 10 to 251 ticks | 1.4 ms, once 4.0 |
| 1 ms for all together | 9 to 47 ticks | 1.05 ms |
| the same, with every cube there | 8 to 46 ticks | 1.04 ms, once 7.9 |
| none | 1 tick | 50 ms |

## Single slow moments

In the two runs 35 single steps, a cube or a bit of a search, took longer than half a millisecond. During 24 of them Java cleared its memory, which stops whatever runs just then: up to 7.7 ms. The other 11 took up to 2.3 ms, cause unknown.

## Going the ways

Every way found is then gone by a creature of the game, with the game's own collisions. In four runs 415 of 416 came there, in a fifth 414. Nobody touches anything that harms, and nobody is inside a block at any tick.

- **The one that never does** is a hound in the lush cave. Between the search and its turn to set out, lava flows over its way, so a new search rightly finds none (the line `no way now` names the blocks that changed).
- **The other,** once in the five runs, is a humanoid in the same cave, walled in where it was to begin. Its land was not compared, so the cause is unproven.
- **They run against something** in 1 tick of 160, two thirds of that in the lush cave, and nearly all of it in the air: on a stair down under a low roof the head meets the roof's edge until the body has fallen far enough, about four ticks a stair. The search takes a step down to be done at once.

## What it does not say

- **Other mods' blocks** were not there. The pack's own land is a piece of it drawn in stone, water, magma, bamboo and leaves.
- **Caves are thinly measured:** the Leshy fits into hardly any, and the dripstone cave gave 12 ways.
- **In play** the same work shares the processor and its caches with the game.

## Measuring again

`node tools/headless-test.js run --bare` with Heddle's and Instinct's jar, `--jvm-prop instinct.test=true` and `--commands suite/instinct/testing/way-cost.json`, inside a turn that has the computer to itself (`headless-test.js whole`). It takes a minute. Each figure is a line `[instinct-way]` in the log. The pack's own land is read from `local/way-land/land.txt` in the server's folder (`prototypes/way-finding/real-land/`, handed in with `--overlay`), and left out without it.

The row `way-blocks` holds `Cubes` to what twenty kinds of block are to a body.
