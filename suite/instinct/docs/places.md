---
title: "Instinct: Where a Guardian Appears"
summary: "How a place for a guardian is chosen as new land is made: what its file asks, how the land is judged by walking it, the commands and the cost."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/core/Haunt.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Places.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Judging.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Judge.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Flood.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/PlaceTrial.java
depends_on:
  - suite/instinct/docs/guardians.md
  - suite/instinct/docs/way-finding.md
relates_to:
  - knowledge/world/creatures/guardians.md
---

# Where a Guardian Appears

A [guardian file](data-formats.md#a-guardian) says which kind of creature guards land, and what that land must be like. **With `appears` false nothing appears by itself:** the file is used by commands alone. The pack's one file, for the Leshy, is so until the author switches it on.

| Command, for operators | |
|---|---|
| `/instinct guard judge <file>` | whether a guardian of that file would do right here: what was found, and everything that is against it. Changes nothing |
| `/instinct guard place <file>` | the same, and puts one here if nothing is against it |
| `/instinct guard list` | also says how many places wait, and how many were judged |

`<file>` is its name without the folder and the end: `faetouched:leshy`. Both work while `appears` is false, with all of the area loaded, and answer after some seconds.

## How a place is chosen

1. **Each square of the land has a few places thought of beforehand,** drawn from the world's seed. All lie so far inside that no area touches one of the next square.
2. **As the land of such a place is made for the first time,** it waits. Land that was there before the file was switched on never gets a guardian.
3. **Once all of its area is loaded and nobody is in it or within 16 blocks,** it is judged. No land is loaded for it, and until then it waits, over a restart too, and while a mistake keeps its file from being read.
4. **The first good one of a square gets the guardian.** The others are forgotten, and the square never gets another, whatever becomes of the first.

It gets [the record](guardians.md#the-record) alone, and that puts the creature there as soon as its land runs.

## How it is judged

The cheap questions come first, and the first that is answered with no ends it. A command asks them all.

| Question | Read from |
|---|---|
| Is it the right world, far enough from where the world begins, and clear of every other guardian's land? | |
| Was anybody near for longer than `lived_in`? | the time that the game keeps for each chunk |
| Does a structure of `not_with` reach into it? | the structures that each chunk names |
| Is enough of it in its biomes? | the biome over the bare land, four times in a chunk |
| Can it stand there? | the nearest place within 8 blocks, which becomes its home |
| Does a ward keep it away from that home? Only for one that [heeds wards](#wards) | whoever knows of wards |
| Can it move in it? | the two walks below |

**Two walks are done on a map of the land, by the same steps that [way-finding](way-finding.md) takes in play.** They come wherever a creature that looks for a way would, and now and then to a place more: a creature leaps only towards where it is going, and these to every side.

- **The guardian's,** from its home, as low as its boxes let it be, by all its [moves](way-finding-moves.md), and never out of its area. A place counts if it leads back home too. `ground` is the least share of the land that must.
- **A player's,** from the home and from the whole rim, at whatever height the land has there (so the top of a rock on the rim counts as a place they come to): who runs, jumps, leaps four blocks, swims, sneaks and falls 22 blocks deep.
    - **`perches`:** blocks on which they stand above the ground and dry, and to which the guardian finds no place within `reach`, beside them in height: from there they hurt it, and it can do nothing.
    - **`treetops`:** the same, on what grows there (the tag [`instinct:not_land`](area.md)).
    - **`holes`:** the same, but all of its ground within 8 blocks lies over their heads. In a crevice that is too narrow for it they only hide.
    - **`pits`:** blocks from which no way leads out of the area.

What it does not ask:

- whether there is room to run, or a wall to throw at;
- treetops that nobody steps onto from the ground, and what players could build before a guardian comes;
- caves: from in there nobody sees far, so they are not counted as out of reach. Pits in them are;
- whether deep water keeps the guardian from a swimmer.

A creature that lives beneath the surface (`free` in its area) has no such file yet: it is refused as it loads. So is one whose area reaches more than 232 blocks to every side, the largest there is a map for.

## Wards

Since 0.35.0 a guardian file may say `"wards": true`: then a ward keeps its creature from being put down within the ward's reach. **Without that line, or with `false`, wards mean nothing to it,** and nobody is asked.

Instinct has no wards itself. A pack's script or another mod says where they are:

```js
Java.loadClass('dev.acemagex.instinct.api.InstinctApi').keepsAway((level, type, pos) => {
  return false // true: creatures of this type, such as 'examplemod:warden', are kept away from there
})
```

- **Asked once for each place,** when its home there is known, and about that very place. Never each tick.
- **One answers at a time:** whoever comes later takes the place of the one before, and `null` takes the answer away. Without anybody, nothing is kept away.
- **A place refused for a ward is forgotten like any other,** also if the ward is gone later.
- **A ward changes nothing for a creature that is there already.** It may walk into its reach, too.
- **The commands `judge` and `place` ask as well,** and name the ward among what is against the land. `/instinct guard set` doesn't.

## Cost

While no file says `appears`, one look at an empty list in each tick, and one for each chunk that is made. Judging stops after half a millisecond of a tick and goes on in the next: it looks at the clock after each chunk that it asks and every ten places that it walks. Only one place is under way in each world. One step can't be cut: to make a creature to measure by, 10 ms for the first of its kind. So one of each kind is kept for all places, outside the world. In the whole pack a place that is walked to its end takes 159 ms of the server's time, spread over some 330 ticks. The first one after a start has one tick of 12 to 14 ms, while Java loads the code for it.

## Tests

On a server: `guard-judge` (flat land, a pit, a village, and the command that puts one there) and `guard-places` (switched off none, switched on one in a square and no second) and `guard-ward` (who heeds wards is asked about once, at its home; who doesn't, never). Without the game: `JudgeTest` (drawn lands, each with one thing that is wrong; and that it comes wherever a search in play finds a way) and `HauntTest` (the file, and the places thought of).

**In a real world:** `testing/places.json`, on a server with the whole pack and `--jvm-prop instinct.test=true`. It has the land of 40 places in the Leshy's biomes made, and logs what is against each, the longest step of it, and how many of the long ticks had a collection of garbage in them (`[instinct-places]`). `testing/squares.json` says how rare a guardian is: it takes every place of 16 squares, each until one is good.

**Open:** the same code, run outside the game over the saved land of such a run, counted far more blocks out of reach than the game had in 4 of 13 places, and in one of them found no way about at all; in the others both agree to within a few blocks. Why is not known. Only what the game counts decides.
