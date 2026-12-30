---
title: "Truly tiny 1: moving and seeing"
summary: What the game does today for a body at 1/16 when it moves and looks, what breaks, how each point is mended and how much work it is.
kind: reference
status: active
updated: 2026-12-28
---

# Truly Tiny 1: Moving and Seeing

Part of [Truly tiny](README.md), which explains the marks: **[C]** read in code, **[P]** read on a page, **[W]** worked out, **[G]** a guess. Files are in the game's `net/minecraft/` (NeoForge 21.1.265, decompiled) unless a mod is named.

**The body at 1/16:** 0.1125 block tall (11 cm), 0.0375 wide, eyes at 0.101 [W]. `minecraft:generic.scale` goes from 0.0625 to 16, so 1/16 is exactly its floor [C `Attributes.java:86`]. It resizes the box, the eyes, the model, the shadow and the third-person distance [C `LivingEntity.java:3345`, `LivingEntityRenderer.java:97, 277`, `Camera.java:67`]. **It changes no speed, reach or strength.** Speed, jump, gravity, step height, safe fall, reach and swimming are separate attributes, which a mod can set without touching the game's code. A few numbers are fixed in the code and need a small patch.

## The Pace Is a Choice

Figures from [movement.js](movement.js), which replays the game's own arithmetic; its full-size row gives the known 4.317 blocks a second and 1.252 jump [W].

| Setting | Walk, blocks/s | Sprint | Jump, in tiny blocks | Falling 1 block |
|---|---|---|---|---|
| Only the scale (today) | 4.32 | 5.61 | 20 | 0.30 s |
| A. Everything / 16 (a true copy of normal play) | 0.27 | 0.35 | 1.25 | 1.15 s |
| B. Speed / 8, gravity / 4 | 0.54 | 0.70 | 2.5 | 0.55 s |
| C. Speed / 4, gravity / 4 | 1.08 | 1.40 | 2.5 | 0.55 s |

- **A** feels like normal play in a tiny room, but crossing 10 real blocks takes 37 seconds.
- **C** has Gulliver Unbound's walking speed (the square root of size) [C `common/Movement.java`]; Gulliver leaves gravity alone and jumps about twice as high. In a tiny room it is 17 tiny blocks a second, too quick to steer.
- **My pick: B for walking, C for sprinting.** Stroll through rooms, dash through grass. Two outside sources point away from A: Grounded doubled its gravity so that small things don't fall like skyscrapers [P inverse.com], and in a study with 44 people shrunk tenfold in VR most found normal-scale physics more real than physics correct for their size [P arxiv.org/abs/1912.01947].

## 1. Moving, Point by Point

| Point | Today at 1/16, and what breaks | How to adapt | Work | May stay as it is? |
|---|---|---|---|---|
| Speed | Full: 38 body heights a second [W] | One modifier on `movement_speed` | small | no |
| Sprint | A fixed extra 30% | Swap in a stronger tiny one | small | yes |
| Step height | 0.6 block, over five body heights. The Steppy mod sets the base to 1.25 on every move [C `SteppyPlayerMixin`], so a slope of whole blocks is walked up | A multiplying modifier (x 1/16): 1.25 becomes 0.078, one tiny block and a carpet's edge | small | no |
| Jump | 1.25 blocks, onto a table [W] | `jump_strength` / 6, with gravity / 4 | small | perhaps, as a power |
| Gravity | Full: a fall looks instant | `gravity` / 4 | small | yes |
| Falls and damage | Safe to 3 blocks, 27 body heights | Leave it, or raise `safe_fall_distance` so that a table's edge is never deadly. A mouse survives any fall | small | **yes** |
| Air control and sprint jumps | Fixed in code: 0.02 a tick in the air, 0.2 at a sprint jump [C `Player.java:2208`]. With attributes alone, a sprint jump goes 2.3 blocks instead of 0.23 [W] | Correct the push in `LivingJumpEvent`; one patch on `getFlyingSpeed` | small | no |
| Friction | A share of the speed, so it scales by itself | none | none | yes |
| Very small steps | Speeds below 0.003 a tick are set to zero [C `LivingEntity.java:2686-2694`]. At / 16 and / 8, sneaking falls to less than half of what it should be; at / 4 it is right. The cut works on each axis alone, so a slow walk **bends**: at / 8 you steer 20 degrees and go 9 [W]. Position sync and the server's movement check are fine enough | Scale the 0.003 with the walk | small | no |
| Squeezing through real blocks | **Collision isn't what you see.** A fence's arms collide as a solid sheet from the ground to 1.5 blocks, though you see gaps between the rails [C `FenceBlock.java:38`]. Glass panes, closed doors and trapdoors have no gap at all. Under stairs, over slabs, through grass and flowers works | For small bodies, let a fence collide as it looks; the game keeps a second shape nearer to the look (`occlusionByIndex`). Mouse holes, gaps under doors and cracks are **built**, from tiny cells | medium | yes at first |
| Hazards act by whole blocks | Berry bushes, cobwebs, fire, cactus, campfires and portals act anywhere in their block, up to 27 body widths away [C `Entity.checkInsideBlocks`] | A test against the visible shape for small bodies; each block is one case | medium | yes at first |
| Ladders and vines | Any place in a ladder's block counts as "on it", so a tiny player climbs thin air [C `CommonHooks.isLivingOnLadder`]. The speed is a fixed 0.2 a tick | Near the ladder's plate only, slower | small | no |
| Water | Every puddle is a lake. The current pushes with a fixed 0.014 a tick [C `Entity.java:1273`]; with `swim_speed` / 4 (0.02 becomes 0.005) it is stronger than the swimmer, so **a stream carries you off** | `swim_speed`. The current is good play as it is. The hop out of water (0.3) needs the same factor | small | mostly |
| Pistons, contraptions | Pistons push by the shape's boxes, fine. A Create contraption lifts you onto any side up to your step height, so fixing step height mends it [C `ContraptionCollider.java:166`] | none beyond step height | none | yes |
| Minecarts, boats | You sit at the normal seat point, as a doll in a cart; steering works | none at first; a lower seat later | small | yes |
| Climbing | Better Climbing changes ladder speeds, Wall-Jump pushes a fixed 0.45 [C] | Off while tiny; a climb of our own (string, thorns, a sticky hand) is content | small | off |

