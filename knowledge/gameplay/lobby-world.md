---
title: The Lobby World
summary: "Research and short design for a walkable fae castle in place of the title menu: what a doorway can show while a world loads, cost, fallback, decisions."
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-23
relates_to:
  - knowledge/ideas.md
---

# The Lobby World

**It can be done, but not with Immersive Portals, and not as a real world with its own server.** The castle is best drawn as scenery, with a doorway that shows the real world once it has loaded. **The key trick works:** a throwaway trial showed a real save live in the doorway, with and without shaders. Nothing of the real mod is built.

The author, 2026-12-22: "Instead of to a regular menu, the player launches straight into a 'lobby' world that is a custom built fae castle interior area or similar"; every necessary menu item gets an in-world replacement worked by hand; and "Add immersive portals. The player will select their chosen world or server, confirm, and it will load into an immersive portal entryway that lets them walk STRAIGHT IN to the world, which then loads their inventory."

## How It Would Feel

![The doorway in three steps](lobby-doorway.svg)

1. The game starts in the castle. The player walks about and picks a world or server.
2. The door shows a picture from the last visit, behind mist. The castle stays on screen while the world loads.
3. **The mist clears and the doorway shows the real world, live.** The player walks through and is there, with their inventory.

There is no loading screen and no cut. A save still takes its normal loading time, and the picture stands still for two to three seconds of it.

## Could the Castle Be a Real World?

**Not with a server of its own.** One game can't run the castle's server and the chosen save's server side by side:

| What there is one of | Where | With two servers |
|---|---|---|
| The running server | `Minecraft.singleplayerServer`, `ServerLifecycleHooks.currentServer` | Mods that ask for "the server" get the wrong one |
| Block and item tags | `MappedRegistry.bindTags`; a load empties them first (`TagCollector`) | The second save's tags replace the first's |
| Registry numbers | `RegistryManager.applySnapshot` | Joining a server renumbers them for both |
| The way in | `Minecraft.doWorldLoad` leaves the old world and waits for its server to stop | It would have to be rewritten |

The pack's scripts and most mods also keep their state once per game. That can't be patched for good.

**Without a server it is possible, but dear (way D).** The castle would be a level only the client knows, and the save would load beside it. Immersive Portals already keeps several client levels and swaps between them (`ClientWorldLoader`). What would have to give way:

- **A level needs a connection.** `ClientLevel` takes its registries, recipes and features from it, and the menu has none. So the castle needs a stand-in, then has to be rebuilt on the real connection at the moment of joining.
- **The portal mod refuses it.** Its worlds must be on the server's own list, one player must exist, and walking through is reported to the server (`isPortalValidClient`, `initializeIfNeeded`, `TeleportPacket`). Each needs a patch into its insides, kept up at every update.
- **The player would be in two places:** in the castle on the client, at the arrival point on the server. Every mod that reads the player would see the castle.

What D would buy: shaders on the castle, and other mods' blocks working in it.

## Can Immersive Portals Draw the Doorway?

**Only in way D.** It draws a portal that stands in a level, during that level's own drawing, with a player present. Way A has no level around the door.

**It would not be better for shaders either.** In way A the world is drawn in the ordinary way, shader pack and all, before the castle goes over it. Immersive Portals draws a second world inside the first and has separate drawing code for Iris.

**One of its ideas is needed: cutting the world off at the door.** The player's eye is in the castle, some blocks behind the arrival point, so a wall or tree standing there would show in the doorway. The trial moves the near edge of the view onto the door.

## Four Ways to Build It

| | A. Scenery (recommended) | B. A real save | C. A dimension in every world | D. A client-only level |
|---|---|---|---|---|
| What the castle is | Block models drawn by a screen, with simple walking | A bundled world opened at launch | A place inside each save or server | A real level with no server |
| Extra start-up time | Loading the castle's models; not measured | One more world load on every launch | None, but the world must be chosen first | Building the level; not measured |
| During loading | The castle stays | The castle is gone; only a picture is left | Nothing left to load | The castle stays |
| Doorway | Live view once loaded | A picture, then a cut | A true portal | A true portal |
| Back from a world | At once | Another world load | Walk back | At once |
| Weak point | It can't use other mods' machines, and shaders don't light it | Slow, and every mod treats it as a real world | **It isn't a title menu** | Deep patches into the game and the portal mod, for good |

