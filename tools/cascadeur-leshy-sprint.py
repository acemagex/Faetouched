"""
cascadeur-leshy-sprint.py

Authors the ~7.0 blocks/s all-fours splayed-claw predator bounding sprint for
the 33-bone Leshy boss (`leshy_v2.bbmodel`) inside Cascadeur 2026.3+.

Design goals:
  - Decisively outpaces a sprinting Minecraft player (5.61 blocks/s):
    560 cm (5.60 blocks) bound in 24 frames (0.80 s @ 30 fps) => 7.00 blocks/s.
  - Staggered rotary half-bound on all fours (left slightly leading right) with
    dynamic spine coil/extension via the real `stomach` + `upper_body` joints,
    quadruped scapula reach via `left_clavicle` / `right_clavicle`, real
    ball-of-foot push-off via `left_toe` / `right_toe`, and skull counter-pitched
    straight forward onto the prey.
  - Splayed-claw / palm-down predator hand strikes: `left_hand` and `right_hand`
    orient palm-down with claws forward along the ground (zero floor stabbing),
    planted stationary during beats 4-6 to pull the 5-block torso through, plus
    subtle looping claw splay/rake on `*_claw_front`, `*_claw_back`, `*_thumb`
    and trailing swing on `moss_loincloth`.
  - IK-ready for Tendon: grounded, zero-slide hind foot plants (beats 0-2) and
    front hand plants (beats 4-6) separated by a crisp airborne suspension phase
    (beat 3) so Tendon's air-fade cleanly disengages mid-bound.

Usage inside Cascadeur via MCP `run_python`:

    import sys, importlib
    sys.path.insert(0, r"C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\instances\\Faetouched\\tools")
    sprint_mod = importlib.import_module("cascadeur-leshy-sprint")
    importlib.reload(sprint_mod)

    # 1. On a fresh `profile="quadruped_sprint"` leshy_v2 rig, range 0..24, keys [0,3,...,24] (bezier_clamped):
    res = sprint_mod.run_autopose_cycle(scene, view_scene, app)

    # 2. Extend range 0..96, keys [27,30,...,96] (bezier_clamped), tile 4 bounds:
    tile = sprint_mod.tile_four_strides(scene, view_scene)

    # 3. After AutoPhysics snap, optionally add subtle claw splay/rake & loincloth trail:
    sprint_mod.apply_claw_and_loincloth_secondary(scene)
"""

import importlib
import math
import os
import sys
import numpy as np
import csc
import pycsc

_TOOLS_DIR = os.path.dirname(os.path.abspath(__file__))
if _TOOLS_DIR not in sys.path:
    sys.path.insert(0, _TOOLS_DIR)

rig_mod = importlib.import_module("cascadeur-minecraft-rig")

STRIDE_CM = 560.0
CYCLE_FRAMES = 24
KEY_STEP = 3
NUM_STRIDES = 4
TOTAL_FRAMES = CYCLE_FRAMES * NUM_STRIDES  # 96
KEY_FRAMES = list(range(0, CYCLE_FRAMES + 1, KEY_STEP))  # [0, 3, 6, 9, 12, 15, 18, 21, 24]


def rx_mat(deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return np.array([[1.0, 0.0, 0.0], [0.0, c, -s], [0.0, s, c]], dtype=float)


def ry_mat(deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0.0, s], [0.0, 1.0, 0.0], [-s, 0.0, c]], dtype=float)


def rz_mat(deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0.0], [s, c, 0.0], [0.0, 0.0, 1.0]], dtype=float)


def rx_vec(deg, v):
    return rx_mat(deg) @ np.asarray(v, dtype=float)


def palm_down_rot(side_sign, pitch_deg=0.0, yaw_out_deg=10.0):
    """Proper rotation matrix mapping rest hand basis (palm inward, fingers -Y, thumb +Z)
    to splayed palm-down ground-contact orientation (palm -Y, fingers +Z forward, thumb inward).
    `side_sign`: +1 for left (+X), -1 for right (-X).
    `pitch_deg`: >0 lifts wrist / tilts fingers down; <0 tilts fingers up.
    `yaw_out_deg`: slight outward splay away from centerline."""
    if side_sign > 0:
        # Left hand: local +X -> world +Y, local +Y -> world -Z, local +Z -> world -X (det = +1)
        R_base = np.array([
            [0.0, 0.0, -1.0],
            [1.0, 0.0, 0.0],
            [0.0, -1.0, 0.0],
        ], dtype=float)
    else:
        # Right hand: local +X -> world -Y, local +Y -> world -Z, local +Z -> world +X (det = +1)
        R_base = np.array([
            [0.0, 0.0, 1.0],
            [-1.0, 0.0, 0.0],
            [0.0, -1.0, 0.0],
        ], dtype=float)
    return ry_mat(side_sign * yaw_out_deg) @ rx_mat(pitch_deg) @ R_base


