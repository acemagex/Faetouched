---
type: Pack System
title: The Leshy
description: The pack's first creature of its own, a five-block forest lord: what its body is made of, how its files are made from the Blockbench project, how it walks, jogs and sprints at the pace of its clips and changes between them, how it leaps, its test command, its box that follows its pose, the facts about its bones that inverse kinematics needs, and what is still a placeholder.
tags: [mobs, boss, animation, geckolib, entityjs]
mods: { entityjs: "1.5.3", geckolib: "4.9.6" }
status: draft
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T02:27:09Z }
files: [../../minecraft/kubejs/startup_scripts/faetouched_leshy.js, ../../minecraft/kubejs/server_scripts/faetouched_leshy.js, ../../minecraft/kubejs/server_scripts/faetouched_leshy_leap.js, ../../minecraft/kubejs/server_scripts/test_world/tests/m1_leshy.js, ../../minecraft/kubejs/server_scripts/test_world/tests/m2_leshy_leap.js, ../../art/blockbench/mobs/leshy.mob.json, ../../tools/mob-export.js, ../../tools/mob-paces.js, ../../tools/test-mob-export.js, ../../tools/test-mob-paces.js, ../../tools/test-leshy-leap.js]
sources:
  - id: gl
    resource: https://github.com/bernie-g/geckolib
    title: GeckoLib source at 4.9.4 (commit 94ccb57; GeoEntityRenderer, AnimationController, AnimationProcessor, GeoAnimatable, AutoGlowingTexture, GeoGlowingTextureMeta, RenderUtil), read 2026-12-16 in reference/source/geckolib
  - id: ejs
    resource: https://github.com/liopyu/EntityJS
    title: EntityJS source at 1.5.2 (MobEntityJS, BaseLivingEntityBuilder, KubeJSEntityRenderer, GlowingGeoLayerJS), read 2026-12-16 in reference/source/EntityJS
  - id: mc
    resource: https://www.minecraft.net
    title: Minecraft 1.21.1 client classes (SmoothSwimmingMoveControl; AttributeInstance.load and LivingEntity for the saved speed; PathNavigation and Path for the one-point path; read with javap from client-1.21.1-20240808.144430-srg.jar, 2026-12-16)
  - id: rhino
    resource: ../../minecraft/mods/rhino-2101.2.8-build.91.jar
    title: Rhino as installed (Context.callSync takes a lock, InterfaceAdapter.invoke calls it for every callback), read with javap 2026-12-17
  - id: clip
    resource: ../../minecraft/kubejs/assets/faetouched/gait/leshy.json
    title: The gaits measured from the clips in use, and the changes between them, written by tools/mob-export.js
---

# What it is

`faetouched:leshy`, an EntityJS mob drawn by GeckoLib: 33 bones and 133 cubes, a stag skull, a moss mantle, a glowing core, eyes and hands. Five blocks to the crown of the skull, about seven to the tips of the antlers. The author made it with Gemini (2026-12-14 to 16); its texture and glowmask are placeholders for him to paint over. It never spawns by itself.

**Only its body, its three ways of moving and its jump are built:** a walk, a hunched jog, a sprint on all fours, and a leap shown by command. The first two moves of its fight are designed by him and being built (B-224, "Its jump and its fight" below). Its drops, sounds, the rest of its fight and its place in the world are still his to design. Until they are in, it wanders, or comes to whoever calls it, and attacks nothing.

`/leshy spawn`, `come`, `stay`, `walk`, `jog`, `sprint`, `jump`, `auto`, `info` and `remove` (operators): what each does is in [COMMANDS.md](../../COMMANDS.md).

# How its files are made

`node tools/mob-export.js leshy` writes everything the game loads from `leshy_v2.bbmodel`, the three exports `leshy_v2_walk.glb`, `leshy_v2_jog.glb` and `leshy_v2_sprint.glb`, and `leshy.mob.json`, which names them, with no Blockbench or Cascadeur open. Nothing it writes is edited by hand. Run it again after any change to the model, the texture or the glowmask; it takes about 15 seconds, most of it working out the changes of pace.

**`leshy_v2.bbmodel` is the model to work on:** 33 bones, with a stomach, collarbones and toes of their own. The boxes and the texture are those of the two before it, `leshy_feet.bbmodel` (28 bones) and `leshy.bbmodel` (26, no feet), which are kept with their walks.

**The clips** were made in Cascadeur by Gemini Neon with the author (2026-12-16), who approved them there. How: [its report](../../art/blockbench/mobs/leshy-v2-locomotion-report.md) and [the playbook](/playbooks/cascadeur.md). Of the walk before them, which the v2 walk follows, he said in the game: "Leshy walk works as expected". Where the report's figures and these differ, these hold: they are measured from the files the game loads.

