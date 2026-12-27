---
title: "Truly tiny: being 11 cm tall in the normal world"
summary: "Can a player really be 1/16 in the normal world, with tiny blocks and tiny people? The answer, the design, the risks and the author's choices."
kind: reference
status: active
updated: 2026-12-27
---

# Truly Tiny: Being 11 cm Tall in the Normal World

**The question** (the author, 2026-12-27, after watching Arrietty): could a player be truly small, at our 1/16 scale, with tiny versions of blocks, tiny people and enemies, and every system following their size? A sister study looks at the other way, tiny places in a dimension of their own.

## The Answer

**Yes, it is viable, if it is bounded.** The game can already make a body 1/16 as large, and nearly every system of the suite keeps working for it, because they aim from the eyes. What is missing falls into three heaps: about thirty small mends (camera, steps, offsets), one large new part (tiny blocks), and one more large part only if tiny creatures shall find their own way.

**Recommended design**

1. **The body: build it ourselves** on the game's own attributes, plus a handful of small patches for the camera. No scaling mod.
2. **Tiny blocks: one container block** that holds 16 x 16 x 16 real block states, drawn as part of the landscape, never ticking. Looks for all plain blocks, function only for a short list made for it. That is the author's own limit, and other mods' history says it is the right one.
3. **A shrink tool:** build at full size, turn it into a miniature. The same build serves both routes.
4. **1/16 for both** the player and the blocks.
5. **Only in places made for it at first** (a house, a garden), wider later.

**The smallest version worth having: the borrower's house.** One way to become small, inside one place. A camera that doesn't look through walls. A few shrunken rooms behind the skirting board with a door, a lamp, a ladder and a chest that work, and tiny people who stand and talk. Monsters ignore you; bows, gliders and wall jumps are off.

**The three largest risks**

1. **The camera.** The game draws nothing nearer than 5 cm, and you are 4 cm wide, so you see through each wall you touch. The mend is known and small, but whether it holds with Iris, our shader and far land needs an eye in the game.
2. **The feel.** At true proportion a garden takes minutes to cross; at a faster pace tiny rooms rush by. Only trying it tells.
3. **The breadth.** Some thirty systems and a dozen movement mods each have one odd number. Without a border it is never finished; a place made for it is that border.

**Start with a trial of about 15 minutes in today's pack, with nothing to install:** [the exact steps](7-table-and-build-order.md).

## For the Author to Decide

| # | Question | Options | My pick |
|---|---|---|---|
| 1 | Where can one be tiny? | A. Only in places made for it. B. Anywhere | **A first**, B later |
| 2 | How fast? | A. True proportion, stately. B. Quicker walk, quick sprint. C. Always quick | **B**, after the trial |
| 3 | How small? | A. 1/16, Arrietty. B. 1/8, twice that, an easier camera | **A**, after the trial |
| 4 | How far does a tiny hand reach? | A. 1 block. B. True proportion, 0.3. C. As now | **A** |
| 5 | Do monsters notice you? | A. Not at first, danger comes from things made for it. B. Yes, by size. C. As now | **A**, then B |
| 6 | Do spells shrink with the caster? | A. Not at first: a tiny mage is mighty. B. Yes. C. Some do, chosen for each spell | **A**, then C |
| 7 | Which tiny blocks work first? | A. Door, lamp, ladder, chest. B. Also a bed and one workshop station. C. Looks only | **A** |
| 8 | Things while tiny? | A. The same bag, things look tiny. B. Big things must be carried by hand. C. Tiny items of their own | **A**, B as a later joy |
| 9 | How does one become tiny? | A. A potion or food. B. A place (mushroom ring, a door that shrinks). C. A spell | **B**: it fits 1A and needs no menu |
| 10 | What does death do? | A. You wake up big. B. You stay tiny | **A** |
| 11 | May a trial mod (Gulliver Unbound) be tried in a throwaway copy? | A. Yes. B. Only our own commands | **A** |

## What Both Routes Share

- **The size change itself:** its look, sound, room check, death and logging out.
- **The camera mend**, wherever a player is below size 1 beside a wall.
- **The shrink tool**, giant props, tiny people's size and drawing distance.
- **The question "how big is this body?"** in one place, the game's own `getScale()`. Speed, step, jump, reach and camera are worked out from it, never switched on as a fixed "tiny" set: else a player who goes through the door below is size 1 inside, but still slow and weak.
- **The door.** A portal of scale 16 makes a player who is 1/16 exactly 1 inside, and 1/16 again on the way out [the sister study, from Immersive Portals' code]. So a truly tiny player can walk through a mouse hole into a dungeon where all systems run at normal size.

**The two routes complete each other.** True shrinking is best for *wonder*: your own house, seen from below. The dimension is best for *play*: fights, spells, creatures and machines work there with no change. Steps 0 and 1 of the [build order](7-table-and-build-order.md) serve both.

## The Pages

1. [Moving and seeing](1-moving-and-seeing.md)
2. [Reach, fights and changing size](2-reach-fights-and-size.md)
3. [Tiny blocks](3-tiny-blocks.md): storage, drawing, collision, building, functions, how fine
4. [The suite's systems](4-suite-systems.md), one at a time
5. [The rest of the pack](5-rest-of-the-pack.md): Create, GeckoLib, sound, map, movement mods
6. [How others did it](6-other-mods.md)
7. [All systems in one table, build order, the trials](7-table-and-build-order.md)

Two small scripts give the figures: [movement.js](movement.js) (the game's movement arithmetic) and [grid.js](grid.js) (sizes of a tiny-block grid). Run them with `node`.

## How Far to Trust This

**[C]** read in code; **[P]** read on a page; **[W]** worked out; **[G]** a guess. "By a reader" means that a helper read it and it wasn't opened a second time. **Nothing was run in the game, and no mod was tried:** every "works" means "the code gives no reason why not". The game's code read is NeoForge 21.1.265; the pack runs 21.1.268. The feel, the shader and frame rates with real tiny blocks are open until the trials.
