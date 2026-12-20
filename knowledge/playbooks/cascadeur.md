---
type: Playbook
title: Cascadeur
description: Co-authoring Minecraft GeckoLib mob animations in Cascadeur 2026.3+ via glTF and cascadeur-mcp-plus: setup, the settled AutoPosing + AutoPhysics + Secondary Motion calibration ("Test C") for blocky rigs, failure modes, automated per-frame audit gates, repair workflows, and moves played once (a jump) with the creature's own way taken out.
tags: [art, models, animations, cascadeur, blockbench, tooling]
mods: { geckolib: "4.9.6" }
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:09Z }
files:
  - ../../tools/bbmodel-to-cascadeur-gltf.js
  - ../../tools/cascadeur-minecraft-rig.py
  - ../../tools/cascadeur-leshy-walk.py
  - ../../tools/cascadeur-leshy-jog.py
  - ../../tools/cascadeur-leshy-sprint.py
  - ../../tools/cascadeur-leshy-reel.py
  - ../../tools/cascadeur-rig-audit.py
  - ../../tools/cascadeur.js
  - ../../tools/cascadeur-sheet.js
  - ../../tools/cascadeur-show.js
  - ../../tools/mob-overlay.js
  - ../../tools/cascadeur-leshy-rig.py
  - ../../tools/cascadeur-leshy-moves.py
  - ../../tools/cascadeur-leshy-audit.py
  - ../../tools/test-cascadeur-client.js
  - ../../tools/gltf-to-geckolib.js
  - ../../tools/test-cascadeur-bridge.js
  - ../../tools/mob-export.js
  - ../../tools/test-mob-export.js
sources:
  - id: bridge
    resource: ../../tools/bbmodel-to-cascadeur-gltf.js
    title: Blockbench .bbmodel to Cascadeur AutoPosing-ready .glb and .qrigcasc exporter
  - id: mcbiped
    resource: ../../tools/cascadeur-minecraft-rig.py
    title: Reusable MinecraftBiped Cascadeur rig builder, Test C calibration, locomotion rig profiles, and sagittal elbow helpers
  - id: leshy-walk
    resource: ../../tools/cascadeur-leshy-walk.py
    title: Leshy articulated-foot and real-toe AutoPosing heel-to-toe walk generator and telemetry script
  - id: leshy-jog
    resource: ../../tools/cascadeur-leshy-jog.py
    title: Leshy 33-bone hunched predatory jog (~3.2 blocks/s) AutoPosing generator
  - id: leshy-sprint
    resource: ../../tools/cascadeur-leshy-sprint.py
    title: Leshy 33-bone all-fours splayed-claw bounding sprint (~7.0 blocks/s) AutoPosing and secondary-bone generator
  - id: leshy-reel
    resource: ../../tools/cascadeur-leshy-reel.py
    title: Continuous looping GeckoLib 8-tick transition preview reel builder (walk -> jog -> sprint -> jog -> walk)
  - id: audit
    resource: ../../tools/cascadeur-rig-audit.py
    title: Per-frame Cascadeur animation health audit script (0..N frame checks including shoulder twist and elbow pole flips)
  - id: convert
    resource: ../../tools/gltf-to-geckolib.js
    title: Cascadeur .glb/.gltf to GeckoLib 4.9.4 .animation.json converter (with stride slicing and root-Z stripping)
  - id: gl
    resource: ../../minecraft/mods/geckolib-neoforge-1.21.1-4.9.4.jar
    title: Installed GeckoLib 4.9.4 jar (RenderUtil ZYX rotation order and Bone transforms)
  - id: csc-mcp
    resource: https://github.com/Karylcode/cascadeur-mcp-plus
    title: Cascadeur MCP Plus v0.6.0 stdio proxy and in-app server
  - id: csc-plans
    resource: https://cascadeur.com/plans
    title: Cascadeur Free vs Indie vs Pro licensing and export tiers
---

# Setup & MCP bridge

