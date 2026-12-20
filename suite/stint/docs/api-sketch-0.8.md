# Stint 0.8.0: the veins' new order (the signatures sketch)

B-182, 2026-12-15, second version: brought in line with an analyst's check of the first (ten findings; the last section says where each is answered). What is new in Stint for the contract's "The veins' new order" (`knowledge/apis/suite-stint.md`, with the author's answers 109 to 119). The design and its reasons are there; this page holds only names, formats and the rules a build needs. It stands on Stint 0.7.3 and Heddle 0.17 (`FaceOutline.Edges`, `PickShape.Faces`). Everything is additive in the `api` package.

## 1. The outer shell (`step/Shell`, pure, internal)

```java
final class Shell {
    static Shell of(List<BlockPos> members);          // floods the non-member blocks of the members' box grown by one, face to face, from outside
    boolean outside(BlockPos p);                      // not a member and joined to the outside (any block beyond the grown box is outside)
    List<VeinFaces.FaceRef> faces();                  // member order, then face order: each member face whose neighbour is outside()
    FacePath.Surface surface();                       // opaque: a member or a pocket block; carries: a member
}
```

- `VeinFaces.exposed(List members, full)` keeps only faces on the outer shell, and `VeinFaces.check` refuses a pocket's face as `BURIED`. So the memory step's pool (both tiers, 110 A), the spikes' room and placement, the reveal and the beat all leave pockets out with one change. Fewer than 6 members cannot close a pocket: no flood then.
- Rock never matters to the shell: a pocket is closed by members alone.

## 2. The spikes' ideal places: `"layout"` on `stint:set_props`

`"layout": "spread"` (default, 0.3.0's method over the open faces) or `"sphere"`: B-172's lattice over the whole shell, buried faces included.

```java
static List<Anchor.Face> Ideals.sphere(List<BlockPos> members, List<VeinFaces.FaceRef> shell, int grid, int count);
```

Direction *k* of *N*: `y = 1 - (2k+1)/N`, `r = sqrt(1-y²)`, `θ = k·π(3-√5)` (`StrictMath`); target `C + d⊙h`, *C* the members' mean centre, *h* half of (box size) per axis; the nearest free cell of the shell, ties to the earlier. Placement itself is unchanged: an open face, `lenient` as the pack sets it.

## 3. The wrapped web, and the trace's path from it

```java
static Optional<List<List<Anchor.Face>>> Web.wrapped(Shell shell, List<BlockPos> members, List<Anchor.Face> props, int wrap, double maxGap);
```

- `wrap` points (0 to 9) by the same lattice round the **box centre**, onto shell face centres, each face once; one on a prop's own face is dropped.
- The shortest closed tour by straight-line distance, the first point fixed, every order tried, a new best only when shorter by more than 1e-9. Each prop, in the order set, spliced where it adds least.
- Each joint is `FacePath.between` over `shell.surface()` within `maxGap`. The loop is cut into **legs** at the props, in loop order from the first prop (one leg when there are no props, or one).
- A joint with no path, or over 192 points in all: the web through the props alone (`wrap` 0), logged; that failing too: empty.

**The path source `stint:web`** (a `TracePathSource`): `{ "type": "stint:web", "along": "<a stint:set_props step before it>", "wrap": 9, "max_gap": 32 }`. Each leg is a path; a leg of more than 64 points is cut into several that share their end points. Trace's bounds stand (16 paths, 256 points, 63 blocks).

**Two legs on the same faces** (a thin vein's web goes out and back over one line). `Tracing.judge` gave each sample to the nearest path alone, so the other leg's share of that line could never be covered, and a perfect tracer fell short of 0.95 on an eighth to a third of veins. Now every station a sample touches, covered before or not, also covers each station whose middle lies within half a station of its own (with whole legs, below, the other leg may be finished already), and a stroke keeps to its own path where two are equally near. It holds for every path source.

**`"legs"` on `stint:trace`:** `"kept"` (default, 0.7.0's: every stretch traced stays) or `"whole"`: a path must be traced end to end in one stroke. When the next stroke begins, a path covered less than `complete` of its length loses what it had. That is the author's 113 A.

**No path passes** (`api/TracePathSource`):

```java
/** Whether a trace whose source gives no usable paths passes, unscored, instead of refusing to begin (since 0.8.0). */
default boolean passesWithoutPaths(Object settings) { return false; }
```

`stint:web` answers true: `ready` lets the step begin and `begin` passes it unscored (section 5), so a vein is never stuck.

`look` gains `"area"` (default true): false leaves out 0.7.3's outline round the faces to trace, which a vein's own wireframe replaces. The holder's 64 face boxes become one `PickShape.Faces` volume (at most 512), only of member faces where a path point lies on one.

## 4. `stint:hammer`

Settings (all optional but `props`):

| Key | Meaning |
|---|---|
| `props` | the `stint:set_props` step whose props are struck |
| `tool` | `{ "mines": "<block>" }`: the main hand must be a correct tool for that block's drops; absent: any hand. An unknown block is refused at load |
| `blows` | blows a prop, 1 to 8 (1) |
| `depth`, `drive_ticks` | as `stint:drive` (0.35, 8): each blow sinks the prop its share of `depth` |
| `blow_sound`, `pop_sound` | sounds, played by the server to everyone near |
| `effect`, `effect_at` | as `stint:drive` |

- An act `Blow(String prop)`, server-only, from `HammerPicks` (scene `stint:hammer`, an attack click on a prop). Any order. A prop already home, or struck while the pop runs, is refused quietly.
- The last blow starts a choreography of `drive_ticks` and stops the clock; when it ends, the split effect and `pop_sound` play and the step passes 1. With no props to strike the step goes straight to that end, so it can never stick.
- If every prop is home and the pop never played (the data changed under it, or its end fell while the sequence did not load), the next touch plays it.
- The client puts a click volume on each prop not yet home, for the holder, while the hammer step is open **or** while the open step is one it ends (section 6). The volume is 0.2 of a block wide, close round the spike: Heddle's picker takes the nearest volume whichever button it is for, so a stroke pressed on a spike begins nothing. (A question for Heddle: the nearest volume that takes the button pressed.)

## 5. A step that passes with no score (`api/StepContext`)

```java
/** Passes this step without a score: a yield's weighted mean leaves it out (since 0.8.0). */
void passUnscored();
/** Stops the sequence's clock for good, if one is running: what followed in time is safe from it (since 0.8.0). */
void stopClock();
```

`Engine.weighted` skips a step that is `PASSED` with an empty score, its weight included. A failed or skipped step still counts 0. No step was `PASSED` without a score before 0.8.0.

## 6. A later step's act ends this one: `"ended_by"`

A key on a **step** (beside `on_fail`): the ID of the next required step. An act on that step while this one is still open:

1. asks everything that would keep the later step from beginning (its `needs`, its type's `ready`, its inputs), then its type's `mayAct` (a context that changes nothing); a refusal is shown and **nothing ends**, so a bare hand on a spike never cuts a trace short;
2. the first time, only says so ("Strike again to stop here and go on."): a player digs round the spikes with the same tool and button, and an ended trace cannot be taken back. A second act within 60 ticks means it;
3. tells the open step to end now with what it has (`endNow`), settles it, which opens and begins the later step;
4. takes the act on the later step, if that is now open and begun.

```java
// api/StepType
/** Asked before an act on this step, not yet open, ends the step before it: a reason refuses, and nothing changes. */
default Optional<Component> mayAct(StepContext<S, T> ctx, A act) { return Optional.empty(); }
/** The step ends now, not by its own rules (a later step's act, or the sequence's clock): resolve with what there is. By default it fails with 0. */
default void endNow(StepContext<S, T> ctx) { ctx.fail(0); }
```

`stint:trace` passes with coverage times accuracy so far. A step ended this way that does not pass counts as missed, whatever its `on_fail` says, so neither a first blow nor a clock ever ends a stint. A live session may carry no `ended_by` (refused at load). The step's shown data gains Stint's own key `stint_ended_by` (beside the props key), from which the hammer's client half knows to put its volumes.

## 7. The sequence's clock: `"clock"`

A key on a **sequence**: `{ "from": "<step>", "through": "<step>", "length": <quantity of ticks>, "zero": ["<step>", ...] }`. `from` and `through` are required steps, `from` not after `through`; `zero` names steps of the sequence, none after `through`.

- Refused at load: a `through` step with a `length` of its own (its deadline would pop the vein unhammered), and a clock that covers a live session.
- It starts when `from` opens, on the world's clock, as a step's `length` does, and is kept in the record (`clock`, `clock_out`; additive, format 1 unchanged); a server that starts puts it back in the queue. It ends when `through` resolves, at `stopClock()` (which counts a clock already passed as run out), or at `/stint complete`. A new stint on the target, after a reset too, starts with neither.
- **Running out:** `clock_out` is set; every open step before `through` gets `endNow`, until `through` is the open step, which stays open. From then on each step in `zero` counts as 0 in every weighted mean, with its weight, scored or not. It never fails a stint, so it is allowed on ore.
- It is found where a step's deadline is: `resolveDue`, at a tick, a touch or a chunk load. That change is two lines, before the loop over the steps; Stint 0.9.0's early return for a zone not fully loaded belongs above them.
- Clients get it as the `deadline` of each pending step it covers (the earlier of the two), so no payload changes for it. A new HUD piece, `stint:clock`, shows the holder the time left of any open step with a deadline.

## 8. The wireframe: `"reveal"` on a target file

`{ "colour": <ARGB>, "style": "tint" | "outline", "edges": "near" | "facing" | "all", "flat_joins": false, "width": "thin" | "medium" | "thick" }`. `style` defaults to `tint` (0.5.0's). The last three are the outline's alone (refused with a tint) and default to `near`, `false`, `thin`. The outline is drawn opaque in `colour`, seen through blocks, over the open faces of the outer shell, its set replaced as faces open.

The summary carries the whole look in place of the colour: `Summary.FORMAT` 3, `Payloads.VERSION` "3" (so 0.9.0's change takes "4").

## 9. The pack's data

- Both tin targets: `reveal.style` `outline`. Tier 1's sequence is unchanged.
- Tier 2 is a **new file**, `vein/tier2_traced.json`, which the deepslate target names. A record plays only while its steps match its sequence's, so reordering `tier2.json` would lock every vein already in play on it for good; that file stays as it is for them.
- Its steps: `mark`; `memory` from faces; `spikes` with `layout: "sphere"`; `trace` (`stint:web`, `ended_by: "hammer"`, tolerance 0.2, complete 0.9, legs whole, `look.area` false); `hammer` (mines `faetouched:deepslate_tin_ore`, `blow_sound` `minecraft:block.heavy_core.place`, `pop_sound` `minecraft:item.mace.smash_ground`, the split effect). Cut is the mean of `spikes` and `trace`; the memory quale from `memory`. No clock.

## 10. How it is proven

- **Plain tests:** the shell (a closed pocket, one open only across an edge, a rod, under six members); the lattice for 3, 4 and 8; the web within 3 blocks of every block's middle on a bar, a slab, a snake, an L, a 5×15×4 column and a 1×1×48 rod at 9 points, with every spike on one face, with a control (wrap 0 fails the bar); the tour against brute force; legs cut at props and at 64 points; unscored steps in the mean; the clock's rules; every new key's refusals; the summary round trip. Mutants for each.
- **Bare rows (rule 8), each key with its fault:** `vein-order`, the new order start to finish (layout, path, legs, `ended_by`, tool, blows); `vein-web-gone`, a vein with no web passing with the score from the spikes; `vein-clock`, the clock running out in the trace across a restart, then hammered for nothing; `vein-clock-kept`, a last blow in time, after a reset of a stint whose clock had run out.
- **The pack's rows:** N6 plays the pack's own tier 2 in the new order; N8 reads the new looks.

## 11. The analyst's check (2026-12-15)

| # | Finding on the first version | Answered |
|---|---|---|
| 1 | Reordering `tier2.json` locks every vein in play on it | a new file (section 9) |
| 2 | One stray click on a spike ends the trace for good | the first only warns; a smaller volume (sections 4 and 6) |
| 3 | Legs over the same faces could never all be covered | section 3 |
| 4 | A later step that would not begin still ended the trace | asked first (section 6) |
| 5 | A stroke cannot begin on a spike | the smaller volume and `complete` 0.9; the rest is Heddle's (section 4) |
| 6 | The clock's bookkeeping unwritten | section 7 |
| 7 | 0.9.0 takes the same network version, and may not be ended or clocked | sections 6, 7 and 8 |
| 8 | Off ore, a clock could end a stint through `on_fail` | section 6 |
| 9 | A hammer step left with every prop home and no pop | section 4 |
| 10 | A clock found late, a `through` with its own length | section 7 |

Left as they are: `/stint inspect` does not show the clock (a step's deadline does, to clients); a vein 64 blocks long passes the trace's 63-block reach and is passed unscored; Heddle draws a face outline after a block outline, so the thin wireframe lies over a flash's line where they meet (a question for Heddle); a traced stretch is marked by colour alone, since Heddle's marks take the ribbon's width.
