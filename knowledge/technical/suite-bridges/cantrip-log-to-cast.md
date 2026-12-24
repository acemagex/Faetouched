---
title: "Cantrip: From a Log to a Cast (Placeholders)"
summary: "The pack's placeholder way to make one staff in survival: carve a log, trace a glyph, learn a cut, set a gem, cast; what to replace and how to remove it."
kind: reference
status: active
updated: 2026-12-24
covers:
  - minecraft/kubejs/startup_scripts/faetouched_staff_making.js
  - minecraft/kubejs/server_scripts/faetouched_staff_making.js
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
| 1 | Uses the carving tool on a stripped log with room above it | The log becomes a stave to carve, two blocks high | `server_scripts/faetouched_staff_making.js` |
| 2 | Carves the stave free | A staff with the frame `faetouched:f1`. A chip out of the stave itself gives a broken staff | `stint/sequence/staff/carve.json` |
| 3 | Uses the staff on the tracing table and follows the line | The glyph `faetouched:l1` on the first free face, for good | `stint/sequence/staff/glyph.json` |
| 4 | Follows the line on the study | The cut `faetouched:s1` is known | `stint/sequence/staff/study.json` |
| 5 | At the workstation: cuts the raw gem, sets it, attunes the staff | A staff that casts | Cantrip's own station |

A broken staff burns for 400 ticks, or crafts into four sticks.

## What refuses, and when

- The carving tool must be in the hand when the carving begins.
- A log stays a log when there is no room above it, when somebody stands in the way, or when another stave touches the place: two staves side by side are one piece to Stint, and too large.
- The tracing table asks [`cantrip:staff_takes`](../../../suite/cantrip/docs/data-formats-making.md) before the line begins, so a staff with no free face costs nothing.
- The tracing table wants exactly one staff carried (`faetouched:carries_one`, in the server script). Stint takes a step's input from the first stack that fits, not from the hand, so with two staves the wrong one could get the glyph.
- The study does not begin for a player who knows the cut.
- Nothing is graded on the way ([the author's call](../../gameplay/professions/grades-by-craft.md#staff)): a stave comes free or breaks, a glyph is traced or not. `tolerance` and `complete` in `glyph.json` only say when a line counts as followed.
- **A refused player still holds the station.** Stint opens its session before it asks, so nobody else can use the table or the study until the refused player walks away, touches something else or has done nothing for 30 seconds.
- A log that a claim or another guard protects stays: the first step breaks it as the player would.

## What it does not do yet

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
- **All of it:** delete the two scripts named `faetouched_staff_making.js`, the folders `stint/sequence/staff/` and `stint/target/staff/`, the blockstates, models and loot tables of `cantrip_tracing_table` and `cantrip_study`, the model of `cantrip_carving_tool`, their lines in `en_us.json`, the axe tag and `extra-ids-cantrip.txt`, the broken staff in `data/neoforge/data_maps/item/furnace_fuels.json`, and test C3 with its words in `test_world/modules.js`. The patterns stay: the two frames name them.

## Test

`C3` in the test world plays every step with a stand-in player in survival, with four controls: no room above the log, a second stave beside the first, a chip out of the stave, two staves carried. It needs `-Dcantrip.standin=true`.
