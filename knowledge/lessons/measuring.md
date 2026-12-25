---
title: "Lessons: Measuring Smoothness"
summary: "Path-scoped lessons for timing the game and reading its threads: what Java's own figures mean, how runs compare, and how a tester fools itself."
kind: reference
status: active
updated: 2026-12-24
covers:
  - "prototypes/performance/**"
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/suite-and-testing.md
---

# Lessons: Measuring Smoothness

Loaded on demand when working on `prototypes/performance/**` (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`).

- Java reports G1's two short stops (Remark, Cleanup) under the name "G1 Concurrent GC", so leaving out every "concurrent" collector threw away 3,067 real pauses, the longest 60 ms. Only names with "Cycles" (ZGC, Shenandoah) run beside the game. (2026-12-24)
- The times in Java's reports on memory pauses (`GcInfo.getStartTime`) count from a moment 20 to 55 ms after the start of the program. Laid on `System.nanoTime` through the uptime, they come out that much too early. Take the zero from the report that arrived soonest after its pause. (2026-12-24)
- A thread that Java calls RUNNABLE may be waiting: the game's own wait gives its turn away in a loop (`Thread.yield`, a look at the clock). About half of the looks at such a wait say "running". Judge by the lines of the stack, not by the state. (2026-12-24)
- Looks taken at uneven steps are not units of time. A recorder that looks every 5 ms at first and every second later has to weigh each look by the time until the next one, or the first moments of a long hitch decide its cause. (2026-12-24)
- A recorder inside the game stands still when Java stops all threads, so its stacks never show such a stop. On a full computer spark's background profiler stopped the game for up to 84% of the time, and a day of stack tables named only other causes. Count the stops in Java's own log (`-Xlog:safepoint`, `stops.js`, `stopped.js`) before believing the stacks. (2026-12-24)
- A late frame's stack says where a thread was, not that the world stood still too. "Picture and world stopped together" was read from late frames listed with the server's stacks; the ticks showed the world going on in two of three. For the world look at the ticks (`late.js --ticks`). (2026-12-24)
- Two recorders start a frame at different places in it, so one wait of 300 ms was cut into 191 + 112 ms by one and 78 + 236 ms by the other, and a check of the starts called two frames "missed". Compare the time that both cover, not the starts (`snag.js`). (2026-12-24)
- A fault that is already mended buries smaller ones: with the gas script's waits for land taken out, two differences in the tick came to light that the averages had hidden. Fly with the pack's newest scripts (`run.js --overlay`), or take the known fault out of the figures (`alternate.js` prints both). (2026-12-24)
- Late frames a minute mislead when frames last seconds: a frozen game had 2.7 a minute, the running one 8.7. Give the share of the time inside late frames too (`pieces.js`). (2026-12-24)
- A switch-off sent to a frozen game arrives late: "off" pieces still held a hundred stops. Count a piece as off only from the last stop (`pieces.js`). (2026-12-24)
- Compilers and tests that other sessions start directly, without the queue, don't show in `headless-test.js slots`: read `programs.csv` beside each timed piece. (2026-12-24)
- A stop's cost is mostly the wait until every running thread has halted, and a thread without a processor can't halt. So a stop of 0.1 ms on a quiet computer lasted 5.3 seconds on a full one: measure such costs beside a full load too. (2026-12-24)
- A program can read Java's own count of its stops for 11 ns, from its file in `%TEMP%/hsperfdata_<user>/<pid>` (the one `jstat` reads; Snag's `Stops` does). `sun.rt.safepointTime` leaves out the wait for the last thread: add `sun.rt.safepointSyncTime`, or 85 to 98% of a long stop is missing. Both are nanoseconds on Java 21 and 25, checked against `-Xlog:safepoint`. (2026-12-24)
- A tool that watches for stalls can make them: a low-priority thread that shares a lock with the drawing thread (also the hidden one in `LinkedBlockingQueue.offer`) is the fault Flywheel has. Hand over through queues without locks, and give such threads a normal priority. (2026-12-24)
- A sentence with "never", "none" or "the longest" in a report goes stale with every new run. "No pause longer than 47 ms" stood there until all logs were counted again: 4 of 3,371 were longer than 50 ms. Count again over all runs before publishing. (2026-12-24)
- Restarts of the same flight gave 21 and 41 late frames in two minutes, so separate runs show only big effects. Let the states take turns within one flight (`alternate.js`), and leave out the first block: it carries the loading of code. (2026-12-23)
- Windows knows five steps for Java's ten thread priorities: 3 and 4 are the same to it, as are 5 and 6, and 7 and 8. (2026-12-23)
- `jstack` started from inside a Java test on its own process hung: ask `ThreadMXBean` or `Thread.getAllStackTraces` instead. (2026-12-23, cause unknown)
- JUnit's `@Timeout` on a class doesn't cover `@AfterEach`: a test whose clean-up waited for a thread that never ended held a build place for over an hour. Give the clean-up a limit of its own, and make a thread's end part of the test (a thread that died of an error also passes "is no longer alive"). (2026-12-24)
- Tests with real threads and real time judge the build server as much as the code. Count the delays the computer made by itself, and skip the test (`assumeTrue`) when there were too many. (2026-12-24)
- Windows' `typeperf` can write rows longer than its heading (a counter that appears later): read columns by name and drop rows that don't fit. (2026-12-23, cause unknown)
- With a shader pack on, Flywheel turns itself off and has no helper threads (`Flywheel backend fell back from 'flywheel:indirect' to 'flywheel:off'`). Two flights with shaders were read as tests of its helpers, and the first got a made-up reason for its good numbers. Before believing a flight, check in its log that the thing under test was running. (2026-12-24)
- Before the pack is updated, keep the old pack itself (jars, configs, prepared world), not only its figures: two flights of the same thing on different days differ by a factor of two, so only the old and the new pack in one turn can be compared. `run.js copy` fetches the present pack over the old copy. (2026-12-24)
- `du` over a whole work folder with checkouts in it ran past the 2-minute limit: name the folders. (2026-12-24)
- Look at the free memory before asking for the whole computer, above all with `--first`: a flight of the full pack takes 7.5 to 9.7 GB (30 flights) and starts only with 10 GB free. A turn at the front of the line began with 8 GB free, could not fly, and held everyone else up for three minutes. What took the memory was not in the line: 78 Claude processes held 10.5 GB. (2026-12-24)
- A flight in a second script (`sh other.sh` from the turn's own script) outlived the end of the turn: Git Bash cuts the chain of parents, so the tool couldn't find it. It then flew outside the line, beside others' runs, and stopped the next proof flight. Start every flight from the turn's own script, let it check that its turn is still the current one, and after ending a turn early look for every program of your own, not only for Java. (2026-12-24)
- A start of the full pack can crash while loading with nothing wrong in the test (`Trying to access unbound value: ... create:wand_of_symmetry`: Create loses an item now and then; Faetouched Fixes 1.20.0 had its rescue on and didn't catch it). `run.json` then says "not stopped", like a whole flight. Take a flight for whole only without a `crash-reports` folder, and fly it again. (2026-12-24)
- Blocks "without spark" beside 16 busy threads still held its stops: the game stood too still to take the command that ends them. Check in Java's log that a state was really on before counting its block (`pieces.js` does). (2026-12-24)
- A planted fault in a pack folder needs `headless-test.js run --working-tree`, or a commit: a run takes changed files at their `HEAD` version, so a control on an uncommitted breakage ran the good recipes and passed all its rows (N12). A control that passes shows nothing until `Pinned to HEAD` in its report is empty. (2026-12-24)
- A count of hitches from 50 ms up says nothing about small stutter: at 60 Hz a missed refresh is a picture of about 33 ms. Two days of flights ran with the game's limit of 60 and vsync together, which hand out 11 to 22% of the pictures unevenly, and it was only looked for after the author still felt "quite constant" stutter. Look at how even the pictures are too (`prototypes/performance/pace.js`). (2026-12-25)
- A planted hitch must be caused by what it is named after: work that ran until a clock said stop was as long on a free computer as on a full one, so it proved nothing about a full one. Plant a fixed amount of work. (2026-12-25)
- Java's figure for the time a thread ran (`getCurrentThreadCpuTime`) comes in steps of 16 ms on Windows, so for a picture of 20 ms it says 0, 16 or 31. `QueryThreadCycleTime` through LWJGL costs a quarter of a microsecond and tells working from waiting to the microsecond (Snag's `Cycles`). (2026-12-25)
- `Thread.sleep(1)` took 2.0 ms on Java 25 and Windows (middle one; 3.0 at 95%), 1.5 took 2.5 and 5 took 5.5: plan a watcher's looks for that, or ask for half a millisecond. (2026-12-25)
- A test client's window is hidden, so the game takes itself for one in the background (`isWindowActive` is false). Whatever leaves that time out, as Snag's page does, would show an empty result: the scene step `window active` puts it right. (2026-12-25)
- The first pass over a stretch after a jump there drew 164 pictures a second, the next three in the same state 206 to 216 (cause not proved: probably land still being read, and another program had one processor just then). Fly it once uncounted before comparing states (`scenes/snag-first.txt`). (2026-12-25)
- The longest share of the extra time is not what the player sees: over known land the game's own work filled 29% of it and 1% of what a 60 Hz screen missed, Java's memory 42% and 97%. Weigh a late picture by the refreshes it leaves empty. (2026-12-25)
