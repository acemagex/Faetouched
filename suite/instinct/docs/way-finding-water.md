---
title: "Instinct: Water"
summary: "How a creature with a way of its own goes through water: it keeps out, goes along the bottom, or swims, with the numbers, the breath, the cost and the gaps."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Depths.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Afloat.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/SwimRows.java
depends_on:
  - suite/instinct/docs/way-finding.md
  - suite/instinct/docs/way-finding-walk.md
relates_to:
  - suite/instinct/docs/data-formats.md
  - suite/instinct/docs/not-built.md
---

# Water

A creature that goes by [its own way-finding](way-finding-walk.md) does one of three things with water deeper than it wades. Its [body file](data-formats.md#the-body) says which:

| In its `way` | What it does | Who |
|---|---|---|
| nothing | [keeps out](#keeping-out), and comes out on foot if something pushed it in | the [Leshy](../../../knowledge/world/creatures/leshy-design.md#its-own-way-built) |
| `dives` | goes [along the bottom](#along-the-bottom) | the [hounds](../../../knowledge/world/creatures/hunting-together.md#the-hound) |
| `swim` | [swims](#swimming), at the surface and under water | no creature of the pack; a test creature of the rows |

## Swimming

Since 0.41.0. `"way": { "swim": {} }` is enough. Not beside `dives`, `wade` or `fly`. **Every number is a placeholder** until a creature is tuned by it.

| In `swim` | What | Left out |
|---|---|---|
| `draft` | blocks of it that lie in the water as it floats; shallower water it wades | 0.7 of its highest box |
| `share` | how fast it swims, as a share of its pace, 1 at the most | 0.55 |
| `up`, `down` | blocks a tick that it rises and sinks in water | 0.1 each |
| `under` | ticks it goes under water at a stretch at the most; 0 for one that never does | half of what its air lasts; no end for one that breathes water |
| `out` | blocks that a bank may rise over the water for it to come out there | what it strides or jumps up, whichever is more |

One that breathes air never lies deeper than up to its eyes, whatever `draft` says, and none deeper than its lowest box is high.

### How it goes

- **The surface is ground to it,** as far under the top of the water as its `draft`. It goes there as it walks on land, by the same rules, and keeps its head out.
- **It dives for two things:** a goal that lies under water, and something that cuts the surface short while the water goes on beneath, no more than three blocks down (rock, ice, a low bridge). Under water it goes straight to where it can, up and down too.
- **It goes round where that is sooner.** Swimming takes as long as it takes, so a pond with a short way round it stays dry.
- **It comes out at a bank** no higher than `out` over the water. Where every bank is higher it finds no way.
- **Pushed in, or fallen in, it comes up** and swims from there. Where nobody calls it, it floats in its place. However deep it falls or dives in water, that is no fall to `fell` and `airborne`.
- **Water that falls carries nobody.** It goes through a waterfall on foot, stands in one on the ground, and floats at the foot of it. Where one falls into a pool, it swims through it at the surface of the pool: water that hangs in the air above its reach is no surface to it. To everybody who does not swim it is water like any other.
- **The game's own way-finding,** which `wander` and `stroll` go by, knows that it swims: it has it go over the water, and up a bank.
- **No leap and no climb begins in the water.**

### Its breath

- **No stretch of its way under water takes longer than `under`.** Where it can come up between two dives, each has its own.
- **Before it dives it stays at the surface until its lungs are full.**
- **When its air runs low it comes up,** whatever its way says: at a third of what it holds, or once it has been down as long as `under`, whichever is later, and with 20 ticks left at the latest. It fills its lungs and goes on.
- **Under a roof it can't,** so it minds its air sooner: once it has been down as long as `under`. If its way has it up in time it goes on by that. If not, as with somebody who stands in a flooded cave, it turns back to the nearest place where it has its head out, and a pocket of air will do. It does so too while nothing has it go. With more than half its air for `under`, a cave can be too deep for the way back.
- **A look from under water** counts on the air that is left, not on a full breath.

### What the search counts

- **Water that runs, and bubbles, count double,** whichever way they run. A current pushes it off its way no more than any other creature, and up to 0.02 blocks a tick it makes up for.
- **A tick under water counts double** for one that must breathe, so it stays up where it can.
- **A block with water in it** (a slab, a fence, leaves) is water with that thing in it.
- **A place under water is a whole block high,** and so is another place for each second dive: one that came up for air may pass where the dive before had no breath left.
- **What one that swims finds out** is told to others that swim by the same numbers and, if they hold their breath, as fast; and to no one else. A search that goes under water for its goal tells nobody.

### What it costs

**Nothing for anybody else.** A body without `swim` looks at the same places in the same order as before there was any swimming, and finds the same ways: five bodies over 60 lands of each of 12 kinds, with pools, a shore and a river under a bridge among them. Its searches take as long as before too: timed side by side they differ by 0.9 %, and so does the old code from itself.

**For one that swims** each place costs as much as on land, and there are more of them: it may go across every lake, and under what lies on it. A humanoid that cannot swim and the same one with `"swim": {}`, 100 drawn lands each (2027-01-01, with other work beside it):

| Land | Body | Way found | Places looked at | ms a search | 95 of 100 under |
|---|---|---|---|---|---|
| without water, all kinds | both | the same | the same | the same | the same |
| lakes among hills | cannot swim | 60 of 100 | 1,356 | 1.0 | 5.7 ms |
| lakes among hills | swims | 78 of 100 | 4,187 | 3.4 | 16.2 ms |
| to the bed of a lake | swims | 49 of 49 | 1,648 | 1.4 | 4.9 ms |
| the pack's own land | cannot swim | 20 of 23 | 1,424 | 0.8 | 6.2 ms |
| the pack's own land | swims | 21 of 23 | 1,800 | 1.2 | 12.5 ms |

- **No tick waits for that:** a search does a little at a time in [the one sum for all](way-finding-cost.md#one-sum-for-all), 0.3 ms at the most in one call.
- **The long ones are searches in vain,** as on land: they look through all the water that it can reach.
- `node tools/instinct.js way` has these lands. It runs the jar that was built last, so build first.

## Along the bottom

Needs Instinct 0.27.0: an older one refuses the key `dives`. Sheer banks need 0.27.1.

A creature that breathes water may go through it as the pack's hounds do: it sinks, and walks on the bottom. `dives` in its `way` says so, and how dear that is: with `4` a tick there counts four in shallow water, so it goes round a pond where the way round is not much longer, and through where it is. Its way may end down there, at whoever stands or swims in the water: under them, where they swim.

- **Down a sheer bank** it goes however deep the water is, up to 64 blocks: only the air above the water counts as a fall, up to its `drop`.
- **It comes out** at a bank that it can step up, climb, or jump up, and rises to any that is no higher than the water, though it does not jump on land. Where every bank is higher, it stays in there: on its way in it does not ask whether one leads out. To a goal outside it then goes as near as it can, and says `no_way`.
- **Nobody looks to its air,** so only a creature that can stay under should have it.
- **What one that dives finds out** is told to others that dive, and to no one else.

## Keeping out

Without `dives` or `swim` a creature wades as deep as `wade` says and goes round deeper water. No way of its ends there: where none leads to its goal it goes to the nearest dry land, and from there as near as it can.

**Pushed into deeper water it comes out on foot.** It sinks slowly, as every creature with a mind does, and goes as if it stood on the bottom already, up to 64 blocks under it. A tick there counts ten, so it mostly takes the nearest shore, and then goes round. It gets no air, and goes through no more of it than half a breath lasts, but to the nearest shore. It needs a bank that it can step up, climb, or jump up: one that jumps rises there and comes up any bank no higher than the water. Off a shoal it does the same, also where it waded there by itself; with no dry land to come to it stays there, and one in deep water goes to the nearest shoal. Beside its goal it stays, however deep it stands.

## What it cannot do yet

- **It does not know which way a current runs,** only that the water does.
- **It is never faster in water than on land.**
- **It has no pictures of its own for swimming:** it plays what its state plays, and no attack asks whether it floats.
- **A lily pad is a solid thing to it,** and in its way.
- **Wandering:** `wander` and `stroll` still go by the game's way-finding, and so never under water.
- **With `"under": 0`** it finds no way out from under a roof that something pushed it beneath.
- **Nothing for a hunt in the water** but the way there: [what such a creature needs first](not-built.md#a-creature-that-hunts-in-water). Nor does it swim in shoals, or ride a boat.

## Tests

`SwimTest` moves three swimming bodies over drawn water: lakes with every kind of bank, roofs with and without a hole to breathe at, or with air caught under them, a cave, posts, rivers, waterfalls, and forty lakes among hills. `JourneyTest` has the other two. On a server the swimming rows have a file of their own, `testing/water.json` (`node tools/suite-rows.js instinct --list water.json`, about 2 minutes): `way-swims` (over a pool and out; put on the bed, it comes up, floats and gets out, by the game's way-finding too), `way-dips` (under rock with full lungs, down to somebody on the bed, and up again), `way-air` (up when its air runs low, and down again once it has all of it), `way-roofed` (back out of a flooded tunnel before its air is gone), `way-falls` (in a waterfall and through it on the ground, and at the surface where it falls into a pool). Two more are in `rows.json`: `way-water` (a long way round a deep pool, and out of it, with no way before) and `way-dives` (along the bottom to one who stands there, under one who swims, and out after them; then down and up a sheer wall).
