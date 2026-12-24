---
title: "Faetouched Fixes: Flywheel's Helper Threads"
summary: "Flywheel's helper threads at priority 7 from every start, against hitches over new land; /flywheel_helpers to compare; and what was measured."
kind: reference
status: active
updated: 2026-12-24
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/flywheel/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/flywheel/**
depends_on:
  - fixes/docs/architecture.md
---

# Flywheel's Helper Threads (`flywheel_helpers`)

On the client only. The helpers run at priority 7 from every start: the author's decision (2026-12-24), once [the proof flight](#the-proof-flight) had confirmed it. The command changes that until the game closes. The log says at every start what is on: `Flywheel has started its helper threads: higher (higher priority). 10 threads, priority 7.`

- **Target:** `flywheel 1.0.6`, nested in Create `6.0.10`.
- **Turn it off for good:** `flywheel_helpers=false` in `config/faetouched_fixes.properties`, or `-Dfaetouched.fixes.flywheel_helpers=false`. The command is then gone too.

## The Problem

Flywheel draws Create's machines. It has one helper thread per processor (at most ten) that prepares each frame's work, at Java priority 3, below everything else in the game. The drawing thread hands them work through `ParallelTaskExecutor.execute`, which ends in `ThreadGroupNotifier.postNotification`: a `notifyAll` inside a lock. The helpers hold the same lock for a moment whenever they fall asleep or wake up.

While all processors are busy, Windows can take the processor from a helper that holds the lock. The drawing thread then waits, blocked, until the helper gets a turn again, and at priority 3 that takes long. The frame is late by that much. New land fills the processors, because the world generator uses every thread it finds. It happens with no Create machine in sight.

## The Switch

`/flywheel_helpers` says which state is on, how many helpers live and at what priority. The log has the same line at every change.

| Command | What it does |
|---|---|
| `/flywheel_helpers flywheel` | As Flywheel has it. |
| `/flywheel_helpers higher` | The helpers work as before, at priority 7. Every start begins here. |
| `/flywheel_helpers none` | The helpers are not woken. The drawing thread does their work itself. |

With a shader pack on there is nothing to switch: Flywheel turns itself off then (`fell back from 'flywheel:indirect' to 'flywheel:off'` in the log) and the command says that no helper threads have started. A state chosen meanwhile holds once they do.

Every state can be set at any moment, in a running frame too, because nothing starts, stops or replaces a thread. `ParallelTaskExecutorMixin` has three hooks:

- **`startWorkers`, at its end:** hands the threads to `HelperThreads`, which notes each one's own priority and goes back to that, not to a number written down here.
- **`execute`, around `postNotification`:** skipped in the state `none`, so the drawing thread never touches the lock. The tasks stay in Flywheel's queue. Flywheel's own `syncUntil` and `syncPoint` make the drawing thread work that queue off before it waits for anybody.
- **`threadCount`, its answer:** 1 in the state `none`, so `Distribute` cuts the work into fewer pieces.

`none` is not Flywheel's own setting `workerThreads = 0`. That one puts another executor in place at launch, which runs each task at once. Here the tasks still wait for the next sync point.

## Why Priority 7

Windows knows five steps for Java's ten priorities: 1-2, 3-4, 5-6, 7-8 and 9-10. One flight over new land tried all of 3 and up, in five rounds of changing order, beside a made load of eight busy threads (0 to 1% of the processors idle). No shaders, a hidden window, about 100 seconds for each line:

| State | Frames over 50 ms a minute | Over 100 ms | Late frames blocked at the lock |
|---|---|---|---|
| No load, priority 3 | 4.4 | 1.3 | 8 of 8 |
| Load, priority 3 | 244.9 | 138.5 | 406 of 412 |
| Load, priority 5 | 6.9 | 1.9 | 10 of 11 |
| Load, priority 7 | 0.6 | 0 | 0 of 1 |
| Load, priority 10 | 1.9 | 0.6 | 0 of 3 |

7 is the lowest priority at which no late frame waited for the lock. The server's long ticks were the same at every priority. The helpers use 1 to 2% of one processor over open land, so raising them takes next to nothing from other threads there.

## The Proof Flight

Two things met in the bad hitches. [spark](https://spark.lucko.me)'s background profiler halted the whole game 100 times a second, and afterwards the helpers, at their low priority, probably got a processor again last, now and then while one of them held the lock. One flight over new land had all four cases in turn, in changing order (2026-12-24): four times 10 seconds each beside eight busy threads, twice 12 seconds each without them. Late frames are those over 50 ms.

| spark's profiler | Helpers | Late, eight busy threads (40 s) | Longest | Late, quiet computer (24 s) | Longest |
|---|---|---|---|---|---|
| on | `flywheel` | 218 | 643 ms | 13 | 444 ms |
| on | `higher` | 4 | 91 ms | 0 | |
| off | `flywheel` | 2 | 93 ms | 1 | 77 ms |
| off | `higher` | 0 | | 0 | |

- **Either repair is enough against the bad hitches,** and each covers for the other. The pack has both: spark's profiler is off in its config, and `higher` still protects when somebody starts it.
- **`higher` helps without spark too, a little.** In two more flights with the profiler off, beside twelve and eight busy threads, 16 frames were late in 152 seconds in `flywheel` and 3 in `higher`. The drawing thread waited for the helpers in 6 of the 16 (58 to 229 ms) and in none of the 3.
- **The world pays a little on a quiet computer, perhaps.** With spark off, the average tick was 2.5, 3.6 and 2.0 ms longer in `higher` (10.3, 8.3 and 11.5 ms in `flywheel`), and the server still kept its 20 ticks a second. Beside busy threads it was longer once (24.1 against 19.5 ms) and a little shorter four times. The land differed from piece to piece, so this may be chance.
- **Beside 16 busy threads** the game stands still while spark's profiler runs, in `higher` too.

## The Test Flights

The whole pack in a hidden window, four flights, the three states taking turns within each. Every figure stands for 20 to 80 seconds.

| Place | Frames over 50 ms a minute: `flywheel` | `higher` | `none` |
|---|---|---|---|
| New land, no other load | 22.9 | not flown | 0 |
| New land beside eight busy threads | 293.1 | 1.6 | 11.0 |
| Create base, no other load | 0 | 0 | 0 |
| Create base beside eight busy threads | 2.1 | 1.1 | 0 |
| Nether portal in view, machines beside it | 0 | 1.6 | 0 |
| Beyond the portal, and back again | 0 | 0 | 0 |
| New land with the author's shader pack | 1.0 | 0 | 0 |
| Create base with the shader pack | 0 | 0 | 0 |

- **What was left** beside the load was not Flywheel: 2 of the 3 late frames in `higher` and 12 of the 14 in `none` stood mostly in stops of the whole game that spark's background profiler asks for.
- **The wake-up call:** the drawing thread was seen inside it 5,645 times in `flywheel`, never in `higher`, and 6 times in `none`, all in four frames that had begun before the command.
- **The portal:** the pictures are the same in all three states. The 1.6 a minute is one frame, and a memory pause of Java's.
- **The shader pack:** Flywheel is off with it, so those lines only show that the command does no harm there. They also fit the cause: over the same kind of land there was one late frame in three minutes without Flywheel, and it was one of spark's stops.
- **What it costs:** at the Create base (about 1,400 machines, no frame limit) a frame takes 1.99 ms in `flywheel` and 2.11 ms in `none`, 6% more (0 to 12%). For `higher` the flight can't tell (2.17 ms, between 2% less and 22% more). Beside the load neither is slower.
- **The world** gains and loses nothing: beside the load the server was more than 100 ms late 85 times a minute in `flywheel`, 93 in `higher` and 82 in `none`, while single stretches of one state range from 54 to 156.
- **The log** has no kind of error that flights without the switch lack.

Memory was short in all four flights (at times 2.0 to 3.1 GB free, least over new land). That holds for all three states alike, as they took turns.

## Tests

`HelperThreadsTest` runs Flywheel's own executor with four real threads:

- **The cause:** with the lock held by another thread, `execute` blocks as Flywheel has it, and returns in the state `none`.
- **`none`:** all of 10,000 tasks run on the calling thread.
- **The start:** the class, loaded anew, begins in `higher`.
- **Switching while it works:** 2,000 frames of 40 tasks, half of them started from inside a task, while another thread changes the state without pause. Each task has run exactly once at each sync point.
- **Going back:** priorities return to Flywheel's own, and the helpers wake again.
- **The mixin's places:** the names in its annotations exist in Flywheel's jar, and the wake-up is there exactly once.

## When Flywheel Changes

A new Flywheel version switches the fix off by itself (`Fix flywheel_helpers skipped`). Retire it once Flywheel wakes its helpers without a lock the drawing thread can wait at.

## Sources

- [HelperThreads.java](../src/main/java/net/faetouched/fixes/fix/flywheel/HelperThreads.java), [HelperCommand.java](../src/main/java/net/faetouched/fixes/fix/flywheel/HelperCommand.java), [ParallelTaskExecutorMixin.java](../src/main/java/net/faetouched/fixes/mixin/flywheel/ParallelTaskExecutorMixin.java), [HelperThreadsTest.java](../src/test/java/net/faetouched/fixes/fix/flywheel/HelperThreadsTest.java).
- Flywheel 1.0.6 (MIT), `dev.engine_room.flywheel.impl.task`.
