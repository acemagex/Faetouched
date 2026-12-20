# Stint 0.3.0: the signatures sketch (the vein's second pass, B-151)

What B-151 builds Stint 0.3.0 from: a memory step on Stint's shelf (`stint:recall`), `stint:set_props` changed by data on the author's answers, and every part of a stint drawn for every watcher alike. Against the author's answers of 2026-12-12 (`knowledge/mods/stint.md`, "Open questions"; the plan session's brief), [Stint's contract](../../../knowledge/apis/suite-stint.md), Stint 0.2.0 as built ([its sketch](api-sketch-0.2.md)) and Heddle 0.10.0 as built.

**Second version** (2026-12-12): answers the review of the first (`693595a1`, nine findings) and an analyst's check of it (`reference/research/2026-12-12-stint-03-sketch-check.md`: four blocking, fourteen to fix, seventeen notes). What changed is listed in section 11; it describes what is built, and says where a choice is not.

**The author's words this answers:**
- A: "A spike leaves your inventory one at a time as each is set"
- B: "No take back on spikes. A badly placed spike just provides 0 to whatever value spike accuracy will correlate to."
- C: "A tier 2 strike must land on the notch precisely, not just the block itself. A success radius for accuracy. This still forces the player to follow the web."
- D: "A web should have a minimum of three spikes."
- I: "Every player should see everything in every stint equally."
- The beat: "Shelf the tempo system for ore mining for now; I am not sure if I like how I expect it to feel. I kind of want a memory game instead, where blocks flash in a sequence, and the player must replicate that sequence in one shot."

**Why 0.3.0:** it adds api (two members, section 3) and data (a step type, settings), which a patch never does (sketch 0.1, section 13); it changes no default and no meaning of 0.2.0's data, and every format stored or sent before reads the same, so it is a minor with no named break. `stint:beat` stays on the shelf unchanged; the pack's veins stop using it.

**Proposals for the author** are marked **[proposal]**, each with its options and a recommendation, and gathered in section 9, which says for each whether the other options are data settings already or would need code.

## 1. The shape in one paragraph

**`stint:recall`** shows a sequence of flashes on the target, then the player repeats it, one left-click a flash, through Heddle's picker; the step passes with the share repeated. What flashes is a pool of anchors the data names: the target's blocks (tier 1: the flashed block lights on every exposed face, and a click on any face of it is right), the notches of a web joining an earlier `set_props` step's props (tier 2, a click right only within a success radius of the notch: the author's C), or the props themselves. The sequence, its showing and every answer are in the step's shown data, so every watching client draws the same flashes at the same game time and the same answers (the author's I). **`stint:set_props`** gains settings, each defaulting to 0.2.0's behaviour: one input drawn as each prop is set, no taking back, a minimum count, lenient placement (a badly placed spike is allowed and scores 0, so a vein is never stranded), and a score by spike accuracy against ideal places every watcher sees. The record's, summary's and network formats stay at 1, 1 and "1"; set_props' own step state moves to format 2, reading format 1 unchanged (section 5).

## 2. What this rests on

As 0.2.0's sketch, section 2, and:
- **Heddle's picker gives a click's hit point** as an anchor of the volume's type: on a face volume, `Anchor.Face(pos, face, u, v)`, `u` and `v` the hit point projected on the face and clamped to 0..1 (`Picker` 227-239, `AnchorFrames` 132-161), so the server knows a click's world point (`Anchor.Face.world()`); it checks reach and takes the point on trust, as set_props already does. A `CLICK` volume on `ATTACK` reports once a press and consumes the game's attack there (and the press's repeats), so the vein is not mined.
- **Heddle's timed input gives a hit no point,** only its block and face (`TimedHit`), so a success radius cannot apply to `stint:beat`'s hits without a change to Heddle (the beat is shelved for ore anyway; section 7).
- **0.2.0's web** (`step/Web`) and **faces** (`step/VeinFaces`), reused.

## 3. What Stint's api gains (two additions)

