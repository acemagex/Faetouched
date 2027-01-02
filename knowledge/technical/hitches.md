---
title: What Makes the Pack Hitch
summary: "The measured causes of frames and ticks that stand still, what is not to blame, and how to measure a change before believing it."
kind: reference
status: active
updated: 2027-01-01
relates_to:
  - reference/research/2026-12-23-performance-profile.md
  - reference/research/2026-12-24-spark-and-thread-ranks.md
  - reference/research/2026-12-25-frame-limit-and-vsync.md
  - reference/research/2026-12-25-java-memory-measured.md
  - knowledge/lessons/measuring.md
---

# What Makes the Pack Hitch

A hitch is a frame over 50 ms, or a server tick that begins more than 100 ms after the one before. The figures, runs and doubts stand in the [performance profile](../../reference/research/2026-12-23-performance-profile.md); this page holds what follows from them. spark, and the ranks of the game's threads, have [a page of their own](../../reference/research/2026-12-24-spark-and-thread-ranks.md).

**To find the cause of one you just had,** type `/snag` in the game: [Snag](../../suite/snag/docs/index.md) records every hitch and names the cause where the evidence shows it.

## The Causes

| Cause | Where it shows | Whose it is |
|---|---|---|
| The drawing thread waits for Flywheel's low-priority helper threads | New land, and any place while the processors are busy. The largest cause by far as long as the next one was there too; a few hitches of 60 to 230 ms without it. Not with a shader pack on: Flywheel turns itself off then. | Flywheel, inside Create. Faetouched Fixes 1.22.1 raises the helpers |
| The whole game stops, 100 times a second, and each stop lasts until every running thread has got a processor | Everywhere. 1 to 2% of the time on a quiet computer. On a completely full one the game stands still, and without it the game goes on. In between it costs the world, not the picture: ticks 1.5 to 3 times as long | spark's background profiler (`config/spark/config.json`). Off in this pack |
| The server thread gets no processor | New land, long ticks | Everything that runs at once, world generation first. ModernFix's low rank for the thread made the average tick two to six times as long on a busy computer. Off in this pack |
| Code on the server thread waits for land that isn't made yet | New land, ticks of up to 5 seconds | Redstone, the game's own cat spawner and Alex's Caves at the edge of new land (Zombie Awareness too, off since 2026-12-29). Liquids did it until Faetouched Fixes 1.33.0: in the author's game on 2026-12-29, twice (3.1 and 0.3 seconds in Snag's page), and in a flight of the whole pack that day (2.1 of 7.4 seconds of waiting in ticks over 100 ms). Our gas script did it most (up to 12 seconds) until pull request 161 |
| A map region is written on the drawing thread | About once a minute while exploring, 50 to 250 ms | JourneyMap |
| Minecraft looks for a place for a new Nether portal | The first way through, one tick | Minecraft |

**Liquids wait because of a chain of reactions.** At the lava level (y = -54) a new world can hold water against lava that has not reacted yet. One water tick starts it, each lava block that turns to stone updates its neighbours, the next one reacts, and the plain game runs them all within that tick (up to a million updates). The chain runs past the neighbouring chunks into land not made yet and waits for it. In a flight of the whole pack with `perfliquid` (2026-12-29), 4 water blocks caused all 13 liquid waits, 7.4 seconds in all, after up to 486 reactions in one tick. The game's tick rule held every time: the liquid's chunk and its 8 neighbours were made. Which world generation leaves the water there is not known. A recorded stack does not show the chain: the game runs the updates in a loop. Faetouched Fixes 1.33.0 stops the chain before land that is not made ([Liquid Reactions](../../fixes/docs/liquid-reactions.md)): in a pair of flights over the same land, 1.32.0 waited 7.0 seconds for unmade land inside liquid reactions and 1.33.0 not at all.

**Open, found the same day:**
- The game's cat spawner waits too (1.8 seconds in two ticks of one flight). `CatSpawner.tick` asks `hasChunksAt` for 10 blocks around a spot, which answers by ticket, then reads the spot. It may go when vanilla creatures are removed.
- Which world generation leaves water against unreacted lava at y = -54. In a world with seed 8914231936490026332, look near x -208, z -84 and x -240, z -176.

**The common ground is a full computer.** World generation takes every processor it finds. Whatever then waits for a thread of low priority stands still. New land on a busy computer has some ten times the hitches of the same land once it is made.

**The first two made the bad hitches together.** Over new land beside 8 busy threads there were 218 late frames in 40 seconds with both, 2 to 4 with either of them gone, and none without both ([the proof flight](../../reference/research/2026-12-24-spark-and-thread-ranks.md)).

**A steady small stutter is something else.** With the game's own limit of 60 and vsync at once, 11 to 22% of the pictures leave the game too early or too late; with vsync alone 1 to 3% ([measured](../../reference/research/2026-12-25-frame-limit-and-vsync.md)). No count of hitches shows it: a missed refresh takes about 33 ms. Whether it is the stutter seen in play is for the author to test.

**Java's memory clearing is most of the rest of it.** G1 stops the game about twice a second over new land, for 15 to 20 ms each, and nearly every stop costs a refresh at 60 Hz. The option `-XX:MaxTenuringThreshold=1` halves the usual stop, and a later start of the background rounds takes away most of the long ones (11 to 2 a minute); ZGC hardly stops the game but ran out of memory here ([measured](../../reference/research/2026-12-25-java-memory-measured.md)).

## The Item Groups

Each time a world opens, the groups of the creative menu are built on the drawing thread, since JEI and EMI make their lists from them: 0.2 to 0.7 s in one piece. In an ordinary join the loading screen hides it.

| Who has them built | When | With operator rights? |
|---|---|---|
| JEI, the ordinary groups | It has heard of the login and of the recipes | As the player has them at that moment |
| EMI, all of them, the search group too | Its own thread reaches its index. It waits for the drawing thread | Never |
| The creative menu | It opens | Only with the game's option for operator items |

- **ModernFix remembers what a group was last built with** (`perf.memoize_creative_tab_build`): the same features, the same rights and the very same registries cost nothing. It keeps one set. Whoever asks with another one has everything built anew, and the next asker too.
- **JEI and EMI agree only because of the order of the login:** the server sends the recipes before the rights, so JEI starts without rights, as EMI does. Code that holds messages back keeps that order, or somebody in creative with cheats gets everything built twice.
- **The search group** gathers all others, can't be split and takes 0.08 to 0.16 s. It is built after the ordinary ones, or ModernFix forgets it.
- **AgriCraft's group reads the plants from `Minecraft.level`,** not from what it is handed.
- **Two log lines take 42% of the building.** NeoForge writes "Firing event for phase" and "Fired event for phase" for every mod, group and priority (`ModContainer.acceptEvent`). Its log settings let all that is marked LOADING through, so the text is put together and then dropped, since no log takes that level. [Faetouched Fixes leaves the two lines out](../../fixes/docs/item-groups.md).
- **The rest of JEI's start** is mostly Create's recipes, 0.1 to 0.5 s, spread over many small steps.

Read from samples of the drawing thread in 14 joins of the whole pack (2027-01-01).

## Not to Blame

- The graphics card and the drawing itself: both have most of each frame to spare without shaders.
- Java's memory clearing, for the long hitches: 4 of 3,371 pauses took over 50 ms. For the small stutter it is the main cause, see above.
- Immersive Portals, on entering the Nether on a quiet computer (one pair of runs).

**Left as it is:** each world that is opened and closed in one session of the game leaves about 190 MB in memory. The author's decision of 2027-01-01 is to mend no more of it, since closing the game clears it ([what was found](../../fixes/docs/closed-worlds.md#what-a-held-server-still-weighs)).

## Rules for Mods and Scripts of This Pack

- **The drawing thread and the server thread take no lock that a helper thread also takes.** Hand things over through queues without locks (`ConcurrentLinkedQueue`, not `LinkedBlockingQueue`).
- **A helper thread the game waits for has the normal priority**, never a lower one. A low priority is only for work nobody waits for and that holds nothing.
- **Server scripts ask only for chunks that are already loaded.** Asking for others makes the whole world wait for them.
- **In Java, "loaded" means ordered, not made.** `ServerChunkCache.hasChunk` reads the chunk's ticket level, `Level.isLoaded` and `Level.getHeight` go by it, and reading such a chunk parks the server thread until generation is done. Code that must not wait asks `getChunkNow`, which returns nothing for land not made yet.

- **Nothing asks for other threads' stacks all the time.** `ThreadMXBean` with a stack depth, `Thread.getAllStackTraces` and profilers that use them stop the whole game for each question. `Thread.getStackTrace` of one thread stops only that one.

## Measuring a Change

- The scripts are in [prototypes/performance](../../prototypes/performance/README.md): a hidden client flies the same path on a copy.
- Compare states in turn within one flight. Two separate runs of the same thing differ by a factor of two.
- Look at the hitches a minute, not at the mean frame rate: it hardly moves while the hitches go from 5 to 237.
- [Java's Clocks, Threads & Recorders](../lessons/java-timing.md) lists what Java's own figures don't say, [Measuring Smoothness](../lessons/measuring.md) how flights compare.
