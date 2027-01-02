---
title: "Truly tiny: less than a pixel tall in the normal world"
summary: "The author's chosen way to fairy scale: the player really is 1/32, anywhere, with tiny blocks and creatures. The design, the risks, what is still to decide."
kind: reference
status: active
updated: 2027-01-01
---

# Truly Tiny: Less Than a Pixel Tall in the Normal World

**The question** (the author, 2026-12-27, after watching Arrietty): could a player be truly small, at our 1/16 scale, with tiny versions of blocks, tiny people and enemies, and every system following their size?

## What the Author Decided, 2026-12-28

- **This route, and only this one:** "Since both seem viable, we are committing to just truly tiny fairy scale. The tiny places behind doors dimension solution is no longer a necessary concession, and can be shelved." The [other study](../2026-12-27-tiny-places-behind-doors.md) and its door stay on the shelf.
- **Anywhere from the start,** not only in places made for it (question 1; my pick was the other).
- **Ordinary blocks and places** come first, not giant furniture.
- **Step 1, [a body that works](9-spec-a-body-that-works.md), is built** and in their game.
- **The mod is called Dwindle** (question 16, picked from a list of names).
- **Getting tiny: "Something you carry"** (question 9): a potion or food, with a placeholder for the item. The final item is theirs to design.
- **Growing back: "By yourself, always, free"** (question 12).
- **Fights** (question 13; none of the options, but their own words): "Monsters that are not designed to notice will not notice, and your spells and weapons are too weak for them to deal damage to full size creatures. There may be creatures like pixies that are full size but smaller, and hunt you for noms when you're small." What follows from it is on [page 8](8-anywhere.md), under "Who Notices You".

## What They Decided After Walking About, 2026-12-29

> "You may build Dwindle's next step. The current settings on Dwindle are fine. Tiny spells don't work on large enemies, period. A tiny player hitting a full size player is the equivalent of a snowball hit, regardless of damage source. No damage, hit sound, small knockback."

- **Step 2 is approved** and built: [among the large](../../../suite/dwindle/docs/tiny.md) (Dwindle 0.2.0), in their game since that night.
- **Questions 2, 3, 4, 14 and 10: as shipped.** Quicker walk and quick sprint, 1/16, a reach of 1 block, no harm from falls, and you wake up big after death.
- **Question 18: none.** A tiny player's spell does nothing at all to a full-size creature: no damage, push, slowing or fire.
- **Question 19: a snowball's hit,** whatever it comes from (hand, weapon, arrow, spell): no damage, the sound of a hit, a small push.
- **Question 21, a reading and not their words:** "period" covers creatures made to hunt tiny players too, so those can't be harmed either. You hide, flee or grow.

**By menu, the same day, about 11:00:**

- **Question 20, summons: "They leave".** Shrinking ends whatever you summoned while big; otherwise you could hide unnoticed while they fight for you. None can be called while tiny.
- **Question 22, helpful spells on full-size friends: "No".** "A tiny player's spells do nothing to anyone full size, friend or foe." So the one thing a tiny player does to a full-size player is the snowball's hit.
- **The install: "Yes, once proven".**

**The size, the same day, about 12:05, from inside their game:**

> "I have realized the player does not have the capacity to shrink enough as is. While 0.0625 is the reported size, I don't know that it actually looks like it. At 1/16 scale, the player should fit almost exactly within a single pixel of a normal block, but the player seems, like, twice as big so far."

1/16 of 1.8 blocks is 1.8 pixels, so both were right: the size was 1/16, and that is not one pixel. Asked by menu, they chose: **"Make 1/32 the default, and make sure I can test it with /dwindle size like expected."**

- **A player is 1/32 now: 5.6 cm, nine tenths of a pixel** (Dwindle 0.2.0). The game itself stops at 1/16, so Dwindle lowers that.
- **Pace, reach, jump, falls and death stay as they were judged,** in blocks, and not by the body's size.
- **Pages 1 to 10 were written for 1/16 and 11 cm.** Halve the lengths of the body in them; paces, reach and jumps hold.

## What They Decided for Steps 3 to 6, 2026-12-30

> "With Dwindle, include solving the movement integrations (flight should still work, wall/double jumping), and dust cloud particles being kicked up too large."

By menu, the same night:

- **Straight on to step 4** once step 3 is merged. It begins with a small trial of two block sizes side by side (question 26), and they pick the size from it. **Picked on 2027-01-01, by menu: "1/16 with small furniture"**, which is sixteenths, with half blocks and slabs for what a hand touches. On them a tiny player moves as now: "Brisk everywhere".
- **Question 6: spells always shrink with the caster,** in reach and looks (step 5).
- **Question 7: door, lamp, ladder, chest and lever** are the first tiny blocks that work.
- **Question 8: the same bag, drawn at your size.** Lugging full-size things about is a later extra.
- **Question 15: yes, a tiny player climbs** rough walls, bark and curtains. It is built with the movement, not after it.
- **Question 17: a big player can't break into a found tiny place,** and its chests open only for tiny hands. What players build themselves can be broken as usual.

## What They Decided About Tiny Blocks, 2027-01-01

By menu:

