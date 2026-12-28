---
title: "Truly tiny 7: all systems in one table, and the build order"
summary: Every system for a player at 1/16 in one table, with what it needs and how much work, then the order to build in, from a 15-minute trial on.
kind: reference
status: active
updated: 2026-12-27
---

# Truly Tiny 7: The Table and the Build Order

Part of [Truly tiny](README.md). The reasons and sources stand on the pages named in the last column.

**Work:** *small* = one or two places in the code; *medium* = several classes or a new part with its own tests; *large* = a new subsystem with its own releases. **First version:** *on* = usable at once or after the small mend named; *off* = switched off for tiny players until its turn comes.

## All Systems

| System | At 1/16 today | Needs | First version | Work | Page |
|---|---|---|---|---|---|
| Walking, step, jump, gravity, swimming | Full-size numbers | One bundle of attribute modifiers | on | small | [1](1-moving-and-seeing.md) |
| Air control, sprint jump, sneaking | Fixed in code | Two or three small patches | on | small | 1 |
| Falls | Safe to 3 blocks | Nothing, or safer | on | none | 1 |
| Squeezing through real fences, under doors | Blocked by unseen shapes | Shapes by body size | off; gaps are built from tiny cells | medium | 1 |
| Whole-block hazards, ladders | Act across their block | Test against what is seen | ladders on, hazards as they are | small, medium | 1 |
| Boats, carts, seats | You sit like a doll | - | on | none | 1 |
| **Camera at walls (near plane)** | **You see through walls** | One patch, plus Iris's number | on, it can't wait | small, then an eye test | 1 |
| Bob, third person, field of view | Jitter, dips into the floor | Three small mends | on | small | 1 |
| Drawing distance of tiny creatures | Gone past 8 blocks | One patch | on | small | 1 |
| Reach, digging, placing | Full size | Attributes; real blocks refused | reach on, digging off | small | [2](2-reach-fights-and-size.md) |
| Items on the ground | Fly to you, twice your height | Smaller pickup box; carrying later | on | small, medium | 2 |
| Containers, doors, beds | Work by aim | Size rule | beds off | small | 2 |
| Damage, knockback | No notion of size | Ratio rules through events | on, normal damage | small | 2 |
| Mobs noticing you | Full range | One event | they ignore you | small | 2 |
| Growing, death, logging out | No room check; death loses it | Room check, own saved state | on | small | 2 |
| Tiny blocks: hold, draw, collide | Nothing exists | Way A | on | **large** | [3](3-tiny-blocks.md) |
| Shrink tool, structures | Nothing exists | Built on way A | tool on | medium | 3 |
| Tiny door, lamp, ladder, chest | Nothing exists | A handler each | on | small, chest medium | 3 |
| Heddle | Works | Size helper, one table of factors | on | small | [4](4-suite-systems.md) |
| Cantrip | Works, shows play in the floor | Offsets; later 10 to 12 factors | on, full-size spells | small, then medium | 4 |
| Photon effects | By the code hidden at *any* size by Immersive Portals; allowed at 1/16 | That mend is a job of its own, tiny or not; then pass the size, and a rule for effects | on once mended; no spell needs it yet | small, medium | 4 |
| Qualia | Works | Perhaps a rule on size quales | on | none to small | 4 |
| Effluvia | One layer covers you | Test the layer, one place | on | small | 4 |
| Stint | Works | - | on | none | 4 |
| Helve | Works, takes 1/16 sockets | - | on | none | 4 |
| Haft and Helm | Works | One offset | on | small | 4 |
| Hand and Hearth | Works from on top | Tiny kitchen later | on | none, then large | 4 |
| Anneal | Works | One offset | on | small | 4 |
| Trellis | Own plant blocks the hand; first sockets out of reach | Outline rule in 4 to 5 places, sockets' place | on | small | 4 |
| Pollard | Works, carries logs | Refuse carrying | felling on, carrying off | small | 4 |
| Lode, Gobo, Cotter, Snag | Work; Snag only times pictures | - | on | none | 4 |
| Knack | Only digging speed | - | off with digging | none | 4 |
| Nock's arrows | Start in the floor, full size | Size of shot and shooter | off | medium | 4 |
| Tiny creatures that find their way | No way-finding fits | Second map for Instinct's code | off: they stand, sit, talk | medium to large | 4 |
| Big hunters after tiny prey | Sense through walls, miss at the floor | Three rules | off: they ignore you | small | 4 |
| Tendon | Works | Steps under big feet | on | small | 4 |
| Create, contraptions | Work once step height is right | - | on | none | [5](5-rest-of-the-pack.md) |
| Better Combat | Shrinks reach a second time | One setting | on | small | 5 |
| GeckoLib models | Follow size, shadows don't | Shadow radius | on | small | 5 |
| Sound | Ignores size | Steps, pitch, listener | on | small | 5 |
| Map, HUD | Work | Jade names the cell | on | none, small | 5 |
| Wall jump, gliders, wings, faster ladders, big building tools | Fixed numbers | A "not while tiny" list | off | small | 5 |

