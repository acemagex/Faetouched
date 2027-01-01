---
title: "Hand and Hearth Process Sites: Handles, Water and What Grows"
summary: "The process site: places of any shape, handles worked by holding the use key, work that begins by itself, water, anchors set by the world, and how to add one."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/site/**
depends_on:
  - suite/handandhearth/docs/core.md
  - suite/handandhearth/docs/data-formats.md
  - suite/handandhearth/docs/surface.md
---

# Hand and Hearth's Process Sites

A process site is a [surface](surface.md) of any shape: a spinning wheel, a grindstone, a trough, a circle drawn on the ground, a clam on the sea floor. Its places are where the block's look has them, not in rows. Everything a surface does, a site does too: laying, lifting, words, pools, machines, sending and claims. This page is what a site has besides.

## Handles

A handle is a part that a hand works: a wheel, a crank, a bellows, a pestle. Holding the use key on it turns it again and again, and each turn fills a pool of the station. The [station file](data-formats.md) says which pool, by how much, how long a turn takes and what tool it needs, if any.

What the pool does then is for the process files, with nothing new in [the core](core.md):

| Kind of work | Pool | Dose |
|---|---|---|
| It goes on while the wheel spins, and a little after | `drains` | gains `when` the pool is `any` |
| It takes so many strokes | keeps what it has | `eats` the pool |

- A turn counts once its time is full, never at the press, so tapping is no faster than holding.
- A turn goes in as far as the pool has room. A full pool takes no more, and holding on tops it up.
- A tool wears by one for each turn that filled anything.
- Whoever looks at a handle, once they have clicked the site or looked closer at it, reads its name, how full its pool is, and whether it wants a tool.
- While the pool of any handle holds something the block's state `working` is true, so its model can turn. It stops within a second of the pool running dry; one that was copied while it turned, within five.

Every turn that fills anything, a hand's or a machine's, goes through one method on the server, `SlotsBlock.turn`, with the player, the station and the handle's name. Nothing is posted there yet; keep it the only way in, so that something can listen.

Every turn asks Heddle's `mayTouch` (`INTERACT`). A machine that clicks as a player does (a deployer) gives one turn a click, on the first handle by name that takes what it holds and has room. Where every one of those is full the click does nothing. Where the [station file](data-formats.md) says `"machines": false` its click turns nothing: with something that fills a pool it does nothing at all, and else it is as on any other block. A real player's click on the block turns nothing.

## What Grows

A process without `takes` begins by itself in every empty place of a surface or a site: a pearl, a crust of salt. Nothing lies there, so nothing is drawn unless its stage has a `look`, and what is read there is the stage alone. It cannot be lifted before it is done, unless the file says otherwise. Once it is taken the next begins, at the first stage or where `then` says.

If a `/reload` leaves no file for what grows, or its process now takes a thing, its place is free again, and another process begins there. When the block is taken away, what is done falls and what was still growing is gone. A comparator counts what is done, not what grows. A stack and a vessel grow nothing; a file that asks for it is refused.

## Water

A site may stand in water, and its readings are taken in its own place, not above it. Water that comes or goes counts from that tick on. Whether it is wet is a reading like any other:

<!-- schema: none: one reading of a station file, not a whole file -->
```json
"wet": { "is": { "type": "if", "then": 1,
  "condition": { "type": "predicate", "predicate": {
    "condition": "minecraft:location_check", "predicate": { "fluid": { "fluids": "#minecraft:water" } } } } } }
```

## Set by the World

A site may be an anchor that the world itself sets: a structure or a feature places its block like any other. It has no item then, and its strength and loot table are its own. It begins when its chunk is first loaded with somebody near, not when the world was made.

A station saved in a structure is in every copy as it stood then, with what lay in it, what was wound up and what had grown: empty it before you save, if the copies should begin anew. The time since it was saved is not counted. The same goes for any station that is moved with all it holds.

## Adding a Site

1. Register a `SiteBlock` with its `Layout`: the body, the places, the handles by name, and where the arrow is that sends on. All of it is measured from the middle of the block's floor, as somebody sees it who stands before it: to the right, up, and ahead towards them. Parts may be up to 3 blocks away, so a circle reaches past its block. A site has up to 40 places and 8 handles, 47 together.
2. Give it a [station file](data-formats.md) of the same ID that says what each handle does, and process files that name it in `at`.
3. Give it a blockstate file for `facing` and `working`, a model with its front to the north, and, unless the world sets it, an item and a loot table.

A file that names a handle its block does not have is refused. A handle no file names does nothing, and the log says so.

## Trying One

`/handandhearth trial site` sets a wheel before you with wool on it, and a clam in water beside it whose crystals are nearly grown. Hold the use key on the crank to spin. `trial_wheel`, `trial_clam` and their files are placeholders: their looks, things and times are not the pack's.
