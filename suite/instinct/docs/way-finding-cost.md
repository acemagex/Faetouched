---
title: "Instinct: What Way-finding Costs"
summary: "Way-finding on a real server: the land that is kept, the one sum of time for all who look, and the figures for a cube, a search and forty at once."
kind: reference
status: active
updated: 2026-12-26
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Cubes.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Finder.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Land.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Print.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/WayCost.java
  - suite/instinct/testing/way-cost.json
depends_on:
  - suite/instinct/docs/way-finding.md
relates_to:
  - suite/instinct/docs/in-the-game.md
---

# What Way-finding Costs

[Way-finding](way-finding.md) on the game's own blocks, on a server with Heddle and Instinct alone. **No creature uses it yet:** the server can keep the land and share out the time, and only the test rows and `/instinct test way-cost` ask it for a way. The figures are of 2026-12-26: those for a cube and for one search from two runs with nothing else running on the computer, those for kept land and for forty at once from two later ones, beside which other work may have run.

## What it says

- **The search costs more than the land.** Over 70 blocks the making of cubes is a sixth of the Leshy's time, and a third of a humanoid's or a hound's. Over 20 blocks it is a third to a half.
- **Keep the cubes all the same:** over land whose cubes are there already, common creatures need a quarter to two fifths fewer ticks.
- **One sum for all creatures beats a small one for each.** Forty that ask at once share 1 ms of a tick and have their answers within 73 ticks. With 0.03 ms each, the last waited up to 251 ticks, and a tick took more: up to 1.7 ms.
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

## The land that is kept

`Land` keeps each cube that was made for somebody and hands it to every creature of that level.

- **Changes are looked for, not listened for:** a door, flowing lava or another mod's write tells nobody who could pass it on. The blocks of a kept cube are folded into one number (`Print`), in less than 1 µs on average, and the cube is made anew if the number is another. That is done when a cube is used and ten ticks have passed since the last time, so land where nobody goes costs nothing.
- **A change is in a creature's own map within twenty ticks:** ten for the kept cube, ten until the map has taken all its cubes anew. For forty creatures with 8 to 28 cubes each that takes 0.02 ms of a tick for all together, 0.15 ms at the most.
- **It loads no chunk,** and what nobody used for a minute is thrown away. For forty creatures it holds up to 170 cubes, 0.4 MB.
- **What harms one harms all:** lava is closed to a creature that no fire hurts, too.
- **A shape that hangs on a block entity alone,** as an opening shulker box's, is read anew only once some block of its cube changes.

## One sum for all

All who look for a way stand in one line (`Budget`). Each has a turn of 0.03 ms, a boss a longer one, until 1 ms of the tick is spent, and the next tick goes on where the line was left.

- **What looks for a crossing comes first.** Its 5 ms of a tick stay as they are; way-finding gets no more than they left, but always one short turn.
- **Far from every player** (64 blocks) a creature waits until the others are done, and then has one turn in ten ticks, ten times as long.
- **`/instinct cost`** says what of the tick it took.

Forty humanoids, 40 blocks to go, ask in the same tick. The least and the most of eight kinds of land:

| Land | the last has its answer after | longest tick |
|---|---|---|
| nobody asked for it yet | 8 to 73 ticks | 1.4 ms |
| kept from before | 7 to 61 ticks | 1.2 ms |

With no limit one tick took 50 ms (measured with 0.11.1, as the small sums for each).

## Single slow moments

In the two runs 35 single steps, a cube or a bit of a search, took longer than half a millisecond. During 24 of them Java cleared its memory, which stops whatever runs just then: up to 7.7 ms. The other 11 took up to 2.3 ms, cause unknown. The two later runs had ten: nine while Java cleared its memory, and one tick of the forty that took 1.4 ms in place of 1.

## Going the ways

Every way found is then gone by a creature of the game, with the game's own collisions. In six runs 415 of 416 came there, in a seventh 414. Nobody touches anything that harms, and nobody is inside a block at any tick.

- **The one that never does** is a hound in the lush cave. Between the search and its turn to set out, lava flows over its way, so a new search rightly finds none (the line `no way now` names the blocks that changed).
- **The other,** once in the seven runs, is a humanoid in the same cave, walled in where it was to begin. Its land was not compared, so the cause is unproven.
- **They run against something** in 1 tick of 160, two thirds of that in the lush cave, and nearly all of it in the air: on a stair down under a low roof the head meets the roof's edge until the body has fallen far enough, about four ticks a stair. The search takes a step down to be done at once.

## What it does not say

- **Other mods' blocks** were not there. The pack's own land is a piece of it drawn in stone, water, magma, bamboo and leaves.
- **Caves are thinly measured:** the Leshy fits into hardly any, and the dripstone cave gave 12 ways.
- **In play** the same work shares the processor and its caches with the game.

## Measuring again

`node tools/headless-test.js run --bare` with Heddle's and Instinct's jar, `--jvm-prop instinct.test=true` and `--commands suite/instinct/testing/way-cost.json`, inside a turn that has the computer to itself (`headless-test.js whole`). It takes a minute. Each figure is a line `[instinct-way]` in the log. The pack's own land is read from `local/way-land/land.txt` in the server's folder (`prototypes/way-finding/real-land/`, handed in with `--overlay`), and left out without it.

Four rows hold the rules: `way-blocks` what twenty kinds of block are to a body, `way-kept` that a change is seen and nothing is made twice, `way-edge` that no land is loaded, `way-crowd` that forty stay within their sum and have their answers.
