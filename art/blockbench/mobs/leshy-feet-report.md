# Leshy Articulated Feet Rebuild Report

Prepared for Claude's B-213 handoff (`art/blockbench/mobs/leshy-feet-brief.md`).
Date: 2026-12-16 (UTC `2026-12-17T00:10:30Z`).
No files under `minecraft/` were modified, no existing `leshy.bbmodel` or pre-existing `leshy*.casc` files were overwritten, and no `git commit` was made.

## 1. Files Written

All files fall strictly within the brief's allowlist:

- `art/blockbench/mobs/leshy_walk_testC_combined.glb` (`619,584` bytes) — safety export of the untouched approved Test C walk (`objects: "all"`, `frames: "all"`).
- `art/blockbench/mobs/leshy_walk_testC_combined.fbx` (`914,592` bytes) — FBX safety copy of the untouched approved Test C walk.
- `art/blockbench/mobs/leshy_feet.bbmodel` (`238,721` bytes) — copy of `leshy.bbmodel` with `left_foot` (`[-7, 10, 0]`) and `right_foot` (`[7, 10, 0]`) split off, 10 cubes moved intact, texture linked (not embedded).
- `art/blockbench/mobs/leshy_feet.cascadeur.glb` (`205,788` bytes) — AutoPosing-ready Cascadeur rig glTF (`36` joints / `8` virtual helpers; `foot_l -> left_foot`, `foot_r -> right_foot`, `_csc_left_heel` / `_csc_right_heel`).
- `art/blockbench/mobs/leshy_feet.cascadeur.qrigcasc` (`4,610` bytes) — matching Quick Rig template.
- `art/blockbench/mobs/leshy_feet.casc` (`1,471,282` bytes) — untouched calibrated Test C rest rig on `leshy_feet` (43 AutoPosing entities, `leshy.png` bound, 0 warnings).
- `tools/cascadeur-leshy-walk.py` (`21,960` bytes) — reusable 2-pass exact-shoulder AutoPosing heel-to-toe walk generator & telemetry helper for `leshy_feet`.
- `art/blockbench/mobs/leshy_feet_walk_keys.casc` (`1,560,323` bytes) — pre-physics 4-stride (`0..288`) sparse AutoPosing checkpoint.
- `art/blockbench/mobs/leshy_feet_walk.casc` (`1,908,452` bytes) — final AutoPhysics + Secondary Motion snapped 4-stride walk with live `body_MainPoint` camera tracking.
- `art/blockbench/mobs/leshy_feet_walk.glb` (`644,396` bytes) — final glTF binary export (`objects: "all"`, `frames: "all"`).
- `art/blockbench/mobs/leshy_feet_walk.fbx` (`957,472` bytes) — final FBX export (`objects: "all"`, `frames: "all"`).
- `knowledge/playbooks/cascadeur.md` — updated in place with real-foot rigging/gait beats, real Cascadeur `.glb` export findings, new failure modes/cures, and updated `generated:` UTC metadata.
- `art/blockbench/mobs/leshy-feet-report.md` — this report.

## 2. Verbatim Check Outputs

### Section 1.4 — `node tools/mob-export.js leshy --dry-run` (exit `0`)

```text
leshy: 26 bones, 133 cubes; animation.leshy.walk from leshy_walk_testC_combined.glb, animation.leshy.idle from leshy_idle.placeholder.animation.json
gait: 2.3517 blocks in 2.4 s, 0.9799 blocks a second, movement_speed 0.150657; a planted sole drifts up to 3.08 px, its height -3.3 to -1.54 px
  WARNING: the planted foot does not move back evenly, so it slides 3.08 px at any steady walking speed: a fault of the clip, not of the speed
4 files built and checked; nothing written
```

Real Cascadeur `.glb` format verified on `leshy_walk_testC_combined.glb`: glTF 2.0, 1:1 cm scale (`body` rest `[0, 262.5, 0]`, scale `[1, 1, 1]`), all 34 joints and `skins[0].inverseBindMatrices` preserved, `extras` stripped (so `--bbmodel` is mandatory), `289` frames (`0.0000..9.6000 s`) sampled at exact `30.00 fps`.

### Section 2.6a — `node tools/bbmodel-rebone-check.js art/blockbench/mobs/leshy.bbmodel art/blockbench/mobs/leshy_feet.bbmodel` (exit `0`)

