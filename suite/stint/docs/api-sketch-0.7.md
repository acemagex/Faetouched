# Stint 0.7.0: carving and tracing (the signatures sketch, additive)

On paper first: what backlog item B-184 (segment 15 of the systems suite) builds. The author's words and choices are in Stint's contract (`knowledge/apis/suite-stint.md`): "Carving and tracing, on paper", "After the second trial", "Before segment 14" (his answers 90 to 100) and both "Before segment 15" sections. Heddle 0.13.0 (B-178) holds the library half: `CellGrid`, `CellMask`, `CellSnapshot`, `CellChanges`, `Drawing.Body`, `BodyHandle`, `ChipOutline`, `PickShape.Cells`, `CellChip` in held samples, `CellReplay`, `CellWorld`, `CellShapes` (`suite/heddle/docs/api-sketch-0.13.md`). This page says what Stint adds on top.

**Revised after an analyst's check (2026-12-14, before the build was committed).** Its findings, and what changed here and in the build (sections below are the revised text):
- **There is no `heddle:block` kind** (Heddle's kinds are `block_blob`, `zone`, `entity`): a workpiece's target file is `{ "kind": "heddle:block_blob", "blocks": "stint:workpiece", "max_size": 1 }`, so two workpieces side by side are one blob too large and refused.
- **Colours are numbers** in Stint's data (signed or unsigned), never hex strings; the example below is fixed.
- **The replay removes cells from the grid itself:** the step replays on the workpiece's own grid and then tells the block entity of the change (`changed(CellChanges)`), never removing them a second time.
- **A workpiece was drawn only while a carve step was open:** every loaded workpiece is now drawn by the client half in a scene of its own (`stint:workpiece`, a body with no guide and no pick), swapped for the carve step's scene while one shows (driven by the block entity's load and unload on the client).
- **The block's outline hid a chip just predicted** (the picker needs the body's hit to agree with the block's outline): on a client the outline shape is the cells less that client's predictions (collision stays the server's cells), and the drag rule keeps the remembered pair while predictions wait, so a face uncovered under the crosshair is not taken when the server's word lands. Stint re-picks with `PickShape.Cells.clip` itself, never Heddle's internal picker.
- **Block properties:** `forceSolidOn` (a dynamic shape is otherwise read as not solid: water would wash a workpiece away), `pushReaction(BLOCK)`, `isPathfindable` false, a constant shade brightness (no block entity read off-thread for ambient occlusion); a loot table path kept (no `noLootTable`), so a pack can give one.
- **Block resolution:** Stint's own touch guard refused a suite break of a held member; it now lets the record's holder break with the cause `stint:carve`. Drops are collected and thrown away (consumed). A carved member leaves the record's target through a new context method, `StepContext.dropMembers` (additive: only Stint implements the interface), so the blob's still-there check and the harvest see only what is left; the step keeps the members as they were in its state (and sends them in its shown data). The client's cells volume is anchored on the member nearest the player, its pose's offset keeping the grid in place, because Heddle checks a sample's reach at its anchor's face. A blob whose box passes `CellGrid`'s caps is refused in `ready`; at block resolution the replay allows 20 chips a second, not 200.
- **A replaced workpiece** (a new grid identity under the step) no longer fails the step (which with `fail_stint` would have left remains and consumed the new block): carving goes on on the new one, logged. A workpiece already missing guide cells is refused in `ready` ("already ruined").
- **Remains:** not consumed when a handler of the failed event began a new stint on the target; a zone's disturbance also ends a stint failed, with no player, so its remains drop at the zone's corner; consume with no player uses `destroyBlock` with no drops. Items in `remains` are read as IDs and looked up when given (an unknown item is logged and left out), since the readers stay free of the game's registries.
- **Tracing:** face volumes come from points and from each segment sampled every half block; while a stroke is held the volumes stay as they were (a pressed volume dropped from a re-chosen set would cancel the stroke) and only the stroke's ribbon changes; an off-path sample breaks the run (the next on-sample joins nothing before it); a sample that has not moved half a tolerance from the last one counted in its stroke is not counted (holding still does not raise accuracy); entity targets are refused in 0.7.0 (the paths are fixed in world coordinates); the deadline is overridden to fail with the coverage so far; quantised points are packed into byte arrays (NBT has no short array), within 63 blocks of the origin.
- **The rows:** a stand-in is never ticked, so the player's collision is shown with `Entity.move`; mobs (silverfish with no AI) and items are real entities on a floor near the spawn, where chunks tick; block resolution gains a row carried to completion with a leave-and-touch-again, and a ruin row of its own.
- **Narrowed Heddle ask 1:** a sample on a body loses only its coordinate along the anchor's normal (the top face of the block below: its height), not the whole point.

**Where it starts:** `task/B-184` branches from `main` at `56e5cf75`: Stint 0.6.0, Heddle 0.13.0 (both installed). Heddle 0.14.0 (planing, B-183) is being built beside this; nothing here waits on it (section 7).

**Not here** (the brief's point 4, and what waits): the tracing station's view (the staff turned by quarter turns, the view zoomed; the author's verdict on the third trial, B-177, is not in); carving on the felled log entity (woodcutting, C22); Cantrip's broken staff, its recipe and fuel value, and the stave data (segment 16); a workpiece more than one block in size (section 2.6).

## 0. The version rule, and what is additive

- **Stint 0.7.0.** Its public `api` only gains: one new method on `RegisterStintEvent` (`tracePath`), one new interface (`TracePathSource`), one new interface `Workpieces` reached through `StintApi.workpieces()`, one new record (`TracePoint`), and one new method on `StepContext` (`dropMembers`; the interface is implemented by Stint only, so it may gain methods, as its page says). Nothing is removed, renamed or given a new required argument; no frozen enum gains a constant. `StepType` and `StepClient` are unchanged.
- **Heddle** `versionRange` moves from `[0.12,)` to `[0.14,)`: 0.7.0 calls 0.13.0's cell api and, once planing and the switch were taken in (sections 7 and 8), 0.14.0's `CellGrid.layer` and `TestSwitch`.
- **Data:** two step types (`stint:carve`, `stint:trace`) and one optional sequence key (`remains`) at the same `"format": 1`. A 0.6.0 Stint refuses a 0.7.0 file that uses them (unknown type or key), as any older reader refuses newer data; every 0.6.0 file loads unchanged.
- **Saved forms:** the record file's format does not move; the two new steps keep their state under their own `StepFormat` (format 1 each). The workpiece block entity's saved form is new (section 2.3).
- **Network:** Stint's own payloads do not change (`Payloads.VERSION` stays). A workpiece's cells travel in its block entity's vanilla update packet (section 2.4); a chip and a trace sample travel in Heddle's pick reports (Heddle's network version "6" is unchanged by this release).
- **One new block,** `stint:workpiece`, registered always (section 2), and **one test item,** `stint:test_remains`, registered only under `-Dstint.test=true` (section 5.4).

## 1. The shape in one paragraph

**`stint:carve`** chips a workpiece cell by cell around a guide named in its data. At `"resolution": 16` the workpiece is a placed `stint:workpiece` block: a block entity holding a 16 x 16 x 16 `CellGrid`, drawn by its step's client half as a Heddle `Drawing.Body` with the guide in x-ray, solid to players, mobs and dropped items exactly to the cell (`CellShapes`, the author's 96 A), and changed only by the server. At `"resolution": 1` the workpiece is the target's own real blocks (a blob), each block a cell, removed through Heddle's no-tool break. The player holds attack on the workpiece; the client half chips by the cube rule (1, 2x2x2, 3x3x3 by sneak and scroll) and the author's drag rule (93 A), sends the chips in Heddle's held samples and predicts them; the server replays them with `CellReplay` against its own grid. A chip that takes a guide cell fails the step at once, with no refusal and no warning before (94 A; "the player should be able to mess up their staff and ruin it without warning"); the step passes, scoring 1, once no cell outside the guide touches it ("until it is free"). **A failed stint can leave remains:** a sequence's `remains` names items (and Heddle outcomes run over them) given when the stint ends failed, and may consume the target (the author's 95: the broken staff; 101 A: Cantrip's item, in segment 16). **`stint:trace`** follows paths with the use button held: a path source named in data gives the paths (points in the target's frame; built-in `stint:points`; another source registered through the api, as the veins' web will be); the client draws the guide and the growing stroke, Heddle's held picks carry the samples, and the server judges each against the paths within a tolerance, keeping coverage and accuracy; the step passes when coverage reaches a share in data, scoring coverage times accuracy.

## 2. The workpiece block, `stint:workpiece`

### 2.1 Why a block of Stint's

The step runs "on a real placed workpiece block holding a cell grid" (the brief), and a block's collision shape must come from something every thread can read (`getCollisionShape` is asked by pathfinding and the client's movement prediction). A block entity on the block holds the grid; the target is that block. It is Stint's, not a test piece: Cantrip's carving (segment 16) and any other carving use it. Registered always (Heddle's `heddle:test_workpiece` stays Heddle's test piece).

- **Properties:** `strength(2.0F)` (as a log), `noOcclusion()`, `dynamicShape()` (no state caches a shape at load), `RenderShape.INVISIBLE` (drawn as a body by the carve step's client half, section 3.7), `SoundType.WOOD`, `ignitedByLava()` not set. No block item: a workpiece is placed by code (`Workpieces.place`, the test command), never from an inventory.
- **Loot:** none (no loot table file): a workpiece broken by hand gives nothing back. A pack may give it one under `data/stint/loot_table/blocks/workpiece.json` (a datapack override), which is also where a carving's success yield finds a stack to turn into a staff (section 6, the seam).
- **Its model:** a blockstate naming an empty model whose `particle` is `minecraft:block/stripped_oak_log` (a vanilla texture; no art made).
- **Light:** passes light (`propagatesSkylightDown` true, `getLightBlock` 0) while carved; a whole workpiece also passes it (simpler, and a body is lit face by face by Heddle from the light in front of each face).

### 2.2 The block entity

```java
// internal: dev.acemagex.stint.work.WorkpieceBlock, WorkpieceEntity
final class WorkpieceEntity extends BlockEntity {
    CellGrid grid();                      // the truth, server side; the client's copy, client side
    VoxelShape shape();                   // volatile, rebuilt at each change: CellShapes.blockShape(grid.mask(), 0, 0, 0)
    CellChanges carve(IntList cells);     // server: one change (one version step), shape rebuilt, saved, queued to send
    void reset(int resolution);           // server: a fresh full grid (a new identity), sent whole
}
```

- **A new workpiece is whole:** `CellGrid.full(16, 16, 16, 16)`. Its resolution is 16 in 0.7.0 (section 2.6).
- **Collision and outline shapes** are both `shape()`, exactly the cells (96 A; Heddle's test block found a coarser outline is hit first when aiming into a hollow, so the body could not be carved deeper). An empty grid gives `Shapes.empty()`, a whole one `Shapes.block()` (identity, as `CellShapes` returns them).
- **When the grid is emptied** (every cell gone, only possible by carving with an empty guide), the block stays as an empty shape until the stint ends; the harvest takes it.

### 2.3 Saved

`{ "cells": <CellGrid.CODEC> }` in the block entity's tag. A grid that does not read is logged once and the workpiece reads as whole (a new identity), so a corrupt save never crashes a chunk.

### 2.4 Sent: the whole grid and a short history of changes

Clients get the grid through the block entity's own vanilla paths, so a watcher needs nothing of Stint's sending (and a player who only sees the block, holding no record, still collides with it correctly, since the client predicts its own movement):

- **The chunk's data** (`getUpdateTag`): the whole grid. A player who starts watching the chunk gets it there.
- **Each change** (`level.sendBlockUpdated` after a change): the update packet (`ClientboundBlockEntityDataPacket.create(this, custom)`) carries `{ "cells": <whole grid>, "changes": [ <CellChanges.CODEC>... ] }`, the changes being those since the last packet was built (at most 64 kept; the packet drains them), so two changes in one tick are both in it.
- **The client** (`onDataPacket`, overridden): when it holds the same grid id and its version is the `from` of one of the ring's changes, it applies that change and the ones after it, in order (`CellGrid.apply`), and tells the carve step's client half each change (so a shown body keeps this client's predictions: `BodyHandle.apply`); otherwise it takes the whole grid (a new snapshot; predictions dropped). The whole grid is at most 512 bytes at 16 a block, so sending it each time costs little and makes a missed change harmless.
- **The client's shape** is rebuilt from its grid at each update, so movement prediction and the server agree (Heddle's `CellShapes` is the same pure function on both sides).
- **How the client half hears it:** a static listener the common class holds (`WorkpieceEntity.CLIENT_CHANGES`, a `BiConsumer<BlockPos, CellChanges>` set by Stint's client entry), so common code names no client class (rule 4).

### 2.5 The api: placing a workpiece

```java
// dev.acemagex.stint.api, since 0.7.0
/** Stint's workpiece block, for a mod that turns something into a workpiece (Cantrip's carving, segment 16). Implemented by Stint only. */
public interface Workpieces {
    /** Places a whole workpiece at pos (replacing what is there, as setBlock does); false if pos is not loaded or the block would not place. */
    boolean place(ServerLevel level, BlockPos pos);
    /** Whether the block at pos is a workpiece. */
    boolean is(BlockState state);
    /** A workpiece's cells as they stand (a copy), or empty if pos holds none. */
    Optional<CellSnapshot> cells(Level level, BlockPos pos);
}
// StintApi gains: static Workpieces workpieces();   (its Services gains a default-free method: StintApi.Services is implemented by Stint only)
```

A target file finds workpieces like any block: `{ "kind": "heddle:block_blob", "blocks": "stint:workpiece", "max_size": 1, ... }`.

### 2.6 One block, in 0.7.0

A workpiece is one block (16 x 16 x 16 cells, 4,096). The author's staff stands in a 1 by 1 by 2 log; a two-block workpiece needs either a block entity that spans blocks (a lead block holding the grid, a part block taking its shape from the lead at an offset, and a touch on the part finding the lead's record) or the felled log entity (woodcutting, C22). Neither is built here; the placeholder staff in the test data fits one block (the trial's staff scaled into 16 cells of height). Named in the report as a follow-up for the plan session: which way, before Cantrip's staves.

## 3. `stint:carve`

### 3.1 Settings

<!-- schema: none (a step's settings; on this page) -->
```json
{ "id": "carve", "type": "stint:carve", "on_fail": "fail_stint",
  "settings": { "resolution": 16,
                "guide": { "boxes": [[7, 1, 7, 9, 14, 9], [6, 14, 6, 10, 15, 10], [5, 5, 5, 11, 6, 11]] },
                "look": { "side": "minecraft:block/stripped_oak_log", "end": "minecraft:block/stripped_oak_log_top", "guide_colour": 4293439552 } } }
```

| Setting | Default | Meaning |
|---|---|---|
| `resolution` | required | `16`: the target is one `stint:workpiece` block, its cells 1/16 of a block. `1`: the target's own blocks are the cells (a kind with members: `heddle:block_blob`). Nothing else in 0.7.0 |
| `guide` | required | The cells to keep (the staff): `{ "boxes": [[x0, y0, z0, x1, y1, z1], ...] }`, each box half-open in cells of the grid's frame (at 16: 0 to 16; at 1: blocks from the members' lowest corner, section 3.3), at most 32 boxes; and/or, at resolution 1 only, `{ "blocks": <block ID or #tag> }`: the members of those blocks. The two together are their union. A guide with no cell is refused when the step begins (`ready`: "nothing to carve around"); at load only the forms are checked, since the grid's size is known only at the target |
| `look` | stripped oak, the trial's gold | Resolution 16 only: the body's two sprites (atlas names) and the guide's ARGB colour (a number, signed or unsigned, as Stint's colours are). A look: no row watches it |

`on_fail` offered: `count_as_missed`, `end_with_score`, `fail_stint` (the author's design is `fail_stint`: the stint ends failed; the other two let a pack's data carry on after a ruin). Never optional (a required step only: refused at load), takes no input count of its own (an `input` is allowed and drawn as any step's), not time-gated by default (a `length` is allowed).

**Load checks** (`Readers`): resolution 1 or 16; boxes of six whole numbers, each `0 <= lo < hi <= 16 * 4` (the bound at 16 is 16; at 1, 64, the blob ceiling's side); `blocks` only at resolution 1; `look` only at 16; at most 32 boxes; unknown keys refused.

### 3.2 State

```java
// internal: dev.acemagex.stint.step.CarveStep.State, format 1
record State(long grid, int guideCells, int lost, int chips, long removedMembers) { }
```

- `grid`: at 16, the workpiece's grid id when the step began. A replaced workpiece (a new id under the step) does not fail it: carving goes on on the new one, logged (no ruin, no remains). At 1: 0.
- `guideCells`: how many guide cells there were at begin (for the shown data).
- `lost`: guide cells chipped away (0, or the count of the ruining change).
- `chips`: chips kept.
- `removedMembers` (resolution 1): a bit per member index (at most 64 members, Stint's blob ceiling), set when a member block was carved away. At 16: 0.

### 3.3 The grid at each resolution

- **16:** the workpiece block entity's grid (2.2). The guide is a `CellMask` of the same size from the boxes. Its frame: cell (x, y, z) is the block's (x/16, y/16, z/16) corner, world axes, no turn.
- **1:** a grid built from the members as they were when the step began (kept in its state) each time it is needed: its box is the members' bounding box (at most 64 a side); a cell is solid while its member is in the record and its bit in `removedMembers` is clear **and** the block there is still the member's own block, as recorded when the step began (an outside change, a player mining a member by other means, counts as removed but never as a chip: it does not ruin, and it is not the step's). Cell (x, y, z) is the block at the box's lowest corner plus (x, y, z). The guide is the boxes in that frame, unioned with the members matching `blocks`. Its identity is fixed per record (the record's identity hashed), its version 0 (no client or replay reads it), so `CellReplay` and the client agree on what they look at.

### 3.4 The cube rule and the drag rule

Both are Stint's (the contract's table: "Cube chips, the drag rule ... Stint, segment 15"); Heddle's test handler has its own copies (`CarveCube`, `DragRule`, internal to Heddle), which Stint may not name (rule 2). Stint's are written from the same specification (api-sketch-0.13.md, 10.2) and tested against the same cases:

- **The cube** (`dev.acemagex.stint.step.Carving.cells(grid, chip)`, pure, common): a chip of size n at a cell and the face it was taken by (grid frame) takes the n x n x n cube going n cells into the material from that face, across the face's two other axes, an even size leaning toward the side of the cell the crosshair is on; every solid cell inside it, buried ones and guide cells included. The tag: bits 0 to 1 the size (1 to 3), bit 2 and bit 3 the lean along the face's first and second other axis (1: toward the lower side), as Heddle's test handler packs it, so the two agree cell for cell. Bit 4 makes the chip a plane (section 7, taken in): the layer through the aimed cell, at resolution 16 only (at 1 a plane is refused: it would break a whole layer of real blocks).
- **The drag rule** (`dev.acemagex.stint.client.CarveDrag`, client): on the press, chip the pair (cell, face) under the crosshair; each later frame with the button held, chip only when the pair under the crosshair differs from the one remembered and the ray moved since the last frame; after a chip, the pair now under the ray (picked again against the predicted grid) is remembered; on a frame with no chip, the pair under the crosshair is. So the face a chip uncovers under a still crosshair is not chipped; leaving it and coming back chips it (93 A); a sweep chips each new face once. Since 0.12.2 (B-204) every face the stroke has laid bare is skipped until the crosshair has been on it and left it, not only that one.

### 3.5 What the server does

- **`ready`:** at 16, the target is one block and it is a workpiece, and the guide has a cell inside the grid; at 1, the target has members and the guide has a cell among them. Otherwise a reason, and the step stays pending.
- **`begin`:** writes the state (the grid's id at 16, the guide's cell count). Resolves at once only if the workpiece is already free and whole round the guide (a guide with no wood round it: passes with 1).
- **Chips** reach the step from Heddle: Stint's pick handler for the scene `stint:carve` (`CarvePicks`) hears `SAMPLES` on the volume `"workpiece"` and hands each sample that carries chips to the record's open carve step as an act, through `Stints.act` (so the engine's checks apply: the actor holds the record's session, the step is open). The act (`CarveStep.Chips(stroke, PickSample sample)`, internal) is server-only (`clientActs()` false, as the beat's hits; its codec writes the sample with Heddle's stream codec, never read from a client).
- **The replay:** `CellReplay.replay(grid, sample, where, eye, reach, LIMITS, tally, chip -> Carving.cells(grid, chip))`, `where` from `HeddleApi.targets().cellWorld(server, target, at, pose, resolution)` with the step's own `at` and `pose` (3.7), never the client's; `reach` the player's block interaction range; `LIMITS` = `ReplayLimits(4, 200)` (Heddle's test handler's numbers: a 3x3x3 chip's reach plus one cell from the sample's hit; 200 chips a second), one `StrokeTally` per open stroke (player and stroke number), forgotten on `RELEASE` or `CANCEL`. Refusals are counted for the test log, never told to the player.
- **Applying it:** at 16, `WorkpieceEntity.carve(removed)`; at 1, each removed cell's block is broken through Heddle's no-tool break (`BreakRequest.of(stint:carve).noTool().anyDistance()`, drops not collected: carved material is consumed), its member bit set; a block that will not break (protected, unbreakable without the guard's leave) stays and its bit stays clear, so a later look finds it solid.
- **Ruin:** when the removed cells include a guide cell, `lost` is set and the step fails at once with score 0 (`ctx.fail(0)`): the sequence's `on_fail` decides what follows. Nothing is told before; the stint's ending is the only word (its end message, as any failed stint's).
- **Free:** after a change that ruined nothing, when no solid cell outside the guide shares a face with a solid guide cell, the step passes with score 1. (All guide cells are still there, so this is exactly "no cell outside the pattern is connected to it".) A guide cell exposed to the outside of the grid counts as free on that side.
- **A target changed under it** (resolution 16): when the workpiece's grid id is no longer the state's (a workpiece placed again over it), carving goes on on the new one, logged; never a ruin, so no remains and nothing consumed.
- **Leaving** (`left`): the step waits as it is; the stroke's tally is dropped.

### 3.6 Shown data (at most 4 KiB, as every step's)

`{ "res": 16 | 1, "guide": <boxes as an int array, 6 a box>, "guide_blocks": [<member indices>] (res 1 only), "look": {...} (res 16), "lost": n, "chips": n }`. At its bounds (32 boxes, 64 member indices): about 1 KiB. The grid is never in it: at 16 it is the block entity's; at 1 it is the members and the world.

### 3.7 The client half (`CarveClient`)

While this client's player holds a record whose carve step is open:

- **At 16:** a scene `stint:carve` on the record with one `Drawing.Body("workpiece", at, pose, cells, guide, look, Optional.of(HOLD on ATTACK))`, `at` = `Anchor.Face(pos.below(), UP, 0.5, 0.5)`, `pose` = `PropPose.DEFAULT` (the grid's corner at the block's corner, as Heddle's test block stands its body: the face frame of UP is x along +x, y up, z along +z, so the grid's axes are the world's); `cells` the block entity's grid. Every other client watching the record draws the same body with no pick (they see the carving); only the holder picks.
- **At 1:** a scene `stint:carve` with one `PickVolume("workpiece", at, pose, PickShape.Cells(snapshot), HOLD on ATTACK)`, the snapshot the client's own grid of the members (3.3) less its predictions; the guide drawn as Heddle's see-through block outlines (`BlockOutlines`) round each guide block still standing, in the guide's colour (the contract's "ghost blocks" are a translucent block model; outlines through blocks are what 0.12.0 offers and what the author chose for the chip's outline; a translucent ghost is a later look if he asks).
- **The chip's outline** each frame: at 16 `BodyHandle.outline(ChipOutline(cells, cube))`, drawn by Heddle in the player's chosen way (`chip_outline`); at 1 one see-through block outline per block the chip would take.
- **Chipping:** on `PRESS` and each frame while held, the drag rule (3.4) decides; a chip is handed to `Picks.chip(...)` and predicted (at 16 `BodyHandle.predict`; at 1 the client's own predicted set, the volume put again without them, dropped when the server's world shows the block gone or after a second).
- **The size:** the client's setting, 1, 2 or 3, changed by sneak and scroll while aiming at a workpiece (the scroll does not move the hotbar then), shown on the action bar ("Chip 2x2x2"); kept for the session, never sent except in the chips' tags. No command (Heddle's `/heddlechip` stays Heddle's test).
- **Changes from the server** (2.4) go to `BodyHandle.apply`; a change that does not apply is followed by the whole grid in the same packet.

## 4. `remains`: what a failed stint leaves

The author's 95: a ruined staff "can drop a broken version of the item type 'broken staff'"; 101 A: Cantrip registers it; 102 A: it burns as fuel and crafts into four sticks. A failing stint runs no outcome in 0.6.0 (`fail_stint` leads to nothing; `api-sketch-0.1.md` 10.3). Of the three ways the contract lists (a change to Stint, a listener on the failed event, the carve step dropping it itself), **0.7.0 takes the first**: it is data, general (any stint that fails may leave something: a ruined casting, a collapsed vein in a pack without the floor), and the pack and Cantrip write it without code. A listener stays possible for anything data cannot say.

### 4.1 The key

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [ { "id": "mark", "type": "stint:mark" },
             { "id": "carve", "type": "stint:carve", "on_fail": "fail_stint", "settings": { "resolution": 16, "guide": { "boxes": [[7, 0, 7, 9, 16, 9]] } } } ],
  "remains": { "items": [ { "id": "mypack:broken_staff", "count": 1 } ], "consume": true } }
```

| Key | Default | Meaning |
|---|---|---|
| `items` | `[]` | At most 8 stacks, each `{ "id": <item ID>, "count": 1 to 64 }`; the ID is looked up when the stacks are given (an unknown item is logged and left out), since the readers stay free of the game's registries |
| `run` | `[]` | Heddle outcomes, run over the stacks (`Outputs.ofItems`) before they are given, each with an optional `score` as the yield's (a step with no score counts 0), the context's actor the failing player when there is one; an outcome may change or replace a stack, never add one (Heddle's rule) |
| `consume` | `false` | `true`: the target is removed when the stint ends failed, with no drops (members by `destroyBlock` with no drops, an entity target discarded); not when a handler of the failed event began a new stint on it; refused at load on a zone, whose blocks are a player's |

### 4.2 When and where

- **Only when the stint ends `FAILED`** (a step's `fail_stint`, a live session's loss). Not on a reset, a target gone, an operator's `/stint end`, or a completion.
- **Order:** the record ends as 0.6.0 ends a failed stint (inputs lost, `StintEndedEvent(FAILED)` posted), then the remains are made, then the target is consumed. So a listener on the failed event still sees the target in place.
- **Given to** the player whose act failed the stint, into their inventory (as a harvest's yield is), what does not fit dropped at their feet; with no player (a deadline found at a chunk load), dropped at the target's position (a block target's centre, an entity's position).
- **The floor:** a sequence on an ore target may not fail its stint, so `remains` on one is refused at load as meaningless.
- **Rule 8:** `remains` is a top-level key of the sequence kind, so it is marked in `schemas/kinds.json` (`"world": ["remains"]`), with a watching row and a fault (section 9.3).

### 4.3 The test item

`stint:test_remains`, an item registered only under `-Dstint.test=true` (as Heddle registers `heddle:test_workpiece` only under its switch), its model the vanilla stick's (`"parent": "minecraft:item/stick"`), named "Test remains (Stint)". The test sequences name it; nothing outside the test data does. Its ID goes into `reference/dumps/extra-ids.txt` with a comment naming this sketch as its source, since no dump of the pack's normal registries holds it. Cantrip's broken staff replaces it in segment 16.

## 5. `stint:trace`

### 5.1 Settings

<!-- schema: none (a step's settings; on this page) -->
```json
{ "id": "inscribe", "type": "stint:trace",
  "settings": { "path": { "type": "stint:points", "paths": [ [[0.5, 1.001, 0.2], [0.5, 1.001, 0.8]] ] },
                "tolerance": 0.06, "complete": 0.95 } }
```

| Setting | Default | Meaning |
|---|---|---|
| `path` | required | A path source: `type` names a registered source (Stint's own: `stint:points`), its other keys are the source's settings |
| `tolerance` | 0.06 | Blocks: a sample farther than this from every path is off it (the second trial's 0.06, about one cell at 16 a block). 0.01 to 1 |
| `complete` | 0.95 | The share of the paths' length that must be covered for the step to pass. 0.1 to 1 |
| `look` | a pale guide, a gold stroke | `{ "guide_colour", "stroke_colour", "width" }`: looks |

**`stint:points`:** `paths`: 1 to 16 polylines, each 2 to 64 points `[x, y, z]` in blocks from the target's origin (the target's block, or the lowest corner of its members' bounding box; for an entity target, its position), at most 256 points in all. The points are meant to lie on a surface the player can aim at: the target's own block faces, or a carved workpiece's cells.

### 5.2 Path sources (the api)

```java
// dev.acemagex.stint.api, since 0.7.0
/** Where a trace step's paths come from. A system mod implements it; it only ever gains default methods. Server thread. */
public interface TracePathSource {
    /** Reads the source's settings (its keys beside "type"); refuse keys you do not know. Called at load, any thread. */
    DataResult<Object> settings(JsonObject json);
    /** The paths for this record now, in world coordinates: at most 16 paths of 2 to 64 points, 256 points in all (more is refused when the step begins). */
    List<List<TracePoint>> paths(StepContext<?, ?> ctx, Object settings);
}
/** One point of a path: where it is in the world, and the outward normal of the surface it lies on (for drawing; zero when unknown). Since 0.7.0. */
public record TracePoint(Vec3 at, Vec3 normal) { }
// RegisterStintEvent gains:
public void tracePath(ResourceLocation id, TracePathSource source);   // refused (throws) for a taken ID, or after registration closes
```

- **Worked out once, when the step begins,** and kept in its state, so a moving or changing target does not move a half-traced path; a source that throws or returns nothing fails the step's `ready` with its reason.
- **The veins' web** (B-182's "The veins' new order") is a source a later build registers (`stint:web`, reading the `set_props` step it names and its loop from `Web`, over the members' open faces); `stint:trace` itself needs nothing more for it. Not built here.

### 5.3 Judging (the server)

- **Samples** reach the step through Stint's pick handler for the scene `stint:trace`: `HOLD` volumes on the use button. Each sample's point: a face anchor's world point (`Anchor.Face.world()`) on a face volume; on a cells volume (a carved workpiece), the centre of the hit cell's face (the sample's `part` and `face`, placed through `CellWorld`), which is exact to a cell and no finer (section 10, the Heddle ask). A sample with no point is skipped.
- **Off or on:** a sample is **on** when within `tolerance` of a path (the nearest point on any segment of any path). `samples` and `on` are counted.
- **Coverage:** each path is cut into stations every `tolerance` of its length (at most 2,048 stations in all; a longer total gets wider stations). Two consecutive on-samples of one stroke on the same path cover the stations between their projections when the projections are at most four tolerances plus the straight distance between the samples apart along the path (a jump across a gap covers nothing). A single on-sample covers its own station. Coverage is the share of stations covered.
- **Passing:** when coverage reaches `complete`, the step passes with score `coverage x (on / samples)` (accuracy; with no samples, 0). Strokes are unlimited: a player may lift the button and start again; every stroke counts toward coverage and accuracy.
- **Server-only acts:** as carving's (`clientActs()` false): a sample's act is built by the pick handler, never read from a client.
- **Never fails by itself:** a trace with no `length` waits; a `length` makes it time-gated, and its deadline fails it with the coverage so far (the default `deadline`), so a pack can give a clock (the veins' 117 and 118).

### 5.4 State and shown data

- **State** (format 1): the paths (world points and normals, as fixed at begin), the covered stations (a bitset), `samples`, `on`, and the last on-sample per stroke (stroke number, path, station) for joining.
- **Shown** (4 KiB): the paths as lists of anchors (each point an `Anchor.Point`-like triple plus its normal: 24 bytes as NBT floats, 256 points about 7 KiB: **too much**, so the shown paths are quantised to shorts in 1/512 of a block from the origin, 6 bytes a point, 1.5 KiB at 256, plus the normal as one face byte when it is axis-aligned or none) and the coverage as its bitset (256 bytes at 2,048 stations). Clients draw from it; the summary's budget holds.

### 5.5 The client half (`TraceClient`)

- **The guide:** each path a `Drawing.Ribbon` in the guide's colour; the covered stretches a second ribbon in the stroke's colour, from the shown coverage (every watcher sees how far it is traced).
- **The holder's own stroke:** a `Drawing.Ribbon` fed by `RibbonHandle.append` with each sample's point while the button is held (the second trial's growing ribbon), cleared on release.
- **Pick volumes,** `HOLD` on use: on a carved workpiece, a `PickShape.Cells` volume over its drawn grid (as the carve step's body, with no drawing); elsewhere, a thin `Box` volume on each block face a path point lies on (within 0.01 of the face plane), the faces nearest the player first, at most the scene's 64 (Heddle's `Scene.MAX_PICKS`): the same face volumes `set_props` builds. A path that crosses more faces than 64 is held across volumes as the player moves (chosen again when the player moves a block, as `set_props`' are). The veins' long webs may need Heddle's ribbon-shaped pick (B-182's ask 2); a staff's patterns and a wall's do not.
- **The view (the seam for the station):** `TraceClient` asks one internal hook, `TraceView`, where the guide and the stroke are seen from and how input reaches the paths. 0.7.0 has one view, `TraceView.WORLD` (the player's own eye, the crosshair). The station's view (quarter turns, zoom; 97 A, 98 A, 99 B) becomes a second `TraceView` once the third trial's verdict is in: turning is a pose on the body's anchor (the server's `CellWorld` reads the same pose), zoom is the field of view (NeoForge's `ComputeFov`, as the third trial does), and the station is a target kind of its own. The step's data then names the view (`"view": "station"`), so no tracing data changes. Not built: the hook and this paragraph are the seam.

## 6. Success: harvest and yield

A carve or trace sequence on a workpiece completes as every stint does: the harvest takes the target (Heddle's block kind breaks the workpiece; it drops its loot table, empty unless the pack gives one) and the yield's outcomes run over what dropped. **The seam for Cantrip's staff:** an outcome can only change a stack, never add one, so the staff needs a stack to change: either the workpiece's loot table (the pack's datapack override) or a `gives` key like `remains.items` for success. Not built: segment 16 says which.

## 7. Planing (Heddle 0.14.0, B-183)

**Taken in (2026-12-14):** Heddle 0.14.0 was merged while this was built, so 0.7.0 takes planing in as below (the Heddle range is `[0.14,)`): `Carving.cells` takes a plane chip (tag bit 4, `Carving.planeTag()`) as `grid.layer(face axis, the aimed cell's coordinate)`, its box one cell thick round the layer's solid cells, both as Heddle's test handler does (CarvingTest compares them); the client's fourth size is the plane, at a workpiece only (at resolution 1 the sizes stay 1 to 3 and the server refuses a plane), taken on the press only, its outline the box alone; the row `carve-plane` proves one click takes the 256 cells of a face's layer in one change. The paragraph below is the plan as written before.

Being built on `task/B-183` tonight: `CellGrid.layer(axis, at)` and a plane as one chip whose tag says "plane" (bit 4 in Heddle's test handler). Stint 0.7.0 reserves bit 4 and refuses it (3.4) until planing is taken in. **If Heddle 0.14.0 is merged before this branch is finished:** `Carving.cells` takes bit 4 as the layer through the aimed cell square to the face (`grid.layer(face.getAxis(), coordinate)`), the client's size setting gains "plane" after 3x3x3 (taken on the press only, as B-183's handler does: holding takes no more layers), its outline a `ChipOutline` with no cells (a box drawn whatever `chip_outline` says, 0.14.0), and the Heddle range moves to `[0.14,)`. **Otherwise** the report names it as the follow-up: one method, one size, one range.

## 8. Stint's test switch in the game

**Taken in (2026-12-14):** Heddle 0.14.0's `TestSwitch` (its property, or `/heddletest on` and a restart) also turns Stint's test side on: `Stint.TEST` is `Boolean.getBoolean("stint.test") || TestSwitch.on()` (off where the switch cannot be read, as in a plain test), so one switch turns Heddle's and Stint's test sides on in the game (Knack, Lode and Cantrip read their own properties only); `stint.test` stays for the headless rows. Fake players still need `heddle.test` (Heddle's rule). The paragraph below is the plan as written before.

The author: "Can we not have the prism java argument be a toggleable state via a command in game? I'd prefer not having to edit that, it feels clunky." Heddle's session (B-183) is designing a switch for Heddle's test side; when this sketch was written its report held no design yet. Stint's switch gates registration (the test step type, the test mechanic, `stint:test_remains`), which happens at startup, before any command can run, so a command alone cannot turn those on; what a command could turn on is the test commands and logging. **Not built in 0.7.0:** `-Dstint.test=true` stays as it is (the headless tools pass it). When Heddle's design lands, Stint follows it if small (the report says).

## 9. How it is proven

### 9.1 Plain tests (JUnit, `suite/stint/src/test/java`)

- `step/CarvingTest`: the cube at sizes 1 to 3 on each face, the lean, buried cells taken, cells outside the grid skipped; agreement with the cell lists Heddle's test handler gives (the test names Heddle's internal `CarveCube`: a plain test may name Heddle's internals, a jar may not); a plane's cells and box as Heddle's, on full, partly carved and empty layers; the guide from boxes (half-open, clipped refused at load), from blocks at resolution 1; "free" on a guide touching wood on one face, on none, at the grid's edge; ruin on any guide cell in a change.
- The drag rule (`CarveDrag`, a pure class in a common package): in `CarvingTest` (press, a still crosshair, a jiggle, leaving and coming back, a riding body) and `CarveDragPredictTest` (the remembered face kept while predictions wait).
- `step/CarveDataTest`: settings read and refused (resolution, boxes' bounds and count, blocks only at 1, look only at 16, unknown keys); state round-trips; `on_fail` offered. (The shown data's bound is `CarveShownAndLoadTest`'s, below.)
- `step/TracingTest`, `TraceDataTest`, `PointsSourceTest`: distance to a polyline; stations; coverage joining on-samples, not across a jump or an off sample; accuracy; the score; quantisation; the shown paths under 4 KiB; settings and `stint:points` read and refused.
- `data/RemainsReadTest`: `remains` read and refused, on ore, consume on a zone. `step/CarveShownAndLoadTest`: the carve step's shown data at its bounds (each member's own block as an int hash) under 4 KiB; an optional carve or trace refused at load.
- `work/WorkpieceSyncTest`: `Sync.apply`, the client's choice between applying the packet's changes from its own version and taking the whole grid (a run that stops short, another grid, never half-applied).

**Mutants** (`node tools/stint-mutants.js --only 0.7.0`, as built): the cube going out of the material, the lean ignored, "free" judged backwards, guide hits not counted, an off sample keeping the last on-sample, accuracy over on-samples only, two in `Sync` (a run stopping short applied; a run applied as it is checked), the drag rule forgetting while predicting. A `Sync` gap mutant is not among them: `CellGrid.apply` refuses a wrong `from` first, so it cannot be caught. That a completed stint leaves no remains is a world fault of the marked key instead (row `trace-body`).

### 9.2 Server rows (a headless server)

Console command rows in `suite/stint/testing/world.json`, run by `node tools/suite.js world-faults --mod stint` (clean rows on a bare server: NeoForge, Heddle, Stint) and by `headless-test.js` on the pack (test tier while iterating, full pack before merge). The test files they need ship in Stint's jar under `data/stint/stint/{target,sequence}/test/` and load **only** with `-Dstint.test=true` (the loader today refuses every file under `stint:`; 0.7.0 skips them silently without the switch and loads the `test/` ones with it), so a bare server needs no KubeJS. Each row is a `/stint test carve|trace|remains <case>` command with a stand-in (a fake player, as Stint's other rows use) that prints `[stint-test] <case> ok` or `FAIL <why>`:

| Row | What it watches |
|---|---|
| `carve-replay` | At 16, a workpiece placed by the command, marked by a stand-in; a sample with a 2x2x2 chip and a 3x3x3 chip on two faces handed to Stint's pick handler as Heddle's service would: the server's grid loses exactly the cube rule's cells, the version moves by one a sample, and a watcher's update packet (built and decoded) applies to a copy grid to the same cells |
| `carve-forged` | A chip on a covered face, outside the grid, out of reach: refused, the grid unchanged |
| `carve-collide` | A column carved straight through the workpiece's middle: an item dropped above the workpiece falls into the column and stops on the cells below it; a stand-in walked into the column's side stays out, and one placed over solid cells stands on them (collision exact to the cell, ticked) |
| `carve-ruin` | A chip that takes one guide cell: the step fails, the stint ends `FAILED`, with no message before (the stand-in's last refusal "none") |
| `carve-free` | Chips until no wood touches the guide (the command chips the test pattern's frame away): the step passes with 1 and the stint completes |
| `carve-blocks` | At 1, a blob of real blocks with gold blocks as its guide: a chip removes the cube's blocks from the world (and only those), a second chip taking a gold block fails the stint |
| `remains` | A ruined carving with `remains` (the test item, consumed): the stand-in's inventory holds one `stint:test_remains`, and the workpiece is gone |
| `trace-wall` | `stint:points` along a wall's faces: samples along the path (on), one off by 0.2, a jump: coverage and accuracy as computed by hand; passes at `complete` with the product |
| `trace-body` | After `carve-free`, a trace on the carved workpiece's cells: samples on the cells' faces count as on |

### 9.3 Rule 8

- **Marked (the tool runs the fault):** `stint_sequence.remains`, row `remains`, fault: the remains not given (the `give` call skipped in `Engine`'s failed end).
- **`remains.run` and `remains.consume`** are parts of the marked key: the `remains` row checks the stack doubled by the test file's `run` (a test outcome, `stint:test_double`, registered under the switch) and the workpiece gone; a fault by hand for each (the outcomes skipped; consume skipped), run as the step settings' are.
- **By hand (step settings, which the tool cannot mark yet: B-179),** each fault placed where the setting is acted on, since the plain tests catch it where it is read: `carve.resolution` (row `carve-blocks`), `carve.guide` (row `carve-ruin`), `trace.path`, `trace.tolerance` and `trace.complete` (row `trace-wall`); run through `tools/suite.js world-faults` with temporary copies of `testing/` holding that one row and fault (B-184's report has the run folders).

### 9.4 What only the game shows (the author's one pass)

Drawn in section 11 of the report, not here: the body and the guide as he saw them in Heddle's test, now on a real workpiece under a stint; the chip's outline; dragging; sizes; walking on the carved block; ruin as he meets it; the trace's guide and stroke.

## 10. What Stint needs of Heddle that 0.13.0 lacks (for the plan session to order)

1. **A held sample's exact point on a cells volume.** `PickSample.at` for a body anchored on a face is that face's u and v (`AnchorFrames.toAnchor` projects onto the anchor's face), so the server gets a cell and a face, not the point on it; tracing on a carved staff is judged to a cell, no finer. The contract wants staff patterns "finer than the cells". Ask: the sample's point in the volume's own frame (a `Vec3` in cell units), checked on the server against the hit cell's face as `CellReplay` checks chips.
2. **The cube and drag rules as library pieces** (optional): Stint and Heddle's test handler now hold two copies of the same rules, kept in step by test cases copied by value. If the plan session prefers one copy, Heddle's `api` could expose `CellChips.cube(grid, chip)` and a `DragRule` class.
3. **A pick shape that follows a ribbon** (B-182's ask 2), for webs over more than 64 faces; not needed by 0.7.0.
4. **A two-block workpiece** needs nothing of Heddle (`CellShapes.blockShape(mask, bx, by, bz)` already takes a block's offset); it is Stint's choice (2.6).
