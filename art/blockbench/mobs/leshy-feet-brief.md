# Feet for the Leshy: the split, the new rig, and the walk made again

**Done 2026-12-16** ([the report](leshy-feet-report.md)). `leshy.mob.json` now names the model with feet; `leshy_feet.mob.json`, which this brief uses, is gone.

For Gemini Neon, in the author's Antigravity conversation that built the Leshy and its "Test C" walk. The author decided this on 2026-12-16 (question 159, answer A): the Leshy gets a foot bone on each leg, so its feet can stay flat on slopes and steps later and roll from heel to toe in the walk. He has Cascadeur Pro on a free trial, so export works now and will stop some day.

Work in the main folder, `C:\Users\Ace\AppData\Roaming\PrismLauncher\instances\Faetouched`. All paths below are from there. Read `knowledge/playbooks/cascadeur.md` first: its steps 1, 2 and 6 and two gates changed since you wrote it.

## Rules for this job

- **Save to new files only.** Overwrite none of the author's scenes or models: no `leshy.bbmodel`, no `leshy*.casc` that exists today. Every name to write is in this brief.
- **Never close a scene or a Blockbench tab that has unsaved changes you did not make.** Ask him.
- **No commit, on any branch.** Leave the files where they are; a Claude session reviews them and brings them into git.
- **Touch nothing under `minecraft/`.** The game's files are written by a script later.
- No repainting, no new or reshaped boxes, no sounds.
- If a step fails, write down the exact message, keep what is done, and go on with the steps that do not depend on it. Do not work around a refusal of a tool: the refusals are there because the result would be wrong in the game.

## 1. First of all: export the approved walk as it is

This is the safety copy, and it is worth having even if nothing else gets done.

1. Check that `scene.info` reports `"export": true`. If not, ask the author to restart Cascadeur so the trial is picked up.
2. Open `art/blockbench/mobs/leshy_walk_testC_combined.casc` (or switch to its tab). Change nothing.
3. Export everything, all frames, with `import_export`, action `export`, `objects: "all"`, `frames: "all"`, twice:
   - `art/blockbench/mobs/leshy_walk_testC_combined.glb`
   - `art/blockbench/mobs/leshy_walk_testC_combined.fbx`
4. Run `node tools/mob-export.js leshy --dry-run`. It converts frames 72 to 144 of that `.glb`, checks the result against the model and prints the walk's stride and how much a planted foot slides. It writes nothing. **This is the first real Cascadeur export it has ever seen**, so a refusal is possible and useful: copy its whole output into the report (section 6) and go on.

## 2. Split the feet off in Blockbench

1. Copy `art/blockbench/mobs/leshy.bbmodel` to `art/blockbench/mobs/leshy_feet.bbmodel` on disk and open **the copy**, so that a save cannot land on the original.
2. Make two groups (bones), resting unturned:

   | New bone | Inside | Pivot |
   |---|---|---|
   | `left_foot` | `left_shin` | -7, 10, 0 |
   | `right_foot` | `right_shin` | 7, 10, 0 |

3. Move these ten boxes, whole, from the shin into the foot of the same side. Their place, size and UV stay exactly as they are:
   - into `left_foot`: `left_shin_lower`, `left_toe_outer`, `left_toe_inner`, `left_heel_root`, `left_shin_root_outer`
   - into `right_foot`: `right_shin_lower`, `right_toe_outer`, `right_toe_inner`, `right_heel_root`, `right_shin_root_outer`
4. Everything else stays on the shin. That includes the three trim boxes that cross the seam or touch it: `left_shin_bark_front`, `right_shin_bark_front` and `right_shin_moss_tuft`. They will overlap the foot a little when the ankle bends. If that shows, say so in the report; do not change them.
5. Save as `art/blockbench/mobs/leshy_feet.bbmodel`, with the texture linked and not embedded (`bitmaps: false`).
6. Two checks, both must pass:
   - `node tools/bbmodel-rebone-check.js art/blockbench/mobs/leshy.bbmodel art/blockbench/mobs/leshy_feet.bbmodel` ends with `2 new bones, 10 boxes moved, 0 faults`.
   - `node tools/bbmodel-uv-check.js art/blockbench/mobs/leshy_feet.bbmodel` reports 0 stray pixels and 0 holes.

## 3. The new rig

1. `node tools/bbmodel-to-cascadeur-gltf.js art/blockbench/mobs/leshy_feet.bbmodel art/blockbench/mobs/leshy_feet.cascadeur.glb` writes the rig and its `.qrigcasc`. Its output must map `foot_l` to `left_foot` and `foot_r` to `right_foot`.
2. In a **new** tab, import that `.glb` and build the rig with `tools/cascadeur-minecraft-rig.py`, as step 2 of the playbook says, with `leshy_feet.cascadeur.qrigcasc` and the texture the Leshy already has, `minecraft/kubejs/assets/faetouched/textures/entity/leshy.png` (there is no `leshy_feet.png`). Its defaults are Test C's settings. Do not use `leshy_ap_full.glb` from your scratch folder: it has no feet.
3. Save the untouched rest pose as `art/blockbench/mobs/leshy_feet.casc`.

**What is different from the rig you know:**

