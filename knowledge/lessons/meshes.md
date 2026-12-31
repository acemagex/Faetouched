---
title: "Lessons: Meshes & Shapes"
summary: "Path-scoped traps in working out and drawing shapes of our own: pictures on faces, the way a face points, and the world a block to be drawn lies in."
kind: reference
status: active
updated: 2026-12-31
covers:
  - suite/**/client/**
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/client-drawing.md
---

# Lessons: Meshes & Shapes

Loaded on demand when working on matching paths (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Light, shader packs and hidden clients are in [Client Drawing](client-drawing.md). Remove a lesson only with the author's approval.

- **A face whose corners all lie on one edge of the picture shows the picture beside it:** the rim of Anneal's plate took u or v of exactly 0 or 1 for all four corners and drew specks of other textures. Set such a face a little inward. A grid bent into a disc has a second trap: at its four corners both edges run in one line, so the way a point faces comes from the squares' diagonals. (2026-12-31)
- **`Vec3.normalize()` gives zero for anything shorter than 1e-4:** the way a plate's metal faces came from two steps of 0.002, whose product is 4e-6 long, so every mark had no width and good blows would have counted as dents. Divide the steps by their length first. With no build allowed, the same sums in plain Node, the game's limit included, show such a thing at once. (2026-12-31)
- **A client's block entity is not always in the player's level:** Create's `VirtualRenderWorld` says `isClientSide` but is no `ClientLevel`; Immersive Portals keeps one per dimension. Key what is shown by dimension and place; after a respawn show it again (Heddle clears scenes). (2026-12-30)
- **`net.minecraft.client.ScrollWheelHandler` is not in 1.21.1** (a build of Trellis stopped on it): the game counts part steps of the wheel inside `MouseHandler`, and a listener of `InputEvent.MouseScrollingEvent` that cancels it must add them up itself (Trellis's `WheelInput`). (2026-12-31)
