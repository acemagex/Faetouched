---
title: The Lobby World
summary: "A walkable fae castle in place of the title menu: a real, living lobby world that keeps running while the chosen world's data loads, then a short passage."
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-23
relates_to:
  - knowledge/ideas.md
---

# The Lobby World

**The lobby can be a real world that stays alive through the slow part of loading. Then a short passage covers the change of worlds (route 6, proposed).** The live doorway at the end of the passage already works in a throwaway trial. Reading a save while another world runs is untried in this pack, and nothing of the real mod is built.

## What the Author Wants

2026-12-22: "Instead of to a regular menu, the player launches straight into a 'lobby' world that is a custom built fae castle interior area or similar"; every necessary menu item gets an in-world replacement worked by hand.

2026-12-23, first: "I'd prefer it be a real world, with the inventory system and hud disabled, with the portal un-linked, displaying nothing, until the player selects the world. They cannot reach the portal until the world has loaded, which opens the door to the portal. The reason this should be a world is because it doubles as a showcasing of the features of the pack. But that is not something to worry about til the system works entirely. The diegetic ui system will be used to implement the menu functionalities."

2026-12-23, on a lobby that stays as still scenery (way E, **not wanted**): "the lobby staying on screen as still scenery doesn't sound right in my head. The player should still be able to move around the lobby, it's world should keep running, and the menus should still be interactable, while the world loads. Once it does, the player is allowed to walk through the portal, which places them in their last spot in the chosen world as if they had just spawned into the game. I know this will have to be a custom mod. Perhaps the 'world' will be closer to a dimension, or just a structure? I don't know the logistics on that front, that's for you to solve. In reality, as long as it can be walked exactly like a player moves, and every mod functions in the lobby, I guess it TECHNICALLY doesn't have to be a real world, but that seems harder than just solving having one small empty world load as a menu replacement."

Also decided: options, the mod list and world creation may open their normal screens from an object in the castle. The real lobby is built after the workshop's in-world parts.

## The Proposed Way (Route 6)

**The game reads a save's data before it leaves the current world** (`Minecraft.doWorldLoad`, line 2054, gets the finished data and only then disconnects). `/reload` does much the same with players inside. So the two servers never need to run together.

| Step | The game | The player |
|---|---|---|
| Choosing | The lobby's own server runs | In the living castle |
| Loading, 3 to 4 s | Reads the save's packs in the background | **Still in the living castle; every mod and menu works** |
| Door opens | The data is ready. Nothing is lost by waiting | Free to stay, change their mind, or go in |
| Passage, about 5 to 7 s | The door shuts behind. The lobby's server stops, the save's starts, the player joins | Walks a short, plain passage, drawn as scenery |
| Far end | The world is live behind the opening | Steps out at their last place, without a cut |

**Honest limits:**

- **The passage is still scenery**, but nothing alive is in it. Its one long freeze is about 2.4 s, up to 4.7 s the first time with shaders.
- **The castle hitches while data is read:** pauses of 0.5 to 0.9 s, two or three times, in the trial.
- **With shaders the passage looks plainer** than the castle. A dark passage hides that best.
- The far opening is the trial's live view, not a linked portal.

**Its riskiest step:** at least 37 of our mods clean up when a server stops, and some throw away what reading the save has just filled in. Three are certain: KubeJS (`KubeJSServerEventHandler`, line 112), Easy Model Entities (`clearProfileService`) and AttributeSetter (`setServerContext(null, null)`). Each needs its value put back. The trial has to find the rest.

## The Routes Compared

Routes 1 to 5 are the delegating session's ideas.

| | 1. Two servers at once | 2. Lobby in its own process | 3. One server takes the save in | 4. Lobby dimension in every world | 5. Client keeps the lobby alone | **6. Read first, then a passage** |
|---|---|---|---|---|---|---|
| Walk as a player | Yes | Yes | Yes | Yes | Yes | **Yes** |
| Every mod works | Until the save starts, then doubtful | Yes | No | Yes, after joining | Not what a server decides | **Yes, in the castle** |
| Runs on during the load | Yes | Yes | - | Needs another route for that | Half | **Yes, to the passage** |
| Door opens when ready | Yes | Yes | - | Yes | Yes | **When the data is ready** |
| At their last place | Yes | Yes | - | Yes, but a crash can lose it | Yes | **Yes** |
| Nothing left afterwards | Yes | Yes, the process ends | - | A trace in each save | Yes | **Yes** |
| Longest freeze | About 2.4 s at the door | About 2.4 s at the door | - | About 2.4 s, before the door | About 2.4 s at the door | **About 2.4 s, in the passage** |
| Extra memory | A second server for the load | A second game: 6 GB is what our test servers get | - | None | None | **A second set of data for the wait** |
| Patches | Many, in many mods | Few in the game, plus a launcher for the process | A rewrite | Medium | Few | **The trial's four and three mods** |
| Breaks with updates | Often | Seldom | Always | Sometimes | Seldom | **Seldom; new mods need a check** |
| Joining a multiplayer server | Works: no second server | Works | No use | Only if that server has the dimension | Works | **Works; the door opens when the server answers** |

**1. Two servers at once.** The same packs give the same tags and numbers, so those don't clash. These do:

- `ServerLifecycleHooks.handleServerStopped` (lines 124 to 134) clears the current server and unloads all server configs, **whichever server stopped**. Stopping the lobby disables the save that is running.
- At least 27 of our mods ask for "the current server", which is the save as soon as it starts. The lobby's machines could then **write into the player's save**. AttributeSetter, Easy NPC, Immersive Melodies, Just Enough Structures, Neruina and Unium also keep a server or a level in a static field.
- The client has one place for its own server (`Minecraft.singleplayerServer`, line 343).

