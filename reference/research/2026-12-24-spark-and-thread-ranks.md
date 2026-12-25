# spark's stops and the ranks of the game's threads (measured, 2026-12-24)

What the pack gains without spark's background profiler, and with other ranks (priorities) for the game's threads. It belongs to the [performance profile](2026-12-23-performance-profile.md), which explains the words and the way of measuring. All flights are over new land, with every state in turn within one flight.

## In short

1. **spark's background profiler freezes the game when the computer is completely full.** Beside 16 busy threads the game stood still in stops for 99% of the time with it. Without it there were about 40 pictures a second.
2. **On a computer that is not full it costs the picture nothing that can be measured,** but it costs the world: beside 8 and 12 busy threads the average tick took 1.5 and 3 times as long with it.
3. **spark's stops and Flywheel's low helper threads make the many late pictures together.** With both, 218 late pictures in 40 seconds. Without the one, 2. Without the other, 4. Without both, none. Proved in one flight.
4. **C2ME's low rank for its land workers is right for this pack.** Raised, they made land faster and the picture worse.
5. **ModernFix's low rank for the server thread makes the average tick two to six times as long on a busy computer.** Three flights agree. Taking it out made the picture no worse.

## spark's profiler on and off

Late pictures are those over 50 ms. "In stops" is the share of the time in which spark had the whole game halted, from Java's own log.

| Busy threads beside the game | Late, on | Late, off | In stops, on | Longest stop |
|---|---|---|---|---|
| 0 | 4 in 87 s | 2 in 87 s | 1% | 12 ms |
| 8 | 0 in 46 s | 6 in 46 s | 6% | 15 ms |
| 12 | 6 in 46 s | 6 in 47 s | 16% | 37 ms |
| 16 | 7 pictures in 61 s | 568 pictures in 14 s | 99.7% | 5.9 s |

The last row counts all pictures, not the late ones: a rate of late pictures a minute says nothing about a game that stands still for a minute.

| Busy threads | Average tick, on | Off | Ticks over 50 ms, on | Off |
|---|---|---|---|---|
| 0 | 9.3 ms | 9.0 ms | 2 | 3 |
| 8 | 31.9 ms | 21.5 ms | 156 | 69 |
| 12 | 57.2 ms | 19.5 ms | 95 | 28 |

The ticks are without the waits for unfinished land (see below).

**Whom the stops waited for** on the full computer, in 1,275 stops over 20 ms: Flywheel's helpers 1,695 times, C2ME's workers 894, Minecraft's own workers 360, the server thread 269, the light threads 234. All of these have a lowered rank. A thread that Windows has put aside can't halt before it gets a processor again, and those with a low rank get one last.

**Single pictures of 40 to 67 seconds** came up in that flight. So spark is a likely cause of the stalls of 28 and 58 seconds that a session saw on the morning of 2026-12-23. It is not proved: Java's log of its stops was off then.

## Do the hitches need both?

Yes. One flight (`scenes/cross.txt`) had all four cases in turn, in changing order: four times 10 seconds each beside 8 busy threads, twice 12 seconds each without them.

| spark's profiler | Flywheel's helpers | Late beside 8 busy threads (40 s) | Longest | Late on a quiet computer (24 s) | Longest |
|---|---|---|---|---|---|
| on | low | 218 | 643 ms | 13 | 444 ms |
| on | raised | 4 | 91 ms | 0 | |
| off | low | 2 | 93 ms | 1 | 77 ms |
| off | raised | 0 | | 0 | |

All four blocks of the first case were bad (62, 61, 45 and 50 late pictures), and no other block had more than 3. A probable reason: spark halts every thread 100 times a second. Afterwards the threads with a low rank start again last, now and then while one of them holds the lock the drawing thread needs.

**Of the three late pictures left with spark off, none waited for Flywheel:** JourneyMap wrote a map region (93 ms), Immersive Portals asked for the free memory (77 ms), and one was a short wait of unknown cause (53 ms).

**Beside 16 busy threads** raised helpers don't help: with spark on, the game drew 4 pictures in 23 seconds. Of the blocks meant to be without spark only one was: the others still held stops asked for before, because the game stood too still to take the command. That one drew 381 pictures in 10 seconds, with one stop of 3.7 seconds.

## Other ranks for the game's threads

Two flights in opposite order, two rounds each, spark's profiler off. "Low" is what the pack does today: ModernFix lowers the server thread and Minecraft's workers, C2ME its own workers, Flywheel its helpers. Two figures in one cell are the two flights.

| Beside 8 busy threads | Late pictures, 38 s each | Average tick, ms | Ticks over 50 ms | New chunks a second |
|---|---|---|---|---|
| Today | 3, 3 | 15.9, 12.8 | 45, 36 | 23, 16 |
| C2ME's workers at normal rank | 3, 6 | 19.7, 25.8 | 53, 70 | 30, 29 |
| Server thread and Minecraft's workers as without ModernFix | 1, 2 | 7.3, 4.6 | 1, 0 | 24, 19 |
| Flywheel's helpers raised | 0, 1 | 15.6, 12.1 | 42, 35 | 23, 17 |
| All of it | 1, 16 | 7.4, 6.8 | 0, 0 | 31, 27 |