- **Question 28, what a tiny block costs: "True to size. Since their inventory shrinks and grows with them, it makes reasonable sense."** One real block makes 4,096 tiny ones, and 4,096 tiny ones make a real block again. My pick had been 64, for good.
- **Question 29, what a big hand gets that breaks a tiny house: "The house as an item".** The whole real block comes off as one item with everything still in it, chests too, and can be put down somewhere else. Built in Dwindle 0.8.0 ([carried](../../../suite/dwindle/docs/tiny-blocks.md#carried)).
- **Which way it stands when it is set down: "A", turned with you.** The side you looked at when you took it faces you again, so you choose where the door goes. Not chosen: by the compass, as it stood; and turned with you, but by the compass while sneaking.
- **Where left-over tiny blocks go: "Allowing players to carve out pixels while tiny should yield a block but that has to be a separate amount or we could just duplicate by placing a full block, shrinking, mining it out, growing, repeat. We will do A+B, if they have the pouch."** A is a thing of its own in the bag, one slot for each kind; B is one pouch for all kinds. So real and tiny blocks are two amounts, a pouch is an item one has or hasn't, and a tiny hand may carve real blocks. Nothing of it is built yet.

## The Answer

**Yes, it is viable, if it has a border. Anywhere, that border is a rule:** what isn't mended yet is refused while tiny, and you can always grow back ([page 8](8-anywhere.md)). The game can already make a body 1/16 as large, and nearly every system of the suite keeps working for it, because they aim from the eyes. What is missing falls into three heaps: some thirty small mends (camera, steps, offsets), one large new part (tiny blocks), and tiny creatures that find their own way.

**The design**

1. **The body: build it ourselves** on the game's own attributes, plus a handful of small patches for the camera. No scaling mod. Every matter of taste is a number that can be changed while playing.
2. **Tiny blocks: one container block** that holds 16 x 16 x 16 real block states, drawn as part of the landscape, never ticking. Looks for all plain blocks, function only for a short list made for it. That is the author's own limit, and other mods' history says it is the right one.
3. **A shrink tool:** build at full size, turn it into a miniature.
4. **1/32 for the player.** The blocks were planned at 1/16, one pixel; they stay at that, with [small furniture](11-two-block-sizes.md) for what a hand touches.
5. **Every tiny enemy is one of Instinct's,** on a second map in which one tiny cell is one column.

**The smallest version worth having: small in the wide world.** You make yourself small wherever you stand and walk through your own house and garden, seen from below. A camera that doesn't look through walls. Monsters don't notice you, and nothing you do harms them; digging, bows, gliders and wall jumps are off. No tiny blocks yet, so no large piece of work comes before it. Then tiny blocks, creatures and spells at that size, and the first [Alice-like dungeon](10-tiny-dungeons.md) in a wall or under a floor.

**The three largest risks**

1. **The camera.** The game draws nothing nearer than 5 cm, and you are 4 cm wide, so you see through each wall you touch (at 1/32, 2 cm). The mend is known and small, but whether it holds with Iris, our shader and far land needs an eye in the game.
2. **The feel.** At true proportion a garden takes minutes to cross; at a faster pace tiny rooms rush by. Only trying it tells, so step 1 lets the author change the pace while walking.
3. **The breadth.** Some thirty systems and a dozen movement mods each have one odd number, and anywhere means all of them, and everything new. The rule keeps it safe, not finished: each new block, creature and mod needs a look from 11 cm.

## Still for the Author to Decide

Numbers stay as they were first given; those answered are gone from here.

**About step 2, the first version for everybody.** Each has a safe answer built in until the author picks.

| # | Question | Until then |
|---|---|---|
| 23 | Do the refusals hold in creative too? | Yes, all of them. Growing back is one key |
| 24 | What does the shrinking thing look like, and how does one come by it? | A stand-in, the Dwindling Draught, with one of the game's pictures. No recipe: creative or a command gives it |
| 25 | May a full-size creature that doesn't notice you still hurt you by touch, as a slime does? | Yes, as the game has it. It doesn't come for you, but don't stand under it |

Question 11, a trial of Gulliver Unbound, falls away: step 1 shows the same with our own numbers.

## The Pages

1. [Moving and seeing](1-moving-and-seeing.md)
2. [Reach, fights and changing size](2-reach-fights-and-size.md)
3. [Tiny blocks](3-tiny-blocks.md): storage, drawing, collision, building, functions, how fine
4. [The suite's systems](4-suite-systems.md), one at a time
5. [The rest of the pack](5-rest-of-the-pack.md): Create, GeckoLib, sound, map, movement mods
6. [How others did it](6-other-mods.md)
7. [All systems in one table, and the trials](7-table-and-build-order.md)
8. [Anywhere from the start](8-anywhere.md): the real dangers, what is refused, **the build order**, the cost
9. [Spec for step 1, a body that works](9-spec-a-body-that-works.md)
10. [Dungeons, creatures and spells at 1/16](10-tiny-dungeons.md)
11. [Two block sizes, tried](11-two-block-sizes.md): 1/16 and 1/32 side by side, what each costs, the choice

Two small scripts give the figures: [movement.js](movement.js) (the game's movement arithmetic) and [grid.js](grid.js) (sizes of a tiny-block grid). Run them with `node`.

## How Far to Trust This

**[C]** read in code; **[P]** read on a page; **[W]** worked out; **[G]** a guess. "By a reader" means that a helper read it and it wasn't opened a second time. **When these pages were written nothing had been run in the game, and no mod had been tried:** every "works" means "the code gives no reason why not". Step 1 has been seen in the game since ([what was played](../../../prototypes/truly-tiny/README.md)). The game's code read is NeoForge 21.1.265; the pack runs 21.1.268. The feel, the shader and frame rates with real tiny blocks are open until something is built. Pages 1 to 6 were written before the choice of 2026-12-28; where they speak of places made for it, of the door or of fights with full-size creatures, page 8 holds.
