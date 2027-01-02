---
title: "Effluvia Architecture"
summary: "The service that runs the gas, the cloud block and its face hiding, the cells the engine reads and writes, wakes, and each chunk's saved gas table."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/**
relates_to:
  - suite/effluvia/docs/gear.md
  - suite/effluvia/docs/testing.md
---

# Effluvia Architecture

Open gas is real blocks. Each gas has one cloud block with 1 to 8 layers, and the blocks are the truth about where gas is. Beside them each chunk keeps a small table of what a block state cannot hold.

| Package | Holds |
|---|---|
| `api/` | `EffluviaApi`: `cloud(rising, tint, light)` makes a cloud block for a pack script to register, `collector`, `blankFilter` and `imprintedFilter` make the [gear](gear.md), `giving` and `seep` the [blocks of the land](land.md), and `gasAt`, `layersAt`, `add` and `take` work on the gas in the world, by the id of its file. For fans, nozzles and vents: `cellAt` says what a cell is (`GasCell`), `roomAt` how much fits, `move` puts gas into exactly one cell or a collector, `hold` and `release` keep it in place, `gasOf` names the gas of a tank's fluid, `rises` says which way it goes |
| `compat/kubejs/` | The object `Effluvia` in server scripts: the same calls on gas, with nothing but numbers and strings; its [typings](../typings/effluvia.d.ts) |
| `compat/qualia/` | Qualia's [values of gas](values.md), loaded only with Qualia |
| `compat/jade/`, `compat/emi/`, `guide/` | The [lines and pages](viewers.md) of Jade and EMI, loaded only with those mods, and what the pages say |
| `cloud/` | The block, its face hiding (`CloudFaces`), the wakes it gives (`Wakes`) and whom it tells of who is inside (`Insides`). A body smaller than normal is inside only where the layers of the block reach it: heavy gas lies at the block's foot, light gas under its top |
| `engine/` | The [engine](engine.md), with `CellAccess` and `Surroundings`, which it works through: no Minecraft types, so it runs in a plain test |
| `data/` | What the [data files](data-formats.md) say (`Definitions`) and their reader, which asks the game for names only through `GameNames` |
| `world/` | What runs it all (`GasService`), what gas does to a living thing inside it (`CloudEffects`), `CellAccess` over cloud blocks (`WorldCells`), what reactions read and do in the world (`WorldSurroundings`), the chunk attachment (`GasTable` with its `GradeTable`, `ChunkTables`), who knows the [values of gas](values.md) (`Gradings`), the loading of data files (`GasData`) and their way to a client (`SharedData`) |
| `gear/` | [Collectors, filters, detectors and sensors](gear.md); what a mask keeps off is in `CloudEffects` |
| `land/` | [Blocks that give off gas, seeps and pockets](land.md) in the world |
| `rig/` | The [test rig](testing.md#the-test-rig): what stands where (`RigPlan`, `Chamber`, on ids alone, so a plain test runs every chamber), its builder (`Rig`) and its commands |
| `client/` | The translucent layer and the tint of every registered cloud block, and the collector's screen |
| `test/` | Test clouds and `/effluvia test ...`, only under `-Deffluvia.test=true` |

## Moving Gas from Another Mod

One step of a fan or nozzle, from one cell to the next. `level` is a `ServerLevel`, `from` and `to` are `BlockPos`:

```java
final GasCell cell = EffluviaApi.cellAt(level, from);
if (cell.kind() == GasCell.Kind.GAS && EffluviaApi.move(level, from, to, cell.layers()) > 0) {
    EffluviaApi.hold(level, to, ticks);
}
```

- **`move`** returns the layers that moved, 0 to 8. What has no room stays at `from`. The way between the two cells is not looked at, so check it with `cellAt`: `OPEN` and `THROUGH` let gas by, `BLOCKED` doesn't.
- **`hold`** keeps gas from rising or sinking out of the current. Hold a little longer than the time to the next step; the gas goes on by itself when the hold runs out.
- **`roomAt`, `add` and `rises`** take the ID of a gas and throw `IllegalArgumentException` for one that Effluvia does not run. Every call throws `IllegalStateException` before Effluvia has loaded.

## The Service

`GasService` holds one `GasLevel` for each level and hands the engine the world:

| Event | What it does |
|---|---|
| End of the server tick | Takes up a new data load, sorts the chunks, lets go of what was held until now, ticks the engine, then sensors and detectors, writes the table of each chunk whose waiting cells or values changed |
| Start of the server tick, server stopping | Writes those tables again: players' packets come in between two ticks |
| Chunk loaded, unloaded | Puts the cells of its table back to wait, and the values back on its clouds, reading no other chunk; lets go of all that waits there |
| Block broken by a player, or placed by an entity | Wakes all gas whose next move could differ, also gas that does not touch the block |
| Explosion | `GasLevel.exploded`; the cells it gives back are taken out of the blast |

- **Which engine runs a gas follows from who made its cloud block.** Only gases whose block came from `EffluviaApi.cloud` are run, and only reactions that name no other. There is no switch to forget.
- **A data load** makes a new `GasLevel` out of the old one at the next tick, when the new tags are in place too. All that waits, lies still, is held or was poured in goes on. Gases may be numbered anew, so ask `GasService.of` each time and keep no `GasLevel` or gas number.
- **Another mod's code cannot stop the tick:** a block that throws when it is told of a change beside it, or anything that throws in an explosion or at a vibration, is logged once for each cause (`Writes`).
- **Not saved:** how long a cell has lain still, which cells a blast has set alight, holds, and gas poured in that has not appeared. After a restart a settling cell starts its wait again, a chain of explosions ends, and a pipe end loses up to 124 mB. A cloud first woken by the very tick that unloads its chunk sleeps until a random tick finds it.

## Heddle's Medium

`GasMedium` (`effluvia:gas`) answers [Heddle's medium interface](../../heddle/docs/medium.md), so another mod emits and reads gas without naming Effluvia.

- **Emitting** takes whole layers of 125 mB into the cell, then the cell ahead of it, then its four sides. The rest stays with the emitter. A fluid that is no gas here is refused.
- **Reading** gives the cell's gas as its fluid, with `stored` false. Of a stack's data a cell keeps [Qualia's values](values.md) and nothing else.
- **`simulating`** says yes where chunks tick, if Effluvia runs any gas at all.
- **It registers only where a cloud block of Effluvia's exists.** Heddle asks a Java engine instead of a script engine, for the whole run, so beside a pack script that still runs its own clouds this one would refuse every gas.

## The Cloud Block

- It can be replaced, has no shape and no collision, drops nothing, and is destroyed by pistons and explosions. Flowing water and lava stop at it. It gives its gas's light.
- The mod registers no gas of its own. A pack script does, under its own namespace: `e.createCustom(id, () => EffluviaApi.cloud(...))`. The property is vanilla's `layers`, so a world saved with another block class under the same ID and property loads unchanged.
- **Faces between two cells of one gas:** a side face is hidden when the cell beside it has as many layers or more. The face the gas rests on is hidden against a full cell, and the open face is hidden only when this cell is full. Everything goes through `skipRendering`, which vanilla, Sodium 0.8.15 and More Culling 1.0.11 all ask first. Clouds never hide the faces of other blocks.
- **From inside, the view is tinted** (`client/GasView`, `GasViewDraw`), since a body of gas has no faces in it. The colour and cover are the mean of the cloud's own texture (its model's `particle`) in the gas's tint, about as bright as the light there; one layer tints about 40% of what eight do. As the eye goes through a face, the tint takes over what that face covered, so the edge makes no jump; every other change eases. It is drawn once the level is finished, after a shader pack's last pass, and with the interface hidden too.

## Cells

A cell is one number: gas index times 16 plus layers, or `AIR` (-1), `BLOCKED` (-2), `PERMEABLE` (-3). A chunk that is not ticking reads as `BLOCKED`, so gas never leaves for a place where it would not move.

**Nothing waits for a chunk.** `shouldTickBlocksAt`, `isLoaded` and `hasChunkAt` say yes for a chunk that is still being made, and `getBlockState` then holds the server until it is done, for seconds at a time while many chunks are made. `ReadyBlocks.at` asks `isPositionTicking` instead: yes only once the chunk and the eight around it are made. Until then the chunk is blocked, also during its own load event. The eight count because a write makes the game read the blocks beside it. Look at a cell through `ReadyBlocks` before reading or writing there, and keep anything that reaches further (an explosion, a bleaching radius) under 16 blocks.

Writes use block update flags 3 when a cloud appears or goes, and 18 (clients only, no neighbour updates) when only its layers change.

## Wakes

A cloud reports a change to `Wakes`, and so to the engine, when it is placed, when a neighbour changes, and on a random tick (which finds clouds the engine lost track of). `Wakes.quietly` mutes this during the engine's own writes: the engine already knows about them. A change by a command, or a block a mob breaks, wakes the clouds beside it and no others: no event tells of it. Of a door or a bed, the event names the first block.

## The Gas Table

`effluvia:gas` is a chunk attachment: the cells that wait for an update in rising order, the game time each is due, and the [values](values.md#saving) of gas that is not plain. A listed cell with no cloud is to be ignored on load.

**Three rules, because C2ME writes an unloading chunk's attachments on another thread, reading them live:**

1. A `GasTable` never changes. A change makes a new one and replaces it with `ChunkTables.write`, which also marks the chunk for saving.
2. The attachment is never removed. An emptied table stays attached and is left out of the save. Removing it could break the write in progress, and NeoForge then logs the error and drops the chunk's attachments.
3. A table is written only to a chunk just fetched from its level, never to one kept from an earlier tick. Replacing a table is safe at any moment, but putting in the first one during that write breaks it as removing one does.

Writing the table every tick is cheap: about 1 microsecond for a chunk with 64 waiting cells, 17 for 1,024 and 75 for 4,096 (plain Java, outside the game; the row `tablecost` times it in the game), against 2 to 4 milliseconds for 1,000 moves of cloud blocks. Cells with a [grade](values.md) are put in order and compared too, those at rest included. The order comes from counting the cells (`GasTable.ranks`): sorting took six times as long. So the service writes the table of each changed chunk at the end of every tick, and does not wait for the chunk to save. Do not listen to `ChunkDataEvent.Save` for that: C2ME checks for listeners of that event and saves differently when there is one.
