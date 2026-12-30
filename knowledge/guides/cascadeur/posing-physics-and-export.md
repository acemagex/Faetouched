---
title: Cascadeur Posing, AutoPhysics, Moves & GeckoLib Export
summary: Sparse 2-pass AutoPosing, articulated foot beats, 4-stride AutoPhysics baking, one-shot moves and overlays, and GeckoLib 4.9.6 export via mob-export.js.
kind: guide
status: active
updated: 2026-12-30
covers:
  - tools/gltf-to-geckolib.js
  - tools/test-cascadeur-bridge.js
  - tools/mob-overlay.js
  - tools/cascadeur-leshy-walk.py
  - tools/cascadeur-leshy-jog.py
  - tools/cascadeur-leshy-sprint.py
  - tools/cascadeur-leshy-moves.py
  - tools/cascadeur-leshy-reel.py
relates_to:
  - knowledge/guides/cascadeur/setup-and-rigging.md
  - knowledge/guides/cascadeur/audits-and-failure-modes.md
  - knowledge/world/creatures/leshy-design.md
---

# Cascadeur Posing, AutoPhysics, Moves & GeckoLib Export

## Step 3: Sparse Two-Pass AutoPosing (Loops)

1. Set a 1-stride timeline (e.g., `0..72` for walk), place sparse keys (`[0, 9, 18, 27, 36, 45, 54, 63, 72]`), and set `bezier_clamped` interpolation across the range.
2. Solve the 8 unique beats (`0..63`) via `csc.domain.Strategy`:
   - **Lock before setting Position:** Call `store_entity_data(sess, eid, EntityDataType.Locked, True, f)` on every driven handle before writing `Position`: the solver overwrites an unlocked one.
   - **Drive `neck_MainPoint` forward:** `neck_MainPoint` starts locked at rest; leaving it unmoved tethers the head backward as the body advances.
   - **Two-pass exact-shoulder elbow solve:** Run Pass 1 with elbows unlocked so AutoPosing solves pelvis, spine, shoulders, neck, head, feet, and hands. Read exact solved `left_arm_MainPoint` / `right_arm_MainPoint`, clamp hand reach within `<= 0.972 * (L1 + L2)` (`0.96` for quadruped bounds) with pendulum swing lift, then run Pass 2 locking `*_forearm_MainPoint` to `rig_mod.exact_elbow(p_sh, p_hand, L1, L2, side_sign, out_bias=0.12)`.
   - Keep `direction_controller_chest` yaw modest (`~10°`) on broad-shouldered mobs and keep hand arcs clear of bulky torsos.
   - **Articulated real feet (6-DoF lock):** Lock `*_foot_MainPoint`, `*_toe_MainPoint`, AND `*_toe_AdditionalPoint` strictly horizontal (`toe + rest_add_off`) on every beat, plus keep `*_toe_DirectionPoint` flat when grounded. On real-toe rigs, cap push-off angle at `+24°..+26°` with `+1.8..+2.5 cm` Y chord compensation so `bezier_clamped` does not dip underground mid-interval.

### Settled Heavy-Walk Foot Beats (`tools/cascadeur-leshy-walk.py`)

`STRIDE_CM = 220`, `z = 0.25 * stride`, `s = +1` left / `-1` right, right foot offset by 4 beats:

| Beat | Phase | Target Formula |
|---|---|---|
| `0` | Heel strike (`-13°`, toes up) | `heel = (x, 0, z - 50)`; `ankle = heel + rx(-13, -heel_off)`; `toe = ankle + rx(-13, toe_off)` |
| `1, 2, 3` | Flat slap & carry (`0°`) | `ankle = (x, foot_rest_y, z)`; `toe = ankle + toe_off` |
| `4` | Heel peel push-off (`+22°`) | `toe = (x, 0, z + 50)`; `ankle = toe + rx(+22, -toe_off)` |
| `5` | Early swing (`+12°` toe drag) | `ankle = (x + 3s, foot_rest_y + 33.5, z + 74)`; `toe = ankle + rx(+12, toe_off)` |
| `6` | Passing (`0°` level) | `ankle = (x + 3.5s, foot_rest_y + 29.5, z + 145)`; `toe = ankle + toe_off` |
| `7` | Reaching (`-12°`, toes up) | `ankle = (x + 1.5s, foot_rest_y + 13.5, z + 202)`; `toe = ankle + rx(-12, toe_off)` |
| `8` | Cycle wrap | Beat `0` + `(0, 0, 220)`, synced in two passes via `rig_mod.close_loop_frame` (`< 0.1°` seam) |

