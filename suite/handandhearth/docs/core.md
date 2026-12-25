---
title: "Hand and Hearth Core: Doses, Pools & Elapsed Time"
summary: "How a station's work goes on by elapsed time: whole numbers, the order of one tick, jumping between events, time with nobody there, and the two clocks."
kind: spec
status: active
updated: 2026-12-23
covers:
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/rules/**
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/world/**
depends_on:
  - suite/heddle/docs/clocks-and-curves.md
---

# Hand and Hearth's Core

The core works out what has happened at a station since somebody last looked. It is plain Java, names no game class and no gas, and runs the same on the server and on a client. Blocks, items and drawing stand on top of it.

## Words

| Word | Means |
|---|---|
| **Station** | One block of ours: some slots, the pools and levels they share, and one clock |
| **Slot** | A place for one piece of work, with its own process and timers |
| **Process** | What can happen to a piece of work: a list of stages, in order |
| **Dose** | An amount that gathers in a slot during a stage: time in water, food eaten, soot |
| **Window** | From where to where a dose is right. Under it is **too little**, over it **too much** |
| **Reading** | A number the surroundings give: rain, sunlight, heat from below |
| **Level** | A number of the station itself that moves at a steady pace towards another: a vessel's heat |
| **Pool** | A stock the slots share: leaves, fuel, water |

## Whole Numbers Only

Every dose, pool, level and reading is a whole count of thousandths, and changes by a whole count a tick. Nothing is rounded on the way, so **one long step gives the same station as many short ones, to the last digit**.

A number stands for whatever suits the process. A dose that gains 1 a tick counts ticks.

## One Tick

This order is the definition. The jumping below is only a faster way to the same answer.

1. **Look.** Every condition is judged by the readings, levels and pools as they stand at the start of the tick.
2. **Drain.** A pool that drains by itself loses its share, or what is left of it.
3. **Eat.** The doses that draw on a pool take what they gain from it, in slot order, then in the file's order, and never more than still fits in the dose. **All or nothing:** one that finds too little there takes nothing, gains nothing, and its slot is *short of* that pool for this tick. What is less than a bite stays in the pool. A full dose wants nothing and is never short.
4. **Gain.** Every other dose gains the sum of its lines that hold, those for being short of a pool included. It stays between 0 and its most.
5. **Move.** Each level goes towards its aim by its pace and stops there. The aim is that of the first line that holds; with none, the level stays.
6. **Turn.** A slot whose stage has a way on for how its doses now stand enters that stage, whether they came to stand so in this tick or before it. The new stage's doses start at 0, except those marked `carries`, which keep what the slot had under that name, as far as it fits. It may turn again at once.

A stage is **too much** if any dose is over its window, else **too little** if any is under it, else **right**. A dose without a window is always right, and so is a stage without doses.

An empty slot of a station whose process starts by itself begins its first stage before step 1. Where nothing lies, work that no file knows any more leaves its slot empty.

### Why it Always Ends

- By itself, work only turns to a **later** stage of its list. Only a hand sends it back.
- A level's aim depends on readings and pools, never on a level, and a dose never depends on a dose. So nothing can flicker from tick to tick.

`Checks` refuses a file that breaks either rule.

## Jumping

Between two events every number moves in a straight line. The core works out how many ticks are safe, takes them in one multiplication, and looks again. An event is the first tick at which one of these changes:

- a reading, or a condition's answer as a level or pool crosses its edge;
- who is fed. With `p` in a pool that loses `d` a tick, its own draining included, the same ones are fed for `p / d` whole ticks;
- a dose that eats has room for no more whole bite;
- a dose crosses an edge of its window, in a stage with a way on;
- the time a process goes on alone is used up.

The cost follows the number of events, not the time. A thousand days of sun and night are 2,000 jumps.

`Engine.run` gives back the new state and the **turns**: which slot went from which stage to which, and when. `firstTurn` stops at the first, so a block knows when to wake. `ahead` is for a client: it runs the state it was sent on by itself, as one who is there, and nothing is sent while nothing changes. It always starts from the state that was sent and never from its own result: a client's clock is put back now and then, and each time would be counted again. `next` says when a slot goes on or comes to stand otherwise, if nothing around the station changes: what a player is told. Where a player sees a chunk the server does not tick, it shows more than has happened until the next look.

## Acts of a Hand

`Hands` holds plain functions on a state already run up to now: put work in a slot, lift it out, fill a pool (it answers how much went in), add to or take from a dose. Taking from a dose is how a hand scrapes a layer of salt, and how something given off leaves its station. No act turns a stage. The next tick does.

What lifting gives goes by how the stage stands: the half-worked piece with its stage and doses, which goes on from there when it is laid down again; nothing, because it cannot be taken yet; or an item, after which the slot is empty or starts over from a stage the file names.

## Time

**The clock.** The core asks an interface of its own: which clock is this, what does it say, how much passed since it said that. `WorldClock` answers from Heddle's `TimeClock`. A station's file picks one, and all its slots share it, because they share its pools:

| Clock | Runs | For |
|---|---|---|
| `game` | One a tick | What burns, cools, eats or can starve |
| `day` | As the sky does: a mod may bend it, sleeping makes it race | What takes days: drying, seasoning, bleaching |

A stock that goes by the day is gone in seconds when somebody sleeps, before anyone can fill it again. A `day` station that drains a pool or goes short of one loads with a warning.

**No time passed** if the clock was set back, or if the state was kept by another clock (its file changed). The station goes on from what the clock says now. A day set back counts for each look it was forwards.

**A look** (`Looks`) runs the station up to now and then takes its readings anew. Until the next look they count as they were. A block looks when it is touched, when a neighbour changes, and at least every 100 ticks of the game while it ticks.

**Nobody there.** If more than 200 ticks of the game passed since the last look, nobody was there: the chunk was not loaded, or lay at the edge where nothing ticks. A stopped server takes no time at all, because both clocks stand still. For that whole stretch:

- a **reading** counts as the file's `away`, where it has one. Rain left at its last value would rain for a week;
- a reading that holds only by day (ticks 0 to 13,000) or only by night is known ahead on the `day` clock: three days away are three days of sun, not one long noon;
- a **process** goes on, or waits, or goes on for so many ticks and then waits. What it used up is remembered until a look finds somebody there or a hand does anything at it;
- a **dose that could go over its window stops halfway through it**, unless it was past that already or the process says `spoils_away`. Whoever comes back has half the window left to act in;
- fuel burns down and levels move in any case.

Saving a station changes nothing about it.

**The longest look** counts a thousand days, 24,000,000 ticks of its clock. This is the one place where a longer stretch is not the sum of its parts.

**A changed file.** The state holds names. After a `/reload`, a dose, level or pool the file no longer has is kept, unused, and comes back if the name does; a dose is dropped at the next turn. Work whose process or stage is gone rests, and can be lifted as it is. A station whose file is gone stays as it was.

## What It Must Carry

| Client | Said with |
|---|---|
| Moth frame | 16 slots and one pool of leaves on the `game` clock; `short_of` for hunger |
| Retting | One dose with a window; lifting refused under it, a `rotten` stage over it |
| Seasoning stack | The `day` clock; dryness gains in air and loses in rain; strain in the sun splits it |
| Great Work vessel | A heat level; one stage a colour; soot that `carries` through all of them |
| Salt pan | A process that starts by itself; salt eats brine by day; a hand takes a layer off the dose |
| Cementation | A soak that gains above a heat; lifted early it is a piece that remembers |
| Annealing bed | Cooling as a dose; too little gives a brittle item |
| Living culture | A food pool: short of it starves, too much in it blights |
| Pearl | Lifting starts the next one |

`ClientsTest` holds each as a small file with its answers worked out by hand.

A gas comes later as one more reading, one more pool, or a dose the station gives off. A site that must be held open brings its own clock. The core does not change for either.

## How It Is Proved

- **Against a slow twin.** `SlowTwin` in the tests does nothing but the six steps, tick by tick, written from this page and not from the code. Thousands of random stations, with random files, readings and hands, come out equal, turns included.
- **Cut anywhere.** The same runs, cut at random ticks, and saved and read back, come out equal.
- **Cost.** Sixteen slots over a thousand days take no more jumps than there are mornings and evenings, and a few.
- **Planted faults,** one a rule: [testing](testing.md).

## Not Here

Blocks, shapes, items, drawing, what fills a pool, and hoppers are the hosts' ([stacks](stack.md), [surfaces](surface.md)). What a scraped layer gives and the station hold are not built.
