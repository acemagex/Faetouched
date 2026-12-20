# Leshy v2 Locomotion Suite & 4-Limb Tendon IK Handoff Report

Prepared for Claude's in-game integration (`leshy.mob.json`, `mob-export.js`, `leshy_idle.placeholder.animation.json`, `test-mob-export.js`, EntityJS state machine `walk ↔ jog ↔ sprint`, and **Tendon 4-limb ground IK — legs + hands**).
Date: 2026-12-16 (UTC `2026-12-17T03:33:35Z`).
No files under `minecraft/` were modified, no existing `leshy.bbmodel` / `leshy_feet.bbmodel` or pre-existing `leshy*.casc` files were overwritten, and no `git commit` was made.

## 1. Files Written / Updated

### Model, Rigs & Exports (`art/blockbench/mobs/`)
- `leshy_v2.bbmodel` (`241,528` B) — upgraded 33-bone Blockbench model (`28 → 33` bones, `133` cubes intact, linked `leshy.png` texture, zero UV/texture edits).
- `leshy_v2.cascadeur.glb` (`206,164` B) & `leshy_v2.cascadeur.qrigcasc` (`4,500` B) — AutoPosing-ready Cascadeur rig (`36` joints, only `3` virtual helpers `_csc_head_end`, `_csc_left_heel`, `_csc_right_heel`; all 18 core biped joints map to real model bones).
- `leshy_v2.casc` (`1,471,345` B) — canonical 33-bone calibrated rest rig (`45` AutoPosing entities, `leshy.png` bound, `0` warnings).
- **Walk (rebuilt on `leshy_v2`):** `leshy_v2_walk_keys.casc` (`1,560,342` B), `leshy_v2_walk.casc` (`1,908,133` B), **`leshy_v2_walk.glb` (`644,372` B)**, `leshy_v2_walk.fbx` (`957,680` B).
- **Hunched Predatory Jog (new):** `leshy_v2_jog_keys.casc` (`1,530,921` B), `leshy_v2_jog.casc` (`1,682,263` B), **`leshy_v2_jog.glb` (`413,332` B)**, `leshy_v2_jog.fbx` (`763,040` B).
- **All-Fours Bounding Sprint (new, lowered forward-gaze head, splayed-claw palm-down strikes):** `leshy_v2_sprint_keys.casc` (`1,526,228` B), `leshy_v2_sprint.casc` (`1,623,725` B), **`leshy_v2_sprint.glb` (`367,016` B)**, `leshy_v2_sprint.fbx` (`737,744` B).
- **Transition Preview Reel (Cascadeur preview only, not for game export):** `leshy_v2_locomotion_reel.casc` (`315,514` B) — continuous 344-frame (`11.47 s`) looping `walk → jog → sprint → jog → walk` GeckoLib 8-tick transition showcase built from the three exported GLBs.

### Tooling & Playbook
- `tools/cascadeur-minecraft-rig.py` — added `RIG_PROFILES` (`"walk"`, `"jog"`, `"quadruped_sprint"`) and `profile=` parameter on `build_minecraft_biped_rig`.
- `tools/cascadeur-rig-audit.py` — added `stomach`, `*_clavicle`, `*_foot`, `*_toe` to returned `joints` summary and exposed configurable threshold globals (`AUDIT_MAX_STEP_DEG`, `AUDIT_MAX_SHOULDER_DRIFT`, `AUDIT_MAX_WRIST_DEG`, `AUDIT_MAX_NECK_HEAD_DEG`) while keeping strict defaults.
- `tools/cascadeur-leshy-walk.py` — updated to support real `left_toe`/`right_toe` (flat `*_toe_DirectionPoint` during ball-of-foot push-off) while staying backward-compatible with `_csc_*_toe`.
- `tools/cascadeur-leshy-jog.py` — reusable 2-pass AutoPosing hunched jog generator (`340 cm` stride, `32` frames/stride, 4 strides `0..128`, `profile="jog"`).
- `tools/cascadeur-leshy-sprint.py` — reusable 2-pass AutoPosing all-fours bounding sprint generator (`560 cm` bound, `24` frames/stride, 4 strides `0..96`, `profile="quadruped_sprint"`, `palm_down_rot`, and `apply_claw_and_loincloth_secondary`).
- `tools/cascadeur-leshy-reel.py` — reusable GeckoLib 8-tick transition preview reel builder (`walk → jog → sprint → jog → walk`).
- `knowledge/playbooks/cascadeur.md` — updated with `leshy_v2` 33-bone workflow, `RIG_PROFILES`, ballistic stride-3 slicing, transition reel workflow, auto-start MCP setting, and Failure Modes #10–12.
- `art/blockbench/mobs/leshy-v2-locomotion-report.md` — this report.

