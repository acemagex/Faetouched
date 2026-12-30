---
title: "Cantrip Data Formats: Making Staves & Gems"
summary: "Five Heddle outcomes that make a staff, carve a glyph, enchant, cut a gem and teach a cut; two conditions that ask before the work; the broken staff."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/staff/Making.java
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/staff/MakeSettings.java
  - suite/cantrip/src/main/java/dev/acemagex/cantrip/staff/Asking.java
  - suite/cantrip/schemas/rules.schema.json
depends_on:
  - suite/cantrip/docs/architecture.md
---
# Cantrip Data Formats: Making Staves & Gems

Cantrip makes nothing by itself. It gives Heddle five outcomes, and a pack's own files say when they run: a Stint sequence's `yield`, a loot table, a machine's recipe. Cantrip names no other mod for this, and has no recipe or price of its own.

| Outcome | What it does | What it refuses |
|---|---|---|
| `cantrip:make_staff` | Gives a plain staff item its frame and its wood | A staff that has a frame or a wood |
| `cantrip:carve_glyph` | Carves a glyph on a face | A face that has a glyph; a staff with no face left |
| `cantrip:enchant_staff` | Puts an enchantment on a staff | A staff that has one |
| `cantrip:cut_gem` | Cuts raw gems into a spell of their type | A cut the acting player does not know |
| `cantrip:learn_spell` | Teaches the acting player a cut | Nothing: a cut they know stays known |