**After a change to a clip:** export the scene over its `.glb`, run that one command, restart the game (the speeds are read at startup). **A Leshy already in a world keeps its old walking speed,** since the game saves it with the creature:[^mc] `/leshy remove`, then `/leshy spawn`.

# How it moves

| | Stride | Speed, blocks a second | A planted foot or palm slides |
|---|---|---|---|
| Walk | 2.17 blocks in 2.4 s | 0.91 | 0.22 px |
| Jog | 3.36 blocks in 1.07 s | 3.15 | 0.24 px |
| Sprint | 5.60 blocks in 0.8 s | 7.00 | feet 0.44 px, right palm 0.88 px, left palm 2.76 px |

A sprinting player goes 5.6 blocks a second, so the sprint catches one.

- **The speeds come from the clips.**[^clip] For the walk and the jog the tool finds the foot that carries the creature and measures how fast it goes back. In the sprint both hind feet, and for a while everything, is off the ground, so its speed is how far its Cascadeur scene travels, checked on the feet and palms while they lie flat. Each clip always plays at its own speed: GeckoLib multiplies the whole time a clip has played by its speed, so changing the speed mid-stride makes the pose jump.[^gl]
- **The left palm's slide is the clip's own:** in the sprint that arm pulls back at 8.1 blocks a second while the creature goes 7.0, so no speed would cure it. The tool allows a palm 3 px. The thumb tips also dip up to 2.7 px under the floor there. Holding the hands where they land is [Tendon](/mods/tendon.md)'s.
- **A pace is a change to its `movement_speed`,** made by the server script and never saved with the creature. The client picks the clip from how far the creature really moved.
- **It turns slowly,** 4 degrees a tick at most, slowing as it turns and standing when the way ahead is more than 60 degrees off. That is vanilla's `SmoothSwimmingMoveControl` used on land.[^mc] It steps on the spot while it turns.
- **On open ground it goes in a straight line.** Vanilla's path finder goes from block to block in eighths of a turn, and it would slow at each corner. Where the line to its goal is clear it gets a path of one point instead;[^mc] round obstacles it uses the path finder, and never sprints, asked to or not. That finder looks at no more blocks than sixteen times the creature's follow range,[^mc] so a wall about forty blocks long stops it.
- **On long stairs it jogs.** It stops sprinting twelve blocks before a stretch that rises or falls six blocks or more within eight, and jogs until less than two blocks of the rise are left, `/leshy sprint` included; on the level before and after it may sprint (the plan session, 2026-12-16, on a suggestion from [Tendon](/mods/tendon.md)'s build): at seven blocks a second it outruns its own fall down such a flight and would be in the air nine tenths of the time.
- **It takes whole blocks** in its stride and never hops.
- **Coming to a caller** it sprints from more than 24 blocks off, jogs from more than 12 and walks the last 8, one pace at a time. These distances are placeholders.

# How it changes pace

GeckoLib changes clips by holding the pose it had and blending it to the next clip's **first frame**; only then does that clip run.[^gl] All three clips start with the left hind foot's landing, so a change at any other moment would drag the feet. So:

- **Each loop is written eight times,** each starting at another eighth of the stride: `animation.leshy.sprint`, `animation.leshy.sprint.1` to `.7`, and so for the walk and the jog.
- **`tools/mob-paces.js` works out every change beforehand,** for each sixteenth of the stride it can come at: which copy to start, how many ticks to blend (3 to 8), and how many to let the old clip run on first (up to 6). It plays them all, with the game's friction and the client's smoothing, and takes the one where feet and palms on the ground slide least, with a limit on how fast the head and the joints may move: without it, it stood up from all fours in three ticks. Into the sprint that is nearly always the copy that lands on its hands.
- **The startup script's `leshyClip` follows GeckoLib's clock** to know where in the stride it is, and changes once the speed is six tenths of the way to the next pace, either way. A speed in between keeps the clip it has, so it does not flicker.

The farthest a foot or palm on the ground slides over a whole change, at the worst of eight moments of the stride, with the real startup script on a copy of GeckoLib's clock (`tools/test-mob-paces.js`); simulated, not seen:

| Change | Slides | If every change started at the first frame, over 8 ticks |
|---|---|---|
| Walk to jog | 0.42 blocks | 2.74 |
| Jog to walk | 0.32 | 1.56 |
| Jog to sprint | 0.67 | 4.20 |
| Sprint to jog | 0.78 | 3.23 |

Stopping slides more: 0.85 blocks from the walk, which is every arrival, and 1.0 to 1.1 from a jog or a sprint. A sprint broken off to a walk, as at each end of `/leshy sprint`, slides 1.10. Setting off from standing slides 0.30 at a walk.

# The glow

The glowmask has 1,948 painted pixels, 1,200 of them at part strength. GeckoLib's own glow empties the body's texture under every painted pixel,[^gl] so part-strength hands would be see-through. EntityJS's glowing layer, left at its defaults, draws the texture it is given as a hard cutout.[^ejs] So the tool blends texture and mask into `leshy_glow.png`, drawn full-bright over the whole body, which is the mix the Blockbench preview shows.

# Its box

It is registered 1.9 blocks wide and 4.95 high, which is what the path finder uses: it needs a way two blocks wide and five high, and cannot pass under low branches. Measured on the clips, in blocks:

| | Top of its back or head | Antlers up to | Head reaches ahead of its middle | Claws reach ahead |
|---|---|---|---|---|
| Standing | 5.0 | 7.2 | 1.4 | 0.6 |
| Jog | 4.3 to 4.5 | 6.7 | 2.0 | 2.3 |
| Sprint | 2.7 to 3.4 | 5.6 | 2.8 | 3.3 |

**Its box follows its pose** (the author, 2026-12-17: "Definitely account for the hit box adjusting to match his model state"; B-224): 4.95 high standing, walking and rearing, 4.5 at a jog, 3.4 in the sprint, in the air and as it lands. It never grows into a block: under a roof it stays low until there is room, and does not suffocate there, though its eyes are in the roof; at its full height it does, like any creature. How: the startup script sets the box itself after each of the creature's ticks, on both sides. The size it is registered with does not change, so the path finder still looks for a way five blocks high, on which it can stand up.

**What that leaves wrong:** a box is square seen from above and 1.9 wide, so on all fours the head and arms still reach out of it ahead, by up to 2.4 blocks. Parts of their own that can be hit, for the head and the shoulders, come with the gore.

NeoForge's own event for a creature's size would change the size too, but not from a script: it is posted for every entity in the world, on the threads that make chunks as well, and every call into a KubeJS script waits for that script's lock.[^rhino] A script that itself waits for a chunk would then stop the server.

# Its jump and its fight

The author's design (2026-12-17), in his words, built one move at a time (B-224). The jump is built and shown by `/leshy jump`; when it jumps of its own accord waits for Instinct (B-225, B-228). **Every other move has its clips and a command that shows them, and no behaviour** (the plan session's word, 2026-12-17: the deciding and the fight come with Instinct, which would replace anything scripted now): `/leshy gore` (it sprints to and fro and gores at an armor stand each time it comes by), `/leshy grab` (it grabs a stand, lifts it, carries it three blocks and throws it) and `/leshy miss`. Nothing is hit, held or stunned. The climbs up two and three blocks have clips and nothing that shows them yet: they need the creature moved up the ledge on both sides, as the leap is. Clips, ticks and reach: `prototypes/leshy-moves/states.md`. Seen by the author on 2026-12-17 (test list pass U, on the revamped mod list and Java 25): "All of U is tested, Leshy is done."

