---
title: "Instinct: The Mind in the Game"
summary: "Where a creature's files go in a data pack, what a tree takes over, how facts, tasks and aspects are done, saving, faults, the commands and the cost."
kind: reference
status: active
updated: 2026-12-22
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/**
depends_on:
  - suite/instinct/docs/engine.md
  - suite/instinct/docs/data-formats.md
---

# The Mind in the Game

## Files

A data pack holds trees at `data/<namespace>/instinct/**.tree.json`, each with its body and declarations beside it, as the command line reads them. `creature` names the entity type the tree drives; a type has one tree. They load with the data and again on `/reload`.

- A file with a fault is refused whole, with every fault in the log. The tree it gave before goes on.
- What the shelf names and the game cannot do yet is a fault too, so a tree never runs without a part of itself. **Done so far:** the facts in the table below; the tasks `go_to`, `wander`, `stroll`, `face`; the aspects `pace`, `ways` (`walk` alone), `labels`, `untouchable`, `heals`. An `area` is not.
- Living creatures take up changed files where they are, as [the engine's page](engine.md) says of a reload. Creatures whose files are unchanged notice nothing. A tree that is gone gives its creatures back to the game, and what they remember is kept in case it returns.

## What a tree takes over

- One goal, first in rank and never interrupted, holds every flag of the creature's goals, so none of its own runs beside the mind. **A goal that takes no flag still runs**: the game asks nothing of it. The log names those once for each type.
- **A creature that thinks with the game's Brain** (villagers, piglins, axolotls, wardens and others) is left alone, and the log says so once.
- No mob may ride a creature with a mind, and it boards no boat: the game would stop its goals. Players may ride it.

## Facts

Read when a door asks, and at most every so many ticks; between readings the last one stands.

| Fact | Every | Note |
|---|---|---|
| `player_near` | 4 | the nearest whom it may sense; it keeps the one it has while they are within `keeps_within`. Nobody in creative, watching or invulnerable. Walls do not hide |
| `light` | 10 | |
| `home` | 20 | where it first joined a world |
| `depth`, `rule` | 2 | a `rule` is read by Heddle as the file loads, so a wrong one refuses the file |
| `distance`, `rise`, `facing_off`, `told`, `caller`, `airborne`, `fell`, `own_speed`, `health_share`, `since_hurt`, `going` | 1 | |

## Tasks and aspects

- `go_to` uses the game's way-finding, looks again every 10 ticks, and every 20 where there is no way. `going` is `arrived` within the distance asked and less than 2 blocks above or below, or at the nearest point below or above.
- `face` turns the whole body, slower the wider it is: 4 degrees a tick at two blocks wide.
- `pace` is in blocks a tick over plain ground. Soul sand, potions and the like still slow or speed it.
- `untouchable` stops every damage but what the game lets through to the invulnerable (the void, `/kill`).

## How often it thinks

Each tick. With no player within 64 blocks, every tenth, unless it is in a state that commits, does a task that ends, or is being logged. Its tasks still run each tick, and every time still holds.

## Saving

The attachment `instinct:mind` holds the mind as the engine saves it, its home, what it was told and who called it.

## When something goes wrong

A fault of the host's (a task that throws) is logged with the last changes, and the creature begins again. At the third within a minute it stands still until its files load again. Nothing else in the game is stopped by it.

## Commands

For operators (level 2):

| Command | What |
|---|---|
| `/instinct info <creature>` | its state and since when, what holds, what it does, its last changes in words |
| `/instinct log <creature>` | begins its log in `logs/instinct/`, with its files beside, or ends it; `node tools/instinct.js replay` and `ask` read it |
| `/instinct tell <creature> <word> [true\|false]` | tells it a word, for a `told` fact, or takes it back |
| `/instinct cost` | what all minds took of the server's time in the last ten seconds |

## Cost

Meant to stay under 0.03 ms of a tick for a common creature and 0.3 ms for a boss. On a bare server, 40 husks that all hunt one player take about 1.2 ms of a tick together: 0.03 ms each, way-finding within it, 18 ms in the worst tick, when all look for a way at once.

## Tests

`-Dinstinct.test=true` adds three test creatures' files and `/instinct test <row>`. `testing/rows.json` runs every row on a bare server; `testing/world-faults.json` holds a fault for each behaviour, which its row must catch (`node tools/suite.js world-faults --bare --only <name>`).
