# Heddle 0.13.0: the signatures sketch (additive), the carving release

On paper first: what backlog item B-178 (segment 14) builds Heddle 0.13.0 from. It holds the drawing, picking and collision pieces a player needs to chip a log into a staff, as the second drawing trial proved them (`/spiketrial2`, B-145; `prototypes/stint/trial-2.md`, code in `suite/spike/src/main/java/net/faetouched/spike/client/`) and as the author chose after it. Not here: Stint's carving step (cube chips as a rule, the drag rule, ruin, the workpiece block, the yield: segment 15), the station's view for tracing (a third trial, B-177), collision on the felled log entity (woodcutting).

**Second version** (2026-12-13), the one the build follows. The first (`3f6cd15e`) was reviewed (FAIL, eleven findings on accuracy and wording) and checked by an analyst against Heddle 0.12.0 as built, Iris 1.8.14-beta.1, Sodium 0.8.14-beta.3, Lithium 0.15.4 and NeoForge 21.1.265's sources ([the check](../../../reference/research/2026-12-13-heddle-013-sketch-check.md), fourteen findings: two blocking, six blocking but small, one design change, five not blocking). This version answers both; the analyst's findings are cited as "check N", the reviewer's as "review N".

**Where it starts:** `task/B-178` branches from `main` at `ab1d882d`, which holds Heddle 0.12.0 (B-171: `BlockOutlines`, the see-through outline service) and Stint 0.5.0. Also on `main` that night, none of which touches this: Lode 0.2.0 (B-173) draws its rod on `RenderHandEvent`, after the level; Knack 0.3.3 draws only a HUD piece; the third trial (`/spiketrial3`, B-177, the spike mod) zooms through `ViewportEvent.ComputeFov`, which changes only the projection the stage events carry, so the see-through pass (section 6), the guide's target (sized from the main target, not the field of view) and the pick ray (the eye and the look vector) are indifferent to it.

**Authorities, in order:** the author's answers of 2026-12-13 (numbered 90 to 100; quoted on backlog B-176 and in section 0); his words after the second trial (Stint's contract, "After the second trial"); B-175's build brief for segment 14, as corrected; the plan session's rulings of 2026-12-13 (section 12); Heddle 0.12.0 as built (this folder); the build's rules in `suite/README.md`. The trial's code is read as calls that compile and that the author has seen draw with shaders off; nothing of it has been seen with shaders on, in a cave, under water, or with its frame rate measured.

**Additive only.** Nothing in 0.12.0's public `api` is removed, renamed or given a new required argument. New cases join two sealed types 0.10.0 left open for this (`Drawing`: "more kinds may join later (a body of cells, an inner guide)"; `PickShape`: "a grid of cells joins in 0.11.0"; a switch over either already needed a default branch, and no suite mod has one). `PickSample` gains a fifth component, with its four-argument constructor kept (no suite mod has a record pattern on it: check, "Checked and found sound"). Every 0.12.0 stored form still reads: `Scene.FORMAT` stays 1 (check 12 b). The sent forms of a drawing, a pick shape and a pick sample change, so **the network version moves from "5" to "6"** and a 0.12.0 peer is turned away at login (0.12.0 kept "5": "Nothing sent changes, so the network version stays "5""). Version numbers checked before fixing them: `main` holds 0.12.0; no open `task/*` branch claims 0.13.0.

**The rules kept from 0.7.0 on:** an interface a mod implements gains only `default` methods; one only Heddle implements may gain abstract ones, and each new type says which it is; every method of an interface a mod implements takes one record (or nothing, or one primitive or string); a sealed type or enum not marked frozen needs a default branch in a switch.

## 0. The author's answers this sketch builds on (2026-12-13)

| No. | His answer | What it fixes here |
|---|---|---|
| 90 | "A" | The x-ray guide: the staff drawn as **one layer at half see-through**, the wood solid (section 4) |
| 91 | "A" | X-ray the default; **`tint` ported too**, kept as a client setting until the shaders-on rows are in (section 4.4) |
| 92 | "Let me toggle between all three so I can test what I prefer" | The chip's outline as **one box round the cube, every cell, or both**, switched in the game without a restart; **no red** for staff cells in any (section 5) |
| 93 | "A" | A drag may dig deeper over its own work once the crosshair leaves a face and comes back: Stint's rule in segment 15; Heddle's test handler behaves so (section 10.2) |
| 94, 95 | "A"; "It can drop a broken version of the item type "broken staff" that can either be turned into 4 sticks or used as kindling." | Ruin (any staff cell lost) and what it leaves are Stint's and the staff's mod's. Heddle refuses nothing for being a staff cell; the test handler takes staff cells like wood and says once when the staff is ruined (section 10.2) |
| 96 | "A" | Collision **exact to the cell** on a placed workpiece; the helper has a grain parameter, exact by default (section 8) |
| 97 to 99 | "A", "A", "B" | The station: not in this segment |
| 100 | "A. If I see issues we can go from there." | Photon's tint and code-built beam **on by default** in `heddle-client.toml` (section 9) |

His answers 101 and 102 the same night (Cantrip registers the broken staff; it burns as furnace fuel or crafts into four sticks) are Cantrip's and segment 15's, and change nothing here.

## 1. The shape in one paragraph