**World loading here takes 15 to 18 seconds**, measured from the title screen to being in the world in the three quickest starts in the logs of 17 and 18 December. That includes the player's clicking. The title screen itself arrives after 45 to 62 seconds in most launches. So B would make every start about a third longer.

## How the Doorway Works in A

The game draws the world first and any open screen over it (`GameRenderer.render`). The castle is a screen, so it can leave a hole the shape of the doorway.

| Step | The game | The player sees |
|---|---|---|
| World chosen | Reads the save's data packs; the drawing thread only waits, so it can draw meanwhile | The castle, with short hitches |
| Server starts | Draws frames while it waits | The castle moving again, mist in the door |
| World received | The world is drawn behind the screen | Mist; one still picture of two to three seconds |
| Ready | Nothing more to load | The mist clears: the live world |
| Walked through | The screen closes | The world, from where the player last stood |

- **Joining a server should have no long still picture**, because it connects on a thread of its own. This is untested.
- **Inventory needs no work.** The server sends it on joining, as always. The castle has no items, so nothing is carried between.
- **The player is already in the world while the mist clears**, so something could attack them. On their own save the world can be held until they step through. On a server it can't, so the door should clear as soon as it is safe to, and pull the player in after a few seconds.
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

**One thing must be right from the start:** those parts are planned on Heddle, which needs a world and a server to answer clicks. The castle has neither. So the library must keep *what a part is* apart from *where it is drawn and who answers*, or the castle needs its own copies.

## What Exists

| Mod | What it does | How known |
|---|---|---|
| Live Main Menu (MIT, NeoForge 1.21.1 beta) | Way B: opens a save named "LiveMainMenu" behind the menu, and leaves it before opening another | Source read in part |
| Dreams Menu (all rights reserved, NeoForge 1.21.1) | A 3D menu scene, worlds as planets, and joining as a cutscene. No walking mentioned | Its page only |
| Emberbound Menu (NeoForge 1.21.1) | A 3D space menu | Search summary only |

None found is a castle to walk through with a live doorway. Dreams Menu's page says it works with Sodium and Iris, which is a good sign for way A.

## Other Points

- **Shaders** would not light the castle; they apply to the world behind it. It would have the game's plain look.
- **The castle can be built in the game** in creative and saved as a structure, which the mod then draws. Moving machines and other mods' animated blocks may not show.
- **FancyMenu and Drippy Loading Screen**, both installed, also change these screens. They must stand aside.
- It is client-only, so servers need nothing.

## What Is Left to Try

- **The castle:** how long a large structure takes to load, and how much memory it uses.
- **A server** in place of a save.

The real thing is a **large** mod of its own: walking, drawing, doors, loading, and every menu item. It needs small changes to four places in the game, all in the loading and drawing of the first moments.

## Decisions for the Author

1. **Is a castle drawn as scenery right, even though it isn't a real world?** Recommended: yes. It looks and walks like one, starts fast, and its live doorway works. The other mods' machines and creatures would not work inside it.
2. **May options, mods and world creation open their normal screens from an object in the castle?** Recommended: yes. They hold hundreds of settings, many from other mods.
3. **When?** Recommended: after the staff stand works, since the castle reuses its parts.

## Sources

- Minecraft 1.21.1 with NeoForge 21.1.265: `Minecraft`, `WorldOpenFlows`, `ConnectScreen`, `GameRenderer`
- The Immersive Portals session's findings, 2026-12-22, from the v6.0.7 source
- [Live Main Menu](https://github.com/ZLT9/live-main-menu), [Dreams Menu](https://modrinth.com/mod/dreams-menu), [Seamless Loading Screen](https://modrinth.com/mod/seamless-loading-screen), [Emberbound Menu](https://www.curseforge.com/minecraft/mc-mods/ember-menu)
