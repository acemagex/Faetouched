---
title: "Truly tiny 3: tiny blocks"
summary: "How 1/16 blocks can be stored, drawn, walked on, placed and made to work: three ways compared, the sizes in numbers, and why 16 cells to a block."
kind: reference
status: active
updated: 2026-12-28
---

# Truly Tiny 3: Tiny Blocks

Part of [Truly tiny](README.md), which explains the marks [C], [P], [W], [G]. Sizes come from [grid.js](grid.js), run on four invented scenes.

## Three Ways to Hold Them

| | A. Cells in one block | B. A hidden small level | C. A pretend level in one block |
|---|---|---|---|
| What it is | A "tiny cells" block keeps a 16 x 16 x 16 grid of real block states, drawn and collided by our own code | A second, invisible world whose blocks are 1/16, laid over the real one. The real game runs in it | Like A, but each tiny block's own code runs against a faked world |
| Who does it | Chisels & Bits, LittleTiles (shapes only) | Lilliput Unbound (down to 1/8; 1/16 has "no working client yet" [P its design log, D188]) | TinyBlocks (alpha) |
| What works in it | What we write: looks at once, functions one by one | Everything, any mod's machine too | Much, with a long tail of odd bugs: hoppers don't see items, faked places made the real world generate chunks [P its issues 109, 116] |
| Cost | Small, and nothing ticks | A level per scale and dimension. The Overworld at 1/16 is 6,144 blocks tall, over the game's 4,064, so it must be cut in pages. Every mod that walks over all levels meets it: the map, C2ME, Unium, Immersive Portals | A block entity that ticks |
| Size of the work | large | very large: Lilliput is 757 Java files, 3.8 MB [C] | very large |