> - When in a sprint, Leshy will attempt to jump up, down, and across difficult to navigate terrain, rearing back on it's legs before bounding towards it's targeted terrain. If the target is higher, it lands feet-first, transitioning into a recovering standing state, then reassessing if a jump is worth it, either jumping again, or sprinting again if the terrain is reasonable. If the target is even or lower, it lands hands first and maintains momentum into a sprint. Make sure these animations have good weight and a quick but noticeable wind up.
> - When sprinting towards a player, when within 5 blocks, leshy will quickly lower it's head to gore with it's antlers, knocking the player back and stunning them
> - When attacking a player at close range, and not sprinting, or after a gore attack, leshy will grab the player with one arm, lift them up, and path towards and throw them at the nearest 3 or higher wall, including trees.

Whom it attacks, and its box (the same night):

> The leshy attacks any player it senses, within, say, a 30 block radius. Very territorial. A leshy will not sense a crouching player within 10 blocks, and only 5 blocks if they are crouching and behind him.
>
> Definitely account for the hit box adjusting to match his model state.

Read as: a player on their feet is sensed within 30 blocks, a crouching one only within 10, and a crouching one behind it only within 5. Its box follows its pose.

How it should get over the land (2026-12-17; a design to come with the state tree, B-225, nothing built):

> I think we are going to need a more robust pathfinding solution. Mobs having to calculate paths block by block, especially going up hills, is just lacking. I'd like for mobs to be able to switch pathfinding states based on environmental conditions. Leshy has inverse kinematics, and is big. He should be able to physically climb up to three block tall ledges by lifting himself up. He should be able to path up slopes that are in one block increments, without having to do any right angle turning at all, by just placing the inverse kinematic points along the straight line up that slope.

