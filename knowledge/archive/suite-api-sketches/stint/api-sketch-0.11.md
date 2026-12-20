# Stint 0.11.0: the web chiselled, three strikes a spike, a lit finish (the signatures sketch)

B-206, 2026-12-16, second version: brought in line with an analyst's check of the first (18 findings; section 7 says where each is answered). From the author's seventh sitting, on Stint 0.8.0 (word for word in `reference/research/2026-12-12-author-answers.md`, "His seventh sitting", and on `knowledge/mods/stint.md`). It stands on Stint 0.10.0 (B-199's live sessions and B-197's pattern editor, merged first) and Heddle 0.18.1. Everything in the api package is additive. The one removal is data: `stint:trace`'s `legs` (section 2).

The vein, tier 2: mark, memory on its blocks, spikes, **chisel the web**, **hammer each spike in over three strikes**, then **a light runs round the web and the vein pops block by block in the light's order**. Tier 1 is unchanged.

## 1. `stint:chisel`, a general step along a path

Clicks on a line each cut a stretch of it, until all of it is cut. Not the vein's alone: its path comes from any `TracePathSource`, as `stint:trace`'s does.

| Setting | Default | Meaning |
|---|---|---|
| `path` | required | `{ "type": <a path source>, ... }`, as `stint:trace`'s |
| `reach` | 1.0 (0.1 to 8) | the length of line a click cuts, centred on it: every station within `reach / 2`, straight distance, of the line's point nearest the click |
| `tolerance` | 0.25 (0.01 to 1) | how far from the line a click may land and still count |
| `complete` | 1.0 (0.1 to 1) | the share of the line that finishes the step |
| `tool` | none | `{ "mines": <a block> }`: the held item must be the right tool for that block, as `stint:hammer`'s |
| `sound`, `effect` | none | played at the cut place, on a click that cut something |
| `look` | guide pale, `cut_colour` 0xD8140F0C (0x66000000 and twice as wide since 0.12.1, B-218), width 0.06 | the line not yet cut, the cut stretches, the ribbon's width |