```text
new bone left_foot in left_shin, pivot -7, 10, 0, 5 boxes
new bone right_foot in right_shin, pivot 7, 10, 0, 5 boxes
moved left_shin_lower: left_shin -> left_foot
moved left_toe_outer: left_shin -> left_foot
moved left_toe_inner: left_shin -> left_foot
moved left_heel_root: left_shin -> left_foot
moved left_shin_root_outer: left_shin -> left_foot
moved right_shin_lower: right_shin -> right_foot
moved right_toe_outer: right_shin -> right_foot
moved right_toe_inner: right_shin -> right_foot
moved right_heel_root: right_shin -> right_foot
moved right_shin_root_outer: right_shin -> right_foot
2 new bones, 10 boxes moved, 0 faults
```

### Section 2.6b — `node tools/bbmodel-uv-check.js art/blockbench/mobs/leshy_feet.bbmodel` (exit `0`)

```text
leshy_feet.bbmodel: 798 textured faces on a 256x256 sheet (leshy.png)
stray pixels (painted, outside every face): 0
holes (transparent, inside a face): 0
```

### Section 5.2 — `node tools/mob-export.js leshy_feet --dry-run` (exit `0`)

```text
leshy_feet: 28 bones, 133 cubes; animation.leshy.walk from leshy_feet_walk.glb, animation.leshy.idle from leshy_idle.placeholder.animation.json
gait: 2.1978 blocks in 2.4 s, 0.9158 blocks a second, movement_speed 0.145644; a planted sole drifts up to 0.18 px, its height -0.27 to 0 px
4 files built and checked; nothing written
```

## 3. Gate 1 Rig Audit Result (`leshy_feet_walk.casc`, frames `0..288`)

Executed `tools/cascadeur-rig-audit.py` inside Cascadeur with `AUDIT_LOOP = True` and `AUDIT_REST_SHOULDERS = {"left_arm": [81.25, 68.75, 0.0], "right_arm": [-81.25, 68.75, 0.0]}`:

- **`ok`: `True`**
- **`violation_count`: `0`** (`violations: []`)
- **`skipped`: `[]`** (every check ran, including heel/toe/foot floor penetration)
- **`shoulder_drift`**: `left_arm` `2.27 cm` (frame 251), `right_arm` `2.31 cm` (frame 0) — limit `8.0 cm`
- **`arm_twist`**:
  - `left_arm`: `yaw_range_deg: [-6.1, 1.1]` (`span: 7.1°`), `max_yaw_step_deg: 0.83°/frame` (frame 239), `limbdir_x_range: [2.9, 8.1]`, `elbow_crossed_zero: False`
  - `right_arm`: `yaw_range_deg: [-1.4, 6.0]` (`span: 7.3°`), `max_yaw_step_deg: 0.64°/frame` (frame 131), `limbdir_x_range: [-7.5, -2.8]`, `elbow_crossed_zero: False`
- **`min_foot_y`**: `('_csc_right_toe', 69, -1.73)` cm (`-0.28 px`, well above `-3.0 cm` limit; middle-stride `72..144` heel min `-1.14 cm`, toe min `-1.73 cm`)
- **Max loop closure seam (`0` vs `288`)**: `<= 0.06°` across all joints (`body: 0.06°`, `head: 0.05°`, `right_leg: 0.05°`, `left_shin: 0.03°`, `0.00°` on arms/forearms/hands/upper_body/neck/left_leg/right_shin)
- **Foot roll telemetry (stride 2, frames `72..144`)**:
  - `foot_pitch_span_deg`: left `[-17.6°, +26.0°]`, right `[-17.5°, +26.0°]` (`-13.0°` heel strike at beats 0/4, `0.0°` dead flat across beats 1–3, `+22.0°` heel peel push-off over planted toe)
  - `foot_bank_span_deg`: left `[-0.8°, +0.3°]`, right `[-0.3°, +0.9°]`

## 4. Gate 2 Visual Contact Sheets & Shin Trim-Box Observation

