"""
cascadeur-minecraft-rig.py

Reusable Cascadeur 2026.3+ rig builder & AutoPosing/AutoPhysics helpers for
blocky Minecraft GeckoLib biped mobs (Faetouched "Test C" calibrated workflow).

Run inside Cascadeur via MCP `run_python`:

    import sys
    sys.path.insert(0, r"C:\\Users\\Ace\\AppData\\Roaming\\PrismLauncher\\instances\\Faetouched\\tools")
    import importlib
    rig_mod = importlib.import_module("cascadeur-minecraft-rig")

    rig_mod.build_minecraft_biped_rig(
        scene, view_scene, app,
        qrig_path=r"...\\art\\blockbench\\mobs\\<mob>.cascadeur.qrigcasc",
        texture_path="C:/.../minecraft/kubejs/assets/faetouched/textures/entity/<mob>.png",
    )

Key calibrations baked in (settled on Leshy boss, 2026-12-16):
  1. Arms-down elbow hinge orientation: overrides Biped's T-pose UP plane normal
     with LEFT/RIGHT + BipedSettings(hinge_arm_direction=3, hinge_leg_direction=3)
     so rest LimbDir points straight -Z instead of twisting arms 63 deg outward.
  2. Corrected Z-axis AngleConstraints (in Cascadeur RigidBody space, X = flexion/
     extension swing, Y = sideways abduction, Z = longitudinal axial twist):
       - Clavicles: [-6, -6, -6] .. [6, 6, 6] (paired with 88%-width stub clavicles)
       - Arms:      [-110, -40, -6] .. [110, 40, 6]
       - Forearms:  [-150/-30, -5, -8] .. [30/150, 5, 8]
       - Spine:     [-25, -20, -15] .. [25, 20, 15]
  3. Split Secondary Motion looseness:
       - Clavicles: LB=95, Damping=45 (locked-in timber sockets)
       - Upper arms + forearm_AdditionalPoint (twist plane): LB=20, Damping=25, Muscle=8
       - Forearms (MainPoint) + Hands: LB=5, Damping=6, Muscle=3 (heavy reactive pendulum swing)
  4. Exact-length sagittal 2-bone elbow helper (`exact_elbow`) for sparse AutoPosing
     keyframes so elbows never tuck behind the spine and flip LimbDir across zero.
"""

import copy
import json
import math
import types
import numpy as np
import csc
import pycsc
import rig_mode.off as rm_off
from prototypes.rigs.qrt.biped import Biped, BipedData, BipedSettings, constants as biped_consts
from prototypes.rigs.qrt.biped.constants import NodeName
from prototypes.rigs._rigs import RigDirection
from prototypes.qrt_prototypes.struct import PhysicsValues


# Settled "Test C" defaults for heavy blocky Minecraft bipeds
DEFAULT_CLAVICLE_PHYS = {
    "Damping": 45.0,
    "Muscle Stiffness": 100.0,
    "Local Blending": 95.0,
    "Collision Radius": 13.0,
    "Local Stiffness": 9.0,
    "Min Angle Constraint": [-6, -6, -6],
    "Max Angle Constraint": [6, 6, 6],
}

DEFAULT_ARM_PHYS = {
    "Damping": 25.0,
    "Muscle Stiffness": 8.0,
    "Penetration Stiffness": 0.0,
    "Local Stiffness": 4.0,
    "Separation Stiffness": 25.0,
    "Local Blending": 20.0,
    "Min Angle Constraint": [-110, -40, -6],
    "Max Angle Constraint": [110, 40, 6],
}

DEFAULT_FOREARM_L_PHYS = {
    "Damping": 6.0,
    "Muscle Stiffness": 3.0,
    "Penetration Stiffness": 0.0,
    "Local Stiffness": 0.0,
    "Separation Stiffness": 5.0,
    "Local Blending": 5.0,
    "Min Angle Constraint": [-150, -5, -8],
    "Max Angle Constraint": [30, 5, 8],
}

DEFAULT_FOREARM_R_PHYS = {
    **DEFAULT_FOREARM_L_PHYS,
    "Min Angle Constraint": [-30, -5, -8],
    "Max Angle Constraint": [150, 5, 8],
}

DEFAULT_FOREARM_ADD_SM = {
    "Local Blending": 20.0,
    "Damping": 25.0,
}

