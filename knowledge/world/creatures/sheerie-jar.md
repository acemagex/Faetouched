---
title: "The Sheerie in a Jar"
summary: "Catching a Sheerie in the glass jar of Supplementaries, a lantern in the hand: what the pack adds, what the light costs, what the author decided, its test."
kind: proposal
status: draft
updated: 2027-01-01
date: 2026-12-30
depends_on:
  - knowledge/world/creatures/sheerie.md
  - suite/instinct/docs/area.md
covers:
  - minecraft/kubejs/client_scripts/faetouched_sheerie_jar.js
  - minecraft/kubejs/data/faetouched/catchable_mobs_properties/sheerie.json
  - minecraft/kubejs/data/supplementaries/tags/entity_type/jar_catchable.json
relates_to:
  - knowledge/technical/mods/content-and-qol/supplementaries.md
---

# The Sheerie in a Jar

> **Status: built and tested in the pack; the author has not tried it yet.** They decided on 2026-12-30 that it is the pack's glass jar, of Supplementaries. What they decided about the rest stands below.

## What the Jar Does by Itself

Read in Supplementaries 4.1.8:

- An empty jar in the main hand catches a creature with either click. The creature is saved whole in the jar and leaves the world.
- A click on a block lets it out there, with the same ID. Sneaking puts the jar down as a block, with the creature in it.
- In creative the full jar goes into the next free slot and the empty one stays in the hand. A full jar stays full, and each one let out gets a new ID, so its colour may be another.
- It takes only creatures of the tag `supplementaries:jar_catchable`. A file under `catchable_mobs_properties` says how one stands in it and how much light the jar gives.

## What the Pack Adds

- **Only one that shines can be caught.** A click with a jar on a dark one does nothing.
- **Let out, it lives there.** [Instinct 0.39.0](../../../suite/instinct/docs/area.md#one-that-was-carried) gives it its new home and keeps its memory, the count of good leads too. The startup script takes from it the building that it belonged to, and one that only drifted by no longer leaves by day.
- **The building it came from gets another,** a minute later, as after any loss ([where they come](sheerie.md#where-they-come)).
- **Kind and sly ones are alike in the jar,** since it chooses anew at each lead.

| Jar | What one sees |
|---|---|
| **Put down** | the orb, smaller, in its colour (`SHEERIE_JAR` in the startup script); the jar gives light 12 |
| **In a hand, a slot or a frame** | a small glowing cube in its colour, the first placeholder: a jar that isn't put down draws only the model |

The orb in a jar is played at the block, since the creature in it is only a picture and not in the world. Its step runs while the jar stands; when no step has come for five ticks, the client script ends the orb.

## A Lantern in the Hand

Held in either hand, a jar with a Sheerie lights the ground around, for everybody who sees it. LambDynamicLights does it, as for a torch. The jar gives 12 (`SHEERIE_JAR.glow`), a torch 14. An empty jar and one with another creature or a fish stay dark. Tried with the holder's main hand; the other hand and other players are read in the code of LambDynamicLights.

- **A rule, not a data file:** each jar keeps its creature's ID, so no two are equal, and a data file of that mod can only ask for an exact match. The startup script gives the mod a rule of its own (`global.sheerieLantern`). If that fails, the log says so, and the jar is dark in the hand.
- **With shaders it is weaker:** it adds a third of what a torch adds to the ground near by, without shaders two thirds. The shader pack gives a torch a hand light of its own, and doesn't know the jar.
- **What a light in the hand costs,** measured with a torch: nothing that one could feel. Walking in a circle at night in a rainforest, render distance 16, in a hidden client:

| | Usual picture, empty hand and torch | Longest, empty hand and torch | Over 50 ms |
|---|---|---|---|
| Plain | 2.72 and 2.72 ms | 23 and 44 ms | none |
| With shaders | 7.92 and 7.92 ms | 15 and 16 ms | none |

The two pictures of 44 ms fell into the torch's first ten seconds, soon after the start; in the other 90 the longest took 14. Several lights near each other are not measured.

## What the Author Decided

On 2026-12-30, from four questions, each with choices:

| | |
|---|---|
| **How to catch one** | creep up on it: crouch, and it lets you come right up; walk, and it winks out |
| **Its light in the jar** | always: a lamp in its own colour, by day too, a little less bright than a torch |
| **Where it lives once let out** | anywhere: that place is its new home, within 48 blocks by night |
| **Its mood after the jar** | as it was before |

On 2027-01-01: a jar in the hand lights the way like a lantern, and JourneyMap goes on marking a Sheerie while it shines.

**How it is built:** its tree has two facts beside each other. `walker` is somebody upright within 2.5 blocks, and it winks out. `creeper` is somebody crouching within 5.2 blocks: one that drifts hangs still (the state `still`), and one that leads waits, flickering, until they stand up or its patience of 15 seconds ends. Both distances are numbers in the tree, `too_near` and `calm_range`.

## Test

**M15**, on a server with the pack: a dark one can't be caught; it winks out for one who walks up and hangs still for one who creeps; then it can be caught; the jar gives light; let out it is the same one and belongs to no building; it is there once, and as a control the same count says two with another beside it. How it looks: one hidden client with the scene `prototypes/performance/scenes/sheerie-jar.txt`, and `sheerie-lantern.txt` for the jar in the hand beside a torch. What the light costs: `torch.txt`. `/sheerie jar` catches the nearest one from where you stand, with an empty jar in the hand.

## Art

| File, under `minecraft/kubejs/assets/faetouched/` | What |
|---|---|
| `geo/entity/sheerie_jar.geo.json` | the small model in a jar that is held: two cubes |
| `textures/entity/sheerie_gold.png`, `sheerie_green.png`, `sheerie_blue.png`, `sheerie_violet.png` | its four colours, 64 by 32 |
