---
title: Instinct's Debug View
summary: See in the game what a creature thinks, senses and means to do, now or up to 30 seconds ago; each layer, the cost, and why it changes nothing.
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/core/show/**
  - suite/instinct/src/main/java/dev/acemagex/instinct/client/show/**
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Shows.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/ShowNet.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Glimpse.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Notes.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Trace.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Standing.java
depends_on:
  - suite/instinct/docs/in-the-game.md
  - suite/instinct/docs/engine.md
  - suite/instinct/docs/way-finding-walk.md
---

# The Debug View

Shows what a creature with a mind thinks, while it goes on as if nobody looked. For operators (level 2). **Search**, **Ground** and the stretches of its own way need Instinct 0.20.0, and [looking back](#looking-back) needs 0.22.0; which version the pack has installed is in [the mod catalog](../../../knowledge/generated/mod-catalog.md).

## Using it

1. Look at a creature, up to 64 blocks off, and press **F7** ("Debug view: pin the creature you look at" under Instinct in the key settings). It is pinned. The same key lets go of it. Up to 16 can be pinned.
2. Switch layers with the commands below. Mind, choices and route are on from the start. What you choose is kept on your computer (`config/instinct-show.json`), for every world.

| Command | What |
|---|---|
| `/instinct show` | which layers are on, and how many creatures are pinned |
| `/instinct show <layer>` | switches `mind`, `choices`, `senses`, `pack`, `route`, `search` or `ground` on or off |
| `/instinct show near` | a short label over every creature with a mind within 48 blocks, 32 at the most: its state, and for how long |
| `/instinct show off` | lets go of everyone and takes the labels away; the layers stay as chosen |
| `/instinct show pin <creature>` | pins it, or lets go of it, as the key does |
| `/instinct show cost` | what looking on took of the server's ticks and sent, over the last 200 in which somebody did, and for how long nothing was done since; and what drawing it takes of your own frames, and keeping it to look back of your own ticks and memory |

The panel, the ranges, the home and the area are shown for one pinned creature: the one last nearest the middle of your view. All else is shown for each. While the [tuning](tuning.md#joined-to-the-debug-view) is open, the number it points at is marked here. Pins end when the creature dies or unloads, and when you leave the world or change dimension.

## The layers

**Mind**, over its head: its state, how long it has been in it, and why it last changed. In red: that it stands still for a fault, or comes up out of the ground.

**Choices**, a panel at the left edge: every way out of the states it is in, in the order the mind asks them, the anytime doors first. Then where it goes once its task ends or fails, or its time is up, and its last six changes.

- Behind each name in a condition stands its value in brackets. Each part is **green** where it helps the door open and **red** where it keeps it shut. A door's name is green if it would open, red if not, and yellow where its condition holds but the state behind it rests or lacks something.
- `~` before a value: not read in the last 20 ticks. `?` after it: not read since you look on, so it is what an earlier door saw. A mind reads a fact only when a door asks, so behind the first red part of a condition old values are the rule.

**Senses**, rings on the ground: how far it senses one who stands (yellow), crouches (orange) and crouches behind it (brown), and how far it keeps to whom it hunts (grey). A red line goes to whom it hunts, a yellow post stands at its home, and a green line runs where one on the ground leaves [its area](area.md) to the side. The floor of the area is not drawn.

**Pack**: at each member's feet its part, whether it leads, and whether it has its turn or strikes (orange). A line goes to the place it was given.

**Route**: the way it follows in blue, darker where it has been, its next point marked, its goal green, or red where the way does not lead there. White is a straight line with no search for a way. A crossing (a leap, a climb) is a pink arc with its name, "may cross here" while it is only offered.

A creature that finds [its own way](way-finding-walk.md) shows it stretch by stretch, in the colour of how it goes there: **blue** walks, **dark blue** wades, **sea green** swims, **violet** goes under water, **orange** drops or goes down, **yellow** climbs, **pink** jumps and leaps. All but walking are named too. While it still looks and has set out on the best way so far, the line is **dashed**, and its goal yellow. Where no way leads there and it stands, a dashed red line runs to the goal.

**Search**, for one that finds its own way: every place its last search looked at, as a small square, from violet for the first over green to red for the last. Over its head stands how many it looked at, what that took of the server's time, over how many ticks, and why it ended ("a way", "walled in", "too far, or its map ended" and so on), in green for a way, in red for any other end, and in yellow while it still looks. "As another found": it knew from another search that no way leads there, and goes to the nearest place that one had found. A long search shows every second place, or every fourth, eighth and so on, so that it is all there and its order too. One that went straight there has no squares: it only tried the line. The next search takes the place of the last, often a second later: `/tick freeze` of the game holds both still to be looked at, and `/tick unfreeze` lets them go on.

**Ground**, for one that finds its own way: where its body can stand, up to 12 blocks to each side and 6 up and down, by the land as it knows it: that of its way while it goes, which it looks at again, and that of its last way or search while it stands, however old. Green is free. Red is where only its area lets no way end: beyond it, and in its outermost 2 blocks, which a way may still cross. Where nothing is drawn it doesn't fit, or doesn't know the land.

Lines are solid in the open and faint through what is before them. Text is always in front. Where labels would lie over one another, those farther off move up. One that would have to go too far from its creature is cut to its first line, and then left out. All keep off the panel, and off the screen's upper right corner, where the pack has its minimap.

**Search and Ground stay empty for a creature that goes by the game's way-finding.** The pack's Leshy and hounds and the test creature `walker` find their own.

## Looking back

Your own game keeps the last 30 seconds of what it was told of the pinned creatures. When something odd has happened, press **F8**: the view stops. The panel, the lines and the labels are then those of one tick, the newest at first. The keys stand on the screen while it is stopped, over the hotbar:

| Key | What |
|---|---|
| F8 | stops, and goes on |
| Left, Right | a tick back or on. Held down it goes at the game's own pace, and after two seconds five times as fast |
| Up, Down | to the change of state before or after this tick; where there is none, to that end of it all |

Over the keys stands how long ago the tick was when you stopped, a line of all that is kept with a green mark at each change of state, and the last change up to there with its reason. They speak of the creature whose panel is shown: look at another one's outline to change to it. All five keys can be changed under Instinct in the key settings; the four arrows do something only while the view is stopped.

- **The world is not rewound,** and goes on meanwhile. A white outline stands where a pinned creature stood, a grey one where one of its pack or whom it hunted stood, each with a short line to where it was turned. Rings and the edge of its area follow the ground as it is now.
- **Outlines move with every tick, and what it thought every fourth,** as it was sent. So a change can have come up to four ticks before the tick that shows it. Two changes between two looks are one mark; the panel's last changes list both.
- **Only what was shown is kept.** A layer that was off then has nothing to show; one that you switch off hides its part of the past too.
- **It goes on being kept while you look back,** so stopping again reaches right up to that moment.
- **One that died or left can still be looked back at** until its 30 seconds are over. The mark of its death says that its mind ended; what it thought last stands a tick before. When you let go of the last one yourself, or with `/instinct show off`, all of it is thrown away at once, as when you leave the world or change dimension.

What is older or finer than that is in the log: `/instinct log` keeps it, and [the command line](../README.md#the-command-line) reads it.

## Watching changes nothing

A fact asked for is a fact read: the read looks at the world and may be remembered, and some draw chance. So:

- **The view shows what is written down.** `Reading` and `Glimpse` take the last value of every fact (`Mind.known`), never `Mind.get`, `Senses.read` or `Life.info()`, and make no creature think. While choices are watched, a mind also notes when it read each fact (`Mind.watched`); nothing asks for that note but the view.
- **A search writes down where it looks only for one who looks on** (`Trace`), and never reads it. A pinned creature begins to take such notes (`Notes`) once somebody shows its search or its ground, of its last search only, and they are gone when nobody does, though it may still follow the way that search found. What a search took is measured beside the clock that shares out its turns, not with it.
- **`GlimpseTest` holds them to it:** it lists every method of a creature, its mind, its way and the land that these classes may call, and any other is a failure. `ShowTest` runs each test creature watched and unwatched, and wants the same log.
- **The row `show-same`** plays one pack hunt three times with the same chance: twice unwatched, then watched with every layer on. All logs must be equal, line for line. Nobody else is in the world meanwhile, since all creatures share so many looks for a way in a tick. Its planted fault reads facts in the look. **`show-way`** does the same with one that finds its own way out of a dead end, tick by tick.

## What is sent

- The client asks (`ShowNet.Ask`: layers, near, pins), and the server checks the level at each ask and once a second after. It stops when the player lets go, leaves, changes dimension or may no longer.
- A pinned creature is looked at every 4 ticks, one near every 10. No more than 4 of each a tick for one player, and no more looks once 8 KB went out in it.
- A look is a `Shot`: parts by number (now, values, clocks, changes, sight, pack, route, search, ground). Only the parts that changed go out, and of a route's step only the step. The outline of a tree (`Sheet`) goes once.
- A search can look at 20,000 places. 4,096 are kept at the most, each as one number of 4 bytes, and 512 more go out with each look (2 KB). Where it can stand is worked out once a second, for one creature in a tick, 1,024 places at the most, and goes out only when it changed. A way has 64 points at the most.
- **To add a part or a kind of route,** give it the next number. A client passes over a part it does not know, by its length.
- **A `Shot` never changes once made,** and times in it are the mind's own ticks, so keeping a row of them is enough to look back: the server does nothing for that and does not know of it (`core.show.Past`, `client.show.ShowPast`).
- What is kept to look back shares every part that did not change. It takes 8 MB at the most, by its own count, and as much again while you look back; the oldest ticks go first. Tried without a game with a creature as large as the Leshy: seven pinned take about 2 MB for the 30 seconds and sixteen 5 MB. Sixteen that search for a way without an end fill the 8 MB with 10 seconds. The count was never less than what Java's memory grew by. In the pack 30 seconds of the Leshy and fifteen hounds took 2.6 to 3.4 MB, and 23 seconds of the Leshy alone 0.23 MB.
- While nobody looks on, the server's tick asks one map whether it is empty, and no mind notes anything.

## Drawing

Lines are drawn at `AFTER_LEVEL`, after a shader pack's last pass, with the game's plain shader, first faint without depth and then solid with it. Only for the player's own camera: Immersive Portals draws other views as whole levels. The places of a search and of the ground are laid once for each change and stay with the graphics card (`ShowPlaces`); lines are laid anew in each frame. Text is part of the interface, laid where the level's matrices put the place. The panel lies before the labels by its depth and not only by its turn, since in the pack the text of labels otherwise shows through it (most likely ImmediatelyFast, which gathers the interface's drawing).

## Cost

Measured on 2026-12-26 in a client of the full pack: the Leshy and six hounds pinned in a hunt, every layer on, 200 ticks at a time (`prototypes/performance/scenes/instinct-show.txt`, two runs).

| | A tick on average | At worst |
|---|---|---|
| Looking on at seven | 0.13 to 0.18 ms | 0.29 to 0.46 ms; 1.01 ms in one of four readings |
| The seven minds themselves, for comparison | 0.57 to 0.68 ms | 1.5 to 9.0 ms, watched or not |
| Sent to the one who looks on | about 250 bytes | 1.1 KB |

Once all were let go, nothing was read, kept or sent for the 246 ticks until `/instinct show cost` was asked again.

What drawing takes of a player's frames, measured on 2026-12-27 in the same pack with its shaders on, at about 6 ms a frame (`prototypes/performance/scenes/instinct-show-ways.txt`):

| | A frame longer by | Of that by its own clock |
|---|---|---|
| One pinned, the layers that are on from the start (two rounds) | under 0.1 ms | 0.05 to 0.07 ms, at worst 0.25 ms |
| The worst: seven pinned with every layer on, each after a search over all the land it could come to (one round) | about 0.5 ms | 0.16 ms, and 0.22 ms while the searches came in, at worst 0.5 ms |

Looking on at those seven took 0.11 ms of a server tick, at worst 1.3 ms, and sent 880 bytes in a tick, at most 6.7 KB. `/instinct show cost` tells both of the last 200 ticks and frames.

To look back, measured on 2026-12-27 in the same pack (`prototypes/performance/scenes/instinct-show-past.txt`, one run): keeping it takes 0.04 to 0.05 ms of a tick of the player's own game, at worst 0.23 ms, with one pinned as with sixteen. With sixteen and all 30 seconds kept, stopping made no late picture: the longest around six stops took 13.3 ms, against 20.4 ms while it ran live. None of those searched for a way; with nine that had (`instinct-show-keys.txt`, one run) the longest around six stops took 8.6 ms and around two jumps to a change 5.9 ms, against 18.9 ms live.
