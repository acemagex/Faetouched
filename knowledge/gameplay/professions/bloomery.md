---
title: The Bloomery (First Act of Smithing)
summary: Design of the bloomery, where ore becomes a hot piece by keeping a flame yellow with the bellows; fuel, purity, lost iron, leaving, data and tests.
kind: proposal
status: draft
date: 2026-12-24
updated: 2026-12-24
depends_on:
  - knowledge/gameplay/professions/smithing-by-colour.md
  - suite/anneal/docs/architecture.md
relates_to:
  - knowledge/gameplay/professions/reusable-patterns.md
  - knowledge/gameplay/suite-roadmap/station-contract.md
---

# The Bloomery

The first of the four acts of [Smithing by Colour](smithing-by-colour.md): ore and fuel go into a clay furnace, and the smith keeps its flame **yellow** with the bellows until the iron has formed. What comes out is a hot piece that goes straight to the anvil. It is part of the mod **Anneal**. Not built.

**Every figure, item and sound here is a placeholder.** What is meant to last is the shape of the act and the rules on loss.

## What the Player Does

1. **Charge it.** Lay fuel, then ore, then fuel, then ore, up to four layers of ore. A layer of ore needs a bed: with too little fuel in the furnace the ore is refused, and the player is told "Lay fuel first".
2. **Light it** with flint and steel.
3. **Work the bellows.** The fire alone burns orange, and orange forms nothing. A pull drives the flame up; it sinks again by itself. While it is **yellow**, iron forms.
4. **Answer the fire.** When a layer is done, the charge sinks with a rumble, the flame drops, and the next layer draws better or worse than the last. So a beat that was right a moment ago is wrong now, and the smith has to look.
5. **Lift the pieces out,** still yellow. One layer of ore gives one piece. A quick smith strikes the first at once and saves a heat; the others go through the hearth.

A full charge takes about 85 seconds and 20 pulls, a single layer about 20 seconds and 5.

## The Flame

| Flame | Degrees | What it does |
|---|---|---|
| Dark red to orange | Under 1,000 | **Nothing forms.** Slag gets into what has formed: less Purity |
| Yellow | 1,000 to 1,150 | **Iron forms** |
| White, sparking | Over 1,150 | Nothing forms, and **iron burns:** less Purity, and in the end lost metal |

The colours and degrees are those of the metal's own file, so a colour means the same at every station.

| Figure | Placeholder |
|---|---|
| The fire alone | 880 degrees, and up to 80 more or less for each layer, drawn as the fire is lit |
| One pull | 100 degrees more, 300 at most together; it sinks by two thirds in 15 seconds |
| A layer sinks | 150 degrees less, for a while |
| A layer is done | After 20 seconds of yellow |

**Purity** is the share of the time in which the flame was yellow, counted from the first iron. It is one figure for the whole charge, 0 to 100%.

**What different smiths reach,** on average over 40 simulated burns with these figures (`node prototypes/smithing/bloomery-burn.js`):

| Smith | Purity | Iron lost |
|---|---|---|
| Watches, and pulls just before or just as yellow turns to orange | 97% and 94% | None |
| Late and rough | 86% | None |
| Pulls to a steady beat without looking, at the best beat (7 seconds) | 68% | None |
| Holds the key down | None left | All four layers in 36 seconds |

## When Iron Is Lost

