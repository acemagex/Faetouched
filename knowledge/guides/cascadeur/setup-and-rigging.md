---
title: Cascadeur Setup, Bridge & Test C Rigging
summary: Installing Cascadeur 2026.3.2 with CLI/MCP control, exporting AutoPosing-ready .glb rigs from .bbmodel, and building calibrated walk/jog/sprint biped rigs.
kind: guide
status: active
updated: 2026-12-30
covers:
  - tools/bbmodel-to-cascadeur-gltf.js
  - tools/cascadeur-minecraft-rig.py
  - tools/cascadeur.js
  - tools/test-cascadeur-client.js
relates_to:
  - knowledge/guides/cascadeur/posing-physics-and-export.md
  - knowledge/guides/cascadeur/audits-and-failure-modes.md
---

# Cascadeur Setup, Bridge & Test C Rigging

## Installation, Licensing & Control

- **Cascadeur 2026.3.2** (per-user install at `%LOCALAPPDATA%\Cascadeur\cascadeur.exe`). Start its built-in script server via **Scripts > MCP > Start script server** (`http://127.0.0.1:8765`, endpoints `/health`, `/run`, `/mcp`), or enable auto-start via **Settings > Startup > Launch MCP server** (or `CASCADEUR_MCP_AUTOSTART=1`).
- **Command-line control (works from any agent or shell):** `node tools/cascadeur.js <tool> '<json>'` invokes the bridge for one call, and `node tools/cascadeur.js py <script.py> '<json-args>'` runs a Python script inside Cascadeur (`node tools/test-cascadeur-client.js`). Always check `scene.info` for `"export": true` and list open tabs first.
- **Whose Cascadeur answers?** The one on port 8765 may be the author's own, with their scene open. Start your own with another port (`CASCADEUR_MCP_PORT`, read by its script server), and compare `pid` in `/health` with the process you started before the first command. Two side by side are untried.
- **MCP proxy (optional, for MCP-enabled clients):** `Karylcode/cascadeur-mcp-plus` v0.6.0 runs via Python 3.12 (`%LOCALAPPDATA%\Programs\cascadeur-mcp-plus\proxy.py`), registered as `cascadeur-plus`.
- **License boundary:** Cascadeur Free includes rigging, AutoPosing, AutoPhysics, Secondary Motion, and `.casc` saving, but locks `.glb`/`.fbx`/`.dae`/`.usd` export (`scene.info` reports `"export": false`). **Cascadeur Indie** (or higher) is required to export animations — never bypass export locks via Python scripting.

### Cascadeur 2026.3.2 Quirks & GUI Thread Rules

- **Health schema:** 2026.3.2 `GET /health` returns `server_version`, `scenes`, and `exe`; the local `proxy.py` and `doctor.py` are patched to accept both schemas.
- **Never call `rigging.quick_rig`:** Fails in 2026.3.2 (`missing csc.tools.RiggingWindow.generate_rig_elements`). Always build rigs with `tools/cascadeur-minecraft-rig.py` (uses native `prototypes.rigs.qrt.biped.Biped` + `rig_mode.off.run`).
- **Never call `pose.set(autoposing=true)`:** Triggers legacy QML `AutoPosingTool.AutoUnlock` error toasts. Drive AutoPosing via `csc.domain.Strategy` + `store_entity_data`.
- **Never call `rig_mode.on.run_after_import` / `rig_mode.on.run` directly:** Opens a blocking modal `'Rig mode helper'` dialog. Use the bridge's silent rig-mode entry (`show_helper_dialog=False`).
- **The bridge carries hand-made patches on this computer:** the silent rig-mode entry (`enter_rig_mode` in `scene_tools.py`) and the health schema above are changes to the installed `%LOCALAPPDATA%\Programs\cascadeur-mcp-plus`, not part of its release. Reinstalling or updating it loses them, and the blocking dialog comes back: look for `run_after_import_silent` in `scene_tools.py` afterwards. The program's own files hold a way into the rig that opens no dialog, so the patch may not be needed (read, not run: [find 11](../../../reference/research/2026-12-30-cascadeur-updates.md#11-the-programs-own-script-door)).
- **Single-threaded GUI & tab limit:** Calls execute serially on Cascadeur's GUI thread (60 s timeout). Keep parallel batches small (or group steps inside one Python call), never close a scene inside `run_python` (use `scene.close`), never close the last open tab, and **keep only one heavy scene's tabs open at a time** (Cascadeur has crashed when building new rigs with several heavy scenes open; cause unknown).
- **Saving over a file that another tab has open leaves the old file there,** with no error. Close the other tab first, and check the file's time after saving.
- **Read `traps.md` before writing a new script for Cascadeur.** The official 2026.3.2 agent docs live at `%LOCALAPPDATA%\Cascadeur\resources\scripts\python\scripts\mcp\script_server\docs\` (`operations.md`, `traps.md`).

## Step 1: Export an AutoPosing-Ready Rig from `.bbmodel`

```bash
node tools/bbmodel-to-cascadeur-gltf.js art/blockbench/mobs/<mob>.bbmodel art/blockbench/mobs/<mob>.cascadeur.glb
```

Default `--rig-mode cascadeur` (`--autopose-rig` on; pass `--no-autopose-rig` only for minimal rigs without AutoPosing):

- Rotates 180° around Y (`-Z` Blockbench front → `+Z` Cascadeur front, determinant `+1`, no winding inversion).
- Scales by `6.25` cm/px (`100 / 16`: 1 Minecraft block = 100 cm, matching Cascadeur's `980 cm/s²` gravity).
- Reparents root-sibling legs under `body`/`pelvis` for QRT while preserving the original `.bbmodel` hierarchy in glTF `extras.faetouched`.
- **Virtual helpers when absent:** Inserts inline `_csc_stomach` and `88%`-width stub clavicles (`--clavicle-ratio 0.88`), plus missing foot/toe/head-tip helpers (`_csc_*_foot`, `_csc_*_toe`, `_csc_head_end`), and writes `<mob>.cascadeur.qrigcasc`. All `_csc_*` helpers strip cleanly during GeckoLib conversion.
- **Full real locomotion skeletons:** Models with real `stomach`, `left_clavicle`/`right_clavicle`, `left_foot`/`right_foot`, and `left_toe`/`right_toe` (such as the 33-bone `leshy_v2.bbmodel`) map all 18 core biped joints onto real `.bbmodel` bones, leaving only 3 passive helpers (`_csc_head_end`, `_csc_left_heel`, `_csc_right_heel`). Passive heel markers ride on the foot bone at `[±x, 0, -50]` for floor-penetration audits.

## Step 2: Build the Calibrated `MinecraftBiped` Rig ("Test C")

Open a fresh tab (`scene.new`), import `<mob>.cascadeur.glb` with `enter_rig_mode=true`, and run `tools/cascadeur-minecraft-rig.py` inside Cascadeur:

```python
import sys, importlib
sys.path.insert(0, r"<repo>\tools")
rig_mod = importlib.import_module("cascadeur-minecraft-rig")
importlib.reload(rig_mod)

