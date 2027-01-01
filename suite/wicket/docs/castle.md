---
title: "Wicket: the Castle Itself and the Way In"
summary: "The castle as a file of ready-made land, how to change it in the game, castle.json, and the flight from the waking picture through the gate into the hall."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/flight/**
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/flight/**
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Arrival.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Outside.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Ferry.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Works.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Doorkeeper.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/room/Building.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/room/Frame.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/room/Land.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/room/Walk.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/room/Leaf.java
  - suite/wicket/src/main/resources/wicket/castle.zip
depends_on:
  - suite/wicket/docs/index.md
  - suite/wicket/docs/screens.md
relates_to:
  - knowledge/gameplay/lobby-castle.md
---

# The Castle Itself

The castle of [the waking picture](screens.md), as a place: a lake by night with an island, steps, trees, the castle on it, and wood and hills round the water. Behind the gate lies the hall in which the player arrives, with [the door](doorway.md) at its far end. The gate stays open, so one can walk out to the lake, where a boat lies at the foot of the steps. **The boat is the way out of the game:** whoever sits down in it drifts out onto the water, it gets dark, and after five seconds the game ends. The key for sneaking steps out again before that, and the empty boat comes back to the shore. **It is a draft for the author to change.** What the author wants of it is in [their own words](../../../knowledge/gameplay/lobby-castle.md).

**It lies in one file, not in code.** `castle.zip` holds chunks as the game saves them, light included, and `castle.json`. The castle's server unpacks it into its empty world before that world is opened (`room.Building`), so no block is placed at a start. Wicket's own uses Minecraft's blocks alone.

| Which file counts | |
|---|---|
| `config/wicket/castle.zip` | The player's, or the pack's. It wins. Whether its land itself can be read is not checked |
| `wicket/castle.zip` in Wicket's jar | Without one, or if that one is broken; the log then says what is wrong |

Only `castle.json` and files of the world's land are taken out of it, so a file from somewhere else can't write anything elsewhere.

**It stays as it was built:** always midnight, and no weather, no creatures that come by themselves, no fire that spreads, no plants that grow. Nothing hurts the player. Whoever swims far out onto the lake sees nothing but mist, and stands in the hall again; the same happens to whoever falls off the edge of the land. They are sent all of the land, whatever distance they chose for their worlds. **After a world only what the short way in shows is sent at first,** and the rest eight seconds later (a castle that had to start anew meanwhile sends all of it at once).

## Changing It in the Game

1. `/wicket castle edit`, in any world: an ordinary creative world, "Wicket's Castle", is made of the castle and opened. If there is one already, that one is opened as it was left. A folder `saves/wickets_castle` without a `level.dat`, which the game can't open, is kept as `wickets_castle-left-1` beside it; the log says so. In the castle a world that was chosen at the door is given up first, which can take some seconds while it is read.
2. Build. **The door can't be harmed,** everything else can. Leave the place of arrival free (`arrives` [below](#castlejson)), and a way from there to the door. **Build the gate shut:** in the castle each leaf stands open, turned by half a circle about its inner edge, flat against the wall inside. Leave the room for that free, or the leaf has a hole there. Every boat in the castle leads out of the game, wherever it lies, and comes back to that place. The wall with the door gets its light from two blocks of the game's that are seen only with such a light in the hand (`light`, at x -3 and 3, y 106, z 1).
3. `/wicket castle save`, in that world: it is written into `config/wicket/castle.zip`, and stands from the castle's next start on. If nobody can walk from the place of arrival to the door, one line says so, and it is saved all the same. The look at it is a generous one: it takes every closed door for open.

Both commands are there while the castle is switched on. Saved are the chunks in which something stands. To go back to Wicket's own, delete the file. To begin the building world anew, delete it in the list of worlds.

**What the door is there:** its frame, its opening, the sill and the wall behind it (x -2 to 2, y 100 to 105, z -2 and -1; [where it lies](doorway.md)), as they stand in Wicket's own castle, whatever `castle.zip` counts. `client.Doorkeeper` refuses a player's hand, pistons, explosions, and paintings or boats set into the opening. Whatever comes another way (commands, water, mods that build) it puts right within the tick, and a line over the hotbar says so. Water that moves before the door can be seen in the opening for a tick. All this holds in the building world alone, whether the castle is switched on or not: in the castle itself, water that was left standing before the door runs into the opening.

## `castle.json`

It lies in the building world's folder too, and is saved along with the blocks.

| Key | Meaning |
|---|---|
| `reach` | How many chunks the land goes from the player to each side, 23 at most |
| `arrives` | Where one comes to stand, facing the door: `[x, y, z]` of the feet. Without it, as in a castle saved before 0.10.1, at 0.5, 101, 4.5. Wicket's own has it at z 6, from where the door's whole frame is in view and the words hang over it |
| `roam` | How many blocks from the place of arrival one can go before the mist leads back. 0 or nothing: as far as the land goes |
| `moon` | The light around a ball of blocks: its middle (`at`), its `radius`, and `shines`, each `[half its width in blocks, colour, strength]`. Without it the ball stands there without light around it |
| `gate` | A box (`from`, `to`) and which kinds of blocks in it belong to the leaves (`of`). It looks south, and the leaves part in the middle. `rests` says what a block of it is while the gate stands open, each written with its properties: in Wicket's own castle the glowing panes become plain glass, or they would outshine the door. What they become must be no part of the gate itself |
| `long`, `short` | The two ways in |
| `keys` | `[second, x, y, z, yaw, pitch]`: where the eye is and where it looks (yaw 180 is north, a pitch below 0 is up). The last key has a second alone: the player's own eyes |
| `melts` | How many seconds the picture takes to become the castle. They end at second 0 |
| `opens` | From which second to which the gate does |
| `needs` | For so many chunks round the player this way waits. Without it, for all of the land |

The short way begins so near the gate that the castle hides all that lies beyond its `needs`. A script checks that both ways are free ([the generator](../../../prototypes/wicket-castle/README.md)); nothing checks a way that is changed by hand.

# The Way In

Long at the start of the game, short after a world (`flight` in the settings: `LONG`, `SHORT`, `NONE`).

1. The player already stands in the hall, and the waking picture lies over everything, opaque.
2. **The land comes,** and the eye goes the whole way once unseen, from the hall out to the lake, in ten looks. So all of it is built, and a shader pack has drawn it, before anybody sees it. The open gate's blocks are lifted out of the land and drawn as two leaves, shut.
3. **The picture melts into the castle.** The words go first. The eye stands where the painter's would (`Night.field`, `Night.pitch`, for any shape of window), so the castle keeps its place and size. The painted mist stays a little longer.
4. **The gate opens and the eye flies in,** over the water, up the steps and down the hall, while its field of view widens to the player's own, and the dark border that the game draws round its picture comes in (not with a shader pack that leaves it out). As the gate comes to rest the light in its leaves goes out. They end where the real ones stand, and those are put back once the eye is past them. The flight ends in the player's eyes, and at that picture the player has control.

**Any key or button ends it at once** with a quarter of a second of dissolving; the keys F1 to F25 do what they always do. If the hall itself isn't there yet, it ends as soon as it is.

**Every wait has an end:** 15 s for the land, 10 s for the unseen way, 4 s for the last window. If the place in the game's code for the camera is missing, there is no flight, and the picture goes as soon as that is known. The log says how long each part took, and how many pictures took more than 100 ms.

**With a shader pack and without:** the picture is laid over the finished image, so it works on both. Without one the haze has the colour of the picture's horizon (`client.flight.Air`); a shader pack makes its own air. The light around the moon is the painted picture's, drawn on the finished image too, behind the towers (`client.Outside`).

**The land is drawn 25 chunks far while the player is in the castle,** whatever they chose, since that is how far it is from the picture's eye to the last hill. Land farther off, in a castle of somebody's own, isn't seen from there. A world, also one that is seen in the door, keeps the player's distance.

| Class | What |
|---|---|
| `flight.Way`, `flight.Plan` | The curve and `castle.json`, without the game |
| `client.Arrival` | The moment itself, from the opaque picture to the player's eyes |
| `client.flight.View` | Where the camera stands meanwhile |
| `flight.Pull` | The curve of somebody who is pulled, without the game |
| `client.flight.Passage` | The two ways at the door |
| `client.Ferry` | The boat that ends the game |
| `room.Mooring` | An empty boat comes back to where it lay |
| `room.Leaf` | A leaf of the gate, shut and open: the castle's server opens it, the game draws it shut |
| `client.flight.Leaves` | The gate while it moves |
| `client.Outside` | The light around the moon, and the mist on the lake |
| `client.flight.Air` | How far and through which air the castle is seen |
| `client.Works` | The two commands |
| `client.Doorkeeper`, `room.Frame` | The door that stays whole while somebody builds |
| `room.Land` | The blocks of a castle's file, read without a world |
| `room.Walk` | Whether one gets from the place of arrival to the door |

# The Two Ways at the Door

`client.flight.Passage` moves the eye between the hall and the doorway. It is called for [the rush and the way out](door.md#who-waits-lives-there).

- **Pulled in** (`in`): from wherever the player is in the castle to the door in 0.25 to 0.4 s, by distance and turn. The eye gathers speed all the way, looks at the door while it is still slow, and comes in from the front. If walls are in the way, the last picture dissolves within 0.15 s into the hall, up to 14 blocks before the door, and the pull goes on from there. An open page closes, and whoever sits in the boat is out of it. At the end the player stands in the door, and its usual step takes them through.
- **Drawn back out** (`out`): the hall is built and drawn unseen for about half a second, while something else covers the picture. Then the eye goes from where the camera was in the world to the player's own eyes, in 1.5 s. It begins with the field of view that the world was last seen with (whoever flies, runs or swims sees more or less than somebody in the hall) and gives it back along the way, so the land in the door goes on as it was seen. The game's dark border, which that last sight doesn't have, comes in along the way. A camera that stood before the player's face would be in the wall, so that way begins in the door. Any key ends it.
- **On both** the keys and the mouse do nothing else. If the castle goes meanwhile, the camera is the player's again.

# Tests

`WayTest` holds the curve against the script's numbers, `PullTest` that a pull gathers speed and passes the door's post, `PlanTest` the reading and the distance by the game's own rule, `BuildingTest` a castle that is saved and put up again, a file that tries to write elsewhere, and a broken one, `LeafTest` a gate that is opened and told shut again. `NightTest` lays the real castle's measures over the painting's.

[The trial](../../../prototypes/wicket-title/README.md#the-way-in) flies both ways in a test game: no black picture, no cut, no picture over 100 ms, no land missing as the painting goes, and the player in control in the hall. It walks out to the boat and into the mist, and builds on the castle with both commands.

# What It Takes

Three flights, 2026-12-31, on one computer, in a window of 1280 by 720. The castle's server was the trial's, set up like Wicket's own:

| | Few mods | Few mods, a shader pack | The whole pack, its shader pack |
|---|---|---|---|
| All of the land is there, after the player stands in the hall | 1.9 s | 1.6 s | 1.3 s |
| The way once unseen | 1.8 s | 1.3 s | 1.4 s |
| The longest picture: long way, short way, back from a world | 19, 19, 18 ms | 19, 18, 19 ms | 40, 8, 25 ms |
| The castle is in view again after a world (the goal is 5 s) | 4.4 s | 4.2 s | 5.0 s |
| The castle's memory in use: awake, asleep | 0.62, 0.01 GB | 0.61, 0.01 GB | 2.48, 0.03 GB |

- **Control:** 10.0 s after the painting is gone the long way, 2.2 s the short way.
- **Graphics memory:** the land drawn from the castle takes 149 MB.
- **Wicket's own castle** in the whole pack, in a run of its own: it stood after 44 s at a first launch, and was in view 5.0 s after a world.
- **Land of another mod round the castle makes its own late.** With the switches on that Wicket turns off in [the castle's folder](index.md#its-folder), 147 of 676 chunks were missing after 15 s.

**The two ways at the door,** the same day, in the same window:

| | Few mods | Few mods, a shader pack | The whole pack, its shader pack |
|---|---|---|---|
| The pull, from 18 blocks away to the door | 0.38 s | 0.38 s | 0.38 s |
| From the door until the world's first picture | 0.01 s | 0.01 s | 0.8 s |
| The way back: its first picture against the last sight of the world, of 255 | 0.4 | 2.4 | 2.4 |
| The largest step between two pictures on it | 4.9 | 3.6 | 3.7 |

All three held with the player at the gate, beside the hall with the menu open, and in the boat.

# Known and Left

- **In the whole pack the picture stands still at the end of the pull,** for about 0.8 s. That is [the step into a world itself](door.md#what-was-tried), which every player takes so: mods say goodbye to the castle and begin the world. Whoever flies there most likely sees their wider view come all at once after it; the numbers say so, no picture of it was taken yet.

- **Without a shader pack** the sky is darker than the painting, and the game's blocky clouds stand in it.
- **What the player's options and mods show, shows here too:** subtitles, or northern lights over the castle.

# Not Tried Yet

- A window of another shape than 16 by 9; only `NightTest` covers it. Another shader pack than the modpack's.
- A castle of somebody's own with a gate, ways or a reach of its own.
