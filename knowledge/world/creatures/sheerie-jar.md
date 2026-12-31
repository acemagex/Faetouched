---
title: "The Sheerie in a Jar"
summary: "Catching a Sheerie in the glass jar of Supplementaries: what the jar does by itself, what the pack adds, how it looks, what is still open, and its test."
kind: proposal
status: draft
updated: 2026-12-30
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

> **Status: built, not yet run in the pack.** The author decided on 2026-12-30 that it is the pack's glass jar, of Supplementaries. Four questions are open, below.

## What the Jar Does by Itself

Read in Supplementaries 4.1.8:

- An empty jar in the main hand catches a creature with either click. The creature is saved whole in the jar and leaves the world.
- A click on a block lets it out there, with the same ID. Sneaking puts the jar down as a block, with the creature in it.
- In creative the jar stays full, and each one let out gets a new ID, so its colour may be another.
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

A jar in the hand lights no ground.

## Still Open

Asked of the author on 2026-12-30:

1. **How it is caught.** Today it goes out when somebody comes within 2.5 blocks, and a hand reaches about 3, so one must be quick. Proposed: creep up crouching.
2. **When it shines in the jar.** Built: always.
3. **Where it can live once let out.** Built: anywhere.
4. **Its mood afterwards.** Built: neither better nor worse.

## Test

**M15**, on a server with the pack: a dark one can't be caught; one that shines can; the jar gives light; let out it is the same one and belongs to no building; it is there once, and as a control the same count says two with another beside it. How it looks: one hidden client with the scene `prototypes/performance/scenes/sheerie-jar.txt`. `/sheerie jar` catches the nearest one from where you stand, with an empty jar in the hand.

## Art

| File, under `minecraft/kubejs/assets/faetouched/` | What |
|---|---|
| `geo/entity/sheerie_jar.geo.json` | the small model in a jar that is held: two cubes |
| `textures/entity/sheerie_gold.png`, `sheerie_green.png`, `sheerie_blue.png`, `sheerie_violet.png` | its four colours, 64 by 32 |
