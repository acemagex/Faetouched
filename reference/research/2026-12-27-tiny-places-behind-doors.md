# Tiny places behind doors: the dimension route (2026-12-27)

**Shelved by the author on 2026-12-28.** True shrinking is chosen instead: [Truly tiny](2026-12-27-truly-tiny/README.md). Their words: "Since both seem viable, we are committing to just truly tiny fairy scale. The tiny places behind doors dimension solution is no longer a necessary concession, and can be shelved."

Nothing on this page is planned. The study is kept in case the route is wanted again, and so is the code of its first trial, compiled but never run, on the branch [`feat/tiny-door-trial`](https://github.com/acemagex/Faetouched/tree/feat/tiny-door-trial/prototypes/tiny-door), which is not merged.

The author's wish of 2026-12-27: "Alice in Wonderland esque dungeons, tiny versions of blocks at our already implemented 1/16 scale, scaled down NPC's and enemies, and all the systems scaling with the player size, like spells and such." This is one of the two routes that were studied. Here the tiny place is a real, full-size place in a dimension of its own, and a portal in a mouse hole or fairy door makes it look 1/16 as large. The other route, a player who really is 1/16 as large in the normal world, is a separate study: [Truly tiny](2026-12-27-truly-tiny/README.md).

Nothing was run for these pages. **Read** means read in code, **page** on a web page or in an issue, **reasoned** worked out from what was read, **unknown** open. "IP" is Immersive Portals 6.0.7, read in its source at tag `v6.0.7` (paths under `qouteall/imm_ptl/core/`). The game was read as NeoForge 21.1.265; the pack runs 21.1.268.

The other two pages: [the dimension, the rooms, giants and drawing](2026-12-27-tiny-places-rooms.md), and [every system of the pack, and other mods](2026-12-27-tiny-places-systems.md).

## In short

1. **It can be done**, with Immersive Portals as installed and one new suite mod of moderate size for doors and places. No part needs a new engine. Nobody has shown it running with our mods: our fixes' own page lists scaled portals as not checked. **One fault to mend first, in the whole pack:** by the code, Photon's effects are not drawn at all while Immersive Portals is installed ([below](2026-12-27-tiny-places-systems.md#photon-is-dark-beside-immersive-portals)).
2. **Its great strength:** inside, everything is ordinary. A normal dungeon of normal blocks, with normal enemies, NPCs and spells, looks tiny through the door. So the pack's systems need no scaling, and the author can build with what is there today. Giant furniture is only needed for places that should feel like the inside of a real cupboard.
3. **What it can't do alone:** make the player tiny in the normal world. That is the other study's part, and the author chose it.
4. **The design as it stood when shelved:** a scale-16 portal in the hole. The player eats or drinks something, is 1/16 as large, walks through, and stands inside at normal size, because the portal makes them 16 times as large. A player of normal size can only look: going through like that goes wrong in three ways ([below](#why-nobody-of-normal-size-should-walk-through)).
5. **One dimension for all places**, a plot for each door, far apart, built from saved templates by the dimension's own generator. A place nobody is near costs nothing but disk.

**The three largest risks**

| Risk | Why | What settles it |
|---|---|---|
| The view through the hole: missing pieces, or a frame time that jumps | Each visible door draws a whole second world ([measured](../../fixes/docs/immersive-portals.md) at scale 1: 0.7 to 0.9 ms more without shaders, 0.5 to 2.6 ms with them). At scale 16 IP loads too little of the room, creatures and chests vanish sooner than blocks ([why](2026-12-27-tiny-places-rooms.md#what-can-be-seen-and-from-how-far)), and MiniScaled's users report rooms that vanish a few blocks away (page) | The first trial, [below](#the-first-trial) |
| A body of 1/16 in the normal world, before the door and after it | Speed, step, jump and camera don't follow the size by themselves; standing at a wall, one sees through it ([the other study](2026-12-27-truly-tiny/1-moving-and-seeing.md), read) | The same trial |
| Things in between: a mob, item or spell half through, a door broken with someone inside | Most bug reports of such mods are about this (page) | Rows of a test, step 3 of the build order |

**What the author answered,** and what stayed open: [below](#what-the-author-answered).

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
| `true`, IP's default (read) | 16 times as large: the room still looks tiny | Normal size | A player who really shrinks |
| `false` | Normal size: the room looks full size | Still 1/16 | A doorway that grows |

IP itself uses `false` for its scaled view into the End (read: `EndPortalEntity`). **The two routes can share one door:** somebody who is truly 1/16 walks through a `true` door at 16 and comes out at exactly 1.

### Why nobody of normal size should walk through

1. **It can't be reached.** A crossing counts when the *eyes* pass through the portal's rectangle (read: `ClientTeleportationManager`, `ServerTeleportationManager`). Standing eyes are 1.62 blocks up, crawling ones 0.4. A hole of 5 sixteenths ends at 0.31.
2. **The landing is wrong.** The eyes are carried over at 16 times their height above the floor. Whoever crawls through a larger hole arrives with their eyes 6.4 blocks up, and falls.
3. **The speed is wrong.** IP multiplies speed by the portal's scale, also with `teleportChangesScale` off (read: `transformVelocityRelativeToPortal`, `transformLocalVec`). A walk becomes 16 times as fast on the way in and 1/16 on the way out. An arrow would arrive 16 times as fast, and an arrow's damage grows with its speed.

**At 1/16 all three should be gone** (reasoned; the trial was to check it). The eyes are at 0.10, inside the hole; 16 times that is 1.62, the right height. A pace of 1/16 becomes a normal one. But a tiny player with today's full-size speed would come in at about 3.5 blocks a tick: IP only holds back what was faster than 15 *before* the crossing (read). So the pace must follow the size.

### Four ways in

| Way | How | For | Against |
|---|---|---|---|
| A. The doorway grows | The hole grows from 4 x 5 sixteenths to 1.6 x 2 blocks, its foot on the floor, while the opening inside narrows from 4 x 5 to 1.6 x 2 blocks. The scale falls from 16 to 1. Then it can be walked through | No cut, no loading screen, no change to the player. Crossing is the ordinary, tested kind, so mounts, mobs, items and arrows come along at the right speed | Needs about 2 x 2 free blocks before the wall. Those near see a large doorway for a moment |
| B. Really shrinking (the design when shelved) | Food or a potion makes the player 1/16; they walk through a `true` door and are normal again | The truest Alice moment, and one door serves both routes | Needs the first step of the other study: speed, step, jump and camera at 1/16 |
| C. A cut | Use the door, the screen fades, the player is inside. IP's `PortalAPI.teleportEntity` needs no loading screen | The least work, and works everywhere | No wonder in it |
| D. A key or potion | Only a condition for A or C, not a way of its own | Content for the author | |

**How A works** (read, not run): a portal can carry animations for this side and for the far side, which run on server and client together. The scale is the far side's width divided by this side's (`UnilateralPortalState.combine`), and the portal back follows by itself (`rectifyClusterPortals`). Both sides must keep the same proportions, which 4 x 5 and 1.6 x 2 do. While a portal overlaps a body, blocks wholly behind the portal don't stop that body (`PortalCollisionHandler`).

For whoever builds it (read): the portal grows from its middle, so its place must move with its size or its foot leaves the floor. Nothing of the door's frame may stand out in front of it. `interactable` isn't copied to the portal back and must be set on both. IP's own smoothing of 10 ticks (`defaultAnimation`) must be off. If the room isn't loaded, the player is pushed back.

**In every way in** the portal has `interactable` off. By default IP lets players use and break blocks through a portal, with their reach multiplied by its scale (read: `block_manipulation/`), so a player outside could otherwise empty the room's chests.

## 2. Crossing back, and what else crosses

IP's behaviour below is read; the last column is what the new mod must add. With way B the portal is always at scale 16, so whatever crosses besides the player is multiplied: creatures change size, **items and arrows don't, but their speed does**.

| What | What IP does | What we add |
|---|---|---|
| Place and speed | Kept. A body stuck in blocks is lifted out | Nothing |
| Falls | Nothing special | Floors in the room; a net below that puts back whoever falls |
| Mounts | A player's mount is made anew on the other side and mounted again, and grows with them (read) | A tiny rider needs a tiny mount: refused at first |
| Mobs | Made anew there with the same ID. Those hunting the player follow through the portal for a while | Nothing for common mobs |
| Instinct's creatures, Leshy's hounds | They don't look for a way through portals, and one that crosses forgets its home and land ([systems](2026-12-27-tiny-places-systems.md)) | Left outside at first. Later a "follow through the door" order |
| Tame animals | The game moves a pet only to an owner in the same dimension | Take along those near the door and not sitting |
| Dropped items | Cross like mobs | Nothing |
| Arrows, thrown things | Fly through at any time, 16 times as fast inside. IP has parts of its arrow code switched off with "TODO check" (read) | A test row; probably held back at the hole |
| The door is broken, or its chunk is gone | The portal vanishes | The place stays. A way out always exists: to where the door stood, or the nearest free spot |
| Death inside | Ordinary respawn at the bed or world spawn. GraveStone puts the grave where the player died, or the next free block above (read) | Open, see [below](#what-the-author-answered). A bed inside must not become a respawn point: refuse that by an event. The setting `bed_works: false` is a trap, since a click on a bed then explodes (read: `BedBlock`) |
| Logging out inside | The game saves dimension and place | On joining, check that the place still exists |
| Several players | Each goes through by themselves | Nothing at the door |

**The way out belongs to the player, not to the door.** Compact Machines and Worlds in Glass both keep, with each player, a stack of the places they entered from, so that a lost door, a `/home` or a restart can't lock them in ([other mods](2026-12-27-tiny-places-systems.md#other-mods)).

Our fix `immersive_portals_crossing_events` tells the suite about each crossing. It doesn't when another mod moves a player through IP's own call ([its limits](../../fixes/docs/immersive-portals.md)), so way C must send that event itself.

## The first trial

It was to prove or break the door before any mod is written. **It was written and compiled on 2026-12-28 and never run.** The kit is on the branch [`feat/tiny-door-trial`](https://github.com/acemagex/Faetouched/tree/feat/tiny-door-trial/prototypes/tiny-door), in `prototypes/tiny-door/`: a small hidden client with IP, Sodium, Iris and a test mod, no server and nothing of the author's game. One start of 8 to 9 minutes with the PC to itself. Its picture of a wall seen from close by and its body that follows its size are of use to true shrinking too.

1. A room of 5 x 5 chunks and 64 high in the End, a colour for each row of chunks, with mobs and chests; a hole of 4 x 5 sixteenths in a wall of the overworld. Pictures from 12 to 1 blocks at normal size and from 2 to 0.15 tiny, first with IP's own loading, then with a chunk loader of ours ([why](2026-12-27-tiny-places-rooms.md#what-loads-and-when)).
2. A player of 1/16 walks in and out, five times each way. Place, eyes, size and speed are written down each tick, on both sides.
3. The same at today's full-size speed.
4. The size taken off inside, and what undoes it.
5. Standing at the wall beside the hole, with and without shaders, with and without a mend for the camera.
6. An item, an arrow and a pig, in and out.
7. Frame times with 0, 1, 3 and 5 doors in sight, with and without shaders.

**It passes if** the whole room is there from every distance with our loader; everybody arrives at the right size, on the floor and no faster than they walked; the camera's mend leaves no wall to see through; and one door costs no more than a portal at scale 1 did (up to 0.9 ms without shaders, 2.6 ms with). How items and arrows fare, and from how far mobs and chests are seen, is written down, not judged.

**If walking through fails,** the doorway that grows still leads in, with the same rooms behind it.

## Together with the other route

- **One door for both:** the `true` door above. So the door could be added to true shrinking later.
- **A trap there** (read: `ScaleUtils`): IP notes its own factor of 16 on the player. If a shrinking potion ends inside the room, that factor is left over and the player stands there as a giant. The effect must last until they are out, or both must be undone together.
- **What goes with being tiny must follow the size** (the other study's point): the door changes only the body's size. A potion that sets a fixed slow walk, low step and small jump would leave a player of normal size inside the room still slow. Those must be worked out anew from the size each time it changes, the camera's mend too.
- **One build for both:** a room saved for this dimension, shrunk 16 to 1, is a miniature of itself for the normal world, for instance a model of the dungeon at its entrance.
- **A tiny player before the hole** needs that study's mend for seeing through walls close by.

## Build order, if it is picked up again

| Step | What | Proves |
|---|---|---|
| 1 | The trial above | The view, walking through, the cost |
| 2 | A body that works at 1/16, step 1 of [the other study](2026-12-27-truly-tiny/7-table-and-build-order.md): pace, step, jump, camera, room to grow, what shrinks and what ends it | Being tiny anywhere |
| 2b | The dimension, one plot by hand, a hole block | A place can be visited and left |
| 3 | The saved record of places and the way out; test rows for a broken door, death, logout, two players, items, mobs | Nobody and nothing gets lost |
| 4 | Places from templates, built by the generator; our chunk loader; doors sleep out of sight | No hitch when walking up |
| 5 | Mends in the suite: Heddle's cues at a crossing, its effects seen through a door, Cantrip's summons. Photon beside IP comes before all this, on its own | The systems, [one by one](2026-12-27-tiny-places-systems.md) |
| 6 | Doors in the world, as pieces for structures | They can be found |
| 7 | Dungeons from pieces (jigsaw), and a refresh | Places with content |
| 8 | Giant furniture, then giants | The "inside a cupboard" places |

Steps 1 to 4 are the system; everything after can come in any order.

## What the author answered

By menu on 2026-12-28, before the route was shelved the same day:

1. **How does one get in?** "You really shrink": they drink or eat something, become 11 cm tall and walk through the hole. (The pick had been a doorway that grows.)
2. **What do tiny places hold first?** "Ordinary builds": normal builds that look tiny from outside.
- **Next step:** "Build the door test".
- **Where can one be tiny** (the other study's question)? "Anywhere from the start", not only in places made for it. It belongs to true shrinking.

**Never answered,** to ask if the route is picked up again:

3. **How long does a place last?** A. Every door has one place that stays for good. B. Homes stay, dungeons are made anew some time after everyone has left (pick). C. New each time.
4. **The door is broken while somebody is inside?** A. The place stays, and they come out where the door stood (pick). B. The door can't be broken then. C. They are thrown out at once.
5. **Death inside?** A. As everywhere: bed or spawn, with a grave inside (pick, nothing to build). B. The player wakes outside the door. C. Depends on the dungeon.

## Not known

- Everything the trial asks. Also IP's behaviour with more than one player, which our fixes never tested.
- Whether IP's 6.0.7 jar is built from exactly the tag that was read.
- What Photon's glow and lights do when a second world is drawn in the same frame.
