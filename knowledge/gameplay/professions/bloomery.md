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

1. **Charge it.** Lay fuel, then ore, then fuel, then ore, up to four layers. A layer is one raw iron on a bed of fuel worth its 20 seconds (one charcoal). With too little fuel in the furnace the ore is refused, and the player is told "Lay fuel first".
2. **Light it** with flint and steel.
3. **Work the bellows.** The fire alone burns cherry to orange, and that forms nothing. A pull drives the flame up; it sinks again by itself. While it is **yellow**, iron forms.
4. **Answer the fire.** When a layer is done, the charge sinks with a rumble, the flame drops, and the next layer draws better or worse than the last. So a beat that was right a moment ago is wrong now, and the smith has to look.
5. **Lift the pieces out,** still yellow, with a plain click and the hammer in hand. One layer gives one piece. The heat it brings from here is not counted among its heats, so a quick smith saves one; what cools first goes through the hearth.

A full charge takes about 85 seconds and 18 pulls, a single layer about 21 seconds and 5.

## The Flame

| Flame | Degrees | What it does |
|---|---|---|
| Dark red to orange | Under 1,000 | **Nothing forms.** Slag gets into what has formed: less Purity |
| Yellow | 1,000 to 1,150 | **Iron forms** |
| White, sparking | Over 1,150 | Nothing forms, and **iron burns:** less Purity, and in the end lost metal |

The colours and degrees are those of the metal's own file, so a colour means the same at every station. The colour to hold is always the last one before the metal burns.

| Figure | Placeholder |
|---|---|
| The fire alone | 880 degrees, and up to 80 more or less for each layer. This belongs to the charge and goes with it, so lighting it again draws nothing new |
| One pull | 100 degrees more, 400 at most together; it sinks by two thirds in 15 seconds |
| A layer sinks | 150 degrees less, for a while |
| A layer is done | After 20 seconds of yellow |

**Purity** is the share of the time in which the flame was yellow, counted from the first iron. It is one figure for the whole charge, 0 to 100%.

**What different smiths reach,** on average over 400 simulated burns with these figures (`node prototypes/smithing/bloomery-burn.js`):

| Smith | Purity, four layers | One layer | Iron lost |
|---|---|---|---|
| Watches, and pulls just before yellow turns to orange | 96% | 98% | None |
| Watches, and pulls as orange shows | 90% | 93% | None |
| Late and rough | 81% | 83% | None |
| Pulls to a steady beat without looking, at the best beat (6 seconds) | 73% | 83% | Hardly any |
| Holds the key down | 6% | 16% | Every layer, one in about 6 seconds |

## When Iron Is Lost

