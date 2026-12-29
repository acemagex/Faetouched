---
title: "Truly tiny 7: all systems in one table, and the trials"
summary: Every system for a player at 1/16 in one table, with what it needs, what the first version does with it and how much work it is, then the two trials.
kind: reference
status: active
updated: 2026-12-28
---

# Truly Tiny 7: The Table and the Trials

Part of [Truly tiny](README.md). The reasons and sources stand on the pages named in the last column.

**Work:** *small* = one or two places in the code; *medium* = several classes or a new part with its own tests; *large* = a new subsystem with its own releases. **First version** (small in the wide world, [page 8](8-anywhere.md)): *on* = usable at once or after the mend named; *off* = refused for tiny players until its turn comes; *step 3 to 7* = comes with that step of the build order.

## All Systems

| System | At 1/16 today | Needs | First version | Work | Page |
|---|---|---|---|---|---|
| Walking, step, jump, gravity, swimming | Full-size numbers | One bundle of attribute modifiers | on | small | [1](1-moving-and-seeing.md) |
| Air control, sprint jump, slow steps, fixed pushes | Fixed in code | A small patch each | on | small | 1 |
| Falls | Safe to 3 blocks | One factor | on, never hurt | small | 1 |
| Squeezing through real fences, under doors | Blocked by unseen shapes | Shapes by body size | a fence is a wall; step 3 | medium | 1 |
| Whole-block hazards, ladders | Act across their block | Test against what is seen | as they are; step 3 | small, medium | 1 |
| Boats, carts, seats | You sit like a doll | - | on | none | 1 |
| **Camera at walls (near plane)** | **You see through walls** | One patch, plus Iris's number | on, it can't wait | small, then an eye test | 1 |
| Bob, third person, field of view | Jitter, dips into the floor | Three small mends | on | small | 1 |
| Drawing distance of tiny creatures | Gone past 8 blocks | One patch | step 5 | small | 1 |
| Reach, digging, placing | Full size | Attributes; real blocks refused | reach on, digging off | small | [2](2-reach-fights-and-size.md) |
| Items on the ground | Fly to you, twice your height | Thrown ones start above the floor; smaller pickup box; carrying later | on | small, medium | 2 |
| Containers, doors, beds | Work by aim | Size rule | beds off | small | 2 |
| Damage, knockback | No notion of size | None to full-size creatures; a rule by the ratio among the rest | none to full-size creatures, else as normal | small | 2 |
| Mobs noticing you | Full range | One event, and a list of those that do notice | they don't notice you | small | 2 |
| Growing, death, logging out | No room check; death loses it | Search for room, last safe place, own saved state | on | **medium** | 2 |
| Tiny blocks: hold, draw, collide | Nothing exists | Way A | step 4 | **large** | [3](3-tiny-blocks.md) |
| Shrink tool, structures | Nothing exists | Built on way A | step 4 | medium | 3 |
| Tiny door, lamp, ladder, chest, lever | Nothing exists | A handler each | step 6 | small, chest medium | 3 |
| Heddle | Works | Size helper, one table of factors | on | small | [4](4-suite-systems.md) |
| Cantrip | Works, shows play in the floor | Offsets; then 10 to 12 factors | on, full-size spells; step 5 | small, then medium | 4 |
| Photon effects | By the code hidden at *any* size by Immersive Portals; allowed at 1/16 | That mend is a job of its own, tiny or not; then pass the size, and a rule for effects | on once mended; no spell needs it yet | small, medium | 4 |
| Qualia | Works | Perhaps a rule on size quales | on | none to small | 4 |
| Effluvia | One layer covers you | Test the layer, one place | on | small | 4 |
| Stint | Works | - | on | none | 4 |
| Helve | Works, takes 1/16 sockets | - | on | none | 4 |
| Haft and Helm | Works | One offset | on | small | 4 |
| Hand and Hearth | Works from on top | Tiny kitchen later | on | none, then large | 4 |
| Anneal | Works | One offset | on | small | 4 |
| Trellis | Own plant blocks the hand; first sockets out of reach | One aiming rule for all plants you stand in, sockets' place | on | small | 4 |
| Pollard | Works, carries logs | Refuse carrying | felling on, carrying off | small | 4 |
| Lode, Gobo, Cotter, Snag | Work; Snag only times pictures | - | on | none | 4 |
| Knack | Only digging speed | - | off with digging | none | 4 |
| Nock's arrows | Start in the floor, full size | Size of shot and shooter | off; step 5 | medium | 4 |
| **Tiny creatures that find their way** | No way-finding fits | Second map for Instinct's code | step 5 | **medium to large** | [10](10-tiny-dungeons.md) |
| Big hunters after tiny prey | Sense through walls, miss at the floor | Three rules, for those made to notice | they don't notice you | small | 4 |
| Tendon | Works | Steps under big feet | on | small | 4 |
| Create, contraptions | Work once step height is right | - | on | none | [5](5-rest-of-the-pack.md) |
| Better Combat | Shrinks reach a second time | One setting | on | small | 5 |
| GeckoLib models | Follow size, shadows don't | Shadow radius | on | small | 5 |
| Sound | Ignores size | Steps, pitch, listener | on | small | 5 |
| Map, HUD | Work | Jade names the cell, with step 4 | on | none, small | 5 |
| Wall jump, gliders, wings, faster ladders, big building tools | Fixed numbers | A "not while tiny" list, complete | off | **medium** | 5 |

**Read as a whole:** two large things (tiny blocks; steering tiny creatures), a third if you want a tiny kitchen, some eleven medium ones, and about thirty small ones. The small ones are what makes it feel finished, and each of them is a place where it can feel broken.

## Build Order

It stands on its own page, worked out for being tiny anywhere: [page 8](8-anywhere.md). Way B of the tiny blocks (a hidden level, where everything works) is a question for after its step 6, if at all.

## The Trials, Exactly

Both need the author's eyes; a test without a person can't judge a feel. **Neither has been run, and neither is needed any more:** step 1 lets the author change every number while walking ([the spec](9-spec-a-body-that-works.md)). Trial 1 is there for whoever wants a taste today.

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

It needs a download and a start of the game, so it would wait for the author's yes. Its fishing-rod hook, glider and trampling also show which play ideas are fun.
