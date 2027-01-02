---
title: "Heddle: Patterns on a Board"
summary: "PatternStation, PatternBoard and PatternPeg: how a board of one mod picks the pattern a station of another mod goes by, with neither naming the other."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/PatternStation.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/PatternBoard.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/PatternPeg.java
depends_on:
  - suite/heddle/docs/actions-and-guards.md
---
# Patterns on a Board (0.38.0)

Some stations make several things from one blank, and a **pattern** says which. A board nearby holds many patterns and lets a player pick one with a click. Station and board are blocks of different mods that don't know each other: each finds the other by an interface on its block entity.

| Type | Who implements it | What it says |
|---|---|---|
| `PatternStation` | The station's block entity | Which patterns it `takes`; whether a player may `pick` one or end a pick (`mayTake`); whether it `goesBy` a peg now; and it is told when what hung there is `gone` |
| `PatternBoard` | The board's block entity | What `hangs` at a peg |
| `PatternPeg` | A record: the board's place and a peg, from 0 | `still(level, pattern)`: whether exactly that pattern hangs there |

All of it runs on the server's thread. Nothing is sent and nothing is registered.

## The Rules

- **The station alone remembers the pick,** and saves it: the `PatternPeg` and a copy of the pattern. The board asks `goesBy` and draws the answer, so what the two show agrees again within a second, whichever was unloaded, moved or broken first.
- **The pattern stays on the board.** What the station holds is a copy, and a copy never becomes an item: it isn't lifted, dropped or handed back.
- **Before a pick counts the station asks `still`,** and so it does as it loads and in `goesBy`. `GONE` ends the pick. `UNKNOWN` means that the board's chunk isn't loaded, and ends nothing. The question loads no chunk and makes no block entity.
- **The station decides who may pick.** It asks the [touch guards](actions-and-guards.md) for its own place, so a claim counts, and so does a smith at work. It tells the player why not, or what they picked. The board asks the guards for the board's own place first.
- **The last act wins.** Another pick, or a pattern laid at the station by hand, ends the one before. A pattern serves one station, so a pick for a second one ends the first's, and the board asks that one (`mayTake`) before it does.
- **Three blocks** (`REACH`) along each axis is how far a board may be from its station. The board chooses among several.

A board tells stations that an item was taken down with `gone`. A station in a chunk that isn't loaded then hears nothing, which is why it asks `still`.

Used by Hand and Hearth's [pattern board](../../handandhearth/docs/board.md) and Anneal's [anvil](../../anneal/docs/patterns.md).
