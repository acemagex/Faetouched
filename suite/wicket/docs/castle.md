---
title: "Wicket: the Castle Itself and the Way In"
summary: "The castle as a place, the flight from the waking picture through the gate into the hall, the two ways at the door, and what all of it takes."
kind: spec
status: active
updated: 2027-01-02
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/flight/**
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/flight/**
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Arrival.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Outside.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Vault.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Ferry.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/room/Land.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/room/Walk.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/room/Leaf.java
depends_on:
  - suite/wicket/docs/index.md
  - suite/wicket/docs/screens.md
relates_to:
  - suite/wicket/docs/castle-file.md
  - knowledge/gameplay/lobby-castle.md
---

# The Castle Itself

The castle of [the waking picture](screens.md), as a place: a lake by night with an island, steps, trees, the castle on it, and wood and hills round the water. Behind the gate lies the hall in which the player arrives, with [the door](doorway.md) at its far end. The gate stays open, so one can walk out to the lake, where a boat lies at the foot of the steps. **The boat is the way out of the game:** whoever sits down in it drifts out onto the water, it gets dark, and after five seconds the game ends. The key for sneaking steps out again before that, and the empty boat comes back to the shore. **It is a draft for the author to change.** What the author wants of it is in [their own words](../../../knowledge/gameplay/lobby-castle.md).

**It lies in one file, not in code,** and the file can be changed in the game. There can be several, each with a name, and a setting says which one counts: [a castle's file](castle-file.md). Wicket's own uses Minecraft's blocks alone.

**It stays as it was built:** always midnight, and no weather, no creatures that come by themselves, no fire that spreads, no plants that grow. Nothing hurts the player. Whoever swims far out onto the lake sees nothing but mist, and stands in the hall again; the same happens to whoever falls off the edge of the land, or, in a castle that says how deep (`deep`), into the clouds under it. They are sent all of the land, whatever distance they chose for their worlds. **After a world only what the short way in shows is sent at first,** and the rest eight seconds later (a castle that had to start anew meanwhile sends all of it at once).

# The Way In

Long at the start of the game, short after a world (`flight` in the settings: `LONG`, `SHORT`, `NONE`).

1. The player already stands in the hall, and the waking picture lies over everything, opaque.
2. **The land comes,** and the eye goes the whole way once unseen, from the hall out to the lake, in ten looks (five after a world). Each lasts until nothing has been added for four pictures and a tenth of a second: the game and Sodium say too early that all is drawn, and the towers would then fade in where the painting has just gone (`Arrival.isDrawn`). So all of it is built, and a shader pack has drawn it, before anybody sees it. The open gate's blocks are lifted out of the land and drawn as two leaves, shut.
3. **The picture melts into the castle.** The words go first. The eye stands where the painter's would (`Backdrop.field`, `Backdrop.pitch`, for any shape of window, for Wicket's picture and for a castle's own), so the castle keeps its place and size. The painted mist stays a little longer.
4. **The gate opens and the eye flies in,** over the water, up the steps and down the hall, while its field of view widens to the player's own, and the dark border that the game draws round its picture comes in (not with a shader pack that leaves it out). As the gate comes to rest the light in its leaves goes out. They end where the real ones stand, and those are put back once the eye is past them. The flight ends in the player's eyes, and at that picture the player has control.

**Any key or button ends it at once** with a quarter of a second of dissolving; the keys F1 to F25 do what they always do. If the hall itself isn't there yet, it ends as soon as it is.

**Every wait has an end:** 15 s for the land, 10 s for the unseen way, 4 s for the last window. If the place in the game's code for the camera is missing, there is no flight, and the picture goes as soon as that is known. The log says how long each part took, and how many pictures took more than 100 ms.

**With a shader pack and without:** the picture is laid over the finished image, so it works on both. Without one the haze has the colour of the picture's horizon (`client.flight.Air`); a shader pack makes its own air. The light around the moon is the painted picture's, drawn on the finished image too, behind the towers (`client.Outside`).

**A castle that says what its sky is like** (`sky` in [castle.json](castle-file.md#castlejson)) has the night of its picture all around, above and below it. No other world is touched, and `night = false` in the settings takes it away:

- **Without a shader pack** one shader (`wicket:heaven`, `client.Vault`) paints the picture's own sheets in every direction. Toward the north they lie exactly where the picture has them, so the change from picture to castle shows no step. To the sides the strips of cloud close into a ring, overhead there are stars, and below lies a sea of clouds. What lies under the open sky gets the picture's blue light; rooms keep the colour of their lamps (`flight.Moonlight`).
- **With one** the same sky is painted over the pack's finished picture, wherever no land stands (`client.flight.Heaven`). The pack itself is told three things: how high its clouds lie, the colour of its haze, and the least light (`flight.mixin`). The door, the orbs and the moon's light are drawn after it, and a world seen in the door keeps its own sky. The dark plates behind names would be painted over, since the game leaves no distance behind for them: they are laid on once more (`Plates`). A pack that doesn't leave behind how far away everything is keeps its own sky, without a word.
- **Without a picture of its own, or if another castle stands than the one in the picture,** the game's own sky stays.
- **Whoever builds on that castle sees the same,** in the building world alone, and not with the lobby switched off. For a look at a castle with the lobby switched off, `-Dwicket.sky=true` puts in the three hooks that this takes, and no other.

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
| `client.Outside` | The light around the moon, and the mist at the end of the land and under it |
| `client.flight.Air` | How far and through which air the castle is seen |
| `client.flight.Heaven`, `client.Vault` | The castle's own sky, and the painter of it |
| `flight.Moonlight` | The blue light of its night, without the game |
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

`WayTest` holds the curve against the script's numbers, `PullTest` that a pull gathers speed and passes the door's post, `PlanTest` the reading and the distance by the game's own rule, `BuildingTest` a castle that is saved and put up again, a file that tries to write elsewhere, a broken one, and that a castle is never saved over another one, `LeafTest` a gate that is opened and told shut again. `NightTest` lays the real castle's measures over the painting's, `SceneTest` those of a castle that brings its own picture.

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
- **Wicket's own castle** in the whole pack, in a run of its own: it stood after 44 s at a first launch. Since the way waits until all land is drawn (2027-01-02), it is in view 4.4 s after a world, and the longest picture took 18 ms the long way, 9 the short one and 29 back from a world. The price: the first unseen way takes 5.8 s, so long the painting stays.
- **The crescent,** a castle with a night of its own, in the whole pack with its shader pack (2027-01-02, three runs): all land is there after 2.3 s, and the unseen way takes 4.0 s. The longest picture took 16 to 22 ms the long way and 24 to 26 ms back from a world, and it was in view again after 4.6 and 4.7 s. On a server of Wicket's own the player could walk in it 5.0 s after leaving a world. Its sky takes 0.1 ms a picture more than the shader pack's own, its server 2.48 GB.
- **Nothing fades in once its painting is gone:** 95 pieces of land still did as the words began to go, and none at second 0. That is counted by Sodium's own lists, with [a control](../../../prototypes/wicket-title/README.md#the-way-in).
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
