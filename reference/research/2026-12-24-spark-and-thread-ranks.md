# spark's stops and the ranks of the game's threads (measured, 2026-12-24)

What the pack gains without spark's background profiler, and with other ranks (priorities) for the game's threads. It belongs to the [performance profile](2026-12-23-performance-profile.md), which explains the words and the way of measuring. All flights are over new land, with every state in turn within one flight.

## In short

1. **spark's background profiler freezes the game when the computer is completely full.** Beside 16 busy threads the game stood still in stops for 99% of the time with it. Without it there were about 40 pictures a second.
2. **On a computer that is not full it costs the picture nothing that can be measured,** but it costs the world: beside 8 and 12 busy threads the average tick took 1.5 and 3 times as long with it.
3. **spark's stops and Flywheel's low helper threads seem to make the many late pictures together.** Each alone made few. That comes from separate flights and is not proved yet.
4. **C2ME's low rank for its land workers is right for this pack.** Raised, they made land faster and the picture worse.
5. **ModernFix's low rank for the server thread makes the average tick twice as long on a busy computer.** What raising it does to the picture is open.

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

Late pictures a minute beside 8 busy threads:

| | Flywheel's helpers low, as today | Raised |
|---|---|---|
| spark's profiler on, as today | 245 and 293 | 0, 0.6 and 1.6 |
| Off | 4.7 | 0 and 7.8 |

Only the corner "as today" is bad. A probable reason: spark halts every thread 100 times a second. Afterwards the threads with a low rank start again last, now and then while one of them holds the lock the drawing thread needs.

**Likely, not proved.** The four corners come from four flights. One flight with all four in turn is written (`scenes/cross.txt`) and waits for the computer.

## Other ranks for the game's threads

One flight, two rounds, spark's profiler off. "Low" is what the pack does today: ModernFix lowers the server thread and Minecraft's workers, C2ME its own workers, Flywheel its helpers.

| Beside 8 busy threads | Late pictures in 38 s | Average tick | Ticks over 50 ms | New chunks a second |
|---|---|---|---|---|
| Today | 3 | 15.9 ms | 45 | 23 |
| C2ME's workers at normal rank | 3 | 19.7 ms | 53 | 30 |
| Server thread and Minecraft's workers as without ModernFix | 1 | 7.3 ms | 1 | 24 |
| Flywheel's helpers raised | 0 | 15.6 ms | 42 | 23 |
| All of it | 1 | 7.4 ms | 0 | 31 |

| Beside 12 busy threads | Late pictures in 38 s | Average tick | Ticks over 50 ms | New chunks a second |
|---|---|---|---|---|
| Today | 4 | 16.2 ms | 21 | 10 |
| C2ME's workers at normal rank | 13 | 33.1 ms | 75 | 23 |
| Server thread and Minecraft's workers as without ModernFix | 7 | 8.4 ms | 3 | 11 |
| Flywheel's helpers raised | 2 | 15.6 ms | 46 | 12 |
| All of it | 10 | 6.3 ms | 3 | 17 |

On a quiet computer the states did not differ clearly (0 to 2 late pictures in 20 seconds each).

- **C2ME (`threadPoolPriorityPreset`):** its low rank does what its authors meant. Leave it.
- **ModernFix (`mixin.perf.thread_priorities`):** without its lowering the tick took half as long at both loads. The picture was better beside 8 threads and worse beside 12, by a few pictures each: too few to tell. A second flight in the opposite order is planned.

## Waits for unfinished land

These flights ran with the pack's scripts from before pull request 161. The gas script's search for fans then asked for land that was still being made, and the whole world waited for it: 40 times in the flight above, 108 seconds together, once for 11.8 seconds. That was 98% of all waiting for land in its long ticks. The author's game has had the mended script since 2026-12-24, 02:11. The tables leave these waits out, and later flights use the mended script.

What is left of such waits in 39 flights comes from Zombie Awareness (up to 5.3 seconds), Alex's Caves (0.8), and Minecraft's own steps for redstone, liquids and the ground under the player (up to 7.8 when a portal is passed).

## What stays unknown

- **Three pictures of 1.2 to 1.9 seconds** beside 12 threads. The drawing thread was ready to go on and got no processor. Java's stops lasted 85 ms at most in them, and in two of the three the world went on ticking. Of 684 pictures over 300 ms in 39 flights, 10 were like that, and 405 lay mostly in stops of the whole game.
- **Free memory was 2.1 to 2.9 GB,** below the limit of 3 GB this work set itself. All states of a flight had the same, so they can be compared with each other.
- **Everything here is one flight each.** Small differences mean nothing yet.

## What follows

1. **Turn spark's background profiler off.** Gain: no freeze on a full computer, faster ticks on a busy one. Price: spark can no longer show what happened before somebody asked. Effort: one line in `config/spark/config.json`. How sure: high.
2. **Raise Flywheel's helpers for good.** The switch is in Faetouched Fixes. How sure: high.
3. **Take ModernFix's lowering out,** if the second flight does not make the picture worse. Effort: one line. How sure: high for the tick, open for the picture.
4. **Leave C2ME as it is.**
