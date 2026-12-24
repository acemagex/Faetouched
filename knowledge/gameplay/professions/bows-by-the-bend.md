---
title: Bows by the Bend (Roughing, Tillering, Stringing)
summary: Short design for bow making read by how the limbs bend: carve the stave, tiller it even, string it, and feel the result in the shot.
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-22
depends_on:
  - suite/stint/docs/carving-and-tracing.md
relates_to:
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/gameplay/professions/smithing-by-colour.md
---

# Bows by the Bend

A bowyer reads wood by how it bends. Three acts make a bow ([issue 55](https://github.com/acemagex/Faetouched/issues/55)): **roughing out**, **tillering** and **stringing**. Arrows are a separate stint and wait for the author's look at the spinning-arrow trial.

**Every figure and sound here is a placeholder.**

## The Three Acts

**1. Roughing out.** A stave stands as a workpiece two blocks tall. The player carves away everything outside the bow shape with Stint's carving, unchanged. Cutting into the bow ruins the stave, as it does a staff.

**2. Tillering, the heart of it.** The rough bow hangs on a tillering stick.
- **Hold right-click** and the string is drawn down, slowly. Both limbs bend.
- **Look for the flat place.** Each limb has four parts, each with its own stiffness. A stiff part stays straight while the rest curves; a weak one kinks. The bend is drawn larger than life.
- **Let go, then left-click the stiff part** with a knife to scrape it. Each scrape makes it a little softer. Wood never goes back on.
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

## What It Uses and What Is Missing

**Uses:** Stint's `carve`, two-block workpiece, patterns and `remains`; Heddle's held picks and posed props for the limb parts; Qualia for the two properties.

**The bow mod brings:** the stiffness and bend rule, the tillering stick block, step types for tillering and stringing with their own drawing (a step may own only 8 props, too few for eight limb parts, a grip and a string), and **a bow item of its own**. The game's bow lets an item change an arrow's speed and spread as it is shot; its draw time is fixed, so the item brings its own.

**Needed from Stint and Heddle:**

1. A result item that carries values measured in the stint.
2. Single-block targets, so two sticks can stand side by side: there, `heddle:block` since Heddle 0.21.0.
3. A way to place a stave as a workpiece in survival and take it back.

## Smallest Version First

**The tillering stick, with a ready-made rough bow from a command.** It is the part nobody has seen work, and it needs neither carving nor a stave. Then the bow item, then roughing out and stringing.

## Tests Without the Author

- **Bend rule (JUnit):** an even limb curves evenly, the creak always comes before the crack, and every starting stave can be finished.
- **Two scripted bowyers:** one scrapes only the flattest part and gets a strong, true bow; one scrapes at random and gets a weak or cracked one.
- **Server rows:** leaving mid-tiller, a second player taking over, a full inventory, shots from a heavy, a light and an untrue bow measured for speed and spread.

**Only the author can judge:** whether the flat place can be seen, and whether heavy and light bows feel different. How the bow behaves beside Better Combat needs a check in the game.

## Sounds and Art Needed

- **Models** (`minecraft/kubejs/assets/faetouched/models/`): `block/tillering_stick.json`, `item/bow_stave.json`, `item/rough_bow.json`, `item/bowstring.json`, and `item/longbow.json` with its three drawn stages `longbow_pulling_0.json` to `longbow_pulling_2.json`.
- **Sounds** (`minecraft/kubejs/assets/faetouched/sounds/bow/`): `creak.ogg`, `crack.ogg`, `scrape.ogg`, `string_on.ogg`.
- **Stand-ins:** the game's bow and stick models; `minecraft:item.crossbow.loading_middle`, `minecraft:entity.item.break`, `minecraft:item.axe.strip`, `minecraft:block.tripwire.attach`.

If the mod ships its own assets, the same files go under its own `assets/` folder instead.

**Settled by the author, 2026-12-22:** a cracked bow loses the stave and leaves sticks, and the mod is called **Nock** (`nock`).

## Questions for the Author

1. **Is making the string an act of its own?** Default: a plain recipe first, twisting later.
