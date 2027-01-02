---
title: "Wicket: a Castle's File, and Changing It in the Game"
summary: "Which castle counts, castles with a name of their own, building on one with /wicket castle edit and save, castle.json, and the painted picture a castle brings."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Works.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Doorkeeper.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/Sheets.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/picture/Scene.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/room/Building.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/room/Frame.java
  - suite/wicket/src/main/resources/assets/wicket/shaders/**
  - suite/wicket/src/main/resources/wicket/castle.zip
depends_on:
  - suite/wicket/docs/castle.md
relates_to:
  - suite/wicket/docs/screens.md
---

# A Castle's File

A castle is one ZIP file: chunks as the game saves them, light included, a `castle.json`, and, if somebody painted one, [a picture](#its-picture). The castle's server unpacks it into its empty world before that world is opened (`room.Building`), so no block is placed at a start. Only these files are taken out of it, by their exact names, so a file from somewhere else can't write anything elsewhere.

## Which One Counts

`which` in the settings names a castle. Empty, as shipped, it is the player's own. A name is made of `a` to `z`, `0` to `9`, `_` and `-`, and a change counts from the next start of the game.

| The setting | These are tried, one after the other |
|---|---|
| empty | `config/wicket/castle.zip`, then Wicket's own in its jar |
| `crescent` | `config/wicket/castles/crescent.zip`, then the two above |

The next one stands in for a file that is missing, can't be read, or asks for a mod that isn't here (`mods` [below](#castlejson)). The castle's own log says which one stands and why, and the game's log says why a picture is another castle's. Whether the land in it can be read is not checked.

The game and the castle's server each choose by themselves, by the mods and files they see (`leave_out`, and a file that changes while the game runs, can make them differ). If the picture is of another castle than the one that stands, nobody flies into it: the player stands in the hall at once.

## Changing It in the Game

1. `/wicket castle edit`, in any world: an ordinary creative world is made of the castle that the setting names, and opened. If there is one already, that one is opened as it was left. Each castle has a world of its own: "Wicket's Castle" in `saves/wickets_castle`, one with a name in `saves/wickets_castle_<name>`. Such a folder without a `level.dat`, which the game can't open, is kept as `...-left-1` beside it; the log says so. In the castle a world that was chosen at the door is given up first, which can take some seconds while it is read.
2. Build. **The door can't be harmed,** everything else can. Leave the place of arrival free (`arrives` [below](#castlejson)), and a way from there to the door. **Build the gate shut:** in the castle each leaf stands open, turned by half a circle about its inner edge, flat against the wall inside. Leave the room for that free, or the leaf has a hole there. Every boat in the castle leads out of the game, wherever it lies, and comes back to that place. The wall with the door gets its light from two blocks of the game's that are seen only with such a light in the hand (`light`, at x -3 and 3, y 106, z 1).
3. `/wicket castle save`, in that world: it is written into the file that the world was made of, and stands from the castle's next start on. If nobody can walk from the place of arrival to the door, one line says so, and it is saved all the same. The look at it is a generous one: it takes every closed door for open.

Both commands are there while the castle is switched on. Saved are the chunks in which something stands. To go back to Wicket's own, delete the file. To begin a building world anew, delete it in the list of worlds.

**A castle is never saved over another one:**

- **The world knows what it was made of** (`castle_name.txt` in its folder), and that alone decides where it is saved. Changing the setting meanwhile changes nothing.
- **No other castle stands in while building.** If the one that the setting names is missing, broken, or lacks a mod, `edit` makes no world and says why.
- **Without its mods it is neither opened nor saved.** The game puts air where their blocks were. Each save notes in the file which mods' blocks stand in it (`built_with.txt`), so nobody has to write that down. A castle that lacks only one of those still stands, with a hole. For a mod that is gone for good, take its name out of that file in the world's folder.
- **A world that was opened without them all the same,** from the list of worlds, isn't saved any more, even when the mod is back: `castle_opened_without.txt` in its folder says which one it was. Begin it anew, or delete that file to save it with its holes.
- **What lies there and isn't this castle is kept.** The world knows its file by a fingerprint (`castle_was.txt`). If a pack has brought a new castle under that name, or somebody has put another one there, a save first copies it to `...-left-1.zip` beside it, and says so. A world from before 0.14.0 knows none, so its first save keeps one too.
- **A pack that replaces a castle with a name replaces what a player has saved there.** Their work is still in its world: `edit` and `save` bring it back.

**What the door is there:** its frame, its opening, the sill and the wall behind it (x -2 to 2, y 100 to 105, z -2 and -1; [where it lies](doorway.md)), as they stand in Wicket's own castle, whichever one counts. `client.Doorkeeper` refuses a player's hand, pistons, explosions, and paintings or boats set into the opening. Whatever comes another way (commands, water, mods that build) it puts right within the tick, and a line over the hotbar says so. Water that moves before the door can be seen in the opening for a tick. All this holds in the building world alone, whether the castle is switched on or not: in the castle itself, water that was left standing before the door runs into the opening.

# `castle.json`

It lies in the building world's folder too, and is saved along with the blocks.

| Key | Meaning |
|---|---|
| `reach` | How many chunks the land goes from the player to each side, 23 at most |
| `arrives` | Where one comes to stand, facing the door: `[x, y, z]` of the feet. Without it, as in a castle saved before 0.10.1, at 0.5, 101, 4.5. Wicket's own has it at z 6, from where the door's whole frame is in view and the words hang over it |
| `roam` | How many blocks from the place of arrival one can go before the mist leads back. 0 or nothing: as far as the land goes |
| `deep` | The height at which the mist leads back whoever falls. It begins 30 blocks above it, so no way may lie that low, and no ground to land on above it. Without it only the end of the land leads back |
| `mods` | The mods without which it can't stand at all, by their IDs. If one is missing, another castle stands in |
| `moon` | The light around a ball of blocks: its middle (`at`), its `radius`, and `shines`, each `[half its width in blocks, colour, strength]`. Without it the ball stands there without light around it |
| `sky` | The night over it, for a castle with [a picture](#its-picture): `clouds`, the height of a shader pack's clouds (far under the land there are none to see); `colour`, that of the pack's haze before the land, and `mist`, that of the haze and of the clouds one falls into, both as six hex digits; `light`, the least light anywhere, 0 to 1. Without it the game's own sky stands there ([what is done with it](castle.md#the-way-in)) |
| `gate` | A box (`from`, `to`) and which kinds of blocks in it belong to the leaves (`of`). It looks south, and the leaves part in the middle. `rests` says what a block of it is while the gate stands open, each written with its properties: in Wicket's own castle the glowing panes become plain glass, or they would outshine the door. What they become must be no part of the gate itself |
| `long`, `short` | The two ways in |
| `keys` | `[second, x, y, z, yaw, pitch]`: where the eye is and where it looks (yaw 180 is north, a pitch below 0 is up). The last key has a second alone: the player's own eyes |
| `melts` | How many seconds the picture takes to become the castle. They end at second 0 |
| `opens` | From which second to which the gate does |
| `needs` | For so many chunks round the player this way waits. Without it, for all of the land |

The short way begins so near the gate that the castle hides all that lies beyond its `needs`. A script checks that both ways are free ([Wicket's own castle](../../../prototypes/wicket-castle/README.md), [the crescent's](../../../prototypes/wicket-island-castle/README.md)); nothing checks a way that is changed by hand.

# Its Picture

A castle may bring the picture that is shown while it is made, in `picture/`. Without one Wicket paints [its own](screens.md). If it can't be shown, Wicket's stands in, and the log says why.

| File | What |
|---|---|
| `picture.json` | How large the sheets are (`wide`, `high`), how far the painter's eye was from them in painted pixels (`focal`) and where it looked (`pitch`), where the `words` begin, the `moon`, the clouds' `dip` before the castle, the three `strips` of cloud and their speed, and the `stars` |
| `sky.png` | The sky without the moon |
| `dark.png`, `full.png`, `gold.png` | The castle asleep, by a full moon, and with all its windows lit |
| `when.png` | Red: at which part of the progress a pixel wakes. Green: 255 where water glitters, 128 where a spark breathes |
| `far.png`, `middle.png`, `near.png` | The clouds, which join at their two sides |

All files together may have 32 MB and each sheet 2,048 pixels to a side, the moon and the dip a width above 0, and no strip a speed below 0. Else the picture counts as one that can't be shown.

One shader (`wicket:picture`) lays them over each other, so the processor does nothing for it while it is busy with loading. `picture.Scene` draws the stars and the dark behind the words over it. **The picture's measures are the flight's too:** the eye begins where the painter's stood (`Scene.field`, `Scene.pitch`), so the first key of each way must be that place.

The picture stays with its castle: it goes into the building world and is saved again. It isn't painted anew for what somebody changes there.