---

## 2. Model Verification (`leshy_v2.bbmodel`)

### New Bones (5 added to `leshy_feet.bbmodel`, `28 → 33` bones)
- `stomach` (parent `body`, pivot `[0, 46, 0]`): holds `spine_pillar`; reparents `core` and `upper_body`.
- `left_clavicle` / `right_clavicle` (parent `upper_body`, pivots `[-11, 62, 0]` / `[11, 62, 0]`): hold `*_shoulder_joint`; reparent `*_arm`.
- `left_toe` / `right_toe` (parent `left_foot` / `right_foot`, pivots `[-7, 0, -5]` / `[7, 0, -5]`): hold `*_toe_outer`, `*_toe_inner`.

### `node tools/bbmodel-rebone-check.js art/blockbench/mobs/leshy_feet.bbmodel art/blockbench/mobs/leshy_v2.bbmodel`
```text
new bone stomach in body, pivot 0, 46, 0, 1 boxes
new bone left_clavicle in upper_body, pivot -11, 62, 0, 1 boxes
new bone right_clavicle in upper_body, pivot 11, 62, 0, 1 boxes
new bone left_toe in left_foot, pivot -7, 0, -5, 2 boxes
new bone right_toe in right_foot, pivot 7, 0, -5, 2 boxes
moved spine_pillar: upper_body -> stomach
moved left_shoulder_joint: left_arm -> left_clavicle
moved right_shoulder_joint: right_arm -> right_clavicle
moved left_toe_outer: left_foot -> left_toe
moved left_toe_inner: left_foot -> left_toe
moved right_toe_outer: right_foot -> right_toe
moved right_toe_inner: right_foot -> right_toe
5 new bones, 7 boxes moved, 4 faults
FAULT: bone core hangs on stomach, not body
FAULT: bone upper_body hangs on stomach, not body
FAULT: bone left_arm hangs on left_clavicle, not upper_body
FAULT: bone right_arm hangs on right_clavicle, not upper_body
```
*(The 4 reported reparent faults are solely the expected inline ancestor insertions for `stomach`, `left_clavicle`, and `right_clavicle`; zero cubes, pivots, or UVs were altered.)*

### `node tools/bbmodel-uv-check.js art/blockbench/mobs/leshy_v2.bbmodel` (exit `0`)
```text
leshy_v2.bbmodel: 798 textured faces on a 256x256 sheet (leshy.png)
stray pixels (painted, outside every face): 0
holes (transparent, inside a face): 0
```

---

## 3. Export Slices, Speeds & GeckoLib Integration (`leshy.mob.json`)

Verified directly with `tools/gltf-to-geckolib.js` (`--bbmodel leshy_v2.bbmodel --strip-root-z --loop`) and `tools/mob-export.js` (`checkClip`, `measureGait`, `movementSpeedFor`):

| Clip | GLB Source | Slice (`startFrame..endFrame`) | Length | Stride | World Speed | `movement_speed` | Animated Bones | `checkClip` Faults | Ground / Slide Verification |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `animation.leshy.walk` | `leshy_v2_walk.glb` | **`72..144`** (stride 2) | `2.400 s` | `2.200 blocks` | **`0.917 blocks/s`** | **`0.14571`** | `21` | `[]` (`0`) | `floorPx: [-0.43, 0.02]`, `slidePx: 0.38` |
| `animation.leshy.jog` | `leshy_v2_jog.glb` | **`32..64`** (stride 2) | `1.067 s` | `3.398 blocks` | **`3.186 blocks/s`** | **`0.27165`** | `21` | `[]` (`0`) | `floorPx: [-0.41, 0.19]`, `slidePx: 0.36`; wrist clearance `>= 0.86 blocks` |
| `animation.leshy.sprint` | `leshy_v2_sprint.glb` | **`48..72`** (**stride 3!**) | `0.800 s` | `5.604 blocks` | **`7.004 blocks/s`** | **`0.40280`** | `28` | `[]` (`0`) | Hind soles `[-0.08, 11.36] px` (`0.21–0.28 px` planted slide); palms `[0.04, 20.81] px` (`0.20–1.37 px` planted slide); all 6 claw tips `>= 0.00 px` |

