---
title: "The Lobby's Door: Out, Waiting, and Back"
summary: "How the author's wishes for the castle's door are met: the way out through it, who waits behind it, what it shows while loading, and the door in the joined world."
kind: proposal
status: draft
date: 2026-12-31
updated: 2027-01-01
relates_to:
  - knowledge/gameplay/lobby-world.md
  - knowledge/gameplay/lobby-trials.md
---

# The Lobby's Door: Out, Waiting, and Back

The author's own words stand [beside the trials](lobby-trials.md#the-author-after-playing-it).

## The Way Out and the One Who Waits (built in Wicket 0.8.0; the way out played by the author: "looks great")

**The way out.** The world is saved and its server ends first, as after any world. Only its land stays in the game, standing still, and the player goes on seeing it through their own eyes. The castle wakes, the view draws back through the door into the hall, and the land behind the door fades and is let go.

- **One and the same view** from "Save and Quit" until the land fades: the world as it stood, with a small "Saving" in it. No jump in place, light, sky or clouds when the picture gives way to the land, when the view draws back, or when they have arrived. The land stands there for about 3 s after the player can walk, and then fades in about 1 s. In the whole pack with its shaders nothing jumped (pictures of 2027-01-01).
- **The save is on the disk before the game joins the castle,** so nothing of the castle can reach it. Two servers never run side by side here, and mods hear farewell and greeting in the order they know.
- **From a server** it is to go the same way later: its land is in the game too. Until then a server is left as before. If that server numbers blocks in another way, or brought a resource pack, the land can't be drawn rightly any more, and the short flight comes instead.
- **What a mod draws may vanish from the land that stays.** 45 of the pack's jars listen for the farewell (searched on 2026-12-31, two closed ones left out), and some may let go then of what they draw with. On a moss slope in the whole pack nothing was missing; other lands haven't been looked at.
- **The short flight stays** for a castle that isn't there, for too little memory, and for a server's own page that says why the line ended.

**The one who waits** ticks, is prey, starves, burns and drowns like anybody, and is pushed and carried along. Their keys stay in the castle. Any real loss of health brings them through the door from wherever they stand in the castle, and that one blow is the only one until they are there. One that would kill them leaves half a heart, since nobody may die in a world they can't get into yet, least of all in a hardcore one. That mercy ends with their first step through the door in this loading of the world: after it a deadly blow is a death like any other, also if they have walked back into the castle. (the author, 2026-12-31)

**In the whole pack the player can walk 4.1 s after "Save and Quit",** where it took 9.6 s in the same trial before 0.8.0. The castle has them back after 1.8 s, as before; what is gone is the flight in from the lake.

| Step | Seconds on the first evening with Wicket 0.6.0 |
|---|---|
| From "Save and Quit" until the save is on the disk | 0.2 to 0.5 |
| The castle is joined | 1.3 to 1.9 |
| Its land is there | 0 to 0.6 |
| Until the player can walk, with the flight of 3.3 s | 6.6 to 7.1 |
| The change of places at the door | 0.11 to 0.28 |
| The longest picture after it, while mods hear what had waited | 0.4 to 1.2 |

## What the Door Shows Before It Opens (chosen, not built)

The author's choice from a moving drawing (2027-01-01), all in Minecraft's own pixels, 16 to a block, with few colours:

| When | In the door | On its frame |
|---|---|---|
| No world chosen | Night blue and violet, with small white and gold stars that twinkle and rise slowly. Never black | Its winding pattern as dark grooves in the stone |
| A world loads | The same night turns into a whirl that draws the stars in, ever faster: arms of light, rings, comets, and a golden heart that grows | Gold flows up the grooves from both feet and meets at the middle of the top when the world is there, with sparks at its tip |
| It is there | The gold goes on turning until it fills the door. Then its middle opens in the same whirl, ever faster, and the world is behind it | It gleams |

Under the world's name over the door stands a slim bar with the percentage. In their words: "the gold swirl to continue swirling while filling up the frame completely, while the center of the starburst, in a similar organic swirling pattern, quickly accelerates while expanding, revealing the world behind."

## The Door in the World They Enter (being built)

The castle's door stands in the joined world as well, seen from its far side. It is only to look at: no block, nothing to bump into, nothing in the save.

| Who | What they see | Whether they can go through |
|---|---|---|
| The player who came through it | The castle's hall, alive | Yes, as long as the door stands |
| Everybody else with Wicket | The door with mist in it | No, they walk through it as through air |
| A player without Wicket | Nothing, and they can still join | No |

