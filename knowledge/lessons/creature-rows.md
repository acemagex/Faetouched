---
title: "Lessons: Creatures in Rows & Drawn Lands"
summary: "Path-scoped traps in testing how a creature moves: on a server's own ground, over the drawn lands of the unit tests, and in water."
kind: reference
status: active
updated: 2027-01-02
covers:
  - suite/instinct/testing/**
  - suite/instinct/src/test/**
  - suite/instinct/src/main/java/**/world/**
  - suite/instinct/src/main/java/**/way/**
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/server-rows.md
  - knowledge/lessons/rows-faults-and-clients.md
---

# Lessons: Creatures in Rows & Drawn Lands

Loaded automatically when working on Instinct's ways or their tests. How rows are written is in [Server Rows & Planted Faults](server-rows.md), what data they bring in [Server Rows & Shipped Data](rows-faults-and-clients.md).

- **`setPos` leaves a creature its speed:** set its motion to zero too, or a row about one that floats in place measures its run-up (Instinct's `way-swims`). (2027-01-01)
- **The highest block of a waterfall is not marked as falling:** the game marks only water that has water right above it, and where a stream comes over an edge its block flows like any other. Swimmers of Instinct dived under every natural fall into a pool, since the map took that block for the surface. The unit test had drawn the whole fall as falling. Draw water as the game lays it, its ends included. (2027-01-01)
- **When nobody catches a planted fault, find in the code where it would change what happens, and only then mend the row:** a first mend of `way-falls`, built on a guess, missed the fault again. The fall stood on dry ground, where every map leads through it. In a pool it was caught, and a flaw of our own came to light there. (2027-01-02)
