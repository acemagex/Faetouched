"""
cascadeur-rig-audit.py

Automated per-frame animation health audit for Faetouched rigs inside Cascadeur.
Run inside Cascadeur via MCP `run_python`:

    exec(open(r"C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\instances\\Faetouched\\tools\\cascadeur-rig-audit.py", encoding="utf-8").read())

Checks EVERY frame in [first_frame, last_frame] (not just keyframes) for:
  1. Single-frame rotation jumps / 180-deg flips (default limit: 14 deg/frame).
  2. Shoulder socket dislocation relative to upper_body/chest rest offset (default limit: 8 cm).
  3. Wrist / hand local angle spikes (default limit: 40 deg total local rotation from rest).
  4. Neck & head extreme twist/exorcist spin (default limit: 45 deg total local rotation from rest).
  5. Arm axial twist snap / elbow-pole zero-crossing in chest space (default: > 4.5 deg/frame
     axial yaw velocity, or elbow `*_forearm_LimbDir` crossing X = 0 inward toward the spine;
     set `AUDIT_CHECK_ELBOW_FLIP = False` on clips where arm-crossing is intentional).
  6. Loop closure delta between first_frame and last_frame when `AUDIT_LOOP = True` (default limit: 1.5 deg).
  7. Floor penetration of foot/toe/heel joints below y = -3.0 cm.

Sets `result` dict with `"ok": True/False`, `"violations": [...]` and `"skipped": [...]`. A check that cannot
run because the rig names a joint differently is listed there, and `"ok"` is then False: nothing was checked.
"""

import math
import pycsc