**What is made is for good.** A frame, a wood, a glyph, an enchantment and a cut are never made over; only gems are swapped, at the workstation or on a [staff stand](workshop.md#the-staff-stand). An outcome that is refused changes nothing and tells the acting player why, over their hotbar. The operator's `/cantrip` commands still write over anything.

## What they work on

Four of them work on **the stacks about to be given**: every staff item among them, or every raw gem of the spell's type. Other stacks are left alone. With `"subject": "<name>"` an outcome works on that one named stack.

<!-- schema: cantrip-rule -->
```json
{ "type": "cantrip:make_staff", "frame": "mypack:tall", "log": "log", "subject": "staff" }
```

- `frame` (required): a [frame file](data-formats-staff-and-curios.md)'s ID.
- `wood`: a wood file's ID. Left out, the staff is of plain wood, which gives nothing.
- `log`, in place of `wood`: the name of the item or block the staff was carved from. The staff is of the wood whose `logs` name it, and of plain wood when none does.

<!-- schema: cantrip-rule -->
```json
{ "type": "cantrip:carve_glyph", "glyph": "mypack:split", "face": 2, "from": "staff" }
```

- `glyph` (required): a glyph file's ID.
- `face`: 1 to 4, or a [quantity](../../heddle/docs/index.md) that comes to one. Left out, it is the first face with no glyph. A quantity that comes to anything else carves nothing.

<!-- schema: cantrip-rule -->
```json
{ "type": "cantrip:enchant_staff", "enchantment": "mypack:echo", "from": "staff" }
```

<!-- schema: cantrip-rule -->
```json
{ "type": "cantrip:cut_gem", "spell": "mypack:ember", "known": false }
```

- `spell` (required): the spell to cut into. Each belongs to one gem type at most, so it says which raw gems are cut. The cut gem keeps the raw one's name and whatever other mods put on it.
- `known`: whether the acting player must know the cut (default true). With false, anyone's rule cuts it, and so does a machine's, which has no player.

<!-- schema: cantrip-rule -->
```json
{ "type": "cantrip:learn_spell", "spell": "mypack:ember" }
```

`cantrip:learn_spell` works on the rule's acting player and on no stack. What they know is kept through death.

## Working on a staff that was used up

Work that uses up the player's staff and gives a new stack as its result would hand back a bare one. `from` names the staff that was used up: **that staff itself is given in place of the first staff item in the results**, with its gems, its charges, its name and its owner, and with the new part on it. When the work is refused it comes back as it was.

<!-- schema: cantrip-rule -->
```json
{ "type": "cantrip:carve_glyph", "glyph": "mypack:split", "face": 2, "from": "staff", "subject": "carved" }
```

Here `staff` is what the stint used up and `carved` is its result.

`cantrip:cut_gem` has `from` too, for a raw gem that was used up; the result it replaces is the gem type's cut item. `cantrip:make_staff` has none: it starts from a plain staff item.

The refusal comes at the end of the work. Whatever else the stint used up is gone by then, so a file asks first.

## Asking before the work

Two conditions (`0.13.0`) say no before anything is used up, for the `needs` of a Stint step or any other place a Heddle condition goes.

<!-- schema: cantrip-rule -->
```json
{ "type": "cantrip:staff_takes", "glyph": "mypack:split", "face": 2 }
```

`cantrip:staff_takes` asks the staff in question (in a step's `needs`, the one in the main hand) whether it would take a part. It names exactly one of `frame`, `glyph` and `enchantment`; `face` goes with a glyph only, and left out it means the first face with none. The answer is the outcome's own: it says yes when that work would be done, and no in the same words when it would be refused. The staff is not changed.

<!-- schema: cantrip-rule -->
```json
{ "type": "cantrip:knows_spell", "spell": "mypack:ember" }
```

`cantrip:knows_spell` asks whether the acting player knows a cut. Its no does not name the cut. To let a cut be learned once only, put it inside Heddle's `not` with a `reason` of your own. A spell no file has is answered with no and a line in the server log, and inside `not` that no is a yes: check the log when you name a new spell there.

Both answer on the server only.

## A whole staff, from a stave to a glyph

Two [Stint](../../stint/docs/index.md) sequences as a pack may write them. The first carves a workpiece free and makes the staff; `placed_from` is the log it was placed from, which Stint names since its `0.19.0` (before, the staff is of plain wood).

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [ { "id": "carve", "type": "stint:carve", "on_fail": "fail_stint", "settings": { "resolution": 16, "guide": { "workpiece": true } } } ],
  "results": [ { "id": "mypack:staff", "name": "staff" } ],
  "yield": [ { "run": { "type": "cantrip:make_staff", "frame": "mypack:tall", "log": "placed_from", "subject": "staff" } } ],
  "remains": { "items": [ { "id": "cantrip:broken_staff" } ], "consume": true } }
```

The second takes that staff at a station, asks before the line begins, and gives back the same staff with a glyph on its first free face.

<!-- schema: stint_sequence -->
```json
{ "format": 1, "harvest": false,
  "steps": [ { "id": "trace", "type": "stint:trace",
    "needs": { "type": "cantrip:staff_takes", "glyph": "mypack:split" },
    "input": { "item": "mypack:staff", "count": 1, "name": "old" },
    "settings": { "path": { "type": "stint:points", "paths": [ { "points": [[0.25, 1.001, 0.5], [0.75, 1.001, 0.5]], "face": "up" } ] }, "tolerance": 0.12, "complete": 0.8 } } ],
  "results": [ { "id": "mypack:staff", "name": "carved" } ],
  "yield": [ { "run": { "type": "cantrip:carve_glyph", "glyph": "mypack:split", "from": "old", "subject": "carved" } } ] }
```

A line is covered in pieces as long as its `tolerance`. This one is half a block long and so has five: at 0.8, one of them may be missing. At 0.85 all five would be needed, and a stroke that stops exactly at the end of the line leaves the short last one out.

## Mistakes in a file

A rule with a missing or unknown setting refuses the file at load, with the reason. Frames, glyphs and the rest are read after rules may be, so a name that no file has is found when the outcome first runs: it does nothing, and says so once in the server's log. The same holds for a `from` that names nothing, and for an outcome with no staff or raw gem to work on. A `log` that names nothing is said too, and the staff is of plain wood.

## The broken staff

`cantrip:broken_staff` is a plain item for what is left of a staff that broke as it was carved. Cantrip only registers it; a sequence's `remains` gives it, and the pack says what it burns for and what is made of it. Its model shows the game's stick until its own texture is there (`assets/cantrip/textures/item/broken_staff.png`).
