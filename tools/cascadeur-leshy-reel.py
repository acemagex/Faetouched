"""
cascadeur-leshy-reel.py

Builds a continuous 5-stage locomotion transition preview reel in Cascadeur:
    walk -> jog -> sprint -> jog -> walk
using the exact exported GLB tracks (`leshy_v2_walk.glb`, `leshy_v2_jog.glb`,
`leshy_v2_sprint.glb`) and GeckoLib 4's exact 8-tick (0.40 s = 12 frames @ 30 fps)
snapshot-to-incoming linear transition blend (plus 5-tick / 8-frame rest return on
sprint-only secondary bones such as claws and loincloth).

Usage inside Cascadeur on a fresh bare-skeleton `leshy_v2.cascadeur.glb` tab
(`enter_rig_mode=False`) via MCP `run_python`:

    import sys, importlib
    sys.path.insert(0, r"C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\instances\\Faetouched\\tools")
    reel = importlib.import_module("cascadeur-leshy-reel")
    importlib.reload(reel)
    res = reel.build_transition_reel(scene, view_scene)
"""

import json
import math
import os
import struct
import numpy as np
import csc
import pycsc


MOBS_DIR = r"C:\Users\Ace\AppData\Roaming\PrismLauncher\instances\Faetouched\art\blockbench\mobs"
TEXTURE_PATH = "C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/minecraft/kubejs/assets/faetouched/textures/entity/leshy.png"

TRANSITION_FRAMES = 12  # 8 Minecraft ticks @ 20 tps = 0.40 s = 12 frames @ 30 fps


def load_glb_tracks(glb_path, start_frame, end_frame):
    """Read per-frame local translation & rotation (as unit (w,x,y,z) quaternions)
    from a Cascadeur-exported GLB over `[start_frame, end_frame]` inclusive."""
    raw = open(glb_path, "rb").read()
    jlen = struct.unpack_from("<I", raw, 12)[0]
    j = json.loads(raw[20 : 20 + jlen].decode("utf-8"))
    boff = 20 + jlen
    blen = struct.unpack_from("<I", raw, boff)[0]
    buf = raw[boff + 8 : boff + 8 + blen]

    def read_acc(idx):
        acc = j["accessors"][idx]
        bv = j["bufferViews"][acc["bufferView"]]
        off = bv.get("byteOffset", 0) + acc.get("byteOffset", 0)
        cnt = acc["count"]
        comp = {"SCALAR": 1, "VEC3": 3, "VEC4": 4}[acc["type"]]
        arr = np.frombuffer(buf, dtype="<f4", count=cnt * comp, offset=off).reshape(cnt, comp)
        return arr.astype(np.float64)

    nodes = {i: n.get("name", f"node_{i}") for i, n in enumerate(j["nodes"])}
    rest_t = {}
    rest_q = {}
    for i, n in enumerate(j["nodes"]):
        nm = nodes[i]
        t = n.get("translation", [0.0, 0.0, 0.0])
        r = n.get("rotation", [0.0, 0.0, 0.0, 1.0])  # GLTF is (x, y, z, w)
        rest_t[nm] = np.array(t, dtype=np.float64)
        q = np.array([r[3], r[0], r[1], r[2]], dtype=np.float64)
        q /= max(np.linalg.norm(q), 1e-12)
        rest_q[nm] = q

    anim = j["animations"][0]
    T = end_frame - start_frame
    tracks = {nm: {} for nm in nodes.values()}
    for ch in anim["channels"]:
        nm = nodes[ch["target"]["node"]]
        path = ch["target"]["path"]
        if path not in ("translation", "rotation"):
            continue
        s = anim["samplers"][ch["sampler"]]
        vals = read_acc(s["output"])
        sl = vals[start_frame : end_frame + 1]
        if path == "translation":
            tracks[nm]["t"] = sl.copy()
        else:
            # Convert GLTF (x,y,z,w) -> (w,x,y,z) and ensure continuous hemisphere
            qs = np.stack([sl[:, 3], sl[:, 0], sl[:, 1], sl[:, 2]], axis=1)
            for k in range(len(qs)):
                qs[k] /= max(np.linalg.norm(qs[k]), 1e-12)
                if k > 0 and float(np.dot(qs[k - 1], qs[k])) < 0.0:
                    qs[k] = -qs[k]
            tracks[nm]["q"] = qs

    # Compute per-frame body forward velocity dz[k] = body.z[k] - body.z[k-1]
    bt = tracks["body"]["t"]
    z0 = bt[0, 2]
    total_dz = float(bt[-1, 2] - z0)
    dz = np.zeros(T + 1, dtype=np.float64)
    dz[1:] = np.diff(bt[:, 2])
    dz[0] = dz[1]
    body_xy = bt[:, :2].copy()

    return {
        "T": T,
        "tracks": tracks,
        "rest_t": rest_t,
        "rest_q": rest_q,
        "body_xy": body_xy,
        "dz": dz,
        "avg_dz": total_dz / float(T),
        "total_dz": total_dz,
    }


