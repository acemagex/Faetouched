---
title: "Stint Acts: Recorded and Replayed"
summary: "A stint's acts recorded as a player works and played again by a worker (0.25.0): its luck, its scores, a step type's form, restarts, limits and cost."
kind: spec
status: active
updated: 2026-12-31
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/replay/**
  - suite/stint/src/main/java/dev/acemagex/stint/run/ActNotice.java
  - suite/stint/src/main/java/dev/acemagex/stint/record/Luck.java
  - suite/stint/src/main/java/dev/acemagex/stint/api/Recordings.java
  - suite/stint/src/main/java/dev/acemagex/stint/api/ActForm.java
depends_on:
  - suite/stint/docs/architecture.md
  - suite/stint/docs/carving-and-tracing.md
---
# Stint Acts: Recorded and Replayed

Stint records what a player does on a stint, act by act, and a worker plays it again at another target of the same kind. **The step's own rules judge every played act afresh; nothing is copied onto the piece.** Stint records nobody by itself and has no golem: a mod says whom to record and who plays ([golems](../../../knowledge/gameplay/professions/golems.md)).

## For a Mod That Records

`StintApi.recordings()`, on the server's thread only:

| Call | Does |
|---|---|
| `record(whom, to)` | Asked once, as the mod is made. `whom` is asked as a player begins a stint, and `to` gets the recording when that stint completes |
| `codec()` | A recording's stored form, for the server's own files |
| `begin(worker, id, recording, at)` | Begins the recorded stint on the target at a block, or says why not; then nothing is begun or drawn |
| `resume(worker, id, recording, at)` | Goes on with one begun before a restart, or let go of |

The `StintReplay` they give plays the acts due each time `tick()` is called. **Not calling it is a pause:** the replay's clock is its own and stands still. It is never faster than the recorded hand. Call it first in the very tick `begin` or `resume` gave it: called from the next tick on, every piece takes one tick longer than it was taught.

The worker carries what the recording lists as used, and stands near enough to hold the stint. A mod's worker that is no player is Heddle's `Worker` ([activities](../../heddle/docs/activities.md#workers)).

**A recording is the server's own.** A replay believes the eye and the reach it reads, so one is never read from a client.

## What a Recording Holds

| Part | Holds |
|---|---|
| The work | Target file, sequence, each step's ID and type |
| The start | The piece's cells, and what each `stint:carve` step is to carve them to |
| The luck | The number all of the stint's draws come from |
| Each act | Its step, the ticks since the stint began, the act in its step type's form, and how much of it was refused |
| What was used | The items its steps drew, and how many |
| What came of it | The score of each step, and the cells the last act left |

**Every place is written as if the target stood at the world's origin, facing north.** A block with a front is turned by that. A workpiece has none, so a replay takes the first of the four turns in which its cells begin as the recorded ones did.

No recording is given when:

- the stint failed, was cut short, or ended by its time and not by an act;
- another player worked on it too, or the piece was replaced under it;
- an act's step type has no form for it;
- a line of it [began part-way](carving-and-tracing.md#beginning-part-way-0300) (0.30.0): its acts are only the rest of it;
- the sequence has a step with `ended_by` (the first of its two clicks is refused, so it is in no log);
- the target has numbers of its own, drawn with it (a plot's): another target has others.

## The Same Luck, the Same Score

Every random draw of a stint, its lengths and its pay come from one number in its record (`Luck`). A replay begins with the recorded number, so it draws the same, step by step.

**A step that passes in a replay has the recorded score, and one that fails is never better than it failed.** So a piece comes out at the recorded grade, never above it, even where a step type draws luck of its own.

## For a Step Type

A step type that golems may work gives its acts a saved form, by `StepType.recorded()`. Two rules:

1. **Keep all that the act was judged by** (the time in the stroke, the eye, the reach), since it is judged again. An act that names no place in the world needs only `ActForm.of(codec)`; one that does turns its places with `RecordedAt`.
2. **Draw luck from `StepContext.random()`** and nowhere else, or the replay draws otherwise.

| Step type | Can be recorded |
|---|---|
| `stint:carve` | On a workpiece |
| `stint:trace` | Yes; along the cells of a surface only where the target is turned the same way |
| `nock:true` (arrows) | Yes |
| `anneal:strike`, `anneal:quench` | Not yet |
| All others | Not yet: a stint with acts on them gives no recording |

## When It Does Not Begin, and When It Stops

It does not begin, and nothing is drawn, when the target file is gone; when the sequence, a step's ID or its type changed since; when the piece does not start with the recorded cells or is to become something else; when a stint is on the target already; or when the stint itself refuses (an item is missing).

It stops, and says at which act, when an act is refused, or more or less of it is refused than was; when the piece is gone, replaced or not loaded; and when **somebody else acts on the stint: it is theirs from then on.** The work stays as it is, for whoever takes it up. After the last act it says so if the stint goes on, or if the piece is not, cell for cell, as the recorded one was left.

**A restart loses nothing.** How far the replay is stands in the stint's own record, saved with what the acts did, so none is played twice or left out.

## What Others Are Told

**A view writes no word beside an act that a worker plays** (the author, 2026-12-30: words are for what a player does; sounds and all that is drawn stay). `ClientRecord.replayed()` says so for every station (0.27.0): true while a recording is played there. It comes in the same summary as what the act changed, and is false again from the first act of anybody else.

## Limits

- **A step's settings are not compared,** only its ID and type. A `length`, `needs` or `on_fail` changed since is met as it is now.
- **A deadline runs on in a pause,** and a worker paused for longer than the session's idle time loses its hold; `resume` takes it up again.
- **A stroke cut by a restart begins its pace anew,** so its next chips may be judged otherwise; then the replay stops and says so.
- **Size:** a chip takes about 260 bytes, so a tall piece's 760 chips are some 200 KB. That belongs in a file on the server which an item names, not on the item.

## What Many Cost

Measured on 2026-12-30 on a bare server with nothing else running on the computer (`testing/replay-load.json`): stand-ins that each repeat one carving at a tall piece of their own, all in sight of one player who is sent everything. 200 ticks each.

| At work | Acts, of a tick's 50 ms | The worst tick's acts | Sent to a player who sees all |
|---|---|---|---|
| 1, at a player's pace | 0.09 ms | 0.26 ms | 16 KB a second |
| 10 | 0.34 ms | 1.16 ms | 156 KB a second |
| 50 | 1.35 ms | 4.65 ms | 778 KB a second |
| 50, three chips a tick | 7.20 ms | 11.24 ms | 1,732 KB a second |

The cost follows the number of acts, some 0.05 ms for one, and nothing in it grows faster than that. Carving is the dearest work there is: hundreds of acts and a new shape at each. Saving 50 such records took 1.2 to 1.4 ms, and 5 ms once while the server was still warming up. Not measured: the golems' own bodies, a pack with all its mods, and what 50 of them cost a client to draw.

## Tests

`TurnTest` and `ReplayTest` turn cells, faces, points and chips every way and play simulated strokes; `RecTest` keeps a replay under way, its score and its luck. On a server the rows `act-log`, `act-replay`, `act-refused` and `act-resume` carve ([testing](testing.md)), and Nock's `fletch-again` makes arrows with luck in them. `testing/replay-load.json` is the measurement above; it runs alone, in a turn for the whole computer.
