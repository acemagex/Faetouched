---
title: "The Lobby World: What the Trials Showed"
summary: "Two throwaway trials for the lobby: a save seen through a door, and a save open beside a lobby. Both work; what the real mod must do, memory and gaps."
kind: reference
status: active
date: 2026-12-26
updated: 2026-12-26
relates_to:
  - knowledge/gameplay/lobby-world.md
---

# The Lobby World: What the Trials Showed

The design is on [its own page](lobby-world.md). Both trials ran in a copy of the pack, with one hidden, muted client and copies of worlds. Their code is thrown away; this page keeps what they taught.

| Trial | Question | Answer |
|---|---|---|
| The doorway (2026-12-23) | Can a door show a live save, and can the player step through? | Yes |
| The second join (2026-12-26) | Can one game hold a lobby and a save open at the same time without harm to the save? | Yes, once five things are kept apart |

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

**On the author's computer (31 GB) it is workable with a heap of 6 GB, and tight with more.** Other programs held 13.5 GB during the trial, and 5.5 GB stayed free. Each further GB of heap can take one GB of that, so with the author's setting of 12 GB nothing would be left (reckoned, not run). Windows had promised 38.0 of its 41.0 GB at the highest point. This lasts only from the start of the game to the crossing; the lobby's process then ends.

So the real lobby should look at the free memory before it starts its process, and go to the ordinary title when it is short. The lobby's server can hardly shrink: idle, it uses 1.0 GB of its heap, and 1.2 GB more lie outside it.

## Not Covered

- The door's picture of the save and the crossing itself, with both sessions alive. The doorway trial had only one session.
- The first world of a session beside the lobby, and a save with real quests, stages and trains in it.
- Shaders, sound, a view beyond 6 chunks, a heap of 12 GB, more than a minute side by side.
- A chosen world that is a multiplayer server; a crash of either side.

## The Doorway

![The doorway trial in four pictures](lobby-doorway-trial.jpg)

A plain room, drawn by a screen, opened a real save in the full pack (one hidden client, five openings). The live world shows in the door from every angle, and the step through is the same in every pixel without shaders. With them it costs a tenth of the frames, and clouds go missing at some angles. A save took about 20 s to join the first time and 5 to 8 s later. The longest freeze, 2.4 s, is the creative menu's tabs being filled.

## Sources

- The trials' own logs and digests, 2026-12-23 and 2026-12-26. NeoForge 21.1.268, Immersive Portals 6.0.7, Distant Horizons 3.5.0, Comforts 9.0.5 with SpectreLib 0.17.2, and our mods as on `main` on 2026-12-26
- Read in source or bytecode: `RegistryManager`, `RegistrySnapshot` and `ConfigurationInitialization` (NeoForge); `SpectreConfigTracker` and `SpectreConfig.getFullPath` (SpectreLib); `JustEnoughItemsClient` (JEI)