DEFAULT_HAND_PHYS = {
    "Damping": 6.0,
    "Muscle Stiffness": 3.0,
    "Local Blending": 5.0,
    "Local Stiffness": 9.0,
    "Min Angle Constraint": [-90, -60, -90],
    "Max Angle Constraint": [90, 60, 90],
}

DEFAULT_TRUNK_PHYS = {
    "Damping": 10.0,
    "Muscle Stiffness": 100.0,
    "Separation Stiffness": 10.0,
    "Local Blending": 100.0,
    "Collision Radius": 13.0,
    "Local Stiffness": 9.0,
    "Sphere Parametrization": False,
    "Min Angle Constraint": [-25, -20, -15],
    "Max Angle Constraint": [25, 20, 15],
}

# Reusable rig calibration profiles for different locomotion modes on the same skeleton
RIG_PROFILES = {
    "walk": {},  # Settled Test C heavy-pendulum defaults above
    "jog": {
        "clavicle_phys": {
            "Damping": 40.0,
            "Local Blending": 90.0,
            "Min Angle Constraint": [-10, -10, -8],
            "Max Angle Constraint": [10, 10, 8],
        },
        "arm_phys": {
            "Damping": 22.0,
            "Muscle Stiffness": 25.0,
            "Local Stiffness": 6.0,
            "Local Blending": 45.0,
            "Min Angle Constraint": [-120, -40, -10],
            "Max Angle Constraint": [120, 40, 10],
        },
        "forearm_l_phys": {
            "Damping": 16.0,
            "Muscle Stiffness": 18.0,
            "Local Blending": 30.0,
            "Min Angle Constraint": [-150, -8, -12],
            "Max Angle Constraint": [30, 8, 12],
        },
        "forearm_r_phys": {
            "Damping": 16.0,
            "Muscle Stiffness": 18.0,
            "Local Blending": 30.0,
            "Min Angle Constraint": [-30, -8, -12],
            "Max Angle Constraint": [150, 8, 12],
        },
        "forearm_add_sm": {
            "Local Blending": 40.0,
            "Damping": 25.0,
        },
        "hand_phys": {
            "Damping": 16.0,
            "Muscle Stiffness": 20.0,
            "Local Blending": 35.0,
        },
        "trunk_phys": {
            "Damping": 12.0,
            "Local Blending": 95.0,
            "Min Angle Constraint": [-30, -22, -18],
            "Max Angle Constraint": [30, 22, 18],
        },
    },
    "quadruped_sprint": {
        "clavicle_phys": {
            "Damping": 35.0,
            "Local Blending": 85.0,
            "Min Angle Constraint": [-22, -18, -15],
            "Max Angle Constraint": [22, 18, 15],
        },
        "arm_phys": {
            "Damping": 25.0,
            "Muscle Stiffness": 70.0,
            "Local Stiffness": 8.0,
            "Local Blending": 80.0,
            "Min Angle Constraint": [-150, -50, -40],
            "Max Angle Constraint": [150, 50, 40],
        },
        "forearm_l_phys": {
            "Damping": 25.0,
            "Muscle Stiffness": 70.0,
            "Local Blending": 80.0,
            "Min Angle Constraint": [-150, -20, -75],
            "Max Angle Constraint": [30, 20, 75],
        },
        "forearm_r_phys": {
            "Damping": 25.0,
            "Muscle Stiffness": 70.0,
            "Local Blending": 80.0,
            "Min Angle Constraint": [-30, -20, -75],
            "Max Angle Constraint": [150, 20, 75],
        },
        "forearm_add_sm": {
            "Local Blending": 80.0,
            "Damping": 25.0,
        },
        "hand_phys": {
            "Damping": 30.0,
            "Muscle Stiffness": 85.0,
            "Local Blending": 90.0,
            "Min Angle Constraint": [-110, -60, -90],
            "Max Angle Constraint": [110, 60, 90],
        },
        "trunk_phys": {
            "Damping": 12.0,
            "Local Blending": 90.0,
            "Min Angle Constraint": [-40, -25, -20],
            "Max Angle Constraint": [40, 25, 20],
        },
    },
}


