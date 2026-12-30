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
  - minecraft/kubejs/data/faetouched/instinct/sheerie.tree.json
  - minecraft/kubejs/data/faetouched/instinct/sheerie.body.json
relates_to:
  - knowledge/world/creatures/candidates.md
  - knowledge/world/creatures/guardians.md
  - knowledge/world/creatures/leshy-design.md
---

# The Sheerie

> **Status: decided by the author on 2026-12-30, and built but for the jar.** It is in the pack with placeholder looks, and never appears by itself: `/sheerie spawn`. Every number, look and sound here is a placeholder.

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
| **Light** | it lights the ground softly, and goes dark with itself |

## Why This One

| | **Sheerie** (pick) | **Spriggan** | **Sluagh** |
|---|---|---|---|
| In the author's words | "ambient bog light mobs" | "treeant-like mobs that guard ruin entrances in forests" | "flock of spectres on a full moon [...] Phase through blocks. Aggro as a pack" |
| **Behaviour** | Much that is new: chance, waiting for somebody, a memory that changes what it does, no fight at all | Little: it warns, hunts, strikes and goes home, as the Leshy does | Some: only under open sky, and only on one night |
| **Way-finding** | A way through the air, which every later flyer needs | Nothing new: it walks, with a smaller body | None: what goes through walls needs no way |
| **Senses** | Places near by, light, and how far somebody lags | The Leshy's | The moon and open sky, by rules that exist |
| **Guarding** | It keeps to its bog. As a guardian only by command, in a test | **The best proof:** a guard by nature | None |
| **Groups** | None | None | The best proof, and it needs flocking first |
| **Missing in the code** | Flying, `spot`, `float_ahead`, `glow` (all built since) | Nothing but its files | Flying, flocking, and a strike in the air |
| **Art** (a guess) | Least: a ball of light, three clips | Most: a model with limbs, some eight clips | A flying figure, some five clips |

**The Sheerie, since it proves the most and needs the least art.** What it proves badly is guarding: a creature that harms nobody is no boss. A Spriggan would close that gap as the third creature, with almost no code. The Sluagh and the Pixies come after, on the flying that the Sheerie brings.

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
| `assets/faetouched/dynamiclights/entity/sheerie.json` | its light on the ground |
| `server_scripts/faetouched_sheerie.js` | `/sheerie spawn`, `kind`, `sly`, `auto`, `info`, `remove`, for operators |

**Still to be built:** the jar.

