---
title: "Pollard: The Felled Log"
summary: "The log a tree felled by hand leaves: where it lies, how it is limbed, cut into lengths or chopped to pieces, what players see, what it costs, the files to replace."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/pollard/src/main/java/dev/acemagex/pollard/log/**
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Timber.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Cuts.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Cutting.java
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
- **Nothing else moves or hurts it:** no piston, explosion, fire or water.

## Worked Up

Sneak and right-click it with an axe: the same touch that begins a felling. It is a [Stint](../../stint/docs/index.md) target of the kind `pollard:log`, known by its UUID, so the work stays with it. One player holds the work; once they leave, anybody may go on with it.

| Step | Type | Does |
|---|---|---|
| `limb` | `pollard:limb` | Its limbs come off: hold the use button on one until it drops, and go on along the log in the same hold |
| `buck` | `pollard:buck` | Its stem is cut in two, at whole blocks, where the hold begins. One hold makes one cut |

- **A step with nothing to cut is done.** Once the butt is one block long the work is over. A length that was cut off is a log of its own, to be cut further.
- **Time:** 5 ticks for each pixel of the cut's thickness, 10 at least. A limb 10 pixels thick takes 50, a stem one block thick 80.
- **The limb that is cut** is the nearest to the first thing on the line of sight, the bright ring's. The one being cut stays it until another is a quarter of a block nearer.
- **A cut let be keeps its depth,** whoever made it. Let go in the last tick, it still hangs by one. A hold that outlives its server counts for nothing.
- **Wear:** each cut costs the tool half the radius it went through.
- **The wood** of a limb drops where it was cut, by the tool that cut it. What is too little for a stick counts with the next piece, so with one tool throughout a log gives as much cut up as in one piece, Fortune or not.
- **A guard** that refuses breaking there (Heddle's touch guards) refuses the work before it begins, and is asked again at each cut, since whoever took the work up from another was not asked yet. A hold that is refused begins nothing more: press again. A claim that hears only the game's break event is not asked: no block breaks.

Both steps take one setting, `tool`: an item, or a tag with `#`, that the cutting hand must hold. The kind takes `with` and `sneaking`, as [the tree's](tree-and-fall.md#the-target-kind-pollardtree) does, and tells the numbers `length` (blocks), `radius` (pixels, at the butt) and `limbs`. While it is not loaded the target is unknown. When it is gone the work on it is over.

## Chopped to Pieces

Struck with an axe, blow by blow, it comes apart and gives its wood: as much as chopping the tree gives. Blows add up, whoever strikes them. A full blow of an iron axe takes a log's worth of wood off it, so a small oak takes about 12. Each blow wears the axe by 1. In creative the first blow is the end of it, and it gives nothing. While somebody works on it, only they may.

## What Players See

- **The log** is drawn with the model Dynamic Trees makes for the falling tree, laid flat. It is made when the log is first seen and again when wood comes off, never each frame.
- **To whoever works on it:** a pale line round each place it may be cut, brighter where they point. Past 48 places the rest show none and are cut all the same.
- **To everybody near by:** each cut that is begun, as deep as it has got, and its sound.

## What It Costs

While nobody fells a tree: nothing each tick, and nothing for each tree. **For each log that lies loaded:**

- Once a second it looks whether something still bears it. Else its tick does nothing.
- It counts as five things, itself and four boxes along its stem, and the game goes through all such boxes in a level at every search for entities. **What many logs cost is not measured.**

**With Lithium**, Pollard turns off its option `mixin.chunk.entity_class_groups` (in `neoforge.mods.toml`). With it Lithium looks for what a mover bumps into in a list that holds no boxes of this kind, and everybody walks through a log. Without it that search is the game's own; the rest of Lithium's collision code stays. It also turns off `mixin.entity.collisions.unpushable_cramming`, which needs it. Lithium applies what a mod asks for after `lithium.properties`, so a player cannot turn either on again there. The cost is not measured.

## Placeholders

Every figure on this page, the sounds, and that an axe is what limbs and cuts. The sound is `pollard:chop` in `src/main/resources/assets/pollard/sounds.json`. Nothing here needs a model or a texture of its own.

**Not built:** moving a log or a length, floating in water, splitting a length, and reading the wood for what is in it.