### Integration Checklist & Caveats for Claude
1. **Top bone untouched:** `leshy` holds `0` boxes and is absent (`false`) from all three exported clips.
2. **Sprint slice is stride 3 (`48..72`), not stride 2:** At `7 blocks/s` ballistic momentum, AutoPhysics continues settling across strides 1–2 (`24..48` had `0.31 px` / `2.09°` loop-closure drift); stride 3 (`48..72`) closes cleanly with `faults: []`.
3. **Bipedal `measureGait` vs quadruped `sprint`:** `tools/mob-export.js`'s `measureGait` assumes one hind foot is always planted (bipedal gait). During the `sprint`, both hind feet are airborne for ~65% of the cycle (suspension + forelimb pull), so `gait: true` applies to `walk` and `jog`, while `sprint` needs either a quadruped/airborne gait mode or direct `movement_speed: 0.40280` (`7.004 blocks/s`, `+25%` faster than a `5.61 blocks/s` sprinting player).
4. **28-bone vs 21-bone idle / transition contract (`test-mob-export.js` & `leshy.md`):**
   - `walk` and `jog` animate **`21` bones**: `body, head, left_arm, left_clavicle, left_foot, left_forearm, left_hand, left_leg, left_shin, left_toe, neck, right_arm, right_clavicle, right_foot, right_forearm, right_hand, right_leg, right_shin, right_toe, stomach, upper_body`.
   - `sprint` animates **`28` bones**: those `21` + `left_claw_back, left_claw_front, left_thumb, moss_loincloth, right_claw_back, right_claw_front, right_thumb`.
   - Update `leshy_idle.placeholder.animation.json` to name all **`28`** bones (adding rest `[0, 0, 0]` channels for the 5 new bones `stomach`, `*_clavicle`, `*_toe` and the 7 sprint secondary bones) so `test-mob-export.js` stays green and GeckoLib blends smoothly over 8 ticks instead of snapping back in 5 ticks.
5. **Phase-locked 8-tick transitions verified:**
   - All three clips share `u = 0` = left hind foot strike.
   - Checked GeckoLib Euler rotation continuity across `walk → jog → sprint → jog → walk`: max single-axis Euler delta across all transitions is **`61.4°`** (`walk ↔ jog`, `right_forearm`) and **`75.2°`** (`jog ↔ sprint`, `left_hand`) — zero 360° wraps or flips.

---

## 4. Tendon 4-Limb Inverse Kinematics Spec (Legs + NEW Hand/Arm IK)

**Author requirement:** *"It will need to do IK for the hands now as well."*

