---
title: "Effluvia Architecture"
summary: "The cloud block and its face hiding, the cell interface the engine reads and writes through, wakes, and the saved gas table of each chunk."
kind: spec
status: active
updated: 2026-12-23
covers:
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/**
relates_to:
  - suite/effluvia/docs/testing.md
---

# Effluvia Architecture

Open gas is real blocks. Each gas has one cloud block with 1 to 8 layers, and the blocks are the truth about where gas is. Beside them each chunk keeps a small table of what a block state cannot hold.

| Package | Holds |
|---|---|
| `api/` | `EffluviaApi.cloud(rising, tint, light)`, which makes a cloud block for a pack script to register, and its `CloudLook` |
| `cloud/` | The block, its face hiding (`CloudFaces`) and the wakes it gives (`Wakes`) |
| `engine/` | The [engine](engine.md), with `CellAccess` and `Surroundings`, which it works through: no Minecraft types, so it runs in a plain test |
| `data/` | What the [data files](data-formats.md) say (`Definitions`) and their reader, which asks the game for names only through `GameNames` |
| `world/` | `CellAccess` over cloud blocks (`WorldCells`), what reactions read and do in the world (`WorldSurroundings`), the chunk attachment (`GasTable`, `ChunkTables`), and the loading of data files (`GasData`) |
| `client/` | The translucent layer and the tint of every registered cloud block |
| `test/` | Test clouds and `/effluvia test ...`, only under `-Deffluvia.test=true` |

## The Cloud Block

- It can be replaced, has no shape and no collision, drops nothing, and is destroyed by pistons and explosions. Flowing water and lava stop at it. It gives its gas's light.
- The mod registers no gas of its own. A pack script does, under its own namespace: `e.createCustom(id, () => EffluviaApi.cloud(...))`. The property is vanilla's `layers`, so a world saved with another block class under the same ID and property loads unchanged.
- **Faces between two cells of one gas:** a side face is hidden when the cell beside it has as many layers or more. The face the gas rests on is hidden against a full cell, and the open face is hidden only when this cell is full. Everything goes through `skipRendering`, which vanilla, Sodium 0.8.15 and More Culling 1.0.11 all ask first. Clouds never hide the faces of other blocks.

## Cells

A cell is one number: gas index times 16 plus layers, or `AIR` (-1), `BLOCKED` (-2), `PERMEABLE` (-3). A chunk that is not ticking reads as `BLOCKED`, so gas never leaves for a place where it would not move.

**Nothing waits for a chunk.** `shouldTickBlocksAt`, `isLoaded` and `hasChunkAt` say yes for a chunk that is still being made, and `getBlockState` then holds the server until it is done, for seconds at a time while many chunks are made. `ReadyBlocks.at` asks `isPositionTicking` instead: yes only once the chunk and the eight around it are made. Until then the chunk is blocked, also during its own load event. The eight count because a write makes the game read the blocks beside it. Look at a cell through `ReadyBlocks` before reading or writing there, and keep anything that reaches further (an explosion, a bleaching radius) under 16 blocks.

Writes use block update flags 3 when a cloud appears or goes, and 18 (clients only, no neighbour updates) when only its layers change.

## Wakes

A cloud reports a change to `Wakes` when it is placed, when a neighbour changes, and on a random tick (which finds clouds the engine lost track of). `Wakes.quietly` mutes this during the engine's own writes: the engine already knows about them. Nothing listens yet.

## The Gas Table

`effluvia:gas` is a chunk attachment: the listed cells in rising order, and the game time each is next due. A listed cell with no cloud is to be ignored on load.

**Three rules, because C2ME writes an unloading chunk's attachments on another thread, reading them live:**

1. A `GasTable` never changes. A change makes a new one and replaces it with `ChunkTables.write`, which also marks the chunk for saving.
2. The attachment is never removed. An emptied table stays attached and is left out of the save. Removing it could break the write in progress, and NeoForge then logs the error and drops the chunk's attachments.
3. A table is written only to a chunk just fetched from its level, never to one kept from an earlier tick. Replacing a table is safe at any moment, but putting in the first one during that write breaks it as removing one does.

Writing the table every tick is cheap: about 2 microseconds for a chunk with 4,096 listed cells, against 2 to 4 milliseconds for 1,000 moves of cloud blocks. So there is no need to write it only when the chunk saves. Do not listen to `ChunkDataEvent.Save` for that: C2ME checks for listeners of that event and saves differently when there is one.
