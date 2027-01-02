---
title: "Lessons: Client Scenes & Their Pictures"
summary: "Path-scoped traps in scenes that a hidden client plays: steps that fail unseen, pictures that prove nothing, land and trees that aren't there."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/**/client/**
  - suite/*/testing/**
  - suite/*/src/test/**
  - suite/*/src/main/java/**/test/**
  - tools/*-mutants.js
  - prototypes/performance/**
relates_to:
  - knowledge/lessons/index.md
  - knowledge/guides/testing/hidden-clients.md
---

# Lessons: Client Scenes & Their Pictures

Loaded automatically when working on a mod's client side, its tests or a timed run. How the client is driven is in [Test Clients](test-clients.md), long trials in [Trials That Play the Game](play-trials.md).

- A step of a trial driver must fail when its effect didn't happen: the tilted-tree trial (CR-9) broke a trunk as a spectator, the game refused it, `destroyBlock`'s answer went unread, and the run ended with "steps failed: 0" and a film of a tree standing still. Read the answer, then look at the world (is the block gone?), and throw if not. (2026-12-24)
- A picture that should show something missing needs a control where it must go missing: the tilted-tree trial's map-section pictures showed nothing lost and proved nothing. The view was reckoned for a field of view of 70, but a flying spectator has 77 (70 times 1.1), so the section was still in view, and at 7 degrees the tree chosen did not reach far enough anyway. Turning one picture's view onto the other in a script found it. (2026-12-24)
- **`/dt settree` over a tree or its stump leaves a broken trunk, and says "Successfully set tree" all the same:** Dynamic Trees sends that line before it generates, and a block in the way ends that branch of the tree there (`JoCode.setBlockForGeneration`). In the look at Pollard's leaning crosshair (pull request 418) a trunk "planted again" had nothing 8 up, and the steps after it saw an empty place. Plant every tree of a trial on fresh ground, and check a block high up in it before going on. (2026-12-25)
- **Whether the crosshair is on what is seen, a hidden client can tell by itself:** read the depth of the middle pixels at `AFTER_LEVEL`, turn it into blocks, and compare it with the distance of `Minecraft.hitResult`. A sweep of 160 looks from one place takes 3 seconds, and the game's own `player.pick` in the same frame is the control. Leaves are the exception: the game takes a leaf for a whole block, and the picture has holes. (2026-12-25)
- Let the driver look for its viewpoint (air between the eye and the bark), rather than a place reckoned from the size of a tree: one set 3.4 blocks from the middle of a thick trunk stood inside a limb, and what it saw there no player can see. (2026-12-25)
- **Each picture stops the hidden client for about 0.3 s, and what is noted beside it shows that stop:** the game then makes up six ticks at once, and a creature is drawn as leaping ahead, standing for three ticks and speeding up again. A Leshy at a steady jog seemed to fall into its walking clip every 26 ticks, which was the rhythm of the pictures. Leave out the second after each picture, or take pictures in one pass and figures in another. (2026-12-27)
- **Far things in a trial need proof that they are there:** Dwindle's hills passed twice with no far hill in the picture. A nearer ridge hid it, and then the server had never sent it: it sends as much land as the client last told it, so after `options.renderDistance().set(n)` call `options.broadcastOptions()`. Count sight lines that end beyond the distance, fail when there are none, and look at the far part cut out: over the whole picture a fault there is lost. (2026-12-29)
- **A client with a few mods of the pack needs what those mods need:** Pollard without Stint and Dynamic Trees stopped at the screen of loading errors, which never ends by itself, and held the whole computer for ten minutes. End the run as soon as `crash-reports` appears (`prototypes/truly-tiny/run.js` does). (2026-12-29)
- **`goto <biome>` of the performance driver can put the player over deep water,** since a biome reaches out over its lakes, and `settle` then lets them sink to the bed. A guardian set down there "can stand nowhere", so its land was open and a client run of 7 minutes compared nothing with nothing. Read the ground of a kept world first (`Heightmaps` through `prototypes/unium-bench/diag/mca.js`: `MOTION_BLOCKING_NO_LEAVES` above `OCEAN_FLOOR` is water), `open` that world and go to fixed numbers. Look for a biome in `biome-share.json` too: this pack's world makes no `minecraft:forest`. (2026-12-30)
- **A step that failed in a client is worked out in numbers before the next turn:** Dwindle's climb to a loft failed three times. After the first the scene was "mended", after the second the ladder was made longer, and only after the third a short sum showed the cause: 0.51 blocks to the floor's edge, and small hands hold on for 0.3. A row that plays the climb tick by tick with the mod's own numbers takes a minute, a client a turn of the whole computer. (2026-12-30)
- **Look at every picture of a scene, also when it ends with "0 failed steps":** the jar's scene ended so, and most of its pictures showed empty jars. In creative the full jar goes into the next free slot and the empty one stays in the hand, where the scene took it from. (2026-12-30)
- **After a client look, search `latest.log` for ERROR lines that name your own things,** not only KubeJS's logs: GeckoLib refused the moon moth's `rest` clip in two looks (`Unable to parse animation: animation.moon_moth.rest`), the pictures showed a moth all the same, and only another session's trial saw it. (2026-12-31)
- **Give each scripted client run a new world name:** opening an existing world from a script stopped at BetterX's `ConfirmFixScreen` until the time limit, and creating a world under a used name kept the old one's portals, so a "no portal" frame time was not one. To compare speed, put the player at fixed coordinates too: `spreadplayers` picks a random spot, and the drawn sections underground ranged from 383 to 675 with the same setting. Compare section counts first; frame times more than doubled between equal runs. (2026-12-22)
- **A test client that keeps its folder keeps its settings:** Helve's new default (words beside the part) went untested through a whole run, because `helve-client.toml` from an earlier run still held the old one. Remove the mod's config file before a run that tests defaults, and compare the versions of reused jars, not only their names. (2026-12-23)
- In a trial for pictures, never set the camera down with vanilla spreadplayers: in a forest it lands on a treetop, and six pictures of the Leshy showed leaves. Give a known open place, and look at the first picture of the scene. (2026-12-27)
- Play a client scene in sections, each of which may fail alone: one that stopped at its first mistake cost Dwindle three turns of the whole computer, and each showed one fault. The fourth, in sections, showed all the others at once. To let a player drop from mid-air, put them on a barrier and take it away: they fall before a teleport is confirmed, and another mod may give gravity back every tick (Oil Canister's jetpack). (2026-12-30)
- **Dust asked for smaller also lives shorter:** the game multiplies a `DustParticleOptions`' lifetime by its scale, so dust of 1/32 is gone after one tick and a scaled-down trail can't be seen. Look at the picture, not only at the size measured. (2026-12-30)
- **Let a scene write a last line, and let the judge want it:** a client that crashed halfway passed as "played to its end", since no step had said that it failed. A colour that marks a fault must be one that nothing else in the picture has: poppies passed for a red wall, then amethyst for a magenta one. Look at the pictures before believing either verdict. (2026-12-30)
