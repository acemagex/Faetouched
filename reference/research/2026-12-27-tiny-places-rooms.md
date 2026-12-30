# Tiny places: the dimension, the rooms, giants and drawing (2026-12-27)

**Shelved by the author on 2026-12-28,** in favour of [true shrinking](2026-12-27-truly-tiny/README.md); kept as a study ([the decision](2026-12-27-tiny-places-behind-doors.md)).

Part of [Tiny places behind doors](2026-12-27-tiny-places-behind-doors.md), which holds the answer, the door and the build order. **Read** means read in code, **page** on a web page, **reasoned** worked out from what was read, **unknown** open. "IP" is Immersive Portals 6.0.7. Nothing was run.

## In short

1. **One dimension, a plot for each door,** 1,024 blocks apart. A dimension for each door costs more and can cause a hitch at the first look.
2. **The dimension's own generator builds the room** from a saved template, on the worker threads that make land. No tick has to place 400,000 blocks.
3. **Close to a small hole the room probably vanishes,** since IP then loads one chunk of it. We need a chunk loader of our own; IP offers one.
4. **Giant furniture: start with templates.** Enlarged single models are for show pieces. A build carved with Stint could become a room, one cell for one block.
5. **Giants need own creatures** with bodies in several parts. A vanilla mob at scale 16 can't find its way at a fair price and can often not be hit.
6. **At most a few doors in sight.** Each draws the world once more, however small the hole.

## 3. The dimension

### One for all, or one for each door

| | One dimension, plots (pick) | One dimension for each door |
|---|---|---|
| On the server | One level that ticks | One level for each door, even if its creatures rest while nobody looks |
| On the client | One extra world, made once | IP makes a `ClientLevel` and a `LevelRenderer` for each dimension seen and ticks them all (read: `ClientWorldLoader`): a likely hitch at each new door |
| Making them | A data file | IP 6.0.7 ships no code to add dimensions during play (read: not in the tag) |
| Others | MiniScaled, Compact Machines, Worlds in Glass | Dimensional Doors has one for each *kind* |

A dimension from a data file also joins worlds that exist already: the game takes the dimensions of the data packs together with those saved in the world (read: `WorldDimensions.bake`).

### Plots

- **Spacing 1,024 blocks,** handed out along a square spiral, as Compact Machines does with 64 chunks. Worlds in Glass began with 64 blocks, saw the neighbours from inside and had to move them (read, in its comments). At view distance 16 one sees 256 blocks.
- **The record** (saved with the overworld): number of the place, plot, template and seed, the door's dimension and position, a **generation** count, when it was last visited. Each portal carries number and generation, and one that no longer matches removes itself. MiniScaled does it so (read), and never has to search for old portals.
- **Clearing:** a refreshed dungeon takes a *new* plot. Emptying the old one is a slow job for the background, or never done. The room to move is ample: 30 million blocks each way hold some 3 billion plots.

### What loads, and when

| Player | What IP loads (read: `ChunkVisibility`) |
|---|---|
| Farther than 128 blocks from the door | Nothing. The place is frozen and costs nothing |
| 15 to 128 blocks | The room, 5 chunks each way at our view distance of 16, if a portal stands there |
| 5 to 15 blocks | 10 chunks each way |
| **Closer than 5 blocks to a small hole at scale over 2** | **One chunk.** The distance becomes the hole's size x 16 x 1.4 / 16, rounded down: 0 for any hole under 0.71 blocks |
| Inside | The room as usual, and the land outside around the door |

So **the room vanishes just as the player bends down to look** (reasoned): Sodium draws a chunk only when the eight around it are loaded too (read in its jar: `ChunkTracker`), and a single chunk never is. `PortalAPI.addChunkLoaderForPlayer` holds a plot loaded for one player and is the mend. It is needed, not a nicety, and must reach **one chunk beyond the room on every side**. The same call can load a place a moment early.

**IP saves when the game is slow** (read: `PerformanceLevel`). At 50 pictures a second or fewer, or with 800 MB of memory free or less, it loads only for portals within 3 chunks, and within 1 at worst. With shaders on that will happen. Our own loader isn't bound by it.

**A portal should not stand there all the time.** The door block makes the pair when a player comes within about 12 blocks and the door is open or ajar, and removes it beyond 16. A closed door then costs nothing, and 100 doors in a village load nothing. (With more than 100 portals near a player, IP loads only the nearest.)

### Light, sky, weather, time

- **No sky light, no ceiling:** no weather, no phantoms, and light only from what is built. A place with a "sky" (a garden in a teapot) needs a second dimension type with sky light, so a second dimension. Leave it for later.
- **A biome of its own,** outside `#minecraft:is_overworld`, with no spawns. Otherwise Lode lays ore veins in the walls ([systems](2026-12-27-tiny-places-systems.md)).
- **Fixed time** stops `isDay` but not the day count, so the processes of our mods run on.
- **Beds stay on** (`bed_works: true`), and the respawn point is refused by an event: with the setting off, a click on a bed in a furnished room explodes.

