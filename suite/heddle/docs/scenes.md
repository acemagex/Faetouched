# Scenes: props, drawings, picking and effects (0.10.0)

For mod authors. Heddle 0.10.0 draws things in the world on each client from a description a mod sends itself, picks them with the crosshair, and plays effects at them: props (posed models at anchors, H5), drawings on surfaces (decals, ribbons, meters, H6) and the effect slot (H7). Stint's vein uses all of it; anything that shows an object on a block, an entity or a plot can. The design record is [api-sketch-0.10.md](api-sketch-0.10.md); anchors and kinds of target are in [targets.md](targets.md).

## The idea

- **A scene** (`Scene`, common `api`) is everything one mod draws at one target: its **props** (`PropLine`), its **drawings** (`Drawing`), its bare **pick volumes** (`PickVolume`) and an optional **reach**. Every part has a stored form (`CODEC`) and a sent form (`STREAM_CODEC`).
- **Heddle never sends a scene.** Your mod keeps the lines in its own record, sends them in its own message (embed `Scene.STREAM_CODEC`, or the parts' codecs), and its client half hands the scene to `HeddleClientApi.scenes().put(id, scene)`. Every client draws the same scene from the same record, so every watching player sees the same thing.
- **Picks come back through Heddle.** A pick on a volume of your scene goes to the server in Heddle's message `heddle:pick`, is checked there (reach, order, timing, rate), and reaches the `PickHandler` you registered under the same ID. What the pick means is yours to decide, against your record.

```java
// common, on the mod bus
modBus.addListener(RegisterHeddleEvent.class, e -> e.pickHandler(MY_SCENES, new MyPicks()));
// client only (a class under a client package), on the mod bus
modBus.addListener(RegisterHeddleClientEvent.class, e -> e.scene(MY_SCENES, new MyListener()));
// client, from your own message's handler
HeddleClientApi.scenes().put(MY_SCENES, scene);
```

`put` refuses an ID nobody registered and a zone point in a scene whose target is not a zone. Putting a scene again replaces the last one for that target; a drawing whose key and form did not change keeps what this client did to it (points appended to a ribbon, marks, a meter's override). `SceneHandle.putDrawing` stamps a drawing on this client alone (a crack under the player's own hit, shown before the server's word) until the next `put`.

## Frames

Everything sits in its anchor's frame. On a block face the frame's x runs along the face's u, y out of the face, z along v (`AnchorFrames.faceTurn`); a zone point's normal takes the same frame; an entity point's frame is the entity's own (its `AnchorFrame`, or its body yaw and pitch, interpolated each frame) turned so +y lies along the point's normal. So drawings and props on an entity ride it as it moves.

A prop is posed in that frame: `PropPose(offset, turn, scale, pivot)` moves it by `offset`, turns it (degrees: yaw about y, pitch about x, roll about z; a positive yaw turns counter-clockwise seen from the normal's tip), and scales it about `pivot`, the model's own point that sits on the anchor. `PropPose.DEFAULT` stands a block model's floor centre on the anchor.

## Props

`PropLine(key, model, geo, at, pose, move, state, alpha, pick, entity)`:

- **model:** `PropModel.Block` (a block state's model), `PropModel.Item` (an item's model, as `ItemDisplayContext.NONE` draws it) or `PropModel.Model` (a file of your own at `assets/<ns>/models/heddle_prop/<path>.json`, ID `<ns>:heddle_prop/<path>`; every model in that folder is loaded).
- **geo:** a GeckoLib model (`GeoRef`: the `.geo.json`, the texture, the animation file), drawn when GeckoLib is installed; the line's `state` names the animation to loop. Without GeckoLib the `model` is drawn.
- **move:** `PropMove(from, startTick, lengthTicks, ease)`: the prop moves from `from` to its pose over game time, so a player who arrives mid-way sees the moment reached. `PropLine.changeTo(state, pose, gameTime, ticks, ease)` makes the next move from wherever it is.
- **alpha** below 1 draws a ghost (a preview); 0 draws nothing but still picks.
- **pick:** `PickSpec(shape, input)`, the prop's own pick volume in its posed frame.
- **entity:** `PropBacking(type, uuid)` when the prop must be a real entity: the client then draws nothing for the line (the entity's renderer does), still picks it, and the picker ignores the game's own hit on that entity. Your mod makes and removes the entity; Heddle never does.

Props are lit by the light in front of their face (on an entity, by the entity's light) and drawn as far as the client sees.

## Drawings

| Drawing | What it is |
|---|---|
| `Drawing.Decal(key, at, texture, size, spin, argb, layer[, blend])` | A textured square flat on its anchor's surface, clipped to its face, lit at its place |
| `Drawing.Ribbon(key, points, width, argb, marks, layer[, blend])` | A strip through its points (at most 256), each on its anchor's surface; it turns convex and concave corners where two points share a place on two faces; `marks` colour stretches of it (a notch) |
| `Drawing.Meter(key, at, width, height, along, fill, back, front, layer)` | A bar, filled from `Fixed` or a `Timed` share that moves on game time |

`Layer` sets how far above the surface a drawing sits (`DECAL` 0.004 to `FILL` 0.012; Heddle's cue is at 0.002, but is drawn after these, so it lies over those drawn at once), and since 0.19.0 drawings are drawn from the lowest layer up, over all the scenes shown, in the order given within a layer: of two drawings on one spot the later is on top, from wherever it is seen. They are drawn at once and keep nothing off that is drawn later, but for two kinds that wait in the game's buffers, so their layer does not count against the others and they mostly lie over them: those on an entity, and a tinted decal at a free point (which may reach past its block's edge).

Where Iris is installed, with a shader pack on or off, the game's mobs, dropped items and block entities and a scene's props are drawn after the drawings, so three things follow:

- A drawing needs something solid right behind it. A block entity that fills its own face (not an ordinary block) is drawn over a drawing on it, and a ribbon, a meter or a darkened decal held in the air is covered by what stands behind it.
- The order among the drawings that wait is Iris's: darkening over every tint, and kinds of one blend (ribbons and meters, each decal texture) in no order to count on. With `body_draw = "immediate"` this holds for every drawing while a body is shown.
- With `cue_draw = "own"` no drawing waits: an entity is drawn over the drawings on it, and what stands behind a decal at a free point over the part past the edge.

Decals, ribbons and meters are drawn within the player's `drawing_distance` (default 32 blocks, the author's choice of 2026-12-11), past which those thin layers would flicker on the depth buffer.

**Darkening a surface instead of colouring it (0.19.0).** A ribbon, a mark (`Drawing.Mark(at, length, argb, blend[, grain])`) and a decal each take a `Blend`:

- `TINT` (the default) lays the colour over the surface.
- `DARKEN` multiplies the surface's own pixels, so the rock's texture and light stay: the colour's rgb is what it is multiplied by, its alpha the strength. Each channel keeps `1 - strength * (1 - colour)`. `Blend.dark(0.4F)` is a plain 40% darkening.

```java
new Drawing.Ribbon("cut", points, 0.08F, Blend.dark(0.45F), List.of(), Layer.RIBBON, Blend.DARKEN)
```

- A decal in `DARKEN` multiplies by its texture too, with hard edges (a pixel under 0.1 alpha is left alone, any other counts whole). For a soft-edged dark shape use a `TINT` in black.
- **Uneven (0.20.0):** a darkened mark may have a `grain`, 0 to 1: how far apart the strengths of its darkening lie, its own in the middle. `Blend.dark(0.4F)` with a grain of 0.3 leaves the surface 45% to 75% of its light, in soft patches of a few pixels. The pattern belongs to the place: 16 pixels to a block, in step with the block's own, the same for every player, unmoved by the viewer, the ribbon or the mark. It repeats every 4 blocks. Its picture is `assets/heddle/textures/drawing/grain.png` (a square of greys over 4 blocks, a placeholder; a resource pack may replace it). A texture is made for each colour and grain and the last 32 are kept, so do not change either from frame to frame. On an entity the pattern slides as it moves.
- Each mark has its own blend, and the ribbon's blend is its strip's only. A see-through mark lies on the ribbon, so leave the ribbon clear (`argb` 0) where a darkened mark should show the bare surface.
- It is drawn as the game draws block-breaking cracks, so a shader pack treats it as it treats those. Layers hold between darkening and tints too, except for the drawings that wait (above).
- Where two darkened strips cross, both darken.
- A player whose shader pack draws it wrongly sets `drawing_darken = "tint"` ([client.md](client.md)): it is then laid over as a tint.
- `/heddle test draw dark` shows it beside a plain tint.

`FacePath.walk(surface, start, heading, length)` makes a ribbon's points over block faces, turning at edges as Heddle's drawing trial did; `FacePath.between(surface, from, to, maxLength)` finds a path over the exposed faces of the blocks your `Surface` says may carry it (a vein's members), never over a buried face. A growing ribbon (a traced stroke) is fed on the client with `SceneHandle.ribbon(key)` and `RibbonHandle.append`.

## Bodies of cells (0.13.0)

A `Drawing.Body(key, at, pose, cells, guide, look, pick)` is a workpiece drawn solid: a `CellSnapshot` (a `CellGrid` as it stood: identity, version, cells) at an anchor, posed as a prop is (one cell is `1 / resolution` of a model unit; the pose's pivot is in model units, so `PropPose.DEFAULT` stands a one-block-wide body's floor centre on the anchor), one quad for each cell face open to the air, textured from two block-atlas sprites (`BodyLook`: the side, its grain along y, and the ends; atlas names such as `minecraft:block/stripped_oak_log`, not texture paths) and lit face by face. An optional `guide` (a `CellMask` of the same size: the staff inside the wood) is shown as the player's `guide_mode` says (x-ray by default) and drawn in the look's colour where it is uncovered. A scene holds at most `Scene.MAX_BODIES` (4); its 64 KiB byte check governs their size (a 1 by 2 by 1 log at 16 a block is 1 KiB of cells, 1 KiB of guide). The design record is [api-sketch-0.13.md](api-sketch-0.13.md).

- **The server holds the truth** in a `CellGrid` (mutable, one thread) and sends a `snapshot()` in the scene once, then each `CellChanges` in its own message. A client hands a change to `SceneHandle.body(key)`'s `BodyHandle.apply`; it is refused when it names another grid or version, and then the client's mod asks its server for the whole grid again.
- **A client's own chips** go to `BodyHandle.predict`: drawn and picked as gone at once, until the server's change confirms them or a second passes.
- **Putting the scene again** keeps the client's grid and predictions for a body only when the put's snapshot has the same identity and version; a new workpiece (a new grid, even of the same size) replaces it.
- **Drawing** (`body_draw` in `heddle-client.toml`): `buffer` (default) keeps each body on the graphics card, rebuilt only when its drawn cells, its light (read every 4 ticks), the guide mode or the vertex format change, drawn as the game draws a terrain section (vertices relative to the anchor, the anchor's place less the camera as the shader's section offset), so the game's fog falls on it as on the blocks beside it; `immediate` writes every face each frame as the second trial did. A body riding an entity turns every frame, so it is always drawn the immediate way. A body's drawing failure stops that body alone. Bodies cast no shadow under a shader pack (Iris fires no stage event in its shadow pass).
- **Riding:** on an entity point a body turns with the entity's frame, which on a living mob also pitches with its head.

## Picking

Each frame Heddle's picker tests the crosshair against every pick volume, against the blocks along its ray and against the game's entity hit. The nearest volume hit wins if nothing solid is nearer: it is outlined, the block behind loses its outline, and your `SceneListener.hover` hears `ENTER`, `MOVE` and `LEAVE`.

- **A shape** (`PickShape.Box`, `PickShape.Boxes`) is in its volume's posed frame. A whole face is `new AABB(0, 0, 0, 1, 1 / 64.0, 1)` at a face point with `PropPose.DEFAULT`.
- **A set of block faces (0.16.0):** `PickShape.Faces(List<BlockFace>)`, 1 to 512 faces, picked as one volume, for a trace along a vein's web that crosses many faces. Its faces are world blocks, so **its frame is the world**: the volume's anchor only ties it to its scene and its pose places nothing. Each face is a thin slab (0.01 either side of the face's plane), tested against the eye's ray in world doubles; the nearest face hit wins, its point is where the ray crosses that face's plane (a slanted ray included), the sample's `part` is its index in the list and its `face` that face's own direction, and its `at` is `Anchor.Face(face.pos(), face.face(), u, v)` of the face actually hit, exact on that face (to the report's step on the wire, 1/65535 of a face, as for every face point), not projected onto the volume's own anchor face (as a `Boxes` volume's samples are). A face behind a nearer solid block is not picked, on hover, at the press and through a held stroke alike (whichever faces volume of the scene the stroke is on; on other shapes a held stroke goes through blocks, as before); a held stroke moves from face to face within the volume. It has no box outline: draw your own (a `FaceOutline`). The server treats its samples as any others: the pick service checks each sample's place and reach.
- **Input** (`PickInput`): which buttons (`ATTACK`, `USE`) and a mode. A `CLICK` volume reports one `CLICK` per press of the key, however long it is held (the author's choice, 2026-12-11). A `HOLD` volume reports `PRESS`, then `SAMPLES` (about 20 a second, while the key is held, each against that volume, or when the ray leaves it, against the scene's other hold volumes taking the same button, so a trace crosses from one face onto the next), then `RELEASE`; a stroke that is cut short (its volume gone, a screen opened, the player gone) ends with `CANCEL`, sent by the client or, for a player who left, died or travelled, by Heddle to your handler.
- **A press goes to the nearest volume that takes its button** (since 0.18.2), in sight and in reach as for the hover: a spike that takes only attack, lying over a web that takes use, leaves the right-click to the web. The hover, its outline and `Picks.hovered()` stay with the nearest volume whatever it takes, so there the spike is outlined. Before 0.18.2 such a press went to the game.
- **The game's own input is consumed** only by a fresh press that a volume takes, and the key's repeats while held; the block behind is not mined or used. Heddle's timed input comes first: when a beat claims the block behind, the attack is the beat's; and while a `/heddle calibrate` round runs, the attack key only taps, never picks.
- **A sample** (`PickSample`) gives the point hit as an anchor of the volume's own anchor type (a face's u and v, a zone offset, an entity-local point; on a `Faces` volume, always `Anchor.Face` of the face hit, since 0.16.0), the face of the shape it entered, the box's index and the time since the press. On the client your listener also gets the point in the stroke's own volume's frame (`ClientPick.locals`), also for a sample a held stroke took from another of the scene's hold volumes; such a sample's `part` is the box of the volume it landed on.
- **Reach:** a scene's `Reach(blocks, within)` lets its picks reach farther while the player's eye is inside `within` (a plot); your `PickHandler.reach` must give the same figure, since the server checks by it.

**Picking cells and carving by dragging (0.13.0).** A pickable body (and a `PickVolume` with a `PickShape.Cells`) is picked cell by cell: the sample's `part` is the cell's index; `BodyHandle.aimed()` (for the body hovered, and since 0.18.2 for one behind it that a press would go to) gives the cell, the face entered in the grid's own frame (not the world's: a riding body turns) and the point in cell units. While a `HOLD` stroke on a grid is held, your client half decides each chip from what the player sees (`BodyHandle.drawn()`) and hands it to `HeddleClientApi.picks().chip(new CellChip(cell, face, tag))`, and predicts it (`BodyHandle.predict`); up to `PickSample.MAX_CHIPS` (32) chips ride the next sample, which is kept at the next frame. Chips ride `SAMPLES` only; a stroke on a grid never moves onto another volume; the server's own cancel carries none. On the server your handler replays each sample's chips against its own grid with `CellReplay.replay(grid, sample, where, eye, reach, limits, tally, take)` (`where` from `HeddleApi.targets().cellWorld(...)`), which refuses a chip outside the grid, on an empty cell, at a covered face, out of reach, or past your bounds (`ReplayLimits`: how far from the sample's hit cell, how many a second), takes the cells your `take` names (a cube) and returns one change to send; it never throws on what a client sent.

**Planing (0.14.0).** A plane is the layer through the aimed cell at right angles to the face's normal, across the whole grid: `CellGrid.layer(face.getAxis(), coordinate)` gives its solid cells. Send it as one chip whose tag your own rule reads as "plane" (Heddle's test handler: `CarveCube.PLANE`) and let your `take` expand it, so it is replayed with every check a chip gets, and outline it with a `ChipOutline` with no cells, which is drawn as its box whatever `chip_outline` says. A layer holds at most 16,384 cells (128 by 128), the change cap, so one plane always fits a change; a second plane in the same sample may not, and is refused `LIMIT`.

**What the server checks before your handler hears a pick:** at most 40 reports a second; your handler is registered; the player is alive and not a spectator; the target is in the player's level; a stroke's later reports match its press (number, scene, target, volume, button); times never go back nor run more than half a second ahead of the server's own count; every sample's place is loaded and within your reach plus 1 block (plus six ticks of an entity's movement for an entity point).

## Effects

An effect is a client file, `assets/<ns>/heddle_effects/<path>.json`, naming effect `<ns>:<path>`:

<!-- schema: heddle_effect -->
```json
{ "format": 1, "photon": "mymod:split",
  "particles": [ { "particle": { "type": "minecraft:block", "block_state": "minecraft:deepslate" }, "count": 24, "spread": 0.3, "speed": 0.15 },
                 { "particle": { "type": "minecraft:dust", "color": [1.0, 1.0, 1.0], "scale": 1.0 }, "count": 8, "spread": 0.1, "speed": 0.0, "tint": true } ] }
```

With Photon installed and the file naming a Photon effect Photon has, that effect plays (at a face or zone point from the open block in front, so breaking the face's block does not end it; on an entity it follows the entity); otherwise the particles play, in vanilla's own particle options. `tint` makes a dust burst take the call's colour; `play(EffectCall)` passes no colour to a Photon effect, so it keeps its own (a run's colour can reach Photon behind a switch, below).

- **Server:** `HeddleApi.effects().play(level, new EffectCall(id, target, at, argb, scale))` sends `heddle:effect` to every player tracking the place; `play(level, call, except)` leaves out a player who played it already; `play(player, call)` sends to one.
- **Client:** `HeddleClientApi.effects().play(call)` plays at once on this client only.

An effect that is not found, or a file or particle that fails to read, is logged once and plays nothing.

### Runs: between two points, for a while, at a free point (0.11.0)

An `EffectRun` wraps a call: once (`ticks` 0) or for a while (`ticks` 1 to 12,000), at the call's anchor or between it and a second anchor (`to`). A run follows its anchors while it plays (an entity point moves with the entity). The design record is [api-sketch-0.11.md](api-sketch-0.11.md), section 4.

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
- **When it ends:** after its ticks; at `stop()`; when its entity is removed; a run on a player when they respawn or change dimension; when its level unloads.
- **What draws:** a timed run replays its vanilla bursts every `repeat` ticks; between two points, particles along the line, a point every `line.step` blocks with `line.count` of each burst there:

<!-- schema: heddle_effect -->
```json
{ "photon": "mymod:spark", "particles": [ { "particle": { "type": "minecraft:dust", "color": [1.0, 1.0, 1.0], "scale": 1.0 }, "count": 4, "tint": true } ],
  "line": { "step": 0.25, "count": 1 }, "repeat": 4, "beam_width": 0.1 }
```

- **The colour** (`argb`, not 0): a run's dust bursts marked `tint` take it. With Photon installed a run's colour, and Photon for a run kept for a while, come only when the client switch `photon_colour` is on, and a run between two points is a Photon beam only when `photon_beams` is on (`[effects]` in `heddle-client.toml`); both are **on by default since 0.13.0** (the author's answer 100, after the second drawing trial; until 0.12.0 they were `photon_tint` and `photon_beam`, off, and a file still holding those lines has them dropped and the new ones written on at its first launch). 0.10.0's `play(EffectCall)` draws as it always did, colour or not.
- **Sent forms:** every run travels in `heddle:effect_run` (a run played once under id 0), a stop in `heddle:effect_stop`; 0.10.0's `heddle:effect` carries only `play(EffectCall)`'s calls.

## What runs where

Everything that draws, picks or plays is in Heddle's client package and loads only on a physical client; the forms, `FacePath`, `AnchorFrames`, the pick handler and `Effects` are common, so your server code can build scenes and handle picks. Photon and GeckoLib are named only by two hook classes Heddle loads when those mods are present.
