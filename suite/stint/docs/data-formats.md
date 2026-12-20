# Stint's data files (0.12.0)

For pack makers. A stint is played on a **target** a target file finds, through the **sequence** that file names. Both are data, reloaded by `/reload`; both carry a whole-number `"format"` (1; a higher one is refused); both have a JSON Schema in [`schemas/`](../schemas/). A pack writes them in its own namespace: files under `stint:` are refused. A file that fails a check is refused with one log line naming it (and the reason); the rest load. The design record is [the signatures sketch](api-sketch-0.1.md), section 6.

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
| `kind` | A kind of target, Heddle's or another mod's; the kind's own settings sit beside it (Heddle's three: `suite/heddle/docs/targets.md`). A kind must not use Stint's key names |
| `sequence` | Required: the sequence a new stint on this target plays |
| `floor` | **Required:** `"ore"`, the builder's floor, or `"none"`. On ore the sequence may not fail the stint (no `on_fail: fail_stint`, no `stint:live_session`), a required step's `needs` is only `heddle:tool_can`, and the target is harvested. A zone is never ore |
| `numbers` | Named Heddle quantities drawn once when the record is first written, with the target in the context (`{ "type": "target_number", "name": "size" }` reads the kind's own numbers); kept through an operator's reset |
| `shown` | At most 8 of those numbers, sent to clients (`stint.number.<name>` is the translation key a client shows them under) |
| `watch` | Zones only: `{ "above": <0 to 8> }`, layers above the zone's box that are watched too. The box and those layers must stay within a watch's 65,536 positions |
| `reveal` (0.5.0) | Blobs only (`heddle:block_blob`; refused on Heddle's zone and entity kinds; another mod's kind is not known at load, so it is taken there): `{ "colour": <ARGB> }`. While the stint is in play (marked, until released or ended), every client watching tints every open face of every member in this colour, worked out again each client tick so a face opened by digging shows at once (Heddle's block cues: depth tested, under every decal). While this record's beat runs on a player's client (the holder's), the face they look at is left clear for the beat's own cue. Sent in the record's summary. Since 0.8.0 only faces on the target's **outer shell** (a face looking into a pocket the members close round is left out), and `"style": "outline"` draws lines round the open faces in place of the tint: in the colour made opaque, seen through blocks, with `"edges"` (`"near"`, the default, only the frontmost; `"facing"`, every edge of a face turned to the camera; `"all"`), `"flat_joins"` (default false: the shape with its corners; true: a grid of blocks) and `"width"` (`"thin"`, the default, `"medium"`, `"thick"`). Those three are refused on a tint (`"style": "tint"`, the default) |

The pack's vein blocks must not set `requiresCorrectToolForDrops`: a stint's harvest breaks them with no tool, and such a block then drops nothing. A zone too large to watch, not wholly loaded, or overlapping another record, is refused when a stint would begin.

**How big a vein may be** is the target file's own `max_size`, Heddle's `heddle:block_blob` setting (default 64), so each ore sets its own. Stint's hard ceiling is **64** (`Readers.MAX_BLOB`): a stint's summary carries every member of its target to every client in range, and 64 is what that summary is sized for. A target file asking for more is refused at load with one log line. Raising the ceiling later means resizing the summary's member list and its byte budget (`Summary.MAX_MEMBERS`, `MAX_BYTES`, `SummaryTest`), or sending large blobs without their members.

**Several files may name one block** (0.12.0), say a small vein and a large one of the same ore. A touch asks the files in turn, and the first that takes the target begins its stint. One that cannot take it (it is larger than its `max_size`) no longer ends the search: the player is told why only when no file takes it.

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

## Limits that are constants in 0.1.0

A **session** (one player working one record, `stint:session`) ends when its player has been idle for **1,200 ticks** (one minute) or is more than **8 blocks** from the target (`Sessions.IDLE_TICKS`, `MAX_DISTANCE`). A live session's holder (`stint:live`, 0.9.0) has the distance limit only: doing nothing never ends it. Ending a session never ends the stint: the record waits and the next player resumes it. These are code constants, not data, because 0.1.0's only targets are veins and small zones, where one minute and arm's reach plus a few steps fit. Making them data would take:
- two optional keys on the sequence file, read by `Readers.sequence` with bounds and a default (the present constants);
- `Sessions` reading them from the record's sequence instead of the constants;
- a schema and docs entry;
- a test of a sequence that sets them.

Changing the constants changes nothing saved, since sessions are never saved.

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
| `needs` | A Heddle condition asked when the step begins, with the acting player's main-hand stack as the item; its reason is shown |
| `input` | `{ "item": <ID or #tag>, "count": <quantity>, "returns": "never" or "on_complete" }`: drawn from the player's inventory when the step begins; a required step lacking them does not begin (it never fails for it); a failed stint loses them; a completed one gives back those marked `on_complete`; a reset or a gone target drops them at the target |
| `ended_by` (0.8.0) | The ID of the next required step: an act on that step while this one is open ends this one with what it has, and goes on to that step. The first such act only warns; a second within 60 ticks means it (0.13.0: one is enough when this step has all it asks for and only waits, as a chisel's line cut whole and still spreading). Nothing ends if that step would not begin or would refuse the act. A step ended this way that does not pass counts as missed, whatever its `on_fail` |
| `settings` | The step type's own settings: what they may hold is on the step type's page |

The sequence's own keys: `steps` (1 to 32, the last required), `harvest` (default true: the kind's harvest takes the target when the stint completes; a zone's sequence usually says false), `yield` (Heddle outcomes run on the harvest's drops, each with an optional `score`, step IDs to weights, whose weighted mean is the outcome's context score; a step with no score counts 0), `hand_off` (the target file every target the harvest hands off is recorded under) and, since 0.7.0, `remains` (what a stint that ends failed leaves: [below](#remains-what-a-failed-stint-leaves-070)), and, since 0.8.0, `clock` ([below](#clock-a-clock-over-several-steps-080)), and, since 0.11.0, `finish` ([below](#finish-how-the-harvest-goes-0110)). A 0.6.0 Stint refuses a file that uses `remains` or the two new step types, as an older reader refuses newer data; every older file loads unchanged.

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

## The vein's step types (0.2.0, 0.3.0)

Four step types on Stint's shelf, for ores and anything shaped like them: [the 0.2 signatures sketch](api-sketch-0.2.md), section 4, and [the 0.3 sketch](api-sketch-0.3.md) are the design records. Each takes its settings under `"settings"`.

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
| `take_back` (0.3.0) | `true` | Whether a click on a set prop takes it back; `false`: the click is refused ("there is one there already") |
| `min_count` (0.3.0) | 0 | The least props before the step may complete, 0 to 8: the count wanted is the larger of this and `count`. With an input it needs `draw: "each"` (the load refuses otherwise) |
| `placement` (0.3.0) | `"strict"` | `"strict"` refuses a prop too close or too far over the faces; `"lenient"` sets it, scored by where it stands, so a step with no take-back is never stranded (a buried face or a cell already taken is still refused) |
| `score` (0.3.0) | `"set"` | The step's score: `"set"`, 1 once complete (0.2.0's meaning); `"accuracy"`, the mean of its props' accuracy over the count wanted |
| `accuracy_radius` (0.3.0) | 1 | Blocks from an ideal place at which a prop's accuracy falls to 0, 0.05 to 8 |
| `layout` (0.8.0) | `"spread"` | Where the ideal places lie: `"spread"`, as far apart over the open faces as they allow; `"sphere"`, evenly round the whole target's outer shell, buried faces included, whatever is dug. A prop still goes on an open face only: an ideal place under rock is reached by digging |

A refusal says why: the face is buried (a full block or another member beside it), too close to another, too far from the last over the faces, not part of it. Before the step begins, a vein whose exposed faces cannot take `count` props at the spacing refuses it ("uncover more of it"), so nothing is drawn; under `"lenient"` placement the check needs only free cells.

**Spike accuracy (0.3.0).** With `score: "accuracy"` the step picks its ideal places when it begins: as many as the count wanted, spread as far apart over the target's exposed faces as the grid allows, the first nearest the target's centre; the pick is deterministic, and every watcher is shown the untaken ones as faint markers. A prop set scores against the nearest untaken ideal place, 1 on it and falling to 0 at `accuracy_radius`; that place is then taken, unless the prop scores 0. Every prop is scored by where it stands, whatever the strict rules would say (on a one-block vein, a spike on its marker scores 1 though its cells sit closer than the spacing); far from every untaken marker it scores 0 and takes none, as the author asked: a badly placed spike gives 0. A strict step with no take-back passes as it stands when no legal cell is left, so it never strands its player either.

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

**`stint:drive`** drives an earlier `set_props` step's props in, `stagger` ticks apart (default 4), each over `drive_ticks` (default 8) to `depth` blocks (default 0.35), then plays `effect` (a Heddle effect, [Heddle's scenes page](../../heddle/docs/scenes.md)) at each prop (`effect_at: "props"`) or once (`"centre"`), and passes; `props` names the step; `sound` plays as each prop starts in.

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

