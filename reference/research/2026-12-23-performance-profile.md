# Where Faetouched loses its smoothness (measured, 2026-12-23)

**The measuring goes on.** What is still open stands at the end. This page measures and names causes. It chooses no solution.

Measured with the scripts in [prototypes/performance](../../prototypes/performance/README.md): a hidden client with the full pack and the author's settings, on copies, the same seed and the same path each time. The computer has 8 cores (16 threads) and 31 GB of memory. A "late frame" took more than 50 ms.

## In short

1. **Over new land, most late frames are the drawing thread waiting for Flywheel's helper threads.** Flywheel is the part of Create that draws its machines. The helpers have a low priority. When the processors are busy, one of them gets no turn while it holds a lock the drawing thread needs.
2. **On a full computer, spark stops the whole game a hundred times a second, and each stop can last.** Its background profiler ran in every run on this page, and is off in the pack since 2026-12-24. On a quiet computer that costs 1 to 2% of the time. Over new land beside other busy programs it was a quarter, and 203 of 1,512 late frames were mostly such stops. In the midday runs through the Nether it was half and more: 593 of 1,307 late frames, with single stops of up to 5.3 seconds. With it off the freezes on a full computer were gone, **and so were nearly all late frames of point 1: they need both** ([proof](2026-12-24-spark-and-thread-ranks.md)).
3. **How busy the computer is decides how bad it gets.** The same flight had 8 late frames a minute on a quiet computer and 237 beside eight busy threads. In the author's day, builds, test servers and the virus scanner make that load.
4. **The rest is smaller:** map images written on the drawing thread (JourneyMap), long server ticks that wait for chunks, and one processor KubeJS's web server keeps busy for nothing.

## The causes, by size

| Cause | What it costs | How it was shown | How sure |
|---|---|---|---|
| Flywheel's helpers at priority 3, on a busy computer | 245 late frames a minute against 0.6 at priority 7 | One flight, five rounds in changing order, eight busy threads beside it; 406 of 412 late frames blocked at that lock. A second flight with the trial switch: 293 against 1.6 | High |
| The same, on a quiet computer | 5 a minute (10 with only four helpers) against 0 to 1 at the higher priorities | Two flights with the priorities in turn, and one restart run without helpers (5 late frames in two minutes against 21 and 41) | High |
| spark's background profiler, on a full computer | 12 to 84% of all time spent in stops of the whole game | Java's own log of its stops, 54 stretches of 19 runs | High: on and off in turn, the game stood still for 99.7% of the time with it beside a full load, and not without ([flights](2026-12-24-spark-and-thread-ranks.md)) |
| JourneyMap writing a map region on the drawing thread | Single frames of 51 to 254 ms | The drawing thread's stack in those frames, and the mod's code | High for the cause. How often is not settled |
| The gas script waiting for chunks | Server ticks of 2.3 to 11.8 s, 83% of all waiting for land in 39 flights | The server thread's stack. Mended by pull request 161, which the author's game has; all runs here are without it | High |
| A new Nether portal looking for its place | One server tick of 2.1 s | The server thread's stack in one run: Minecraft's own search for a portal's place | Seen once |
| KubeJS's web server | One of 16 processors, all the time | 0.92 to 0.99 processors in all nine runs with it, 0 without | High for the load. No effect on late frames shown yet |

### Every late frame and tick over new land

Five flights over new land, three of them on a busy computer. The judge of the hitch recorder Snag (a mod of its own, not in the game yet) read the recorded stacks of each late frame and each server tick that began more than 100 ms after the one before. It names a cause only when 60% of the time shows the same one. Stops of the whole game (next section) can't be seen in stacks, so their exact times come from Java's own log.

| The picture | Late frames | Together |
|---|---|---|
| Flywheel waiting for its helpers | 975 | 115 s |
| spark's stops | 203 | 56 s |
| Unknown: too short to look often enough, or several at once | 308 | 26 s |
| Java's memory | 16 | 1 s |
| Everything else (Sodium, JourneyMap, Minecraft, the graphics card, no processor) | 10 | 2 s |

