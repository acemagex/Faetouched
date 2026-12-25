---
title: "Anneal's Bloomery: Flame, Charge & Fuel"
summary: "How the bloomery steps its flame and charge, what each click and each machine does, when a layer can be lost, and what stands in for its art and sounds."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/anneal/src/main/java/dev/acemagex/anneal/rules/Burn.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/rules/Charge.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/rules/Bloomery.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/station/Bloomery*.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/station/FuelSlot.java
depends_on:
  - suite/anneal/docs/architecture.md
---

# Anneal's Bloomery

`anneal:bloomery` turns ore into hot pieces. The smith lays in fuel and ore, lights it, and holds its flame at the last colour before the metal burns: yellow for iron. Its fire is the [bloomery file](data-formats.md#a-bloomery) named as the block is; each ore has a [charge file](data-formats.md#a-charge).

## The Flame

`Burn.step` moves the fire one tick on, and `Burn.pulled` is one pull of the bellows. Both are plain Java with no game class.

- **The fire alone** stands at `steady`, plus or minus up to `wander` for the layer in the flame (`Charge.draught`). What a layer draws comes from the charge's own seed, so lighting it again draws nothing new. However hot a file makes it, the fire alone stays 20 degrees under the colour that forms metal.
- **The fuel** lets the flame drift up and down, by up to its `drift` (`Charge.drift`): from one height to the next in two seconds, slowly enough to answer; only as the next fuel catches does it go over to that one's drift at once. The better the fuel, the less. The [fuel files](data-formats.md#a-fuel) name charcoal and coal; on any other fuel it drifts as far as the furnace's own `drift`. What burns now counts, not what lies in the slot. In a simulation with the shipped numbers (`node prototypes/smithing/bloomery-burn.js`) a smith who watches gets a Purity of 81 to 96 on charcoal and 74 to 88 on a fuel no file names.
- **No fuel is too wild:** the flame drifts no lower than where a key held down still burns every layer away (`Bloomery.low`; 767 degrees for iron in the shipped furnace). So bad fuel is no way to smelt without watching.
- **A pull** adds `pull`, up to `most` in all, and that sinks again by itself. A layer that forms or burns away takes `sink` from the flame.
- **In the right colour** the layer in the flame forms. Too dull, slag gets in, once there is any metal. Too hot, the metal burns and nothing forms.
- **Purity** is the ticks in the right colour out of all that counted, in percent: one figure for the whole charge.

**The bloomery ticks on the server only while it is lit.** It is saved and sent when something happens to it: a pull, a layer, a fuel. Whoever has it, a client or a chunk that was unloaded, steps on from there to the same flame. A charge nobody works at **rests** after `rest` ticks under the right colour: from then on nothing counts, no fuel is used, and catching up stops there. One copied from a world whose clock is ahead goes on from the moment it is placed.

## What a Click Does

What the main hand holds decides. The off hand is not asked.

| Main hand | The furnace | A click |
|---|---|---|
| Fuel | Any | Lays one in. By hand only what stacks, or leaves something behind as a bucket of lava does: a bow burns too, and is not lost to a slip |
| Ore | Not lit, no pieces in it | Lays a layer on, if there is fuel enough for it and every layer under it |
| A half-smelted charge | Empty but for fuel | Lays it in |
| Flint and steel, or anything that lights a fire | Ore or a charge in it | Lights it |
| Anything else | Lit | Pulls the bellows |
| Anything else | Pieces in it | Lifts them out, as many as there is room for |
| Empty, sneaking | Any | Lifts out what comes next: the pieces; or the charge, half smelted, as one item; or the ore; or the fuel |

- What it refuses stays in the hand, and a line says why (`BloomeryEntity.Laid`).
- **A key held down goes on doing only what its first press did** (`Presses`): the key that laid the last fuel does not pull the bellows, and the one that pulled does not lift the pieces.
- No visit holds it. Two people may work one furnace; the bellows take one stroke at a time from both together.
- Each click asks Heddle first (`mayTouch`): fuel, ore and a charge as `INSERT`, lighting and pulling as `INTERACT`, lifting as `EXTRACT`.

## What Comes Out

When the last layer has formed or burnt away the fire goes out, and what fuel was still burning is kept for the next one. Where the charge's `result` is the blank of a work, each is a **hot piece**, as hot as the flame was. The shipped ore gives a **raw lump** (`anneal:raw_lump`), whose own work is to be hammered clean: after its last blow it lies on the anvil as a blade's blank and [goes on](architecture.md#when-a-piece-is-finished) while it is hot. That heat is not counted among the piece's heats (`Piece.smelted`). Any other item comes out as itself. In the furnace pieces cool in air by the clock.

- Each carries its Purity as the component `anneal:purity`. It stays through every station, on the blank that an unworked piece is again once cold, and shows in the tooltip. It decides how well the piece can be forged at best, by the metal's [`best`](data-formats.md#a-metal).
- `MadeEvent` is posted once for a charge, as a player lifts the first of its pieces out, with all of them, the charge file's ID and the Purity as its score, 0 to 1. Pieces that fall because the furnace is broken give none.
- The Heddle quantity `{ "type": "anneal:purity" }` reads it from an item. The shipped blade's `finish` hands it to the quale `anneal:purity`.

**A half-smelted charge** (`anneal:half_smelted_charge`) holds its file's ID, its layers, its time and its slips, and goes on in any bloomery that can burn its metal.

## When a Layer Is Lost

Only a pull takes one, by the [rule of every station](architecture.md#when-metal-is-lost):

1. While the flame is too hot the metal burns; it recovers as fast. From `burn.warn` ticks the furnace smokes, and the line at each pull is red.
2. At `burn.limit` the next pull in that colour takes nothing and gives the word that a layer can go.
3. From that word the ticks between `warn` and `limit` must pass before a pull takes the layer in the flame. A flame that has left the colour takes the word back.
4. The word is for the smith who pulls. Another one at the same bellows hears it first at their own pull, and the time after it begins again for everybody.

The layers that are metal have sunk out of the flame, and nothing takes them. What is left of a lost one (`burn.leaves`) falls on top.

Time takes nothing: not a logout, a crash, an unloaded chunk or a full pack. A furnace that is broken, blown up or replaced drops everything in it once and as it was; `/setblock`, `/clone` and structures empty it first, as they do a chest. With a file missing from the data the charge waits, lit or not, and can be lifted out.

## Fuel and Machines

- Whatever burns in the game's furnace burns here, for `fuel` times as long, and [as steadily as its fuel file says](#the-flame). The line as it is laid in says so where that is more or less than most.
- Hoppers and pipes reach the fuel slot from every side, at any time (`FuelSlot`). They get out only what a fuel left behind, such as an empty bucket, and reach neither ore nor pieces.
- Out of fuel the charge waits, and goes on by itself with the next.
- **A machine that clicks as a player does**, such as Create's deployer, feeds the fire too, one fuel a click, and does nothing else (`BloomeryBlock.feeds`): only a player reads the word that a layer can go.

## Never by Colour Alone

| Sign | Says |
|---|---|
| A line above the hotbar at each pull | The colour's name, what it does, the layers done, and any danger |
| A note as the colour turns, higher for hotter | Which way the flame goes |
| A roar and flames on top | Metal forms |
| Sparks and a crackle; large smoke from `burn.warn` | It burns |
| Dark puffs on top | Slag gets in |
| Nothing on top, and a glow at the mouth only now and then. The block stays lit | It rests, or has no fuel |
| A rumble, and the heap sinks | A layer is done |
| A bell, and the fire goes out | The pieces are ready |

## Art and Sound Files

The author's own files replace these stand-ins. Paths are under `suite/anneal/src/main/resources/assets/anneal/`.

| File | Stands in now |
|---|---|
| `models/block/bloomery.json` | The game's blast furnace |
| `models/block/bloomery_lit.json` | The game's blast furnace, lit |
| `models/item/half_smelted_charge.json` | The raw iron's picture |
| `models/item/raw_lump.json` | The sugar's picture. Also what the hot lump looks like; keep it as pale as this, since the colour is laid over it: on a dark one yellow is brown and white looks cold |

The heap on top is drawn by code from the game's `minecraft:raw_iron_block` (`BloomeryRenderer`). Near white heat it goes over to white by itself (`Metal.whiteness`), since white laid over a picture leaves it as it is, and it would look like cold ore. New textures go in `textures/block/` and `textures/item/` under the same names. Sounds: add the file under `sounds/`, then name it in `sounds.json` in place of the game's own sound.

| File | Heard when | Stands in now |
|---|---|---|
| `sounds/bloomery_forms.ogg` | Metal forms | `minecraft:block.blastfurnace.fire_crackle`, low |
| `sounds/bloomery_sinks.ogg` | A layer is done | `minecraft:block.gravel.break`, low |
| `sounds/bloomery_ready.ogg` | The pieces are ready | `minecraft:block.bell.use`, low |
| `sounds/bloomery_lit.ogg` | It is lit | `minecraft:item.flintandsteel.use` |
| `sounds/fuel.ogg` | Fuel goes into a fire, or comes out | `minecraft:block.gravel.place` |

The bellows, the sparks, the note of the colour, the lost layer and laying in ore share the other stations' sounds ([architecture.md](architecture.md#art-and-sound-files)).
