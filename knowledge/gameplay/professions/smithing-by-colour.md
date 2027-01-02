---
title: Smithing by Colour (Bloomery, Anvil, Quench, Tempering)
summary: Design for smithing read by the metal's glow, in four hands-on steps at small stations, with the hot piece keeping its own heat and history.
kind: proposal
status: draft
date: 2026-12-22
updated: 2027-01-01
depends_on:
  - suite/stint/docs/architecture.md
  - suite/anneal/docs/architecture.md
  - suite/anneal/docs/patterns.md
  - suite/handandhearth/docs/board.md
relates_to:
  - knowledge/gameplay/professions/grades-by-craft.md
  - knowledge/gameplay/professions/bloomery.md
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/gameplay/professions/vein-by-ear.md
  - knowledge/gameplay/suite-roadmap/haft-and-helm.md
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - knowledge/gameplay/suite-roadmap/station-contract.md
---

# Smithing by Colour

A smith reads heat by eye. Ore becomes a tempered blade in four acts ([issue 53](https://github.com/acemagex/Faetouched/issues/53)): the **bloomery**, the **anvil**, the **quench** and **tempering**. **Bog iron goes through all four, hardening and tempering included; steel later reaches a higher best** (the author, 2026-12-23). The bloomery gives **a raw lump that is hammered clean first**, one more step before the blade (the author, 2026-12-24). Welding, grinding, hafting and casting are outside this design.

**Every figure and sound here is a placeholder.** All four stations are built, and a blade, a pickaxe head and an axe head go from ore to tempered; how they work and every file format are in [Anneal's docs](../../../suite/anneal/docs/index.md).

## The Idea That Holds It Together

**The hot piece carries its own heat and history:** its temperature and when that was true, the blows it has taken, its heats, and its faults. Its colour now is worked out from the time passed, the same way for every player.

So **each visit to a station is one short stint**, and the piece in the player's hand joins them up. A smith can stop between any two acts, log out, or hand the piece to someone else. No stint has to stretch over two blocks.

| Colour | Degrees | Meaning |
|---|---|---|
| Black | Under 600 | Cold |
| Dark red | 600 to 780 | Too cold to work |
| Cherry | 780 to 850 | Right for the quench |
| Orange | 850 to 1,000 | Workable |
| Yellow | 1,000 to 1,150 | Best to work |
| White, sparking | Over 1,150 | Burning |

In still air a piece loses heat fast while bright and slowly while dull: yellow to cherry takes about 8 seconds.

## The Four Acts

**1. Bloomery.** The player lays fuel and ore in turn, up to four layers of ore, and lights it. Each pull of the bellows raises the flame's heat, which sinks again by itself. The smith keeps the flame **yellow** until the iron has formed, about 85 seconds for a full charge: too dull and no iron forms, white and the iron burns. Each layer done changes how the next one draws, so a steady beat does not do, and **good fuel burns steadier** than poor fuel. The share of time held in the band sets the iron's **Purity**, and each layer comes out as a hot raw lump. Its rules are in [The Bloomery](bloomery.md), and how it works in [Anneal's page](../../../suite/anneal/docs/bloomery.md).

**2. Anvil.** The piece is heated on the forge hearth, carried over and struck with a hammer.
- What comes from the bloomery is a raw lump: about 6 blows clean it, and it is an iron blank then, still on the anvil and still hot.
- **A pattern says what the blank becomes** ([below](#what-it-becomes-a-pattern)).
- A blow cools it by 20 degrees. A yellow piece takes about 7 blows before it is dull; one drawn just short of white takes 9.
- The blade needs 18 blows, so a careful smith takes 3 heats and a bold one 2. **Fewer heats make a better piece.**
- A blow on dull metal shapes nothing and leaves a crack. Heating it white burns it.
- The hearth alone stops at orange. The bellows take it to yellow, and past it. A piece forgotten there never burns.

**3. Quench.** The smith holds the piece over the trough, waits for **cherry**, then holds right-click and draws it straight down a line within a second.
- **Colour** at the plunge sets hardness: too bright cracks it, too dull leaves it soft.
- **Straightness** sets warp.
- **Fluid** is a choice. Water is hard and strict about colour. Oil is a little softer and forgiving.

**4. Tempering.** A hard piece laid on the forge hearth lies beside the fire, its back to it, and the bellows do not reach it. Colours run from the back to the edge: straw, bronze, purple, blue, each about 2 seconds at the edge. The smith lifts it when the wanted one arrives, and the blade is finished. Straw is hard and brittle; blue is tough and soft. **None is a mistake.** Past blue the hardness is gone, and it goes back to the quench.

## What It Becomes: A Pattern

**The smith chooses by a pattern** (the author, 2027-01-01), a flat wooden shape of the thing. Two ways to pick one, both wanted: **use it from the hand, or hang it on a board beside the anvil and pick it there.**

- **From the hand:** use the anvil with the pattern, and it stands at the anvil's foot for all to see. With none there a blank can't be struck, and the hammer does no harm. The first good blow on the clean blank decides ([every rule](../../../suite/anneal/docs/patterns.md)).
- **From the board,** Hand and Hearth's [`handandhearth:pattern_board`](../../../suite/handandhearth/docs/board.md), on a wall or on its own feet, with pegs for six patterns. A click on one picks it for the nearest anvil within 3 blocks, and a pale copy leans at the anvil's foot. What is picked there, or laid by hand, last counts, and a pattern is never used up.

| Pattern | The blank becomes |
|---|---|
| `anneal:blade_pattern` | `anneal:plain_blade`, which fits the test sword |
| `faetouched:pattern_pickaxe_head` | `faetouched:haft_pickaxe_head` |
| `faetouched:pattern_axe_head` | `faetouched:haft_axe_head` |

All three take the same blows, quench and tempering, and carry the same grades. **Their recipes are placeholders,** a few wooden slabs and a piece of charcoal to draw with, and so is the board's, planks and two sticks (`minecraft/kubejs/server_scripts/faetouched_smithing.js`); so are their pictures.

**To add one:** the item in `startup_scripts/faetouched_smithing.js`, its name, model and picture, a recipe, and a work file beside `minecraft/kubejs/data/faetouched/anneal/work/axe_head.json`.

## Good and Bad Results

| Property | Set by | Values |
|---|---|---|
| `Purity` | Bloomery | 0 to 100%. It sets the best `Forging` the piece can reach |
| `Forging` | Heats, cracks, burns, hardness and warp | 0 to 100%, a share of the best its metal gives: 60% for iron with no Purity, 85% for pure iron, and more for steel later (placeholders). So a small mistake shows on any metal |
| `Temper` | Tempering | untempered, straw, bronze, purple, blue. An untempered piece is not finished yet, so no smith's blade is that; it is the value of a blade that carries none |

**A bad smith can lose metal** (the author, 2026-12-22). Small mistakes only make a poorer piece; burning it or cracking it badly enough destroys some or all of it. How badly is a placeholder: the first build sets a clear limit, shows the danger before it is reached, and never takes metal for a crash, a logout or a full inventory. What they do in use is in [Grades by Craft](grades-by-craft.md).

**Colour is never the only sign.** A blow on good metal clangs and on dull metal clacks, white metal spits sparks, and the piece's tooltip names its colour.

## Stations

Four single blocks: **bloomery**, **forge hearth** (heats for the anvil and tempers), **smith's anvil**, **quench trough**. Each holds its piece itself. The game's own anvil opens a menu on right-click, so it cannot be used.

**Lifting a half-worked piece off** (the author, 2026-12-23): sneak and right click the station with an empty main hand. The piece comes off still half worked and goes on from there on any station. The gesture is the same at every station of the pack. On the anvil, and on the hearth's top, a plain right click lifts the piece too, because there it is part of every heat, with the hammer in hand.

**Fuel** (the author, 2026-12-23): hoppers and other machines may feed fuel into a forge or hearth at any time, also while a player works at it by hand. The bloomery and the hearth take fuel from every side. The hearth uses it only while a piece lies there, and out of fuel the piece cools ([how it works](../../../suite/anneal/docs/hearth.md)).

Smithing is a suite mod of its own, **Anneal** (`anneal`), named by the author on 2026-12-22. [Hand and Hearth](../suite-roadmap/hand-and-hearth.md) is not needed: it later adds only what runs unattended.

## What It Uses and What Is Missing

**Uses:** Stint's sequences and `stint:trace` (the plunge line); Heddle's picks and props; Qualia for the three properties.

**The mod brings:** the heat rule, the piece and its stored history, the four blocks, step types for striking and the plunge, and one drawer for a glowing piece. Heddle's props have no tint and no glow, so the mod draws the piece itself, in the block and in the hand.

**Needed from others:**

1. **Single-block targets:** Heddle has them (`heddle:block`), and the anvil and the trough use one.
2. **Results from a station.** Because the block keeps the piece and the strike step writes to it, the anvil does not wait for Stint's planned item outputs. The bloomery needs none either: it is no Stint visit, so that two can work it and leaving costs nothing.

## Smallest Version First

**The anvil and the forge hearth, with one test blade.** It proves the glow, the cooling, the blows and the count of heats, which everything else rests on. The quench and tempering follow it, then the bloomery. All three parts are built (`/anneal setup` places the stations); what the grades do in use is in [Grades by Craft](grades-by-craft.md).

## Tests Without the Author

- **Heat rule (JUnit):** cooling over one long gap equals many short ones; blows a heat; no burning on an unattended hearth.
- **Two scripted smiths:** a careful one finishes in 2 or 3 heats with high Forging; one striking at random does not.
- **Server rows:** a hot piece through logout, chunk unload and restart; dropped, traded, or put in a chest; two players at one anvil; the block broken with a piece on it; nothing lost or doubled.
- **Client and server agree** on the colour at the same moment.

**Only the author can judge:** whether the colours can be told apart by day, in a dark forge and under shaders; whether the pace feels hurried; whether the plunge feels like a plunge.

## Sounds and Art Needed

Anneal ships its own assets, under `suite/anneal/src/main/resources/assets/anneal/`. The files for the hearth, the anvil, the trough, the hammer and the blade are listed in [its architecture page](../../../suite/anneal/docs/architecture.md), and the bloomery's on [its own](../../../suite/anneal/docs/bloomery.md#art-and-sound-files), with what stands in for each. Still to come:

- **Model:** `models/item/tongs.json`.
- **The pack's patterns,** scripted placeholders now, in `minecraft/kubejs/assets/faetouched/textures/item/`: `pattern_pickaxe_head.png`, `pattern_axe_head.png`. They have to be told apart from three blocks away.

Inputs already in the pack: `minecraft:raw_iron`, `minecraft:charcoal`, water, and `createdieselgenerators:plant_oil`.

## Questions for the Author

1. **Does a second player strike?** Default: not together, but anyone may take over a piece.
