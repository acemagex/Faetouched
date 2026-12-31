---
title: "Heddle Scenes: Weaves"
summary: "Drawing.Weave: one small model per place in rows, such as the rings of a sheet of mail, drawn as one thing and changed row by row."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/Weave*.java
depends_on:
  - suite/heddle/docs/scenes-props-and-drawings.md
---
# Weaves (0.35.0)

For mod authors. The scene, its anchors and poses are in [scenes-props-and-drawings.md](scenes-props-and-drawings.md).

A `Drawing.Weave(key, at, pose, columns, stagger, models, places)` is many small models in rows, drawn as one thing: a sheet of rings, a floor of tiles, a net. As props they would each take one of a scene's 64 places and be written anew every frame.

| Part | What it is |
|---|---|
| `at` | An anchor on a face, in a zone or free. Never one on an entity |
| `pose` | As a prop's: one place is one model unit wide and deep, so `scale` is a place's size in blocks. Columns run along x, rows along z, and y points out of the sheet |
| `columns` | 1 to 64. The rows follow from the number of places: 1 to 64 as well, at most 1,024 places in all |
| `stagger` | How far each second row is shifted against the others, in places: 0 for a grid, 0.5 for rings and bricks |
| `models` | 1 to 8 model files of `models/heddle_prop/`, each drawn within one place (a model's 16 units are one place) |
| `places` | One byte a place, row by row: the index of its model, or `Weave.NONE` for nothing |

`Weave.flat(...)` lays one with its middle on the anchor. `withPlaces` gives the same weave with other models in its places: put that as a drawing (`SceneHandle.putDrawing`) for each change. A scene holds at most `Scene.MAX_WEAVES` (8).

```java
Drawing.Weave sheet = Drawing.Weave.flat("sheet", at, 12, 0.8F / 12, 0.5F, List.of(OPEN, CLOSED), places);
handle.putDrawing(sheet.withPlaces(next));
```

**Keep a model's faces level** with the sheet. A face that leans is seen edge-on, and so not at all, from one side: at 22.5 degrees by whoever stands 2.4 times as far to that side as above it, which is the next block over at a table. To let rings overlap without flickering, draw each as two level halves, one a unit or two above the other, and give no two models the same heights.

## How it is drawn

- **On the graphics card:** all rows lie in one buffer, but the row that changed last has a small one of its own. So a run of changes in one row builds that row alone; the first change in another row builds the rest once more. A weave that does not change builds nothing.
- **As blocks are:** in the game's cut-out type (`RenderType.cutout()`), lit by the light at its anchor (read every 4 ticks) and shaded face by face, with the game's fog on it. Every weave in sight shares one set-up of that type.
- **Never with shrunken textures** (`cutoutMipped`): the average of a thin ring's picture lies under that type's alpha limit, so whole rows are gone from three blocks away or seen at a flat angle. From far off the picture is a little grainy instead.
- **Left out** past 64 blocks and outside the view. A resource reload, or a shader pack switched on or off, builds every weave anew.
- **No shadow** under a shader pack, as for [bodies of cells](scenes-cell-bodies.md).
- **It can't be picked.** Give the scene a pick volume of its own over it.
- A weave that throws is left out by itself until its scene is removed; the log says so.
