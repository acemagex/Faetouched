---
title: "Instinct: The Area a Creature Keeps To"
summary: "The land a creature with an area guards: its shape, where its surface comes from, what its edge and floor do, and where one that comes back fresh stands."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Area.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Surface.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Bare.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Stands.java
depends_on:
  - suite/instinct/docs/in-the-game.md
relates_to:
  - suite/instinct/docs/not-built.md
  - suite/instinct/docs/guardians.md
  - knowledge/world/creatures/guardians.md
---

# The Area a Creature Keeps To

A tree that has an [`area`](writing-a-creature.md) keeps its creature to a sphere round its home, cut off by the surface: down to `under` blocks below it, or for one that lives beneath, up to `free` blocks below it. What it is for, and why nothing leads a guardian out, is on [the guardians' page](../../../knowledge/world/creatures/guardians.md). For one that a command makes a guardian, [nobody else may change that land](guardians.md).

## Who and what is outside

- **Whoever is outside is nobody** to `player_near`, even one it hunts already.
- **It goes nowhere outside:** it strolls to no place there, no crossing lands there, and no such place is given to one of a group.
- **A way of the game's that leads out counts as none:** `going` is `no_way`, though a longer one inside may be there. [Its own way-finding](#its-own-way-finding) finds that one.

## The surface

**It is the bare land, read from the blocks themselves as the creature is put down** (the author's choice, 2026-12-26). So streams and land that structures raise are in it. What was built there before counts as land, and nothing that is built later does.

- **How it is read:** a height at every fourth block, 8 blocks beyond the radius to every side. In each column it is the topmost block that a body can't pass, without trees and water, frozen or not. The block tag `instinct:not_land` names what is no land though a body can't pass it: logs, leaves, warts, big mushrooms, mangrove roots, bamboo, ice. A pack [adds its own](#a-block-that-is-no-land) there, as this one does with other mods' mushrooms.
- **When:** one chunk in a tick, the nearest first, some 64 for a radius of 48. Land that isn't loaded is read once it is. Until a place is read, the game's own height map stands in for it, which counts trunks.
- **Over a place the surface is the lowest of it within 8 blocks.** Else the face of a cliff would count as deep under its top. So a pit or a ravine open to the sky belongs to the area down to its ground, and 8 blocks round it are as deep. A slit less than four blocks wide can lie between two of the heights and be missed.
- **It is kept with the creature** and saved with it, 4 KB for a radius of 48. Whoever is called in takes over the caller's. It is read anew only in another world, or when the radius in the file has changed.
- **In a world with a roof,** such as the Nether, there is no surface, and the sphere is whole.

### A block that is no land

A line in the tag file `data/instinct/tags/block/not_land.json` of a data pack. This pack's is [`minecraft/kubejs/data/instinct/tags/block/not_land.json`](../../../minecraft/kubejs/data/instinct/tags/block/not_land.json): add to its list. The game joins it with the mod's own, so neither repeats the other. `"required": false` keeps the tag whole where the other mod is missing.

<!-- schema: none: a block tag, the game's own format -->
```json
{
  "values": [
    { "id": "biomesoplenty:toadstool_block", "required": false }
  ]
}
```

It counts for land that is read from then on. A creature that already stands keeps the surface it has.

## What holds it

- **The edge:** a step or a push over it is taken back if it leads farther from home over the ground. One toward home passes, as up a step that lifts it out: going on so it is in again. It boards nothing that could carry it off.
- **The floor:** one that falls through it is put back where it last stood well, or home if it never has, within half a second after it lands. One whose home lies below its own floor, in a cave say, is held by the edge alone.
- **Neither holds** one whom a command calls (`caller`), nor one that was called in and runs off. Whom they led out, and a hound that comes up out of the ground there, walks as it likes until it is inside again, and any stroll of its own leads home. If no player is within 64 blocks the floor puts it back too.

## Its own way-finding

One [whose body file asks for it](way-finding-walk.md) finds its ways inside, by the same land:

- **No way leads over the edge, under the floor,** or for one that lives beneath, up into the top. Each ends [two blocks inside](way-finding.md#the-search), and keeps to that where it can.
- **Two blocks from the floor** also means as many from where the floor falls: at the foot of a cliff it goes up to six blocks in, not eight.
- **To a goal under its floor** it comes as near as it may. On open ground it knows that after a few dozen places. Among caves and hills one search in ten looks at some 750 or more, and the longest at 5,753.
- **One that is outside the edge** knows no floor there, nor a top to leave alone: called away, it comes back in by any way. A search that begins inside is held by both, also where a step up lifts it a little over the edge. As it follows or mends its way from such a ledge, a short stretch right beside the edge could still dip under the floor.
- **Land that is not read yet** cuts off nothing: the first ticks after it is put down, there is only the edge. A way that turns out to lead under the floor is cut there as it walks, and it looks for another. Where that way lets itself fall, or it is under the floor already as the land is read, it goes on, and is put back as above.
- **One whose home lies below its own floor** is held by the edge alone here too.
- **The floor costs** a search mostly 2 to 8 % more time for each place it looks at. In caverns that mostly lie at its floor or under it, 82 % for a Leshy (made-up lands, 2026-12-26).

## Where it stands when it comes back

**One that comes back `fresh`** is put where it last stood well: on dry ground out of harm, in its area, with room for the largest box of its body file. If that is blocked now it comes back at home, else at the nearest such place within 8 blocks of home. If there is none it stays where it is, and the log says so. [A guardian](guardians.md#coming-back) comes back by its record instead.

## One that was carried

Since 0.39.0, and for a creature with or without an area. A jar, a cage or whatever else saves a creature whole and puts it back into the world later has carried it. **It lives where it is let out:** its home and its area are there, it forgets every place, and it begins at its tree's start. It keeps the rest of its memory, and what it was told.

Instinct knows it by this: it joins its world with a mind, and not from the disk. A guardian isn't carried off: [its record](guardians.md) puts it back. Server row: `carried`.

## Cost

Measured on eight kinds of land of a plain server (GitHub's machines, 2026-12-26; again by `/instinct test way-cost`):

- **A tick reads one chunk:** 1 to 11 µs at the median, and 59 µs at the most of 20,480 readings.
- **The whole land of a guardian** takes 0.1 to 0.7 ms, spread over 64 ticks.
- **Asking for the surface** over a place takes 0.1 to 0.5 µs.
- **Three of some 2,000 readings in two other runs took about 3 ms,** one of them on land read twice just before. The cause is not proven. It was probably the machine, which took the thread off its processor.

## Tests

`AreaTest` and `SurfaceTest` hold the shape and the reading, `AreaFloorTest` and `AreaStepTest` its own ways above the floor. On a server the rows are `area` (its edge and top), `land` (under trees, under a roof built later, under rock, and through its floor), `edge` (a way round outside, a push, a cart, a call), `way-area` and `way-floor` (its own ways) and `fresh` (coming back, with its land kept).