**2. A process of its own.** Nothing clashes. But it is a second full game for one small room, about 50 s to start in our tests, and Minecraft's server asks each player to accept its terms first (`server/Main`, line 105).

**3. One server that takes the save in. Fails.** `MinecraftServer` holds its save folder, player data, registries and world data in final fields (lines 191, 192, 213 and 260). Mods load a world's data once, when a server starts.

**4. A dimension in every world.** The hand-over would be noticed: joining still freezes, and creatures and machines start afresh. In return the way out is a true linked portal. A dimension from a data pack stays written in the save (`PrimaryLevelData`, line 237). One made only for the visit avoids that, but Immersive Portals' own help for it is switched off in the NeoForge version. After a crash inside it the player would come back at the world's spawn (`PlayerList`, line 160). It can be added to route 6 later.

**5. The client alone.** The player walks, looks and uses the lobby's own menus. They would notice that chests don't open, buttons and doors don't answer, creatures stand still, nothing drops or grows, and machines only turn. It could replace the drawn passage if its look with shaders disturbs.

## Start-up Time and Memory

The first world of a session is slow and later ones are quick, whichever comes first. In one measured start the title came after 56 s, the first save took about 20 s to join and the next five 5 to 8 s. So **the start gets about 20 s longer, and the chosen world opens 12 to 15 s sooner.**

A played world settles at about 3 GB here. The lobby's server is gone before the save's starts. Whether every mod lets go of the lobby needs measuring.

Leaving a world freezes for 1.6 to 2.9 s today, mostly from a panorama picture and JourneyMap saving its map. The lobby needs neither.

## What the Doorway Trial Showed

![The doorway trial in four pictures](lobby-doorway-trial.jpg)

A plain stone room, drawn by a screen, opened a real save in the full pack (2026-12-23, one start of a hidden test client, five openings). Route 6's passage is that room.

| Question | Answer |
|---|---|
| Does the live world show in the door? | **Yes**, from every angle tried, with shaders on and off |
| Is the step into the world seamless? | **Yes.** Without shaders the last castle picture and the first world picture are the same in every pixel, apart from the minimap |
| Is what stands behind the arrival point hidden? | Yes, with the cut. Without it a wall there fills the door |
| Can a save be held until the player steps through? | Yes. The server stood still while the castle was drawn |
| What does the castle cost? | No loss without shaders; about a tenth with them (80 frames a second in the room, 88 in the world) |

**How long the picture stands still**, the freezes of 0.4 seconds and longer:

| | Reading the save | Starting the server | After joining | Door ready after |
|---|---|---|---|---|
| Castle, game's own waiting | 3.6 s | 0.6 s | 2.9, 0.6 and 0.5 s | 10.4 s |
| **Castle, drawing while it waits** | 0.9 and 0.6 s | 0.5 s | **2.4 s** | 8.3 s |
| The same, shaders for the first time | 0.7, 0.6 and 0.5 s | 0.7 s | **4.7 s** | 10.8 s |
| The same, shaders again | 0.6 and 0.8 s | 0.7 s | **2.2 s** | 7.7 s |

The long freeze after joining is mostly the creative menu's tabs being filled, and with shaders also the shader pack.

**Flaws:** with shaders the clouds go missing in the door from close by or from the side; a second run tests the likely cause, the cut. The minimap draws over the room at the last moment. **Not tried:** a server, walking by hand.

## The Next Trial (proposed, not started)

**One start of a hidden client, about 15 minutes, with the doorway trial's jar extended.** A small world stands in for the lobby. From inside it a save is read, the door is entered, and the save is joined, five times over. It has to show:

1. The small world's server keeps its pace during the reading, and how long the picture stops.
2. The joined save has the same recipes, tags, script data and configs as when opened from the title, and no new errors. **This is the risky step.**
3. The time in the passage.
4. Memory after five rounds.

It fails if a mod's lost data can't be put back in a few lines, or if memory grows every round.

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

**A door opens only for a chosen world.** The lobby is a save of its own: hidden from the world list, put back to its clean state at every launch, with its own empty inventory. The HUD and inventory can be hidden without a patch. FancyMenu and Drippy Loading Screen must stand aside.

## What It Shares With the Interface Library

Captions, controls, look closer, pages and fans. **They work in the lobby unchanged**, because Heddle has its world and server there until the player enters the passage.

## What Exists

| Mod | What it does | How known |
|---|---|---|
| Live Main Menu (MIT, NeoForge 1.21.1 beta) | Opens a save named "LiveMainMenu" behind the menu, and leaves it before opening another | Source read in part |
| Dreams Menu (all rights reserved, NeoForge 1.21.1) | A 3D menu scene, worlds as planets, and joining as a cutscene. No walking mentioned | Its page only |
| Emberbound Menu (NeoForge 1.21.1) | A 3D space menu | Search summary only |

None found is a castle to walk through with a live doorway. Dreams Menu's page says it works with Sodium and Iris.

## Sources

- Minecraft 1.21.1 with NeoForge 21.1.265 (lines from the decompiled sources), Immersive Portals 6.0.7, and a search of the mod sources in `reference/source/`; mods without source there are not covered
- Times: the doorway trial's log, 2026-12-23
- [Live Main Menu](https://github.com/ZLT9/live-main-menu), [Dreams Menu](https://modrinth.com/mod/dreams-menu), [Seamless Loading Screen](https://modrinth.com/mod/seamless-loading-screen), [Emberbound Menu](https://www.curseforge.com/minecraft/mc-mods/ember-menu)