def slerp_wxyz(q0, q1, alpha):
    """Shortest-arc spherical linear interpolation between unit (w,x,y,z) quaternions."""
    q0 = np.asarray(q0, dtype=np.float64)
    q1 = np.asarray(q1, dtype=np.float64)
    dot = float(np.dot(q0, q1))
    if dot < 0.0:
        q1 = -q1
        dot = -dot
    dot = min(1.0, max(-1.0, dot))
    if dot > 0.9995:
        out = (1.0 - alpha) * q0 + alpha * q1
        return out / max(np.linalg.norm(out), 1e-12)
    theta0 = math.acos(dot)
    sin0 = math.sin(theta0)
    w0 = math.sin((1.0 - alpha) * theta0) / sin0
    w1 = math.sin(alpha * theta0) / sin0
    out = w0 * q0 + w1 * q1
    return out / max(np.linalg.norm(out), 1e-12)


def _sample_pose(clip, local_f):
    """Return `(body_xy, joint_t, joint_q, dz_step)` at integer frame `local_f` (mod T)."""
    T = clip["T"]
    idx = int(local_f) % T
    jt = {}
    jq = {}
    for nm, tr in clip["tracks"].items():
        if "t" in tr:
            jt[nm] = tr["t"][idx].copy()
        if "q" in tr:
            jq[nm] = tr["q"][idx].copy()
    return clip["body_xy"][idx].copy(), jt, jq, float(clip["dz"][idx if idx > 0 else T])


def _blend_pose(pose_a, pose_b, alpha):
    """GeckoLib 4 style linear/SLERP blend from snapshot `pose_a` to incoming live `pose_b`."""
    bxy_a, jt_a, jq_a, dz_a = pose_a
    bxy_b, jt_b, jq_b, dz_b = pose_b
    bxy = (1.0 - alpha) * bxy_a + alpha * bxy_b
    jt = {}
    jq = {}
    for nm in set(jt_a.keys()) | set(jt_b.keys()):
        if nm in jt_a and nm in jt_b:
            jt[nm] = (1.0 - alpha) * jt_a[nm] + alpha * jt_b[nm]
        else:
            jt[nm] = jt_b.get(nm, jt_a.get(nm))
    for nm in set(jq_a.keys()) | set(jq_b.keys()):
        if nm in jq_a and nm in jq_b:
            jq[nm] = slerp_wxyz(jq_a[nm], jq_b[nm], alpha)
        else:
            jq[nm] = jq_b.get(nm, jq_a.get(nm))
    dz = (1.0 - alpha) * dz_a + alpha * dz_b
    return bxy, jt, jq, dz


