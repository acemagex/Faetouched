---
title: Cascadeur Audit Gates, Failure Modes & Repair
summary: Mandatory Gate 1 per-frame rig audits, Gate 2 multi-angle contact sheets, 16 cataloged Cascadeur failure modes, repair checklists, and UI shortcuts.
kind: guide
status: active
updated: 2026-12-30
covers:
  - tools/cascadeur-rig-audit.py
  - tools/cascadeur-leshy-audit.py
  - tools/cascadeur-sheet.js
  - tools/cascadeur-show.js
relates_to:
  - knowledge/guides/cascadeur/setup-and-rigging.md
  - knowledge/guides/cascadeur/posing-physics-and-export.md
---

# Cascadeur Audit Gates, Failure Modes & Repair

Never judge a clip from a single zoomed-out 3/4 or side contact sheet. Every animation must clear **both** Gate 1 and Gate 2 with zero open dialogs (`ui_inspect.dialogs` empty) before you export it or show it to the author. For a move laid over a loop, run both on the finished clips (`tools/cascadeur-show.js`), not on the scene.

## Gate 1: Per-Frame Rig Health Audits

### Locomotion Loops (`tools/cascadeur-rig-audit.py`)

Scans every single frame `[first_frame, last_frame]` to catch mid-interval snaps and elbow-pole flips invisible on keyframes alone:

```python
AUDIT_LOOP = True
AUDIT_REST_SHOULDERS = {"left_arm": [81.25, 68.75, 0.0], "right_arm": [-81.25, 68.75, 0.0]}
exec(open(r"<repo>\tools\cascadeur-rig-audit.py", encoding="utf-8").read())
```

Any joint missing from the rig lands in `skipped` and forces `ok: False`. The default thresholds are set on the walk. A good jog or sprint exceeds them (faster joints, and wrists bent by a palm on the ground), so set `AUDIT_MAX_*` for each gait from what an approved clip of that gait measures, and record the limits used with their result. For a clip that crosses its arms on purpose, set `AUDIT_CHECK_ELBOW_FLIP = False`.

| Check | Walk Failure Threshold | Catches |
|---|---|---|
| `max_step_deg` (any joint) | `> 14.0 deg/frame` | Single-frame snaps, 180° flips, solver pops |
| `shoulder_drift` (chest space) | `> 8.0 cm` | Shoulders ripping out of or collapsing into chest |
| `arm_twist.max_yaw_step_deg` | `> 4.5 deg/frame` | Blocky "bottle-cap" axial shoulder twist snaps |
| `arm_twist.elbow_crossed_zero` | `True` (`< -2.0` and `> +2.0`) | AutoPosing tucking elbows inward across center |
| `max_local_deg` (`*hand*`) | `> 40.0 deg` | Snapped/over-bent wrists or twisted palms |
| `max_local_deg` (`neck`, `head`) | `> 45.0 deg` | Exorcist neck spins or counter-twisted skulls |
| `loop_delta_deg` (`first` vs `last`) | `> 1.5 deg` | Visible hitch or `LimbDir` jump at loop wrap |
| `min_foot_y` (`*foot*`/`*toe*`/`*heel*`) | `< -3.0 cm` | Feet or heels sinking through the floor |

### One-Shot & Fast Moves (`tools/cascadeur-leshy-audit.py`)

Run via `node tools/cascadeur.js py tools/cascadeur-leshy-audit.py '{"scene":"<name>","frames":[start,end]}'`. Audits one clip span at a time using fast-move bounds:

- `max_step_deg`: `30.0°/f`; `max_wrist_deg`: `110.0°`; `max_neck_head_deg`: `60.0°`; `max_shoulder_drift_cm`: `10.0 cm`.
- Direct axial upper-arm twist `TWIST`: `22.0°/f` (avoids chest-plane gimbal artifacts on horizontal/overhead arms).
- Standing slide `SLIDE`: `4.0 cm`; floor sink `SINK`: `-4.0 cm`; planted offset from key target `PLANT`: `10.0 cm`.

## Gate 2: Multi-Angle Visual Contact Sheets

Render clean shaded contact sheets (`cell_width >= 360`; for long travelling moves use `node tools/cascadeur-sheet.js` so the camera tracks the creature instead of zooming out to dots, or `node tools/cascadeur-show.js` for finished overlay clips):

1. **`front`** — exposes shoulder pauldron twist, chest clipping, arm flare, wrist orientation, level footing, and skull alignment (include dense frames over a swing reversal).
2. **`three_quarter`** — checks silhouette, contrapposto, shoulder corners, and claw/secondary-bone readability.
3. **`right` (or `left`) side** — checks hunch, elbow/knee bend direction, pendulum swing, and ground clearance.
4. **Foot close-up (side)** — aim the viewport at the feet of a planted stride (`camera.set`, then the sheet with `camera_preset="current"`), with frames from heel strike to push-off, to verify heel strike, flat slap, carry, push-off, and shin-to-ankle overlap.

## Failure Modes Catalog (16 Known Traps)