**Left out:** `give`, since it leaves nothing. A floating guardian, since its bog is open; [what stands in the way of one](../../../suite/instinct/docs/not-built.md#the-way-and-the-area) is on Instinct's list.

**Mended in the drawn tree,** which has only run in text so far:

- **It would never wake under the open sky.** It waits for light below 4, and the darkest night there reads exactly 4. It wakes at 5 or less and goes at 8 or more, so a lamp-lit path keeps it away.
- **It would hardly wait.** It stopped for one who is 12 blocks behind, and forgot them at 16. Once it leads, it keeps them to 32 blocks.
- **It would wait for ever for one who stands still,** since it is never more than 6 blocks ahead of them. Now it also flickers once it has come to a stop, and gives up after 300 ticks.
- **It would look for its places too late.** That takes 6 to 18 seconds on a server with the pack, and whoever walks past is gone by then. One that takes notice tonight now looks as soon as it is awake.
- **It gives nothing.** Its good end is the place itself.
- **It ignores being hit.** A blow makes it go out, and its kindness starts again from nothing.

## Choices Made Here

Told, not asked. Any of them can be overruled:

- **With no find near, it only drifts.** If it led to the mud wherever there is no chest, whoever knows the land would know the end. So it needs both, and picks between them.
- **Nothing gives it away.** The end is chosen in secret, both lie about equally far off (16 to 48 blocks, by `near` and `within`), and until the light goes out it does all things alike.
- **It looks only inside its own bog,** 48 blocks round its home, and only on land that is loaded.
- **What it leads to:** a chest or a barrel that the world made and nobody has opened, never a player's; or a building on a list of ours. Neither far under the ground.
- **Its colour hangs on the creature itself** (its fixed ID), so every player sees the same one, and nothing more is saved.
- **Kindness belongs to the creature,** not to a player: help from one traveller serves the next.
- **A few in one bog, each for itself.** No group.
- **Nobody in creative is led,** as with every creature on Instinct: test it in survival.
- **It never appears by itself** until the author says so: only by `/sheerie` or a test.

## Open for the Author

**Does it heed [wards](wards.md)?** Each of the pack's own creatures says so for itself. **Proposed: yes.**

- **It guards nothing.** A guardian doesn't heed them, since a ward would switch off what it is there for. A Sheerie that stays away from one village leaves the rest of the bog as it was.
- **It already keeps away from people's light,** so a ward says the same thing on purpose.
- **Nobody loses it by chance:** a ward keeps away only what its tokens name, and no token names the Sheerie. Which one should, if any, is a second choice, and can wait.
- **Against it:** it harms nobody, so there is little to be protected from.

It matters only once Sheeries appear by themselves. Until the author has chosen, its file says nothing of it.

**Where do they appear by themselves, once they do?** One leads only with a find and deep mud 16 to 48 blocks off ([why finds are rare](#risks)). The figures are worked out from how far apart the buildings are laid, at the most; nothing is measured, and the mud isn't counted.

| | What | Can lead |
|---|---|---|
| **A** (pick) | A few round each such building, and a few more anywhere in the bog that only drift | those at a building; the others nearly never |
| **B** | As A, and the bogs get a small ruin of their own with a chest, every 128 to 192 blocks | those at a building, and 20 to 45% of the others |
| **C** | Only round such buildings | nearly all; the rest of the bog stays dark |
| **D** | Anywhere in the bog | 4 to 8% |

**A fits what was decided,** that most only drift and shine, and needs nothing built in the world. **B is the better bog,** but the ruin is a building for the author to make; it can follow A at any time. C tells a traveller that a light means a building near by. D makes the leading so rare that most players would never see it.

## Steps

One pull request each, and each useful alone.

| | What | Tested by | |
|---|---|---|---|
| **1** | Instinct: flying | 14 unit tests on drawn land; server rows `way-flies` and `way-flies-area`; its time in a tick | done, 0.33.0 |
| **2** | Instinct: `spot`, `find`, `float_ahead`, `glow` | server rows `spot`, `find` and `leads` | done, 0.34.0 |
| **3** | The Sheerie in the pack, with placeholder looks and `/sheerie` | Its six stories in text (`prototypes/sheerie/stories`); test M13 on a server with the pack: it leads a stand-in player kindly, waits, and leads slyly, alike until the end, and harms nobody; one hidden client with pictures (`prototypes/performance/scenes/sheerie.txt`) | done; needs Instinct 0.34.0 |
| **4** | The jar | One test in the pack: caught, set down, let out, and it is the same one with its colour and memory. With one planted fault: it is not there twice | next |

At the end this page becomes a `spec`, and the author's test list gets one short pass (letters GGG).

## Risks

- **A bog is open ground, so most ways through the air are straight.** What is hard is a roof of mangrove, where the search may look at many places. It has a limit, and then goes to the nearest place it found.
- **Few places in a bog have a find near by.** Of the 164 kinds of building in the pack's jars only seven can stand above ground in a bog of the overworld. Five are on its list: the swamp hut, two kinds of ruined portal, Terralith's witch hut and the bog trial. A swamp village and a road sign are not (read on 2026-12-30). Each kind has at most one in 430 to 640 blocks square, and 48 blocks round a random place cover 2 to 4% of that. So a Sheerie put anywhere would nearly always only drift. **When it is to appear by itself, it should be put near such a building;** or the bogs get more small finds of their own.
- **By day it is hidden, not gone.** It can't be hurt then, but a crosshair can still rest on it.
- **A player may learn the land:** who has opened every chest near by knows that only ruins and mud are left.
- **Light on the ground** comes from LambDynamicLights, which is in the pack and takes one file for each kind of creature. Its own files give a kind one fixed brightness. It can ask for a flag that every creature has, so the Sheerie carries the one for sprinting while it shines, on the player's computer only.
- **The jar of Supplementaries** takes a creature that a data file names. That it keeps the creature's ID and memory is not tried.

## Art and Sound

The author's own, at the end. Until then a placeholder stands at each path, drawn or written by a script. All under `minecraft/kubejs/assets/faetouched/`:

| File | What |
|---|---|
| `geo/entity/sheerie.geo.json` | the model: placeholder, a small core in a wider shell |
| `animations/entity/sheerie.animation.json` | `idle` (loops), `bob` (30 ticks), `wink` (40 ticks), `dark` (nothing to be seen) |
| `textures/entity/sheerie_gold.png`, `sheerie_green.png`, `sheerie_blue.png`, `sheerie_violet.png` | one for each colour; the names and the number are placeholders |
| `sounds/entity/sheerie/beckon.ogg`, `wink.ogg` | not there yet: a chime of amethyst and a candle going out, both the game's, stand in for them |

## Sources

- The drawn tree, its body and its story: `prototypes/state-tree/wisp.tree.json`, `wisp.body.json`, `stories/wisp-leads-kindly.json`.
- What the code did on 2026-12-30 at Instinct 0.32.0: `Tasks`, `Senses`, `Aspects`, `Life`, `Stands`, `Keeper`, `Cubes` and `Floors` in `suite/instinct/src/main/java/`; what it refuses is in [its list](../../../suite/instinct/docs/not-built.md).
- Night light: `Level.updateSkyBrightness` takes at most 11 from the sky's 15 (Minecraft 1.21.1 source).
- LambDynamicLights 4.8.12 and Supplementaries 4.1.8: the data files in their jars, read and not tried.
- Folklore: [Celtic and British creatures](../folklore/creatures-celtic-british.md).
