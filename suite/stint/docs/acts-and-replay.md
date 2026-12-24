---
title: "Stint Acts: Recorded and Replayed"
summary: "The two golem proofs (0.20.0): a log of a carving's acts, and its replay at a piece turned another way. Internal, and off outside the test rows."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/replay/**
  - suite/stint/src/main/java/dev/acemagex/stint/run/ActNotice.java
depends_on:
  - suite/stint/docs/architecture.md
  - suite/stint/docs/carving-and-tracing.md
---
# Stint Acts: Recorded and Replayed

A golem is to repeat a stint a player worked ([assessment](../../../knowledge/gameplay/professions/golem-assessment.md)). This is the first two stages of its proof plan: **a carving's log holds every chip in order, and a stand-in that plays it at a piece turned another way carves the same piece, cell for cell.** It is built and its plain tests pass; **its three server rows have not run yet,** so neither stage counts as passed. There is no golem, no item and no command. All of it is internal, and only those rows make a recorder.

## The Notice

Every act on a stint passes through one method of the engine. It tells an `ActNotice` of each act a step takes, in order, with the step and the player, **before** the step hears it: the last act ends the stint. An act the engine refuses is not told, since it changes nothing. Outside the rows nobody listens.

## The Recording

`Recorder` follows a player who is named to it, from the stint's begin event to its end, however it ends. `Recording` has one stored form (`format` 1) and holds:

| Part | Holds |
|---|---|
| The work | Target file, sequence, and each step's ID and type |
| The start | The piece's cells, and for each `stint:carve` step the cells it is to be carved to |
| Each act | Its step, the ticks since the stint began, and the act in a form of its step type's own (`ActForm`) |
| What came of it | How much of each act was refused, and the cells the last one left |
| `lacks` | Why the recording is not whole, if it is not |

**A chip keeps what the server judges it by:** the cell, its face, size and lean, the hit, the stroke it belongs to and the time in it, where the carver's eye was and how far they reached. A chip that was refused is kept too, and is refused again for the same reason.

**Every place is written as if the piece stood at the world's origin, unturned** (`Frame`, `Turn`). A workpiece has no front, so whoever records says how it is turned.

A recording is not whole, says so and is never played when:

- another player worked on the stint too, or the piece was replaced under it;
- an act has no form to keep;
- the sequence has a step with `ended_by` (the first click of the two it takes is refused, so it is in no log);
- the stint ended by no act: cut short, or its time ran out.

## The Replay

`Replay` begins the same stint at another piece, turned a quarter, a half or not at all, and hands its step each act at its tick through the engine, as a player's would come. **The step's own rules judge every act afresh:** nothing is copied onto the piece. The chips are judged from the recorded eye, turned with the piece, so it does not matter where the worker stands, only that they hold the stint.

Nothing is begun, and the reason is given, when:

- the recording is not whole;
- the sequence, or a step's ID or type, changed since;
- the piece does not start with the recorded one's cells, or is to be carved into something else;
- a stint is on that piece already, one lifted off half worked included.

It stops, and says at which act, when the engine refuses one, when more or less of it is refused than was, and when the piece is gone, replaced or not loaded. After the last act it says so if the stint goes on or the piece is not, cell for cell, as the recorded one was left.

**What it does not do:**

- **A step's settings are not compared,** only its ID and type. A `length`, `needs` or `on_fail` changed since is met as it is now.
- **A pause is not an act.** A worker idle for longer than the session's idle time loses the stint, and the next act is refused.
- **One that stops leaves its stint on the piece,** held by the worker. One under way is forgotten in a restart, while its stint stays.
- **Called late, it plays all that is overdue at once.**

## What Stands Between This and a Golem

- **Only `stint:carve` on a workpiece has a form.** Each further step type needs one (a trace's strokes, a hammer's blows), and one with luck in it needs the other reading of "exactly": the recorded scores.
- **Heddle holds no stint for a machine's stand-in player.** The rows carve by one because the test switch lifts that. A golem needs a rule of its own there.
- **Items.** A replayed stint draws its inputs from the worker and pays them, as from any player.
- **Size.** A chip takes about 260 bytes in the stored form: a tall piece's 760 chips are some 200 KB. Packed it is about 10 bytes for a carver who stands still and some 40 for one who moves (a guess from made-up movement). That belongs in a file on the server which an item names, not on the item.
- **Trust.** A replay believes the eye and the reach it reads. A recording is the server's own and must never be taken from a client.

## Tests

`TurnTest` and `ReplayTest` turn cells, faces, points and chips every way, and play a simulated drag, a stroke too fast and chips out of reach through Heddle's own replay. The rows `act-log`, `act-replay` and `act-refused` are to do it on a server ([testing](testing.md)); they have not run yet.