**Pick: A**, because of the author's own rule: non-functional blocks, and functional ones made for it. Lilliput's author first built the way A for *every* block and gave it up, since each behaviour had to be imitated [P `docs/DESIGN.md`, section 1]. A closed list avoids that trap; an open one walks into it. **Keep the way to B open** by storing real block states, not a format of our own: a 16 x 16 x 16 grid of states is exactly one section of a normal world, so a build can move to a level (or to the sister route's dimension) unchanged.

Stint's half-carved workpiece can't be the base as it is: one bit a cell (one material), one draw call per block, not in the chunk mesh, and the whole grid sent on every change [C `Workpiece.java`, `CellGrid.java`]. Its cell ray, its reach checks and its version-numbered changes can be used again.

## 1. Storage

One container block, one block entity that never ticks, a palette of block states with 1 to 6 bits a cell.

| One real block holds | Cells/palette | In memory | On disk or sent, packed |
|---|---|---|---|
| A wall with a mouse hole | 1 bit | 0.5 KB | 49 bytes |
| A furnished room | 4 bits | 2 KB | 0.2 KB |
| A street corner, two houses | 4 bits | 2 KB | 0.4 KB |
| Worst: random, 60 materials | 6 bits | 3 KB | 2.7 KB |

A village of 100 such blocks is about 200 KB in memory and 20 to 40 KB to send [W]. A change sends only the cells changed. TinyBlocks saves one record per piece and sends all of them on each change [C `SubgridBlockEntity.saveAdditional`, `getUpdateTag`]; that is the thing to avoid. Chisels & Bits uses the palette form [C, by a reader].

**Why not chunk sections of our own?** They would save the block entity, but need their own saving, sending and lighting: that is B again, from the bottom.

## 2. Drawing

**Two looks, and they cost differently.** A *carved* cell shows the 1/16 cut of the full block's picture, one pixel; neighbours merge into large faces. A *shrunken* cell shows the whole picture on 1/16 block; nothing merges.

| One real block | Faces, unmerged | Merged (carved look) | Mesh, unmerged / merged | Building it |
|---|---|---|---|---|
| Wall with a mouse hole | 1,656 | 14 | 129 / 1 KB | 0.14-0.28 ms |
| Furnished room | 2,794 | 384 | 218 / 30 KB | 0.28-0.64 ms |
| Street corner | 1,386 | 452 | 108 / 35 KB | 0.14-0.28 ms |
| Worst case | 6,516 | 6,450 | 509 / 504 KB | under 0.9 ms |

Faces and bytes [W], 20 bytes a corner [C Sodium `CompactChunkVertex`]. Times are read off this repository's cell bench by the nearest face count (1,536 faces 0.14-0.28 ms; 2,560 faces 0.28-0.64 ms; 11,400 faces 0.52-0.88 ms) [P `prototypes/stint/trial-2.md`]. **The times are a lower bound:** the bench drew plain cubes of one texture, while stairs, fences and doors have several times the faces, and light and tint cost extra. So walls and floors should use the carved look, houses the shrunken one, chosen by a flag on each palette entry.

- **Into the chunk mesh, always.** TinyBlocks measured 95 to 110 frames a second when it drew grids itself and **154** with the still ones in the chunk mesh [P `docs/performance.md`, one laptop, one run]. Two doors exist, and Sodium serves both: a block model with `ModelData`, which Trellis already uses [C `trellis/client/TileModels.java`], or NeoForge's `AddSectionGeometryEvent` [C Sodium `NeoForgeLevelRenderHooks`]. Sodium's 20-bit places are 1/2,048 of a tiny block fine.
- **Changing a cell** rebuilds its 16-block section on a worker thread. Keep each container's faces ready, so a section with 100 of them rebuilds one. TinyBlocks sees broken pieces linger a moment, because its rebuild waits in the slow queue [P issue 105]: ask for it as a player's change.
- **Light.** A container lets real light through, so a tiny room is as bright as the garden. Mend: when cells change, flood the open cells once and bake "how open is this corner" into the face colours. The real light still multiplies it, so day and night need no rebuild. A tiny lamp makes the block shine for real (level 3 to 5) through NeoForge's position-aware light [C `IBlockExtension.hasDynamicLightEmission`, `AuxiliaryLightManager`] and bakes a bright pool around itself; Sodium takes the stronger of baked and real light [C `AbstractBlockRenderContext:228-241`]. **Shadows of the shader pack** are drawn from a coarse map, so thin tiny walls may leak sun: a look test.
- **Transparency.** Glass panes go to the cutout or see-through layer. Many see-through faces in one section cost sorting: allow glass, refuse water and ice at first.
- **Distance.** A tiny block is one pixel wide at about 48 blocks [W, 1080 lines, 70 degrees]. Past 32 blocks one merged, average-coloured shell would do. Not needed at first.
- **Which blocks qualify by themselves:** no block entity, a normal model, not a fluid, no random growth. That is a test on the state, so every mod's stone and planks come free; a tag can add or refuse.
- **Stairs, slabs, fences, panes** come from the same states: their normal model, drawn at 1/16. If a build is *shrunk from a finished full-size one*, corners and connections are already in the states, and we need no tiny rules for them.

## 3. Collision and Picking

| Question | Answer |
|---|---|
| Whole cells | A shape made from one bit a cell. Building it: under 0.25 ms; one body move against it: 4 to 6 microseconds [P Heddle's sketch 0.13]. Lithium serves such shapes |
| Stairs, slabs, fences at 1/16 | **Never merge their boxes into one big shape**: TinyBlocks measured 167 ms for 256 cogs, a plain hitch [P]. Our shape answers by looking only at the cells near the body. With step height above one cell, a tiny stair may collide as a full cell and still walk smoothly |
| Aiming | The game turns the whole shape into boxes on every aim [C `VoxelShape.clip`]. Override it with a walk from cell to cell, as Heddle's `CellRay` does |
| A big player | Walks on the same shape: a tiny village underfoot is rough ground with steps up to 1.25. For creatures it should count as a blocked place, or plain mobs hop without end inside it [C `MoveControl.tick`] |
| Suffocation | The container never counts as solid for it | 

Doors and gaps are true at 1/16: what you see is what you bump into, unlike the real blocks around.

## 4. Placing, Breaking, Moving, Building

| Point | How | Work |
|---|---|---|
| Tiny hand places | Aim gives cell and side; the neighbour cell may lie in the next real block, which becomes a container if it is air or plants | medium |
| Digging into a real wall | The wall block turns into a container of its own cells in the carved look, minus the hole. Whole blocks stay whole until touched. **A choice**: where allowed | medium |
| Big hand | Breaks the whole container and gets it as one item with everything inside; a pair of tweezers for single cells later | small |
| Drops and economy | Tiny blocks are items of their own ("a pinch of planks"). 4,096 cells fill a block; giving them back one for one invites hoarding. **Pick: 1 real block makes 64 tiny ones, no way back** | small |
| Tools | None at first, a fixed short time by material | small |
| Moving a building | The container as an item; Create carries block entities on contraptions, look to be tested [G] | small |
| Templates | Containers are normal blocks with data, so the game's structure files, the pack's structures and jigsaws carry them. Turning a structure turns states, not data [C `StructureTemplate`]: keep a "turned by" value in the state | small |
| **The shrink tool** | Build at full size in creative; the tool turns each 16 x 16 x 16 piece into one container. So every place can be built and lit at full size first | medium, and the best buy of all |
| Generated in the world | Nests in roots, rooms under floors, streets in walls: structure pieces with containers, or a processor that swaps some wall blocks | medium |

## 5. Blocks That Do Something

One small handler per kind: what happens on use, on touch, which light. No tick, no nested block entity.

| Block | Needs | Work |
|---|---|---|
| Door, trapdoor, gate | Flip the state of its cells, rebuild shape and faces. The swing itself can be a Heddle prop | small |
| Lamp, candle | Real light plus the baked pool | small |
| Ladder, rope | NeoForge asks the block whether *this body here* is on a ladder [C `IBlockExtension.isLadder`]: answer by the cell at the body | small |
| Chest | Contents in the container's data; shown as a Helve surface at 1/16, which already allows any size [C `PropPose`]. No menu | medium |
| Bed | NeoForge's `isBed` hook; the sleeping pose and camera are of fixed size | medium |
| A workshop station | A Helve surface at 1/16 with the rules of the full-size station. One surface of a kind per real block, 48 parts each [C Helve]: one station to a real block | medium each |
| Redstone, hoppers, machines, crops, water | Not in A. If they become the point, move to B | - |

**First set: door, ladder, lamp, chest.** They make a home.

## 6. How Fine? 1/16, 1/8, 1/4

| | 1/16 | 1/8 | 1/4 |
|---|---|---|---|
| Cells in a real block | 4,096 | 512 | 64 |
| Room, packed / faces | 217 bytes / 2,794 | 130 / 616 | 69 / 120 |
| Worst mesh | 509 KB | 67 KB | 10 KB |
| Texture pixels on a carved cell's side | 1 | 2 | 4 |
| Instinct's map, 1/16 fine in height | fits exactly | fits | fits |
| A 1/16 player's room, 5 cells wide | 0.31 block: fits in a wall's foot | 0.63: twice too large for them | absurd |
| A house of 10 x 10 cells | under one block | 1.25 blocks | 2.5 blocks |

**Pick: 1/16 blocks for a 1/16 player.** The cost is real only in full, noisy blocks, and those are rare. If the author prefers a 1/8 body, the blocks should follow it: body and block must match, or no door fits. Finer than 1/16 has no use: the game's own shapes and textures end there.

**The player has been 1/32 since,** so this was asked anew and tried in the game: [two block sizes](11-two-block-sizes.md). The author chose 1/16 with small furniture at half that size.

## Hitches, Not Averages

What could stutter, and the rule against it: merging fine shapes (never), rebuilding a full section for one cell (faces kept per container), a whole village arriving at once (build shapes on first touch, faces on worker threads), one draw call per house (chunk mesh only), and ticking containers (none tick). A frame at 60 a second has 16.7 ms; nothing in the plan above should cost 1 ms on the main thread at once [W, not measured in a game].