| The server | Late ticks | Together |
|---|---|---|
| spark's stops | 141 | 51 s |
| Its thread got no processor | 141 | 36 s |
| Unknown | 127 | 34 s |
| A script waiting for land (the gas script, pull request 161) | 25 | 33 s |
| Minecraft's own work, and its own waits for land | 31 | 7 s |
| Everything else, none above 2 s | 68 | 14 s |

**"Got no processor" is not a guess:** all runs together, those beside a made load included, have 727 server ticks over 100 ms in which the thread had less than a tenth of a processor. For those Windows counted the whole computer as 100% busy (the middle value; 99% of them over 85%) with 26 threads waiting for a processor. In 42% of the looks the thread stood where it had stood the look before, against 3% in ticks that had a processor to themselves.

**A frame counts for spark when its stops fill at least half of what made it late.** In many of Flywheel's frames there are stops too: over new land on a busy computer, 22 to 38% of the time of all late frames and 19 to 51% of the late ticks lies inside them.

**In the Nether at midday spark's stops come first by far.** Six flights through the portal and by teleport, the computer full of builds and test servers:

| | Late | spark's stops | Flywheel's helpers | Unknown | The rest |
|---|---|---|---|---|---|
| The picture | 1,307 frames, 440 s | 593, 326 s | 418, 68 s | 245, 33 s | 51, 12 s |
| The server | 670 ticks, 388 s | 498, 328 s | none | 63, 15 s | 109, 45 s |

## spark's stops

spark keeps a profile of the last minutes on its own (`backgroundProfiler` in `config/spark/config.json`, on as delivered). For it, it asks for the server thread's stack 100 times a second. Java can only answer by stopping every thread of the game. The answer itself takes 0.05 to 0.1 ms. But first Java waits until each running thread has come to a halt, and a thread that Windows has just put aside can't halt before it gets a processor again. All others wait for it.

So the cost depends on how many threads of the whole computer wait for a processor:

| Threads waiting (average) | Share of the time in spark's stops | Longest stop | Where |
|---|---|---|---|
| 0 to 5 | 0.5 to 2% | 37 ms | Quiet evening, any scene |
| 5 to 10 | 1 to 13% | 164 ms | New land, or after a busy stretch |
| 16 to 22 | 3 to 23% | 290 ms | New land beside eight busy threads; the Nether in the afternoon |
| 23 to 32 | 12 to 30% | 706 ms | New land on a busy computer |
| 34 to 48 | 38 to 84% | 5,288 ms | The Nether at midday, beside builds and test servers |

85 to 98% of the time in the long stretches is the waiting for the halt, not spark's work.

- **It explains the frames of several seconds from midday,** which never came back on a quiet computer: single stops of 2.2, 2.3 and 5.3 seconds are in those logs. Whether the morning's 28 and 58 seconds were the same isn't known, since Java's log of its stops was off then.
- **On and off in turn within one flight** (2026-12-24): on a full computer the freezes went away without it. Beside 8 and 12 busy threads the picture didn't change, but the average tick took 1.5 and 3 times as long with it ([figures](2026-12-24-spark-and-thread-ranks.md)). Java's memory clearing stops the game in the same way, but about once a second, not 100 times.
- **It is in every number of this report,** since it ran in every run up to 2026-12-24, 07:40.

Found through the [audit of work done every tick and frame](2026-12-24-tick-and-frame-audit.md), which read in spark's code that it asks every 10 ms.

## Flywheel's helpers

Late frames a minute over new land, by the load made beside the game:

| Busy threads beside the game | 0 | 2 | 4 | 8 |
|---|---|---|---|---|
| Late frames a minute | 7.9 | 6.3 | 29.2 | 236.8 |

And by the helpers' priority, beside eight busy threads:

