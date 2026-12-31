---
title: "Heddle Scenes: A Bent Sheet"
summary: "A sheet of metal, cloth or hide as a grid of points (0.34.0): its form on both sides, what the crosshair meets on it, and how a client draws it."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/Sheet.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/client/SheetMesh.java
---

# A Bent Sheet (0.34.0)

A block model has flat faces and a fixed form. `Sheet` is for what bends: a grid of up to 32 by 32 fields, whose points a mod places as it likes. It is plain data, the same on the server and the client.

| Call | Gives |
|---|---|
| `Sheet.of(across, along, thick, shape)` | A sheet of so many fields. `shape.at(u, v)` places the point at `u` across and `v` along, each from 0 to 1, in blocks |
| `point(i, j)`, `normal(i, j)`, `bounds()` | A corner of the grid, the way it faces, and the box round all of it |
| `at(x, z)` | The spot over that place in the sheet's own frame: its point and the way it faces; empty beside the sheet |
| `toward(other, share)` | The form part of the way to another sheet of the same grid, for a bend seen as it happens |
| `CODEC`, `STREAM_CODEC` | Its stored and its sent form |

`thick` is for the eye: the underside is drawn that far below, and picking meets the upper side.

**`at` wants one height for each place.** A sheet that folds back over itself can be drawn and picked, but `at` then gives only the highest place.

## The Crosshair on It

`new PickShape.Surface(sheet)` is a pick shape as any other ([Picking](scenes-picking-and-effects.md)), in its volume's posed frame. The ray is held against the triangles themselves, from both sides, so a hollow is met where it is seen. The form lies in the scene, so put the scene again when the sheet bends.

To learn the exact place on the server, anchor the volume at an `Anchor.ZonePoint`: a point on a block's face is brought onto that face's plane.

## Drawing It

`SheetMesh.of(sheet)` works out its corners once; the picture lies once over the whole sheet, above and below. Keep it for as long as the sheet stays the same, and call `draw(pose, vertices, sprite, argb, light)` each frame.

`patch(x, z, radius, turn, lift)` gives a small square picture that follows the bend, for a mark, a stain or a dent. `patch(x, z, right, down, lift)` gives one that is longer one way than the other. Draw it with a see-through render type.

Neither puts anything into a scene. A mod draws its sheet in a block entity's or an item's own renderer. Anneal's [plates](../../anneal/docs/plates.md) use all of this.
