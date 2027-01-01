---
title: "Faetouched Fixes: Mods That Collide"
summary: "Two threads at one thing: renderers and packets at the start, AStages' stopwatch, Copycats+'s blocks and an early packet at a join, settings after one."
kind: reference
status: active
updated: 2026-12-31
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/commonnetworking/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/astages/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/fabricapi/EarlyPacketMixin.java
  - fixes/src/main/java/net/faetouched/fixes/fix/copycats/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/copycats/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/effortlessbuildingexpanded/ConfigValueMixin.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/minecraft/EntityRendererLockMixin.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/minecraft/BlockEntityRendererLockMixin.java
depends_on:
  - fixes/docs/architecture.md
---

# Mods That Collide

## `renderer_registration_lock` (client)

- **Target:** `minecraft 1.21.1`.
- **Problem:** the game keeps its creature renderers in a plain map (`EntityRenderers.PROVIDERS`), and its block renderers in another. NeoForge's own registration event fills them on one thread, but some mods call `EntityRenderers.register` from `FMLClientSetupEvent`, which runs for many mods at once. Now and then the map breaks while it grows, and the start stops with `ArrayIndexOutOfBoundsException`, naming whichever mod came second: Zombie Awareness on 2026-12-22, Gravestone `1.0.40` twice on 2026-12-26. That two threads met is inferred from the trace. A lost entry without a crash is possible too; none has been seen.
- **Fix:** two mixins let `register` run for one caller at a time. Nothing but the map's own write happens inside the lock.
- **Tests:** `FixesListTest` holds the record, and the game's start shows both mixins applied. The crash is too rare to call up on purpose, so its absence is no proof.
- **Not covered:** other lists of the game that mods fill in the same event.
- **Remove when:** no mod of the pack registers renderers there any more.

## `commonnetworking_packet_queue` (both sides)

- **Targets:** `commonnetworking 1.0.21-1.21.1` (string target).
- **Problem:** `DelayedPacketRegistrationHandler.QUEUED_PACKET_MAP` is a plain static `HashMap`. During NeoForge's parallel mod construction, Sparkweave (Icarus's 3 packets) and JourneyMap (27 packets) race `registerPacket()`, dropping entries and causing `"packet not registered on the server"` / `"Couldn't place player in world"`.
- **Fix:** Tail inject on `<clinit>` swaps `QUEUED_PACKET_MAP` to a `ConcurrentHashMap` (`PacketQueue`). `PacketQueueTest` shows that eight threads lose nothing in the new map and lose packets in the old one, and a headless run of the full pack that the fix applies. The race between the two mods was never reproduced.
- **Remove when:** Common Network makes the queue thread-safe.

## `astages_stopwatch` (both sides)

- **Target:** `astages 2.5.3-1.21.1` (string targets).
- **Problem:** AStages has one stopwatch for the whole game (`AStages.TIMER`), which only feeds a line of the log. `EntryViewerManager.buildCache` starts it on EMI's reload thread, and for JEI on the game's; `RestrictionSyncService.clientSynchronization` starts it on the server each time a player joins. Starting one that runs throws. If `buildCache` stops on an error, the watch stays on, and from then on no player gets into any world ("Couldn't place player in world", "Invalid player data") until the game is restarted. Two of them at the same moment would do it too.
- **Seen** in a trial of the whole pack on 2026-12-31. EMI's list was broken while AStages went through it (`Cannot read field "next" because "this.next" is null`), and EMI stopped on it as well. Copycats+ `3.0.11` adds to that list from the game's own thread whenever its settings load, so it may be what broke it; the log doesn't name who did.
- **Fix:** each call of the two methods gets a watch of its own. Whatever becomes of one, no other call sees it.
- **Tests:** `node tools/fixes-server.js --only join` leaves the shared watch running on a bare server and has a player join: in with the fix, put out without it. It needs AStages' jar, so it does not run on GitHub.
- **Not covered:** EMI's list itself. If AStages' work on it fails, items of a locked stage show in EMI until EMI next reloads, when AStages tries again. The pack locks no item with AStages.
- **Remove when:** AStages no longer shares its stopwatch.

## `copycats_idle_refresh` (client)