Heddle 0.13.0 adds a **cell grid** (`CellGrid`, common): a box of cells at a resolution, each solid or empty, with an identity and a version that moves on each change, and its changes as a short ordered list (`CellChanges`) with stored and sent forms; a server mod holds the truth and sends a snapshot of it (`CellSnapshot`) once and its changes after, in its own messages, as it does a scene. A scene gains a **body** (`Drawing.Body`): a snapshot drawn as wood, one quad per open cell face, textured from two block sprites and lit face by face at a block or by the entity it rides, kept on the graphics card and rebuilt only when it changes; with an optional **guide** (a fixed mask: the staff) seen inside it, by default in **x-ray**, one layer at half see-through over everything else Heddle draws see-through, or as a `tint` on the wood. A client mod changes a shown body through a handle (the server's changes; its own predicted chips), reads where the crosshair aims in the grid's own terms, and shows a **chip's outline** on it, drawn through wood and blocks under the guide, as one box, every cell or both by the player's setting. A **cell-grid pick shape** (`PickShape.Cells`) picks a cell; a held stroke's samples may carry a **list of chips** (`CellChip`: a cell, a face in the grid's frame, a byte of the caller's) that the client's step half decided, checked on the server for count and replayed by the step's handler with Heddle's helper (`CellReplay`), which refuses a chip whose face is not open, whose cell is outside the grid, out of reach or too far from its sample's hit, and never throws on what a client sent. A **collision helper** (`CellShapes`) builds a block's `VoxelShape` from cells, the same on both sides, exact or coarser by a grain. Photon's two switches default to on. Test commands (`/heddlecarve`) under `-Dheddle.test=true` place a body at a block and riding an entity, chip it by a test handler with cube chips and the author's drag rule, and place a walkable carved test block.

## 2. The cell grid (`dev.acemagex.heddle.api`, common)

```java
/** Mutable, one thread; its equality is the object's own (it is never a key; snapshots are compared). Implemented by Heddle only (final). Since 0.13.0. */
public final class CellGrid {
    public static final int MAX_SIDE = 128;          // cells along each axis (the mesher packs 7 bits a coordinate)
    public static final int MAX_CELLS = 65_536;      // 8 KiB of bits: 16 blocks' worth at 16 a block
    public static final int MAX_RESOLUTION = 32;     // the trial drew 16 and 32
    public static final int MAX_BLOCKS = 64;         // blocks along each axis (nx / resolution), PickShape's reach from its frame (check 14)

    public static CellGrid full(int resolution, int nx, int ny, int nz);    // a fresh identity, version 0
    public static CellGrid empty(int resolution, int nx, int ny, int nz);
    public static CellGrid of(CellSnapshot snapshot);                       // a client's copy: same identity and version
    public CellGrid copy();                                                  // same identity and version

    public long id();                                // the grid's identity, random at full() and empty(), kept by copy() and the forms (check 6)
    public int resolution(); public int nx(); public int ny(); public int nz(); public int size();
    public int version();                            // 0 when made; +1 for each change that removed or added a cell
    public boolean inside(int x, int y, int z); public boolean inside(int index);
    public int index(int x, int y, int z);           // -1 outside
    public int x(int index); public int y(int index); public int z(int index);
    public boolean solid(int x, int y, int z); public boolean solid(int index);   // false outside
    public int solidCount();
    public boolean open(int index, Direction face);  // solid, and the neighbour across `face` (in the grid's frame) empty or outside

    public CellChanges remove(IntList cells);        // in order; each solid cell goes once; empty and outside skipped; one version step;
                                                     // more than CellChanges.MAX_CELLS to change: refused before any cell changes (send a new snapshot)
    public CellChanges add(IntList cells);
    public boolean apply(CellChanges changes);       // refused (false, nothing changed) unless grid == id, from == version and every cell is inside
    public CellMask mask();                          // a read-only copy of the cells
    public CellSnapshot snapshot();                  // id, version and a mask: what a scene and a message carry (check 5)

    public static final Codec<CellGrid> CODEC;                         // { "id", "resolution", "size": [nx, ny, nz], "version", "cells": "<base64 of little-endian longs>" }
    public static final StreamCodec<ByteBuf, CellGrid> STREAM_CODEC;   // id as a long, then var-ints, then the bits' longs
}

/** A read-only set of cells: a guide, a pattern, a snapshot's cells. Implemented by Heddle only. equals by content. Since 0.13.0. */
public final class CellMask { /* resolution, nx, ny, nz, size, has(x, y, z), has(index), count, fits(grid), sameShape(mask); CODEC, STREAM_CODEC */ }

/** A grid as it stood: identity, version, cells. What a Body, a Cells shape and a mod's message hold. Since 0.13.0. */
public record CellSnapshot(long id, int version, CellMask cells) { /* CODEC, STREAM_CODEC */ }

/** One change: cells removed and added, in order, from version `from` to `to`. Since 0.13.0. */
public record CellChanges(long grid, int from, int to, IntList removed, IntList added) {
    public static final int MAX_CELLS = 16_384;   // check 7: a report's chips can reach 16 x 32 x 27 = 13,824 cells
    public static CellChanges none(long grid, int version);   // a change that did nothing (what remove and add return then)
    public boolean isEmpty();
    // to == from + 1 when anything changed, to == from when empty; the lists are copied unmodifiable
    // sent: grid id, from, to; each list a count and the zig-zag var-int difference of each index from the one before it
}
```

- **One version step per call,** not per cell: a 27-cell chip is one change.
- **An identity** (check 6): a fresh grid starts at version 0, so a second workpiece of the same size under the same key would otherwise lose to the client's older, carved one. A change names its grid's id, and `apply` refuses a change for another grid. A client keeps its grid and its predictions across a `put` only when the put's snapshot has the same id and version (section 3.3).
- **The size budget:** a 1 by 1 by 2 log at 16 a block is 16 x 32 x 16 = 8,192 cells, a **1 KiB** bitset (the brief's "8 KiB" is `MAX_CELLS`, 16 blocks' worth). A body sent whole is its cells and its guide: 2 KiB for a log. Four bodies at `MAX_CELLS` with guides would be 64 KiB of bits alone, past `Scene.MAX_BYTES`, so the scene's own byte check governs, not the body cap (check 14).
- **Why a mutable grid and an immutable snapshot** (check 5): the server edits the grid in place a chip at a time; but NeoForge encodes a packet later, on the netty thread (`Connection.sendPacket`), while the server may be chipping, and `SceneService.put` compares drawings by `equals`. So every form that is sent or compared holds a `CellSnapshot`, a copy, equal by content.
- **What stays Stint's:** which cells a chip takes (the cube rule), whether a chip is allowed (ruin), when the workpiece is free.

## 3. A body in a scene

### 3.1 The form (`Drawing.Body`, common)

```java
/** Since 0.13.0. */
record Body(String key, Anchor at, PropPose pose, CellSnapshot cells, Optional<CellMask> guide, BodyLook look, Optional<PickInput> pick) implements Drawing {
    public Layer layer() { return Layer.DECAL; }   // Drawing asks for one (check 12 a); a body is not a surface layer, so it is fixed and unused
}
/** The look: two sprites of the block atlas by atlas name ("minecraft:block/stripped_oak_log", not a texture path as Decal's), and the guide's colour. */
public record BodyLook(ResourceLocation side, ResourceLocation end, int guideArgb) {
    public static final int TRIAL_GOLD = 0xFFE8B040;   // the trial's GOLD (Trial2.java), the colour the author saw: "The gold staff core functions."
}
```

- **`at` and `pose`** place the grid's corner as a prop is placed; one cell is `1 / resolution` of a model unit. **At a block:** an `Anchor.Face` on the **top face of the block under** the air space, turned toward the player by the pose's yaw, as the trial stood its body (a face frame's y is the face's normal, so anchoring on the side face looked at would lay the log on its side: check 14). **Riding:** an `Anchor.EntityPoint`, turning with the entity through 0.10.0's frames. Heddle's entity frame also pitches by the entity's `xRot`, which on a living mob is its head's pitch; the trial's ride turned by yaw only, so **on a mob the body will nod as the mob looks about** (check 14): the author's ride row uses an armor stand (no head pitch), and Stint's felled log, an entity of its own, keeps its pitch at 0.
- **`guide`** fits the cells' size and resolution, else the record refuses it. A guide cell is drawn as the staff where the grid still holds it; a guide cell the grid lost is simply gone (answer 94: no refusal, no warning).
- **`pick`:** when present, the body is also a pick volume under its own key, with a `PickShape.Cells` over its live grid (section 7.1). Its key must be unique among the scene's pick volumes, its pickable props and its other bodies (check 12 c); a pickable body at an `Anchor.Point` is refused, as a pick volume is (check 12 d).
- **Caps:** at most `MAX_BODIES = 4` bodies a scene; each within `CellGrid`'s caps; the scene's 64 KiB byte check over all.
- **Forms:** `Drawing`'s stored form gains `"type": "body"`, its sent form type byte 3; `Scene.FORMAT` stays 1 and the scene's sent format byte stays 1 (the network version gates a 0.12.0 peer; check 12 b).

### 3.2 Drawing it (client, internal)

- **The mesh** is the trial's mesher moved into Heddle (`client/CellMesher`, pure Java; its directions in the game's `Direction` order): `surface` (what the solid body shows, each face flagged guide or guide-behind) and `guide` (the staff's skin). The trial's `wood` shell is not built (the translucent mode is not). Rebuilt only when the drawn cells change (the server's changes or this client's predictions), at most once a frame.
- **`body_draw`** in `heddle-client.toml`, read each frame: **`buffer`** (default) or **`immediate`**.
  - **`buffer`:** each body's surface is a `VertexBuffer` built through a `BufferBuilder` in `DefaultVertexFormat.BLOCK` and drawn at `AFTER_BLOCK_ENTITIES` with the game's solid shader. **Under Iris** (check 3): Iris extends the format when the `BufferBuilder` is made (to its TERRAIN format while a pack is in use), and at that stage the solid shader becomes the pack's `gbuffers_terrain`, which expects that format, so a buffer built with the pack on draws as the pack expects. The one failure in the code is a **stale buffer** across a pack switch (built in BLOCK, drawn with the pack's attributes missing): Heddle keeps the format each mesh came back in, builds a one-quad probe the same way about once a second, and re-meshes every body when the probe's format differs. No dependency on Iris. **Fog** (added after the review of `6c5b7912`): the solid shader measures fog from `Position + ChunkOffset`, before the model-view, so the buffer is laid out as a terrain section is: vertices relative to the anchor's origin in world axes (the turn, scale, pivot and cell size baked in), `ChunkOffset` the origin less the camera, the model-view the frame's own. A body riding an entity turns every frame, so it is drawn the immediate way in either setting.
  - **Face shade:** the solid shader shades nothing by the normal (vanilla's block renderer bakes it into the vertex colour), so Heddle bakes it too: up 1.0, down 0.5, north and south 0.8, east and west 0.6, through `ClientLevel.getShade` (which knows the Nether's) on each face's direction turned into the world (a riding body, drawn the immediate way, gets the entity shader's own shading instead).
  - **Light:** baked into the vertices face by face (the light of the block in front of each face, the trial's `light face`), re-read every 4 ticks for the few positions in front of the faces and re-baked only on a change, so a held torch with LambDynamicLights (installed; it mixes into `LevelRenderer.getLightColor`) lights the body in steps of a fifth of a second, not a second (check 3). Riding (always drawn the immediate way): the entity's packed light, read each frame.
  - **`immediate`:** the trial's way, from the cached mesh: every face written each frame through `Sheets.solidBlockSheet()` on the `cue_draw` buffer source, shaded and lit as the trial drew it, so it carries the trial's evidence; under a pack Iris extends it to its ENTITY format and draws it at its flush.
  - **Re-mesh also** on a resource reload (the atlas coordinates are baked in; Heddle's client reload listener) and on a `guide_mode` change (`tint` is baked); every `VertexBuffer` is closed when its body, its scene or the level goes.
  - **No shadow under a pack:** Iris fires no stage event in its shadow pass, so a body drawn either way casts no shadow; the author's shaders-on rows say so, expected no.
- **A failure** while meshing or drawing one body stops that body for the session (logged once), not its scene ID: `SceneService.fail` stops every scene under the ID (review 7, check 12 f), and one broken body must not hide every workpiece a mod shows.

### 3.3 Changing a shown body (client api)

```java
// dev.acemagex.heddle.api.client, client thread only, since 0.13.0
public interface SceneHandle {   // gains (Heddle implements it)
    Optional<BodyHandle> body(String key);
}

/** Implemented by Heddle only. */
public interface BodyHandle {
    CellSnapshot confirmed();               // the server's grid as last confirmed (id, version, cells)
    CellMask drawn();                       // what the player sees: confirmed cells less this client's predictions (check 9)
    boolean apply(CellChanges changes);     // the server's change; false if its grid id or from differ (the mod then asks its server for the whole grid again)
    void predict(IntList cells);            // this client's own chips: drawn and picked as gone at once
    long PREDICT_MILLIS = 1_000;            // a prediction ends when a change removes its cell, when the grid is replaced or a change adds a cell, or after this long (restored)
    Optional<CellAim> aimed();              // where the crosshair is on this body now, in the grid's terms (check 9)
    void outline(Optional<ChipOutline> outline);
    boolean shown();
}

/** The crosshair on a body: the cell, the face it entered by in the grid's own frame, and the point in cell units. Since 0.13.0. */
public record CellAim(int cell, Direction face, Vec3 point) { }
```

- **Putting a scene again** keeps the client's grid and its predictions for a body only when the put's `CellSnapshot` has the same `id` and `version` as the client's confirmed grid; otherwise the put's snapshot replaces it and predictions are dropped (check 6). The outline is kept across a put of the same key.
- **When `apply` fails,** a client cannot put the scene itself; it asks its server (check 14). Heddle's test message has that request (section 10).
- **Why predictions:** the drag rule is decided on the client against what it sees; between a chip and the server's change (a tick in single player, 50 to 150 ms on a server) the face would otherwise still be there to chip twice. A prediction the server never confirms (refused: out of reach, a forged list) comes back after a second.

## 4. The inner guide in x-ray: one layer at half see-through

### 4.1 What the trial did

It drew every face of the guide's skin flat gold at `alpha xray` with no depth test and no culling (`Trial2.XRAY`), the far side of the shaft and the insides of the knob and ring included, so where layers overlap on screen the gold builds up (two layers at 0.5 cover 75%, three about 88%). The author answered 90 "A": one layer at half.

### 4.2 The candidates, and the protocol for the one chosen

| Candidate | Exact? | Cost and risk | Verdict |
|---|---|---|---|
| **(a) Back-face culling alone** | No: removes the far side, leaves overlaps where the staff is not convex along the view (the ring in front of the shaft) | None beyond today's | **The fallback** (`cull`), built first |
| **(b) An off-screen colour target:** the guide drawn opaque into a target of Heddle's own, then drawn back over the frame as one quad at the alpha | **Yes, for a flat colour:** the guide is one flat colour, so only "each pixel covered once" matters, and an opaque draw into its own target does that whatever the order; no depth buffer is needed | A screen-sized texture; binding it mid-frame without upsetting Iris (the protocol below); one quad | **The default** (`target`) |
| **(c) Depth-only, then colour at depth-equal** | Only if the depth were right | The wood stands in front of the guide and defeats a depth-only pass; forcing it leaves the guide's depth in the main buffer, which Iris's composite passes read | **Rejected** |

A stencil buffer would also give "each pixel once", but the game's main target has none unless a mod enables it.

**The protocol for (b)** (check 1, read from Iris 1.8.14 and checked against the installed jar): Iris swaps the game's shaders for the pack's only while it believes the main target is bound, a flag set only through `RenderTarget.bindWrite`; every program it swaps in binds Iris's own framebuffer when applied and the main target again when cleared. So a raw framebuffer bind would send the guide into Iris's buffers, and a raw restore would leave Iris's flag off for the rest of the frame (particles, clouds, rain unshaded). The build:

1. At entry, read `GL_DRAW_FRAMEBUFFER_BINDING` only to name the `RenderTarget` that is bound: the main target, or the level renderer's translucent target (Fabulous graphics without Sodium). Anything else: draw `cull` this frame (logged once, with the bound id, so a comparison of `target` against `cull` is never cull against cull unseen).
2. The target is a vanilla `TextureTarget(width, height, false, Minecraft.ON_OSX)` sized to the main target's `width` and `height`, compared every frame (NeoForge 21.1 fires no event on a resize) and resized before use.
3. `setClearColor(0, 0, 0, 0)`, `clear(ON_OSX)`, then `bindWrite(false)` again (`clear` leaves framebuffer 0 bound).
4. Draw the guide opaque into it: blend off, depth test off, depth mask off, `position_color`.
5. In a `finally`: `bindWrite(true)` on the `RenderTarget` named in step 1 (under Iris this turns its overrides back on; it also puts the viewport back).
6. Draw the target back with `position_tex_color`: blend translucent, depth test off, **depth mask off**, identity model-view and projection, both saved and restored.
7. The whole pass in `try`/`finally`, so no failure leaves Heddle's framebuffer bound for the rest of the frame.

Iris does not resize, wrap or redirect a target a mod makes, and a pack reload needs nothing for it. **Why the game's shader for the quad, not one of Heddle's own:** with the author's `allowUnknownShaders=false`, a shader Iris does not know, drawn while it swaps shaders, draws nothing at all (check 2). **What the pack does to the quad** (check 2): it becomes the pack's `gbuffers_textured`, which discards alpha below 0.1, lights it as in full light and passes it through the pack's later passes (bloom, tone mapping); if the pack sets a blend of its own there, it wins. So "the alpha seen is the alpha set" holds with shaders off; with the pack on, the author's row asks how the gold looks. A third way (drawn after the level, where no pack touches it, over the hand) is kept in mind if the pack's colouring disappoints; not built.

**So:** `xray_layer` in `heddle-client.toml`: `target` (default) or `cull`; read each frame. An unknown framebuffer draws `cull` for that frame (step 1, logged once); an exception while making, binding or drawing the target draws `cull` for the session (logged). The order of the steps, with steps 2 to 4 inside the try whose finally is step 5, is `TargetProtocol.run`, which a plain test records against a stand-in (built after the review of `715ea608`). The quad's alpha is a rounded byte, so the 0.1 floor is 26/255, which passes the shaders' 0.1 test; its blend is the translucent one, which keeps the destination's alpha. The guide stays one flat colour, as the trial's was.

### 4.3 The alpha

`xray_alpha`, default **0.5** ("half transparency", answer 90), **0.1** to 1 (check 2: below 0.1 the pack's program discards the quad), read each frame; `/heddlelook alpha <a>` sets and saves it.

### 4.4 `tint` (answer 91)

`guide_mode`: `xray` (default) or `tint` (the trial's: the body's own faces where the guide lies behind them warmed, `0xFFFFC890`; nothing extra drawn, the safest under shaders). The setting's comment says it is kept until the shaders-on rows are in. The trial's `translucent`, `outline` and `overlay` are not built. The guide's own cells, once uncovered, are drawn in the guide's colour in the solid body in every mode (the trial's "gold staff core", passed).

## 5. The chip's outline through blocks (answer 92)

```java
// dev.acemagex.heddle.api.client, since 0.13.0
/** The cells a chip would take (indices in the body's grid) and the box round its whole cube, in cell units of the grid's frame (an AABB: min and max both edges, so a single cell at (x, y, z) is x..x+1); the box may reach outside the grid. */
public record ChipOutline(IntList cells, AABB cube) { public static final int MAX_CELLS = 729; }   // 9x9x9
```

- **Who decides what:** the client mod works out the chip under the crosshair each frame and hands it to `BodyHandle.outline(...)`; Heddle draws it.
- **The three ways, switched in the game** (answer 92): `chip_outline` in `heddle-client.toml`: `cube`, `cells` or `both` (the cube's box bright, its cells faint); default **`cube`** until the author has tried them. Read each frame; `/heddlelook outline cube|cells|both` sets and saves it, with no restart.
- **Colours:** a warm white (`0xFFFFE8A0`); the cells in `both` at a third of the alpha. **No red anywhere** (answer 92): `ChipOutline` carries no colour and no kind of cell.
- **Drawn through wood and blocks:** lines, no depth test, the game's line shader, `OutlineWidth.MEDIUM`, in the see-through pass (section 6); with the player's `outline_through` false (0.12.0's fallback) they are depth tested.

## 6. The order among Heddle's see-through drawings

- **One pass, one listener, a fixed order:** at `AFTER_TRANSLUCENT_BLOCKS` (0.12.0's stage for its outlines: after the translucent terrain and, under Iris, after its flush of held-back entities and block entities), an internal `SeeThroughPass` calls, in this order: **(1) block outlines** (0.12.0's `OutlineService`, whose own listener is removed and its drawing called from here, unchanged); **(2) chip outlines**; **(3) x-ray guides**. Each ends its own batch before the next starts, so the order on screen is the order of the calls; each is caught on its own (as `OutlineService` catches inside its drawing today), and the guide's framebuffer work is in its `finally` (section 4.2).
- **Why a caller cannot get it wrong:** no caller draws; a mod declares, Heddle orders. A plain test asserts `SeeThroughPass.ORDER`.
- **The guide over the chip outline** (the author: the staff "should render over the chipping guide"): drawn last at 0.5, so where they cross the outline shows through the staff at half. While a body with a guide is shown, the guide also draws over a block outline where they cross.
- **After the pass:** the tripwire layer, translucent particles, clouds and weather, then the hand, which stays over the guide (check, "Checked and found sound").

## 7. Picking a cell, and held samples that carry a list of chips

### 7.1 `PickShape.Cells`

```java
/** A grid of cells, one cell 1/resolution of a unit, at most CellGrid.MAX_BLOCKS blocks a side. Since 0.13.0. */
record Cells(CellSnapshot cells) implements PickShape
// clip: the trial's CellRay (Amanatides and Woo) in the shape's frame; ShapeHit.part = the cell's index; ShapeHit.face = the face entered, in the shape's frame; point in model units
// outline(): no box (a body's hover outline is the chip outline instead; Picker.drawOutline skips Cells shapes)
```

- **Stored and sent:** `{ "type": "cells", "cells": <CellSnapshot> }`; sent type byte 2.
- **A body's pick** (`Drawing.Body.pick`) uses a `Cells` shape over `BodyHandle.drawn()` (the live grid less predictions), so a predicted chip is not picked again; the picker gains bodies as volumes beside props and pick volumes, under the body's key, nearer than blocks and entities as today, its riding entity ignored.
- **`ClientHover` and `PickSample` keep the world face** (nearest direction, as today); the grid's own face is `BodyHandle.aimed()` (check 9).

### 7.2 The chip list in a sample

```java
/** One chip a client decided: a cell of the stroke's grid, the face it was taken by in the grid's own frame, a byte of the caller's. Since 0.13.0. */
public record CellChip(int cell, Direction face, int tag) { /* 0 <= cell < CellGrid.MAX_CELLS; 0 <= tag <= 255 */ }

public record PickSample(Optional<Anchor> at, Direction face, int part, int millis, List<CellChip> chips) {
    public static final int MAX_CHIPS = 32;
    public PickSample(Optional<Anchor> at, Direction face, int part, int millis) { this(at, face, part, millis, List.of()); }   // kept
}

// dev.acemagex.heddle.api.client.Picks gains (Heddle implements):
/**
 * Adds a chip to the held stroke. True when taken; false only when no HOLD stroke is open on a body or a Cells volume, or
 * the crosshair is on another volume than the stroke's (check 8 c, d). As built (after the review of a0034e58): every
 * waiting chip leaves at the next frame, in samples of at most MAX_CHIPS (several in that frame when more wait), each
 * reporting the hit the first waiting chip was decided on; chips still waiting when the stroke ends go in a last sample
 * before its release. Call it before predicting the chip's cells. Client thread. Since 0.13.0.
 */
boolean chip(CellChip chip);
```

- **Chips ride `SAMPLES` only** (check 8 a): the picker sends the `PRESS` before the listener hears it, so the press's own chip rides the next sample, which is kept at once. A sample holding chips is always kept at once (a chip waits at most a frame). `PRESS`, `RELEASE`, `CANCEL` and `CLICK` carry none.
- **Grids stay out of `nearestOther`** (check 8 d): a stroke on a grid does not move onto another volume; a chip always belongs to the stroke's own grid. A handler ignores chips on a volume that is not a grid.
- **Why the client decides and lists:** a drag crosses faces faster than samples come (a sweep across a block face at 16 cells is 16 faces in a quarter of a second). The client's step half sees `drawn()` and `aimed()` every frame, applies the drag rule, calls `chip(...)` and `predict(...)` for each chip. The server replays.

### 7.3 What the server checks, and the handler's replay

- **Heddle's pick service**, added to 0.10.0's checks: at most `MAX_CHIPS` chips a sample (also refused when read); chips only on `SAMPLES`; each `tag` within a byte and `cell` within `CellGrid.MAX_CELLS`. **As built:** each of these is a rule of the forms themselves (`PickSample`, `CellChip` and `PickReport` refuse a breach when made, and the sent form refuses it when read, before allocating), so a report that breaks one never reaches the gate: it fails to decode, as a report past its other caps does, and the connection ends as for any malformed message. No new `PickGate` refusal kind was needed. **The server's own `CANCEL`** (a new press, logout, death, travel), built from the last sample it delivered, has its chips stripped (check 8 b).
- **The handler's replay** (common, for every mod that carves):

```java
/** Implemented by Heddle only. Since 0.13.0. */
public final class CellReplay {
    /**
     * For each chip of one sample, in order: refused when its cell is outside the grid or not solid, its face (grid frame)
     * not open now, the centre of that face (placed in the world by `where`) farther than `reach` plus `where.slack()` from
     * the eye, farther than `limits.fromHit()` cells from the sample's hit cell (its `part`), or past `limits.perSecond()`
     * for the stroke (check 10); or when the change would pass CellChanges.MAX_CELLS (LIMIT, check 7). Each chip kept is
     * handed to `take`, which names the cells it removes (the cube); they go at once, so the next chip sees them gone.
     * Never throws on anything a client sent. Returns one change (one version step) and the refusals with reasons.
     */
    public static Replayed replay(CellGrid grid, PickSample sample, CellWorld where, Vec3 eye, double reach, ReplayLimits limits, StrokeTally tally, Function<CellChip, IntList> take);
    public record Replayed(CellChanges changes, List<Refusal> refused) { }
    public record Refusal(CellChip chip, Reason reason) { }
    public enum Reason { OUTSIDE, EMPTY, FACE_COVERED, OUT_OF_REACH, FAR_FROM_HIT, RATE, LIMIT }   // not frozen
    /** The bounds are the mod's choice (Stint's); 0 means none. */
    public record ReplayLimits(int fromHit, int perSecond) { public static final ReplayLimits NONE = new ReplayLimits(0, 0); }
    /** Chips kept so far in one stroke, against the sample's millis since the press, for the rate bound. A mod keeps one per open stroke. Implemented by Heddle only (final). */
    public static final class StrokeTally { public StrokeTally(); public int kept(); }
}

/** Where a grid sits in the world, on the server, this tick. Implemented by Heddle only (check 11). */
public interface CellWorld { Vec3 toWorld(Vec3 cellPoint); double slack(); }   // slack: an entity's movement in its last tick, 0 at a block
// reached through Targets (implemented by Heddle only, so an abstract method may join):
Optional<CellWorld> cellWorld(MinecraftServer server, TargetIdentity target, Anchor at, PropPose pose, int resolution);
```

- **A forged list is refused by the handler, not trusted:** a covered face, outside the grid, out of reach, far from its hit, a sample of 33 chips (refused by the service), chips on a `RELEASE`: each a server row (section 11). What validity alone cannot see (a changed client taking any open face in reach, fast): the hit-distance and rate bounds, which Stint chooses; Heddle's test handler uses `fromHit` 4 (a 3x3x3 chip's reach plus one) and `perSecond` 200.
- **Clear and reset** send the whole grid again (a new snapshot), never a change (check 7).

### 7.4 The sent forms

- **A sample:** 0.10.0's flags byte gains bit 32 ("chips follow"); after the anchor, a var-int count (at most `MAX_CHIPS`, refused past it before anything is allocated), then per chip a var-int cell, a face byte (`get3DDataValue`) and a tag byte. The stored sample gains an optional `"chips": [ { "cell", "face", "tag"?: 0 } ]`.
- **A drawing:** type byte 3, `Body`: key, anchor, pose, snapshot, an optional guide mask, the look (two resource locations, an int), an optional pick input.
- **A pick shape:** type byte 2, `Cells`: the snapshot.

## 8. A collision shape from cells (answer 96)

```java
/** Implemented by Heddle only (a final class). Since 0.13.0. */
public final class CellShapes {
    public static VoxelShape blockShape(CellMask cells, int bx, int by, int bz);              // grain 1, exact (answer 96)
    public static VoxelShape blockShape(CellMask cells, int bx, int by, int bz, int grain);   // grain divides the resolution
}
```

- **How vanilla builds a shape from a grid** (read from NeoForge 21.1.265's patched sources): a `VoxelShape` is a `DiscreteVoxelShape` plus the coordinates of its grid lines. `BitSetDiscreteVoxelShape` has a public constructor and a public `fill`; `CubeVoxelShape` is final with a protected constructor, and `Shapes.create` makes one only on a grid of at most 8 a block, so 1/16 boxes come out as `ArrayVoxelShape`, which is public and not final with a protected constructor taking the lines. **So the helper** fills a `BitSetDiscreteVoxelShape` straight from the cells and wraps it in a private subclass of `ArrayVoxelShape` nested in `CellShapes` (in the api package, so the api names no internal class: check 11), and returns `Shapes.empty()` and `Shapes.block()` themselves for an empty and a full block (vanilla and Lithium test them by identity: check 13). The same solid as vanilla's joins, built in one pass. `Entity.collideBoundingBox(Entity, Vec3, AABB, Level, List<VoxelShape>)` is public static in 1.21.1 (`Entity.java:938`).
- **Lithium 0.15.4** works through `getCoords` and the discrete shape, so it serves any subclass; its experimental block caching is off in this pack (check 13).
- **The bench** (a plain test that prints, first run on this machine, 2026-12-13): building the shape of a whole block, a carved one (3,712 cells left) and a checkerboard: under 0.25 ms each (the whole block's figure is the first, unwarmed); one Y collide of a player's box against each: 4 to 6 microseconds. `VoxelShape.clip`, which builds `toAabbs()` on each call and runs every frame on the block under the crosshair, is timed too (check 13).
- **The client predicts its own movement,** so both sides build the same shape: the helper is common, pure, and a test compares the shapes from a grid and from its sent copy.

## 9. Photon's switches on (answer 100)

The author's `minecraft/config/heddle-client.toml` holds `photon_tint = false` and `photon_beam = false`; a changed default never changes a value already in a file. So the keys are **renamed**: `photon_tint` to `photon_colour`, `photon_beam` to `photon_beams`, both **true** by default; NeoForge drops keys the spec no longer has and writes missing ones at their defaults (check, "Checked and found sound"). Their comments lose "Unseen, a trial". `testing.md` and the README say the old keys are dropped on the first launch; a first-load test reads a file holding the old keys and finds both on.

## 10. Test commands and the author's checklist

### 10.1 Commands, under `-Dheddle.test=true`

Heddle's test commands are top-level commands registered only under the test switch (`/heddlescene`, `/heddletimed`; review 3), so these follow them. **Server, `/heddlecarve`:**

| Command | Does |
|---|---|
| `/heddlecarve here [block\|log]` | A body (1 or 1 x 2 blocks, 16 a block, stripped oak) standing in the air space in front of the face looked at, anchored on the top face of the block under it and turned toward the player, with the trial's placeholder staff as its guide, pickable (`HOLD`, attack) |
| `/heddlecarve ride [block\|log]` | The same on top of the entity looked at (an armor stand: a mob's head pitch makes the body nod) |
| `/heddlecarve block` | The walkable carved test block (10.3) at the air space looked at |
| `/heddlecarve size 1\|2\|3` | The chip's size (also sneak and scroll while aiming at the body; the action bar says it) |
| `/heddlecarve reset` / `clear` | Whole again (a new grid) / everything gone |
| `/heddlecarve status` | Cells left, the grid's version, chips taken and refused by reason, staff cells lost, and from the client's last report the last and slowest re-mesh |

**Client, `/heddlelook`** (the player's settings, written to `heddle-client.toml` so they last; registered always, since they are settings, not tests): `outline cube|cells|both`, `guide xray|tint`, `alpha <0.1..1>`, `layer target|cull`, `draw buffer|immediate`.

**The test message** (Heddle's own, under the test switch): the server sends a body's scene whole, then its changes; the client asks for the whole grid again when `apply` fails.

**As built** (a review of `76ecc86f`, finding 4): the chip's size is the client's (the server cannot set it), so `/heddlecarve size` was built as the client command `/heddlechip 1|2|3`, beside sneak and scroll; the size rides in each chip's tag. `status` gives cells left, the grid's identity and version, chips kept and refused by reason, staff cells lost, ruined or not and the watchers; the client's re-mesh times are not reported (nothing sends them), and the frame-rate row (F3) stands in for them. The messages are `heddle:test_carve` (to the client: the workpiece whole, one change, or its removal) and `heddle:test_carve_ask` (to the server).

### 10.2 The test handler (Heddle's stand-in for Stint's step)

- **Cube chips:** a chip of size n at a cell and face (grid frame) takes the n x n x n cube going n cells into the wood from that face, across the face's two other axes, an even size leaning toward the side of the cell the crosshair is on (from `CellAim.point`; the lean rides in `CellChip.tag`), every solid cell inside it, buried ones included.
- **The drag rule** (his words with answer 93; check 4), a pure function on a remembered pair `seen` (cell and face):
  - **On the press:** chip the pair under the crosshair; set `seen` to the pair under the same ray after the chip (picked again at once against the predicted grid).
  - **Each later frame with the button down:** chip only when the crosshair's pair differs from `seen` **and** the ray moved since the last frame; then set `seen` to the pair under the ray after the chip. **On a frame with no chip,** set `seen` to the pair under the crosshair.
  - So the face a chip uncovers under the crosshair is skipped however the mouse jitters on it; leaving it and coming back chips it (93 "A"); a sweep chips each new face once; a riding body moving under a still crosshair takes nothing. The plain test's four cases are exactly those, on (seen, current pair, moved, chipped).
- **Staff cells are taken like wood** (answers 94, 95): no refusal, no warning before the chip, no red. **Ruin, as a stand-in for Stint's rule (94 "A", any staff cell lost):** when a chip first takes a guide cell, the handler says so once in chat ("The staff is ruined: N of its cells were chipped away"); carving goes on, and `reset` clears it.
- **The server's half** replays each sample's chips with `CellReplay` and the same cube rule, sends the change to every player watching, and counts refusals by reason for `status` and the rows.

### 10.3 The walkable carved block (collision)

Allowed by the plan session (section 12): `heddle:test_workpiece`, a block with a block entity holding a `CellGrid`, **registered only when `-Dheddle.test=true` is set**, on both sides; nothing in the jar's normal path, the pack or any data file names it. Made with `Properties.dynamicShape()` (otherwise each state caches its collision shape at load), `noOcclusion()` and `RenderShape.INVISIBLE`, drawn as a body; its collision and outline shapes both the exact cells (a coarser outline would be hit first when aiming into a hollow, and the body could no longer be carved deeper: check 13), built at each change into a `volatile` field (the shape is read from other threads: pathfinding, render regions), synced to clients by the block entity's update packet, carved by the same test handler. `node tools/suite.js check` and the headless ID check run with and without the switch; `testing.md` tells the author that a world saved with the block loads without the switch with the block gone, so he uses a throwaway world.

### 10.4 The author's checklist (a new section of `suite/heddle/docs/testing.md`)

The trial's rows on the release, shaders off and on (Complementary Reimagined through Iris), daylight, a dark cave, under water: the body (looks and lights like wood, grain the right way, face shading like the trial's, no seams; still wood straight after switching the pack on and off and after F3+T; no shadow under the pack, expected; a torch in hand lights it smoothly), the x-ray guide (half see-through everywhere and over the outline; rain, particles and Photon effects still look shaded while it shows; how the gold looks at 0.1 and 0.5 under the pack), `tint`, the outline seen through wood and blocks, dragging (press and hold still: one chip; jiggle on the revealed face: nothing; leave and come back: it chips; sweep: each new face once), sneak and scroll sizes, the ruin line, riding an armor stand moved by `/tp`, the carved test block (walk into its hollows, stand on its cells, aim into a hollow and carve deeper), `/heddlecarve here` twice in the same place (the second log is whole), Photon's tint and beam now on (and the old keys gone from his file), and the frame rate (F3) before, with a whole log and with a heavily chipped one. **To compare and report** (the plan session numbers them once the release is in his game): `chip_outline` cube, cells, both (`/heddlelook outline ...`); `xray_layer` target against cull where the ring crosses the shaft, shaders off and on (`/heddlelook layer ...`); `body_draw` buffer against immediate under his pack (`/heddlelook draw ...`).

## 11. How it is proven

- **A JOML trap kept out** (found by the third trial's session, B-177, 2026-12-13; confirmed by the analyst's `javap`): JOML 1.10.5's `Quaterniond.rotationX` ends in `set(sin, 0, cos, 0)`, a wrong turn. Heddle's frames use `Quaternionf`; any turn in double precision here uses `rotationAxis` or `rotateX`, and one plain test pins a quarter turn about x ((0, 1, 0) to (0, 0, 1)).
- **Plain Java:** the grid (removals, adds, `apply` refusing a wrong `from` or grid id, versions, `open`, identity kept by `copy` and the forms), its forms round trip, caps refused before allocating; `CellChanges` (zig-zag deltas, the 16,384 cap); the mesher (1,536 / 2,560 / every face of a checkerboard; the guide's skin; winding outward; the game's direction order); face shading; the pick ray (`Cells.clip`: hits, the entry face, starting inside, missing); `CellReplay` (each reason, a chip after a chip in one call, never a throw on a forged chip, LIMIT); predictions' expiry and drop; the collision helper (whole block = `Shapes.block()` itself, empty = `Shapes.empty()`, a carved column, grain, the sent copy, the bench); `SeeThroughPass.ORDER`; the drag rule's four cases; the target protocol's order of calls (against a recording stand-in); the renamed Photon keys and new settings' first-load test; the JOML pin.
- **The headless test world** (module H, `minecraft/kubejs/server_scripts/test_world/tests/h25_heddle_carve.js`, gated as H23 and H24 are; `-Dheddle.test=true`): the grid reaching a late watcher whole and then by changes; a sample's chips replayed (the cells gone in the server's grid); each forged form refused by the handler or the service; collision (a stand-in on the carved test block stays up on cells and falls through a carved column); the server's own `CANCEL` carrying no chips. **As built:** H25's five rows (testing.md, section 2) take the forged forms a handler refuses on a server (`FACE_COVERED`, `OUTSIDE`, `OUT_OF_REACH`); the rest is proven by plain tests, which need no server: `FAR_FROM_HIT`, `RATE`, `EMPTY` and `LIMIT` in `CellPickTest`, a sample of 33 chips, chips on a `PRESS`, `RELEASE`, `CANCEL` or `CLICK`, and the server's own `CANCEL` carrying none in `ChipPicksTest`.
- **Suite rule 8:** it marks data keys in a mod's `schemas/kinds.json`; Heddle 0.13.0 adds no data kind, so it has nothing to mark. As the plan session ruled: each behaviour acted on in the world (chips replayed into the server's grid; a carved shape stopping an entity) gets a watching server row and a fault run by hand that stops at its own row, with the run folders in the report, and the report holds one paragraph on what extending the check would need.
- **Mutants** (`node tools/suite.js mutants`) as every release; nothing in the build's rules changes.
- **Only the game can show:** every drawing and every feel (10.4).

## 12. Rulings and questions

**Ruled by the plan session (2026-12-13):** (1) the test-only block, on the conditions in 10.3; (2) rule 8 by rows and faults run by hand, the check not extended on this branch; (3) the test world file `h25_heddle_carve.js`, gated as H23 and H24.

**For the author's round, not before:** the three comparisons at the end of 10.4, each a setting with a command.

## 13. Every change, for the record

- **Added (common `api`):** `CellGrid`, `CellMask`, `CellSnapshot`, `CellChanges`, `CellChip`, `CellReplay` (with `Replayed`, `Refusal`, `Reason`, `ReplayLimits`, `StrokeTally`), `CellWorld`, `CellShapes`, `BodyLook`; `Drawing.Body`; `PickShape.Cells`; `Targets.cellWorld`.
- **Changed, additively:** `PickSample` gains `chips` (four-argument constructor kept); `Drawing` and `PickShape` gain a case; `Scene.FORMAT` unchanged.
- **Added (client `api`):** `BodyHandle`, `CellAim`, `ChipOutline`; `SceneHandle.body(key)`; `Picks.chip(CellChip)`.
- **Settings (`heddle-client.toml`):** new `guide_mode` (xray), `xray_layer` (target), `xray_alpha` (0.5, from 0.1), `chip_outline` (cube), `body_draw` (buffer); renamed `photon_tint` to `photon_colour` and `photon_beam` to `photon_beams`, both now true.
- **Internal:** `SeeThroughPass` owns `AFTER_TRANSLUCENT_BLOCKS` (0.12.0's outline listener folded into it, its drawing unchanged); the mesher, the bodies' buffers and the format probe, the guide's target; the picker takes bodies (no hover box), keeps grids out of `nearestOther`; the pick service checks chips and strips them from its own `CANCEL`; the test handler, commands, message, and the test block.
- **Network version "6".**
