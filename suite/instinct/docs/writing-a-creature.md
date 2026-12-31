---
title: "Writing a Creature"
summary: "The guide an agent writes a creature from: states, doors, facts, tasks, what holds, and a whole fox that the tests check and play."
kind: guide
status: active
updated: 2026-12-26
covers:
  - suite/instinct/schemas/**
---

# Writing a Creature

One JSON file is a creature's whole behaviour. It reads the world through named **facts**, is always in one **state**, and leaves it through **doors**. This page is all you need to write one; `node tools/instinct.js shelf` lists every fact, task and aspect there is, with their settings. The examples on this page are checked and played by Instinct's tests.

## Check it, and run it

```
node tools/instinct.js check fox.tree.json        everything wrong, each with its place and its cure; a file with one fault is not run
node tools/instinct.js wild fox.tree.json         facts at random: states never reached, doors never taken, going to and fro
node tools/instinct.js play fox-flees.json        a story: facts by tick, with what is expected; "as told" or each WRONG
node tools/instinct.js stories stories/           every story in a folder
node tools/instinct.js picture fox.tree.json      the tree in plain words
node tools/instinct.js shelf                      every kind of fact, task and aspect
```

Fix every `wrong` line, and read every `look` line. In `wild`, a state never reached or a door never taken is worth a story; "to and fro" means two doors take turns every tick. Its facts know nothing of each other: it may say `arrived` at 80 blocks off.

## A whole creature

A fox that rests by day, roams round its den by night, runs home from a player, and cowers there until they are gone. Its body file, beside it, names its paces, boxes and clips:

<!-- schema: instinct_body -->
```json
{ "paces": { "still": 0, "trot": 0.1, "run": 0.25 }, "boxes": { "standing": [0.6, 0.7] }, "clips": {} }
```

<!-- schema: instinct_tree -->
```json
{
  "format": 1,
  "creature": "minecraft:fox",
  "says": "Rests by day, roams round its den by night, runs home from a player and cowers there.",
  "body": "fox.body.json",
  "start": "rest",
  "numbers": {
    "wary_range": { "value": 12, "unit": "blocks", "says": "blocks at which it notices a player on their feet" },
    "safe_range": { "value": 20, "unit": "blocks", "says": "blocks off at which a player no longer frightens it" }
  },
  "facts": {
    "player": { "type": "player_near", "stands": "wary_range", "crouches": 6 },
    "player_gap": { "type": "distance", "to": "player" },
    "light": { "type": "light" },
    "home": { "type": "home" },
    "going": { "type": "going" }
  },
  "states": {
    "rest": {
      "says": "Curls up by day.",
      "while": { "pace": "still", "box": "standing" },
      "stays": true,
      "go": [
        { "to": "flee", "when": "player_gap < 4" },
        { "to": "roam", "when": "light < 6" }
      ]
    },
    "roam": {
      "says": "Wanders round its den at night.",
      "while": { "pace": "trot", "box": "standing" },
      "do": [{ "type": "wander", "within": 16, "round": "home" }],
      "stays": true,
      "go": [
        { "to": "flee", "when": "has(player)" },
        { "to": "rest", "when": "light >= 10" }
      ]
    },
    "flee": {
      "says": "Runs home from the player.",
      "while": { "pace": "run", "box": "standing", "ways": ["walk"] },
      "do": [{ "type": "go_to", "to": "home", "within": 2 }],
      "most": 400,
      "otherwise": "rest",
      "go": [
        { "to": "cower", "when": "going == 'arrived' or going == 'no_way'" },
        { "to": "rest", "when": "player_gap > safe_range" }
      ]
    },
    "cower": {
      "says": "Crouches where it is and watches them.",
      "while": { "pace": "still", "box": "standing" },
      "do": [{ "type": "face", "to": "player" }],
      "stays": true,
      "go": [{ "to": "rest", "when": "player_gap > safe_range" }]
    }
  }
}
```

## The file

| Key | What |
|---|---|
| `format` | 1 |
| `creature`, `says` | the entity, and one line in plain words |
| `body` | the file beside it with this creature's own paces, boxes, and clips with their lengths and marks: take those names from it |
| `area` | only for one that guards a place and never leaves it: `{ "radius": 48, "under": 15 }`, a sphere round its home, at most 256 blocks to every side, down to 15 blocks under the surface; or `"free": 5` in place of `under`, for one that lives below and leaves the top 5. Whoever is outside is nobody to it, its edge and floor hold it, and to a `go_to` that would lead out `going` is `no_way` ([the area](area.md)). Only a command calls it out: give it a door home for then, by the distance to `home` |
| `comes_back` | `"fresh"`: after its land was unloaded it begins at `start`, with full health, where it last stood well, or at home if that is blocked. Left out, it comes back as it was |
| `start` | the state it begins in |
| `numbers` | what the author may turn: `"grab_range": { "value": 3, "unit": "blocks", "says": "blocks off at which it grabs" }`. `unit` may be left out |
| `facts` | what it knows: `"gap": { "type": "distance", "to": "prey" }` |
| `memory` | what it keeps: `"throw_at": { "is": "place", "says": "..." }`; `is` is number, yesno, creature, place or crossing; a number may have a `unit` |
| `anytime` | doors that are asked in every state, before any other |
| `states` | every state, by its full name |

## A state

Its name is its place: `hunt.sprint` lies inside `hunt`. In `hunt.sprint`, `hunt` is active too, and its tasks, its `while` and its doors count.

| Key | What |
|---|---|
| `says` | one line in plain words (always) |
| `while` | what holds as long as the state does, and ends with it however it ends: `{ "pace": "jog", "box": "upright" }`. An inner state's word beats an outer one's. To hold only between two marks of the clip it plays: `"grip": { "is": "prey", "from": "closed", "until": "let_go" }` (either end may be left out) |
| `do` | tasks, begun together when the state is entered |
| `go` | doors, asked every tick |
| `then` | doors taken when every task that ends by itself has ended |
| `otherwise` | the state to go to, at once and ending all its tasks, when a task fails, a `while` cannot be kept, or `most` runs out. A state without one uses the nearest around it. Needed where something can fail or run out |
| `stays` or `most` | `true`: it may last for ever; or the most ticks it may take. Either covers the states inside as well, and `most` then counts from entering the outer one. A state with no others inside needs one of the two, unless a task in it ends by itself |
| `start` | in a state with others inside: which of them it begins in |
| `needs`, `rest` | a condition without which it cannot be entered; ticks before it can be entered again, counted from when it is left, however it ended. After a miss only: a fact `{ "type": "since_state", "state": "grab.miss" }`, asked in the door |
| `set` | memory written on entering: `{ "throw_at": "wall" }`. To count: `{ "blows": "blows + 1" }`, and `{ "blows": "0" }` where the count begins. `random(60, 200)` only here |
| `commits` | `true`: a move. Nothing around it breaks it off: no outer door, no outer limit. Outer tasks wait, and go on when it ends. Its own doors count, and `anytime`, but for what it `ignores`. A move never `stays`: it ends by `then`, or by `most` with `otherwise` |
| `ignores` | states of `anytime` that cannot interrupt this one, nor the states inside it |

## Doors

A door is `{ "to": "gore", "when": "gap < gore_range and off < 25" }`. In a list **the first that opens is taken**, so order is priority. The order each tick: `anytime`; `go`; `otherwise` where something failed; `then`; `otherwise` where time ran out; each asked of the innermost state first, then of each state around it, as far as one that `commits`. One change a tick at most.

- The checker and the log number doors from 1: `hunt.jog.go[2]` is the second.
- A door to a state that is active already is not asked: a state need not ignore itself, and `go` from `hunt.jog` to `hunt` is refused.
- A door into an inner state enters the states around it too, with their `set`, `needs` and `rest`. `needs` is asked first, then `set` is done, then `start` is asked.
- Two doors of `anytime` that can both be open: say in one of the states that it `ignores` the other.
- The last door of `then` and `start` has no `when`: it must always open. `"then": "recover"` is short for one such door.
- A state whose `needs` or `rest` refuses is passed over, and the next door asked.
- A choice among several: `{ "pick": "odds", "of": [{ "to": "a", "odds": 1 }, { "to": "b", "odds": "slyness" }] }`, or `"pick": "best"` with a `score` each. A choice may have a `when`.
- Every state must be left somehow: a door, `then`, `otherwise` or `most`, here or around it, or a door of `anytime`.

## Facts

Use a type from `shelf` where there is one (`distance`, `light`, `since_hurt`). Anything else comes from a Heddle rule: `{ "type": "rule", "condition": { ... } }` gives a yes or no; `{ "type": "rule", "quantity": { ... }, "range": [0, 20] }` gives a number, and says between what. Use only rule names `shelf` lists, or that a declarations file beside the tree declares (`*.declares.json`, [data formats](data-formats.md)); a rule nobody knows is a `look` line.

## Conditions and numbers

Text, as you would say it: `gap < 5 and not steep`, `going == 'no_way' or time_here >= 20`, `has(prey)`.

- `and or not`, `< <= > >= == !=`, `+ - * /`, `min(a, b)`, `max(a, b)`, brackets. No `&&`, no functions of your own.
- Names are the file's facts, numbers and memory, and `time_here`: ticks in the state that owns the door.
- A creature or a place is asked `has(prey)`, or whether it is the same as another: `traveller != paid_by`. A distance to nobody is 999.
- **Units:** facts have them (`gap` blocks, `off` degrees, `time_here` ticks; `shelf` says each), numbers and memory may. Two numbers compared, added or taken one from the other must be of one unit, or one of them of none: `time_here > gap` is refused. A `most` or `rest` is in ticks.
- A setting that takes a number takes such a text too. Every 20 ticks are a second.

## Stories

A story is a creature's test: facts by tick, with what is expected. Facts begin as "nobody about" and stay as a step last set them.

<!-- schema: instinct_story -->
```json
{
  "tree": "fox.tree.json",
  "says": "At night a player comes near: it runs home, cowers, and rests once they are gone.",
  "steps": [
    { "at": 2, "facts": { "light": 3 }, "expect": "roam" },
    { "at": 10, "facts": { "player": "player", "player_gap": 10, "going": "under_way" }, "expect": "flee", "holds": { "pace": "run" } },
    { "at": 30, "facts": { "going": "arrived" }, "expect": "cower" },
    { "at": 50, "facts": { "player": null, "player_gap": 999 }, "expect": "rest" },
    { "at": 51, "expect": "roam" }
  ]
}
```

A step may also say what the world did: `"fail": { "go_to": "walled in" }`, `"done": ["play"]`, `"lose": { "grip": "they logged out" }`, `"roll": 0.1` (what chance gives next), `"settle": "a reload"`. See [data formats](data-formats.md).

## What makes a good tree

- **A move nobody may break off `commits`,** and lies inside the state it interrupts (`hunt.leap` in `hunt`), so that the way and the hunt go on after it. It ends by `then` or `otherwise`.
- **Leave a gap between the doors of two states that lead to each other:** jog beyond 6, walk again under 4.
- **A state that goes somewhere** (`go_to`) names its `ways` (one that [flies](way-finding-air.md) needs none, since 0.33.0), and has, there or on the states inside, doors for `going == 'no_way'`, for `going == 'arrived'`, and for each crossing it allows: `crossing == 'leap'`, to a state that commits and does `{ "type": "cross" }`. The script registered for the type moves and draws it ([Crossings](in-the-game.md#crossings)); without one `leap` among its `ways` does nothing.
- **A time you plan is a door:** `time_here >= 200`. `most` and `otherwise` are the safety net, for when something has gone wrong.
- **`play` is for a clip played once,** after which something follows. A pose held as long as the state lasts (`pose`) is on the shelf, and the game refuses it so far, as it does [a few other words](not-built.md#words-the-game-refuses).
- **Undo nothing by hand.** What must end with a state belongs in `while`.
- **Write a story for each thing the designer asked,** and one for each door `wild` never took.
