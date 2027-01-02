---
title: "Wicket: a World Beside the Castle"
summary: "Two sessions in one game: how a chosen world opens beside the castle, what guards the save and the player who waits in it, the way out, the hooks."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/door/**
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/door/**
  - suite/wicket/src/main/resources/wicket.mixins.json
depends_on:
  - suite/wicket/docs/index.md
---

# A World Beside the Castle

The unseen half of the door: the game holds the castle and a world at once, and the player changes from one to the other without a loading screen.

The door has two halves, and `client.door.Beyond` is all that they know of each other: this one opens the world, guards it and changes places with it, [`client.doorway`](doorway.md) shows it and says what is chosen and when somebody steps through. Neither half changes that file alone.

## How Two Sessions Fit Into One Game

The game keeps every value of "the" session in one field each, and the two [take turns in those fields](sessions.md) (`client.door.Sessions`). The castle is the guest: the world gets the game's own renderer, light and chat. Threads of other mods read the fields too, and that page says what they find.

## How a World Opens

**The castle stays in view while the world is read** (`Reading`). The game's own way of opening it runs unchanged, with all that other mods do in it. Only its two pages without a question, "reading world data" and "preparing resources", are left out, and pictures and ticks go on where the game would stand still until the data is there. Every real question still comes. A world that is given up meanwhile is read to its end and then closed, since the game can't be told to stop in between. With too little memory for a world beside the castle, the pages show as ever.

**It is read on a thread of Wicket's own** (`Apart`). The game does two parts of it on the thread that draws: finding the packs and the world's registries, and after that the steps in which each mod takes up its data. Those steps follow each other without a pause, so the castle stood still twice, for about a second each time in the whole pack.

- **One thread, for every world of a game:** the steps rely on their order, and KubeJS keeps something for every thread it ran on.
- **A mod that needs the drawing thread gets it,** since pictures go on and take up what is waiting for them.
- **Only for a world chosen in the castle** and for the data of a new one. Every other opening is the game's own.
- **`read_apart = false`** brings the game's own way back, if a mod can't bear it.

In the whole pack, 2027-01-01, four copies of one world by turns, with a heap of 6 GB:

| Until the world's server begins | Longest picture | All over 50 ms together | The reading |
|---|---|---|---|
| On Wicket's thread | 0.12 and 0.13 s | 0.12 and 0.18 s | 3.1 and 3.3 s |
| The game's own way | 1.1 and 1.2 s | 1.9 and 2.1 s | 2.8 and 3.0 s |

**What is read is the same,** entry by entry: 46,000 recipes, tags, advancements, loot tables and registry entries beside three ordinary openings. One thing is chance at every opening, with Wicket or without: KubeJS puts the recipes into a hash map from several threads at once (`RecipesKubeEvent.applyChanges`), so two that share a slot of it stand in the order in which their threads came. In the pack that is 1 pair of 197 milling recipes (coal and a glowflower) and 10 of 562 cutting recipes. The trial puts those pairs in order and compares the rest as it stands.

1. **Wicket takes over at the last step** of the game's own way, `Minecraft.doWorldLoad`. Every question has been asked by then: BCLib's repair, a backup, experimental settings.
2. Its server starts in the game, and the game joins it unseen. The world ticks and its land is drawn in the background (`Beside`).
3. It is `READY` when most of the land in view is there, nothing new has come for half a second and all of it is drawn. A world that is stuck is taken as it is: once no new land has come for a minute, or after five minutes in all.

**The player steps through** (`Beside.cross`): between two pictures the castle says goodbye, the two change places, and what has waited for the world is let go in its order. The castle lives on behind the player [while its door stands there](back.md). What waited gets 30 ms of each picture, over as many as it needs (`Beside.arrive`), and what the world says meanwhile queues behind it. The word that the player has joined always comes in the first. The log says how long each part took, and how many things had waited.

**Nobody is told of the castle's recipes** (`Guard.castlesRecipes`). JEI and EMI build their books when they hear of recipes, so they build them for the world alone and not for the castle first.

**A server is joined in the game's own way** when the player steps through, with the joining screen. Nothing of it is seen in the door before. Where they arrive stands [their door, which others see too](free-door.md#what-other-players-see).

If something fails before the world's server exists, the world opens in the game's own way. If the world is lost later, it is closed and the castle goes on.

## With Too Little Memory

In the whole pack a world beside the castle takes nearly 3 GB more of the computer's memory: 2 GB that the game's heap grows by, up to 6 GB, and 1 GB outside it (`Memory.aWorldTakes`). If less than 1.5 GB would stay free (`Choosing.LEAST_MB`), the castle ends and the world opens as it always did, with the loading screen. The same happens if there is less at any time while the world waits. **A heap larger than 6 GB may grow further than reckoned here;** that is not measured yet.

## What Guards the Save

| Danger | Guard |
|---|---|
| Something done in the castle reaches the world | `Guard` lets only what keeps the line alive go out (`door.Passes`). What another session sends there is stopped and named in the log |
| Mods take the world's messages for the castle's | The world's join, recipes and messages to mods wait until the player is there, in the order in which the game would have come to them (`Waiting.addInTurn`): the network thread reads mods' messages ahead of the recipes before them, and a mod may rely on the recipes being there. So does what mods want to tell the world |
| The player dies in a world they can't get into | `door.Vigil`, below |
| The game's list of worlds takes one that is open, or whose lock is looked at just then, for broken, and leaves it out | An open one counts as taken, as if another game had it, from the game's first question about it on. Looks and openings take turns (`Locks`) |
| The castle or the game ends meanwhile | The world is closed first, as after playing, and the game waits until its server is gone |
| The settings of the castle's server are thrown away as the world closes | They are kept |

**The order of the login must stay the game's own.** Mods hear that the player has joined only at the crossing, long after the game has taken the world's first messages. Whoever then puts something fresh in place wipes what those messages brought.

- **The chat's commands were lost that way** up to Wicket 0.3.1: after the step through the door `/gamemode`, `/tp` and all others of the world stood red and without suggestions. NeoForge's `ClientCommandHandler` answers the word of the login with a list of the client's own commands alone, for servers that never send theirs. An ordinary login brings the world's list after that. Now the world's list waits too, and is put in behind that word (`ClientPacketListenerMixin.wicket$commands`). The world's server was never touched by it, so a command typed in full still worked.
- **NeoForge has no other listener to that word.** Of the pack's own mods Heddle, Helve and Trellis have one. Helve and Trellis lose nothing, since their messages wait as well.
- **Heddle up to 0.36.0 loses its list of the entities near the player** (`ClientEntities`), at the castle's farewell and again at the login: they joined before both. Until one of them comes into view anew, Heddle doesn't find it by its ID. Seen in the whole pack.
- **The other mods of the pack** haven't been searched for such listeners.

**One message is let through for ModernFix,** `modernfix:mark_client_load_finished`. ModernFix stops a world of one's own until the game has heard it, and the doorway would show a still picture.

**Making a new world gives up the one that waits** (`Beside.giveUpNow`): it is saved and closed before the page opens. For that page the game reads all its data anew, and a preview of the new world runs beside it.

**A server that only draws doesn't count as a world** (`Sessions.standsIn`). World Preview makes one for its picture, and tells NeoForge that a server starts and ends. Up to Wicket 0.4.0 the castle was ended by that word, as if a world opened, and the player stood in front of the ordinary title. Two more things hang on it: with the stand-in's end NeoForge throws away the settings that the castle's server sent, and forgets which server runs. Both are kept now (`ServerLifecycleHooksMixin`). **Whoever opens such a preview anywhere but on the game's own page** calls `Beside.giveUpNow` first.

**Four other mods are known by name:** Immersive Portals keeps the worlds of the client by dimension, SpectreLib a server's settings once for the whole game, [EMI's book](back.md#what-other-mods-hear) may have holes, and ModernFix [remembers the item groups](sessions.md#the-item-groups-at-the-step).

## Who Waits Lives There

**The author's choice (2026-12-31):** from the moment its land is there the world goes on always, seen or not, and the player in it is as vulnerable as anybody. They grow hungry, drift, fall and are hunted. The first blow pulls the player out of the castle and into the world, whatever they were doing. Only a page that stops the game stops the world too, as it would over there.

**Nobody dies in a world they can't get into** (`door.Vigil`, and `client.door.Watch` on the world's own server). Each step is taken whole, since the world's thread strikes while the game's thread decides.

| State | From | What may happen to them |
|---|---|---|
| `COMING` | The world opens | Nothing: no tick, no blow, not even the one of `/kill`, and pushes don't add up |
| `OPEN` | The way is open | All but death. A killing blow leaves half a heart and counts as the first one |
| `STRUCK` | The first blow | No second one until they are through |
| `THROUGH` | The player has crossed | Nothing until the second picture after all that had waited is told |
| `OVER` | They have seen where they are | Everything, as in any world |
| `SHUT` | The world is closed without them, also in the tick of a blow | Nothing any more. Hurt as they are, they are saved alive |

- **The menu stops their world,** as it would over there, also the castle's own, though the castle itself goes on (`Beside.restsNow`).
- **The half heart is the only mercy.** A hardcore world would be over by a death nobody saw.
- **Some mods take the last heart without a blow.** Whoever is dead at their next tick, or as they are saved, and wasn't when they came is brought back to half a heart.
- **They can't leave through a portal,** or the land in the door would be another one than theirs.
- **Nobody steers them,** so the world's server alone moves them, and the door follows (`Watch.follow`). The server would put them back to where their own game last had them, which no game says here (`ServerGamePacketListenerImplMixin`).
- **The rush** (`Choosing.rush`) closes whatever page is open in its own way, since some hold a save open, and then the castle leads the eye to the door (`client.flight.Passage`). If that takes over 1.5 s, the player goes from where they are. They stand where they stood, and a key that was held counts again only once it was let go.
- **How far it is** (`door.Pace`) goes by the time that is left, so it never stands or jumps.

## The Way Out

**A world of one's own is left through the door by which it was entered,** if the castle rests behind it and 1.5 GB are free. It [stays open until its land fades](back.md#from-the-castle-into-the-world-they-left), and one may step back in. Where that can't be, it is closed first and only its land stays (`client.door.Leaving`), as below. From a server, the way is as it always was, over the waking picture.

1. The game draws the world once more without the menu, and that picture stands still over everything (`LastSight`), with "Saving the world" at its foot.
2. The game leaves the world as ever: mods are told, its server saves and ends. **Only its last step, letting go of the land, finds the castle's empty things in the game's fields.** So the land stays as a session beside the castle, without a server and without a line, and nothing moves in it.
3. The castle takes the player back. Once the hall is drawn the still picture melts, and the eye is drawn back out of the door to where the player stands.
4. They have control. The land stands behind the door for 3 s more, just as its last picture had it, then fades in one and is let go. Nobody can step into it, and choosing a world lets it go at once.

Escape leads from the still picture to the ordinary title, as it does from the waking one. If no castle follows, or the player turns back while the game still connects to it, the land goes at once and the game gets its own things back (`Leaving.giveUp`). Nothing may cover the picture for longer than 90 s, whatever went wrong.

## The Hooks

The ten or so places in the game are changed by mixins (`wicket.mixins.json`), and `door.Hooks` decides about them before the game loads:

- **With the castle's switch off none is put in.** A switch turned on in the running game gives the castle at once and the door from the next start.
- **A hook that finds no place closes the door for that run,** with a line in the log. Another mod may have changed that spot, and a guard with a hole is worse for a save than no door. It looks before MixinExtras puts its own kind in, so the door's hooks are of Mixin's kinds alone.

## What Was Tried

`prototypes/wicket-title/run.js door` plays it. In a small test game, 2026-12-31, all 49 checks held: seen and walked into, given up while loading, changed for another world, too little memory before and while a world waits. **The saves were as after an ordinary opening:** ids, tags, recipes, settings, chat, and every file but the clocks.

| | |
|---|---|
| A world is ready | 1.5 s after it was chosen |
| The change of places | 1 to 4 ms |
| The way out, until the player can walk | 2.5 to 2.8 s; in the whole pack 4.1 s |

**In the whole pack with its shaders,** the same day, on a copy of a world that has been played: all 71 checks of two games held, and the saves were as after an ordinary opening. The second game had the launcher's own heap.

**Memory that stays after a world is closed,** in the whole pack: about 115 MB for each ordinary opening, since some mod holds every closed server, and about 35 MB more for each through the door. For a while it can be 200 MB more, until two later worlds have been closed.

**One number differs:** if memory runs short while a world waits, it is closed and opened once more, and the game's own statistic "Games Quit" counts that. It also counts a world that is given up once its player is in it.

**After the step single pictures still take long in the whole pack,** the longest 0.25 to 0.55 s: what had waited is let go, JEI starts, and the [item groups](sessions.md#the-item-groups-at-the-step) are built.

**AStages fails on EMI's list too** (`EmiStackList.bakeFiltered`): it asks for the list while EMI still fills it. EMI makes it anew a few seconds later.

**A known line in the log** of the whole pack: "a mod failed on what had waited for the player", from Copycats+ (`CopycatsEMI.refreshItemList`). It adds its 45 blocks to EMI's list while EMI holds that closed. Ordinary openings hit the same moment by chance. Its settings are read before that, its creative tabs and JEI are done before that, and EMI holds as much afterwards as after an ordinary opening; the trial compares it.

**EMI once had 224 recipes fewer** just after a crossing, of 108,973. They fit the rows "found in structures" of Just Enough Structures, which come once that mod has searched the structures; it then has EMI reload. After another crossing that was seen. Why they were late that one time is unknown, so the trial still counts it as a failure.

## Without Fixes 1.38.0: No World Opens Until a Restart

Faetouched Fixes mends it from `1.38.0` on ([`astages_stopwatch`](../../../fixes/docs/start-races.md)). Seen once before that, in a whole-pack run on 2026-12-31. The door says "The way to this world was lost", and so does every world after it, until the game is started again. An ordinary opening fails too ("Invalid player data"), and there the game crashed.

- **Where it comes from:** AStages `2.5.3` has one stopwatch (`AStages.TIMER`) for two jobs: going through EMI's list, and greeting a player who joins a world. If the first job stops on an error, the stopwatch stays on, and from then on every greeting throws "This stopwatch is already running".
- **Why the first job stops:** EMI's list was broken ("this.next is null"). Probably Copycats+ wrote to it from the game's main thread while EMI filled it on its own; the log doesn't name who did.
- **What the castle changes:** without it, a session's first world is safe, because EMI reads its list only after the player has joined. The castle has EMI read before that, so the first world can fail too.
- **The save is unharmed:** the world ran for one tick. The player's file was the same byte for byte, and only clocks differed, and some creatures' angles by a full turn.

## Not Tried Yet

- Quitting while a world loads, and a castle that dies meanwhile.
- A server, chosen in the castle. The way out of one through the door.
- The player who waits beside a mod that kills without the game's own word for it.
- **Known gap:** if the castle dies while the game asks a question about a chosen save (a backup, experimental settings), that save stays locked until the game is started again. Nothing in it is harmed.
