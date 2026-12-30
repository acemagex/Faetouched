---
title: "Hand and Hearth Vessels: Things and a Fluid Worked Together"
summary: "The vessel: what makes a batch, what a click, a bucket and the lid do, what half-worked pieces remember, machines, sending on, colours, and how to add one."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/vessel/**
depends_on:
  - suite/handandhearth/docs/core.md
  - suite/handandhearth/docs/data-formats.md
  - suite/handandhearth/docs/surface.md
---

# Hand and Hearth's Vessels

A vessel is a tub, a pot, a vat or a cask. Up to eight stacks of things and one fluid lie in it together and are worked as one: they share one slot of [the core](core.md), its stage and its doses. Nothing opens. Its mouth, its lid and its arrow are parts of [Helve](../../helve/docs/index.md)'s.

## A Batch

A process for a vessel `takes` a batch: so much of each thing and of a fluid, once over, and how many times over at `most` ([data formats](data-formats.md)). Work begins by itself as soon as all that is in the vessel is just that, one or more times over. With one potato too many, or too little water, nothing goes on.

Where more than one process takes what is there, the one that names more of it by itself and not by a tag goes first, then the one that takes more of it, then the first by ID.

**A bath.** Where a file says `"once": true` of its fluid, that amount does for all the things in it, however many times over they are there.

**Adding to work that goes on.** While the work is young (its first stage, and too little done in it), more may be added. If all of it is a batch again, what was done to the rest is spread over what is new: four potatoes with 50 of a dose and four raw ones are eight with 25. What is there says which process it is, never which of it went in first: if that is now the batch of another one, the young work gives way and that one begins. So a large batch can be put in piece by piece, though a smaller one begins on the way. Once the work is well on, only pieces that stand just like it still go in, each dose of them, and into a fluid that is worked alone nothing does.

**A gas it gives off** ([doses](data-formats.md)) leaves it above, unless its lid is on or a whole block lies on it.

**What was made rests.** Nothing begins on what a vessel has made until something is added to it or it has been empty.

## By Hand

The use key with the main hand, at the mouth or on the block:

- **With something that fills a pool with room for it:** one goes in. This goes before everything else.
- **With something a batch here has a use for:** one of it goes in. A wrong mix can be made this way, and only never begins.
- **With a bucket or any other fluid container:** one that holds something is poured in, a bucket only whole, and an empty one draws off. What is at work cannot be drawn off.
- **With an empty hand:** the last stack comes out. What is finished is made first. What is half worked comes out if its stage lets it, and remembers what was done to it; a tooltip says so. It goes on from there once it is back in a batch, in any vessel of that process. Sneaking makes no difference, so the pack's gesture works here too.

Whoever hears of a making (`run`, `MadeEvent`) may make more things of it than eight stacks: the rest goes to whoever takes from it, or falls beside it. Of a fluid there is never more than the vessel holds. If they leave nothing, the vessel is empty.

## The Lid

A vessel may have a lid, which leans on its back while it is open. A click turns it. While it is on, nothing goes in or out, by hand or by machine, but what fills a pool.

The quantity `handandhearth:lid` is 1 at a vessel whose lid is on, and 0 anywhere else. A station takes it as a reading, and a process asks for it in a `when`: what ferments wants it on, and what boils down wants it off. It counts from the tick in which the lid is turned. A vessel's readings are taken at the vessel itself.

## What Is Read There

As at a [surface](surface.md): what is in it (three names at most, the fluid's last), how the stage stands, and what changes next. A thing in the hand that would go in is shown in the mouth.

How high the contents stand is in the block state (`fill`, 0 to 4), by the fluid or by the stacks, whichever is more. A comparator reads the same more finely, 1 to 15.

They are drawn in the stage's `colour`, or the station's, or the fluid's own. A process whose stages differ in colour alone can be read from across the room.

## Machines

On every side, NeoForge's item handler (eight places, and after those one for each pool that something fills) and its fluid handler.

- **In:** only as much as some batch takes together with all that is there. So a pipe never makes a wrong mix, but the first thing it brings decides which batches are left.
- **Out:** only what was made.
- **Neither** where the [station file](data-formats.md) says `"machines": false`.

## Sending On

The arrow lies on the front rim once something finished may be sent; a fluid goes by bucket or pipe. What is sent to a vessel goes in as a machine would put it, and what is too much is the player's. A shut vessel and a full one say so.

## Who May

Every insert, taking, pouring, drawing off and sending asks Heddle's `mayTouch` first, and turning the lid does (`INTERACT`). The one door is `HostEntity.mayTouch`.

## Taken Away

What is finished falls as what it became, and the rest as it stands, or as what its stage says is left of it (`falls`). The fluid and what was in the pools are gone.

## Adding a Vessel

1. Register a `VesselBlock` with its `Body`: how high it is, how far its sides are from the block's, how much fluid it holds (thousandths of a bucket) and whether it has a lid.
2. Give it a [station file](data-formats.md) of the same ID, and process files that name it in `at` and take a batch.
3. Give it a blockstate file for `facing`, `lid` and `fill`, an item and a loot table. The face of the contents has `tintindex` 0 and a grey texture; with the front to the north, an open lid leans on the south side.

## Trying One

`/handandhearth trial vessel` sets a shut pot before you whose potatoes are done in about ten seconds, and an empty one beside it. It hands you potatoes, carrots, ice, coal and buckets. A potato and a quarter bucket of water simmer, twice as fast under the lid; with two carrots each they stew; ice melts to a bucket of water. All of it wants coal.

`trial_vessel` and its files are placeholders: its looks, things and times are not the pack's.
