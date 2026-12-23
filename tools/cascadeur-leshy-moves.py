"""
cascadeur-leshy-moves.py

The Leshy's one-off moves (B-224), as sparse AutoPosing key poses on the 33-bone rig. Unlike the walk, jog and sprint
these are no loops: each scene is one continuous piece of movement with real travel, so AutoPhysics sees real momentum,
and the clips are cut out of it afterwards.

    jump_level   a sprint stride, rear-back, coil, launch, flight, hands-first landing, a sprint stride out
    jump_stand   standing, a dip, the same rear-back, coil, launch and flight
    land_feet    the end of a flight, feet-first landing, recovery to standing
    gore         the sprint run on and on, goring eight times, each begun an eighth of a stride later than the last
    grab         standing, it grabs with the right hand, lifts, holds, throws; then grabs again and misses
    climb_2, climb_3   up a ledge two and three blocks high, hands first. Posed only: AutoPhysics knows no ground but the floor, so these
                 are not solved, and their gate is prototypes/leshy-moves/climb-gate.js
    carry        seven strides of the approved walk (tools/cascadeur-leshy-walk.py), from the fourth on with that hand held up; rig profile walk

In a tab with a fresh rig (tools/cascadeur-leshy-rig.py, profile quadruped_sprint):

    node tools/cascadeur.js py tools/cascadeur-leshy-moves.py '{"scene":"jump_level","step":"keys"}'
    node tools/cascadeur.js py tools/cascadeur-leshy-moves.py '{"scene":"jump_level","step":"pose"}'

then AutoPhysics as in knowledge/guides/cascadeur/posing-physics-and-export.md, and
    '{"scene":"jump_level","step":"claws"}'   the claws and the loincloth, after physics.snap
    '{"scene":"jump_level","step":"path"}'    the creature's own path and the clips' frames, for tools/mob-export.js

Centimetres, 30 frames a second, +z forward, +y up, the creature's left +x. 100 cm are a block; a game tick is 1.5 frames.
"""

import importlib
import json
import math
import os
import sys

import numpy as np

TOOLS = os.path.dirname(__file__)
if TOOLS not in sys.path:
    sys.path.insert(0, TOOLS)
sprint = importlib.import_module("cascadeur-leshy-sprint")
importlib.reload(sprint)
rig_mod = sprint.rig_mod

G = 980.0 / 900.0  # cm a frame, each frame: the scene's gravity
V = lambda *a: np.array(a, dtype=float)
unit = lambda v: np.asarray(v, dtype=float) / max(1e-9, float(np.linalg.norm(v)))


def facing(pitch, yaw=0.0):
    """Unit vector a body part faces along: pitch > 0 looks down, yaw > 0 turns to its left."""
    p, y = math.radians(pitch), math.radians(yaw)
    return V(math.sin(y) * math.cos(p), -math.sin(p), math.cos(y) * math.cos(p))


# ---- how a pose is written ------------------------------------------------------------------------------------------
# at      the pelvis (x, y, z)
# lean    degrees the line from pelvis to neck tips forward of upright; arch: the cm by which it is shortened (a bent back)
# hips, chest   degrees each faces down; twist: degrees the chest is turned to the left
# nod     degrees the line from neck to head tips forward; gaze: degrees the head faces down
# lf, rf  a foot: ("flat", x, z) | ("heel", x, z, deg) toes up | ("toe", x, z, deg) heel up over the standing toe |
#         ("air", x, y, z, deg) from the pelvis, deg > 0 toes down. z of a standing foot is its ankle's when flat
# lh, rh  a hand: (x, y, z, fingers, thumb) with the wrist from the pelvis | ("down", x, z, pitch, yaw) palm on the ground
# ground  the height of what it stands on; look: degrees the head is turned to the left

def P(at, lean, hips, chest, nod, gaze, lf, rf, lh, rh, arch=4.0, twist=0.0, ground=0.0, look=0.0):
    return dict(at=V(*at), lean=lean, hips=hips, chest=chest, nod=nod, gaze=gaze, lf=lf, rf=rf, lh=lh, rh=rh,
                arch=arch, twist=twist, ground=ground, look=look)


UPF = (0.10, 0.55, 0.80)     # claws up and forward
FWD = (0.05, 0.05, 1.0)
DOWNF = (0.0, -0.55, 0.85)
DOWN = (0.05, -0.95, 0.25)
BACKD = (0.05, -0.75, -0.55)
IN = (-1.0, 0.0, 0.0)        # thumb inward: the palm faces down when the claws point forward
INUP = (-0.8, 0.5, 0.0)


def sprint_pose(beat, z0, y=None, dip=0.0):
    """Beat 0..8 of the approved sprint, its stride starting at z0. y: another height for the pelvis; dip: the chest lower by this."""
    return dict(sprint=beat, z0=z0, y=y, dip=dip)


def rear_and_launch(t, z, lf_z, rf_z, off):
    """From the top of the rear-back to the hang in the air: the same for both jumps. t: the frame the rear is full."""
    L, R = lf_z, rf_z
    return {
        # full height: weight back on the haunches, chest open, claws high and wide, eyes on the target
        t: P((4, 208, z + 2), -13, -14, -20, 24, 6, ("flat", 52, L), ("flat", -52, R),
             (142, 205, 52, UPF, INUP), (-150, 178, 40, UPF, INUP), twist=-7),
        # it hangs there: the last of the swing goes into the claws
        t + 4: P((5, 214, z - 5), -17, -18, -24, 30, 9, ("flat", 52, L), ("flat", -52, R),
                 (150, 196, 56, (0.10, 0.25, 0.95), INUP), (-158, 174, 44, (0.10, 0.25, 0.95), INUP), twist=-9),
        # the arms come down first, in front and wide
        t + 7: P((4, 190, z - 1), 12, 6, 8, 40, 10, ("flat", 52, L), ("flat", -52, R),
                 (152, 92, 84, DOWNF, (-0.9, 0.3, 0)), (-156, 78, 74, DOWNF, (-0.9, 0.3, 0)), arch=8, twist=-5),
        # coiled: hips down and back, chest over the knees, arms swung down past them
        t + 11: P((1, 142, z + 14), 46, 34, 40, 58, 4, ("flat", 52, L), ("flat", -52, R),
                 (124, -14, 48, DOWN, IN), (-124, -18, 36, DOWN, IN), arch=14),
        # the drive: hips and chest go first, arms follow
        t + 14: P((0, 194, z + 72), 45, 34, 32, 52, 2, ("toe", 52, L, 18), ("toe", -52, R, 20),
                  (112, 28, 138, DOWNF, IN), (-112, 18, 122, DOWNF, IN), arch=6),
        # off the toes, one long line from the ankles to the claws
        t + off: P((0, 218, z + 116), 44, 34, 28, 46, -2, ("toe", 50, L + 2, 31), ("toe", -50, R + 2, 33),
                   (106, 92, 192, DOWNF, IN), (-106, 76, 182, DOWNF, IN), arch=2),
    }