### A door that moves or is copied

- **Moved** (picked up, or on a contraption): the door item holds the number of its place. Setting it down writes the new position and raises the generation. On a moving contraption a door stays closed.
- **Copied** (creative, a structure block, a copied world piece): on loading, the door compares its position with the record. If the record names a door elsewhere that still stands, this one gets a new place.
- **A door carried into its own place** is refused, or nobody could get out. Dimensional Doors has an open bug about pockets made in pockets ([509](https://github.com/DimensionalDevelopment/DimDoors/issues/509), page).

## 4. The rooms

### Size and memory

One real block at scale 16 is 16 x 16 x 16 blocks: exactly one chunk section.

| Space as seen from outside | Sections | Chunks | Blocks | Memory at most, about |
|---|---|---|---|---|
| A mouse's room, 1 x 1 x 1 | 1 | 1 | 4,096 | 6 KB |
| Under a floor, 3 x 1 x 3 | 9 | 9 | 36,864 | 54 KB |
| A kitchen, 5 x 4 x 5 | 100 | 25 | 409,600 | 0.6 MB |
| A hall, 10 x 6 x 10 | 600 | 100 | 2,457,600 | 3.6 MB |

Reckoned with up to 16 kinds of blocks in a section and both kinds of light. A section of one kind costs almost nothing. In a single-player game the client holds the same once more, and the drawn shapes. Memory is no obstacle; the drawing is what counts.

### How the blocks get there

| Way | For | Against |
|---|---|---|
| The game's `placeInWorld` during a tick | Works today; fine for the trial | Sets blocks one by one on the server thread. A kitchen would be a hitch (reasoned, not measured) |
| **The dimension's own chunk generator** (pick) | When a chunk of a plot is first asked for, the generator looks up the record and fills in the template's part. It runs where all land is made, off the tick | A small generator class. The record must exist before the first look, and be safe to read from several threads |
| Jigsaw dungeons | The same generator starts the structure at the plot through `createStructures`, and the game builds it piece by piece as it does villages. `/place structure` shows a structure can be started by hand (read: `PlaceCommand`) | At most 128 blocks from the middle: 8 real blocks. Larger ones need YUNG's API or Lithostitched, which are installed. In a world made with "Generate structures" off nothing would be built (read: `ChunkStatusTasks`), so that case needs the first way |

The author can build rooms in the game and save them with structure blocks. Huge Structure Blocks lifts the limit of 48 blocks, and `tools/structure-dev.js` already moves pieces between a build world and the pack.

### Giant furniture

| Way | Looks | Cost | Verdict |
|---|---|---|---|
| **Built by hand from blocks** | The author's style | None special | First |
| **A model turned into blocks:** each of a block model's 16 cells becomes a block of the nearest colour | Coarse but true in shape. A chair gives 16 x 16 x 16 blocks | A tool that writes a template. No code in the game | Second |
| **A Stint workpiece turned into blocks:** its carving has the same grid, 16 x 16 x 16 cells ([Stint](../../suite/stint/docs/carving-and-tracing.md)) | Whatever a player carves, they can later walk in | The cells are already there; each becomes a block | A lovely later idea |
| **One enlarged model** (`block_display` or `item_display` at scale 16) with invisible blocks to stand on | A true enlarged texture: a giant spoon, a giant book | Drawn as an entity each frame, one brightness for the whole piece (read: `DisplayRenderer`). It must be given its size, or it is never skipped when out of sight, and a larger `view_range`, or it vanishes 8 blocks from the hole | A few show pieces for each room |
| Own blocks showing one sixteenth of a texture | Best light | Many models and blocks | Only if the others disappoint |

### Doors in the world

A door is a small structure piece: a wall, skirting board or root with a closed door in it. Lithostitched can add such pieces to village and dungeon pools that exist, as the pack already does ([structure tools](../../knowledge/world/structures/tools-and-rules.md)). The place's record is made when the door is first opened, not when the land is made, so finding land stays cheap.

### Should the inside be a real place?

The inside of the cupboard one really stands before:

- **A picture of it, once:** possible. On opening, each of the few real blocks becomes one section, and the chest's contents giant items. For 2 x 2 x 1 blocks that is 4 sections.
- **Following changes:** possible for one-block changes, by filling that section again. But a change under a player's feet, items moved while someone stands on them, and two truths for one chest make it fragile.
- **Verdict:** not in the first version. Dungeons behind doors don't need it, and whoever wants to walk in the *real* cupboard wants the other route.

## 5. Giants inside

Seen through the hole a normal mob is a tiny one, which gives "scaled down NPC's and enemies" for free. Giants are for the reverse: the cat in the kitchen.

| Question | A vanilla mob at scale 16 | An own creature, modelled large (pick) |
|---|---|---|
| Is it allowed | Yes: `generic.scale` goes from 1/16 to 16 (read) | Yes |
| Being hit | The game looks for bodies by where their *feet* are: in the chunk sections up to 2 blocks beside the blow, 4 below and none above (read: `EntitySectionStorage`). A body wider than 4 blocks can be missed at its side, and one 31 high when struck well above its feet | **A body in parts:** NeoForge's part entities are always looked at (read: `Level.getEntities`) |
| Finding a way | The game tests every block of the body at every place: 10 x 32 x 10 = 3,200 lookups for a zombie | Instinct has no limit on size, but reads in proportion to the body's floor area, within 1 ms a tick for all creatures together (read: `way/Search.java`). A body 10 wide gets slow answers. Never measured |
| Feet | None | Tendon goes by the drawn size: at 16 it probes 20 blocks up and 28 down (read: `core/Walker.java`). A model *built* large counts as size 1 and probes 3: it needs a setting |
| Speed, step, reach | Don't grow with scale: each must be set | Set in its files |
| Blows | One at a time, at arm's reach | Zones on the floor, shown before they land: Cantrip's areas or Stint's telegraphs |

**The cheap giant comes first:** one that hardly walks. A hand that reaches in, a cat's eye and paw at the hole, a sleeper whose breath moves the curtain. It needs no way-finding, and may fit the tale better. A walking giant is best about 6 to 8 times the usual size, on a floor made for it: wide lanes and few steps.

Between outside and inside a real player at the door is the best giant there is, at no cost.

## 6. The systems

They have [a page of their own](2026-12-27-tiny-places-systems.md).

## 7. Drawing and speed

**What a door costs** (read: `render/renderer/PortalRenderer.java`):

- Each visible portal draws the other world once more, at full view distance. A smaller hole saves only the pixels and what lies outside its frame.
- A door behind a wall costs one question to the graphics card, not a second world.
- Measured at scale 1 on the author's card at 1280 x 720, two runs each, in a flat world without the rest of the pack. Without shaders a picture went from 0.86 to 1.54 ms, and from 0.95 to 1.80 ms. With Complementary it went from 3.44 to 6.02 ms, and from 8.42 to 8.90 ms. A portal seen through a portal: about 25 ms. [The source](../../fixes/docs/immersive-portals.md) calls these a rough size only. **A closed room should cost less than open land,** as it holds far fewer sections (reasoned).
- A 60 Hz picture has 16.7 ms. With shaders on, **one or two doors at once** is the aim, three the most. Without shaders five should do. Both are guesses from those rough figures; the trial must settle them.

### What can be seen, and from how far

Whoever stands 10 blocks from the hole looks into the room from 160 room blocks away. Everything in the game that is hidden by distance is therefore hidden 16 times sooner. At the pack's settings (view distance 16, entity distance 100%; limits read in the game's code):

| Thing in the room | Hidden beyond, in room blocks | That is from the hole |
|---|---|---|
| Blocks | 256 | 16 blocks, less the room's depth: 11 for the far wall of a kitchen |
| A zombie | about 134 | 8 blocks |
| An enlarged display, as it comes | 128 | 8 blocks |
| Chests, signs, beds | 64 | 4 blocks |
| A chicken | about 64 | 4 blocks |
| A dropped item | 32 | 2 blocks |
| Flames, smoke | 32 | 2 blocks |

- So from across a street one sees a tiny room, and its people only when stepping nearer. Furniture that should be seen from afar is built from blocks, not from chests or displays.
- Particles that the server sends never reach someone outside (read: `ServerLevel.sendParticles`).
- At a view distance of 8 the far wall of a kitchen is hidden from 3 blocks on.
- MiniScaled has reports of rooms that vanish some blocks away ([25](https://github.com/iPortalTeam/MiniScaledMod/issues/25), [32](https://github.com/iPortalTeam/MiniScaledMod/issues/32), page). Loading or distance, the cause isn't known.
- Fog is not switched off for this kind of portal (read: `transformFogDistance`), so the room's own fog should be set far.

**What our fixes cover:**

| Matter | At scale 16 |
|---|---|
| Drawing with Sodium, sections outside the frame skipped | Goes through IP's own frame test, which knows the scale. Expected to work, never seen |
| Search for visible sections starts at the portal | The same |
| Brightness of the other dimension | Covered |
| Create's Flywheel | Covered at scale 1. Scaled: unknown |
| Two doors facing the same way draw each other | **Not covered** ([72](https://github.com/iPortalTeam/ImmersivePortalsModForNeo/issues/72), page). Plots 1,024 apart keep doors out of each other's rooms, and only one doorway leads out of each |
| Both ends in one dimension | Avoided by having a dimension of our own |
| Distant Horizons | Draws no far land through a portal ([read and seen](2026-12-25-distant-horizons.md)); none is wanted here |

**Rules for the build:** a door's portal exists only near a player; at most two are drawn at once, the nearest first (`PortalRenderingPredicateEvent` can refuse a portal its picture); a room has one door to the outside, or doors that can't see each other; particles and animated blocks in a room are kept few, as they are drawn twice.
