---
title: "Helve Sending: One Click to a Surface Nearby"
summary: "The arrow that sends a thing from one surface to another: what the giver and the taker answer, which place comes first, and the checks."
kind: spec
status: active
updated: 2026-12-23
covers:
  - suite/helve/src/main/java/dev/acemagex/helve/api/**
  - suite/helve/src/main/java/dev/acemagex/helve/surface/**
depends_on:
  - suite/helve/docs/surfaces.md
---

# Helve Sending: One Click to a Surface Nearby

An **arrow** is a part (`Part.asArrow()`) that moves a finished thing to a surface nearby. A right click sends. A left click points it at another place. Only a player's click ever sends.

## The Giver

| Call | Answer |
|---|---|
| `offers(player, arrow)` | the thing that would go, and the part it lies on; empty for nothing |
| `mayUse` | asked for the arrow like any part, when the player sends |
| `give(player, arrow)` | take the thing off your surface, call its part changed or drop it, and return the thing exactly as offered |

Put an arrow beside the thing, never on it: a click on the thing itself takes it by hand. Drop the arrow while there is nothing to send. Helve draws it where its model is empty (the picture is a placeholder), and turns it towards the place.

## The Taker

| Call | Answer |
|---|---|
| `places(player, thing)` | the parts that would take it, the best first, or why none does |
| `mayReceive(player, part, thing)` | whether this player may put it there: claims, or somebody at work |
| `receive(player, part, thing)` | it is yours: lay it down, call the part changed, and then give the player what it replaced |

A surface on protected land takes nothing, as [no part there can be worked](surfaces.md). Helve sees to that itself.

A place has a name ("The stand: north face") and a note ("Fits well", or what it would replace). It is `full` if something lies there, and `first()` puts the player's own before the rest.

## Which Place Comes First

1. Empty before full.
2. Those marked `first()` before the others.
3. The nearer surface.
4. The taker's own order.

- **A full place is never proposed.** If all are full, the arrow points nowhere until the player steps to one.
- A left click goes on to the next, and from the last to the first. The choice is each player's own. It is forgotten after sending, on looking at another arrow, after three seconds of looking elsewhere, and when the place has filled or gone meanwhile.
- Surfaces count as near within 4 blocks sideways and 2 up or down, with their chunk loaded. The player must reach the arrow, not the place.

## What Happens on the Click

The click names the place and what the player saw at both ends. The server asks both owners everything first. Only then, in one go, it calls `give` and `receive`.

- **A refusal moves nothing,** and shows its reason.
- **If your code fails half way,** Helve goes by the parts. A changed part means that the thing was taken off, or laid down, already. So call the part changed right after you moved the thing, and do what may fail before that. A thing that neither owner has goes to the player, and so does anything else than what was offered.
- **Two chunks are saved apart:** if the game crashes between the two, the surfaces may disagree afterwards. Hoppers share this limit.

The place gets an outline and a pale copy before the click. Afterwards the thing is seen flying over for half a second. That is only a picture: it has arrived already. An owner that draws a part itself gets no flight.
