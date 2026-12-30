---
title: "Heddle Scenes: Bodies of Cells"
summary: "Drawing.Body: a CellGrid workpiece drawn solid, its guide, how the server's grid and a client's own chips stay in step."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/CellGrid.java
depends_on:
  - suite/heddle/docs/scenes-props-and-drawings.md
---
# Bodies of cells (0.13.0)

For mod authors. The scene, its anchors and poses are in [scenes-props-and-drawings.md](scenes-props-and-drawings.md).

A `Drawing.Body(key, at, pose, cells, guide, look, pick)` is a workpiece drawn solid: a `CellSnapshot` (a `CellGrid` as it stood: identity, version, cells) at an anchor, posed as a prop is (one cell is `1 / resolution` of a model unit; the pose's pivot is in model units, so `PropPose.DEFAULT` stands a one-block-wide body's floor centre on the anchor), one quad for each cell face open to the air, textured from two block-atlas sprites (`BodyLook`: the side, its grain along y, and the ends; atlas names such as `minecraft:block/stripped_oak_log`, not texture paths) and lit face by face. An optional `guide` (a `CellMask` of the same size: the staff inside the wood) is shown as the player's `guide_mode` says (x-ray by default) and drawn in the look's colour where it is uncovered. A scene holds at most `Scene.MAX_BODIES` (4); its 64 KiB byte check governs their size (a 1 by 2 by 1 log at 16 a block is 1 KiB of cells, 1 KiB of guide).

- **The server holds the truth** in a `CellGrid` (mutable, one thread) and sends a `snapshot()` in the scene once, then each `CellChanges` in its own message. A client hands a change to `SceneHandle.body(key)`'s `BodyHandle.apply`; it is refused when it names another grid or version, and then the client's mod asks its server for the whole grid again.
- **A client's own chips** go to `BodyHandle.predict`: drawn and picked as gone at once, until the server's change confirms them or a second passes.
- **Putting the scene again** keeps the client's grid and predictions for a body only when the put's snapshot has the same identity and version; a new workpiece (a new grid, even of the same size) replaces it.
- **Drawing** (`body_draw` in `heddle-client.toml`): `buffer` (default) keeps each body on the graphics card, rebuilt only when its drawn cells, its light (read every 4 ticks), the guide mode or the vertex format change, drawn as the game draws a terrain section (vertices relative to the anchor, the anchor's place less the camera as the shader's section offset), so the game's fog falls on it as on the blocks beside it; `immediate` writes every face each frame as the second trial did. A body riding an entity turns every frame, so it is always drawn the immediate way. A body's drawing failure stops that body alone. Bodies cast no shadow under a shader pack (Iris fires no stage event in its shadow pass).
- **Riding:** on an entity point a body turns with the entity's frame, which on a living mob also pitches with its head.
