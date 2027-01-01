---
title: "The Lobby's Door: Out, Waiting, and Back"
summary: "How the author's three wishes for the castle's door are met: the way out of a world through it, the player who waits behind it, and the door in the joined world."
kind: proposal
status: draft
date: 2026-12-31
updated: 2026-12-31
relates_to:
  - knowledge/gameplay/lobby-world.md
  - knowledge/gameplay/lobby-trials.md
---

# The Lobby's Door: Out, Waiting, and Back

The author's own words stand [beside the trials](lobby-trials.md#the-author-after-playing-it).

## The Way Out and the One Who Waits (built, not yet played)

**The way out.** The world is saved and its server ends first, as after any world. Only its land stays in the game, standing still, and the player goes on seeing it through their own eyes. The castle wakes, the view draws back through the door into the hall, and the land behind the door fades and is let go.

- **The save is on the disk before the game joins the castle,** so nothing of the castle can reach it. Two servers never run side by side here, and mods hear farewell and greeting in the order they know.
- **From a server** it is to go the same way later: its land is in the game too. Until then a server is left as before. If that server numbers blocks in another way, or brought a resource pack, the land can't be drawn rightly any more, and the short flight comes instead.
- **What a mod draws may vanish from the land that stays.** 45 of the pack's jars listen for the farewell (searched on 2026-12-31, two closed ones left out), and some may let go then of what they draw with. To be looked at in the whole pack.
- **The short flight stays** for a castle that isn't there, for too little memory, and for a server's own page that says why the line ended.

**The one who waits** ticks, is prey, starves, burns and drowns like anybody, and is pushed and carried along. Their keys stay in the castle. Any real loss of health brings them through the door from wherever they stand in the castle, and that one blow is the only one until they are there. One that would kill them leaves half a heart, since nobody may die in a world they can't get into yet, least of all in a hardcore one. (Put to the author; the other choice is the world's own death screen.)

| Step | Seconds on the first evening with Wicket 0.6.0 |
|---|---|
| From "Save and Quit" until the save is on the disk | 0.2 to 0.5 |
| The castle is joined | 1.3 to 1.9 |
| Its land is there | 0 to 0.6 |
| Until the player can walk, with the flight of 3.3 s | 6.6 to 7.1 |
| The change of places at the door | 0.11 to 0.28 |
| The longest picture after it, while mods hear what had waited | 0.4 to 1.2 |

## The Door in the World They Enter (planned, not built)

The castle's door stands in the joined world as well, seen from its far side. It is only to look at: no block, nothing to bump into, nothing in the save.

| Who | What they see | Whether they can go through |
|---|---|---|
| The player who came through it | The castle's hall, alive | Yes, for 5 seconds of play (a setting); the game's menu stops the clock |
| Everybody else with Wicket | The door with mist in it | No, they walk through it as through air |
| A player without Wicket | Nothing, and they can still join | No |

Then it shrinks to a point and is gone, as it does behind a player who goes back. The rush by damage ends at the same door with the same 5 seconds. Nobody goes back dead.

**Where it stands:** at the feet of the one who waits, facing as they do, and it goes along if they are carried. From the step on it stays where it is.

**When others can see it:** a world that was only just opened from the castle is open to nobody else yet, so on a LAN world the door is seen by others from the step on. On a server it fades in as the player joins. Telling the others needs Wicket on that server.

### Going back is the same change of places, the other way round

Until the time is over the castle's line stays open, and its session lives behind the world's as the world's had lived behind the castle's. So the step back shows no loading picture, and no camera has to move.

What does not turn round is what other mods know. They hear of one session at a time, and a server sends them their data only once for each line:

- **The world is joined anew behind the door.** At the step back the game closes its line to the world. A world of one's own goes on running meanwhile, which needs a hook, since the game stops it when its owner's line closes. Joined again, every mod gets its data again.
- **For some seconds the door shows no land,** as after choosing the world. In the whole pack, joining and its land took 2.7 to 7.9 s. The player can walk about in the castle at once.
- **In the castle mods get the greeting, but not the data its server sent them.** What that changes is to be seen in the whole pack. If it harms, the way back is the one after "Save and Quit".
- **Two other ways are out.** If mods were told nothing, a map mod would draw the castle into the world's map. If the server greeted its player again on the same line, mods that give things at a first join could give them twice.

Going back also works while mods still hear what had waited for them, which takes 2 to 3 of the 5 seconds: what they have not heard yet is dropped, since it all comes again.

### What the open castle costs

| When | Cost |
|---|---|
| At the step | Nothing more. Today the castle's line is closed there, in about 1 ms, and that moves to the end of the 5 seconds |
| In the 5 seconds | The castle's server ticks on in its own process, its land and renderer stay in memory as before the step, and the hall is drawn only when the player turns round |
| At the end | What follows the step today: the castle's renderer is let go. Its length is to be measured, as it now falls into play |

### What it means for "Save and Quit"

**It doesn't make that way cheaper, so the way out stays as it is built.** After the 5 seconds the castle is asleep, and waking and joining it is the long part (1.3 to 1.9 s), whichever way round the two are. Joining it behind the living world would hide only the saving, 0.2 to 0.5 s. In return, two servers would run side by side again, and the save would no longer be on the disk before the castle is joined. Both ways share the camera, the fading land and the session behind the door. Only within the 5 seconds "Save and Quit" can use the castle that is still open.

### Order

1. A world of one's own: the door, the 5 seconds and the way back.
2. What others see, on a LAN world and on servers that carry Wicket.
3. The owner's way back from a server. Today the castle ends before the game joins one, so the game must learn to join it with the castle kept behind. Going back leaves that server.
