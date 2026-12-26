---
title: "Pollard: The Felled Log"
summary: "The log a tree felled by hand leaves: how good its wood is, limbing, cutting into lengths, splitting into staves, chopping to pieces, what it costs."
kind: spec
status: active
updated: 2026-12-25
covers:
  - suite/pollard/src/main/java/dev/acemagex/pollard/log/**
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Timber.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Cuts.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Cutting.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Soundness.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Split.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/tree/Graded.java
  - suite/pollard/src/main/resources/data/pollard/qualia/**
  - suite/pollard/src/main/java/dev/acemagex/pollard/client/CutView.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/client/CutSketch.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/client/LogRenderer.java
  - suite/pollard/src/main/resources/data/pollard/stint/target/log.json
  - suite/pollard/src/main/resources/data/pollard/stint/sequence/log.json
depends_on:
  - suite/pollard/docs/tree-and-fall.md
  - suite/stint/docs/data-formats-targets-and-sequences.md
relates_to:
  - knowledge/gameplay/professions/felling-by-the-lean.md
  - knowledge/gameplay/professions/grades-by-craft.md
  - suite/qualia/docs/index.md
---

# The Felled Log

A tree felled by hand leaves its stem on the ground, with the limbs that did not break. It lies there until somebody works it up or chops it to pieces. The outcome `pollard:fell` leaves one where a file says `"log": true`, as `fell.json` does. A tree chopped the ordinary way, or felled by command, drops its wood as before.

## Where It Lies

`log/Landing`: the falling tree carries its log, saved with it. When it is down, the log (entity `pollard:felled_log`) lies in its place.

- **Flat, always,** along the way the tree fell, resting on the lowest side of its stem. Limbs go through blocks; only the stem is solid.
- **Something in its way:** it lies on top of it, up to 2 blocks higher. If that is not enough it is drawn back towards the stump, a block at a time, by its own length at most. Leaves are not in its way; another log is.
- **The ground under it is loaded:** a falling tree moves only while the chunks are loaded for 32 blocks around it.
- **No room at all:** its wood drops, as when it is chopped without Fortune.
- **It bears** whatever walks or falls on it, and no block can be set inside it. When the ground under it goes, it sinks to the next ground within a second, and logs on top of it sink with it. Under the world it is gone.
- **Only hands move it:** [on the shoulder or by one end](carrying.md). No piston, explosion, fire or water moves or hurts it.

## Worked Up

Sneak and right-click it with an axe: the same touch that begins a felling. It is a [Stint](../../stint/docs/index.md) target of the kind `pollard:log`, known by its UUID, so the work stays with it. One player holds the work; once they leave, anybody may go on with it.

| Step | Type | Does |
|---|---|---|
| `limb` | `pollard:limb` | Its limbs come off: hold the use button on one until it drops, and go on along the log in the same hold |
| `buck` | `pollard:buck` | Its stem is cut in two, at whole blocks, where the hold begins. One hold makes one cut. With a wedge in the other hand the hold [splits it](#split-into-staves) |

- **A step with nothing to cut is done.** Once the butt is one block long the work is over. A length that was cut off is a log of its own, to be cut further.
- **Time:** 5 ticks for each pixel of the cut's thickness, 10 at least. A limb 10 pixels thick takes 50, a stem one block thick 80.
- **The limb that is cut** is the nearest to the first thing on the line of sight, the bright ring's. The one being cut stays it until another is a quarter of a block nearer.
- **A cut let be keeps its depth,** whoever made it. Let go in the last tick, it still hangs by one. A hold that outlives its server counts for nothing.
- **Wear:** each cut costs the tool half the radius it went through.
- **The wood** of a limb drops where it was cut, by the tool that cut it. What is too little for a stick counts with the next piece, so with one tool throughout a log gives as much cut up as in one piece, Fortune or not. Tools of different Fortune on one log can give a stick or two more or less than either alone, or a log or two where wood gives no sticks.
- **A guard** that refuses breaking there (Heddle's touch guards) refuses the work before it begins, and is asked again at each cut, since whoever took the work up from another was not asked yet. A hold that is refused begins nothing more: press again. A claim that hears only the game's break event is not asked: no block breaks.

Both steps take the setting `tool`: an item, or a tag with `#`, that the cutting hand must hold. `pollard:buck` also takes `split`. The kind takes `with` and `sneaking`, as [the tree's](tree-and-fall.md#the-target-kind-pollardtree) does, and tells the numbers `length` (blocks), `radius` (pixels, at the butt) and `limbs`. While it is not loaded the target is unknown. When it is gone the work on it is over.

## Split into Staves

With a felling wedge in the other hand, a hold anywhere on the trimmed stem splits all of it along its grain. The log is gone; the pieces and the wood that is left over drop. It takes as long as a cut through the butt, wears the axe as much, and keeps its depth when it is let be. The wedge stays whole. Put away in the middle of a hold, nothing is split.

What a piece is stands in the sequence `pollard:log`, in the step `buck`:

<!-- schema: none: one setting of a step, not a file -->
```json
"split": { "wedge": "pollard:felling_wedge", "into": "minecraft:stick", "count": 4, "length": 2, "radius": 4 }
```

| Key | Default | Means |
|---|---|---|
| `wedge` | required | What the other hand holds: an item, or a tag with `#` |
| `into`, `count` | required, 1 | The item one piece is, and how many of it. An item the game does not know refuses the whole sequence |
| `length` | 2 | A piece is so many blocks long, 2 at least |
| `radius` | 4 | The stem gives one piece for each so many pixels of its radius, by the thinnest place along that length |

- **A piece takes** as much wood as a stem of that radius holds in that length; with 2 and 4 that is half a log. A length 2 blocks long and 8 pixels in radius gives 2 pieces and one log. What is too short or too thin for a piece stays wood; a log without one piece in it is not split.
- **Never more wood than there was.** The pieces are paid for with what the log would have given, by the server's own setting of how much wood trees give (`treeHarvestMultiplier`) too: at a quarter, a log has a quarter of the wood to make pieces of. A piece whose `length` times its `radius` squared is no multiple of 8 is no whole number of sticks, and what is over is lost. A family that gives no sticks gives whole logs only, so a short length of it may give a piece less, or be refused, where the log it belongs to is another length's. Each split of such wood can lose less than one log.
- **The tool's Fortune** counts as in chopping: split and wood left over together come to just what the log gives chopped with that tool. What Fortune adds comes as wood beside the pieces.
- **Without `split`** the step only cuts. The four sticks are a placeholder worth the same wood. The pack's own file names the bow stave; it can land only with the mod that has that item.

## How Good the Wood Is

A tree let down as it should be leaves better wood, never more of it. `rules/Soundness` reads it from the work on the tree, once, when it falls:

| Grade | When |
|---|---|
| plain | Chopped, felled by a command, or the hinge sawn right through |
| `sound` | A notch, and a hinge that let the tree down |
| `clear` | The same, with a notch at least 0.9 [true](by-hand.md) to its lines (a placeholder) |

- **The feller is told** in the action bar, and the log's name says it.
- **The log keeps it** through every cut: `Timber` saves and sends it, and each length has that of its tree.
- **What comes off carries it.** For a sound or clear log Pollard posts Heddle's `MadeEvent` with the process `pollard:sound_wood` or `pollard:clear_wood`, and all that drops as its outputs. The same goes for the wood a tree drops at its foot where no log is left. Plain wood is never told of, so it stacks with any other.
- **Qualia writes it,** where it is installed: the quale `pollard:soundness` (levels `plain`, `sound`, `clear`) on the outputs in the item tag `#pollard:keeps_soundness`, by the two files in `data/pollard/qualia/carry/`. The tag holds `#minecraft:logs`. Without Qualia the log's name and the feller's message are all there is.

**For what is made of it,** a bow above all: put the stave into `#pollard:keeps_soundness` and read `pollard:soundness` from it. A stave with no such value is plain. A stave made in a recipe has none unless that mod carries it on. The finished bow should not keep the value, which has done its work by then.

## Chopped to Pieces

Struck with an axe, blow by blow, it comes apart and gives its wood: as much as chopping the tree gives. Blows add up, whoever strikes them. A full blow of an iron axe takes a log's worth of wood off it, so a small oak takes about 12. Each blow wears the axe by 1. **With Better Combat** one swing strikes several of the log's boxes, each with a blow of its own: 5 swings do what 9 blows do, for the same wear and the same wood. In creative the first blow is the end of it, and it gives nothing. While somebody works on it, only they may.

## What Players See

- **The log** is drawn with the model Dynamic Trees makes for the falling tree, laid flat. It is made when the log is first seen and again when wood comes off, never each frame.
- **To whoever works on it:** a pale line round each place it may be cut, brighter where they point. Past 48 places the rest show none and are cut all the same. With the wedge in the other hand, one line along the grain instead, up the end of the butt and along the top.
- **To everybody near by:** each cut that is begun, as deep as it has got, and its sound. A split runs from the butt to the top.

## What It Costs

While nobody fells a tree: nothing each tick, and nothing for each tree. **For each log that lies loaded:**

- Once a second it looks whether something still bears it. Else its tick does nothing.
- It counts as five things, itself and four boxes along its stem, and the game goes through all such boxes in a level at every search for entities. **36 logs lying about** cost 0.16 ms of a server tick and 0.7 ms of a frame (one pair of measurements in a small client).

**With Lithium**, Pollard turns off its option `mixin.chunk.entity_class_groups` (in `neoforge.mods.toml`). With it Lithium looks for what a mover bumps into in a list that holds no boxes of this kind, and everybody walks through a log. Without it that search is the game's own; the rest of Lithium's collision code stays. It also turns off `mixin.entity.collisions.unpushable_cramming`, which needs it. Lithium applies what a mod asks for after `lithium.properties`, so a player cannot turn either on again there. The cost is not measured.

## Placeholders

Every figure on this page, the sounds, what a stem is split into, and that an axe is what limbs, cuts and splits. The sound is `pollard:chop` in `src/main/resources/assets/pollard/sounds.json`. Nothing here needs a model or a texture of its own.

**Not built:** floating in water, driving the wedges of a split one by one, and reading the wood for what is in it.
