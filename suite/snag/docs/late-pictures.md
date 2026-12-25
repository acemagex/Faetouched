---
title: "How Snag Sees Late Pictures"
summary: "The small steady stutter: when a picture counts as late, how its extra time is split into causes, what stays unknown, the list for scripts, and what recording costs."
kind: reference
status: active
updated: 2026-12-25
covers:
  - suite/snag/src/main/java/dev/acemagex/snag/look/Pace.java
  - suite/snag/src/main/java/dev/acemagex/snag/look/Cycles.java
  - suite/snag/src/main/java/dev/acemagex/snag/judge/Split.java
  - suite/snag/src/main/java/dev/acemagex/snag/judge/Stutter.java
  - suite/snag/src/main/java/dev/acemagex/snag/judge/StutterPage.java
  - suite/snag/src/main/java/dev/acemagex/snag/Tape.java
depends_on:
  - suite/snag/docs/index.md
  - suite/snag/docs/how-it-judges.md
---

# How Snag Sees Late Pictures

A game that draws 200 pictures a second and holds one of them up for 25 ms looks choppy, and no picture in it is a standstill. One late picture says little. A few hundred, added up, say what makes the game stutter. [Standstills](how-it-judges.md) are judged one by one; late pictures are split and added up.

## When a Picture Is Late

A picture runs from one `RenderFrameEvent.Post` to the next, since right after that event it is handed over. It is late when it took **more than twice as long as the middle one of the 63 before it, and longer than 8 ms**. So a steady 60 a second is never late, however slow, and neither is a jump from 3 to 6 ms, which no screen shows.

Beside that Snag counts, second by second, how often a screen of **60, 120 and 144 Hz** would have had no new picture to show. That is plain arithmetic on an even grid of refreshes. The real screen's own moments aren't known to it, so over a few pictures the count can be off by one, and over a minute it isn't. With vsync on, or on a screen that follows the game's pace, the count means nothing: the pictures come at the screen's own moments then, and a jitter of 0.3 ms already counts as a miss.

Loading screens and the time in which another window is in front stay out of the sums, but not out of the list.

## Where the Extra Time Went

The extra time is the picture's length less the usual one. It is split, never guessed at, and the parts always add up:

1. **Java's stops**, for its memory or for a profiler: Java counts them itself, to the microsecond.
2. **How long the thread ran:** Windows counts each thread's processor cycles (`QueryThreadCycleTime`, a quarter of a microsecond to ask). Java's own figure comes in steps of 16 ms and says nothing about a picture of 20.
3. **What the looks showed:** from 1.25 times the usual time on, at least 4 ms, the watcher looks at the thread every one to two milliseconds. A look says whose code ran, or what was waited for: a lock and its holder, another thread, the disk, the graphics driver. It stands for 4 ms, or three planned steps between looks, at most: what lies further from any look was seen by nobody.

| The page says | When |
|---|---|
| The game's own work | It ran, and a look saw whose work it was |
| It ran, and nobody saw with what | It ran while no look was near |
| Waiting for another part of the game | The looks show a lock or a wait |
| Java clearing its memory; a stop of the whole game | Java counted it |
| The graphics card or its driver | The looks show a call into the driver, whether it ran there or slept |
| Held up in a call to Windows or a library | The looks show a call that leaves Java, and it did not run |
| The disk | The looks show a file being read or written |
| It had work to do and did not run | The looks show it at work in Java, or giving its turn away after a picture, and it did not run: no free processor, or held up inside Java or Windows (memory that has to be fetched, for one). Also when the watcher itself wanted to look and wasn't woken: it has the highest rank, so no processor was free |
| Unknown | It did not run, and no look shows why |

A mod's name stands only beside time in which a look saw it. A cause counts as the main one of a picture when it fills at least half of the extra time; otherwise the page says "several of these together". A look can't tell whether a thread that Java calls running really runs. So when it ran for less time than the looks show it busy, the missing time goes first to calls that leave Java, which can sleep, and only then to work in Java, which can't.

The page gives each cause two shares. **The first counts only what the player's screen shows late**, and the table is sorted by it: a picture of 9 ms is late at 250 a second, but a screen of 60 never shows it, while one of 40 ms leaves it without a new picture once or twice. The second is the share of all extra time. The line `/snag` writes in the chat goes by the first.

Each picture has three parts, and the page says into which the extra time fell: moving things along (the client's tick, 20 times a second), drawing, and what lies between two pictures (handing one over, small tasks).

## How Well It Sees

From two flights of the full pack at the author's settings (no limit, no vsync, view distance 16), beside a second recorder that measures every frame:

- It listed 633 of the 721 late pictures of ordinary play in the same place. Of the others, 57 lie within a tenth of the limit, where the two clocks differ by a hair, and 23 are the same standstill cut into pictures at another moment. Eight are missing; the six of them in the second flight took 9 to 10 ms.
- All 48 planted hitches of 12 to 25 ms (own work, a lock, a wait, a file, the graphics card, a call to Windows) got their right cause as the main one, with 74 to 80% of their extra time.
- In ordinary play 0 to 3% of the extra time stayed unknown. In another 3 to 18% it is only known that the thread ran.
- With every processor taken (64 threads of the highest rank, planted twice), all 19 pictures of 8 to 25 ms were named as "no free processor". Of the eight longer than that, two were; four stayed unknown and two went to its own work. Two recorders cut such a standstill into different pictures: there the count is no use, only the sum.

## What Recording Costs

The same stretch of known land, eight times ten seconds with Snag on and off in turns, at 530 to 690 pictures a second:

| | Snag on | Snag off |
|---|---|---|
| The middle picture | 1.36 ms | 1.36 ms |
| The average picture without a stop for memory | 1.70 ms | 1.60 ms |
| Late pictures a second without a stop for memory (four turns) | 2.8, 0.7, 2.8, 0.1 | 2.3, 0.9, 1.3, 0.2 |

Laid side by side, each turn with Snag has a slightly longer average picture than the one without it next to it: 0.01, 0.04 and 0.07 ms, and once 0.27 ms, in ten seconds in which three were slow. Whether Snag had a part in those three seconds is not known. So it costs up to some 4% of the pictures where nothing limits them, and next to nothing at 60 a second. Late pictures don't follow it: there were more of them with Snag in two pairs and fewer in two.

## What It Can't Say

- **The first 4 ms** of a late picture are never looked at. What the thread did in them is known only as "ran" or "did not run".
- **What the graphics card does after a picture is handed over.** When the card is the slow one, the thread waits for it a little later, and that wait is seen; how the finished picture reaches the screen isn't.
- **Pictures that come thick and fast:** looks at pictures younger than 50 ms may take one hundredth of the time at most. Where every other picture is late, some are not looked at.
- **A computer filled to the brim:** the watcher then gets no processor either. Where it could note that itself, the page says so; the rest of such a standstill stays unknown.
- **Off Windows** there is no exact figure for a short time. What no look saw is then unknown.

## The List

Beside each page lies `logs/snag/<start>.tsv`: one line a second (`S`, with Java's used and reserved memory at the end), one for each late picture with its parts (`L`), and remarks (`#`), among them the settings that decide how even pictures can be. The first two lines name the columns. It holds no names of players, worlds or places. The newest 10 stay, each at most 60 MB: many hours of ordinary play, or some half an hour in which every other picture is late. `prototypes/performance/stutter.js` lays it beside another recorder's frames.
