---
title: "How Snag Finds and Judges a Hitch"
summary: "What Snag counts as a hitch, what it looks at, when it names a mod and when it says unknown, the phrase list, and the limits of the cost table."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/snag/src/main/java/dev/acemagex/snag/look/**
  - suite/snag/src/main/java/dev/acemagex/snag/judge/**
  - suite/snag/src/main/resources/META-INF/snag/known.txt
depends_on:
  - suite/snag/docs/index.md
---

# How Snag Finds and Judges a Hitch

## What Counts

| | Measured from | A hitch when it takes | Snag looks from |
|---|---|---|---|
| The picture | one `RenderFrameEvent.Pre` to the next | more than 50 ms and three times the usual frame | 20 ms, or 1.6 times the usual frame |
| The world | one `ServerTickEvent.Pre` to the next | more than 100 ms (50 is the plan) | 60 ms |

Both run from start to start, so nothing between two of them is missed: KubeJS, for one, runs its scripts after NeoForge's own "tick is over" event. The rest between two ticks is planned waiting and is left out by the phrase list (`purpose`).

Long waits behind a loading screen and frames that a frame limit made long are only counted. While the world is paused, or runs at another speed than 20 ticks a second (`/tick rate`, `/tick sprint`), it isn't judged.

Each hitch also leaves one line in `debug.log` (`HITCH PICTURE at <clock> for 312 ms: LOCK flywheel (40 of 41 looks)`), so that a script can lay it beside other recordings.

## What It Looks At

While nothing is late, a frame costs two looks at the clock and one at the thread's processor time, and one thread wakes some fifty times a second. Once a frame or tick is old enough, that thread looks every 5 ms at:

- **the late thread:** its stack and its state;
- **the lock it waits for, if any:** who holds it, and what that thread is doing;
- **Java's reports of memory pauses,** which come a moment later, so a hitch is judged one second after it;
- **itself:** if the watcher too came back 40 ms late, everything stood still, not one thread.

Looking at one thread stops only that thread. Java's report with stacks for a lock (`getThreadInfo(id, depth)`) would stop them all, so Snag asks for the holder without a stack.

## The Verdict

In this order, and the first that fits counts:

1. **Java's memory:** pauses cover at least half of the time that was too much.
2. **Standstill:** everything stood still for that long, and it wasn't Java's memory. The cause stays unknown.
3. **Too little seen:** fewer than three looks, or looks that cover less than half of the time. Unknown.
4. **On purpose, or the graphics card:** at least 60% of the looks show a frame limit, or a wait for the card. Which mod gave the card its work can't be seen.
5. **No free processor:** the thread could have run in 60% of the looks and got less than 35% of a processor. Only from 80 ms on, since Windows counts that time in steps of 16 ms.
6. **A mod, or Minecraft itself:** at least 60% of the looks show the same owner.
7. **Unknown** otherwise, with who was seen how often.

### Whose Code It Is

The owner is the mod nearest to the top of the stack. The game puts every mod file in a Java module of its own, and Mixin writes the mod's ID into the names of what it adds to the game's classes. Three kinds of lines don't count, because the mod only hands the game's own work on:

- a MixinExtras wrapper that has called on (`mixinextras$bridge$` above it);
- a redirect with the game's own code right above it;
- the classes marked `passes` in the phrase list.

Without these, Immersive Portals would be blamed for all drawing of the world and Neruina for every creature.

### The Phrase List

`META-INF/snag/known.txt` turns places in the code into words: one rule a line, explained at its top. A class of the game that no longer exists fails the build (`OwnersTest`); one of another mod does not, and the hitch then falls back to where the game was.

## What Each Mod Costs

`/snag costs` looks at both threads about every 8 ms, at uneven steps, whether they are late or not. The time the threads worked is shared out evenly over the looks. The page states with the table what it can't say:

- it holds only for those seconds and that place;
- below three looks' worth of time a figure reads "very little";
- Java lets a thread be looked at only at certain points, so short work between two of them counts for its neighbour;
- what a mod makes Minecraft do later counts for Minecraft, and what a mod saves isn't shown;
- the graphics card's work isn't in it.

Below it are the threads beside the game with the processors they used. They cost frames only when the processors run out.

## Tests

- **`PageTest`, `CountingTest`:** the page, the table and the counting.
- **`JudgeTest`, `OwnersTest`:** verdicts and sentences from stacks recorded in this pack, and the cases in which nobody may be named.
- **`RecorderTest`:** the whole recorder on real threads: planted work, a lock held by a helper, a wait, a memory pause, a smooth run in which it may find nothing.