def build_minecraft_biped_rig(
    scene,
    view_scene,
    app,
    qrig_path,
    texture_path=None,
    arms_down=True,
    attach_autoposing=True,
    profile="walk",
    clavicle_phys=None,
    arm_phys=None,
    forearm_l_phys=None,
    forearm_r_phys=None,
    forearm_add_sm=None,
    hand_phys=None,
    trunk_phys=None,
):
    """Build a calibrated MinecraftBiped rig from a .qrigcasc template, exit Rig mode
    silently, attach neural AutoPosing, and optionally bind the entity PNG texture.

    `profile` selects preset Secondary Motion & AngleConstraints tuning:
      - "walk" (default): settled Test C heavy-pendulum walk calibration
      - "jog": athletic hunched run with tighter bent-arm pumping stiffness
      - "quadruped_sprint": weight-bearing arms/hands, dynamic spine coil/stretch, wide reach
    """
    if profile not in RIG_PROFILES:
        raise ValueError(f"Unknown rig profile '{profile}'; expected one of {sorted(RIG_PROFILES)}")
    prof = RIG_PROFILES[profile]

    cal_consts = types.SimpleNamespace(
        **{k: getattr(biped_consts, k) for k in dir(biped_consts) if not k.startswith("__")}
    )

    if arms_down:
        cal_hinge_nodes = dict(biped_consts.hinge_nodes)
        cal_hinge_nodes[NodeName.FOREARM_L] = (NodeName.ARM_L, NodeName.HAND_L, RigDirection.LEFT, 1, True, 0.999)
        cal_hinge_nodes[NodeName.FOREARM_R] = (NodeName.ARM_R, NodeName.HAND_R, RigDirection.RIGHT, 1, True, 0.999)
        cal_consts.hinge_nodes = cal_hinge_nodes

    cal_phys = copy.deepcopy(biped_consts.physics_table)

    clav_cfg = {**DEFAULT_CLAVICLE_PHYS, **prof.get("clavicle_phys", {}), **(clavicle_phys or {})}
    for clav in (NodeName.CLAVICLE_L, NodeName.CLAVICLE_R):
        cal_phys[clav] = PhysicsValues(dict(clav_cfg), {}, {"Fulcrum State": 2, "Local Stiffness": 9.0})

    arm_cfg = {**DEFAULT_ARM_PHYS, **prof.get("arm_phys", {}), **(arm_phys or {})}
    for arm in (NodeName.ARM_L, NodeName.ARM_R):
        cal_phys[arm] = PhysicsValues(dict(arm_cfg), {}, {"Fulcrum State": 2})

    fadd_cfg = {**DEFAULT_FOREARM_ADD_SM, **prof.get("forearm_add_sm", {}), **(forearm_add_sm or {})}
    fl_cfg = {**DEFAULT_FOREARM_L_PHYS, **prof.get("forearm_l_phys", {}), **(forearm_l_phys or {})}
    fr_cfg = {**DEFAULT_FOREARM_R_PHYS, **prof.get("forearm_r_phys", {}), **(forearm_r_phys or {})}
    cal_phys[NodeName.FOREARM_L] = PhysicsValues(fl_cfg, {}, {"Fulcrum State": 2, **fadd_cfg})
    cal_phys[NodeName.FOREARM_R] = PhysicsValues(fr_cfg, {}, {"Fulcrum State": 2, **fadd_cfg})

    hand_cfg = {**DEFAULT_HAND_PHYS, **prof.get("hand_phys", {}), **(hand_phys or {})}
    for hand in (NodeName.HAND_L, NodeName.HAND_R):
        cal_phys[hand] = PhysicsValues(dict(hand_cfg), {"Local Stiffness": 9.0}, {"Local Stiffness": 9.0})

    trunk_cfg = {**DEFAULT_TRUNK_PHYS, **prof.get("trunk_phys", {}), **(trunk_phys or {})}
    for trunk in (NodeName.STOMACH, NodeName.CHEST):
        cal_phys[trunk] = PhysicsValues(dict(trunk_cfg), {}, {"Fulcrum State": 2, "Local Stiffness": 0.0})

    cal_consts.physics_table = cal_phys

    class MinecraftBiped(Biped):
        def _get_constants(self):
            return cal_consts

    py_scene = pycsc.wrap(scene)
    joints = {j.object.name: j.object for j in py_scene.get_behaviours("Joint")}
    template = json.load(open(qrig_path, encoding="utf-8"))
    node_joints = {}
    for tab in template["Document"]:
        for sec in tab["Sections"]:
            for bone in sec["Names"]:
                node_joints[NodeName(bone["Bone name"])] = joints[bone["Joint name"]]

    settings = BipedSettings(
        hinge_leg_direction=3,
        hinge_arm_direction=3 if arms_down else 0,
        create_layers=False,
        replace_existing=True,
        align_pelvis=False,
        spline_ik=False,
    )
    quick_rig = MinecraftBiped("", py_scene, BipedData(settings, node_joints), 10.0, 5.0, [0.0, 0.5, 0.0])
    quick_rig.pre_process()
    errs = list(quick_rig.get_preprocess_errors())
    warns = list(quick_rig.get_preprocess_warnings())
    if errs:
        raise RuntimeError(f"Quick rig preprocess errors: {errs}")

    def create(_):
        quick_rig.process()
        quick_rig.post_process()

    if not py_scene.edit("Create calibrated MinecraftBiped rig", create):
        raise RuntimeError("MinecraftBiped rig creation failed")

    # Exit Rig mode cleanly (generates final controllers)
    rm_off.run(scene, True, True)

    ps = pycsc.wrap(scene)

    # Explicitly tune forearm_AdditionalPoint SecondaryMotion (shared twist plane for upper+lower arm)
    def tune_fadd(p):
        mv = scene.model_viewer()
        for oname in ("left_forearm_AdditionalPoint", "right_forearm_AdditionalPoint"):
            objs = mv.get_objects(oname)
            if not objs:
                continue
            sm = p.wrap(objs[0]).get_behaviour("SecondaryMotion")
            if sm is not None:
                if "Local Blending" in fadd_cfg:
                    sm.local_blending.set(float(fadd_cfg["Local Blending"]))
                if "Damping" in fadd_cfg:
                    sm.damping.set(float(fadd_cfg["Damping"]))

    ps.edit("Tune forearm_AdditionalPoint SecondaryMotion", tune_fadd)

    ok_ap = None
    if attach_autoposing:
        ok_ap = attach_autoposing_tool(scene, view_scene, app)

    ok_tex = None
    if texture_path:
        ok_tex = bind_entity_texture(scene, texture_path)

    return {"ok_ap": ok_ap, "ok_tex": ok_tex, "warns": warns, "profile": profile}


