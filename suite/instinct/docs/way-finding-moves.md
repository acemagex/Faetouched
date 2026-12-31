---
title: "Instinct: Moves on Its Own Way"
summary: "How a creature that goes by Instinct's own way-finding leaps and climbs: what its body file says, when its script is asked, and how it goes on."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Ways.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Walks.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Crossings.java
depends_on:
  - suite/instinct/docs/way-finding-walk.md
  - suite/instinct/docs/in-the-game.md
---

# Moves on Its Own Way

A creature whose body file has a `way` ([going by it](way-finding-walk.md)) leaps and climbs by the same rules as every other: a script says how its kind does it, and a door of its tree takes the offer ([Crossings](in-the-game.md#crossings)). What is another is who finds the place. The game's way-finding knows nothing of leaps, so there a script looks for one wherever a straight line is cut. **Here the way itself has the leap in it,** and the script is asked for that one alone.

**A jump up a ledge is no such move:** a creature with a small stride [does it by itself](way-finding-walk.md#how-it-is-moved), and nobody is asked.

**Of the pack's creatures the Leshy goes by this** ([its own way](../../../knowledge/world/creatures/leshy-design.md#its-own-way-built)), and so does the rows' test creature.

## What the body file says

Two keys of `way`, each an object. Left out, the creature has no such move on its way. A state must allow it too, by `ways`: one that says only `walk` never gets a way with a leap in it.

| `leap` | What | Left out |
|---|---|---|
| `far` | the longest, in blocks from where it leaves the ground to where it lands; at least a block more than `near` | must be there |
| `near` | every leap is longer than this | 1 |
| `up`, `down` | how much higher and lower it may land | 0, 0 |
| `run` | so many blocks before the edge it stands as it begins, all of them clear | 0 |
| `high` | the height of its box in the air | that of its box |
| `level` | so many blocks across the ground must lie level where it comes down; where it begins, half a block round it. On the way nothing may stand within a tenth of a block of its box, and there a fence or a post counts as a whole block | 0: wherever it can stand |
| `carried` | the last so many blocks of its length it is carried on over the ground, which must lie level; no more than `near` | 0 |
| `gravity` | (from 0.40.0) how much faster it falls with each tick in the air. It is for the script alone, which asks for it as it holds now: `InstinctApi.crossing(creature, "leap", "gravity", otherwise)`, and so for any number here | the script's own |
| `ticks`, `ticks_a_block` | how long one takes, and how much longer for each block of it | 40, 0 |

| `climb` | What | Left out |
|---|---|---|
| `up` | the highest ledge; with `whole`, by that much higher too | must be there |
| `ticks` | how long one takes | 40 |
| `high` | the height of its box as it climbs | the lowest it has |
| `level` | so many blocks along the edge, and as many inwards, the ledge must lie level, on some stretch before its box; so must the ground it begins on, with a free block behind it | 0: wherever it can stand |
| `whole` | only a ledge whose height is within this of a whole number of blocks; less than 0.5 | of any height |

Level is what lies no more than half a block lower, dry and harmless, with nothing above it; the edge itself is all of one height.

The ticks weigh a leap against the way round: they are no clock for the move itself. **The numbers must be those of what the script can do.** With more, its way has leaps in it that nobody offers, and each costs it some seconds; with less, it goes round where it could leap. The Leshy's own script asks for more than a place to stand on: put to it on the stored land, 24 of 34 climbs planned without `level` and `whole` were refused, and none of the 26 planned with them. Over a gorge of 2 to 13 blocks it took 114 of 234 leaps without, and 257 of 258 with `level` and `carried`.

**It leaps only where walking is cut short,** and not over an edge that it could step off. Tried on 400 trips over the pack's land with the Leshy's numbers, such leaps made the ways 0.4 to 3 % quicker at a walk and no quicker at a jog or a sprint, and each search read a third more land. So this isn't built.

**Up a ledge higher than it climbs it begins some blocks before it.** From the foot of a wall no arc comes over its edge. So once the search stands there, it offers the leap from a place that it came by: the nearest at which the arc is over the ledge by the time it is there, or one block farther back. With the Leshy's numbers that is two to five blocks before a ledge of four or five. What it can climb it does not leap up. On the 343 trips of the long trial (`node tools/instinct.js way 40`, the Leshy's old numbers) no way is another than without this, and a look takes as long.

## An example: over a gap of four blocks

A creature one block wide leaps five blocks from the middle of the last block to the middle of the next, so `far` is at least 5. In the body file:

<!-- schema: none: one key of a body file -->
```json
"way": { "leap": { "far": 5, "ticks": 12 } }
```

In the tree, where `prey` is a fact of its own: the fact `crossing`, the way allowed in the state that goes there, a door, and a state **inside** that one which commits and crosses.

<!-- schema: none: parts of a tree file -->
```json
"facts": { "crossing": { "type": "crossing" }, "going": { "type": "going" } }

"hunt": {
  "while": { "pace": "run", "ways": ["walk", "leap"] },
  "do": [{ "type": "go_to", "to": "prey", "within": 2 }],
  "start": "hunt.run",
  "go": [{ "to": "hunt.leap", "when": "crossing == 'leap'" }]
},
"hunt.leap": { "says": "Leaps.", "commits": true, "do": [{ "type": "cross" }], "then": "hunt.run", "otherwise": "hunt.run" }
```

In a script under `minecraft/kubejs/server_scripts/`, who plays it. A motion set in `move` is how far the creature goes in that tick:

```js
var Instinct = Java.loadClass('dev.acemagex.instinct.api.InstinctApi')
Instinct.crosses('minecraft:fox', (mob, ask) => {
  if (!ask.allows('leap') || ask.clear() > 0.5) return // not yet at the edge: asked again
  var plan = [ask.x() - mob.getX(), ask.y() - mob.getY(), ask.z() - mob.getZ()].join(' ')
  ask.offer('leap', plan, ask.x(), ask.y(), ask.z())
}, (mob, leg) => {
  if (leg.over()) return // the last call, however it ended: clean up here
  var by = String(leg.plan()).split(' ').map(Number), ticks = 12, t = Number(leg.age())
  leg.stage('air')
  var arc = 4 * 1.5 * (ticks - 1 - 2 * t) / (ticks * ticks) // up 1.5 blocks and down again
  mob.setMotion(by[0] / ticks, by[1] / ticks + arc, by[2] / ticks)
  mob.fallDistance = 0
  if (t == ticks - 1) leg.done('feet')
})
```

It follows the leap of the rows' test creature (`Rows.flies`). It lays no box, draws nothing, and does not look whether something has put the creature off its plan, for which it would call `leg.fail(why)`. The Leshy's (`faetouched_leshy.js`, `leshyAsk` and `leshyCross`) does all of that, and climbs. A climb has the same parts, with `climb` for `leap`, `up` for `far`, and a movement that goes up before it goes in.

## From the way to the move

1. **It comes to where the move begins:** `run` blocks before the edge, straight from where it is once it is within 12 blocks of the edge, or of twice `run` if that is more, or back from the edge where it came along that. Where there is no room for it, at the edge itself; with `level` there is no such leap then.
2. **The script is asked as it comes,** from 16 blocks before the edge on (one with a longer `run` only where it stands for that), once the last stretch leads into the move within 30 degrees, every 5 ticks: `ask.x()`, `y()` and `z()` say where the move ends, `ask.clear()` how many blocks of its way are left to the edge, and `ask.allows(way)` is true for that one move only. So one that leaps out of its stride can. `ask.later(stand)` has it stand meanwhile or go on; if its next move is another by then, a new look begins. `ask.halt()` is not needed, since it stops where the move begins.
3. **There it stands and faces it,** and the script is asked on.
4. **A door takes the offer,** and `cross` plays it. The `go_to` waits and keeps its way: so it must stand in a state around the one that crosses, as it does in the tree of the Leshy, and not beside it.
5. **It goes on by the same way,** at its pace from the next tick on, from wherever the move left it: to the farthest corner that it can go straight to. Only if it sees none it looks anew.

## When nothing comes of it

- **Three looks in vain from where the move begins,** or six offers that no door takes: it looks for a way without that kind of move. One that is refused will hardly be offered five ticks later, and a door may have to rest first.
- **Broken off,** it looks anew from where it is. The second time in a row it looks for a way without. A move that is `done` and left it nearer to the edge than to where it ends counts as broken off.
- **Without** lasts 100 ticks, the next time 200 and then 400, until it has been there or made such a move. It lasts on until it or its goal is 3 blocks elsewhere, and on a way round until it is 16 blocks from there. No pause ends it. If no other way leads there, it goes as near as it can and says `no_way`.
- **Where nobody plays its kind's moves,** its body has none, whatever its file says.
- **A state that stops allowing a move** has it look for another way at once.

It keeps to its [area](area.md): its way has no leap over the edge, and an offer that lands outside is refused as for every creature. Only one that may leave, since somebody called it, leaps out on its way. One that is outside already leaps only back in.

## Tests

`SearchTest` has the ledges and gorges that a climb or a leap for level ground leaves alone and another takes, and the leaps up ledges of two to six blocks, straight and aslant. `JourneyTest` has the run-up, the wait, the landing elsewhere, the way without and how long that lasts, and the box that changes. On a server `way-moves` leads the test creature over a gap out of its stride and up a ledge, with one look for all of it; and `way-moves-not` has a long look for the leap that offers none, and then one leap broken off and one that leads nowhere: both times it comes round by the bridge.
