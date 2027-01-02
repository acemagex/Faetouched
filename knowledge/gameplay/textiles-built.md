---
title: Textiles as Built (Flax, Wool, Thistledown)
summary: "Flax, wool and thistledown as the game has them: every step by hand and by machine from the raw stuff to the cloth, and what decides grade and quality."
kind: spec
status: active
updated: 2027-01-01
covers:
  - minecraft/kubejs/startup_scripts/faetouched_textiles.js
  - minecraft/kubejs/server_scripts/faetouched_textiles.js
  - minecraft/kubejs/server_scripts/faetouched_textile_machines.js
  - minecraft/kubejs/server_scripts/faetouched_thistledown.js
  - minecraft/kubejs/data/faetouched/thistledown.json
  - minecraft/kubejs/data/faetouched/textile_machines.json
  - minecraft/kubejs/data/faetouched/handandhearth/**
depends_on:
  - knowledge/gameplay/textiles.md
relates_to:
  - knowledge/gameplay/textiles-moon-silk.md
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - knowledge/gameplay/gases/reactions.md
---

# Textiles as Built (Flax, Wool, Thistledown)

What the game has of the author's [textile design](textiles.md); [moon silk](textiles-moon-silk.md) and [sea silk](textiles-sea-silk.md) have pages of their own. Goods, numbers and pictures are placeholders. **Grade** is the fibre itself, **quality** is the work, each poor, plain or fine, and the weakest step counts.

## Flax by Hand (Built)

Placeholder content on [Hand and Hearth](suite-roadmap/hand-and-hearth.md) stations (it needs 0.8.1). Every number is a line of a file in `minecraft/kubejs/data/faetouched/handandhearth/`; test `TX1` plays the chain up to the cloth, and `TX2` the bleaching.

| Step | Station | What the player does | What decides |
|---|---|---|---|
| Retting, slow | Retting frame, under water | Lays up to 8 stalks, each with its own time | Rets for 1 day, then **grade** by when it is lifted: plain, fine after 5 more minutes, poor after 10 |
| Retting, faster | Retting vat | 4 stalks for each time over, up to 8, in one bucket of water | The same in half a day. Under a lid the gas stays in and the batch fouls |
| Scutching | Scutching board | Works the blade | **Quality** by the blows: poor from 8, plain from 12, fine from 16; at 19 the fibre breaks to tow |
| Hackling | Hackle | Pulls the stalks through the teeth | Two long fibres, then one tow. Half combed (6 pulls) is plain at most, 12 keep the quality |
| Spinning | Spinning wheel | Turns the wheel | **Grain** by when it is taken off: coarse, plain, fine, snapped. Tow makes coarse thread alone |
| Weaving | Create deployer and press | A warp thread and three more | The weakest thread counts, for grade, quality and grain |
| Bleaching | The ground | Lays up to 8 linens out, and lifts them with shears | 24 seconds for each linen in the heap, with glimmermist over them, open sky and daylight, turn **colour** from raw to white, and the heap lies white. The rest stays as it was |

- **Eight layers** of any fibre make a heap on the ground, lifted with shears.
- **The mist fades** in the same daylight that bleaches (rule `R35` of [Gases Reactions](gases/reactions.md)): eight layers (one bucket) last about 24 seconds, so a cloth costs about one bucket, alone or in a heap (the author, 2027-01-01). While the mist is gone the linen waits and loses nothing.
- **Flax itself** is Supplementaries' wild flax and its seeds. The plant sets no grade yet: retting alone does.
- **Glimmermist rises,** so it leaves an open meadow, and then far more of it is needed. Clear glass right over the mist holds it in and lets the sky through.
- **Colour** is a third scale on the one linen item (`textile_colour`), where the vat's dyes can follow.
- **As a lining,** linen makes a doublet dry fast, and wears by the weaker of its grade and quality ([Haft and Helm](../technical/suite-bridges/suite-haftandhelm.md#the-garments)).
- **Rotten stalks** are what a fouled or broken batch leaves. Three make one bone meal.

## Flax by Machine (Built)

A **scutcher** and a **hackler** on [Multiblocked2](factories.md), on placeholder goods. Every number is in `minecraft/kubejs/data/faetouched/textile_machines.json`; test `TX3` runs them with nobody near.

- **The frame** is the same for both, 3 wide, 2 deep and 2 high: the controller at the front between two fillers, two more fillers behind it, and over it a drum on a Create shaft that runs from side to side. The rest is andesite casing.
- **Work:** stalks go in at the controller, by hand, hopper or chute. The drum needs 32 RPM and works faster the faster it turns.
- **What comes out** goes to whatever stands right behind the machine: a chest, or the next machine's controller. With nothing there it lies down as a heap, eight layers at most, and then the machine waits.
- **Grade** stays the fibre's. **Quality** is plain at best with plain fillers and fine with a full set of brass ones, and a hackler never betters the stalk it was given. Tow is poor, as by hand.
- **When it stands still,** a click with an empty hand says why: what is missing from the frame, a shaft that is still or too slow, no room behind it. A sneaking click takes out what is in it.

## Wool (Built)

On flax's own stations and machines, with placeholder numbers beside flax's. Tests: `TX4` from the sheep to the thread and the bleaching, `TX1` the loom, `TX3` the hackler.

| Step | Where | What decides |
|---|---|---|
| Breeding | Sheep | A sheep's fleece has the **grade**, and its wool shows it: finer wool has the fuller colour (white wool gets whiter, poor white wool is cream), and fine wool stands out a pixel further. In the wild one in twenty is fine, the rest plain. A lamb has one parent's; of five, one is a step finer. Of the other four, one in eight is a step poorer |
| Shearing | Shears, by hand or deployer | The wool has the sheep's grade. A dispenser's shears and a killed sheep give plain wool |
| Washing | A Create fan through water | White wool comes clean and keeps its grade; one in four leaves **lanolin**. Dyed wool only turns white, so it is washed twice |
| Combing | Hackle | **Quality** by the pulls: poor from 8, plain from 12, fine from 16; at 19 it tears to noils. Two combed wool, then one tuft of noils |
| Combing | Hackler | As its fillers allow: plain, or fine with brass |
| Spinning, weaving, bleaching | As flax | Noils are wool's tow: coarse thread alone |

- **Quality starts at the combing:** wool has no scutching, so nothing before it counts.
- **A heap holds one material.** A machine that finds flax lying behind it waits with its wool.
- **As a lining,** wool cloth stops what plain wool does, and wears by the weaker of its grade and quality.

## Thistledown (Built)

Placeholder numbers in `minecraft/kubejs/data/faetouched/thistledown.json`; test `TX5` plays it from the seed to the silk.

| Step | Where | What decides |
|---|---|---|
| Seeds | Wild thistles, one or two each. They stand in small patches in meadows, flower fields, highlands and windswept hills (biome tag `faetouched:wild_thistle_lands`) | Only land made after they came has them |
| Growing | Farmland, in light of 9 or more | Four stages in still air, on wet ground twice as fast. A ripe plant left standing turns **silver** |
| Blowing | A Create fan, pushing or pulling | A ripe thistle gives 2 layers (250 mB) of plain down, a silvered one of fine down: that is the **grade**. Both are young again |
| Collecting | Gas collector, under a roof | Plain down mixed into fine makes it plain sooner or later |
| Weaving | Create spout and press, three times over | A linen thread is the warp, 750 mB of down the weft. The weaker of the two gives the grade; quality and grain are the thread's |

- **In the wind a growing thistle withers,** and bone meal there kills it too. So the fan stands still until the bed is ripe: a clutch and a lever will do.
- **A nozzle** on the fan scatters the wind, and then it neither sheds nor withers.
- **With no room** for its down a plant keeps it.
- **As a lining,** the silk softens a fall.