### Hierarchy & `lower` (`minecraft/kubejs/assets/faetouched/tendon/leshy.json`)
- **`top`:** `"leshy"` (empty, unmoved).
- **`lower`:** `["body", "left_leg", "right_leg"]` — unchanged! Because the arms hang under `body → stomach → upper_body → *_clavicle → *_arm`, lowering `body` automatically lowers both shoulders before arm IK solves (matching Tendon's `body → legs → arms` solve order from `knowledge/proposals/ik-mod.md`).

### Hind Leg Chains (unchanged bones, plus child `*_toe`)
- `left_leg` (`[-7, 38, 0]`, parent `leshy`) → `left_shin` (`[-7, 22, 0]`) → `left_foot` (`[-7, 10, 0]`) → child `left_toe` (`[-7, 0, -5]`). Right side mirrors at `+7`.
- Knee bend: **`points: "forward"`**, positive-X rotation in GeckoLib (`rotX` in sprint: `+72.8°..+154.1°`).
- Foot sole unchanged: `sole: [-8, 8]`, `width: 8`, `10 px` below `*_foot`.

### NEW Front Arm / Hand Chains (for all-fours sprint & future reach/brace)
- **Left arm chain:**
  - `upper`: `"left_arm"` (parent `left_clavicle`, pivot `[-13, 62, 0]`)
  - `bend`: `"left_forearm"` (pivot `[-17, 44, -1]`)
  - `end`: `"left_hand"` (pivot `[-17, 26, -4]`)
- **Right arm chain:** mirrors at `+13, +17` (`right_arm`, `right_forearm`, `right_hand`).
- **Exact segment lengths:**
  - Upper arm (`*_arm → *_forearm`): **`18.47 px`** (`1.154 blocks`)
  - Forearm (`*_forearm → *_hand`): **`18.25 px`** (`1.141 blocks`)
  - Total shoulder-to-wrist reach: **`36.71 px`** (`2.295 blocks`)
- **Elbow bend direction:** **`points: "backward"`** — elbows bend with **negative-X** rotation in GeckoLib (`rotX` in sprint: `-4.7°..-124.4°`, opposite sign from knees!).
- **Palm-down ground contact surface (critical geometry difference vs feet!):**
  - At rest, `left_hand` hangs vertically with its palm facing medially (`-X` in Cascadeur / `+X` in Blockbench at `x = -14`, `3 px` inboard of the wrist pivot `[-17, 26, -4]`).
  - During the all-fours sprint stance (`f60..64`), `left_hand` / `right_hand` pitches palm-down so the inner palm face (`[-14, 21..26, -7..-1]` on left, `[14, 21..26, -7..-1]` on right; `5 px` fore-aft × `6 px` wide) sits flat on `Y = 0` (`Y = 0.04..0.68 px`), putting the wrist pivot (`*_hand`) at **`Y = 3.50..3.57 px`** (`0.22 blocks`) in stance and **`22.3 px`** (`1.39 blocks`) during airborne suspension.
  - Splayed claws (`*_claw_front`, `*_claw_back`, `*_thumb`) extend `5..16 px` forward along hand local `-Y` (`Y = 0.00..5.35 px` throughout the stride).
- **Pose-based engagement across gaits:**
  - In `walk` (`min_wrist_y >= 1.2 blocks`) and `jog` (`min_wrist_y >= 0.86 blocks`), the hands stay high in the air and never approach ground stance height — so pose-based plant detection naturally engages ground IK on the hands **only during the all-fours sprint** (and during the `jog ↔ sprint` transition, where a brief `-14.1 cm` pre-IK toe dip at `jog→sprint` frame 142 is also clamped cleanly onto ground by Tendon leg IK).
  - Recommended axial twist guard on `*_arm`: keep upper-arm axial twist clamped gently (as in Cascadeur's `±6°` walk / `±15°` sprint rig rules) so blocky shoulder pauldrons stay aligned with the torso on uneven ground.

---

## 5. Gate 1 & Gate 2 Audits + Issues Resolved

- **Walk (`leshy_v2_walk.casc`, `0..288`):** Gate 1 **`ok: True`, `0` violations, `skipped: []`**, shoulder drift `2.92 / 2.96 cm`, arm twist `0.60 / 0.56°/f`, loop seam `<= 0.06°`.
- **Jog (`leshy_v2_jog.casc`, `0..128`):** `skipped: []`, shoulder drift `2.60 / 2.73 cm`, arm twist `1.84 / 1.64°/f` (`elbow_crossed_zero = False`), `min_foot_y = -2.33 cm`, loop seam `<= 0.05°`, `min_wrist_y = 185.8 cm`. Gate 2 side, front, and 3/4 sheets visually verified clean.
  - *Issue fixed:* Initial `38°` real-toe push-off dipped `left_toe` to `-4.85 cm` mid-bezier; lowered to `26°` with `+1.8 cm` chord compensation → `floorPx [-0.41, 0.19] px`, `slidePx 0.36 px`.
- **Sprint (`leshy_v2_sprint.casc`, `0..96`):** `skipped: []`, shoulder drift `5.05 / 5.94 cm (< 8.0)`, `elbow_crossed_zero = False`, `min_foot_y = -2.61 cm (> -3.0)`, `neck <= 32.2°`, `head <= 40.3°`, loop seam `<= 0.05°`. *(Informational: `arm_twist` Euler projection reads `21.4 / 24.9°/f` at frame 60 solely from horizontal-arm gimbal projection; actual 3D arm step is `18.0–18.5°/f`.)* Gate 2 side, 3/4, front, claw close-up, and `walk → jog → sprint → jog → walk` transition sheets visually verified clean.
  - *Issues fixed:*
    1. First pass stretched `left_arm` to `100%` reach (`14.9 cm` drift); tuned beat-3 reach + added `96%` max-reach clamp (`5.05 / 5.94 cm` drift).
    2. `csc.math.Quaternion` uses `(w, x, y, z)` constructor order rather than `(x, y, z, w)`, which initially flipped the 6 secondary claw bones 180° backward; caught on Gate 2 close-up renders and fixed via `_rot_from_x_then_z` (all 6 claws now splay forward above `Y = 0` and curl into a rake on push-off).
    3. Iterated sprint head pitch per author review: changed from upward crane → deep horizontal gore → final **lowered forward-gaze stalk** (`head_dir_y = -14..-36`, `8°–20°` down-forward, keeping glowing eyes locked on the player and reserving deep antler drop for a future gore attack wind-up).

## 6. Author Review & Approval

Previewed live in Cascadeur across individual clips (`leshy_v2_walk.casc`, `leshy_v2_jog.casc`, `leshy_v2_sprint.casc`) and the continuous 344-frame `walk → jog → sprint → jog → walk` GeckoLib transition reel (`leshy_v2_locomotion_reel.casc`).

Author's exact words (`2026-12-16`):
> "When you finish the change up, go ahead and export it and let Claude know that it can get everything set up to test in game. It will need to do IK for the hands now as well."
