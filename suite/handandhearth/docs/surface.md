---
title: "Hand and Hearth Surfaces: Places Worked One by One"
summary: "The slotted surface: a block with places on its top, what a click on each does, what is read there, how pools are filled, sending on, and how to add one."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/surface/**
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/host/**
depends_on:
  - suite/handandhearth/docs/core.md
  - suite/handandhearth/docs/data-formats.md
  - suite/helve/docs/index.md
---

# Hand and Hearth's Surfaces

A surface is a block with places on its flat top, one thing to each: a table, a frame, a bed. Every place is a slot of [the core](core.md) with timers of its own, and all of them share the station's pools. Nothing opens. Each place is a part of [Helve](../../helve/docs/index.md)'s: the crosshair meets it by itself, and what lies there is drawn there.

The places stand in rows. The first is at the front on the left, for somebody who stands before the block. A block that is turned takes its places and what lies on them along.

## By Hand

The use key with the main hand, on a place:

- **With something that fills a pool with room for it:** one goes in. This goes before everything else.
- **With something the station takes, on a free place:** one of it is laid there.
- **With an empty hand** (or the station's tool, where it has one): what lies there comes off, as its stage and doses say. Pieces, finished things and refusals are the [stack's](stack.md), and so is the gesture: sneaking with an empty hand takes a half-worked piece off whatever the tool.

A click on the block beside its places fills a pool and does nothing else. What fills a pool of the station is never placed against it, full or not.

Each press of the key is one act: a held key lays or lifts once.

## What Is Read There

Whoever has clicked the station, or looks closer at it (M), reads up to three lines at the place they look at ([when a station speaks](../../heddle/docs/station-words.md)): what lies there (what it became, if it is finished), its stage and how that stands, and what changes next and about when, or which pool it waits for where something fills that one ("Waits for Leaves"). The time is worked out by the core as if everything around the station stayed as it is, and told roughly: in tens of seconds, minutes or hours by the `game` clock, and by the time of day on the `day` clock, where a night's sleep takes no time.

With something in the hand that would fit a free place, that place shows it.

A stage's `look` in the process file is drawn in place of the thing. Without one it is what a hand would get.

These words and looks are at most a second old. A click looks anew first, and one on something that has changed since it was seen is refused by Helve, so nobody takes what they did not see.

## Pools

A station file says what fills each pool ([data formats](data-formats.md)). One goes in only where all of it fits, and what it `leaves` goes to the player. A half-worked piece fills nothing.

## Machines

NeoForge's item handler on every side: a slot for each place, and after those one for each pool that something fills, in the order of the pools' names.

- **In:** one thing to a free place; to a pool as many as there is room for. A thing that `leaves` something is for hands alone, since a hopper would lose the empty bucket.
- **Out:** only what is finished, from any place, and nothing in a stage that says `"machines": false`.
- **Out by itself:** what is done in a stage that `drops` falls beneath the block, for a belt or a hand.
- **Neither** where the [station file](data-formats.md) says `"machines": false`.

Everything else a machine meets is as at a [stack](stack.md). A process that takes nothing begins by itself in every free place ([what grows](site.md)).

## Sending On

Where something finished lies, a small arrow lies on the front rim. A click on it sends the first finished thing to a free place of a station nearby that takes it. More than one of a thing goes to as many free places as there are, and what finds none is the player's. Helve finds the station and asks at both ends; a full one says so. A stack has the same arrow, in a corner of its top. A station that takes a tool sends nothing.

## Who May

Every insert, lift, filling and sending asks Heddle's `mayTouch` first, as at a stack. The one door is `HostEntity.mayTouch`.

## Taken Away

Whatever takes the block away, each thing falls as it stands. If a block comes back with fewer places than it was saved with, what lay in the others falls beside it. What was in the pools is gone.

A comparator reads how many places hold something, 1 to 15; what still grows in one is not counted. Readings are taken above the block.

## A Station in a Rule

Heddle's condition `handandhearth:station` holds where such a station stands, of whichever kind. A creature's [`spot`](../../instinct/docs/places-near-by.md) finds one by it. It answers on a server alone and loads no chunk.

<!-- schema: none: one condition of a rule, not a whole file -->
```json
{ "type": "handandhearth:station", "station": "mypack:moth_frame", "below": 1, "pool": "leaves", "least": 4, "free": true }
```

| Key | Meaning | Allowed |
|---|---|---|
| `station` | The block's ID | Required |
| `below` | How many blocks under the place that is asked about it stands: `spot` asks about the block over the ground | 0 to 16; default 0 |
| `pool`, `least` | How much of a pool it must hold | Both or neither |
| `free` | Whether something must have room in one of its places | Default false; a vessel has no such place |

## Adding a Surface

1. Register a `SurfaceBlock` with its `Grid`: how many places side by side, how many rows, how high the top is and how much of it stays free along the edges. Up to 40 places.
2. Give it a [station file](data-formats.md) of the same ID, and process files that name it in `at`.
3. Give it a blockstate file for `facing`, a model with its front to the north, an item and a loot table.

## Trying One

`/handandhearth trial surface` sets a table before you with beef on it that wants salt, and beside it a rack of hard clay, whose bricks one click sends to the table. It hands you beef, sugar and honey (both fill the salt) and clay. `/handandhearth look` says of each thing on the block you look at what it is, its stage and its doses, and what the pools hold.

`trial_table` and its files are placeholders: its looks, things and times are not the pack's.
