---
title: "Wicket: Two Sessions in One Game"
summary: "How the castle and a world take turns in the game's fields, what threads of other mods find there, and what a castle behind a played world would need."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/door/Slots.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/door/Session.java
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/door/Sessions.java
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

**So those two stay the player's own while the other session is closed** (`Sessions.closing`). Everything else of the closed one lies in the fields, since its renderer is freed there. Code that closes something never reads `mc.level` or `mc.player`: it asks `Sessions.level(s)` and `Sessions.player(s)`.

**Without that EMI loses recipes.** It fills its book on a thread of its own just after the step, and asks the field for the enchantments each time. The castle and the world have different objects for them, though the names are the same. In the 5 to 50 ms in which the castle is closed it took the castle's, had no name for them afterwards, and left out some 11,500 recipes of 109,000 ("no ID available" in the log). Up to 650 others held an enchantment of the castle's. No save is touched: the world's server never asks those fields.

**What is left:** while a world waits beside the castle, its values lie in the fields for a moment in every tick and every picture of it. A thread that reads the field then finds the world instead of the castle. EMI doesn't read at that time, because [it isn't told of the castle's recipes](door.md#how-a-world-opens).

## If the Castle Is to Stay Alive Behind a World

Not built. The door in a world that is played needs it: its player looks back into a hall that goes on living, and EMI fills its book for that world meanwhile, for some ten seconds after the step. The castle's values lie in the two fields for each picture of the hall then, and `Sessions.closing` can't help, since those pictures read them.

A field that is read can't be guarded, but what is asked of the land in it can: those are methods. Asked by a thread that works for no session, the castle's land can answer for the world. What EMI 1.1.24 and its add-ons ask on other threads than the game's, read in their source:

| Asked | By | If the castle answers |
|---|---|---|
| `registryAccess()` | EMI for enchantments, results and tags; EMI Ores for biomes | Recipes are left out, as above |
| `getRecipeManager()` | EMI, for each kind of recipe; add-ons through it | That kind holds the castle's recipes, and all of the mods' are missing |
| `potionBrewing()`, `enabledFeatures()` | EMI, once each | Nothing is known to differ |
| The land itself, handed on | EMI Loot, on threads of its own: it makes one creature of each kind in it | No method reaches this. The creatures keep the castle's land in memory as long as the book holds them |
| `player.connection.enabledFeatures()` | EMI, once | As above: nothing is known to differ |

Which other mods read the two fields on threads of their own is not looked up yet.