```java
public interface StepType<S, T, A> {
    /** Since 0.3.0: whether this step, with these settings, draws its inputs itself; by default the type-wide answer. */
    default boolean drawsInputsItself(final S settings) { return drawsInputsItself(); }
}
public interface StepContext<S, T> {                 // only Stint implements it (the engine's Ctx and the live session's)
    /** Since 0.3.0: how many of the step's input the acting player holds now (inventory and offhand); 0 with no input or no player. */
    int inputsHeld();
}
```

- **`drawsInputsItself(S)`**, a default on an interface mods implement: the engine asks it in place of the type-wide method in its one place (`Engine` at the step's begin), whose answer it returns by default, so no step type's behaviour changes. `set_props` answers by its `draw` setting.
- **`inputsHeld()`**, on an interface only Stint implements (both of its contexts carry it): what `ready` needs to refuse a step that draws one input at a time when the player holds none, without drawing.
- Nothing else in the api.

## 4. `stint:recall`, the memory step

| Setting | Type | Default | Meaning |
|---|---|---|---|
| `from` | `"faces"`, `"notches"` or `"props"` | `"faces"` | The pool that flashes: the target's blocks (each stored as one of its exposed faces, lit on all of them, judged by the block), the notches of the web joining `along`'s props, or `along`'s props |
| `along` | an earlier `set_props` step's ID | none | Required with `notches` or `props` (a load check, as for the beat and the drive) |
| `notches_per_gap` | 1 to 8 | 2 | With `notches`: notches a gap of the web |
| `length` | quantity, 1 to 16 | required | How many flashes in the sequence |
| `repeats` | `"never"`, `"apart"` or `"any"` | `"apart"` | Whether an anchor may flash twice: never (the length is cut to the pool), not twice in a row, or freely |
| `flash_ticks` | 2 to 40 | 10 | How long one flash lasts |
| `gap_ticks` | 2 to 40 | 6 | Between two flashes (at least 2, so a repeat never reads as one long flash) |
| `lead_ticks` | 0 to 100 | 20 | From the step's begin to the first flash (time to look) |
| `replays` | 0 to 3 | 0 | How many times the player may ask for the showing again before the first answer |
| `on_miss` | `"end"` or `"continue"` | `"end"` | A wrong click ends the attempt, scoring the share repeated before it; or the attempt goes on to the end, scoring the share right |
| `radius` | 0.05 to 1 block | 0.3 | A click counts on a notch or prop only within this distance of its point (the author's C) |
| `texture` | a texture path, at most 64 characters | `minecraft:textures/block/white_concrete.png` (vanilla; a placeholder, choice F) | How a flash and an answer are drawn |
| `colour`, `hit_colour`, `miss_colour` | ARGB, a whole number written signed or unsigned (`4292915264` is gold) | white; gold; red | The flash; a right answer; a wrong one |
| `sound` | a sound event, at most 64 characters | none | Played on each client as each flash lights, where it lights |

A load check bounds the showing: `lead_ticks + 16 × (flash_ticks + gap_ticks)` at most 600 ticks, half the session's idle limit of 1,200, so a showing at its bounds never idles its holder out. A `recall` step is never optional (two open at once would share one scene).

**What it does:**

- **Ready:** the step is not begun while the target shows fewer than 2 blocks with an exposed face ("uncover more of it"): a one-block glimpse of a vein is no memory game, and the player can always dig more of it out. Nothing is drawn, so a refusal costs nothing.
- **Begin:** the pool is made now, falling back in order: the web's notches (as the beat makes the web, stored in its sent form) when there are at least 3 props and the web can be made; else the props, judged within the radius the same way, when there are at least 2 (a spike placed badly enough to break the web, which lenient placement allows, costs the web, not the step); else the target's blocks. The sequence is drawn from the server's random source by `length` and `repeats`, and stored. The showing starts at now + `lead_ticks`. Should the pool be empty at begin (the faces covered between ready and begin), the step passes with 0, logged: the builder's floor, never a stuck vein, and never the best Cut for nothing.
- **The showing:** flash k is lit from `show + k × (flash + gap)` for `flash` ticks, on the world's game time, so every client draws it at the same moment from the shown data; a client that arrives mid-way sees the flash of the moment. On a block pool the flash lights every exposed face of the flashed block, so it is seen from wherever the player stands. A click during the showing is refused ("watch first") and costs nothing; a client draws on its own game time, which trails the server's, so a click after the last flash ends on screen always reaches the server after its showing has ended.
- **The answer:** a left-click through Stint's pick handler `stint:recall`, on the holder's click volumes (one per exposed face, at most 64: first, for a block pool, the face of each block nearest the player, so every block has one, or for a point pool the faces under the sequence's anchors; then the nearest of the rest), is an act `Answer(pos, face, u, v)`. Answer k is right when, for a block pool, the click is on flash k's block, any face of it; for notches and props, the click's world point lies within `radius` of flash k's point. The answer is stored with whether it was right, and drawn for everyone (gold, or red where it landed). With `on_miss: "end"` the first wrong answer ends the attempt; the step passes with right answers / length. A vein never fails (the floor): a miss lowers Cut, never the count. A click with no point counts as no answer.
- **A replay:** a right-click on a volume before the first answer, while `replays` remain and the showing has ended, starts the showing again from now + `lead_ticks`; otherwise it is refused ("it cannot be shown again now").
- **Leaving** (logout, quitting, the idle limit, too far, death) keeps the attempt open, its answers kept, the showing not repeated (the author's R7, section 9): the stint waits, and whoever takes it up next answers on from where it stood. A restart is the same: the state is saved as it stood. The idle limit still ends a session that does nothing for 1,200 ticks, but that is now only leaving, never the end of the attempt.
- **A showing nobody saw:** the state keeps whether a holder was there as the showing began. When the stint is taken up and nothing has been answered yet, a showing begun with no holder (the step began as its holder left) is shown from now + `lead_ticks`. Any other take-up (the holder's own touch during the showing, a held right-click after the mark, a return after leaving) changes nothing.
- **Passes** always (offers `count_as_missed` and `end_with_score`, uses neither).
- **State** (format 1), a tag of packed arrays: the sequence (positions as longs, faces as bytes, points as two 16-bit fractions in an int), the answers the same way, the right marks as bytes, the judge, the show time, flash, gap, lead, the replays left, the radius, the miss rule, whether a holder saw it begin, and the web in its packed form. **Shown:** the state, the texture and colours, the sound. Measured by a plain test at its bounds (16 flashes, 16 answers, a web of 63 notches over 8 props, 64-character texture and sound): see section 6.

**[proposal R1] What flashes.** (a) Tier 1, the vein's blocks, judged by block; tier 2, the web's notches, judged within the radius (built as the pack's data; it keeps the spikes' web as the thing the player follows, as the author's C wants, and a tier-1 vein needs no spikes). (b) Tier 2, the spikes themselves (`from: "props"`, a data change). (c) Both tiers, the blocks (`from: "faces"`, a data change; the web then only decorates).

**[proposal R2] How long a sequence.** (a) Tier 1, `clamp(3 + size / 12, 3, 7)`; tier 2, the notches' count, at most 8 (three spikes, two notches a gap: 6) (recommended: a bigger vein asks a little more, and memory spans past 7 are hard). (b) A fixed length per tier (5 and 7). (c) Richness raising it (`target_number richness`). All three are data (`length` is a quantity).

**[proposal R3] The pace.** (a) 10 ticks a flash, 6 between, 20 before the first (recommended). (b) Slower for tier 2 (14 / 8), whose flashes are small points. Data either way. Seeing it again: the author's "in one shot" answers it, no replay (`replays: 0`); the setting stays for other targets.

**[proposal R4] Far-side flashes.** On tier 2 a notch on the far side of the vein cannot be seen from where the player stands. (a) A sound at each flash, played where it lights, so the player hears which side (built: the `sound` setting; the test veins name none; the pack names a sound when the author picks one) (recommended). (b) Leave it to the player to stand where the web shows (no sound). (c) Light the flashed notch's whole block faintly as well (code: a second decal). **The author chose (a) and (c); both built** (section 9).

**[proposal R5] Input.** (a) A left-click on the flashed block or notch, a right-click to see it again where replays are allowed (built; the same hand as mining, and the picker consumes the click so the vein is not mined) (recommended). (b) A right-click to answer (code: the button is fixed in the client's volumes; not built).

**[proposal R6] The success radius (the author's C).** (a) Binary: a click within the radius is right, outside wrong (built) (recommended: "in one shot" reads as right or wrong). (b) Graded: inside the radius, an answer scores less the farther it lands (code; not built). Either way the radius is not drawn; drawing it (a faint ring at each notch) would be a client change.

**[proposal R7] Leaving mid-recall.** (a) The attempt ends where it stands: passes with the share answered right, as the beat did (the first build). (b) The attempt stays open: answers kept, the showing not repeated. A dropped connection costs no answers, but it can cost the showing: a holder who leaves before or during it is never shown it again (with no replays), and whoever takes the stint up next answers from memory, or blind. **The author chose (b); built** (section 9).

**A second player** is settled by the contract ("act-driven stints keep one holder", `suite-stint.md`): watchers see the flashes and every answer as they happen; only the holder's client has click volumes, so a watcher's click on the vein meets Stint's touch guard ("someone else is working this"), never recall.

## 5. `stint:set_props`, changed by data

| New setting | Default (0.2.0's behaviour) | The pack's veins | Meaning |
|---|---|---|---|
| `draw` | `"at_begin"` | `"each"` | All inputs drawn when the step begins, or one drawn as each prop is set (the author's A) |
| `take_back` | `true` | `false` | A click on a set prop takes it back (the author's B: no) |
| `min_count` | 0 | 3 | The step wants at least this many props, whatever its count says (the author's D); with an input it needs `draw: "each"`, a load check (drawn at begin, the engine would draw the input's count while three are set) |
| `placement` | `"strict"` | `"lenient"` | Strict: a cell too close, or too far over the faces, is refused (0.2.0). Lenient: allowed, scored by where it stands (the author's B) |
| `score` | `"set"` | `"accuracy"` | The step's score: 1 once complete (0.2.0's meaning), or its props' mean accuracy; with `"set"` no ideal places are picked or shown |
| `accuracy_radius` | 1.0 | 1.0 | Blocks from the ideal place at which a prop's accuracy falls to 0 |

- **The step's state moves to format 2** (`{count, set}` gains the ideal places, the places taken and each prop's accuracy, all optional fields); a format-1 state reads as format 2 with none of them, through the format's migration, so a stint saved under 0.2.0 resumes as it was.
- **With `draw: "each"`:** the step draws its own inputs (`drawsInputsItself(settings)`); `ready` refuses ("you need at least one to begin") while the player holds none (`inputsHeld`); each prop is checked first, then draws one, refused ("you need another") when the player has none left, the prop then not set; then it is set. Each drawn input is recorded at once with its `returns`, so completing returns them as in 0.2.0 and failing loses them. **[proposal S2]**
- **Never stranded** (with no take-back): under `lenient` placement the only refusals are a buried face, a cell off the target, and a cell already holding a prop; `ready` checks there are at least the wanted count of free cells on exposed faces (spacing 0). A prop set too close or too far from the last is scored by where it stands, as every prop: far from every untaken marker, 0, as the author's B wants. With `strict` and no take-back (data that asks for both), a step whose next prop has no legal cell left passes with what is set (the search runs only then, and stops at the first legal cell). One way remains to box a vein in: a block the player places against it after `ready`, which buries faces; the refusal says the face is buried, and the player can always take the block away.
- **Accuracy [proposal S1].** (a) **Distance from ideal places** (built): at begin, the wanted count of ideal places are chosen at cell centres of the step's grid on the exposed faces, spread as far apart as the faces allow (farthest-point picking from the cell nearest the members' centre, ties by member and face order: deterministic), and shown to every player as faint markers; a prop's accuracy is `max(0, 1 − d / accuracy_radius)`, d its distance to the nearest ideal place not yet taken (that place is then taken, unless the prop scores 0: a badly placed prop takes no marker), whatever the strict rules would have said: on a one-block vein every cell sits closer than the default spacing, yet a spike on its marker scores 1 (recommended: the player sees what is asked, and a watcher sees the same). (b) **Spread:** a prop's accuracy is its distance to the nearest other prop over the ideal spacing, capped at 1 (code; not built). (c) **The web's coverage:** the share of the vein's exposed faces the finished web crosses (code; not built). The step's score is the mean of its props' accuracy over the wanted count, and the shown data carries each prop's accuracy as it is set. The match is greedy, so a spike's accuracy can depend on the order set; numbering the markers would make the order plain (a client change, not built).
- **[proposal S3] What accuracy feeds** ("whatever value spike accuracy will correlate to"). (a) Cut, beside the memory step: the tier-2 yield scores `{ "memory": 2, "spikes": 1 }`, the memory twice the spikes (recommended: the strike stays the main skill, the placing counts). (b) Cut, equal weights. (c) A quale of its own (the split's yield, or Richness). Data in the pack's sequence files whichever; Stint gives the score.
- **The web needs three** (the author's D): with `min_count` 3, two props never make a web; a `stint:recall` `from: "notches"` on fewer than 3 props falls back (section 4).

## 6. Everything for every watcher (the author's I), and the sizes

| What the holder sees | 0.2.0 | 0.3.0 |
|---|---|---|
| The props as set | every watcher | every watcher |
| The ideal places and each prop's accuracy, the score as it builds | (none) | every watcher, in set_props' shown data |
| The recall's flashes, answers and score as it builds | (new) | every watcher, from recall's shown data and game time |
| The ghost under the crosshair, the hover outline, a refusal's message | the holder | the holder **[proposal S4]** |
| The beat's lit notch | the holder (only the holder runs the beat) | the holder: the beat is shelved for ore and left as built (section 7) **[open point, section 10]** |

**[proposal S4] The ghost for watchers.** The ghost follows the holder's own aim, which the server does not know. (a) Holder only (built) (recommended: what is asked, the ideal places, and what is done, the props and answers, are seen by all; the aim is the holder's hand). (b) Send the holder's aim to watchers (code: a new message on every aim change, a network version move; not built).

**Sizes** (a plain test, `Vein03Test`, at the bounds, with a control): recall's shown data at its bounds is 3,668 bytes of the 4,096 every step's may take (a control: a second web would not fit); set_props' shown data gains up to 8 ideal places and 8 accuracies; the tier-2 summary (64 members, mark, set_props at 8 props with its ideals and accuracies, recall at its bounds) is 7,356 bytes and drops nothing.

## 7. `stint:beat`, on the shelf

Unchanged in 0.3.0. Its pages say the pack's veins no longer use it ("Shelf the tempo system for ore mining for now"). A success radius cannot reach it without Heddle giving a timed hit its point (section 2): written down for a later Heddle, should the beat come back.

## 8. Tests

- **Plain tests:** recall's sequence drawing (`repeats`, the length cut to the pool, one anchor once), the showing's timetable, judging (a block, any face of it; a notch within and just outside the radius), `on_miss` both ways and the score over the whole length; set_props' ideal places (spread, deterministic, never on a buried face), accuracy (the formula, 0 past the radius, an unset spike counting 0, a taken place never matched again); the settings' load checks (recall and set_props, with controls); set_props' defaults equal to 0.2.0's, and a format-1 state read as format 2; the sizes at their bounds.
- **Mutants** (`tools/stint-mutants.js`, seventeen new): a repeat twice in a row under apart, the flashes not spaced by the gap, a notch right anywhere on its block, a miss not ending a one-shot attempt, the score divided by the answers given, a take-up after leaving showing it again, the glow as bright as the flash, a flash sounding again when drawn again, a far spike still scoring, a spike refused softly scoring 0 on its marker, an unset spike left out of the mean, a taken ideal matched again, a spike scoring 0 taking a marker, a min_count with draw at begin loading, draw each with no input loading, an unsigned colour refused, an optional recall loading.
- **The test world (module V, extended):** V7, tier 1 with recall on a dried kelp vein (the showing in the shown data; a click during it refused; a touch by its holder repeating nothing; a perfect answer, harvested; on a second vein, a miss ending the attempt at its share); V9, tier 2 on wet sponge with spikes drawn one at a time (none drawn at begin; a buried face drawing nothing; the inventory falling by one per spike; no take-back; a spike too close set with accuracy 0; three spikes the minimum; the score the mean), recall on the notches (a click 0.2 off right, one 0.4 off wrong), the drive and the harvest with the spikes returned; V10, a watcher receiving the accuracies and ideal places, each flash's showing and each answer, and a stand-in that never watched receiving nothing. Each row's control: a jar with the rule broken, the row failing for it. Module T and the 0.2.0 rows run with them; the bare server.
- **The author's page:** the rows for the memory step, the spikes one at a time, the ideal places and accuracy, and a second player seeing all of it.

## 9. Choices for the author: answered (2026-12-12)

The author answered every choice on 2026-12-12 (relayed by the plan session; the author's words in quotes where more than a letter was written).

| | Choice | The author's answer | Built as |
|---|---|---|---|
| R1 | What flashes | as proposed | tier 1 the blocks, tier 2 the notches within the radius |
| R2 | How long | (c): richer veins ask for longer sequences | data: `length` is a quantity, and `{ "type": "target_number", "name": "richness" }` reads the record's Richness (drawn at the mark), so the pack's files (B-156) need nothing new from Stint |
| R3 | The pace | as proposed | 10 / 6 / 20 ticks; no replay ("in one shot") |
| R4 | Far-side flashes | "A and C" | the sound at each flash, where it lights (the pack names it), **and** the flashed notch's or prop's whole block glowing faintly on every exposed face as the point flashes (built in 0.3.0 after the answer) |
| R5 | Input | asked to have it explained, then (second round): left-click answers, as built | left-click answers, right-click replays |
| R6 | The success radius | as proposed | binary, 0.3 blocks, not drawn |
| R7 | Leaving mid-recall | (b): the attempt stays open | built in 0.3.0 after the answer: leaving (logout, quitting, the idle limit, too far, death) keeps the attempt open, its answers kept, and the showing is not repeated; the stint waits for a take-up, and the next holder answers on from where it stood. Only a showing nobody held at its begin is shown on the next take-up (section 4) |
| S1 | Spike accuracy | as proposed | distance from ideal places every player sees, falling to 0 at 1 block |
| S2 | When spikes are short (draw each) | as proposed | begin needs one; each spike set needs one more |
| S3 | What accuracy feeds | "Spike accuracy feeds cut. The memory game should affect a separate qualia." | data: the yield's entries each name the steps whose scores they read, so one entry sends `{ "spikes": 1 }` to Cut and another `{ "memory": 1 }` to a quale of its own, with nothing new from Stint (the pack's files, B-156) |
| S4 | The ghost for watchers | as proposed | holder only |
| P1 | The least of a vein to play | stays as built in Stint; "The smallest vein size possible should be, say, 8. We are solving worldgen interference anyways.": a rule for the pack's generation (B-156) | 2 blocks with an exposed face |
| E, H | the split; death mid-step | as built | the burst at every spike; dying ends the session. For recall, dying is leaving, so under R7 the attempt stays open with what was answered |
| | Session limits | "keep, tune in play" | 1,200 idle ticks, 8 blocks |

A, B, C and D are the author's words, built as written; R6's "binary" is one reading of C's "a success radius for accuracy", and the author kept it. I is built for everything the server knows (the props, the markers, the accuracies, the flashes, the answers, the scores); the ghost stays with the holder (S4, kept); the beat's lit notch, should the beat come back, is a question still to put to the author (section 10).

## 10. Open points

- **The pack's sequence files** (B-150 landed them on the beat as built; they move to recall after this merges): tier 1 `mark, recall (from faces)`; tier 2 `mark, set_props (draw each, no take-back, min 3, lenient, score accuracy), recall (from notches, along the spikes), drive`, the yield's weights by S3. Raise the input count's clamp minimum to 3 with `min_count` 3. A stint begun on the beat keeps its sequence: a vein whose sequence changes mid-stint waits (0.1.0's rule), so the change lands between stints.
- **A 0.2.0 client** can join a 0.3.0 server (the network version stays "1") but draws no memory step and no ideal markers.
- **The sequence is in every watcher's shown data before it is shown,** so a client mod could read it ahead; nothing in the pack prints it (`/stintclient` prints states and counts). Revealing it flash by flash would cost a summary per flash; not worth it now.
- **A single-block tier-2 vein under strict placement** can never take two spikes at the default spacing (cell centres on one block are at most about 1.22 apart): 0.2.0's behaviour; the pack's veins use lenient placement, which counts at spacing 0.
- **The beat's success radius** waits on Heddle (section 2).
- **The beat's lit notch for watchers** (the author's I): the beat is the holder's own timed input in Heddle, run on the holder's client, so watchers see the web and the cracks but not the lit notch. Should the beat come back for some target, showing it to watchers would need the beat's clock in its shown data, as recall's timetable is (code, a later Stint). Not yet put to the author: the answers of 2026-12-12 asked only about the ghost (S4); worth asking should the beat come back.

## 11. What changed from the first version

| Finding | Answer |
|---|---|
| Review 1, analyst 4: accuracy on by default broke the version rule | `score` setting, default `"set"`; ideal places picked and shown only with `"accuracy"` |
| Review 2, analyst 4: set_props' state | format 2 with a migration from 1 (section 5) |
| Review 3, analyst 3: recall's size | packed arrays, no world point stored, IDs at most 64 characters, measured at the true bounds with a control (section 6) |
| Review 4, analyst 14: the ghost and lit notch for watchers | S4, a proposal; the beat's lit notch stays as built, the beat shelved |
| Review 5, analyst 8: what accuracy feeds | S3, a proposal |
| Review 6: which choices are settings | section 9 says, for each |
| Review 7, analyst 11: min_count with draw at begin | a load check |
| Review 8, analyst 15: "Heddle's flash" does not exist | vanilla `white_concrete`, a placeholder |
| Review 9, analyst 2: tier 1 judged on one face | judged by block; the flash lights every exposed face |
| Analyst 1: a stray right-click ending recall | recall never passes on a take-up or on leaving; a take-up only shows a showing nobody held as it began (section 4) |
| Analyst 5: a recall begun as its holder leaves | the same rule: shown again on the next take-up |
| Analyst 6: a showing past the idle limit | a load bound of 600 ticks |
| Analyst 7: a badly placed spike breaking the web | the pool falls back to the props before the blocks |
| Analyst 9: 64 volumes on a big vein | the pool's faces get their volumes first |
| Analyst 10: small pools | ready refuses under 2 blocks; an empty pool passes with 0, never 1 |
| Analyst 12: stints begun under 0.2.0 | the sequence change lands between stints (section 10) |
| Analyst 13: far-side flashes | R4 |
| Analyst 16: missing load rules | recall never optional; `along` an earlier set_props step; `gap_ticks` at least 2; more than 63 notches falls back to the props |
| Analyst 17: never stranded | said plainly, with the placed-block case (section 5) |
| Analyst 18: binary or graded radius | R6 |
| Analyst 26: S2's other reading | in S2 |
| Analyst 32: leaving mid-recall | R7 |
| Analyst 30, 31: single-block veins, misclicks | section 10, and the author's page |
| Review of 13ff4350, 1: a spike on its marker scoring 0 where the strict rules would refuse it | every prop scored by where it stands; a prop scoring 0 takes no marker (section 5) |
| Review of 13ff4350, 2: the holder's flash lost on moving | the client redraws the flash of the moment after a rebuild |
| Review of 13ff4350, 3: draw each with no input could never begin | refused at load and by the schema |
| Review of 13ff4350, 4: the beat's lit notch and I | an open point (section 10); section 9 says what of I stays with the holder |
| Review of 13ff4350, 5: a click with no point judged at the centre | counts as no answer |
| Review of 13ff4350, 6: colours as signed ints | read signed or unsigned, bounded in the schema |
| Review of 13ff4350, 7: the README's version | 0.3.0 |
| Review of e8e62d69, 1: a flash's sound replayed when the holder moved | the sound plays once a flash (`Recall.sounds`), the redraw is silent |
| Review of e8e62d69, 2: no test held the soft-refusal rule | `SetProps.scored`, tested, with a mutant |
| Review of e8e62d69, 3 to 6: lines against the code, a doc comment, the glow's vein, the beat's lit notch | corrected |
