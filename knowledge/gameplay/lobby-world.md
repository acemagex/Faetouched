---
title: The Lobby World
summary: "A walkable fae castle in place of the title menu: a real lobby world that stays on screen as scenery while the chosen world loads, with a live doorway."
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-23
relates_to:
  - knowledge/ideas.md
---

# The Lobby World

**The lobby is a real world, as the author wants. The way proposed (E) keeps it on screen as scenery while the chosen world loads.** In the code it holds. The live doorway it ends in already works in a throwaway trial, with and without shaders. The step from the real lobby to its scenery is untried, and nothing of the real mod is built.

The author, 2026-12-22: "Instead of to a regular menu, the player launches straight into a 'lobby' world that is a custom built fae castle interior area or similar"; every necessary menu item gets an in-world replacement worked by hand; and "Add immersive portals. The player will select their chosen world or server, confirm, and it will load into an immersive portal entryway that lets them walk STRAIGHT IN to the world, which then loads their inventory."

## What the Author Decided (2026-12-23)

1. **A real world:** "I'd prefer it be a real world, with the inventory system and hud disabled, with the portal un-linked, displaying nothing, until the player selects the world. They cannot reach the portal until the world has loaded, which opens the door to the portal. The reason this should be a world is because it doubles as a showcasing of the features of the pack. But that is not something to worry about til the system works entirely. The diegetic ui system will be used to implement the menu functionalities."
2. **Options, the mod list and world creation** may open their normal screens from an object in the castle.
3. **When:** the real lobby is built after the workshop's in-world parts.

## How It Would Feel

![The doorway in three steps](lobby-doorway.svg)

The drawing shows mist where the author now wants a shut door.

1. The game starts in the castle, a real world. The player walks about and picks a world or server. The portal's door is shut.
2. The castle becomes a still copy of itself, and its server stops. The player can keep walking while the chosen world loads.
3. **The door opens on the real world, live.** The player walks through and is there, with their inventory.

## Way E: A Real Lobby, Then Its Scenery

| Step | The game | The player sees |
|---|---|---|
| Before the choice | The lobby's own server runs. The copy of its blocks is made in small pieces | A living castle; the pack's features work |
| World chosen | Block entities and creatures are added to the copy, then the game leaves the lobby as it leaves any world | The castle, now still; the door is shut |
| Loading | The ordinary opening of a save or server | The still castle, with the hitches measured below |
| Ready | The chosen world is drawn behind the castle | The door opens |