def sprint_hind_foot(idx, side_sign, base_x, foot_rest_y, toe_off, heel_off, toe_dir_off):
    """Return `(ankle, toe, toe_dir)` for hind foot at beat `idx` (0..8).
    Half-bound: left plants at z_plant = +30 cm (beats 0-2), right staggered 22 cm behind
    at z_plant = +8 cm (plants beats 7-1 of previous/current cycle, i.e., beats 0-1 & 7)."""
    td = np.asarray(toe_dir_off, dtype=float)
    # Slight stance widening on all-fours bound for fierce stability
    x = base_x + side_sign * 6.0

    if side_sign > 0:
        # LEFT HIND LEG (lead hind leg: plants z = +30 on beats 0..2, launches beat 2 -> air beat 3-6 -> lands beat 7-8)
        zp = 30.0
        if idx == 0:
            # Flat/heel slap landing & deep load
            heel = np.array([x, 0.0, zp + heel_off[2]], dtype=float)
            ankle = heel + rx_vec(-6.0, -heel_off)
            toe = ankle + rx_vec(-6.0, toe_off)
            return ankle, toe, toe + rx_vec(-6.0, td)
        elif idx == 1:
            # Full flat driving plant (ZERO slide!)
            ankle = np.array([x, foot_rest_y, zp], dtype=float)
            toe = ankle + toe_off
            return ankle, toe, toe + td
        elif idx == 2:
            # Explosive ball-of-foot launch (+24 deg peel over flat left_toe; +2.5 cm chord compensation!)
            toe = np.array([x, 2.5, zp + toe_off[2]], dtype=float)
            ankle = toe + rx_vec(24.0, -toe_off)
            return ankle, toe, toe + td
        elif idx == 3:
            # Peak airborne suspension — hind leg kicked far back
            ankle = np.array([x + 3.0, 128.0, 118.0], dtype=float)
            toe = ankle + rx_vec(34.0, toe_off)
            return ankle, toe, toe + rx_vec(34.0, td)
        elif idx == 4:
            # Airborne sweep forward as front claws catch
            ankle = np.array([x + 4.0, 134.0, 228.0], dtype=float)
            toe = ankle + rx_vec(18.0, toe_off)
            return ankle, toe, toe + rx_vec(18.0, td)
        elif idx == 5:
            # Tucking hard forward under belly
            ankle = np.array([x + 4.0, 124.0, 368.0], dtype=float)
            toe = ankle + rx_vec(4.0, toe_off)
            return ankle, toe, toe + rx_vec(4.0, td)
        elif idx == 6:
            # Snapping forward toward strike zone
            ankle = np.array([x + 2.0, 100.0, 505.0], dtype=float)
            toe = ankle + rx_vec(-8.0, toe_off)
            return ankle, toe, toe + rx_vec(-8.0, td)
        elif idx == 7:
            # Descending fast just over strike point (z = 590)
            ankle = np.array([x + 0.5, 76.0, 574.0], dtype=float)
            toe = ankle + rx_vec(-10.0, toe_off)
            return ankle, toe, toe + rx_vec(-10.0, td)
        else:
            a0, t0, td0 = sprint_hind_foot(0, side_sign, base_x, foot_rest_y, toe_off, heel_off, td)
            sh = np.array([0.0, 0.0, STRIDE_CM], dtype=float)
            return a0 + sh, t0 + sh, td0 + sh
    else:
        # RIGHT HIND LEG (staggered 1 beat earlier: touches down at beat 7 on z = 568, drives beats 0-1 on z = +8, launches beat 1->2)
        zp = 8.0
        if idx == 0:
            # Full flat driving plant (already loaded from beat 7 of prior stride!)
            ankle = np.array([x, foot_rest_y, zp], dtype=float)
            toe = ankle + toe_off
            return ankle, toe, toe + td
        elif idx == 1:
            # Explosive ball-of-foot launch (+24 deg peel over flat right_toe; +2.5 cm chord compensation!)
            toe = np.array([x, 2.5, zp + toe_off[2]], dtype=float)
            ankle = toe + rx_vec(24.0, -toe_off)
            return ankle, toe, toe + td
        elif idx == 2:
            # Launching airborne behind left hind leg
            ankle = np.array([x - 2.0, 106.0, 58.0], dtype=float)
            toe = ankle + rx_vec(36.0, toe_off)
            return ankle, toe, toe + rx_vec(36.0, td)
        elif idx == 3:
            # Peak airborne suspension
            ankle = np.array([x - 3.0, 134.0, 146.0], dtype=float)
            toe = ankle + rx_vec(28.0, toe_off)
            return ankle, toe, toe + rx_vec(28.0, td)
        elif idx == 4:
            # Tucking forward mid-air as front claws strike
            ankle = np.array([x - 4.0, 132.0, 265.0], dtype=float)
            toe = ankle + rx_vec(12.0, toe_off)
            return ankle, toe, toe + rx_vec(12.0, td)
        elif idx == 5:
            # Snapping hard forward under ribs
            ankle = np.array([x - 4.0, 112.0, 412.0], dtype=float)
            toe = ankle + rx_vec(-4.0, toe_off)
            return ankle, toe, toe + rx_vec(-4.0, td)
        elif idx == 6:
            # Reaching down to strike at z = 568
            ankle = np.array([x - 1.5, 80.0, 536.0], dtype=float)
            toe = ankle + rx_vec(-10.0, toe_off)
            return ankle, toe, toe + rx_vec(-10.0, td)
        elif idx == 7:
            # Right hind touchdown at z = 568 (one stride ahead of zp = 8!)
            zp_next = zp + STRIDE_CM
            heel = np.array([x, 0.0, zp_next + heel_off[2]], dtype=float)
            ankle = heel + rx_vec(-6.0, -heel_off)
            toe = ankle + rx_vec(-6.0, toe_off)
            return ankle, toe, toe + rx_vec(-6.0, td)
        else:
            a0, t0, td0 = sprint_hind_foot(0, side_sign, base_x, foot_rest_y, toe_off, heel_off, td)
            sh = np.array([0.0, 0.0, STRIDE_CM], dtype=float)
            return a0 + sh, t0 + sh, td0 + sh


