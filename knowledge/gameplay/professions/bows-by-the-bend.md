---
title: Bows by the Bend (Roughing, Tillering, Stringing)
summary: Short design for bow making read by how the limbs bend: carve the stave, tiller it even, string it, and feel the result in the shot.
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-23
depends_on:
  - suite/stint/docs/carving-and-tracing.md
relates_to:
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/gameplay/professions/smithing-by-colour.md
  - suite/nock/docs/architecture.md
---

# Bows by the Bend

A bowyer reads wood by how it bends. Three acts make a bow ([issue 55](https://github.com/acemagex/Faetouched/issues/55)): **roughing out**, **tillering** and **stringing**. [Arrows](#arrows-one-act) are a stint of their own.

**Every figure and sound here is a placeholder.** The mod is Nock; tillering is built ([Nock](../../../suite/nock/docs/index.md)).

## The Three Acts

**1. Roughing out.** A stave stands as a workpiece two blocks tall. The player carves away everything outside the bow shape with Stint's carving, unchanged. Cutting into the bow ruins the stave, as it does a staff.

**2. Tillering, the heart of it.** The rough bow hangs on a tillering stick.
- **Hold right-click** and the string is drawn down, slowly. Both limbs bend.
- **Look for the flat place.** Each limb has four parts, each with its own stiffness. A stiff part stays straight while the rest curves; a weak one kinks. The bend is drawn larger than life.
- **Let go, then left-click the stiff part** with a knife to scrape it. The string stays in the last notch it passed, so the bend can be seen while scraping. Each scrape makes it a little softer. Wood never goes back on.
- **Draw further.** The stick has five notches. Each needs the limbs more even than the last.
- **Listen for the creak.** It sounds just before the limbs are too uneven for that depth. Drawing on past it **cracks the bow**.

Scraping the right places keeps a strong bow. Overshooting one place means bringing all the others down to match, so the bow ends even but weak.

**3. Stringing.** The player holds right-click to bend the bow against the stick and lets go when the string's loop meets the notch in the tip. Too early and it slips off, to be tried again. Well past it, the limb is strained and loses a little trueness. The string itself is an ordinary recipe at first.

## Good and Bad Results

| Property | Set by | What it does in the shot |
|---|---|---|
| `Draw weight` | Stiffness left at the end | Heavier: a faster arrow and a slower draw. Lighter: the reverse |
| `Trueness` | How even the limbs are, less any strain | Less spread |

- **Good:** even limbs reached with few scrapes: heavy and true.
- **Bad:** uneven limbs taken to the last notch: the arrow strays. A cracked bow leaves sticks.

Around the game's own bow: arrow speed from 80% to 110%, full draw from 16 to 26 ticks, spread from a quarter to double. The game's bow stays as it is, a plain one-recipe tool.

## Arrows: One Act

**Settled by the author, 2026-12-23: the arrow shows what is wrong with it by spinning, without rings.** They judged a clip of the trial, not the game. Issue 55 settles the rest: one stint takes an arrowhead, a wood and feathers and settles all three in the one act, for a batch.

1. **Right-click a fletching table** with the parts for a sheaf in your pack. One arrow for the whole sheaf lies on two rests over the table and turns, once in 1.6 seconds.
2. **See which part swings.** The head swings before the front rest, the wood between the rests, the feathers behind the back one. All three can be out at once, each its own way round.
3. **Left-click a part at the top of its swing.** The tap pushes it down by one pixel: true if it was up, further out if it was low. A part that comes close enough clicks into place and stands still.
4. **The glue gives twelve taps.** When all three are true, or the taps are used up, the sheaf is done as it is.

| Part | Decides |
|---|---|
| Head | How hard the arrow hits |
| Wood | How fast it flies, and how often it can be picked up again |
| Feathers | How far it strays |
| How true the sheaf was made | Adds to how far it strays |

**To be proven before it is built on:** a part only one pixel out must show without the rings, by day and night, at the distance it is worked from.

## What It Uses and What Is Missing

**Uses:** Stint's `carve`, two-block workpiece, patterns and `remains`; Heddle's held picks and posed props for the limb parts; Qualia for the two properties.

**Nock brings:** the stiffness and bend rule, the tillering stick with its own drawing (a Stint step may own only 8 props, too few for eight limb parts, a grip and a string), and **a bow item of its own**. Tillering is not a Stint: the bow itself keeps all that was done to it. The game's bow lets an item change an arrow's speed and spread as it is shot; its draw time is fixed, so the item brings its own.

**Needed from Stint and Heddle:**

1. A result item that carries values measured in the stint.
2. Single-block targets, so two sticks can stand side by side: there, `heddle:block` since Heddle 0.21.0.
3. A way to place a stave as a workpiece in survival and take it back.

## Smallest Version First

**The tillering stick, with a ready-made rough bow from a command.** It needs neither carving nor a stave. Then the bow item, then roughing out and stringing.

## Tests Without the Author

- **Bend rule (JUnit):** an even limb curves evenly, the creak always comes before the crack, and every starting stave can be finished.
- **Two scripted bowyers:** one scrapes only the flattest part and gets a strong, true bow; one scrapes at random and gets a weak or cracked one.
- **Server rows:** leaving mid-tiller, a second player taking over, a full inventory, shots from a heavy, a light and an untrue bow measured for speed and spread.

**Only the author can judge:** whether the flat place can be seen, and whether heavy and light bows feel different. How the bow behaves beside Better Combat needs a check in the game.

## Sounds and Art Needed

Nock ships its own assets, under `suite/nock/src/main/resources/assets/nock/`. What tillering uses is listed with its stand-ins in [its architecture](../../../suite/nock/docs/architecture.md). Still to come:

- **Models** (`models/`): `item/bow_stave.json`, `item/bowstring.json`, and `item/longbow.json` with its three drawn stages `longbow_pulling_0.json` to `longbow_pulling_2.json`.
- **Sound:** `sounds/string_on.ogg`.
- **Stand-ins:** the game's bow and stick models; `minecraft:block.tripwire.attach`.

**Settled by the author, 2026-12-22:** a cracked bow loses the stave and leaves sticks, the string is a plain recipe first, and the mod is called **Nock** (`nock`).