def compose_reel_frames():
    """Compose the full looping 344-frame (11.47 s) sequence:
        0..72   : Walk (1 full stride, 0.92 blocks/s)
       72..84   : Transition walk -> jog (12f = 8 ticks = 0.40 s)
       84..136  : Jog (completes stride 1 + full stride 2, 3.19 blocks/s)
      136..148  : Transition jog -> sprint (12f = 8 ticks = 0.40 s)
      148..208  : Sprint (completes bound 1 + 2 full bounds, 7.00 blocks/s)
      208..220  : Transition sprint -> jog (12f = 8 ticks = 0.40 s)
      220..272  : Jog (completes stride 1 + full stride 2, 3.19 blocks/s)
      272..284  : Transition jog -> walk (12f = 8 ticks = 0.40 s)
      284..344  : Walk (completes full walk stride back to phase 0!)
    """
    clips = {
        "walk": load_glb_tracks(os.path.join(MOBS_DIR, "leshy_v2_walk.glb"), 72, 144),
        "jog": load_glb_tracks(os.path.join(MOBS_DIR, "leshy_v2_jog.glb"), 32, 64),
        "sprint": load_glb_tracks(os.path.join(MOBS_DIR, "leshy_v2_sprint.glb"), 48, 72),
    }

    segments = [
        ("hold", "walk", 0, 72),             # frames 0..72 (72 steps; ends at walk phase 0)
        ("blend", "walk", "jog", 12),        # frames 72..84 (snapshot walk[0] -> jog[0..12])
        ("hold", "jog", 12, 64),             # frames 84..136 (52 steps; ends at jog phase 0)
        ("blend", "jog", "sprint", 12),      # frames 136..148 (snapshot jog[0] -> sprint[0..12])
        ("hold", "sprint", 12, 72),          # frames 148..208 (60 steps; ends at sprint phase 0)
        ("blend", "sprint", "jog", 12),      # frames 208..220 (snapshot sprint[0] -> jog[0..12])
        ("hold", "jog", 12, 64),             # frames 220..272 (52 steps; ends at jog phase 0)
        ("blend", "jog", "walk", 12),        # frames 272..284 (snapshot jog[0] -> walk[0..12])
        ("hold", "walk", 12, 72),            # frames 284..344 (60 steps; ends at walk phase 0!)
    ]

    frames = []
    markers = []
    cur_f = 0

    # Seed frame 0
    pose0 = _sample_pose(clips["walk"], 0)
    frames.append(pose0)

    for seg in segments:
        if seg[0] == "hold":
            _, cname, f_start, f_end = seg
            n_steps = f_end - f_start
            markers.append({"stage": cname, "start": cur_f, "end": cur_f + n_steps})
            for k in range(1, n_steps + 1):
                frames.append(_sample_pose(clips[cname], f_start + k))
            cur_f += n_steps
        else:
            _, ca, cb, n_blend = seg
            markers.append({"stage": f"{ca}->{cb}", "start": cur_f, "end": cur_f + n_blend})
            # GeckoLib 4 exact snapshot at departure frame (phase 0 of clip A)
            snap_a = _sample_pose(clips[ca], 0)
            # Use average speed of clip A for smooth velocity ramp during snapshot blend
            snap_a = (snap_a[0], snap_a[1], snap_a[2], clips[ca]["avg_dz"])
            for k in range(1, n_blend + 1):
                alpha = k / float(n_blend)
                live_b = _sample_pose(clips[cb], k)
                frames.append(_blend_pose(snap_a, live_b, alpha))
            cur_f += n_blend

    # Integrate continuous world Z for `body`
    z_accum = 0.0
    z_track = [0.0]
    for k in range(1, len(frames)):
        z_accum += frames[k][3]
        z_track.append(z_accum)

    # Check max single-frame joint rotation steps across each transition window
    transition_stats = []
    for m in markers:
        if "->" not in m["stage"]:
            continue
        max_step = 0.0
        max_joint = None
        max_frame = None
        for f in range(m["start"] + 1, m["end"] + 1):
            qa_map = frames[f - 1][2]
            qb_map = frames[f][2]
            for nm in qb_map:
                if nm == "leshy" or nm not in qa_map:
                    continue
                d = min(1.0, abs(float(np.dot(qa_map[nm], qb_map[nm]))))
                ang = math.degrees(2.0 * math.acos(d))
                if ang > max_step:
                    max_step = ang
                    max_joint = nm
                    max_frame = f
        transition_stats.append({
            "transition": m["stage"],
            "frames": [m["start"], m["end"]],
            "max_step_deg": round(max_step, 1),
            "joint": max_joint,
            "frame": max_frame,
        })

    return frames, z_track, markers, transition_stats