The second's yield is the author's S3 ([the sketch](api-sketch-0.3.md), section 9): the spikes' accuracy feeds Cut, and the memory step a quale of its own (named `mypack:memory_quale` here; the pack picks it). Each yield entry reads the scores of the steps it names, so nothing more is needed from Stint.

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


### The veins' new order (0.8.0)

**`stint:hammer`** has the player strike an earlier `set_props` step's props in by hand, left-clicking each, in any order. The last one home ends with the split, `drive_ticks` later, and the step passes with 1.

<!-- schema: stint_sequence#/$defs/hammer -->
```json
{ "props": "spikes", "tool": { "mines": "minecraft:deepslate_iron_ore" }, "blows": 1, "depth": 0.35, "drive_ticks": 8,
  "blow_sound": "minecraft:block.heavy_core.place", "pop_sound": "minecraft:item.mace.smash_ground", "effect": "mypack:vein_split", "effect_at": "props" }
```

| Setting | Default | Meaning |
|---|---|---|
| `props` | required | The earlier `stint:set_props` step whose props are struck |
| `tool` | any hand | `{ "mines": <block ID> }`: the striking hand must hold a right tool for that block's drops, its tier included. A block that does not exist is refused at load |
| `blows` | 1 | Blows a prop, 1 to 8; each sinks it its share of `depth`. A prop drawn at half size sinks half its model's length: 9/32 for a shaft of 9/16 leaves the head on the face |
| `depth`, `drive_ticks` | 0.35, 8 | How far a prop sinks in all, 0 to 1 block, and how long one blow's sinking takes, 1 to 40 ticks |
| `blow_sound`, `pop_sound` | none | Sound events the server plays to everyone near: at each blow, and when the split plays |
| `effect`, `effect_at` | none, `"props"` | As `stint:drive` |