**Read as a whole:** two large things (tiny blocks; steering tiny creatures), a third if you want a tiny kitchen, some nine medium ones, and about thirty small ones. The small ones are what makes it feel finished, and each of them is a place where it can feel broken.

## Build Order

Every step ends in something to try, and any step may be the last.

**Step 0. Two trials, no code.** *The smallest thing that proves the feel.* Described below. It decides the pace and whether 1/16 or 1/8 is right. **If walking about at that size isn't fun in a bare house, stop here.**

**Step 1. A body that works.** The modifier bundle, near plane with Iris, bob, camera, drawing distance, room check, state kept over death. Switched by an operator command. Test: walk through a real house and garden for ten minutes with shaders on and see through no wall. *All small. Needed by the sister route too, all but the pace.*

**Step 2. Tiny blocks that stand still.** Container block, faces in the chunk mesh, shape, light, and the **shrink tool**. No placing by hand yet. Test: a full-size cottage shrunk to one block, walked through; Snag shows no late picture when it arrives. *Large: the one real investment.*

**Step 3. The borrower's house.** Door, lamp, ladder, chest; offsets for Cantrip, Effluvia and Trellis; the "not while tiny" list; one way in and out (my pick: a mushroom ring). A few tiny people who stand and talk. ***This is the smallest version worth having.***

**Step 4. Building by hand while tiny**, digging into real walls, the item economy.

**Step 5. Danger.** Noticing by size, trampling, one hunter made for it, tiny arrows, spells that shrink.

**Step 6. A living place.** The second way-finding map, tiny creatures that walk and fight, streets and nests generated in the world, tiny stations.

Steps 4 to 6 can swap places. Way B (a hidden level, everything works) is a question for after step 3, if at all.

## The Trials, Exactly

Both need the author's eyes; a test without a person can't judge a feel. **Neither has been run.**

**Trial 1: today's pack, about 15 minutes, nothing to install.** In a *copy* of a creative world, by a house with a carpet, a slab, a fence and tall grass. Judge **the walk on the ground only**: every jump, and every step off an edge, flies one and a half to three times as fast as you walk until the air push is mended.

1. `/attribute @s minecraft:generic.scale base set 0.0625`
2. `/attribute @s minecraft:generic.step_height modifier add faetouched:tiny -0.9375 add_multiplied_total`
3. Close to pace C (gravity stays full): `/attribute @s minecraft:generic.movement_speed modifier add faetouched:tiny -0.75 add_multiplied_total`, the same line for `generic.jump_strength`.
4. Walk up onto a carpet, go under a slab, through grass, along a wall; look at the wall from close up, with and without shaders.
5. Pace B: `modifier remove faetouched:tiny` for both, then add again: speed `-0.875`, jump `-0.8333`, and `generic.gravity` with `-0.75`. Walk the same way.
6. The size 1/8: `base set 0.125`, and the step modifier removed and added again with `-0.875`. Keep the other numbers: at 1/8 that speed is true proportion.
7. Back: **stand in the open first**, since the game doesn't check for room. The size `base set 1`, and `modifier remove faetouched:tiny` for each.

*Shows:* the pace, the look of a room, whether 1/16 or 1/8. *Will look wrong, as expected:* seeing through walls you touch, too much bob, sprint jumps far too long, a narrower view. If you die, you wake up tiny but at full speed: start again at 2. Judge the walls by trial 2.

**Trial 2: a throwaway copy of the instance with Gulliver Unbound 1.7.1, about 30 minutes.** Start once, so that it writes `config/gulliver.json`; set `minEntitySize` there to `0.0625`; start again, pass its size picker, then `/gulliver size @s 0.0625` [P its README].

- *Ask:* do walls and low ceilings stay solid, with shaders off and then on? Is the walking speed pleasant? (Its jumps are higher than ours would be.)
- *What it proves:* solid walls prove the camera mend. **Flicker far away or wrong fog and water prove nothing against our plan:** it uses a near plane half of ours, and I found nothing in the files I read that tells Iris about it.

It needs a download and a start of the game, so it waits for the author's yes. Its fishing-rod hook, glider and trampling also show which play ideas are fun.