- **The button is use**, one `PickMode.CLICK` a cut, over one `PickShape.Faces` volume of the faces the line lies on (`TraceClient`'s, shared). No holding. A face under rock is in the volume and cannot be picked until it is dug open, so a buried stretch waits.
- **By straight distance, not along the line**, so where two legs share a line or pass close, one click cuts both: what looks cut is cut. Opposite faces of a one-block vein are 1 apart, out of a reach of 1.
- **Its own stations**, every `reach / 16` along the line, saved with the cut bits, so a changed `reach` after a reload never shifts what is cut.
- **No slivers.** After a cut, an uncut run shorter than a quarter of `reach`, with cut line (or the path's end) on both sides, is cut too. Otherwise the last of the line would be specks nobody can find.
- **How many clicks** (the analyst, 3,000 grown veins of 20 to 48 blocks): a median of 31 at a reach of 1, 19 at 1.5, 14 at 2. Every web could be finished.
- `complete` at 1.0 asks for the whole line, so a vein in rock is dug free along it, underneath too; hammering early is the way out.
- A click off the line, or on line already cut, does nothing and costs nothing.
- **Score: the share of the line cut.** `endNow` (an early hammer, the clock) passes with it, `deadline` fails with it, as the trace does.
- No path and a source that `passesWithoutPaths`: passed unscored, as the trace.
- State: the paths as the trace freezes them, the cut stations, the clicks that cut. The two steps share one internal `step/Line` (freeze, check the bounds, store, show); `TraceStep.State`'s stored form does not change, so a trace in play loads.
- Acts are the server's own (`ChiselPicks`, scene `stint:chisel`), never a client's.
- **It stays drawn after it passes** (a resolved step's shown data is still sent), so the cut web is there to hammer round and for the light.

## 2. `stint:trace` keeps everything drawn

`legs` goes, with its `whole`: every station covered stays covered, however short the stroke. One sample is enough to cover its station. Two files used it, the pack's `vein/tier2_traced.json` and Stint's own test sequence `test/vein.json`; the key is taken out of both. The pack's file keeps its steps, so a vein begun on 0.8.0 plays on, with its trace keeping what is drawn. A file that still says `legs` is refused at load, by name, like any unknown key.

Drawn marks: a ribbon holds 64. A path with more separate stretches than that has its nearest neighbours drawn as one, instead of the rest going undrawn.

## 3. `stint:hammer`: strikes

No new setting. The pack's file says `"blows": 3` and `"depth": 0.28125`: each strike sinks a third.

The depth is the model's: the spike's shaft is 9/16 long and is drawn at scale 0.5, so 9/32 leaves the underside of its head on the face. 0.8.0's 0.35 was more than the whole spike's 0.344. The two older tier-2 files get the same depth, for veins already begun.

With a `finish` (section 4) the pack's hammer names no `effect` and no `pop_sound`: it passes when the last spike is home, and the finish takes over.

## 4. `finish`, a sequence key: how the harvest goes

```json
"finish": { "along": "chisel", "light_ticks": 40, "pop_ticks": 40, "light_colour": 4294959234,
            "pop_sound": "minecraft:item.mace.smash_ground", "effect": "faetouched:vein_split" }
```

`along` (required) names a `stint:chisel` or `stint:trace` step of the sequence. `light_ticks` 0 to 200 and `pop_ticks` 1 to 200, both 40 by default; `light_colour` is a warm near-white gold (0xFFFFE082) by default. Needs `harvest`; refused at load beside `hand_off`, and on a zone or an entity. Without `finish` a stint completes as before. `pop_sound` plays once, as the first block goes; each block has its own break sound and particles from Heddle; `effect` plays at each spike as its block goes.

**When the last required step resolves** and a survival player is there with the whole target standing and loaded, a block target's sequence with a `finish` does not harvest at once:

1. **The light.** The `along` step's shown data says since when it runs, for how many ticks and in what colour (the key `stint_finish`), for as long as the finish lasts. Clients work out its front from that each frame, along the legs in order, end to end, so whoever starts watching during the light or the pop sees what the others see. It stays lit behind its front. No path: no light. (As first sketched it was a choreography sent once; built this way, a player arriving during the pop sees the lit web too, and no message is added.)
2. **The pop.** The *k*-th of *n* members goes `k * pop_ticks / n` ticks after the light ends.
3. **The end:** `COMPLETED`, with the whole target in the event, and the inputs returned.

**What the record keeps** (`Rec.finish`, saved as `finish`): the members left, in pop order; the members a break was refused for; how many there were; and when the pop began. **The target itself never changes.** While a finish runs, `Rec.liveMembers()` is left plus refused, in member order, and the index, the guard, the input claim, the summary, the still-there check and the harvest all ask it. So `size` stays what it was for every yield, and the order is fixed once.

**The order** (`step/PopOrder`, pure): each member's place is the first distance along the line, all legs end to end, at which the line is nearest to the member's block. Ties: the nearer, then member order. No path: by distance from the first prop, else member order.

**One block's pop, all in one tick:** `TargetSpec.harvest` on a target of that one member; the sequence's yields over its drops; drops and experience to the player; its props off the record; the member out of `left`. It is paid for when this break took it (the harvest refused nothing), and is then out of the record for good. One not taken is asked of the world (the kind's `stillThere` on that one place): gone another way, with a neighbour's break say, it leaves unpaid; still a member, it is refused. What the harvest returned is always given; the yields run on it only when the break took the block. So a block is either standing and in the record, or gone and paid for; nothing is held back to pay later.

**Two ways to complete.** `complete()` starts a finish, and returns at once when one is running, so clicks during the light do nothing to it. `completeNow()` is 0.10.0's body: `/stint complete` calls it directly, paying the operator at once, and so does a finish whose sequence lost the key. The finish's own end breaks each refused member once more by itself, as any other, and what still stands keeps a released record (`keepReleased`, shared with `completeNow`).

**Settling.** Whenever every step has resolved and the sequence has a `finish` (under way or waiting for a player), `takeUp`, `checkThere`, `complete` and the tick first ask about each live member: one that is no member any more leaves `left`, unpaid. When none is left, the stint ends at once: `COMPLETED` with a survival holder there, else `TARGET_GONE`, which drops the inputs at the vein. Never a record with no live member.

| What | What happens |
|---|---|
| The player leaves, logs out, dies, changes dimension, goes creative, or steps 8 blocks away | Heddle ends the session and the pop waits. A line tells them to touch the vein again. The next survival player to touch it gets what is left, the spikes included, as with any stint |
| It goes on after a wait | The pop's start moves with it: no catching up in one tick |
| A chunk unloads, in part or whole | Nothing goes while any live member's place is not loaded |
| The server stops | The record saves the finish; it waits for a touch |
| A block is broken, replaced or moved, before or during the finish | Settled, as above; the rest go on |
| A break is refused, or throws | The member moves to `refused` and the rest go on; at the end each of the refused is tried once more, and those that still stand keep a released record, as a harvest's leftover does |
| `/stint reset` | A released record of the live members, under an identity of their own (as today's leftover members get); the inputs drop |
| `/stint prune` | The finish goes with the record |
| A reload takes `finish` away | `completeNow` for what is left. The sequence or target file gone: it waits, as today |
| A listener of a break ends or resets the stint | The drops already given stay given; the record is touched again only if it is still the same finish. Reset inside the break, the new record of what stands leaves out the block that was breaking. The player sent away as the last block breaks: with nothing left the stint ends all the same, its inputs dropped at the vein |
| A finish throws | Caught for each record, and run last in Stint's tick, so it stops nothing else |

A crash (no clean stop) keeps vanilla's own risk: chunks, players and records are saved at different moments.

**For `data-formats.md`:** yields run once a block instead of once a stint. Outcomes that mark the items come out the same (all the pack's do); `heddle:pick`, `heddle:chance` and `heddle:random` roll for each block, an `outputs` list counts within one block's drops, and Knack's outcomes run once a block. And a `finish` is for targets whose blocks stand alone: where taking one block takes another with it (the two-block workpiece), leave it out.

**In the code:** `run/Finishes` (the light, the tick, settling), on B-199's `finisher(r, level)` for the player to pay. Neither `Payloads.VERSION` nor `Summary.FORMAT` changes: nothing sent has a new form.

**Clients:** `LightClient` draws the light as ribbons of its own over the line, whichever step's it is (`step/WebLight` works out the stretches, pure); `ChiselClient` draws the line and the cut stretches under it (since 0.12.1, B-218, `LightClient` draws the whole line while the light runs, what it has not reached as the chisel left it, and `ChiselClient` nothing). A stretch whose block has gone is drawn by neither; a line that lies beside the target altogether stays. The vein's outline keeps its handle and changes its faces, so it does not blink at each pop.

## 5. The pack

- New `sequence/vein/tier2_chiselled.json`, named by `target/vein/deepslate_tin.json`: mark, memory, spikes, chisel (`ended_by` hammer), hammer, `finish`. Cut is spikes 1 and chisel 1. A new file, because a record plays only while its steps match its sequence.
- `tier2_traced.json` and `tier2.json` stay for veins already begun.
- `/tinvein` becomes `/vein`, same arguments, with every page, row and tool that names it. The old name only says the new one for a release, as B-201's renames do.

## 6. Proof

Plain tests: a click's stretch, shared lines, slivers, the share; the trace over many short strokes; the pop order on grown veins; `finish` saved and read back; the readers' refusals. A mutant for each rule.

Bare rows, each with a fault that must stop it but `finish-emptied`, whose end two other checks would reach without the one it shows:

| Row | Shows |
|---|---|
| `vein-chisel` | clicks cut the web, three strikes a spike, with no `finish` |
| `finish-whole` | clicks during the light change nothing, the pops in order and in time, every block paid once, the inputs back |
| `finish-left` | the session ends halfway: nothing goes while nobody holds it; another stand-in takes it up, gets exactly the rest, and not in one tick |
| `finish-restart` | `/stint test restart` halfway, the identity's block already gone: the rest is paid once on the next touch |
| `finish-changed` | a member replaced before the finish began and one removed during it: no pay for them, the new block untouched, the rest paid |
| `finish-refused` | the first block in the order refused: the rest go, and it is left with a released record |
| `finish-emptied` | every block taken with nobody there: the spikes drop at the vein, no record stays |
| `finish-last` | the session ends as the last block breaks: it is paid, no record stays, and the inputs drop at the vein |
| `finish-reset` | a reset halfway, inside a block's break, then the vein marked again: it plays on the blocks that stand, the one that was breaking not among them |
| `finish-reload` | `finish` gone from the file halfway: the rest is harvested |
| `finish-unloaded` | the vein's chunk goes away and comes back: nothing goes meanwhile |

In the pack: N4 and N6 moved to the new file, and N7 checks the old command's name. N4 checks that `tier2_traced.json` and `tier2.json` still load, the first with the steps it had, which is what a vein begun on it plays by; the bare row `vein-order` plays that order to its end.

## 7. The analyst's findings, and where they are answered

| | Finding | Answer |
|---|---|---|
| A | keep the target whole, save the order | section 4, "What the record keeps" |
| 1 | a record nobody can finish, holding the spikes | "Settling": no live member ends it at once |
| 2 | one refused block stalls the rest | `refused`; the world is asked after each break |
| 3 | `complete` called again by any click | "Two ways to complete" |
| 4 | a reset halfway leaves a phantom block | the reset row of the table |
| 5 | a block changed just before the finish ends it all | "Settling" covers the wait before it too |
| 6 | no client would see the light | "Clients" |
| 7 | a throw stops all of Stint | the last row of the table |
| 8, 9 | the order shifts with no path; the event reports 1 or 2 blocks | A |
| 10 | hand-offs lost | refused at load |
| 11 | catching up after a wait | the table's second row |
| 12, 13 | a reload, and listeners inside a break | the table |
| 14 | blocks that fall together | said in `data-formats.md` |
| 15 | the sliver rule never fires | section 1, its own stations |
| 16 | the vein must be dug free | section 1; told to the author |
| 17, 18 | a second file with `legs`; old veins' depth | sections 2 and 3 |

Its simpler way out, kept as the fallback: harvest everything when the light ends, as 0.10.0 does, and let the clients draw the blocks going one by one. Nothing could be left half done, but the blocks would change shade as it starts and stop being solid at once.
