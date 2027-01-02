---
title: Instinct
summary: "Router for Instinct: a creature's behaviour as one checked file of states, with a reason in words for every change."
kind: router
status: active
updated: 2027-01-01
covers:
  - suite/instinct/src/**
  - suite/instinct/schemas/**
---

# Instinct

The suite's mod for how creatures behave (`instinct`, package `dev.acemagex.instinct`). A creature's behaviour is one file of states: what it knows, what it does, and when it changes its mind.

## Invariants

- **The mind names no game class.** `core` and `tool` use the JDK alone, so the same code runs in the game and on the command line.
- **A file with a fault is never run.** Each fault is named with its place and its cure.
- **One change a tick, each with a reason in words.**
- **Only creatures given a file use it.** Nothing else in the game changes.
- **A creature with a mind runs none of its own goals beside it**, but for those that take no flag, and while its state lets them ([both](in-the-game.md)). One that thinks with the game's Brain is left alone.

## Docs

| File | Kind | Read when you need... |
|---|---|---|
| [writing-a-creature.md](writing-a-creature.md) | guide | to write or change a creature: everything for it, with a whole one |
| [data-formats.md](data-formats.md) | reference | the body, declarations, groups, guardians, stories and the log |
| [in-the-game.md](in-the-game.md) | reference | where files go in a data pack, what is done in the game so far, the commands, the cost |
| [debug-view.md](debug-view.md) | reference | to see in the game what a creature thinks, senses and means to do |
| [tuning.md](tuning.md) | reference | to turn a creature's numbers while it lives, and save them |
| [area.md](area.md) | reference | the land a creature guards: its shape and surface, its edge and floor, and where it stands when it comes back |
| [guardians.md](guardians.md) | reference | the land that nobody may change while its guardian lives: what is refused, what stays open, how it is freed |
| [places.md](places.md) | reference | where a guardian appears by itself: its file, and how the land there is judged |
| [groups.md](groups.md) | reference | creatures that hunt together, and one that calls others in |
| [engine.md](engine.md) | reference | the tick's order, saving and reloading, the host's seams, the packages |
| [way-finding.md](way-finding.md) | reference | how a body finds and follows a way, what the game must hand over, what is not built |
| [way-finding-walk.md](way-finding-walk.md) | reference | how a creature goes by it: on the best way so far, until it knows better; and what it can't do yet |
| [way-finding-moves.md](way-finding-moves.md) | reference | how it leaps and climbs on that way, and what its body file and its script owe it |
| [way-finding-water.md](way-finding-water.md) | reference | what it does with deep water: keeps out, goes along the bottom, or swims, and how long it stays under |
| [way-finding-air.md](way-finding-air.md) | reference | how a creature flies: its height, pace and weight, and its way through free space |
| [places-near-by.md](places-near-by.md) | reference | a creature that finds a place by a rule, or a chest or ruin, and leads somebody there; how it glows |
| [not-built.md](not-built.md) | reference | what is decided for these creatures and not built, and what happens until then |
| [way-finding-cost.md](way-finding-cost.md) | reference | what way-finding costs on a real server, and how to measure it again |