| Priority | Over 50 ms a minute | Over 100 ms | Mean frame |
|---|---|---|---|
| 3 (Flywheel's own) | 244.9 | 138.5 | 36.9 ms |
| 5 | 6.9 | 1.9 | 17.2 ms |
| 7 | 0.6 | 0 | 17.0 ms |
| 10 | 1.9 | 0.6 | 17.1 ms |

Windows knows five steps for Java's ten priorities, so 3 and 4 are the same to it, as are 5 and 6, and 7 and 8. The 3 is a fixed number in Flywheel, with no setting. The server's long ticks were the same at every priority.

**The trial switch in the full pack** (Faetouched Fixes 1.22.0, 2026-12-24, all states in turn within one flight), late frames a minute:

| Place | As Flywheel has it | Helpers at priority 7 | No helpers |
|---|---|---|---|
| New land, no other load | 22.9 | not flown | 0 |
| New land beside eight busy threads | 293.1 | 1.6 | 11.0 |
| Create base of about 1,400 machines, no other load | 0 | 0 | 0 |

14 of the 17 late frames that were left beside the load stood mostly in spark's stops. Without helpers a frame at the base takes about 6% longer. The other places, the known reports and the repairs are in [Flywheel's hitches](2026-12-24-flywheel-hitches.md).

With shaders on a quiet computer the numbers were small in every state (0 to 4.2 a minute), and none of those late frames was blocked at the lock. The reason: with a shader pack on, Flywheel turns itself off and starts no helpers (`fell back from 'flywheel:indirect' to 'flywheel:off'` in the log). Three more minutes over new land with shaders had one late frame, one of spark's stops. The author's shaders are off.

## The Nether

One pair on a quiet computer, through a portal the player built, over the minute after:

| | Late frames | Longest | Blocked at Flywheel's lock |
|---|---|---|---|
| With Immersive Portals | 4 | 155 ms | 0 |
| Without | 19 | 470 ms | 12 |

Teleporting there gave 0 and 1. The frames of several seconds from midday, when the computer was busy, didn't come back.

## New land against made land

The same flight over land that didn't exist yet, and again once it did. Late frames a minute, three pairs on a busy computer:

| | New | Made |
|---|---|---|
| Pair 1 | 220 | 6 |
| Pair 2 | 209 | 20 |
| Pair 3 | 297 | 55 |

**It is the making of land, not the flying.** In pair 2 the computer was over the limit for the new half. On a quiet computer new land gave 0 to 21 late frames in each of six stretches of a minute; made land isn't measured there.

What worked beside the picture over new land, in processors of 16, at about 28 new chunks a second:

| Threads | Processors |
|---|---|
| World generation (C2ME's workers) | 3.0 to 4.4 |
| Streams Reflowing, looking for rivers | 1.6 to 1.9 |
| KubeJS's web server | 0.96 |
| JourneyMap's map tasks | 0.3 to 0.6 |
| Just Enough Structures, listing loot | 0.3 to 0.4 |

The drawing thread itself used 0.2 to 0.3 of a processor. The graphics card needed 2.7 to 3.3 ms a frame, and 6.2 with shaders. **Neither the drawing nor the card is what makes the picture late.**

## Memory

Java's collector (G1) over new land:

- **How often:** 68 to 103 pauses a minute, 0.9 to 1.5 seconds a minute together.
- **How long:** 16 to 19 ms in the middle. In 54 minutes of flight over 15 runs, 33 of 3,371 pauses took more than 34 ms, 4 more than 50 ms, and the longest 104 ms.
- **While a world opens** they are longer: 398 over 50 ms, and one thorough clearing of 0.7 to 0.8 seconds that a program asks Java for (`System.gc()`; who asks isn't known yet). A loading screen hides most of these.
- **Why so often:** the game makes 1.5 to 1.9 GB of short-lived data a second there, against 0.9 to 1.2 over made land.
- **What stays:** 3.5 GB after a thorough clearing. The heap grows to 6.1 to 7.4 GB.

A pause of 16 ms makes one frame about three times as long as usual at 120 pictures a second. It is no late frame here, though it may be felt as unevenness. Which mod makes the data isn't measured yet.

## How busy the computer is while the author plays

One evening's play with our builds and test servers stopped (2026-12-23, 21:42 to 22:13), counted every ten seconds from outside. Processors of 16:

| | Loading (3 minutes) | Play (29 minutes) | Most during play |
|---|---|---|---|
| The game | 7.4 | 2.8 | 4.7 |
| All other programs | 2.1 | 1.4 | 3.7 |
| Together | 9.6 | 4.2 | 7.9 |

- **The other programs:** the open Claude sessions took 0.4, short-lived programs without a name 0.3, Windows itself 0.2, Discord 0.1, the virus scanner 0.03 in play and 0.2 while loading.
- **Memory:** 3.8 GB free at the least, 4 to 4.5 GB most of the time.
- **With the builds stopped, the computer is quiet.** Of the loads made for the measuring, those of 0 and 2 busy threads fit such an evening. This afternoon other programs took 2.5 to 8.4.
- **It wasn't a test of new land.** Flying into new land, the game alone takes 10 to 12 processors in the scripted flights. That evening it never took 5 after loading.
- **Discord's clip recorder** was seen from 22:02 to the end, at 0.05 processors. It films the game with the graphics card, which this count doesn't show. Later that evening, beside another game, it took about a quarter of the card's drawing time.
- **The game alone can fill the computer in ordinary play too** (2026-12-25, 00:18 to 00:21). For three and a half minutes after a world was opened, the game took 10.4 processors on average and 13.7 at the most, all other programs 2.6. In half of those ten-second samples 14 or more of the 16 were busy. In the four quieter minutes afterwards the game took 3.2. Whether the land was new isn't in the game's log.
- Ten-second averages show the load, not the hitches.

## What is not the cause

- **Java clearing its memory:** in 54 minutes of flight 4 pauses were longer than 50 ms, one in 14 minutes. It is no cause of the long hitches, but it takes its share of the small ones (see "Memory").
- **Immersive Portals on entering the Nether**, on a quiet computer: the run with it was the smoother one. One pair.
- **The server thread's priority,** for late frames without a made load: six rounds within one flight showed no difference. Beside a load its low rank doubles the average tick ([figures](2026-12-24-spark-and-thread-ranks.md)).
- **The recorder:** it adds about 3.4% to the mean frame over new land.

## How far the numbers reach

- **Late frames here start at 50 ms.** Smaller stutter isn't counted, such as the uneven pictures that [the game's frame limit and vsync make together](2026-12-25-frame-limit-and-vsync.md).
- Two restarts of the same flight gave 21 and 41 late frames in two minutes. Small effects can't be read from separate runs, only from states in turn within one flight.
- The window was hidden. Whether that changes the numbers is not tested yet.
- The runs up to 20:36 had sound, the later ones are silent. They are not compared with each other.
- A part of a run counts only if the other programs stayed under the limit and more than 3 GB of memory was free.

## Kinds of solution worth looking into

- **Flywheel's helpers:** another priority, no wake-up through a lock, or fewer helpers. The author chose the higher priority (Faetouched Fixes 1.22.1).
- **The computer's load:** what runs beside the game, when, and at what priority. The game fills the processors by itself over new land, so world generation (C2ME's workers) belongs here too.
- **spark:** its background profiler off. Done.
- **ModernFix:** its lowering of the server thread off. Done.
- **JourneyMap:** writing map regions on its own thread, or fewer map layers.
- **KubeJS's web server:** switched off, or waiting properly for its next visitor.
- **Chunk waits on the server thread:** scripts and searches that ask only for chunks already there.

## Still open

- The stalls of 28 and 58 seconds from the morning, on a quiet computer and with tight memory.
- The second and third Nether pair, and the repeats of the restart runs.
- The visible window, and the hitch on returning to it with and without Dynamic FPS.
- New land with and without C2ME, Unium and Immersive Portals; world generation by mod.
- What takes the frame time while standing still, at the Create base, in a dense forest, beside many creatures and gases, and with EMI open.
- Which mod makes the short-lived data, whether a smaller or larger heap is smoother, start-up.
- How busy the computer is while the author flies into new land for longer.
- What Discord's clip recorder costs while Minecraft runs. The logs of the scripted runs don't show it, but they leave out programs this small.
