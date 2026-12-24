# Java memory and garbage collectors on Java 25 (research, 2026-12-24)

The author's point: "Java memory settings and garbage collectors for big packs on java 25". Nothing was changed. No game, server or build ran for this page. Written by claude-code/claude-sonnet-5-6.

## In short

1. **Garbage collection does not cause the long hitches.** It does cost frames: over new land the game pauses for 16 to 25 ms more than once a second.
2. **ZGC is the one change that could remove those pauses.** It is untested here, and it needs more memory and processor time.
3. **Compact object headers, which the instance has on, have a known wrong-result bug on Java 25** that only Java 27 fixes.
4. **The heap size is fine.** A bigger or pre-touched heap is more likely to hurt, because memory is tight.

## Today

Temurin 25.0.5.1, 12,000 MB heap limit (512 MB at the start), collector G1 (the default), and `-XX:+UseCompactObjectHeaders -XX:+UnlockDiagnosticVMOptions -XX:-ReduceAllocationMerges` ([dev loop](../../knowledge/guides/testing/dev-loop-and-author-checks.md); `instance.cfg`, untracked). The computer has 8 cores (16 threads), 31 GB of memory, Windows 11.

### Measured

From the performance session's scripted runs of 2026-12-23 (hidden client, the author's settings and these arguments, no Create base in view, two to three runs each). Its profile page is `reference/research/2026-12-23-performance-profile.md` on branch `claude/performance-profiling-1fbfee`, not yet on `main`; the figures below also came from that session's message of 2026-12-24.

| | Over new land |
|---|---|
| Memory allocated | 1.5 to 1.9 GB a second (0.9 to 1.2 over made land) |
| Collections | 68 to 103 a minute |
| Pause time | 0.9 to 1.5 s a minute |
| Young collection, median | 16 to 19 ms |
| Mixed collection, median | 21 to 25 ms |
| Longest pause while flying | 47 ms (96 to 148 ms in whole runs with loading) |
| Kept after a mixed collection | 3.5 GB |
| Heap grows to | 6.1 to 7.4 GB |

A frame at 60 fps lasts 16.7 ms, so each of these pauses very likely costs at least one frame. Frames between 20 and 50 ms have not been sorted by cause, so how much of the unevenness is Java's memory cleaning is not known. Frames over 50 ms are mostly Flywheel's helper threads and JourneyMap.

## The collectors

