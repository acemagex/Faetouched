---
title: "Wicket: Two Sessions in One Game"
summary: "How the castle and a world take turns in the game's fields, what threads of other mods find there, and how a castle lives on behind a played world."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/door/Slots.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/door/Session.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/door/Sessions.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/door/Rests.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/door/Groups.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/door/mixin/LocalPlayerMixin.java
depends_on:
  - suite/wicket/docs/door.md
---

# Two Sessions in One Game

The game keeps every value of "the" session in one field each: the world, the player, the renderer, the chat and some forty more. The two take turns in those fields (`door.Slots`, `client.door.Sessions`). For every message, task, tick and picture the values of the session it belongs to are put in, and afterwards back.

**The castle is the guest.** It gets a newly made renderer, light and chat as the player goes in. The world gets the game's own, so whatever other mods keep of those still counts when the castle is gone.

## What Another Mod's Thread Finds

All turns are taken on the game's own thread, so no code that runs there sees half a turn. Other threads see everything.

| They ask | They get |
|---|---|
| `getConnection()`, `getSingleplayerServer()`, `isLocalServer()` | The session they work for, and if they work for none, the one the player is in (`Sessions.seen`) |
| `Minecraft.level` or `Minecraft.player`, straight from the field | Whatever lies there. Nobody can guard a field that is read |

**So those two stay the player's own while the other session is closed** (`Sessions.closing`). Everything else of the closed one lies in the fields, since its renderer is freed there. Code that closes something never reads `mc.level` or `mc.player`: it asks `Sessions.level(s)` and `Sessions.player(s)`. What was read from its line and still lies on the game's list is not run any more once the line is cut (`Session.cut`).

**Without that EMI loses recipes.** It fills its book on a thread of its own just after the step, and asks the field for the enchantments each time. The castle and the world have different objects for them, though the names are the same. In the 5 to 50 ms in which the castle is closed it took the castle's, had no name for them afterwards, and left out some 11,500 recipes of 109,000 ("no ID available" in the log). Up to 650 others held an enchantment of the castle's. No save is touched: the world's server never asks those fields.

**What is left:** while a world waits beside the castle, its values lie in the fields for a moment in every tick and every picture of it. A thread that reads the field then finds the world instead of the castle. EMI doesn't read at that time, because [it isn't told of the castle's recipes](door.md#how-a-world-opens). And while a world's server ends, what it puts on the game's list still runs in that world. Its thread may be waiting for it, and would never come to save.

## While the Castle Lives Behind a World

Somebody who came by the castle's door [can walk back through it](back.md), so the castle lives on behind the world for a while, and EMI fills its book for that world meanwhile, for some ten seconds after the step. The castle's values lie in the two fields for each picture of the hall then, and `Sessions.closing` can't help, since those pictures read them.

**A field that is read can't be guarded, but what is asked of the land in it can.** Asked by a thread that works for no session, the castle's land answers with what the world has that mods know (`Sessions.answersFor`). What EMI 1.1.24 and its add-ons ask on other threads than the game's, read in their source:

| Asked | By | Answered by the world |
|---|---|---|
| `registryAccess()` | EMI for enchantments, results and tags; EMI Ores for biomes | Yes |
| `getRecipeManager()` | EMI, for each kind of recipe; add-ons through it | Yes |
| `potionBrewing()`, `enabledFeatures()` | EMI, once each | Yes |
| The land's blocks (`ClientLevel.getChunkSource`) | JourneyMap, for its map | Those of the player's world, or none where nothing of it is loaded (`Sessions.landInsteadOf`). Otherwise it paints the castle into the map of that world. It is asked at the land and not at its store (`ClientChunkCache`), since Immersive Portals brings a store of its own |
| The land itself, handed on | EMI Loot, on threads of its own: it makes one creature of each kind in it | No method reaches this. The creatures would keep the castle's land in memory as long as the book holds them |
| `player.connection.enabledFeatures()` | EMI, once | No, and nothing is known to differ |

**The door that stands in a world is the same case:** there too mods know the world, and the castle's values lie in the fields for its picture. **The other way round nothing is hidden:** while mods know the castle and a world waits behind its door, a map mod may paint squares of that world into its map of the castle. Nobody uses that one, and no world is touched by it.

**The game's own threads that build the hall's picture are answered so too.** They work for no session either. At worst a stone of the hall has a wrong shade. Only the land's blocks they get as they are.

Which other mods read the two fields on threads of their own is not looked up yet.

## The Item Groups at the Step

JEI and EMI have the game build every item group (the pages of the creative menu) when the player comes into a world. In a big pack that is one picture of a quarter to half a second. One thing keeps it from happening twice, and another was to take it out of the step:

- **The player's rights wait behind the recipes** (`LocalPlayerMixin`). Whoever asks for the groups names the player's rights, and the groups count as others when those change. The server sends the rights first and the recipes later, and the recipes wait for the step. Without the mixin the rights were there too early, and the groups were built twice.
- **The groups can be built one by one while the door loads** (`Groups.ahead`, off), with the world's values in the fields, as soon as its player is in it. The ones of the ordinary kind come first: ModernFix forgets the others when one of those is built.

**It is off, since it gains nothing that can be shown.** In the whole pack with shaders, 2027-01-01, four copies of one world: the pictures of more than 100 ms at the step and in the ten seconds after it came to 697 and 825 ms with it, and to 773 and 722 ms without. The longest were 266 and 328 ms with it, 292 and 293 without. The hall was as smooth either way. Most of that time goes elsewhere.

**Only with ModernFix.** It remembers what a group was built for. Without it each question builds them anew, and building ahead is of no use. The door never waits for it: who walks through early finds the rest built at the step.

**The hall comes first,** since the player walks about in it meanwhile. About 2 ms are built in one picture, and then there is a rest five times as long as that took (`Rests`). The group that gathers all others for the search is left for the step: it is one piece, 45 to 115 ms in this pack, and would be a hitch in the hall.

Each group holds what it holds when it is built in the world itself, but for things that come out otherwise each time. Supplementaries Squared's heavy key gets a new number by lot at every building. The trial's part ["hall"](../../../prototypes/wicket-title/README.md) compares them by what would be sent over the line: two things of one name from the castle and from the world look alike to every other comparison.

## Whose a Task Is

What a network thread reads becomes a task on the game's list, and each runs in the session that put it there (`Sessions.tag`). **With only one session open nobody notes that.** So whoever opens a second one from within a world lets the world's line finish first and runs what lies on the list (`Sessions.finish`). Without it two to six messages of the world ran in the castle and were lost, and only the log said so.
