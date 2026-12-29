---
title: "Pollard: Moving a Log"
summary: "How a trimmed log is moved by hand: a short one on the shoulder, a longer one pulled by one end, what it costs, and why none is lost or doubled."
kind: spec
status: active
updated: 2026-12-29
covers:
  - suite/pollard/src/main/java/dev/acemagex/pollard/log/Carriers.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/log/Grip.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Carrying.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Tow.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/client/Lie.java
  - suite/pollard/src/main/resources/data/pollard/data_maps/**
depends_on:
  - suite/pollard/docs/felled-log.md
relates_to:
  - knowledge/gameplay/professions/felling-by-the-lean.md
---

# Moving a Log

A [felled log](felled-log.md) with no limbs left can be moved by hand. One of 1 or 2 blocks goes on the shoulder; a longer one is pulled along the ground by one end.

## Taking It Up and Putting It Down

| Do | What happens |
|---|---|
| Sneak and right-click it with an empty hand | It is taken up. A long one is held by its nearer end |
| Walk | It comes along. Both hands are free, and whoever moves it is slower |
| Sneak and right-click a block, whatever is in the hand | One from the shoulder is put down there, along the way they face. One that is pulled is let go where it is; what was clicked doesn't matter |
| Sneak and right-click another log | The same, on top of that log |

- **Room:** it lies along the nearest of the four ways, on top of what is in its way, up to 2 blocks higher, or 2 blocks farther along and 1 to the side. With no room there it stays in their hands, and they are told.
- **A button held down** counts as one click, also when it comes to another log or a block once the first is put down; clicks that follow it as fast count with it.
- **Not taken:** a log with limbs, one that somebody else works on or carries, and one a guard (Heddle's touch guards, breaking) keeps. Before it is put down the guards are asked too (placing). Who worked on it last may take it at once; anybody else once that work is over.
- **Too small:** a [tiny player](../../heddle/docs/body-size.md#between-the-tiny-and-the-large) can't take one up, and one who shrinks lets go of it. They are told.
- **While it is moved** nothing is in its way and it is in nobody's: it goes through blocks and creatures, and can't be clicked, cut or struck. Its other end follows on the ground, up a step of one block, and down slowly; over an edge with no ground within 3 blocks it sticks out level.

## None Lost, None Doubled

The log stays the one entity it is, in the level it is in, and only follows whoever holds it. Who that is stands in `log/Carriers` alone and is never saved; no item stands for the log and no copy is made.

- **Let go by itself:** as soon as they die, leave, change the dimension, come more than 8 blocks farther in one tick (a teleport), mount, glide, sleep or only look on, and when its other end would go where nothing is loaded. It then lies where they were, and no guard is asked. With no room at all it lies in the wall; it never turns into wood.
- **Over the void** nothing would bear it, and leaves don't either, so nobody can put it down there, and whoever falls in with it leaves it where they last stood.
- **The server stops:** all are let go before anything is saved.
- **Saved in the middle,** as at a crash or when its chunk goes, it is written as a log that nobody holds and that lies where it would, were it let go then.
- **The slowness** is a passing modifier of the game (`pollard:carrying`), never saved and gone with the log.

## The Numbers

The data map `pollard:carrying` on the entity type `pollard:felled_log`, in `data/pollard/data_maps/entity_type/carrying.json`:

<!-- schema: none: a data map the game reads; its codec refuses unknown keys -->
```json
{ "values": { "pollard:felled_log": { "shoulder_length": 2, "shoulder": { "slows": 0.1, "least": 0.4 }, "drag": { "slows": 0.08, "least": 0.25 } } } }
```

| Key | Means |
|---|---|
| `shoulder_length` | The longest log that goes on a shoulder, in blocks; 0 for none |
| `slows` | The share of their speed that each log's worth of wood takes |
| `least` | The share they always keep, 0.05 to 1 |

So an oak length 2 blocks long and one thick leaves 80 percent of the speed, and 6 blocks of it, pulled, 52. A pack replaces the entry in its own file at the same place. With the entry removed nobody can move a log.

## What Players See

`client/Lie` tells where it is drawn, from whoever moves it as they are drawn, so the end they hold neither lags nor shakes; the other goes over 3 ticks to where the server says. On the right shoulder it lies along the way their body faces; to whoever carries it, it ends a little ahead of their eyes, or it would hide the way. Pulled, one end is in their hands and the other on the ground. Taken up or put down it goes there within 5 ticks. Pulled, it is as light as it is at their eyes; on a shoulder or on the ground, as it is at its own place.

**A lesson:** The game lights a whole entity by the light at one point, `getLightProbePosition`, its eyes at its own place. An entity whose place can come inside a block is drawn black there: answer with a point that stays in the open. (2026-12-25, Pollard's dragged log)

## What It Costs

While nobody moves a log: one look at an empty list each tick. For each log that is moved, one look at the ground a tick, and one small message a tick to each player who sees it.

## Placeholders

Every number on this page, and the two sounds. Until there are files, the game's own sounds play. To replace, under `src/main/resources/assets/pollard/`:

| File | Now |
|---|---|
| `sounds.json`: `heave` | The game's own wood, until there is `sounds/heave.ogg`: a log lifted or put down |
| `sounds.json`: `drag` | The game's own dirt, until there is `sounds/drag.ogg`: its end scraping over the ground, once every 1.5 blocks |

**Not built:** a pose of the arms, two players at one log, and pulling with an animal or a cart.