def _audit_scene(
    scene,
    view_scene,
    *,
    is_loop=True,
    max_step_deg=14.0,
    max_shoulder_drift_cm=8.0,
    max_wrist_deg=40.0,
    max_neck_head_deg=45.0,
    max_arm_twist_step_deg=4.5,
    check_elbow_flip=True,
    max_loop_deg=1.5,
    min_foot_y_cm=-3.0,
    rest_shoulder_offsets=None,
):
    py_scene = pycsc.wrap(scene)
    mv = scene.model_viewer()
    name_to_oid = {mv.get_object_name(oid): oid for oid in mv.get_objects()}
    DEG = 180.0 / math.pi

    b = view_scene.animation_boundary()
    first_f = int(b.first_frame)
    last_f = int(b.last_frame)
    if last_f <= first_f:
        last_f = first_f

    def rot_angle_deg(r1, r2=None):
        q1 = r1.to_quaternion()
        if r2 is None:
            dot = abs(float(q1.w()))
        else:
            q2 = r2.to_quaternion()
            dot = abs(
                float(q1.x()) * float(q2.x())
                + float(q1.y()) * float(q2.y())
                + float(q1.z()) * float(q2.z())
                + float(q1.w()) * float(q2.w())
            )
        dot = max(-1.0, min(1.0, dot))
        return 2.0 * math.acos(dot) * DEG

    def euler_deg(r):
        e = r.to_euler_angles_x_y_z()
        return [round(float(e[0]) * DEG, 1), round(float(e[1]) * DEG, 1), round(float(e[2]) * DEG, 1)]

    # Collect all Joint objects in scene
    joints = {}
    for j in py_scene.get_behaviours("Joint"):
        joints[j.object.name] = j.object

    violations = []
    skipped = []
    joint_stats = {}

    for jname, jobj in sorted(joints.items()):
        rots = [jobj.Transform.local_rotation.get(f) for f in range(first_f, last_f + 1)]
        max_step = 0.0
        max_step_f = first_f
        max_total = 0.0
        max_total_f = first_f

        for idx, r in enumerate(rots):
            f = first_f + idx
            tot = rot_angle_deg(r)
            if tot > max_total:
                max_total = tot
                max_total_f = f
            if idx > 0:
                step = rot_angle_deg(rots[idx - 1], r)
                if step > max_step:
                    max_step = step
                    max_step_f = f

        loop_delta = rot_angle_deg(rots[0], rots[-1]) if (is_loop and len(rots) > 1) else 0.0

        joint_stats[jname] = {
            "max_local_deg": round(max_total, 1),
            "max_local_frame": max_total_f,
            "max_step_deg": round(max_step, 1),
            "max_step_frame": max_step_f,
            "loop_delta_deg": round(loop_delta, 2),
        }

        if max_step > max_step_deg:
            violations.append(
                f"{jname}: single-frame jump {max_step:.1f} deg at frame {max_step_f} (> {max_step_deg})"
            )
        if is_loop and loop_delta > max_loop_deg:
            violations.append(
                f"{jname}: loop seam {loop_delta:.1f} deg between frames {first_f} and {last_f} (> {max_loop_deg})"
            )
        if ("hand" in jname) and max_total > max_wrist_deg:
            violations.append(
                f"{jname}: wrist local rotation {max_total:.1f} deg at frame {max_total_f} (> {max_wrist_deg}); euler={euler_deg(rots[max_total_f - first_f])}"
            )
        if jname in ("neck", "head") and max_total > max_neck_head_deg:
            violations.append(
                f"{jname}: extreme local rotation {max_total:.1f} deg at frame {max_total_f} (> {max_neck_head_deg}); euler={euler_deg(rots[max_total_f - first_f])}"
            )

    if not any("hand" in j for j in joints):
        skipped.append("wrist: no joint with hand in its name")
    for jname in ("neck", "head"):
        if jname not in joints:
            skipped.append(f"extreme rotation: no joint named {jname}")

    # Shoulder socket drift check relative to upper_body (or chest)
    chest_name = "upper_body" if "upper_body" in joints else ("chest" if "chest" in joints else None)
    shoulder_drift = {}
    if not chest_name:
        skipped.append("shoulder drift, arm twist and elbow flip: no joint named upper_body or chest")
    if chest_name:
        ub = joints[chest_name]
        for arm_name in ("left_arm", "right_arm"):
            if arm_name not in joints:
                skipped.append(f"shoulder drift, arm twist and elbow flip: no joint named {arm_name}")
                continue
            arm = joints[arm_name]
            # Use provided rest offset or frame-0 local offset as baseline
            def local_pos_in_chest(f):
                ub_p = ub.Transform.global_position.get(f)
                ar_p = arm.Transform.global_position.get(f)
                d = [float(ar_p[i]) - float(ub_p[i]) for i in range(3)]
                m = ub.Transform.global_rotation.get(f).inverse().to_rotation_matrix()
                return [
                    float(m[0][0]) * d[0] + float(m[0][1]) * d[1] + float(m[0][2]) * d[2],
                    float(m[1][0]) * d[0] + float(m[1][1]) * d[1] + float(m[1][2]) * d[2],
                    float(m[2][0]) * d[0] + float(m[2][1]) * d[1] + float(m[2][2]) * d[2],
                ]

            ref = (rest_shoulder_offsets or {}).get(arm_name) or local_pos_in_chest(first_f)
            max_d = 0.0
            max_df = first_f
            for f in range(first_f, last_f + 1):
                lp = local_pos_in_chest(f)
                err = math.sqrt(sum((lp[i] - ref[i]) ** 2 for i in range(3)))
                if err > max_d:
                    max_d = err
                    max_df = f
            shoulder_drift[arm_name] = {"max_drift_cm": round(max_d, 2), "frame": max_df}
            if max_d > max_shoulder_drift_cm:
                violations.append(
                    f"{arm_name}: shoulder drifted {max_d:.1f} cm from chest socket at frame {max_df} (> {max_shoulder_drift_cm})"
                )

    # Arm axial twist velocity & elbow-pole zero-crossing check in chest space
    # Catches the blocky "bottle-cap" shoulder snap when AutoPosing flips an elbow inward.
    arm_twist = {}
    if chest_name:
        ub = joints[chest_name]
        bv = mv.behaviour_viewer()
        dv = mv.data_viewer()

        def _gpos_oid(oid, f):
            v = dv.get_data_value(bv.get_behaviour_data(bv.get_behaviour_by_name(oid, "Transform"), "global_position"), f)
            return (float(v[0]), float(v[1]), float(v[2]))

        for side in ("left", "right"):
            arm_name = f"{side}_arm"
            if arm_name not in joints:
                continue
            arm = joints[arm_name]
            ld_oid = name_to_oid.get(f"{side}_forearm_LimbDir")
            el_oid = name_to_oid.get(f"{side}_forearm_MainPoint")
            if check_elbow_flip and (ld_oid is None or el_oid is None):
                skipped.append(f"elbow flip: no {side}_forearm_LimbDir or {side}_forearm_MainPoint")

            yaws = []
            ld_xs = []
            max_yaw_step = 0.0
            max_yaw_step_f = first_f
            prev_yaw = None

            for f in range(first_f, last_f + 1):
                m_ch_inv = ub.Transform.global_rotation.get(f).inverse().to_rotation_matrix()
                m_arm = arm.Transform.global_rotation.get(f).to_rotation_matrix()
                # Column 2 of (R_ch^T * R_arm) gives arm forward axis in chest space -> atan2(x, z) is axial yaw
                c2x = (
                    float(m_ch_inv[0][0]) * float(m_arm[0][2])
                    + float(m_ch_inv[0][1]) * float(m_arm[1][2])
                    + float(m_ch_inv[0][2]) * float(m_arm[2][2])
                )
                c2z = (
                    float(m_ch_inv[2][0]) * float(m_arm[0][2])
                    + float(m_ch_inv[2][1]) * float(m_arm[1][2])
                    + float(m_ch_inv[2][2]) * float(m_arm[2][2])
                )
                yaw = math.atan2(c2x, c2z) * DEG
                yaws.append(yaw)
                if prev_yaw is not None:
                    dy = abs(yaw - prev_yaw)
                    if dy > 180.0:
                        dy = 360.0 - dy
                    if dy > max_yaw_step:
                        max_yaw_step = dy
                        max_yaw_step_f = f
                prev_yaw = yaw

                if ld_oid is not None and el_oid is not None:
                    lp = _gpos_oid(ld_oid, f)
                    ep = _gpos_oid(el_oid, f)
                    d = (lp[0] - ep[0], lp[1] - ep[1], lp[2] - ep[2])
                    ld_x = (
                        float(m_ch_inv[0][0]) * d[0]
                        + float(m_ch_inv[0][1]) * d[1]
                        + float(m_ch_inv[0][2]) * d[2]
                    )
                    ld_xs.append(ld_x)

            crossed_zero = bool(ld_xs and (min(ld_xs) < -2.0 and max(ld_xs) > 2.0))
            arm_twist[arm_name] = {
                "yaw_range_deg": [round(min(yaws), 1), round(max(yaws), 1)] if yaws else [0.0, 0.0],
                "yaw_span_deg": round(max(yaws) - min(yaws), 1) if yaws else 0.0,
                "max_yaw_step_deg": round(max_yaw_step, 2),
                "max_yaw_step_frame": max_yaw_step_f,
                "limbdir_x_range": [round(min(ld_xs), 1), round(max(ld_xs), 1)] if ld_xs else None,
                "elbow_crossed_zero": crossed_zero,
            }
            if max_yaw_step > max_arm_twist_step_deg:
                violations.append(
                    f"{arm_name}: axial shoulder twist snap {max_yaw_step:.2f} deg/frame at frame {max_yaw_step_f} (> {max_arm_twist_step_deg})"
                )
            if check_elbow_flip and crossed_zero:
                violations.append(
                    f"{arm_name}: elbow pole ({side}_forearm_LimbDir) crossed X=0 inward in chest space ({min(ld_xs):.1f} .. {max(ld_xs):.1f})"
                )

    # Floor penetration check on feet/toes
    min_foot_y = 9999.0
    min_foot_info = None
    for jname, jobj in joints.items():
        if "foot" in jname or "toe" in jname or "heel" in jname:
            for f in range(first_f, last_f + 1):
                y = float(jobj.Transform.global_position.get(f)[1])
                if y < min_foot_y:
                    min_foot_y = y
                    min_foot_info = (jname, f, round(y, 2))
    if min_foot_info is None:
        skipped.append("floor: no joint with foot, toe or heel in its name")
    if min_foot_info and min_foot_y < min_foot_y_cm:
        violations.append(
            f"{min_foot_info[0]}: dipped below floor y={min_foot_info[2]} cm at frame {min_foot_info[1]} (< {min_foot_y_cm})"
        )

    return {
        "ok": len(violations) == 0 and len(skipped) == 0,
        "frames": [first_f, last_f],
        "violation_count": len(violations),
        "violations": violations,
        "skipped": skipped,
        "shoulder_drift": shoulder_drift,
        "arm_twist": arm_twist,
        "min_foot_y": min_foot_info,
        "joints": {
            k: v
            for k, v in joint_stats.items()
            if k in (
                "body", "stomach", "upper_body", "neck", "head",
                "left_clavicle", "left_arm", "left_forearm", "left_hand",
                "right_clavicle", "right_arm", "right_forearm", "right_hand",
                "left_leg", "left_shin", "left_foot", "left_toe",
                "right_leg", "right_shin", "right_foot", "right_toe",
            )
        },
    }


if "scene" in globals() and "view_scene" in globals():
    result = _audit_scene(
        scene,
        view_scene,
        is_loop=globals().get("AUDIT_LOOP", True),
        max_step_deg=globals().get("AUDIT_MAX_STEP_DEG", 14.0),
        max_shoulder_drift_cm=globals().get("AUDIT_MAX_SHOULDER_DRIFT", 8.0),
        max_wrist_deg=globals().get("AUDIT_MAX_WRIST_DEG", 40.0),
        max_neck_head_deg=globals().get("AUDIT_MAX_NECK_HEAD_DEG", 45.0),
        max_arm_twist_step_deg=globals().get("AUDIT_MAX_ARM_TWIST_STEP", 4.5),
        check_elbow_flip=globals().get("AUDIT_CHECK_ELBOW_FLIP", True),
        rest_shoulder_offsets=globals().get("AUDIT_REST_SHOULDERS", None),
    )
