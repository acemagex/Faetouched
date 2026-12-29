---
title: "Faetouched Fixes: Waits for Land in the Making"
summary: "zombieawareness_no_chunk_wait: Zombie Awareness leaves out land still being made instead of holding the server until it is."
kind: reference
status: active
updated: 2026-12-29
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/zombieawareness/NoChunkWait.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/zombieawareness/NoChunkWaitMixin.java
depends_on:
  - fixes/docs/architecture.md
---

# Waits for Land in the Making

`zombieawareness_no_chunk_wait` runs on both sides; a client's land never makes anyone wait, so only a server's is asked about.

- **Target:** `zombieawareness 1.21.0-1.13.2`, class `ZAUtil`.
- **Problem:** the game calls land "loaded" once its chunk is **ordered**, not once it is made: `ServerChunkCache.hasChunk` reads the ticket level, `Level.getHeight` and `Level.isLoaded` go by it, and reading such a chunk parks the server thread until generation is done. Every 10 s per player, `spawnWaypoint` asks for the ground height at a random spot up to 64 blocks away. Where new land comes slowly, the whole world stood still for up to 1.9 s ([measured](../../reference/research/2026-12-25-distant-horizons.md)). The pictures go on; mobs and blocks don't.
- **Fix:** where `getChunkNow` finds no chunk, `ZAUtil` is told the land isn't there, the answer it already gets for land nobody ordered. Three places:

| Method | What is left out | When it runs |
|---|---|---|
| `spawnWaypoint` | this waypoint for wandering hordes | every 10 s per player |
| `canSpawnTrace` | a scent at a sound's place | sounds near a player |
| `ai_FindLightSource` | a light for a zombie to walk to | at night |

- **What a player sees:** nothing but the missing wait. The next try comes 10 s later.
- **The log:** `Zombie Awareness looked at land that is still being made` with a count, at 1, 2, 4, 8 and so on. Each one is a wait that did not happen.
- **Not covered:** the light search looks along a straight line to the light, and a chunk in between that is not made would still be waited for (none has been seen). `tryPlayTargetSound` is left alone, since `soundAlerts` is off in the pack. CoroUtil's long-distance path finder reads blocks the same way ([other mod](https://github.com/Corosauce/CoroUtil), not patched).
- **Tests:** `NoChunkWaitTest` holds the mixin's names against the mod's jar and lists every place `ZAUtil` reads land, so a new one fails the test when the version pin is raised. The tests do not show that it works in a game, and no flight has measured it yet.
- **Remove when:** Zombie Awareness asks with `getChunkNow` itself.