def sprint_front_hand(idx, side_sign, hand_dir_off, hand_add_off):
    """Return `(wrist_pos, hand_dir_pos, hand_add_pos)` for splayed-claw palm-down front limb.
    Right hand strikes first at z = 450 (beats 4-5), left hand strikes slightly ahead at z = 485 (beats 4-6),
    anchoring firmly on Y = 22 cm (palm on Y=0, claws splayed forward along Y=0) while pulling the body through."""
    x_plant = side_sign * 102.0
    y_plant = 23.0  # palm bottom sits razor-flush on Y=0

    if side_sign > 0:
        # LEFT FRONT ARM (lead catch hand: slams z = 468 at beat 4, anchors beats 4-6, rips off beat 7)
        zf = 468.0
        table = {
            0: (np.array([x_plant + 8.0, 96.0, 28.0]),  +26.0, 14.0),   # sweeping back after prior push-off
            1: (np.array([x_plant + 10.0, 132.0, 168.0]), +14.0, 12.0),  # whipping forward
            2: (np.array([x_plant + 6.0, 126.0, 325.0]),  -14.0, 12.0),  # reaching ahead of skull
            3: (np.array([x_plant + 2.0, 78.0, 436.0]),   -16.0, 10.0),  # airborne suspension! (~90% arm reach, zero yank)
            4: (np.array([x_plant, y_plant, zf]),          -4.0, 10.0),  # SLAM palm-down plant!
            5: (np.array([x_plant, y_plant, zf]),           0.0, 10.0),  # anchored dead still, pulling body!
            6: (np.array([x_plant, y_plant + 2.0, zf]),   +10.0, 10.0),  # ground-tear push-off!
            7: (np.array([x_plant + 6.0, 58.0, zf + 22.0]), +24.0, 12.0), # ripping off ground behind ribs
        }
    else:
        # RIGHT FRONT ARM (staggered 35 cm earlier: catches z = 450 at beat 4, pulls beats 4-5, pushes off beat 6)
        zf = 450.0
        table = {
            0: (np.array([x_plant - 8.0, 114.0, 52.0]),   +22.0, 14.0),  # early forward whip
            1: (np.array([x_plant - 10.0, 138.0, 196.0]),  +6.0, 12.0),  # high forward sweep
            2: (np.array([x_plant - 6.0, 118.0, 345.0]),  -16.0, 12.0),  # reaching out ahead
            3: (np.array([x_plant - 2.0, 74.0, 434.0]),   -16.0, 10.0),  # airborne suspension! clear of floor
            4: (np.array([x_plant, y_plant, zf]),          -4.0, 10.0),  # SLAM palm-down plant!
            5: (np.array([x_plant, y_plant, zf]),          +0.0, 10.0),  # anchored dead still, pulling body!
            6: (np.array([x_plant - 4.0, 40.0, zf + 16.0]), +16.0, 12.0), # clawing off the dirt
            7: (np.array([x_plant - 8.0, 84.0, zf + 85.0]), +26.0, 14.0), # lifting clear under ribs
        }

    if idx == 8:
        w, d, a = sprint_front_hand(0, side_sign, hand_dir_off, hand_add_off)
        sh = np.array([0.0, 0.0, STRIDE_CM], dtype=float)
        return w + sh, d + sh, a + sh

    wrist, pitch_deg, yaw_deg = table[idx]
    R = palm_down_rot(side_sign, pitch_deg=pitch_deg, yaw_out_deg=yaw_deg)
    return wrist, wrist + R @ hand_dir_off, wrist + R @ hand_add_off