With no props to strike it ends at once. It is never optional.

A deep vein's sequence in that order, with a clock:

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "memory", "type": "stint:recall", "on_fail": "count_as_missed", "settings": { "from": "faces", "length": 5 } },
    { "id": "spikes", "type": "stint:set_props",
      "input": { "item": "mypack:spike", "count": 3, "returns": "on_complete" },
      "settings": { "prop": { "item": { "id": "mypack:spike" } }, "grid": 3, "draw": "each", "take_back": false, "min_count": 3, "placement": "lenient", "score": "accuracy", "layout": "sphere" } },
    { "id": "trace", "type": "stint:trace", "ended_by": "hammer",
      "settings": { "path": { "type": "stint:web", "along": "spikes" }, "tolerance": 0.2, "complete": 0.9, "look": { "area": false } } },
    { "id": "hammer", "type": "stint:hammer", "settings": { "props": "spikes", "effect": "mypack:vein_split" } } ],
  "clock": { "from": "trace", "through": "hammer", "length": 1200, "zero": ["spikes", "trace"] },
  "yield": [ { "score": { "spikes": 1, "trace": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item" } },
             { "score": { "memory": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:memory_quale", "carrier": "item" } } ] }
```

#### `clock`: a clock over several steps (0.8.0)

| Key | Meaning |
|---|---|
| `from`, `through` | Required steps, `through` the same or a later one, with no `length` of its own and no live session between. The clock starts when `from` opens and stops when `through` resolves (a `stint:hammer` stops it at its last blow) |
| `length` | A Heddle quantity of ticks, worked out when it starts (at least 1), on the world's clock like a step's `length` |
| `zero` | The steps its running out costs, none after `through`: from then on each counts as 0, with its weight, in every `score` |

Run out, it ends every open step before `through` with what it has, and `through` waits to be played. It never fails the stint, so a vein may have one. The holder sees the time left by the crosshair.

#### `finish`: how the harvest goes (0.11.0)

<!-- schema: stint_sequence#/properties/finish -->
```json
{ "along": "chisel", "light_ticks": 40, "pop_ticks": 40, "light_colour": 4294959234,
  "pop_sound": "minecraft:item.mace.smash_ground", "effect": "mypack:vein_split" }
```

| Key | Default | Meaning |
|---|---|---|
| `along` | required | A `stint:chisel` or `stint:trace` step of the sequence: the line the light follows |
| `light_ticks` | 40 | How long the light takes over the whole line, 0 to 200 |
| `pop_ticks` | 40 | How long the blocks take to go, 1 to 200: the *k*-th of *n* goes *k* times this over *n* ticks after the light |
| `light_colour` | a warm near-white gold | An ARGB colour, signed or unsigned |
| `pop_sound` | none | Played once, as the first block goes. Each block has its own break sound too |
| `effect` | none | A Heddle effect, played at each prop as its block goes |

Once the last step has resolved, a light runs along the line, all its paths end to end, and stays. Any other line the stint drew goes when it starts (0.12.1). Then the target's blocks go one by one, in the order the light reached them; a block off the line goes with the point of it nearest the block. Each breaks, pays and leaves the record within one tick, its props with it. With no line there is no light, and the blocks go from the first prop outwards.

It needs a survival player holding the stint, and every block still to go loaded. Otherwise it waits: a player who left, or the next to touch the target, gets what is left. It goes on from where it was, across a restart too. A block broken or replaced meanwhile is not paid for, and what stands in its place is left alone. One that will not break is tried again at the end, then keeps a released record with the target's numbers. The inputs come back at the end.

**The yield runs once for each block,** on that block's drops, where it runs once for the whole target without a `finish`. Outcomes that mark the items come out the same. `heddle:pick`, `heddle:chance` and `heddle:random` roll for each block, an `outputs` list counts within one block's drops, and Knack's outcomes run once a block. `target_number` `size` stays the whole target's.

Refused at load: with `harvest` false, beside `hand_off`, along a step of another type, and on a zone or an entity. Leave it out where taking one block takes another with it.

**Changing a sequence's steps** locks every target already in play on it: a record plays only while its steps' IDs and types match. Give a new order a new file, and leave the old one for them.

## Carving and tracing (0.7.0)

Three step types and one sequence key, for work done on a shaped piece or along a line: carving a staff out of a log, tracing a pattern on a face, chiselling one into it. [The 0.7 signatures sketch](api-sketch-0.7.md), sections 3 to 5, is the design record (the chisel's is [0.11](api-sketch-0.11.md)). All three take their settings under `"settings"`, and refuse any key they do not know.

### `stint:carve`: chip a workpiece around a guide

The player holds attack on the workpiece and chips it cell by cell. A chip takes a cube of cells (1, 2x2x2 or 3x3x3, the player's choice) going into the material, or, on a workpiece (resolution 16) only, a plane: the whole layer of cells through the aimed one, square to the face (Heddle 0.14.0's planing), taken on the press. A chip that takes any guide cell **fails the step at once**, with no warning before (the author's 94 A: the player may ruin their staff). The step **passes with score 1** once no cell outside the guide shares a face with a guide cell ("until it is free"). A carve or trace step is required, never optional: the load refuses an optional one (two open at once would share one scene and its picks).

<!-- schema: stint_sequence#/$defs/carve -->
```json
{ "resolution": 16,
  "guide": { "boxes": [[7, 1, 7, 9, 14, 9], [6, 14, 6, 10, 15, 10], [5, 5, 5, 11, 6, 11]] },
  "look": { "side": "minecraft:block/stripped_oak_log", "end": "minecraft:block/stripped_oak_log_top", "guide_colour": 4293439552 } }
```

| Setting | Default | Meaning |
|---|---|---|
| `resolution` | required | `16`: the target is one `stint:workpiece`, its cells 1/16 of a block (16 x 16 x 16, or 16 x 32 x 16 for a piece two blocks tall, since 0.10.0). `1`: the target's own blocks are the cells (a kind with members, `heddle:block_blob`), each removed with no tool. Nothing else |
| `guide.boxes` | none | The cells to keep: boxes `[x0, y0, z0, x1, y1, z1]` of whole numbers, half-open (`x0` up to but not including `x1`), in the grid's own cells: 0 to 16 at resolution 16; at resolution 1, blocks from the members' lowest corner, 0 to 64. At most 32 boxes. Each box has `lo < hi` on every axis |
| `guide.blocks` | none | Resolution 1 only: a block ID or a `#tag`; every member of those blocks is a guide cell. With `boxes`, the guide is their union. At resolution 16 it is refused |
| `guide.pattern` | none | 0.10.0. Resolution 16 only, and alone: a saved pattern's ID (below). The step keeps the cells it began with, so saving the pattern again, or removing it, changes no carving under way. A pattern nobody has, or one not the workpiece's size, is refused when the step begins; a data load warns of it |
| `guide.workpiece` | none | 0.10.0. `true`, resolution 16 only, and alone: the pattern the workpiece itself names |
| `look` | stripped oak, gold | Resolution 16 only (refused at 1): `side` and `end`, sprites of the block atlas for the drawn body, and `guide_colour`, the guide's ARGB colour. **Colours are numbers**, written signed (`-1`) or unsigned (`4294967295`), never hex strings. A look: the game shows it, no row watches it |

A guide needs `boxes`, `blocks` or both, or a `pattern`, or `workpiece` (`"guide": {}` is refused). A guide with no cell inside the grid at the target is refused when the step begins, not at load, since the grid's size is known only then. A workpiece already missing guide cells is refused then too ("already ruined"). `on_fail` offered: `count_as_missed`, `end_with_score`, `fail_stint`; the author's design is `fail_stint`, so the stint ends failed and `remains` (below) can leave something. A `length` is allowed.

At resolution 1, a member another way removed (a player mining it) counts as gone but is never a chip: it does not ruin, and it is not the step's. A chip may take at most 20 blocks a second there. Resolution 16 allows 200 chips a second.

The workpiece's target file finds the block like any blob. A workpiece is one block, and two side by side are one blob too large and refused by `max_size`; one two blocks tall needs `"max_size": 2`, and the step then takes nothing but the two blocks of one tall piece, or a single one:

<!-- schema: stint_target -->
```json
{ "format": 1, "kind": "heddle:block_blob", "blocks": "stint:workpiece", "max_size": 1, "floor": "none",
  "sequence": "mypack:staff/carve" }
```

`stint:workpiece` has no block item: a mod places one with `StintApi.workpieces().place(level, pos)`. It drops nothing when broken (a pack may add `data/stint/loot_table/blocks/workpiece.json`). A carving's target is never ore: a stint that can fail is refused on `"floor": "ore"`.

At resolution 1 the target is a real blob, for instance a block of ore round a gold seam:

<!-- schema: stint_sequence#/$defs/carve -->
```json
{ "resolution": 1, "guide": { "blocks": "#mypack:seam" } }
```

### `stint:chisel`: cut a line by clicks (0.11.0)

The line is drawn as the trace's guide is, and each click of the use button on it cuts the stretch round it, drawn as a groove twice as wide, darker than the rock it lies on; the line is gone where it is cut (0.12.1). No holding. The step passes when `complete` of the line is cut and scores the share cut; an act that ends it (`ended_by`) or a clock running out passes it with what is cut by then. A face under rock cannot be clicked until it is dug open. The line stays drawn while the record is in play.

<!-- schema: stint_sequence#/$defs/chisel -->
```json
{ "path": { "type": "stint:web", "along": "spikes" }, "reach": 1, "tolerance": 0.25, "complete": 1,
  "tool": { "mines": "minecraft:deepslate_iron_ore" }, "sound": "minecraft:block.stone.hit", "effect": "mypack:chip",
  "spread": { "chunk": 0.125, "ticks": 2, "sound": "minecraft:block.lantern.hit", "particles": 2 },
  "look": { "guide_colour": 2431047600, "cut_colour": 1711276032, "cut_grain": 0.3, "width": 0.06 } }
```

| Setting | Default | Meaning |
|---|---|---|
| `path` | required | A path source, as `stint:trace`'s |
| `reach` | 1 | Blocks of line a click cuts, centred on it: everything within half of it, straight distance, so two legs on one line are cut together. 0.1 to 8. An uncut stretch under a quarter of it beside a cut one goes too |
| `tolerance` | 0.25 | Blocks: how far from the line a click may land. 0.01 to 1 |
| `complete` | 1 | The share of the line to cut. 0.1 to 1 |
| `tool` | any hand | As `stint:hammer`'s |
| `sound`, `effect` | none | Played where a click cut |
| `spread` (0.13.0) | dark at once | `{ "chunk", "ticks", "sound", "particles" }`: the cut goes dark outward from the place clicked, `chunk` blocks of line each way (0.125; 0.03125 to 8) every `ticks` (2; 1 to 20), each chunk with the sound once and that many chips of its rock at each place (0; up to 8). A cut counts at the click all the same; the step passes when its last spread is over. Refused when a click of this reach would spread for more than 200 ticks |
| `look` | pale line, cut to 60% of its rock's light | `{ "guide_colour", "cut_colour", "cut_grain", "width" }`, the width the line's. `cut_grain` (0.13.0; 0, 0 to 1) is how far apart the brightest and the darkest of the cut rock are, in soft patches that stay put in the world: 0.3 with the default colour leaves it 45% to 75% of its light. `cut_colour` is what the rock under it is multiplied by, its alpha how strongly (the default, 0x66000000, takes 40% of its light); the rock's texture stays |

It is never optional, and not for an entity target or a workpiece two blocks tall.

### `stint:trace`: follow a path with the use button held

What is traced stays traced, in as many strokes as the player likes and however short each is.

The client draws the guide path and the growing stroke. Each sample of the held use button is judged on the server: it is **on** when within `tolerance` of a path, else off. Paths are cut into stations every `tolerance` of their length (at most 2,048 stations in all). Two consecutive on-samples of one stroke on the same path cover the stations between them; a jump across a gap, an off sample, or a sample that has not moved half a tolerance covers nothing new. The step **passes when coverage reaches `complete`**, with the score **coverage times accuracy** (accuracy is the share of samples that were on; 0 with no samples). Strokes are unlimited. It never fails by itself: with no `length` it waits; a `length` makes it time-gated and its deadline fails it with the coverage so far. A workpiece two blocks tall is refused (0.10.0), and an entity target is refused since 0.7.0 (the paths are fixed in world coordinates when the step begins).

<!-- schema: stint_sequence#/$defs/trace -->
```json
{ "path": { "type": "stint:points", "paths": [ [[0.5, 1.001, 0.2], [0.5, 1.001, 0.8]] ] },
  "tolerance": 0.06, "complete": 0.95,
  "look": { "guide_colour": 2431219120, "stroke_colour": 3758061618, "width": 0.04 } }
```

| Setting | Default | Meaning |
|---|---|---|
| `path` | required | A path source: `type` names a registered source (Stint's own is `stint:points`), and its other keys are that source's settings. An unknown or missing `type` is refused |
| `tolerance` | 0.06 | Blocks: a sample farther than this from every path is off it (about one cell at 16 a block). 0.01 to 1 |
| `complete` | 0.95 | The share of the paths' length that must be covered. 0.1 to 1 |
| `look` | pale guide, gold stroke | `{ "guide_colour", "stroke_colour", "width", "area" }`: ARGB numbers as above, the ribbons' width in blocks, 0.01 to 0.5, and (0.8.0) whether the holder sees an outline round the faces to trace (default true) |

**`stint:points`** writes the paths out in the data:

| Key | Meaning |
|---|---|
| `paths` | 1 to 16 paths. Each is a list of points `[x, y, z]`, or `{ "points": [...], "face": "up" }` |
| a path's points | 2 to 64 of them, 256 in all, in **blocks from the target's origin** (a block target's own block, or the lowest corner of its members' bounding box), each coordinate within 63 blocks of it |
| `face` | A direction (`up`, `down`, `north`, `south`, `west`, `east`): the outward normal of every point in that path, for a carved body's cells, which the world's blocks cannot tell. Without it each point's normal is read from the world when the step begins (a point on a face between a solid block and an open one faces the open one; up when it cannot tell) |

**`stint:web`** (0.8.0) lays the paths itself, over a vein: a closed web over its outer shell, through up to nine points spread round it and every prop an earlier step set, wherever they are; one path from each prop to the next.

| Key | Default | Meaning |
|---|---|---|
| `along` | required | The earlier `stint:set_props` step whose props the web passes |
| `wrap` | 9 | Points spread round the vein that the web also passes, 0 to 9; 0: the props alone |
| `max_gap` | 32 | The longest path over the faces between two of its points, 1 to 64 blocks. A web that cannot be laid is tried through the props alone |

A stretch under rock is not seen and cannot be traced until it is dug open. A vein no web can be laid on is never stuck: the trace passes without a score, which a yield's weighted mean leaves out.

The points should lie on a surface the player can aim at: the target's own block faces, or a carved workpiece's cells (a sample on cells is judged to the cell, no finer). Another mod may register a path source with `RegisterStintEvent.tracePath`; one whose paths come from the world says whether a trace with none passes (`TracePathSource.passesWithoutPaths`). The paths are worked out once, when the step begins, and kept.

A carve followed by a trace, with `remains` for a ruined carving:

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "carve", "type": "stint:carve", "on_fail": "fail_stint",
      "settings": { "resolution": 16, "guide": { "boxes": [[7, 0, 7, 9, 16, 9]] } } },
    { "id": "inscribe", "type": "stint:trace",
      "settings": { "path": { "type": "stint:points", "paths": [ { "points": [[0.4, 0.5, 0.9], [0.6, 0.9, 0.9]], "face": "south" } ] } } } ],
  "remains": { "items": [ { "id": "mypack:broken_staff", "count": 1 } ], "consume": true } }
```

### `remains`: what a failed stint leaves (0.7.0)

A failing stint ran nothing before 0.7.0. A sequence's `remains` names items given when the stint ends **failed**, Heddle outcomes run over them, and whether the target is consumed. The author's 95: a ruined staff may drop a broken staff.

| Key | Default | Meaning |
|---|---|---|
| `items` | `[]` | At most 8 stacks, each `{ "id": <item ID>, "count": 1 to 64 }` (count 1 if left out). An ID that names no item when the stack is given is logged and left out, since the readers do not look at the game's registries |
| `run` | `[]` | Heddle outcomes run over the stacks before they are given, each `{ "score"?, "run" }` as a `yield` entry: a `score` names steps of this sequence and a step with no score counts 0. An outcome may change or replace a stack, never add one |
| `consume` | `false` | `true`: the target is removed when the stint ends failed, with no drops (members broken with no tool and nothing collected). Refused at load on a zone, whose blocks are a player's |

- **When:** only when the stint ends `FAILED` (a step's `fail_stint`, a live session's loss, a held zone's disturbance). Not on a reset, a target that is gone, an operator's `/stint end`, or a completion. The target is not consumed when a listener of the failed event began a new stint on it.
- **Order:** the stint ends as before (inputs lost, `StintEndedEvent(FAILED)` posted), then the remains are made, then the target is consumed. A listener on the failed event still sees the target in place.
- **To whom:** the player whose act failed the stint, into their inventory, what does not fit dropped at their feet. With no player (a deadline found at a chunk load, a zone's disturbance), dropped at the target: a block target's centre, an entity's position, a zone's corner. `consume` with no player drops nothing.
- **On ore:** a stint on ore never fails, so a sequence with `remains` is refused where an ore target file names it (the target is refused, the sequence alone still loads).
- **Marked for the world check** (rule 8): `remains` is in `schemas/kinds.json`'s `world` list, watched by the console row `stint-remains` and broken by a fault in `testing/world-faults.json`.

Checked when the files load, beyond the schema: `resolution` is 1 or 16; box numbers whole, in bounds, `lo < hi`, at most 32 boxes; `blocks` only at resolution 1 and `look` only at 16; a trace's tolerance and complete within their bounds and its path source known and satisfied; `stint:points` within 16 paths, 2 to 64 points, 256 points in all, 63 blocks; a carve or trace step never optional; `remains` within 8 stacks, counts 1 to 64, a `run` score naming a step of the sequence, `consume` a boolean and not on a zone.

## A pattern file: `data/<namespace>/stint/pattern/<path>.json` (0.10.0)

The cells a carver keeps of a log two blocks tall, for `stint:carve`'s `guide.pattern`. Made in the game with the pattern editor (`/stint pattern place`, then `save <id>`; [the editor's page](pattern-editor.md)) and as readable as a drawing:

<!-- schema: stint_pattern -->
```json
{ "format": 1, "resolution": 16, "size": [16, 32, 16],
  "layers": [
    { "y": [2, 30],
      "rows": ["................", "................", "................", "................", "................", "................", "................", ".......##.......",
               ".......##.......", "................", "................", "................", "................", "................", "................", "................"] } ],
  "mymod:stave": { "slots": 3 } }
```

| Key | Meaning |
|---|---|
| `format`, `resolution`, `size` | 1, 16 and `[16, 32, 16]`: the only ones this version reads |
| `layers` | Lowest first. `y` is from and to, the end not counted: every height between has the same `rows`. A height no layer names is empty. A row is one z (0 first), its characters one x each (0 first): `#` a cell to keep, `.` none |
| a key with a namespace | Another mod's (Cantrip's school and slots). A save keeps it word for word, and Stint never reads it. A key with no namespace is refused |

A pattern with no cell is refused. One that fails is left out with one log line; the rest load.
