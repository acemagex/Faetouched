---
title: "Lessons: Server Rows, Planted Faults & Test Clients"
summary: "Path-scoped traps for the suite mods' own tests: rows on a bare server, planted faults, shipped data files and scripted test clients."
kind: reference
status: active
updated: 2026-12-23
covers:
  - suite/*/testing/**
  - suite/*/src/test/**
  - suite/*/src/main/java/**/test/**
  - tools/*-mutants.js
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/suite-and-testing.md
  - knowledge/guides/testing/headless-server.md
---

# Lessons: Server Rows, Planted Faults & Test Clients

Loaded automatically when working on a suite mod's tests. Builds, the slot queue and full-pack runs are in [Suite & Headless Testing](suite-and-testing.md).

## Rows & Planted Faults

- **Give every wait in a test a limit:** one of Anneal's tests waited with a bare `while` for a piece to burn; it cooled first, and the process ran on in a shared build slot with no failure to read. Wait through a helper that fails after a number of ticks and says what it waited for (`Forge.until`). (2026-12-23)
- **Test the first entry of a list too:** straw was the lowest step of Anneal's temper quale, and Qualia never stores or shows a quale's lowest value, so a blade tempered to straw showed no temper. The row checked bronze, the second step, and passed; a client's tooltip showed it. Give a quale of levels a lowest step that means "none". (2026-12-23)
- **A file can pass its schema, the build and every unit test and still be refused as the server loads it:** Anneal's `quench.json` was committed with an optional `stint:trace`, which Stint's reader refused; only the server's log said so (`refused sequence anneal:quench`), and the row that failed spoke of a visit that never began. A mod that ships files for another suite mod reads them with that mod's own reader in a unit test (Anneal's `ShippedStintsTest`), and in a new row's first run look for `refused` in the console output. (2026-12-23)
- **A place for clicks laid over a block takes that block's other gestures too:** Stint's line on the side of Anneal's trough also took the sneaking click that lifts the piece out, and began the plunge instead. The rows tried the block and the line apart, so none showed it. List what the block does with each button, sneaking and not, and give each a row. (2026-12-23)
- **A new row can take older faults:** a bare run ends at its first failed row, so a broad row put early stops faults that belong to later ones (Stint's stroke rows would have stopped four). Go through the older faults whenever you add a row. (2026-12-23)
- **Give fault jars dates of their own from this week:** Windows deletes files from the temporary folder when their date is more than 7 days old, even if they were made today. Jars dated three weeks back, so that no two looked alike to the server slots, were gone the same evening (76 of 87, as `SilentCleanup` and `StorageSense` ran), and the runs ended with "undefined is not a .jar". Files unpacked with their old dates are at risk too. (2026-12-23)
- **Set a two-block block before telling its neighbours:** `setBlock` with normal updates makes the first half remove itself, or parts the tall grass it stands in, before the second is there; restoring a cancelled placing the same way breaks the grass again. Set all blocks first, ask the place event, then notify (Stint's `WorkpiecesImpl.set`), and test over tall grass: short grass hides it. (2026-12-22)

## Test Clients

- **Aim a scripted click at the face you mean:** a click meant for the top of Anneal's trough met its side, and every later step showed nothing. (2026-12-23)
- **Hide a test client's window from the thread that owns it:** `enqueueWork` in `FMLConstructModEvent` runs on a loading thread, and `glfwHideWindow` there hung the full pack's start for good, because the window's own thread was waiting for the loading. The first client tick is safe, and so is a mixin at the end of the constructor of `Window`. (2026-12-23)
- **The test tier leaves Cloth Config out, and Immersive Portals 6.0.7 crashes at load without it** (`NoClassDefFoundError: me/shedaniel/autoconfig/ConfigData`): if the run needs no portals, add `--drop-mod immersive_portals_core`. (2026-12-22)
