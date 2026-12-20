# Robust vein generation: a sketch for the author

B-156, part one. Nothing here is built. The choices are at the end.

Your words (2026-12-12): "We will solve ore vein generation to be more robust, so there is no possibility of interfering or
cut off veins." and "The smallest vein size possible should be, say, 8. We are solving worldgen interference anyways."

The rules a generated vein must meet: **at least 8 blocks, at most 64** (the most a stint can hold), **never touching
another vein** of either kind, and **never cut off**.

## What happens today

Measured on a headless server: 2,304 freshly generated chunks, veins counted the way a mark joins blocks (face to face),
leaving out the outer ring of chunks ([survey](vein-survey.js)). Two limits on what it shows:

- It ran **without** some of the pack's mods (the headless "test" set drops them), among them C2ME (which generates chunks in
  parallel), Structurify (which respaces structures), Structure Layout Optimizer, Lithium and zfastnoise.
- It ran twice on the **same world seed**, so the second run is no second sample: nearly all its sizes repeat the first.
  They are not identical, so the order chunks are generated in already changes some veins.

| | Tin | Deepslate tin |
|---|---|---|
| Veins found (second run) | 264 | 203 |
| Under 8 blocks | **85** | **60** |
| Over 64 | 0 | 0 |
| Middle size, all veins | 22 | 24 |
| Middle size, veins of 8 or more | 28 | 27 |
| Largest | 44 | 45 |

So about **3 in 10 veins are under 8 today**, many of them a single block. The rarity should give about 617 placements in the
counted area; 322 veins of 8 or more came out, about half.

A single-block tin vein (in stone) cannot be finished: its memory game needs two blocks showing, and it has one (worked
out from the code, not a test run). It cannot be mined either. In the survey 41 of 264 tin veins were one block. A
single-block deepslate vein can be finished, since spikes may now stand close. **This comes into the pack with the memory
step (B-156, part two).**

### What cuts a vein

Of the 145 veins under 8, 97 touch air or a fluid (79 air, 22 water; some both). The other 48 are walled in by solid blocks.

| Cause | Real? | Why |
|---|---|---|
| Caves, carvers, water | **yes, the main one** | they are there before the vein is placed, and a vein only takes the place of rock |
| Ground a vein cannot replace: gravel, dirt, packed ice, cobbled deepslate, other ores | **yes** | a vein takes only the rock listed as replaceable for ores |
| Something placed later, over the vein | **yes, possible** | a neighbouring chunk generated afterwards writes a few blocks into this one: amethyst geodes, lava lakes, dungeons, mods' features. The survey cannot say how often |
| The vanilla ore shape itself | yes, rarely | at size 20 in solid rock, under 1 placement in 1,000 comes out in two or more pieces (a model, [vein-split.js](vein-split.js)) |
| A chunk edge | no | a feature may write into the neighbouring chunks, and vanilla ore does |
| The world's floor | no | the floor is at y -64 and the deepslate vein is centred no lower than -48 |

**Veins touching or joining:** none over 64 turned up, but touching was **not measured**: two veins of different kinds that
touch, or two of one kind that join and stay under 64, are not reported by the survey. A reviewer's model in solid rock put
two veins joining into one over 64 at about 0.2 per 1,000 veins.

## What the floor of 8 changes

With the vanilla ore shape, size decides how small a vein can come out even in solid rock. Blocks placed, from
[vein-size.js](vein-size.js) (100,000 placements a size; the smallest moves by several blocks between runs, the largest by a few):

| Size | Smallest | Middle | Largest |
|---|---|---|---|
| 24 | 20 to 24 | 51 | about 70 (over 64 in 0.3%) |
| 20 (today) | 12 to 15 | 33 | 51 |
| 18 | about 10 | 26 | 40 |
| 16 | 6 to 8 | 20 | about 31 |

That counts blocks placed, not pieces. In pieces joined face to face ([vein-split.js](vein-split.js), 50,000 placements a size):

| Size | Pieces under 8, per 10,000 placements | Placements with no piece of 8 |
|---|---|---|
| 20 | 4 to 7 | none seen |
| 16 | about 40 | about 0.03% |
| 12 | about 550 | 3 to 4% |

So at size 20 the vanilla shape almost always respects the floor, but leaves a few stray pieces under 8 (4 to 7 in 10,000 veins).
"Never" needs shapes we control.

## The options

Two things hold for every option that places veins during generation (A, A2, B, D):

- **A later neighbour can still cut a vein.** Listing the vein blocks in the game's "features cannot replace" list (one data
  file) stops amethyst geodes. Whether lava lakes, dungeons and mods' features respect it is **not checked**.
- **Two chunks generating at once** (C2ME) might both find the same spot free. Whether that can happen is **not known**.

### A. The game's ore shape, only where there is room (data only)

Keep the game's ore feature, and add a placement condition: a vein is placed only where **every block of the box it could
reach, plus one all round, is rock it may replace** (720 blocks at size 20, written by a script). Run it in the last
generation step.

