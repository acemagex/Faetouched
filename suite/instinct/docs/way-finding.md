---
title: "Instinct: Way-finding"
summary: "How a body finds and follows a way over a map of floors, without the game: the map, the body, the search, the follower, what the game must hand over, the figures."
kind: reference
status: active
updated: 2026-12-29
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

The package `way` finds a way for a body of any size over land it is handed, and takes the body along it. **One uses it whose body file asks for it,** of the pack's creatures the Leshy and its hounds ([going by it](way-finding-walk.md)); every other goes in a straight line, or by the game's own way-finding ([in the game](in-the-game.md)). It names the JDK and itself alone (`ArchitectureTest`), never reads the world, and holds nothing that two threads share, but for the cubes of a map, which are never changed once made.

## The parts

| Class | What |
|---|---|
| `Floors` | the map: for each column of blocks the things in it, so every height a body can stand on and the room above. In cubes of 16, heights in sixteenths of a block. `Cube.AIR` is an empty one, `Cube.GONE` land that is not loaded: the edge of the world |
| `Body`, `Limb` | what a body says of itself: width, paces each with the height of its box, turn, stride, steep ground, limbs, ways |
| `Way`, `Ways` | the ways of going: walk, wade, drop, jump, let itself down, climb, leap. A new kind is one more `Way`, whose `look(Here)` offers places and their ticks |
| `Search` | looks for a way, a little at a time |
| `Route`, `Leg` | what it found: straight legs, each with its way, pace, ticks, room and the ground along it; or why there is none |
| `Follower` | takes the body along a route, a tick at a time |
| `Journey`, `Joins`, `Mends` | from the first look to the goal, also one that moves: when it looks, sets out and looks again ([going by it](way-finding-walk.md)) |
| `Scout`, `Reaches`, `Reach` | a search among others: it knows what one that found nothing has learnt, and of a pack that asks at once one looks ([in vain](way-finding-cost.md#what-a-look-in-vain-leaves-behind)) |
| `Budget` | one sum of time in a tick for all who look for a way: they stand in a line and have a short turn each |
| `Line` | a straight way over land it is told of: what the game uses today |

## The search

- **Straight first:** before any place it looks at the straight line to the goal, if that is no longer than 64 blocks, and takes it if the whole box can go there in at most 2 − `precision` times as long as over open ground: a quarter longer as shipped.
- **Precision** (`Ask`, from the [body file](way-finding-walk.md#what-makes-it-quicker)): what is left to go counts 1 + 2 × (1 − `precision`) times, so 1.5 times as shipped, as in the game's own way-finding. Each place is looked at once. Looking again wherever a shorter way to a place turned up cost more than the rest had saved where no way leads there: 6,113 places for 2,902 on terraces.
- **Eight ways about, from place to place, priced in ticks.** A place is a point where the body's box covers whole columns, on one floor: floors over each other are different places.
- **Leaps are dear to look for.** They are looked for once the place it would look at next makes a way half as long again as the straight line, or no place is left; and then only toward a side on which walking is cut short. `Body.Maker.always` looks for them from the start.
- **A leap needs a run-up** clear behind it, but for one from where the route begins, and clear air along its arc. Up a ledge it [begins before it](way-finding-moves.md).
- **A turn costs** a quarter of the ticks it takes on the spot (`turns`), so of two ways as long it takes the one with fewer corners.
- **`work(places)` does so much and no more,** and goes on in the next call with the same result. What counts is columns read, 32 to a place; only the last thing it does in a call may go over, by one line of 64 blocks at the most. `route()` meanwhile gives the first steps towards the nearest place so far. **That is beside the budget** and costs about as much as that one line: ask for it when the body is to set out, not every tick.
- **A cube that is missing** stops it (`Now.WANTS`): give the map that cube, or `GONE`, and call again.
- **Keeping to an area** (`Ask.area`, null for one that goes anywhere): no step of its way leads out of that sphere or under [its floor](area.md#its-own-way-finding), nor over a hill that rises out of it, nor on its way to a place inside: going level before a step up, off a ledge, or up in a leap. So it finds a longer way inside where the shortest leads out. One thing passes, as [the edge itself](area.md#what-holds-it) lets it: toward home a stride, a climb, a leap or a fall may lead it out over the edge for a moment, and where it stands outside then, by no more than a stride, it goes on only toward home. Under the floor nothing passes.
  - **Two blocks inside** every way ends (halfway out where the radius is under 4), and keeps to that where it can. A step beside the edge or the floor costs eight times as much (a placeholder): one pushed there comes back in round whatever stands in its way, and one whose only way home leads along the edge takes it. Now and then one beside the edge finds no way though there is one.
  - One who begins outside, or under the floor, comes in by any way, and once in no step of it ends outside again. So in a lane one block wide a step up toward home may shut it out. A look that begins in the few ticks in which a step has led the body out counts as one from outside too.
  - To a goal outside it comes about as near as it can and looks no further: a few dozen places on open ground. Where a ledge or a wall keeps it from there it looks over all the land it can reach, 0.3 to 0.5 ms for a sphere of 30 blocks.
- **Pulled straight:** from each corner it takes the farthest place that the whole box can go straight to, no slower than the way it came by. The land is looked at wherever an edge of the box comes to another block, or to where a thing begins or ends that fills only a part of its block (a post, a fence, a slab). So no corner is cut unseen, and **a line that can be gone can be gone from any point along it**, which the follower counts on. Footing is looked at every eighth of a block.
- **Footing:** each limb must find ground within its reach, at each place and all along a straight leg. A place without it for one that comes from the side may have it for one that comes straight on.
- **What harms** it never goes into. If it stands in it already it may go up to a block and a half through it to get out, and in the search that costs ten times as much.

| No way, because | |
|---|---|
| `ADRIFT` | it stands nowhere itself: in the air, in something, or in deep water without a way out |
| `TOO_HIGH` | the nearest place is under or over the goal, two blocks or more |
| `WALLED_IN` | every way out ends at something it cannot pass |
| `KEPT_IN` | the goal lies outside the land it keeps to, or every way there leads out of that |
| `TOO_FAR` | it looked at all the places it may, or came to the end of its map |
| `NOT_LOADED` | it came to land that is not loaded |
| `CHANGED` | the land changed while it was looked for: ask again |

Such a route still has legs, to the nearest place that can be got to. A goal that lies between places counts as reached at the nearest of them.

## The follower

Each tick it is told where the body is and where it looks, and says `GOES` (turn to `yaw()`, go `pace()` along `course()`, in the box of `pose()`), `CROSSES` (play `crossing()` as one move, then call `crossed()`), `THERE`, or `ASKS` for another route, with `why()`.

- **It aims four blocks ahead,** and leaves a corner early only where the whole box can go straight on.
- **It never goes faster than its turning circle allows,** nor so fast that it strays more than a quarter of a block from its line. More than 60 degrees off, it turns where it stands.
- **Every next step is looked at before it is taken:** it goes off no edge while it turns, and to no spot from which it could not go straight on to where it aims. If its circle would take it there, it goes straight, as it stands, at its slowest pace.
- **One step up in a tick, and none in the air,** as the game moves things: before a second step it stops for a tick, and before a step up it lands first.
- **It looks 12 blocks ahead twice a second.** Where the land is cut, `cut()` says so at once, and it goes on as far as the route leads. Before a move it looks once more whether it can stand where that ends.
- **Stuck:** a second in which it came less than a quarter of the way it was told to. It tries a step aside, then says `STUCK`. So it does after ten seconds in which it came no nearer to the end, or two whole turns; the ticks in which it turns do not count as standing still.
- **Before a move** it goes to where that begins, and faces along it.
- **A cube that is missing** (`wants()`): it stands before it until the map is given it.
- **`LOST`:** pushed off its route, to where it cannot go straight back.

## What the game must hand over

All of it is there: `world.Finder` begins a search for a creature and takes it on in every tick, `world.Walks` makes its body and moves it, and `Journey` asks again. The table says what whoever uses the package owes it.

| What | How |
|---|---|
| The land | a `Cube` for each 16 blocks asked for, made from the blocks' real shapes: what is solid, what harms this body, water; the part of its block that a thin thing fills. `GONE` for a chunk that is not loaded, which must never be loaded for it. `world.Cubes` makes them, `world.Land` keeps them for all creatures of a level |
| Changes | another cube in place of the old one when a block changes: `Land.View.renew()`, which takes all of a map's cubes anew bit by bit, so that a change is in it within twenty ticks |
| Its share of a tick | `work(places)` a little at a time, as long as its turn in the `Budget` lasts ([what it costs](way-finding-cost.md)) |
| The body | a `Body` from the body file's paces and `way`, the box that is laid about the creature, and the step it takes |
| [The moves](way-finding-moves.md) | the ticks of a leap or a climb, and what plays one: from where the follower says `CROSSES`, or before, until it is told `crossed()` |
| The movement | the body moved along `course()` at `pace()` while it looks along `yaw()`, its box as `pose()` says, and where it came to told back the next tick |
| When to ask again | on `ASKS` and `cut()`, with a longer wait after each failure |

## Not built

Checked against the code on 2026-12-26; what creatures lack beside their ways has [its own list](not-built.md). All but the last three are in [the design](../../../knowledge/archive/proposals/state-tree.md), [the author's notes](../../../reference/research/2026-12-17-state-tree-survey/12-author-notes.md) on it, or [the survey of movement](../../../reference/research/2026-12-24-creature-movement.md) (coming back from a drop, water, aiming ahead).

- **Felling trees at a sprint, and pushing through leaves** (note 10): both are walls to it, and it goes round.
- **Coming back from a drop:** it goes down as far as its body may, and does not ask whether a way leads up again. Only on the best way so far does it stop before one.
- **Swimming:** one that was pushed into deep water [walks out along the bottom](way-finding-walk.md#what-it-cannot-do-yet), and one that `dives` walks there of its own accord.
- **A map kept for a guardian's area or a dungeon, and a judgement of a place** before a guardian is put there (notes 1, 2 and 8). The cubes that all creatures share are kept only while somebody uses them.
- **Searches on another processor core** (notes 2 and 8): all are done on the server's thread. The package is ready for it, as no search reads the world.
- **Footing (note 9), room for arms and a slower pace on steep ground for the game's creatures:** the package has them, but no body file can name limbs for its `way`.
- **One map of arrows for a pack** that hunts one prey (note 3): each finds its own way, which takes 5 to 70 places. Nor does anybody aim ahead of one who runs.
- **Letting itself down** is in the search and the follower, but no creature of the game does it.
- **Flying, walls and ceilings.**
- **A long body's tail** at a corner. Its length makes it turn wider and no more.
- **Steep ground in the search:** its lower pace counts when the way is pulled straight and followed, not when it is chosen.
- **Knowing at once that no way leads there:** the first look over a piece of land sees all of it before it says so. No rough plan comes first, and nothing looks back from the goal.

## Figures

`node tools/instinct.js way` prints them. Those below are of 2026-12-26: a hundred drawn lands of each kind, about 70 blocks to go, and a piece of the pack's own land. Times are for a whole search with the pulling straight, the best of three runs, on a computer that did other work.

**Everyone with a way came there: 2,692 walks of 2,692.** One needed a second route: a Leshy that got stuck among fences. Nobody was ever inside anything, or stood where it must not.

**Beside the trial in JavaScript,** the same Leshy on the same trips, with a `precision` of 1. In each cell this comes first and the trial second:

| Land | way found | seconds | legs | moves | bumps | ms |
|---|---|---|---|---|---|---|
| open rolling hills | 100, 100 | 11.1, 10.9 | 2.0, 1.0 | 0.00, 0.00 | 0.00, 0.00 | 0.73, 3.94 |
| steep hills | 100, 100 | 11.8, 11.8 | 3.9, 5.8 | 0.00, 0.00 | 0.09, 1.47 | 0.99, 13.75 |
| wooded hills | 98, 98 | 11.1, 10.9 | 2.2, 1.6 | 0.00, 0.00 | 0.16, 0.03 | 0.91, 5.30 |
| terraces 3 high | 100, 100 | 19.0, 18.3 | 9.6, 9.1 | 2.69, 2.61 | 0.48, 1.93 | 7.36, 36.88 |
| a gorge 7 wide | 100, 100 | 12.7, 12.7 | 3.0, 3.0 | 1.00, 1.00 | 0.00, 0.00 | 2.81, 6.79 |

It pulls no line longer than 64 blocks, so open ground takes two legs. Its walks take up to 4 in 100 longer, and it runs against far less on steep ground.

**The three test bodies,** with `precision` as shipped: ways found, milliseconds for a search, and in brackets what 95 in 100 stay under:

| Land | Leshy | Humanoid | Hound |
|---|---|---|---|
| open rolling hills | 100 of 100, 0.18 ms (0.4) | 100 of 100, 0.06 ms (0.1) | 100 of 100, 0.06 ms (0.1) |
| steep hills | 100 of 100, 0.88 ms (2.0) | 100 of 100, 0.13 ms (0.3) | 100 of 100, 0.15 ms (0.4) |
| wooded hills | 98 of 100, 0.40 ms (1.1) | 98 of 100, 0.16 ms (0.1) | 98 of 100, 0.17 ms (0.2) |
| terraces 3 high | 100 of 100, 4.45 ms (11.0) | 32 of 100, 1.36 ms (4.0) | 32 of 100, 1.71 ms (4.9) |
| a gorge 7 wide | 100 of 100, 1.92 ms (2.4) | 0 of 100, 2.07 ms (2.2) | 2 of 100, 2.18 ms (2.3) |
| caverns on three floors | 50 of 100, 12.62 ms (34.2) | 52 of 100, 4.41 ms (11.1) | 52 of 100, 5.25 ms (13.8) |
| overhangs and a stream | 95 of 100, 2.17 ms (13.7) | 79 of 100, 0.59 ms (4.8) | 82 of 100, 1.14 ms (5.4) |
| fences, posts and slabs | 100 of 100, 1.91 ms (3.7) | 96 of 100, 0.61 ms (1.3) | 100 of 100, 0.56 ms (1.4) |
| the pack's own land | 22 of 23, 1.06 ms (1.0) | 20 of 23, 0.70 ms (5.0) | 18 of 23, 1.31 ms (5.0) |

- **Where it finds no way there is none** that its rules allow: the humanoid and the hound climb no terrace of three, and half the caverns lie apart. With ten times as many places as the 20,000 it may look at, none of the 600 such searches found one.
- **In a tick:** 100 places take 0.15 ms or less in 99 of 100 calls, and 0.22 ms at the most.
- **Memory:** a search takes up to 1 MB while it runs, a map of 96 x 112 x 96 blocks up to 432 KB.
- **Thin things cost:** among fences, posts and slabs a search takes ten times as long as on open hills, where the straight line mostly does.
- **On the game's own blocks,** the making of cubes with it: [what it costs](way-finding-cost.md).

The rules are held by `FloorsTest`, `SearchTest`, `FollowerTest` and `WayAgreementTest`. The last one compares it with two others that share no code with it: the trial in JavaScript, on forty of its lands, and a flood over the drawn blocks in caves and under overhangs.
