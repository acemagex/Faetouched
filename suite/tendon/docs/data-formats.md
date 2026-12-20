---
title: "Tendon: Creature Data Format"
summary: Complete JSON schema for assets/<namespace>/tendon/<name>.json — root/lower bones, leg soles, arm clearance tips, load-bearing palms, and model requirements.
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/tendon/schemas/creature.schema.json
relates_to:
  - suite/tendon/docs/architecture.md
---

# Tendon's data files

One file for each creature: `assets/<namespace>/tendon/<name>.json`, on the resource pack side, so the player's own computer reads it and F3+T reads it again. KubeJS's `assets` folder works. A server needs none of it.

<!-- schema: tendon_creature -->
```json
{
  "entity": "example:giant",
  "top": "giant",
  "lower": ["body", "left_leg", "right_leg"],
  "crouch": 1.25,
  "limbs": {
    "left_leg": { "kind": "leg", "upper": "left_leg", "bend": "left_shin", "end": "left_foot", "points": "forward", "sole": [-8, 8], "width": 8 },
    "right_leg": { "kind": "leg", "upper": "right_leg", "bend": "right_shin", "end": "right_foot", "points": "forward", "sole": [-8, 8], "width": 8 },
    "left_arm": { "kind": "arm", "upper": "left_arm", "bend": "left_forearm", "end": "left_hand", "points": "back", "tips": [[-19, 10, -6.5]], "fold": 125, "palm": [[-14, 21, -7], [-14, 26, -1]] },
    "right_arm": { "kind": "arm", "upper": "right_arm", "bend": "right_forearm", "end": "right_hand", "points": "back", "tips": [[19, 10, -6.5]], "fold": 125, "palm": [[14, 21, -7], [14, 26, -1]] }
  },
  "off_during": ["animation.giant.leap"]
}
```

| Key | Meaning |
|---|---|
| `entity` | The entity the file is for. One file for each entity |
| `top` | The model's one bone with no parent. It must have no boxes of its own |
| `lower` | The bones that sink with the body. Legs that hang beside the body in the model are named too; legs under it are not |
| `crouch` | The most the body may sink, in blocks, below where the higher planted foot puts it. It sinks as far as the ground asks for the first six tenths of this, and nears the rest ever more slowly. Set it by what the knees can fold without looking broken. 1.25 if left out |
| `plant` | The height, in blocks above the model's floor, under which an animated foot counts as down. 0.26 if left out |
| `hold` | How far, in blocks, a planted foot may be kept from where the animation wants it before it is dragged along. 0.35 if left out |
| `limbs` | Each limb under a name of your own |
| `off_during` | Animations during which the creature is left alone |

A leg is put on the ground. An arm is left as it is animated, and folds out of the way when its hand would go into the ground or a step.

Both kinds:

| Key | Meaning |
|---|---|
| `kind` | `leg` or `arm` |
| `upper`, `bend` | The bones that turn at the hip and the knee, or at the shoulder and the elbow |
| `end` | The foot or the hand. A leg may leave it out: it then has no foot bone, and its sole tips with the shin |
| `points` | The side the knee or elbow points to: `forward` or `back` |

A leg:

| Key | Meaning |
|---|---|
| `sole` | The sole's toe and heel along the model's Z, in Blockbench's pixels; the front is toward minus |
| `width` | The sole's width in pixels. The ground is read under the sole's middle and four corners, and the foot stands on the highest of it, so a little less than the boot's real width keeps it off ledges it barely touches |

An arm:

| Key | Meaning |
|---|---|
| `tips` | The hand's lowest points, the ends of its claws: each `[x, y, z]` in pixels as in Blockbench, with every bone at rest. One to 16 of them |
| `fold` | The most the elbow may bend, in degrees, 0 being straight. 125 if left out. An elbow the clip folds further than this stays as the clip has it. Lower it if the arms look too drawn up on stairs; the claws then go into steep steps sooner |
| `palm` | Only for a hand that also carries weight, as in a run on all fours: two opposite corners of the flat face it stands on, `[x, y, z]` each, alike in exactly one of the three. The face looks away from the wrist |

**A hand with a palm is a foot whenever the animation turns the palm down,** low enough for a stride. Nothing names the clip: a walk with hanging hands, a run on all fours and the blend between them need no word in the file. While a gait runs on hands and feet, the body leans with the slope of the ground and keeps one height for it, and a limb in the air keeps the shape its animation gives it until it is about to land.

The sole's middle is the point at height 0 right under the ankle (under the knee, for a leg with no foot bone). Lengths in blocks are for the creature at its normal size and grow with it.

## When a file is wrong

Each fault is one line in the log naming the file, the key or bone, and what was expected, and the creature is drawn as if Tendon were not there. Faults in the file itself show when resources load; a bone the model does not have shows the first time the creature is drawn. `tools/suite-schemas.js` checks the pack's files against `schemas/creature.schema.json` with no game running.

## What the model needs

- One empty bone at the top, over everything else.
- Each leg of two bones, the second under the first, with the pivots at the hip and the knee.
- For feet that stay flat, a foot bone with its pivot at the ankle, under the shin.
- A GeckoLib creature, EntityJS's included. EntityJS's `createCustom` creatures are not fitted.
