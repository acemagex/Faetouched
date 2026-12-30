---
title: "Instinct: How the Mind Works"
summary: "The engine's tick order, its seams to a host, saving and reloading, the checker's groups of refusals, and what each package may name."
kind: reference
status: active
updated: 2026-12-25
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
| `dev.acemagex.instinct.way` | a straight way walked in thought (`Line`), over land it is told of; [way-finding](way-finding.md) over a map of floors; looks for a way shared out among all who ask (`Share`); one who was thrown, watched until a wall stops them (`Flight`); the look of one who is held, turned and given back (`View`); how one that is called in comes (`Arrival`, `Soil`); where the edge of an area shows itself (`Rim`) | the JDK alone |
| `dev.acemagex.instinct.core` | the condition language (`Expr`), the vocabulary (`Vocabulary`, the jar's `shelf.json`), the checker (`Checker`, `Interval`), the tree as checked (`Tree`), the engine (`Mind`) | the JDK alone |
| `dev.acemagex.instinct.core.group` | creatures that hunt together: the file (`Group`), whose turn it is (`Turns`), the parts and calls (`Pack`) | `core`, the JDK |
| `dev.acemagex.instinct.core.show` | what [the debug view](debug-view.md) tells of a mind, and how it goes over the wire | `core`, the JDK |
| `dev.acemagex.instinct.core.tune` | the numbers of a creature's files that [can be turned](tuning.md), and what is turned | `core`, the JDK |
| `dev.acemagex.instinct.client` | what a player's own game does by itself: the look and the blow of one who is held, [the edge](guardians.md#its-edge) of a guarded land | the game's client, `way`, `world`, Heddle's `api` |
| `dev.acemagex.instinct.client.show` | the debug view on a player's screen | the game's client, `core.show`, `world.ShowNet` |
| `dev.acemagex.instinct.client.tune` | the panel and the screen for them | the game's client, `core.tune`, `world.TuneNet` |
| `dev.acemagex.instinct.core.json` | a JSON reader that keeps key order and finds keys written twice, with line and column | the JDK alone |
| `dev.acemagex.instinct.tool` | the command line, stories and their logs, the random run, the picture, the long trial of way-finding | `core`, `way`, the JDK |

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

## Groups

What the game tells a group, and who belongs to one, is on [the page for groups](groups.md).

**Turns belong to the prey,** so that every group that hunts it shares one room. Each tick, whoever would strike says so (`wish`), and `Turns.tick` gives at most one turn that waits to be begun.

- **A round** begins with a blow. Another may join it while its weight fits what is left of the room, and its blow falls at least `between` ticks after the last.
- **It ends** once no blow is on its way and `between` has passed. Then no blow falls until `pause` is over, counted from the last one. An attack may begin within the pause if its blow falls after it. One that fills the room keeps the round open for as long as it goes on: nobody strikes whom another holds. If less than `between` is then left of the shortest pause, the pause begins as it ends.
- **The best opening goes first,** then the nearer, judged anew each tick. A better one takes a turn that waits, never one that is begun. Where the best is only too early, the worse ones wait with it: a shorter warning is no way to be always last.
- **After everyone else** come whoever had the last round to itself, and whoever let a turn lapse unbegun.
- **An attack broken off** counts as a blow at that moment, and nobody joins its round after it: whoever broke it has the pause. One begun before the break still falls.

**A pack gives parts,** each with a place, to those who hunt its prey and do not strike; one alone has none. The prey has eight places round it, counted from the leader's side. That place and its two neighbours stay empty, so the way open to the prey leads to the leader.

| Part | Where |
|---|---|
| `aside` | out of the way of an attack that fills the room, from when its turn is given until it is over; before any other part |
| `cut_off` | ahead of a prey that runs, but not of one that runs to the leader |
| `drive` | on the far side from the leader; none without a leader of a kind of its own |
| `behind` | in the half at its back |
| `feint` | in towards it from a place; whoever has not for longest |
| `circle` | a place at a time, turning back at the leader's side; the outer ring when the inner is full |
| `scatter` | away, after the leader's death |

A part is kept for `keep_part` ticks if its place can still be had. With no place to stand one has no part.

**The host** calls `Turns.tick` and `Pack.tick` first in a tick, before anyone acts; `Pack.hunts` with who hunts the prey now; `Pack.look` every few ticks and whenever `urgent()`, but not while `idle()`; and `end` however an attack ends. It answers three questions of the land: whether one can stand on a spot about as high as the prey, at most once for each place in a look; whether this member can about as high as it stands itself, to run off or step aside; and whether it gets there, asked only of whom it would send. With many packs, `Looks` says which may look in a tick. Two packs on one prey share turns, but not places. **When the leader dies** the turns that wait go back, they scatter, and then each hunts for itself: no parts, no calls, one attack at a time, and no new leader. A leader that only leaves is followed by the next.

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
