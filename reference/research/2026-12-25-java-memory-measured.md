# Java's memory clearing, measured: two settings for G1, and why not ZGC (2026-12-25)

What came of proposals 1 and 2 of the [memory research](2026-12-24-java-memory.md), measured with the pack in a hidden client. Nothing was changed in the author's game. Written by claude-code/claude-opus-5-6.

## In short

1. **Add `-XX:MaxTenuringThreshold=1` to the Java arguments.** The usual stop for memory over new land falls to 8 ms (15 ms as installed, 18 and 21 with the new Fixes). At 60 Hz, 32 pictures a minute are missed there instead of 52 to 67, and Windows keeps 1.5 to 2 GB more free.
2. **Add `-XX:-G1UseAdaptiveIHOP -XX:InitiatingHeapOccupancyPercent=65` too.** The long stops of 30 ms and more fall from 11 to 2 a minute. At 60 Hz, 14 pictures a minute are missed over new land instead of 32 and 33. It takes about 2 GB more memory ([the second setting](#the-second-setting)).
3. **Don't switch to ZGC.** It is the smoothest over new land, but in one of its two starts it ran out of its 12 GB while the world opened, and in the other it left Windows 2 GB.
4. **Java's clearing is most of the steady small stutter.** Over new land ZGC, which hardly stops the game, missed 4 pictures a minute where G1 missed 35 and 48.
5. **Two mods asked for a third of the memory.** Faetouched Fixes 1.27.0 mends both ([what it gains](../../fixes/docs/less-memory.md)).

## The line for Prism

Edit the instance, Settings, Java, Java arguments. The memory sizes stay as they are (512 and 12,000 MB).

```
-XX:+UseCompactObjectHeaders -XX:+UnlockDiagnosticVMOptions -XX:-ReduceAllocationMerges -XX:MaxTenuringThreshold=1 -XX:-G1UseAdaptiveIHOP -XX:InitiatingHeapOccupancyPercent=65
```

`MaxTenuringThreshold=1` is in the author's instance since 2026-12-25, the last two are not. What follows is about that first option:

- **Gain:** the table below.
- **Risk: low.** It is an ordinary, documented option of the collector already in use. It changes when memory is moved, not what the game computes. Memory that lives for more than two stops is cleared later, by Java's background rounds: they came 11 times a minute, against 9 and 10 without the option and 12 and 13 as installed. No stop of the whole memory (`Pause Full`) came in any flight.
- **Undo:** remove the option and start again.
- **Not measured:** an evening's play. The flights last six minutes. Snag's page and its table in `logs/snag/` show after a session whether late pictures by memory stay rare.

## The figures

The same flight each time, at the author's settings (view distance 16, simulation 12, no frame limit, vsync off): 80 seconds over new land, 50 back over it, 20 standing still, then known and new land beside 12 busy threads. Two figures are two flights.

| | G1, as installed | with Fixes 1.27.0 | and the option | ZGC, without the fixes |
|---|---|---|---|---|
| Missed pictures a minute at 60 Hz, new land | 35, 48 | 67, 52 | **32** | 4 |
| the way back | 80, 68 | 59, 66 | **42** | 49 |
| standing still | 33, 30 | 33, 39 | **24** | 12 |
| full computer, known land | 243, 163 | 154, 265 | **74** | 153 |
| full computer, new land | 215, 40 | 40, 84 | **41** | 166 |
| Pictures over 20 ms a minute, new land | 45, 56 | 82, 83 | **31** | 3 |
| the way back | 88, 79 | 49, 38 | **19** | 19 |
| Missed at 120 Hz, new land | 195, 214 | 276, 271 | **179** | 126 |
| the way back | 403, 312 | 228, 229 | **199** | 481 |
| New chunks a second, new land | 48, 45 | 77, 77 | **74** | 51 |
| Java's memory at its largest, GB | 7.1, 6.7 | 7.8, 9.2 | **6.8** | 12.0 |
| Windows' least free memory, GB | 4.9, 5.9 | 4.7, 4.2 | **6.3** | 2.0 |
| Starts that reached the world | all | all | all | 1 of 2 |

- **How sure:** one flight with the option against two without it, which agree. The stops' length is certain (85 of them over new land in each flight). On the full computer two flights of the same thing differ by up to a factor of five, so read those rows as "not worse".
- **Pictures over 50 ms** are 0 to 6 a minute (up to 21 on the full computer), too few to compare. Their causes are [others](../../knowledge/technical/hitches.md).
- **Between 8 and 17 ms** there are more pictures with the fixes than without, because land comes in 1.6 times as fast. A 60 Hz screen doesn't show them.

## Why the option helps

A stop of G1 is mostly copying: 15 of 17 ms go into moving the memory still in use out of the new part. How much new memory there was hardly matters: 280 MB took 16 ms, 2,300 MB took 17. So a shorter target (`MaxGCPauseMillis`) would bring more stops, not shorter ones.

What gets copied is the same memory again and again. Java's own table of ages over new land, the middle of 92 stops:

| Survived stops | Memory |
|---|---|
| 1 | 26 MB |
| 2 | 17 MB |
| 3 | 16 MB |
| 4 to 12 | 14 falling to 10 MB each |

What outlives two stops mostly stays, yet G1 copies it up to 12 times before it moves it to the old part. With the option it moves after the first copy: 56 MB copied at a stop instead of 184.

## The extra late pictures over new land

Fixes 1.27.0 brought about a fifth more late pictures a minute over new land. Sorted by length, in the same flights (two figures are two flights):

| Late pictures a minute, new land | as installed | with Fixes 1.27.0 | and the option |
|---|---|---|---|
| Over 16.7 ms: a 60 Hz screen misses at least one | 94, 85 | 90, 96 | **37** |
| of these, by Java's memory | 86, 76 | 73, 82 | 20 |
| 8 to 16.7 ms: only a faster screen shows them | 124, 153 | 199, 266 | 264 |

- **The long ones did not get more.** Each stop got longer (18 and 21 ms instead of 15), because more land was in use and got copied; there were slightly fewer stops. The option takes care of them.
- **The short ones did.** Most are pictures that also carry one of the game's 20 steps a second: with 1.6 times the land arriving, more of those steps take 8 ms. No mod stands out in them; the largest line with a name is Sodium's choice of what is in view. With the option some former stops land in this row too, about 70 a minute.
- **Nothing to mend for a 60 Hz screen.** On a screen of 120 Hz or more this row would be the next thing to look at.

## The second setting

With the first option, only 1 usual stop a minute is over 14 ms. The long ones are G1's "mixed" stops, one after each background round. The rounds followed each other without a break: Java starts one when about 45% of the memory it holds is in lasting use, and it held little (3.8 GB of 6.8 to 7.2). `-XX:-G1UseAdaptiveIHOP -XX:InitiatingHeapOccupancyPercent=65` starts a round at 65%, always.

| | the first option alone | and the second setting |
|---|---|---|
| Background rounds a minute, whole flight | 11.3, 10.5 | **1.3** |
| "Mixed" stops a minute, and their usual length | 11.1, 10.5 of 30 ms | **2.4** of 40 ms |
| Missed pictures a minute at 60 Hz, new land | 32, 33 | **14** |
| the way back | 42, 26 | **16** |
| standing still | 24, 9 | 36 |
| full computer, known land | 74, 237 | **12** |
| full computer, new land | 41, 37 | **25** |
| Longest stop, new land, ms | 41, 51 | 52 |
| the way back | 50, 49 | **23** |
| standing still | 30, 29 | 56 |
| full computer, new land | 85, 34 | **28** |
| Java's memory at its largest, GB | 6.8, 7.2 | 8.9 |
| Windows' least free memory, GB | 6.3, 6.6 | 4.9 |

- **Standing still is not worse, it is too short to tell:** in those 20 seconds two single pictures make all 36, a map picture by JourneyMap (156 ms) and one long stop (56 ms). Late pictures fell there too, 39 and 39 a minute to 15.
- **Long stops are rarer, not shorter.** Each has more to clear.
- **Risk: low to middling.** Both are ordinary, documented options. Java holds about 2 GB more, so a computer that is already full of other programs feels it first. Should lasting use ever pass 65%, the rounds come back to back again, as without the setting. No `Pause Full` came.
- **How sure:** one flight against two that agree over new land. The rounds and long stops are far outside of what the flights differ by; the rows on a full computer are not.

## What is left

What a 60 Hz screen still shows with both, a minute: 28 late pictures over new land, 8 on the way back, 12 standing still.

**JourneyMap writes a map picture on the drawing thread:** single pictures of 36 to 220 ms, 4 or 5 in the five minutes of each flight, in every flight at about the same places. It is the largest hitch that can be seen. When a map square is left behind, it writes four pictures of it in a row: day, night, topography and biomes. Its code may not be read, so there is no mend for Faetouched Fixes.

**Two of its layers off does not cure it** (`mapTopography` and `mapBiome`, one flight). It wrote only day and night, and the hitches stayed: 102, 120 and 159 ms, and a short one of 36. All writing together took 374 ms, against 379 to 719 in seven flights with the layers on. At best that is a little less, for two kinds of map lost.

## ZGC, and why not

Line: `-XX:+UseZGC -XX:SoftMaxHeapSize=8g` and the other options as today.

- **It ran out of memory.** At the first start BCLib was reading all of the world's files to apply its one-time fixes. Java's memory went from 7 to 12 GB in three seconds, faster than ZGC cleared it, and the game stayed on the loading screen ("Ran out of memory trying to read level data"). G1 held at most 4.9 GB at the same point. A world already fixed probably doesn't go through this (not tried); an old copy, or a world after an update of BCLib, does.
- **It takes far more.** ZGC can't shorten Java's pointers, and it clears beside the game, so memory must be there in advance: all 12 GB, with 2 GB left to Windows.
- **On a full computer it falls behind:** 460 waits for memory, up to 1.2 s for the drawing thread and 3.3 s for a helper thread.
- **Small late pictures rise:** by Snag's rule 479 a minute over new land instead of 210 and 245, nearly all of 8 to 12 ms.

It may be worth another look with more memory in the computer.

## Who asks for the memory

Without the fixes the game asked for 2.8 GB a second over new land, 3.4 on the way back and 1.1 standing still. With them, 3.3 (for nearly twice the land), 2.3 and 0.85. The largest askers left, by the topmost mod in the call:

| New land | The way back | Standing still |
|---|---|---|
| Better Caves 17% | JourneyMap 22% | Just Enough Structures 16% |
| JourneyMap 14% | Sodium 17% | JourneyMap 12% |
| Lithostitched 9% | More Culling 13% | EMI 8% |
| C2ME 9% | Streams Reflowing 5% | KubeJS's web server 7% |

None stands out as the first two did. Fewer requests bring fewer stops, not shorter ones, so this comes after the option.

## How it was measured

`prototypes/performance/scenes/collectors.txt` and `allocations.txt`, read with `collectors.js`, `g1-stops.js` and `JfrReport.java` (the ages: `jfr print --events jdk.TenuringDistribution`); the options go in with `run.js --jvm`. Late pictures by Snag's rule: longer than 8 ms and than twice the middle one of the 63 before. A picture is missed when a refresh of the screen gets no new one. The flight "as installed" has the mods of 2026-12-25 with Fixes 1.26.0, once as 1.27.0 with both fixes switched off. All later flights have the same 284 jars, the author's of 2026-12-23 with Fixes 1.27.0 and the suite of the morning of 2026-12-25. They are not the 290 of that day's install: seven suite mods are older there, and Cotter, Effluvia, Hand and Hearth, Helve, Nock and Pollard are missing. While the flight with the second setting was still loading, another session compiled for 9 seconds; that ended 13 seconds before the first measured part. One G1 flight and one ZGC flight of the plan are missing: another session's program needed 2.1 GB, and the failed start.

**Not checked:** the mods of the install of 2026-12-25, a long session, a large base, shaders, view distances above 16, and the option without the fixes.
