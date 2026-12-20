# Stint 0.4.0: the memory step after the author's first play (B-171)

**First version** (2026-12-13). The author played the memory step in his game for the first time (Stint 0.3.0, a tier-1 tin vein): "Right clicking does reveal a singular block of the tin vein. The rest of the vein then shows "it cannot be shown again now." The memory game flashes WORK, but they're not exactly playable. First, they need to play on loop with a delay between loops until the first left click is input. Also, revealing one block of the vein should reveal the whole vein at once." Two more asks the same sitting: one command for a vein above him, and "Does the memory game account for the fact that the player can't access all blocks at once? It should only use the outermost shell of the vein."

**Why 0.4.0:** it adds data settings (`loop`, `loop_gap_ticks`, and the reveal's, section 4), which a patch never does; every default keeps 0.3.1's behaviour, so other sequences keep their meaning, and no format or api is removed or changed.

## 1. What he met, read in the code

- **"Reveal a singular block":** marking begins the memory step (the tier-1 file's second step, `faetouched:vein/tier1`), whose showing starts after `lead_ticks` (20) and lights one block at a time; what he saw as one block revealed is the first flash. Nothing in Stint draws the vein on the mark itself.
- **"It cannot be shown again now":** a right-click on a volume during the memory step is a replay request (`RecallPicks`: the use button is `RecallAct.Replay`). The pack's file names no `replays` (0), so every right-click on the vein's other blocks is refused with that message (`RecallStep.act`).
- **"Not exactly playable":** one pass of 3 to 7 flashes, with no second look; a player who looked away at the start has nothing to answer from.

## 2. The showing loops (`loop`, `loop_gap_ticks`)

| Setting | Type | Default | Meaning |
|---|---|---|---|
| `loop` | boolean | `false` | The showing repeats, with `loop_gap_ticks` between the end of one pass and the start of the next, until the first answer; then it stops for good |
| `loop_gap_ticks` | 2 to 200 | 40 | The pause between passes (two seconds); at least 2, as `gap_ticks`, since a pass's last flash and the next pass's first may be the same block (raised from 0 in review, B-171) |

- **The timetable:** a pass is `flash + gap` per flash, less the last gap; the period is that plus `loop_gap_ticks`. Flash k of pass p lights from `show + p × period + k × (flash + gap)`. A pure `Recall.litAt(time, show, n, flash, gap, loopGap, looping)` answers it, so every client still draws the same flash at the same moment from the shown data and game time.
- **When it stops:** at the first answer (the shown data then holds an answer, and a client draws no more flashes); the answering is one attempt, as before (`on_miss`).
- **Watch first:** an answer before the **first** pass ends is refused, as today; after it, any time, even mid-pass (the pass stops there).
- **The sound** plays once per flash per pass (the key of a flash takes its pass's start).
- **The idle limit:** the session still ends after 1,200 ticks (a minute) with no act, so a holder who only watches for a minute (about eight passes of seven flashes) leaves, as walking off does. Under R7 the attempt stays open: a touch on the vein takes it up again and the loop goes on where it stands, the sequence unchanged. Nothing new is built for it. (A step keeping the session alive while it loops would be code, and "keep, tune in play" was his word on the session's limits.)
- **Leaving** keeps the attempt open (R7); on a take-up the loop simply goes on (no answers yet) or stays stopped (answered).
- **With `loop` on, `replays` has no job:** a right-click on the vein during the memory step does nothing, silently (no message); with `loop` off, 0.3.1's refusal stays.
- **The load check** on the showing's length applies to one pass; `loop_gap_ticks` is bounded by itself.

## 3. The outermost shell, and his sight

- **Confirmed: only the outermost shell flashes.** The pool is the target's members with a face open to air at the moment the step begins (`RecallStep.faces`, through `VeinFaces.exposed`: a face beside another member or a full block is not exposed). An inner block or a covered one never flashes, and the flash lights every exposed face of the flashed block.
- **When the pool is taken:** once, as the step begins. The sequence is drawn then, and stored; the loop repeats that same sequence. **If he digs more out between loops,** the sequence does not change: newly exposed blocks never join it. Re-drawing the sequence mid-loop would change the game under him, so it stays fixed. **If he covers a flashed block** (places blocks against it), the client draws its flash only on the faces open at that moment (`RecallClient.frame`), and builds its click areas from the faces open then: a block he covers on every face shows no flash and cannot be answered until he uncovers it. That is left as it is (he covered it himself); a fallback to the stored face would be code, not in 0.4.0.
- **Where he stands (a choice for him):** with the vein dug free all round, a flash can fall on its far side, out of his sight.
  - **(a)** As now: any block of the shell; with the loop he can walk round between passes, and the R4 sound says where it lit (**recommended**: the loop removes most of the cost, and the game stays the same wherever he stands).
  - **(b)** Only blocks with an exposed face in his line of sight when the showing starts (the server traces from his eyes to each face); fewer blocks to draw from, and a vein seen from one side plays as a smaller one.

## 4. The reveal: what marking shows (a choice for him)

He wants a mark to show the whole vein, not one block. Today the vein block is drawn as stone with a pale overlay (a placeholder), so he could not find a vein by eye before marking.

- **(a)** Every **exposed** face of every member tinted while the stint is in play (a faint decal of the vein's colour on each face open to air, redrawn as he digs more out): he sees all of the vein he could see if the art were final; buried members stay hidden until dug free.
- **(b)** As (a), **plus the buried members through the rock** (an outline or ghost of every member, seen through what covers them). This is the literal reading of his words ("reveal the whole vein at once"). It shows where a marked vein's buried blocks lie; every one must still be dug out to play. The sketch's own reading, not his: it gives away more than (a) or (c) about a vein's extent, and his worldgen answer (veins not left in cave walls, a prospecting system to come, `reference/research/2026-12-12-author-answers.md`) suggests he wants finding a vein to take work; whether that reaches a vein already found and marked is his to say.
- **(c)** As (a), **plus the vein's size** in words when marked ("a tin vein of 23 blocks, 9 uncovered"): he knows how much is left hidden without being shown where.
- **(d)** A brief pulse only: every exposed face glows for two seconds at the mark, then fades.

**Recommended: (c),** on the sketch's own reading above: it shows everything that can be seen and says how much cannot. **(b)** is what his words say literally; if he means them so, (b) is built the same way, the buried members drawn through the rock. **Watchers** see the same tint (the author's I), drawn by each client from the record's members and the level, as the flashes are; the size line goes to the holder (it is a message, not a drawing). **Built as data:** a `reveal` setting on the target file (`"none"` by default, 0.3.1's behaviour; `"exposed"`; `"exposed_and_size"`), so the pack's tin files choose it. Not built until he chooses.

## 5. The command (pack, not Stint)

`/tinvein [tin|deepslate] [size]` (operators): a vein of a natural shape, grown face to face from the block directly above the head of whoever runs it, so that block is always its lowest; whatever stands in those blocks is replaced; size 20 by default (a mid-sized vein; since B-166 Lode's tin veins are 8 to 48 blocks, most near 28), 1 to 64 (the target files' `max_size`). For a player the base is the block holding the top of its box rounded up, so one standing on a slab, a path or snow is never inside the vein; from a position with no entity, the position's block + 2. Cells past the build height are left out and the message counts only those placed. It belongs to the pack (`minecraft/kubejs/server_scripts/faetouched_vein_command.js`): the vein blocks are the pack's, and Stint's api has no need of it. Plain tests (`tools/test-tinvein.js`): 1,000 seeded shapes good (sizes 1 and 2 checked for size, start, connection; from 5 up also never a line), the base on a full block, on a slab and at a position, and cells past the build height left out; each with a control a broken copy fails. A test-world row, N7, comes with 0.4.0's build (it also checks the looping memory step).

## 6. Tests

- Plain: the looping timetable (a flash in the second pass, the gap between passes, no flash after the first answer, the first pass's end for watch first), the sound once per flash per pass, the silent right-click with `loop` on and the refusal with it off, the settings' load checks and defaults.
- Mutants: the loop not repeating, the gap ignored, the loop not stopping at the first answer, the silent right-click refusing.
- The test world: a row in module V with a looping memory step (a flash seen in the second pass; an answer stops it; a right-click silent), its control; the command's row in module N (`/tinvein` from a stand-in's position: the lowest block directly above its head, face-connected, all vein blocks, a stint marking it).
- The pack's two sequence files set to the loop.
- The author's page brought up to date (the loop, the silent right-click, the command; its stale line about deepslate veins running the beat).

**As built (B-171):** the plain tests and mutants above, with the stop at the first answer and the replay's answer as pure rules (`Recall.drawn`, `Recall.replay`) so a plain test reaches them, and mutants for a showing looping by default, a pause under 2, a one-pass replay going silent, and every begun showing keeping a pause (`Recall.loopGapAtBegin`). The test-world rows are N7's alone, in module N, with no module V row: a server cannot see a flash drawn (the passes and the stop are the client's, checked by the plain tests and the author's page); N7 checks what the server keeps (the state's `loop_gap`) and the silent right-click, through a test-switch record of a step's refusals, with a control jar that fails both. N7 runs `/tinvein` as the stand-in (its source's entity), so the player branch.

## 7. Choices for the author

| | Choice | Recommended |
|---|---|---|
| L1 | The pause between passes | two seconds (40 ticks); data |
| V1 | Where he stands: any shell block, or only those in his sight when the showing starts | any (the loop lets him walk round); (b) is code |
| V2 | What marking reveals: exposed faces; plus buried through rock; plus the size; a pulse | exposed faces and the size, seen by watchers too |
