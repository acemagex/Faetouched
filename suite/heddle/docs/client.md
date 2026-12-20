# Heddle on the client: cues on block faces and pieces on the HUD (0.7.0)

For mod authors. Heddle's client services live in `dev.acemagex.heddle.api.client`, which is part of Heddle's public surface but names the game's client classes, so reach it only from your own client code (a class under a `client` package that only a physical client loads; the suite's rule 4). The design record is `api-sketch-0.7.md`, section 8.

## Cues on block faces

A cue is a translucent coloured quad on one or more faces of a block, lifted 0.002 of a block off each face so it never fights the face for depth. Knack's timed strike draws its beat on the block looked at with one; Stint's vein beat will draw on every exposed face of a vein.

```java
CueHandle cue = HeddleClientApi.cues().show(new BlockCue(pos, new CueFaces.LookedAt(), CueColour.fixed(0x802255FF)));
cue.move(otherPos, CueFaces.Fixed.all());
cue.remove();
```

- **Faces:** `CueFaces.Fixed(Set<Direction>)` for the faces you name (`CueFaces.Fixed.all()` for every one), or `CueFaces.LookedAt()` for the face the player is looking at, while they look at that block (nothing otherwise).
- **Colour:** a `CueColour` gives ARGB (alpha in the top byte) at each frame, from the frame's partial tick; `CueColour.fixed(argb)` never changes. It is called on the render thread once per cue per frame: keep it cheap.
- **Lifetime:** a cue lasts until you remove it, the player respawns or changes dimension (a cue belongs to the level it was shown in), or the player leaves the world. After that its handle answers `shown()` false and `move` does nothing. Show it again from your own client tick if you still want it.
- **Thread:** the client thread only.
- **Drawing:** all cues are drawn together before the translucent terrain, where the game draws its breaking overlay and its outline (NeoForge's `RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES`, since 0.7.1), tested against depth and not written to it, both sides of each quad. So water and stained glass in front of a cue should tint it rather than hide it (0.7.0 drew after the particles, and a cue under water was not drawn at all for a camera above the water; 0.7.1's cue under water was seen on 2026-12-09, shaders off). **Two draw paths**, chosen by the player's setting `cue_draw` (below; since 0.7.2): `shared`, the default, writes to the game's buffer source; `own` writes to a buffer source of Heddle's own and draws at that moment. Under Iris they differ (below): `shared` waits for Iris's flush, so it is drawn after mobs and block entities and before the water; `own` is drawn before the water but also before mobs and block entities, which then draw over the cue wherever they show through it. `own` is the fallback for a shader pack under which cues vanish under water (one that sets Iris's `separateEntityDraws`). The log names the path the session's first cue used ("Heddle: cues drawn through shared (the session's first cue)"). If writing or drawing a cue throws inside Heddle's draw, Heddle logs it once and draws no more cues that session, rather than break the frame; on the shared path under Iris the real draw happens later, in Iris's flush, where Heddle cannot catch it.
- **Drawing in a level stage under Iris** (for anyone writing a `RenderLevelStageEvent` handler in the suite): while a level renders, Iris (installed in the pack, shaders on or off) makes `Minecraft.renderBuffers().bufferSource()` return its own fully buffered source. `endBatch(RenderType)` does nothing there, and entities and block entities are drawn only at the full flush just before the translucent terrain. So what a handler writes there is not drawn at its stage, and a stage's name ("after entities", "after block entities") does not tell you the draw order. A buffer source of your own (`MultiBufferSource.immediate`) draws when you end its batch. (Found in 0.7.1's reviews, from Iris's `MixinRenderBuffers` and `FullyBufferedMultiBufferSource`.) For a cue, which is tested against depth but writes none, what ends over and under it on each path (read from the installed code, 2026-12-09; "over" means drawn after it, so it hides or tints the cue):

  | In or near the cued block | `shared` (default) | `own` |
  |---|---|---|
  | Terrain: any block model, including things meshed as block models that look like block entities (Amendments' pixel-consistent signs, on in this pack) | under the cue | under the cue |
  | Translucent terrain (water, stained glass) | over, blended: the cue shows through (seen with shaders off) | over, blended (seen) |
  | Block entities drawn by their renderer (chests, beds, banners, shulker boxes, skulls, hanging signs, a sign's text) | under the cue (a chest seen, shaders off) | over the cue, from inside the block or behind it (a chest seen) |
  | Entities (mobs, dropped items, armour stands) | under the cue | over the cue, from inside the block or behind it |

  With a shader pack, the order is the same as long as the pack leaves Iris's `separateEntityDraws` unset, as Complementary Reimagined r5.6.1 does; what the pack's own programs then do was not traced, and `shared` with a shader pack on is not yet seen. A pack that sets `separateEntityDraws=true` makes Iris draw the see-through types after the translucent terrain, which would put a `shared` cue behind water: that is what `own` is for.
- **Shape:** a cue covers the full block's face, whatever the block's shape: on a sign, stairs or a slab it is the face of the whole cube, not of the block's model. A known limit, left as it is for now (the author, 2026-12-09: "I believe that is fine for now").

### The beat cue

`BeatCue` is a ready-made `CueColour` that keeps time with a `Beat` (a period and a window either side of each beat, in ticks with fractions):

- between two windows it fades in from transparent to `fadeTo`, reaching `fadeTo`'s own alpha as the next window opens;
- inside a window it is `window`;
- after `miss()` it shows `miss` for `missTicks` ticks, from the last frame drawn.

```java
Beat beat = new Beat(8, 2);                                      // every 8 ticks, 2 either side
BeatCue colour = new BeatCue(partial -> beatCountAt(partial), beat,
        new BeatCueColours(0xCC2255FF, 0xE0FFC400, 0xE0FF2020, 6)); // blue, gold, red for 6 ticks
HeddleClientApi.cues().show(new BlockCue(pos, new CueFaces.LookedAt(), colour));
```

The function you hand it gives the beat count at a frame: the beat number plus the fraction towards the next. A second constructor takes a running timed input instead, `new BeatCue(input, colours)` with the `ClientTimedInput` a handler is handed (or `HeddleClientApi.timedInput()`), so the cue and the judging read one clock and always agree ([timed input](timed-input.md)).

## Outlines of blocks (0.12.0)

`HeddleClientApi.outlines().show(new BlockOutline(pos, argb, OutlineWidth.MEDIUM, true))` draws a block's outline: the 12 edges of its full cube, 0.002 outside it, as lines with the game's line shader, translucent, writing no depth. The handle has `move(pos)`, `remove()` and `shown()`; like a cue, an outline belongs to the level it was shown in and ends at a respawn, a change of dimension or leaving the world.

- **Width:** `THIN`, `MEDIUM`, `THICK` are the game's line widths 1.5, 2.5 and 4, **fixed in pixels**. The game's own selection box asks for no width, and the game then widens it with the window (`max(2.5, window width / 1920 x 2.5)`); an outline does not grow so. Six render types serve every outline (three widths, each seen through or depth tested).
- **Seen through everything** (`through` true): the depth test switched off (since 0.18.3 by the line itself), drawn at `AFTER_TRANSLUCENT_BLOCKS` on a buffer source of Heddle's own whose batch is ended at once. By then the opaque and translucent terrain, block entities and mobs are drawn (under Iris too: what Iris holds back is flushed before the translucent terrain), so the lines lie over all of them; particles, weather and the hand come after. With `through` false, or the player's `outline_through` false, the lines are depth tested, with the game's view offset, as its own lines are.
- **Shader packs:** with shaders on, Iris draws the lines with the pack's own line program, which widens them itself; what the pack's later passes do with a line where nearer rock's depth stands was not traced. Unseen as yet; `outline_through = false` is the fallback.
- **A failure** while writing or drawing stops outlines for the session (logged) rather than break the frame.
- **Thread:** the client thread only.

## Outlines of a set of faces (0.15.0)

`HeddleClientApi.outlines().showFaces(new FaceOutline(faces, argb, OutlineWidth.THIN, true, false))` draws lines along the edges of a set of block faces (`BlockFace(pos, face)`, in the common api), at most 4,096 of them: the shape of a vein's open faces, for Stint's wireframe (the author's answer 109 C). Each edge is drawn once however many of the faces share it, a hair (0.002) off the faces.

- **`flatJoins`** false (the usual look): an edge shared by exactly two faces that face the same way, lying flat in one plane, is left out, so only the set's border and the places its surface turns are drawn, the shape with its corners. True: every face's border, a grid of block squares.
- **Replaceable:** `FaceOutlineHandle.faces(set)` swaps the set (a vein opening face by face as the player digs), keeping colour, width, depth and `flatJoins`; the edges are worked out then, once, not each frame. `outline()`, `remove()`, `shown()` as for a block outline; it ends with the level as they do.
- **Depth, width, failure, thread:** as block outlines (above): seen through under `outline_through`, the same six line widths, drawn first in the see-through pass (since 0.18.2; with and after the block outlines before).
- **Seen through means the depth test is off, not left alone** (since 0.18.3): the game's `NO_DEPTH_TEST` render state is empty, so a line drawn with it is hidden or not by whatever was drawn before. Heddle's see-through lines use `SeenThrough.STATE`; a plain test fails if a Heddle class names the game's.
- **Never over a prop, a drawing or a body** (since 0.18.2, the author: "The outline should not draw in front of spikes/the web"): every face-set outline is drawn in a picture of Heddle's own, and whatever the frame's scenes show in sight (props, decals, ribbons, meters, bodies of cells; from every mod) is cut out of it before it is laid over the frame. In sight means in front of the world: the world's depth is copied before the first prop is drawn, so a spike behind rock cuts nothing and the lines still show through the rock. A prop is cut by its own texture (a cutout model's clear pixels cut nothing), a ghost or faint ribbon as if it were solid, and what is fainter than 0.1 not at all. An outline nearer than a spike is cut by it too: the lines are never in front. Two things are not cut out: the pick's own outline, and a prop with a backing entity (`PropLine.withEntity`), which the game draws as an entity. If the picture cannot be used, the lines are drawn directly, over everything, as before 0.18.2; if only the copy fails, nothing is cut.
- **Which edges** (`FaceOutline.edges`, since 0.17.0, the author: "It should only be for frontmost faces I think"): `NEAR` (the default, 0.15.0's constructor included) draws only the frontmost edges, the set seen as one solid thing standing alone: in a picture of Heddle's own with its own depth buffer, the set's faces are drawn to depth only (pushed back a hair) and its lines depth tested against them, so an edge behind a nearer face of the set is left out, while rock in front never hides it (seen through blocks as before); the picture is laid over the frame once, through `bindWrite` as the x-ray guide's is. `FACING` draws every edge of a face turned to you, even one behind a nearer part of the set (a lump in front of a hollow shows the hollow's far wall's edges through the lump). `ALL` draws every edge, as 0.15.0 to 0.16.2 did. A depth-tested outline (`through` false, or `outline_through` off) drawn `NEAR` draws its facing edges: the world's depth, the vein's own blocks in it, hides the rest. If the picture cannot be used in a frame (an unknown framebuffer bound) or fails, its facing edges are drawn instead.
- **Test:** `/heddle test draw faces` (under the test switch) outlines the open faces (next to air) of the blocks connected to the one you look at and of the same block, at most 64 within 8 blocks; `faces grid` draws the flat joins too; either takes `near` (the default), `facing` or `all` after it (`/heddle test draw faces grid facing`); `faces over` (since 0.18.2) adds the test scene on the face looked at (a spike, a ribbon, a crack, a meter) and a blue block outline round its block, none of which may have a gold line over it; `faces off` takes it all away. It says how many blocks, faces and edges it drew.

## Seen through: the order of Heddle's see-through drawings (0.13.0)

Heddle draws four things through other things, in one pass at `AFTER_TRANSLUCENT_BLOCKS` and always in this order: **face-set outlines**, then **block outlines** (both above; since 0.18.2 in this order, so a flash's outline lies on top of a vein's), then **chip outlines** on bodies of cells (`BodyHandle.outline(ChipOutline)`: the cells a chip would take and the box round its cube; drawn as the player's `chip_outline` says, through wood and blocks unless `outline_through` is false; never in red), then **x-ray guides** (a body's guide, the staff inside the wood, one layer at `xray_alpha`). So where the staff and a chip's outline cross, the outline shows through the staff. No mod draws these itself; a mod declares them and Heddle orders them. Bodies themselves are solid and drawn with the scenes ([scenes.md](scenes.md), "Bodies of cells").

- **The x-ray guide's one layer** (`xray_layer`): `target` draws the guide opaque into a picture of Heddle's own, the main target's size, and lays it over the frame once, so it is equally see-through everywhere; the bind and the restore go through `RenderTarget.bindWrite`, which is what Iris follows (a raw framebuffer bind would leave the rest of the frame unshaded under a shader pack). `cull` draws only the guide's faces that face the camera: cheaper, stronger where one part of the staff stands before another. A failure of `target` falls back to `cull` for the session.
- **Seen through its own wood only (0.16.1, B-192;** the author: "I shouldn't be able to walk away and see it through walls"): with `target`, the world's depth is copied into the picture at `AFTER_BLOCK_ENTITIES`, before any body is drawn, and the guide is drawn against that copy with an ordinary depth test. So walls, terrain, leaves, entities and block entities hide it, and its own body does not, because no body is in the copy. Glass and water (drawn later) and other bodies do not hide it either. Without a copy that frame (the picture just resized, the capture failed), it is drawn with no depth test, as before. Under Iris the copy holds the terrain; entities and block entities are held back until later there, so they do not hide it, as before. `cull` (the fallback) still has no depth test.
- **Its strength** (`xray_alpha`, default 0.25 since 0.16.1, half of 0.13.0's 0.5): the fill's own alpha in the picture, laid over at full.
- **Its wireframe** (`guide_wireframe`, on by default since 0.16.1; `/heddle look wireframe on|off`): lines along the guide's own edges, where its surface turns (0.15.0's face-set edges with flat joins left out), a lighter shade of its colour at 0.8, over the fill and hidden the same way. Only its near edges show (`guide_wireframe_edges` `near`, the default since 0.17.0, his choice; `/heddle look edges all|near`; `all`, since 0.16.2, shows every edge, its back ones through the staff too): with `near` the fill writes its depth, pushed back a hair, and only the edges on the side of the staff facing you are drawn, its far edges hidden by its own near side. The near edges are still seen through the body's wood and hidden by walls, as the fill is. "Near" is per pixel: an edge is drawn where no face of the guide lies in front of it, so with the camera inside the body's box (beside the staff, in a carved hollow) the staff's faces turned to you show their edges and the rest are hidden; with the camera inside the staff's own cells, only the edges of the faces round you show. Drawn with `target` only.
- **Under a shader pack** the laid-over picture goes through the pack's own textured program: it is lit as in full light and passes through the pack's later passes, and alpha below 0.1 is thrown away (so `xray_alpha` starts at 0.1).
- **`/heddle look`** (a client command, always there) sets and saves the carving settings from the game: `outline cube|cells|both`, `guide xray|tint`, `layer target|cull`, `alpha <0.1 to 1>`, `draw buffer|immediate`, since 0.16.1 `wireframe on|off`, and since 0.16.2 `edges all|near`; with no word it shows them.

## Pieces on the HUD

A HUD piece is one small element near the crosshair: Knack's meter, Stint's ring. Heddle owns one GUI layer, `heddle:pieces`, above the crosshair (`VanillaGuiLayers.CROSSHAIR`), and lays every visible piece out in one row near the crosshair (above it by default since 0.7.1; the player's `hud_offset` moves it), centred, in registration order, with 4 GUI pixels between pieces, so pieces of different mods never overlap.

```java
@SubscribeEvent                       // in a class under a client package, on the physical client only
static void registerClient(RegisterHeddleClientEvent e) {
    e.hudPiece(id("meter"), new HudPiece() {
        public boolean visible(HudQuery q) { return meterShown(q.player()); }
        public int width(HudQuery q) { return 40; }
        public int height(HudQuery q) { return 5; }
        public void render(HudFrame f) { f.graphics().fill(f.x(), f.y(), f.x() + 40, f.y() + 5, 0xFF40C0FF); }
    });
}
```

- `visible`, `width` and `height` are asked every frame, before anything is drawn: keep them cheap. `render` draws with its top-left corner at `f.x()`, `f.y()`, with `f.graphics()` already scaled by the player's `hud_scale`, and `f.delta()` for the frame's partial tick (a smooth countdown).
- Nothing is drawn while the GUI is hidden (F1), the debug screen is open, or the player hides the row (`hide_hud`).
- A piece must leave the pose stack as it found it (pop what it pushes). Heddle gives each piece an entry of its own and drops whatever a piece leaves pushed; a piece that pops two or more beyond its pushes (taking the row's own entry) stops the row for that frame: the pieces after it do not draw.
- A piece that throws, or that pops too many as above, is logged once and left out until the game restarts; the others still draw.
- IDs are in the registering mod's namespace; a second piece under one ID throws.

## The player's settings

`config/heddle-client.toml`:

| Setting | Default | What it does |
|---|---|---|
| `cue_opacity` | 1.0 | Scales every cue's alpha, from 0 (no cues) to 1 (as the mod asks). For a player who finds them too strong |
| `outline_through` | true | Since 0.12.0: whether outlines a mod asks to be seen through everything are drawn so; false draws every outline depth tested, hidden by what stands in front (for a shader pack that hides or garbles lines drawn through blocks). Read at once on a change to the file |
| `carving.body_draw` | buffer | Since 0.13.0: how a body of cells is drawn: `buffer`, kept on the graphics card and redrawn only when it changes; `immediate`, every face sent each frame as the second drawing trial did (try it if a body looks wrong with a shader pack on) |
| `carving.guide_mode` | xray | Since 0.13.0: how a body's guide (the staff inside the wood) shows: `xray`, drawn through the wood; `tint`, the wood's own colour warmed over it (kept as a fallback until the guide has been seen with shader packs on) |
| `carving.xray_layer` | target | Since 0.13.0: `target` or `cull` (above, "Seen through") |
| `carving.xray_alpha` | 0.5 | Since 0.13.0: the x-ray guide's strength, 0.1 to 1; 0.5 is half see-through |
| `carving.chip_outline` | cube | Since 0.13.0: a chip's outline: `cube` (one box round the chip's cube), `cells` (a box round every cell it takes) or `both` (the cube bright, its cells faint) |
| `cue_draw` | shared | How cues are drawn (Drawing, above; since 0.7.2), and since 0.10.0 a scene's props and bodies too ([scenes.md](scenes.md); since 0.19.0 not its drawings, which are drawn at once whatever this says, except those that wait by [scenes.md](scenes.md)): `shared`, with the game's entities and block entities, so chests and mobs stay under a cue; `own`, at once, before them. Use `own` only if cues vanish under water or behind stained glass with a shader pack on: chests, other block entities and mobs then draw over a cue, even from behind the cued block. Any other word is corrected to `shared` |
| `hud_offset` | -12 | GUI pixels from the crosshair down to the HUD row's top edge; negative puts the row's bottom edge that far above the crosshair; -200 to 200. The default puts the row above the crosshair (since 0.7.1; 0.7.0's 12 met vanilla's attack indicator, which, set to Crosshair, draws from 9 to 24 below the crosshair while it shows: the author's correction to choice A5 in the design, 2026-12-09) |
| `hud_scale` | 1.0 | The HUD pieces' size, 0.5 to 3; the row stays centred and its offset counts in screen GUI pixels |
| `hide_hud` | false | Hides every HUD piece |
| `drawing_distance` | 32 | Since 0.10.0 (the author's choice of the limit and its default, 2026-12-11): how far away, in blocks, a mod's drawings on surfaces are drawn (ribbons, cracks, meters; [scenes.md](scenes.md)), 8 to 256. Past about 40 blocks their thin layers start to flicker against the surface. Props are drawn as far as you see |
| `drawing_darken` | `multiply` | Since 0.19.0: how a drawing that darkens the surface is drawn: `multiply` (the surface's own pixels made darker, as the game draws block-breaking cracks) or `tint` (its colour laid over), the way out for a shader pack that draws the first wrongly |
| `[timing] timing_readout` | false | A debug readout of each press on a beat (0.9.1, B-138): [timing-readout.md](timing-readout.md) |
| `[timing] sound_on_frame` | true | The beat's sound on the first frame after the beat (true) or the first tick after it, up to 50 ms later, as before 0.9.1 (false) |
| `[timing] sound_lead_ms`, `cue_lead_ms` | 0 | Play the beat's sound, or draw its cue, this many ms early (negative: late); set by `/heddle calibrate` ([timing-readout.md](timing-readout.md)) |
| `[timing] judge_centre_ms` | 0 | Centre the judged window this many ms after the beat |

A saved edit applies at once (NeoForge reloads the file). A changed default does not rewrite a file that already exists: NeoForge writes the defaults only into a new file, so a player who ran 0.7.0 keeps `hud_offset = 12` until they change it or delete the line (NeoForge then writes the new default back).

## Looking at a cue: `/heddle cue`

A client command, so a person can see how a cue looks under the pack's renderers before any mod uses one:

| Command | What it does |
|---|---|
| `/heddle cue test` | Shows a beat cue on the block you look at, on the face you look at (`CueFaces.LookedAt`), while you keep looking at that block: an 8-tick beat, fading in to blue, gold in each window |
| `/heddle cue test <AARRGGBB>` | The same, fading in to that colour (eight hex digits, `#` or `0x` allowed) |
| `/heddle cue test all [<AARRGGBB>]` | The same on every face of the block (`CueFaces.Fixed.all()`), shown whether you look at it or not, so any face a caller names can be seen (since 0.7.1; in 0.7.0 plain `test` did this) |
| `/heddle cue miss` | Flashes the test cue red, as a missed strike does |
| `/heddle cue clear` | Removes the test cue |

Until 0.18.0 its root was `heddlecue`, not `heddle`, so it never met the server's `/heddle` command; since 0.18.0 it is a client branch of `/heddle`, and NeoForge runs the client's tree first and merges both for tab completion.