def flight(keys, off, z1, vz, vy):
    """From lift-off to the hang: the same for both jumps, so either landing can follow either. Gives the pelvis's arc."""
    air = lambda t: (0, 218 + vy * t - 0.5 * G * t * t, z1 + vz * t)
    # the ankles leave with the body: easing out of their standing place they would be torn after it
    keys[off + 2] = P(air(2), 47, 38, 31, 50, -1, ("air", 49, -130, -86, 37), ("air", -49, -128, -100, 39),
                      (105, 108, 206, DOWNF, IN), (-105, 90, 196, DOWNF, IN), arch=1)
    keys[off + 6] = P(air(6), 53, 45, 37, 57, 2, ("air", 48, -118, -104, 47), ("air", -48, -106, -116, 51),
                      (104, 118, 220, FWD, IN), (-104, 96, 214, FWD, IN), arch=0)
    # the hang: stretched out, hind legs trailing
    keys[off + 11] = P(air(11), 61, 52, 46, 64, 6, ("air", 47, -84, -138, 62), ("air", -47, -70, -146, 66),
                       (112, 82, 238, FWD, IN), (-112, 62, 232, FWD, IN), arch=0, twist=3)
    keys[off + 18] = P(air(18), 66, 58, 54, 68, 12, ("air", 47, -82, -118, 52), ("air", -47, -66, -130, 56),
                       (114, 52, 236, DOWNF, IN), (-114, 34, 230, DOWNF, IN), arch=2, twist=2)
    return air


# ---- the level jump -------------------------------------------------------------------------------------------------

def jump_level():
    z0, REAR, OFF, AIR = 560.0, 34, 17, 30
    keys = {3 * b: sprint_pose(b, 0.0) for b in range(0, 7)}
    # the hind feet swing on past where the sprint would put them, and the chest is already coming up
    keys[21] = P((0, 160, 500), 60, 40, 30, 62, 14, ("air", 50, -84, 78, -14), ("air", -50, -84, 62, -14),
                 (112, -60, 62, DOWNF, IN), (-112, -44, 84, DOWNF, IN), arch=12)
    # both feet strike ahead of it and take the speed
    keys[24] = P((0, 168, z0), 47, 30, 22, 52, 10, ("heel", 52, z0 + 74, 13), ("heel", -52, z0 + 54, 13),
                 (116, 6, 96, DOWNF, IN), (-116, 22, 106, DOWNF, IN), arch=10)
    # the hips sink under the braking while the chest swings up
    keys[28] = P((2, 158, z0 + 56), 20, 12, 2, 38, 8, ("flat", 52, z0 + 74), ("flat", -52, z0 + 54),
                 (132, 98, 122, FWD, INUP), (-136, 104, 112, FWD, INUP), arch=8, twist=-3)
    keys.update(rear_and_launch(REAR, z0 + 66, z0 + 74, z0 + 54, OFF))
    off, z1 = REAR + OFF, z0 + 66 + 116
    vz = 560.0 / 24.0
    land_y, down = 196.0, off + AIR
    air = flight(keys, off, z1, vz, (land_y - 218 + 0.5 * G * AIR * AIR) / AIR)
    # reaching for the ground, hind legs drawn up
    keys[off + 25] = P(air(25), 70, 62, 60, 70, 16, ("air", 48, -70, -82, 34), ("air", -48, -58, -70, 26),
                       (106, -92, 206, DOWNF, IN), (-106, -100, 190, DOWNF, IN), arch=4)
    # the hands take it: the sprint's own catch, deeper and a little longer
    s = z1 + vz * AIR - 280.0
    keys[down] = sprint_pose(4, s)
    keys[down + 5] = sprint_pose(5, s, 156, 12)
    keys[down + 9] = sprint_pose(6, s, 138, 22)
    keys[down + 12] = sprint_pose(7, s, 143, 8)
    keys[down + 15] = sprint_pose(8, s)
    for b in range(1, 9):
        keys[down + 15 + 3 * b] = sprint_pose(b, s + 560.0)
    return dict(keys=keys, off=off, down=down, ground=0.0,
                clips={"jump": [24, off + 18], "land": [down - 10, down + 15]})


# ---- the jump from standing -----------------------------------------------------------------------------------------

def stand(z):
    return P((0, 260, z), 3, 0, 2, 18, 2, ("flat", 44, z), ("flat", -44, z),
             (110, -94, 30, DOWN, (0, 0.25, 1)), (-110, -94, 30, DOWN, (0, 0.25, 1)), arch=1)


def jump_stand():
    REAR, OFF, AIR = 22, 17, 30
    keys = {0: stand(0.0), 6: stand(0.0)}
    # a dip before it goes up
    keys[12] = P((2, 212, 6), 25, 16, 22, 40, 10, ("flat", 44, 0), ("flat", -44, 0),
                 (118, -50, 74, DOWN, (-0.4, 0.2, 1)), (-120, -44, 66, DOWN, (-0.4, 0.2, 1)), arch=8, twist=-4)
    keys[17] = P((3, 198, 2), 8, 2, 4, 32, 8, ("flat", 44, 0), ("flat", -44, 0),
                 (140, 66, 112, FWD, (-0.8, 0.3, 0.3)), (-144, 60, 102, FWD, (-0.8, 0.3, 0.3)), arch=6, twist=-5)
    rear = rear_and_launch(REAR, 0.0, 0.0, 0.0, OFF)
    for k in rear.values():  # it stands narrower than it brakes
        for f in ("lf", "rf"):
            k[f] = (k[f][0], math.copysign(44, k[f][1])) + k[f][2:]
    keys.update(rear)
    off = REAR + OFF
    air = flight(keys, off, 116.0, 560.0 / 24.0, 0.5 * G * AIR)
    keys[off + 24] = dict(keys[off + 18], at=V(*air(24)))
    return dict(keys=keys, off=off, down=off + AIR, ground=0.0, clips={"jump.stand": [6, off + 18]})


# ---- the landing on a ledge: the feet take it -----------------------------------------------------------------------
# On the scene's own floor, from just before the top of the arc. AutoPhysics knows no ground but the floor: over a ledge
# posed at 300 cm it flew on.

def land_feet():
    down, AIR = 24, 28
    vz, s = 14.0, 14.0 * 24
    vy = 0.5 * G * AIR
    air = lambda t: (0, 222 + vy * (t + AIR) - 0.5 * G * (t + AIR) ** 2, s + vz * t)  # t: frames to the ground, negative
    keys = {}
    # coming up over the edge, still long
    keys[0] = P(air(-24), 40, 30, 28, 46, 10, ("air", 46, -112, -62, 40), ("air", -46, -98, -76, 44),
                (112, 120, 190, FWD, IN), (-112, 100, 184, FWD, IN), arch=0, twist=3)
    # knees drawn up, chest over them
    keys[10] = P(air(-14), 32, 16, 28, 42, 22, ("air", 46, -92, 26, 4), ("air", -46, -80, 14, 6),
                 (132, 92, 130, FWD, INUP), (-132, 78, 124, FWD, INUP), arch=10, twist=3)
    # legs out for the ledge
    keys[18] = P(air(-6), 20, 4, 18, 36, 26, ("air", 48, -142, 46, -9), ("air", -48, -134, 34, -7),
                 (142, 70, 92, FWD, INUP), (-142, 60, 84, FWD, INUP), arch=8, twist=1)
    fl, fr = s + 46, s + 32
    flat = (("flat", 50, fl), ("flat", -50, fr))
    keys[down] = P((0, 222, s), 18, 4, 16, 36, 22, ("heel", 50, fl, 7), ("heel", -50, fr, 6),
                   (140, 42, 84, DOWNF, INUP), (-140, 34, 76, DOWNF, INUP), arch=6)
    # the knees and the back take it; arms are flung on down by their own weight, the claws a hand short of the ground
    keys[down + 4] = P((1, 152, s + 22), 38, 24, 36, 52, 18, *flat,
                       (132, -2, 108, DOWN, (-0.5, 0, 1)), (-132, -8, 98, DOWN, (-0.5, 0, 1)), arch=14)
    keys[down + 8] = P((2, 128, s + 34), 52, 34, 50, 66, 20, *flat,
                       (124, -26, 118, DOWN, (-0.5, 0, 1)), (-126, -28, 106, DOWN, (-0.5, 0, 1)), arch=20)
    keys[down + 13] = P((2, 146, s + 34), 47, 30, 44, 60, 10, *flat,
                        (118, -34, 84, DOWN, (-0.4, 0, 1)), (-120, -36, 76, DOWN, (-0.4, 0, 1)), arch=16)
    # up through the legs, chest after, head last, and a little past upright
    keys[down + 21] = P((0, 218, s + 34), 22, 12, 20, 40, 2, *flat,
                        (112, -74, 46, DOWN, (-0.2, 0.1, 1)), (-112, -76, 40, DOWN, (-0.2, 0.1, 1)), arch=6)
    keys[down + 29] = P((0, 255, s + 37), -1, -4, -3, 14, 0, *flat,
                        (112, -92, 12, DOWN, (0, 0.2, 1)), (-112, -92, 8, DOWN, (0, 0.2, 1)), arch=1)
    end = stand(s + 39)
    end["lf"], end["rf"] = flat
    keys[down + 38] = end
    keys[down + 44] = dict(end)
    return dict(keys=keys, off=down - AIR, down=down, ground=0.0, clips={"land.feet": [down - 10, down + 38]})


