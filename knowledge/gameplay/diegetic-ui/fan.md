---
title: "Helve's Fan and One-Player Surfaces"
summary: A ring of up to nine choices in the air that one player sees, picked by letting go or by a click, and surfaces for one player. The garden needs both.
kind: proposal
status: draft
date: 2026-12-23
updated: 2026-12-24
depends_on:
  - knowledge/gameplay/diegetic-ui/library.md
  - suite/helve/docs/surfaces.md
  - suite/helve/docs/fans.md
relates_to:
  - suite/trellis/docs/gameplay.md
---

# Helve's Fan and One-Player Surfaces

Two additions to [Helve](library.md). The garden needs both, and is their first user. Helve has both ([how they work](../../../suite/helve/docs/fans.md)); Trellis is the first to use them. Every number is a placeholder.

## What the Garden Asks

| Moment | Needs |
|---|---|
| Beginning: four seeds into a staked plot | Sockets and a hold, seen only by the player who staked |
| Purchases with mana | A fan of at most 8, wherever the player stands |
| Which seed goes on this tile | A fan of at most 9 over the tile, very quick for the common case |

A running garden allows no blocks in its box, its tiles need their own clicks, and time runs on while somebody looks. So nothing hangs over the board until a player asks for it, and a purchase takes about a second.

## The Fan

A ring of small things in the air, each with a short label and a price, around an empty middle. It faces the player. Only they see it, and each player can have one of their own.

**Where it stands:** at most 1.5 blocks away, around the crosshair as it opens, wherever the thing it is about lies by then. A player walks on between the click and the answer, and what they look at must be the choice in the middle. A ring over a far tile would be too small to hit, and one behind a plant could not be seen. It stays where it opened and doesn't follow the eye.

**It is drawn in front.** The author chose this on 2026-12-24: the ring stands in the world, and grass and blocks never cover it, a wall included. It is as bright at night as by day. It is one of Heddle's [scenes in front](../../../suite/heddle/docs/scenes-in-front.md), as [specified](draw-in-front.md).

### Picking

| The fan opened | Picked by | Closed by |
|---|---|---|
| while the button is down | letting go on a choice | letting go on nothing |
| with the button up | a right click on a choice | a click on nothing, 0.4 seconds or more after it came |

- **One rule for both:** the choice under the crosshair counts, at the moment the button says so.
- **A tap only opens it.** If the button comes up within a quarter of a second, where the fan opened, the fan stays and waits for a click. So a tap does the same on a fast and a slow connection.
- **The middle** is where the fan opened. The owner may put one choice there, such as the seed planted last, so a repeat needs no aiming: a second click, or letting go after a longer press, picks it. Otherwise the middle is empty and picks nothing.
- **For the first 0.4 seconds the middle is also the way back** to the thing the fan is about: a player who walks past a tile and keeps it in sight still picks the middle with a quick second click. With an empty middle that click leaves the fan open.
- **A choice can ask for a hold.** The bar fills while the button is down on it. A full bar only makes it ready: letting go picks it, and looking away empties the bar. So reading a price with the button down never buys. Letting go early picks nothing. This is for what can't be taken back: raising a cap, or planting a bred seed.
- **A left click closes it** and still reaches the world, because pests are hit with the left button.
- **It also closes** after half a second of looking well away, two blocks of walking, a screen, another fan, or when its owner says so.
- **A right click that closes the fan does nothing else.** It would otherwise work the tile behind.
- **A pick closes it.**

### Choices

- **A choice has a name of its own,** never a number, because seeds come and go while the fan is open.
- **It can be greyed,** with the reason in its words. A greyed choice stays in its place and picks nothing.
- **Nothing moves while the fan is open.** A choice that runs out turns grey, and a new kind appears the next time it opens. A ring that shuffles makes the player pick the neighbour.
- **Two kinds of news,** as with parts: `draw` for a new price or look, `changed` when it is no longer the same offer. A purchase isn't refused because somebody else's harvest added mana.
- **Greyed is never colour alone:** the label carries a mark too.

### Who Opens It

The owner's code on the server, at any moment and for any reason. Helve need not have seen the press that led to it. The garden's own rule stays the garden's: let go within 6 ticks works the tile, longer opens the purchases.

It opens one answer from the server later than the press. At a slow connection a player may have let go by then. The fan then opens as if by a click, and nothing is picked by accident.

The owner can ask whether a player's fan is open, and close it. The garden uses this for a second click so quick that it arrives before the player has the fan: on the same tile it plants the choice in the middle.

### On the Server

The client says which fan, which choice, and what it saw there. Before the owner hears of it, the server checks:

1. The fan is this player's, and still open.
2. The choice exists, isn't grey, and hasn't changed since they saw it.
3. The player is alive, and has not moved far from where it opened.

Then the owner decides again and does the work, and a refusal costs nothing. The hold inside a fan is counted by the client only. It guards against a slip of the hand, not against cheating: a cheater could only buy what they may buy anyway.

## Surfaces for One Player

`put` gets a second form that names a player. For everybody else such a surface does not exist: it is not sent to them, not drawn, and a message about it is answered like one about nothing. It goes when the player leaves the level or the server.

The four seed sockets use it. A click only marks a seed, which stays in the player's inventory until the garden begins, so nothing has to be given back.

## For the Garden to Decide

What the garden puts into the fan and the sockets is on [its own page](garden-fan.md).

**Decided by the author (2026-12-23):** every click on an empty tile opens the fan, with the kind planted last in the middle, so two quick clicks plant it again.

**Decided by the author (2026-12-24):** the garden's ring stands in the world and is drawn in front, not flat on the screen. Seeds and purchases look the same; that they do is our default.

| Question | Default until the author says otherwise |
|---|---|
| Which choices ask for a hold? | Raising a cap, and planting a bred seed |

## Try First

| Trial | Question | If it fails |
|---|---|---|
| F1 | Can nine choices be told apart and hit at 1.5 blocks, at interface size 3 and 1280 pixels? | A wider ring, or two rings |
| F2 | Does two clicks in one place feel quick enough for planting a whole row? | Ask the author again, since they chose it: a click could plant the last kind, and a hold open the fan |
| F3 | Can the ring be read among grown plants, with shaders on and off, and is it in the way of pests and tiles? | It stands lower, or fades while the mouse moves fast. Nothing covers it once it is drawn in front, so this is then about what it covers |
| F4 | Is a hold inside the ring clear without being told? | The words say it |

## Build Pieces

| Piece | Where | Size | After |
|---|---|---|---|
| 1. Surfaces for one player | Helve, built | S | |
| 2. The fan: ring, picking, checks | Helve, built | M | |
| 3. Drawn in front ([specification](draw-in-front.md)) | Heddle 0.27, then Helve 0.6, built | M | 2 |
| 4. Sheets and prices in the world | Helve 0.6, with Heddle's text, built | S | 3 |
| 5. Beginning with sockets | Trellis 0.6, built | M | 1 |
| 6. Seeds, then purchases | Trellis 0.6, built | M | 2, 4 |

A price or a number stands under each choice. The words of the choice looked at stand beside the ring, on that choice's side.
