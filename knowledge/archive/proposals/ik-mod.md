---
type: Proposal
title: Inverse kinematics for the pack's creatures
description: The plan for a standalone client-side mod of the pack's own that fits a creature's legs, and its arms when they would touch something, to the world after its animation has played. Every animation route in the pack read and weighed, the one existing mod that does it (AzureLib) weighed against building, the hook chosen (a GeckoLib event, no mixin, EntityJS creatures included), the frame order with Iris, a walk simulated on the Leshy's own legs (feet planted well on hills and slabs, poorly on long stairs), the cost measured, the data format, the stages, the tests and the questions for the author.
tags: [mobs, animations, geckolib, entityjs, java, ik]
status: draft
verdict: adopted
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:23:12Z }
mods: { geckolib: "4.9.6", entityjs: "1.5.3", citadel: "2.7.1", easy_model_entities: "2.7.0", easy_npc: "7.22.2", playeranimator: "2.0.4+1.21.1", iris: "1.8.14-beta.1+mc1.21.1", sodium: "0.8.15+mc1.21.1", alexsmobs: "1.22.10", alexscaves: "2.0.4" }
files: [../../../prototypes/ik-mod/README.md, ../../../prototypes/ik-mod/walk.js, ../../../prototypes/ik-mod/step.js, ../../../prototypes/ik-mod/Bench.java, ../../../prototypes/ik-mod/CostBench.java, ../../../prototypes/ik-mod/cost-bench.js, ../../../prototypes/ik-mod/knees.js]
sources:
  - id: study
    resource: ../../../art/blockbench/mobs/leshy.bbmodel
    title: The Antigravity session on the Leshy (Gemini 4 Neon XHigh, conversation 79c4b718, 2026-12-15 and 16), its last answer, on IK; the model it built
  - id: ejs
    resource: ../../../reference/source/EntityJS/src/main/java/net/liopyu/entityjs/client/living/KubeJSEntityRenderer.java
    title: EntityJS source at 5e49bbf (1.5.2), its renderer, its GeoModel classes and BaseLivingEntityBuilder; GPL 3.0
  - id: geckolib
    resource: ../../../reference/source/geckolib/common/src/main/java/software/bernie/geckolib/renderer/GeoEntityRenderer.java
    title: GeckoLib source at 94ccb57, GeoEntityRenderer, GeoRenderer, GeoModel, AnimationProcessor, GeoBone, GeoRenderLayersContainer and GeoRenderEvent; MIT
  - id: iris
    resource: ../../../reference/source/iris/common/src/main/java/net/irisshaders/iris/shadows/ShadowRenderer.java
    title: Iris source at eb7afb9, ShadowRenderer, MixinLevelRenderer and MixinGameRenderer
  - id: game
    resource: ../../../suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar
    title: The game's code as NeoForge 21.1.265 patches it (LivingEntity, ServerEntity, ClientPacketListener, EntityRenderDispatcher, LevelRenderer, VoxelShape)
  - id: citadel
    resource: ../../../reference/source/citadel/src/main/java/com/github/alexthe666/citadel/animation/LegSolver.java
    title: Citadel source at badebf6, LegSolver and EventLivingRenderer; LGPL by its gradle.properties
  - id: mowzie
    resource: ../../../reference/source/mowziesmobs/src/main/java/com/bobmowzie/mowziesmobs/client/model/tools/LegArticulator.java
    title: Mowzie's Mobs source at 86a37d2, LegArticulator and LegSolver; its own licence, read only
  - id: eme
    resource: ../../../reference/source/easy_model_entities/Common/src/main/java/de/markusbordihn/easymodelentities/api/client/EasyModelPartAnimator.java
    title: Easy Model Entities source at d87a68e, its client API; MIT for the code
  - id: pa
    resource: ../../../reference/source/playeranimator/coreLib/src/main/java/dev/kosmx/playerAnim/api/layered/IAnimation.java
    title: playerAnimator source at cb3227e, IAnimation and IBendHelper; MIT
  - id: azurelib
    resource: https://github.com/AzureDoom/AzureLib/tree/1.21.1/common/src/main/java/mod/azure/azurelib/common/animation/pose
    title: AzureLib, branch 1.21.1, its pose and ik packages and docs page inverse_kinematics.mdx, read 2026-12-16; MIT
---

# The short answer

Build our own small mod. It reads the world under a creature's feet after the animation has played, lowers the body, bends the knees, and holds each planted foot where it landed. It is client only, so it changes what is drawn and nothing about the fight.

- **One clean place to hook covers every creature we are likely to make.** GeckoLib announces each of its creature renderers through an event of its own, and EntityJS's are GeckoLib renderers, so the mod needs no patch into GeckoLib or EntityJS for stage 1.
- **One existing mod does half of it.** AzureLib has foot IK, but only for creatures written in Java on AzureLib, so the Leshy would have to leave EntityJS and GeckoLib.
- **Bending the legs is the small part.** In a simulation of the Leshy's own legs on broken ground, a planted foot hung in the air 36% of the time, with the legs bent or without. Lowering the body brought that to 10%, and everything together to 8%.
- **Stairs will not be perfect.** On a long flight of stair blocks a foot still hangs about a third of the time going down, and a tenth to a quarter going up, against 70% without the mod.
- **The Leshy needs a foot bone.** Its sole is part of its shin, so a bent knee tips the whole foot: by 31 degrees when the body comes down half a block. This is the one thing that is cheaper now than later (question 1).
- **The cost is small for a boss, and ten times and more what was first counted:** about 0.05 ms a frame for one Leshy in the game, and by the bench 0.3 to 0.4 ms for 30 walking near by and 0.43 to 0.74 for 30 sprinting. The limit set for it is half a millisecond for 30: kept at a walk, and at a sprint only on some readings (section 4, "What it costs").

# What the author asked

On 2026-12-16, to Gemini: "accounting for our current pipeline, how viable are inverse kinematics? Specifically, at this stage, for walking. We may later want it for allowing a model to reach out to, push off of, and hold objects."

