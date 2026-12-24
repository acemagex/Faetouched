---
title: "Anneal's Forge Hearth: Fire & Fuel"
summary: "What the forge hearth's fire does to a piece, how it uses fuel, what hands, hoppers and machines may do there, and its stand-in models."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/anneal/src/main/java/dev/acemagex/anneal/rules/Fire.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/rules/Embers.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/station/Hearth*.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/station/Fuelled.java
---

# The Forge Hearth

`anneal:forge_hearth` heats a piece for the anvil and tempers a hard one. Its fire is the [fire file](data-formats.md#a-fire) named as the block is.

## The Fire

- **By itself it never heats a metal to burning**, whatever the file says (`Fire.heating` stops 20 degrees short), so a forgotten piece is safe. The bellows take it further for a while.
- **A piece laid down hard lies beside the fire, not in it**, by the fire file's `beside`, and the bellows do not reach it. It stays there even once its hardness has gone (`HearthEntity.beside`).
- **Out of fuel the piece cools as in still air.** Nothing is lost by it: new fuel heats it again. A pull of the bellows then does nothing but say so.

## Fuel

- **It is used only while something lies in the hearth.** With nothing there the fire burns low and the fuel stays, in the one that is burning too.
- **It needs no lighting:** a hearth with fuel is lit.
- Whatever burns in the game's furnace burns here, for the fire file's `fuel` times as long: with the shipped file a charcoal lasts 533 ticks and a stick 33.
- One kind of fuel at a time, up to a stack. What a fuel leaves behind, such as an empty bucket, stays in its place and comes out for the next one.

**It is worked out, not stepped** (`Embers`): from what lay there at one moment follow the fuel left and the piece's heat at any later one, so a chunk that was away, and a client, come to the same. The hearth ticks on the server only to see whether the next fuel catches or the fire goes out, and once a second whether the block shows what its fire does. One copied from a world whose clock is ahead goes on from the moment it is placed, without the bellows' heat.

## Hands & Machines

| In the main hand | Click | Does |
|---|---|---|
| Fuel | Any side | Lays one in, before a piece in the other hand. A tool, a weapon or a boat does not go in, though it burns. A key held down goes on laying fuel in, and does nothing else once the hand holds no more |
| Anything else, with a piece in either hand | Any side of an empty hearth | Lays the piece in |
| Anything else | A side | Pulls the bellows |
| Anything else | The top | Lifts the piece out |
| Empty, sneaking | Any side | Lifts the piece out, or with none there the fuel that lies ready |

- Hoppers and pipes reach the fuel from every side, at any time (`FuelSlot`, as at the [bloomery](bloomery.md#fuel-and-machines)). They get out only what a fuel left behind, and never reach the piece.
- **A machine that clicks as a player does**, such as Create's deployer, lays in fuel, one a click, and does nothing else (`HearthBlock.worked`).
- Each click asks Heddle first (`mayTouch`): fuel and a piece as `INSERT`, the bellows as `INTERACT`, lifting as `EXTRACT`.
- Whatever takes the block away, the piece and the fuel that lay ready fall once.

## Art Files

Paths are under `suite/anneal/src/main/resources/assets/anneal/`.

| File | Stands in now |
|---|---|
| `models/block/forge_hearth.json` | Without fire: the game's blast furnace |
| `models/block/forge_hearth_lit.json` | With fire: the game's lit blast furnace |

The flames on top are particles (`HearthBlock.animateTick`), higher while the bellows' air is in the fire.
