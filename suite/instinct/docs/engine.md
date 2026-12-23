---
title: "Instinct: How the Mind Works"
summary: "The engine's tick order, its seams to a host, saving and reloading, the checker's groups of refusals, and what each package may name."
kind: reference
status: active
updated: 2026-12-22
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/core/**
  - suite/instinct/src/main/java/dev/acemagex/instinct/tool/**
depends_on:
  - suite/instinct/docs/data-formats.md
relates_to:
  - knowledge/archive/proposals/state-tree.md
---

# How the Mind Works

The mind never touches the world. What it knows arrives as named facts, and what it does leaves as tasks. So it runs without a game, can be checked before it runs, and can be played again from a log.

## Packages

| Package | What | May name |
|---|---|---|
| `dev.acemagex.instinct` | the mod's entry | NeoForge |
| `dev.acemagex.instinct.world` | the mind's host in the game ([its page](in-the-game.md)) | the game, NeoForge, Heddle's `api` |
| `dev.acemagex.instinct.api` | what a script or another mod may ask and tell | the game |
| `dev.acemagex.instinct.way` | a straight way walked in thought (`Line`), over land it is told of | the JDK alone |
| `dev.acemagex.instinct.core` | the condition language (`Expr`), the vocabulary (`Vocabulary`, the jar's `shelf.json`), the checker (`Checker`, `Interval`), the tree as checked (`Tree`), the engine (`Mind`) | the JDK alone |
| `dev.acemagex.instinct.core.json` | a JSON reader that keeps key order and finds keys written twice, with line and column | the JDK alone |
| `dev.acemagex.instinct.tool` | the command line, stories and their logs, the random run, the picture | `core`, the JDK |

`ArchitectureTest` reads the built classes and holds these to it, by a list of what is allowed.

## One tick, in order

1. The facts are read and rounded to two decimals, so nothing is decided on that the log does not show.
2. A task told failed or done, or past its known length, ends. An aspect that could not be kept is noted.
3. One door at most is taken, the first that opens:
   1. `anytime`, but for the states the active ones `ignores`;
   2. `go`, of the innermost state, then of each around it;
   3. `otherwise`, where a task failed or an aspect was lost;
   4. `then`, where every task that ends has ended;
   5. `otherwise`, where `most` ran out.
4. On a change, what is left ends innermost first. What is entered begins outermost first: `set`, then tasks, then `start`.

Beyond a state that `commits` nothing is asked, and the tasks around it are paused. What holds (`while`) is worked out each tick from the active states, so nothing can be left switched on. A refusal is logged once, and not again while only its count runs down.

## The seams

| Seam | Call |
|---|---|
| Facts in | `Mind.tick(facts, tells)`. A fact keeps the last value given; before the first it reads as with nobody about |
| Facts asked for | `Mind.readFrom(source)`: a fact is then read when a door asks, once a tick, and `read()` gives those read. `Mind.tick(ticks, facts, tells)` thinks for several ticks at once |
| Tasks out | `Mind.Host`: `start`, `stop`, `pause`. The host tells which failed, are done, or could not be kept (`Mind.Tells`). What it tells of a paused task is not heard: it tells it again once the task goes on |
| What holds | `Mind.holds()`, as written; `Mind.number(setting)` works a number setting out |
| The log | `Mind.Log`: each change and refusal as a sentence, and each change as a record |
| Trouble | `Mind.settle(why)`: a state that stays begins anew, a move goes back to `start`. `recent()` gives the last twenty changes. A failure of what the vocabulary says cannot fail is settled the same way |
| Calls from inside | A task may end, settle or reload its mind from inside `start` or `stop`: the change under way is made whole first. It may not tick it. What a host call throws comes out of the mind's own call, after the change |
| Chance | mulberry32 on the creature's seed and a count of draws |

## Saving, loading, reloading, ending

A mind has a life before its first tick and after its last, and each call answers there too:

| Call | Running | Loaded, before its first tick | New, before its first tick | After `end` |
|---|---|---|---|---|
| `save()` | the state if it stays | the state it was loaded with | no state | no state |
| `reload(next, why)` | begins anew at once, in its state if that still stays, else at `start` | the same choice, taken at the first tick | the new tree, from its start | stays ended |
| `tick(...)` | one tick | begins where it was | begins at `start` | null, and does nothing |

- A creature that `comes_back: fresh` keeps only its dice.
- Memory is taken up again only where the new file has one of the same name **and kind**; a saved creature or place is a text either way, so over a load those two are not told apart. A fact keeps its value over a reload only when it is written, and declared, exactly as before.
- Rests and times left are kept relative. `resumeAt` moves every time the mind keeps.

## What the checker refuses

`Checker.check` gives every fault as one line, `<place>: <fault>[: <cure>]`. A tree with a fault is never run. The groups: keys and their kinds; names (with "did you mean"); types and units; lengths fixed at load; the shape (no way out, never reached, could last for ever, ways out that circle); an answer to each thing way-finding may say; doors that can never open, are never taken, or take turns every tick; the body's clips, marks, paces and boxes.

## Agreement with the trial

The design's trial in Node (`prototypes/state-tree/`) and this engine give the same log, line for line, for the trial's 25 stories, and the same random runs draw for draw. `AgreementTest` compares them, and `node tools/instinct-compare.js` writes the trial's side again. They differ on purpose in these: units, declarations and the place of a key written twice exist only here, and a fact never given reads as with nobody about.