**Only a pull can take iron, and only after a warning** (the rule of [every Anneal station](../../../suite/anneal/docs/architecture.md#when-metal-is-lost)):

1. **The iron starts to burn** while the flame is white, and recovers just as fast when it is not. From one second of it, the furnace smokes and each pull shows a red line.
2. **From three seconds** the next pull at white takes nothing, and tells the smith that the one after may cost a layer. A flame that leaves white takes the word back: the next time, the smith is told anew.
3. **Two seconds after that word,** a pull while the flame is white still burns the layer that is forming. A few nuggets are left of it. Finished layers have sunk out of the flame and are safe, and the others go on.

Low heat never takes iron, and nor does time: not a logout, a crash, an unloaded chunk or a full inventory.

## Leaving It

**Untended, the charge rests.** The flame sinks to orange, and five seconds later nothing more happens: no slag, no fuel used, nothing lost. Anyone can take the bellows and go on. Walking away costs Purity once, never iron: at worst eleven seconds of white and five of orange, which take a perfect full charge to about 83%.

- **Done and forgotten:** the fire goes out by itself, and the pieces lie in it and cool as any piece does. The hearth warms them again.
- **Lifting it off** (sneak, empty hand; the [gesture of every station](../suite-roadmap/station-contract.md#rules)): the finished pieces; or a half-smelted charge as one item that remembers its layers and mistakes, and goes on in any bloomery once that is lit; or, before the fire is lit, the ore and then the fuel.
- **Breaking it** drops the same things in the same state.

| Case | What happens |
|---|---|
| A second kind of ore; ore in a lit furnace, or on finished pieces | Refused, with a line that says why |
| Fuel by hand in a lit furnace, or beside finished pieces | Taken. It lights nothing by itself |
| A held bellows key as the last layer is done | Lifts nothing: that takes a new press |
| The last layer burns away | The fire goes out and the fuel stays |
| No room to carry a piece | It stays in the furnace |
| The charge's file is gone from the data | The furnace and the item keep it, say so, and go on when the file is back |

## Fuel

- **Anything that burns in a furnace burns here,** for a third of its furnace time. One charcoal lasts a layer, and a third more for slips. By hand only what stacks goes in, or a bucket of lava: a bow or a boat burns too, and nobody should lose one to a misplaced click.
- **Hoppers and other machines may feed fuel at any time,** also while somebody works at it (the author, 2026-12-23), and here from every side. They reach neither ore nor pieces. The one thing they may take out is what a fuel leaves behind, such as an empty bucket; by hand it comes out as the next fuel goes in.
- **The fire uses fuel only while it does something.** Resting, it uses none.
- **Out of fuel, the charge waits:** the flame sinks, nothing counts and a pull does nothing but say so. It goes on as soon as there is more, without a new light.

## Purity on the Way to the Blade

Each piece carries its Purity from here to the finished blade, beside Forging and Temper. It is a mark of its own on the item (`anneal:purity`), so it stays when an unworked piece goes cold and is a blank again, and the tooltip shows it. The work's `finish` writes it on the blade as a quale of the same name. The three stay apart: a clean piece can be forged badly. What Purity does in use is settled with the [finishing of a blade](smithing-by-colour.md#good-and-bad-results).

**Bog iron** is what goes in first (`minecraft:raw_iron`, which bog ore drops). **Steel** comes later as a file of its own with its own metal and colours. That it reaches a higher best belongs to the metal and holds for the finished blade, not for this act.

## Never by Colour Alone

| Sign | What it says |
|---|---|
| A note as the colour turns, higher for hotter, as at the hearth | Which way the flame goes |
| A low roar while iron forms | Yellow |
| Sparks and a crackle | White |
| Dark puffs from the mouth | Slag is forming |
| No flames, only a glow | The charge rests, or the fuel is out |
| A rumble, and the charge is seen to sink | A layer is done |
| A line above the hotbar at each pull | The colour's name, the layers done, and any danger or lack of fuel |
| A bell-like ring, and the fire going out | The pieces are ready |

## Machines

Under the rule on [machines and handwork](reusable-patterns.md#machines-and-handwork-settled): fuel may come from machines. **Ore, bellows and lifting out: not picked yet.** The simulation has one hint. A machine that only keeps a beat reaches 73 to 83%, depending on how full the furnace is. That is as good as a rough hand on a single layer, so a driven bellows needs a stated limit to its grade.

## How It Is Built

- **No Stint visit,** as at the hearth. A pull is a plain click, so two people can work one furnace, and leaving needs no rule of its own.
- **Its state is in the block:** layers, time done, slips, flame, and the fuel. A pure class steps it tick by tick, and the same steps run on server and client, so both see one flame. This is the one station of Anneal that ticks on the server, and only while it burns. A chunk that was unloaded catches up in a few hundred steps, because a charge left alone soon rests.
- **Two kinds of data file:**

| Kind | Says |
|---|---|
| `anneal/bloomery` | The furnace: how hot it burns alone, its bellows, how much a layer changes it, how many layers it holds, how long it goes on untended, and what fuel is worth |
| `anneal/charge` | An ore: the item or tag, how many make a layer, its metal, how long a layer takes, when iron burns, what is left of it, and what a layer gives |

- **What a layer gives** may be any item. If it is the blank of a work, it comes out as a hot piece; otherwise as a plain item.
- **The fire alone never forms iron,** however hot a file makes it.

## Tests Without the Author

- **Unit tests:** the smiths of the table above; one long gap equals many short ones; low heat, time and a full fuel slot never take iron; the warning always comes first and its time is kept; every shipped file loads, and wrong ones are refused by name.
- **Server rows:** a charge through a restart and an unloaded chunk; a hopper feeding while it burns, and reaching neither ore nor pieces; lifted half done and gone on with in a second furnace; broken in each state; two players at once; Purity from ore to finished blade. Nothing lost or doubled.
- **Client and server** show the same flame, compared in the running game.

**Only the author can judge:** whether yellow and orange can be told apart in the flame, by day, at night and under shaders; whether 18 pulls are work or a chore; whether the sinking layers surprise or annoy.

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
   - A. No, only longer or shorter (recommended: one thing less to look up).
   - B. Yes: good fuel burns steadier, poor fuel wanders more.
3. **May a machine work the bellows one day?**
   - A. Later, with a steady beat and a limit to its grade (recommended).
   - B. Never: this act stays with the hand.
4. **What does hand-smelted iron give that a furnace does not?** A plain furnace turns the same ore into ingots with no work.
   - A. A better blade: only hand-smelted pieces have Purity, and plain bars and plates never need this act (recommended; how much better is settled with the finishing of a blade).
   - B. More iron from the same ore.
   - C. Both.