# ---- the gore -------------------------------------------------------------------------------------------------------
# Within five blocks at a sprint leaves seven ticks to the hit, too few to bring the stride round to a clip. So the limbs run on as
# in the sprint and the body gores over them, and there is a clip for every eighth of the stride. Beats are the sprint's, 3 frames.

# By the beat from its start: the skull's pitch (down > 0), where the neck goes (up, ahead), the head from the neck (up, ahead), how
# far the chest tips down, the hips rise, and the skull's turn to the left and tilt to the left.
GORE = {
    0: None,
    1: (56, (-24, 8), (-16, 33), 10, -5, 2, -3),
    2: (122, (-60, 14), (-37, 10), 20, -14, 6, -8),      # under, chin to chest: the points come in at a player's breast
    3: (132, (-70, 16), (-38, 0), 22, -18, 8, -10),
    4: (68, (-22, 22), (-6, 37), 6, -5, 0, 2),           # the hook: chest and neck throw it up and across
    5: (-12, (26, 8), (26, 29), -10, 9, -11, 13),
    6: (-32, (40, -4), (33, 20), -14, 13, -14, 16),     # the top of the throw
    7: (-18, (28, -4), (28, 27), -9, 9, -8, 9),
    8: (4, (11, 0), (19, 34), -3, 3, -2, 3),
    9: (14, (2, 0), None, 0, 0, 0, 0),
    10: None,
}
# How much of the chest's and hips' part a beat of the stride takes: with its weight on its hands, or reaching for the ground, the
# arms are too short for a chest thrown high and the shoulder would leave its socket. Then the neck does the work.
GORE_CHEST = {0: 1.0, 1: 0.9, 2: 0.5, 3: 0.2, 4: 0.1, 5: 0.1, 6: 0.25, 7: 0.7}
# And how far the hands ride up with it: not at all while they stand, less as they reach down for their place.
GORE_RIDE = {0: 0.8, 1: 0.9, 2: 0.9, 3: 0.7, 4: 0.0, 5: 0.0, 6: 0.0, 7: 0.5}
GORE_BEATS, GORE_STEP, GORES = 12, 25, 8