def attach_autoposing_tool(scene, view_scene, app, root_point="body_MainPoint"):
    """Attach Cascadeur's neural AutoPosing system to the active character rig."""
    ps = pycsc.wrap(scene)

    def _attach(p):
        mp = scene.model_viewer().get_objects(root_point)[0]
        p.sess.take_selector().select({p.wrap(mp)}, p.wrap(mp))
        ed = app.get_tools_manager().get_tool("AutoPosingTool").editor(view_scene)
        ed.add(p.sess.handle)
        p.sess.take_selector().select(set(), csc.model.ObjectId.null())

    return bool(ps.edit("Attach AutoPosing", _attach))


def bind_entity_texture(scene, texture_path):
    """Assign entity PNG texture with matte Minecraft roughness and always-on texture view."""
    tex_norm = str(texture_path).replace("\\", "/")
    ps = pycsc.wrap(scene)

    def _bind(p):
        for obj in p.get_scene_objects():
            mo = obj.get_behaviour("MeshObject")
            if mo is not None:
                mo.always_show_textures.set(True)
            mat = obj.get_behaviour("Material")
            if mat is not None:
                mat.base_color_map.set(tex_norm)
                mat.roughness.set(0.9)
                mat.metallic.set(0.0)

    return bool(ps.edit("Bind entity texture", _bind))


