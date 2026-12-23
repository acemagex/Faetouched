---
title: The Lobby World
summary: "A walkable fae castle in place of the title menu, running beside the world that loads. Chosen: the lobby's server in a process of its own, with an off switch."
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-23
relates_to:
  - knowledge/ideas.md
---

# The Lobby World

**The lobby and the chosen world run at the same time, and the door between them shows the chosen world's chunks as they load.** The author chose idea 1 (2026-12-23): the lobby's server in a process of its own. It isn't built. A live doorway into a save works in a throwaway trial; joining a second world beside the first is the next one.

## What the Author Wants

2026-12-22: "Instead of to a regular menu, the player launches straight into a 'lobby' world that is a custom built fae castle interior area or similar"; every necessary menu item gets an in-world replacement worked by hand.

2026-12-23, first: "I'd prefer it be a real world, with the inventory system and hud disabled, with the portal un-linked, displaying nothing, until the player selects the world. They cannot reach the portal until the world has loaded, which opens the door to the portal. The reason this should be a world is because it doubles as a showcasing of the features of the pack. But that is not something to worry about til the system works entirely. The diegetic ui system will be used to implement the menu functionalities."

2026-12-23, on a lobby that stays as still scenery (way E, **not wanted**): "the lobby staying on screen as still scenery doesn't sound right in my head. The player should still be able to move around the lobby, it's world should keep running, and the menus should still be interactable, while the world loads. Once it does, the player is allowed to walk through the portal, which places them in their last spot in the chosen world as if they had just spawned into the game. I know this will have to be a custom mod. Perhaps the 'world' will be closer to a dimension, or just a structure? I don't know the logistics on that front, that's for you to solve. In reality, as long as it can be walked exactly like a player moves, and every mod functions in the lobby, I guess it TECHNICALLY doesn't have to be a real world, but that seems harder than just solving having one small empty world load as a menu replacement."

2026-12-23, on a lobby that ends in a short passage while the world loads (route 6, **not wanted**): "Choosing a world should immediately load the world in tandem with the lobby continuing to run. That is the only way it is seamless. Yes the lobby will lag while the world loads, as expected, but the player should be able to look in and see the loaded chunks of the selected world, with the lobby still running, and the world running in tandem. Yes I know this is a big ask, and there are multiple approaches to tackle this problem. Get back to me with the best ideas."

2026-12-23, the choice: "A is fine for the lobby, since it accomplishes the goal, and the only cost is the performance overhead of the lobby itself. We'll also allow players to switch off the custom lobby." (A is idea 1.)

Also decided: options, the mod list and world creation may open their normal screens from an object in the castle. The real lobby is built after the workshop's in-world parts.

**The off switch is a requirement.** With the lobby off, the game starts to the ordinary title screen; the lobby's process is never started, costs nothing and touches nothing. The game also goes to the ordinary title by itself, and says why, when the lobby can't start or memory is too short.

## The Two Problems

**A. Two servers alive.** In one game they share memory that mods treat as belonging to "the" server. In two processes they share nothing.

**B. One client in two worlds.** The client has one slot each for the world, the player, the connection and the HUD. This problem is the same wherever the servers run, and also when the chosen world is a multiplayer server. Three mods each solve a part:

| Mod | What it shows | What it lacks |
|---|---|---|
| [MultiServer](https://github.com/tsingovo/multiserver-multisession) (MIT, Fabric 1.21.11) | One client stays in several servers and a save at once. About 20 values of the client are swapped for each packet and tick | Draws only the world in front |
| Immersive Portals (Apache-2.0, in the pack) | Several client worlds, each with its own renderer, drawn through a doorway, with shaders | All its worlds share one connection |
| [WorldPreview](https://github.com/contariaa/worldpreview) (MIT, Fabric 1.16.1) | A second world, player and renderer, drawn while its server is still loading | Hands nothing over: the real join starts anew |

**Immersive Portals carries the drawing.** It lists client worlds by dimension name (`ClientWorldLoader`, line 57) and ticks and draws each one. It does not carry the connection: `withSwitchedWorld` (line 534) swaps the world and the renderer, but not the player, the connection or its registries. That part follows MultiServer. Its tables of dimensions exist once for the whole client, so they too must be kept once per session, and the lobby needs a dimension name of its own.

## Idea 1: The Lobby's Server in a Process of Its Own (chosen)

The lobby's server starts beside the game and holds only the lobby. The game joins it like any server on the network. **The chosen world opens in the game itself, as today.** The other way round, the second process would stay for the whole session.

| After the click | The player sees |
|---|---|
| 0 s | The choice is taken; the castle goes on |
| 0 to 7 s | The save's data is read. A few hitches of up to 1 s |
| 7 to 20 s | The save's server starts, then the game joins it unseen. One hitch of 2 to 5 s |
| From about 20 s | **Chunks appear in the door, nearest first.** The world behind it is live, and so is the castle |
| A little later | The door opens when the ground at the arrival point is there |
| Any time after | The player walks through and stands at their last place. The lobby's process ends |

These are the times of a session's first world, measured without a lobby beside it; with both at work it may be 30 s (guess). A second world takes about 8 s. Later the world played last could start loading as soon as the castle stands.

**How A is solved:** the two servers share nothing. The lobby's process never gets the save's folder.

**How B is solved:** the game keeps two sessions, each with its own connection, world, player, controls and HUD. Every packet, waiting task and tick runs with its own session in place. At the door the sessions change places, so there is no second join. Loading must also stop blocking the game: `Minecraft.doWorldLoad` leaves the old world first and then waits (lines 2055 and 2091).

**Can it be broken?** An independent review of the code found nothing that rules it out, but two things that would stop a first attempt. Both look curable:

- ModernFix holds a save still until its player has joined. It and the game ask the client's current connection, which is the lobby's, so the save would wait forever. The save must ask its own session.
- Immersive Portals tells a player outside the overworld about the overworld every 5 seconds (`WorldInfoSender`). The client then makes an overworld for the lobby, and the save's name is taken. The lobby's messages about other dimensions must be dropped.

**What can go wrong for a save** (far less than in idea 3, but not nothing):

- **A lobby action reaches the save.** Until the crossing, the save's connection lets only technical answers out; mod messages wait and are sent at the crossing. This can be tested.
- **The lobby changes tables that both use in the game:** item numbers, tags and configs. They have equal content if the lobby runs every mod that adds content. The game must compare them instead of taking the lobby's.
- **The player already stands in the save.** They must be unhurtable and unseen by monsters, without the game's own flag for it, which would be stored in the save.
- **Changing one's mind** stops the loaded save, which unloads configs the castle still reads (`ServerLifecycleHooks`, line 134). It needs its own handling.

**Coming back:** after leaving a save there is no lobby until its server has started again. Either the player waits, or the lobby's process sleeps beside the game and keeps its memory. **Open for the author**, once the trials are done.

**Memory and time:** a second modded process beside the game, 3 to 5 GB (guess; a measurement of an idle small world is queued). It starts together with the game and takes about 50 s alone in our tests, so the title moment comes later than today. In play it is gone.

**Two open points about the second process:**

- **Its files.** A player's game lacks NeoForge's server files. Its patched game file does hold the server's classes, so a start of our own from it looks possible (guess), or NeoForge's installer can fetch the files from Mojang.
- **Its terms.** Minecraft's server program stops until the player has accepted its terms (`server/Main`, line 105). A start of our own would not ask. Whether that is right is not a technical question: the safe way is to ask each player once, in the castle.

**Stages:**

1. **A lobby to walk in.** The second process, started and ended with the game; joining it in place of the title; a choice there opens the world as today, with a loading screen. Medium.
2. **The world in the door.** Two sessions, the live view, the crossing. Large; this is the heart.
3. **Multiplayer, shaders, sounds, HUD, a crash of either side.** Medium.

**The smallest trial is the second join, without a door.** An ordinary test server with the full mod set stands in for the lobby, in a dimension of its own. The game joins it, opens a save beside it and holds both for a minute, with the save's player in the overworld and then in the Nether. It passes if both keep ticking, no lobby message reaches the save, the save's tables match a normal opening, and the save can be closed while the lobby lives. One hidden client and one small server: about 25 minutes of the whole computer. A second, cheap check starts a server from a player's own files. Only then comes the trial with the door.

## Idea 2: The Lobby Inside the World Played Last (not taken)

The game opens the last world at the start, and the castle is a dimension of it. **"Continue" is then a true linked portal** on one server, with neither problem.

- **The player sees:** no loading after the click. The door is open from the first moment. The wait moves to the start of the game, about 20 s.
- **Out of the save:** possible. All files of a dimension go through one function (`getDimensionPath`), and a dimension added while running is not written into `level.dat`. Immersive Portals' helper for that is switched off in the NeoForge version, so it is our own work.
- **For the save:** the castle now runs on the player's real save, with the real player in it. Their place and belongings must be set aside and given back, also after a crash, and mods count the castle as part of that world: quests, stages, statistics.
- **Another world** doesn't fit. Loading it beside the open one puts two real saves into one game, which is idea 3's danger. Otherwise the last world closes first, and the castle with it.
- **Work:** medium. **Memory:** none extra.

**As a first stage it is not good:** it gives the best "Continue", but its hard parts (a dimension kept out of the save, the player's belongings) are thrown away in idea 1. Idea 1 can preload the last world and reach nearly the same.

**Smallest trial:** enter the castle from a copy of a save, end the game by force, and compare the save.

## Idea 3: Two Servers in One Game (not taken)

The player sees the same as in idea 1. It saves the second process: its memory, its files and its terms. **It is by far the likeliest to damage a save without a sign.** Asking "which server?" by thread does not cure it, because the worst mods never ask:

| Mod | What happens when both run | Read in |
|---|---|---|
| AStages | Leaving the lobby writes its stages over the save's file for the same player | `PlayerStagesEvents`, 62 to 65 |
| FTB Teams, FTB Quests | The lobby's end saves and empties the save's teams and quests; they are no longer saved | `FTBTeams`, 87; `FTBQuestsEventHandler`, 97 to 99 |
| Create | The lobby's clock also drives the save's trains | `CommonEvents`, 142 |
| Dynamic Trees | Shares its tree data by dimension name; the lobby's can be stored in the save's chunks | `CommonGameEventHandler`, 83 to 95 |

All four act in an empty lobby too. A thread-based answer cures about eight others, such as Sophisticated Backpacks. In all it takes about 4 patches in the game and 10 to 14 in mods (estimate), to be checked again at each update. **Guards can show a leak but never prove there is none**: a wrong value left in shared memory is saved by the save's own server.

**Smallest trial:** a copied save with real quests, stages and trains, and a lobby full of marked data; then search the save for the marks.

## Not Worth Following

- **A second copy of the server inside one game, with its own class loader:** possible in principle, but NeoForge starts through single fixed objects, so a second whole loader would be needed. It costs the memory of a second process without its safety (guess from the loader's structure).
- **One server that takes the save in:** fails. `MinecraftServer` holds its folder, player data and registries in final fields (lines 191, 192 and 213).

## What the Doorway Trial Showed

![The doorway trial in four pictures](lobby-doorway-trial.jpg)

A plain room, drawn by a screen, opened a real save in the full pack (2026-12-23, one hidden client, five openings). The live world shows in the door from every angle, and the step through is the same in every pixel without shaders. With them it costs a tenth of the frames, and clouds go missing at some angles. A save took about 20 s to join the first time and 5 to 8 s later. The longest freeze, 2.4 s, is the creative menu's tabs being filled.

## What Every Menu Item Becomes

Objects are examples; the castle is the author's to design.

| Menu item | In the castle |
|---|---|
| Continue the last world | A door already showing it, nearest the start |
| Singleplayer | A gallery of doors, one per world, with paging |
| Create a world | An empty frame. Name, seed and other choices use the normal screen |
| Delete, rename, back up | Look closer at a door; deleting is a long hold |
| Multiplayer | A second gallery; the door says who is online |
| Add a server | An address must be typed: one plain text box |
| Options, mods, language | A desk or book that opens the normal screens |
| Accessibility | On a key, and by an object at the start |
| Quit | The castle's outer door, held |

**A key always opens the plain menu.** It is needed if the castle fails to draw, for accessibility, and on slow computers.

**The lobby's world is not a save in the list.** It is put back to its clean state at every launch. The HUD and inventory can be hidden without a patch. FancyMenu and Drippy Loading Screen must stand aside. Heddle's captions, pages and controls work in it unchanged, because it is a real server.

## Sources

- Minecraft 1.21.1 with NeoForge 21.1.265 (lines from the decompiled sources), Immersive Portals 6.0.7, MultiServer and WorldPreview, all read in source. Mods without source in `reference/source/` are not covered, nor is C2ME
- Measured: the doorway trial, 2026-12-23. "Guess" and "estimate" mark the rest
- Other lobbies: [Live Main Menu](https://github.com/ZLT9/live-main-menu) opens a save behind the menu and leaves it before opening another. [Dreams Menu](https://modrinth.com/mod/dreams-menu) shows worlds as planets
