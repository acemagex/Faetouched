---
title: "The Sheerie: a Light in the Bog"
summary: "The second creature on Instinct: a floating marsh light that leads travellers to a find or into mud, its files, its command, what it needs, tests and art."
kind: proposal
status: draft
updated: 2026-12-30
date: 2026-12-30
depends_on:
  - suite/instinct/docs/index.md
  - suite/instinct/docs/places-near-by.md
  - knowledge/world/creatures/custom-mob-engineering.md
covers:
  - minecraft/kubejs/startup_scripts/faetouched_sheerie.js
  - minecraft/kubejs/server_scripts/faetouched_sheerie.js
  - minecraft/kubejs/server_scripts/faetouched_sheerie_appears.js
  - minecraft/kubejs/data/faetouched/sheerie.json
  - minecraft/kubejs/data/faetouched/instinct/sheerie.tree.json
  - minecraft/kubejs/data/faetouched/instinct/sheerie.body.json
relates_to:
  - knowledge/world/creatures/candidates.md
  - knowledge/world/creatures/guardians.md
  - knowledge/world/creatures/leshy-design.md
---

# The Sheerie

> **Status: decided by the author on 2026-12-30, and built but for the jar.** It is in the pack with placeholder looks, and comes by itself. Every number, look and sound here is a placeholder.

