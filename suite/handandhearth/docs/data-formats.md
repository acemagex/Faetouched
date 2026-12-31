---
title: "Hand and Hearth Data Formats: Stations & Processes"
summary: "The JSON files that say what a station's slots share and what happens to the work in them: every key, its limits, and how to add one of each."
kind: reference
status: active
updated: 2026-12-31
covers:
  - suite/handandhearth/schemas/**
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/data/**
  - suite/handandhearth/src/main/resources/data/handandhearth/handandhearth/**
depends_on:
  - suite/handandhearth/docs/core.md
---

# Hand and Hearth's Data Files

| Kind | Path | Says |
|---|---|---|
| Station | `data/<namespace>/handandhearth/station/<path>.json` | What the slots of one block share. Its ID is the block's own |
| Process | `data/<namespace>/handandhearth/process/<path>.json` | What happens to one kind of work, and at which stations |

They load with the server's data packs and again at `/reload`, and Heddle sends them to every client, without what only the server uses (`is`, `run`, `look` and `colour`). The log says how many loaded and how many were refused. A file that is wrong is left out alone, with one line that names it and why, for example `Hand and Hearth: process file mypack:moth refused: at: no station file mypack:frame has loaded`. A key that is not in these tables is refused, and so is a `null`. Write IDs with their namespace.

**Numbers** have up to three decimals and are at most 1,000,000,000 either way. Changes are per tick of the station's clock, 20 a second. What the words mean and the order of a tick are in [the core](core.md).

**Names** of readings, levels, pools, stages and doses are 1 to 32 of `a-z`, `0-9` and `_`. A reading, a level and a pool of one station never share a name.

**Conditions.** Either file may carry NeoForge's `neoforge:conditions`. When one does not hold, the file is passed over in silence.

**Tags** may stand in a rule written inside the file, such as `#minecraft:water` in a `predicate` condition: they are known by name as the server starts, before what is in them. A tag that no pack has holds nothing; the game names it in the log ("Not all defined tags for registry ... are present in data pack").

`/handandhearth list` shows what the server holds.

## A Station

<!-- schema: hearth_station -->
```json
{
  "format": 1,
  "clock": "game",
  "machines": true,
  "readings": {
    "rain": { "is": { "type": "if", "condition": { "type": "predicate", "predicate": { "condition": "minecraft:weather_check", "raining": true } }, "then": 1, "else": 0 }, "away": 0 }
  },
  "pools": {
    "leaves": { "holds": 96000 },
    "fuel": { "holds": 8000, "drains": 1, "fills": [{ "item": "#minecraft:coals", "gives": 1600 }, { "item": "minecraft:lava_bucket", "gives": 8000, "leaves": "minecraft:bucket" }] }
  },
  "handles": {
    "bellows": { "fills": "fuel", "gives": 20, "every": 15 }
  },
  "levels": {
    "heat": {
      "starts": 20,
      "rises": 2,
      "falls": 0.5,
      "towards": [
        { "to": 900, "when": { "fuel": "any", "rain": "none" } },
        { "to": 20 }
      ]
    }
  }
}
```

| Key | Meaning | Allowed |
|---|---|---|
| `format` | The format the file is written in | 1; required |
| `clock` | What its time is counted by | `game` (default) or `day` |
| `machines` | Whether machines may work here; `false` leaves it to hands alone | Default `true` |
| `readings` | Numbers taken from the surroundings at each look | Up to 16 |
| `is` | What it reads: a quantity of Heddle's, asked with the station's place | Required |
| `only` | It counts by day or by night alone, and is 0 otherwise | `day`, `night`; on the `day` clock only |
| `away` | What it counts as with nobody there | Default: as last seen |
| `pools` | Stocks the slots share | Up to 16 |
| `holds` | How much fits | Above 0; required |
| `drains` | What it loses by itself, while there is any | Default 0 |
| `fills` | What a hand or a machine fills it with | 1 to 16; default nothing |
| `item` | An item, or `#` and a tag | Required |
| `gives` | How much is in one. One goes in only where all of it fits | Above 0 and at most what the pool `holds`; required |
| `leaves` | The item the player gets back for each one. A machine cannot fill with such a thing | Optional |
| `handles` | What a hand does at each handle of a [site](site.md), by the names its block has for them | Up to 8; default none |
| `fills` | The pool a turn fills, as far as it has room | Required |
| `gives` | How much a turn fills it by | Above 0 and at most what the pool `holds`; required |
| `every` | How many ticks a turn takes | 1 to 200; default 10 |
| `with` | What the hand must hold: an item, or `#` and a tag. It wears by one a turn | Default: anything |
| `levels` | Numbers that move by themselves | Up to 16 |
| `starts` | Where a new station's level stands | Default 0 |
| `rises`, `falls` | How far it moves a tick, each way | 0 or more, not both 0; required |
| `towards` | Where it goes: the first line that holds | 1 to 16 lines; required |
| `to` | A number, or the name of a reading | Required |
| `when` | What must hold for the line: see below | Readings and pools only |
| `colour` | What the contents of a [vessel](vessel.md) are drawn in while no stage says otherwise | `#rrggbb`; default: the fluid's own |

**A `when`** names readings, levels or pools, up to 16, and says where each must stand: `any` is more than 0, `none` is exactly 0, and `{ "min": 3, "max": 9 }` is from the one to the other, both included; either may be left out. All of them must hold. The rest of a pool that is too little for a bite is still `any`: for "there is enough to eat", give `min` the size of a bite.

A line after one with no `when` is never reached, and is refused.

**What fills a pool** is tried before anything is laid down as work, so nothing that is both is ever worked. An item goes to the pool that names it, before one that names a tag it is in. Two pools of one station that name the same are refused. A half-worked piece fills nothing.

**For hands alone.** With `"machines": false` no machine lays, lifts, fills, pours or turns anything here: no hopper, pipe or funnel, nothing that clicks as a player does (a deployer), and no mod that calls `Stacks.pile`. That holds for the places, the pools, a vessel's fluid and lid, and the handles alike. Hands work as ever, and the arrow that sends on is theirs. Machines still see what lies there, so a comparator and a filter read it.

- A deployer's click does nothing at a stack, with something that fills a pool, and at a vessel with what it has a use for, a half-worked piece or anything that holds a fluid. Any other is as on any other block: its dirt is placed against a wheel, and its string becomes a tripwire where a hand's would begin a heap.
- It is a word about work, not a lock: whatever breaks the block still has what falls. A claim or a [guard](../../heddle/docs/actions-and-guards.md) keeps a place safe.
- It counts for every process at the station, and from the moment the file is read, also for what lies there already.

## A Process

<!-- schema: hearth_process -->
```json
{
  "format": 1,
  "at": ["mypack:moth_frame"],
  "takes": "mypack:moth_egg",
  "away": 168000,
  "stages": [
    {
      "name": "egg",
      "doses": [{ "name": "age", "gains": 1, "right": { "min": 2400 } }],
      "goes": { "right": "worm" }
    },
    {
      "name": "worm",
      "doses": [
        { "name": "food", "gains": 1, "eats": "leaves", "right": { "min": 6000 } },
        { "name": "hunger", "gains": [{ "add": 1, "short_of": "leaves" }], "right": { "max": 4800 } }
      ],
      "goes": { "right": "cocoon", "too_much": "dead" },
      "lift": { "too_little": "refused" }
    },
    { "name": "cocoon", "lift": { "right": { "item": "minecraft:string", "count": 3 } } },
    { "name": "dead", "shows": "too_much", "look": { "item": { "id": "minecraft:dead_bush" } }, "lift": { "right": { "item": "minecraft:string" } } }
  ]
}
```

| Key | Meaning | Allowed |
|---|---|---|
| `format` | The format the file is written in | 1; required |
| `at` | The stations it runs on | 1 to 64 IDs; required |
| `takes` | What a hand lays down to start it: an item, or `#` and a tag; at a vessel, a batch (below). Without it, the process [grows](site.md) by itself in every empty place, and is the only one its stations have. Stacks and vessels grow nothing | Optional |
| `away` | With nobody there it goes on, or stands still, or goes on for so many ticks | `goes_on` (default), `waits`, or 1 to 6,307,200,000 |
| `spoils_away` | With nobody there a dose may go over its window. Otherwise one that could go over stops halfway through it | Default false |
| `stages` | What the work goes through; it starts in the first | 1 to 64; required |

An item starts the process that names it, before one that names a tag it is in. Two tags may overlap: the first process by ID goes. Two processes that take the same at one station are refused.

### A Batch

What is worked in a [vessel](vessel.md) `takes` an object, and nothing else does. All that is in the vessel has to be just this, one or more times over.

<!-- schema: hearth_process -->
```json
{
  "format": 1,
  "at": ["mypack:vat"],
  "takes": {
    "items": [{ "item": "#mypack:stalks", "count": 2 }, { "item": "mypack:ash" }],
    "fluid": { "fluid": "minecraft:water", "amount": 250 },
    "most": 8
  },
  "stages": [
    {
      "name": "wet",
      "doses": [{ "name": "age", "gains": 1, "right": { "min": 24000, "max": 48000 } }],
      "goes": { "too_much": "rotten" },
      "colour": "#6b7a3a",
      "lift": { "right": { "gives": [{ "item": "mypack:fibre", "count": 3 }], "fluid": { "fluid": "mypack:lye", "amount": 100 } } }
    },
    { "name": "rotten", "colour": "#2c2416", "lift": { "right": { "item": "minecraft:bone_meal" } } }
  ]
}
```

| Key | Meaning | Allowed |
|---|---|---|
| `items` | Its things, once over: an `item` (or `#` and a tag), and a `count` of 1 to 64 (default 1) | 1 to 8, no two alike |
| `fluid` | Its fluid, once over: a `fluid` (or `#` and a tag), and an `amount` in thousandths of a bucket | 1 to 1,000,000 |
| `once` | In `fluid`: it is a bath. Just so much of it, however many times over the `items` are there: one stalk or eight in one bucket | Default false; only with `items` |
| `most` | How many times over it may be there | 1 to 64; default 1 |

It takes `items`, a `fluid` or both. `most` times over it has to find room in every vessel in `at`: eight stacks, and as much fluid as the block holds. A tag counts as what lies 64 to a stack. So does what lifting gives.

### A Stage

| Key | Meaning | Allowed |
|---|---|---|
| `name` | Its name. A player reads the text `handandhearth.stage.<namespace>.<path>.<name>`, with a dot for each slash, or without one the name itself | Required |
| `doses` | What gathers in the slot during it | Up to 16; default none |
| `goes` | The stage it enters by itself once its doses are `right`, or `too_much` | A later stage |
| `shows` | As what its block shows it, however its doses stand: `too_much` for a stage in which it is spoilt | `too_little`, `right`, `too_much`; default: as it stands |
| `falls` | What is left of work that is not done, if its block is broken during this stage: a list of `item` and `count`, for each time over. It keeps a `refused` stage from being got round with an axe | Default: the half-worked piece. Not for what starts by itself |
| `drops` | What is done in it falls out beneath by itself, at the block's next tick (they are 100 game ticks apart), unless a whole block lies there: then it stays for a hand or a hopper | Default false; only where `lift` gives a thing, not at a vessel |
| `machines` | `false`: only hands lift in it, no hopper and no deployer | Default `true`; only where `lift` gives a thing, not at a vessel |
| `look` | What is drawn in its place during this stage, where a station draws its work: exactly one of `{ "item": { "id": ... } }`, `{ "block": { "Name": ... } }` and `{ "model": "<namespace>:heddle_prop/<path>" }` | Default: what a hand would get |
| `colour` | What the contents of a vessel are drawn in during this stage | `#rrggbb`; default: the station's |
| `lift` | What a hand gets, by how the stage stands: `too_little`, `right`, `too_much` | Default `piece`; for a process that starts by itself, `refused`, and `piece` cannot be asked for |

Whoever looks at the work reads its stage and how that stands: "not enough yet", "just right" or "too much". A stage that gives a thing by `too_little` already is told by its name alone, since going on may be what spoils it.

### A Dose

| Key | Meaning | Allowed |
|---|---|---|
| `name` | Its name | Required |
| `gains` | What it gains a tick: one number, or up to 16 lines, of which all that hold add up | Default nothing |
| `add` | What a line adds; below 0 it takes away | Required |
| `when` | What must hold for the line | Readings, levels and pools |
| `short_of` | The line holds only in a tick in which this slot found too little in that pool | A pool another dose of this stage eats |
| `eats` | The pool it takes what it gains from. Its lines cannot be below 0 or use `short_of` | A pool of the station |
| `right` | Its window, both ends included | `min`, `max` or both; default: always right |
| `most` | Where it stops | Above 0; default 1,000,000,000 |
| `carries` | It goes on from what the slot had under this name in the stage before | Default false |
| `gives_off` | The gas it is, by its fluid's ID: see below | Not with `eats`, nor with a line below 0 |

**A gas that is given off** gathers like any dose, and 1 of it is a thousandth of a bucket, for each time over a batch is there. With each tick of its block, 100 game ticks apart, all of it that the air takes goes out above the station, or above the water it stands in (up to 16 blocks deep), through [Heddle's medium](../../heddle/docs/index.md), and is off the dose. Without a gas mod it is simply gone. Under a vessel's lid or a whole block it stays; an engine may also take it in whole layers only (Effluvia's are 125), or none where the air is full of it. So a `max` says how much the work bears before `goes` sends it `too_much`:

<!-- schema: hearth_process#/$defs/dose -->
```json
{ "name": "miasma", "gains": 1.25, "right": { "max": 1000 }, "gives_off": "mypack:bog_gas" }
```

Over half of its `max` a player reads that it can't get out, and when it is too much. A `max` that 200 ticks can fill, and a gas on the `day` clock, get a warning in the log: work could spoil though nothing is in the way.

### What Lifting Gives

| Value | Means |
|---|---|
| `"piece"` | The half-worked piece, which remembers its stage and its doses |
| `"refused"` | It cannot be taken now |
| `{ "item": ..., "count": ..., "then": ..., "run": ... }` | That item, 1 to 64 of it (default 1). With `then`, the slot stays and starts over from that stage. `run` is what Heddle does with the item: any outcome |
| `{ "gives": [{ "item": ..., "count": ... }], "fluid": { "fluid": ..., "amount": ... }, "run": ... }` | For a batch: 1 to 8 things, a fluid or both, each as many times over as the batch was there. The form with one `item` does too, without `then` |

A key of `lift` or `goes` for a way the stage can never stand is refused: `too_little` needs a dose with a `min` above 0, and `too_much` one with a `max` below its `most`. So is a `goes` by `right` where the stage is right from the start: no dose has a `min` above 0, and none that `carries` has a `max`.

A rule that finds a station: [the surface's page](surface.md#a-station-in-a-rule).

## To Add One

**A station:** give the block's ID a station file. **A process:** write the file, name its stations in `at`, and use only the readings, levels and pools those stations have. Run `/reload` and read the log.

The jar ships seven stations and twelve processes, `trial_*`. The [stack](stack.md)'s rack and heap, the [surface](surface.md)'s table, the [vessel](vessel.md)'s pot and the [sites](site.md)' wheel and clam use six of the stations, and the server rows the other. All are placeholders.
