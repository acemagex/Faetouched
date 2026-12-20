"""
cascadeur-leshy-audit.py

Gate 1 for the Leshy's moves (B-224): the per-frame audit of tools/cascadeur-rig-audit.py over one clip's frames, with the limits
a fast move needs, and what that audit does not look at: how far a standing foot or hand slides, the sole under the floor, and whether feet
and hands are where the keys plant them.

    node tools/cascadeur.js py tools/cascadeur-leshy-audit.py '{"scene":"jump_level","frames":[24,69]}'

Limits, against the walk's defaults: 30 degrees a frame (14; the sprint has 24.0), the wrist 110 (40; a palm on the ground needs
97 to 100), neck and head 60 (45), the shoulder 10 cm (8). The audit's elbow and twist checks measure a turn about the arm as an
angle in the chest's level plane, which says nothing for an arm held out level or overhead (playbook, failure mode 12): here
the arm's real turn about its own axis between two frames is measured instead, at most 22 degrees.
"""

import importlib
import os
import sys

import numpy as np

TOOLS = os.path.dirname(__file__)
if TOOLS not in sys.path:
    sys.path.insert(0, TOOLS)
LIMITS = dict(max_step_deg=30.0, max_wrist_deg=110.0, max_neck_head_deg=60.0, max_shoulder_drift_cm=10.0)
TWIST, SLIDE, SINK, PLANT = 22.0, 4.0, -4.0, 10.0  # degrees a frame; cm; cm; cm

_audit = {"pycsc": importlib.import_module("pycsc"), "math": importlib.import_module("math")}
exec(compile(open(f"{TOOLS}/cascadeur-rig-audit.py", encoding="utf-8").read(), "audit", "exec"), _audit)


class Range:
    """Stands in for the view scene, so the audit looks at one clip's frames."""
    def __init__(self, first, last):
        self.first_frame, self.last_frame = first, last

    def animation_boundary(self):
        return self


first, last = ARGS["frames"]
r = _audit["_audit_scene"](scene, Range(first, last), is_loop=False, check_elbow_flip=False, max_arm_twist_step_deg=1e9,
                           rest_shoulder_offsets={"left_arm": [81.25, 68.75, 0.0], "right_arm": [-81.25, 68.75, 0.0]}, **LIMITS)
bad = list(r["violations"])

ps = _audit["pycsc"].wrap(scene)
joints = {j.object.name: j.object for j in ps.get_behaviours("Joint")}


def mats(name):
    out = []
    for f in range(last + 1):
        m = joints[name].Transform.global_rotation.get(f).to_rotation_matrix()
        out.append([[float(m[i][j]) for j in range(3)] for i in range(3)])
    return np.array(out)


def places(name):
    return np.array([[float(joints[name].Transform.global_position.get(f)[i]) for i in range(3)] for f in range(last + 1)])


twist = {}
for side in ("left", "right"):
    R, a, b = mats(f"{side}_arm"), places(f"{side}_arm"), places(f"{side}_forearm")
    most = (0.0, 0)
    for f in range(first + 1, last + 1):
        D = R[f] @ R[f - 1].T
        ang = np.degrees(np.arccos(np.clip((np.trace(D) - 1) / 2, -1, 1)))
        if ang < 0.01:
            continue
        axis = np.array([D[2, 1] - D[1, 2], D[0, 2] - D[2, 0], D[1, 0] - D[0, 1]])
        axis /= max(1e-9, np.linalg.norm(axis))
        along = (b[f] - a[f]) / np.linalg.norm(b[f] - a[f])
        t = abs(ang * float(axis @ along))
        if t > most[0]:
            most = (t, f)
    twist[side] = [round(float(most[0]), 1), most[1]]
    if most[0] > TWIST:
        bad.append(f"{side}_arm: turns {most[0]:.1f} degrees about itself at frame {most[1]}")

# the contact faces, in the bone's own rest axes: the sole's four corners and the palm's (cm from the joint)
FACES = {}
for side, s in (("left", 1.0), ("right", -1.0)):
    FACES[f"{side}_foot"] = [(s * x, -62.5, z) for x in (-25, 25) for z in (-50, 31.25)]
    FACES[f"{side}_hand"] = [(-s * 18.75, y, z) for y in (-31.25, 0.0) for z in (-18.75, 18.75)]
import runpy
moves = runpy.run_path(f"{TOOLS}/cascadeur-leshy-moves.py")
move = moves["SCENES"][ARGS["scene"]]()
# A scene whose physics flew off, or that never came down, can still move smoothly: hold it to what its keys plant.
missed = {}
solver = moves["Solver"](scene, view_scene, app)
for f, k in move["keys"].items():
    if first <= f <= last:
        for name, want in solver.planted(k).items():
            off = float(np.linalg.norm(places(name)[f] - want))
            missed[name] = max(missed.get(name, 0.0), round(off, 1))
            if off > PLANT:
                bad.append(f"{name}: {off:.1f} cm from where its key plants it, frame {f}")
stands, lowest = {}, {}
for name, pts in FACES.items():
    R, at = mats(name), places(name)
    world = np.array([[R[f] @ np.array(p) + at[f] for p in pts] for f in range(last + 1)])
    y = world[:, :, 1]
    y[:first] = 1e6
    lowest[name] = [round(float(y.min()), 1), int(y.min(axis=1).argmin())]
    if y.min() < SINK:
        bad.append(f"{name}: {y.min():.1f} cm under the ground at frame {y.min(axis=1).argmin()}")
    on, runs, f = y.max(axis=1) < 6.0, [], 0
    mid = world.mean(axis=1)
    while f <= last:
        if on[f]:
            g = f
            while g < last and on[g + 1]:
                g += 1
            if g - f >= 2:
                flat = mid[f:g + 1][:, [0, 2]]
                slip = float(max(np.linalg.norm(p - q) for p in flat for q in flat))
                runs.append([f, g, round(slip, 1)])
                if slip > SLIDE:
                    bad.append(f"{name}: slides {slip:.1f} cm while it stands, frames {f} to {g}")
            f = g
        f += 1
    stands[name] = runs
steps = sorted(((v["max_step_deg"], k, v["max_step_frame"]) for k, v in r["joints"].items()), reverse=True)[:8]
result = {"ok": not bad and not r["skipped"], "limits": {**LIMITS, "twist": TWIST, "slide": SLIDE, "sink": SINK}, "faults": bad, "skipped": r["skipped"],
          "fastest": steps, "shoulder_drift": r["shoulder_drift"], "twist": twist, "stands": stands, "planted_off": missed, "lowest": lowest,
          "wrist": [r["joints"]["left_hand"]["max_local_deg"], r["joints"]["right_hand"]["max_local_deg"]], "head": [r["joints"]["neck"]["max_local_deg"], r["joints"]["head"]["max_local_deg"]]}