He adds that the pathing will likely get more complex, and that "it is very unlikely the player will ever encounter more than one Leshy at once", so one creature may spend more on choosing its way than a common one could.

# How it jumps

Seen by the author on 2026-12-17 (test list pass T): "T passes - the decision system is a little jank for when it succeeds on deciding and performing a jump or not, but the animations look good for now." He leaves the deciding to the state tree and the way-finding ([Instinct](/archive/proposals/state-tree.md), B-228).

- **The clips:** `jump` out of the sprint (both hind feet brake, it rears to full height, coils, drives off into a held flight), `jump_stand` the same from standing, `land` on its hands and into the next stride, `land_feet` on its feet, a deep crouch and up. Made in Cascadeur by a Claude session, drafts the author may redo: [the playbook](/playbooks/cascadeur.md), "Moves played once". They are cut where the pose is nearly still, so only the hang between them stretches with the distance.
- **Where it lands:** `leshyLeap` is a plain function from a place and a goal to a landing, an arc, a cost in ticks and a plan, or the reason it will not. From 4 to 14 blocks off, 6 up to 12 down; ground under all of its box and half a block round it, nothing that burns, room to stand, and a way on from there. Higher by 1.5 blocks or more it lands on its feet, else on its hands. It needs 5.3 blocks of level run-up out of the sprint, 1.2 from standing.
- **One plan, played on both sides:** the server works the leap out, tells it once, and server and client move the creature by the same function. On the game's own smoothing the standing feet skate 0.4 blocks in the brake and it hangs just over the ground for seven ticks as it lands; played from the plan, 0.05 blocks and two ticks.
- **Into it from any moment of the stride:** for ten ticks it still goes at the sprint's speed, and the clip is brought round to the wind-up through another copy of the sprint, so the feet lift instead of being dragged. They slide 0.82 blocks at worst there, as in a change of pace; blended straight, 3.6.
- **Twenty ticks of sprint** come before a leap out of it: until then the clients are still changing its pace, and the way round through another copy needs a stride that runs.
- **[Tendon](/mods/tendon.md) lets go** during the two leaping clips (`off_during` in its file): it waits 0.3 seconds before it takes a creature to be in the air, and would stretch the hind legs after the ground until then.
- **It is drawn whenever it is loaded and near enough,** in sight or not: what is out of sight is judged by the box, and its antlers, head and arms reach blocks past a low one.
- **Put off its plan** by more than 0.3 blocks, by a block set in its way, it lets go and falls. A plan is not saved: loaded again in mid-leap, it falls.
- **Every number** is a placeholder, in `LESHY_LEAP` (`server_scripts/faetouched_leshy_leap.js`). Climbing a ledge of up to three blocks with its hands (B-226) will sit beside the leap as another such function; a switch there then keeps the leap to the sprint for those.

# For inverse kinematics

What [the mod that bends legs to the ground](/archive/proposals/ik-mod.md) (B-214) can count on:

- **The leg is three bones a side, and a toe:** `left_leg` (pivot -7, 38, 0 in model pixels), `left_shin` (pivot -7, 22, 0) and `left_foot` (pivot -7, 10, 0); the right side mirrors it at +7. Thigh 16 px, shin 12 px, ankle to sole 10 px: 38 px, or 2.4 blocks. The sole is 16 px from toe to heel; its front 3 px are `left_toe` (pivot -7, 0, -5), a child of the foot, which stays flat as the heel lifts.
- **The foot is not flat all the time it is down:** it lands toes up by 13 degrees and its toe leaves with the heel up by 22. In the air it goes to 17.6 and 26.0.
- **The arm:** `left_arm` (pivot -13, 62, 0), `left_forearm` (-17, 44, -1), `left_hand` (-17, 26, -4), the right mirrored; 18.5 px and 18.3 px. It hangs `body` > `stomach` > `upper_body` > `left_clavicle` > `left_arm`. The elbow bends with a negative X angle.
- **The hands carry it only in the sprint.** The palm is the inner side of the box `left_palm`: x -14, y 21 to 26, z -7 to -1 at rest (the right at +14). It lies flat for 0.52 to 0.71 of the stride on the left and 0.50 to 0.64 on the right, the left hind foot's landing being 0; the soles for 0.03 to 0.17 and 0.90 to 1.04. In the walk and the jog no part of a hand comes lower than 8.9 px.
- **The sprint's clips** are `animation.leshy.sprint` and seven more whose names add `.1` to `.7`.
- **The legs are children of the root, not of `body`.** Lowering `body` does not lower the hips, so a lowered body needs both legs moved by the same amount.
- **The clips move the legs' positions as well as their turns,** to keep them on the hips as the body sways. The converter does the same with the Cascadeur walk. Leg bending has to start from the animated position, not the pivot.
- **The top bone, `leshy`, holds no boxes and no clip moves it,** and the entity sends its place every tick (`updateInterval` 1, EntityJS's default). Both are needed by the mod, so both must stay; `tools/test-mob-export.js` fails if either changes.
- Every bone rests unturned. Of the positions, the clips move only those of `body`, `left_leg` and `right_leg`. The knee bends with a positive X angle in the animation file.
- `gait/leshy.json` holds the walk's stride, speed and sole height at its top, and the same for every pace under `paces`.

# Checked

- `node tools/test-mob-export.js`: the files against Blockbench's own compile, the gait, the guards, the way back from Cascadeur on an export made by the test, and the Leshy built from its real exports, with the bones [Tendon](/mods/tendon.md)'s file names.
- `node tools/test-mob-paces.js`: the copies and the sprint's measure; and the real startup script on a copy of GeckoLib's clock, at 13 to 144 frames a second: each speed shows its own clip, each change comes at the copy the table names, a speed that jitters or hangs between two paces does not flicker, the feet slide in each change as said above, where a table read six ticks off, as the first version's was, is seen to slide 1.7 to 3.9 times as far between paces; and from every hundredth of a block on a flight of stairs, up and down, the server script knows it is on stairs until the last two blocks.
- `M1` in the test world (`node tools/headless-test.js run --flat --test-world M1`): all 14 rows pass in the full pack with 254 jars (2026-12-16, `2026-12-17T062334Z-pack-1`). On the straight, to and fro, it moved 0.04529 blocks a tick at a walk (883 ticks), 0.15757 at a jog (254) and 0.35022 at a sprint (114), every tick within 0.03% of what the clip needs. Called from 54 blocks off, slantwise to the grid, it walked, jogged, sprinted, jogged and walked, and stood 4 ticks after arriving. Six times up or down twelve steps, four of them with the sprint asked for, it never sprinted on the steps. On an earlier copy with the stairs rule and the facing rule broken on purpose, the rows for turns and stairs failed and the other 12 passed.

- `node tools/test-leshy-leap.js`: the leap without the game. On made-up land, random land included, whatever it agrees to is flown clear and stood on, and four copies of the script with a rule taken out are caught; and the real startup script on a copy of GeckoLib's clock and the client's smoothing, told 0 to 5 ticks late, at 13 to 144 frames a second: the clips in order and on time, a second leap straight after the first, no jump in its place, the feet's slide as said above, its box.
- `M2` in the test world: `/leshy jump` over a gap six wide, up four blocks, down seven, over eight blocks of lava and from standing, each to its plan within 0.06 of a block every tick; it refuses an island three blocks wide; a wall set in its way in mid-air breaks it off; killed in mid-air it lets go; its box under a roof; a look for a leap takes about 4 ms when it finds none and about 8 when it finds one. All ten rows, and the 14 of `M1` beside them, pass in the full pack (`2026-12-17T211416Z-pack-1`). With two rules broken on purpose, the two rows for them failed and the seven others there were passed (2026-12-17).

# Open questions

- **The shin's bark strips** (`left_shin_bark_front`, `right_shin_bark_front`) hang 6 px below the ankle. In the walk their lower ends sink into the foot, 1 to 5 px behind its front face, and the strip stands off the shin above it by the 1 px it has at rest (drawn from the written files, 2026-12-16). Left as they are (the author, 2026-12-16: "We'll leave the bark strips for now"): cut at the ankle, with the lower half on the foot, they look nearly the same.
- **The jump is seen by the author** (2026-12-17): "the decision system is a little jank for when it succeeds on deciding and performing a jump or not, but the animations look good for now." The deciding is left to the state tree; his 27 goals, with the land round them, are kept for it in [real land](../../prototypes/way-finding/real-land/README.md).
- **The jog, the sprint, the changes of pace and the stairs are seen by the author** (2026-12-17, with Tendon 0.3.0): "All of Q and R work. [...] Nothing looked wrong."
- Its idle is a placeholder written by hand. **An idle must name every bone the walk, the jog or the sprint moves** (28), at rest if it does nothing with it: GeckoLib takes a bone the next clip does not name back to rest in 5 ticks, and blends the named ones over the change's own ticks.[^gl] `tools/test-mob-export.js` checks it.
