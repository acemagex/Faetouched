---
title: "Stint Data Formats: Crafts"
summary: "How a Stint sequence takes several inputs and gives results, how rules read them by name, and a target's own idle time and distance."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/stint/schemas/sequence.schema.json
  - suite/stint/schemas/target.schema.json
depends_on:
  - suite/stint/docs/data-formats-targets-and-sequences.md
---
# Stint Data Formats: Crafts

A craft is a stint that takes things from the player and gives something new (0.14.0). It is an ordinary [target file and sequence file](data-formats-targets-and-sequences.md) with the keys on this page.

<!-- schema: stint_sequence -->
```json
{ "format": 1, "harvest": false,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "lay", "type": "mypack:lay", "input": [
      { "item": "#minecraft:planks", "count": 2, "name": "wood" },
      { "item": "minecraft:iron_ingot", "count": 1, "name": "metal" },
      { "item": "mypack:clamp", "count": 1, "returns": "on_complete" } ] },
    { "id": "strike", "type": "mypack:strike" } ],
  "results": [ { "id": "mypack:blade", "name": "blade" }, { "id": "minecraft:stick", "count": 2 } ],
  "yield": [ { "score": { "strike": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item", "subject": "blade" } } ] }
```

## Inputs

A step's `input` is one input or a list of 1 to 8. All of a list is drawn at once as the step begins, or none of it: a player who lacks one is told which, and the step waits for the next touch (as a stint's first step: [below](#a-first-step-that-refuses)).

- **The held stack is drawn from first** (0.21.0), then the first slot that fits, the off hand last. Of two woods that would both do, the player takes the one in hand.
- **One item never counts twice.** Inputs that name an item choose before those that name a tag; otherwise the first in the file does. Two overlapping tags can therefore fall short where the other order would do, so put the narrower one first.
- **`name`** (1 to 64 lower-case letters, digits and underscores) lets every later rule of the stint read what was drawn: a rule with `"subject": "metal"` is asked about that stack. It works in `yield` and `remains.run`, and in the `needs`, `length` and counts of **later** steps. A step's own are worked out before it draws, when its names mean nothing yet and a number read by one is 0. Where an input came from several stacks, the name means the first.
- **A `stint:set_props` step takes one input**, since its count is the number of props. So does any step type that draws for itself.

What was drawn stays in the target's record. It waits there when the player leaves, logs out or the server stops, and whoever goes on with the stint uses it. A reset or a target that is gone drops it at the target; a failed stint loses it.

### The item a workpiece was placed from

On a [workpiece](carving-and-tracing.md) a player placed from an item, every rule of the stint can also read **that item, by the name `placed_from`** (0.19.0): `"subject": "placed_from"` asks about the log or the stave being carved, components and all. No input and no result may have that name, and the load refuses a file that gives it to one.

- It is there from the start, in the target file's `numbers`, in `needs`, `length` and counts, and to the end, in `yield` and `remains.run`, though the harvest takes the piece before the outcomes run.
- A stint that gives `results` also counts it among what was used up, once its piece is gone (see 3 below), so a Qualia carry rule can bring the log's values onto the bow. A piece that stays (`"harvest": false`) is not counted yet: the stint that takes it counts it. Broken by hand, a finished piece gives nothing back either way.
- It is a copy to read. The item itself is spent with the piece and never given back, so an outcome that hands it out would pay it twice.
- Of several pieces in one target it is the first one's (in a `finish`, whose yields run block by block, each piece's own), and a piece placed by code has none.
- Give a craft one piece at a time (`max_size` 1, or 2 for a tall one). Of several, protection can refuse some: those taken are spent, and as nothing is made, no notice tells of them.

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [ { "id": "mark", "type": "stint:mark" }, { "id": "carve", "type": "stint:carve", "on_fail": "fail_stint", "settings": { "resolution": 16, "guide": { "boxes": [[7, 0, 7, 9, 16, 9]] } } } ],
  "results": [ { "id": "mypack:bow", "name": "bow" } ],
  "yield": [ { "run": { "type": "mypack:name_after_wood", "wood": "placed_from", "subject": "bow" } } ],
  "remains": { "items": [ { "id": "minecraft:stick", "count": 2 } ], "consume": true } }
