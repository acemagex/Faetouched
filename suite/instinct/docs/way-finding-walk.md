---
title: "Instinct: Going by Its Own Way-finding"
summary: "How a creature whose body file has a way goes: from the first look to a goal that moves, the settings that make it quicker, and what a chase costs."
kind: reference
status: active
updated: 2026-12-28
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Journey.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Joins.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Mends.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/tool/Chase.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Settings.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Walks.java
depends_on:
  - suite/instinct/docs/way-finding.md
  - suite/instinct/docs/way-finding-moves.md
  - suite/instinct/docs/in-the-game.md
---

# Going by Its Own Way-finding

A creature whose body file has a `way` ([data formats](data-formats.md#the-body)) does its `go_to` by Instinct's own [way-finding](way-finding.md), and not by the game's. **Of the pack's creatures two have one:** the [Leshy](../../../knowledge/world/creatures/leshy-design.md#its-own-way-built) and its [hounds](../../../knowledge/world/creatures/hunting-together.md#the-hound). The rows' test creatures have one too. Every other creature goes as [the game page](in-the-game.md#tasks-and-aspects) says, and nothing here touches it.

`way.Journey` holds the rules below and names no game class. `world.Walks` is the task in the game: it moves the creature.

## From the look to the goal

1. **It looks:** first whether it can go straight there, then place by place. The search shares [one sum of time](way-finding-cost.md) in a tick with all others, so an answer comes in the next tick, or after some seconds in a crowd or over hard land.
2. **After 4 ticks without an answer it sets out on the best way so far:** the first steps toward the nearest place found up to then. It needs to have looked at 20 places by then, else it waits for those. Once for each look, and only by steps that it can take back: on foot, and up a ledge that it may step down again. Before a drop, which it might not get back up, it stands and waits. Less than a block is not worth the going, and after a look that found no way it waits for the answer where it is.
3. **Once the answer is there it goes over to it from where it is by then** (`way.Joins`): straight to the farthest point of it that its whole box can go straight to, else back by the way it came until it can. So a start that was wrong costs the way back, and no second look. Where neither works, it looks once more from there.
4. **Its goal moves:** once that is half a block and a tenth of what is left of the way (here and in 5 for a body with `eager` 0.5), the end of its way goes along (`way.Mends`), and it goes on as it went. The cheapest that works:
   - straight there from where it is;
   - by its way up to the first point from which a straight line leads there. These lines are at most 24 blocks long, no more than six are looked at, in every second tick at the most;
   - by its way to the end, and on by a short look from there (300 places), if at least 8 blocks are left and the goal moved less than half of that. If it comes to the end of its way before that look has an answer, it waits for it as in 2, and one that finds nothing is followed by a whole look.
5. **It looks for a whole new way** only if none of these works, if the land ahead is cut, if it has held another pace for 12 ticks, or if its goal has led it about: its way is then 4 blocks and a quarter longer than it was, both against the straight line. It goes on meanwhile, and takes another way in place of a good one only if that takes less than nine tenths of the time, so it does not go to and fro between two. **Told another pace, it goes on at that by the same way at once,** and only where that has no room for its box, or may be too steep for it, it looks anew without waiting: a tree goes from pace to pace, each of them can have a best way of its own, and it would turn round each time. Never twice within 10 ticks, but for the last steps to a goal that goes on: then after 2. **A look that goes on is never thrown away because its goal moved:** its answer is taken along like any other way.
6. **Where no way leads there** it goes to the nearest place that can be got to, if that is a block nearer than where it stands, and says `no_way`. There it stands and looks again after 1 second, then 2, 4 and at the most 8. It begins anew with 1 as soon as its goal is 3 blocks elsewhere.
7. **A way that ends at land not loaded,** or where the search came to its limit, is gone to its end, and it looks on from there.
8. **It cannot get on** (stuck, or pushed to where it does not see its way): it looks anew. The third time within 2 blocks counts as no way. One that was set elsewhere, as by `/tp`, more than 4 blocks over the ground in one tick, looks anew as well.
9. **Before something that no map knows,** such as another mod's solid creature, it is told to go and does not come on. Then no other look begins for up to 60 ticks, however its goal moves, so that it can take its step aside. That mostly gets it past; behind three such blocks with its goal close behind them, it may not.

**There** is within the distance asked and less than 2 blocks above or below; or right over or under the goal, where no way leads nearer. It stays there until the goal is a block farther off, or it has fallen away from where it stood. All these numbers are placeholders at the top of `Journey`.

## What makes it quicker

Three keys of `way` in the creature's body file. Left out, each is as the last column says; all are placeholders.

| Key | What | |
|---|---|---|
| `precision` | 1 looks for the best way there is. With less it looks first where its goal lies, and takes the first way it finds: that may be longer than it need be | 0.75 |
| `search` | so many places it looks at, at the most, before it goes to the nearest it came to. About two thousand cost a millisecond | 20000 |
| `eager` | how soon it goes after a goal that moves. 1: once that is half a block, with a whole new look every 2 ticks at the most, and as soon as its way winds by 4 blocks more than it did. 0: once that is a fifth of what is left besides, with a new look every 20 ticks, and once its way winds by half as much again and 4 blocks | 0.5 |

Two settings for the whole server stand over them, in `config/instinct-server.toml`, for a computer that is not quick enough. They count from the moment the file is saved.

| Setting | What | |
|---|---|---|
| `way_finding.milliseconds` | what all looks together may take of a tick (0.05 to 5: they get no more than [looks for crossings](way-finding-cost.md#one-sum-for-all) left of theirs). With less, answers come later, and creatures walk on meanwhile | 1.0 |
| `way_finding.precision` | the share that each creature gets of its own `precision` and `search` (0 to 1; never fewer than 1,000 places, or its own `search` if that is less) | 1.0 |

What they do, over the lands of the [long trial](way-finding.md#figures), forty of each kind. Time for a look and length of a walk, beside a body with `precision` 1; and ways found of 343:

| | Leshy | Humanoid | Hound |
|---|---|---|---|
| `precision` 1 | 1, 1, 319 | 1, 1, 245 | 1, 1, 248 |
| `precision` 0.75, as shipped | 0.66, 1.016, 321 | 0.78, 1.008, 245 | 0.76, 1.005, 248 |
| the same with the server's at 0.5 | 0.43, 1.045, 321 | 0.65, 1.028, 245 | 0.61, 1.025, 247 |
| the same with the server's at 0.25 | 0.34, 1.058, 319 | 0.53, 1.026, 242 | 0.48, 1.021, 244 |

Where a way is there it saves far more than the sums say: on open hills a look takes an eighth to a quarter of the time, among fences a third. The rest goes on looks that find nothing, which have to see all there is.

## What a chase costs

`node tools/instinct.js chase` lets a prey run for its life over drawn lands, a minute on each of ten lands of a kind: it is a tenth slower than its hunter, turns, jumps down and goes round houses. One creature hunts it, or forty at once. The land is ready there, so what its cubes [cost to make](way-finding-cost.md#making-a-cube) comes on top. Milliseconds for each second of the chase, following included, of the thousand that a second has:

| Land | one Leshy | one humanoid | forty Leshy | forty humanoids | forty hounds |
|---|---|---|---|---|---|
| open rolling hills | 0.06 | 0.01 | 1.6 | 0.4 | 0.6 |
| steep hills | 0.09 | 0.02 | 3.1 | 0.5 | 0.9 |
| wooded hills | 0.05 | 0.01 | 1.7 | 0.4 | 0.6 |
| terraces 3 high | 0.10 | 0.12 | 5.0 | 2.1 | 2.7 |
| fences, posts and slabs | 0.13 | 0.02 | 4.0 | 0.6 | 1.2 |
| houses | 0.21 | 0.01 | 5.4 | 0.6 | 1.0 |
| overhangs and a stream | 0.19 | 0.02 | 5.3 | 0.6 | 20.4 |

- **Looking is a twentieth of it on open land and a fifth among fences,** but more than half where for a while no way leads there. The rest is following: each creature looks at its next step in every tick.
- **How far behind they are:** 3 blocks for a humanoid, 5 for a hound, 6 to 9 for a Leshy on open land, more where they have to go round.
- **Forty hounds under overhangs** use all of their millisecond in every tick: a quarter of the time no way leads to their prey, and each look for one sees all the land there is.

## What a tree sees

| Fact | |
|---|---|
| `going` | `looking` until it sets out, `under_way` on the best way so far too, `arrived`, `no_way` until a look finds one, `idle` with nowhere to go |
| `ahead` | `steep` as the body file's `steep` says; `round` where its way bends by 20 degrees or more within the blocks it knows ahead (12 without `steep`); else `open` |

**A state that is left takes its way with it.** A tree that goes from `chase` to `stuck` and back begins to look anew each time, with no wait but its own. One `go_to` on the state around both keeps the way and the waits, as the test creature's `come` does.

## How it is moved

- **It goes exactly its pace** in blocks a tick, and turns no faster than its body does, where the game's way-finding slows it at each corner. A potion of slowness or soul sand caps it, and it doesn't take that for being stuck. Nothing makes it faster than its pace.
- **Its box is the one that is laid about it,** and it takes the steps the game lets it take. One that stoops or gets up keeps its way while there is room over that; with another width or step it looks anew.
- **It jumps up a ledge** higher than its stride by itself, as the game's common creatures do, whose stride is 0.6 blocks: out of its run, with no script and no picture of its own. How high says the game (1.25 blocks for most) or [`jump`](data-formats.md#the-body) of its body file, if that is less. One whose stride is a block or more does it only if its file says so. It goes only straight up to a ledge, and where its box has room over it. After about 50 ticks at the foot of one it looks anew.
- **It leaps and climbs** where its body file and its state say so, and somebody plays that for its kind: [moves on its way](way-finding-moves.md).
- **Its way says where it faces.** A `face` in the same state turns it only while it stands.
- **At a pace of 0** it stands, and looks for no other way until it may go.
- **What pushes it still does:** a blow, a crowd, a current. One that lifts it off the ground, or throws it while it is in the air, has it for itself: it steers again once it has landed, and goes on from there.
- **It keeps to its `area`,** [two blocks inside the edge](way-finding.md#the-search) and [its floor](area.md#its-own-way-finding), by a longer way where the shortest leads out. To whoever stands outside, or in the last block before the edge, it comes as near as that lets it, and says `no_way` there; if they go along outside, it goes along inside. Set down outside itself, it comes in, wherever its goal is. When a command calls it, or it runs off after a call, nothing keeps it; within ten ticks of the end of that it looks for a way inside again. [The edge](area.md#what-holds-it) holds it besides, against a push.
- **While it rides,** or its task is paused, it goes nowhere, and has a new look afterwards; but for a move of its own way, after which it goes on.

## Along the bottom of deep water

Needs Instinct 0.27.0: an older one refuses the key `dives`. Sheer banks need 0.27.1. The pack's version is in [the mod catalog](../../../knowledge/generated/mod-catalog.md). Of the pack's creatures the [hounds](../../../knowledge/world/creatures/hunting-together.md#the-hound) have the key, and the rows' test creature has it too.

A creature that breathes water may go through it as the pack's hounds do: it sinks, and walks on the bottom. `dives` in its `way` says so, and how dear that is: with `4` a tick there counts four in shallow water, so it goes round a pond where the way round is not much longer, and through where it is. Its way may end down there, at whoever stands or swims in the water: under them, where they swim. **Down a sheer bank** it goes however deep the water is, up to 64 blocks: only the air above the water counts as a fall, up to its `drop`. **It comes out** at a bank that it can step up, climb, or jump up, and rises to any that is no higher than the water, though it does not jump on land. Where every bank is higher, it stays in there: on its way in it does not ask whether one leads out. To a goal outside it then goes as near as it can, and says `no_way`. **Without `dives` nothing changes:** it keeps out of water deeper than it wades. Nobody looks to its air, so only a creature that can stay under should have it. What one that dives finds out is told to others that dive, and to no one else.

## What it cannot do yet

- **No jumping over anything.** It jumps up, not over a gap or a fence: a [leap](way-finding-moves.md) is for that.
- **No swimming.** It wades as deep as its body file says, and goes round deeper water, but for one that [goes along the bottom](#along-the-bottom-of-deep-water); its search counts water in whole blocks. One that was pushed into deeper water comes out on foot: it sinks slowly, as every creature with a mind does, and goes as if it stood on the bottom already, up to 64 blocks under it. A tick there counts ten, so it mostly takes the nearest shore, and then goes round. No way ends in deep water: where none leads to its goal it goes to the nearest dry land, and from there as near as it can. Off a shoal it does the same, also where it waded there by itself; with no dry land to come to, it stays there, and one in deep water goes to the nearest shoal. It does not go through more of it than half a breath lasts, but to the nearest shore. It gets no air, and needs a bank that it can step up, climb, or jump up: one that jumps rises there and comes up any bank no higher than the water. Beside its goal it stays, however deep it stands.
- **`wander` and `stroll`** still go by the game's, but for one that [flies](way-finding-air.md).
- **A box lower than the one it has now** is not thought of: a way that could be gone crouching is none.

## Tests

`JourneyTest` moves drawn bodies over drawn lands, with looks as slow as each test wants. On a server the rows are `way-own` (round walls, at its pace, and after a blow), `way-start` (a start that turns out wrong), `way-none` (no way there, until a bridge is laid), `way-led` (a goal that moves, with two looks at the most), `way-said` (the keys of the body file, and that a server's setting counts at once), `way-water` (a long way round a deep pool, and out of it, with no way before), `way-dives` (along the bottom to one who stands there, under one who swims, and out after them; then down and up a sheer wall), `way-jumps` (up a stair of whole blocks, and out of a pool with steep banks), `way-area` (the longer way inside its area, and out of it when called) and `way-floor` (the longer way above, where the shorter leads under its floor). `way-start` hands the search a clock of its own, so that its look takes as long on every computer.
