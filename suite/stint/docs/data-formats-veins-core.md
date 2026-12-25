---
title: "Stint Data Formats: Core Vein Step Types"
summary: "Schema-validated JSON settings for Stint vein steps: stint:set_props, stint:beat, stint:drive, and stint:recall."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/stint/schemas/sequence.schema.json
  - suite/stint/src/main/java/dev/acemagex/stint/step/**
depends_on:
  - suite/stint/docs/veins.md
---
# Stint Data Formats: Core Vein Step Types

## The vein's step types (0.2.0, 0.3.0)

Four step types on Stint's shelf, for ores and anything shaped like them. Each takes its settings under `"settings"`.

**`stint:set_props`** sets props (spikes) on the target's exposed faces, one per click, at the centre of the grid cell clicked; a click on a set prop takes it back. Never optional. Its count is its `input`'s count (drawn when the step begins: a player without them is refused then) or its own `count`; one of the two is required.

| Setting | Default | Meaning |
|---|---|---|
| `prop` | required | Heddle's prop model: `{ "item": { "id": <item ID> } }`, `{ "block": { "Name": <block ID>, "Properties": {...} } }`, or `{ "model": "<ns>:heddle_prop/<path>" }` |
| `count` | the input's count | A quantity; at most 8 (more is clamped) |
| `grid` | 2 | Cells a face edge, 1 to 4 |
| `min_spacing` | 1.5 | Least distance between two props, 0 to 8 blocks |
| `max_gap` | 12 | Longest path over exposed faces from the last prop to a new one, and from the last back to the first, 0 to 32 blocks; 0 turns the check off |
| `pose` | half size, standing on the face | Heddle's `PropPose` form |
| `set_ticks` | 6 | How long a set prop takes to settle, 0 to 40 |
| `sound` | none | A sound event, played where a prop is set |
| `draw` (0.3.0) | `"at_begin"` | `"at_begin"`: the input is drawn whole when the step begins; `"each"`: one is drawn as each prop is set (the player needs one to begin, and is refused "you need another" when out) |
| `take_back` (0.3.0) | `true` | Whether a click on a set prop takes it back: its accuracy leaves the score, its ideal place is free again, and an input drawn for it (`"each"`) serves the next prop; `false`: the click is refused ("there is one there already") |
| `min_count` (0.3.0) | 0 | The least props before the step may complete, 0 to 8: the count wanted is the larger of this and `count`. With an input it needs `draw: "each"` (the load refuses otherwise) |
| `placement` (0.3.0) | `"strict"` | `"strict"` refuses a prop too close or too far over the faces; `"lenient"` sets it, scored by where it stands, so a step with no take-back is never stranded (a buried face or a cell already taken is still refused) |
| `score` (0.3.0) | `"set"` | The step's score: `"set"`, 1 once complete (0.2.0's meaning); `"accuracy"`, the mean of its props' accuracy over the count wanted |
| `accuracy_radius` (0.3.0) | 1 | Blocks from an ideal place at which a prop's accuracy falls to 0, 0.05 to 8 |
| `layout` (0.8.0) | `"spread"` | Where the ideal places lie: `"spread"`, as far apart over the open faces as they allow; `"sphere"`, evenly round the whole target's outer shell, buried faces included, whatever is dug. A prop still goes on an open face only: an ideal place under rock is reached by digging |
| `sounding` (0.15.0) | none | Hides the ideal places, to be found by tapping: [a vein by ear](data-formats-veins-ear.md) |

A refusal says why: the face is buried (a full block or another member beside it), too close to another, too far from the last over the faces, not part of it. Before the step begins, a vein whose exposed faces cannot take `count` props at the spacing refuses it ("uncover more of it"), so nothing is drawn; under `"lenient"` placement the check needs only free cells.

**Spike accuracy (0.3.0).** With `score: "accuracy"` the step picks its ideal places when it begins: as many as the count wanted, spread as far apart over the target's exposed faces as the grid allows, the first nearest the target's centre; the pick is deterministic, and every watcher is shown the untaken ones as faint markers. A prop set scores against the nearest untaken ideal place, 1 on it and falling to 0 at `accuracy_radius`; that place is then taken, unless the prop scores 0. Every prop is scored by where it stands, whatever the strict rules would say (on a one-block vein, a spike on its marker scores 1 though its cells sit closer than the spacing); far from every untaken marker it scores 0 and takes none, as the author asked: a badly placed spike gives 0. A strict step with no take-back passes as it stands when no legal cell is left, so it never strands its player either.

**`stint:recall` is deprecated since 0.14.0** and goes in a later version. Name no new target's sequence with it: Stint warns at load for each target that does. To take it out of a sequence in use, write a new file without it, point the target there, and keep the old file: a stint plays only on the steps it began with, so one begun with the step finishes with it. Once the step is gone such a file no longer loads, and its begun stints wait, refused with the reason, until an operator's `/stint reset` lets the target begin anew.

**`stint:recall`** (0.3.0) is the memory step: the target shows a sequence of flashes, and the player repeats it, one left-click an anchor, in one attempt. Never optional; it passes with the share of the sequence repeated right (a miss lowers the score and never fails the stint: the builder's floor holds). Leaving keeps the attempt open, its answers kept and the showing not repeated: the next holder answers on from where it stood. Before the showing ends, an answer is refused ("watch first"); a right-click asks for it again while `replays` are left and nothing has been answered. The step is not begun while the target shows fewer than 2 blocks with an exposed face and no props stand in ("uncover more of it": a one-block glimpse is no memory game); should nothing be left to flash at begin, it passes with 0. Taken up again before any answer, a showing nobody held as it began (it began as its holder left) is shown; any other take-up changes nothing. On a notch or prop, the point's whole block glows faintly on its exposed faces as the point flashes, so it can be found from the far side.

| Setting | Default | Meaning |
|---|---|---|
| `from` | `"faces"` | What flashes: `"faces"`, the target's blocks (a flashed block lights on every exposed face, and any face of it is right); `"notches"`, the notches along the web of the `set_props` step named by `along` (judged on the hit point within `radius`); `"props"`, that step's props (the same). Notches with no web (under 3 props, a prop off the path, past 63 notches) fall back to the props, and under 2 props to the blocks |
| `along` | none | A `set_props` step earlier in the sequence; required by `"notches"` and `"props"` |
| `notches_per_gap` | 2 | Notches a gap of the web, 1 to 8 |
| `length` | required | A quantity: the flashes in the sequence, 1 to 16 |
| `repeats` | `"apart"` | `"never"` (each anchor once, the length cut to the pool), `"apart"` (never twice in a row), `"any"` |
| `flash_ticks` | 10 | Ticks a flash is lit, 2 to 40 |
| `gap_ticks` | 6 | Ticks between flashes, 2 to 40 (a repeat never reads as one long flash); with the others, `lead_ticks + 16 × (flash_ticks + gap_ticks)` at most 600, half the session's idle limit |
| `lead_ticks` | 20 | Ticks before the first flash, 0 to 100 |
| `replays` | 0 | Times the showing may be asked for again, 0 to 3 (with `loop`, a right-click asks for none and says nothing) |
| `loop` (0.4.0) | `false` | The showing repeats, pass after pass with `loop_gap_ticks` between, until the first answer, then stops; answering stays one attempt. `false`: one pass, as 0.3.1 |
| `loop_gap_ticks` (0.4.0) | 40 | The pause between a looping showing's passes, 2 to 200 (at least 2, as `gap_ticks`: a pass's last flash and the next pass's first may be the same block) |
| `outline` (0.5.0) | none | Each flash also drawn as its block's outline (its 12 edges, a hair outside the cube) while it is lit: `{ "colour": <ARGB, required>, "width": "thin" \| "medium" \| "thick" (medium), "through": <true> }`. `width` is in fixed pixels (1.5, 2.5, 4; the game's selection box grows with a wide window, these do not). `through`: seen through everything (drawn after the translucent terrain with no depth test), unless the player's `outline_through` in `heddle-client.toml` is false; `false`: hidden by what stands in front. Unknown keys refused. None: 0.4.0's drawings exactly |
| `outline.colour` `"flash"` (0.6.0) | | The outline drawn in each flash's own colour (with `spectrum`, its place in the order), so a flash behind rock keeps its colour |
| `sound_pitch` (0.6.0) | 1 | The flash sound's pitch, 0.5 to 2. Volume is not offered: the game clamps a sound's volume to 1, so loudness comes from the sound chosen |
| `answer_sound` (0.6.0) | none | A note the server plays at the answered point on each right answer, so every watcher hears it: `{ "id": <sound event, at most 64 characters, required>, "pitch": 0.5-2 (1), "step": 0-12 semitones (2) }`. The k-th right answer (from 0) plays at `pitch x 2^(k x step / 12)`, at most 2. Not in the shown data |
| `fade_in` (0.6.0) | none | Each flash fades in as `(t / (share x flash_ticks))^exponent`: `{ "share": 0.05-1 (0.6), "exponent": 1-8 (3) }`. None: a flash lights at once |
| `spectrum` (0.6.0) | `false` | Flash i of n drawn at hue 270 x i / (n - 1) degrees (red to violet), fully saturated, with `colour`'s alpha; one flash is red |
| `highlight` (0.6.0) | none | A right answer highlighted on every client: a block pool's answered block outlined, a point pool's spot drawn as a 0.6-block decal fading: `{ "colour": <ARGB> (hit_colour), "ticks": 4-60 (16) }`. The last right spot of a step that passes on it is kept for its ticks; a tier-1 stint completes on its last answer and that block is harvested at once, so it has none |
| `dots` (0.6.0) | none | A dot on the web at each notch, every point a flash may use: `{ "colour": <ARGB, required>, "length": 0.04-0.5 blocks (0.12) }`. Drawn only where a web is |
| `on_miss` | `"end"` | `"end"`: one shot, the first miss ends the attempt; `"continue"`: every flash is answered, the score the share right |
| `radius` | 0.3 | Blocks from a notch or prop within which a hit is right, 0.05 to 1 |
| `texture` | `minecraft:textures/block/white_concrete.png` | The flash's texture, at most 64 characters (a placeholder) |
| `colour`, `hit_colour`, `miss_colour` | white, gold, red | ARGB colours, whole numbers written signed or unsigned (`4292915264` is the gold), the colours of the flash and of an answer right or wrong |
| `sound` | none | A sound event, at most 64 characters, played on each client as each flash lights, where it lights |

The showing is timed on the level's game time and sent in the step's shown data, so every watcher sees the same flashes at the same moment, and every answer, right or wrong, as it is given.

**`stint:beat`** (0.2.0, kept on the shelf unchanged; the pack's veins no longer use it since 0.3.0, the author's call of 2026-12-12) is the timed strike: a beat every `period` ticks, struck on the vein (`count` beats) or along the web joining an earlier `set_props` step's props (`along`: `notches_per_gap` beats each gap, k props making k gaps, at most 63). It passes with the share of beats hit, also when its player leaves. Settings: `period` (2 to 100, default 10), `window` (below half the period, default 2), `count` (a quantity, 1 to 120), `along` (a step ID), `notches_per_gap` (1 to 8, default 3), `aim` (`"vein"`: any member; `"notch"`: the block under that beat's notch; default notch along a web), `crack` (a texture path, the decal at a notch hit), `sound` (a sound event on each beat). One of `count` and `along` is required.

**`stint:drive`** drives an earlier `set_props` step's props in, `stagger` ticks apart (default 4), each over `drive_ticks` (default 8) to `depth` blocks (default 0.35), then plays `effect` (a Heddle effect, [Heddle's scenes page](../../heddle/docs/scenes-props-and-drawings.md)) at each prop (`effect_at: "props"`) or once (`"centre"`), and passes; `props` names the step; `sound` plays as each prop starts in.

The two tiers of a vein with the memory step (0.3.0; its namespace for `mypack`):

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "memory", "type": "stint:recall", "on_fail": "count_as_missed", "settings": { "from": "faces", "length": 5 } } ],
  "yield": [ { "score": { "memory": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item" } } ] }
```

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "spikes", "type": "stint:set_props",
      "input": { "item": "mypack:spike", "count": 3, "returns": "on_complete" },
      "settings": { "prop": { "item": { "id": "mypack:spike" } }, "draw": "each", "take_back": false, "min_count": 3, "placement": "lenient", "score": "accuracy" } },
    { "id": "memory", "type": "stint:recall", "on_fail": "count_as_missed", "settings": { "from": "notches", "along": "spikes", "length": 6, "radius": 0.3 } },
    { "id": "drive", "type": "stint:drive", "settings": { "props": "spikes", "effect": "mypack:vein_split" } } ],
  "yield": [ { "score": { "spikes": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item" } },
             { "score": { "memory": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:memory_quale", "carrier": "item" } } ] }
```

In the second example's yield: the spikes' accuracy feeds Cut, and the memory step a quale of its own (named `mypack:memory_quale` here; the pack picks it). Each yield entry reads the scores of the steps it names, so nothing more is needed from Stint.

The two tiers as 0.2.0 built them, on the beat:

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "strike", "type": "stint:beat", "on_fail": "count_as_missed",
      "settings": { "period": 10, "window": 2,
        "count": { "type": "clamp", "value": { "type": "sum", "terms": [ { "type": "target_number", "name": "size" }, 4 ] }, "min": 12, "max": 60 } } } ],
  "yield": [ { "score": { "strike": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item" } } ] }
```

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "spikes", "type": "stint:set_props",
      "input": { "item": "mypack:spike", "count": { "type": "clamp", "value": { "type": "round", "value": { "type": "product", "factors": [ { "type": "target_number", "name": "size" }, 0.1 ] } }, "min": 2, "max": 4 }, "returns": "on_complete" },
      "settings": { "prop": { "item": { "id": "mypack:spike" } }, "grid": 2, "min_spacing": 1.5, "max_gap": 12 } },
    { "id": "strike", "type": "stint:beat", "on_fail": "count_as_missed", "settings": { "period": 10, "window": 2, "along": "spikes", "notches_per_gap": 3 } },
    { "id": "drive", "type": "stint:drive", "settings": { "props": "spikes", "effect": "mypack:vein_split", "stagger": 4, "drive_ticks": 8 } } ],
  "yield": [ { "score": { "strike": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item" } } ] }
```

Checked when the files load, beyond the schema: a `set_props` step and a `beat` step are each required, never optional (two open at once would share one scene, or one run); a `set_props` step names an input or a count; `along` and `props` name a `set_props` step earlier in the sequence; a beat's `window` is below half its `period`; `aim: "notch"` needs `along`; a `recall` step is never optional, its showing bounded and its IDs at most 64 characters; a `set_props` step with an input and a `min_count` draws each (0.3.0). A tier-2 vein's sequence passes the builder's floor like any other: no `fail_stint`, no live session, the harvest on.
