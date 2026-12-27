# Tiny places behind doors: the dimension route (2026-12-27)

The author's wish of 2026-12-27: "Alice in Wonderland esque dungeons, tiny versions of blocks at our already implemented 1/16 scale, scaled down NPC's and enemies, and all the systems scaling with the player size, like spells and such." This is one of two routes. Here the tiny place is a real, full-size place in a dimension of its own, and a portal in a mouse hole or fairy door makes it look 1/16 as large. The other route, a player who really is 1/16 as large in the normal world, is a separate study: "Truly tiny", in the folder `2026-12-27-truly-tiny/` beside this page once its pull request is in.

Nothing was run for these pages. **Read** means read in code, **page** on a web page or in an issue, **reasoned** worked out from what was read, **unknown** open. "IP" is Immersive Portals 6.0.7, read in its source at tag `v6.0.7` (paths under `qouteall/imm_ptl/core/`). The game was read as NeoForge 21.1.265; the pack runs 21.1.268.

The other two pages: [the dimension, the rooms, giants and drawing](2026-12-27-tiny-places-rooms.md), and [every system of the pack, and other mods](2026-12-27-tiny-places-systems.md).

## In short

1. **It can be done**, with Immersive Portals as installed and one new suite mod of moderate size for doors and places. No part needs a new engine. Nobody has shown it running with our mods: our fixes' own page lists scaled portals as not checked. **One fault to mend first, in the whole pack:** by the code, Photon's effects are not drawn at all while Immersive Portals is installed ([below](2026-12-27-tiny-places-systems.md#photon-is-dark-beside-immersive-portals)).
2. **Its great strength:** inside, everything is ordinary. A normal dungeon of normal blocks, with normal enemies, NPCs and spells, looks tiny through the door. So the pack's systems need no scaling, and the author can build with what is there today. Giant furniture is only needed for places that should feel like the inside of a real cupboard.
3. **Its great limit:** the player is never tiny in the normal world. They see the giant room outside through the hole, but step out at normal size. Only the other route gives that.
4. **Recommended design:** a scale-16 portal for looking only. When the door is used, the doorway **grows** in about a second until it is a normal door at scale 1, and the player walks through that. Walking through a scale-16 portal directly goes wrong in three ways ([below](#why-nobody-should-walk-through-the-small-portal)).
5. **One dimension for all places**, a plot for each door, far apart, built from saved templates by the dimension's own generator. A place nobody is near costs nothing but disk.

**The three largest risks**

| Risk | Why | What settles it |
|---|---|---|
| The view through the hole: missing pieces, or a frame time that jumps | Each visible door draws a whole second world ([measured](../../fixes/docs/immersive-portals.md) at scale 1: 0.7 to 0.9 ms more without shaders, 0.5 to 2.6 ms with them). At scale 16 IP loads too little of the room, creatures and chests vanish sooner than blocks ([why](2026-12-27-tiny-places-rooms.md#what-can-be-seen-and-from-how-far)), and MiniScaled's users report rooms that vanish a few blocks away (page) | The first trial, [below](#the-first-trial) |
| The growing doorway | IP has every part of it (read), but no mod was found that uses it so | The same trial |
| Things in between: a mob, item or spell half through, a door broken with someone inside | Most bug reports of such mods are about this (page) | Rows of a test, step 3 of the build order |

**For the author to decide:** [five questions](#for-the-author-to-decide), each with a pick.

## 1. The door

### The look

A portal is an entity with a size, a place, a target and a `scale` (read: `portal/Portal.java`). It saves itself, and removes itself when its target dimension is gone. IP sets no limit on a portal's scale. Its `scaleLimit` of 30 only bounds how large or small a body may be made.

| Hole outside, wide x high | Opening inside at 16 |
|---|---|
| 1 x 2 sixteenths (1/8 block high) | 1 x 2 blocks, an ordinary door |
| 4 x 5 sixteenths | 4 x 5 blocks, an archway |
| 8 x 8 sixteenths | 8 x 8 blocks, a gate |

A hole of 1 x 2 sixteenths shows almost nothing. **4 x 5 or larger** is better for a door that should tempt somebody.

- **From outside:** a tiny live room, its mobs moving, with few particles. A 5 x 4 x 5 block space behind the hole is 80 x 64 x 80 blocks inside (reasoned).
- **From inside, looking out:** the real room, live and 16 times as large, and any player at the door as a giant. In MiniScaled other players outside were invisible from inside ([issue 44](https://github.com/iPortalTeam/MiniScaledMod/issues/44), page). Whether that holds here is unknown: one row of the trial.
- **Bending close to the hole** should cut nothing out of the picture: IP switches off the game's cut for very near things while it draws a portal (read: `enableDepthClampForPortalRendering`, on).

### `teleportChangesScale`

| Setting | A normal player inside | A player of 1/16 inside | For |
|---|---|---|---|
| `true`, IP's default (read) | 16 times as large: the room still looks tiny | Normal size | The other route's door |
| `false` | Normal size: the room looks full size | Still 1/16 | This route |

IP itself uses `false` for its scaled view into the End (read: `EndPortalEntity`). **The two routes can share one door:** somebody who is truly 1/16 walks through a `true` door at 16 and comes out at exactly 1.

### Why nobody should walk through the small portal

1. **It can't be reached.** A crossing counts when the *eyes* pass through the portal's rectangle (read: `ClientTeleportationManager`, `ServerTeleportationManager`). Standing eyes are 1.62 blocks up, crawling ones 0.4. A hole of 5 sixteenths ends at 0.31.
2. **The landing is wrong.** The eyes are carried over at 16 times their height above the floor. Whoever crawls through a larger hole arrives with their eyes 6.4 blocks up, and falls.
3. **The speed is wrong.** IP multiplies speed by the portal's scale, also with `teleportChangesScale` off (read: `transformVelocityRelativeToPortal`, `transformLocalVec`). A walk becomes 16 times as fast on the way in and 1/16 on the way out. An arrow would arrive 16 times as fast, and an arrow's damage grows with its speed.

### Four ways in

| Way | How | For | Against |
|---|---|---|---|
| **A. The doorway grows** (pick) | The hole grows from 4 x 5 sixteenths to 1.6 x 2 blocks, its foot on the floor, while the opening inside narrows from 4 x 5 to 1.6 x 2 blocks. The scale falls from 16 to 1. Then it can be walked through | No cut, no loading screen, no change to the player. Crossing is the ordinary, tested kind, so mounts, mobs, items and arrows come along at the right speed | Needs about 2 x 2 free blocks before the wall. Those near see a large doorway for a moment |
| B. Really shrinking | A potion makes the player 1/16; they walk through a `true` door and are normal again | The truest Alice moment, and it works with the other route | Needs that route's work first: steps, jumps, reach and camera at 1/16 |
| C. A cut | Use the door, the screen fades, the player is inside. IP's `PortalAPI.teleportEntity` needs no loading screen | The least work, and works everywhere | No wonder in it |
| D. A key or potion | Only a condition for A or C, not a way of its own | Content for the author | |

**How A works** (read, not run): a portal can carry animations for this side and for the far side, which run on server and client together. The scale is the far side's width divided by this side's (`UnilateralPortalState.combine`), and the portal back follows by itself (`rectifyClusterPortals`). Both sides must keep the same proportions, which 4 x 5 and 1.6 x 2 do. While a portal overlaps a body, blocks wholly behind the portal don't stop that body (`PortalCollisionHandler`).

For whoever builds it (read): the portal grows from its middle, so its place must move with its size or its foot leaves the floor. Nothing of the door's frame may stand out in front of it. `interactable` isn't copied to the portal back and must be set on both. IP's own smoothing of 10 ticks (`defaultAnimation`) must be off. If the room isn't loaded, the player is pushed back.

**What the player sees:** the tiny room swells out of the wall until its door is as high as they are. They walk in and turn round. The doorway shrinks behind them, and the room outside grows into a giant's. That is the moment they feel tiny, without having changed.

While it is small, the portal has `teleportable` and `interactable` off. By default IP lets players use and break blocks through a portal, with their reach multiplied by its scale (read: `block_manipulation/`), so a player outside could otherwise empty the room's chests.

## 2. Crossing back, and what else crosses

With way A every row is a crossing at scale 1. IP's behaviour below is read; the last column is what the new mod must add.

| What | What IP does | What we add |
|---|---|---|
| Place and speed | Kept. A body stuck in blocks is lifted out | Nothing |
| Falls | Nothing special | Floors in the room; a net below that puts back whoever falls |
| Mounts | A player's mount is made anew on the other side and mounted again | Doors for riders need to be larger; a small door refuses them |
| Mobs | Made anew there with the same ID. Those hunting the player follow through the portal for a while | Nothing for common mobs |
| Instinct's creatures, Leshy's hounds | They don't look for a way through portals, and one that crosses forgets its home and land ([systems](2026-12-27-tiny-places-systems.md)) | Left outside at first. Later a "follow through the door" order |
| Tame animals | The game moves a pet only to an owner in the same dimension | Take along those near the door and not sitting |
| Dropped items | Cross like mobs | Nothing |
| Arrows, thrown things | Cross while the door stands open. IP has parts of its arrow code switched off with "TODO check" (read) | A test row |
| The door is broken, or its chunk is gone | The portal vanishes | The place stays. A way out always exists: to where the door stood, or the nearest free spot |
| Death inside | Ordinary respawn at the bed or world spawn. GraveStone puts the grave where the player died, or the next free block above (read) | See question 5. A bed inside must not become a respawn point: refuse that by an event. The setting `bed_works: false` is a trap, since a click on a bed then explodes (read: `BedBlock`) |
| Logging out inside | The game saves dimension and place | On joining, check that the place still exists |
| Several players | Each sees the doorway grow. It stays open while anyone stands in it | Only one opening at a time; it closes when nobody is near |

**The way out belongs to the player, not to the door.** Compact Machines and Worlds in Glass both keep, with each player, a stack of the places they entered from, so that a lost door, a `/home` or a restart can't lock them in ([other mods](2026-12-27-tiny-places-systems.md#other-mods)).

Our fix `immersive_portals_crossing_events` tells the suite about each crossing. It doesn't when another mod moves a player through IP's own call ([its limits](../../fixes/docs/immersive-portals.md)), so way C must send that event itself.

## The first trial

It proves or breaks the door before any mod is written. The kit is there: [prototypes/portal-crossing](../../prototypes/portal-crossing/README.md) starts a small hidden client with a test mod, Sodium and Immersive Portals. The trial adds one scene to it, and Photon, with the pack's shaders for the second round. **Proposed, not run:** about 2 to 3 hours of a session's work, then two client starts of 5 to 8 minutes that need the PC to themselves.

1. In a flat world, build a room 5 x 5 chunks wide and 64 high, 2,000 blocks away in the End, with coloured blocks along every wall, ten mobs and a chest.
2. Place a wall with a hole of 4 x 5 sixteenths and a portal pair at scale 16: `teleportChangesScale`, `teleportable` and `interactable` off.
3. Take a picture and the frame times from 1, 3, 6 and 12 blocks, and one from inside looking out at a second (stand-in) player.
4. Again with our own chunk loader, one chunk larger than the room on every side ([why](2026-12-27-tiny-places-rooms.md#what-loads-and-when)).
5. Grow the door to 1.6 x 2 at scale 1 in 20 ticks, a picture every 5 ticks. Walk in and out, and write down place and speed each tick. Then an item, an arrow and a pig.
6. Frame times with 0, 1, 3 and 5 doors in sight, without shaders and with Complementary.
7. One Photon effect beside the player and one in the room, seen through the hole.

**It passes if** the room's blocks are all there up to 6 blocks with our loader, nobody lands more than 0.1 blocks from the floor or faster than they walked, and one door costs no more than was measured for a portal at scale 1 (up to 0.9 ms without shaders, 2.6 ms with). From how far mobs, chests and enlarged displays can be seen is written down, not judged.

**If the doorway can't grow,** way C with the scale-16 view still gives most of the wonder.

## Together with the other route

- **One door for both:** the `true` door above. The author can begin with this route and add the potion later.
- **A trap there** (read: `ScaleUtils`): IP notes its own factor of 16 on the player. If a shrinking potion ends inside the room, that factor is left over and the player stands there as a giant. The effect must last until they are out, or both must be undone together.
- **What goes with being tiny must follow the size** (the other study's point): the door changes only the body's size. A potion that sets a fixed slow walk, low step and small jump would leave a player of normal size inside the room still slow. Those must be worked out anew from the size each time it changes, the camera's mend too.
- **One build for both:** a room saved for this dimension, shrunk 16 to 1, is a miniature of itself for the normal world, for instance a model of the dungeon at its entrance.
- **A tiny player before the hole** needs that study's mend for seeing through walls close by.

## Build order

| Step | What | Proves |
|---|---|---|
| 1 | The trial above | The view, the growing, the cost |
| 2 | The dimension, one plot by hand, a door block that opens and closes | A place can be visited and left |
| 3 | The saved record of places and the way out; test rows for a broken door, death, logout, two players, items, mobs | Nobody and nothing gets lost |
| 4 | Places from templates, built by the generator; our chunk loader; doors sleep out of sight | No hitch when walking up |
| 5 | Mends in the suite: Heddle's cues at a crossing, its effects seen through a door, Cantrip's summons. Photon beside IP comes before all this, on its own | The systems, [one by one](2026-12-27-tiny-places-systems.md) |
| 6 | Doors in the world, as pieces for structures | They can be found |
| 7 | Dungeons from pieces (jigsaw), and a refresh | Places with content |
| 8 | Giant furniture, then giants | The "inside a cupboard" places |

Steps 1 to 4 are the system; everything after can come in any order.

## For the author to decide

1. **How does one get in?** A. The doorway grows until it is a normal door (pick). B. The player drinks something and really shrinks (waits for the other route). C. A fade and they are inside.
2. **What do tiny places hold first?** A. Ordinary builds that look tiny from outside (pick: can start at once). B. Places with giant furniture. C. Both together.
3. **How long does a place last?** A. Every door has one place that stays for good. B. Homes stay, dungeons are made anew some time after everyone has left (pick). C. New each time.
4. **The door is broken while somebody is inside?** A. The place stays, and they come out where the door stood (pick). B. The door can't be broken then. C. They are thrown out at once.
5. **Death inside?** A. As everywhere: bed or spawn, with a grave inside (pick, nothing to build). B. The player wakes outside the door. C. Depends on the dungeon.

## Not known

- Everything the trial asks. Also IP's behaviour with more than one player, which our fixes never tested.
- Whether IP's 6.0.7 jar is built from exactly the tag that was read.
- What Photon's glow and lights do when a second world is drawn in the same frame.
