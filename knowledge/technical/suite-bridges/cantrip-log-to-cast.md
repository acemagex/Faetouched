---
title: "Cantrip: From a Log to a Cast (Placeholders)"
summary: "The pack's placeholder way to make one staff in survival: carve a log, trace a glyph, learn a cut, set a gem, cast; what to replace and how to remove it."
kind: reference
status: active
updated: 2026-12-25
covers:
  - minecraft/kubejs/startup_scripts/faetouched_staff_making.js
  - minecraft/kubejs/server_scripts/faetouched_staff_making.js
  - minecraft/kubejs/client_scripts/faetouched_staff_making.js
  - minecraft/kubejs/data/faetouched/stint/sequence/staff/**
  - minecraft/kubejs/data/faetouched/stint/target/staff/**
  - minecraft/kubejs/data/faetouched/stint/pattern/**
depends_on:
  - suite/cantrip/docs/data-formats-making.md
---

# Cantrip: From a Log to a Cast

One staff can be made and cast in survival with nothing given by command. **Everything here is a placeholder:** the tool, the two stations, the shapes, the recipes, the glyph and the cut stand in until the author decides them. The systems under them (Cantrip's outcomes and conditions, Stint's carving and tracing) are the real ones.

It needs Cantrip `0.13.0` and Stint `0.14.0`; with Stint `0.19.0` the staff is of its log's wood too. Without Cantrip or Stint, the scripts register nothing and do nothing. The data files have no such guard: the game logs the items it does not know. Install both jars with this.

## The way

| Step | What the player does | What it gives | File |
|---|---|---|---|
| 1 | Uses the carving tool on a stripped log with room above it | The log becomes a stave to carve, two blocks high, and the carving has begun: the left button takes chips | `server_scripts/faetouched_staff_making.js` |
| 2 | Carves the stave free | A staff with the frame `faetouched:f1`. A chip out of the stave itself gives a broken staff | `stint/sequence/staff/carve.json` |
| 3 | Uses the staff on the tracing table, then follows the line with the right button held | The table takes the staff and shows it above itself. Then the staff comes back with the glyph `faetouched:l1` on the first free face, for good | `stint/sequence/staff/glyph.json` |
| 4 | Follows the line on the study | The cut `faetouched:s1` is known | `stint/sequence/staff/study.json` |
| 5 | At the workstation: cuts the raw gem, sets it, attunes the staff | A staff that casts | Cantrip's own station |

A broken staff burns for 400 ticks, or crafts into four sticks.

## What a player is told

- **Beside the block it is about, short, and never behind anything**, as the author wants [words in the world](../../gameplay/diegetic-ui/index.md): why a log can't be carved, that a log wants stripping first, that the line is to be followed with the right button held, that a staff is carved free or a glyph is on it. The words stand at the reader's right for four seconds. They are a text only that player's client is told of, so nothing of them is in the world. If that fails they are over the hotbar, and the log says so once.
- **A sound** for the finished staff, the finished glyph and the learned cut: the game's own, as placeholders (`SM_DONE` in the server script).
- **The staff in the tracing table** floats above it, for everyone near, until it comes back. It is one `item_display` with the tag `faetouched_staff_making`, asked of Stint's record, so a staff left there stays in sight, also after a restart. Its word and it go when the stint ends.
- **The recipe viewer** has a page for the tool, the table, the study, the workstation, the staff and the broken staff (`client_scripts/faetouched_staff_making.js`).
- **Over the hotbar** stands what Stint and Cantrip say themselves: a step's `reason`, the learned cut, the size of a chip.

## What refuses, and when

- The carving tool must be in the hand when the carving begins, and only then: Stint's carve asks once. A bare hand goes on as well as the tool does, and since the tool's own click begins the carving, a player hardly ever sees that refusal.
- A log stays a log when there is no room above it, when somebody stands in the way, or when another stave touches the place: two staves side by side are one piece to Stint, and too large.
- The tracing table asks [`cantrip:staff_takes`](../../../suite/cantrip/docs/data-formats-making.md) before the line begins, so a staff with no free face costs nothing.
- The tracing table wants exactly one staff carried (`faetouched:carries_one`, in the server script). Stint takes a step's input from the first stack that fits, not from the hand, so with two staves the wrong one could get the glyph.
- The study does not begin for a player who knows the cut.
- Nothing is graded on the way ([the author's call](../../gameplay/professions/grades-by-craft.md#staff)): a stave comes free or breaks, a glyph is traced or not. Stint scores a trace, and nothing here reads that score.
- **A refused player still holds the station.** Stint opens its session before it asks, so nobody else can use the table or the study until the refused player walks away, touches something else or has done nothing for 30 seconds.
- A log that a claim or another guard protects stays: the first step breaks it as the player would.

## What it does not do yet

- **Nothing by the stave says how to work it:** sneak and turn the wheel for larger chips, a right-click to go on after leaving it. The recipe viewer's page does. Stint says both beside the piece from 0.22.0 on, for every craft, and takes the pack's own words for a slip there (`fail_text`).
- **A staff left in the tracing table is anyone's.** A line begun and left keeps the staff in the table. The next player can finish the line and is given the staff, or breaks the table and picks it up.
- **The wood is plain before Stint `0.19.0`.** The sequence reads the log by the name `placed_from`, which older versions do not know: Cantrip then makes a plain staff and says so once in the server's log.
- **One shape, one glyph, one cut.** Choosing is the staff workshop's work. `stave_2` has a pattern and no way to be picked.
- **No recharge site.** The tag `cantrip:recharge_sites` is empty. Attuning at the workstation fills a staff.

## Art and sound to make

The looks are the game's own textures, named in the models. No texture file is added. The files a finished version needs:

- `minecraft/kubejs/assets/faetouched/textures/item/cantrip_carving_tool.png`
- `minecraft/kubejs/assets/faetouched/textures/block/cantrip_tracing_table_top.png`, `_side.png`, `_bottom.png`
- `minecraft/kubejs/assets/faetouched/textures/block/cantrip_study_top.png`, `_side.png`, `_bottom.png`

## To replace or remove it

- **Another shape:** save a pattern with Stint's editor and name it in the frame's file and in `SM_PATTERN`.
- **All of it:** delete the three scripts named `faetouched_staff_making.js`, the folders `stint/sequence/staff/` and `stint/target/staff/`, the blockstates, models and loot tables of `cantrip_tracing_table` and `cantrip_study`, the model of `cantrip_carving_tool`, their lines in `en_us.json`, the axe tag and `extra-ids-cantrip.txt`, the names `faetouched:staff/…`, `carries_one` and `staff_making` in `tools/headless-test.d/cantrip.json`, the broken staff in `data/neoforge/data_maps/item/furnace_fuels.json`, and test C3 with its words in `test_world/modules.js`. The patterns stay: the two frames name them. A staff still shown over a table goes with `/kill @e[type=item_display,tag=faetouched_staff_making]`, where it is loaded.

## Test

`C3` in the test world plays every step with a stand-in player in survival, with five controls: no room above the log, a bare hand on a stave, a second stave beside the first, a chip out of the stave, two staves carried. It also reads the last word the script told the player and counts the staves shown above the table. It needs `-Dcantrip.standin=true`.