```

## A first step that refuses

A stint's open steps are asked before it begins (0.21.0). When each refuses (its `needs`, its type, a missing input), nothing begins: the player reads why, holds nothing and keeps the target they held elsewhere, and no begin is told. Nothing is left on the target either, so anyone may try next or break it.

- **Its numbers wait.** What the target file's `numbers` drew at the first touch waits in the server's memory for a begin, so asking again draws no better ones. They are drawn anew once the target is another one (a block more or fewer, a piece placed from another item) and after a data load or a server start.
- **Each is worked out once.** `needs` and counts may be random: what a step said before the stint began is what it then draws.
- **One step is enough.** Of several open from the start, the stint begins with those that can. Once one has begun, those after it are asked anew, so a step may need what an optional one before it drew.
- **A mark has begun.** After `stint:mark` the stint is under way, so a second step that refuses waits for the next touch, and the player holds the target. Where a craft must not be held without its tool or its material, let that step be the first.

## The tool asked again

A step type may ask for the tool again at each act of a player's (0.24.0, `StepType.handAtEveryAct`); of Stint's own `stint:carve` does. Only what reads the main-hand stack alone is asked again: a `heddle:item_is` or `heddle:tool_can` with no `subject`, a rule of another mod that says so of itself (`readsStackAlone`), or those of them that an `all` joins with others. A chance, an input, `placed_from` or a script's condition is asked once, when the step begins.

- **Give it a `reason`.** A player who holds something else reads it beside the work, before it has begun and after. One given to the `all` is read of each.
- **Refused before the step hears of it,** an act takes no cell, scores nothing and is no failure. The player keeps the stint and may put the piece aside.
- **The client asks the same rules itself,** sent with what the step shows, so without the tool no chip is shown as cut. Chips cut just before it left the hand reach the server after that: for five ticks and the player's ping they still count.
- **Don't draw the tool itself as an `input`.** The held stack is drawn first, so a player with one of it would have none in hand from the first chip on.
- **Several files for one piece** that ask equally much of it but name different tools: nothing is said of a tool before the work has begun. One that asks more speaks for the piece, though it may then refuse it for its size. Say [which workpieces](#which-workpieces-a-target-file-is-for) each is for.
- **A worker that replays a recording** ([acts and replay](acts-and-replay.md)) must hold the tool too.

## Which workpieces a target file is for

Every workpiece is the same block, so by `blocks` alone the first file by ID takes them all. Since 0.21.0 a file can say which it is for:

<!-- schema: stint_target -->
```json
{ "format": 1, "kind": "heddle:block_blob", "blocks": "stint:workpiece", "max_size": 2, "floor": "none",
  "placed_from": ["#minecraft:birch_logs", "minecraft:jungle_log"], "pattern": "mypack:longbow", "sequence": "mypack:carve/longbow" }
```

| Key | Meaning |
|---|---|
| `placed_from` | The item the piece was [placed from](#the-item-a-workpiece-was-placed-from): an ID, a `#tag`, or a list of 1 to 64, any of which will do. An item that does not exist refuses the file. A piece placed by code has none |
| `pattern` | The pattern the piece was placed to be carved into: an ID, or a list of 1 to 64 |

- **A file that asks for both is asked first,** then one that asks for either, then the rest; equal ones by ID. So one file without either key can stand for every other wood.
- **Every piece of the target must fit.** A file they do not all fit is passed over as if it were not there, also when a mod names it outright (`StintApi.stints().begin` answers `NotThis`).
- **What is under way stays.** A stint in play goes on under its own file, and so does a piece put down half worked, or one reset by an operator.
- Both keys are refused on `heddle:zone` and `heddle:entity`, which are made of no blocks.

## Results

`results` is a list of 1 to 8 stacks (`id`, `count` from 1 to 64, default 1, and an optional `name`) given when the stint completes. An item that does not exist refuses the file at load.

1. The target is harvested, unless `harvest` is false (a station that stays).
2. The `yield` outcomes run. One with a result's name as its `subject` changes that stack alone. Results with no name are handled together with the harvest's drops, by outcomes with no `subject`.
3. Heddle's [made notice](../../heddle/docs/made-notice.md) is posted: its process is the sequence's ID, and what it lists as used up is what the taken workpiece was placed from and every input that does not come back. A Qualia [carry rule](../../qualia/docs/carry-rules.md) whose `target` is the sequence's ID so carries the wood's or the metal's values onto the result, reading every stack used up. (An input that comes back is not on that list; a rule reads it by its name.) It reaches a named result with `{ "slot": "blade" }`, and runs after the `yield`, so it replaces a value both of them set.
4. Everything goes to the player. What does not fit lies at their feet.

**A result is given once.** It is given with the end of the stint, in one tick, to a survival player who is there; with none, the finished stint waits for the next touch. When part of the target still stands after the harvest (a protected block, say), it could be worked again, so no result is given, no `yield` runs, and all the inputs go back. The same holds when the stint is reset from inside its own harvest.

`results` and [`finish`](data-formats-veins-order.md) are refused together: a finish takes and pays its target block by block.

## One station, one target

`"kind": "heddle:block"` makes each block a target of its own, so two anvils side by side are two stations with a player each. `heddle:block_blob` takes touching blocks as one.

**Breaking a station.** A `heddle:block` target (since 0.23.0 also a single block that another mod's kind finds) whose sequence says `"harvest": false` can be broken by hand: by the player at it, or by anyone once nobody is. Its stint ends, and what was laid in lies there. Explosions are refused as long as a stint waits on it, even one with nothing laid in. Any other target stays shut to all but creative players until its stint is over, like a vein; a [workpiece](carving-and-tracing.md) has rules of its own.

<!-- schema: stint_target -->
```json
{ "format": 1, "kind": "heddle:block", "blocks": "mypack:bench", "floor": "none", "sequence": "mypack:craft/blade",
  "session": { "idle_ticks": 6000, "max_distance": 12 } }
```

**`session`** sets how long the player may do nothing there, and how far they may go, before their session ends. The stint itself is not lost by that: it waits.

| Key | Default | Meaning |
|---|---|---|
| `idle_ticks` | 1,200 (one minute) | 1 to 72,000 ticks with no act. Refused where the sequence has a live session, which has no idle time |
| `max_distance` | 8 | 0 to 64 blocks from the target |

A changed value reaches the next session, not one under way. The kind is part of a target's saved identity, so changing a live file from `block_blob` to `block` orphans the stints under way on it.