## Step 4: Multi-Stride Tiling & AutoPhysics Baking

Always author locomotion loops **moving forward across 4 strides** (e.g., `0..288` for walk, `0..96` for 24-frame sprint) so AutoPhysics computes real forward momentum and ground fulcrums without start/end transients:

1. Extend timeline, key sparse frames across all 4 strides with `bezier_clamped`, and tile using `rig_mod.tile_strides(scene, view_scene, cycle_len, step, 4, STRIDE_CM)`.
2. Save the pre-physics `.casc` checkpoint (`scene.save(overwrite=true)`).
3. Enable AutoPhysics (`physics.enable(enabled=true)`).
4. **Wait for the full solver before snapping:** AutoPhysics runs asynchronously (~10–20 s). Poll `status.log` until `cascadeur_log.log` prints the complete chain ending in `Secondary motion solved` → `Restore unbound solved` → `Fix collisions solved` → **`Autophysics core finished`**. Snapping early silently drops Secondary Motion and Physics Corrector changes. The solver's result differs by a degree or two from run to run, so leave a margin to every limit instead of tuning a pose until it just passes.
5. Call `physics.snap()`, wait for `jobs.get(..., wait_s=30)` to complete, apply any post-snap secondary leaf bones (such as splayed claws or trailing moss using `csc.math.Quaternion(w, x, y, z)` — **never** `(x, y, z, w)`), and save.
6. Bind live camera tracking to `body_MainPoint` (`three_quarter`, `distance=1050`), and verify `camera.get().position[2]` shifts by `+STRIDE_CM` from frame 0 to 1 stride: `camera.track` can report `changed: false` in a new tab without having bound anything. If the camera stands still, switch **Track selection with camera** off and on again. Return to frame 0, save, and run both mandatory audit gates ([Audit Gates & Failure Modes](audits-and-failure-modes.md)).

## Step 5: One-Shot Moves & Loop Overlays

Non-looping moves (jumps, landings, grabs, gores, climbs) follow stricter grounding rules (`tools/cascadeur-leshy-moves.py`, `tools/mob-overlay.js`):

- **Continuous physical scenes:** Author each move moving through real gravity (`980 cm/s²`) and real travel so AutoPhysics sees true momentum; slice individual clips afterwards. Several sequential clips sharing a hold pose (e.g., `grab`, `hold`, `throw`, `miss`) come from one single solved scene so transitions match exactly.
- **Seam beats:** Ends that meet a locomotion loop reuse that loop's exact beat targets. Variable-duration airborne phases cut at a nearly still flight pose; landings start in a **floor-level scene of their own** (AutoPhysics only recognizes `Y = 0` as ground, never elevated ledges).
- **World-path export (`<scene>.path.json`):** Stores per-frame root translation and clip boundaries alongside the `.glb`. `mob-export.js` strips root travel from the clip and writes server-tick movement curves (`moves` in `gait/<mob>.json`), rejecting any move with sole/palm slide `> 1.5 px` or any box corner `> 2 px` underground while grounded.
- **Loop overlays (e.g., sprint gore, walk carry):** Take only the body from the new scene: limbs solved afresh come out worse than the approved loop's (faster snaps, a flicking foot). Solve the move over repeated strides of the base loop (8 phase offsets in one scene so every eighth of a stride gets a clip). `tools/mob-overlay.js` extracts spine/neck/head rotational deltas against a **completely clean plain stride** (clear of all move tails), overlays them onto the approved loop while preserving legs unchanged, re-solves arms so planted hands stay within `0.5 px` (a chest thrown high over a standing hand pulls the shoulder out of its socket, so the trunk gives way, capped at `"most": 0.8`, and the neck does the work), and previews finished clips on a bare skeleton via `node tools/cascadeur-show.js <mob> <clips> --speed <b/tick> --loop <clip>`.
- **A pose held over a loop (the carry):** Lock every point the move does not use where the loop has it, or the solver lets the free arm and the feet wander.
- **Climbs (no AutoPhysics):** Because AutoPhysics has no elevated ledges, `climb_2`/`climb_3` are keyed directly and verified offline against `prototypes/leshy-moves/climb-gate.js`. An ankle that passes close by its hip flips the leg in one frame, so move the hips back and up while a leg comes onto the ledge. Tell the knee where to point with `*_shin_MainPoint`: ahead for a leg that hangs, up for one that reaches forward.
- **Stop on refused solves:** Any automation script must abort if Cascadeur refuses a solve (e.g., while Minecraft is open) rather than exporting the unsolved scene.

