---
title: "Faetouched Fixes: Mods That Collide"
summary: "Things that two threads use at once: renderers and packets while the game starts, and AStages' one stopwatch as a player joins a world."
kind: reference
status: active
updated: 2026-12-31
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/commonnetworking/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/astages/**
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
