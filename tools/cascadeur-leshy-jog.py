"""
cascadeur-leshy-jog.py

Authors the IK-ready hunched predatory jog (~3.2 blocks/s) for the 33-bone
Leshy boss (`leshy_v2.bbmodel`) inside Cascadeur 2026.3+.

Design goals:
  - Bridges the slow lumbering walk (0.92 blocks/s) and the 7 blocks/s all-fours
    bounding sprint as a loopable, phase-aligned transition gait (frame 0 = left
    heel strike, matching walk phase 0 for clean 8-tick GeckoLib crossfades).
  - 340 cm (3.40 blocks) stride in 32 frames (1.0667 s @ 30 fps) => ~3.19 blocks/s.
  - Deep crouched forward hunch (~21 cm lower pelvis, +52 cm neck lean) with
    head locked forward on target and athletic bent pumping arms keeping wrists
    high (~175-190 cm) so the 100 cm claws stay >= 0.75 blocks off the ground
    (giving Tendon leg IK ample crouch headroom on slopes and stairs).
  - Real ball-of-foot articulation via `left_toe` / `right_toe` (toes stay flat
    at Y=0 while the ankle peels up +38 deg on push-off) and horizontal
    `*_toe_AdditionalPoint` locks for zero sideways banking and < 0.5 px slide.
  - 2-pass exact-shoulder AutoPosing solve with `rig_mod.exact_elbow` so shoulders
    stay square and twist-free.

Usage inside Cascadeur via MCP `run_python`:

    import sys, importlib
    sys.path.insert(0, r"C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\instances\\Faetouched\\tools")
    jog_mod = importlib.import_module("cascadeur-leshy-jog")
    importlib.reload(jog_mod)

    # 1. On a fresh `profile="jog"` leshy_v2 rig, set range 0..32 and keys [0,4,...,32] (bezier_clamped):
    res = jog_mod.run_autopose_cycle(scene, view_scene, app)

    # 2. Extend range 0..128, set keys [36,40,...,128] (bezier_clamped), then tile 4 strides:
    tile = jog_mod.tile_four_strides(scene, view_scene)
"""

import importlib
import math
import os
import sys
import numpy as np
import csc

_TOOLS_DIR = os.path.dirname(os.path.abspath(__file__))
if _TOOLS_DIR not in sys.path:
    sys.path.insert(0, _TOOLS_DIR)

rig_mod = importlib.import_module("cascadeur-minecraft-rig")

STRIDE_CM = 340.0
CYCLE_FRAMES = 32
KEY_STEP = 4
NUM_STRIDES = 4
TOTAL_FRAMES = CYCLE_FRAMES * NUM_STRIDES  # 128
KEY_FRAMES = list(range(0, CYCLE_FRAMES + 1, KEY_STEP))  # [0, 4, 8, 12, 16, 20, 24, 28, 32]

DEFAULT_JOG_FOOT_CFG = {
    "heel_strike_deg": -12.0,   # assertive forward strike on heel edge
    "push_off_deg": 26.0,       # strong ball-of-foot heel peel (real toes stay flat near Y=0!)
    "push_off_y": 1.8,          # chord-compensation lift so mid-interval bezier stays > -2 cm
    "early_swing_deg": 22.0,    # snappy toe follow-through off push-off
    "passing_deg": 4.0,         # fast tucked leg pass
    "reach_deg": -12.0,         # dorsiflexed reach preparing for next strike
    "ground_y": 0.0,
    "early_swing_lift": 50.0,   # ankle Y = 112.5 cm (high athletic clearance)
    "passing_lift": 52.0,       # ankle Y = 114.5 cm (sole ~52 cm / 8+ px clear)
    "reach_lift": 22.0,         # ankle Y = 84.5 cm (heel ~10 cm above ground)
    "early_swing_dz": 98.0,
    "passing_dz": 218.0,
    "reach_dz": 312.0,
    "early_swing_dx": 2.5,
    "passing_dx": 3.0,
    "reach_dx": 1.0,
}


def rx_vec(deg, v):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return np.array([v[0], c * v[1] - s * v[2], s * v[1] + c * v[2]], dtype=float)