| Beside 12 busy threads | Late pictures, 38 s each | Average tick, ms | Ticks over 50 ms | New chunks a second |
|---|---|---|---|---|
| Today | 4, 6 | 16.2, 22.2 | 21, 81 | 10, 6 |
| C2ME's workers at normal rank | 13, 9 | 33.1, 44.0 | 75, 64 | 23, 13 |
| Server thread and Minecraft's workers as without ModernFix | 7, 4 | 8.4, 3.9 | 3, 1 | 11, 11 |
| Flywheel's helpers raised | 2, 0 | 15.6, 19.7 | 46, 50 | 12, 9 |
| All of it | 10, 12 | 6.3, 6.5 | 3, 1 | 17, 22 |

On a quiet computer the states had 0 to 3 late pictures in 38 seconds each.

- **C2ME (`threadPoolPriorityPreset`):** its low rank does what its authors meant. Raised, its workers made 31 late pictures where today has 16, and longer ticks. Leave it.
- **ModernFix (`mixin.perf.thread_priorities`):** without its lowering the tick took between half and a sixth of the time, at both loads and in both flights. The picture stayed the same: 14 late pictures against 16.
- **Flywheel's helpers:** 3 late pictures against 16. The drawing thread waited for the helpers in 6 of the 16 (58 to 229 ms), and in none of the 3. So raising them helps a little without spark too.
- **A possible price of raised helpers:** on a quiet computer the average tick was 2.0 to 3.6 ms longer in all three flights that tell (8 to 12 ms today). The world kept its 20 ticks a second.

### ModernFix's switch with raised helpers

A third flight took the state these figures speak for: Flywheel's helpers raised by Faetouched Fixes 1.22.1 itself, C2ME and spark as the pack has them, and ModernFix's lowering in and out in turns, four blocks of 12 seconds each at every load. What counts as proof was settled beforehand: a tick at least a third shorter at both loads, at most five more late pictures, and no clearly longer stop.

| Beside | ModernFix's lowering | Late pictures, 46 s | Longest | Average tick, ms | Ticks over 50 ms |
|---|---|---|---|---|---|
| 12 busy threads | in | 14 | 1,353 ms | 22.5 | 62 |
| 12 busy threads | out | 5 | 131 ms | 7.0 | 3 |
| 8 busy threads | in | 0 | | 12.1 | 35 |
| 8 busy threads | out | 1 | 60 ms | 5.1 | 2 |
| nothing | in | 0 | | 11.5 | 3 |
| nothing | out | 0 | | 9.9 | 2 |

All three points are met. That there were fewer late pictures without the lowering is no proof that it helps the picture: two stops of 0.6 and 1.4 seconds fell into one block. ModernFix's jar shows that the switch covers exactly these two ranks. The flight set them through the test driver, not through the switch. At least 6.1 GB of memory was free.

## Waits for unfinished land

These flights ran with the pack's scripts from before pull request 161. The gas script's search for fans then asked for land that was still being made, and the whole world waited for it: 40 times in the flight above, 108 seconds together, once for 11.8 seconds. That was 98% of all waiting for land in its long ticks. The author's game has had the mended script since 2026-12-24, 02:11. The tables leave these waits out, and later flights use the mended script.

What is left of such waits in 39 flights comes from Zombie Awareness (up to 5.3 seconds), Alex's Caves (0.8), and Minecraft's own steps for redstone, liquids and the ground under the player (up to 7.8 when a portal is passed).

## What stays unknown

- **Three pictures of 1.2 to 1.9 seconds** beside 12 threads. The drawing thread was ready to go on and got no processor. Java's stops lasted 85 ms at most in them, and in two of the three the world went on ticking. Of 684 pictures over 300 ms in 39 flights, 10 were like that, and 405 lay mostly in stops of the whole game.
- **Free memory was 2.1 to 2.9 GB,** below the limit of 3 GB this work set itself. All states of a flight had the same, so they can be compared with each other.
- **Everything here is one or two flights.** Small differences mean nothing yet.

## What follows

1. **spark's background profiler off.** Done (pull request 262). Price: spark can no longer show what happened before somebody asked.
2. **Flywheel's helpers raised for good.** Decided by the author and built (Faetouched Fixes 1.22.1, pull request 341). It matters most whenever a profiler runs again.
3. **ModernFix's lowering out.** Decided by the author ("Yes, once proven") and done: `mixin.perf.thread_priorities=false` in `config/modernfix-mixins.properties`. How sure: high for the tick, fair for the picture. Nothing is known about computers with fewer processors.
4. **C2ME stays as it is.**
