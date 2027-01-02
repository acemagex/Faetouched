---
title: "Instinct: What Way-finding Costs"
summary: "Way-finding on a real server: the land that is kept, what a look in vain leaves behind, the one sum of time for all, and the figures for a search and forty."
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

[Way-finding](way-finding.md) on the game's own blocks, on a server with Heddle and Instinct alone. It is used by a creature [whose body file asks for it](way-finding-walk.md), of the pack's the Leshy, by the test rows and by `/instinct test way-cost`. The figures are of 2026-12-26, for bodies with `precision` as shipped: those for a cube from two runs with nothing else running on the computer, all others from two later ones, beside which other work ran.

## What it says

- **One creature alone has its answer after a tick or two** where a way is there. Over 70 blocks that is 10 ticks at the most for a humanoid or a hound, and 4 on average for the Leshy.
- **The long waits are searches that find nothing.** They take 3 to 12 times as long as those that find a way, and the Leshy's over 20 blocks forty times.
- **Only the first has to:** what a look in vain has learnt [is kept](#what-a-look-in-vain-leaves-behind) for whoever is like it and only walks, wades and steps off. The figures here are from before that.
- **Forty that ask at once** share the same millisecond of a tick and have their answers within 65 ticks.
- **For a humanoid or a hound the land costs about as much as the search:** the making of cubes is a third to three fifths of both where a way is there. Over 70 blocks it is a fifth for the Leshy.
- **So the cubes are kept:** over land whose cubes are there already a look takes a fifth less time for the Leshy, and half for the others.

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

It begins with an empty map, and nobody else asks. Milliseconds in all, and the ticks they take with [1 ms of a tick](#one-sum-for-all): the mean, and in brackets the longest.

| Body, blocks to go | with a way: search | cubes | ticks | with none: search | cubes | ticks |
|---|---|---|---|---|---|---|
| Leshy, 20 | 0.23 (3.0) | 0.22 | 1 (4) | 9.79 (44.4) | 1.11 | 11 (47) |
| Leshy, 40 | 1.34 (28.0) | 0.38 | 2 (30) | 14.22 (44.3) | 2.03 | 16 (48) |
| Leshy, 70 | 3.15 (34.7) | 0.76 | 4 (38) | 26.87 (91.4) | 2.41 | 29 (96) |
| Humanoid, 20 | 0.19 (3.8) | 0.22 | 1 (6) | 0.53 (6.9) | 0.30 | 1 (9) |
| Humanoid, 40 | 0.21 (1.8) | 0.30 | 1 (3) | 1.68 (6.5) | 0.59 | 3 (9) |
| Humanoid, 70 | 0.89 (6.1) | 0.68 | 2 (10) | 3.96 (12.4) | 1.36 | 6 (17) |
| Hound, 20 | 0.30 (6.2) | 0.23 | 1 (8) | 3.06 (12.4) | 0.97 | 5 (16) |
| Hound, 40 | 1.07 (12.6) | 0.45 | 2 (16) | 3.86 (11.7) | 0.98 | 5 (14) |
| Hound, 70 | 0.47 (5.1) | 0.45 | 1 (7) | 5.52 (14.3) | 1.41 | 7 (18) |

- **By land** the Leshy's search over 70 blocks takes about 1 ms on open ground, hills and by a river, 2 in a dark forest, 6 in a village and 10 in bamboo.
- **The longest for a common creature** was a hound's in a village: 11,000 places and 12.6 ms for a goal 40 blocks away.
- **The longest tick** of nine in ten groups of searches is 1.04 to 1.07 ms with 1 ms given. A dozen ticks took over 1.3, up to 8.3 ms, mostly those in which Java cleared its memory.
- **A search holds** 19 KB to 1 MB while it runs, and its cubes up to 350 KB.

## The land that is kept

`Land` keeps each cube that was made for somebody and hands it to every creature of that level.

- **Changes are looked for, not listened for:** a door, flowing lava or another mod's write tells nobody who could pass it on. The blocks of a kept cube are folded into one number (`Print`), in less than 1 µs on average, and the cube is made anew if the number is another. That is done when a cube is used and ten ticks have passed since the last time, so land where nobody goes costs nothing.
- **A change is in a creature's own map within twenty ticks:** ten for the kept cube, ten until the map has taken all its cubes anew. For forty creatures with 8 to 28 cubes each that takes 0.02 ms of a tick for all together, 0.15 ms at the most.
- **It loads no chunk,** and what nobody used for a minute is thrown away. For forty creatures it holds up to 170 cubes, 0.4 MB.
- **What harms one harms all:** lava is closed to a creature that no fire hurts, too.
- **A shape that hangs on a block entity alone,** as an opening shulker box's, is read anew only once some block of its cube changes.

## What a look in vain leaves behind

A look that finds nothing because it saw every place that its body can come to has learnt all there is to learn there. `Reaches` keeps those places for each level, and `Scout` tells them to whoever looks next.

- **Who is told:** a body that stands on one of the places and is like the first in width, height, step, depths, limbs and area. Its pace, its turn and its goal may be others. So may its map, unless it goes on where the first one's was cut off.
- **What it does with that:** it looks through the places for one that is near enough to its goal, which reads no land. If there is none it goes to the nearest. If there is one, it looks for its way as ever, and waits for nobody once it has come to where the first began: one in a pit of that land may not get up there.
- **With limbs it is not quite exact:** whether a foot finds hold hangs on the side it came from, and that on the goal. Of 851 looks over made-up land that were told, one stopped a block short of a goal it could have reached, and 16 came up to a block less near. So this is forgotten 200 ticks after it was learnt, however much it is of use. Of 3,143 without limbs none came less near.
- **It is forgotten** within twenty ticks once a cube that was read for it is another, so a bridge or an open door counts at once; after a minute in which nobody asked; and where eight newer ones are there.
- **Of a pack that asks at once one looks:** from 100 places on (a placeholder) a look lets its turns pass while an earlier one like it is at work on the same land, for a goal within 8 blocks of its own (a placeholder). It goes on as soon as anything new was learnt, and waits for none that was stopped or has had no turn for four ticks. Whoever is far from every player waits for none.
- **Not kept:** a look that broke off at its limit of places, one over land that changed meanwhile, one that began outside its area (it is told nothing either: it may go where one inside may not), and those of a body that does more than walk, wade and step off. A leap is looked for toward the goal alone, and how far a climb looks over the end of a map nobody knows but the climb. **The Leshy is one of those,** since its `way` has a leap and a climb: each of its searches in vain sees all the land there is.

Forty hunt one player over made-up land for a minute (`node tools/instinct.js chase`), their bodies without leaps and climbs, before that and with it. What it changed most:

| Hunters, land | places looked at in a second | ms of looking in a second |
|---|---|---|
| hounds, overhangs and a stream | 28,600, now 700 | 20.1, now 1.3 |
| Leshys, houses | 3,990, now 600 | 4.2, now 1.2 |
| hounds, terraces | 3,740, now 480 | 2.3, now 0.5 |
| humanoids, terraces | 3,650, now 360 | 2.3, now 0.4 |
| Leshys, terraces | 3,390, now 600 | 3.7, now 1.0 |
| Leshys, overhangs and a stream | 2,050, now 1,410 | 3.4, now 2.0 |

Where nearly every look finds its way nothing changes.

## One sum for all

All who look for a way stand in one line (`Budget`). Each has a turn of 0.03 ms, a boss a longer one, until 1 ms of the tick is spent (`way_finding.milliseconds`, [a setting of the server](way-finding-walk.md#what-makes-it-quicker)), and the next tick goes on where the line was left.

- **What looks for a crossing comes first.** Its 5 ms of a tick stay as they are; way-finding gets no more than they left, but always one short turn.
- **Far from every player** (64 blocks) a creature waits until the others are done, and then has one turn in ten ticks, ten times as long.
- **`/instinct cost`** says what of the tick it took.

Forty humanoids, 40 blocks to go, ask in the same tick, each for itself alone, as before 0.17.0. The least and the most of eight kinds of land:

| Land | the last has its answer after | longest tick |
|---|---|---|
| nobody asked for it yet | 4 to 65 ticks | 3.1 ms |
| kept from before | 2 to 62 ticks | 1.1 ms |

All their looks together are up to 65 ms of work, which is what one tick would take with no limit. A small sum for each creature is worse at both ends: with 0.03 ms each (measured with 0.11.1) the last waited up to 251 ticks, and one tick took 1.7 ms.

## Single slow moments

A single step, a cube or a bit of a search, should take a small part of a millisecond. Those that took more than half of one:

| | while Java cleared its memory | at other times |
|---|---|---|
| two runs with nothing beside them | 24, up to 7.7 ms | 11, up to 2.3 ms |
| the two later ones, beside other work | 15, up to 9.4 ms | 145, up to 36 ms |

Clearing the memory stops whatever runs just then. The cause of the others is unknown. That they are so many more beside other work points to the processor being given to other programs.

## Going the ways

Every way found is then gone by a creature of the game, with the game's own collisions. In both runs 416 of 416 came there, and one of them looked once more on its way. Nobody touches anything that harms, and nobody is inside a block at any tick.

- **In seven earlier runs one or two did not,** both in the lush cave. A hound finds that lava has flowed over its way between the search and its turn to set out, so a new search rightly finds none (the line `no way now` names the blocks that changed). A humanoid, once, was walled in where it was to begin. Its land was not compared, so the cause is unproven.
- **They run against something** in 1 tick of 150, two thirds of that in the lush cave, and nearly all of it in the air: on a stair down under a low roof the head meets the roof's edge until the body has fallen far enough, about four ticks a stair. The search takes a step down to be done at once.

## Measured, and left out

Figures of 2026-12-26, from the forty hunters above. All their looks together now take 0.02 to 2 ms of each second, which is 0.2 % of the server's time at the most. Following their ways takes 0.5 to 3.5 ms, about 4 µs a tick for a Leshy, nearly four fifths of it for laying the box along a line.

- **Another processor core:** it could take those 2 ms off the server, and answer a first look in vain sooner: over 69 blocks it is up to 10 ms of work, so about 10 ticks for one that is alone in the line. But the cubes are made on the server's thread, and over land that nobody has asked for yet such a look stops for up to 72 of them. Worth another look once creatures of the pack go by it and `/instinct cost` shows them.
- **One map of arrows for a pack:** a look that finds a way sees 5 to 70 places. A map laid out from the prey must see all the land as far as the farthest hunter, some 2,800 places for 30 blocks, and again each time the prey has moved on.
- **What a body can do at a place, kept with the cube:** one table for each size of body, made anew with each change, to save a part of those 2 ms.
- **A weight that follows how rough the land has proved,** as MineColonies does it: tried over a hundred lands of each kind, up to one and a half times and twice as shipped. Only Leshys on terraces gained: 2.1 and 1.5 ms a search for 5.0, over ways that take 7 and 14 % longer. Among the forty hunters nobody did.

## What it does not say

- **Other mods' blocks** were not there. The pack's own land is a piece of it drawn in stone, water, magma, bamboo and leaves.
- **Caves are thinly measured:** the Leshy fits into hardly any, and the dripstone cave gave 12 ways.
- **In play** the same work shares the processor and its caches with the game.

## Measuring again

**Did a change make the search slower?** Load the old and the new classes into one Java process, each set in a class loader of its own, and time every search in both right after each other, with the old set a third time as the control. 3 % is well above what the control differs by then (under 1 %), and drowns in two separate runs.

- **Lines for one kind of body stand behind one question** (`swimmer`, `dives`). What one that swims needs cost everybody else 3 % on dry land, over the very same places: a few lines each in `Floors.column`, `Sweep.over`, `Here.at` and `Search.offer`, which run for every column or step. None of the four was it alone; with all four behind such a question the search is as fast as before.

**On a server:** `node tools/headless-test.js run --bare` with Heddle's and Instinct's jar, `--jvm-prop instinct.test=true` and `--commands suite/instinct/testing/way-cost.json`, inside a turn that has the computer to itself (`headless-test.js whole`). It takes a minute. Each figure is a line `[instinct-way]` in the log. The pack's own land is read from `local/way-land/land.txt` in the server's folder (`prototypes/way-finding/real-land/`, handed in with `--overlay`), and left out without it.

Five rows hold the rules: `way-blocks` what twenty kinds of block are to a body, `way-kept` that a change is seen and nothing is made twice, `way-edge` that no land is loaded, `way-crowd` that forty stay within their sum, use what a setting gives them, and have their answers, `way-known` that a look in vain spares the others the same until the land is another.
