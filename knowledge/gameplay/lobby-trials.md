---
title: "The Lobby World: What the Trials Showed"
summary: "Three trials for the lobby: a save seen through a door, a save open beside a lobby, and the door between both alive. All work; what the mod must do, memory, gaps."
kind: reference
status: active
date: 2026-12-26
updated: 2027-01-01
relates_to:
  - knowledge/gameplay/lobby-world.md
  - knowledge/gameplay/lobby-door.md
---

# The Lobby World: What the Trials Showed

The design is on [its own page](lobby-world.md). Every trial ran with one hidden, muted client and copies of worlds. The first two used a copy of the pack, and their code is thrown away. The third used only the mods it needs; its code is in [`prototypes/lobby-door`](../../prototypes/lobby-door/README.md).

| Trial | Question | Answer |
|---|---|---|
| The doorway (2026-12-23) | Can a door show a live save, and can the player step through? | Yes |
| The second join (2026-12-26) | Can one game hold a lobby and a save open at the same time without harm to the save? | Yes, once five things are kept apart |
| The door between two living sessions (2026-12-30) | Can the lobby show the save live and hand the player over while both run? | Yes, with few mods and in the full pack |

## The Author, After Playing It

Said on 2026-12-31, after playing Wicket 0.3.1 in their own game, word for word:

> -Picking a world should not pop up the "preparing resources" main menu screen
> -When we load a world, how much data can we prepare to remove the hitch walking through the doorway
> -Saving and quitting to title is slower than I'd prefer. Are we able to minimize that server start/registry stage? How much would require ram, how much could we do cleverly?

The marks set from it: no picture over 100 ms at the step through the door, and none a few seconds later in its place; from "Save and Quit" into the castle in 5 s or less.

**Chosen the same day:** the castle sleeps during play while there is room in memory, and ends by itself when it gets short. A world seen in the door lives on for as long as the player looks. The flight into the castle is long at the start of the game and short after a world.

**Later the same day,** after playing Wicket 0.6.0 ("Everything looks great"), word for word:

> Changes: When the player exits to the main menu, I want it to zoom them back out through the door they entered, with the world view remaining loaded on the other side of the door, just like if they had loaded that world the normal way, then fading it out as it closes the world.
>
> When a world is loaded and the player is technically started on the other side, which is prior to when the player steps through, the player should still be vulnerable. If they take damage, it quickly rushes the player by force through the door and into the world.

And a third wish, the same evening:

> Another thing, when a world is loaded, I'd like the door to fade in and appear in the joined world, just visually, client and server side, and when walked through, it shrinks to a point and vanishes. The door can't be walked back through by other players on a server, but the owner of the door has say, 5 seconds to walk back through it to go back into the castle smoothly.

Then, to the plan for it:

> Actually, instead of 5 seconds, it's two blocks away from the door before it vanishes.

After walking back, the world keeps waiting behind the castle's door. While a world is saved on the way out, it stands still with a small "Saving" in it, "so long as that standing still view is what continues to show through the castle door as and after it pulls you back in".

