---
title: "Helve Documentation"
summary: "Router for Helve: parts in the world that a player looks at and works by hand, with every use checked by the server."
kind: router
status: active
updated: 2026-12-30
covers:
  - suite/helve/gradle.properties
  - suite/helve/src/**
---

# Helve

Working things by hand: parts that live in the world, with no menu (`helve`, package `dev.acemagex.helve`). Another mod describes its parts and answers what they do. Helve asks, checks and reports.

## Invariants

- **Helve keeps and uses up nothing.** What lies on a part, where it is saved and what a use costs are the owner's. It moves a thing only from one owner to another, when a player sends it.
- **The server decides.** A client only says what was pressed and what it saw there.
- **No block is needed.** A surface can hang in the air, and leaves nothing behind in the world.
- **One press does one thing,** however long the button stays down, and every press has an end.
- **Nothing happens by itself.** No hopper, machine or timer works a part.

## Docs

| File | Kind | Read when you need... |
|---|---|---|
| [surfaces.md](surfaces.md) | spec | to put parts in the world, or to know what is checked before your code hears of a use |
| [fans.md](fans.md) | spec | to let one player choose among a few things in the air |
| [sending.md](sending.md) | spec | to let a player send a thing to a surface nearby, or to take what is sent |
| [looking-closer.md](looking-closer.md) | spec | to say more of a part than three lines hold |

## Not Built Yet

Cantrip uses surfaces, sending and pages, Hand and Hearth surfaces and sending, Trellis surfaces and fans. The narrator and a size setting for the words are designed only ([the design](../../../knowledge/gameplay/diegetic-ui/library.md)).
