---
title: "Heddle Scenes: Picking & Effect Slot"
summary: "Client/server pick volumes (Boxes, Cells, Faces), press/drag/release validation, and data-driven effects (Photon/vanilla)."
kind: spec
status: active
updated: 2026-12-25
covers:
  - suite/heddle/schemas/effect.schema.json
  - suite/heddle/src/main/java/dev/acemagex/heddle/scene/**
depends_on:
  - suite/heddle/docs/scenes-props-and-drawings.md
---
# Heddle Scenes: Picking & Effect Slot

## Picking

Each frame Heddle's picker tests the crosshair against every pick volume, against the blocks along its ray and against the game's entity hit. The nearest volume hit wins if nothing solid is nearer: it is outlined, the block behind loses its outline, and your `SceneListener.hover` hears `ENTER`, `MOVE` and `LEAVE`.

- **A shape** (`PickShape.Box`, `PickShape.Boxes`) is in its volume's posed frame. A whole face is `new AABB(0, 0, 0, 1, 1 / 64.0, 1)` at a face point with `PropPose.DEFAULT`.
- **A set of block faces (0.16.0):** `PickShape.Faces(List<BlockFace>)`, 1 to 512 faces, picked as one volume, for a trace along a vein's web that crosses many faces. Its faces are world blocks, so **its frame is the world**: the volume's anchor only ties it to its scene and its pose places nothing. Each face is a thin slab (0.01 either side of the face's plane), tested against the eye's ray in world doubles; the nearest face hit wins, its point is where the ray crosses that face's plane (a slanted ray included), the sample's `part` is its index in the list and its `face` that face's own direction, and its `at` is `Anchor.Face(face.pos(), face.face(), u, v)` of the face actually hit, exact on that face (to the report's step on the wire, 1/65535 of a face, as for every face point), not projected onto the volume's own anchor face (as a `Boxes` volume's samples are). A face behind a nearer solid block is not picked, on hover, at the press and through a held stroke alike (whichever faces volume of the scene the stroke is on; on other shapes a held stroke goes through blocks, as before); a held stroke moves from face to face within the volume. It has no box outline: draw your own (a `FaceOutline`). The server treats its samples as any others: the pick service checks each sample's place and reach.
- **A bent sheet (0.34.0):** `PickShape.Surface(Sheet)`, met where it is seen, from both sides: [A Bent Sheet](scenes-sheets.md).
- **Input** (`PickInput`): which buttons (`ATTACK`, `USE`) and a mode. A `CLICK` volume reports one `CLICK` per press of the key, however long it is held (the author's choice, 2026-12-11). A `HOLD` volume reports `PRESS`, then `SAMPLES` (about 20 a second, while the key is held, each against that volume, or when the ray leaves it, against the scene's other hold volumes taking the same button, so a trace crosses from one face onto the next), then `RELEASE`; a stroke that is cut short (its volume gone, the player gone, or a screen opened: up to 0.26.0 that one came as a `RELEASE`) ends with `CANCEL`, sent by the client or, for a player who left, died or travelled and for an end the server refused, by Heddle to your handler.
- **A press goes to the nearest volume that takes its button** (since 0.18.2), in sight and in reach as for the hover: a spike that takes only attack, lying over a web that takes use, leaves the right-click to the web. The hover, its outline and `Picks.hovered()` stay with the nearest volume whatever it takes, so there the spike is outlined. Before 0.18.2 such a press went to the game.
- **The game's own input is consumed** only by a fresh press that a volume takes, and the key's repeats while held; the block behind is not mined or used. Heddle's timed input comes first: when a beat claims the block behind, the attack is the beat's; and while a `/heddle calibrate` round runs, the attack key only taps, never picks.
- **A sample** (`PickSample`) gives the point hit as an anchor of the volume's own anchor type (a face's u and v, a zone offset, an entity-local point; on a `Faces` volume, always `Anchor.Face` of the face hit, since 0.16.0), the face of the shape it entered, the box's index and the time since the press. On the client your listener also gets the point in the stroke's own volume's frame (`ClientPick.locals`), also for a sample a held stroke took from another of the scene's hold volumes; such a sample's `part` is the box of the volume it landed on.
- **Another dimension in view (0.25.0):** a mod that shows one through a portal draws that world inside the player's frame, with the client's level switched. Heddle does not pick then: `Picks.hovered()`, a click and a held stroke keep what was found in the player's own level, and the hover's outline is not drawn in the other. Block cues and block and face outlines name blocks of the player's own level, so they are not drawn there either. Scenes there are drawn as usual. A mirror, or a portal within one dimension, is not covered: while one is in view, a volume that a creature covers can be hovered.
- **Reach:** a scene's `Reach(blocks, within)` lets its picks reach farther while the player's eye is inside `within` (a plot); your `PickHandler.reach` must give the same figure, since the server checks by it.

**Picking cells and carving by dragging (0.13.0).** A pickable body (and a `PickVolume` with a `PickShape.Cells`) is picked cell by cell: the sample's `part` is the cell's index; `BodyHandle.aimed()` (for the body hovered, and since 0.18.2 for one behind it that a press would go to) gives the cell, the face entered in the grid's own frame (not the world's: a riding body turns) and the point in cell units. While a `HOLD` stroke on a grid is held, your client half decides each chip from what the player sees (`BodyHandle.drawn()`) and hands it to `HeddleClientApi.picks().chip(new CellChip(cell, face, tag))`, and predicts it (`BodyHandle.predict`); up to `PickSample.MAX_CHIPS` (32) chips ride the next sample, which is kept at the next frame. Chips ride `SAMPLES` only; a stroke on a grid never moves onto another volume; the server's own cancel carries none. On the server your handler replays each sample's chips against its own grid with `CellReplay.replay(grid, sample, where, eye, reach, limits, tally, take)` (`where` from `HeddleApi.targets().cellWorld(...)`), which refuses a chip outside the grid, on an empty cell, at a covered face, out of reach, or past your bounds (`ReplayLimits`: how far from the sample's hit cell, how many a second), takes the cells your `take` names (a cube) and returns one change to send; it never throws on what a client sent.

**Planing (0.14.0).** A plane is the layer through the aimed cell at right angles to the face's normal, across the whole grid: `CellGrid.layer(face.getAxis(), coordinate)` gives its solid cells. Send it as one chip whose tag your own rule reads as "plane" (Heddle's test handler: `CarveCube.PLANE`) and let your `take` expand it, so it is replayed with every check a chip gets, and outline it with a `ChipOutline` with no cells, which is drawn as its box whatever `chip_outline` says. A layer holds at most 16,384 cells (128 by 128), the change cap, so one plane always fits a change; a second plane in the same sample may not, and is refused `LIMIT`.

**The target is your handler's to check.** Heddle vouches for the point, never for the thing that is named: a changed client may name a block 100 blocks away, with an offset that ends before its own nose. So ask `player.canInteractWithBlock(pos, 1)` and `level.mayInteract` first, and refuse an offset outside your zone. (Until its review Anneal's plate could be struck from afar so.)

**What the server checks before your handler hears a pick:** at most 40 reports a second; your handler is registered; the player is alive and not a spectator; the target is in the player's level; a stroke's later reports match its press (number, scene, target, volume, button); times never go back nor run more than half a second ahead of the server's own count; every sample's place is loaded and within your reach plus 1 block (plus six ticks of an entity's movement for an entity point); a click or a press names the point it hit (0.26.3; only a held ray may be off the volume, and a click whose point no report can carry is left to the game). Rate and times go by when a report arrived, not by when the server got to it, so a hitch refuses no honest stroke (0.26.3). A pick that fails a check is dropped whole. If it was the end of a held stroke, your handler hears a `CANCEL` instead, with the last sample that passed, since the client has ended the stroke either way (0.26.2; before that it heard one only at the next press, or when the player left, died or travelled). A `CANCEL` from Heddle comes without these checks: look whether the player and the target are still there.

## Effects

An effect is a client file, `assets/<ns>/heddle_effects/<path>.json`, naming effect `<ns>:<path>`. **Format 2 (0.26.0) is layers, for a spell's moments, edited live: [effect-files.md](effect-files.md). A spell's moments made in Photon are a `.spellfx` file beside it (0.28.0): [spell-files.md](spell-files.md).** Format 1, below, is a Photon effect with vanilla particles to fall back on:

<!-- schema: heddle_effect -->
```json
{ "format": 1, "photon": "mymod:split",
  "particles": [ { "particle": { "type": "minecraft:block", "block_state": "minecraft:deepslate" }, "count": 24, "spread": 0.3, "speed": 0.15 },
                 { "particle": { "type": "minecraft:dust", "color": [1.0, 1.0, 1.0], "scale": 1.0 }, "count": 8, "spread": 0.1, "speed": 0.0, "tint": true } ] }
```

With Photon installed and the file naming a Photon effect Photon has, that effect plays (at a face or zone point from the open block in front, so breaking the face's block does not end it; on an entity it follows the entity); otherwise the particles play, in vanilla's own particle options. `tint` makes a dust burst take the call's colour; `play(EffectCall)` passes no colour to a Photon effect, so it keeps its own (a run's colour can reach Photon behind a switch, below).

- **Server:** `HeddleApi.effects().play(level, new EffectCall(id, target, at, argb, scale))` (a second colour with `withSecond`, 0.26.0) sends `heddle:effect` to every player tracking the place; `play(level, call, except)` leaves out a player who played it already; `play(player, call)` sends to one.
- **Client:** `HeddleClientApi.effects().play(call)` plays at once on this client only.

An effect that is not found, or a file or particle that fails to read, is logged once and plays nothing; a spell's moment shows the plain mark instead, and the chat says why (0.28.0).

### Runs: between two points, for a while, at a free point (0.11.0)

An `EffectRun` wraps a call: once (`ticks` 0) or for a while (`ticks` 1 to 12,000), at the call's anchor or between it and a second anchor (`to`). A run follows its anchors while it plays (an entity point moves with the entity).

```java
// at a free point in mid-air (no target): a bolt's impact, a burst's centre
EffectCall at = EffectCall.at(id, new Anchor.Point(level.dimension(), impact));
HeddleApi.effects().play(level, EffectRun.once(at.withColour(0xFFFF8020)));
// between two points: a line spell's look
HeddleApi.effects().play(level, EffectRun.between(EffectCall.at(id, new Anchor.Point(dim, eye)), new Anchor.Point(dim, end)));
// for a while, with a handle: a zone's look for its life, a status on a mob
EffectHandle h = HeddleApi.effects().start(level, EffectRun.timed(EffectCall.at(id, new Anchor.EntityPoint(mob.getUUID(), -1, centre, up)), 200));
h.stop();   // ended early
```

- **Who sees it:** the players tracking the first anchor's place, and, while a timed run lasts, any player who starts tracking it later (with the ticks left). `play(level, run, except)` and `start(level, run, except)` leave one player out for the whole run (they played it on their own client: `HeddleClientApi.effects().play(run)` or `start(run)`; stop both handles yourself).
- **When it ends:** after its ticks (a paused or frozen game counts none and draws no burst); at `stop()`; when its entity is removed; a run on a player when they respawn or change dimension; when its level unloads.
- **What draws:** a timed run replays its vanilla bursts every `repeat` ticks; between two points, particles along the line, a point every `line.step` blocks with `line.count` of each burst there:

<!-- schema: heddle_effect -->
```json
{ "photon": "mymod:spark", "particles": [ { "particle": { "type": "minecraft:dust", "color": [1.0, 1.0, 1.0], "scale": 1.0 }, "count": 4, "tint": true } ],
  "line": { "step": 0.25, "count": 1 }, "repeat": 4, "beam_width": 0.1 }
```

- **The colour** (`argb`, not 0): a run's dust bursts marked `tint` take it. With Photon installed a run's colour, and Photon for a run kept for a while or as a layer, come only when the client switch `photon_colour` is on, and a run between two points is a Photon beam only when `photon_beams` is on (`[effects]` in `heddle-client.toml`); both are **on by default since 0.13.0** (the author's answer 100, after the second drawing trial; until 0.12.0 they were `photon_tint` and `photon_beam`, off, and a file still holding those lines has them dropped and the new ones written on at its first launch). 0.10.0's `play(EffectCall)` draws as it always did, colour or not.
- **Sent forms:** every run travels in `heddle:effect_run` (a run played once under id 0), a stop in `heddle:effect_stop`; 0.10.0's `heddle:effect` carries only `play(EffectCall)`'s calls.

## What runs where

Everything that draws, picks or plays is in Heddle's client package and loads only on a physical client; the forms, `FacePath`, `AnchorFrames`, the pick handler and `Effects` are common, so your server code can build scenes and handle picks. Photon and GeckoLib are named only by two hook classes Heddle loads when those mods are present.