def exact_elbow(p_sh, p_hand, upper_len, fore_len, side_sign, out_bias=0.12):
    """Compute an exact-length 2-bone elbow position in the sagittal swing plane.

    Keeping elbow bone lengths exact prevents AutoPosing bone-stretch snaps, while
    aiming the elbow pole cleanly backward (-Z) with a small outward tilt
    (`side_sign * out_bias`, where left=+1, right=-1) prevents AutoPosing from
    tucking the elbow behind the spine and flipping LimbDir across zero.
    """
    v = np.asarray(p_hand, dtype=float) - np.asarray(p_sh, dtype=float)
    dist = float(np.linalg.norm(v))
    max_d = (float(upper_len) + float(fore_len)) - 1.5
    if dist > max_d:
        v = v * (max_d / dist)
        dist = max_d
    u = v / max(dist, 1e-6)
    a = (upper_len * upper_len - fore_len * fore_len + dist * dist) / (2.0 * max(dist, 1e-6))
    h = math.sqrt(max(0.0, upper_len * upper_len - a * a))
    pref = np.array([side_sign * out_bias, 0.0, -1.0], dtype=float)
    bend = pref - np.dot(pref, u) * u
    bn = float(np.linalg.norm(bend))
    if bn < 1e-6:
        bend = np.array([side_sign, 0.0, 0.0], dtype=float)
    else:
        bend = bend / bn
    return np.asarray(p_sh, dtype=float) + a * u + h * bend


def close_loop_frame(scene, src_frame, dst_frame, offset_xyz=(0.0, 0.0, 0.0)):
    """Copy all solved Point positions from `src_frame` to `dst_frame` (+ offset) in
    two passes so hinge `*_LimbDir` poles lock with < 0.1 deg loop delta."""
    mv = scene.model_viewer()
    bv = mv.behaviour_viewer()
    dv = mv.data_viewer()
    point_ids = {
        mv.get_object_name(o): o
        for o in mv.get_objects()
        if not bv.get_behaviour_by_name(o, "Point").is_null()
    }
    solved = {}
    for pname, oid in point_ids.items():
        tb = bv.get_behaviour_by_name(oid, "Transform")
        v = dv.get_data_value(bv.get_behaviour_data(tb, "global_position"), src_frame)
        solved[pname] = np.array([float(v[0]), float(v[1]), float(v[2])], dtype=float)

    shift = np.asarray(offset_xyz, dtype=float)
    ps = pycsc.wrap(scene)

    def _sync(p):
        for _ in range(2):
            for pname, pos in solved.items():
                p.wrap(point_ids[pname]).Transform.global_position.set(pos + shift, frames=dst_frame)
            p.su.run_update(None, dst_frame)

    return bool(ps.edit(f"Close loop frame {src_frame} -> {dst_frame}", _sync))


def tile_strides(scene, view_scene, cycle_frames, key_step, num_strides, stride_z_cm):
    """Tile a solved 1-stride AutoPosing cycle (`0..cycle_frames`) across `num_strides`
    with exact `+stride_z_cm` forward offsets per stride so AutoPhysics sees steady-state
    forward momentum. Call `timeline.set_range` + `keys.set` + `keys.interpolation` first."""
    total_frames = cycle_frames * num_strides
    mv = scene.model_viewer()
    bv = mv.behaviour_viewer()
    dv = mv.data_viewer()

    point_ids = {
        mv.get_object_name(o): o
        for o in mv.get_objects()
        if not bv.get_behaviour_by_name(o, "Point").is_null()
    }
    base_keys = list(range(0, cycle_frames, key_step))
    solved_base = {}
    for f in base_keys:
        solved_base[f] = {}
        for pname, oid in point_ids.items():
            tb = bv.get_behaviour_by_name(oid, "Transform")
            v = dv.get_data_value(bv.get_behaviour_data(tb, "global_position"), f)
            solved_base[f][pname] = np.array([float(v[0]), float(v[1]), float(v[2])], dtype=float)

    ps = pycsc.wrap(scene)

    def _tile(p):
        target_frames = list(range(cycle_frames + key_step, total_frames + 1, key_step))
        for _ in range(2):
            for f in target_frames:
                c_idx = f // cycle_frames
                local_f = f % cycle_frames
                shift = np.array([0.0, 0.0, c_idx * float(stride_z_cm)], dtype=float)
                for pname, pos in solved_base[local_f].items():
                    p.wrap(point_ids[pname]).Transform.global_position.set(pos + shift, frames=f)
                p.su.run_update(None, f)

    ok = bool(ps.edit(f"Tile {num_strides} strides (0..{total_frames})", _tile))
    b = view_scene.animation_boundary()
    b.first_frame = 0
    b.last_frame = total_frames
    b.first_visible_frame = 0
    b.last_visible_frame = total_frames
    return {"ok": ok, "frames": [0, total_frames]}
