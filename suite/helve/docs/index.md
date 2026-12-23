---
title: "Helve Documentation"
summary: "Router for Helve: parts in the world that a player looks at and works by hand, with every use checked by the server."
kind: router
status: active
updated: 2026-12-23
covers:
  - suite/helve/gradle.properties
  - suite/helve/src/**
---

# Helve

Working things by hand: parts that live in the world, with no menu (`helve`, package `dev.acemagex.helve`). Another mod describes its parts and answers what they do. Helve asks, checks and reports.

## Invariants

- **Helve keeps, moves and uses up nothing.** What lies on a part, where it is saved and what a use costs are the owner's.
- **The server decides.** A client only says what was pressed and what it saw there.
- **No block is needed.** A surface can hang in the air, and leaves nothing behind in the world.
- **One press does one thing,** however long the button stays down, and every press has an end.
- **Nothing happens by itself.** No hopper, machine or timer works a part.

## Docs

| File | Kind | Read when you need... |
|---|---|---|
| [surfaces.md](surfaces.md) | spec | to put parts in the world, or to know what is checked before your code hears of a use |

## Not Built Yet

Sending a finished thing to a surface nearby, the narrator reading the words, a size setting for them, pages, and choosing from a fan. No mod in the suite puts a surface in the world so far.