**The other way: scale the arithmetic, not the numbers.** Lilliput Unbound runs a tiny body's whole movement code in units of its own size and converts back afterwards, so every constant above is right without a patch each [P its `docs/DESIGN.md`, section 7]. That is exact, but it changes what `Entity.level()` answers during a move, under every movement mod in this pack (Steppy, Wall-Jump, Create, Lithium). Eight small corrections are the smaller risk. It also gives pace A unless speeds are raised again.

## 2. Seeing, Point by Point

| Point | Today at 1/16, and what breaks | How to adapt | Work | May stay? |
|---|---|---|---|---|
| **Near plane** | The camera draws nothing closer than 0.05 block [C `GameRenderer.java:984`]; half your body is 0.019. **You see through every wall you touch**, up to 0.087 block away in the picture's corners [W]. Mojang has it as an open bug [P MC-267376] | About 0.006 while tiny (0.005 for a view of 90 degrees), in `getProjectionMatrix` and in `Camera.getNearPlane`. A ceiling that your head touches decides it: 0.011 from the eye, a wall 0.019 [W]. Gulliver goes down to 0.0031, right at every angle [C `VisualSize.nearScale`] | small, **then an eye test** | **no** |
| ...with shaders | Iris tells shaders a fixed `near` of 0.05 [C `CameraUniforms.java:26`]. Complementary Reimagined, the pack's shader, turns depth into distance with it in six programs [C its `composite`, `deferred1`, `gbuffers_water`]: fog, water and shading would be off five times | Report the true value every frame | small | no |
| ...and far land | Depth gets coarser: with 0.006, two surfaces at 128 blocks must be 0.16 apart instead of 0.02, at 256 blocks 0.65 instead of 0.08 (24 bits) [W]. Distant grass and water edges may flicker; at Gulliver's value twice as much | Accept, or shorten the view while tiny | none | yes |
| Field of view | Speed changes it: at / 8 the view narrows to 0.56 [W, `getFieldOfViewModifier`] | `ComputeFovModifierEvent` | small | no |
| Third person | The distance scales, but the camera probes with fixed offsets of 0.1 block [C `Camera.java:84-90`]: the lowest start at the floor itself, so the view snaps in and jitters | Scale the offsets | small | no |
| View bobbing | The bob is in blocks. At full speed the camera dips 0.1, right to the floor; at / 4 by a third of your eye height, about five times too strong [W, `bobView`] | Scale it. Gulliver does too | small | no |
| Hand and held items | Drawn in a space of their own, always the same: a sword looks normal in first person, and is tiny in others' eyes | none; a held tiny block should show as tiny | none | yes |
| Your legs, for others | The swing goes by blocks walked [C `LivingEntity.java:2320`]: at / 8 the legs barely move | Divide by the root of the size | small | yes |
| Tiny creatures vanish | An entity is drawn up to 64 times its average side, times 1 to 2.5 by view distance: **8 blocks** for a 1/16 body at this pack's 16 chunks, 80 for another player [C `Entity.java:1632`, `LevelRenderer.java:849`] | Measure with the full-size box, as Gulliver does; cap it by the size on screen | small | **no, with tiny NPCs** |
| Name tags | Full-size text half a block above the head | `RenderNameTagEvent`: hide or scale | small | yes |
| Fog | Works by distance. A low mist at 5 to 15 blocks would hide the far land and make the garden deep | A mood per place; optional | small | yes |
| Particles | Full size: a torch's flame is as tall as you | Scale those from tiny things only | small | yes |

**What the world looks like.** One texture pixel is 1/16 block, more than half your height, so a real wall looks to you like a wall of 16 x 16 flat coloured blocks looks to a normal player [W]. Short grass is two crossed sheets of paper 34 body widths wide, and from the ground you look under and between them. Grounded, Pikmin and Smalland get their scale from recognisable things and from looking up, not from a lens [P]. The feeling will come from giant props, tiny blocks tucked among the real ones, and light. That is art direction, not code.

## Size Compared: 1/16, 1/8, 1/4

| | 1/16 (11 cm) | 1/8 (22 cm) | 1/4 (45 cm) |
|---|---|---|---|
| Near plane needed at 70 degrees | 0.0065 | 0.013 | 0.026, half of today's |
| Sneaking cut off by the 0.003 rule | yes, below pace C | yes, at / 8 | no |
| A carpet (1/16 high) reaches to | over half your height | over a quarter | a seventh |
| Fits under a fence's lower rail (0.375), once collision allows it | yes | yes | no |
| Reads as | a borrower | a doll | a small child |
| Tiny creatures drawn up to (unmended, 16 chunks) | 8 blocks | 16 | 32 |
| Known mods run it as | "experimental" (Gulliver); no working client yet (Lilliput) | their default floor | easy |

1/8 is the safe fallback for the body: half of the camera trouble and twice the pace. It isn't Arrietty, who is about 10 cm tall [G, from the film's story]. **Pick: 1/16**, with the size kept as one number in a file so that a trial can compare both.