The second creature with an [Instinct](../../../suite/instinct/docs/index.md) tree. [Instinct's design](../../archive/proposals/state-tree.md) chose a wisp for this, because it is so unlike the Leshy, and [drew its tree](../../../prototypes/state-tree/wisp.tree.json). The author's cast has that creature under another name ([their notes](../../../reference/research/2026-12-14-author-cast-and-places.md)):

> "Sheerie - ambient bog light mobs. Can be captured in a jar. Come in multiple colors. Drop nothing when killed."

The Sheerie of folklore are wandering lights that lead travellers astray in bogs. The author has joined the two: their four lines stand, and the leading comes from the wisp.

## What a Player Sees

1. **By night, small lights drift over the bog,** each in one of several colours, and each lights the ground softly. By day there are none.
2. **Most only drift and shine.** Come near, and now and then one takes notice. It bobs, brightens, and floats off, always a few blocks ahead.
3. **It waits for you.** Fall behind and it stops and flickers. Stay away too long and it gives up. Step right up to it and it winks out.
4. **It means well or it doesn't,** by chance, and nothing tells you which. A kind one leads to something that is in the world already: a chest nobody has opened, or a ruin. A sly one leads into deep mud, and goes out.
5. **It grows kinder** with each traveller it has led well.
6. **It never hurts anybody.** Hit it, and it goes out and stays wary; kill it, and it drops nothing.
7. **It can be caught in a jar,** and shines there.

**The [six points](custom-mob-engineering.md#the-6-point-engagement-checklist):** its verb is to lead; the warning is that it may always lie; its service is the find, or the lamp; its place is the bog by night; the better answer is to follow and not to kill; and four small behaviours stack up. None is missing.

## What the Author Decided

By a menu, on 2026-12-30:

| | Decision |
|---|---|
| **One creature** | the light that leads people is their Sheerie |
| **How often** | now and then; most only drift and shine |
| **The bad end** | deep mud, and the light goes out. Never harm |
| **The good end** | only what is there already, a chest or a ruin. It leaves no gift |
| **The tell** | none: always a gamble. Kind and sly look, sound and move the same until the end |
| **The jar** | the pack's glass jar, of Supplementaries |
| **Its bog** | open to build in. It only never leaves it |
| **Light** | it lights the ground softly, goes dark with itself, and then JourneyMap does not mark it either |

And on the same day, once they had seen the first pictures, in their own words:

| | Decision |
|---|---|
| **Where they appear** | "Anywhere in the bog. One leading will have an audio cue. There will always be one near a given leading destination." |
| **[Wards](wards.md)** | "Wards don't keep away Sheeries, as non-hostile mobs definitely don't need to be warded." |
| **The look** | "The Sheeries are fine, but I was hoping for an actual particle effect for the soft orb that would be the outer shell of their body, so they look more like a wisp and less like a flying cube." |

## Why This One

It proves the most beyond the Leshy and needs the least art: flying, chance, waiting for somebody, a memory that changes what it does, and no fight at all. What it proves badly is guarding, since a creature that harms nobody is no boss: a Spriggan would close that gap as the third creature, with almost no new code. A flock of Sluagh needs flocking first.

## What Exists and What Is Built

**Exists, and is used as it is:** states, doors, choice by odds, memory and saving; `player_near`, `distance`, `light`, `since_hurt`, `home`; `play` and `face`; `untouchable`; the `area` that holds it to its bog; `/instinct show` and `info`. The hound is the pattern for the pack's side: a body by EntityJS, its behaviour in data files.

**Built in Instinct for it,** and for any creature: [flying](../../../suite/instinct/docs/way-finding-air.md) (0.33.0); and since 0.34.0 [the facts `spot` and `find`, the task `float_ahead` and the aspect `glow`](../../../suite/instinct/docs/places-near-by.md).

**In the pack,** under `minecraft/kubejs/` (it needs Instinct 0.34.0):

| File | What |
|---|---|
| `startup_scripts/faetouched_sheerie.js` | the creature `faetouched:sheerie`: size, health, colours, sounds, how it is drawn |
| `data/faetouched/instinct/sheerie.tree.json`, `sheerie.body.json` | what it does, with every number the author may turn; its paces and clips |
| `data/faetouched/tags/block/deep_mud.json`, `predicate/deep_mud.json` | which blocks are mud, and that it must be two deep |
| `data/faetouched/tags/worldgen/structure/sheerie_finds.json` | the buildings it leads to |
| `assets/faetouched/heddle_effects/sheerie.spellfx` | the orb: an effect of Photon's that Heddle plays on it |
| `assets/faetouched/dynamiclights/entity/sheerie.json` | its light on the ground |
| `data/faetouched/sheerie.json`, `tags/worldgen/biome/sheerie_bogs.json` | where they come by themselves, with every number, and the sound while one leads; which biomes are bog |
| `server_scripts/faetouched_sheerie_appears.js` | lets them come |
| `server_scripts/faetouched_sheerie.js` | `/sheerie spawn`, `kind`, `sly`, `auto`, `info`, `remove`, for operators |

**Still to be built:** the jar.

**Left out:** `give`, since it leaves nothing. A floating guardian, since its bog is open; [what stands in the way of one](../../../suite/instinct/docs/not-built.md#the-way-and-the-area) is on Instinct's list.

## Choices Made Here

Told, not asked. Any of them can be overruled:

- **It wakes at a light of 5 or less and goes at 8 or more:** the darkest night under the open sky reads 4, so a lamp-lit path keeps it away.
- **With no find near, it only drifts.** If it led to the mud wherever there is no chest, whoever knows the land would know the end. So it needs both, and picks between them.
- **Nothing gives it away.** The end is chosen in secret, both lie about equally far off (16 to 48 blocks, by `near` and `within`), and until the light goes out it does all things alike.
- **It looks only inside its own bog,** 48 blocks round its home, and only on land that is loaded.
- **What it leads to:** a chest or a barrel that the world made and nobody has opened, never a player's; or a building on a list of ours. Neither far under the ground.
- **Its colour hangs on the creature itself** (its fixed ID), so every player sees the same one, and nothing more is saved.
- **Kindness belongs to the creature,** not to a player: help from one traveller serves the next.
- **A few in one bog, each for itself.** No group.
- **Nobody in creative is led,** as with every creature on Instinct: test it in survival.

## How the Answers Are Read

Our reading, not the author's words:

- **Drifting ones come anywhere in the bog by night,** and besides those there is always one at each building that is a destination: [Where They Come](#where-they-come).
- **A destination with no deep mud in reach** would break that promise, since a lead needs both ends today. The one that belongs to it leads kindly there. **That is rare: 1 of 16** (7 swamp huts, 5 ruined portals, 4 bog trials of one world, counted on 2026-12-30 with `prototypes/sheerie/mud-survey`), a swamp hut in a bayou. Terralith's witch hut is no destination: the pack keeps that mod's buildings out.
- **Wards are never heeded,** by this one or by any creature that isn't hostile. Its file says nothing of them.
- **The orb is a soft glow of particles** in its colour, with a bright point inside in place of the inner cube. **The author has seen it and said "Yes, like this"** (2026-12-30): bright core, soft haze, and the pixel steps at its edge stay.

## The Orb

A halo, mist, a bright core and a few motes, about 35 sprites. They are placed from the creature, so nothing stays behind in flight. The startup script begins it within 64 blocks of the player and ends it in the dark. An effect keeps the colour and size that it began with, so each change of brightness begins it anew, and the old sprites fade into the new ones.

**To change it,** open `sheerie.spellfx` in [Gobo](../../../suite/gobo/README.md), the spell editor. Its gem colour is the orb's, its wood colour the core's; both come from the script, darker for a dimmer light.

| Twenty in sight, 700 sprites | Without | With | |
|---|---|---|---|
| A frame, no shaders | 0.17 ms | 0.46 ms | +0.3 ms |
| A frame, with the shader pack | 2.42 ms | 2.76 ms | +0.35 ms |
| A tick of the client | 0.5 to 0.7 ms | 0.9 to 1.2 ms | +0.4 ms |

Medians of four spells each, in a small client without the pack, 2026-12-30: `prototypes/photon-effects`, scenes `orb` and `orb-cost`.

## Where They Come

All numbers are placeholders, in `data/faetouched/sheerie.json`. `"appears": false` there stops it, and so does the game rule `doMobSpawning`.

| | At a destination | Drifting |
|---|---|---|
| **Where** | 28 to 32 blocks from the side of the building, two blocks over the surface | anywhere in the bog, 24 to 48 blocks from a player |
| **When** | always: as soon as a player is within about 80 blocks of it and the land round it is loaded | by night, one try in 5 seconds for each player, until three are about them |
| **Leads** | every night whoever comes near; without mud after 30 seconds, and then kindly | takes notice on one night in three, and leads only where chest and mud happen to be near |
| **Goes** | never: it is saved with the land, and hides by day. If it is killed or carried off, another comes after a minute | by day, and with no player within 96 blocks; where its land stops running before that, as soon as it runs again by day. One with a name stays |

- **A destination** is a building of the tag `sheerie_finds` that isn't deep under the ground. An ordinary ruined portal counts only in a bog.
- **It knows its building by its own data,** so there is no list that could disagree with the world. While a part of its land isn't loaded, nobody decides that it is missing.
- **It costs the server** 15 to 27 microseconds a tick for each player (M14 twice, 2026-12-30): one row of chunks every five ticks.
- **On a server that shows little land** (under 9 chunks) the land round a building may never be loaded whole, and then none comes to it.
- **While one leads, a low hum is heard** every three seconds, 24 blocks far; its light is noticed at 16. It is the game's own sound of resonating amethyst, with its subtitle, and the same whether it means well or not.

## Steps

One pull request each, and each useful alone.

| | What | Tested by | |
|---|---|---|---|
| **1** | Instinct: flying | 14 unit tests on drawn land; server rows `way-flies` and `way-flies-area`; its time in a tick | done, 0.33.0 |
| **2** | Instinct: `spot`, `find`, `float_ahead`, `glow` | server rows `spot`, `find` and `leads` | done, 0.34.0 |
| **3** | The Sheerie in the pack, with placeholder looks and `/sheerie` | Its six stories in text (`prototypes/sheerie/stories`); test M13 on a server with the pack: it leads a stand-in player kindly, waits, and leads slyly, alike until the end, and harms nobody; one hidden client with pictures (`prototypes/performance/scenes/sheerie.txt`) | done; needs Instinct 0.34.0 |
| **4** | The orb of particles in place of the cubes | Pictures close by, from 15 blocks, in flight and with the shader pack; what twenty in sight cost a frame; the pack's own picture scene | done |
| **5** | They appear by themselves, and the sound while leading | Test M14: one is there at a destination and only one, it leads kindly without mud, another follows it, others drift in a bog only and go | done |
| **6** | The jar | One test in the pack: caught, set down, let out, and it is the same one with its colour and memory. With one planted fault: it is not there twice | next |

At the end this page becomes a `spec`, and the author's test list gets one short pass (letters GGG).

## Risks

- **A bog is open ground, so most ways through the air are straight.** What is hard is a roof of mangrove, where the search may look at many places. It has a limit, and then goes to the nearest place it found.
- **Few places in a bog have a find near by.** Of the 164 kinds of building in the pack's jars only seven can stand above ground in a bog of the overworld. Four are on its list: the swamp hut, two kinds of ruined portal and the bog trial. A swamp village and a road sign are not, and Terralith's witch hut never stands in this pack (read on 2026-12-30). Each kind has at most one in 430 to 640 blocks square, and 48 blocks round a random place cover 2 to 4% of that. So those that drift anywhere nearly never lead, and the one at each destination does.
- **By day it is hidden, not gone.** It can't be hurt then, but a crosshair can still rest on it.
- **A player may learn the land:** who has opened every chest near by knows that only ruins and mud are left.
- **Light on the ground** comes from LambDynamicLights, which is in the pack and takes one file for each kind of creature. Its own files give a kind one fixed brightness. It can ask for a flag that every creature has, so the Sheerie carries the one for sprinting while it shines, on the player's computer only.
- **The jar of Supplementaries** takes a creature that a data file names. That it keeps the creature's ID and memory is not tried.

## Art and Sound

The author's own, at the end. Until then a placeholder stands at each path, drawn or written by a script. All under `minecraft/kubejs/assets/faetouched/`:

| File | What |
|---|---|
| `geo/entity/sheerie.geo.json` | the model: empty, since the orb is what one sees |
| `animations/entity/sheerie.animation.json` | `idle` (loops), `bob` (30 ticks), `wink` (40 ticks), `dark`. With an empty model they only keep the time of its states |
| `heddle_effects/sheerie.spellfx` | the orb; its four colours are numbers in the startup script |
| `textures/particle/sheerie_glow.png`, `sheerie_mist.png` | a round glow and a patch of mist, white, 64 by 64 (drawn by `prototypes/sheerie/glow.js`) |
| `sounds/entity/sheerie/beckon.ogg`, `wink.ogg` | not there yet: a chime of amethyst and a candle going out, both the game's, stand in for them |
| `sounds/entity/sheerie/lead.ogg` | not there yet: resonating amethyst stands in for it |

## Sources

- The drawn tree, its body and its story: `prototypes/state-tree/wisp.tree.json`, `wisp.body.json`, `stories/wisp-leads-kindly.json`.
- What the code did on 2026-12-30 at Instinct 0.32.0: `Tasks`, `Senses`, `Aspects`, `Life`, `Stands`, `Keeper`, `Cubes` and `Floors` in `suite/instinct/src/main/java/`; what it refuses is in [its list](../../../suite/instinct/docs/not-built.md).
- Night light: `Level.updateSkyBrightness` takes at most 11 from the sky's 15 (Minecraft 1.21.1 source).
- LambDynamicLights 4.8.12 and Supplementaries 4.1.8: the data files in their jars, read and not tried.
- Folklore: [Celtic and British creatures](../folklore/creatures-celtic-british.md).