result = rig_mod.build_minecraft_biped_rig(
    scene, view_scene, app,
    qrig_path=r"<repo>\art\blockbench\mobs\<mob>.cascadeur.qrigcasc",
    texture_path="<repo>/minecraft/kubejs/assets/faetouched/textures/entity/<mob>.png",
    arms_down=True,  # False only if the .bbmodel rests in a T-pose
    profile="walk",  # "walk" (Test C), "jog", or "quadruped_sprint"
)
```

Save the neutral rest pose as `art/blockbench/mobs/<mob>.casc` and branch clips **of that same profile** from it. Because physics profiles are baked at rig creation time, build a fresh rig whenever switching profiles (`walk`, `jog`, `quadruped_sprint`).

> **Leshy rig files:** Use `art/blockbench/mobs/leshy_v2.casc` (33-bone `walk` profile, 43 AutoPosing points) for walk variants; jog and sprint build fresh rigs with `profile="jog"` and `profile="quadruped_sprint"`. Do not branch from the legacy `leshy.casc` (lacks stomach/clavicles) or older `leshy_feet.casc` (28-bone).

### Multi-Gait Rig Profiles (`RIG_PROFILES`)

In Cascadeur's local `RigidBody` / `AngleConstraints` convention for arms-down biped limbs: **Axis 0 (`X`) = flexion/extension (forward/back swing)**, **Axis 1 (`Y`) = abduction/adduction (sideways)**, **Axis 2 (`Z`) = longitudinal axial twist**. (`LB` = Local Blending, `D` = Damping.)

| Profile | Clavicles / Spine | Arms (`X / Y / Z`) | Forearms (`X / Y / Z`) & Hands | Use Case |
|---|---|---|---|---|
| **`walk`** (Test C) | Clav `±6°` (`LB=95, D=45`); Spine `±25/20/15°` (`LB=100, D=10`) | `±110 / ±40 / ±6°` (`LB=20, D=25`); `forearm_Add` `LB=20, D=25` | Forearm `-150..30 / ±5 / ±8°` (`LB=5, D=6`); Hands `LB=5, D=6` | Heavy slow stalks (`~0.9 b/s`) with square shoulders and heavy pendulum forearms |
| **`jog`** | Clav `±10/10/8°` (`LB=90, D=40`); Spine `±30/22/18°` (`LB=95, D=12`) | `±120 / ±40 / ±10°` (`LB=45, D=22`); `forearm_Add` `LB=40, D=25` | Forearm `-150..30 / ±8 / ±12°` (`LB=30, D=16`); Hands `LB=35, D=16` | Hunched predatory runs (`~3.15 b/s`) without rubbery arm whip |
| **`quadruped_sprint`** | Clav `±22/18/15°` (`LB=85, D=35`); Spine `±40/25/20°` (`LB=90`) | `±150 / ±50 / ±40°` (`LB=80, D=25`, `Muscle=70`); `forearm_Add` `LB=80` | Forearm `-150..30 / ±20 / ±75°` (`LB=80, D=25`); Hands `LB=90, D=30` | All-fours bounding charges (`~7.0 b/s`) where planted palms act as load-bearing fulcrums |

All three profiles override Biped's T-pose `RigDirection.UP` elbow normal with `RigDirection.LEFT` / `RIGHT` and `BipedSettings(hinge_arm_direction=3, hinge_leg_direction=3)` so arms-down rest `LimbDir` points straight `-Z` instead of twisting 63° outward.

## Sources

- Archived v1 snapshot: [cascadeur.md](../../archive/v1-snapshots/playbooks/cascadeur.md).