def run_autopose_cycle(
    scene,
    view_scene,
    app,
    *,
    elbow_bias_x=0.28,
):
    """Run 2-pass exact-shoulder AutoPosing on the 8 quadruped bounding sprint beats (0..21)
    and close frame 24 with two-pass point syncing."""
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

    l_hand_r = rest_pos["left_hand_MainPoint"]
    r_hand_r = rest_pos["right_hand_MainPoint"]
    l_hand_dir_off = rest_pos["left_hand_DirectionPoint"] - l_hand_r
    l_hand_add_off = rest_pos["left_hand_AdditionalPoint"] - l_hand_r
    r_hand_dir_off = rest_pos["right_hand_DirectionPoint"] - r_hand_r
    r_hand_add_off = rest_pos["right_hand_AdditionalPoint"] - r_hand_r

    l_elbow_r = rest_pos["left_forearm_MainPoint"]
    r_elbow_r = rest_pos["right_forearm_MainPoint"]
    l_arm_len = float(np.linalg.norm(l_elbow_r - rest_pos["left_arm_MainPoint"]))
    l_fore_len = float(np.linalg.norm(l_hand_r - l_elbow_r))
    r_arm_len = float(np.linalg.norm(r_elbow_r - rest_pos["right_arm_MainPoint"]))
    r_fore_len = float(np.linalg.norm(r_hand_r - r_elbow_r))

    # Quadruped spine trajectory per beat (0..7):
    # (pelvis_y, neck_dy, neck_dz, head_dy, head_dz, pelvis_dir_y, chest_dir_y, head_dir_y)
    # Coiled tight on beats 0, 6, 7; stretched long & soaring on beats 2, 3; absorbing front impact on beats 4, 5!
    # Head stays physically low and thrust forward out of the hunched shoulders (`head_dy = neck_dy + 12..16`),
    # with gaze pitched gently forward-down (`head_dir_y = -14..-36`, ~8-20 deg below level) so the glowing eyes
    # lock straight onto the fleeing player ahead and the antlers lean aggressively forward (leaving room for a
    # dramatic drop into a dedicated gore attack wind-up later).
    SPINE_TABLE = {
        0: (152.0, 56.0, 120.0, 68.0, 156.0, -78.0, -52.0, -32.0),   # coiled gather / low forward glare
        1: (168.0, 66.0, 130.0, 80.0, 166.0, -68.0, -40.0, -20.0),   # explosive hind drive
        2: (192.0, 64.0, 140.0, 78.0, 176.0, -60.0, -34.0, -14.0),   # hind launch / eyes locked on prey
        3: (218.0, 54.0, 144.0, 68.0, 180.0, -70.0, -52.0, -18.0),   # PEAK AIRBORNE BOUND!
        4: (196.0, 42.0, 138.0, 54.0, 174.0, -82.0, -64.0, -28.0),   # front splayed-claw slam
        5: (178.0, 34.0, 130.0, 46.0, 166.0, -86.0, -68.0, -36.0),   # front compression / lowest predatory stalk
        6: (162.0, 44.0, 124.0, 56.0, 160.0, -82.0, -60.0, -34.0),   # front ground-tear & recoil
        7: (150.0, 52.0, 118.0, 64.0, 154.0, -80.0, -56.0, -32.0),   # tightest coil before hind strike
    }

    def exact_quad_elbow(p_sh, p_hand, L1, L2, side_sign, out_bias=0.28):
        """2-bone elbow cue for a quadruped front limb: points cleanly backward (-Z) and
        slightly upward (+Y) + outward (side_sign * out_bias) like a bear/wolf/wendigo elbow."""
        v = np.asarray(p_hand, dtype=float) - np.asarray(p_sh, dtype=float)
        dist = float(np.linalg.norm(v))
        max_d = (L1 + L2) - 4.0
        if dist > max_d:
            v = v * (max_d / dist)
            dist = max_d
        u = v / max(dist, 1e-6)
        a = (L1 * L1 - L2 * L2 + dist * dist) / (2.0 * max(dist, 1e-6))
        h = math.sqrt(max(0.0, L1 * L1 - a * a))
        pref = np.array([side_sign * out_bias, 0.25, -1.0], dtype=float)
        bend = pref - np.dot(pref, u) * u
        bn = float(np.linalg.norm(bend))
        if bn < 1e-6:
            bend = np.array([side_sign, 0.0, 0.0], dtype=float)
        else:
            bend = bend / bn
        return np.asarray(p_sh, dtype=float) + a * u + h * bend

    def sparse_targets(frame, exact_shoulders=None):
        idx = KEY_FRAMES.index(frame)
        u = frame / float(CYCLE_FRAMES)
        ang = 2.0 * math.pi * u

        py, ndy, ndz, hdy, hdz, pdy, cdy, hdiry = SPINE_TABLE[idx]
        pz = STRIDE_CM * u
        # Subtle organic asymmetric roll from the staggered half-bound
        px = 5.0 * math.sin(ang)

        p_pelvis = np.array([px, py, pz], dtype=float)
        p_neck = np.array([px * 0.4, py + ndy, pz + ndz], dtype=float)
        p_head = np.array([px * 0.2, py + hdy, pz + hdz], dtype=float)

        p_lf, p_lt, p_ltd = sprint_hind_foot(idx, +1.0, l_foot_r[0], l_foot_r[1], l_toe_off, l_heel_off, l_toe_dir_off)
        p_rf, p_rt, p_rtd = sprint_hind_foot(idx, -1.0, r_foot_r[0], r_foot_r[1], r_toe_off, r_heel_off, r_toe_dir_off)

        p_lh, p_lhd, p_lha = sprint_front_hand(idx, +1.0, l_hand_dir_off, l_hand_add_off)
        p_rh, p_rhd, p_rha = sprint_front_hand(idx, -1.0, r_hand_dir_off, r_hand_add_off)

        d_pelvis = p_pelvis + np.array([0.0, pdy, 100.0], dtype=float)
        d_chest = p_pelvis + np.array([0.0, cdy, 100.0], dtype=float)
        # Stag skull pitched down so the massive antlers point forward like lances to gore the player!
        d_head = p_head + np.array([0.0, hdiry, 100.0], dtype=float)

        if exact_shoulders is not None and frame in exact_shoulders:
            l_sh, r_sh = exact_shoulders[frame]
        else:
            l_sh = np.array([80.0, py + ndy - 12.0, pz + ndz - 12.0], dtype=float)
            r_sh = np.array([-80.0, py + ndy - 12.0, pz + ndz - 12.0], dtype=float)

        # Guarantee arm never exceeds 96% of L1+L2 (prevents straight-arm flip during catch/reach)
        for p_hand, p_hd, p_ha, p_sh, max_len in (
            (p_lh, p_lhd, p_lha, l_sh, 0.96 * (l_arm_len + l_fore_len)),
            (p_rh, p_rhd, p_rha, r_sh, 0.96 * (r_arm_len + r_fore_len)),
        ):
            v = p_hand - p_sh
            d = float(np.linalg.norm(v))
            if d > max_len:
                delta = (p_sh + v * (max_len / d)) - p_hand
                p_hand[:] += delta
                p_hd[:] += delta
                p_ha[:] += delta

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
            ap_eid["left_hand_MainPoint"]: p_lh,
            ap_eid["left_hand_DirectionPoint"]: p_lhd,
            ap_eid["left_hand_AdditionalPoint"]: p_lha,
            ap_eid["right_hand_MainPoint"]: p_rh,
            ap_eid["right_hand_DirectionPoint"]: p_rhd,
            ap_eid["right_hand_AdditionalPoint"]: p_rha,
            dir_eid["direction_controller_pelvis"]: d_pelvis,
            dir_eid["direction_controller_chest"]: d_chest,
            dir_eid["direction_controller_head"]: d_head,
        }

        if exact_shoulders is not None:
            targets[ap_eid["left_forearm_MainPoint"]] = exact_quad_elbow(
                l_sh, p_lh, l_arm_len, l_fore_len, +1.0, out_bias=elbow_bias_x
            )
            targets[ap_eid["right_forearm_MainPoint"]] = exact_quad_elbow(
                r_sh, p_rh, r_arm_len, r_fore_len, -1.0, out_bias=elbow_bias_x
            )

        return targets

    solve_frames = KEY_FRAMES[:-1]
    driver_eid = ap_eid["body_MainPoint"]

    strat1 = csc.domain.Strategy(scene, "Leshy v2 Sprint AutoPosing pass 1")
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
    strat2 = csc.domain.Strategy(scene, "Leshy v2 Sprint AutoPosing pass 2 exact elbows")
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