def sparse_foot_and_toe(step_idx, side_sign, base_x, foot_rest_y, toe_off, heel_off, toe_dir_off, foot_cfg=None):
    """Return `(ankle_pos, toe_pos, toe_dir_pos)` for jog beat `step_idx` (0..8)."""
    cfg = {**DEFAULT_JOG_FOOT_CFG, **(foot_cfg or {})}
    z_plant = 0.25 * STRIDE_CM  # +85.0 cm
    gy = float(cfg["ground_y"])
    td = np.asarray(toe_dir_off, dtype=float)

    if step_idx == 0:
        heel = np.array([base_x, gy, z_plant + heel_off[2]], dtype=float)
        ankle = heel + rx_vec(cfg["heel_strike_deg"], -heel_off)
        toe = ankle + rx_vec(cfg["heel_strike_deg"], toe_off)
        return ankle, toe, toe + rx_vec(cfg["heel_strike_deg"], td)
    elif step_idx in (1, 2, 3):
        ankle = np.array([base_x, foot_rest_y + gy, z_plant], dtype=float)
        toe = ankle + toe_off
        return ankle, toe, toe + td
    elif step_idx == 4:
        # Ball-of-foot push-off: toes remain flat near Y=0 while ankle/heel peel up +30 deg!
        toe = np.array([base_x, gy + float(cfg["push_off_y"]), z_plant + toe_off[2]], dtype=float)
        ankle = toe + rx_vec(cfg["push_off_deg"], -toe_off)
        return ankle, toe, toe + td
    elif step_idx == 5:
        ankle = np.array([
            base_x + side_sign * cfg["early_swing_dx"],
            foot_rest_y + cfg["early_swing_lift"],
            z_plant + cfg["early_swing_dz"],
        ], dtype=float)
        toe = ankle + rx_vec(cfg["early_swing_deg"], toe_off)
        return ankle, toe, toe + rx_vec(cfg["early_swing_deg"], td)
    elif step_idx == 6:
        ankle = np.array([
            base_x + side_sign * cfg["passing_dx"],
            foot_rest_y + cfg["passing_lift"],
            z_plant + cfg["passing_dz"],
        ], dtype=float)
        toe = ankle + rx_vec(cfg["passing_deg"], toe_off)
        return ankle, toe, toe + rx_vec(cfg["passing_deg"], td)
    elif step_idx == 7:
        ankle = np.array([
            base_x + side_sign * cfg["reach_dx"],
            foot_rest_y + cfg["reach_lift"],
            z_plant + cfg["reach_dz"],
        ], dtype=float)
        toe = ankle + rx_vec(cfg["reach_deg"], toe_off)
        return ankle, toe, toe + rx_vec(cfg["reach_deg"], td)
    elif step_idx == 8:
        a0, t0, td0 = sparse_foot_and_toe(0, side_sign, base_x, foot_rest_y, toe_off, heel_off, td, cfg)
        shift = np.array([0.0, 0.0, STRIDE_CM], dtype=float)
        return a0 + shift, t0 + shift, td0 + shift
    else:
        raise ValueError(f"Unsupported jog beat index: {step_idx}")