## Step 6: Export `.glb` & Convert to GeckoLib 4.9.6

1. Export from Cascadeur (Indie+) via `import_export.export(objects="all", frames="all")` to the filename in `<mob>.mob.json`. Close the scene's tabs once exported.
2. For any mob with `<mob>.mob.json`, run `node tools/mob-export.js <mob>` (`--dry-run` validates without writing). It converts every clip, slices steady-state strides, writes 8 phase copies, measures ground speed from planted feet, validates sole/claw clearance, and writes all GeckoLib assets.
3. Direct single-clip conversion:
   ```bash
   node tools/gltf-to-geckolib.js art/blockbench/mobs/<mob>_walk.glb \
     --bbmodel art/blockbench/mobs/<mob>.bbmodel \
     --name animation.<mob>.walk \
     --start-frame 72 --end-frame 144 --strip-root-z
   ```
   - `--start-frame` and `--end-frame` count the scene's frames (`--scene-fps`); `--fps` is only the rate of the result.
   - `--bbmodel` is always required (Cascadeur drops glTF `extras` on export).
   - Slice **stride 2** (`72..144`) for walks/jogs, and **stride 3** (`48..72`) for fast ballistic sprints where AutoPhysics is still settling in stride 2.
   - `--strip-root-z` removes uniform forward travel while keeping vertical bob and hip-glued legs, strips `_csc_*` helpers, reads bind matrices from `skins[0].inverseBindMatrices`, refuses missing or rotated-at-rest bones, and outputs GeckoLib `4.9.6` `ZYX` linear keyframes. Verify bridge math with `node tools/test-cascadeur-bridge.js`.

### Reference Verified Leshy Gait Metrics (Synced with [leshy-design.md](../../world/creatures/leshy-design.md))

| Gait | Stride | Speed | Ground Slide (Clip) |
|---|---|---|---|
| Walk (`leshy_v2`) | `2.17 blocks / 2.40 s` | `0.91 blocks/s` | `0.22 px` |
| Jog (`leshy_v2`) | `3.36 blocks / 1.07 s` | `3.15 blocks/s` | `0.24 px` |
| Sprint (`leshy_v2`, stride 3) | `5.60 blocks / 0.80 s` | `7.00 blocks/s` | Feet `0.44 px`; R palm `0.88 px`; L palm `2.76 px` (compensated by [Tendon IK](../../world/creatures/leshy-rig-and-ik.md)) |

`tools/cascadeur-leshy-reel.py` can preview transitions visually inside Cascadeur, but remember GeckoLib `4.9.6` blends from held pose to frame `0` of the incoming clip before advancing it (`tools/mob-paces.js` computes real in-game transitions).

## Sources

- Archived v1 snapshot: [cascadeur.md](../../archive/v1-snapshots/playbooks/cascadeur.md).