The same day, to Claude: a session "in charge of planning and then building the IK mod, which will be a standalone mod that hooks with all of the relevant other mods for our entities and animations."

# What of Gemini's study held up

Its approach stands: the animation first, then a small correction on the legs.[^study] Four of its points change.

| Gemini said | What the code and the model say |
|---|---|
| The hook is `setCustomAnimations`, which needs a patch into EntityJS | A GeckoLib render layer, added through its public event, runs at the right moment for EntityJS creatures too (section 1) |
| The Leshy's legs are 2.6 blocks (42 pixels), and it needs no foot bone on blocks | Hip to sole is 38 pixels, 2.4 blocks; the 42 is the body's pivot. The thigh is 1 block and the shin 1.4. Without a foot bone the sole tips with the shin (section 4) |
| A step up moves the creature a whole block in one tick | On the client a step is already spread out: each tick moves a third of what is left while updates come every tick (EntityJS's default), so 0.33, 0.56, 0.70, 0.80 of the block, or it takes three ticks when they come every third.[^game][^ejs] It still starts at 6.7 blocks a second, so easing is still wanted |
| Lowering the body is one step among four | It is the step that does the work (section 4) |

# 1. The animation routes

Each route was read in the source clone in `reference/source/`. **The author can cut any line.**

| Route | Who uses it in the pack | Where a hook sits | How clean | Worth it |
|---|---|---|---|---|
| **GeckoLib creatures** | All of EntityJS's GeckoLib creatures, so the Leshy; any Java creature we write on it | A render layer added in `GeoRenderEvent.Entity.CompileRenderLayers`; its `renderForBone` on the model's empty top bone runs after the animation and before any other bone is drawn[^geckolib] | An event and a public class; no mixin | **Yes, stage 1** |
| **Other mods' GeckoLib creatures** | Mowzie's Mobs, Critters and Companions, Creeper and Enderman Overhaul, Biomes We've Gone, YUNG's Cave Biomes | The same layer | The same, by a data file | **Not now.** None of the 25 enderman and 22 creeper models has a knee. Two do have them with an empty top bone: Mowzie's Umvuthana, and the stick bug of Critters and Companions. Mowzie's Umvuthi, Sculptor and Elokosa have them too, but with boxes on the top bone, so they would need another hook (Biomes We've Gone's and YUNG's models not looked at). Possible later with a file and no code |
| **Vanilla creatures replaced by GeckoLib** | Enderman Overhaul's and Creeper Overhaul's replacements | A second event, `GeoRenderEvent.ReplacedEntity` | The same | No: no knees |
| **Citadel** | Alex's Mobs, Alex's Caves | Citadel's event `EventLivingRenderer.PostSetupAnimations`[^citadel] | An event | **No.** The big Alex's Caves dinosaurs already bend their legs to the ground with Citadel's own `LegSolver` |
| **Mowzie's older models** | Frostmaw | Its own code | - | No: it has its own leg solver[^mowzie] |
| **Easy Model Entities, for Easy NPC's people** | The pack's NPCs, where one uses such a model | `EasyModelPartAnimator`, but only the mod that draws the creature can pass one in, and it is not told which creature it is animating[^eme] | Needs a mixin, or a change in Easy NPC | **No for now.** Townspeople mostly stand on flat floors. Worth asking the developer for a way in if we want it |
| **Vanilla models** | Vanilla mobs, Rotten Creatures, Easy NPC's humanoids | A mixin into `LivingEntityRenderer` | A mixin | No: each leg is one stiff box |
| **Players** | playerAnimator, under Better Combat | An animation layer through `IAnimation`, a public interface[^pa] | An interface | **No for walking:** a player's leg is one box, and the mod that would bend it (bendy-lib) is not installed. A later hand on a ledge could use it |

Nothing in the suite draws a creature through GeckoLib today; Heddle uses it for props only.

**What the hook must respect** (each found in GeckoLib's code):[^geckolib]

- The top bone must be empty, since its own boxes are drawn before the hook runs. The Leshy's `leshy` bone is. The data check refuses a model whose top bone has boxes.
- Corrections go into the bones, never into the drawing position. The glow is a second drawing of the same bones without the hook, so a shifted drawing position would leave the glow behind.
- GeckoLib marks a bone as changed whenever it is written, and does not reset a marked bone next frame. The mod clears the mark after writing; otherwise a bone the clip does not move would keep the correction and add to it each frame.
- All creatures sharing a model share one set of bones, so nothing is remembered in them: each creature's state is kept by the mod, under its entity.
- The layer is handed the creature and the moment, not its turn or its size, and the renderer's own fields are closed. The mod works the placement out: the drawing position in the layer's `preRender` against the one in `renderForBone` gives the turn, the lengths of the second one's axes give the whole scale, and the creature's position at that moment gives the rest. The scale cannot come from comparing the two: the size set on the model (EntityJS's `modelSize`) is already in both, so it would cancel out and a resized creature's feet would be placed at the wrong height.
- EntityJS's `createCustom` creatures hand GeckoLib a wrapper, and nothing was found that keeps its position current. They are left out; the Leshy is not one.

# 2. An existing mod, or our own

A search of Modrinth and GitHub (2026-12-16; Modrinth's search misses things, so this is not proof) found one real candidate.

| | What it has | What it lacks for us | Licence |
|---|---|---|---|
| **AzureLib** 3.2.11 (2026-12-08, 1.21.1 NeoForge)[^azurelib] | Two-bone and many-bone solvers, joint limits, ground and look-at targets, client only | Works only on AzureLib's own animators, set up in Java: no EntityJS, no GeckoLib 4.9.4, no data files. Reads the raw ground under the foot each frame; its own help page covers "IK jitters on stairs". Does not lower the body ("add your own"), hold a foot in place or ease a step | MIT: its ideas and code may be used with its notice kept |
| Epic Fight | IK for its ender dragon | Tied to its own skeletons | GPL 3.0 |
| MaxCreateMC/FABRIK | A solver library, one line of description, no release found | Everything else | MIT |
| Citadel, Mowzie's Mobs | Leg solvers for their own creatures: ground height per leg, fixed bend amounts | Tied to their own models | LGPL; its own licence, so read only |

**The choice.** Moving the Leshy to AzureLib means writing each creature in Java, against the author's preference for EntityJS ([custom mobs](/proposals/custom-mobs.md)), adding a library, and still writing the parts that mattered most in the simulation. **Pick: our own mod.** The solver is textbook triangle maths and is written fresh. If anything of AzureLib's is taken, its notice goes in the jar and the file says so. Nothing is copied from EntityJS, Epic Fight, Citadel or Mowzie's Mobs.

# 3. One frame, in order

1. **With shaders on, Iris draws the shadows first.** Its hook runs just before the sky is drawn, so every creature inside the shadow's range is drawn once from the sun's side, then again in the normal drawing if it is in view.[^iris] Both use the same moment in time.
2. **GeckoLib may or may not play the animation twice.** It skips the second time only when the last creature drawn with that model is the same one at the same moment.[^geckolib] With one Leshy the bones still hold our corrected pose at the second drawing; with two they hold a fresh one.
3. **So the mod answers once per creature per moment.** The first drawing works out the pose and keeps it; any later drawing at the same moment writes the same pose back. Easing advances by the time passed and never by how often the creature is drawn, so shaders, a paused game and a low frame rate cannot change how it moves.
4. **Sodium** does not touch any of this: GeckoLib builds its own shapes, and no Sodium class is named by the hook.
5. **Creatures drawn in a screen** (a recipe viewer, a tooltip) are not in the world and are left alone.

# 4. The legs

## What the simulation showed

`prototypes/ik-mod/walk.js` walks the Leshy's real leg lengths and its stand-in Blockbench walk over blocks, seen from the side, with B-213's hitbox (1.9 wide, steps up one block), the game's falling, and the whole length of the sole read. It is a flat drawing of one gait in a straight line, so its numbers rank the parts and warn of the hard places; they are not a promise about the game. The table gives how much of the time a planted foot hangs more than a tenth of a block above its ground.

| Ground | No IK | Legs bent only | + body lowered | + step eased | + foot held where it lands |
|---|---|---|---|---|---|
| Flat | 0% | 0% | 0% | 0% | 0% |
| Half slabs, two on, two off | 12% | 12% | 5% | 5% | 2% |
| One block up, then down | 8% | 8% | 7% | 7% | 6% |
| Broken ground, up to a block | 36% | 36% | 10% | 9% | 8% |
| A rise of half a block each block | 53% | 53% | 16% | 10% | 5% |
| A fall of half a block each block | 57% | 56% | 20% | 18% | 16% |
| A long flight of stair blocks, up | 70% | 69% | 34% | 31% | 34% |
| A long flight of stair blocks, down | 72% | 72% | 32% | 33% | 30% |

Without IK a foot also sinks into the ground up to 14% of the time on stairs; with it, 4% or less.

- **Lowering the body is what plants the feet.** The walk keeps the legs nearly straight, so a foot cannot reach down at all until the hip comes down.
- **Holding the foot stops it sliding and twitching.** The stand-in walk slides about half a block a second underfoot even on flat ground, since its foot does not move back at an even speed (B-213 found the same); held, it slides none. The fastest jerk of a foot on slabs falls from 31 to 3 blocks a second.
- **Easing the step** takes the body's fastest rise on a one-block step from 8.8 to 3.6 blocks a second (6.7 with no IK at all).
- **Stairs are the hardest, and why:** the creature stands on the highest block anywhere under its wide hitbox, so on stair blocks its middle is about a block above the stair beneath it. Hills made of blocks and slabs are much kinder.

## The build beside the sketch

The mod's own code on 2026-12-16, walking the same grounds in GeckoLib's own bone classes (`WalkTest`, the stand-in walk at 1.17 blocks a second). How much of the time a planted foot hangs:

| Ground | Without | Step 1a as first built | Since the body sinks in time | The same, with a foot bone |
|---|---|---|---|---|
| Half slabs | 29% | 4% | 3% | 3% |
| One block up, then down | 12% | 8% | 7% | 8% |
| Broken ground | 31% | 9% | 7% | 8% |
| A rise of half a block each block | 52% | 8% | 3% | 6% |
| A fall of half a block each block | 57% | 21% | 17% | 15% |
| Stair blocks, up | 69% | 33% | 14% | 20% |
| Stair blocks, down | 72% | 37% | 34% | 38% |

A foot sinks at most 3% of the time, but 7% going up stair blocks, where the sketch had 4%. It counts a foot as planted a little differently from the sketch, so the two tables are read side by side and not subtracted. **The stairs figure depends on how the steps happen to fall on the stairs:** going up, steps a fifth shorter gave 22% and steps half as long 11%. Say "a tenth to a quarter", not 14%.

**What changed after step 1a:** the body used to start sinking once a foot was already down, and came up as fast as it sank. Now it starts as the foot comes down, sinks faster and rises more slowly. The climb is gentler as well: its fastest rise on stairs fell from 4.7 to 3.8 blocks a second. **The price is mostly in landings.** After any drop the body dips deeper and comes up 0.32 to 0.45 of a block, where it was 0.22 to 0.31, and on a two-block drop it falls at up to 12.2 blocks a second, where it was 10.8 (6.9 without the mod). Going down stairs the body dips at 6.1 blocks a second, where it was 5.5; without the mod it moves at 2.6, so most of that dip was there in step 1a already.

**What still holds stairs** (one thing changed at a time, no foot bone):

| Changed | Stairs up | Stairs down |
|---|---|---|
| As built then: crouch half a block | 14% | 34% |
| Crouch up to a whole block | 9% | 25% |
| No limit on the crouch | 2% | 12% |
| A hitbox half as wide | 13% | 34% |
| Steps a fifth shorter, as the Cascadeur walk's may be | 22% | 35% |
| Steps half as long | 11% | 15% |

- **The crouch limit was what was left, both ways:** the claws against the feet, as question 2 put it.
- **The wide hitbox does not matter:** halving it changed hanging by less than a point at eight step lengths (a reviewer's run).
- **Step length does, and not simply.** Going down, steps of about six tenths the length and under help; going up, only steps half as long do. Steps somewhat shorter hang more going up: 18% at nine tenths of the length, 22% at eight tenths. So the Cascadeur walk, whose steps may be a fifth shorter, may hang more on stairs than the stand-in does.

**What the foot bone buys** is flat feet, not longer reach. The tables above count the middle of the sole, so they do not see a foot standing on its edge. Planted soles in the same runs:

| | Tipped on average | At most |
|---|---|---|
| As the model is, on slabs, broken ground and stairs | 21 to 27 degrees | 34 to 72 |
| With a foot bone that stays level until the heel lifts | 5 | 25 |

The price is reach: a foot 10 pixels tall stays upright under the ankle, so a slanted leg covers a little less ground. Feet hang about 5 points more often on stairs, 3 on a gentle rise, and about as often elsewhere.

## A free crouch, and arms that give way

The author, 2026-12-16: "Do we need the half-block crouch to be a hard rule? Could we not have the crouch limit be a dynamic value, and have the claws implement ik when they would push against a surface?" Simulated first, then built the same day; the mod's own code gives the simulation's figures.

**It also answered a fault.** The half block was chosen to keep the claws out of the ground, and on long stairs up it did not: the arms swing forward into the next steps, and Tendon brings the body down to them. The claws were in the steps 51% of the time, up to 1.2 blocks deep, where without Tendon it is 1%. Question 2 had told the author a fifth.

- **The crouch** goes as deep as the ground asks up to six tenths of `crouch`, and nears the rest ever more slowly. `crouch` is now 1.25 blocks, set by the knees.
- **An arm** keeps its animation until a point of its hand is about to go into something. The hand is then lifted over it and the elbow folds, up to `fold` degrees (125 for the Leshy). It reads the ground 0.15 of a second ahead of the hand: without that it was still in the steps 19% of the time.

| Ground | Foot hangs: half block | Foot hangs: free | Hands in the ground: half block | Hands in: arms give way | Elbow at most |
|---|---|---|---|---|---|
| Half slabs | 3% | 3% | not measured | 0% | 53 |
| One block up, then down | 7% | 5% | 4% | 0.1% | 90 |
| Broken ground | 7% | 5% | 3% | 0% | 90 |
| A rise of half a block each block | 3% | 2% | 12% | 0% | 85 |
| A fall of half a block each block | 17% | 9% | 2% | 0% | 68 |
| Stair blocks, up | 14% | 10% | 51% | 0% | 125 |
| Stair blocks, down | 34% | 23% | 3% | 0.4% | 83 |

With a foot bone: 3, 5, 5, 4, 8, 15 and 21% hanging, and hands in the ground at most 0.4%. The body dips faster on single steps, broken ground and downhill (by up to 2 blocks a second) and slower on stairs; landings are no deeper than before. A foot sinks a little more often going up stairs, 9% of the time.

**What only the author can judge:** climbing long stairs the elbows fold 77 degrees on average, where the walk bends them 28, so the boss climbs with its arms drawn up. (He saw it on stairs on 2026-12-17: "Nothing looked wrong", so it stays.) `fold` lowers that: at 80 degrees the hands are in the steps about a quarter of the time.

**Not covered:** a wall higher than about a block and a quarter, where the hand still goes in; the claws' own small movements; far away (beyond six heights) the arms are left as animated.

## Hands that carry weight

The author, 2026-12-16, when the Leshy got a jog and a sprint on all fours: "It will need to do IK for the hands now as well." Simulated first on the sprint clip itself, then built as 0.3.0. The run is 7 blocks a second, 0.8 of a second a stride; each hand stands for about 0.15 of a second, and everything is off the ground between.

- **The pose says which gait it is.** An arm in the file may have a `palm`, two corners of the hand's flat face. While the animation turns that face down, low enough for a stride, the hand is a foot; otherwise it hangs free and gives way as before. No clip is named, so a blend between two gaits needs nothing.
- **The body leans with the slope and keeps one height for it.** With two feet the body sinks for the lower one. Doing that for each landing hand made it dive 0.6 of a block in a tenth of a second. So the ground under the whole creature is fitted with one straight line, followed smoothly, and the body runs as low over it as its limbs' stances ask. What the hands still lack downhill, the front alone dips for.
- **A limb in the air keeps the shape its clip gives it,** and turns to the ground from the top of its stride down. Held to the ground all the time, the hind legs folded up past the back downhill.

| Ground, at 7 blocks a second | Hands off, without | With | Hind feet off, without | With | Creature in free fall |
|---|---|---|---|---|---|
| Flat | 0% | 0% | 0% | 0% | 0% |
| One block up, then down | 26% | 5 to 7% | 17% | 3% | 6% |
| Hill, one up in four | 65% | 8 to 12% | 50% | 9 to 11% | 0% |
| Hill, one down in four | 100% | 8 to 11% | 76% | 13% | 35% |
| Slope, one up in two | 98% | 0% | 82% | 15 to 17% | 0% |
| Slope, one down in two | 100% | 1 to 2% | 99% | 26 to 27% | 70% |
| Stairs up, one in one | 100% | 4 to 8% | 88% | 35 to 38% | 0% |

Off: more than a tenth of a block over or in the ground while the clip has that limb down and the creature stands on something. The ranges are for 60 to 240 frames a second (without the mod, 60): at 60 the stride is 48 frames exactly, so the same moments of it come round each time, and the first figures, taken there alone, were a little kind. On flat ground the run is drawn as it was made.

**Where it does not reach:**

- **Long stairs of a block for each block.** At a sprint the creature outruns its own fall and is in the air 90% of the way down, and climbing them the hind feet slide 3 to 4 blocks a second. So the Leshy drops to its jog there (B-221). The jog climbs them with its feet off 2% of the time; down them it too is in free fall two thirds of the way, and its feet are off 48% of the rest (96% without).
- **The hind feet slide more on slopes with it,** 0.6 to 1.3 blocks a second against 0.4. The clip lands them with the knee almost folded shut, which leaves no room where the ground is high.
- **The thumb tips.** In the clip they are 1 to 1.4 pixels under the floor while the hand stands, and the left one 2.8 as the hand peels off. The hand could be lifted for them, but then the palm would hover. The cure is the thumb's own turn in the clip.

**Off a cliff** it is left to fall as it is animated: the line needs ground under more than half the creature, or it is none.

**Found on the way:** JOML 1.10.5's `Quaterniond.rotationX` puts its numbers in the wrong places, and mirrored the body. `Slope.lean` does its own.

**Not covered:** turning at a sprint, the claws going into a step ahead of a standing palm.

## How far a knee bends

The higher foot's leg folds as the body comes down:

| The body comes down by | Knee bend, as the model is | With a foot bone, ankle 4 pixels up | With a foot bone, ankle 10 pixels up |
|---|---|---|---|
| a quarter block | 54 degrees, foot tipped 22 | 56, foot flat | 63, foot flat |
| half a block | 77, tipped 31 | 80 | 90 |
| three quarters | 95, tipped 38 | 100 | 112 |
| a full block | 111, tipped 43 | 116 | 132 |

**The limit, and the claws.** The Leshy's claws hang low: half a block off the ground at their lowest in the walk. A crouch deeper than that puts them in the ground. So the limit started at **half a block**, counted from the higher of the two planted feet, until the arms could give way (the section above). Counted from the creature's own height, as a first draft had it, the boss floats on straight legs whenever only the edge of its hitbox is on a ledge. **The limit was not a wall, in the half-block build.** The body follows it smoothly, so while the boss climbs it trails below the limit: in the sketch it is past it for 19% of a long climb up stair blocks (1.2 blocks at worst), 8% of the way down them, 6% of a gentle rise, and 3% or less elsewhere. That measured the body; measured for themselves, the claws were in the steps far more often (the section above), and the arms that give way are the cure.

**The foot bone.** With one, the foot stays flat while the shin leans. Without one, the mod can only choose which edge of the sole touches. The Cascadeur export already adds a hidden foot and toe helper and throws their motion away on the way back ([Cascadeur](/playbooks/cascadeur.md)), so a real foot bone would also keep that motion. The choice comes best before the walk is exported. The model already has a seam 10 pixels up, where the lowest shin box ends: an ankle there means moving whole boxes into a new bone. Three thin trim boxes cross the seam (the bark strip on the front of each shin, from 4 to 17 pixels, and the right shin's moss tuft, from 8 to 13). They stay on the shin and will overlap the foot when the knee bends; if that shows, they are shortened. An ankle at 4 pixels, just above the toes, folds the knee less but cuts that box in two.

## The solver

- **A limb is two bones and an end.** Law of cosines, exact, no repeated guessing. The bend direction is fixed in the data (a knee forward), the joint stops short of straight, and a limb that cannot reach points at its target and never stretches.
- **An upper limb's twist has a limit of its own,** from the shoulder work in Cascadeur. Legs hardly need it; arms will.
- **Order:** body, then legs, then arms, because lowering the body moves the shoulders.
- **When is a foot planted?** When the animated foot is low and moving back under the body (or still, when the creature stands). This is read from the pose itself, with no table of clip times. It does not compare the foot with the ground's speed: the Leshy slows as it turns and plays its walk while turning on the spot, and that test then finds too few planted feet.
- **When does it let go?** A held foot may drift at most about a third of a block from where the animation wants it; past that it is dragged along. So a slow or turning creature slides a little and is never torn.
- **In the swing** the foot follows the animation's lift, raised over the higher of the ground beneath it and the ground where it will land.
- **Everything fades,** in and out over about a quarter second: IK is off in water, climbing, riding, lying dead or asleep, and for any clip the data names (a leap, a stomp). In the air it goes by the distance to the ground and not by the game's "on the ground" mark: a creature drops off every stair for a few ticks on the way down, and the mark alone would keep IK fading for much of the descent.

## Reading the ground

The mod asks the blocks for their real collision shapes, so slabs, stairs and snow layers count and grass does not. Fences count as 1.5 high, as they do for walking, and a foot ignores a surface higher than it could step. Four points a foot: toe, middle, heel, and the landing place. Other creatures, boats and moving Create machines are not ground in stage 1.

A trap found in the bench: the game's "top of this shape at this spot" takes the two sideways coordinates as Z, then X. The other way round, half of all stairs read wrongly. The first test is a stair in four directions.

## What it costs

For the plan, `prototypes/ik-mod/Bench.java` ran with the game's own block classes on this computer:

| Per creature per frame | Time |
|---|---|
| Two legs: bones to positions, solved, written back | 0.32 microseconds |
| Eight ground points, 27 block reads | 0.46 microseconds |

| In view | In the bench | If the game is five times worse | Share of a frame at 60 a second |
|---|---|---|---|
| 1 | 0.001 ms | 0.004 ms | nothing |
| 20 | 0.016 ms | 0.08 ms | 0.5% |
| 100 | 0.08 ms | 0.4 ms | 2.3% |

Two arms came later and are not in the bench: they read up to 24 more ground points for each creature near by, three times the eight above. The bench leaves out finding the right chunk and has everything warm in memory, so the middle column is the one to plan by. A creature's second drawing for shadows only writes the pose back. The line first set here, half a millisecond a frame for 100 creatures, is **superseded** (below); it is counted by a timer of its own and shown by its debug command.

**That plan was far too low.** In the author's game on 2026-12-17 one Leshy took 0.043 ms at a walk and 0.053 to 0.083 at a sprint (0.3.0). `CostBench.java`, on the mod's own code, gives the same for one creature, so it was used to find where the time goes:

- **The skeleton, not the ground.** A sprinting creature took about 20 microseconds with the code warm, and only 2 of them went on blocks. Each of some 17 turns of a bone placed all 17 bones again; the table above had counted two bare legs, each bone placed once.
- **One creature alone is the dearest.** Its code runs 60 times a second, too seldom for Java to make the best of it, and the rest of the frame pushes its data out of the processor's cache. So one costs 0.05 ms and ten do not cost ten times that. The timer's own two clock reads are lost in it, and his readings show one drawing a creature, so there was no second one for shadows.

0.3.1 does the same work without doing any of it twice: only a turned bone and what hangs from it are placed again, sines and angles are taken once, a block is read once a frame, bones are found by name once. Every bone is drawn as before (8.8 million numbers compared with 0.3.0's, the largest difference 0.00003 of a degree).

| | 0.3.0 | 0.3.1 |
|---|---|---|
| One creature walking, code warm | 10 to 12 microseconds | 3 to 3.5 |
| One creature sprinting, code warm | 20 to 24 | 6 |
| As in a game: 1 creature | 0.05 to 0.09 ms | 0.05 to 0.08 |
| 10 sprinting | 0.3 to 0.5 ms | 0.16 to 0.2 |
| 30 walking | not run | 0.3 to 0.4 ms; once 0.98, two seconds in |
| 30 sprinting | not run | 0.43 to 0.74 ms; once 1.6 |
| 100 walking | 1.5 to 3 ms | 0.9 to 1.3 |
| 100 sprinting | 2.5 ms and more | 1.1 to 2 ms |

The computer was also running other sessions' servers, so the lower ends are the better guide. At a walk 30 creatures stay under half a millisecond. At a sprint they are on it: three readings of six were under (0.43, 0.45 and 0.49) and three over (0.61, 0.74 and 1.6).

**The line now: half a millisecond a frame for 30 creatures near by** (the plan session's decision, 2026-12-17, not the author's word; he is told and can overrule it). The only creature with a file is a boss, and more than a few at once is unlikely. **It is looked at again before a common creature, one that comes in crowds, gets a Tendon file.** For 100, each creature's pose would have to be stored anew, packed for the processor's cache, with no promise of reaching it, or those far off updated less often, which shows; neither is done.

**By distance,** measured against the creature's height so a boss keeps its detail further out: full near by; one ground point a foot from about 6 heights; off, faded, from about 12 (for the Leshy roughly 30 and 60 blocks).

## The eased step, and what does not move with it

While it climbs, the drawn body trails the real one by up to half a block and is up after about two thirds of a second (`prototypes/ik-mod/step.js`; 0.8 of a block for a creature that sends its position every third tick).

| Part | What happens |
|---|---|
| Hitbox, and so every hit either way | Stays with the real position, so the drawn body sits a little below it while climbing and for as long as it crouches. A swing just above the head can hit, and one at the feet can miss |
| The round shadow under creatures | Drawn on the ground at the real position: right |
| A shader's shadow | Follows the drawn body |
| Name, fire overlay, lead | Stay with the real position, so a name tag rises first. Moving them too needs one mixin into the game's entity drawing; left out until something needs it |
| A rider | Would pop up while its mount eases. Easing is off while something rides, until the same mixin is added |
| Damage, knockback, pathfinding | Untouched |

# 5. The data

Two small files for each creature, in the resource pack side of a pack (`assets/`), so F3+T reloads them and a server never needs them. They are kept apart so a tool can rewrite one without touching the other.

**Written by hand,** `<creature>.json`:

```json
{
  "entity": "<the Leshy's ID, from B-213>",
  "top": "leshy",
  "lower": ["body", "left_leg", "right_leg"],
  "crouch": 1.25,
  "limbs": {
    "left_leg":  { "kind": "leg", "upper": "left_leg",  "bend": "left_shin",  "end": "left_foot",  "points": "forward" },
    "right_leg": { "kind": "leg", "upper": "right_leg", "bend": "right_shin", "end": "right_foot", "points": "forward" }
  },
  "off_during": []
}
```

`lower` names all three because the Leshy's legs sit beside its body in the model and not under it. The clips move the legs' positions too, so the mod starts from the animated position of a bone and never from its pivot alone. `end` may be left out for a leg with no foot bone.

**Written by a tool,** the creature's walk: B-213 already writes one, `minecraft/kubejs/assets/faetouched/gait/leshy.json`, with the stride, the walk's speed and the height of the sole, through `tools/mob-export.js`, which works for the stand-in walk and will for Cascadeur's. The mod reads that file rather than a second one; the tool adds the sole's corners, the ankle, and the height under which a foot counts as planted. The speed in it says how fast the creature should move for its feet not to slide; the clip's own speed is left alone, since changing it while it plays makes the pose jump (B-213).

**For the server, at stage 3 only:** a server cannot read `assets/`, and reaching needs to know how long an arm is and where its shoulder sits. Those few numbers go in a file of their own under `data/`, written by the same tool. Nothing in the stage 1 files has to move for it.

**The checks,** at every load, each naming the file, the bone and what was expected: a bone the model does not have, a chain whose bones are not one under the other, boxes on the top bone, a limb of no length, an unknown key. A creature that fails is drawn as if the mod were not there, with one log line, never a crash. The same checks run from a script with no game, through a JSON Schema beside the mod as the suite's mods have.

**To look at it:** a command draws the bones, the ground points and the targets over a creature and shows the time spent; a setting switches the whole mod off.

# 6. Where it lives

| | For | Against |
|---|---|---|
| **In `suite/`, marked standalone** | The build, its checks on the jar, the mutants, the server run, install and the tester pack's stamp all exist | The suite's rule "every mod requires Heddle" needs an exception: one flag in `tools/suite.js`, with a mutant proving a standalone mod that names Heddle fails |
| A folder of its own, like `fixes/` | Stands apart in the repository as well | A second copy of all those tools to keep up |
| Inside Faetouched Fixes | Nothing new | Not standalone, and Fixes is for patches to other mods |

**Pick: `suite/`, marked standalone.** What the author asked for is about the jar: it loads with NeoForge and Minecraft alone. I found no reason for Heddle: its scenes and rules serve blocks and players, and nothing here needs them.

- GeckoLib is optional, in a package loaded only when it is there. Without it the mod loads and does nothing.
- Stage 1 is for the player's computer only, harmless on a server. Stage 3 adds a server half.
- **No class of EntityJS is named,** which also keeps its GPL licence out of the question.
- KubeJS is not needed: the creature files can sit in KubeJS's own `assets` folder.

# 7. The stages

Each ends with something to look at.

**Stage 1, walking.** Needs the Leshy walking in the game (B-213) and question 1 answered.

| Step | What is built | What the author sees |
|---|---|---|
| 1a | The mod, the creature file and its checks, the body lowered and the legs bent, the step eased, the debug drawing | The Leshy standing with each foot on a different height, and climbing a block without the pop |
| 1b | Feet held where they land, lifted over edges, let go on a turn; the fades for air, water and death; distance | The Leshy walking a test track of slabs, stairs, ledges and snow, and turning on the spot |
| 1c | The walk file grown as above; the bench repeated in the game; installed | Nothing new: it stays right when the walk is exported again |

**Stage 2, pushing off.** The near arm meets a trunk or wall beside the creature, with a slight lean, and lets go as it passes. On each player's computer alone, so two players may see it differently. The elbow and shoulder limits are the work here.

**Stage 3, reaching and holding.** The server says what is reached for and how far along the reach is, so everyone sees the same thing. A script can ask for it.

**Shaped now, because it is costly to add later:**

- **A limb, not a leg:** the file, the solver and the checks speak of limbs of a kind from the first day.
- **A target is one kind of thing** whoever sets it: a point on a block or a creature, how strongly, and when to let go. The ground is the first setter, a wall the second, the server the third. A limb with several takes the strongest, and they fade into each other.
- **A small public interface** for another mod to set a target, kept as the suite keeps its `api` packages.
- **The order body, legs, arms,** and a place in the file for twist limits and a grip point.

**Left until it is wanted:** tails, spines and creatures with more than two bones a limb; walks made wholly by IK; climbing; other mods' creatures.

# 8. How it is tested

**With no eyes, at every build:**

- **The solver:** thousands of random limbs and targets. The end lands on the target when it can be reached; bones keep their length; the knee never bends backward or past its limits; a target moving smoothly never makes a joint jump, right through straight and out of reach.
- **Against GeckoLib's own bones:** the Leshy's real model posed by GeckoLib's classes, the foot measured through GeckoLib's own matrices, so a swapped sign or axis cannot hide; then the same at twice the size, by the model's scale and by the creature's own. GeckoLib's bone classes ran without the game in the bench.
- **The walk track:** `walk.js` rebuilt around the real code and the real clip, with a line each ground must keep for how often a planted foot hangs, how far a foot slides, and how fast a foot or the body may move. The lines are set after the first run of the real code, near the table above. They are tightened as the code improves, and raised only for a change that gains more than it costs, with the reason written beside them. The track adds what the sketch left out: long stairs both ways, a slow walk, a turn on the spot, and standing half off a ledge.
- **Once per moment:** drawn twice, drawn in either order with a second creature, paused, at 20 and 240 frames a second: the same pose each time.
- **The ground:** stairs in four directions, slabs, snow layers, fences and gaps as shapes built by hand, since the suite's plain tests may not start the game's registries (`suite/README.md`); then the real blocks in the suite's server run, which reads the same shapes.
- **Each guard broken on purpose,** as the suite's mutants do.

**In the game, still with no eyes:** the mod's own report (foot errors, slides, time spent) over a walk on the test track, read from a file; with and without shaders; with 1, 10 and 30 creatures; and one start on a server with the jar in.

**Only the author can judge:** whether the climb looks heavy, how deep the crouch may go and where the claws end up, whether bent knees show gaps between the boxes, and whether it beats the walk without it, stairs above all. One short pass for each of 1a and 1b, with the mod switched on and off on the same creature.

# Risks

- **Stairs may still look wrong:** going down, a foot still hangs a quarter of the time, and going up the arms are drawn up high. Only the author's eye can say.
- **The Cascadeur walk has not been simulated:** its export waits for a licence. The numbers here come from the stand-in.
- **Knees folded past 90 degrees** may open gaps between the boxes. Small hidden boxes at the joint would be the author's fix on the model.
- **A GeckoLib update** could move the moment a layer runs. The bone test fails if it does.
- **Other mods that draw a GeckoLib creature in their own way** skip the hook; that creature then looks as it does today.

# The author's answers

On 2026-12-16, asked "Do you approve the plan, and what are your answers for 159 to 162?":

| Question | His answer |
|---|---|
| 159 (question 1 below), the Leshy's feet | "A. You can have neon do the actual changes in cascadeur and blockbench to get the model, then document the adjustments to the process in knowledge." The Leshy gets its own foot bones, at the model's 10-pixel seam |
| 160 (question 2), the crouch | "A is fine for now." The limit started at half a block; since replaced by his own idea, a free crouch with arms that give way (section 4) |
| 161 (question 3), which creatures | "for A for now." Our own creatures |
| 162 (question 4), the name | "Sinew sounds cool, we'll run with that"; then, told that another mod has that name and ID, for 163: "Tendon" |

Stage 1 is being built. Stages 2 and 3 wait for his word.

**The mod is Tendon** (ID `tendon`, command `/tendon`, folder `suite/tendon/`). Sinew was taken: the Sinew on Modrinth is a library mod by platypushasnohat (MIT, 1.5.0) for NeoForge 1.21.1 with the mod ID `sinew`, and two mods with one ID cannot load together. On 2026-12-16 Modrinth's address `tendon` was free and a GitHub code search found no mod with that ID; CurseForge refuses scripts and was not searched.

# Questions for the author

**1. Should the Leshy get real feet before its walk is exported?** Today the foot and shin are one piece, so when a knee bends the whole foot tips up on its edge, like a ski boot.

- **A. Yes, split the foot off now, at the seam the model already has** (my pick). It is 10 pixels up, where the lowest shin box ends. In Blockbench you move each foot's boxes into a new bone, with no repainting. A thin strip of bark on each shin, and one tuft of moss, hang over the seam: leave them, or shorten them if they poke into the foot. Feet sit flat on steps, and Cascadeur's own foot motion can be kept. The Cascadeur setup has to be run again with the new bone, and the foot is a tall one.
- B. Yes, but lower, just above the toes. The knee bends less and the foot looks more like a foot. It means cutting a box in two and repainting it, as well as the Cascadeur work.
- C. Not now. See how it looks first. Nothing to do today; if it looks wrong, A or B is done then, and the walk is set up and exported a second time.

**2. How far may the boss crouch when one foot is lower than the other?** The deeper it crouches, the better its feet reach, but its claws hang only half a block off the ground.

- **A. Half a block** (my pick). Its claws just clear the ground when it stands or walks on rough ground. Climbing long stairs they still dip into the steps now and then, about a fifth of the time. On a full-block drop the lower foot hangs.
- B. About three quarters. Feet reach a little further, and the claws go into the ground whenever it crouches fully, and for about a third of a stair climb, unless the mod also lifts its arms, which would come with stage 2.
- C. A quarter. It stays tall and stiff, and feet hang on anything higher than a slab.

This is one number in a file, so you can change your mind when you see it.

**3. Which creatures is it for?**

- **A. The creatures we make ourselves** (my pick): the Leshy and those after it. Alex's Caves' dinosaurs and the Frostmaw already do this on their own, and most other mobs have no knees to bend.
- B. Ours, and then other mods' creatures that have knees, starting with Mowzie's Umvuthana.
- C. Ours, and the townspeople too. That one needs a change in Easy NPC or a patch into it.

**4. What is it called?** Your suite's names are short old words for a craft or its tools.

- **Foothold:** what it does first, and a word for a grip in general (my pick)
- **Purchase:** a firm hold to push or pull against; it fits feet, push-offs and hands best, but reads as buying
- **Tread:** how a creature walks, and the flat part of a stair
- **Hock:** the bending joint of a hind leg
- **Sinew:** what ties muscle to bone; something on Modrinth already has this address

The other four are free as addresses on Modrinth, and none is the ID of a mod in the pack.

# Open questions

- Whether a foot split from the Leshy's shin can take its motion straight from Cascadeur's hidden foot helper, or needs the rig rebuilt: for B-213's session and Cascadeur to show.
- Which models in Biomes We've Gone and YUNG's Cave Biomes have knees.
- The cost inside the game with many creatures. One Leshy, read from his game's log on 2026-12-17 (0.3.0): 0.043 ms a frame walking and 0.053 to 0.083 ms around the sprint, worst frame 0.22 ms. Ten Leshies in view, just spawned and wandering, took 0.114 ms a frame on average and 0.278 ms at worst (the author's game, 2026-12-17, Tendon 0.3.1). More than ten, and many at a sprint, are only benched ("What it costs").

[^study]: Antigravity conversation 79c4b718-2bf2-464e-aaab-27f84dbaee23, step 2674, 2026-12-16, read in full from its transcript on this computer. Leg lengths from `leshy.bbmodel`: pivots at 38 (hip) and 22 (knee), sole at 0.
[^ejs]: `KubeJSEntityRenderer extends GeoEntityRenderer`; `BaseLivingEntityBuilder` sets `updateInterval = 1`.
[^geckolib]: `GeoRenderLayersContainer.getRenderLayers` fires the event the first time layers are asked for. `GeoEntityRenderer.actuallyRender` calls `handleAnimations`, then `renderRecursively` for each top bone, which draws the bone's boxes, then its layers (`applyRenderLayersForBone`, only when not a re-render), then its children. `GeoModel.handleAnimations` returns early when the moment and `lastRenderedInstance` match. `AnimationProcessor.tickAnimation` resets only bones whose changed mark is off; `GeoBone.setRotX` and its kin set it. `AutoGlowingGeoLayer` draws through `reRender`. The installed 4.9.4 jar's code was compared with the clone on these points by an analyst and matches.
[^iris]: `MixinLevelRenderer` calls `pipeline.renderShadows` before `renderSky`; `ShadowRenderer.renderEntities` draws through the game's own `renderEntity`, with the tick fraction taken from the same timer as the normal drawing (`MixinLevelRenderer`, `MixinGameRenderer`).
[^game]: `ClientPacketListener` calls `lerpTo(..., 3)`; `LivingEntity.aiStep` moves by one part in `lerpSteps` of what is left; `ServerEntity.sendChanges` sends every `updateInterval` ticks. `EntityRenderDispatcher.render` draws the round shadow and the hitbox after taking the renderer's offset back off. `VoxelShape.max(Axis.Y, a, b)` takes Z as `a`, shown by the bench on an oak stair (1.0 at the back, 0.5 at the front).
[^citadel]: `LegSolver` reads a ground height per leg each tick; `SauropodBaseEntity`, `TremorsaurusEntity`, `TremorzillaEntity`, `GrottoceratopsEntity` and others in Alex's Caves use it. Alex's Mobs does not.
[^mowzie]: `LegArticulator` and `LegSolverBiped`, used by `EntityFrostmaw`. "All Rights Reserved unless otherwise explicitly stated."
[^eme]: `EasyModelPartAnimationContext` holds the part's name and swing values, no entity.
[^pa]: `IAnimation.get3DTransform`; bends go through `IBendHelper`, whose default does nothing.
[^azurelib]: `AzIkTargets.ground`, `AzIkSolvers.TwoBone` and `docs/azurelib/misc/animating/inverse_kinematics.mdx`.
