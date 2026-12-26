---
title: "Stint Data Formats: Targets & Sequences"
summary: "Schema-validated JSON formats for Stint target files, held-zone rules, hard limits, and sequence files."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/stint/schemas/target.schema.json
  - suite/stint/schemas/sequence.schema.json
depends_on:
  - suite/stint/docs/architecture.md
---
# Stint's data files (0.24.0)

For pack makers. A stint is played on a **target** a target file finds, through the **sequence** that file names. Both are data, reloaded by `/reload`; both carry a whole-number `"format"` (1; a higher one is refused); both have a JSON Schema in [`schemas/`](../schemas/). A pack writes them in its own namespace: files under `stint:` are refused. A file that fails a check, or is not JSON, is refused with one log line naming it (and the reason); the rest load. Keys may be spelt the American way (`color`, `hit_color`, and `"center"` for `"centre"`; since 0.13.1), but not both ways in one place.

## A target file: `data/<namespace>/stint/target/<path>.json`

<!-- schema: stint_target -->
```json
{ "format": 1, "kind": "heddle:block_blob", "blocks": "#mypack:veins/tin", "max_size": 64, "unbreakable": true,
  "floor": "ore", "numbers": { "richness": { "type": "random", "min": 0, "max": 100, "whole": true } },
  "shown": ["richness"], "sequence": "mypack:vein/tier1" }
```

