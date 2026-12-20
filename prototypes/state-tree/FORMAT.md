# Writing a creature's tree

One JSON file is a creature's whole behaviour. It reads the world through named **facts**, is always in one **state**, and leaves it through **doors**. `leshy.tree.json` and `wisp.tree.json` are complete examples; `shelf.json` lists every fact, task and aspect there is. Check a file with `node tree.js check <file>`; a file with one fault is not run. Then `node tree.js wild <file>`, a run at random: `unseen` are states never reached, `untaken` doors never taken (look whether they can be), `flickers` the times one door was taken thrice in a second. Its facts know nothing of each other: it may say `arrived` at 80 blocks off.

## The file

| Key | What |
|---|---|
| `format` | 1 |
| `creature`, `says` | the entity, and one line in plain words |
| `body` | the file beside it with this creature's own paces, boxes, and clips with their lengths and marks: take those names from it |
| `area` | only for one that guards a place and never leaves it: `{ "radius": 48, "under": 15 }` round its home, down to 15 blocks under the surface; or `"free": 5` in place of `under`, for one that lives below and leaves the top 5. No door is needed to keep it in: no way leads out, and whoever is outside is nobody to it |
| `comes_back` | `"fresh"`: after its land was unloaded it begins at `start`, with full health, where it last stood well. Left out, it comes back as it was |
| `start` | the state it begins in |
| `numbers` | what the author may turn: `"grab_range": { "value": 3, "says": "blocks off at which it grabs" }` |
| `facts` | what it knows: `"gap": { "type": "distance", "to": "prey" }` |
| `memory` | what it keeps: `"throw_at": { "is": "place", "says": "..." }`; `is` is number, yesno, creature or place |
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
| `set` | memory written on entering: `{ "throw_at": "wall" }`. To count: `{ "blows": "blows + 1" }`, and `{ "blows": "0" }` where the count begins |
| `commits` | `true`: a move. Nothing around it breaks it off: no outer door, no outer limit. Outer tasks wait, and go on when it ends. Its own doors count, and `anytime`, but for what it `ignores` |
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

## Facts

Use a type from `shelf.json` where there is one (`distance`, `light`, `since_hurt`). Anything else comes from a Heddle rule: `{ "type": "rule", "condition": { ... } }` gives a yes or no; `{ "type": "rule", "quantity": { ... }, "range": [0, 20] }` gives a number, and says between what. Use only rule names that are listed under `rules` in `shelf.json`, or that the brief gives you.

## Conditions and numbers

Text, as you would say it: `gap < 5 and not steep`, `going == 'no_way' or time_here >= 20`, `has(prey)`.

- `and or not`, `< <= > >= == !=`, `+ - * /`, `min(a, b)`, `max(a, b)`, brackets. No `&&`, no functions of your own.
- Names are the file's facts, numbers and memory, and `time_here`: ticks in the state that owns the door.
- A creature or a place is asked `has(prey)`, or whether it is the same as another: `traveller != paid_by`. A distance to nobody is 999.
- A setting that takes a number takes such a text too. Every 20 ticks are a second.

## What makes a good tree

- **A move nobody may break off `commits`,** and lies inside the state it interrupts (`hunt.leap` in `hunt`), so that the way and the hunt go on after it. It ends by `then` or `otherwise`.
- **Leave a gap between the doors of two states that lead to each other:** jog beyond 6, walk again under 4.
- **A state that goes somewhere** (`go_to`) names its `ways`, and has, there or on the states inside, doors for `going == 'no_way'`, for `going == 'arrived'`, and for each crossing it allows: `crossing == 'leap'`, to a state that commits and does `{ "type": "cross" }`. The way plays the crossing, clips and all.
- **A time you plan is a door:** `time_here >= 200`. `most` and `otherwise` are the safety net, for when something has gone wrong.
- **Hold a pose** with `"while": { "pose": "palm_out" }`. `play` is for a clip played once, after which something follows.
- **Undo nothing by hand.** What must end with a state belongs in `while`.