def run_autopose_cycle(
    scene,
    view_scene,
    app,
    *,
    chest_yaw_amp=14.0,
    elbow_bias_x=0.14,
    foot_cfg=None,
):
    """Run 2-pass exact-shoulder AutoPosing on the 8 unique jog beats (0..28) and close frame 32."""
    ed = app.get_tools_manager().get_tool("AutoPosingTool").editor(view_scene)
    mv = scene.model_viewer()
    bv = mv.behaviour_viewer()
    dv = mv.data_viewer()

    def gpos_obj(name, f=0):
        objs = mv.get_objects(name)
        if not objs:
            raise KeyError(f"Object not found in scene: {name}")
        tb = bv.get_behaviour_by_name(objs[0], "Transform")
        v = dv.get_data_value(bv.get_behaviour_data(tb, "global_position"), f)
        return np.array([float(v[0]), float(v[1]), float(v[2])], dtype=float)

    rest_pos = {}
    ap_eid = {}
    for oid in mv.get_objects():
        name = mv.get_object_name(oid)
        if not bv.get_behaviour_by_name(oid, "AutoPosingLink").is_null():
            eid = ed.entity_id(oid)
            if eid is not None and not (hasattr(eid, "is_null") and eid.is_null()):
                ap_eid[name] = eid
                tb = bv.get_behaviour_by_name(oid, "Transform")
                v = dv.get_data_value(bv.get_behaviour_data(tb, "global_position"), 0)
                rest_pos[name] = np.array([float(v[0]), float(v[1]), float(v[2])], dtype=float)

    dir_eid = {}
    for cname in ("direction_controller_pelvis", "direction_controller_chest", "direction_controller_head"):
        eid = csc.domain.get_entity3d_id_by_path(scene, csc.model.PathName(cname, ["auto_posing (0)"]))
        if eid is not None and not (hasattr(eid, "is_null") and eid.is_null()):
            dir_eid[cname] = eid

    pelvis_r = rest_pos["body_MainPoint"]
    neck_r = rest_pos["neck_MainPoint"]
    head_r = rest_pos["head_MainPoint"]

    l_foot_r = rest_pos["left_foot_MainPoint"]
    r_foot_r = rest_pos["right_foot_MainPoint"]
    l_toe_r = rest_pos["left_toe_MainPoint"]
    r_toe_r = rest_pos["right_toe_MainPoint"]
    l_toe_add_off = rest_pos["left_toe_AdditionalPoint"] - l_toe_r
    r_toe_add_off = rest_pos["right_toe_AdditionalPoint"] - r_toe_r
    l_toe_dir_off = rest_pos["left_toe_DirectionPoint"] - l_toe_r
    r_toe_dir_off = rest_pos["right_toe_DirectionPoint"] - r_toe_r
    l_heel_r = gpos_obj("_csc_left_heel", 0)
    r_heel_r = gpos_obj("_csc_right_heel", 0)

    l_toe_off = l_toe_r - l_foot_r
    r_toe_off = r_toe_r - r_foot_r
    l_heel_off = l_heel_r - l_foot_r
    r_heel_off = r_heel_r - r_foot_r

    l_elbow_r = rest_pos["left_forearm_MainPoint"]
    r_elbow_r = rest_pos["right_forearm_MainPoint"]
    l_arm_len = float(np.linalg.norm(l_elbow_r - rest_pos["left_arm_MainPoint"]))
    l_fore_len = float(np.linalg.norm(rest_pos["left_hand_MainPoint"] - l_elbow_r))
    r_arm_len = float(np.linalg.norm(r_elbow_r - rest_pos["right_arm_MainPoint"]))
    r_fore_len = float(np.linalg.norm(rest_pos["right_hand_MainPoint"] - r_elbow_r))

    def sparse_targets(frame, exact_shoulders=None):
        idx = KEY_FRAMES.index(frame)
        u = frame / float(CYCLE_FRAMES)
        ang = 2.0 * math.pi * u
        ang2 = 4.0 * math.pi * u

        # Crouched athletic pelvis (~21 cm lower than walk for Tendon IK headroom + predatory silhouette)
        pelvis_z = STRIDE_CM * u
        pelvis_x = 10.0 * math.sin(ang - 0.35)
        pelvis_y = 226.0 - 9.0 * math.cos(ang2 - 0.65)
        p_pelvis = np.array([pelvis_x, pelvis_y, pelvis_z], dtype=float)

        # Aggressive hunched-forward predatory torso (halfway between walk's +32 cm and all-fours sprint)
        p_neck = np.array([
            pelvis_x * 0.55,
            pelvis_y + (neck_r[1] - pelvis_r[1]) - 20.0 - 3.5 * math.cos(ang2 - 0.9),
            pelvis_z + (neck_r[2] - pelvis_r[2]) + 56.0,
        ], dtype=float)
        p_head = np.array([
            pelvis_x * 0.40,
            pelvis_y + (head_r[1] - pelvis_r[1]) - 24.0 - 4.0 * math.cos(ang2 - 1.0),
            pelvis_z + (head_r[2] - pelvis_r[2]) + 72.0,
        ], dtype=float)

        p_lf, p_lt, p_ltd = sparse_foot_and_toe(idx, +1.0, l_foot_r[0], l_foot_r[1], l_toe_off, l_heel_off, l_toe_dir_off, foot_cfg)
        if idx < 4:
            p_rf, p_rt, p_rtd = sparse_foot_and_toe(idx + 4, -1.0, r_foot_r[0], r_foot_r[1], r_toe_off, r_heel_off, r_toe_dir_off, foot_cfg)
            r_shift = np.array([0.0, 0.0, -0.5 * STRIDE_CM], dtype=float)
        else:
            p_rf, p_rt, p_rtd = sparse_foot_and_toe(idx - 4, -1.0, r_foot_r[0], r_foot_r[1], r_toe_off, r_heel_off, r_toe_dir_off, foot_cfg)
            r_shift = np.array([0.0, 0.0, +0.5 * STRIDE_CM], dtype=float)
        p_rf = p_rf + r_shift
        p_rt = p_rt + r_shift
        p_rtd = p_rtd + r_shift

        # Athletic bent pumping arms: wrists stay high (~172-200 cm, keeping 100 cm claws >= 0.72 blocks
        # off the floor so Tendon IK can crouch over stairs/hills without dragging claws!)
        arm_phase = ang - 0.15
        l_swing = -math.cos(arm_phase)  # -1 (back) at idx=0, +1 (fwd) at idx=4
        r_swing = +math.cos(arm_phase)  # +1 (fwd) at idx=0, -1 (back) at idx=4

        l_back = max(0.0, -l_swing)
        r_back = max(0.0, -r_swing)
        l_fwd = max(0.0, l_swing)
        r_fwd = max(0.0, r_swing)

        p_lhand = np.array([
            pelvis_x * 0.45 + 114.0 + 12.0 * l_back - 6.0 * l_fwd,
            pelvis_y - 46.0 + 22.0 * l_fwd + 14.0 * l_back,
            pelvis_z + 52.0 + 70.0 * l_swing,
        ], dtype=float)
        p_rhand = np.array([
            pelvis_x * 0.45 - 114.0 - 12.0 * r_back + 6.0 * r_fwd,
            pelvis_y - 46.0 + 22.0 * r_fwd + 14.0 * r_back,
            pelvis_z + 52.0 + 70.0 * r_swing,
        ], dtype=float)

        pelvis_yaw_x = -16.0 * math.cos(ang)
        chest_yaw_x = +chest_yaw_amp * math.cos(ang - 0.15)
        d_pelvis = p_pelvis + np.array([pelvis_yaw_x, -26.0, 100.0], dtype=float)
        d_chest = p_pelvis + np.array([chest_yaw_x, 22.0, 100.0], dtype=float)
        # Head looks straight forward / slightly up at prey despite the aggressive torso hunch
        d_head = p_head + np.array([0.0, +4.0, 100.0], dtype=float)

        if exact_shoulders is not None and frame in exact_shoulders:
            l_sh, r_sh = exact_shoulders[frame]
        else:
            l_sh = np.array([
                pelvis_x * 0.65 + rest_pos["left_arm_MainPoint"][0],
                pelvis_y + (rest_pos["left_arm_MainPoint"][1] - pelvis_r[1]) - 18.0,
                pelvis_z + 46.0 + chest_yaw_amp * 0.65 * math.cos(ang - 0.15),
            ], dtype=float)
            r_sh = np.array([
                pelvis_x * 0.65 + rest_pos["right_arm_MainPoint"][0],
                pelvis_y + (rest_pos["right_arm_MainPoint"][1] - pelvis_r[1]) - 18.0,
                pelvis_z + 46.0 - chest_yaw_amp * 0.65 * math.cos(ang - 0.15),
            ], dtype=float)

        # Keep strong bent athletic elbow (never extend past 92% of L1+L2)
        for p_hand, p_sh, max_len in (
            (p_lhand, l_sh, 0.92 * (l_arm_len + l_fore_len)),
            (p_rhand, r_sh, 0.92 * (r_arm_len + r_fore_len)),
        ):
            v = p_hand - p_sh
            d = float(np.linalg.norm(v))
            if d > max_len:
                p_hand[:] = p_sh + v * (max_len / d)

        targets = {
            ap_eid["body_MainPoint"]: p_pelvis,
            ap_eid["neck_MainPoint"]: p_neck,
            ap_eid["head_MainPoint"]: p_head,
            ap_eid["left_foot_MainPoint"]: p_lf,
            ap_eid["left_toe_MainPoint"]: p_lt,
            ap_eid["left_toe_DirectionPoint"]: p_ltd,
            ap_eid["left_toe_AdditionalPoint"]: p_lt + l_toe_add_off,
            ap_eid["right_foot_MainPoint"]: p_rf,
            ap_eid["right_toe_MainPoint"]: p_rt,
            ap_eid["right_toe_DirectionPoint"]: p_rtd,
            ap_eid["right_toe_AdditionalPoint"]: p_rt + r_toe_add_off,
            ap_eid["left_hand_MainPoint"]: p_lhand,
            ap_eid["right_hand_MainPoint"]: p_rhand,
            dir_eid["direction_controller_pelvis"]: d_pelvis,
            dir_eid["direction_controller_chest"]: d_chest,
            dir_eid["direction_controller_head"]: d_head,
        }

        if exact_shoulders is not None:
            p_lelbow = rig_mod.exact_elbow(l_sh, p_lhand, l_arm_len, l_fore_len, +1.0, out_bias=elbow_bias_x)
            p_relbow = rig_mod.exact_elbow(r_sh, p_rhand, r_arm_len, r_fore_len, -1.0, out_bias=elbow_bias_x)
            targets[ap_eid["left_forearm_MainPoint"]] = p_lelbow
            targets[ap_eid["right_forearm_MainPoint"]] = p_relbow

        return targets

    solve_frames = KEY_FRAMES[:-1]
    driver_eid = ap_eid["body_MainPoint"]

    strat1 = csc.domain.Strategy(scene, "Leshy v2 Jog AutoPosing pass 1")
    strat1.activate()

    def apply_pass1(su, me, ue, f):
        sess = strat1.find_session()
        targets = sparse_targets(int(f), exact_shoulders=None)
        for eid in targets:
            csc.domain.store_entity_data(sess, eid, csc.domain.EntityDataType.Locked, True, int(f))
        for eid, pos in targets.items():
            csc.domain.store_entity_data(sess, eid, csc.domain.EntityDataType.Position, pos.astype(np.float32), int(f))

    strat1.commit(apply_pass1, solve_frames, driver_eid)

    exact_shoulders = {
        f: (gpos_obj("left_arm_MainPoint", f), gpos_obj("right_arm_MainPoint", f))
        for f in solve_frames
    }
    strat2 = csc.domain.Strategy(scene, "Leshy v2 Jog AutoPosing pass 2 exact elbows")
    strat2.activate()

    def apply_pass2(su, me, ue, f):
        sess = strat2.find_session()
        targets = sparse_targets(int(f), exact_shoulders=exact_shoulders)
        for eid in targets:
            csc.domain.store_entity_data(sess, eid, csc.domain.EntityDataType.Locked, True, int(f))
        for eid, pos in targets.items():
            csc.domain.store_entity_data(sess, eid, csc.domain.EntityDataType.Position, pos.astype(np.float32), int(f))

    strat2.commit(apply_pass2, solve_frames, driver_eid)

    ok_sync = rig_mod.close_loop_frame(scene, 0, CYCLE_FRAMES, (0.0, 0.0, STRIDE_CM))
    return {"ok_sync": bool(ok_sync), "stride_cm": STRIDE_CM, "cycle_frames": CYCLE_FRAMES}


def tile_four_strides(scene, view_scene):
    return rig_mod.tile_strides(scene, view_scene, CYCLE_FRAMES, KEY_STEP, NUM_STRIDES, STRIDE_CM)
