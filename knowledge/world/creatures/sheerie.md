---
title: "The Sheerie: a Light in the Bog"
summary: "Design of the second creature on Instinct: a floating marsh light that leads travellers, what of it exists, what is to be built, tests and art."
kind: proposal
status: draft
updated: 2026-12-30
date: 2026-12-30
depends_on:
  - suite/instinct/docs/index.md
  - suite/instinct/docs/not-built.md
  - knowledge/world/creatures/custom-mob-engineering.md
relates_to:
  - knowledge/world/creatures/candidates.md
  - knowledge/world/creatures/guardians.md
  - knowledge/world/creatures/leshy-design.md
---

# The Sheerie

> **Status: a proposal. Nothing is built, and the [eight questions](#questions-for-the-author) are open.** Every number, look and sound here is a placeholder.

The second creature with an [Instinct](../../../suite/instinct/docs/index.md) tree. [Instinct's design](../../archive/proposals/state-tree.md) chose a wisp for this, because it is so unlike the Leshy, and [drew its tree](../../../prototypes/state-tree/wisp.tree.json). The author's cast has that creature under another name ([their notes](../../../reference/research/2026-12-14-author-cast-and-places.md)):

> "Sheerie - ambient bog light mobs. Can be captured in a jar. Come in multiple colors. Drop nothing when killed."

The Sheerie of folklore are wandering lights that lead travellers astray in bogs. So this page joins the two: the author's four lines stand, and the leading comes from the wisp.

## What a Player Sees

1. **By night, small lights drift over the bog,** each in one of several colours. By day there are none.
2. **Come near, and one may take notice.** It bobs, brightens, and floats off, always a few blocks ahead.
3. **It waits for you.** Fall behind and it stops and flickers. Stay away too long and it gives up. Step right up to it and it winks out.
4. **It means well or it doesn't,** by chance. A kind one leads to a dry spot, circles over it and leaves something small. A sly one leads into the bog, and goes out.
5. **It grows kinder** with each traveller it has led well.
6. **It never hurts anybody.** Hit it, and it goes out and stays wary; kill it, and it drops nothing.
7. **It can be caught in a jar,** and shines there.

**The [six points](custom-mob-engineering.md#the-6-point-engagement-checklist):** its verb is to lead; what warns you is how it moves (question 5); its service is the find, or the lamp; its place is the bog by night; the better answer is to follow and not to kill; and four small behaviours stack up. None is missing.

## Why This One

| | **Sheerie** (pick) | **Spriggan** | **Sluagh** |
|---|---|---|---|
| In the author's words | "ambient bog light mobs" | "treeant-like mobs that guard ruin entrances in forests" | "flock of spectres on a full moon [...] Phase through blocks. Aggro as a pack" |
| **Behaviour** | Much that is new: chance, waiting for somebody, a memory that changes what it does, no fight at all | Little: it warns, hunts, strikes and goes home, as the Leshy does | Some: only under open sky, and only on one night |
| **Way-finding** | A way through the air, which every later flyer needs | Nothing new: it walks, with a smaller body | None: what goes through walls needs no way |
| **Senses** | Places near by, light, and how far somebody lags | The Leshy's | The moon and open sky, by rules that exist |
| **Guarding** | It keeps to its bog. As a guardian only by command, in a test | **The best proof:** a guard by nature | None |
| **Groups** | None | None | The best proof, and it needs flocking first |
| **Missing in the code** | Flying, `spot`, `float_ahead`, `glow`, `give` | Nothing but its files | Flying, flocking, and a strike in the air |
| **Art** (a guess) | Least: a ball of light, three clips | Most: a model with limbs, some eight clips | A flying figure, some five clips |

**The Sheerie, since it proves the most and needs the least art.** What it proves badly is guarding: a creature that harms nobody is no boss. A Spriggan would close that gap as the third creature, with almost no code. The Sluagh and the Pixies come after, on the flying that the Sheerie brings.

## What Exists and What Is Built

**Exists, and is used as it is:** states, doors, choice by odds, memory and saving; `player_near`, `distance`, `light`, `since_hurt`, `home`; `play` and `face`; `untouchable`; the `area` that holds it to its bog; `/instinct show` and `info`. The hound is the pattern for the pack's side: a body by EntityJS, its behaviour in data files.

**To be built in Instinct,** all of it for any creature:

| What | How |
|---|---|
| **Flying**, a `fly` in the body file's `way` | `go_to` and `wander` through the air: straight where the whole body fits, else a search through free space on the land's cubes that walkers already use. Its height over ground or water, up and down slowly, never into what harms, never past its area's edge. Out of the same sum of time as every other look. The creature carries itself: no gravity and nothing of the game's own flyers |
| **`spot`** | A place near by where a Heddle condition holds. It looks at a few places a tick, spread over the ground around it, and keeps the one it found while that still holds. Looking through all of 48 blocks at once would stop the server |
| **`float_ahead`** | Goes along the way to a place, never more than so many blocks ahead of somebody |
| **`glow`** | 0 to 15, told to every client beside the clip. The pack's script draws it, and at 0 draws nothing |
| **`give`** | Runs one Heddle outcome for somebody. What the gift is, is a pack file's |
| **A floating guardian** | A guardian that never touches the ground never counts as [standing well](../../../suite/instinct/docs/guardians.md). It would come back at home on the ground, or be taken away over deep water and its land opened. For one that flies, any free place in its area is to count |

**To be built in the pack:** the entity `faetouched:sheerie`, its tree and body file, `/sheerie` for operators, its colours, the jar, and what a gift is.

**Mended in the drawn tree,** which has only run in text so far:

- **It would never wake under the open sky.** It waits for light below 4, and the darkest night there reads exactly 4. It wakes at 5 or less and goes at 8 or more, so a lamp-lit path keeps it away.
- **It would hardly wait.** It stops for one who is 12 blocks behind, and forgets them at 16. Once it leads, it keeps them to 32 blocks.
- **It needs a good and a bad place at once** before it offers anything. It is to choose among those there are.
- **It ignores being hit.** A blow makes it go out, and its kindness starts again from nothing.

## Choices Made Here

Told, not asked. Any of them can be overruled:

- **Its colour hangs on the creature itself** (its fixed ID), so every player sees the same one, and nothing more is saved.
- **Kindness belongs to the creature,** not to a player: help from one traveller serves the next.
- **A few in one bog, each for itself.** No group.
- **Nobody in creative is led,** as with every creature on Instinct: test it in survival.
- **It never appears by itself** until the author says so: only by `/sheerie` or a test.

## Steps

One pull request each, and each useful alone.

| | What | Tested by | Waits for |
|---|---|---|---|
| **1** | Instinct: flying | Unit tests on drawn land (over a wall, through a gap, up a shaft, round what harms, no way out of a closed room). Server rows: it comes over a wall without touching the ground; it stays inside its area; its time in a tick | nothing |
| **2** | Instinct: `spot`, `glow`, `give`, `float_ahead` | One server row each. For `spot`: it finds the one place there is, and drops it once that is gone | nothing |
| **3** | The Sheerie in the pack, with placeholder looks and `/sheerie` | Its stories in text, one for each numbered line above that its tree plays; one test in the pack: it leads a stand-in player kindly, waits, gives, and leads slyly; one hidden client with a picture | questions 1 to 5, and 8 |
| **4** | Instinct: a floating guardian | One server row: set by command over water, unloaded, it is back in the air and its land is still locked. With one planted fault, since it touches a saved record | nothing; question 7 decides whether the pack uses it |
| **5** | The jar | One test in the pack: caught, set down, let out, and it is the same one with its colour and memory. With one planted fault: it is not there twice | question 6 |

**No timing pair but for step 1,** the one that runs every tick. At the end: this page becomes a `spec`, and the author's test list gets one short pass.

## Risks

- **A bog is open ground, so most ways through the air are straight.** What is hard is a roof of mangrove, where the search may look at many places. It has a limit, and then goes to the nearest place it found.
- **A bad place may not be there.** Which blocks count as bog is a list in the pack (mud, peat, quicksand, shallow water), and a biome may have none of them. Then it leads kindly or only drifts.
- **Light on the ground** would come from LambDynamicLights, which is in the pack and takes one file for each kind of creature. Its own files give a kind one fixed brightness. Whether it can go dark with the creature is not known yet.
- **The jar of Supplementaries,** if question 6 picks it, takes a creature that a data file names. That it keeps the creature's ID and memory is not tried.

## Art and Sound

The author's own, at the end. Until then a placeholder stands at each path, drawn or written by a script. All under `minecraft/kubejs/assets/faetouched/`:

| File | What |
|---|---|
| `geo/entity/sheerie.geo.json` | the model: placeholder, a small core in a wider shell |
| `animations/entity/sheerie.animation.json` | `idle` (loops), `bob` (30 ticks), `wink` (40 ticks), and by question 5 a second way to float |
| `textures/entity/sheerie_gold.png`, `sheerie_green.png`, `sheerie_blue.png`, `sheerie_violet.png` | one for each colour; the names and the number are placeholders |
| `sounds/entity/sheerie/beckon.ogg`, `wink.ogg`, `gift.ogg` | the placeholder is a sound of the game's |

## Questions for the Author

The first option is the pick each time.

1. **Is the marsh light that leads people your Sheerie?** A: yes, one creature. B: no, two creatures, and this one gets another name.
2. **How often does one lead you?** A: most only drift, and now and then one offers. B: every one that notices you. C: never, they are only there to look at.
3. **What is the bad end?** A: you stand in deep mud and it goes out. B: it leads you into bad marsh gas, which hurts. C: only a long way round for nothing.
4. **What is at the good end?** A: it finds a dry spot in the bog and leaves something small there. B: it only leads to things that are in the world already, such as a chest or a ruin.
5. **Can you tell a kind one from a sly one?** A: yes, by watching how it moves. B: no. C: at once, by its colour.
6. **Which jar catches it?** A: the glass jar that the pack already has, set down as a lamp and opened to let it go. B: a jar of our own, which needs its own art.
7. **Is its bog locked against building, as the Leshy's forest is?** A: no, it only never leaves it. B: yes, until it has led somebody well.
8. **Does it light the ground around it?** A: yes, softly. B: no, only it shines.

## Sources

- The drawn tree, its body and its story: `prototypes/state-tree/wisp.tree.json`, `wisp.body.json`, `stories/wisp-leads-kindly.json`.
- What the code does today, read on 2026-12-30 at Instinct 0.32.0: `Tasks`, `Senses`, `Aspects`, `Life`, `Stands`, `Keeper`, `Cubes` and `Floors` in `suite/instinct/src/main/java/`; what it refuses is in [its list](../../../suite/instinct/docs/not-built.md).
- Night light: `Level.updateSkyBrightness` takes at most 11 from the sky's 15 (Minecraft 1.21.1 source).
- LambDynamicLights 4.8.12 and Supplementaries 4.1.8: the data files in their jars, read and not tried.
- Folklore: [Celtic and British creatures](../folklore/creatures-celtic-british.md).
