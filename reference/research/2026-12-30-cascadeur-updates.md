---
title: "Cascadeur: every update, and what it is worth to us"
summary: "All 61 versions of Cascadeur up to 2026.3.2 with their 262 additions, and the twelve worth trying first, each with how to try it. Read, not tried."
kind: reference
status: active
updated: 2026-12-30
---

# Cascadeur: every update, and what it is worth to us

Every version of Cascadeur from the first public test in February 2019 to 2026.3.2 of 15 December 2026, and what each one added. Written on 30 December 2026.

Notes are in our own words, and each version links to the maker's text. "Says the maker" marks a claim that we haven't tested, and praise such as "much better" is always the maker's. Nothing was tried for this list: it was read.

61 versions, 262 additions. **12 are marked as highlights (★)**, and 28 more belong to one of them as a later step.

"Hardspace" is a co-op mod for another game whose animations are made the same way; what is marked for it alone doesn't concern this pack.

## Most worth trying, best first

"Alpha" is the maker's word for an early version that can still change.

1. **[AutoPosing for four legs](#1-autoposing-for-four-legs)** (2025.3, Pro, alpha at first; Faetouched): A few points on paws, hips and head pose a whole animal, for the hounds and for the Leshy on all fours.
2. **[Interaction with Environment](#2-interaction-with-environment)** (2024.1, Pro; Faetouched, Hardspace): Ledges, walls and steps become solid for the program's physics (it corrects weight, balance and flight), which so far knows only flat ground.
3. **[Collision Penetration Cleaning on the own body](#3-collision-penetration-cleaning-on-the-own-body)** (2026.1; Hardspace): Pushes a body's own parts out of each other, the fault that Hardspace's checks still find in finished moves.
4. **[Animation Layers](#4-animation-layers)** (2026.2, still alpha; Hardspace, Faetouched): Lay a correction over a finished move, turn it up or down, or take it away again, without touching the move.
5. **[Fulcrum Motion Cleaning](#5-fulcrum-motion-cleaning)** (2023.1; Faetouched): Holds a standing foot on its spot and mends knees that snap straight, two faults we now look for and mend by hand.
6. **[Cycles that travel](#6-cycles-that-travel)** (2022.2EA; Faetouched, Hardspace): Repeats one stride and carries the body forward each time, which we now do with scripts of our own.
7. **[Drag Recorder](#7-drag-recorder)** (2026.3.2; Hardspace, Faetouched): The path and rhythm of a hand can be acted out with the mouse, instead of being described.
8. **[Easing](#8-easing)** (2026.2; Hardspace, Faetouched): Makes a stretch start or stop more slowly without moving its path, which is where a heavy body gets its weight.
9. **[Two figures that touch](#9-two-figures-that-touch)** (2024.2, alpha at first; Faetouched, Hardspace): Two bodies in one scene push and hold each other, for a Leshy that grabs a player or a crew mate who gets carried.
10. **[Few keys instead of many](#10-few-keys-instead-of-many)** (2024.1; Hardspace, Faetouched): Turns a move with a key on every frame back into a few key poses, so that a finished clip can still be changed.
11. **[The program's own script door](#11-the-programs-own-script-door)** (2026.2; Faetouched, Hardspace): Cascadeur now has its own way to take orders from an AI session, so a repair made by hand in somebody else's add-on can go.
12. **[IK Chains](#12-ik-chains)** (2026.3; Faetouched): Rigs for spiders, snakes, tails and tentacles, with a tool that makes many legs walk.

## The highlights one by one

### 1. AutoPosing for four legs

Faetouched. Since 2025.3 of 2025-11-27: [notes](https://cascadeur.com/help/category/303), [help page](https://cascadeur.com/help/tools/animation_tools/autoposing). Licence: Pro.

A few points on paws, hips and head pose a whole animal, for the hounds and for the Leshy on all fours.

- **The maker says:** Marked alpha (an early version) when it came. Since then neither the notes nor the help page use the word, but no note calls it finished either. Such animals are understood, and there is a form that makes their rig (the skeleton with handles that an animator moves). Three later versions made the posing better, 2025.3.3 "significantly".
- **For us:** Two jobs in Faetouched. The hound's bite from standing needs a clip of its own: now it is the running bite without its legs. And the Leshy's sprint on all fours comes from a rig for two legs, with every paw typed in as numbers.
- **In use?** Not in any clip yet. Hardspace tried it on copies on 2026-12-24: with 5 points the Leshy still read as a gallop, and with 8 points half of its joints were within 7 cm of the present sprint.
- **Trying it:** A rig in a rest pose on all fours, with a joint for every slot of the maker's form except the tail. Then the missing piece: the way back to GeckoLib (the part of the game that plays our creatures' moves), which nobody has written yet.
- **How sure:** Fairly sure. It took our own blocky body. Open is whether the result looks better than what we have.

### 2. Interaction with Environment

Faetouched, Hardspace. Since 2024.1 of 2024-03-19: [notes](https://cascadeur.com/help/category/218), [help page](https://cascadeur.com/help/category/220). Licence: Pro.

Ledges, walls and steps become solid for the program's physics (it corrects weight, balance and flight), which so far knows only flat ground.

- **The maker says:** Things in the scene with a simple solid shape on them count for physics. The help page names four kinds: box, capsule, a model's own shape, and its outer hull. Since 2026.2, AutoPosing lays hands and feet on the surroundings too.
- **For us:** Faetouched: our guide says that physics knows only the ground at height 0. So every landing is solved at floor level in a scene of its own, and the Leshy's two climbs are typed in without physics. Real ledges could end both. Hardspace: pushing off a wall, holding on and bracing, which its page lists as untried.
- **In use?** Not with floors or walls. On 2026-12-30 Hardspace tried something close: seven stiff parts of the suit, hung on its bones, as solid things. Physics came out the same with them on and off, and the cause isn't known yet.
- **Trying it:** One scene with one box as a ledge under the Leshy's landing, and the same scene without it. Look first whether the box shows up in the Physics Assistant (the see-through helper body): the help page says that physics counts it from then on.
- **How sure:** Half sure. The maker is clear about boxes and walls that stand in the scene, but our only try so far, with parts that hang on the body, did nothing.

### 3. Collision Penetration Cleaning on the own body

Hardspace. Since 2026.1 of 2026-04-09: [notes](https://cascadeur.com/help/category/312), [help page](https://cascadeur.com/help/category/310).

Pushes a body's own parts out of each other, the fault that Hardspace's checks still find in finished moves.

- **The maker says:** The help page opens with a figure that runs into itself, before and after. The own body counts as a "dynamic" collision, a switch of its own. Since 2026.3 the solid shapes can be pulled to size by hand or made from the skin.
- **For us:** In the finished burning, the forearms still sit about 3 cm in the chest, just over our limit of 2.5, and gloves have to be led around helmet and arms with extra poses. This would replace part of that handwork. It can only push apart, never lay a hand on a surface.
- **In use?** Not this way. Hardspace had it on as a part of physics (no harm, no effect; since 2026.2 that part leaves the own body out), and on 2026-12-30 by itself against stiff suit parts (no effect). In the trial's script the switch for the own body was off.
- **Trying it:** The trial's script already starts the tool. Switch "dynamic" on, choose a stretch of the timeline, and set "Muscle stiffness" of the arms below 100, since 100 means "leave it". Then fit the shapes of chest and helmet, which are coarse boxes and capsules from the rig tool.
- **How sure:** Half sure. It is made for exactly this case, but we haven't seen it work on the suit.

### 4. Animation Layers

Hardspace, Faetouched. Since 2026.2 of 2026-08-06: [notes](https://cascadeur.com/help/category/319), [help page](https://cascadeur.com/help/category/318).

Lay a correction over a finished move, turn it up or down, or take it away again, without touching the move.

- **The maker says:** Marked alpha in 2026.2, and the help page still says so today. Since 2026.3 a layer can add to the move or replace it, with a weight for each part of the body.
- **For us:** Hardspace: when the arms should be higher in a move whose physics is done, that is one layer instead of posing and solving again. Faetouched: the Leshy's goring while it sprints and its carrying while it walks are laid over the base loop by a script of ours (mob-overlay.js); here one would see it while posing.
- **In use?** No.
- **Trying it:** One finished clip, the arms raised in a layer that adds, then export and our usual checks. By mouse at first: whether a script can do it isn't known. The help page names the limits: the weight can't change over time, all layers must be merged before the rig is opened, and layers can't be exported by themselves.
- **How sure:** Fairly sure. Small corrections are what it is made for. Large ones can pull hands off what they touch.

### 5. Fulcrum Motion Cleaning

Faetouched. Since 2023.1 of 2023-05-19: [notes](https://cascadeur.com/help/category/202), [help page](https://cascadeur.com/help/category/206).

Holds a standing foot on its spot and mends knees that snap straight, two faults we now look for and mend by hand.

- **The maker says:** Finds the feet that carry the body and keeps them in place. Since 2025.1 it mends feet that jump for a moment, since 2025.2 knees too, and it can keep to the key poses (the poses set by hand; the program fills in the frames between them).
- **For us:** The Leshy's knee that snapped open by 33 to 47° in one frame when it jumped off (number 15 in our list of faults) was cured with extra poses. In its walk the landing foot still shifts by about 1.6 pixels, which was accepted. Useless for Hardspace, where nothing stands.
- **In use?** No.
- **Trying it:** One run on a copy of the Leshy's walk and one on a jump, with and without "only keys", then our two usual checks. The program's list of commands has both, so a script can start it.
- **How sure:** Half sure. It is made for feet like ours, but a foot that is one stiff block may confuse it.

### 6. Cycles that travel

Faetouched, Hardspace. Since 2022.2EA of 2022-09-15: [notes](https://cascadeur.com/help/category/193), [help page](https://cascadeur.com/help/tools/timeline_tools/animation_cycles).

Repeats one stride and carries the body forward each time, which we now do with scripts of our own.

- **The maker says:** A loop can repeat on the spot, or start each time where the last one ended, with or without turning further.
- **For us:** Faetouched lays four strides behind each other by script and closes the seam in two passes, so that physics can settle. Hardspace lays each loop out three times for the same reason. A change to one stride would then show in all of them at once.
- **In use?** No.
- **Trying it:** One stride of the Leshy's walk as a cycle that shifts, then physics over four repeats. The open question is whether physics works through the repeated part at all. The help page says that cycles can't be copied and can't be stretched.
- **How sure:** Unsure. The loop itself works for certain, but whether physics goes with it is nowhere written.

### 7. Drag Recorder

Hardspace, Faetouched. Since 2026.3.2 of 2026-12-15: [notes](https://cascadeur.com/help/category/331).

The path and rhythm of a hand can be acted out with the mouse, instead of being described.

- **The maker says:** One line in the notes of 2026-12-15 and no help page yet. The program's own files say more: it waits up to 15 seconds for the first drag, records up to a minute, and writes a key on every frame.
- **For us:** Hardspace: patting out flames, a wipe along the arm, a push off a wall. Faetouched: the swipe of a claw or the sway of a head. It gives timing that no number gives, and could replace a reference film for one hand.
- **In use?** No. It is two weeks old.
- **Trying it:** A person at the mouse: Scripts menu, Drag Recorder. Afterwards the many keys have to become few (highlight 10).
- **How sure:** Unsure. We know it only from the program's own files, and mouse moves may come out shaky.

### 8. Easing

Hardspace, Faetouched. Since 2026.2 of 2026-08-06: [notes](https://cascadeur.com/help/category/319), [help page](https://cascadeur.com/help/category/317).

Makes a stretch start or stop more slowly without moving its path, which is where a heavy body gets its weight.

- **The maker says:** It changes only how the frames are spread along the path. It works on ordinary curves between key poses.
- **For us:** Hardspace: burning had to be made again because it looked rushed, which meant new times for its key poses. Faetouched: heavier starts and stops for the Leshy. Its place is before physics, or after taking physics over on key poses only (highlight 10), since frames that physics wrote down one by one have no curve left.
- **In use?** No.
- **Trying it:** By mouse, on one pose-to-pose passage. Whether a script can set it isn't known.
- **How sure:** Fairly sure. It is a small, simple tool. How much of it is left after physics has to be seen.

### 9. Two figures that touch

Faetouched, Hardspace. Since 2024.2 of 2024-09-12: [notes](https://cascadeur.com/help/category/260), [help page](https://cascadeur.com/help/category/200), [the report on the two bears](https://cascadeur.com/blog/view/indie-game-spotlight-wolfquest).

Two bodies in one scene push and hold each other, for a Leshy that grabs a player or a crew mate who gets carried.

- **The maker says:** Marked alpha in 2024.2; later notes no longer use the word. In jumps as well since 2025.2, better in 2025.3, and limp bodies touch each other since 2025.1.
- **For us:** Faetouched: the Leshy's grab, carry and throw are posed today without the weight of a player in them. Hardspace: carrying a crew mate or a body.
- **In use?** No.
- **Trying it:** A player's body beside the Leshy in one scene, the hands tied to it, then physics on both. Each figure has to be exported by itself: an animator who does this with two bears wrote an exporter of their own for it, says the maker's blog.
- **How sure:** Half sure. It needs a second rigged body first, and we haven't tried any of it.

### 10. Few keys instead of many

Hardspace, Faetouched. Since 2024.1 of 2024-03-19: [notes](https://cascadeur.com/help/category/218), [help page](https://cascadeur.com/help/category/221).

Turns a move with a key on every frame back into a few key poses, so that a finished clip can still be changed.

- **The maker says:** Animation Unbaking picks key poses and curves by itself, with sliders since 2025.1. Since 2026.2, taking over physics asks whether to write all frames or only the keys.
- **For us:** Both projects: a clip whose physics is taken over has a pose on every frame, so a later wish means going back to the scene before physics. Hardspace's page still says to switch "Fixed interpolation" on for this step; since 2026.2 that is no longer needed.
- **In use?** Just begun: Hardspace's newest scripts (2026-12-30) turn drafts into few keys this way. Not used by Faetouched.
- **Trying it:** Take over physics with "only keys" once and measure how far the move strays from the full version.
- **How sure:** Fairly sure. Calm moves should need few keys, fast ones more.

### 11. The program's own script door

Faetouched, Hardspace. Since 2026.2 of 2026-08-06: [notes](https://cascadeur.com/help/category/319), [menu page](https://cascadeur.com/help/category/320).

Cascadeur now has its own way to take orders from an AI session, so a repair made by hand in somebody else's add-on can go.

- **The maker says:** A simple MCP server came in 2026.2. In 2026.3 it can be switched on and off and ignores web pages; 2026.3.1 lets a script close questions.
- **For us:** Faetouched uses a third party's bridge with a patch made by hand, so that opening the rig asks no question. Reinstalling it loses the patch. The program's own files hold a way into the rig that opens no question, so the patch may not be needed.
- **In use?** Partly: both projects already talk to the program's own server, Faetouched to the patched bridge as well.
- **Trying it:** Open the rig once through the program's own way, with a scene that nobody needs, and see that no question appears.
- **How sure:** Fairly sure. It was read in the installed files, but not run.

### 12. IK Chains

Faetouched. Since 2026.3 of 2026-11-26: [notes](https://cascadeur.com/help/category/327), [help page](https://cascadeur.com/help/category/328).

Rigs for spiders, snakes, tails and tentacles, with a tool that makes many legs walk.

- **The maker says:** Any limb can be a chain, and a chain can react to things around it. For the walk you set the length, height and duration of a step.
- **For us:** Faetouched only, and only once a creature with many legs or long limbs is wanted: the pages I read plan none. It would then replace posing each leg by hand. Careful with older rigs: 2026.3 settles poses in a new way, so a rig made before it has to be made anew, or run with the setting "Legacy Relaxation".
- **In use?** No.
- **Trying it:** Nothing now. Before the first such creature: a plain body with six stick legs, walked over flat ground.
- **How sure:** Unsure. It is five weeks old, and we know it only from the maker's page.

## Good to know

- **What Pro has over Indie.** Physics against solid things, AutoPosing for four legs, carrying moves over to other figures, linked scenes, more AI credits, and no limit on income ([price page](https://cascadeur.com/plans), December 2026). A yearly plan leaves you, for good, the versions that came out during that year.
- **The AI Cloud stays off.** It would send films, models or moves to the maker's server, which Hardspace has ruled out. Little is lost: its motion from words [builds on Kimodo](https://cascadeur.com/help/category/329), and Hardspace already makes drafts with Kimodo locally.
- **Traps that are mended.** Physics filters no longer act twice (2022.3). Leaving the rig mode no longer crashes over what is still selected (2026.3.2). Opening scenes no longer eats memory (2026.3), but our 4.7 GB on a long scene were measured after that, so they have another cause.
- **Not mended.** The crash on closing a scene, which Hardspace saw 34 times on 2026-12-24. No note up to 2026.3.2 mentions it. So: save first, and start the program anew for each scene.
- **Changed starting values.** Since 2025.2 every part of physics starts switched on, although the help page on its settings still says that most are off. Since 2026.2 loose parts meet the floor in another way. A rig or a recipe from before can behave differently.
- **What the maker plans.** On its [public plan](https://trello.com/b/oNlIizJh), for about the next year and "subject to change": simpler four-legged figures, tying skin to bones inside the program, curves for the path of a move, and better motion from video. A library of poses has no date.

## All additions, oldest first

★ is a highlight. "Belongs to" names the highlight that an entry is a later or earlier step of.

### 2019

**2019.1b**, 2019-02-28 ([notes](https://cascadeur.com/download), short text only)

- **First public test version:** The program with prepared scenes and sample moves to learn from.

**2019.2b**, 2019-04-24 ([notes](https://cascadeur.com/download), short text only)

- **Film export:** Saves an animation as a video.
- **FBX export:** Saves a move as FBX, the file that most 3D programs and game engines read.
- **More sample scenes:** New scenes to work with.

**2019.3b**, 2019-08-06 ([notes](https://cascadeur.com/download), short text only)

- **AutoPosing, first try:** You place a few points, such as hands and feet, and a trained network puts the rest of the body into a believable pose. Rebuilt in 2019.4b and 2022.1EA; for any human-like figure since 2021.1EA. In use: Faetouched, Hardspace.
- **FBX import:** Brings in the shape of a figure of your own, still without a rig (the skeleton with handles that an animator moves).
- **Pictures and Collada files:** Loads pictures for surfaces and handles Collada (.dae), an older exchange file.
- **Two kinds of FBX:** It can be written as readable text or in the compact form.
- **First four-legged sample:** A sabre-toothed tiger to try things on.
- **Stable axes shown:** Shows the axes around which a turning body stays steady.

**2019.4b**, 2019-10-10 ([notes](https://cascadeur.com/download), short text only)

- **Rigs for own figures:** A first, basic way to give your own model a rig.
- **New AutoPosing network:** A second version of the network that completes a pose.
- **Faster flight ghosts:** Ghosts are see-through copies of the body at other moments; these show the path of a jump.
- **New way to find support points (alpha):** Support points (the maker calls them fulcrum points) are the spots where a body rests on something. Physics needs to know them.

**2019.5b**, 2019-12-17 ([notes](https://cascadeur.com/help/release_notes/20195b))

- **Dark theme (alpha):** A dark look for the program; the standard since 2022.3.
- **Elbows and knees follow:** AutoPosing counts in how hands and feet are turned.
- **Rig as a text file:** The plan of a rig can be saved as a file (JSON).
- **Lines between points:** Draws lines between the handles of a rig, so that a body is easier to read.
- **Support points and priority frames:** The support tool respects priority frames, the frames that physics has to leave as they are.
- **New import and export menus:** The menus for files were made over.

### 2020

**2020.1b**, 2020-07-30 ([notes](https://cascadeur.com/help/release_notes/20201b))

- **New core:** The inside of the program and its windows were rewritten, and it runs faster.
- **Twist bones:** Extra bones along an arm or leg that share out its twisting, so that the skin does not wring.
- **Several centres of mass:** A figure can have more than one balance point.
- **Easier joints:** Hinges (joints that bend one way, like a knee) and mirrored joints take fewer steps.

**2020.2b**, 2020-09-29 ([notes](https://cascadeur.com/help/release_notes/20202b))

- **Quick Rigging:** Makes the rig of a human-like figure from a form with one slot for each bone. In use: Faetouched, Hardspace.
- **Simpler flight paths:** The path of a jump is easier to set, and its ghosts can be shown for one jump or all.
- **Interval edit with soft ends:** Changes one pose and lets the change fade over the frames around it, in a straight line or a curve.
- **Update notice:** The program says when a new version is out.

**2020.3b**, 2020-12-21 ([notes](https://cascadeur.com/help/release_notes/20203b))

- **Rotation trajectories:** Shows the turning of a body part as a line in space that can be edited.
- **AutoPosing for single frames:** It can be used on one frame without harming the rest, with other points active on each frame.
- **Clamped curves:** A smooth curve between key poses (the poses set by hand) that does not swing past them. In use: Faetouched.
- **AutoKey:** Moving the figure sets a key pose by itself.

### 2021

**2021.1EA**, 2021-04-13 ([notes](https://cascadeur.com/help/release_notes/20211ea)). Start of early access: a paid Pro version, and a free one called Basic.

- **AutoPhysics:** Reads a move and offers a version of it with believable weight, balance and flight. In use: Faetouched, Hardspace.
- **AutoPosing for nearly any human-like figure:** No longer only for the maker's own model.
- **Scene linking:** Shows several scenes together, for example two fighters that are animated apart. Licence: Pro today, says the help page.
- **No limit on joints:** Figures may have any number of joints.
- **Saved rig setups:** A filled-in Quick Rigging form can be used again for another figure. In use: Faetouched, Hardspace.
- **Soft change between IK and FK:** Two ways to move a limb: from the hand backwards (IK), or joint by joint from the shoulder (FK). A move can now pass smoothly from one to the other.
- **Double joints:** Two hinges can follow each other directly.

**2021.2EA**, 2021-07-29 ([notes](https://cascadeur.com/help/release_notes/20212ea))

- **Graph Editor:** Shows a move as curves that can be bent directly.
- **Tween Machine:** Pushes a pose towards its neighbours or past them, for holds and overshoot. It replaces the older filters. In use: tried by Hardspace.
- **Rig templates:** Ready-made Quick Rigging forms for common skeletons.
- **Spline IK (experimental):** Bends a chain of bones, such as a spine, along one curve. IK Chains (2026.3) go much further.
- **Support groups and a heel point:** Several points of a foot or hand count as one support, and feet get a point at the heel.
- **Physics in the background:** Physics runs beside the rest of the program, faster and with steadier supports.
- **Guiding lines:** Lines over the picture that help to place figure and camera.
- **"Fix interpolation on change":** Changed frames between two key poses each keep a whole pose of their own, instead of being worked out from the keys. Until 2026.2, taking over physics depended on this button. In use: Hardspace.
- **Blending inside interval edit:** Tween Machine and copying work there too, for soft passages between moves.
- **Direction handle for AutoPosing:** Says which way the body faces, so that AutoPosing does not turn it. In use: Hardspace.
- **Two ways to add a model:** With names of its own for its parts, or as it is.

**2021.3EA**, 2021-11-24 ([notes](https://cascadeur.com/help/release_notes/20213ea))

- **Animation cycles:** Repeats a stretch of a move as a loop. Belongs to [highlight 6](#6-cycles-that-travel).
- **Rig can be changed any time:** A rig can be opened and changed in the middle of the work. In use: Faetouched, Hardspace.
- **Secondary motion:** Loose parts lag behind the body and swing after it by themselves. Made anew in 2022.2EA; the first one is called "Spring" since then. In use: Faetouched, Hardspace.
- **AutoPosing knows the floor:** Feet meet the ground much better, and the points show their paths.
- **Better physics without jumps:** Moves that stay on the ground come out better.
- **Physics inside interval edit:** AutoPhysics can be used on such a soft change.
- **Reverse:** Plays a move backwards.
- **Tween Machine with physics curves:** It can follow the curves that physics made.
- **Small things:** A dinosaur as a sample, a search field in Quick Rigging, coloured messages, own colours for joints.

### 2022

**2021.3.1EA**, 2022-01-31 ([notes](https://cascadeur.com/download), short text only)

- **Keys for loops:** Keyboard shortcuts for animation cycles.
- **Warning before removal:** Removing the program warns that your own files go with it; changed samples get a folder of their own.

**2022.1EA**, 2022-04-13 ([notes](https://cascadeur.com/help/release_notes/20221ea))

- **AutoPosing rebuilt:** Much faster and more exact, and it works with the Tween Machine.
- **Handle for the line of sight:** One handle says where the head looks.
- **Rotation smoothing:** Physics can even out how fast a body spins.
- **Better secondary motion:** More natural, with more settings.
- **Own mouse and keys:** Every control of the 3D view can be changed; there is a set for people used to Blender.
- **Python scripts:** Small programs of your own can drive Cascadeur. In use: Faetouched, Hardspace.
- **Node Editor:** Shows the inner wiring of a rig and lets you change it.
- **Constraints (alpha):** Ties one thing to another for some frames, such as a hand to a tool. The help still calls it alpha (an early version). In use: Hardspace.
- **Loops can be resized:** A loop's length can be changed without making it again.
- **Better FBX:** Most troubles with FBX files are gone, says the maker, and DAZ figures are supported.
- **Stretching keeps frames:** Making a stretch of time longer or shorter no longer deletes frames, and it works from or up to the current frame.
- **Balls as shapes:** Simple ball shapes can be added to a scene.

**2022.1.1EA**, 2022-04-27 ([notes](https://cascadeur.com/download), short text only)

- **Which way is up:** The change of the upward axis in FBX export can be switched off.

**2022.1.2EA**, 2022-04-29 ([notes](https://cascadeur.com/download), short text only)

- Nothing new: one repair to locked points in AutoPosing.

**2022.2EA**, 2022-09-15 ([notes](https://cascadeur.com/help/category/193))

- **Own window layout:** The panels can be moved and combined. Licence: Pro then; Indie as well since 2024.1.
- **Global rotation for limbs:** Arms and legs keep their direction when the body under them turns, instead of being carried along.
- ★ **Cycles that travel:** Each repeat of a loop starts where the last one ended, so one stride becomes a walk across the scene. **[Highlight 6](#6-cycles-that-travel): Faetouched, Hardspace.**
- **Weapons and twist bones in Quick Rigging:** Slots for what a hand holds, and a page for twist bones.
- **IK for single rig parts:** The "from the end backwards" way can be switched on for any part of a rig.
- **New secondary motion:** Rebuilt and much steadier. In use: Faetouched, Hardspace.
- **Parts that keep their direction:** Physics can leave the direction of a chosen body part alone.
- **AutoPosing with neck and hips:** Both count now, the hips have a direction handle, and poses can be mirrored. In use: Hardspace.
- **Film as a reference:** A video can lie in the scene beside the figure.
- **FBX versions and a clean root:** The FBX version can be chosen, and a script exports with the root bone in its rest pose.
- **Stretch without settling:** While time is stretched, relaxation (the step that settles a pose so that all joints fit together) can be switched off.
- **Small things:** Own colours for rig parts, keys for trajectories and camera angle, two Unreal figures as samples.

**2022.2.1EA**, 2022-09-16 ([notes](https://cascadeur.com/download), short text only)

- **Faster view and AutoPosing:** Camera, handles and AutoPosing respond faster.

**2022.2.2EA**, 2022-10-06 ([notes](https://cascadeur.com/download), short text only)

- **Faster 3D view:** More pictures a second, and one more sample scene.

**2022.3**, 2022-12-14 ([notes](https://cascadeur.com/help/category/197)). End of early access: the first full version.

- **New look:** Most of the windows were redrawn, and dark is the standard.
- **Better spine in AutoPosing:** The back is easier to lead, and points can be switched on or off over a whole stretch.
- **Priority frames are back:** Single frames can be kept safe from physics again. In use: Hardspace.
- **Physics settings reset after use:** Once physics is taken over, its extra filters go back to zero, so that they do not act twice. In use: Hardspace, by its rule "each filter once".
- **Constraints can change over time:** They can be switched on and off within a move, and are off when a limb moves joint by joint. In use: Hardspace.
- **Stretching with soft ends:** A change of length can start and end gently.
- **Size on export:** The size of a figure can be changed on export.
- **Finer handles:** How strongly the move handle reacts can be set.

**2022.3.1**, 2022-12-27 ([notes](https://cascadeur.com/download), short text only)

- **Small things:** AutoPosing points can be picked with a frame between key poses too, and panels open at their usual place.

### 2023

**2023.1**, 2023-05-19 ([notes](https://cascadeur.com/help/category/202))

- **AutoPosing for fingers:** Moving one fingertip bends the whole hand in a believable way. Licence: Pro then; Indie as well since 2024.1. In use: Hardspace.
- **Motion from video (alpha):** Reads poses out of a picture or film, on your own PC, after an extra download of about 700 MB. The help still calls it alpha. In use: no, not for now (2026-12-24).
- **Control Picker:** A drawing of the body on which its handles can be picked.
- **Mac version (beta):** For Macs with an M1 chip or newer.
- ★ **Fulcrum Motion Cleaning:** Holds a foot on its spot for as long as it stands on the ground. **[Highlight 5](#5-fulcrum-motion-cleaning): Faetouched.**
- **Better compensation:** The part of physics that lets the body answer the swing of its own arms and legs has more settings.
- **Cycles that travel without turning:** Each repeat moves on from the last one, but keeps facing the same way. Belongs to [highlight 6](#6-cycles-that-travel).
- **Steering a camera in the view:** A camera in the scene is moved like the view itself.
- **Scripts from the command line:** A script can be started together with the program, without the mouse.
- **Saved workspace:** The arrangement of the windows can be saved.

**2023.1.1**, 2023-06-26 ([notes](https://cascadeur.com/help/category/207))

- **Scenes open by double-click:** A scene opens straight from the folder.
- **Motion from video skips bad frames:** Frames it cannot read are left out instead of stopping the job.

**2023.2**, 2023-10-18 ([notes](https://cascadeur.com/help/category/214))

- **Sound track:** A sound file can lie under the move.
- **Cascy:** A new sample figure.
- **Several constraints on one object:** One thing can be tied to more than one other, and the ties are visible.
- **Paths seen from a chosen point:** The path of a hand can be drawn as seen from the body, not only from the room.
- **Several twist bones for each joint:** Quick Rigging takes more than one.
- **Better AutoPosing:** For body and fingers.
- **Better motion from video:** Cleaner, and up to 5 times as fast, says the maker.
- **USD files (alpha):** Reads and writes USD, a file for whole scenes that film studios use. The help still calls it alpha.
- **Four-cornered faces:** Models made of four-cornered faces stay that way in FBX.
- **Physics in the Graph Editor:** Physical values show up as curves too.
- **Newer Python, more for scripts:** Python 3.11, and scripts can make the parts of a rig. In use: Faetouched, Hardspace.
- **Total weight:** The weight of the whole figure can be changed in one place.
- **Key on all open tracks:** One shortcut sets a key on every open track (a row of the timeline that holds one group of parts).

**2023.2.1**, 2023-11-23 ([notes](https://cascadeur.com/help/category/216))

- **Node Editor calculates with matrices:** For people who build rig wiring of their own.
- **Triangles on import:** FBX import can cut faces into triangles.
- **DAZ templates:** Newer forms and an export script for DAZ figures.

### 2024

**2024.1**, 2024-03-19 ([notes](https://cascadeur.com/help/category/218)). New licences: Free, Indie and Pro. Indie came without the old free version's limits (300 frames for each export, and a number of joints).

- ★ **Animation Unbaking:** Turns a move with a key on every frame ("baked") back into a few key poses with curves between them. **[Highlight 10](#10-few-keys-instead-of-many): Hardspace, Faetouched.**
- **More AutoPosing points:** A second set of points for finer control.
- **AutoPosing for weapons and tools:** A tool in the hand becomes part of the pose: move the tool, and the body follows.
- ★ **Interaction with Environment:** Boxes and other solid shapes in the scene count for physics, as ground, wall or ledge. Licence: Pro. **[Highlight 2](#2-interaction-with-environment): Faetouched, Hardspace.**
- **Sliders for physics:** Each part of AutoPhysics has a slider for its strength. In use: Hardspace.
- **Second view in its own window:** For a second screen.
- **Auto Interpolation (alpha):** Picks the kind of curve between key poses by itself.
- **Retargeting:** Carries a move from one figure over to another with a different skeleton. Licence: Pro today, says the price page.
- **Tied to several things at once:** A constraint can follow several objects.
- **Moving linked scenes:** What is shown from a linked scene can be placed elsewhere.
- **Flat cameras:** Cameras without perspective, as in a drawing plan.
- **Small things:** Coloured labels, shortcuts to save and load, export windows that remember their settings.

**2024.1.1**, 2024-04-11 ([notes](https://cascadeur.com/help/category/222))

- **Soft start and end of physics works:** The setting that fades physics in and out at the ends of a move does what it says now.
- **Better fingers in retargeting:** Hands come over more exactly.

**2024.1.2**, 2024-05-22 ([notes](https://cascadeur.com/help/category/224))

- **Better toes in AutoPosing:** Toe tips and the frames between key poses behave better.
- **Timeline fits the move, by script:** A script can set the length of the timeline to what is in it.

**2024.1.3**, 2024-09-10 ([notes](https://cascadeur.com/download), short text only)

- Nothing new: repairs to licences only.

**2024.2**, 2024-09-12 ([notes](https://cascadeur.com/help/category/260))

- **Hanging and swinging:** Physics understands a body that hangs from a hold and swings. Belongs to [highlight 2](#2-interaction-with-environment).
- ★ **Two figures touch (alpha):** Physics lets figures in one scene push and hold each other. **[Highlight 9](#9-two-figures-that-touch): Faetouched, Hardspace.**
- **Separation of Motion:** Smooths the drift and spin of a body over a whole stretch. In use: tried by Hardspace: hardly any effect.
- **Physics settings stay in the scene:** They are saved with the file instead of being lost on closing.
- **Speed at the ends:** Physics can hold on to the speed of the first and last frame. Works best when it lets go of their place, says the maker.
- **AutoPosing for several figures:** Works with more than one figure in a scene.
- **Unbaking for single tracks:** Only chosen parts of the body, and also figures without AutoPosing. Belongs to [highlight 10](#10-few-keys-instead-of-many).
- **Blend shapes:** Stored shapes of a face or body that can be mixed in.
- **Faster long moves:** Only the visible part of the timeline is calculated.
- **Support points without physics:** They can be shown on their own.
- **Solid shapes in the rig tools:** Colliders (the simple solid shapes that physics counts with) can be set while rigging. Belongs to [highlight 2](#2-interaction-with-environment).
- **Helper joints:** Extra joints for handles of your own.
- **Any frame rate:** Also rates that are not whole numbers.
- **Small things:** Samples from three motion-capture makers, copying around a chosen point, mouse and keys for the timeline.

**2024.2.1**, 2024-09-24 ([notes](https://cascadeur.com/help/category/262))

- **Handles in the Unreal samples:** A handle for the way of the whole body, and links for its helper joints.

**2024.2.2**, 2024-09-25 ([notes](https://cascadeur.com/help/category/263))

- Nothing new: two repairs.

**2024.2.3**, 2024-10-15 ([notes](https://cascadeur.com/download), short text only)

- **Small things:** A sample figure for Fortnite's editor, a foot can be tied to its toe, and changing settings survive an import.

**2024.3**, 2024-11-28 ([notes](https://cascadeur.com/help/category/266))

- **Ragdoll:** Lets a body go limp and fall as if nobody steered it. In use: tried by Hardspace: yes for limp bodies.
- **Secondary motion feels solid things:** Loose parts no longer swing through other objects.
- **Live link to Unreal:** Changes show up in the Unreal engine at once. Rebuilt in 2026.1. Licence: Indie as well since 2026.1.1.
- **Auto Interpolation for own figures:** Works with any human-like rig.
- **Frames before zero:** The timeline may start at a negative number.
- **Small things:** More settings for cameras, and better windows for properties and the timeline.

**2024.3.1**, 2024-12-12 ([notes](https://cascadeur.com/help/category/270))

- **Fixed steps in the Control Picker:** Moves its buttons in even steps.
- **Better retargeting and ragdoll:** Better results, and better starting values for the ragdoll.

### 2025

**2024.3.2**, 2025-01-28 ([notes](https://cascadeur.com/help/category/269))

- Nothing new: one repair to constraints.

**2024.3.3**, 2025-02-18 ([notes](https://cascadeur.com/download), short text only)

- Nothing new: one repair to constraints.

**2025.1**, 2025-04-03 ([notes](https://cascadeur.com/help/category/279))

- **Inbetweening:** A trained network makes the move between two poses, at first for up to 88 frames. In use: tried by Hardspace: no for floating suits, yes for a walk.
- **Slider for the physics corrector:** The main step of AutoPhysics can be turned up and down. In use: Hardspace.
- **Jumps respect priority frames:** A body in flight keeps its direction on those frames. In use: Hardspace.
- **Ragdolls that touch:** Limp bodies hit each other and the things around them. Belongs to [highlight 9](#9-two-figures-that-touch).
- **Any shape can be solid:** Colliders made from a model's own shape, moving or not. Belongs to [highlight 2](#2-interaction-with-environment).
- **GLB and GLTF files:** Reads and writes these open 3D files. In use: Faetouched, Hardspace.
- **Several moves in one FBX:** On import you choose which one.
- **AutoPosing locks by itself:** Points hold where they are needed, also over a whole stretch.
- **Unbaking with sliders:** How much may change is adjustable, and half-baked moves work too. Belongs to [highlight 10](#10-few-keys-instead-of-many).
- **Cleaning stops popping feet:** Fulcrum Motion Cleaning also mends feet that jump for a moment. Belongs to [highlight 5](#5-fulcrum-motion-cleaning).
- **Roblox samples:** Roblox figures to start from.
- **Small things:** A menu on right-click, a new start window, a second view that splits into two or four, workspaces as files, own name endings for left and right, even scaling.

**2025.1.1**, 2025-04-17 ([notes](https://cascadeur.com/help/category/281))

- **"Fix Scene" sets the rest pose:** It takes the pose on frame 0 as the figure's rest pose. Good to know before using it.

**2025.1.2**, 2025-04-24 ([notes](https://cascadeur.com/help/category/284))

- Nothing new: one repair to the view of support points.

**2025.1.3**, 2025-06-03 ([notes](https://cascadeur.com/help/category/290))

- **AutoPosing for long bodies:** Figures with a long body and short legs are understood.

**2025.2**, 2025-07-29 ([notes](https://cascadeur.com/help/category/286))

- **Inbetweening with styles:** You choose the kind of motion, such as walking or running; up to 120 frames.
- **Curve handles in the 3D view (beta):** Tangents (the handles that bend a curve) can be pulled right on the path of a hand. The help still calls it beta.
- **Paths for directions:** Direction handles show their path as well.
- **Support points found by themselves:** Usually nothing has to be set any more; the old way can be switched back on.
- **Cleaning for knees, and on keys only:** Knees no longer snap straight, and the change can be kept to key poses. Belongs to [highlight 5](#5-fulcrum-motion-cleaning).
- **All parts of physics are on:** Every part of AutoPhysics starts switched on. The help page on its settings still says that most are off.
- **Figures touch in the air:** Physics between two bodies works in jumps too. Belongs to [highlight 9](#9-two-figures-that-touch).
- **Easier constraints:** Tying things together takes fewer steps. In use: Hardspace.
- **Motion from video cleans itself:** Better place in the room, less sliding of the feet.
- **3D mouse:** A 3Dconnexion mouse works (Windows).
- **Thin out keys:** Deletes all but every n-th key.
- **Files are found again after a move:** Pictures and linked scenes are looked for from where the scene lies.
- **No watermark:** Films from Indie and Pro carry no mark. Licence: Indie, Pro.
- **Small things:** Smaller and faster scene files, a shortcut to change curves. The old scene format can no longer be saved.

**2025.2.1**, 2025-07-31 ([notes](https://cascadeur.com/help/category/289))

- Nothing new: repairs, and another starting value for FBX import.

**2025.2.2**, 2025-08-14 ([notes](https://cascadeur.com/help/category/297))

- **Curve handles for AutoPosing points:** Their paths can be bent directly too, also as seen from a chosen point.
- **Jumps hold their path more firmly:** The starting value that ties a jump to its path is higher.

**2025.2.3**, 2025-08-27 ([notes](https://cascadeur.com/help/category/298))

- **Faster AutoPosing in long scenes:** Many frames slow it down less.
- **OpenPose sample:** The stick figure that picture generators read as a pose.

**2025.2.4**, 2025-09-15 ([notes](https://cascadeur.com/help/category/299))

- **Smoother ends for Inbetweening:** It guesses the speed at both ends, which avoids needless jumps.

**2025.3**, 2025-11-27 ([notes](https://cascadeur.com/help/category/303))

- **Inbetweening as a kind of curve:** It can be set for single body parts and renews itself when a key pose changes.
- ★ **AutoPosing for four legs (alpha):** A few points pose a whole four-legged animal. Later notes and the help page no longer use the word alpha. Licence: Pro. **[Highlight 1](#1-autoposing-for-four-legs): Faetouched.**
- **Quick Rigging for four legs (alpha):** A form of its own for animals. Belongs to [highlight 1](#1-autoposing-for-four-legs).
- **Better contact between figures:** Physics between two bodies got better. Belongs to [highlight 9](#9-two-figures-that-touch).
- **Joint limits for ragdolls:** A limp body no longer bends further than set.
- **Twist page in Quick Rigging:** Twist bones, and bones that undo a twist, two for each limb.
- **VRM files:** Reads these files for virtual figures, with more options for GLB.
- **Cameras in and out:** Cameras travel with FBX and other files.
- **Longer or shorter, same key poses:** A move can be resized without losing its keys.
- **Linked scenes start together:** More settings, and a better common start.
- **Small things:** A right-click menu on the timeline, faster long moves, relaxation that respects constraints.

**2025.3_render_alpha**, 2025-11-27 ([notes](https://cascadeur.com/download), short text only)

- **New picture engine as a trial:** A separate Windows version that draws with Filament: real light, shadows and materials. In the normal program since 2026.1.

**2025.3.1**, 2025-12-04 ([notes](https://cascadeur.com/help/category/304))

- **Retargeting for four legs:** Moves can be carried from one animal to another. Belongs to [highlight 1](#1-autoposing-for-four-legs).
- **AutoPosing beside constraints:** It works while something is tied. In use: Hardspace.

**2025.3.2**, 2025-12-11 ([notes](https://cascadeur.com/help/category/305))

- Nothing new: repairs.

### 2026

**2025.3.3**, 2026-01-29 ([notes](https://cascadeur.com/help/category/306))

- **Much better four-legged AutoPosing:** And paws count as supports. Belongs to [highlight 1](#1-autoposing-for-four-legs).

**2026.1**, 2026-04-09 ([notes](https://cascadeur.com/help/category/312))

- **New picture engine:** Filament draws light, shadows and materials, and lamps can be added to a scene.
- **New live link to Unreal:** Built again from the ground up.
- **Root Motion:** A trained network makes a move along a drawn path. Called Motion Generation since 2026.2. In use: tried once by Hardspace: slow, and an arm that reached out for no reason.
- ★ **Collision Penetration Cleaning:** Finds where body parts or things are stuck in each other and pushes them apart. Needs a rig made in 2026.1 or later. **[Highlight 3](#3-collision-penetration-cleaning-on-the-own-body): Hardspace.**
- **Better four-legged AutoPosing:** One more round. Belongs to [highlight 1](#1-autoposing-for-four-legs).
- **Tied points count everywhere:** AutoPosing, physics and ragdoll respect a hand that is tied to something. In use: Hardspace.
- **Bendy necks:** A curve-led chain made for necks.
- **More rig templates:** For figures from meshy.ai and Auto Rig Pro.
- **Small things:** One shortcut sets keys on all tracks, also closed ones; no limit on picture sizes.

**2026.1.1**, 2026-04-16 ([notes](https://cascadeur.com/help/category/313))

- **Live link for Indie:** No longer only in the bigger plans. Licence: Indie.
- **Better cleaning:** Collision Penetration Cleaning works with AutoPosing points. Belongs to [highlight 3](#3-collision-penetration-cleaning-on-the-own-body).

**2026.1.2**, 2026-04-30 ([notes](https://cascadeur.com/help/category/314))

- Nothing new: repairs.

**2026.1.3**, 2026-06-02 ([notes](https://cascadeur.com/help/category/316))

- **AutoPosing with more than two arms:** Listed as a repair, but it makes such figures usable.

**2026.2**, 2026-08-06 ([notes](https://cascadeur.com/help/category/319))

- ★ **Animation layers (alpha):** Lays a change over a finished move without touching it. Called Additive Layers at first. The help still calls it alpha. **[Highlight 4](#4-animation-layers): Hardspace, Faetouched.**
- ★ **Easing:** Makes a stretch start or end faster or slower without changing its path. **[Highlight 8](#8-easing): Hardspace, Faetouched.**
- **Hands and feet meet the surroundings:** AutoPosing lays them on solid things in the scene. The note has one sentence on it. Belongs to [highlight 2](#2-interaction-with-environment).
- **Better four-legged AutoPosing:** One more round. Belongs to [highlight 1](#1-autoposing-for-four-legs).
- ★ **A door for AI helpers:** A small MCP server: a common way for an AI program to give Cascadeur orders. It is off until you start it in the Scripts menu. **[Highlight 11](#11-the-programs-own-script-door): Faetouched, Hardspace.**
- **Physics asks: all frames or only keys:** Taking over physics can keep the key poses few, and no longer depends on "Fix interpolation on change". Belongs to [highlight 10](#10-few-keys-instead-of-many).
- **Cleaning knows supports:** It leaves standing feet alone, and is a part of AutoPhysics now, there only for the ground and for solid things without a weight of their own. Belongs to [highlight 3](#3-collision-penetration-cleaning-on-the-own-body).
- **BVH import:** Reads the motion out of BVH, a common file for motion capture. In use: in Hardspace's newest scripts, to bring in drafts.
- **Networks trained on more:** Inbetweening and Motion Generation got more examples, and styles pass from key to key.
- **Own panels:** Scripts can add windows and buttons of their own.
- **Help for script writers:** Files that let an editor suggest the right commands.
- **Several materials on one model:** They replace the simple pictures on surfaces.
- **Camera exposure:** Light sensitivity, shutter and aperture as on a real camera.
- **More languages:** Chinese, Japanese and Korean.
- **Small things:** Paths in two colours for before and after, a new starting value for how loose parts meet the floor, scripts in a menu of their own.

**2026.2.1**, 2026-09-01 ([notes](https://cascadeur.com/help/category/322))

- **Layers can be reset and stretched:** A button takes changes back, and stretching time works in layers. Belongs to [highlight 4](#4-animation-layers).
- **Paws meet the surroundings:** Four-legged AutoPosing adjusts to solid things too. Belongs to [highlight 1](#1-autoposing-for-four-legs).
- **Reference pictures by hand:** The buttons to tie a picture to an object are back.

**2026.2.2**, 2026-09-09 ([notes](https://cascadeur.com/help/category/323))

- Nothing new: repairs.

**2026.2.3**, 2026-10-01 ([notes](https://cascadeur.com/help/category/324))

- **Faster cleaning and AutoPosing:** Both take less time. Belongs to [highlight 3](#3-collision-penetration-cleaning-on-the-own-body).

**2026.3**, 2026-11-26 ([notes](https://cascadeur.com/help/category/327))

- ★ **IK Chains:** Limbs of any shape: spider legs, tails, tentacles, with a tool that lets many legs walk. Old rigs must be made anew, or the old settling switched back on. **[Highlight 12](#12-ik-chains): Faetouched.**
- **AI Cloud:** Motion from words or film, models and rigs, made on the maker's server and paid for with credits. Licence: credits a month: Indie 1,000, Pro 5,000. In use: no: Hardspace sends no film, model or move to a server.
- **Mocap Cleaning:** Takes trembling and sliding out of recorded motion, on your own PC.
- **Faces of MetaHuman figures (alpha):** Face handles for Epic's lifelike people, also over the live link.
- **Script door made safer:** It can be switched on and off, and ignores requests from web pages. Belongs to [highlight 11](#11-the-programs-own-script-door).
- **Shapes for collisions by hand:** Solid shapes can be pulled to size in the view, or made from the skin of a figure. Belongs to [highlight 3](#3-collision-penetration-cleaning-on-the-own-body).
- **Layers that replace, by body part:** A layer adds to the move or replaces it, with its own weight for each track. Belongs to [highlight 4](#4-animation-layers).
- **Add-ons:** Plugins with their own panel, and scripts that make models and skin weights (which bone moves which bit of skin).
- **Better Motion Generation:** Better results, says the maker.
- **Values worked out when needed:** Rigs with very many joints need not store every frame. Only for faces so far.
- **Opening scenes no longer eats memory:** A leak that grew with every opened scene is mended.
- **Small things:** German, Spanish and French, own fonts, Python 3.14, a new Mac picture engine, 3D mouse on the Mac.

**2026.3.1**, 2026-12-03 ([notes](https://cascadeur.com/help/category/330))

- **More for scripts:** A script can close the program's questions and bring one scene into another. Belongs to [highlight 11](#11-the-programs-own-script-door).
- **Small things:** A button for the AI Cloud, which now tries again after a network fault.

**2026.3.2**, 2026-12-15 ([notes](https://cascadeur.com/help/category/331)). The newest version, and the one in use.

- ★ **Drag Recorder:** Records a move while you drag a hand or any other part with the mouse. **[Highlight 7](#7-drag-recorder): Hardspace, Faetouched.**
- **Safer rig mode:** Leaving it no longer crashes over what is still selected or doubles points, and it warns of joints with the same name.
- **See-through materials:** Glass and the like.
- **AI Cloud preview:** Shows the film first, and lets you choose the figure.

## Where the sources are thin

- Every version has a note, so none is missing here.
- Fourteen of the 61 versions have no page of their own in the help. For them, the short note on the download page is all there is, so small additions may be missing: 2019.1b, 2019.2b, 2019.3b, 2019.4b, 2021.3.1EA, 2022.1.1EA, 2022.1.2EA, 2022.2.1EA, 2022.2.2EA, 2022.3.1, 2024.1.3, 2024.2.3, 2024.3.3, 2025.3_render_alpha.
- The list begins with 2019.1b. Until then the program was used only inside the company.
- Left out on purpose: Cascadeur Mobile, an app of its own, and plain repairs, unless they mend one of our traps.

## Where it comes from

The [download page](https://cascadeur.com/download) lists all versions with their dates, the [release notes](https://cascadeur.com/help/release_notes) have 47 of them in full, and the maker's blog and help pages were read for the highlights. What is done today was read in our [Cascadeur guide](../../knowledge/guides/cascadeur/index.md) and in that of Hardspace, a co-op mod for another game, on 2026-12-30.