| # | Symptom | Root Cause & Fix |
|---|---|---|
| 1 | Shoulders collapse `84 cm` or AutoPosing fails to attach | 45% virtual clavicles act as unconstrained levers; missing stomach/clavicles break `AutoPosingTool.add()`. **Fix:** inline `_csc_stomach` + `88%` stub clavicles + stiff `CLAVICLE` limits (`±6°`, `LB=95`). |
| 2 | Arms-down mob twists upper arms `75–84°` | Stock Biped uses `RigDirection.UP` (T-pose). **Fix:** `RigDirection.LEFT/RIGHT` + `hinge_arm_direction=3` (`cascadeur-minecraft-rig.py`). |
| 3 | "Bottle-cap" shoulder snaps (`6.4°/f`) on back-swing | Human AutoPosing tucks elbows behind spine (`LimbDir` X crosses zero). Rig clamps alone cannot stop it (`AngleConstraints` axis 2 = Z twist; hard `RotationLimitsConstraint` fights clavicles). **Fix:** `rig_mod.exact_elbow` on sparse beats + Z `±6°` + damped `forearm_AdditionalPoint`. |
| 4 | Head tethered backward as mob walks | `neck_MainPoint` starts locked at rest. **Fix:** always drive `neck_MainPoint` with `body_MainPoint` and `head_MainPoint`. |
| 5 | `90–179°` wrist snaps / `162°` neck twists on procedural edits | Moving `*_MainPoint` without rigidly transforming `*_DirectionPoint`, `*_AdditionalPoint`, and `*_LimbDir`. **Fix:** reset to rest pose first and transform every point in the bone cluster together. |
| 6 | `14–17°` loop seam hitch | Matching positions without syncing `*_LimbDir`. **Fix:** two-pass `rig_mod.close_loop_frame`. |
| 7 | Secondary Motion missing (`~0.16 cm` delta) | Calling `physics.snap()` right after `Trajectory smoothness solved`. **Fix:** wait for `Autophysics core finished` in `cascadeur_log.log`. |
| 8 | Real feet bank `-10°` sideways / slide `2.2 px` | Locking only ankle + toe leaves rotation around the sloped ankle-to-toe line free. **Fix:** lock `*_toe_AdditionalPoint` strictly horizontal on every beat. |
| 9 | Straight-arm IK singularity (`> 8 cm` shoulder drift) | Approximate shoulder estimates or targets exceeding `L1 + L2`. **Fix:** 2-pass AutoPosing solve reading exact Pass-1 shoulders + clamping reach `<= 0.972 * (L1 + L2)`. |
| 10 | Secondary leaf bones (claws/loincloth) flip 180° backward | `csc.math.Quaternion` takes `(w, x, y, z)`, not `(x, y, z, w)` (passes Gate 1 silently!). **Fix:** use `(w, x, y, z)` or `from_angle_axis` and verify in Gate 2 close-ups. |
| 11 | Real-toe push-off dips `-4.85 cm` underground | `38°` push-off over `Y=0` under `bezier_clamped` pulls the mid-interval chord down. **Fix:** cap push-off at `24–26°`, add `+1.8..+2.5 cm` Y compensation, keep `*_toe_DirectionPoint` flat. |
| 12 | False `arm_twist` spike on quadruped sprint + stride-2 drift | Horizontal arms hit chest-plane `atan2` gimbal amplification; ballistic bounds still settle in stride 2. **Fix:** cross-check `max_step_deg` + Gate 2; slice **stride 3 (`48..72`)**. |
| 13 | Ledge landing sails past target | AutoPhysics knows only `Y = 0` as ground, and Gate 1 passes such a clip: it doesn't see a missed landing. **Fix:** solve each landing on `Y = 0` in its own scene and check `planted_off`. |
| 14 | Overhead-to-rear arm swing flips `105°` in 1 frame | Key targets > 180° apart or threshold-switching elbow rules. **Fix:** insert an intermediate forward-arm key and blend elbow rules continuously. |
| 15 | Knee snaps open `33–47°/f` at jump lift-off | Hips rise too late in the drive while ankles lag behind. **Fix:** spread hip rise earlier and add an ankle key 2 frames after lift-off. |
| 16 | Angled claw tips clip `-3.9 px` underground silently | Gate 1 checks soles/palms, not rotated leaf boxes. **Fix:** `tools/mob-export.js` audits every corner of every box on moves. |

## Quick Repair Checklists & UI Shortcuts

- **Broken rig / collapsed shoulders:** Re-export `.glb`/`.qrigcasc` with default `--autopose-rig`, open a fresh tab (`scene.new`), close the old tab (`scene.close`), rebuild via `build_minecraft_biped_rig`, verify rest `LimbDir` points `-Z`, overwrite `<mob>.casc`.
- **Elbow-pole shoulder snaps:** Re-author sparse beats from clean `<mob>.casc` using 2-pass `rig_mod.exact_elbow(..., out_bias=0.12)`, re-tile, wait for `Autophysics core finished`, snap, re-audit.
- **Manual wrist/head twist fix in Cascadeur UI:** Jump to keyframe (`Shift+A` / `Shift+D`), switch to **Box Controller** mode, rotate `*_hand_Box` / `head_Box` with `E` (keeps companion points rigidly locked), then refine reach in **Point Controller** mode (`W`). An elbow turns the same way with `*_forearm_Box`.
- **Editing frame 0 of a loop:** copy the pose to the last frame too, or the cycle no longer closes.

| Action | Shortcut / Mouse |
|---|---|
| Play / Pause timeline | `X` |
| Prev / Next frame | `A` / `D` |
| Prev / Next keyframe | `Shift + A` / `Shift + D` |
| Jump to first frame | `Z` |
| Add / Remove keyframe | `F` |
| Select / Move / Rotate | `Q` / `W` / `E` |
| Orbit / Pan / Zoom | `Alt + LMB` / `Alt + MMB` / Scroll (`Alt + RMB`) |
| Focus camera on selection | `T` |

## Open Questions

- On the Leshy walk, the landing foot shifts ~`1.6 px` backward and `1.2 px` laterally right before heel plant (unmeasured by `mob-export.js`, which checks the carrying foot; visually accepted by author).

## Sources

- Archived v1 snapshot: [cascadeur.md](../../archive/v1-snapshots/playbooks/cascadeur.md).
