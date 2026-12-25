---
title: "Heddle Scenes: Frames, Props, Drawings & Cell Bodies"
summary: "Scene model, anchors/frames, posed props (GeckoLib hook), decals/ribbons/meters/text with darkening/grain, and CellGrid bodies."
kind: spec
status: active
updated: 2026-12-23
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/scene/**
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/CellGrid.java
depends_on:
  - suite/heddle/docs/architecture.md
---
# Scenes: props, drawings, picking and effects (0.10.0)

For mod authors. Heddle 0.10.0 draws things in the world on each client from a description a mod sends itself, picks them with the crosshair, and plays effects at them: props (posed models at anchors, H5), drawings on surfaces (decals, ribbons, meters, H6) and the effect slot (H7). Stint's vein uses all of it; anything that shows an object on a block, an entity or a plot can. The design record is api-sketch-0.10.md (archived design sketch); anchors and kinds of target are in [targets.md](targets.md).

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

`put` refuses an ID nobody registered and a zone point in a scene whose target is not a zone. Putting a scene again replaces the last one for that target; a drawing whose key and form did not change keeps what this client did to it (points appended to a ribbon, marks, a meter's override). `SceneHandle.putDrawing` stamps a drawing on this client alone (a crack under the player's own hit, shown before the server's word) until the next `put`; another drawing stamped under the same key replaces it, appended points included.

## Frames

Everything sits in its anchor's frame. On a block face the frame's x runs along the face's u, y out of the face, z along v (`AnchorFrames.faceTurn`); a zone point's normal takes the same frame; an entity point's frame is the entity's own (its `AnchorFrame`, or its body yaw and pitch, interpolated each frame) turned so +y lies along the point's normal. So drawings and props on an entity ride it as it moves.

A prop is posed in that frame: `PropPose(offset, turn, scale, pivot)` moves it by `offset`, turns it (degrees: yaw about y, pitch about x, roll about z; a positive yaw turns counter-clockwise seen from the normal's tip), and scales it about `pivot`, the model's own point that sits on the anchor. `PropPose.DEFAULT` stands a block model's floor centre on the anchor.

## Props

`PropLine(key, model, geo, at, pose, move, state, alpha, pick, entity)`:

- **model:** `PropModel.Block` (a block state's model), `PropModel.Item` (an item's model, as `ItemDisplayContext.NONE` draws it) or `PropModel.Model` (a file of your own at `assets/<ns>/models/heddle_prop/<path>.json`, ID `<ns>:heddle_prop/<path>`; every model in that folder is loaded).
- **geo:** a GeckoLib model (`GeoRef`: the `.geo.json`, the texture, the animation file), drawn when GeckoLib is installed; the line's `state` names the animation to loop. Without GeckoLib the `model` is drawn.
- **move:** `PropMove(from, startTick, lengthTicks, ease)`: the prop moves from `from` to its pose over game time, so a player who arrives mid-way sees the moment reached. `PropLine.changeTo(state, pose, gameTime, ticks, ease)` makes the next move from wherever it is. A move and a `Timed` meter are as smooth in an old world as in a new one (since 0.23.1).
- **alpha** below 1 draws a ghost (a preview); 0 draws nothing but still picks.
- **pick:** `PickSpec(shape, input)`, the prop's own pick volume in its posed frame.
- **entity:** `PropBacking(type, uuid)` when the prop must be a real entity: the client then draws nothing for the line (the entity's renderer does), still picks it, and the picker ignores the game's own hit on that entity. Your mod makes and removes the entity; Heddle never does.

Props are lit by the light in front of their face (on an entity, by the entity's light) and drawn as far as the client sees.

### When something fails (0.24.1)

A failure stops as little as it can, so mods whose scenes share an ID don't stop each other. The log names each cause once, with the first place it happened.

| What throws | What stops | Until |
|---|---|---|
| A prop's model (block, item or own) | That prop's drawing. It can still be picked, and the rest of its scene is drawn and picked as before | It is put with another model or `GeoRef`, a put leaves it out, or its scene is removed |
| A prop's GeckoLib model | That model: its props are drawn with their `model` instead. All GeckoLib models, if the installed GeckoLib doesn't fit Heddle | The game is restarted |
| A drawing, the picking, or your `SceneListener` | The scene at that one target: neither drawn nor picked | It is removed. Putting it again isn't enough |
| A body of cells | That body | The game is restarted |

A prop is drawn into nothing first, once for each model it shows. A model that throws halfway would otherwise leave half a corner in the buffer it shares with others, which crashes the game. One that draws well at first and throws like that later still can.

## Drawings

| Drawing | What it is |
|---|---|
| `Drawing.Decal(key, at, texture, size, spin, argb, layer[, blend])` | A textured square flat on its anchor's surface, clipped to its face, lit at its place |
| `Drawing.Ribbon(key, points, width, argb, marks, layer[, blend])` | A strip through its points (at most 256), each on its anchor's surface; it turns convex and concave corners where two points share a place on two faces; `marks` colour stretches of it (a notch) |
| `Drawing.Meter(key, at, width, height, along, fill, back, front, layer)` | A bar, filled from `Fixed` or a `Timed` share that moves on game time |
| `Drawing.Text(key, at, pose, lines, width, row, centred, argb, backing)` | Words, on a sheet or on nothing ([Text](#text-0250)) |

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
- A player whose shader pack draws it wrongly sets `drawing_darken = "tint"` ([client.md](client-cues-and-hud.md)): it is then laid over as a tint.
- `/heddle test draw dark` shows it beside a plain tint.

`FacePath.walk(surface, start, heading, length)` makes a ribbon's points over block faces, turning at edges as Heddle's drawing trial did; `FacePath.between(surface, from, to, maxLength)` finds a path over the exposed faces of the blocks your `Surface` says may carry it (a vein's members), never over a buried face. A growing ribbon (a traced stroke) is fed on the client with `SceneHandle.ribbon(key)` and `RibbonHandle.append`.

### Text (0.25.0)

```java
Drawing.Text label = Drawing.Text.of("price", at, List.of(Component.translatable("mymod.price", 4)), 0.5F, 0.08F).withCentred(true).withBacking(0xC0101010);
TextSize size = HeddleClientApi.scenes().size(label);   // size.height(): how far down the next thing can go; size.right(): how far right
```

- **Lines** are `Component`s (1 to 32), each in its own style and translated on the client. Heddle breaks one that is too long for `width` (blocks, at most 16). A row is `row` blocks high, a letter seven tenths of that.
- **Place:** the words stand in a space `width` wide, in its middle or from its left edge. The middle of its top edge sits on the anchor, so more rows reach farther down. The pose moves, turns and scales it; its pivot isn't used. On a face or at a zone point the words read as a texture there does. In the air, at a free point facing up, a turn of `(90, yaw, 0)` stands them upright, facing south at a yaw of 0.
- **Colour:** `argb` colours the words whose style names no colour, and its alpha counts for all of them. `backing` is a sheet behind the words, 2 of the font's pixels wider on each side; its margins count in `width` and in the size. The game draws nothing whose alpha is under 26, but a sheet that faint still takes its margins, so nothing moves while one fades.
- **In the air give it a backing.** Under a shader pack, thin things vanish there with nothing solid behind them. See-through words nearly vanish on a pale wall by day.
- **What is behind words:** solid blocks, other words and most drawings show through a backing. It hides water and stained-glass blocks, and with Iris every prop and mob. Without Iris, words behind a see-through prop (a ghost) are not drawn.
- It is always fully lit, is seen from its front alone, and lies over every layer. Texts are drawn from the farthest middle to the nearest, so one shows through the sheet of another. A small one just in front of a large one can come first and hide what is behind it: put labels beside a page, not over it.
- `Scenes.size(text)` gives the rows, the edges and the height with this player's font and language. Ask again whenever you place things, but not every frame: it lays the words out anew.
- **Cost:** Heddle keeps a text's rows (since 0.26.1) until its words, their style, its size or the font change, also across a `put`. Moving a text or changing its `argb` is cheap. Don't change a line after handing it over.
- `/heddle test draw text` shows words on a face, on nothing and in the air.

## Bodies of cells (0.13.0)

A `Drawing.Body(key, at, pose, cells, guide, look, pick)` is a workpiece drawn solid: a `CellSnapshot` (a `CellGrid` as it stood: identity, version, cells) at an anchor, posed as a prop is (one cell is `1 / resolution` of a model unit; the pose's pivot is in model units, so `PropPose.DEFAULT` stands a one-block-wide body's floor centre on the anchor), one quad for each cell face open to the air, textured from two block-atlas sprites (`BodyLook`: the side, its grain along y, and the ends; atlas names such as `minecraft:block/stripped_oak_log`, not texture paths) and lit face by face. An optional `guide` (a `CellMask` of the same size: the staff inside the wood) is shown as the player's `guide_mode` says (x-ray by default) and drawn in the look's colour where it is uncovered. A scene holds at most `Scene.MAX_BODIES` (4); its 64 KiB byte check governs their size (a 1 by 2 by 1 log at 16 a block is 1 KiB of cells, 1 KiB of guide).

- **The server holds the truth** in a `CellGrid` (mutable, one thread) and sends a `snapshot()` in the scene once, then each `CellChanges` in its own message. A client hands a change to `SceneHandle.body(key)`'s `BodyHandle.apply`; it is refused when it names another grid or version, and then the client's mod asks its server for the whole grid again.
- **A client's own chips** go to `BodyHandle.predict`: drawn and picked as gone at once, until the server's change confirms them or a second passes.
- **Putting the scene again** keeps the client's grid and predictions for a body only when the put's snapshot has the same identity and version; a new workpiece (a new grid, even of the same size) replaces it.
- **Drawing** (`body_draw` in `heddle-client.toml`): `buffer` (default) keeps each body on the graphics card, rebuilt only when its drawn cells, its light (read every 4 ticks), the guide mode or the vertex format change, drawn as the game draws a terrain section (vertices relative to the anchor, the anchor's place less the camera as the shader's section offset), so the game's fog falls on it as on the blocks beside it; `immediate` writes every face each frame as the second trial did. A body riding an entity turns every frame, so it is always drawn the immediate way. A body's drawing failure stops that body alone. Bodies cast no shadow under a shader pack (Iris fires no stage event in its shadow pass).
- **Riding:** on an entity point a body turns with the entity's frame, which on a living mob also pitches with its head.
