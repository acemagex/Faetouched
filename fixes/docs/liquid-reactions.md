---
title: "Fixes: Liquid Reactions Beside Unmade Land"
summary: "neoforge_edge_reactions: a chain of lava and water reactions stops before land that is not made, and goes on once it is."
kind: reference
status: active
updated: 2026-12-29
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/neoforge/EdgeReaction.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/neoforge/EdgeReactionMixin.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/neoforge/FluidInteractionsAccessor.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/minecraft/EdgeReactionTickMixin.java
  - tools/fixes-server.js
depends_on:
  - fixes/docs/architecture.md
---

# Liquid Reactions Beside Unmade Land

`neoforge_edge_reactions` runs on the server, and on a single-player world's own server.

- **Targets:** `neoforge 21.1.265` to `268`.
- **Problem:** lava that turns to stone updates its neighbours, the next lava reacts, and the game runs the whole chain within one tick (up to a million updates). A new world can hold water against lava that has not reacted yet, so one water tick can run the chain for several chunks, into land that isn't made. Each block read there holds the server until it is: seconds in one tick in new land. The plain game does this too.
- **Fix:** where a block beside the lava lies in a chunk that `getChunkNow` does not have, `FluidInteractionRegistry.canInteract` answers "reacted" without looking, and the lava gets a scheduled block tick. The game saves the tick with the chunk (the chunk is marked for saving) and runs it once the chunk and its eight neighbours are there. `ServerLevel.tickBlock` then looks for the reaction, as the neighbour update would have.
- **Same blocks in the end:** no liquid moves meanwhile. A chunk that holds a block beside the waiting lava borders the unmade chunk too, so it does not tick, and block ticks run before fluid ticks. What differs is when: until the land beyond is made, the lava at its edge, and what the chain would have reached through it, is still lava.
- **Cost:** a block inside its chunk is asked one comparison; a block on a chunk's edge, one or two `getChunkNow`.
- **Other mods:** every liquid with an entry in NeoForge's registry is handled alike. A liquid block's own scheduled tick still runs.
- **Not covered:** a mod's reaction that reads two or more blocks away, and reactions outside the registry.
- **Tests:** `EdgeReactionTest` holds the edge rule, that `LiquidBlock` has no tick of its own, and both hooks' targets. `node tools/jobs.js github fixes` (`tools/fixes-server.js`) runs a trough of lava and water into an unmade chunk on a bare server, with a restart while the reaction is pending, and with the fix on and off: both end in the same blocks.
- **Measured** (the whole pack, two flights of one copy and seed, `perfliquid`, 2026-12-29): 1.32.0 waited 12 times for unmade land inside liquid reactions, 7.0 seconds in all, 6.6 of them while the new world was first made around the player; 1.33.0 not once, with at least 64 reactions put off, no server tick over 100 ms after the start and no new kind of warning or error.
- **Remove when:** the game no longer runs a chain of reactions into land that isn't made.