| | G1 (today) | ZGC | Shenandoah, generational |
|---|---|---|---|
| Turned on with | nothing | `-XX:+UseZGC` | `-XX:+UseShenandoahGC -XX:ShenandoahGCMode=generational` |
| Pauses | stop the game, milliseconds and up | under 1 ms is the design goal ([JEP 439](https://openjdk.org/jeps/439)) | mostly while the game runs ([JEP 521](https://openjdk.org/jeps/521)) |
| Processor use | in the pauses, plus some beside the game | more beside the game; "at the cost of some throughput" ([Oracle](https://docs.oracle.com/en/java/javase/25/gctuning/available-collectors.html)) | more beside the game |
| Memory | least | more: no compressed pointers (seen on this Java) | about as G1 |
| When it can't keep up | a long or full collection | the allocating thread waits | a fallback collection that stops the game |

All three start on the installed Java, each with compact object headers. ZGC has only its generational form on Java 24 and later ([JEP 490](https://openjdk.org/jeps/490)), so the old `-XX:+ZGenerational` does nothing. G1 on Java 22 and later no longer waits while native code holds Java memory ([JEP 423](https://openjdk.org/jeps/423)), which older advice about G1 and graphics libraries predates.

**Mojang now picks ZGC.** The [26.4.1 version file](https://piston-meta.mojang.com/v1/packages/2e78ccd27d8b41f8450ba452a9d47689ee544578/26.4.1.json) (Java 25, released 2026-12-17) starts the game with ZGC, compact object headers, pre-touch and string deduplication. That is an unmodded game, not a pack of this size.

**Generational Shenandoah has a crash open on exactly this Java** ([JDK-8400362](https://bugs.openjdk.org/browse/JDK-8400362), reported on Temurin 25.0.5.1, with compact object headers).

## The two safety flags

- **Compact object headers** save memory (live data typically 10 to 20% smaller, [JEP 450](https://openjdk.org/jeps/450)) and are off by default in Java 25 ([JEP 519](https://openjdk.org/jeps/519)). [JDK-8380060](https://bugs.openjdk.org/browse/JDK-8380060): with them on, Java's optimising compiler can give a wrong result when copying an array. It affects 25, was reproduced on Windows, and is fixed in 27 only; a comment of 2026-08-04 says the fix does not apply cleanly to 25. Nothing shows it has ever happened in this game. Sure that the bug exists; not sure how often code meets it. It was not reproduced here.
- **`-XX:-ReduceAllocationMerges`** stays. It avoids [JDK-8385993](https://bugs.openjdk.org/browse/JDK-8385993) (fixed in 28; the fix for 25 is not in yet), and a second bug in the same optimisation is open ([JDK-8400375](https://bugs.openjdk.org/browse/JDK-8400375)). Its cost is some extra allocation, not measured; Java 21 does not have the optimisation at all. It does **not** prevent Create's start crash ([why](../../fixes/docs/runtime-and-ui.md)).

## Heap size and memory

- **12,000 MB is enough and not wasteful.** G1 stops growing at 6 to 7.5 GB in the runs. A 2026-11-19 session on Java 21 saw it grow to 10.7 GB in flight ([profile](2026-11-19-chunkgen-profile.md)).
- **G1 rarely gives memory back** during play: it does so at full collections and at the end of a marking round, and only when much of the heap is free.
- **Memory is tight.** The least free during an evening of play was 3.8 GB. At one moment on the night of 2026-12-24, with agent sessions running and no play, Windows had 1.2 GB of its 45.7 GB commit limit left.
- **Pre-touch** (`-XX:+AlwaysPreTouch`) makes the whole starting heap occupy real memory at once ([java](https://docs.oracle.com/en/java/javase/25/docs/specs/man/java.html)). It is meant for a start size equal to the limit ([G1 tuning](https://docs.oracle.com/en/java/javase/25/gctuning/garbage-first-garbage-collector-tuning.html)), which here would hold 10 to 12 GB from launch. Not worth it.
- **Large pages** need the Windows right "Lock pages in memory", which the author's account does not hold, so the flag would only warn. Locked memory also can't be paged out ([Microsoft](https://learn.microsoft.com/en-us/windows/win32/memory/large-page-support)). Not worth it.
- **Code cache** (room for compiled code): 240 MB by default. If it fills, Java stops compiling and the game slows. Whether a pack this size gets near it has not been looked at (proposal 4).
- **AOT cache** (Java 25's start-up cache) does not hold classes loaded by a mod loader's own class loaders ([JEP 483](https://openjdk.org/jeps/483)), which is how NeoForge loads the game and mods. No help with hitches.
- **Popular flag lists** (such as [Aikar's](https://docs.papermc.io/paper/aikars-flags/)) are written for servers with a fixed heap, and use experimental options. Don't copy them. A lower `MaxGCPauseMillis` would likely make pauses more frequent without making these short ones shorter (inference; G1's default target is 200 ms).

## Proposals, ranked

Argument strings go in Prism's Java arguments for the instance; memory sizes stay in Prism's memory fields. Change one thing at a time. Two restarts of the same flight can differ by a factor of two in late frames, so each arm needs at least three runs, taken in turns, in a fresh copy of one world along one path.

### 1. Try ZGC

`-XX:+UseZGC -XX:SoftMaxHeapSize=8g -XX:+UseCompactObjectHeaders -XX:+UnlockDiagnosticVMOptions -XX:-ReduceAllocationMerges`

- **Gain:** the 16 to 25 ms pauses, 0.9 to 1.5 s a minute over new land, fall to near nothing. How many more frames arrive on time is what the test finds out.
- **Risk:** more memory (the soft limit of 8 GB asks ZGC to stay near today's size, and it may pass it rather than stall). More work beside the game on an 8-core machine that already runs 10 to 12 threads over new land: that is the condition under which Flywheel's helpers block the drawing thread, so this could make the long hitches worse.
- **Effort:** one line, undone by removing it.
- **Test:** the scripted flight, G1 and ZGC in turns, with Flywheel's helper priority raised or its helpers off in both arms so it does not hide the result. Compare frames of 20 to 50 ms and over 50 ms a minute, chunks a second, peak committed memory, and count `Allocation Stall` lines (add the log option below). Keep it only if frames of 20 to 50 ms drop clearly, late frames do not rise, and there are no stalls.

### 2. Find what allocates 1.5 to 1.9 GB a second

- **Gain:** fewer allocations mean fewer collections under any collector. Unknown size: it depends on whether one or two mods stand out.
- **Risk:** none to the game. A fix may need code in a mod or in Faetouched Fixes.
- **Effort:** one recording with Java's flight recorder, `-XX:StartFlightRecording:settings=profile,maxsize=500m,filename=logs/run.jfr`, then reading `jdk.ObjectAllocationSample` by class and call site (`jfr print --events jdk.ObjectAllocationSample`).
- **Test:** allocation per second over the same flight before and after whatever is changed.

### 3. Decide on compact object headers

Remove `-XX:+UseCompactObjectHeaders`. This is about wrong results, not speed.

- **Gain:** the game can no longer meet JDK-8380060.
- **Risk:** live data 0.4 to 0.9 GB larger if the 10 to 20% holds here (3.5 GB kept today), so somewhat more collecting on a machine short of memory. Mojang keeps them on.
- **Effort:** one flag.
- **Test:** the same flight with and without: memory kept after mixed collections, collections and pause seconds a minute. Do it before or after proposal 1, never in the same pair.

### 4. Look at the code cache once

After an hour of ordinary play: `jcmd <process id> Compiler.codecache`.

- **Gain:** rules a full cache in or out. A full one slows the game for the rest of the session.
- **Risk:** none; it only reads.
- **Test:** if a segment is over about 85% full (my threshold), add `-XX:ReservedCodeCacheSize=400m` and look again. Also search `logs/latest.log` and the launcher's log for "CodeCache is full".

### 5. Shenandoah, later, only if ZGC costs too much memory

`-XX:+UseShenandoahGC -XX:ShenandoahGCMode=generational`, on a Java release where JDK-8400362 is fixed.

- **Gain:** short pauses with about G1's memory use.
- **Risk:** today, the open crash. Little experience with it in modded Minecraft was found.
- **Test:** as for proposal 1.

## The log to add to every test

`-Xlog:gc*,safepoint=info:file=logs/gc-%p.log:time,uptime,level,tags:filecount=5,filesize=20m`

Each pause is a line with its length. `Pause Full`, `To-space exhausted`, `Allocation Stall` (ZGC) and `Degenerated` (Shenandoah) are the bad signs. The performance session's recorder already writes memory cleaning beside frame times, which is what ties a late frame to a pause.

## Not checked

- Whether frames of 20 to 50 ms are these pauses.
- Any collector, heap size or flag in the game itself: every effect above is from documentation or arithmetic, apart from the measured G1 figures.
- How much memory the pack keeps under ZGC.
- Whether either compiler bug has ever struck this game.
