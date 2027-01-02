---
title: "Lessons: Java's Clocks, Threads & Recorders"
summary: "Path-scoped lessons on what Java's own times, pauses, thread states and recorders mean, and on tests with real threads."
kind: reference
status: active
updated: 2027-01-01
covers:
  - "prototypes/performance/**"
relates_to:
  - knowledge/lessons/index.md
---

# Lessons: Java's Clocks, Threads & Recorders

Loaded on demand when working on `prototypes/performance/**` (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). How runs compare is in [Measuring Smoothness](measuring.md).

- Java reports G1's two short stops (Remark, Cleanup) under the name "G1 Concurrent GC", so leaving out every "concurrent" collector threw away 3,067 real pauses, the longest 60 ms. Only names with "Cycles" (ZGC, Shenandoah) run beside the game. (2026-12-24)
- The times in Java's reports on memory pauses (`GcInfo.getStartTime`) count from a moment 20 to 55 ms after the start of the program. Laid on `System.nanoTime` through the uptime, they come out that much too early. Take the zero from the report that arrived soonest after its pause. (2026-12-24)
- A thread that Java calls RUNNABLE may be waiting: the game's own wait gives its turn away in a loop (`Thread.yield`, a look at the clock). About half of the looks at such a wait say "running". Judge by the lines of the stack, not by the state. (2026-12-24)
- Looks taken at uneven steps are not units of time. A recorder that looks every 5 ms at first and every second later has to weigh each look by the time until the next one, or the first moments of a long hitch decide its cause. (2026-12-24)
- A recorder inside the game stands still when Java stops all threads, so its stacks never show such a stop. On a full computer spark's background profiler stopped the game for up to 84% of the time, and a day of stack tables named only other causes. Count the stops in Java's own log (`-Xlog:safepoint`, `stops.js`, `stopped.js`) before believing the stacks. (2026-12-24)
- A late frame's stack says where a thread was, not that the world stood still too. "Picture and world stopped together" was read from late frames listed with the server's stacks; the ticks showed the world going on in two of three. For the world look at the ticks (`late.js --ticks`). (2026-12-24)
- Two recorders start a frame at different places in it, so one wait of 300 ms was cut into 191 + 112 ms by one and 78 + 236 ms by the other, and a check of the starts called two frames "missed". Compare the time that both cover, not the starts (`snag.js`). (2026-12-24)
- A stop's cost is mostly the wait until every running thread has halted, and a thread without a processor can't halt. So a stop of 0.1 ms on a quiet computer lasted 5.3 seconds on a full one: measure such costs beside a full load too. (2026-12-24)
- A program can read Java's own count of its stops for 11 ns, from its file in `%TEMP%/hsperfdata_<user>/<pid>` (the one `jstat` reads; Snag's `Stops` does). `sun.rt.safepointTime` leaves out the wait for the last thread: add `sun.rt.safepointSyncTime`, or 85 to 98% of a long stop is missing. Both are nanoseconds on Java 21 and 25, checked against `-Xlog:safepoint`. (2026-12-24)
- A tool that watches for stalls can make them: a low-priority thread that shares a lock with the drawing thread (also the hidden one in `LinkedBlockingQueue.offer`) is the fault Flywheel has. Hand over through queues without locks, and give such threads a normal priority. (2026-12-24)
- Windows knows five steps for Java's ten thread priorities: 3 and 4 are the same to it, as are 5 and 6, and 7 and 8. (2026-12-23)
- `jstack` started from inside a Java test on its own process hung: ask `ThreadMXBean` or `Thread.getAllStackTraces` instead. (2026-12-23, cause unknown)
- JUnit's `@Timeout` on a class doesn't cover `@AfterEach`: a test whose clean-up waited for a thread that never ended held a build place for over an hour. Give the clean-up a limit of its own, and make a thread's end part of the test (a thread that died of an error also passes "is no longer alive"). (2026-12-24)
- Tests with real threads and real time judge the build server as much as the code. Skipping them when the computer was slow (`assumeTrue`) was not enough: it sees late sleeps, not a busy loop that lost its processor, so Snag's test failed a one-line settings change on GitHub within a day of its merge. Give the code its clock and samples through one interface and call its threads' turns from the test; tag what only real time proves (`real-time`) and keep it out of every build (`suite/snag/docs/how-it-judges.md`, "Tests"). (2026-12-24, 2026-12-25)
- Java's figure for the time a thread ran (`getCurrentThreadCpuTime`) comes in steps of 16 ms on Windows, so for a picture of 20 ms it says 0, 16 or 31. `QueryThreadCycleTime` through LWJGL costs a quarter of a microsecond and tells working from waiting to the microsecond (Snag's `Cycles`). (2026-12-25)
- `Thread.sleep(1)` took 2.0 ms on Java 25 and Windows (middle one; 3.0 at 95%), 1.5 took 2.5 and 5 took 5.5: plan a watcher's looks for that, or ask for half a millisecond. (2026-12-25)
- Java's flight recorder: a thread's first `jdk.ObjectAllocationSample` also carries what the thread asked for before the recording began. Counted in, it named the wrong mod as the biggest asker of memory. Drop the first sample of every thread (`JfrReport.java` does), and count only between two times that the flight itself wrote down. (2026-12-25)
- Judge a Java setting from the start of the program on, and count the starts that fail: ZGC flew clearly smoother than G1, and in its other start ran out of 12 GB while the world opened. A flight that never begins leaves no figures, so a table of flights alone would have recommended it. (2026-12-25)
- A Snag record keeps its stacks only in the `.html` page, not in the `.tsv`: a count of liquid waits over the table found none, also in the record with a known one. Run a count against a record that must give a hit first. (2026-12-29)
