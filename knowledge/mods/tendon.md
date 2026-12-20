---
type: Mod
title: Tendon
description: The pack's own inverse kinematics mod; it fits a walking creature to the ground after its animation has played, so that the body sinks for the lower foot, knees bend, planted feet stay where they land, the hop up a block is eased and arms fold out of the way of steps. On the player's computer only, for the pack's own GeckoLib creatures, each set up by a small file; the Leshy is the first.
tags: [pack-own, animations, mobs, geckolib, client]
mods: { tendon: "0.3.1", geckolib: "4.9.6" }
integrates: [geckolib]
testpack: full
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: src
    resource: ../../suite/tendon/
    title: The mod's source in this repository
  - id: readme
    resource: ../../suite/tendon/README.md
    title: Tendon's README, with its commands, how a drawing goes and the four traps
  - id: formats
    resource: ../../suite/tendon/docs/data-formats.md
    title: A creature's file
files: [../../suite/tendon/, ../../minecraft/kubejs/assets/faetouched/tendon/leshy.json, ../../minecraft/kubejs/assets/faetouched/gait/leshy.json]
---

# What it does

After GeckoLib has played a creature's animation, Tendon corrects the legs, and the arms where they would touch something, and changes nothing else: it lowers the body until the lower foot reaches, bends each knee so its foot stands on what is under it, holds a planted foot where it landed, spreads the step up a block over time, and folds an arm whose hand would go into the ground or a step. In a run on all fours the hands stand on the ground as feet do, and the body leans with the slope.[^readme] It changes only what is drawn. Hits, damage and paths follow the real position, as without it.

It stands alone: it requires NeoForge and Minecraft, names no other suite mod, and does nothing without GeckoLib.[^src] EntityJS creatures work, since they are drawn by GeckoLib renderers. The plan, the simulation behind it and the author's answers are in [the proposal](/archive/proposals/ik-mod.md).

# A creature's file

`assets/<namespace>/tendon/<name>.json` names the top bone, the bones to lower, each leg's and arm's chain, how far an elbow may fold, the palm of a hand that also carries weight, and how far the body may crouch.[^formats] F3+T reloads it. A file that names a wrong bone is refused with a log line, and the creature is drawn as it was animated. The Leshy's is in the pack's KubeJS assets, with its walk's numbers beside it in `gait/leshy.json`, written by `tools/mob-export.js`.

# Commands

`/tendon on|off` compares with and without; `/tendon show on|off` draws the limbs' bones and the footholds; `/tendon record start|stop` writes how the feet stood to `tendon-records/`; `/tendon cost` gives the time a frame takes. All are the player's own, for anyone.

# As it stands

- **0.3.1 (B-214, merged and installed 2026-12-17, run by the author the same night): the same drawing for about a quarter of the work.** Each bone, block and angle is worked out once where 0.3.0 did it again and again. Every bone stands where 0.3.0 put it, to 0.00003 of a degree. In the bench a sprinting creature goes from 20 to 24 microseconds to 6, a walking one from 10 to 12 to 3 to 3.5, with the code warm. One creature alone still takes about 0.05 ms, which is the price of code that runs seldom. [The figures](/archive/proposals/ik-mod.md), "What it costs".
- **0.3.0 (B-214, merged and installed 2026-12-17 with the Leshy v2; seen by the author the same night, "All of Q and R work. [...] Nothing looked wrong."): hands that carry weight,** for the Leshy's sprint on all fours ("It will need to do IK for the hands now as well"). A hand is a foot while the animation turns its palm down. In simulation with the sprint clip at 7 blocks a second the hands are off the ground or in it at most 12% of the time they should stand, on every ground tried but long steep stairs, and 26% to 100% without Tendon (0% on the flat either way); the hind feet at most 27%. On steep stairs the Leshy drops to its jog (B-221). [The figures](/archive/proposals/ik-mod.md), "Hands that carry weight".
- **0.2.0 (B-214, merged and installed 2026-12-16): a free crouch, and arms that give way,** the author's idea of the same day. The body sinks as far as the ground asks, softly toward 1.25 blocks, and an arm folds when its claws would go into the ground or a step. In simulation with the stand-in walk and foot bones, a planted foot hangs 15% of the time going up long stairs and 21% going down, and the claws are in the steps under 1% of the time, from about half with 0.1.0 going up. Not simulated with the Cascadeur walk the Leshy has now; on stairs in the game nothing looked wrong to the author (2026-12-17, with 0.3.0).
- **0.1.0 (B-214, step 1a, 2026-12-16; seen by the author the same day, "O looks great, the IK works"):** walking, with a crouch of at most half a block (the author's 160 A). In simulation with the Leshy's legs, a planted foot hangs 3% to 17% of the time on broken ground and slopes, and 34% going down long stairs, where it is 31% to 72% without the mod. Going up long stairs its claws go into the steps about half the time. It loads in the full pack on a server (run `2026-12-17T014842Z-pack-1`).

# Test pack

`full`: it changes how creatures are drawn and adds nothing to the world.

# Open questions

- What it costs a frame with many creatures in the game. One Leshy took 0.043 ms walking and 0.053 to 0.083 ms around the sprint (worst frame 0.22 ms; the author's game, 2026-12-17, Tendon 0.3.0). The line is half a millisecond a frame for 30 creatures near by (the plan session's decision, 2026-12-17; it was 100), to be looked at again before a creature that comes in crowds gets a file. By the bench 0.3.1 takes 0.3 to 0.4 ms for 30 walking and 0.43 to 0.74 for 30 sprinting (once 1.6), so it keeps the line at a walk, and at a sprint on half of the readings; 100 sprinting take 1.1 to 2 ms. Ten Leshies in view, just spawned and wandering, took 0.114 ms a frame on average and 0.278 ms at worst (the author's game, 2026-12-17, Tendon 0.3.1), which fits the bench at a walk; ten or more sprinting are not read in the game.

[^src]: The source, `suite/tendon/`, and its entry in `tools/suite.js` (`standalone`).
[^readme]: `suite/tendon/README.md`.
[^formats]: `suite/tendon/docs/data-formats.md`.