- **Targets:** `copycats 3.0.11+mc.1.21.1-neoforge` (string target) beside `emi 1.1.24+1.21.1+neoforge`.
- **Problem:** Copycats+ has a switch for each of its blocks. Whenever its settings are read or come from a world, `FeatureToggle.refreshItemVisibility` hides what is off, and it does so with everything on too:
  - **Its blocks go missing in EMI.** It tells EMI to take its 45 entries out and puts them in again. EMI takes out once, at the end of its loading, so the new ones go as well. In a game's first world Copycats+ doesn't know EMI yet, and nothing is lost.
  - **Every creative tab is built anew,** with the parameters the game noted last, which may be an earlier world's. ModernFix, which remembers a built tab, therefore never helps. It is one picture of 0.3 to 0.7 s in every world.
- **Seen** in the whole pack on 2026-12-31: EMI held 14,329 things in a game's first world and 14,284 in later ones.
- **Fix:** the refresh is left out while none of its blocks is off and none was the last time (`RefreshGate`). `FeatureToggle.isEnabled` says what is off, so categories and the switches that a server sends count too.
- **Tests:** `RefreshGateTest` for when it runs. `node prototypes/wicket-title/run.js pack door` opens several worlds in one game, and EMI must hold as much in each as in the first.
- **Not covered:** with a block switched off everything is as before, EMI's missing entries included. The pack switches none off.
- **Remove when:** Copycats+ refreshes only on a change, and EMI keeps what was put in again.

## `fabric_early_packets` (both sides)

- **Targets:** `fabric_networking_api_v1 4.3.1+204211bf19` (in Forgified Fabric API `0.116.15+2.3.6+1.21.1`; string target), `neoforge 21.1.265`-`268`.
- **Problem:** a Fabric mod may listen to a packet for one player at a time, and NeoForge hears of that kind of packet only when the first one does. Do a Barrel Roll `3.7.3` begins when the server's own thread reads the player's answer to its greeting, while the player's game sends its first roll with its next tick, without waiting. If the server's thread is busy for that long, the roll arrives first and NeoForge ends the connection: "Incompatible client! Please use NeoForge 21.1.268 (No Handler for do_a_barrel_roll:roll_sync)". Only the first player after a server's start can meet it; from then on the kind is known.
- **Seen** in a trial of the whole pack on 2026-12-31, on the way into Wicket's castle, whose server is new at every start of the game and whose guest is always the first. Its thread had been busy for 130 ms, and the roll came 6 ms before the answer was read.
- **Fix:** NeoForge refuses a packet in two places of `NetworkRegistry.handleModdedPayload`. Forgified Fabric API already drops a packet of a known kind at the first, and the fix does the same at the second, in both directions. A packet of a kind that no Fabric mod has named still ends the connection.
- **Lost:** the one packet. Do a Barrel Roll sends the next as soon as the player's roll changes.
- **Tests:** the test mod's `guest early` sends that roll before anybody listens. On a bare server the guest is still there with the fix, and put out with that same text without it: `node tools/headless-test.js run --bare --flat` with Fixes, the test mod, Do a Barrel Roll and Forgified Fabric API as `--extra-mod`, and the commands `guest join` and `guest early`.
- **Not covered:** a mod whose first packet matters: it is dropped without a word in the log.
- **Remove when:** Forgified Fabric API looks at the second place too.

## `building_expanded_unloaded_settings` (client)

- **Target:** `effortlessbuildingexpanded 7.1.1` (string target).
- **Problem:** after a failed join the server stops by itself and NeoForge unloads the server settings, all on the server's thread. The game ticks once more in that world before it leaves for the page that says so. If it was busy for as long as the server took to stop, that tick finds no settings. Effortless Building Expanded draws its preview at the start of every tick and asks whether a player in survival may replace blocks, NeoForge throws ("Cannot get config value before config is loaded"), and the game crashes in place of the page. An ordinary leave has no such tick.
- **Seen** in a trial of the whole pack on 2026-12-31, after a join that AStages' stopwatch had stopped. The server had saved the world by then.
- **Fix:** `NeoForgeConfigHelper$Value`, through which the mod reads every setting, answers with the setting's default. It does so only on the game's own thread, while it is in a world, and only if NeoForge has thrown. On the server's thread the error stays, so a real fault there is still seen.
- **Test:** [`prototypes/failed-join`](../../prototypes/failed-join/README.md) makes that last tick wait until the server has stopped. Without the fix the game crashes there.
- **Not covered:** what the page says. The game closes the connection right after it has sent the reason, so it may say only "Disconnected"; the reason is in the log.
- **Remove when:** the mod no longer reads its settings without a server.
