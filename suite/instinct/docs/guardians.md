---
title: "Instinct: The Land of a Guardian"
summary: "A creature made a guardian locks its area while it lives: what is refused there, how players are told, how it comes back, and how the land is freed."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Lock.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Guarded.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Guardians.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Keeper.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/GuardNet.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/client/Edge.java
  - suite/instinct/src/main/java/dev/acemagex/instinct/way/Rim.java
depends_on:
  - suite/instinct/docs/area.md
relates_to:
  - suite/instinct/docs/places.md
  - suite/instinct/docs/not-built.md
  - knowledge/world/creatures/guardians.md
---

# The Land of a Guardian

While a guardian lives, nobody changes [the area it keeps to](area.md). Why, and what the author decided about it, is on [the guardians' page](../../../knowledge/world/creatures/guardians.md). **A creature becomes a guardian by command,** or by itself as new land is made, where [a file switches that on](places.md). The lock came with Instinct 0.29.0, the motes on the edge with 0.30.0, the record and the coming back with 0.31.0, and places and their files with 0.32.0.

| Command, for operators | |
|---|---|
| `/instinct guard set <creature>` | makes it the guardian of its area, round its home. Refused if its file gives it no area, or if that would touch the land of another |
| `/instinct guard free` | frees the land in which it is given, for good. The creature lives on as any other, and is put there if it was away |
| `/instinct guard free all` | the same for all of this world. One whose land is not loaded just then is there as that loads. Only one that could stand nowhere is gone, and the answer says so |
| `/instinct guard list` | every guardian of this world, its land, and where it is or last stood |
| `/instinct guard edge`, for everybody | what your own game knows of guarded land near you, how far its edge is, and how many motes it showed in the last five seconds |

## A creature that can be one

It needs a tree with an `area`, and a body file. This one walks about its land, strikes whoever comes near, and heals while nobody is there. `node tools/instinct.js check` accepts it. How a tree is written is in [the guide](writing-a-creature.md); [its guardian file](data-formats.md#a-guardian) is needed only for the commands `judge` and `place`, and for appearing by itself.

<!-- schema: instinct_body -->
```json
{ "paces": { "still": 0, "walk": 0.08, "run": 0.25 }, "boxes": { "standing": [1.4, 2.9] }, "clips": { "slam": { "ticks": 24, "marks": { "hit": 12, "hit_end": 15 } } }, "way": {} }
```

<!-- schema: instinct_tree -->
```json
{
  "format": 1,
  "creature": "examplemod:warden",
  "says": "Guards its land, strikes whoever comes near, and heals while nobody is in it.",
  "body": "warden.body.json",
  "area": { "radius": 48, "under": 15 },
  "comes_back": "fresh",
  "start": "rest",
  "facts": {
    "player": { "type": "player_near", "stands": 30, "crouches": 10 },
    "gap": { "type": "distance", "to": "player" },
    "home": { "type": "home" },
    "going": { "type": "going" },
    "health": { "type": "health_share" },
    "empty_for": { "type": "area_empty" }
  },
  "states": {
    "rest": {
      "says": "Walks about its land.",
      "while": { "pace": "walk", "box": "standing" },
      "do": [{ "type": "wander", "within": 16, "round": "home" }],
      "stays": true,
      "go": [
        { "to": "hunt", "when": "has(player) and time_here >= 20" },
        { "to": "mend", "when": "empty_for >= 100 and health < 1" }
      ]
    },
    "mend": {
      "says": "Nobody is in its land: stands still and is whole in ten seconds.",
      "while": { "pace": "still", "box": "standing", "heals": 0.005 },
      "stays": true,
      "go": [{ "to": "rest", "when": "empty_for < 100 or health >= 1" }]
    },
    "hunt": {
      "says": "Goes for them.",
      "while": { "pace": "run", "box": "standing", "ways": ["walk"] },
      "do": [{ "type": "go_to", "to": "player", "within": 2 }],
      "stays": true,
      "otherwise": "rest",
      "go": [
        { "to": "slam", "when": "gap < 3 or going == 'arrived'" },
        { "to": "rest", "when": "not has(player) or going == 'no_way'" }
      ]
    },
    "slam": {
      "says": "One blow with both arms.",
      "commits": true,
      "while": { "pace": "still", "box": "standing" },
      "do": [
        { "type": "play", "clip": "slam" },
        { "type": "hit", "who": "player", "at": "hit", "until": "hit_end", "within": 3.5, "wide": 1.5, "damage": 8 }
      ],
      "then": "rest",
      "otherwise": "rest"
    }
  }
}
```

## What is refused

| Change | How |
|---|---|
| Breaking and placing by a player, a stand-in player of another mod too | [Heddle's touch guard](../../heddle/docs/actions-and-guards.md) `instinct:guardian`. The suite's own mods ask it before they do anything |
| Explosions, wherever they go off; lava and water that would make stone | the same: a block in the area is spared |
| A block used by hand: a lever, a furnace, a machine | the click. All but the tag `instinct:guardian/open` |
| An item used on a block: flint and steel, bone meal, a hoe, an axe on a log | the click, before the item does anything, so it loses nothing. Tools are refused as they would change a block |
| Buckets, and whatever else holds a liquid | the click, by what the player looks at: a block of the area, or one beside it |
| Pistons, outside too | if one stands in the area, or a block that it moves comes from there, goes there or breaks there |
| Hits on the guardian | by where the one who hits stands, or where a blast without anybody goes off. `/kill` and the void still work |

- **It holds for everybody,** in creative too. An operator frees the land first.
- **The guardian itself, and all that is no player,** may change its land: a tree that it fells, sand that falls, crops that grow.
- **Not stopped,** by the author's word for now: water and lava that flow in, fire, dispensers, Create's drills. Nor are boats, poison that was put on it from outside, or things that are no blocks, such as paintings.
- **One block about the edge:** an item used on the block beside the area is refused too, since it may act on the next one.

## What stays open

Two block tags. A pack adds its own, as this one does for its graves in [`gives.json`](../../../minecraft/kubejs/data/instinct/tags/block/guardian/gives.json):

| Tag | What it lets through |
|---|---|
| `instinct:guardian/open` | may be used by hand: doors, trapdoors, fence gates, chests (`#c:chests`), barrels, and all of the next |
| `instinct:guardian/gives` | may be broken too: graves. Empty in the mod |

## How players are told

All of it is a placeholder: sound, spark and words.

- **Going in:** words in the middle of the screen, and the rule above the hotbar. **Leaving:** words above the hotbar, once they are two blocks outside, so that no walk along the edge tells them again and again. Up and down count too: whoever digs out under its floor has left.
- **A refusal:** a short sound, a spark at the place, and words above the hotbar, for that player alone, and at most four sounds in a second. One who digs at a block that takes long is told after a third of a second, not when it would break.
- **The end:** whoever is in the land as its guardian dies reads that it is free; and that it is open, while [it can stand nowhere](#when-its-land-is-spoiled).

## Its edge

A sparse field of motes that come and go on the sphere, in the part of it within 24 blocks of the player's eye: thickest beside them, about one on three blocks, and thinner with distance, to none. It is seen from inside and from outside.

- **Only where the sphere is the edge:** none beneath the floor, and none where a block stands, so nothing shows inside rock.
- **The server tells a player's game the shape once,** as they come within 64 blocks of the edge: the numbers of the area and the heights of its land, about 2 KB for the Leshy's. It tells it again when the last of the land is read, and once more when they are far off or the land is free. The game does the rest by itself.
- **What a mote looks like** is one of [Heddle's effect files](../../heddle/docs/effect-files.md), `instinct:guardian/edge`, a placeholder: a pale body laid over what is behind it, for the day, and its light, for the night. A pack puts its own at `assets/instinct/heddle_effects/guardian/edge.json`; a layer of it may be a Photon effect.
- **Why the places are not Photon's:** it scatters over a whole sphere and asks no block. Of a radius of 48, 94 of 100 motes would lie too far off to be seen, and half of the rest in the ground. So Instinct picks the places, and only the look is an effect.
- The game's Particles setting makes it half as many, or a fifth.

## The record

**A guardian is its record, and not the creature.** The record is saved with the world, in `data/instinct_guardians.dat` of its dimension: which one, of what kind, its home, the numbers of its area as they were then, [its surface](area.md#the-surface), where it last stood well, and what it was when it was last seen (its name, what it wears). A later change of its file changes nothing in the area of one that is a guardian already.

- **The lock holds while its chunks are away,** and after a restart.
- **It ends** as the creature dies, `/kill` included, or by `/instinct guard free`. One that is only taken out of the world, by a script say, is back within seconds. It never goes through a portal, and one that is sent to another world by command is back at home.
- **It is written to the disk at once** as a guardian is made and as it ends, and with every save of the game as it is then.
- **What can't be read** from the file is named in the log, stays in the file, and locks nothing. The creature lives on as any other, and can be made a guardian again.

### Coming back

- **As the land where it last stood loads,** it is made anew from the record and put there: whole, free of every effect, calm. If that place is blocked now it comes at home, else at the nearest place within 8 blocks of home.
- **Any other copy of it is thrown away as it joins the world:** the one that was saved with the land, one out of a jar that carried it off, one that was sent elsewhere. So however a crash leaves the two files, there is one of it, never two or none. If it was beaten, no copy comes back: the file keeps the names of those.
- **Healing while nobody is in its area** is for its own file to say, by the fact `area_empty` and the aspect `heals` ([an example](#a-creature-that-can-be-one)).

### When its land is spoiled

One that has not stood well for ten seconds, in deep water say, and has no place left where it last stood nor within 8 blocks of home, is taken out of the world. **Its land is open then:** no lock, no motes, and whoever is in it reads so. It is asked again every ten seconds while that land is loaded, and with the first good place the guardian is back, whole, and the land locked. The same holds while there is no such creature: its mod is gone, its file is refused, something keeps it out, or the world is peaceful and the game would take it away.

## Cost

- **A block that is asked for** costs one look into a map by its chunk. Only in a chunk that some area reaches is the shape asked.
- **Each player** is looked for every five ticks, by the same map.
- **A piston** near an area has its blocks counted once more.
- **Its record** is looked at once a second. A guardian whose land is spoiled costs 40 places looked at in a tick, for some two and a half seconds of every ten. Such a tick took 0.2 to 0.7 ms at the most, on two servers just started.
- **The edge** costs a player's game one distance a tick while they are far from it. Beside it, about 11 places a tick are tried and at most some 200 motes of two sprites each are there at once, for a radius of 200 as for one of 16: it looks only at the part near by.
- **Measured in the pack** on 2026-12-30, seven blocks from the edge of a radius of 48 in a forest: a median frame of 1.994 ms with the motes and 1.986 ms without (15,600 frames or more each), and no frame over 50 ms in either. To choose them and set them off takes 0.02 to 0.05 ms a tick, and up to 0.23 ms in the first seconds after the land is known. About 150 motes appear in five seconds. How to repeat it: `prototypes/guardian-edge`.

## Tests

On a server: `guard-hands` (all that hands do, inside and outside), `guard-blast` (an explosion over the edge, a piston outside), `guard-hit`, `guard-free` (in and out, two that would touch, its death), `guard-saved` (its file), `guard-back` (it comes back once, whole, where it stood; one that was beaten does not), `guard-copy` (no second one of it is let in, and it lives on once its land is free), `guard-spoiled` (land where it can stand nowhere, and mended again) and `guard-edge` (a player's game has the same shape as the server). Without the game: `RimTest` (where the motes are, and how many). What a player sees was looked at in pictures of the pack, by day, by night and with shaders, with a third of the motes; what they hear was not.
