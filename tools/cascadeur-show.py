"""
cascadeur-show.py: the part of tools/cascadeur-show.js that runs inside Cascadeur. Sets every joint of the bare model on
every frame, from a file of { joint: [place, quaternion w x y z] }, each seen from its parent.
"""

import json

import csc
import numpy as np
import pycsc

with open(ARGS["frames"], encoding="utf-8") as handle:
    frames = json.load(handle)
ps = pycsc.wrap(scene)
joints = {j.object.name: j.object for j in ps.get_behaviours("Joint")}
lost = sorted(set(frames[0]) - set(joints))


def fill(p):
    for f, pose in enumerate(frames):
        for name, (at, q) in pose.items():
            joint = p.wrap(joints[name].id if hasattr(joints[name], "id") else joints[name])
            joint.Transform.local_position.set(np.array(at, dtype=np.float32), frames=f)
            joint.Transform.local_rotation.set(csc.math.Rotation.from_quaternion(csc.math.Quaternion(*[float(v) for v in q])), frames=f)
    for obj in p.get_scene_objects():
        mesh, material = obj.get_behaviour("MeshObject"), obj.get_behaviour("Material")
        if mesh is not None:
            mesh.always_show_textures.set(True)
        if material is not None:
            material.base_color_map.set(ARGS["texture"])
            material.roughness.set(0.9)
            material.metallic.set(0.0)


result = {"ok": not lost and bool(ps.edit("Show clips", fill)), "lost": lost, "frames": len(frames)}
if not result["ok"]:
    raise RuntimeError(str(result))