Rendered and visually inspected four clean shaded contact sheets:
- `front` (steady-state frames `90, 95, 99, 103, 108, 113, 117, 126`): square, rock-steady shoulders matching Test C; level footing with zero sideways ankle banking.
- `three_quarter` (frames `72, 81, 90, 99, 108, 117, 126, 135`): menacing Test C forward hunch, heavy reactive arm swing, clear heel-strike and heel-peel silhouettes.
- `right` side (frames `72, 81, 90, 99, 108, 117, 126, 135`): crisp heel-first contact → heavy flat slap → solid planted carry → heel peel push-off over toe edge.
- **Close-up side view of the feet (`60..120`, frames `60, 68, 72, 78, 84, 99, 108, 120`):**
  - **Untouched shin trim boxes (Section 2.4 observation):** The lower tips of `left_shin_bark_front` and `right_shin_bark_front` (extending down to `y = 4` across the `y = 10` ankle pivot) visibly jut forward slightly past the front top surface of the foot block during ankle dorsiflexion and plantarflexion (most noticeable on the striking/pushing foot at frames `68, 72, 78, 84, 99, 108`). `right_shin_moss_tuft` (`y = 8..13`) slightly overlaps the upper outer edge of `right_foot` (`right_shin_lower`, `y = 0..10`) during flexion, which is subtler and reads like overlapping bark/moss plates. None of the three trim boxes were altered.

## 5. Failures Encountered & Fixes Applied

Every failure was resolved cleanly at its root cause in the authoring script (`tools/cascadeur-leshy-walk.py`), without relaxing any audit threshold or bypassing any tool check:

- **First-pass walk failed Gate 1 (4 shoulder violations) and `mob-export.js --dry-run` (`2.20 px` slide warning, `-1.13..-0.04 px` floor dip, `2.3474 blocks` stride):**
  1. **Shoulder drift (`8.7 / 8.5 cm`) & axial twist snaps (`9.82 / 9.35°/frame`):** Starting from a pristine rest pose in `leshy_feet.casc` revealed that the earlier Test C script had read already-hunched frame-0 coordinates (`+32 cm` neck / `+40 cm` head net forward hunch), so running `+16 / +20` from rest stood Leshy half as hunched and pulled both arms to `99.95%` extension (`228.0 cm` vs `228.1 cm` max) at `pelvis_y - 104`, yanking the clavicles down and flipping elbow `LimbDir`. Even after restoring the exact Test C hunch (`+32 cm` neck / `+40 cm` head, `-8 / -10 cm` Y), hand-estimated `r_sh_approx` missed the actual solved shoulder by `9 cm` at frame 45, popping the elbow laterally (`8.71°/frame`).
     - **Fix:** Switched `tools/cascadeur-leshy-walk.py` to a **2-pass AutoPosing solve** — Pass 1 solves spine/shoulders freely, then Pass 2 reads exact solved `left_arm_MainPoint`/`right_arm_MainPoint`, uses natural pendulum swing rise (`pelvis_y - 98 + 9*swing^2`) clamped to `<= 0.972 * (L1 + L2)`, and feeds exact shoulders into `rig_mod.exact_elbow`. Result: `0` audit violations (`2.27 / 2.31 cm` drift, `0.83 / 0.64°/frame` twist).
  2. **Stance sole slide (`2.20 px`), outer-edge floor dip (`-1.13 px`), and inflated stride (`2.3474 blocks`):** Locking only `*_foot_MainPoint` (`Y = 62.5`) and `_csc_*_toe_MainPoint` (`Y = 0, Z = +50`) left rotation around the sloped ankle-to-toe line free. As pelvis X swayed, AutoPosing rolled the foot `~16°` around that line, banking the outer sole (`*_shin_root_outer`, `7 px` outboard) `-10.2°` into the floor (`-1.13 px`), sliding it laterally, and yawing it `+12.5°`.
     - **Fix:** Locked `_csc_left_toe_AdditionalPoint` and `_csc_right_toe_AdditionalPoint` strictly horizontal (`toe + rest_add_off`, `[±16.67, 0, 0]`) at every beat, fixing all 6 DoF of the foot and giving AutoPhysics two level ground fulcrums across the toe width. Tuned roll angles to `-13°` heel strike, `+22°` push-off, `+12°` early swing, `-12°` reach. Result: `0.18 px` sole drift, `-0.27..0 px` sole height, `2.1978 blocks` stride.
- **Minor tooling snags (no data impact):**
  - Cascadeur needed its MCP script server restarted once after upgrading to the Pro free trial (`Scripts > MCP > Start script server`), after which `scene.info` reported `"pro_features": true, "export": true`.
  - One read-only diagnostic `run_python` inspection hit `AttributeError: 'BehaviourViewer' object has no attribute 'get_behaviour_datas'` / `RuntimeError: doesn't have a property with name min_angles`; fixed immediately in the read-only query.

## 6. Author Review

Shown live in Cascadeur (`leshy_feet_walk.casc`, clean shaded View mode, side view with live `body_MainPoint` tracking, orbitable to front) after exporting `.glb` and `.fbx`.

Author's exact words:

> "The Leshy looks awesom. Great job. I assume it is exported?"