- **Cascadeur 2026.3.2** (per-user install at `%LOCALAPPDATA%\Cascadeur\cascadeur.exe`, signed by Nekki Limited). Start its built-in script server from **Scripts > MCP > Start script server** (`http://127.0.0.1:8765`, endpoints `/health`, `/run`, `/mcp`), or enable auto-start on launch via **Settings > Startup > Launch MCP server** (or environment variable `CASCADEUR_MCP_AUTOSTART=1`, per Cascadeur's bundled `script_server/README.md`).
- **Python 3.12** (`%LOCALAPPDATA%\Programs\Python\Python312\python.exe`) runs the zero-dependency stdlib stdio proxy for **`Karylcode/cascadeur-mcp-plus` v0.6.0** (`%LOCALAPPDATA%\Programs\cascadeur-mcp-plus\proxy.py`), registered as `cascadeur-plus` in `~/.gemini/config/mcp_config.json`.[^csc-mcp]
- **License gate:** Cascadeur Free includes full rigging, AutoPosing, AutoPhysics, Secondary Motion, and `.casc` saving, but locks `.glb`/`.fbx`/`.dae`/`.usd` export (`scene.info` reports `"export": false`). **Cascadeur Indie** is the minimum tier required to export animations back into `.animation.json`; never attempt to work around the export lock via Python scripting.[^csc-plans]
- **Cascadeur 2026.3.2 compatibility notes (vs 2026.2.3):**
  - `GET /health` changed keys from `idle_subscription`/`message_subscription` to `server_version`, `scenes`, and `exe`. Local `proxy.py` and `doctor.py` in `%LOCALAPPDATA%\Programs\cascadeur-mcp-plus` are patched to accept both signatures.
  - `rigging.quick_rig` in MCP Plus 0.6.0 fails (`missing csc.tools.RiggingWindow.generate_rig_elements`). Always build rigs through `tools/cascadeur-minecraft-rig.py` (which drives Cascadeur's native `prototypes.rigs.qrt.biped.Biped` + `rig_mode.off.run(scene, True, True)` via `run_python`).[^mcbiped]
  - `pose.set(autoposing=true)` invokes the legacy QML action `AutoPosingTool.AutoUnlock`, popping up `"AutoPosing: action 'AutoUnlock' failed"` toasts in 2026.3.2. Never call `pose.set(autoposing=true)`; drive Cascadeur's native neural AutoPosing cleanly via `csc.domain.Strategy` + `store_entity_data` instead (see Step 3 below).
  - Cascadeur's `rig_mode.on.run_after_import` unconditionally opens a modal `'Rig mode helper'` dialog (*"For humanoid characters it's best to use the quick rigging tool. Launch it?"*) with no "Don't show again" toggle. Local `%LOCALAPPDATA%\Programs\cascadeur-mcp-plus\cascadeur_mcp_plus\scene_tools.py` (`enter_rig_mode`) is patched to create `RigInfo` and call `rig_mode.on.on(...)` silently by default (`path="run_after_import_silent"`, `show_helper_dialog=False`). Never call `rig_mode.on.run_after_import` or `rig_mode.on.run` directly from `run_python`.
  - **Single-threaded GUI bridge rule:** Cascadeur runs MCP calls serially on its GUI thread. With multiple heavy tabs open, avoid firing large batches of parallel MCP calls (keep batches small or run sequential steps inside one `run_python` call) or later calls can hit the 60-second GUI timeout. Never close a scene from `run_python` (use `scene.close`), and never close the last open tab.
  - Official 2026.3.2 agent docs live at `%LOCALAPPDATA%\Cascadeur\resources\scripts\python\scripts\mcp\script_server\docs\` (`operations.md`, `traps.md`). Check `traps.md` before writing new `run_python` scripts.

# Settled workflow: AutoPosing + AutoPhysics + Secondary Motion ("Test C")

The primary animation method for Faetouched biped mobs uses **sparse neural AutoPosing keyframes** (~8 keys per stride) + **AutoPhysics & Secondary Motion** calibrated at the rig level — avoiding hand-tweaked per-frame animation while keeping blocky Minecraft shoulders square and heavy and forearms/hands loose and reactive. Settled and approved by the author on the 5-block Leshy boss (`2026-12-16`, `art/blockbench/mobs/leshy_walk_testC_combined.casc`).

## Step 1: Export an AutoPosing-ready rig from `.bbmodel`

```powershell
node tools/bbmodel-to-cascadeur-gltf.js art/blockbench/mobs/<mob>.bbmodel art/blockbench/mobs/<mob>.cascadeur.glb
```

What `bbmodel-to-cascadeur-gltf.js` does automatically in default `--rig-mode cascadeur` (`--autopose-rig` on by default; pass `--no-autopose-rig` only for minimal clavicle-free Chibi-style rigs without AutoPosing):[^bridge]
- Rotates 180 degrees around Y (`-Z` Blockbench front becomes `+Z` Cascadeur front, proper determinant `+1`, no winding inversion).
- **Centimeter scale (`--scale 6.25`, i.e., `100/16` cm/px):** Cascadeur treats glTF units 1:1 as centimeters (`980 cm/s^2` gravity), so `6.25` maps 1 Minecraft block = 100 cm (1 m).
- Reparents root-sibling legs (`left_leg`/`right_leg`) under `body`/`pelvis` so QRT sees a unified hip while storing the original `.bbmodel` hierarchy inside glTF `extras.faetouched`.
- **Inserts inline `_csc_stomach` + short `88%`-width stub clavicles (`_csc_left_clavicle`, `_csc_right_clavicle`):** Cascadeur's neural `AutoPosingTool.add()` hard-requires *both* an inline `stomach` (strict ancestor of `chest`) and `clavicle_l`/`clavicle_r`. Placing virtual clavicles at `88%` of shoulder width (`--clavicle-ratio 0.88`, ~9–10 cm beside the arm socket rather than a 45 cm mid-chest lever) unlocks full 43-entity AutoPosing while keeping shoulder socket drift `< 2.6 cm`. All `_csc_*` bones are stripped and folded cleanly back into the untouched `.bbmodel` bones on conversion.
- Inserts missing foot/toe/head-tip helpers (`_csc_left_foot`, `_csc_right_foot`, `_csc_left_toe`, `_csc_right_toe`, `_csc_head_end`) and emits `<mob>.cascadeur.qrigcasc` alongside the `.glb`.
- **A model with full real locomotion anatomy** (`stomach`, `left_clavicle`/`right_clavicle`, `left_foot`/`right_foot`, `left_toe`/`right_toe`; implemented and verified on the 33-bone `art/blockbench/mobs/leshy_v2.bbmodel`, 2026-12-16) maps all 18 core Cascadeur biped joints directly onto real `.bbmodel` bones, leaving only 3 passive `_csc_*` helpers (`_csc_head_end`, `_csc_left_heel`, `_csc_right_heel`). Real `stomach` unlocks lower-spine coil/extension, real clavicles unlock quadruped scapula reach, and real `*_toe` unlocks true ball-of-foot peel-off during jogs and bounding sprints while keeping Tendon's exact leg chains intact.
- **A model with foot bones of its own** (`left_foot`, `right_foot`; earlier 28-bone `art/blockbench/mobs/leshy_feet.bbmodel`, 2026-12-16, the author's answer to question 159) keeps them as the rig's `foot_l`/`foot_r` joints so ankle rotation exports directly back into GeckoLib. The foot joint sits at the real ankle (e.g., `62.5 cm` above ground on Leshy instead of the `12.5 cm` virtual helper height), shortening the knee-to-ankle segment (`75 cm` vs `125 cm`). `bbmodel-to-cascadeur-gltf.js` also emits passive heel markers (`_csc_left_heel`, `_csc_right_heel`) at `[±x, 0, -50]` that ride on the foot bone and are checked for floor penetration by `tools/cascadeur-rig-audit.py`.

## Step 2: Import and build the calibrated `MinecraftBiped` master rig

1. Open a fresh tab (`scene.new`) and import `<mob>.cascadeur.glb` via `import_export.import_model(..., enter_rig_mode=true)`.
2. Run `tools/cascadeur-minecraft-rig.py` inside `run_python` to build the calibrated `MinecraftBiped` rig, exit Rig mode cleanly, attach neural AutoPosing, and bind the entity's PNG texture (`roughness=0.9`, `metallic=0.0`, `always_show_textures=True`):[^mcbiped]

```python
import sys, importlib
sys.path.insert(0, r"C:\Users\Ace\AppData\Roaming\PrismLauncher\instances\Faetouched\tools")
rig_mod = importlib.import_module("cascadeur-minecraft-rig")
importlib.reload(rig_mod)

result = rig_mod.build_minecraft_biped_rig(
    scene, view_scene, app,
    qrig_path=r"C:\Users\Ace\AppData\Roaming\PrismLauncher\instances\Faetouched\art\blockbench\mobs\<mob>.cascadeur.qrigcasc",
    texture_path="C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/kubejs/assets/faetouched/textures/entity/<mob>.png",
    arms_down=True,  # False only if the .bbmodel rests in a T-pose
    profile="walk",  # "walk" (Test C defaults), "jog", or "quadruped_sprint"
)
```

3. Save the untouched neutral rest pose as `art/blockbench/mobs/<mob>.casc` and branch every clip **of that profile** from it. The profile is set when the rig is built, so a clip of another profile needs a fresh build with its own `profile=`.

**The Leshy's files are not all one rig** (found 2026-12-16, B-213, from the Gemini session's transcript). `leshy.casc` was saved at 00:42 that day from the first rig, which has no stomach or clavicles, so AutoPosing cannot attach to it: do not branch a clip from it. `leshy_walk_testC_combined.casc` is the archived footless walk, and `leshy_feet.casc` is the 28-bone articulated-foot rest rig. The 33-bone **`art/blockbench/mobs/leshy_v2.casc`** (`leshy_v2.bbmodel` + `leshy_v2.cascadeur.glb`/`.qrigcasc`, 43 AutoPosing points and 3 direction controllers, 0 warnings) is the current rest rig, built with the `walk` profile: branch walks from it. The jog and the sprint were built afresh with `profile="jog"` and `profile="quadruped_sprint"` (`leshy_v2_jog_keys.casc`, `leshy_v2_sprint_keys.casc`); from `leshy_v2.casc` they would get the walk's physics.

### Multi-gait rig profiles (`RIG_PROFILES` in `cascadeur-minecraft-rig.py`)

Different locomotion modes on the same 33-bone skeleton select a `profile=` in `build_minecraft_biped_rig` (`LB` is Local Blending, `D` Damping; the code holds the full set):[^mcbiped]

| Profile | Clavicles / Spine | Arms / Forearms / Hands | When to use |
| :--- | :--- | :--- | :--- |
| **`"walk"`** (Test C) | Clavicles `±6°` (`LB=95`); Spine `±25°/20°/15°` (`LB=100`) | Arms `LB=20, D=25`; Forearms/Hands `LB=5, D=6` (heavy pendulum) | Slow, heavy stalks (`~0.9 blocks/s`) where loose reactive arm swing drives weight |
| **`"jog"`** | Clavicles `±10°/10°/8°` (`LB=90`); Spine `±30°/22°/18°` (`LB=95`) | Arms `LB=45, D=22`; Forearms `LB=30, D=16`; Hands `LB=35, D=16` | Hunched predatory runs (`~3.2 blocks/s`, `tools/cascadeur-leshy-jog.py`) where arms pump faster without rubbery pendulum whip[^leshy-jog] |
| **`"quadruped_sprint"`** | Clavicles `±22°/18°/15°` (`LB=85`); Spine `±40°/25°/20°` (`LB=90`) | Arms `LB=80, D=25`, `±150°`; Forearms `LB=80, D=25`; Hands `LB=90, D=30` | All-fours bounding charges (`~7.0 blocks/s`, `tools/cascadeur-leshy-sprint.py`) where planted hands act as load-bearing AutoPhysics fulcrums instead of hanging pendulums[^leshy-sprint] |

### Settled "Test C" rig & Secondary Motion parameters (baked into `cascadeur-minecraft-rig.py`)

In Cascadeur's `RigidBody` / `AngleConstraints` local convention for arms-down biped limbs: **Axis 0 (`X`) = forward/back swing (flexion/extension)**, **Axis 1 (`Y`) = sideways abduction/adduction**, and **Axis 2 (`Z`) = longitudinal axial twist around the bone**.

| System / Node | Settled "Test C" setting | Why |
| :--- | :--- | :--- |
| **Elbow hinge orientation** (`FOREARM_L/R`) | `RigDirection.LEFT` / `RIGHT` + `BipedSettings(hinge_arm_direction=3, hinge_leg_direction=3)` | Overrides Biped's T-pose `UP` plane normal so arms-down Minecraft models get rest `LimbDir = [0, -5.5, -49.7]` (straight `-Z`) instead of a 63-degree outward twist. |
| **Clavicles** (`CLAVICLE_L/R`) | `AngleConstraints`: `[-6, -6, -6] .. [6, 6, 6]`; `Local Blending = 95`, `Damping = 45`, `Muscle Stiffness = 100` | Locks the 88% stub clavicles tightly to the timber ribcage (`< 2.5 cm` socket drift) while keeping AutoPosing active. |
| **Upper arms** (`ARM_L/R`) | `AngleConstraints`: `[-110, -40, -6] .. [110, 40, 6]`; `Local Blending = 20`, `Damping = 25`, `Muscle Stiffness = 8`, `Local Stiffness = 4` | Leaves forward/back swing wide open (`±110°`) while tightly clamping **Z axial twist (`±6°`)** and damping shoulder wobble. |
| **Elbow twist plane** (`*_forearm_AdditionalPoint`) | `Local Blending = 20`, `Damping = 25` | `forearm_AdditionalPoint` is shared with `arm_MainPoint` (`_post_additionals_set`) and controls the twist plane of both upper and lower arm; damping it keeps the shoulder pad calm without stiffening elbow swing. |
| **Forearms & hands** (`FOREARM_L/R` `MainPoint`, `HAND_L/R`) | `FOREARM` `AngleConstraints`: `[-150/-30, -5, -8] .. [30/150, 5, 8]`; `Local Blending = 5`, `Damping = 6`, `Muscle Stiffness = 3` | Splits looseness below the shoulder: forearms and claws swing freely as heavy reactive pendulums (`~133.5 cm` stride-2 swing on Leshy) while shoulders stay composed. |
| **Spine** (`STOMACH`, `CHEST`) | `AngleConstraints`: `[-25, -20, -15] .. [25, 20, 15]`; `Local Blending = 100`, `Damping = 10` | Preserves deliberate boss posture and hunch without rubbery spine wobble. |

## Step 3: Author sparse AutoPosing keyframes (no `AutoUnlock` toasts, no elbow flips)

1. Set the initial 1-stride range (`timeline.set_range(0, 72)`), key the sparse gait beats (`keys.set(frames=[0, 9, 18, 27, 36, 45, 54, 63, 72])`), and switch intervals to clamped bezier (`keys.interpolation(start=0, end=72, kind="bezier_clamped")`).
2. Drive Cascadeur's native neural AutoPosing solver on the 8 unique beats (`0..63`) using `csc.domain.Strategy`:
   - **Lock before writing Position:** inside the `strat.commit` callback, call `csc.domain.store_entity_data(sess, eid, csc.domain.EntityDataType.Locked, True, f)` on every driven handle *before* storing `EntityDataType.Position` (unlocked controllers get overwritten by the solver).
   - **Always move `neck_MainPoint` with the body:** `neck_MainPoint` starts locked by default in AutoPosing; leaving it at rest coordinates tethers the head backward as the mob walks forward.
   - **Use a two-pass exact-shoulder AutoPosing solve with `rig_mod.exact_elbow` (`tools/cascadeur-leshy-walk.py`):**[^leshy-walk] Neural AutoPosing naturally tucks human elbows inward behind the spine on back-swing, flipping `*_forearm_LimbDir` across `X = 0` and whipping blocky shoulder pads `40°+` in ~6 frames (`6.4 deg/frame`). Conversely, approximating shoulder coordinates by hand on a fresh rest pose can miss the real hunched shoulder by `8–10 cm`, pushing the elbow outward or straightening the arm into a `180°` IK singularity. Run **Pass 1** with elbows unlocked to solve pelvis, spine, neck, head, feet, and hands; read the exact solved `left_arm_MainPoint` / `right_arm_MainPoint` at every beat; clamp hand reach inside `0.972 * (L1 + L2)` (with natural pendulum swing rise `pelvis_y - 98 + 9 * swing^2`); and run **Pass 2** locking `left_forearm_MainPoint` and `right_forearm_MainPoint` to `rig_mod.exact_elbow(p_sh, p_hand, L1, L2, side_sign, out_bias=0.12)`. On `leshy_feet`, this held axial shoulder twist velocity to `0.64–0.83 deg/frame` (`7.1°–7.3°` total span) and socket drift to `2.27–2.31 cm` across all 289 frames.
   - Keep `direction_controller_chest` yaw modest (`~10` vs `18`) on heavy broad-shouldered mobs.
   - Use symmetric hand-swing arcs (`pelvis_x * 0.5 ± (base + back_flare)`) so arms stay clear of bulky torsos.
   - **Articulated real feet — heel-to-toe roll beats & horizontal toe `AdditionalPoint` lock:** On models with real ankle joints (`left_foot_MainPoint` / `right_foot_MainPoint` instead of `_csc_*_foot_MainPoint`), always compute `toe_off` and `heel_off` from rest pose (`[0, -62.5, +50]` and `[0, -62.5, -50]` on `leshy_feet`) and **also lock `_csc_left_toe_AdditionalPoint` and `_csc_right_toe_AdditionalPoint` strictly horizontal** (`toe + rest_add_off`, `[±16.67, 0, 0]`) at every beat. Locking only ankle + toe leaves rotation around the sloped ankle-to-toe axis free, causing `~10°` lateral banking and `~12°` yaw during stance; locking the lateral `AdditionalPoint` fixes all 6 DoF (`< 1°` bank, `0.18 px` sole drift, `-0.27..0 px` sole height after physics). Settled heavy-walker gait beats (`STRIDE_CM = 220`, `z = 0.25 * stride`, `rx_vec(+deg)` lifts heel / tilts toes down, `s = +1` left / `-1` right, right foot 4 beats offset):

| Beat | Phase | Target formula (`tools/cascadeur-leshy-walk.py`) |
| :--- | :--- | :--- |
| `0` | Heel strike, toes up (`-13°`) | `heel = (x, 0, z - 50)`; `ankle = heel + rx(-13, -heel_off)`; `toe = ankle + rx(-13, toe_off)` |
| `1, 2, 3` | Flat slap & carrying (`0°`) | `ankle = (x, foot_rest_y, z)`; `toe = ankle + toe_off` |
| `4` | Heel peel push-off (`+22°`) | `toe = (x, 0, z + 50)`; `ankle = toe + rx(+22, -toe_off)` |
| `5` | Early swing (`+12°` toe drag) | `ankle = (x + 3s, foot_rest_y + 33.5, z + 74)`; `toe = ankle + rx(+12, toe_off)` |
| `6` | Passing (`0°` level) | `ankle = (x + 3.5s, foot_rest_y + 29.5, z + 145)`; `toe = ankle + toe_off` |
| `7` | Reaching, toes up (`-12°`) | `ankle = (x + 1.5s, foot_rest_y + 13.5, z + 202)`; `toe = ankle + rx(-12, toe_off)` |
| `8` | Cycle wrap | Beat `0` + `(0, 0, 220)` (synced in two passes via `rig_mod.close_loop_frame`) |

3. Close the cycle seam with `rig_mod.close_loop_frame(scene, 0, 72, (0.0, 0.0, STRIDE_CM))` — copies all solved points (including `*_LimbDir`) in two passes so loop delta is `< 0.1 deg`.

## Step 4: Tile multi-stride forward motion and run AutoPhysics + Secondary Motion

**Author walks moving forward across 4 strides (`0..288` frames)** rather than in-place so AutoPhysics sees real horizontal velocity, ground fulcrums, and steady-state middle strides (free of frame-0 startup transients and end-of-clip damping):

1. Extend the timeline (`timeline.set_range(0, 288)`), set sparse keys (`81, 90, ..., 288`), set `bezier_clamped` interpolation on `72..288`, and tile the solved stride with `rig_mod.tile_strides(scene, view_scene, 72, 9, 4, STRIDE_CM)`. On articulated-foot rigs, locking `_csc_*_toe_AdditionalPoint` horizontally on the input keys also gives AutoPhysics two level ground fulcrums across the toe width, holding planted soles flat through the physics solve (`0.18 px` drift, `-0.27..0 px` height on `leshy_feet`).
2. Save the pre-physics `.casc` checkpoint (`scene.save(overwrite=true)`).
3. Enable AutoPhysics (`physics.enable(enabled=true)`).
4. **CRITICAL — wait for the full solver before snapping:** AutoPhysics runs asynchronously for ~10–20 seconds after `physics.enable(true)`. Poll `status.log` (using a timer, never a shell sleep loop) and **do NOT call `physics.snap()` until `cascadeur_log.log` prints the full completion sequence**:
   ```text
   Trajectory smoothness solved
   Separation of motion solved
   Physics corrector solved
   Compensation motion solved
   Rotation smoothness solved
   Secondary motion solved
   Restore unbound solved
   Fix collisions solved
   Autophysics core finished
   ```
   Snapping early after `Trajectory smoothness solved` silently drops Secondary Motion and Physics Corrector changes (giving ~`0.16 cm` delta instead of `20–35 cm` of reactive arm/body physics).
5. Call `physics.snap()` and wait for `jobs.get(job_id=..., wait_s=30)` to finish, then save (`scene.save(overwrite=true)`).

## Step 5: Enable live camera tracking and verify both Quality Gates

1. Frame a clean `three_quarter` view (`camera.preset(view="three_quarter", distance=1050)`).
2. Select `body_MainPoint` and bind tracking explicitly for the active tab (toggling `ObjectWatchingTool.Track selection with camera` off/on if needed — `camera.track` can report `changed: false` across tabs without re-binding). **Verify live** by stepping frame `0` → frame `72` and confirming `camera.get().position[2]` shifts by `+STRIDE_CM` (`~220 cm`), then return to frame `0` and save.
3. Run **Gate 1** (`tools/cascadeur-rig-audit.py`) and **Gate 2** (3-angle visual contact sheets — see below), and verify `ui_inspect.dialogs` is empty.

## Step 6: Export `.glb` (Indie+) and convert a steady-state stride back to GeckoLib 4.9.4

**The whole path has worked, from Blockbench to the game** (2026-12-16, on the Leshy with feet): model, rig, AutoPosing, AutoPhysics, export, `mob-export.js`, and the author on the walk in his game: "Leshy walk works as expected".

**Verified with real Cascadeur 2026.3.2 exports (2026-12-16, Pro free trial):** both `art/blockbench/mobs/leshy_walk_testC_combined.glb` (`619,584 B`) and `art/blockbench/mobs/leshy_feet_walk.glb` (`644,396 B`) exported cleanly via `import_export.export(objects="all", frames="all")` and converted through `tools/gltf-to-geckolib.js` and `tools/mob-export.js --dry-run` on the first try. Observed real Cascadeur `.glb` structure:
- **Units & bind pose:** 1:1 cm scale preserved (`body` rest `[0, 262.5, 0]`, scale `[1, 1, 1]`), all joints (including `_csc_*` helpers) and `skins[0].inverseBindMatrices` kept intact.
- **Metadata stripped:** Cascadeur drops glTF `extras` on export, so `--bbmodel` is always required when converting a real export (already handled automatically by `tools/mob-export.js`).
- **Sampling:** exports every frame at exact `30.00 fps` (`289` frames, `0.0000..9.6000 s`).
- **Real dry-run gait comparison:** the footless `leshy_walk_testC_combined.glb` built cleanly but logged a `3.08 px` sole-slide warning and `-3.3..-1.54 px` sole dip (rigid shins rocking their bottom corners without ankles); the articulated `leshy_feet_walk.glb` passed with zero warnings at **`2.1978 blocks` stride (`0.9158 blocks/s`, `movement_speed 0.145644`), `0.18 px` planted sole drift, and `-0.27..0 px` sole height**.

**For a creature with a `<mob>.mob.json`, as the Leshy has, two steps put a walk in the game:** export the scene as glTF binary to the name the manifest gives (e.g., `art/blockbench/mobs/leshy_v2_walk.glb`), then run `node tools/mob-export.js <mob>` (or `--dry-run` to check without writing). It converts the clip, checks it, measures the walking speed from the planted foot and writes every file the game loads. The converter by itself:

Because Minecraft's `MoveControl` translates the entity in-world, slice a steady-state middle stride (e.g., stride 2, frames `72..144`) and strip uniform forward Z travel when converting to GeckoLib:[^convert][^gl]

```powershell
node tools/gltf-to-geckolib.js art/blockbench/mobs/<mob>_walk.cascadeur.glb `
  --bbmodel art/blockbench/mobs/<mob>.bbmodel `
  --name animation.<mob>.walk `
  --start-frame 72 --end-frame 144 --strip-root-z
```

- `--start-frame` / `--end-frame` (frames of the scene, at `--scene-fps`, 30 by default; `--fps` is only the rate of the result) slices out the clean middle stride, dropping Cascadeur's frame-0..2 startup transient and final-frame ramp.
- `--strip-root-z` subtracts uniform linear forward travel from the moving character subtree (`body`/`pelvis` and all Cascadeur descendants) before local re-projection, producing a zero-drift **in-place** Minecraft loop that preserves pelvis bob and keeps root-sibling legs glued to the hips.
- Takes the rest pose from the skin's bind matrices, not from the nodes' transforms (an export without them is refused), and stops if it is not where the model's bones are: a model changed since the scene was made, other units, or another facing. It also refuses a bone that rests rotated, and frames outside the clip.
- Stops with the names when the export lacks a node for any bone of the model, and when `--strip-root-z` finds no `body`, `pelvis` or `hips` (2026-12-16, B-213): a renamed bone would otherwise stand still in the game with nothing said.
- Re-projects world transforms into the untouched `.bbmodel` hierarchy, strips all `_csc_*` virtual helpers (`_csc_stomach`, `_csc_*_clavicle`, `_csc_*_foot`, `_csc_*_toe`, `_csc_*_heel`, `_csc_head_end`), converts to GeckoLib 4.9.4 `ZYX` Euler degrees (`RenderUtil.optionalRotateZYX`) with continuous angle unwrapping, and emits compact linear keyframes.
- **Ballistic all-fours sprint slicing (`leshy_v2_sprint.glb`):** On high-speed ballistic bounds (`7.0 blocks/s`, `24` frames/stride, 4 strides `0..96`), AutoPhysics continues settling across strides 1–2 (`frames 24..48` had `0.31 px` / `2.1°` loop-closure drift); **stride 3 (`frames 48..72`)** achieves steady-state closure with `faults: []` (`5.6035 blocks` in `0.800 s` = `7.004 blocks/s`, `movement_speed = 0.40280`). For splayed-claw palm-down strikes (`tools/cascadeur-leshy-sprint.py`), orient `left_hand`/`right_hand` via `palm_down_rot` (local palm `-X/+X -> -Y`, fingers `-Y -> +Z`, thumb `+Z -> medial`) and apply secondary claw splay/rake + `moss_loincloth` trail after `physics.snap()` using `csc.math.Quaternion(w, x, y, z)` (`apply_claw_and_loincloth_secondary`).[^leshy-sprint]
- **Previewing multi-state GeckoLib transitions (`tools/cascadeur-leshy-reel.py`):** To visually verify transitions before exporting into Minecraft (e.g., `walk -> jog -> sprint -> jog -> walk` in `art/blockbench/mobs/leshy_v2_locomotion_reel.casc`), open a bare-skeleton tab (`enter_rig_mode=false`), key every frame `0..N`, and run `build_transition_reel` — it reads the exact exported `.glb` slices and blends each change over 12 frames (`0.40 s`) with continuous root-Z velocity.[^leshy-reel] **It is a preview, not what the game does:** the reel blends from the held pose into the next clip as that clip runs on, where GeckoLib 4.9.4 blends each Euler axis from the held pose to the next clip's *first frame*, and only then starts it (`AnimationController.process`). The reel also changes only at the left foot's landing. In the game the changes are worked out by `tools/mob-paces.js` ([the Leshy](/world/creatures/leshy-design.md), "How it changes pace"). The script reports the largest step between two frames; it does not check for Euler wraps.
- Import the resulting `.animation.json` into Blockbench via **Animate > Animation > Import Animations** (see [Blockbench](/playbooks/blockbench.md)).
- Verify bridge math anytime with `node tools/test-cascadeur-bridge.js` (`9/9` tests).

# Moves played once: a jump, a blow (B-224)

The walk, jog and sprint are loops; a jump is not. The Leshy's was made this way (2026-12-17), and passed both gates:

1. **From the command line, without MCP tools:** `node tools/cascadeur.js <tool> '<json>'` starts the bridge's own proxy for one call, and `py <script.py> '<args>'` runs a script inside Cascadeur. Check `scene.info` for `"export": true` and list the tabs first.
2. **One scene is one continuous piece of movement,** with real travel and real arcs at the scene's gravity (980 cm/s², 1.089 cm a frame each frame), so AutoPhysics sees true momentum. The clips are cut out of it afterwards. Its poses are a table, `tools/cascadeur-leshy-moves.py`: hips, lean, chest, gaze, and for each foot and hand whether it stands flat, on its heel, over its toe, or is in the air.
3. **Ends that meet a loop are that loop's own beats.** The jump starts from a sprint stride and lands into one, with the sprint's own targets.
4. **What varies in the game is cut where the pose is nearly still.** The time in the air depends on the target and a clip's speed cannot change, so the jump ends in a held flight pose and a landing clip starts a fixed time before the ground.
5. **The creature's own way** is written beside the scene (`<scene>.path.json`, one place a frame, with the clips' frames). `mob-export.js` takes it out of the clip and gives it to the server by the tick (`moves` in `gait/<mob>.json`). In `<mob>.mob.json`: `"move": "jump"` and `{ "gltf", "path", "clip" }`. It refuses a sole or palm that slides 1.5 px, and any box 2 px under the floor while the creature stands on it.
6. **Gate 1** is `tools/cascadeur-leshy-audit.py`, one clip's frames at a time. Limits used: 30 degrees a frame, wrist 110, neck and head 60, shoulder 10 cm, an upper arm's turn about itself 22 degrees a frame, 4 cm of slide, 10 cm from where a key plants a foot. `ok: True` for all four clips.
7. **Gate 2:** `node tools/cascadeur-sheet.js` renders a sheet with the camera going along; the bridge's own sheet frames the whole travel, and the creature is a few pixels high.
8. **Close a scene's tabs once it is exported.** Cascadeur crashed while a script built a ninth rig with four heavy tabs open (2026-12-17, cause not proven). A save over a file another tab has open leaves the old file there.

## A move made over a running loop: the gore

Within five blocks at a sprint there is no time to join a clip, so the Leshy gores without breaking its stride (B-224, 2026-12-17):

1. **The scene** is the sprint run on and on, with the move laid over the body's points alone. It is made eight times in one scene, each begun an eighth of a stride later (every 25 beats of 3 frames), so one rig and one solve give a clip for every moment of the stride. 649 frames pose in 11 s and solve in 30 to 63.
2. **Only the body is taken from it.** Solved afresh, the limbs came out worse than the approved sprint: 47 to 51 degrees a frame in a forearm or hand against its 24, and a foot that flicks at 34 in every third plain stride. So `tools/mob-overlay.js` takes how the spine, neck and skull turn, as the difference from a plain stride of the same scene, and lays it over the sprint's own clip. Hips and legs are the sprint's to the digit; each arm is bent anew so that its hand stays in place.
3. **What the hands do decides who throws.** While a hand stands, a chest thrown high pulls the shoulder 17 cm out of its socket; the tool lets the trunk give way until the hand stays within half a pixel, and the neck does the work.
4. **Both gates look at the finished clips,** not the scene: `node tools/cascadeur-show.js <mob> <clips> --speed <blocks a tick> --loop <clip>` puts them on the bare model in a tab of their own, with a stride of the loop before and after.
5. **A script that solves must stop when the solve is refused.** One went on when the author's game opened, and exported the unsolved scene.

# Failure modes & why each calibration exists

1. **Free mid-chest virtual clavicles collapsing shoulders (`84.2 cm` drift) vs missing clavicles breaking AutoPosing:**
   - Placing virtual clavicles at `45%` of shoulder width turned them into unconstrained 45 cm levers that collapsed into the spine (`right_arm` at `X = -3.9 cm` in chest space, `179.2 deg` arm corkscrew).
   - Omitting clavicles or `stomach` avoids collapse, but causes `AutoPosingTool.add()` to fail (`no object with name: 'stomach'` / `'clavicle_add_l'`).
   - **Fix:** Inline `_csc_stomach` + **`88%`-width stub clavicles** + stiff `CLAVICLE` limits (`±6°`, `Local Blending = 95`, `Damping = 45`) enables full 43-entity AutoPosing with `< 2.5 cm` shoulder drift.
2. **T-pose elbow hinge default twisting arms-down Minecraft models (`80 deg` upper-arm twist):**
   - Cascadeur's stock `Biped` uses `RigDirection.UP` for `FOREARM_L/R` (built for T-pose arms). On arms-down Minecraft mobs, that tilts rest `*_forearm_LimbDir` `63 deg` outward, pushing upper-arm axial twist to `75–84 deg` during walks.
   - **Fix:** Override `FOREARM_L/R` with `RigDirection.LEFT/RIGHT` + `BipedSettings(hinge_arm_direction=3)` (`tools/cascadeur-minecraft-rig.py`).
3. **AutoPosing elbow-pole zero-crossing causing "bottle-cap" shoulder snaps (`6.43 deg/frame`):**
   - During a walk's back-swing, human-trained AutoPosing tucks the elbow inward behind the spine (`right_forearm_LimbDir` X crosses zero from `-20.9` outward to `+15.0` inward), then whips it back outward on forward swing (`40°+` axial spin in ~6 frames). Because `Biped.twist_controller` couples `ARM` twist directly to `FOREARM`, blocky shoulder pauldrons visibly snap back and forth.
   - **Why rig clamps alone can't eliminate it (A/B/C test finding):** `AngleConstraints` uses **Z (axis 2)** for axial twist — not Y — and operates inside Secondary Motion (`50%` blend over input keyframes), so even tightening Z to `±5°` with `Local Blending = 0` only trims the flip from `44.3°` → `34.2°` (`5.88 deg/frame`). Attaching a hard `RotationLimitsConstraint` directly from `arm_Triangle` to `upper_body_Triangle` fights the intervening clavicle and causes `17 cm` socket dislocation and `85°` wrist snaps (`10` audit violations).
   - **Fix ("Test C"):** Stop the zero-crossing at its source with `rig_mod.exact_elbow` on the 8 sparse AutoPosing beats (`1.01 deg/frame`, `9.6°` span across frames `18–54`), backed by `AngleConstraints` Z = `±6°` and split Secondary Motion (`forearm_AdditionalPoint` damped, `forearm_MainPoint` + `hand` loose).
4. **Locked-by-default `neck_MainPoint` tethering the skull backward:**
   - In AutoPosing, `neck_MainPoint` starts locked at its rest coordinates. Moving pelvis/feet/hands forward without moving `neck_MainPoint` bends the spine backward (`23` violations). Always drive `neck_MainPoint` alongside `body_MainPoint` and `head_MainPoint`.
5. **Stranded companion points (`*_DirectionPoint`, `*_AdditionalPoint`) and stale frame history (manual/procedural edits):**
   - When editing points directly outside AutoPosing, moving `*_MainPoint` without transforming `*_DirectionPoint`, `*_AdditionalPoint`, and `*_LimbDir` rigidly (`P_world + R_world * rest_offset`) snaps wrists `90–179 deg` and causes `162 deg` Exorcist neck twists. Always reset frames to neutral rest pose before rewriting and transform every point in a bone's cluster together.
6. **Incomplete loop closure on `*_LimbDir` poles:**
   - Matching target coordinates on frame 0 and frame `N` still leaves a `14–17 deg` arm seam unless all solved points (including `*_LimbDir`) are synced in two passes (`rig_mod.close_loop_frame`).
7. **Premature `physics.snap()` before `Autophysics core finished`:**
   - Snapping right after `physics.enable(true)` bakes only trajectory smoothing and drops Secondary Motion entirely. Always wait for `Secondary motion solved` → `Autophysics core finished` in `cascadeur_log.log`.
8. **Unconstrained ankle-to-toe roll banking real feet sideways during stance (`-1.13 px` sole dip, `2.20 px` slide):**
   - On rigs with real ankles (`left_foot` at `Y = 62.5 cm`, `_csc_left_toe` at `[0, 0, +50]`), locking only `*_foot_MainPoint` and `_csc_*_toe_MainPoint` defines a sloped 3D line (`-51.3°`), leaving rotation around that line free. As pelvis X sways over the stance leg, AutoPosing rotates the foot `~16°` around the ankle-to-toe axis — simultaneously banking the outer sole edge `-10.2°` into the floor (`-1.13 px`), sliding it laterally (`2.20 px`), and yawing it `+12.5°` (inflating measured stride to `2.35 blocks`).
   - **Fix:** Lock `_csc_left_toe_AdditionalPoint` and `_csc_right_toe_AdditionalPoint` strictly horizontal (`toe + rest_add_off`, `[±16.67, 0, 0]`) at every beat. That fixes all 6 DoF of the foot (`< 1°` bank, `0.18 px` sole drift, `-0.27..0 px` sole height, `2.1978 blocks` stride).
9. **Straight-arm IK singularity & approximate-shoulder mismatch on fresh rest poses (`8.7 cm` drift, `9.8°/frame` twist snap):**
   - Hand targets placed below rest height (`pelvis_y - 104`) on a less-hunched torso, or `exact_elbow` computed from an approximate shoulder position that differs by `8–10 cm` from AutoPosing's actual solved shoulder, pull the arm to `100%` extension (`L1 + L2`) or push the elbow laterally outward — yanking the clavicle down (`> 8 cm` drift) and flipping `*_forearm_LimbDir` (`8.7–9.8 deg/frame` on the Leshy).
   - **Fix:** Use a 2-pass AutoPosing solve (`tools/cascadeur-leshy-walk.py`): solve spine/shoulders freely in Pass 1, read exact solved `left_arm_MainPoint`/`right_arm_MainPoint`, clamp hand targets to `<= 0.972 * (L1 + L2)` (or `0.96` in quadruped bounds) with pendulum swing lift (`pelvis_y - 98 + 9 * swing^2`), and feed exact shoulders into `rig_mod.exact_elbow` in Pass 2 (`0.64–0.83 deg/frame` twist, `2.27–2.31 cm` drift).
10. **`csc.math.Quaternion` constructor order is `(w, x, y, z)`, not `(x, y, z, w)` (180-degree secondary-bone flip):**
   - Passing `(0, 0, sin(a/2), cos(a/2))` to `csc.math.Quaternion` writes `w = 0, z ≈ 1`, rotating secondary leaf bones (such as `*_claw_front`, `*_claw_back`, `*_thumb`, `moss_loincloth`) 180 degrees backward. Because Gate 1 audits primary rig joints, this bug passes Gate 1 silently and is only caught by Gate 2 close-up renders.
   - **Fix:** Always construct `csc.math.Quaternion(w, x, y, z)` (or `csc.math.Rotation.from_angle_axis` / `from_rotation_matrix`) and verify rotated world axes directly after applying secondary-bone edits (`_rot_from_x_then_z` in `tools/cascadeur-leshy-sprint.py`).
11. **Real `*_toe` ball-of-foot bezier chord dip (`-4.85 cm` at `38°` push-off):**
   - Pivoting a real ankle `+36°..+38°` over a real `*_toe` joint anchored at `Y = 0` under `bezier_clamped` pulls the mid-interval chord between flat stance and push-off underground (`-4.85 cm` on `leshy_v2_jog`), while leaving `*_toe_DirectionPoint` tilted lifts the toe edge.
   - **Fix:** Keep real-toe push-off angles at `+24°..+26°` with `+1.8..+2.5 cm` Y chord compensation on the push-off keyframe and keep `*_toe_DirectionPoint` flat (`toe + rest_dir_off`) while grounded (`floorPx: [-0.41, 0.19] px` on jog, on the sprint the planted hind soles reach `-0.49 px`, `tools/mob-export.js`).
12. **Horizontal-arm gimbal projection in `arm_twist` audit & ballistic stride-2 settling:**
   - When quadruped arms pitch `~90°` forward-horizontal during a sprint catch, `cascadeur-rig-audit.py`'s chest-space Euler yaw projection (`atan2(c2x, c2z)`) hits gimbal amplification (`~20–25°/f`) even when actual 3D angular velocity is `~18°/f` and `elbow_crossed_zero` is `False`. Always cross-check `max_step_deg` + `elbow_crossed_zero` + Gate 2 close-ups on quadruped clips. Similarly, on ballistic sprints (`7 blocks/s`), slice **stride 3 (`48..72`)** rather than stride 2 (`24..48`) so AutoPhysics startup transients have fully settled (`0` loop faults).

13. **AutoPhysics knows no ground but the floor (a landing on a ledge flew on):**
   - A landing posed 300 cm up has no fulcrum: the body sailed past it and dropped in from far above, and Gate 1 said `ok`, since it moved smoothly.
   - **Fix:** put each landing on the floor in a scene of its own, from just before the top of the arc, and hold the solved scene to where its keys plant the feet (`planted_off` in the audit).
14. **A hand that swings from overhead to behind flips in one frame (105 degrees):**
   - Two keys whose claws point more than half a turn apart leave the solver either way round.
   - **Fix:** a key between them, with the arms in front; and an elbow rule that changes by degrees. One that switched at a threshold turned the upper arm 31 degrees about itself in a frame.
15. **A knee snaps open at lift-off (33 to 47 degrees a frame):**
   - The hips rose most of the way in the drive's last three frames; and an ankle that eases out of its standing place is left behind by a body leaving at 25 cm a frame.
   - **Fix:** more of the rise earlier in the drive, and a key for the ankles two frames after they leave. The solver's result differs by a degree or two from run to run, so leave a margin.
16. **Claw tips under the floor that neither gate sees (3.9 px):**
   - Gate 1 looks at soles and palms. The claws are boxes that rest turned, at the end of three bones.
   - **Fix:** `mob-export.js` checks every corner of every box of a move.

# How to detect defects early (mandatory verification gates)

Never rely on a single zoomed-out 3/4 or side contact sheet. Run **both** gates before presenting or exporting any animation:

### What the later moves added (B-224, 2026-12-17)

- **The plain stride must be clear of every move**, the frames after one too: the gore's first export took frames 48 to 71, which still carried the first gore's tail, and every clip was off by up to 8 degrees (a reviewer found it). `tools/mob-export.js` now refuses a plain stride that runs into a clip.
- **Where the trunk gives way for standing hands, cap it** (`"most": 0.8`): the uncapped share made an arm turn 31 degrees a frame.
- **A loop over a loop, the carry:** seven strides of the approved walk, from the fourth on with one hand held up (`carry` in `tools/cascadeur-leshy-moves.py`, rig profile `walk`). Every other point is locked where the walk has it, or the solver lets the free arm and the feet wander. `layLoop` takes one stride, mixes its last 12 frames into the stride before so that it meets itself, and the exporter cuts the eight copies from it, so each has the walk copy's legs to 0.12 degrees. An arm that is `taken` keeps its turn in the world, not on the trunk: on the walk's own forward lean it hung 0.9 blocks lower.
- **Several clips from one scene:** grab, hold, throw and miss are one scene (`grab`), solved once, so the clips meet in the same held pose.
- **A climb cannot be solved:** AutoPhysics knows no ground but the floor. `climb_2` and `climb_3` are posed key by key and exported as posed; `prototypes/leshy-moves/climb-gate.js` holds them to what a solve would. Two things made them pass: the ankle must never pass close by the hip (there the direction from hip to ankle swings a leg 60 to 120 degrees in a frame), so the hips go back and up while a leg comes onto the ledge; and the knee is told where to point (`left_shin_MainPoint`), ahead for a leg that hangs, up for one that reaches forward.
- **One scene's tabs at a time, without exception:** Cascadeur crashed a second time, posing a scene with two finished ones still open (2026-12-17, cause again not proven; nothing was lost, the scenes were saved).

## Gate 1: Automated per-frame Rig Health Audit (`tools/cascadeur-rig-audit.py`)

Run inside Cascadeur via `run_python` — scans **every single frame `[first_frame, last_frame]`** (catching mid-interval snaps and elbow-pole flips invisible on keyframes alone):[^audit]

```python
AUDIT_LOOP = True
AUDIT_REST_SHOULDERS = {"left_arm": [81.25, 68.75, 0.0], "right_arm": [-81.25, 68.75, 0.0]}
exec(open(r"C:\Users\Ace\AppData\Roaming\PrismLauncher\instances\Faetouched\tools\cascadeur-rig-audit.py", encoding="utf-8").read())
```

The result's `skipped` lists every check that could not run because the rig names a joint differently, and `ok` is then False (verified live in Cascadeur 2026-12-16 on `leshy_feet_walk.casc`: `ok: True`, `0` violations, `skipped: []`).

**A jog or a sprint does not pass the defaults, which were set on the walk** (a reviewer's measurement of the exports, 2026-12-16, not the audit itself): the Leshy's jog has 6 joints over 14 degrees a frame (its toes 21.6), its sprint 14 (a forearm 24.0) and wrists at 97 to 100 degrees, as a palm on the ground needs. For such a gait set `AUDIT_MAX_STEP_DEG`, `AUDIT_MAX_WRIST_DEG`, `AUDIT_MAX_SHOULDER_DRIFT` and `AUDIT_MAX_NECK_HEAD_DEG` before the `exec`, as `AUDIT_LOOP` is, and write down the values used and the `ok` they gave. The values used for the Leshy's two are not recorded; its report gives the figures without an `ok`. 26 degrees a frame and 105 at the wrist would clear those measured.

Pass thresholds (defaults in `tools/cascadeur-rig-audit.py`):

| Check | Failure threshold | What it catches |
| :--- | :--- | :--- |
| `max_step_deg` (any joint) | `> 14.0 deg/frame` | Single-frame snaps, 180-degree wrist/neck flips, solver pops |
| `shoulder_drift` (`left_arm`/`right_arm` in chest space) | `> 8.0 cm` | Shoulders ripping out of chest sockets or collapsing inward |
| `arm_twist.max_yaw_step_deg` (`left_arm`/`right_arm` in chest space) | `> 4.5 deg/frame` | Blocky "bottle-cap" axial shoulder twist snaps (`AUDIT_MAX_ARM_TWIST_STEP`) |
| `arm_twist.elbow_crossed_zero` (`*_forearm_LimbDir` X in chest space) | `True` (`< -2.0` and `> +2.0`) | AutoPosing tucking an elbow inward across center (`AUDIT_CHECK_ELBOW_FLIP = False` to opt out for arm-crossing clips) |
| `max_local_deg` (`*hand*`) | `> 40.0 deg` | Snapped/over-bent wrists or twisted palms |
| `max_local_deg` (`neck`, `head`) | `> 45.0 deg` | Exorcist neck spins or counter-twisted skulls |
| `loop_delta_deg` (`first` vs `last`, looping clips) | `> 1.5 deg` | Visible hitch or `LimbDir` jump at loop wrap |
| `min_foot_y` (`*foot*`/`*toe*`/`*heel*`) | `< -3.0 cm` | Feet sinking through the ground plane |

## Gate 2: Mandatory visual contact sheets (3 views + foot close-up)

Render clean shaded contact sheets (`render.contact_sheet`, `cell_width >= 360`, with camera tracking momentarily off if needed so the subject stays centered) from **all three body views**, plus a **close-up foot sheet** on articulated-foot rigs:
1. **`front`** — exposes shoulder pauldron twist, chest clipping, arm flare, wrist orientation, level footing, and skull centering immediately (including a dense pass over a swing transition, e.g., steady-state frames `90, 95, 99, 103, 108, 113, 117, 126`).
2. **`three_quarter`** — checks boss silhouette, contrapposto, shoulder-pad corners, and claw readability.
3. **`right` (or `left`) side profile** — checks forward hunch, elbow bend, knee bend direction, pendulum arm swing, and ground clearance.
4. **Close-up side view of the feet** (for models with real foot bones) — aim the viewport camera directly at the planted stride's feet (`camera.set` + `camera_preset="current"`, e.g., frames `60..120`) to verify heel strike, flat slap, planted carry, heel peel push-off, and whether shin trim boxes overlap the ankle seam.

# How to fix broken rigs and animations

## If shoulders collapse or AutoPosing fails to attach (rig-level defect)
1. Re-export the model with default `--autopose-rig` (`tools/bbmodel-to-cascadeur-gltf.js`) so inline `_csc_stomach` and `88%` stub clavicles are present in both the `.glb` and `.qrigcasc`.
2. Open a fresh tab (`scene.new`), close the old tab cleanly (`scene.close`), re-import the `.glb`, rebuild via `tools/cascadeur-minecraft-rig.py` (`build_minecraft_biped_rig`), verify rest `*_forearm_LimbDir` points straight `-Z` (`X ≈ 0`), and overwrite `<mob>.casc`.

## If shoulders snap/twist on back-swing (elbow-pole flip)
1. Confirm `tools/cascadeur-rig-audit.py` flags `elbow_crossed_zero` or `max_yaw_step_deg > 4.5`.
2. Re-author the sparse AutoPosing keyframes from the clean `<mob>.casc` using `rig_mod.exact_elbow(..., out_bias=0.12)` for `left_forearm_MainPoint`/`right_forearm_MainPoint`, re-tile, wait for `Autophysics core finished`, re-snap, and re-audit (`0` violations).

## If wrists flip or heads twist during manual / procedural edits
- **Via Python/MCP:** Re-open `<mob>.casc`, transform every point in a bone's cluster rigidly (`P_world + R_world * rest_offset`), close the loop with `rig_mod.close_loop_frame`, set `CLAMPED_BEZIER` on all intervals, and re-run `tools/cascadeur-rig-audit.py`.
- **Manually in Cascadeur's UI:**
  1. Jump to the broken keyframe with **`Shift + A`** / **`Shift + D`**.
  2. Switch to **Box Controller** mode to rotate a twisted wrist (`*_hand_Box`), elbow (`*_forearm_Box`), or head (`head_Box`) with **`E`** — rotating a Box moves all companion direction/additional points together so they cannot split apart.
  3. Switch back to **Point Controller** mode to adjust reach (`W`), keeping each limb's `MainPoint` and `LimbDir` aligned on the natural bend side.
  4. When editing frame `0` of a loop, copy the pose to the final frame so the cycle wraps cleanly.

# Quick Cascadeur UI controls

| Action | Default shortcut / mouse |
| :--- | :--- |
| Play / Pause timeline | `X` |
| Previous / Next frame | `A` / `D` |
| Previous / Next keyframe | `Shift + A` / `Shift + D` |
| Jump to first frame | `Z` |
| Add / Remove keyframe | `F` |
| Select / Move / Rotate tool | `Q` / `W` / `E` |
| Orbit / Pan / Zoom camera | `Alt + LMB` / `Alt + MMB` / Scroll (or `Alt + RMB`) |
| Focus camera on selection | `T` |

# Open questions

- The landing foot still moves about 1.6 px back and 1.2 px sideways just before it plants, its heel almost on the ground (B-213's walk). `mob-export.js` measures only the carrying foot, so it reports nothing. The author saw no fault in it.
