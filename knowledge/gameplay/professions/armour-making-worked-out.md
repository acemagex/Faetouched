---
title: Armour Making, Time, Mail Path and Worn Look
summary: Three things worked out for armour making: the seconds in one chest of each type, how a set order feels when you drag over mail, and drawing each part on the body.
kind: proposal
status: draft
date: 2026-12-30
updated: 2026-12-30
depends_on:
  - knowledge/gameplay/professions/armour-making.md
relates_to:
  - knowledge/gameplay/professions/armour-making-build.md
  - knowledge/gameplay/professions/armour-making-slices.md
---

# Armour Making: Time, Mail Path and Worn Look

**A draft; nothing here is built or measured in the game.** It works out what the author's answers of 2026-12-30 mean together.

## Five Minutes for a Chest

The author wants about five minutes for one chest "once you know how", with left and right each made by hand, and gave the rule that makes both possible: *"You shape each by hand, but when something is required in bulk, the quantity of steps (hits, cuts) is reduced proportionally."*

**So a type has a number of hits for the whole piece, and its parts share it.** One breastplate takes 24 hits over three steps. Twenty-four scales take one or two each.

| Type, chest | Parts | Hits | Heats | Drags over mail | Joins on the form | Without a mistake | With half again for slips |
|---|---|---|---|---|---|---|---|
| Splintmail | 19 | 46 | 3 | 0 | 9 | 2.4 min | 3.6 min |
| **Rigid plate** | 7 | 76 | 9 | 0 | 9 | 3.4 min | **5.1 min** |
| Brigandine | 29 | 42 | 3 | 0 | 10 | 2.6 min | 3.9 min |
| Plated mail | 17 | 24 | 2 | 26 | 8 | 2.9 min | 4.4 min |
| Laminar | 18 | 48 | 3 | 0 | 9 | 2.7 min | 4.0 min |
| Scale | 26 | 36 | 3 | 0 | 10 | 2.6 min | 3.9 min |
| Mail | 5 | 0 | 0 | 36 | 8 | 2.6 min | 3.8 min |
| Lamellar | 25 | 36 | 3 | 0 | 10 | 2.5 min | 3.8 min |
| Coat of plates | 12 | 48 | 4 | 0 | 9 | 2.7 min | 4.1 min |

**None goes clearly over five minutes. Rigid plate is at the edge,** because each of its plates and steps needs a heat of its own. If it runs over, two small plates share one heat before any hit is cut.

**The sheets of a mail chest are smaller than the test sheet:** 11 drags each for front and back, 7 for each sleeve.

**What the seconds rest on,** all guesses until slices 1 and 2 are played: half a second for a hit and 0.6 for finding the next mark; 5 for a trip to the hearth, with the next plate heating meanwhile; 2 for one drag along a row of rings; 5 for cutting an outline; 4 for a seam; 4.5 for a join on the form. Leather, cloth, tools and picking are in the totals. Making the metal, the rings and the cloth beforehand is not.

**What must hold for it:**

- **Small parts are heated as one lot,** and the next lies on the stake as soon as one is done. A trip for every scale would add nearly two minutes.
- **The bulk rule is needed.** Twenty-four scales with a small plate's nine hits and a heat each would take nearly six minutes for the scales alone.
- **Sheet metal must cool more slowly than a blade.** With today's iron, a piece at 950 degrees stays workable for two or three hits. With a slower cooling (`slow` 3000 instead of 600) and less heat lost to a blow (`chill` 3 instead of 20) it is about twelve, enough for one step. Sheet iron gets a metal file of its own for that, so the blade keeps its numbers.

## Dragging Along a Lit Path

The author chose a set order: *"Yes, one after another."* Their first text also says that dragging "all over the mail" makes it correct. The two fit together when the order is a path your hand would take anyway.

1. **The path runs like a plough:** along the gap between the first two rows, then back along the next gap.
2. **The next link is bright, the few after it are dim.** So you see where to go before you get there.
3. **A straight drag takes a whole row.** The links of a row zigzag, but the band that counts is two rows wide (a setting), since a turn of the head alone draws a bow over a sheet lying near. A new row begins only once the look is half a row down. Nobody has to wiggle, and no drag spills into the next row.
4. **Speed is free.** Every link the look has passed over since the last moment closes, in order. A fast drag doesn't skip any.
5. **Leaving the path does nothing,** neither harm nor links. The next link stays bright, and you go on from there. Letting go costs nothing either.
6. **At the end of a row** the first link of the next row lies right below, so one held drag can do the whole sheet.

A sheet of 12 by 12 rings has 253 links and takes 11 drags, about 20 seconds. So the later answer narrows the first text a little: you still drag over the whole sheet and it winds up correct, but row by row and not in any direction you like.

**On the form** two sheets are joined by one such row along the seam, with loose rings laid out between them.

**Plates follow the same order, but not the same way.** One mark is bright and the next is dim.

- **A hit on a mark that isn't its turn does nothing** but cost heat.
- **A hit beside all marks leaves a dent.** The dent gets a mark of its own with one or two rings, and it comes up at the end of the step. Two dents close together become one, so a bad smith isn't buried in them.

## Each Part Shows When Worn

The author chose *"Down to each part"*: each breastplate, sleeve and strap shows by itself.

### How

- **The game asks an item for its armour model and its texture.** Haft and Helm answers with a model put together from the garment's parts. That works on players, armour stands and every creature that wears armour the usual way.
- **Each part hangs on one piece of the body:** head, torso, an arm, a leg. So it moves with walking, swinging and any animation of that piece, and shrinks with a tiny player.
- **Hard parts are small models with real thickness:** plates, bands, strips, rows of scales. Left and right share one model, mirrored.
- **Soft parts are painted pictures** on the game's own armour shape: cloth, mail and leather. Each lies a little further out than the one below it, so none flickers.
- **All textures lie on one shared sheet.** So all garments in sight can be drawn in one go. A look for each garment of its own would need one go for each.
- **What is fully covered isn't drawn,** such as the lining under a breastplate.

**One model serves three places:** on the body, on the fitting form, and as the item in the hand. That takes the place of most item pictures.

### What it costs in frames

| | Faces to draw for one full suit |
|---|---|
| The game's own armour | 60 |
| Part by part, close by | about 500 |
| Part by part, simplified beyond 16 blocks | about 150 |

- **Twenty people in full armour close by** are about 10,000 faces, or 40,000 corners, placed anew each frame. That is reckoned at one to one and a half thousandths of a second, and about twice that with shaders, which draw shadows as well. At 60 frames a second there are 16.7 for everything. **This is a reckoning, not a measurement.**
- **No hitch when somebody comes into sight:** a garment's model is put together once from parts that are loaded already, and kept while anyone wears it.
- **If the measurement is bad,** the simple look starts nearer, or the shapes are kept on the graphics card.

### Where it belongs

**In a slice of its own before the form,** since the form draws its parts the same way. It needs no other slice: the test doublet has a cloth, a lining and a plate or mail today. And its frames are measured with 1, 10 and 30 armoured husks before 100 parts are drawn.
