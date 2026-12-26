---
title: "Stint Carving, Patterns & Tracing"
summary: "stint:workpiece exact voxel collision, stint:carve cube/plane chipping, x-ray guide rules, ruin/remains, patterns, and stint:trace."
kind: spec
status: active
updated: 2026-12-25
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/work/**
  - suite/stint/src/main/java/dev/acemagex/stint/pattern/**
depends_on:
  - suite/stint/docs/architecture.md
---
# Carving, Patterns & Tracing

Stint provides two general-purpose crafting mechanics — **`stint:carve`** (chipping a voxel or block workpiece around an inner guide) and **`stint:trace`** (following polylines on a surface) — along with the **`stint:workpiece`** block and in-game **`stint:pattern_editor`**. Neither mechanic names any consumer mod; packs or other suite mods supply patterns, path files, sequences, yields, and failure `remains`.

## Workpiece Block (`stint:workpiece`)

`stint:workpiece` is a general Stint block whose block entity holds a 16-cells-per-block voxel mask (`CellGrid`, shared between server and client through Heddle `0.13.0`+):

- **Sizes:** Supports single-block workpieces (`16 x 16 x 16` cells) and two-block-tall workpieces (`16 x 32 x 16` cells, added in `0.10.0` via block-state `part`: `single`, `lower`, `upper`, with one grid stored in the lower block and either half breaking with the other).
- **Exact collision:** Placed workpieces compute exact cell-level collision shapes for players, mobs, and dropped items on both server and client, rebuilt as chips land. (Future entity-mounted workpieces keep a plain bounding box until the carved item is freed.)
- **Rendering:** Every loaded workpiece renders via the registered client scene `stint:workpiece` using Heddle's GPU-buffered `CellMesher`, rebuilding only when cells change.
- **Target matching:** A target file matches a placed workpiece with `heddle:block_blob` and `max_size: 1`.
- **Public access:** System mods interact with workpieces through `StintApi.workpieces()` (`place`, `placeFrom`, `take`, `placedFrom`, `is`, `cells`).

### Placed From an Item & Taken Back (`0.14.0`)

The block has no item of its own while it is whole. A mod decides which item starts a carving and calls `placeFrom` when a player uses it; the piece, one block or two tall, keeps a copy of that one item, components and all, in its block entity.

- **Placing** follows a block item's rules: it refuses a place that is not replaceable, that a player or mob stands in, or where the player may not build, and it asks the game's place event, so protection mods and Heddle's guards can refuse it. A refused placing changes neither the world nor the stack, and a placing that answers `DONE` is final, also inside an item's own `useOn`. The order is fixed (`WorkpiecesImpl.set`): set all its blocks, ask the event, then tell the neighbours. With normal updates the first half removes itself, or parts the tall grass it stands in, before the second is there. Test a change here over tall grass, since short grass hides it.
- **Unused**, the piece gives its item back exactly once: dropped when a player, an explosion or a machine breaks either block, or lifted off by hand.
- **Half worked**, it comes back as `stint:half_worked`, a stack of one that holds the first item, the cells left and the stint with its scores and inputs. It is an item of its own, so a half-carved log cannot be placed or crafted with as a log and come back whole. Used on a block it is that piece again, and the stint goes on at the next touch. It goes on under the target file it began under, and what a step holds of the world (a line to trace) moves with it. With that file gone, what the stint drew is dropped and a new stint may begin. Deadlines run on while it is carried.
- **Used**, it gives nothing: a stint completed or failed on it, so a harvest or `remains` never comes on top of the item.
- **Lifting off** is a sneaking right-click with an empty main hand (`take`). What the off hand holds does not matter, and while a player could lift the piece its outline is the full block, since sneaking lowers the eye and a thin piece would slip out of the crosshair. It goes into the empty hand, so a full inventory does not stop it, and rests there until half a second after the click is let go, so a held click does not set it down again. Tracing and chiselling with an empty hand therefore need the player to stand up.
- **In work**, only the player at it lifts it, which ends the stint there (`TARGET_GONE`); a second player is told why not. Nobody breaks it by hand until that player has left. Explosions leave it alone until its stint ends or is reset. What asks no guard (a machine that breaks blocks, a command) breaks it even so: it then drops half worked, its stint and what that drew in it (or, where the stint cannot go along, its cells alone, and what was drawn beside it). A creative player may break it at any time.
- **A stint with props, a choreography, a live mechanic or a finish under way** belongs to its place: its piece is not lifted or broken by hand until that is over. So does one in a step that cannot move its state (`StepType.moved`, by default none can; carving, tracing and chiselling can).
- `placedFrom` reads the item, used or not, so that what is made can depend on it. In data a rule reads it by the name [`placed_from`](data-formats-crafts.md) (0.19.0), also once the piece is gone, and a target file can be [for certain items and patterns only](data-formats-crafts.md#which-workpieces-a-target-file-is-for) (0.21.0). Clients are not sent it. A creative break drops nothing, and a piece placed by code (`place`) has no item.

## Carving (`stint:carve`)

`stint:carve` operates at either **`resolution: 16`** (chipping cells inside a `stint:workpiece`) or **`resolution: 1`** (chipping real blocks of a `heddle:block_blob` through Heddle's no-tool break with drops discarded, updating zone watches via `setExpected`).

### Chip Sizes & Drag Carving

- **Chip sizes:** Cycled on the carving tool with **sneak + scroll**, the new size named beside the work for two seconds:
  - `1 x 1 x 1` cell (detail work)
  - `2 x 2 x 2` cube (even sizes lean toward the side of the cell nearer the crosshair)
  - `3 x 3 x 3` cube
  - **`plane`** (workpieces only, `0.7.0`+ on Heddle `0.14.0`): removes the entire single-cell layer through the aimed cell on press (hitting guide cells just like wood).
- Cubes penetrate `n` cells inward from the struck face, taking buried cells inside the cube volume.
- **Drag rule (`0.7.2` / `0.12.2`):** Holding attack drags carving along the surface instead of requiring individual clicks:
  1. The initial press chips the aimed face.
  2. While held, each subsequent chip applies only when the crosshair moves onto a **new** face — never digging straight into faces uncovered by the current stroke under an unmoved or leaning crosshair, even while walking (`CarveFrames.drag`).
  3. Any face uncovered during the stroke is skipped until the crosshair leaves it and later returns, allowing intentional back-and-forth passes to dig deeper.
- **Prediction & server replay:** Because quick sweeps cross more than 20 cells/sec, the client decides chips post-picker (`RenderLevelStageEvent.AFTER_SKY`) and sends short chip batches inside Heddle `HOLD` pick samples. The server replays every chip in order against its authoritative mask, rejecting out-of-reach or occluded faces. A pass that draws another dimension through a portal (Immersive Portals switches the client's level for it) is skipped (`OwnView`), or the stroke would forget the face it has just laid bare and chip it again; the pattern editor skips it too.

### The Tool at Every Chip (`0.24.0`)

A carving whose `needs` names a tool asks for it at every chip, not only to begin: the author's choice, 2026-12-25 ("Yes, for every cut. If you switch away from the tool, you can't cut until you hold it again"). With anything else in hand nothing is cut, on the client or the server, and nothing counts: no slip, no failure. Putting the tool away ends the stroke. A carving that names no tool takes any hand. [What is asked again](data-formats-crafts.md#the-tool-asked-again).

### Visual Guides & No-Warning Ruin

- **Inner guide (`x-ray` default):** The target shape inside the wood renders through solid wood as a single nearest-skin layer at a quarter strength (Heddle's client setting `carving.xray_alpha`, default `0.25`), drawn **on top of** the chipping outline so overlap stays crisp. `tint` mode remains available as a fallback client setting for shader testing.
- **Chipping outline:** Drawn see-through (`outline_through`) underneath the inner guide. Players can switch between three modes via client setting `chip_outline` or `/heddle look outline cube|cells|both` (outer cube box, every cell box, or both).
- **No warning on guide cells:** Guide cells inside a chip outline have **no distinct warning colour** (no red highlight). Players must read the inner guide and chip carefully.
- **Instant ruin & `remains`:** Chipping **any** guide cell ruins the workpiece immediately, failing the stint (`FAILED`). On failure, the sequence's `remains` block (added in `0.7.0`) gives fallback items (such as a broken staff item), runs any configured Heddle outcomes over them, and optionally consumes the target (`consume: true`).
- **What the player reads:** "Failed: " and the step's own [`fail_text`](data-formats-targets-and-sequences.md#a-sequence-file-datanamespacestintsequencepathjson), else "a cut went into the shape" (`0.22.0`). A step type of another mod gives its own words with `StepType.failText`.
- **Completion:** `stint:carve` passes with score `1.0` as soon as **no cell outside the guide remains connected to the guide**, so players do not need to clear disconnected outer corners.

### Words Beside the Work (`0.22.0`)

Short words stand just right of the work a survival player looks at, and are gone once they have done what the words say. Stint shows them for every mod built on it, so a consumer adds none of its own for these:

| The work | The words |
|---|---|
| Any of those below that a player may begin or go on with, while they hold something else than the tool it asks for (`0.24.0`) | The `reason` its `needs` gives, such as "Take a drawknife to it" |
| A whole workpiece with no stint on it that a target file is for | Right-click to start |
| One placed from an item and chipped, or put down half worked; a workpiece whose stint nobody is at; blocks whose carving nobody is at; one's own work whose carving comes next and has not begun | Right-click to go on |
| A carving this player is at, until they have changed the chip once | Sneak and scroll to change the chip |
| Work somebody else is at; a workpiece used up or ruined; one that no target file is for; a piece the click would lift off instead; blocks of the world with no carving begun | None: a client is not told which blocks a target file is for |

- They are drawn on the screen at the place where the work is seen (`BesideWork`, `WordPlace`), so nothing in the world covers them; never over the crosshair and never off the screen. With the work all around the player they stand by the crosshair. The [diegetic UI rules](../../../knowledge/gameplay/diegetic-ui/index.md) ask for both. Helve draws its own words the same way; Stint does not depend on Helve.
- What a right-click does on a workpiece with no stint, the server says (`Workpiece.Next`): it goes with the piece's block data, so after a `/reload` a piece is told anew when it changes or its chunk is sent again. In adventure mode nothing stands, since no stint can begin.
- A key other than the right button is called by its name.
- `config/stint-client.toml`: `words.show` switches them off (the chip's name then stands over the hotbar), and `words.chip_known` is what the game sets once the player has changed the chip, in any world.

## Patterns & the Pattern Editor (`0.10.0` / `0.12.0`)

Carving guides can be declared inline (`guide.boxes` / `guide.blocks`) or referenced as reusable **pattern files** (`data/<ns>/stint/pattern/<path>.json`), holding a `16 x 32 x 16` cell mask:

- `stint:carve` accepts `guide.pattern` (fixed pattern ID) or `guide.workpiece` (the pattern stored on the workpiece itself, locked at step start).
- **Foreign metadata preserved:** Any namespaced top-level key in a pattern file (for example, a magic mod's school or metadata) is preserved untouched across editor saves.
- **In-game Pattern Editor:** Operators (permission level 4) place `stint:pattern_editor` with `/stint pattern place` and export data files with `/stint pattern save` (folder and default namespace configured in `stint-server.toml`). Supports cubes, lines, planes, boxes, push/pull face extrusions (`0.12.0`), selection, copy/move/rotate/mirror, and full undo/redo. See [pattern-editor.md](pattern-editor.md) for controls.

## Tracing (`stint:trace`)

`stint:trace` lets players trace one or more polylines across a surface (block faces, a vein web, or a workpiece/station surface) by holding use with a tracing tool:

- **Pluggable path sources:** Sequences name a path source registered through `RegisterStintEvent.tracePath`:
  - `stint:points` (explicit polylines in data)
  - `stint:web` (outer-shell vein web, `0.8.0`)
  - Custom sources registered by system mods.
- **Persistent strokes (`0.11.0`):** Players may draw across any number of strokes; all drawn progress persists until the step resolves. (The older `legs` setting was removed in `0.11.0` and is refused at load.)
- **One stroke (`0.16.0`):** With a `"stroke"` the first stroke is the only one. A fresh press begins it; a button already held does not, nor does the click that lifts a piece (sneaking, with an empty main hand), which is left to the block. It ends once: at the end of the line, when the button comes up, when the server's ticks since the press run out, after four ticks of looking away, when a screen opens, when the other button begins a held stroke elsewhere (since Heddle 0.24.1), when the next step ends it (`ended_by`, a `clock`), or when the player leaves. The step then passes with what was covered, and a player who is still there is told why if it was cut short. One cut off by a restart ends as left. Left before the press, the line waits. `StepView.stroke()` tells another mod when it began and how it ended (`StrokeView`, `StrokeEnd`).
- **Sampling & scoring:** While use is held, the client samples crosshair hits in the target's local `(u, v)` frame (~20 quantised samples/sec) and stamps a growing Heddle ribbon stroke (`TraceStroke`, isolated from scene rebuilds so server updates never abort active strokes). The server validates timing and geometry against the path within tolerance, passing once required coverage is met and scoring `coverage * accuracy`.
- **Wall outline:** On block-face wall traces, the holder sees a depth-tested face outline framing the trace area; carved workpieces omit it.
- **Two-block workpieces:** `stint:trace` currently refuses two-block-tall `stint:workpiece` blocks.

### Dedicated Tracing Station (Planned View Seam)

For small, intricate patterns (such as carving glyphs onto the four sides of a slender item), world-scale aiming is too coarse. The settled design for zoomed tracing (validated in a prototype trial) is:

- **Dedicated general station:** A standalone tracing station (not tied to any single system mod) accepts the target item, keeps tracing reusable across mods, and lets any consumer supply item/glyph previews through Heddle describers.
- **In-world zoom & 6-side quarter-turns:** The item stands on the station in the world; the player's camera narrows FOV like a spyglass while controls rotate the item in 90-degree quarter turns to present all six faces (four sides + two ends).
- **Client seam:** `stint:trace`'s client half reserves `TraceView` for this station camera/rotation layer once the station block is built.

### Related Heddle Defaults

Heddle `0.13.0`+ ships Photon's code-driven tint and emitter-transform beam aiming switched **on** by default (configurable in Heddle's client config), used for carving/tracing and spell effects.
