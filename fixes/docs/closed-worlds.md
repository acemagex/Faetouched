---
title: "Faetouched Fixes: Closed Worlds Leave Memory"
summary: "Seven fixes for what keeps a closed singleplayer world in memory, who else holds one, and how to find a holder."
kind: reference
status: active
updated: 2027-01-01
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/rhino/**
  - fixes/src/main/java/net/faetouched/fixes/fix/fabricapi/**
  - fixes/src/main/java/net/faetouched/fixes/fix/watut/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/rhino/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/fabricapi/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/connectivity/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/watut/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/alexscaves/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/minecraft/ClosedServerMixin.java
depends_on:
  - fixes/docs/architecture.md
relates_to:
  - fixes/docs/less-memory.md
---

# Closed Worlds Leave Memory

A singleplayer world is two worlds: the server's, with everything in it, and the client's, with the land the player sees. Both should go when the player leaves. A mod that still points at anything of them (a player, a creature, a level) keeps the whole of it, and with several such mods it is not enough to mend one.

## What They Gain

One world of the whole pack, opened from the list and closed again, over and over; after each closing a full collection, then a count (2026-12-31, a hidden client, the castle off).

| After closing | Without: closed servers, memory | With: closed servers, memory | With, and without Streams Reflowing |
|---|---|---|---|
| 1st | 1, 2,988 MB | 1, 2,829 MB | 1, 2,793 MB |
| 2nd | 2, 3,494 MB | 2, 3,080 MB | 1, 2,886 MB |
| 3rd | 3, 3,969 MB | 3, 3,269 MB | 1, 2,944 MB |
| 4th | not run | 4, 3,459 MB | 1, 2,969 MB |
| 5th | not run | 5, 3,650 MB | 1, 3,002 MB |

- **In the pack as it is, a closed world leaves about 190 MB instead of 490** (about 115 of the 300 are structures, which Java would have let go in need), and the client's worlds no longer add up: one is left, where three were.
- **The servers still add up,** because [Streams Reflowing](#who-else-holds-a-world) keeps each of them. Without that mod one is left, whatever the number of worlds.

## `rhino_closed_worlds` (both sides)

- **Target:** `rhino 2101.2.8-build.91`, which runs KubeJS' scripts.
- **Problem, the frames:** a context notes the call it is in (`lastInterpreterFrame`), and the calls that wait (`previousInterpreterInvocations`). Every way out of `Interpreter.interpretLoop` puts the notes back, except a `yield`. So a generator's frame stays noted for good, and each further call stacks one more on it. A frame holds the event that its script ran for, and an event holds its server. In the pack it is `leshyAtOnce` of `faetouched_leshy_leap.js`, run as the server starts: more than 100 frames in each world.
- **Problem, the contexts:** `ContextFactory` keeps one context a thread in a `ThreadLocal`. The context points back at its factory, so Java can't let go of it while the thread lives, and the drawing thread lives as long as the game. Each world's scripts stay, 19 MB of them.
- **Fix:** `resumeGenerator`, the only caller that can meet a `yield`, puts both notes back as they were (`GeneratorFrameMixin`). The contexts belong to their factory (`OwnedPerThread`) and go with it.
- **Not in `interpretLoop` itself:** Java compiles no method above 8,000 bytes, and that one is long. A few more could make every script slow.
- **Tests:** `OwnedPerThreadTest`, with Java's own `ThreadLocal` as the control that must keep the factory.
- **Remove when:** Rhino's `freezeGenerator` path restores the frame, and its factory drops its contexts.

## `fabric_local_receivers` (both sides)

- **Target:** `fabric_networking_api_v1 4.3.1+204211bf19`, inside Forgified Fabric API `0.116.15+2.3.6`.
- **Problem:** the NeoForge port keeps who listens on which connection in a map for each kind of packet (`NeoPayloadHandler.localReceivers`). Only the mod itself can take a listener out. In Fabric's own API it goes with the connection, so mods don't. Do a Barrel Roll adds two for each player who joins, and each holds the player's connection, the player and the server. A server for many keeps every visit in the same way.
- **Fix:** the maps are known to `LocalReceivers`, and once a connection is over and the mods have been told, its listeners go. The maps are concurrent ones, since the server's and the game's thread both write to them.
- **Guests in a game opened to the network:** when the host leaves, `IntegratedServer.halt` takes the guests out of the list of players, and nobody ends their connections. So a server that has stopped forgets everybody who listened for it (`ServerStoppedMixin`).
- **Late listeners:** a player's last packet may be worked off after they are gone. Do a Barrel Roll answers its handshake by listening to the player, who would then stay for good. Nobody is entered for a connection that isn't open, which also holds for the stand-in players of machines.
- **Tests:** `LocalReceiversTest` and `EndedConnectionsTest`. No run has had a guest in it.
- **Remove when:** the port clears them itself.

## `fabric_local_receivers_client` (client)

- **Target:** as above.
- **Problem:** the player's own half of the connection stays in the same maps, and with it the recipes and registries it was sent, at least 21 MB a world. Whoever leaves by the menu is never told that the connection is over: `Minecraft.disconnect` drops it without `Connection.handleDisconnection`.
- **Fix:** the same clearing at the end of `ClientPacketListener.close`. A fix of its own, since a server has no such class. It does nothing without the other one.

## `connectivity_closed_worlds` (client)

- **Target:** `connectivity 7.7` (string target).
- **Problem:** for `/connectivity` its statistics keep the largest packet of each kind for five minutes of play. The packet that lets a player in lists the dimensions through the server's own table.
- **Fix:** the statistics start afresh when a singleplayer server has stopped.
- **Remove when:** Connectivity keeps sizes and names only.

## `watut_closed_worlds` (client)

- **Target:** `watut 1.21.0-1.2.7`, What Are They Up To (string target).
- **Problem:** its particle engine is made in the first world and keeps that world. The mixin that hands it each new one stands only in the mod's list for Fabric (`watut_fabric.mixins.json`), not in the one for NeoForge.
- **Fix:** the same call, at the end of `Minecraft.updateLevelInEngines`.
- **Remove when:** `watut.mixins.json` names `MinecraftTick`.

## `alexscaves_closed_worlds` (client)

- **Target:** `alexscaves 2.0.4` (string target).
- **Problem:** `ClientProxy` keeps the running sounds of creatures and blocks in two maps, and drops one when its creature is removed. Leaving a world removes none.
- **Fix:** both maps are emptied when the player leaves a world. The game has stopped every sound by then.
- **Remove when:** the maps are cleared on the way out.

## `closed_server_templates` (client)

- **Target:** `minecraft 1.21.1`.
- **Problem:** a held server keeps the pack's structures as lists of blocks: 2.5 million of them, about 115 MB, a third of all that it holds. In this pack ModernFix (`dynamic_structure_manager`) holds them by soft references only, so Java would drop them by itself once memory runs short.
- **Fix:** once a singleplayer server has stopped, its `StructureTemplateManager` is emptied the way `/reload` does it. It mends no holder; it makes a held server lighter, whoever holds it. Beside ModernFix the gain is that the memory is free at once, not only when Java is close to its limit.
- **Remove when:** no closed server adds up any more.

## What a Held Server Still Weighs

A heap dump after five closings with all the fixes above (2027-01-01, Fixes 1.40.0, a heap of 8 GB): each further world leaves about 177 MB.

- **97 MB hang on the closed server alone,** and go if it goes.
- **About 40 MB stay without Streams Reflowing too** (the last three rows of the table at the top).
- **About 40 MB more go only without that mod,** but don't hang on the server. Whether they are its own is unknown: its licence forbids a look.

So the cure is a server that nobody holds. A held one could be made lighter, but **it stays as it is, by the author's decision of 2027-01-01** ("No, leave it"): closing the game clears everything anyway. Don't build or offer it again. What was found:

| Part | MB a world | Emptying it once the mods know that the server has stopped |
|---|---:|---|
| KubeJS' tag lists for its recipe event (`RecipeSchemaStorage`) | 15 | Low risk: used only while that manager's recipes load, and each world makes its own manager |
| Recipes | 12 | Low risk: `RecipeManager.replaceRecipes` with an empty list; who asks late is told "none" |
| Rhino's contexts in our own `OwnedPerThread` | 11 | Low risk: a thread that asks late gets a new one |
| Creatures in `EntityTickList` | 5 to 6 | Low risk: what is left there is the spare list, which the game empties itself before use |
| Loot tables | 10 | Not worth it: a frozen registry has no empty state, so a late question could crash |
| Advancements | 0 alone, 19 with the player's progress | **Never the progress:** `PlayerAdvancements.save` writes what it has, so a late save of an empty one loses the player's advancements |

The four parts with a low risk are about 43 MB, a quarter. The sizes are what the dump says goes with each part; the risks are read in the game's code and KubeJS' class files, and no run has tried them.

## Who Else Holds a World

- **Streams Reflowing `3.0.0-pre218` keeps every closed server** and its levels. A heap dump names it as a holder, and the count agrees: with the fixes above, five servers are left with the mod and one without it. Its licence forbids reading its code, so no fix touches it.
- **Only the last closed world** is held by many: on the server's side Neruina, Copycats+, Chunky, spark, Unium and C2ME; on the client's Fabric's rendering, What Are They Up To (its list of players), LambDynamicLights, EMI Loot, Iris, and our own Instinct (`InstinctClient.seer`) and Effluvia (`GasViewDraw.level`). Each swaps it for the next one, so it is one world at most and stays unmended.
- **Wicket's door** ends its half of a session with `ClientPacketListener.close` and stops the server in the ordinary way, so the parts for Rhino, Fabric, Connectivity and the templates work there too. Played in the whole pack on 2026-12-31 (Wicket 0.3.1): twelve worlds closed through the door left about 135 MB each, no more than after ordinary openings. What Are They Up To and Alex's Caves let go at the next ordinary leaving.

## Finding a Holder

1. `prototypes/performance/scenes/closed-worlds.txt` opens and closes a world five times in a hidden client and counts what is left after a full collection. With `LAST=dump <file>` it writes a heap dump.
2. `prototypes/performance/HeapHolders.java` reads it. `holders <class> <n>` finds the shortest path from a root, cuts it at the first field of a mod, and looks again until nothing leads there any more. One path alone names one holder, and mending that one frees nothing while another is left.
3. `tree <MB> <depth> <id>...` shows what these objects alone hold, part by part: what emptying each would set free.
4. Weak references hold nothing. Soft ones hold until memory runs short: ask once with `soft on`.
5. After a mend, write one more dump, even when the count is right. With one server left, the client's half of every connection still stood in Fabric's maps: no count named it, the dump did.

A dump takes several GB and holds the player's name and chat. It stays on the computer and goes to the Recycle Bin once read.

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), [prototypes/performance](../../prototypes/performance/README.md).