**How long it stands:** until its owner is more than two blocks away from it (a setting), measured from the nearest point of its opening. Then it shrinks to a point and is gone for good, whether they walked, fell or were carried off. Their death ends it at once, also when they would come back to life within the two blocks, and with the death screen open nobody walks back. There is no clock. The rush by damage ends at the same door with the same rule.

**Where it stands:** at the feet of the one who waits, facing as they do, and it goes along if they are carried. From the step on it stays where it is. The step itself must leave the player within the two blocks, also after a rush or a push.

**When others can see it:** a world that was only just opened from the castle is open to nobody else yet, so on a LAN world the door is seen by others from the step on. On a server it fades in as the player joins. Telling the others needs Wicket on that server.

### Going back: both lines stay open

While the door stands the castle's line is open, and its session lives behind the world's as the world's had lived behind the castle's. The step back is the same change of places, the other way round. Nothing is joined again, so **the living land is in the castle's door in the very next picture**, and the world goes on waiting there with the player's body in it. That needs no still land, no further renderer and no more memory than before the step.

**What mods are told** is what the game tells them when a player changes the dimension: the player is now in another land. No farewell to the world, since its server sends each mod its data only once for each line, and they need it again at the next step. This has to hold:

- **The castle's server says nothing to mods after that.** Some of them keep one set of data for "the" player, and the castle's would take the place of the world's.
- **No map mod draws the castle into the world's map.** The castle's land is called `minecraft:overworld` too, and the pack has JourneyMap. The trial compares the map's files before and after. If they differ, the castle's land gets a name of its own in the game.
- **If it can't be made to hold,** the world is joined anew behind the door. That takes 2.7 to 7.9 s in the whole pack, with the left land shown from a second renderer meanwhile, and their body is out of the world for that time.

**Whoever goes back is no safer for it.** Their body stays and can be hurt, and a blow rushes them through again. The half heart that a deadly blow leaves is theirs only until they have stepped through once in this loading of the world. After that it is a death like any other: the castle's door shows the land straight and without the red, and the player is led to that world's own death screen.

### What the open castle costs

| When | Cost |
|---|---|
| At the step | Nothing more. Today the castle's line is closed there, in about 1 ms, and that moves to when the door goes |
| While the door stands | Its land and renderer stay in memory as before the step. Its server ticks on in its own process, since a line that isn't answered breaks off; with one guest in one hall that is little, and it is to be measured. The hall is drawn only when the player looks at it |
| When it goes | What follows the step today: the castle's renderer is let go. Its length is to be measured, as it may now fall into play |

If memory gets short the castle is let go and the door shrinks, by the same mark that closes a world beside the castle today.

### What it means for "Save and Quit"

**It doesn't make that way cheaper.** Once the door is gone the castle is asleep, and waking and joining it is the long part (1.3 to 1.9 s), whichever way round the two are. Joining it behind the living world would hide only the saving, 0.2 to 0.5 s, and the save would no longer be on the disk before the castle is joined. Only while the door still stands can "Save and Quit" use the castle that is open.

## Back in Before It Fades (being built)

**Until its land begins to fade, the world that was left is still open, and a step through the castle's door leads back into it.** Nothing is loaded again, and it goes on from where it stood. (the author's wish, 2027-01-01)

- **Saved at once, closed later.** "Save and Quit" writes the whole save to the disk as today. Then the server stands still, as with the game's menu open, with the player in it and both lines open. It ends when the land begins to fade, and no step counts from then on. So a game that is killed in between has lost nothing.
- **Nobody is hurt meanwhile:** the world has no ticks.
- **What one sees stays as it is:** the same still picture in the door, for 3 s after the player can walk.
- **It doesn't fade before the eyes of somebody who is on their way in:** whoever has walked since they arrived and is within two blocks of the door holds it open. Whoever only stands where they were put doesn't, or it might never close by itself.
- **Another world chosen, the game quit, the castle dead, too little memory:** each closes it first, as a world that waits behind the door today.
- **With too little memory for both** it goes as in 0.8.0: closed first, and only its land stands there.

It needs what the way back from the world's own door needs (both lines open, and mods told of a change of land and of no farewell), so the two are built together. Its cost: the castle is joined while the world's server is still there.

### Order

1. A world of one's own: the door, the two blocks, the way back, and the step back in after "Save and Quit".
2. What others see, on a LAN world and on servers that carry Wicket.
3. The owner's way back from a server. Today the castle ends before the game joins one, so the game must learn to join it with the castle kept behind. Going back leaves that server.