| | Test C's rig | This rig |
|---|---|---|
| Foot joint | `_csc_left_foot`, 12.5 cm above the ground | **`left_foot`, 62.5 cm above the ground** |
| Its point | `_csc_left_foot_MainPoint` | `left_foot_MainPoint` |
| Toe helper | `_csc_left_toe`, on the ground 50 cm in front | the same |
| Heel helper | none | `_csc_left_heel`, on the ground 50 cm behind; not in the rig, it follows the foot, and the audit watches it |
| Stomach and clavicles | `stomach`, `left_clavicle`, `right_clavicle` | `_csc_stomach`, `_csc_left_clavicle`, `_csc_right_clavicle` |
| Knee to foot joint | 125 cm | 75 cm |

The right side is the same. There is no toe bone in the model, and the toe helper sits at the very tip, so the foot is one stiff piece: it can roll over its heel edge and its toe edge, not bend in the middle.

## 4. The walk, made again

Same walk, same character, same settings as the approved Test C. Only the feet are new.

- 220 cm a stride, 72 frames a cycle, keys every 9 frames, `bezier_clamped`, four strides (0 to 288).
- Your `run_autopose_cycle` as it ran for the approved scene: `chest_yaw_amp=10.0, hand_mode="wide_outward", lock_elbows=True, elbow_bias_x=0.12`.
- Then tile, AutoPhysics, **wait for `Autophysics core finished`**, snap, save.

**Your foot table has the old ankle height written into it** (12.5, 44, 42 and 24 cm). Used as it is, it would push the feet half a metre into the ground. And the approved walk lands flat-footed, so the landing beat has to be new. Start from this table, which keeps the height of the sole from your old one. `z` is the plant position, `0.25 * stride`; `toe_off` is (0, -62.5, 50) and `heel_off` is (0, -62.5, -50), both read from the rest pose; `rx` is your `rx_vec`, where a positive angle lifts the heel.

| Beat | What happens | Set the ankle so that |
|---|---|---|
| 0 | Heel strike, toes up | the heel edge is at (x, 0, z - 50): ankle = heel + rx(-10, -heel_off); toe = ankle + rx(-10, toe_off) |
| 1, 2, 3 | Flat and carrying | ankle = (x, 62.5, z); toe = ankle + toe_off |
| 4 | Push-off over the toe edge | the toe edge stays at (x, 0, z + 50): ankle = toe + rx(+20, -toe_off) |
| 5 | Early swing | ankle = (x + 3 s, 94, z + 74); toe = ankle + rx(+10, toe_off) |
| 6 | Passing | ankle = (x + 3.5 s, 92, z + 145); toe = ankle + toe_off |
| 7 | Reaching, toes up | ankle = (x + 1.5 s, 74, z + 202); toe = ankle + rx(-10, toe_off) |
| 8 | Beat 0, one stride on | |

`s` is +1 for the left foot and -1 for the right, which runs four beats later as before.

**The angles are where to start, not the goal.** What he should see is a heavy walker: the heel comes down first and the weight rolls forward until the foot slaps flat, it stays planted while the body passes over, and the heel peels up before the toe leaves. Change the angles and their timing until it reads that way. The rest of the body must still look like the walk he called perfect.

**Both gates of the playbook, as always.** For the audit: no violations **and** an empty `skipped` list (it now also says which checks could not run). It watches the heel as well as the toe, so a heel driven into the ground on landing shows there. In the contact sheets add one of the feet from the side, close up, over frames 60 to 120.

Save the scene before physics as `art/blockbench/mobs/leshy_feet_walk_keys.casc` and the finished one as `art/blockbench/mobs/leshy_feet_walk.casc`. If you write a script for the gait, keep it as `tools/cascadeur-leshy-walk.py`: your scratch folder is not part of the project.

## 5. Export and check

1. Export the finished scene as in section 1 to `art/blockbench/mobs/leshy_feet_walk.glb` and `leshy_feet_walk.fbx`. Do this before showing him, so it exists whatever happens to the trial.
2. Run `node tools/mob-export.js leshy_feet --dry-run`. It must end with `4 files built and checked; nothing written`. Look at its gait line:
   - a planted sole drifts at most 2 px (above that it prints a warning);
   - the sole's height stays between about -0.5 and 0.5 px;
   - the stride is near 2.2 blocks.
   If one is off, the feet slide or sink in the game: correct the scene, not the numbers.
3. Show the author the walk in Cascadeur, from the side and the front, and ask whether it is right. If he wants changes, make them, save, and export again over your own `leshy_feet_walk` files.

## 6. Leave behind

1. **The playbook brought up to date,** `knowledge/playbooks/cascadeur.md`, edited in place: what a model with real feet changes in steps 1 to 4, the foot roll and the beats that worked, how the real export looked to the converter (step 6 and "Open questions" both say no real export has been tried; correct them with what happened), and any new failure and its cure. Set `generated: { by: antigravity/gemini-4-neon-xhigh, at: <the time now, UTC> }`.
2. **A report,** `art/blockbench/mobs/leshy-feet-report.md`: every file you wrote, the full output of the four checks in sections 1, 2 and 5, the audit's result, what failed and what you did instead, and what the author said about the walk, in his words.
3. Tell the author in the chat that it is done and that the Claude session for B-213 brings it in.

**Files this job may write:** in `art/blockbench/mobs/`, `leshy_walk_testC_combined.glb` and `.fbx`, `leshy_feet.bbmodel`, `leshy_feet.cascadeur.glb` and `.qrigcasc`, `leshy_feet.casc`, `leshy_feet_walk_keys.casc`, `leshy_feet_walk.casc`, `leshy_feet_walk.glb` and `.fbx`, `leshy-feet-report.md`; `tools/cascadeur-leshy-walk.py`; and the playbook.
