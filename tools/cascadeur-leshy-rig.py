"""
cascadeur-leshy-rig.py

Builds the 33-bone Leshy's rig in the current tab, after its model was imported there (B-224):

    node tools/cascadeur.js scene '{"action":"new"}'
    node tools/cascadeur.js import_export '{"action":"import_model","path":"<repo>/art/blockbench/mobs/leshy_v2.cascadeur.glb","enter_rig_mode":true}'
    node tools/cascadeur.js py tools/cascadeur-leshy-rig.py '{"profile":"quadruped_sprint"}'

Gives the names and rest places of every AutoPosing point, which the move generators' tables are written against.
"""

import importlib
import os
import sys

TOOLS = os.path.dirname(__file__)
ROOT = os.path.dirname(TOOLS)
if TOOLS not in sys.path:
    sys.path.insert(0, TOOLS)
rig_mod = importlib.import_module("cascadeur-minecraft-rig")
importlib.reload(rig_mod)

built = rig_mod.build_minecraft_biped_rig(
    scene, view_scene, app,
    qrig_path=f"{ROOT}/art/blockbench/mobs/leshy_v2.cascadeur.qrigcasc",
    texture_path=f"{ROOT}/minecraft/kubejs/assets/faetouched/textures/entity/leshy.png",
    arms_down=True,
    profile=ARGS.get("profile", "quadruped_sprint"),
)
_mv = scene.model_viewer()
_bv = _mv.behaviour_viewer()
_dv = _mv.data_viewer()
rest = {}
for oid in _mv.get_objects():
    if not _bv.get_behaviour_by_name(oid, "AutoPosingLink").is_null():
        v = _dv.get_data_value(_bv.get_behaviour_data(_bv.get_behaviour_by_name(oid, "Transform"), "global_position"), 0)
        rest[_mv.get_object_name(oid)] = [round(float(v[i]), 1) for i in range(3)]
result = {"built": built, "points": len(rest), "rest": rest}
