---
title: Instinct's Debug View
summary: See in the game what a creature thinks, senses and means to do, layer by layer; how to use each, what it costs, and how it stays out of the creature's way.
kind: reference
status: active
updated: 2026-12-26
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/core/show/**
  - suite/instinct/src/main/java/dev/acemagex/instinct/client/show/**
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Shows.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/ShowNet.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Glimpse.java
depends_on:
  - suite/instinct/docs/in-the-game.md
  - suite/instinct/docs/engine.md
---

# The Debug View

Shows what a creature with a mind thinks, while it goes on as if nobody looked. For operators (level 2).

## Using it

1. Look at a creature, up to 64 blocks off, and press **F7** ("Debug view: pin the creature you look at" under Instinct in the key settings). It is pinned. The same key lets go of it. Up to 16 can be pinned.
2. Switch layers with the commands below. Mind, choices and route are on from the start. What you choose is kept on your computer (`config/instinct-show.json`), for every world.

| Command | What |
|---|---|
| `/instinct show` | which layers are on, and how many creatures are pinned |
| `/instinct show <layer>` | switches `mind`, `choices`, `senses`, `pack` or `route` on or off |
| `/instinct show near` | a short label over every creature with a mind within 48 blocks, 32 at the most: its state, and for how long |
| `/instinct show off` | lets go of everyone and takes the labels away; the layers stay as chosen |
| `/instinct show pin <creature>` | pins it, or lets go of it, as the key does |
| `/instinct show cost` | what looking on took of the server's ticks and sent, over the last 200 in which somebody did, and for how long nothing was done since |

The panel, the ranges, the home and the area are shown for one pinned creature: the one last nearest the middle of your view. All else is shown for each. Pins end when the creature dies or unloads, and when you leave the world or change dimension.

## The layers

**Mind**, over its head: its state, how long it has been in it, and why it last changed. In red: that it stands still for a fault, or comes up out of the ground.

**Choices**, a panel at the left edge: every way out of the states it is in, in the order the mind asks them, the anytime doors first. Then where it goes once its task ends or fails, or its time is up, and its last six changes.

- Behind each name in a condition stands its value in brackets. Each part is **green** where it helps the door open and **red** where it keeps it shut. A door's name is green if it would open, red if not, and yellow where its condition holds but the state behind it rests or lacks something.
- `~` before a value: not read in the last 20 ticks. `?` after it: not read since you look on, so it is what an earlier door saw. A mind reads a fact only when a door asks, so behind the first red part of a condition old values are the rule.

**Senses**, rings on the ground: how far it senses one who stands (yellow), crouches (orange) and crouches behind it (brown), and how far it keeps to whom it hunts (grey). A red line goes to whom it hunts, a yellow post stands at its home, and a green line runs where one on the ground leaves [its area](area.md) to the side. The floor of the area is not drawn.

**Pack**: at each member's feet its part, whether it leads, and whether it has its turn or strikes (orange). A line goes to the place it was given.

**Route**: the way it follows in blue, darker where it has been, its next point marked, its goal green, or red where the way does not lead there. White is a straight line with no search for a way. A crossing (a leap, a climb) is a pink arc with its name, "may cross here" while it is only offered.

Lines are solid in the open and faint through what is before them. Text is always in front. Where labels would lie over one another, those farther off move up.

**A creature that finds [its own way](way-finding-walk.md)** shows no route yet; nor is there anything of the search or the ground. The past can't be looked at again: `/instinct log` keeps it, and [the command line](../README.md#the-command-line) reads it.

## Watching changes nothing

A fact asked for is a fact read: the read looks at the world and may be remembered, and some draw chance. So:

- **The view shows what is written down.** `Reading` and `Glimpse` take the last value of every fact (`Mind.known`), never `Mind.get`, `Senses.read` or `Life.info()`, and make no creature think. While choices are watched, a mind also notes when it read each fact (`Mind.watched`); nothing asks for that note but the view.
- **`ShowTest` holds them to it:** it lists every method of a creature and its mind that these classes may call. It also runs each test creature watched and unwatched, and wants the same log.
- **The row `show-same`** plays one pack hunt three times with the same chance: twice alone, then watched with every layer on. All logs must be equal, line for line. Its planted fault reads facts in the look.

## What is sent

- The client asks (`ShowNet.Ask`: layers, near, pins), and the server checks the level at each ask and once a second after. It stops when the player lets go, leaves, changes dimension or may no longer.
- A pinned creature is looked at every 4 ticks, one near every 10. No more than 4 of each a tick for one player, and no more looks once 8 KB went out in it.
- A look is a `Shot`: parts by number (now, values, clocks, changes, sight, pack, route). Only the parts that changed go out, and of a route's step only the step. The outline of a tree (`Sheet`) goes once.
- **To add a part or a kind of route,** give it the next number. A client passes over a part it does not know, by its length.
- **A `Shot` never changes once made,** and times in it are the mind's own ticks, so keeping a row of them is enough to look back.
- While nobody looks on, the server's tick asks one map whether it is empty, and no mind notes anything.

## Drawing

Lines are drawn at `AFTER_LEVEL`, after a shader pack's last pass, with the game's plain shader, first faint without depth and then solid with it. Only for the player's own camera: Immersive Portals draws other views as whole levels. Text is part of the interface, laid where the level's matrices put the place. The panel lies before the labels by its depth and not only by its turn, since in the pack the text of labels otherwise shows through it (most likely ImmediatelyFast, which gathers the interface's drawing).

## Cost

Measured on 2026-12-26 in a client of the full pack: the Leshy and six hounds pinned in a hunt, every layer on, 200 ticks at a time (`prototypes/performance/scenes/instinct-show.txt`, two runs).

| | A tick on average | At worst |
|---|---|---|
| Looking on at seven | 0.13 to 0.18 ms | 0.29 to 0.46 ms; 1.01 ms in one of four readings |
| The seven minds themselves, for comparison | 0.57 to 0.68 ms | 1.5 to 9.0 ms, watched or not |
| Sent to the one who looks on | about 250 bytes | 1.1 KB |

Once all were let go, nothing was read, kept or sent for the 246 ticks until `/instinct show cost` was asked again.
