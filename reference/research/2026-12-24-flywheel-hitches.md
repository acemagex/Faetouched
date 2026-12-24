---
title: "Flywheel's Hitches: Cause, Known Reports, Repairs"
summary: "Why Flywheel's helper threads make the picture stand still over new land, who else has met it, what repairs exist, and which one to take."
kind: research
status: active
updated: 2026-12-24
---

# Flywheel's Hitches: Cause, Known Reports, Repairs

**In short.** Most hitches over new land come from one lock in Flywheel, the drawing library inside Create. The drawing thread waits there for a helper thread that Windows has just put aside. It is a known fault that Flywheel hasn't repaired. **My advice: give the helpers a higher priority from every start.** In the full pack, beside a load, that turned 293 hitches a minute into 1.6. The author took it, and Faetouched Fixes 1.24.0 does it. **The lock is only half of the cause:** the many hitches came when spark's background profiler ran as well, which halted the whole game 100 times a second. With the profiler off and nothing else changed, 218 late frames in 40 seconds became 2 ([the proof flight](../../fixes/docs/flywheel-helpers.md#the-proof-flight)). Every figure on this page was measured with the profiler on.

## The Cause

Before each frame the drawing thread wakes Flywheel's helper threads. For that it takes a lock (`ThreadGroupNotifier.postNotification`, a `notifyAll`). Each helper takes the same lock for a moment when it falls asleep or wakes up. The helpers run at Java priority 3, below everything else in the game ([source][executor]).

New land fills all processors, since the world generator uses every thread it finds. Windows then takes the processor from a helper that holds the lock, and gives it back late because of the low priority. The drawing thread stands still until then. A Create machine need not be near.

**How sure: proved for this pack.**

| Evidence (2026-12-23, this computer, full pack) | Figure |
|---|---|
| Two minutes over new land, hitches over 50 ms, first flight | 21, of which 18 blocked at this lock |
| The same, second flight | 41, of which 39 blocked at this lock |
| Beside a made load of eight busy threads, helpers at Flywheel's priority 3 | 244.9 hitches a minute, 406 of 412 blocked at this lock |
| The same flight, helpers at priority 7 | 0.6 a minute, none blocked there |
| Five flights over new land, 1,512 late frames | 975 of them waited for the helpers (64%, 115 of 200 seconds). 203 more were stops of the whole game that spark asks for, which have a cause of their own |
| No load, priority 3 | 4.4 a minute, 8 of 8 blocked there |

Two minutes over new land with the helpers turned off in Flywheel's own settings (`workerThreads = 0`) had 5 late frames, none of them at the lock.

**With a shader pack on the fault is gone,** because Flywheel then turns itself off and starts no helpers (its log: `fell back from 'flywheel:indirect' to 'flywheel:off'`). Three minutes over new land with the author's pack had one late frame, one of spark's stops. The author plays without shaders, so this is no cure, but one more sign that the cause is right.

**There is a second wait.** Later in the frame the drawing thread waits until the helpers have finished the pieces they took (`WaitGroup.await`). A helper that was put aside in the middle of a piece holds the frame up as well. No change to the lock cures that.

## Known Reports

- **[Flywheel, pull request 343][pr343]** (open since 2026-10-06, for Minecraft 1.20.1): the same cause. Its author recorded the drawing thread blocked for 2.3 seconds at this line, on a computer limited to four processors. The developers asked for a documented issue before they take it in, and haven't answered since. *Sure.*
- **[Auram, issue 70][auram]** (open): the same lock, 3.7 seconds. *Likely the same.*
- **[The Beyond, issue 10][beyond]** (closed): spikes while land is made, gone without Create. Never diagnosed. *Only looks alike.*
- **Not the same:** Flywheel's issues 314 (memory) and 323 (graphics on Macs).
- Flywheel's and Create's lists have no other report under ten search words tried. Discord, Reddit's threads and CurseForge's comments weren't read.

No newer Flywheel helps: its branches for 1.20.1, 1.21.1 and 26.1.2 all hold the same lines, and the last change there is from April 2025.

## Who Has Repaired It

Read in their source, none of them run here.

| Mod | What it does | For this pack |
|---|---|---|
| [Bons and Furious][bons] | The drawing thread wakes one helper without the lock. Priority stays 3. | Has a version for 1.21.1 and this very Flywheel, but brings 567 other switches |
| [Collections Of Optimizations][coo] | The same way | Minecraft 1.20.1 only |
| [Vulbis][vulbis] | A thread in between takes the lock, and the helpers get the normal priority | Another loader |
| Smooth Boot, ThreadTweak | Change other threads' priorities; Flywheel's aren't among them | No help |

Sodium had the same construction until 2023 and [replaced the lock][sodium] by one that never blocks whoever wakes.

## The Repairs, Compared

**In the full pack** (Faetouched Fixes 1.22.0, all states taking turns in one flight, 2026-12-24):

| Place | Frames over 50 ms a minute: as Flywheel has it | Helpers at priority 7 | Helpers not used |
|---|---|---|---|
| New land, no other load | 22.9 | not flown | 0 |
| New land beside eight busy threads | 293.1 | 1.6 | 11.0 |
| Create base of about 1,400 machines | 0 | 0 | 0 |
| The same base beside eight busy threads | 2.1 | 1.1 | 0 |
| A Nether portal in view, then beyond it, then back | 0 | 1 frame, a memory pause | 0 |

- **Both repairs cure Flywheel's part.** 14 of the 17 late frames that were left stood mostly in stops of the whole game that spark's background profiler asks for. That is why "not used" looks worse than "priority 7" here: its stretches met more of those stops (12 against 2), probably by chance.
- **Price of no helpers:** 6% more time for each frame at the Create base (1.99 ms against 2.11 ms, 0 to 12%), since the drawing thread does their work itself. It should grow with the size of the base; only this one was measured.
- **Price of priority 7:** none that this flight could show. At the base it measured between 2% less and 22% more, so it can't tell.
- **The world** ran the same in all three.

## Proposals, Best First

1. **Helpers at priority 7 from every start,** as the switch does it, but as its default.
   - **Gain:** 293 hitches a minute become 1.6 beside a load. It helps at both waits, the lock and the end of the frame, because a helper that is put aside gets its turn back sooner.
   - **Risk:** small. No thread is added or taken away. At a very big base the helpers could take time from the server's thread; the flights show no sign of it.
   - **Effort:** one changed default in Faetouched Fixes, once the author has compared the states by feel.
2. **Helpers not used.**
   - **Gain:** nobody is waited for any more, at either place. The surest cure.
   - **Risk:** frames get longer the more machines are in view, 6% at 1,400 machines.
   - **Effort:** the same. It can be had without our mod too: `workerThreads = 0` in `config/flywheel-client.toml`, from the next start. One flight with it had 5 late frames in two minutes, none at the lock.
3. **Waking the helpers without the lock,** as pull request 343 and two of the mods above do.
   - **Gain:** cures the lock only. The wait at the end of the frame stays, so it needs priority 7 beside it to be complete.
   - **Risk:** middle. Whoever leaves out a lock has to prove that no helper sleeps through its work.
   - **Effort:** a day with tests. Worth it only if priority 7 turns out not to be enough.
4. **Taking in Bons and Furious.** The same repair as 3, with 567 other switches that would all have to be judged. Not advised.
5. **Waiting for Flywheel.** The pull request has been open since October without an answer. Not a plan, but a reason to look at it again with every new version, and to take our repair out once theirs is in.

spark's stops need a repair of their own, and have it: the pack's config turns the background profiler off.

## What Could Not Be Checked

- Whether Windows' own help for a thread that holds a lock reaches Java's locks. Microsoft describes it for [Windows' own kinds of lock][inversion]; the measurements say it doesn't.
- **Waking without the lock (proposal 3), in figures.** It was read in others' source, not flown here. A test with bare threads that compares it with the other repairs is written, but hasn't had its turn on the computer.
- How the author's evening play feels with each state. The switch stays for that.
- Other computers. With more free processors the fault is rarer, with fewer it is worse.

[executor]: https://github.com/Engine-Room/Flywheel/blob/26.1.2/dev/common/src/main/java/dev/engine_room/flywheel/impl/task/ParallelTaskExecutor.java
[pr343]: https://github.com/Engine-Room/Flywheel/pull/343
[auram]: https://github.com/AuramMods/Auram/issues/70
[beyond]: https://github.com/FloofHips/The-Beyond/issues/10
[bons]: https://github.com/BonsUnleashed/bons-and-furious/blob/neoforge-1.21.1/source/src/main/java/bons/furious/patch/flywheel_workers/FlywheelParking.java
[coo]: https://github.com/shuttheirprayer/Collections-Of-Optimizations
[vulbis]: https://github.com/nablanull/vulbis/blob/HEAD/src/main/java/net/vulkanmod/compat/flywheel/FlwNotifyRelay.java
[sodium]: https://github.com/CaffeineMC/sodium/commit/fb1eb2e7
[inversion]: https://learn.microsoft.com/en-us/windows/win32/procthread/priority-inversion
