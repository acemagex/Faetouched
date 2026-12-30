---
title: "How Snag Finds and Judges a Hitch"
summary: "What Snag counts as a standstill, what it looks at, when it names a mod and when it says unknown, the phrase list, and the limits of the cost table."
kind: reference
status: active
updated: 2026-12-25
covers:
  - suite/snag/src/main/java/dev/acemagex/snag/look/**
  - suite/snag/src/main/java/dev/acemagex/snag/judge/**
  - suite/snag/src/main/resources/META-INF/snag/known.txt
depends_on:
  - suite/snag/docs/index.md
  - suite/snag/docs/late-pictures.md
---

# How Snag Finds and Judges a Hitch

## What Counts

| | Measured from | A hitch when it takes | Snag looks from |
|---|---|---|---|
| The picture | one `RenderFrameEvent.Post` to the next, right before it is handed over | more than 50 ms and three times the usual one | 4 ms, or 1.25 times the usual one |
| The world | one `ServerTickEvent.Pre` to the next | more than 100 ms (50 is the plan) | 60 ms |

This page is about these standstills, judged one by one. A picture that is only a little late is part of [the small steady stutter](late-pictures.md), which is added up instead.

Both run without a gap, so nothing between two of them is missed: KubeJS, for one, runs its scripts after NeoForge's own "tick is over" event. The rest between two ticks is planned and belongs to no mod. It ends 50 ms after its tick began at the latest, so a rest that makes a tick late means that Windows did not wake the thread in time.

Long waits behind a loading screen and frames that a frame limit made long are only counted. While the world is paused, or runs at another speed than 20 ticks a second (`/tick rate`, `/tick sprint`), it isn't judged.

Each hitch also leaves one line in `debug.log` (`HITCH PICTURE at <clock> for 312 ms: LOCK flywheel (97% of 41 looks) stopped 12 ms`), so that a script can lay it beside other recordings.

## What It Looks At

While nothing is late, a frame costs two looks at the clock, one at the thread's processor time and three into memory, and one thread wakes some fifty times a second. Measured in the full game at 60 pictures a second, on and off in turns in two flights: no difference in the picture, and an average tick of 3.8 instead of 3.6 ms and 4.2 instead of 4.0, less than two stretches in the same state differ. [With no frame limit](late-pictures.md#what-recording-costs) a cost of some hundredths of a millisecond a picture shows. Once a frame or tick is old enough, that thread looks at it: at a picture every one to two milliseconds for the first 20 looks, then every 5 ms, and less and less often the longer it lasts (every 20 ms after 60 looks, every 100 ms after 200, once a second after 400). Looks at pictures younger than 50 ms may take one hundredth of the time at most. It looks at:

- **the late thread:** its stack and its state;
- **the lock it waits for, if any:** who holds it, and what that thread is doing;
- **Java's reports of memory pauses,** which come a moment later, so a hitch is judged one second after it. Their times count from a moment Java doesn't tell; Snag finds it from the report that came soonest after its pause. "G1 Concurrent GC" is among them: that name stands for two short stops, up to 60 ms in this pack;
- **Java's own count of its stops:** now and then Java stops all threads of the game at once, for its memory or because a profiler asks. Snag's threads stand still then too, so no look can show it. Java writes the number and the length of these stops into a small file for tools like `jstat`, and Snag reads its own game's: the exact time in every frame and tick. Two numbers belong together there: `safepointSyncTime`, the wait until the last thread has halted, and `safepointTime`, what comes after. Where Java keeps no such file (`-XX:+PerfDisableSharedMem`), the watcher only notices when it came back 40 ms late itself.

No thread of the game waits for one of Snag's, except in the moment you type `/snag`: what they hand over goes through queues without locks, and Snag's threads have no low priority. A low one that holds a lock for a moment is the very fault it finds in Flywheel.

Looking at one thread stops only that thread. Java's report with stacks for a lock (`getThreadInfo(id, depth)`) would stop them all, so Snag asks for the holder without a stack.

## The Verdict

A look stands for the time until the next one, but never for much more than was planned between the two. All shares below are shares of that time, not of the number of looks. In this order, and the first that fits counts:

1. **Java's memory:** pauses cover at least half of the time that was too much. When Java stopped the game for nothing else, the wait before the clearing counts as part of it.
2. **Standstill:** stops of the whole game cover that much, and most of it wasn't for Java's memory. While spark's Java sampler runs, spark is named, since it asks for such stops all the time: of 1,012 seconds of stops recorded in this pack that weren't for the memory, all but 0.04 were of its kind. Otherwise the cause stays unknown. A thread that waits for the card or for a frame limit isn't held up by a stop, only kept from coming back, so for it the longest stop counts and not their sum.
3. **Too little seen:** fewer than three looks, or looks that stand for less than half of the time that was too much. Unknown, with one exception: when Snag's own thread, which has the highest rank, got no turn to look for so long, no processor was free for anybody. That counts from 150 ms on, if the late thread had less than 35% of a processor and no look shows it waiting.
4. **On purpose, or the graphics card:** at least 60% shows a frame limit, or a wait for the card. Which mod gave the card its work can't be seen.
5. **No free processor:** at least 60% shows a thread with work to do, and it got less than 35% of a processor. Only from 80 ms on, since Windows counts that time in steps of 16 ms. A thread that waits is left out here, also when Java calls it running: the game's own wait gives its turn away again and again. With the whole computer busy the words are "got no free processor"; otherwise they say that Windows held it up and that the reason is unknown. The whole computer counts as busy when it was in the second before the hitch, or when Snag's own thread, asking for a few milliseconds of sleep, was woken more than 20 ms late for at least half of the time in which nothing was stopped.
6. **A mod, or Minecraft itself:** at least 60% shows the same owner. For a lock, the mod that was at work in the thread that held it is named too, and the page's table counts the hitch for that one.
7. **Unknown** otherwise, with who was seen for how much of the time.

### Whose Code It Is

The owner is the mod nearest to the top of the stack. The game puts every mod file in a Java module of its own, and Mixin writes the mod's ID into the names of what it adds to the game's classes. Three kinds of lines don't count, because the mod only hands the game's own work on:

- a MixinExtras wrapper that has called on (`mixinextras$bridge$` above it), with its lambdas and helper classes;
- a redirect with the game's own code right above it;
- the classes marked `passes` in the phrase list.

Without these, Immersive Portals would be blamed for all drawing of the world and Neruina for every creature.

For places marked `asked` in the phrase list, such as a wait for land, the owner is whoever asked. While the game waits there it also runs other tasks; when a mod is at work in one of them, that mod is the owner instead.

The game's own code that a mod replaced or changed inside a method can't be told from the original: Mixin leaves no name there. GeckoLib's changes to drawing are of that kind, and count for Minecraft.

### The Phrase List

`META-INF/snag/known.txt` turns places in the code into words: one rule a line, explained at its top. A class of the game that no longer exists fails the build (`OwnersTest`); one of another mod does not, and the hitch then falls back to where the game was.

## What Each Mod Costs

`/snag costs` looks at both threads about every 8 ms, at uneven steps, whether they are late or not. Each look is counted at once and forgotten, so the table fills no memory. The rows also go to `debug.log` (`COSTS ...`) for a script that compares many. The time the threads worked is shared out evenly over the looks. Stops of the whole game are in every figure, shared out evenly; above the table stands how many there were and how much of the time they took. Behind each mod stands the place in the code where it was seen most often, with its share, so that a figure can be looked up and checked. The page states with the table what it can't say:

- it holds only for those seconds and that place;
- below three looks' worth of time a figure reads "very little";
- Java lets a thread be looked at only at certain points, so short work between two of them counts for its neighbour;
- what a mod makes Minecraft do later counts for Minecraft, and what a mod saves isn't shown;
- the graphics card's work isn't in it.

Below it are the threads beside the game with the processors they used. They cost frames only when the processors run out.

## Tests

- **`PageTest`, `CountingTest`, `PaceTest`:** the page, the table and the counting; that Snag's way of looking stops nobody while a profiler's does; and that a look names who holds the lock.
- **`JudgeTest`, `OwnersTest`:** verdicts and sentences from stacks recorded in this pack, and the cases in which nobody may be named.
- **`RecorderTest`:** the whole recorder on a made-up computer: planted work, a lock held by a helper, a wait, a memory pause, stops asked for the way spark does, a thread that gets no processor, a smooth run in which it may find nothing, and a fault inside Snag, which has to be told and may not touch the game. The test sets the clock, says what the game's thread is doing and gives the watcher and the clerk their turns (`look/Senses` is the one place where Snag asks the computer for anything). So each run is the same, however busy the real computer is.
- **`ThreadsTest`:** that the two threads start, look and judge on the real computer. It waits for that and never asks how long it took.

**A test that every build runs may not depend on real time.** GitHub's build server is often so full that a thread gets no processor for a quarter of a second; such a test then stops a pull request that has nothing to do with Snag. What only the real clock can prove has the tag `real-time` and is left out of every build: that hitches on real threads are seen in time (`RecorderRealTimeTest`), and that the figures read from Windows and Java are right (`SensesRealTimeTest`). Run them by hand on a quiet PC after a change to `look/` or `Recorder`; they take about a minute:

    node tools/headless-test.js whole --what "Snag on the real clock" --minutes 5 -- node tools/suite.js gradle -PsourceTree=unstamped :snag:realTimeTest

## When Snag Itself Breaks

It stops looking, the game goes on, and it says so: on the page, in the game's log and in the answer to `/snag`. Switching it off and on is noted on the page too, so an empty stretch is never mistaken for a smooth one.
