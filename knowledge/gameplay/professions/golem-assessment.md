---
title: Golems That Repeat a Stint (Assessment)
summary: Assessment, not a design: what it takes for a golem to repeat a player's recorded stint at stations, what "exactly" can mean, costs, and a proof plan.
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-24
depends_on:
  - suite/stint/docs/architecture.md
  - suite/stint/docs/acts-and-replay.md
  - suite/heddle/docs/activities.md
relates_to:
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/gameplay/factories.md
  - knowledge/world/creatures/guardians.md
---

# Golems That Repeat a Stint

**This is an assessment ([issue 54](https://github.com/acemagex/Faetouched/issues/54)). Only the first two proof stages are approved to build; nothing else here is designed.**

The author's idea: a worn curio records each stint a player performs. A golem is animated at a place and given a recording. It repeats those exact steps at the stations around it, and others see it do whatever they could have seen the player do. In their words, "it is a big and important one".

## Verdict

**It can be built, at stations.** Stint already routes every player act through one place on the server, and already shows a stint to everyone nearby without caring who works it. Three things stand between it and a golem: a notice when an act happens (Stint 0.20.0 has one, for its tests), a worker that is not a player, and an answer to what "exactly" means when the work differs.

**It does not fit veins or trees as "the exact steps".** Each vein's shape and places differ, so recorded clicks land on nothing.

It is best started after one station craft has been played, since no station exists yet. The first proof needs only Stint and can come sooner.

## What a Recording Can Be Made From

| | Kept by Stint today? |
|---|---|
| The sequence, its steps, each step's score, the items put in | Yes, until the stint ends; the end notice carries the last state |
| Which tool was held | No |
| Each act, in order, with its time | Only while a recorder listens, which nothing in play does |
| Aim and camera movement | No, only where a click or stroke landed |
| Whether the recorder curio is worn | Heddle can already tell |

Two details matter. Most steps' acts have no saved form, so each step type needs one. Acts also hold places in the world, so a recording must store them relative to the station and the way it faces.

## What "Exactly" Can Mean

| Reading | How it works | Fits |
|---|---|---|
| **A. The same acts** | The golem makes the same clicks at the same times, and the rules judge them afresh | Work that starts the same every time: carving and tracing come out identical |
| **B. The same result** | The golem goes through the motions, and the piece gets the recorded scores | Everything at a station, even with chance in it, such as a stave's stiffness |
| **C. The same skill** | The golem plays the step itself, about as well as the player did | Veins and trees too, but it needs a player's mind written for every step |

**Recommended: A where the work starts the same, B elsewhere. Not C.** The golem is then never better than its teacher, and a recording is worth making well. Under B, a recording stores its scores and the golem draws no luck of its own.

A recording also goes stale: if a pack changes a sequence's steps, the golem must refuse it and say so, as Stint does for stints already in play.

## What Others See

Stint gives the author's rule almost for free. Props, block changes, sounds and choreography come from the server's record, so a golem's stint shows them to everyone. Ghost previews, predicted chips and the outline under the crosshair exist only on the player's own computer, so nothing of them is played back. The golem's own body and arm movements are new work.

## What Stands in the Way

1. **A worker that is not a player.** A session, drawing items, harvesting and paying out all need a server player, and Heddle refuses a machine's stand-in. A server setting lifts that for tests, and Stint's own tests already carve this way. The likely route is a stand-in allowed for golems alone, not for every machine.
2. **Items in and out.** A player's stint takes from and pays into an inventory. A golem needs a chest or a slot for both, and must wait cleanly when one is empty or full.
3. **More than one station.** Smithing carries a hot piece between hearth and anvil. That recording is a chain of stints with carrying between them, and a late golem finds the metal cold.
4. **Walking.** One golem at one station needs none. Moving between stations needs path-finding, which [Instinct](../suite-roadmap/deferred-and-compat.md) is meant to bring.
5. **Two workers.** A player and a golem may want one station. Stint already lets only one hold a target.

## Beside Create and the Factories

A golem works at the speed it was taught, one piece at a time, and keeps the maker's quality. [Factories](../factories.md) and Create make goods in bulk. The first machines make [only stock](grades-by-craft.md#machines); later ones start below the best grades, and upgrades lift that limit, up to full replacement of the processes that may be automated ([Machines and Handwork](reusable-patterns.md#machines-and-handwork-settled)). So quality sets a golem apart only early on. What stays its own is that it needs one good recording and no factory, and is never faster than that recording.

## Cost of Many Golems

Unmeasured. Three things grow with their number:

- a golem at work sends its record's changes to everyone near, at most once a tick;
- Stint saves all its records in one file, written whole when anything changes;
- bodies and walking cost what any creature does.

Golems work only in loaded chunks. A server run with 1, 10 and 50 of them, standing still, answers most of this before any body is drawn.

## What Could Hold a Golem to Its Place

The author asked for a real thing. The five suggestions on record:

| Holder | Gives an area? | Gives a cost? | Can others see and undo it? |
|---|---|---|---|
| **A hearth it is kindled from** | As far as the warmth reaches | Fuel | Yes, put it out |
| A name written in it | As far as a voice carries | No | Hard to see |
| A tether of wood or wire | Its length | The material | Yes, cut it |
| Boundary stones | Exactly what is drawn | The stones | Yes, move one |
| Clay from that ground | The ground it came from | No | No |

**Recommended: the hearth.** It answers area, running cost and stopping with one object that everyone understands at a glance. The area's edge need not be guarded: a golem simply does not leave, unlike a [guardian's](../../world/creatures/guardians.md) ground.

## Proof Plan

Each stage can stop the idea cheaply. All but the last run without the author.

| Stage | Proves | Passes when |
|---|---|---|
| **1. Record** | Stint announces each act, and a log keeps them | A carving's log holds every chip in order |
| **2. Replay** | A stand-in repeats the log at another workpiece, turned another way | The two carved pieces match cell for cell |
| **3. Many** | 1, 10 and 50 stand-ins at once | The server stays at full speed; the figures are written down |
| **4. Chance** | Reading B at a station with luck in it | The piece carries the recorded scores |
| **5. Body** | A placeholder golem at one station, with a chest | The author watches it and says whether it feels right |

The curio, the hearth, several stations and walking come after stage 5, as a design of their own. Stages 1 and 2 are built in Stint 0.20.0 as [recorded acts and replays](../../../suite/stint/docs/acts-and-replay.md), for carving a workpiece only and with nothing of it in play. Neither has passed yet: their server rows have not run. The one small change in Heddle, a stand-in allowed for golems alone, waits for the design.

## Risks

- **It could empty the crafts of play.** Taught once, a craft need never be played again. Running cost and the teacher's own score as the ceiling both push against that; only play will show whether they are enough.
- **Duplicated items.** A golem interrupted between taking and paying is where items double or vanish. It needs the same tests as a player's logout.
- **Recordings freeze the crafts.** Once players own recordings, changing a sequence's steps breaks them.

## Questions for the Author

1. **What does a golem's work come out as?** Default: the quality you recorded, never better.
2. **Stations only, or veins and trees one day?** Default: stations only.
3. **What holds it to its place?** Default: the hearth.
4. **What does it cost to run?** Default: the hearth's fuel, with no other upkeep.
5. **May a recording be given or sold to another player?** Default: yes.
**Settled, 2026-12-22:** the first two proof stages (record and replay) may be built once Stint is free, after the vein by ear. Everything past them waits for the author.