def _rot_from_x_then_z(rx_deg, rz_deg):
    """Build a `csc.math.Rotation` for R = Rx(rx_deg) @ Rz(rz_deg).
    NOTE: `csc.math.Quaternion` uses `(w, x, y, z)` constructor order!"""
    hx = 0.5 * math.radians(rx_deg)
    hz = 0.5 * math.radians(rz_deg)
    cx, sx = math.cos(hx), math.sin(hx)
    cz, sz = math.cos(hz), math.sin(hz)
    # Quaternion product qx * qz where qx=(cx,sx,0,0), qz=(cz,0,0,sz)
    w = cx * cz
    x = sx * cz
    y = -sx * sz
    z = cx * sz
    return csc.math.Rotation.from_quaternion(csc.math.Quaternion(w, x, y, z))


def apply_claw_and_loincloth_secondary(scene):
    """After AutoPhysics snap, add looping predator claw splay/rake on the 6 child
    claw joints (`*_claw_front`, `*_claw_back`, `*_thumb`) and trailing swing on
    `moss_loincloth`. Splays the curved C-claws and thumb open along the ground on
    forelimb catch (`u ~ 0.45..0.55`) so palm + splayed claws ride cleanly above Y=0
    with zero floor stabbing, then curls into a ground-tearing rake on push-off."""
    ps = pycsc.wrap(scene)
    mv = scene.model_viewer()

    def _apply(p):
        for f in range(0, TOTAL_FRAMES + 1):
            u = (f % CYCLE_FRAMES) / float(CYCLE_FRAMES)
            ang = 2.0 * math.pi * u
            # Peaks +1.0 just before/at forelimb catch (u ~ 0.46: splayed wide open),
            # troughs -1.0 during recoil/push-off (raking curl).
            open_amt = math.cos(ang - 2.9)
            for side, s in (("left", 1.0), ("right", -1.0)):
                # (joint_name, deg_up, deg_fan)
                # deg_up > 0 lifts/opens claw along hand back (+X left / -X right);
                # deg_fan < 0 fans medial (+Z), deg_fan > 0 fans lateral (-Z) on both sides.
                specs = (
                    (f"{side}_claw_front", +4.0 + 10.0 * open_amt, -4.0 - 4.0 * open_amt),
                    (f"{side}_claw_back",  +2.0 + 10.0 * open_amt, +16.0 + 6.0 * open_amt),
                    (f"{side}_thumb",     +20.0 +  6.0 * open_amt, -24.0 - 6.0 * open_amt),
                )
                for jname, deg_up, deg_fan in specs:
                    objs = mv.get_objects(jname)
                    if not objs:
                        continue
                    rot = _rot_from_x_then_z(deg_fan, s * deg_up)
                    p.wrap(objs[0]).Transform.local_rotation.set(rot, frames=f)

            # Gentle trailing swing on moss_loincloth (streams back cleanly beneath horizontal belly)
            loin = mv.get_objects("moss_loincloth")
            if loin:
                rx_deg = 3.0 + 15.0 * math.cos(ang)
                rot = _rot_from_x_then_z(rx_deg, 0.0)
                p.wrap(loin[0]).Transform.local_rotation.set(rot, frames=f)

    return bool(ps.edit("Apply sprint claw splay/rake and loincloth trail", _apply))