**Only a pull can take iron, and only after a warning** (the rule of [every Anneal station](../../../suite/anneal/docs/architecture.md#when-metal-is-lost)):

1. After one second of white in all, each pull shows a red line and the furnace smokes.
2. At three seconds the smith is told that the next pull at white may cost a layer.
3. From two seconds after that word, a pull **while the flame is white already** burns one layer away. A few nuggets are left of it, the count starts anew, and the other layers go on.

Low heat never takes iron, and nor does time: not a logout, a crash, an unloaded chunk or a full inventory.

## Leaving It

**Untended, the charge rests.** The flame sinks to orange, and five seconds later nothing more happens: no slag, no fuel used, nothing lost. Anyone can take the bellows and go on. So walking away, or a crash, costs one short slip at most.

- **Done and forgotten:** the fire goes out by itself, and the pieces lie in it and cool as any piece does. The hearth warms them again.
- **Lifting it off** (sneak, empty hand; the [gesture of every station](../suite-roadmap/station-contract.md#rules)): first the finished pieces; or a half-smelted charge as one item that remembers its layers and mistakes and goes on in any bloomery; or, before the fire is lit, the ore and then the fuel.
- **Breaking it** drops the same things in the same state.

## Fuel

- **Anything that burns in a furnace burns here,** for a third of its furnace time. One charcoal lasts one layer, and a third more for slips.
- **Hoppers and other machines may feed fuel at any time,** from every side, also while somebody works at it (the author, 2026-12-23). They reach nothing else: not the ore, not the pieces.
- **The fire uses fuel only while it does something.** Resting, it uses none. When the fuel runs out the charge waits, and goes on as soon as there is more, without a new light.

## Purity on the Way to the Blade

Each piece carries its Purity from here to the finished blade, beside Forging and Temper. The tooltip shows it. The three stay apart: a clean piece can be forged badly. What Purity does in use is settled with the [finishing of a blade](smithing-by-colour.md#good-and-bad-results).

**Bog iron** is what goes in first (`minecraft:raw_iron`, which bog ore drops). **Steel** comes later as a file of its own with its own metal and colours. That it reaches a higher best belongs to the metal and holds for the finished blade, not for this act.

## Never by Colour Alone

| Sign | What it says |
|---|---|
| A note as the colour turns, higher for hotter, as at the hearth | Which way the flame goes |
| A low roar while iron forms | Yellow |
| Sparks and a crackle | White |
| A rumble, and the charge is seen to sink | A layer is done |
| A line above the hotbar at each pull | The colour's name, the layers done, and any danger |
| A bell-like ring, and the fire going out | The pieces are ready |

## Machines

Under the rule on [machines and handwork](reusable-patterns.md#machines-and-handwork-settled): fuel may come from machines. **Ore, bellows and lifting out: not picked yet.** The simulation has one hint. A machine that only keeps a beat reaches about 68%, so a driven bellows would have a grade limit at first without any rule for it, and an upgrade that watches the flame would lift it.

## How It Is Built

- **No Stint visit,** as at the hearth. A pull is a plain click, so two people can work one furnace, and leaving needs no rule of its own.
- **Its state is in the block:** layers, time done, slips, flame, and the fuel. A pure class steps it tick by tick, and the same steps run on server and client, so both see one flame. The server steps it only while it burns, and a chunk that was unloaded catches up in a few hundred steps, because a charge left alone soon rests.
- **Two kinds of data file:**

| Kind | Says |
|---|---|
| `anneal/bloomery` | The furnace: how hot it burns alone, its bellows, how much a layer changes it, how many layers it holds, how long it goes on untended, and what fuel is worth |
| `anneal/charge` | An ore: the item or tag, its metal, the colour to hold, how long a layer takes, when iron burns, what is left of it, and what a layer gives |

- **What a layer gives** may be any item. If it is the blank of a work, it comes out as a hot piece; otherwise as a plain item.

## Tests Without the Author

- **Unit tests:** the smiths of the table above; one long gap equals many short ones; low heat, time and a full fuel slot never take iron; the warning always comes first; every shipped file loads, and wrong ones are refused by name.
- **Server rows:** a charge through a restart and an unloaded chunk; a hopper feeding while it burns, and reaching neither ore nor pieces; lifted half done and gone on with in a second furnace; broken in each state; two players at once; Purity from ore to finished blade. Nothing lost or doubled.
- **Client and server** show the same flame, compared in the running game.

**Only the author can judge:** whether yellow and orange can be told apart in the flame, by day, at night and under shaders; whether 20 pulls are work or a chore; whether the sinking layers surprise or annoy.

## Art and Sounds Needed

Under `suite/anneal/src/main/resources/assets/anneal/`:

| File | Until then |
|---|---|
| `models/block/bloomery.json` and `models/block/bloomery_lit.json` | The game's blast furnace, out and lit |
| `models/item/half_smelted_charge.json` | The game's raw iron |
| `sounds/bloomery_forms.ogg` | The game's furnace crackle, low |
| `sounds/bloomery_sinks.ogg` | The game's gravel, low |
| `sounds/bloomery_ready.ogg` | The game's bell, low |
| `sounds/bloomery_lit.ogg` | The game's flint and steel |

## Questions for the Author

Until they are answered, the first answer is built.

1. **What does the furnace give?**
   - A. Pieces that go straight to the anvil (recommended: nothing between two good acts).
   - B. A raw lump that must first be hammered clean, as an act of its own.
2. **Is one fuel better than another?**
   - A. No, only longer or shorter (recommended: any fuel, as you said, and one thing less to look up).
   - B. Yes: good fuel burns steadier, poor fuel wanders more.
3. **May a machine work the bellows one day?**
   - A. Later, with a steady beat and so at a middling grade at first (recommended).
   - B. Never: this act stays with the hand.
