# What a body says of itself: four examples on paper (B-225)

A creature's body file stands beside its tree. The exporter writes what it can measure from the clips (`paces`, `clips`, `marks`); the rest is written by hand, and most of it has a default. Nothing reads these files yet. Speeds are blocks a tick.

## A humanoid: the smallest that works

```json
{ "format": 1, "kind": "walker", "box": [0.6, 1.95],
  "paces": { "walk": 0.11, "run": 0.2 } }
```

That is all. What it gets without saying so:

| | Default | From |
|---|---|---|
| `ways` | walk, wade, drop | its kind |
| `step`, `drop` | 1 block up, 3 down | the game's own for a mob |
| `turn` | 30 degrees a tick for a body under a block wide, less as it is wider, longer or faster | its box and pace |
| `steep` | it keeps its pace on any slope | |
| `budget` | a common creature's | its size and `boss` |
| `clips` | none: its own model's walk is left alone | |
| `limbs` | none: Tendon does nothing | |

It finds straight legs up a slope and round a wall, and no more. With a tree of three states it is a creature.

## A plain four-legged one

```json
{ "format": 1, "kind": "walker", "box": [0.9, 1.1], "long": 1.6,
  "paces": { "walk": 0.1, "trot": 0.2, "gallop": 0.35 },
  "ways": { "leap": { "far": 5, "up": 1, "down": 4, "clip": "bound" } },
  "clips": { "bound": { "ticks": 14, "marks": { "off": 5 } } } }
```

Two things are new. `long` is its length where that is more than its width: it turns wider for it, and the route keeps its tail out of walls at a corner. A way it has beyond its kind's is named with its limits and its clip; what it costs in ticks follows from the clip and the arc.

## The Leshy

```json
{ "format": 1, "kind": "walker", "boss": true,
  "boxes": { "upright": [1.9, 4.95], "jogging": [1.9, 4.5], "all_fours": [1.9, 3.4] },
  "room": { "upright": { "ahead": 1.6, "behind": 1.0, "side": 1.8 }, "jogging": { "ahead": 2.3, "behind": 1.3, "side": 1.7 }, "all_fours": { "ahead": 3.3, "behind": 1.6, "side": 1.9 } },
  "paces": { "walk": 0.0453, "jog": 0.1576, "sprint": { "speed": 0.3502, "box": "all_fours", "steep": { "rise": 6, "within": 8, "then": "jog" } } },
  "turn": 4,
  "ways": {
    "leap": { "always": true, "near": 4, "far": 14, "up": 6, "down": 12, "gravity": 0.055, "run_up": "sprint", "box": "all_fours", "clear": [2.1, 4.3], "lands": { "hands": 2.8, "feet": 0.4 }, "clips": ["jump", "land", "land_feet"] },
    "climb": { "up": 3, "clips": { "2": "climb_2", "3": "climb_3" }, "hold": ["left_palm", "right_palm"] },
    "leaves": { "slow": 2 }
  },
  "limbs": "faetouched:leshy",
  "clips": { "jump": { "ticks": 18, "marks": {} }, "gore": { "ticks": 24, "marks": { "hook": 9, "hook_end": 13 }, "goes": 0.3502 } } }
```

(Its other clips left out.) `room` is what the model really fills about its middle, measured from the clips (B-224's `body.js` does it already). The box must fit; where the room does not, the way costs a little more. It stands in for `long`. `always` has the search look for leaps everywhere; left out, only where the other ways give none or a long one, which is three to four times as quick on steep hills and slower where a leap is the only way. `clear` is the air a leap is checked for along its whole arc, more than the box, so that its eyes pass through no block; `lands`, the level ground it needs where it comes down, on its hands or on its feet (B-224's figures). `run_up` is what makes it climb when it stands and leap when it runs. `goes` is a clip that carries the body along by itself. `hold` is what Tendon is told to keep on the ledge.

## A flyer

```json
{ "format": 1, "kind": "flyer", "boxes": { "folded": [0.9, 1.2], "spread": [2.6, 1.0] },
  "paces": { "walk": 0.08, "glide": { "speed": 0.45, "box": "spread", "turn": 4 }, "beat": { "speed": 0.3, "box": "spread", "turn": 8 }, "hover": 0 },
  "ways": { "land": { "slope": 1, "clip": "alight" }, "perch": { "on": "#minecraft:logs" } } }
```

Its kind gives it `fly`, `walk` and `drop`. A pace may have a box and a turn of its own: a glide is wide and slow to turn, so it goes through gaps on a beat. Landing is a crossing like a leap, with a place that must be level and clear for the spread box: the tree plays it.

## What a creature that exists already needs

| It is | It needs | It keeps |
|---|---|---|
| **One of the pack's, through EntityJS** | A body file and a tree; its script's goals taken out | Its model, clips and renderer |
| **The game's or a mod's that runs on goals** | The same two files, named for its entity type. The mod's goal goes first and holds every flag, so its own goals stand still | Its model. Its own attacks if they are goals: none run. Those in its own tick go on, and that is the risk: each has to be looked at |
| **One that runs on the game's Brain** (villager, warden, frog, breeze) | Not in the first versions: its behaviours ask no flags | |
| **Only better walking, and its own behaviour** | A body file and no tree: the mod's route stands in for its path finding | Everything else. Worth trying after the Leshy, not promised |