- **Guarantees:** no vein cut by caves, water or other ground; no vein placed against another; never over 64.
- **Cannot:** show a vein in a cave wall (every vein is sealed in rock, found only by digging); keep the floor of 8 every
  time (the few in 10,000 above).
- **Cost:** small: a few data files and a script. Room is rare ([probe](vein-room.js)), so each chunk must try many spots:

| Size | Spots with room, tin | deepslate | Tries a chunk for today's rarity |
|---|---|---|---|
| 20 | 0.37% | 0.28% | about 45 (rough: it rests on 23 and 17 hits) |
| 16 | 2.7% | 1.9% | about 6 |
| 12 | 6.2% | 5.0% | about 3 |

  A try stops at the first wrong block, so most are cheap. The time it adds to world generation is **not measured**.

### A2. Set vein shapes, only where there is room (data only)

The same condition, but instead of the game's ore shape, place one of a set of **saved shapes** we make (each a counted
number of blocks, 8 to 64, in one piece). Lithostitched, which the pack has, can place a saved shape as a feature.

- **Guarantees:** what A does, **and** the floor of 8 and one piece, by construction.
- **Cannot:** show a vein in a cave wall; make veins that never repeat (there are as many shapes as we make, turned four ways).
- **Cost:** a script that makes the shapes, plus the data. Lithostitched's feature is read from its jar but **not yet tried**.

### B. A vein feature of our own, in Java (recommended if veins should show in caves)

A new mod feature, set up by pack data: it grows exactly N blocks (within 8 to 64), face to face, into replaceable rock
only, **around** a cave rather than into it, with a gap to any other vein. If it cannot reach N it places nothing and tries
another spot.

- **Guarantees:** as placed, the count is in range and in one piece, touching no vein; it may show in a cave wall, or be
  sealed in, as you choose.
- **Cannot:** repair chunks already generated; protect a vein from what is written after it (the two points above).
- **Cost:** a piece of mod work about as big as one of the suite's build steps, with its own tests, and a new vein shape to
  like or dislike.
- **Where it lives:**

| Mod | For | Against |
|---|---|---|
| **Heddle** (recommended) | the library that already decides what counts as one blob, so the generator and the mark share one rule | world generation is new ground for it |
| Stint | stints are what need it | Stint is about working a target, and may hold nothing specific to this pack |
| Faetouched Fixes | may name pack content | it is for compatibility patches ([decision 0017](../../knowledge/decisions/0017-faetouched-fixes.md)) |
| A new pack mod | a clean home for pack world generation | one more mod to build and ship, for one feature |

  In Heddle or Stint the feature must be general: the blocks, sizes and rarity come from the pack's data files.

### C. A check after generation

Generate as today; when a new chunk loads, find its veins and turn those outside 8 to 64 back into rock.

- **Guarantees:** no small or oversized vein is left, **including in chunks already generated** if run on those too.
- **Cannot:** make a cut vein whole (about half the intended veins would still be lost); **do anything about veins
  touching**; act before a player might see it unless neighbouring chunks are loaded.
- **Cost:** a look at every new chunk for good (cheap where there is no vein), plus handling veins that cross a chunk edge.

### D. Set shapes as structures (not recommended)

The shapes of A2 placed as tiny structures, with the game's structure spacing keeping them apart. They overwrite whatever is
there when they are placed, so caves and ground do not cut them, but they also cut into caves and other structures, and Structurify and Structure Generation
Improver change how structures are spaced and reshape the ground round them.

## Recommendation

It turns on one question: **should a vein ever show in a cave wall?**

- **Yes: B, in Heddle.**
- **No, buried is fine: A2.** It meets the floor, the cap and one piece without any Java, at the price of a fixed set of shapes.

Neither can promise "never cut" until the later-neighbour point above is checked and closed.

## How it would be tested

The survey becomes the test: generate 2,304 chunks **with all the pack's mods**, on more than one seed, and require, for
both kinds, **no vein under 8 and none over 64**, with the count by size written out. **Control:** the same test on today's
features must fail, and by today's survey it would (about 3 in 10 under 8). The survey as it stands only counts; the pass
and fail lines are still to be written.

For touching: list any two veins with no empty block between them, including corner to corner and across the two kinds. In B
the feature also counts what it placed, so the number of veins found must equal the number placed, which catches a join that
stays under 64. For A and A2 there is no such count.

The test cannot show how long generation takes in play, or anything a player sees.

## Choices for you

1. **May a vein show in a cave wall or under water,** as long as it has its full count? (A and A2 cannot; B either way.)
2. **Which route:** B in Heddle, A2, A, or C.
3. **The size range.** The rules allow 8 to 64; today's middle vein of 8 or more is 27 or 28. B and A2 can use any range, say
   16 to 48.
4. **How common.** Today about half the intended veins come out whole. Should the fix keep the intended rarity (about
   twice as many usable veins as now), or today's number of usable ones?

Whichever you pick, veins already generated in an existing world stay as they are unless C is also run over them.