How each is done: [The Lobby's Door](lobby-door.md).

And whether the waiting world also goes on while they look away from the door: "Yes, always", from the moment it has loaded.

After the way out was built (Wicket 0.8.0, 2027-01-01): "Exiting the world looks great". And a fourth wish:

> The period before the 3 second fade after leaving a world should act as a period where the player can freely re-enter through the doorway before the world actually unloads.

This overrules three earlier rules: "waking screen, then castle" after a world, that the one who waits in the save is safe, and that a world lives on only while the player looks.

**In the night to 2027-01-01,** after playing Wicket 0.8.0 ("Exiting the world looks great", "The world generation menu looks great"), word for word:

> Can we get a progress bar for world loading/generation? [...] The black background of the unopened door should be replaced with some cute sparkly empty portal-esque effect.
>
> The period before the 3 second fade after leaving a world should act as a period where the player can freely re-enter through the doorway before the world actually unloads.
>
> Make a lobby world variant that I can use to edit and save the lobby world in creative mode. The door should be invulnerable, but nothing else.

A new world's door stays closed until all the land in view is there ("Wait for all of it"). What the door is to show meanwhile: [its look](lobby-door.md#what-the-door-shows-before-it-opens-chosen-not-built).

## The Door Between Two Living Sessions

![Two looks through the door from the lobby; below, the last picture in the lobby and the first in the save](lobby-door-two-sessions.jpg)

The player stands in a plain stone room on a server of its own, chooses a save, sees it live in the doorway and walks through. The run of 2026-12-30, 22:23 UTC, had the computer to itself and passed all 28 checks. The judge is tried with 28 planted faults.

| Mark | Result |
|---|---|
| Both sessions run | 20 ticks a second each, for ten seconds of jumping and striking in the lobby |
| Nothing done in the lobby reaches the save | None. A planted act was stopped by the guard, and seen at the save with the guard off |
| The one who waits in the save is safe ([overruled by the author](#the-author-after-playing-it)) | Not hunted by a zombie two blocks away, not hurt, no effect ran on. Without the pause it did |
| The door shows only what lies behind it | From four places. With the near plane switched off, a wall before the door filled it |
| The crossing can't be seen | Last picture in the lobby and first in the save: 0.00% of the pixels differ (by more than 16 of 255) |
| The save is as after a normal opening | Numbers, tags, recipes, settings, `level.dat` and the player's file, after standing still and after walking through. A planted setting was found |

| Time | Beside the lobby | Alone |
|---|---|---|
| The save has joined, after the choice | 0.9 s | 1.1 to 1.2 s |
| All its land is there and drawn | 1.8 to 2.0 s | not measured |
| The change of places | 0.7 and 0.9 ms; no picture over 8 ms while walking through | |
| The lobby lets go, unseen | 0.1 s | |

Memory: 2.3 GB for the game with a heap of 3 GB, 0.7 GB for the lobby. **Times and memory are those of a game with five mods, never the pack's.** Choosing a save makes the lobby stand still twice, for 0.1 and 0.2 s; with the pack's data that grows to the 1 to 2 s below, unless it is moved off the picture's thread.

**In the full pack** (2026-12-31, 05:54 UTC, heap 6 GB, a view of 16 chunks, nothing beside it) the player went through twice, once by walking. Nothing of the lobby was in the save. The run was broken off in its part with shaders, and its judge failed the river plates that Streams Reflowing writes for whatever land was looked at.

| | Heap the game really needs | Game, in use | Lobby's server, in use |
|---|---|---|---|
| Title | 2.0 GB | 5.3 GB | 2.7 GB |
| Lobby and save both open | 3.2 GB | 8.1 GB | 4.0 GB |
| In the save, the lobby closed | 3.3 GB | 8.4 GB | ends in the real mod |
| Both open, shaders on | 4.5 GB | 8.4 GB | 4.0 GB |

- A save is ready 13 to 21 s after it was chosen. The lobby stands still once for 1.5 to 2.7 s while the save is read.
- The crossing is one standing picture of 0.9 to 1.6 s: the mods' farewell and their 11,000 messages that waited.
- **The save stood quite still until the crossing.** ModernFix (`perf.suspend_integrated_server_during_load`) stops a world of one's own until the game answers a message, and that answer waits with the others.

**What the real door must do**, each found by a run that failed or by reading:

- The save is drawn as the game draws any world, into a picture of its own, with the near plane laid into the door. The game's hiding of covered land is off for it, since the eye may lie in solid ground on the save's side.
- The guard lets the answer that ends a join through (`ServerboundFinishConfigurationPacket`), or the save waits for ever.
- The door opens when most of the land has come, nothing new comes for half a second and all is drawn. Counting the chunks the game would send fails: Immersive Portals sends another shape.
- The save's light goes on being worked out while nobody looks at the door.
- Beside this Sodium, Immersive Portals needs Faetouched Fixes, or opening a world crashes.

## The Second Join

A small server with the pack's mods stood in for the lobby, in a process of its own. The game joined it, then opened a save beside it: once with the save's player in the overworld, once in the Nether. The player stayed in the lobby and the save ran unseen. All marks were written before the runs, and three planted faults had to be caught.

| Mark | Result |
|---|---|
| Both keep ticking for a minute | Lobby and save at 20 ticks a second, both times, no hitch over 0.4 s |
| No lobby message reaches the save | None. A planted one was stopped by the guard, and seen at the save with the guard off |
| The save's tables match a normal opening | 0 differences in 148,167 lines of numbers, tags, recipes and settings. A planted setting was seen |
| The save closes while the lobby lives | Both times; the lobby ran on at 20 ticks a second. Opened normally afterwards, the save and its player are as before |
| A server starts from a player's own files | Yes: 3 s to Minecraft's question about its terms, 37 s to a running server with the mods. It uses no file of NeoForge's server, only a start class of our own |

## What the Real Lobby Must Do

Each of these broke a try, and each was mended in the trial.

1. **The lobby takes the game's numbers, never the other way round.** Joining a server gives the whole game that server's numbering of blocks and items, so the save would run with the lobby's (`RegistryManager.applySnapshot`). A list kept from an earlier start doesn't do: the game numbers some blocks anew at every start (168 to 196 of Create Deco's, over three starts). The game hands its list over as soon as it has loaded; the lobby waits for it before it loads its world, and stands 23 s later.
2. **The lobby knows every name the game has.** NeoForge stops numbering at the first name it lacks. Two of JEI's recipe kinds exist on the client alone, so the lobby registers stand-ins for them. Machine files that a player made in Multiblocked2's editor must be handed over too.
3. **The lobby has a mod list of its own.** A player's whole mods folder stops a server: McQoy and Smooth Swapping are for the client only and crash it. The trial left out the mods that Prism's records or the mod's own file mark as client-only.
4. **Some mods keep "the" world or "the" server's settings once for the whole game.** Two are known:
   - Distant Horizons has one current world. A second one ends the game (`getOrLoadLevel`). It may only hear of the world in front, and needs a handover at the door.
   - SpectreLib, inside Comforts, goes on using the lobby's settings in the save. The player's arrival then fails. The lobby's settings are put aside while the save is open. NeoForge's own server settings need the same care when the save closes.
5. **Threads in the background must not ask while the sessions change places.** Distant Horizons' request thread did, and got the save's connection for a message to the lobby. The guard stopped all five. A lock around the change ended it. Mods that read the game's fields directly, without asking a method, are not covered by that lock.

**The guard stays in the real mod.** It costs nothing and found the fifth point, which nobody had thought of. Seventeen kinds of messages wait at it until the crossing, among them FTB Quests, JourneyMap and Sophisticated Backpacks; the trial never sent them on.

## Times and Pictures

| After the choice | Beside the lobby | The same without one |
|---|---|---|
| The save's data is read | 5 to 6.5 s, with two hitches of 1 to 2 s | |
| The save has joined | 9 to 11 s | about 8 s |
| One more hitch | 2.1 s, just after joining | 2.4 s |

These are worlds opened for the second time in a session. The first one of a session takes about 20 s alone and was not timed beside the lobby.

In an empty room the lobby drew 696 pictures a second alone, 397 with the overworld save beside it and 526 with the Nether one. The save's own view was not drawn, so a door costs more than this.

## Memory

| | Memory |
|---|---|
| The game with both sessions, with a heap of 6 GB | 8.8 GB (10.9 GB reserved) |
| The lobby's server, with a heap of 2 GB | 3.2 GB |
| Together | 12.0 GB |

**With a heap of 8 GB, the pack's own setting, game, castle and world took 12.2 to 12.6 GB together at the most** (how far the free memory fell in five runs of the whole pack, 2027-01-01). On a computer with 32 GB and 13.5 GB in other programs about 5 GB stay free. With 17 GB in them Wicket opens the world the old way, with the loading screen: reckoned from these figures and the 1.5 GB that Wicket wants to stay free, not played. This lasts only from the start of the game to the crossing; the lobby's process then ends.

So the real lobby should look at the free memory before it starts its process, and go to the ordinary title when it is short. The lobby's server can hardly shrink: idle, it uses 1.0 GB of its heap, and 1.2 GB more lie outside it.

## Not Covered

- Distant Horizons with the door, if it is switched on again.
- A save lost while the player waits, and a crossing while riding.
- The first world of a session beside the lobby, and a save with real quests, stages and trains in it.
- The crossing with shaders, sound, more than a minute side by side.
- A chosen world that is a multiplayer server; a crash of either side.
- Wicket 0.12.0 in the whole pack with its saves compared (`run.js pack door`, 16.5 GB free). Its way back is played there, and the saves are compared in the small game and, in the pack, with the code before its last three changes. Owed with 0.13.0.

## The Doorway

![The doorway trial in four pictures](lobby-doorway-trial.jpg)

A plain room, drawn by a screen, opened a real save in the full pack (one hidden client, five openings). The live world shows in the door from every angle, and the step through is the same in every pixel without shaders. With them it costs a tenth of the frames, and clouds go missing at some angles. A save took about 20 s to join the first time and 5 to 8 s later. The longest freeze, 2.4 s, is the creative menu's tabs being filled.

## Sources

- The trials' own logs and digests, 2026-12-23, 2026-12-26 and 2026-12-30. NeoForge 21.1.268, Immersive Portals 6.0.7, Distant Horizons 3.5.0, Comforts 9.0.5 with SpectreLib 0.17.2, and our mods as on `main` on 2026-12-26; for the third trial Sodium 0.8.15
- Read in source or bytecode: `RegistryManager`, `RegistrySnapshot` and `ConfigurationInitialization` (NeoForge); `SpectreConfigTracker` and `SpectreConfig.getFullPath` (SpectreLib); `JustEnoughItemsClient` (JEI)
