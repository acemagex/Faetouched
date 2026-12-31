---
title: "Stint: Marks on a Sheet"
summary: "A sheet hammered mark by mark in a set order (0.28.0): the plan, what a blow does, how the sheet bends, dents, and the rings that show the next mark."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/api/marks/**
  - suite/stint/src/main/java/dev/acemagex/stint/api/client/MarkRings.java
---

# Marks on a Sheet (0.28.0)

`dev.acemagex.stint.api.marks` holds the rules for a sheet of metal that is struck over a stake, mark by mark, and bends as it is. It keeps no record of its own and is no step type. The mod that owns the work holds a `MarkState` with the piece, asks `MarkPlan` what a blow does, and decides what heat, tools and mistakes mean. Anneal's [plates](../../anneal/docs/plates.md) are the first to use it.

| Type | Is |
|---|---|
| `MarkPlan` | The sheet's `Form`, its `Mark`s in their order, how far from a mark a blow still counts (`reach`), and what `Dents` blows beside them leave |
| `MarkState` | The blows each mark has had, and the dents. Immutable; `START` for a new sheet; has a codec for saves and one for the network |

The sheet's frame has its middle at the origin, `x` across, `z` along and `y` up. Places are told as they are on the flat sheet.

## What a Blow Does

`plan.strike(state, at, eye)` takes the point the blow met on the bent sheet and the smith's eye, both in the sheet's frame, and gives back what it did and the new state.

**A blow counts where it looks to be on the mark.** A player at an anvil sees a flat ring a third as high as it is wide. So `plan.area(state, k, eye)`, the oval within which a blow is on a mark, is longer along the line of sight: as much as the metal is seen slanted, and at most twice as long as wide. From straight above it is a circle of `reach`. `strike(state, at)` without an eye takes that circle everywhere.

| `Did` | When | The state |
|---|---|---|
| `GOOD`, `MARK_DONE`, `LAST` | On the mark that is due | One blow more. `LAST`: nothing is left to do. A sheet whose plan was changed to want no more is `LAST` with the next blow anywhere on it |
| `NOT_ITS_TURN` | On another mark | As it was |
| `DENT` | Beside every mark | One dent more, up to `dents.most` |
| `BESIDE` | On a dent, off the sheet, or beside every mark once there are as many dents as may be | As it was |

The due mark counts first where two overlap. **A dent becomes a mark of its own:** once all marks are done the dents come due, in the order they were made, each for `dents.hits` blows. So a mistake costs blows and never the piece.

## How It Bends

`plan.sheet(state)` is the form as it is now, a Heddle [`Sheet`](../../heddle/docs/scenes-sheets.md). The middle stays where it is, on the stake. The edges sink toward `bowX` and `bowZ` as the blows add up: each good blow bends the whole sheet a little and the part about its mark most. The edges also draw in, so that the metal doesn't stretch. A dent is a small hollow.

`bent(state, x, z)` tells where a place of the flat sheet is now, and `place(state, k)` where a mark or a dent is: `k` counts the marks, then the dents.

## What Is Shown

`MarkRings.of(plan, state, mesh)` holds the pictures for one state. `draw` shows bright rings that beat slowly about the due mark and dim ones about the next: one inside the other for each blow the mark still wants, at most four, and the inner ones go first. The outer ring lies a little inside what still counts and is as long toward the eye, but stays on the metal near an edge. The rings are laid anew as the eye goes round the sheet, every 5 degrees, and the last eight ways are kept: sheets with the same marks share one `MarkRings`, each seen from its own side. If the due mark can't be seen from the eye, an arrow on the near edge shows which way to turn the sheet. `drawDents` draws the dents alone. The three pictures are the calling mod's.
