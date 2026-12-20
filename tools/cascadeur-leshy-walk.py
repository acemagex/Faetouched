"""
cascadeur-leshy-walk.py

Authors the calibrated Test C lumbering walk cycle with articulated heel-to-toe
foot roll for the Leshy boss (`leshy_feet.casc`) inside Cascadeur 2026.3+.

Usage inside Cascadeur via MCP `run_python`:

    import sys, importlib
    sys.path.insert(0, r"C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\instances\\Faetouched\\tools")
    walk_mod = importlib.import_module("cascadeur-leshy-walk")
    importlib.reload(walk_mod)

    # 1. After setting timeline 0..72 and sparse bezier_clamped keys [0, 9, ..., 72]:
    res = walk_mod.run_autopose_cycle(scene, view_scene, app)

    # 2. After extending timeline 0..288 and setting keys [81, 90, ..., 288] (bezier_clamped):
    tile = walk_mod.tile_four_strides(scene, view_scene)

    # 3. Inspect shoulder & foot telemetry on any frame span:
    stats = walk_mod.measure_walk_telemetry(scene, start_f=72, end_f=144)

Notes:
  - Uses the exact settled Test C upper-body & arm calibration:
    `chest_yaw_amp=10.0, hand_mode="wide_outward", lock_elbows=True, elbow_bias_x=0.12`.
  - Uses `left_foot_MainPoint` / `right_foot_MainPoint` (rest Y = 62.5 cm),
    `_csc_left_toe_MainPoint` / `_csc_right_toe_MainPoint` (rest offset [0, -62.5, +50]),
    and `_csc_left_heel` / `_csc_right_heel` (rest offset [0, -62.5, -50]).
  - Because `left_foot` / `right_foot` are single stiff foot blocks (no mid-foot toe hinge),
    the foot rolls over its heel edge (z - 50) on strike and its toe edge (z + 50) on push-off.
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

STRIDE_CM = 220.0
CYCLE_FRAMES = 72
KEY_STEP = 9
NUM_STRIDES = 4
TOTAL_FRAMES = CYCLE_FRAMES * NUM_STRIDES
KEY_FRAMES = list(range(0, CYCLE_FRAMES + 1, KEY_STEP))  # [0, 9, 18, 27, 36, 45, 54, 63, 72]

# Default heel-to-toe foot roll parameters (tuned from leshy-feet-brief.md Section 4)
DEFAULT_FOOT_CFG = {
    "heel_strike_deg": -13.0,   # negative tilts toes up, heel down on (x, ground_y, z - 50)
    "push_off_deg": 22.0,       # positive lifts heel over toe edge (x, ground_y, z + 50)
    "early_swing_deg": 12.0,    # lingering toe drag / plantarflexion on lift-off
    "passing_deg": 0.0,         # level foot passing under body
    "reach_deg": -12.0,         # dorsiflexion preparing for heel strike
    "ground_y": 0.0,            # baseline floor height for heel/flat/toe contacts (cm)
    "early_swing_lift": 33.5,   # ankle rise above rest_y (62.5 + 33.5 = 96.0 cm)
    "passing_lift": 29.5,       # ankle rise above rest_y (62.5 + 29.5 = 92.0 cm)
    "reach_lift": 13.5,         # ankle rise above rest_y (62.5 + 13.5 = 76.0 cm)
    "early_swing_dz": 74.0,
    "passing_dz": 145.0,
    "reach_dz": 202.0,
    "early_swing_dx": 3.0,
    "passing_dx": 3.5,
    "reach_dx": 1.5,
}


def rx_vec(deg, v):
    """Rotate 3D vector `v` around +X (right-hand rule in Cascadeur Y-up, +Z-forward):
    positive angle lifts -Z (heel) upward and tilts +Z (toe) downward."""
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return np.array([v[0], c * v[1] - s * v[2], s * v[1] + c * v[2]], dtype=float)


def sparse_foot_and_toe(step_idx, side_sign, base_x, foot_rest_y, toe_off, heel_off, toe_dir_off=None, foot_cfg=None):
    """Return `(ankle_pos, toe_pos, toe_dir_pos)` in Cascadeur cm for gait beat `step_idx` (0..8).
    When `left_toe`/`right_toe` is a real articulated bone, `toe_dir_pos` stays flat on the
    ground at beat 4 (push-off) so the foot bends organically over the ball of the foot."""
    cfg = {**DEFAULT_FOOT_CFG, **(foot_cfg or {})}
    z_plant = 0.25 * STRIDE_CM
    gy = float(cfg["ground_y"])
    td = np.array([0.0, 0.0, 10.42], dtype=float) if toe_dir_off is None else np.asarray(toe_dir_off, dtype=float)

    if step_idx == 0:
        # Heel strike, toes up: pivot around heel edge (base_x, gy, z_plant + heel_off[2])
        heel = np.array([base_x, gy, z_plant + heel_off[2]], dtype=float)
        ankle = heel + rx_vec(cfg["heel_strike_deg"], -heel_off)
        toe = ankle + rx_vec(cfg["heel_strike_deg"], toe_off)
        return ankle, toe, toe + rx_vec(cfg["heel_strike_deg"], td)
    elif step_idx in (1, 2, 3):
        # Flat and carrying: full sole planted on ground_y
        ankle = np.array([base_x, foot_rest_y + gy, z_plant], dtype=float)
        toe = ankle + toe_off
        return ankle, toe, toe + td
    elif step_idx == 4:
        # Push-off over the ball of the foot / toe edge: toes stay flat on ground!
        toe = np.array([base_x, gy, z_plant + toe_off[2]], dtype=float)
        ankle = toe + rx_vec(cfg["push_off_deg"], -toe_off)
        return ankle, toe, toe + td
    elif step_idx == 5:
        # Early swing
        ankle = np.array([
            base_x + side_sign * cfg["early_swing_dx"],
            foot_rest_y + cfg["early_swing_lift"],
            z_plant + cfg["early_swing_dz"],
        ], dtype=float)
        toe = ankle + rx_vec(cfg["early_swing_deg"], toe_off)
        return ankle, toe, toe + rx_vec(cfg["early_swing_deg"], td)
    elif step_idx == 6:
        # Passing
        ankle = np.array([
            base_x + side_sign * cfg["passing_dx"],
            foot_rest_y + cfg["passing_lift"],
            z_plant + cfg["passing_dz"],
        ], dtype=float)
        toe = ankle + rx_vec(cfg["passing_deg"], toe_off)
        return ankle, toe, toe + rx_vec(cfg["passing_deg"], td)
    elif step_idx == 7:
        # Reaching, toes up
        ankle = np.array([
            base_x + side_sign * cfg["reach_dx"],
            foot_rest_y + cfg["reach_lift"],
            z_plant + cfg["reach_dz"],
        ], dtype=float)
        toe = ankle + rx_vec(cfg["reach_deg"], toe_off)
        return ankle, toe, toe + rx_vec(cfg["reach_deg"], td)
    elif step_idx == 8:
        # Beat 0, one stride forward
        ankle0, toe0, tdir0 = sparse_foot_and_toe(0, side_sign, base_x, foot_rest_y, toe_off, heel_off, td, cfg)
        shift = np.array([0.0, 0.0, STRIDE_CM], dtype=float)
        return ankle0 + shift, toe0 + shift, tdir0 + shift
    else:
        raise ValueError(f"Unsupported gait beat index: {step_idx}")


def run_autopose_cycle(
    scene,
    view_scene,
    app,
    *,
    chest_yaw_amp=10.0,
    hand_mode="wide_outward",
    lock_elbows=True,
    elbow_bias_x=0.12,
    foot_cfg=None,
):
    """Drive Cascadeur's neural AutoPosing solver on the 8 unique sparse gait beats (0..63),
    then close frame 72 with two-pass point syncing from frame 0 + (0, 0, STRIDE_CM)."""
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

    # Real articulated foot & toe handles (supports both leshy_v2 real toes and leshy_feet virtual toes)
    l_toe_prefix = "left_toe" if "left_toe_MainPoint" in rest_pos else "_csc_left_toe"
    r_toe_prefix = "right_toe" if "right_toe_MainPoint" in rest_pos else "_csc_right_toe"
    has_real_toes = (l_toe_prefix == "left_toe")

    l_foot_r = rest_pos["left_foot_MainPoint"]
    r_foot_r = rest_pos["right_foot_MainPoint"]
    l_toe_r = rest_pos[f"{l_toe_prefix}_MainPoint"]
    r_toe_r = rest_pos[f"{r_toe_prefix}_MainPoint"]
    l_toe_add_off = rest_pos[f"{l_toe_prefix}_AdditionalPoint"] - l_toe_r
    r_toe_add_off = rest_pos[f"{r_toe_prefix}_AdditionalPoint"] - r_toe_r
    l_toe_dir_off = rest_pos[f"{l_toe_prefix}_DirectionPoint"] - l_toe_r
    r_toe_dir_off = rest_pos[f"{r_toe_prefix}_DirectionPoint"] - r_toe_r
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

        pelvis_z = STRIDE_CM * u
        pelvis_x = 12.0 * math.sin(ang - 0.35)
        pelvis_y = 247.0 - 5.5 * math.cos(ang2 - 0.55)
        p_pelvis = np.array([pelvis_x, pelvis_y, pelvis_z], dtype=float)

        # Exact settled Test C menacing forward hunch (rest neck_z=6.25 -> +38.25, head_z=18.75 -> +58.75)
        p_neck = np.array([
            pelvis_x * 0.65,
            pelvis_y + (neck_r[1] - pelvis_r[1]) - 8.0 - 1.5 * math.cos(ang2 - 1.0),
            pelvis_z + (neck_r[2] - pelvis_r[2]) + 32.0,
        ], dtype=float)
        p_head = np.array([
            pelvis_x * 0.50,
            pelvis_y + (head_r[1] - pelvis_r[1]) - 10.0 - 2.0 * math.cos(ang2 - 1.2),
            pelvis_z + (head_r[2] - pelvis_r[2]) + 40.0,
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

        arm_phase = ang - 0.2
        l_swing = -math.cos(arm_phase)  # -1 (back) at idx=0, +1 (fwd) at idx=4
        r_swing = +math.cos(arm_phase)  # +1 (fwd) at idx=0, -1 (back) at idx=4

        if hand_mode == "wide_outward":
            l_back = max(0.0, -l_swing)
            r_back = max(0.0, -r_swing)
            # Natural pendulum rise (+9*swing^2) keeps arm comfortably inside ~97% of
            # L1+L2 (~228 cm) so AutoPosing never hits the straight-arm elbow-flip singularity.
            p_lhand = np.array([
                pelvis_x * 0.5 + 122.0 + 10.0 * l_back,
                pelvis_y - 98.0 + 9.0 * (l_swing * l_swing),
                pelvis_z + 28.0 + 54.0 * l_swing,
            ], dtype=float)
            p_rhand = np.array([
                pelvis_x * 0.5 - 122.0 - 10.0 * r_back,
                pelvis_y - 98.0 + 9.0 * (r_swing * r_swing),
                pelvis_z + 28.0 + 54.0 * r_swing,
            ], dtype=float)
        else:
            raise ValueError(f"Unsupported hand_mode: {hand_mode}")

        pelvis_yaw_x = -12.0 * math.cos(ang)
        chest_yaw_x = +chest_yaw_amp * math.cos(ang - 0.15)
        d_pelvis = p_pelvis + np.array([pelvis_yaw_x, -12.0, 100.0], dtype=float)
        d_chest = p_pelvis + np.array([chest_yaw_x, 38.0, 100.0], dtype=float)
        d_head = p_head + np.array([0.0, -10.0, 100.0], dtype=float)

        if exact_shoulders is not None and frame in exact_shoulders:
            l_sh, r_sh = exact_shoulders[frame]
        else:
            l_sh = np.array([
                pelvis_x * 0.7 + rest_pos["left_arm_MainPoint"][0],
                pelvis_y + (rest_pos["left_arm_MainPoint"][1] - pelvis_r[1]) - 6.5,
                pelvis_z + 27.0 + chest_yaw_amp * 0.65 * math.cos(ang - 0.15),
            ], dtype=float)
            r_sh = np.array([
                pelvis_x * 0.7 + rest_pos["right_arm_MainPoint"][0],
                pelvis_y + (rest_pos["right_arm_MainPoint"][1] - pelvis_r[1]) - 6.5,
                pelvis_z + 27.0 - chest_yaw_amp * 0.65 * math.cos(ang - 0.15),
            ], dtype=float)

        # Guarantee at least ~2.8% elbow bend slack (~27 deg relaxed bend; never pull straight)
        for p_hand, p_sh, max_len in (
            (p_lhand, l_sh, 0.972 * (l_arm_len + l_fore_len)),
            (p_rhand, r_sh, 0.972 * (r_arm_len + r_fore_len)),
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
            ap_eid[f"{l_toe_prefix}_MainPoint"]: p_lt,
            # Lock lateral toe AdditionalPoints strictly horizontal (+X/-X) so the ankle-to-toe
            # axis cannot twist/bank sideways during stance (eliminates outer-edge floor dip & slide).
            ap_eid[f"{l_toe_prefix}_AdditionalPoint"]: p_lt + l_toe_add_off,
            ap_eid["right_foot_MainPoint"]: p_rf,
            ap_eid[f"{r_toe_prefix}_MainPoint"]: p_rt,
            ap_eid[f"{r_toe_prefix}_AdditionalPoint"]: p_rt + r_toe_add_off,
            ap_eid["left_hand_MainPoint"]: p_lhand,
            ap_eid["right_hand_MainPoint"]: p_rhand,
            dir_eid["direction_controller_pelvis"]: d_pelvis,
            dir_eid["direction_controller_chest"]: d_chest,
            dir_eid["direction_controller_head"]: d_head,
        }
        if has_real_toes:
            targets[ap_eid[f"{l_toe_prefix}_DirectionPoint"]] = p_ltd
            targets[ap_eid[f"{r_toe_prefix}_DirectionPoint"]] = p_rtd

        if lock_elbows and exact_shoulders is not None:
            out_b = 0.12 if elbow_bias_x == 0.0 else float(elbow_bias_x)
            p_lelbow = rig_mod.exact_elbow(l_sh, p_lhand, l_arm_len, l_fore_len, +1.0, out_bias=out_b)
            p_relbow = rig_mod.exact_elbow(r_sh, p_rhand, r_arm_len, r_fore_len, -1.0, out_bias=out_b)
            targets[ap_eid["left_forearm_MainPoint"]] = p_lelbow
            targets[ap_eid["right_forearm_MainPoint"]] = p_relbow

        return targets

    solve_frames = KEY_FRAMES[:-1]  # [0, 9, 18, 27, 36, 45, 54, 63]
    driver_eid = ap_eid["body_MainPoint"]

    # Pass 1: solve spine, pelvis, legs, feet, and arms without locking elbows so we can read
    # exact solved shoulder positions (`left_arm_MainPoint`, `right_arm_MainPoint`) at every beat.
    strat1 = csc.domain.Strategy(scene, f"Leshy feet AutoPosing pass 1 ({hand_mode})")
    strat1.activate()

    def apply_pass1(su, me, ue, f):
        sess = strat1.find_session()
        targets = sparse_targets(int(f), exact_shoulders=None)
        for eid in targets:
            csc.domain.store_entity_data(sess, eid, csc.domain.EntityDataType.Locked, True, int(f))
        for eid, pos in targets.items():
            csc.domain.store_entity_data(sess, eid, csc.domain.EntityDataType.Position, pos.astype(np.float32), int(f))

    strat1.commit(apply_pass1, solve_frames, driver_eid)

    if lock_elbows:
        exact_shoulders = {
            f: (gpos_obj("left_arm_MainPoint", f), gpos_obj("right_arm_MainPoint", f))
            for f in solve_frames
        }
        strat2 = csc.domain.Strategy(scene, f"Leshy feet AutoPosing pass 2 exact elbows ({hand_mode})")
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
    return {
        "ok_sync": bool(ok_sync),
        "toe_off": [round(float(x), 2) for x in l_toe_off],
        "heel_off": [round(float(x), 2) for x in l_heel_off],
        "foot_rest_y": round(float(l_foot_r[1]), 2),
    }


def tile_four_strides(scene, view_scene):
    """Tile the solved 1-stride AutoPosing cycle (0..72) across 4 strides (0..288)."""
    return rig_mod.tile_strides(scene, view_scene, CYCLE_FRAMES, KEY_STEP, NUM_STRIDES, STRIDE_CM)


def measure_walk_telemetry(scene, start_f=0, end_f=72):
    """Inspect Test C shoulder stability AND heel-to-toe foot roll telemetry over [start_f, end_f]."""
    mv = scene.model_viewer()
    bv = mv.behaviour_viewer()
    dv = mv.data_viewer()

    def gpos(name, f):
        oid = mv.get_objects(name)[0]
        v = dv.get_data_value(bv.get_behaviour_data(bv.get_behaviour_by_name(oid, "Transform"), "global_position"), f)
        return np.array([float(v[0]), float(v[1]), float(v[2])], dtype=float)

    def grot(name, f):
        oid = mv.get_objects(name)[0]
        r = dv.get_data_value(bv.get_behaviour_data(bv.get_behaviour_by_name(oid, "Transform"), "global_rotation"), f)
        return np.array(r.to_rotation_matrix(), dtype=float)

    ra_yaws, la_yaws = [], []
    r_ld_xs, l_ld_xs = [], []
    ra_steps_all, la_steps_all = [], []
    lh_rel_z, rh_rel_z = [], []

    l_heel_ys, l_toe_ys, r_heel_ys, r_toe_ys = [], [], [], []
    l_foot_pitch, r_foot_pitch = [], []
    l_foot_bank, r_foot_bank = [], []

    prev_ra = prev_la = None
    for f in range(start_f, end_f + 1):
        R_ch = grot("upper_body", f)
        R_la = R_ch.T @ grot("left_arm", f)
        R_ra = R_ch.T @ grot("right_arm", f)
        la_yaw = math.degrees(math.atan2(R_la[0, 2], R_la[2, 2]))
        ra_yaw = math.degrees(math.atan2(R_ra[0, 2], R_ra[2, 2]))
        la_yaws.append((f, la_yaw))
        ra_yaws.append((f, ra_yaw))

        l_ld = R_ch.T @ (gpos("left_forearm_LimbDir", f) - gpos("left_forearm_MainPoint", f))
        r_ld = R_ch.T @ (gpos("right_forearm_LimbDir", f) - gpos("right_forearm_MainPoint", f))
        l_ld_xs.append(float(l_ld[0]))
        r_ld_xs.append(float(r_ld[0]))

        bp = gpos("body_MainPoint", f)
        lh_rel_z.append(float((gpos("left_hand_MainPoint", f) - bp)[2]))
        rh_rel_z.append(float((gpos("right_hand_MainPoint", f) - bp)[2]))

        if prev_ra is not None:
            ra_steps_all.append((f, abs(ra_yaw - prev_ra)))
            la_steps_all.append((f, abs(la_yaw - prev_la)))
        prev_ra, prev_la = ra_yaw, la_yaw

        lh_p = gpos("_csc_left_heel", f)
        lt_name = "left_toe" if mv.get_objects("left_toe") else "_csc_left_toe"
        rt_name = "right_toe" if mv.get_objects("right_toe") else "_csc_right_toe"
        lt_p = gpos(lt_name, f)
        rh_p = gpos("_csc_right_heel", f)
        rt_p = gpos(rt_name, f)
        l_heel_ys.append((f, float(lh_p[1])))
        l_toe_ys.append((f, float(lt_p[1])))
        r_heel_ys.append((f, float(rh_p[1])))
        r_toe_ys.append((f, float(rt_p[1])))

        # Foot pitch angle (deg): negative = toes up (heel strike), positive = heel up (push-off)
        lv = lt_p - lh_p
        rv = rt_p - rh_p
        l_foot_pitch.append((f, math.degrees(math.atan2(-lv[1], math.hypot(lv[0], lv[2])))))
        r_foot_pitch.append((f, math.degrees(math.atan2(-rv[1], math.hypot(rv[0], rv[2])))))
        m_lf = grot("left_foot", f)
        m_rf = grot("right_foot", f)
        l_foot_bank.append((f, math.degrees(math.atan2(float(m_lf[1, 0]), float(m_lf[0, 0])))))
        r_foot_bank.append((f, math.degrees(math.atan2(float(m_rf[1, 0]), float(m_rf[0, 0])))))

    max_ra = max(ra_steps_all, key=lambda x: x[1]) if ra_steps_all else (start_f, 0.0)
    max_la = max(la_steps_all, key=lambda x: x[1]) if la_steps_all else (start_f, 0.0)
    sample_offsets = [0, 9, 18, 27, 36, 45, 54, 63, 72]
    beat_samples = {}
    for off in sample_offsets:
        ff = start_f + off
        if ff <= end_f:
            idx = ff - start_f
            beat_samples[ff] = {
                "l_heel_y": round(l_heel_ys[idx][1], 1),
                "l_toe_y": round(l_toe_ys[idx][1], 1),
                "l_pitch_deg": round(l_foot_pitch[idx][1], 1),
                "r_heel_y": round(r_heel_ys[idx][1], 1),
                "r_toe_y": round(r_toe_ys[idx][1], 1),
                "r_pitch_deg": round(r_foot_pitch[idx][1], 1),
            }

    min_lh = min(l_heel_ys, key=lambda x: x[1])
    min_lt = min(l_toe_ys, key=lambda x: x[1])
    min_rh = min(r_heel_ys, key=lambda x: x[1])
    min_rt = min(r_toe_ys, key=lambda x: x[1])

    return {
        "frames": [start_f, end_f],
        "ra_max_yaw_step": [max_ra[0], round(max_ra[1], 2)],
        "la_max_yaw_step": [max_la[0], round(max_la[1], 2)],
        "r_limbdir_x_range": [round(min(r_ld_xs), 1), round(max(r_ld_xs), 1)],
        "l_limbdir_x_range": [round(min(l_ld_xs), 1), round(max(l_ld_xs), 1)],
        "r_crossed_zero": bool(min(r_ld_xs) < 0 < max(r_ld_xs)),
        "l_crossed_zero": bool(min(l_ld_xs) < 0 < max(l_ld_xs)),
        "hand_swing_z_span_cm": [round(max(lh_rel_z) - min(lh_rel_z), 1), round(max(rh_rel_z) - min(rh_rel_z), 1)],
        "min_y_cm": {
            "l_heel": [min_lh[0], round(min_lh[1], 2)],
            "l_toe": [min_lt[0], round(min_lt[1], 2)],
            "r_heel": [min_rh[0], round(min_rh[1], 2)],
            "r_toe": [min_rt[0], round(min_rt[1], 2)],
        },
        "foot_pitch_span_deg": {
            "left": [round(min(p for _, p in l_foot_pitch), 1), round(max(p for _, p in l_foot_pitch), 1)],
            "right": [round(min(p for _, p in r_foot_pitch), 1), round(max(p for _, p in r_foot_pitch), 1)],
        },
        "foot_bank_span_deg": {
            "left": [round(min(b for _, b in l_foot_bank), 1), round(max(b for _, b in l_foot_bank), 1)],
            "right": [round(min(b for _, b in r_foot_bank), 1), round(max(b for _, b in r_foot_bank), 1)],
        },
        "beat_samples": beat_samples,
    }