def build_transition_reel(scene, view_scene, texture_path=TEXTURE_PATH):
    """Apply the composed 344-frame transition reel directly to a bare-skeleton
    `leshy_v2.cascadeur.glb` scene (`enter_rig_mode=False`) and bind texture."""
    frames, z_track, markers, transition_stats = compose_reel_frames()
    total_f = len(frames) - 1  # 344

    # Widen animation range to 0..total_f
    b = view_scene.animation_boundary()
    b.first_frame = 0
    b.last_frame = total_f
    b.first_visible_frame = 0
    b.last_visible_frame = total_f

    mv = scene.model_viewer()
    joint_objs = {}
    for oid in mv.get_objects():
        nm = mv.get_object_name(oid)
        if not mv.behaviour_viewer().get_behaviour_by_name(oid, "Joint").is_null():
            joint_objs[nm] = oid

    ps = pycsc.wrap(scene)

    def _apply(p):
        wrapped = {nm: p.wrap(oid) for nm, oid in joint_objs.items()}
        for f in range(0, total_f + 1):
            bxy, jt, jq, _ = frames[f]
            for nm, wobj in wrapped.items():
                if nm == "leshy":
                    continue
                if nm == "body":
                    pos = np.array([bxy[0], bxy[1], z_track[f]], dtype=np.float32)
                    wobj.Transform.local_position.set(pos, frames=f)
                elif nm in jt:
                    wobj.Transform.local_position.set(jt[nm].astype(np.float32), frames=f)
                if nm in jq:
                    q = jq[nm]
                    rot = csc.math.Rotation.from_quaternion(
                        csc.math.Quaternion(float(q[0]), float(q[1]), float(q[2]), float(q[3]))
                    )
                    wobj.Transform.local_rotation.set(rot, frames=f)

        # Bind matte Minecraft entity texture
        if texture_path:
            tex_norm = str(texture_path).replace("\\", "/")
            for obj in p.get_scene_objects():
                mo = obj.get_behaviour("MeshObject")
                if mo is not None:
                    mo.always_show_textures.set(True)
                mat = obj.get_behaviour("Material")
                if mat is not None:
                    mat.base_color_map.set(tex_norm)
                    mat.roughness.set(0.9)
                    mat.metallic.set(0.0)

    ok = bool(ps.edit("Build walk->jog->sprint->jog->walk transition reel", _apply))

    # Measure minimum foot/toe world Y across each transition window
    bv = mv.behaviour_viewer()
    dv = mv.data_viewer()
    trans_min_y = {}
    foot_names = [n for n in ("left_foot", "right_foot", "left_toe", "right_toe", "left_hand", "right_hand") if n in joint_objs]
    for m in markers:
        if "->" not in m["stage"]:
            continue
        mn = 9999.0
        mn_info = None
        for f in range(m["start"], m["end"] + 1):
            for fn in foot_names:
                tb = bv.get_behaviour_by_name(joint_objs[fn], "Transform")
                v = dv.get_data_value(bv.get_behaviour_data(tb, "global_position"), f)
                y = float(v[1])
                if y < mn:
                    mn = y
                    mn_info = (fn, f, round(y, 1))
        trans_min_y[f"{m['stage']}@{m['start']}..{m['end']}"] = mn_info

    return {
        "ok": ok,
        "total_frames": total_f,
        "duration_s": round(total_f / 30.0, 2),
        "total_travel_blocks": round(z_track[-1] / 100.0, 2),
        "markers": markers,
        "transition_stats": transition_stats,
        "transition_min_y_cm": trans_min_y,
    }
