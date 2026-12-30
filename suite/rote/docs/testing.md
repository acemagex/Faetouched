---
title: "Testing Rote"
summary: "Rote's server rows with their planted faults, its plain tests, and the hidden client scene that takes the pictures."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/rote/testing/**
  - suite/rote/src/test/**
  - suite/rote/src/main/java/dev/acemagex/rote/test/**
relates_to:
  - knowledge/guides/testing/how-much-is-tested.md
---

# Testing Rote

## Server Rows

`testing/world.json`, run on a bare server with `rote.test` and `stint.test` on and **`heddle.test` off**: with it Heddle would take any stand-in for a player, and the rows would not show that only a worker may work. They play at a table of two traced lines whose second line needs a part of its own, so that something is still in the golem's hands half-way. The player's part is played by a stand-in, through the same calls a click makes.

| Row | What it shows |
|---|---|
| `charm` | The last piece is remembered, its file replaces the one before, a blank keeps it once |
| `works` | Two pieces, each with the taught acts, ticks and scores; then it says what is missing. A machine's stand-in begins nothing |
| `full` | With no room it holds the piece and begins no other |
| `cold` | The hearth goes out half-way; it goes on after fuel |
| `taken-over` | A piece that somebody goes on with is theirs, and the parts it held go back |
| `goes-on` | Saved half-way, gone and loaded again, it plays each act once |
| `killed` | Body, recording and hands drop |
| `stale` | A changed craft, or a lost file: nothing is taken |

In all but the first and `goes-on`'s first half, the parts and pieces in chest, stint, hands and on the ground are counted at the end of every tick.

Seven faults are planted (`testing/world-faults.json`), all where items could be lost or doubled or fuel not be paid.

## Plain Tests

What is taken from which slot (`StockTest`), what fuel is worth (`FireTest`), and that every text has its words (`LangTest`).

## In a Client

`node prototypes/truly-tiny/run.js --golem` makes a sheaf at Nock's fletching table by the player's own clicks, wakes a golem, waits for two more sheaves and takes pictures ([how to start it](../../../prototypes/truly-tiny/README.md)).