def gore():
    keys, clips, last = {}, {}, 8 + GORE_STEP * GORES + 8
    for b in range(last + 1):
        k = sprint_pose(b % 8, 560.0 * (b // 8))
        j, on = divmod(b - 8, GORE_STEP)
        if b >= 8 and j < GORES and GORE.get(on):
            k["gore"] = GORE[on] + (GORE_CHEST[b % 8], GORE_RIDE[b % 8])
        keys[3 * b] = k
    for j in range(GORES):  # begun on beat j of the stride; the clip itself starts a beat later, after its blend
        at = 8 + GORE_STEP * j
        eighth = (at + 1) % 8  # of the stride, at which it starts: its name
        clips["gore" if eighth == 0 else f"gore.{eighth}"] = [3 * (at + 1), 3 * (at + GORE_BEATS)]
    # plain: a stride that no gore touches, nor the beat after one
    return dict(keys=keys, off=0, down=0, ground=0.0, clips=clips, stride=24, plain=72,
                marks={"hook": 3 * 3 - 3, "hook_end": 5 * 3 - 3})  # frames of the clip: from under to the top of the throw


# ---- the grab, the hold, the throw, and a miss ----------------------------------------------------------------------
# Its feet keep their place but for the throw, for which the right one steps back and comes home: so the creature itself stands.
# The right hand takes whoever stands before it round the body: claws ahead and inward, thumb up, the palm to its left.

GRIP = (-0.55, 0.0, 0.85)
THUMB = (0.0, 1.0, 0.1)
HOLD, HOLD_THUMB = (-0.2, 0.2, 0.95), (-0.45, 0.85, -0.1)  # held up, the hand goes on in the forearm's line: or the wrist breaks


def reach(t):
    """From standing at frame t to the hand about the body at t + 13: the same for the grab and the miss."""
    L, R = ("flat", 44, 0), ("flat", -44, 0)
    return {
        t: stand(0.0),
        # the shoulder goes back and the claws open
        t + 5: P((4, 238, -10), 12, 6, 10, 30, 14, L, R, (112, -66, 56, DOWN, (-0.2, 0.2, 1)), (-158, 6, 4, (0.25, -0.25, 0.9), (-0.5, 0.7, 0.2)), arch=5, twist=-18, look=-4),
        # hips and shoulder go first, the hand comes round after them
        t + 9: P((-2, 208, 30), 40, 26, 34, 44, 22, L, R, (126, -34, 20, DOWN, (-0.2, 0.2, 1)), (-138, -18, 128, (-0.15, -0.2, 0.95), (-0.3, 0.9, 0.1)), arch=7, twist=10, look=-4),
        t + 13: P((-6, 188, 54), 57, 38, 50, 56, 26, L, R, (134, -14, -6, DOWN, (-0.2, 0.2, 1)), (-62, -76, 192, GRIP, THUMB), arch=8, twist=24, look=-2),
    }


def grab():
    L, R = ("flat", 44, 0), ("flat", -44, 0)
    keys = {0: stand(0.0), **reach(6)}
    # it has them: the hand closes where it is
    keys[22] = P((-6, 186, 54), 58, 39, 51, 56, 28, L, R, (136, -16, -8, DOWN, (-0.2, 0.2, 1)), (-56, -78, 190, GRIP, THUMB), arch=9, twist=25, look=-2)
    # the back and the legs lift, the arm follows
    keys[28] = P((-2, 214, 26), 34, 24, 26, 38, 10, L, R, (124, -48, 20, DOWN, (-0.1, 0.2, 1)), (-84, 24, 176, GRIP, THUMB), arch=7, twist=8, look=-8)
    keys[34] = P((4, 250, 2), 2, 2, -2, 14, -4, L, R, (114, -78, 40, DOWN, (0, 0.25, 1)), (-104, 186, 150, HOLD, HOLD_THUMB), arch=3, twist=-7, look=-16)
    # up before its own face, looked at
    held = P((5, 256, -3), -3, -2, -5, 12, -2, L, R, (112, -86, 38, DOWN, (0, 0.25, 1)), (-112, 220, 140, HOLD, HOLD_THUMB), arch=2, twist=-9, look=-20)
    keys[39], keys[45], keys[54] = held, dict(held), dict(held)
    # the throw: it turns away and the right foot goes back for it
    keys[57] = P((3, 250, -9), -4, -2, -6, 12, 0, L, ("toe", -45, 0, 20), (118, -50, 60, DOWNF, (-0.2, 0.3, 1)), (-122, 216, 112, (-0.1, 0.25, 0.95), HOLD_THUMB), arch=3, twist=-15, look=-8)
    keys[61] = P((0, 236, -26), -8, -3, -10, 16, 2, L, ("air", -50, -148, -40, 8), (130, 18, 90, FWD, IN), (-160, 204, 30, (0.1, 0.4, 0.9), (-0.45, 0.8, -0.1)), arch=4, twist=-27, look=10)
    BACK = -96
    keys[66] = P((-6, 222, -48), -13, -6, -16, 24, 6, L, ("flat", -54, BACK), (138, 88, 112, FWD, IN), (-198, 196, -74, (0.45, 0.45, 0.6), (-0.3, 0.8, -0.2)), arch=5, twist=-38, look=24)
    keys[70] = P((-5, 217, -44), -14, -8, -18, 28, 6, L, ("flat", -54, BACK), (142, 98, 116, FWD, IN), (-196, 190, -104, (0.55, 0.45, 0.45), (-0.3, 0.8, -0.3)), arch=5, twist=-42, look=28)
    # hips first, then the chest, the hand last
    keys[74] = P((0, 226, -8), 2, 4, 0, 30, 8, L, ("toe", -54, BACK, 16), (138, 56, 80, FWD, IN), (-192, 196, 20, (0.3, 0.45, 0.75), (-0.5, 0.75, -0.1)), arch=5, twist=-16, look=14)
    keys[78] = P((4, 234, 34), 22, 12, 18, 38, 8, L, ("toe", -54, BACK, 34), (136, 10, 20, DOWNF, IN), (-102, 160, 176, (-0.1, 0.1, 1.0), (-0.75, 0.6, 0.0)), arch=4, twist=18, look=0)
    # the arm carries it down and across
    keys[83] = P((6, 214, 52), 45, 28, 41, 50, 8, L, ("air", -54, -142, -112, 46), (138, -24, -30, DOWN, (-0.2, 0.2, 1)), (-52, 18, 200, (-0.2, -0.35, 0.9), (-0.85, 0.5, 0.2)), arch=7, twist=32, look=-12)
    keys[89] = P((4, 202, 46), 50, 32, 46, 52, 4, L, ("air", -50, -128, -66, 18), (134, -30, -26, DOWN, (-0.2, 0.2, 1)), (-34, -74, 124, (-0.1, -0.85, 0.5), (-0.6, 0.4, 0.6)), arch=9, twist=26, look=-14)
    keys[96] = P((1, 222, 22), 30, 20, 26, 40, 2, L, ("flat", -44, 0), (122, -60, 14, DOWN, (0, 0.25, 1)), (-80, -84, 66, DOWN, (0, 0.25, 1)), arch=6, twist=10, look=-6)
    keys[104] = P((0, 252, 4), 8, 4, 6, 22, 2, L, R, (112, -90, 34, DOWN, (0, 0.25, 1)), (-106, -92, 36, DOWN, (0, 0.25, 1)), arch=2, twist=2)
    keys[112], keys[118] = stand(0.0), stand(0.0)
    # and the miss: nothing in the hand, so the arm flies on across and it has to catch itself
    keys.update(reach(126))
    keys[143] = P((8, 184, 56), 62, 42, 56, 60, 20, L, R, (138, -8, -22, DOWN, (-0.2, 0.2, 1)), (34, -62, 168, (-0.8, -0.2, 0.5), THUMB), arch=10, twist=36, look=8)
    keys[148] = P((8, 194, 44), 52, 34, 48, 52, 14, L, R, (134, -28, -10, DOWN, (-0.2, 0.2, 1)), (20, -84, 122, (-0.4, -0.7, 0.5), (-0.3, 0.5, 0.8)), arch=9, twist=30, look=4)
    keys[155] = P((3, 226, 18), 24, 16, 22, 36, 8, L, R, (118, -66, 24, DOWN, (0, 0.25, 1)), (-84, -86, 62, DOWN, (0, 0.25, 1)), arch=5, twist=8, look=0)
    keys[164], keys[170] = stand(0.0), stand(0.0)
    return dict(keys=keys, off=0, down=0, ground=0.0,
                clips={"grab": [6, 45], "throw": [54, 112], "grab.miss": [139, 164]},
                marks={"grab": {"shut": 22 - 6, "up": 39 - 6}, "throw": {"let_go": 78 - 54}, "grab.miss": {}},
                # how far the claws are: 1 spread, 0 as they hang, -1 shut about a body
                claws={"right": [(6, 0), (11, 1), (16, 1), (22, -1), (75, -1), (80, 1), (89, 0.3), (104, 0), (126, 0), (131, 1), (136, 1), (142, -1.1), (151, -0.4), (162, 0)],
                       "left": [(6, 0), (14, 0.5), (30, 0.2), (54, 0), (66, 0.9), (78, 0.2), (104, 0), (126, 0), (138, 0.5), (162, 0)]})


# ---- the carry: the walk with that hand held up ----------------------------------------------------------------------

def carry():
    return dict(keys={f: dict(walk=f / 72) for f in range(0, 505, 9)}, off=0, down=0, ground=0.0, stride=72, plain=72, up=(207, 270),
                clips={"carry": [360, 432]}, marks={}, claws={"right": [(0, 0), (198, 0), (207, 1), (252, 1), (270, -1), (504, -1)], "left": [(0, 0), (504, 0)]})


# ---- the climb -------------------------------------------------------------------------------------------------------
# It stands before the ledge, its middle WALL from the face, and ends standing as far beyond the edge. The creature's own place goes
# straight up while its box is still before the face, then ahead: so a server can move it there without going through the ledge.

WALL = 110.0
PALM = 18.75  # the wrist over what a flat palm lies on


def climb(high):
    top, edge = high * 100.0, WALL
    foot = lambda at, x, z, deg=0.0, up=0.0: ("air", x - at[0], top + 62.5 + up - at[1], edge + z - at[2], deg)
    hung = lambda at, x, y, z, deg: ("air", x - at[0], y - at[1], z - at[2], deg)
    palm = lambda at, s, z=24.0, x=74.0: (s * x - at[0], top + PALM - at[1], edge + z - at[2], (0.0, 0.0, 1.0), (-1.0, 0.0, 0.05))
    L, R = ("flat", 44, 0), ("flat", -44, 0)
    keys = {0: stand(0.0), 6: stand(0.0)}

    def key(f, at, lean, hips, chest, nod, gaze, lf, rf, lh=None, rh=None, **more):
        keys[f] = P(at, lean, hips, chest, nod, gaze, lf, rf, lh or palm(at, 1.0), rh or palm(at, -1.0), **more)

    # the hands come up clear of the edge before they are laid on it
    over = lambda at, s: (s * 78 - at[0], top + 62 - at[1], edge - 46 - at[2], (0.0, 0.45, 0.9), (-0.9, 0.3, 0.0))
    FOOT = 96.0  # how far beyond the edge the left foot is set, and stays
    if high == 2:
        a = (0, 256, 6)
        key(10, a, 10, 4, 12, 26, -2, L, R, over(a, 1.0), over(a, -1.0), arch=2)
        # the hands go up on it, the chest after them
        key(14, (0, 248, 14), 24, 10, 26, 34, -6, L, R, arch=4)
        key(20, (0, 222, 4), 40, 18, 40, 42, -14, L, R, arch=8)
        # the hips go back and up over the right leg, and the left knee comes up: the ankle keeps its distance from the hip all the way
        a = (4, 256, -22)
        key(24, a, 46, 22, 44, 46, -10, hung(a, 50, 146, 36, 16), R, arch=9, twist=-3)
        a = (6, 268, -24)
        key(28, a, 47, 24, 44, 46, -8, hung(a, 48, 284, 76, -10), ("toe", -44, 0, 12), arch=9, twist=-4)
        a = (10, 268, 40)
        key(32, a, 42, 26, 38, 44, -4, foot(a, 44, FOOT), ("toe", -44, 0, 26), arch=8, twist=-6)
        # over that foot, hauling on the arms
        a = (14, 316, 104)
        key(37, a, 48, 30, 44, 50, 0, foot(a, 44, FOOT), hung(a, -46, 124, 50, 34), arch=7, twist=-4)
        a = (10, 384, 168)
        key(42, a, 40, 26, 36, 46, 4, foot(a, 44, FOOT), hung(a, -46, 266, 78, 22), lh=(96, -66, 84, FWD, IN), rh=(-100, -58, 104, FWD, IN), arch=6)
        a = (4, 426, 202)
        key(47, a, 20, 12, 18, 32, 6, foot(a, 44, FOOT), foot(a, -46, 124, 2, 34), lh=(108, -100, 44, DOWNF, (-0.3, 0.2, 1)), rh=(-108, -96, 62, DOWNF, (-0.3, 0.2, 1)), arch=4)
        a = (0, 452, 214)
        key(52, a, 6, 4, 4, 22, 2, foot(a, 44, FOOT), foot(a, -44, WALL), lh=(110, -98, 32, DOWN, (0, 0.25, 1)), rh=(-110, -96, 36, DOWN, (0, 0.25, 1)), arch=2)
        off, down, last, frames = 22, 50, 60, dict(hands=14, lift=37, foot=32, other=52)
        later = {10: 12, 14: 17, 20: 23, 24: 29, 28: 34, 32: 39, 37: 44, 42: 49, 47: 54, 52: 59}  # the leg has two blocks to come up: it takes its time
    else:
        # up close to its own chest first: straight to the edge, the claws would go through its corner
        a = (0, 260, 0)
        key(9, a, 2, 0, 2, 18, -4, L, R, (100, 24, 10, (0.0, -0.5, 0.85), (-0.6, 0.2, 0.7)), (-100, 24, 10, (0.0, -0.5, 0.85), (-0.6, 0.2, 0.7)), arch=1)
        a = (0, 258, 4)
        key(13, a, 6, 2, 8, 22, -8, L, R, over(a, 1.0), over(a, -1.0), arch=2)
        # the ledge is at its chest: hands on it, a deep crouch, and a leap up onto straight arms
        key(14, (0, 250, 12), 16, 6, 18, 26, -16, L, R, arch=3)
        key(20, (0, 196, 6), 26, 18, 26, 26, -26, L, R, arch=9)
        a = (0, 256, 22)
        key(24, a, 22, 12, 20, 28, -14, ("toe", 44, 0, 30), ("toe", -44, 0, 30), arch=5)
        a = (0, 372, 30)
        key(29, a, 20, 26, 14, 30, 4, hung(a, 46, 120, 26, 40), hung(a, -46, 104, 20, 44), arch=4)
        # straight arms carry it; the left knee comes up and its foot onto the edge
        a = (4, 424, 38)
        key(33, a, 26, 28, 20, 34, 6, hung(a, 50, 236, 40, 10), hung(a, -46, 160, 26, 40), arch=6, twist=-3)
        a = (8, 438, 44)
        key(37, a, 30, 30, 24, 38, 8, foot(a, 50, 30, -14, 40), hung(a, -46, 190, 30, 36), arch=7, twist=-5)
        a = (12, 452, 62)
        key(41, a, 38, 32, 32, 44, 8, foot(a, 44, FOOT), hung(a, -46, 236, 44, 30), arch=8, twist=-6)
        # the hands let go as the hips come over the foot
        a = (14, 496, 120)
        key(46, a, 46, 30, 42, 50, 6, foot(a, 44, FOOT), hung(a, -46, 356, 68, 24), lh=(100, -96, 96, FWD, IN), rh=(-104, -88, 112, FWD, IN), arch=7, twist=-4)
        a = (8, 536, 180)
        key(51, a, 32, 22, 30, 42, 6, foot(a, 44, FOOT), foot(a, -46, 104, 6, 52), lh=(96, -124, 64, DOWN, (-0.3, 0.1, 1)), rh=(-98, -110, 88, DOWNF, (-0.3, 0.1, 1)), arch=6)
        a = (2, 548, 208)
        key(56, a, 12, 8, 10, 26, 4, foot(a, 44, FOOT), foot(a, -44, WALL), lh=(110, -100, 34, DOWN, (0, 0.25, 1)), rh=(-110, -98, 40, DOWN, (0, 0.25, 1)), arch=3)
        off, down, last, frames = 23, 54, 64, dict(hands=14, lift=41, foot=41, other=56)
        later = {9: 10, 13: 15, 14: 19, 20: 25, 24: 29, 29: 36, 33: 42, 37: 49, 41: 55, 46: 63, 51: 73, 56: 80}  # time for the hands' way up, and for the legs
    def moved(f):  # a frame that is no key moves with the keys about it
        ks = sorted(later)
        if f <= ks[0]:
            return f + (later[ks[0]] - ks[0] if f == ks[0] else 0)
        if f >= ks[-1]:
            return f + later[ks[-1]] - ks[-1]
        i = max(i for i, k in enumerate(ks) if k <= f)
        return round(later[ks[i]] + (f - ks[i]) * (later[ks[i + 1]] - later[ks[i]]) / (ks[i + 1] - ks[i]))
    for f in sorted(later, reverse=True):
        keys[later[f]] = keys.pop(f)
    off, down, last, frames = moved(off), moved(down), moved(last), {k: moved(f) for k, f in frames.items()}
    end = stand(edge + WALL)
    end["at"] = end["at"] + V(0, top, 0)
    end["lf"], end["rf"] = foot(end["at"], 44, FOOT), foot(end["at"], -44, WALL)
    keys[last], keys[last + 6] = end, dict(end)

    def root(f):  # up first, then ahead
        u = min(1.0, max(0.0, (f - off) / (down - 8 - off)))
        v = min(1.0, max(0.0, (f - (off + 8)) / (down - off - 8)))
        return (top * u * u * (3 - 2 * u), (edge + WALL) * v * v * (3 - 2 * v))
    name = f"climb.{high}"
    return dict(keys=keys, off=off, down=down, ground=0.0, clips={name: [6, last]}, root=root, ledge={"top": top, "face": edge},
                marks={name: {k: f - 6 for k, f in frames.items()}},
                claws={side: [(0, 0), (9, 1), (frames["hands"], 0.2), (last, 0)] for side in ("left", "right")})


SCENES = {"jump_level": jump_level, "jump_stand": jump_stand, "land_feet": land_feet, "gore": gore, "grab": grab, "carry": carry,
          "climb_2": lambda: climb(2), "climb_3": lambda: climb(3)}


# ---- the creature's own path ----------------------------------------------------------------------------------------

def root_z(move):
    """The pelvis's z at each key, as one smooth line that never turns back: what the server moves the creature along."""
    fs = sorted(move["keys"])
    zs = []
    for f in fs:
        k = move["keys"][f]
        zs.append(k["z0"] + 560.0 * k["sprint"] / 8 if "sprint" in k else 220.0 * k["walk"] if "walk" in k else float(k["at"][2]))
    for i in range(1, len(zs)):  # it rocks back as it rears: the creature itself stands then
        zs[i] = max(zs[i], zs[i - 1])
    n = len(fs)
    h = [fs[i + 1] - fs[i] for i in range(n - 1)]
    d = [(zs[i + 1] - zs[i]) / h[i] for i in range(n - 1)]
    m = [d[0]] + [0.0 if d[i - 1] * d[i] <= 0 else (h[i - 1] + h[i]) * 3 / ((2 * h[i] + h[i - 1]) / d[i - 1] + (h[i] + 2 * h[i - 1]) / d[i]) for i in range(1, n - 1)] + [d[-1]]

    def at(f):
        i = max(0, min(n - 2, next((i for i in range(n - 1) if f <= fs[i + 1]), n - 2)))
        t = (f - fs[i]) / h[i]
        return ((2 * t**3 - 3 * t**2 + 1) * zs[i] + (t**3 - 2 * t**2 + t) * h[i] * m[i]
                + (-2 * t**3 + 3 * t**2) * zs[i + 1] + (t**3 - t**2) * h[i] * m[i + 1])
    return at


def root_y(move):
    off, down, up = move["off"], move["down"], move["ground"]
    if off == down:
        return lambda f: 0.0
    air = down - off
    v = (up + 0.5 * G * air * air) / air
    return lambda f: 0.0 if f <= off else up if f >= down else v * (f - off) - 0.5 * G * (f - off) ** 2


# ---- solving --------------------------------------------------------------------------------------------------------

class Solver:
    def __init__(self, scene, view_scene, app):
        self.scene = scene
        self.mv = scene.model_viewer()
        self.bv = self.mv.behaviour_viewer()
        self.dv = self.mv.data_viewer()
        ed = app.get_tools_manager().get_tool("AutoPosingTool").editor(view_scene)
        self.eid = {}
        for oid in self.mv.get_objects():
            if not self.bv.get_behaviour_by_name(oid, "AutoPosingLink").is_null():
                self.eid[self.mv.get_object_name(oid)] = ed.entity_id(oid)
        csc = sprint.csc
        for c in ("pelvis", "chest", "head"):
            name = f"direction_controller_{c}"
            self.eid[name] = csc.domain.get_entity3d_id_by_path(scene, csc.model.PathName(name, ["auto_posing (0)"]))
        # the rest pose, from the model itself: later frames may already be posed
        self.off = {}
        for s, x in (("left", 1.0), ("right", -1.0)):
            self.off[s] = dict(
                toe=V(0, -62.5, 31.25), toe_dir=V(0, 0, 10.4), toe_add=V(x * 10.4, 0, 0), heel=V(0, -62.5, -50.0),
                hand_dir=V(x * 2.1, -22.9, 4.2), hand_add=V(x * 1.0, -9.1, 7.0))
        self.upper, self.fore = 115.5, 114.0

    def place(self, name, f):
        o = self.mv.get_objects(name)[0]
        v = self.dv.get_data_value(self.bv.get_behaviour_data(self.bv.get_behaviour_by_name(o, "Transform"), "global_position"), f)
        return V(float(v[0]), float(v[1]), float(v[2]))

    def foot(self, side, spec, at, ground):
        o, kind = self.off[side], spec[0]
        rx = sprint.rx_vec
        if kind == "air":
            ankle = at + V(*spec[1:4])
            deg = spec[4]
        else:
            x, z = spec[1], spec[2]
            deg = 0.0 if kind == "flat" else -spec[3] if kind == "heel" else spec[3]
            flat = V(x, ground + 62.5, z)
            if kind == "heel":
                heel = flat + o["heel"]
                ankle = heel - rx(deg, o["heel"])
            elif kind == "toe":
                toe = flat + o["toe"] + V(0, 2.0, 0)  # the curve between two keys cuts the corner, into the ground
                ankle = toe - rx(deg, o["toe"])
                return {f"{side}_foot_MainPoint": ankle, f"{side}_toe_MainPoint": toe, f"{side}_toe_DirectionPoint": toe + o["toe_dir"],
                        f"{side}_toe_AdditionalPoint": toe + o["toe_add"]}
            else:
                ankle = flat
        toe = ankle + rx(deg, o["toe"])
        return {f"{side}_foot_MainPoint": ankle, f"{side}_toe_MainPoint": toe, f"{side}_toe_DirectionPoint": toe + rx(deg, o["toe_dir"]),
                f"{side}_toe_AdditionalPoint": toe + o["toe_add"]}

    def hand(self, side, spec, at):
        o, s = self.off[side], 1.0 if side == "left" else -1.0
        x, y, z, fingers, thumb = spec
        d = unit(V(s * fingers[0], fingers[1], fingers[2]))
        t = V(s * thumb[0], thumb[1], thumb[2])
        t = unit(t - np.dot(t, d) * d)
        up = -d
        R = np.stack([np.cross(up, t), up, t], axis=1)  # rest: claws down -y, thumb forward +z
        w = at + V(x, y, z)
        return {f"{side}_hand_MainPoint": w, f"{side}_hand_DirectionPoint": w + R @ o["hand_dir"], f"{side}_hand_AdditionalPoint": w + R @ o["hand_add"]}

    def sprint_targets(self, k):
        b, z0 = k["sprint"], k["z0"]
        row = {0: (152, 56, 120, 68, 156, -78, -52, -32), 1: (168, 66, 130, 80, 166, -68, -40, -20), 2: (192, 64, 140, 78, 176, -60, -34, -14),
               3: (218, 54, 144, 68, 180, -70, -52, -18), 4: (196, 42, 138, 54, 174, -82, -64, -28), 5: (178, 34, 130, 46, 166, -86, -68, -36),
               6: (162, 44, 124, 56, 160, -82, -60, -34), 7: (150, 52, 118, 64, 154, -80, -56, -32)}[b % 8]
        py, ndy, ndz, hdy, hdz, pdy, cdy, gdy = row  # SPINE_TABLE of cascadeur-leshy-sprint.py
        py, ndy, hdy = k["y"] or py, ndy - k["dip"], hdy - k["dip"]
        ang, px = 2 * math.pi * b / 8, 0.0
        px = 5.0 * math.sin(ang)
        at = V(px, py, 560.0 * b / 8)
        T = {"body_MainPoint": at, "neck_MainPoint": V(px * 0.4, py + ndy, at[2] + ndz), "head_MainPoint": V(px * 0.2, py + hdy, at[2] + hdz),
             "direction_controller_pelvis": at + V(0, pdy, 100), "direction_controller_chest": at + V(0, cdy, 100)}
        T["direction_controller_head"] = T["head_MainPoint"] + V(0, gdy, 100)
        if k.get("gore"):
            self.lay_gore(T, k["gore"], at, cdy)
        for side, s in (("left", 1.0), ("right", -1.0)):
            o = self.off[side]
            a, t, td = sprint.sprint_hind_foot(b, s, s * 43.75, 62.5, o["toe"], o["heel"], o["toe_dir"])
            T.update({f"{side}_foot_MainPoint": a, f"{side}_toe_MainPoint": t, f"{side}_toe_DirectionPoint": td, f"{side}_toe_AdditionalPoint": t + o["toe_add"]})
            w, d, a = sprint.sprint_front_hand(b, s, o["hand_dir"], o["hand_add"])
            if "gore_hands" in T:
                w, d, a = (p + T["gore_hands"] for p in (w, d, a))
            T.update({f"{side}_hand_MainPoint": w, f"{side}_hand_DirectionPoint": d, f"{side}_hand_AdditionalPoint": a})
        T.pop("gore_hands", None)
        return {n: np.asarray(p, dtype=float) + V(0, 0, z0) for n, p in T.items()}

    def planted(self, k):
        """The joints this key stands on the ground, with their places: what the audit holds the finished scene to."""
        if "walk" in k:
            return {}
        T, out = self.targets(k), {}
        for side, key in (("left", "lf"), ("right", "rf")):
            if "sprint" not in k and k[key][0] == "flat":
                out[f"{side}_foot"] = T[f"{side}_foot_MainPoint"]
        if k.get("sprint") == 5:  # the beat with both hands down
            out.update({f"{s}_hand": T[f"{s}_hand_MainPoint"] for s in ("left", "right")})
        return out

    def lay_gore(self, T, row, at, cdy):
        """The gore over a beat of the sprint: the body's points alone, the limbs keep the sprint's places."""
        pitch, dneck, dhead, tip, lift, yaw, roll, share, ride = row
        up = share if dneck[0] > 0 else 0.5 + 0.5 * share  # down it may always go a good way
        tip, lift = tip * up, 0.45 * lift * up
        at = at + V(0, lift, 0)
        was = T["neck_MainPoint"] - T["body_MainPoint"]
        to = was + V(0, *dneck) * (0.25 + 0.75 * up)
        to = to * (min(float(np.linalg.norm(to)), max(float(np.linalg.norm(was)), 144.0)) / float(np.linalg.norm(to)))  # no longer than a back
        head = V(0, *dhead) if dhead else T["head_MainPoint"] - T["neck_MainPoint"]
        rise = at + to - T["neck_MainPoint"]
        T["body_MainPoint"] = at
        T["neck_MainPoint"] = at + to
        T["gore_hands"] = ride * rise
        T["head_MainPoint"] = at + to + 39.0 * unit(head)
        # the skull's own points give its tilt, which a direction alone does not
        R = sprint.ry_mat(yaw) @ sprint.rx_mat(pitch) @ sprint.rz_mat(roll)
        T["head_DirectionPoint"] = T["head_MainPoint"] + R @ V(0, 75.0, 0)
        T["head_AdditionalPoint"] = T["head_MainPoint"] + R @ V(0, 0, 25.8)
        T["direction_controller_head"] = T["head_MainPoint"] + 100.0 * (R @ V(0, 0, 1.0))
        T["direction_controller_pelvis"] = T["direction_controller_pelvis"] + V(0, lift - 0.5 * 1.7 * tip, 0)
        T["direction_controller_chest"] = at + V(100 * math.sin(math.radians(yaw * 0.5)), cdy - 1.9 * tip, 100)

    def targets(self, k):
        if "sprint" in k:
            return self.sprint_targets(k)
        at = k["at"]
        a = math.radians(k["lean"])
        neck = at + (143.8 - k["arch"]) * V(math.sin(math.radians(k["twist"])) * 0.15, math.cos(a), math.sin(a))
        n = math.radians(k["nod"])
        head = neck + 39.5 * V(0, math.cos(n), math.sin(n))
        T = {"body_MainPoint": at, "neck_MainPoint": neck, "head_MainPoint": head,
             "direction_controller_pelvis": at + 110 * facing(k["hips"], k["twist"] * 0.3),
             "direction_controller_chest": at + 110 * facing(k["chest"], k["twist"]),
             "direction_controller_head": head + 110 * facing(k["gaze"], k["look"])}
        for side, key in (("left", "lf"), ("right", "rf")):
            T.update(self.foot(side, k[key], at, k["ground"]))
        T.update(self.hand("left", k["lh"], at))
        T.update(self.hand("right", k["rh"], at))
        return T

    def elbow(self, shoulder, wrist, s):
        """Behind and outside the arm, sinking as the arm is raised; by degrees, or the upper arm turns about itself in a frame."""
        v = wrist - shoulder
        d = min(float(np.linalg.norm(v)), self.upper + self.fore - 4.0)
        u = unit(v)
        a = (self.upper**2 - self.fore**2 + d * d) / (2 * d)
        h = math.sqrt(max(0.0, self.upper**2 - a * a))
        pref = V(s * 0.45, 0.25 - 0.6 * float(np.clip((u[1] + 0.5) / 1.2, 0, 1)), -1.0)
        return shoulder + a * u + h * unit(pref - np.dot(pref, u) * u)

    def carry(self, move, view_scene, app):
        """The approved walk's own strides, and over the later ones the hand held up, the chest turned and leant back against its load."""
        walk = importlib.import_module("cascadeur-leshy-walk")
        importlib.reload(walk)
        walk.run_autopose_cycle(self.scene, view_scene, app)
        rig_mod.tile_strides(self.scene, view_scene, 72, 9, max(move["keys"]) // 72, 220.0)
        csc, want, (a, b) = sprint.csc, {}, move["up"]
        frames = [f for f in sorted(move["keys"]) if f > a]
        for f in frames:
            u = min(1.0, (f - a) / (b - a))
            u = u * u * (3 - 2 * u)
            at = self.place("body_MainPoint", f)
            # everything else is held where the walk has it, or the solver lets the other arm and the feet wander
            T = {n: self.place(n, f) for n in self.eid if n.startswith(("neck_Main", "head_Main", "body_Main", "left_hand_", "left_foot_Main", "right_foot_Main", "left_toe_", "right_toe_")) and n.endswith("Point")}
            T["neck_MainPoint"] = T["neck_MainPoint"] + u * V(2, 2, -20)
            T["head_MainPoint"] = T["head_MainPoint"] + u * V(2, 4, -30)
            mean, sway = V(0, 247, 220.0 * f / 72), at - V(0, 247, 220.0 * f / 72)
            # it keeps the hand steadier than its hips: whoever is in it sees from there
            held = mean + 0.35 * sway + V(-112, 226, 144)
            hand = self.hand("right", (0, 0, 0, HOLD, HOLD_THUMB), held)
            for n in hand:
                was = self.place(n, f)
                mid = V(-46, -10, 50) * math.sin(math.pi * u) * (1.0 if u < 1 else 0.0)  # up by a way round its own side, not through its chest
                T[n] = was + u * (hand[n] - was) + mid
            swing = math.cos(2 * math.pi * f / 72)
            T["direction_controller_chest"] = at + 110 * facing((1 - u) * -22 - 4 * u, -8 * u - 3 * swing)
            T["direction_controller_head"] = T["head_MainPoint"] + 110 * facing(6 - 4 * u, -18 * u)
            want[f] = T
        driver = self.eid["body_MainPoint"]

        def run(title):
            strat = csc.domain.Strategy(self.scene, title)
            strat.activate()

            def apply(su, me, ue, f):
                sess = strat.find_session()
                for n in want[int(f)]:
                    csc.domain.store_entity_data(sess, self.eid[n], csc.domain.EntityDataType.Locked, True, int(f))
                for n, p in want[int(f)].items():
                    csc.domain.store_entity_data(sess, self.eid[n], csc.domain.EntityDataType.Position, np.asarray(p, dtype=np.float32), int(f))
            strat.commit(apply, frames, driver)

        run("Leshy carry, pass 1")
        for f in frames:
            sh, w = self.place("right_arm_MainPoint", f), want[f]["right_hand_MainPoint"]
            want[f]["right_forearm_MainPoint"] = self.elbow(sh, w, -1.0)
        run("Leshy carry, pass 2")
        return {f"{f} right hand off by": round(float(np.linalg.norm(self.place("right_hand_MainPoint", f) - want[f]["right_hand_MainPoint"])), 1) for f in frames
                if np.linalg.norm(self.place("right_hand_MainPoint", f) - want[f]["right_hand_MainPoint"]) > 2.0}

    def solve(self, move):
        csc, keys, report = sprint.csc, move["keys"], {}
        frames = sorted(keys)
        want = {f: self.targets(keys[f]) for f in frames}
        driver = self.eid["body_MainPoint"]
        thigh = float(np.linalg.norm(self.place("left_shin_MainPoint", 0) - self.place("left_leg_MainPoint", 0)))
        shin = float(np.linalg.norm(self.place("left_foot_MainPoint", 0) - self.place("left_shin_MainPoint", 0)))

        def run(title):
            strat = csc.domain.Strategy(self.scene, title)
            strat.activate()

            def apply(su, me, ue, f):
                sess, T = strat.find_session(), want[int(f)]
                for n in T:
                    csc.domain.store_entity_data(sess, self.eid[n], csc.domain.EntityDataType.Locked, True, int(f))
                for n, p in T.items():
                    csc.domain.store_entity_data(sess, self.eid[n], csc.domain.EntityDataType.Position, p.astype(np.float32), int(f))
            strat.commit(apply, frames, driver)

        run("Leshy move, pass 1")
        for f in frames:
            T = want[f]
            for side, s in (("left", 1.0), ("right", -1.0)):
                sh, w = self.place(f"{side}_arm_MainPoint", f), T[f"{side}_hand_MainPoint"]
                far, most = float(np.linalg.norm(w - sh)), 0.96 * (self.upper + self.fore)
                if far > most:  # a straight arm flips: bring the hand in
                    pull = (sh + (w - sh) * most / far) - w
                    for n in ("Main", "Direction", "Additional"):
                        T[f"{side}_hand_{n}Point"] = T[f"{side}_hand_{n}Point"] + pull
                    report[f"{f} {side} hand pulled in"] = round(far - most, 1)
                T[f"{side}_forearm_MainPoint"] = self.elbow(sh, T[f"{side}_hand_MainPoint"], s)
                if move.get("ledge"):
                    # a leg folded up onto a ledge has its ankle by its hip, where the solver's knee may point anywhere: it is told
                    hip, ankle = self.place(f"{side}_leg_MainPoint", f), T[f"{side}_foot_MainPoint"]
                    v = ankle - hip
                    d = min(float(np.linalg.norm(v)), thigh + shin - 2.0)
                    u = unit(v)
                    a = (thigh**2 - shin**2 + d * d) / (2 * d)
                    pole = V(s * 0.15, 0.3 + 0.9 * max(0.0, u[2]), 1.0 - 0.6 * max(0.0, u[2]))  # the knee is ahead of a leg that hangs or trails, above one that reaches forward
                    T[f"{side}_shin_MainPoint"] = hip + a * u + math.sqrt(max(0.0, thigh**2 - a * a)) * unit(pole - np.dot(pole, u) * u)
        run("Leshy move, pass 2")
        for f in frames:  # what the solver could not reach
            for n in ("body_MainPoint", "left_foot_MainPoint", "right_foot_MainPoint", "left_hand_MainPoint", "right_hand_MainPoint", "neck_MainPoint"):
                miss = float(np.linalg.norm(self.place(n, f) - want[f][n]))
                if miss > 2.0:
                    report[f"{f} {n} off by"] = round(miss, 1)
        return report


# ---- claws and loincloth, after the physics -------------------------------------------------------------------------

def secondary(scene, move):
    """The claws open as the hands swing and close as they push; the loincloth trails. From the solved motion itself."""
    import pycsc
    mv, last = scene.model_viewer(), max(move["keys"])
    if move.get("stride") == 24:  # the sprint's own, so the clips meet it
        sprint.TOTAL_FRAMES = last
        return bool(sprint.apply_claw_and_loincloth_secondary(scene))
    bv, dv = mv.behaviour_viewer(), mv.data_viewer()

    def track(name):
        o = mv.get_objects(name)[0]
        data = bv.get_behaviour_data(bv.get_behaviour_by_name(o, "Transform"), "global_position")
        return np.array([[float(dv.get_data_value(data, f)[i]) for i in range(3)] for f in range(last + 1)])

    body = track("body")
    speed = np.gradient(body, axis=0)
    trail, vel = np.zeros(last + 1), 0.0
    for f in range(1, last + 1):  # a damped swing after the hips' acceleration
        pull = np.clip(0.55 * speed[f, 2] - 0.9 * min(0.0, speed[f, 1]), -10, 30)
        vel += 0.10 * (pull - trail[f - 1]) - 0.35 * vel
        trail[f] = trail[f - 1] + vel
    off, down = move["off"], move["down"]

    def open_at(f, side):
        marks = move["claws"][side] if "claws" in move else [(0, 0.0), (off - 17, 1.0), (off - 13, 1.0), (off - 6, -0.6), (off + 5, 0.4), (down - 8, 1.0), (down, 1.0), (down + 9, 1.0), (down + 14, -0.5), (last, 0.0)]
        marks = [m for m in marks if 0 <= m[0] <= last]
        marks = marks if marks[0][0] == 0 else [(0, marks[0][1])] + marks
        marks = marks if marks[-1][0] == last else marks + [(last, marks[-1][1])]
        for (a, x), (b, y) in zip(marks, marks[1:]):
            if a <= f <= b:
                u = (f - a) / max(1, b - a)
                return x + (y - x) * u * u * (3 - 2 * u)
        return 0.0

    def apply(p):
        for f in range(last + 1):
            for side, s in (("left", 1.0), ("right", -1.0)):
                o = open_at(f, side)
                shut = 34 * max(0.0, -o) if "claws" in move else 0.0  # toward the palm, past how they close by themselves
                o = max(o, -0.6) if "claws" in move else o
                for j, up, fan in ((f"{side}_claw_front", 4 + 12 * o, -4 - 5 * o), (f"{side}_claw_back", 2 + 12 * o, 14 + 7 * o), (f"{side}_thumb", 22 + 14 * o, -22 - 8 * o)):
                    p.wrap(mv.get_objects(j)[0]).Transform.local_rotation.set(sprint._rot_from_x_then_z(fan, s * (up - shut)), frames=f)
            p.wrap(mv.get_objects("moss_loincloth")[0]).Transform.local_rotation.set(sprint._rot_from_x_then_z(float(trail[f]), 0.0), frames=f)
    return bool(pycsc.wrap(scene).edit("Claws and loincloth of a move", apply))


# ---- from the command line ------------------------------------------------------------------------------------------

if "ARGS" in globals():
    _move = SCENES[ARGS["scene"]]()
    _step = ARGS.get("step", "pose")
    if _step == "keys":
        result = {"frames": sorted(_move["keys"]), "last": max(_move["keys"])}
    elif _step == "pose":
        _solver = Solver(scene, view_scene, app)
        result = _solver.carry(_move, view_scene, app) if ARGS["scene"] == "carry" else _solver.solve(_move)
    elif _step == "claws":
        result = secondary(scene, _move)
    elif _step == "path":
        _z, _y, _last = root_z(_move), root_y(_move), max(_move["keys"])
        if "root" in _move:
            _z, _y = (lambda f: _move["root"](f)[1]), (lambda f: _move["root"](f)[0])
        _out = {"scene": ARGS["scene"], "off": _move["off"], "down": _move["down"], "clips": _move["clips"], **({"stride": _move["stride"], "plain": _move["plain"]} if _move.get("stride") else {}), **({"marks": _move["marks"]} if "marks" in _move else {}), **({"ledge": _move["ledge"]} if "ledge" in _move else {}),
                "path": [[0.0, round(_y(f), 3), round(_z(f), 3)] for f in range(_last + 1)]}
        _file = f"{os.path.dirname(TOOLS)}/art/blockbench/mobs/leshy_v2_{ARGS['scene']}.path.json"
        with open(_file, "w", encoding="utf-8", newline="\n") as h:
            h.write(json.dumps(_out).replace("], [", "],\n [") + "\n")
        result = {"file": _file, "frames": _last + 1}
