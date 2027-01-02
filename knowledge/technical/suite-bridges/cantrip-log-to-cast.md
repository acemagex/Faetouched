---
title: "Cantrip: From a Log to a Cast (Placeholders)"
summary: "The pack's placeholder way from a tree to a staff that casts, in survival: what it takes, each step, what to replace, how to remove it, its tests."
kind: reference
status: active
updated: 2027-01-01
covers:
  - minecraft/kubejs/startup_scripts/faetouched_staff_making.js
  - minecraft/kubejs/server_scripts/faetouched_staff_making.js
  - minecraft/kubejs/client_scripts/faetouched_staff_making.js
  - minecraft/kubejs/data/faetouched/stint/sequence/staff/**
  - minecraft/kubejs/data/faetouched/stint/target/staff/**
  - minecraft/kubejs/data/faetouched/stint/pattern/**
  - minecraft/kubejs/data/faetouched/stint/piece/staff/**
depends_on:
  - suite/cantrip/docs/data-formats-making.md
---

# Cantrip: From a Log to a Cast

One staff can be made and cast in survival with nothing given by command. **Everything here is a placeholder:** the tool, the two stations, the shapes, the recipes, the glyph and the cut stand in until the author decides them. The systems under them (Cantrip's outcomes and conditions, Stint's carving and tracing) are the real ones.

It needs Cantrip `0.25.0` and Stint `0.21.0`, and for the table of step 3b Stint `0.31.0`. Without Cantrip or Stint, the scripts register nothing and do nothing. The data files have no such guard: the game logs the items it does not know. Install both jars with this.

## The way

| Step | What the player does | What it gives | File |
|---|---|---|---|
| 1 | Uses the carving tool on a stripped log with room above it | The log becomes a stave to carve, two blocks high, and the carving has begun: the left button takes chips | `server_scripts/faetouched_staff_making.js` |
| 2 | Carves the stave free | A staff with the frame `faetouched:f1`. A chip out of the stave itself gives a broken staff | `stint/sequence/staff/carve.json` |
| 3 | Uses the staff on the tracing table, then follows the line with the right button held | The table takes the staff and shows it above itself. Then the staff comes back with the glyph `faetouched:l1` on the first free face, for good | `stint/sequence/staff/glyph.json` |
| 3b | Or sets the staff on [Stint's tracing table](../../../suite/stint/docs/tracing-table.md), and rolls it over from side to side | The staff lies there. Each side traced has `faetouched:l1` on the face of that number, for good. Then it is taken back | `stint/piece/staff/staff.json`, `stint/sequence/staff/table_glyph.json` |
| 4 | Follows the line on the study | The cut `faetouched:s1` is known | `stint/sequence/staff/study.json` |
| 5 | In the [staff workshop](../../../suite/cantrip/docs/workshop.md): cuts the raw gem at the cutting block, sets it at the staff stand, attunes at the attuning stone; the reading stand shows every cut the player knows | A staff that casts | Cantrip's own blocks |

The raw gem for `faetouched:s1` is `faetouched:cantrip_raw_j1`, crafted from an amethyst shard and a piece of coal. Its recipe and those of the tool and the blocks are in `server_scripts/faetouched_staff_making.js`.

A broken staff burns for 400 ticks, or crafts into four sticks.

## From the tree

A survival player gets through the whole way without a command, from a standing tree on. `/function faetouched:try/tree_to_staff` gives all of this but the wood, to try it:

| Needed | What for | Where from |
|---|---|---|
| Six logs, one of them oak or birch | That one to carve, the rest for planks | A tree [felled by hand](../../../suite/pollard/docs/by-hand.md) and its log chopped up, or chopped the ordinary way |
| An axe | Felling, and stripping the log that is set down | The game's own recipe |
| 6 amethyst shards | One in each of the five blocks, one in the raw gem | Geodes |
| 2 iron ingots, 2 flint, a coal, 9 lapis lazuli, stone and smooth stone | The carving tool, the stations | Mining, a furnace |
| 9 sugar cane, 3 leather | The books in the study | Shores, cows |

What this way leaves open, the author's to decide:

- **Felling against the lean** needs a felling wedge, and a plumb line tells the lean: neither has a recipe. With the lean, or by ordinary chopping, a tree comes down without them.
- **Oak and birch alone are woods of Cantrip's.** A staff of another stripped log is of plain wood, and a stripped log that isn't in `#c:stripped_logs` is refused.
- **In survival a player gets one frame, one glyph and one cut:** `f1`, `l1` and `s1`. The rest, and the spellbook, come by command only.
- **Nothing in the game says what comes next yet.** The recipe viewer has a page for each part, not for the order. An NPC's quest will teach it, and the quest chapter will say it again ([the author's decision](../../gameplay/diegetic-ui/staff-station.md#rulings)). Both are the author's content.

## Two tracing tables

The placeholder (`faetouched:cantrip_tracing_table`, "Test Tracing Table") works beside Stint's until the author has tried the new one. `SM_OLD_TABLE_GOES` in the server script then takes the old one's recipe away and gives Stint's the same ingredients. Until then Stint's is made with a stick in place of the amethyst shard. Tables that stand already stay as they are.

## What a player is told

- **Beside the block it is about, short, and never behind anything**, as the author wants [words in the world](../../gameplay/diegetic-ui/index.md): why a log can't be carved, that a log wants stripping first, that the line is to be followed with the right button held, that a staff is carved free or a glyph is on it. The words stand at the reader's right for four seconds. They are a text only that player's client is told of, so nothing of them is in the world. If that fails they are over the hotbar, and the log says so once.
- **A sound** for the finished staff, the finished glyph and the learned cut: the game's own, as placeholders (`SM_DONE` in the server script).
- **The staff in the tracing table** floats above it, for everyone near, until it comes back. It is one `item_display` with the tag `faetouched_staff_making`, asked of Stint's record, so a staff left there stays in sight, also after a restart. Its word and it go when the stint ends.
- **The recipe viewer** has a page for the tool, the table, the study, the staff stand, the cutting block, the attuning stone, the reading stand, the staff and the broken staff (`client_scripts/faetouched_staff_making.js`).
- **Over the hotbar** stands what Stint and Cantrip say themselves: a step's `reason`, the learned cut, the size of a chip.

## What refuses, and when

- The carving tool must be in the hand when the carving begins, and only then: Stint's carve asks once. A bare hand goes on as well as the tool does, and since the tool's own click begins the carving, a player hardly ever sees that refusal.
- A log stays a log when there is no room above it, when somebody stands in the way, or when another stave touches the place: two staves side by side are one piece to Stint, and too large.
- The tracing table asks [`cantrip:staff_takes`](../../../suite/cantrip/docs/data-formats-making.md) before the line begins, so a staff with no free face costs nothing.
- The tracing table takes the staff in the hand, whichever others the player carries: Cantrip asks that one, and Stint draws from the held stack first.
- The study does not begin for a player who knows the cut.
- Nothing is graded on the way ([the author's call](../../gameplay/professions/grades-by-craft.md#staff)): a stave comes free or breaks, a glyph is traced or not. Stint scores a trace, and nothing here reads that score.
- A refused player does not hold the station: nothing has begun, and the next one can use it at once.
- A log that a claim or another guard protects stays: the first step breaks it as the player would.

## What it does not do yet

- **Nothing by the stave says how to work it:** sneak and turn the wheel for larger chips, a right-click to go on after leaving it. The recipe viewer's page does. Stint says both beside the piece from 0.22.0 on, for every craft, and takes the pack's own words for a slip there (`fail_text`).
- **A staff left in the tracing table is anyone's.** A line begun and left keeps the staff in the table. The next player can finish the line and is given the staff, or breaks the table and picks it up.
- **One shape, one glyph, one cut.** Choosing is the staff workshop's work. `stave_2` has a pattern and no way to be picked.
- **No recharge site.** The tag `cantrip:recharge_sites` is empty. The attuning stone fills a staff.

## Art and sound to make

The looks are the game's own textures, named in the models. No texture file is added. The files a finished version needs:

- `minecraft/kubejs/assets/faetouched/textures/item/cantrip_carving_tool.png`
- `minecraft/kubejs/assets/faetouched/textures/block/cantrip_tracing_table_top.png`, `_side.png`, `_bottom.png`
- `minecraft/kubejs/assets/faetouched/textures/block/cantrip_study_top.png`, `_side.png`, `_bottom.png`

## To replace or remove it

- **Another shape:** save a pattern with Stint's editor and name it in the frame's file, in `SM_PATTERN` and under `pattern` in `stint/target/staff/carve.json`. A stave whose pattern isn't there can't be carved, and the file is for no other mod's staves, such as Nock's for a bow.
- **All of it:** delete the three scripts named `faetouched_staff_making.js`, the folders `stint/sequence/staff/`, `stint/target/staff/` and `stint/piece/staff/`, the blockstates, models and loot tables of `cantrip_tracing_table` and `cantrip_study`, the model of `cantrip_carving_tool`, their lines in `en_us.json`, the axe tag and `extra-ids-cantrip.txt`, the names `faetouched:staff/…` and `staff_making` in `tools/headless-test.d/cantrip.json`, the broken staff in `data/neoforge/data_maps/item/furnace_fuels.json`, the functions `try/staff` and `try/tree_to_staff`, and the tests C3, C4 and C5 with their words in `test_world/modules.js`. The patterns stay: the two frames name them. A staff still shown over a table goes with `/kill @e[type=item_display,tag=faetouched_staff_making]`, where it is loaded.

## Test

`C3` in the test world plays every step with a stand-in player in survival, with four controls: no room above the log, a bare hand on a stave, a second stave beside the first, a chip out of the stave. Two staves are carried to the tracing table, and only the one in the hand may get the glyph. It also reads the last word the script told the player and counts the staves shown above the table.

`C4` goes the whole way in one go, from a grown oak to a cast at a cow, with no refusals. C3 calls Stint itself; in C4 each step is what a player's client sends, so it also sees a step that no longer reaches the next one. With a tracing table that opens a menu of its own, C3 passes and C4 stops at the glyph. What it can't see is a client's side: what is drawn, how the strokes feel, and whether a player finds the next step.

`C5` traces a staff on all four faces at Stint's table and takes it back: each glyph is on the face of its side, it can't be tipped onto its end, and a full staff begins no side.

All three need a stand-in player, whom `--test-world` brings by itself.
