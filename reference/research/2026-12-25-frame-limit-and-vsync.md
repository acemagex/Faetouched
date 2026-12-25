# The game's frame limit and vsync at once (measured, 2026-12-25)

Whether the steady small stutter comes from two limiters that work at the same rate. It belongs to the [performance profile](2026-12-23-performance-profile.md), which explains the way of measuring.

The author, after playing with the fixes for the large hitches: "the pack feels less hitchy. I am still noticing pretty frequent stutter though, quite constant." Their settings: `maxFps:60` and `enableVsync:true`, on screens that run at 60 Hz.

## In short

1. **With both limiters, the pictures leave the game unevenly.** 11 to 22% of them came clearly too early or too late, against 1 to 3% with vsync alone. That held in all four rounds.
2. **The setting to try is Max Framerate "Unlimited" with VSync on.** The game still makes 60 pictures a second, since vsync holds it there.
3. **A count of late frames can't see this.** It starts at 50 ms, and a missed refresh is a picture of about 33 ms.
4. **Whether it is the stutter the author sees isn't shown.** A hidden window puts nothing on a screen. The author can tell in a minute of flying.

## The comparison

One flight (`limits1`, 422 seconds, no failed step), four states in turn, four rounds of ten seconds each, over the same land, after two flights over it to warm up. View distance 12, no shaders, a hidden window of 1920x1080, spark's profiler off, no made load. Other programs took 10 to 20% of the processor just before the start, and the first round was the busiest one for all four states.

| | 60 and vsync (the author's) | Vsync alone | 60 alone | Neither |
|---|---|---|---|---|
| Pictures handed over unevenly | 11.2, 12.3, 15.4, 21.9% | 3.4, 1.2, 0.8, 1.8% | 41.3, 30.4, 27.9, 16.6% | - |
| Pictures a second missing from 60 | 0.90, 0.38, 0.47, 0.53 | 0.20, 0, 0, 0 | 0.92, 0.60, 0.49, 0.50 | - |
| Pictures of 20.8 ms or more, a second | 1.30, 0.20, 0.70, 0.60 | 0.70, 0.30, 0.10, 0.40 | 0.60, 0.30, 0.30, 0.20 | 0.50, 0.90, 0.20, 0.20 |
| Pictures a second | 59.4 | 59.9 | 59.4 | 307 |

"Unevenly" means less than 14 ms, or 19 ms and more, after the picture before. `pace.js` makes the table.

- **The first two rows carry the finding.** Each round of vsync alone is better than every round of both. The third row points the same way in three rounds of four, and its counts are small (28 against 15 pictures in 40 seconds).
- **An older flight shows the same for the author's setting:** in eight quiet rounds of `final1`, 13 to 27% uneven and 0.95 to 1.63 pictures a second missing.
- **Most of the long pictures were not work.** With both limiters, 23 of the 28 had short work: the time went into the two waits.
- **The limit alone is no way out.** It isn't in step with the screen at all, and pictures can tear.
- **How the two waits disturb each other isn't shown.** The game's limit overshoots by only 0.007 ms, which is too little to explain it by a slow drift against the screen.

## A faster screen

Both screens list 100, 120 and 144 Hz. A hidden client can't show these rates, so this is worked out from the rounds without limits.

| | 60 Hz | 120 Hz | 144 Hz |
|---|---|---|---|
| What a missed refresh costs | 16.7 ms | 8.3 ms | 6.9 ms |
| Pictures whose work takes longer than a refresh, in this flight | 0.1 to 0.3% | 0.2 to 1.6% | 0.4 to 3.3% |
| The same with the inventory and EMI open (`costs2`, view distance 8) | not worked out | 12% | 25% |

- **120 is the better first try.** It halves the cost of a miss and leaves more room than 144.
- **The price is work.** Twice the pictures need more of the drawing thread and the graphics card. That can hurt while new land fills the processors, and with shaders on. Neither is measured.

## What to do

| | Gain | Risk | Effort |
|---|---|---|---|
| 1. Max Framerate "Unlimited", VSync on | Even pictures at 60 | Low: one setting, taken back at once | A minute, by the author |
| 2. After that, the screen at 120 Hz | A miss costs half | More work for the processor and the graphics card | A minute in Windows, by the author |

## Not checked

- What reaches the screen, and whether Windows shows a visible window's pictures otherwise than a hidden one's.
- New land that is still being made, a busy computer and shaders, in these four states.
- Other causes of small stutter: the server's ticks, Java's pauses of 16 ms, and what other programs take of the graphics card during play.