| Key | Meaning |
|---|---|
| `format` | 1 |
| `kind` | A kind of target, Heddle's or another mod's; the kind's own settings sit beside it (Heddle's four: `suite/heddle/docs/targets.md`). A kind must not use Stint's key names |
| `sequence` | Required: the sequence a new stint on this target plays |
| `floor` | **Required:** `"ore"`, the builder's floor, or `"none"`. On ore the sequence may not fail the stint (no `on_fail: fail_stint`, no `stint:live_session`), a required step's `needs` is only `heddle:tool_can`, and the target is harvested. A zone is never ore |
| `numbers` | Named Heddle quantities drawn once when the record is first written, with the target in the context (`{ "type": "target_number", "name": "size" }` reads the kind's own numbers); kept through an operator's reset |
| `shown` | At most 8 of those numbers, sent to clients (`stint.number.<name>` is the translation key a client shows them under) |
| `watch` | Zones only: `{ "above": <0 to 8> }`, layers above the zone's box that are watched too. The box and those layers must stay within a watch's 65,536 positions |
| `session` (0.14.0) | This target's own idle time and distance: [crafts](data-formats-crafts.md#one-station-one-target) |
| `placed_from`, `pattern` (0.21.0) | Which workpieces the file is for: [crafts](data-formats-crafts.md#which-workpieces-a-target-file-is-for) |
| `reveal` (0.5.0) | Targets made of blocks only (refused on Heddle's zone and entity kinds; another mod's kind is not known at load, so it is taken there): `{ "colour": <ARGB> }`. While the stint is in play (marked, until released or ended), every client watching tints every open face of every member in this colour, worked out again each client tick so a face opened by digging shows at once (Heddle's block cues: depth tested, under every decal). While this record's beat runs on a player's client (the holder's), the face they look at is left clear for the beat's own cue. Sent in the record's summary. Since 0.8.0 only faces on the target's **outer shell** (a face looking into a pocket the members close round is left out), and `"style": "outline"` draws lines round the open faces in place of the tint: in the colour made opaque, seen through blocks, with `"edges"` (`"near"`, the default, only the frontmost; `"facing"`, every edge of a face turned to the camera; `"all"`), `"flat_joins"` (default false: the shape with its corners; true: a grid of blocks) and `"width"` (`"thin"`, the default, `"medium"`, `"thick"`). Those three are refused on a tint (`"style": "tint"`, the default) |

The pack's vein blocks must not set `requiresCorrectToolForDrops`: a stint's harvest breaks them with no tool, and such a block then drops nothing. A zone too large to watch, not wholly loaded, or overlapping another record, is refused when a stint would begin.

**How big a vein may be** is the target file's own `max_size`, Heddle's `heddle:block_blob` setting (default 64), so each ore sets its own. Stint's hard ceiling is **64** (`Readers.MAX_BLOB`): a stint's summary carries every member of its target to every client in range, and 64 is what that summary is sized for. A target file asking for more is refused at load with one log line. Raising the ceiling later means resizing the summary's member list and its byte budget (`Summary.MAX_MEMBERS`, `MAX_BYTES`, `SummaryTest`), or sending large blobs without their members.

**Several files may name one block** (0.12.0), say a small vein and a large one of the same ore. A touch asks the files in turn (by ID; those for certain workpieces first), and the first that takes the target begins its stint. One that cannot take it (it is larger than its `max_size`) no longer ends the search: the player is told why only when no file takes it.

A zone, for a system mod's staked plot:

<!-- schema: stint_target -->
```json
{ "format": 1, "kind": "heddle:zone", "max_size": [16, 2, 16], "floor": "none", "watch": { "above": 1 },
  "sequence": "mypack:garden/plot" }
```

### A held zone: what fails it

Heddle watches the zone's box and its `watch.above` layers. It names a change's cause only from a game event noted at that position in the last few ticks:
- a player's break or place (fake players included): PLAYER;
- another entity's place, or a mob's griefing check at its own cell and the one below: MOB;
- an explosion: EXPLOSION;
- a vanilla piston: PISTON;
- fluid placing a block, or a different fluid found where none was noted: FLUID.

Anything else is UNKNOWN. Every change in a loaded watched position is noticed, at once or by Heddle's sweep within a few seconds; a change undone before the sweep reaches it is not.

Stint then applies **the author's rule (C12, and the properties reading of 2026-12-12): a change counts only if a known cause made it**, except that the blocks the holder expects must stay. In code (`Zones.counts`):
- any named cause fails the stint;
- an UNKNOWN change where air is expected does not, and the new block becomes the expected one;
- an UNKNOWN change to an expected block fails it only if the block or its fluid changes, so properties alone (grass turning snowy, a door opening) never do.

Changes made while the chunk was unloaded are compared at load with UNKNOWN.

What happens when (from Heddle 0.10.0's zone watch and the installed Create, read in B-142; "air" is the air above the plot, "plot" an expected block):

| What | Cause | Air: fails? | Plot: fails? |
|---|---|---|---|
| A player, or a Create deployer (a fake player), places or breaks | PLAYER | yes | yes |
| A vanilla piston pushes a block in or through | PISTON | yes | yes |
| An enderman places a block | MOB | yes | yes |
| An enderman takes a block | usually UNKNOWN | (nothing to take) | yes (the block is gone) |
| An explosion | EXPLOSION | yes | yes |
| Fluid flows or is poured in: a bucket, a dispenser's bucket, a Create open pipe end or hose pulley filling | FLUID | yes | yes |
| A gas cloud drifts in, or is vented there by a player through a vent (the pack's gas scripts set blocks with no event) | UNKNOWN | no | only if an expected block changes |
| A dispenser places a block; sand falls in; fire spreads; lightning starts a fire; snow forms; a vine grows | UNKNOWN | no | only if an expected block changes (lightning scraping copper does) |
| A Create contraption assembles or disassembles, a mechanical piston moves, a drill or saw breaks, a hose pulley drains | UNKNOWN | no | yes, when an expected block is replaced or removed |
| A crop grows, farmland's moisture drops, grass goes snowy | UNKNOWN (MOB where a griefing mob stands: see the gaps) | no | no (same block); farmland turning back to dirt is a new block, so yes |

**Gaps, written down as accepted** (the author: the suite is not the arbiter of griefing):
- **A delayed failure.** Something unnamed that arrives in the air (gas, fire, snow, a vine, falling sand, a dispensed block) becomes the expected block there. When it later leaves or turns into another block (the gas drifts on, the fire burns out, the snow melts), that is an UNKNOWN change to an expected block, and it fails the stint. The same holds for a cloud already inside the box when the zone is staked.
- **Unnamed means unseen as interference.** Create's machines (apart from the deployer), dispensers placing blocks, falling blocks, fire and lightning never fail a zone from the air, so they are a way to change it without failing it.
- **A mob's cell and the one below it are named MOB** for the tick of its griefing check and the next. Mobs that pick up loot (villagers, zombies, piglins) and snow golems make that check every tick. So any change there counts as a mob's, and a named cause counts even for properties alone: a crop growing, farmland's moisture dropping, or gas or snow arriving under such a mob fails the plot.
- **A change undone before Heddle's sweep reaches it** is not seen.

**No other mod can name its own cause yet.** `DisturbanceCause` is a closed enum, and Heddle's own note of a cause is private. Another mod can post the NeoForge events Heddle listens to, but that only names one of the six causes. A gas mod reporting "gas" would need Heddle to add:
- a public way to note a cause (`ZoneWatches.noteCause(level, pos, cause)`, say);
- an open cause key beside the six.

Stint would then count that cause as named.

## When a session ends

A **session** (one player working one record, `stint:session`) ends when its player has been idle for **1,200 ticks** (one minute) or is more than **8 blocks** from the target. A target file sets its own with `session` ([crafts](data-formats-crafts.md#one-station-one-target)). A live session's holder (`stint:live`, 0.9.0) has the distance limit only: doing nothing never ends it. Ending a session never ends the stint: the record waits and the next player resumes it.

## A sequence file: `data/<namespace>/stint/sequence/<path>.json`

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "rest", "type": "mypack:wait", "optional": true, "length": 1200 },
    { "id": "strike", "type": "mypack:strike", "on_fail": "count_as_missed", "settings": { "period": 10, "window": 2 } } ],
  "yield": [ { "score": { "strike": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item" } } ] }
```

| A step's key | Meaning |
|---|---|
| `id` | Unique in the sequence: lower-case letters, digits and underscores, 1 to 32 characters |
| `type` | A registered step type's ID (Stint's own: `stint:mark`, only first and required; `stint:live_session`). An unknown type refuses the sequence, naming it |
| `optional` | Default false. Optional steps before the first required one are open from the start; between two required ones they are open together, in any order, until the next required step resolves; then any still pending is skipped |
| `length` | A Heddle quantity of ticks, worked out when the step opens (at least 1): the step is **time-gated**, its deadline that many ticks of the world's game time after it opens (sleeping and `/time set` do not move it; a server stopped or a single-player world paused stops it) |
| `on_fail` | What a failure of the step leads to, one the step type offers: `count_as_missed` (default: the step ends failed with the share it scored, and the sequence goes on), `end_with_score` (ends passed with that share), `fail_stint` (the stint ends failed, its inputs lost) |
| `fail_text` (0.22.0) | Only with `fail_stint`: what the player reads after "Failed: ", a translation key or plain text of at most 100 characters. Without it the step type's own words (`stint:carve`: "a cut went into the shape"). When the time ran out or the work was left, Stint says that; a type that gives a reason of its own (`failStint`) keeps it |
| `needs` | A Heddle condition asked when the step begins, with the acting player's main-hand stack as the item; its reason is shown. A carving [asks for the tool at every chip](data-formats-crafts.md#the-tool-asked-again) |
| `input` | `{ "item": <ID or #tag>, "count": <quantity>, "returns": "never" or "on_complete" }`: drawn from the player's inventory, the held stack first, when the step begins; a required step lacking them does not begin (it never fails for it); a failed stint loses them; a completed one gives back those marked `on_complete`; a reset or a gone target drops them at the target. Since 0.14.0 also a list of inputs, each with an optional `name`: [crafts](data-formats-crafts.md#inputs) |
| `ended_by` (0.8.0) | The ID of the next required step: an act on that step while this one is open ends this one with what it has, and goes on to that step. The first such act only warns; a second within 60 ticks means it (0.13.0: one is enough when this step has all it asks for and only waits, as a chisel's line cut whole and still spreading). Nothing ends if that step would not begin or would refuse the act. A step ended this way that does not pass counts as missed, whatever its `on_fail` |
| `settings` | The step type's own settings: what they may hold is on the step type's page |

The sequence's own keys: `steps` (1 to 32, the last required), `harvest` (default true: the kind's harvest takes the target when the stint completes; a zone's sequence usually says false; since 0.23.0 the yield of a sequence that says false may take the target itself, for the player paid), `yield` (Heddle outcomes run on the harvest's drops, each with an optional `score`, step IDs to weights, whose weighted mean is the outcome's context score; a step with no score counts 0), `hand_off` (the target file every target the harvest hands off is recorded under) and, since 0.7.0, `remains` (what a stint that ends failed leaves: [below](#remains-what-a-failed-stint-leaves-070)), and, since 0.8.0, `clock` ([below](#clock-a-clock-over-several-steps-080)), and, since 0.11.0, `finish` ([below](#finish-how-the-harvest-goes-0110)), and, since 0.14.0, `results` ([what a craft gives](data-formats-crafts.md#results)). A 0.6.0 Stint refuses a file that uses `remains` or the two new step types, as an older reader refuses newer data; every older file loads unchanged.

A live stint is a sequence whose last step is a live session (made real in 0.9.0; before it a stub that only failed its stint at its deadline). What it plays is a **live mechanic**, Java a system mod registers (`LiveMechanic`, in Stint's api); the data names it and tunes it:

<!-- schema: stint_sequence -->
```json
{ "format": 1, "harvest": false,
  "steps": [ { "id": "session", "type": "stint:live_session", "length": 6000, "on_fail": "fail_stint",
               "settings": { "mechanic": "mypack:plot", "changes_per_second": 4, "mechanic_settings": { "max_holders": 4 } } } ] }
```

| `stint:live_session`'s setting | Meaning |
|---|---|
| `mechanic` | Required: a registered live mechanic's ID |
| `mechanic_settings` | The mechanic's own settings, checked by it at load. How many players may hold the session at once is the mechanic's to read from here |
| `changes_per_second` (0.9.0) | 1 to 10, default 4: how many of the session's views its watchers are sent a second at most. Only the latest counts, and it goes once its turn comes, unless the stint ends first |

The load refuses a live session (0.9.0) that is optional, is not the sequence's last step, or has no `length`; a sequence with two; one on a target that is not a `heddle:zone`; and one whose mechanic takes arguments as its stint begins, unless its step comes first or straight after `stint:mark`. Nor may the step before one be `ended_by` it. On ore it was always refused. Its `length` runs on the world's clock from the step's opening, held or not; the mechanic may set another as it begins.

While at least one holder is there and every chunk of the zone is loaded, the mechanic ticks once a server tick. With nobody holding it, or any part of the zone not loaded, it stands still and only its deadline runs on. A holder keeps their place within 8 blocks of the zone however long they do nothing.