**What stays drawn.** Not the real level: the game has one place for a level and one drawer for it. Leaving empties both, and joining rebuilds them (`Minecraft.disconnect`, `LevelRenderer.setLevel`, Sodium's `unloadLevel`). At least 39 mods also listen for a world closing. So the lobby is left properly, and only finished shapes are kept: blocks, block entities and creatures in their last pose, and what the player can bump into. Machines, creatures, particles and lights then stand still, and nothing but the door answers.

**What freezes.**

| Moment | Measured | Cause |
|---|---|---|
| Leaving the lobby | 1.6 to 2.9 s | Mostly a mod taking a panorama picture (its owner is being looked for) and JourneyMap saving its map. Neither is needed for a lobby |
| The lobby's server saving | 0.4 to 1.2 s, once 2.7 s | The game can draw during it |
| Loading the chosen world | As in the trial below, 2.4 s at most without shaders | The creative menu's tabs |
| Making the copy | Not measured | Grows with the castle |

**Registries and tags.** On a save nothing is renumbered, because the connection stays inside the game. A server renumbers blocks and items (`RegistryManager.applySnapshot`), but the blocks themselves stay the same objects, and finished shapes hold no numbers. **So the copy survives both.** A kept level would not: crowded parts of it look blocks up by number (`GlobalPalette`). One danger is left: a server that sends its own resource pack makes the game rebuild its textures, so the copy must then be made again from its list of blocks.

**Start-up time.** The first world of a session is slow and later ones are quick, whichever world comes first. In the trial's start the title came after 56 s; the first save took about 20 s to join and the next five 5 to 8 s. The lobby pays the slow load at launch, so **the start gets about 20 s longer and the chosen world opens 12 to 15 s sooner.** A lobby without the overworld pays only part of it early. This is one start.

**Memory.** The two servers never run together, so the peak should be the chosen world's own plus the copy. A played world settles at about 3 GB here. The copy's size, and whether mods let go of the lobby, need measuring.

**Patches.** The trial's four small ones in the game's loading and drawing, and one or two more to keep the panorama and the map out of the lobby. **None goes into Immersive Portals**, and the leaving and joining stay the game's own. So they last far better than way D's. Hiding the HUD and the inventory needs no patch.

**Weak points:**

- **With shaders the castle's look changes at the choice**, from shader light to the game's plain light.
- **Create's machines draw in their own way**, past the ordinary route, so the copy must ask for their plain drawing. Other mods may do the same.
- **Coming back from a world loads the lobby again**, 5 to 8 s after leaving.
- **The portal stands for nothing until the door opens.** Immersive Portals links worlds of one server only, so what shows in the door is the trial's drawing, not a linked portal.
- The lobby is a save like any other. It must be hidden from the world list and put back to its clean state at every launch.

## Why Not Both Worlds at Once?

One game can't run the castle's server and the chosen save's server side by side:

| What there is one of | Where | With two servers |
|---|---|---|
| The running server | `Minecraft.singleplayerServer`, `ServerLifecycleHooks.currentServer` | Mods that ask for "the server" get the wrong one |
| Block and item tags | `MappedRegistry.bindTags`; a load empties them first (`TagCollector`) | The second save's tags replace the first's |
| The way in | `Minecraft.doWorldLoad` leaves the old world and waits for its server to stop | It would have to be rewritten |

The pack's scripts and most mods also keep their state once per game.

**A castle level without a server is possible, but dear (way D).** Only the client would know it, and the save would load beside it. Immersive Portals already keeps several client levels (`ClientWorldLoader`). What would have to give way:

- **A level needs a connection.** `ClientLevel` takes its registries, recipes and features from it. The castle needs a stand-in, then has to be rebuilt at the moment of joining.
- **The portal mod refuses it.** Its worlds must be on the server's own list, and walking through is reported to the server (`isPortalValidClient`, `initializeIfNeeded`, `TeleportPacket`). Each needs a patch into its insides, kept up at every update.
- **The player would be in two places:** in the castle on the client, at the arrival point on the server.

## Can Immersive Portals Draw the Doorway?

**Only in way D.** It draws a portal that stands in a level, during that level's own drawing. By the time the door opens, the castle is scenery and has no level around it.

**One of its ideas is needed: cutting the world off at the door.** The player's eye is in the castle, some blocks behind the arrival point, so a wall or tree standing there would show in the doorway. The trial moves the near edge of the view onto the door.

## The Ways Compared

| | A. Scenery only | C. A dimension in every world | D. A client-only level | E. A real lobby, then scenery (proposed) |
|---|---|---|---|---|
| The pack's features in the castle | None | All | Some; no server answers | **All, until a world is chosen** |
| Extra start-up time | The castle's models | None, but the world must be chosen first | Building the level | About 20 s, most of it given back later |
| During loading | The castle stays | Nothing left to load | The castle stays | The castle stays, still |
| Doorway | Live once loaded | A true portal | A true portal | Live once loaded |
| Back from a world | At once | Walk back | At once | Another world load |
| Weak point | No machines or creatures | **It isn't a title menu** | Deep patches into the game and the portal mod, for good | The look changes with shaders |

Way B is E without the scenery: a picture, then a cut.

## How the Doorway Works

The game draws the world first and any open screen over it (`GameRenderer.render`). The castle's scenery is a screen, so it can leave a hole the shape of the doorway.

| Step | The game | The player sees |
|---|---|---|
| World chosen | Reads the save's data packs; the drawing thread only waits, so it can draw meanwhile | The castle, with short hitches |
| Server starts | Draws frames while it waits | The castle moving again, the door shut |
| World received | The world is drawn behind the screen | The door shut; one still picture of two to three seconds |
| Ready | Nothing more to load | The door opens: the live world |
| Walked through | The screen closes | The world, from where the player last stood |

- **Joining a server should have no long still picture**, because it connects on a thread of its own. This is untested.
- **Inventory needs no work.** The server sends it on joining, as always. The lobby is a save of its own, so nothing is carried between.
- **The player is already in the world while the door opens**, so something could attack them. On their own save the world can be held until they step through. On a server it can't, so the door should open as soon as it can, and pull the player in after a few seconds.
- **Refusals** (a full server, a ban, the wrong mods) come back as words at the door.

## What the Trial Showed

![The doorway trial in four pictures](lobby-doorway-trial.jpg)

A plain stone room, drawn by a screen, opened a real save in the full pack with Immersive Portals installed (2026-12-23, one start of a hidden test client, five openings, 1280 by 720).

| Question | Answer |
|---|---|
| Does the live world show in the door? | **Yes**, from every angle tried, with shaders on and off |
| Is the step into the world seamless? | **Yes.** Without shaders the last castle picture and the first world picture are the same in every pixel, apart from the minimap |
| Is what stands behind the arrival point hidden? | Yes, with the cut. Without it a wall there fills the door |
| Can a save be held until the player steps through? | Yes. The server stood still while the castle was drawn |
| What does the castle cost? | No loss without shaders; about a tenth with them (80 frames a second in the room, 88 in the world) |

**How long the picture stands still**, the freezes of 0.4 seconds and longer before the door clears:

| | Reading the save | Starting the server | After joining | Door ready after |
|---|---|---|---|---|
| Castle, game's own waiting | 3.6 s | 0.6 s | 2.9, 0.6 and 0.5 s | 10.4 s |
| **Castle, drawing while it waits** | 0.9 and 0.6 s | 0.5 s | **2.4 s** | 8.3 s |
| The same, shaders for the first time | 0.7, 0.6 and 0.5 s | 0.7 s | **4.7 s** | 10.8 s |
| The same, shaders again | 0.6 and 0.8 s | 0.7 s | **2.2 s** | 7.7 s |

The order of the openings also counts: later ones are quicker because the game has warmed up. The long freeze after joining is mostly the creative menu's tabs being filled, and with shaders also the shader pack being prepared.

**Flaws found:**

- **With shaders the clouds go missing** in the door when the player stands close or looks from the side. The cut is the likely cause; a second run tests that. If so, the door can cut only when something really stands in the way.
- The minimap draws over the castle at the moment of stepping through. The real mod has to hide it.

**Not tried:** joining a server, a save made on another version, walking by hand, and a large castle.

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

## What It Shares With the Interface Library

The diegetic UI library is a separate draft. The castle could use five of its parts: **captions, controls, look closer, pages and fans**. It has no use for sockets.

**While the lobby runs, the library works in it unchanged**, because Heddle has its world and server there. In the still copy only the door answers, and that part is the lobby's own.

## What Exists

| Mod | What it does | How known |
|---|---|---|
| Live Main Menu (MIT, NeoForge 1.21.1 beta) | Way B: opens a save named "LiveMainMenu" behind the menu, and leaves it before opening another | Source read in part |
| Dreams Menu (all rights reserved, NeoForge 1.21.1) | A 3D menu scene, worlds as planets, and joining as a cutscene. No walking mentioned | Its page only |
| Emberbound Menu (NeoForge 1.21.1) | A 3D space menu | Search summary only |

None found is a castle to walk through with a live doorway. Dreams Menu's page says it works with Sodium and Iris, which is a good sign for way A.

## Other Points

- **The castle is built in the game**, as the lobby save itself.
- **FancyMenu and Drippy Loading Screen**, both installed, also change these screens. They must stand aside.
- It runs only on the player's own computer, so servers need nothing.

## The Next Trial (proposed, not started)

One throwaway jar and one hidden client start, on top of the doorway trial: a small real room with a chest, a sign, a turning Create machine and two creatures, then a save, five times over, with shaders on and off. It has to show:

1. The last picture of the real room beside the first of its copy, and what is missing.
2. The longest freeze from the choice to the open door, and the walk going on meanwhile.
3. How long the copy takes and how big it is.
4. Memory after five rounds, to see that nothing piles up.

A second start joins a small test server in place of the save. It fails if the lobby can't be left without a freeze over a second, or if memory grows every round.

## Still Open for the Author

**With shaders, how should the change to still scenery be covered?** Best answered from the trial's pictures: the lamps go down as the door is worked, or the lobby runs without shaders.

## Sources

- Minecraft 1.21.1 with NeoForge 21.1.265: `Minecraft`, `WorldOpenFlows`, `ConnectScreen`, `GameRenderer`, `LevelRenderer`, `ClientPacketListener`, `RegistryManager`, `GlobalPalette`; Sodium's `SodiumWorldRenderer`; Iris's `MixinMinecraft_PipelineManagement`
- Start, load and leaving times: the doorway trial's log, 2026-12-23
- The Immersive Portals session's findings, 2026-12-22, from the v6.0.7 source
- [Live Main Menu](https://github.com/ZLT9/live-main-menu), [Dreams Menu](https://modrinth.com/mod/dreams-menu), [Seamless Loading Screen](https://modrinth.com/mod/seamless-loading-screen), [Emberbound Menu](https://www.curseforge.com/minecraft/mc-mods/ember-menu)
