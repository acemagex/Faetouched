# Stint 0.6.0: the veins' play after the author's second sitting (B-172)

This is what backlog item B-172 builds, from the author's second sitting (2026-12-13, his local date; Stint 0.4.0; both tiers through `/tinvein`). His words are quoted in full on the backlog line. This page gives the eight points: what each changes, where, and the defaults picked where the choice is his (put to him as questions).

Everything is in Stint. Heddle 0.12.0 is unchanged, and Stint keeps `[0.12,)`.

Revised after the analyst's check (2026-12-13, before any build). The main changes:
- the layout is fitted to the vein's extents;
- the answer sound plays on the server;
- the point flash is lifted off its face;
- the shown-data byte count is corrected.

## The eight points

| # | His ask | What 0.6.0 does | Where | New data |
|---|---|---|---|---|
| 1 | A shorter, audible flash sound; a rising pitch on each right answer | The flash sound gains a pitch. A new answer sound plays **on the server** at the answered point on each right answer, a step higher each time, so every watcher hears it and the last answer sounds too. | `RecallStep.act`, `RecallClient` | `sound_pitch`, `answer_sound` |
| 2 | A flash fades in on an exponent curve; a sequence's flashes run red to violet, evenly by its length | The flash's alpha rises as `(t / fade)^exponent` over the first share of its ticks. With `spectrum`, flash *i* of *n* is HSV(270° × *i* / (*n* − 1), 1, 1) with the colour's alpha (red 0° to violet 270°; one flash is red). The outline may follow it. | `Recall` (pure), `RecallClient` | `fade_in`, `spectrum`, `outline.colour: "flash"` |
| 3 | A right answer highlights its block (tier 1) or spot (tier 2) | Tier 1 (a block pool): the block is outlined in the highlight's colour for its ticks, through its own outline handle. Tier 2 (a point pool): a 0.6-block decal at the spot fades over its ticks. On every client holding the record, fired only by a rise in the answer count after the client's first sight of the step. **The last right answer:** the answer that completes the sequence passes the step at once. On tier 2 the client keeps the step's drawing (with no picks) for the highlight's ticks, then takes it away. On tier 1 the stint completes on that answer, its record is forgotten and the vein harvested at once, so that block has no highlight; its note still plays (point 1). | `Recall` (pure: which answers fire), `RecallClient` | `highlight` |
| 4 | Nine spike spots a face, not four | `grid` 3 in the pack's tier-2 file (it allows 1 to 4). | pack data only | none |
| 5 | Ideal spots laid evenly on a sphere and brought onto the vein; the web wrapped the same way | "The sphere", below. **Held**: built after the plan session's answer on half-dug veins. | `Ideals`, `Web`, `SetProps`, `RecallStep` | `layout`, `wrap` |
| 6 | Dots along the web at every point a flash may use | A ribbon mark (a short stretch in its own colour) at each notch of the memory step's web. Marks are not drawings, so the scene's 64 are untouched. Each starts at `max(0, notch − length/2)`: Heddle refuses a mark below 0. | `Recall` (pure: the marks), `RecallClient` | `dots` |
| 7 | A flash near an edge or corner is cut off at its face's bounds | Heddle clips a decal to its face only when it is anchored on a face (`SceneDraw.drawDecal`). The point flash (0.35) and the tier-2 highlight (0.6) are anchored instead as a free point (`Anchor.Point`) with the face's normal, built by `Recall.flashAnchor`: 0.001 out along the normal (and 0.001 inside the face at an edge, or a web corner's light would be read in the block beside the one in front), so Heddle's light sample (`BlockPos.containing`) lands in the block in front on all six faces (on the face itself it read the ore block, dark, on north, west and down). Heddle's frame for an axis normal is the face's own, so the texture turns as before. The glow (0.9, centred) is never clipped and stays on the face. Behaviour, no setting. | `Recall`, `RecallClient` | none |
| 8 | "I don't think far side flashing functions yet" | Found below; no build. | none | none |

### 8. The far-side glow

The glow (0.3.0, the author's R4) is built and drawn. On tier 2, the flashed point's block glows on each of its open faces at a quarter of the flash's alpha (`RecallClient.frame`, `Recall.faint`, the DECAL layer).

On a vein dug free all round, a block on the far side has most of its open faces turned away from him, and the faces toward him are covered by the vein's other blocks. Decals are depth-tested, so those cannot be seen. Its top face or its end faces may still face him, and there the glow shows, but faintly, under 0.5.0's teal tint. That is easy to miss.

0.5.0's see-through outline is what answers him. The lit flash's block is outlined through everything, tier 2 included: `RecallClient.outline` takes the lit point's block, `Recall.outlined` has no judge condition, and the tier-2 file sets the outline. So nothing is built for 8.

A question for him once he has seen 0.5.0: keep the faint glow beside the outline, or drop it.

## The sphere (point 5; held)

The layout method went to the plan session before building (2026-12-13); building it waits on its answer about half-dug veins (open faces only, a share open before the spikes step begins).

**Ideal spots** (`stint:set_props`, `"layout": "sphere"`). The default `"spread"` is 0.3.0's farthest-apart method, unchanged.

1. Take the members' centre *C*, and the vein's half-extents per axis *h* = (box size + 1) / 2.
2. Lay *N* directions on a sphere, *N* being the count wanted. They come from the Fibonacci lattice: `y = 1 − (2k + 1)/N`, `r = √(1 − y²)`, `θ = k × π(3 − √5)`, `d = (r cos θ, y, r sin θ)`, *k* = 0 … *N*−1, with `StrictMath`. The directions are fixed in the world's axes and deterministic. Clients never recompute them: the ideals and the web are sent.
3. Stretch each direction to the vein: the target is `C + d ⊙ h`.
4. Bring it onto the vein: take the nearest free open-face cell to the target (ties to the earlier cell in member, face and cell order). A cell is taken once.
   - Why stretched: rays from the centre bunched every spot near the middle of a long vein. On a 1×1×12 bar the far ends were 5 blocks from the web; the stretch brings that to 0.7 in simulation.

Cut's formula is unchanged. Each spike's accuracy is 1 on its ideal spot, falling to 0 at `accuracy_radius` (1 block), and the step's score is their mean over the count wanted. A spike takes the nearest ideal not yet taken (`Ideals.match`). Only where the ideal spots lie moves.

**The web** (`stint:recall`, `"wrap": W`, 0 to 9). The default is 9 for a step that flashes notches along props (the plan session's answer, 2026-12-13, from the coverage numbers in `reference/research/2026-12-13-vein-wrap-coverage.md`); 0 keeps 0.3.0's web through the props alone; any other step ignores it, and naming it on one is refused.

1. *W* wrap points, by the same lattice, stretched round the vein's **bounding-box centre** (`B + d ⊙ h`, `B = (min + max + 1) / 2` per axis; the ideal spots above keep the members' mean centre, so Cut's scoring spots do not move), onto open faces at grid 1 (face centres). Round the mean centre a vein's base pulled every direction down, and a 5×15×4 column grown on real terrain stayed 3.2 blocks from the web at any W from 8 to 12; round the box centre at W = 9 none of 51,422 veins (real, stone and terrain-grown) is past 2.29.
2. The loop through all *W* wrap points is the shortest closed tour by **straight-line distance** between the points' world positions.
   - The distances come from a precomputed W×W matrix.
   - Every order with the first point fixed is tried: 7! = 5,040 for W = 8, 8! = 40,320 for W = 9, well under a millisecond.
   - A tour replaces the best only when shorter by more than 1e-9, so ties keep the first in order.
3. Each prop is spliced in where it adds the least straight-line length, props in the order set, ties to the earlier position. A wrap point on a prop's own face is dropped first.
4. Only the chosen loop's legs call `FacePath.between`, with `BeatStep.WEB_GAP`: at most W + 8 calls (a step has at most 8 props). The loop's points stay capped at `Web.MAX_POINTS` (192); simulated loops ran 51 to 121 points in the stretched simulation.
5. Notches: `props × notches_per_gap` (9 to 12 in the pack), spread evenly along the whole loop at `L × (m + ½) / n`. With `wrap` 0 they stay per gap, as in 0.3.0.
6. When a leg has no path, or the loop passes 192 points, the web falls back to 0.3.0's web through the props alone. The step's test-log line says `web=props` and a log line says why; the author's page names it. When that fails too, the props flash, as now.

The web is fixed at the spikes step's begin, from the faces open then. The plan session's question 105 decides what happens on a half-dug vein.

## Defaults picked, and the questions

| Setting | The pack's default | Alternatives for him |
|---|---|---|
| Flash sound (`sound`) | `minecraft:block.note_block.pling`, pitch 1 | `block.note_block.harp` (softer), `block.note_block.xylophone` (brighter, shortest), `block.note_block.bit` (a game blip) |
| Answer sound (`answer_sound`) | `minecraft:block.note_block.bell`, from pitch 0.71 (six semitones down), two semitones up for each right answer (the seventh ends at 1.41) | `entity.experience_orb.pickup` (the familiar reward), `block.note_block.chime`, one semitone a step |
| Fade (`fade_in`) | the first 60% of a flash, exponent 3 | exponent 2 (gentler), over the whole flash |
| Spectrum | on, both tiers | the 0.4.0 single colour |
| The outline's colour | follows the flash (`"colour": "flash"`), so a far-side flash keeps its place in the order | the 0.5.0 gold |
| Highlight (`highlight`) | the hit colour (gold), 16 ticks; tier 1 outlined through blocks, tier 2 a 0.6-block decal fading | white; longer |
| Dots (`dots`) | every notch, 0.12 blocks long, faint white `0x99FFFFFF` | none (if they give too much away) |

Loudness: vanilla clamps a sound's volume to 1, and a volume above 1 only widens the range at which it is heard. So "loud enough" comes from the sound chosen; no volume setting is offered.

The sound IDs are vanilla sound events, all in the game's `sounds.json` (assets index 17, object `09eab141…`):
- `bell` is in `reference/dumps/extra-ids.txt` already;
- `pling` is added on main by the plan session, since the ID guard reads main's dumps.

## The data, exactly

New keys in the `stint:recall` settings:
- `sound_pitch`: a number, 0.5 to 2, default 1.
- `answer_sound`: the object `{ "id": <sound event, at most 64 characters>, "pitch": 0.5–2 = 1, "step": 0–12 semitones = 2 }`.
  - It is refused with an unknown key, with no `id`, or with an ID that is too long.
  - The *k*-th right answer (from 0) plays at `pitch × 2^(k × step / 12)`, clamped to 2.
  - It is played by the server (`RecallStep.act`, `ctx.level().playSound(null, …)` at the answered point, `SoundSource.BLOCKS`, volume 1), and is not in the shown data.
- `fade_in`: the object `{ "share": 0.05–1 = 0.6, "exponent": 1–8 = 3 }`. When absent, a flash lights at once, as in 0.5.0.
- `spectrum`: a boolean, default false.
- `highlight`: the object `{ "colour": argb = hit_colour, "ticks": 4–60 = 16 }`. Absent: none.
- `dots`: the object `{ "colour": argb, "length": 0.04–0.5 = 0.12 }`. Absent: none. Drawn only where a web is.
- `wrap`: an integer, 0 to 9 (held). Its default is 9 on a step that flashes notches along props, and 0 keeps 0.3.0's web; naming it on any other step is refused (new: `notches_per_gap` has no such refusal).
- `outline.colour`: an argb as now, or the string `"flash"`.

In `stint:set_props`: `layout`, either `"spread"` (the default) or `"sphere"` (held).

Every key needs its entry in `schemas/sequence.schema.json`, since recall's settings are `additionalProperties: false`. `outline.colour` becomes integer-or-`"flash"`. `docs/data-formats.md` and the README's release note get the new keys.

**The shown data.**
- What reaches clients: `sound_pitch`, `fade_in`, `spectrum`, `highlight`, `dots` and the outline's `"flash"`, written as floats under short keys.
- What does not: `answer_sound` (played on the server) and `layout`/`wrap` (the ideals and the web are sent already).
- Recall's shown data at its true bounds was 3,747 bytes of 4,096 in 0.5.0 (`Vein03Test`). With every new shown key at its largest it is **3,861 bytes** (measured by `Vein03Test` in the build), and the tier-2 summary 7,554 of 8,192.
- Past 4,096, `Engine.shown` drops the step's whole shown data and the step draws nothing, so the bounds case in `Vein03Test` gets every new key at its largest, and the figure goes in `docs/testing.md`.
- The summary's figure (7,440 of 8,192) is measured again in the same test.

## Versions

Stint 0.6.0 is a minor release: every new setting it builds is absent by default, and its one behaviour change is point 7, the whole flash. The held wrap, when built, is a second: with its default of 9, every step that flashes notches along props and names no `wrap` gets the wrapped web and its evenly spread notches; that release names it.

No sent format changes: `Summary.FORMAT` stays 2 and `Payloads.VERSION` stays "2", since shown data is NBT read by key. Heddle is unchanged, and B-178 (Heddle 0.13.0) needs nothing from here.

## Rule 8

The looks are not marked: the sounds' look on the clients, colours, the fade, the spectrum, the highlight, the dots and the whole flash.

`layout` and `wrap` (held) are server rules worked out once at begin. They move Cut's ideal spots and which answers count right. Rule 8 reads "each data key the world acts on" (Lode marks its rod's one-time `range`), so they read as world-acted. But:
- the tooling (`tools/suite-world.js`) marks only a kind schema's top-level properties, and recall's settings sit under `steps[].settings`;
- rule 8's faults need console command rows.

When the wrap is built, N10's rows, with a control jar that reads `layout` as `spread` and `wrap` as 0, are the substance of the fault rule 8 asks for. The call on marking is put to the plan session and the reviewers (its answer, 2026-12-13: N10's rows and control stand as the fault's substance, with a plain note in the report and in `docs/testing.md` that the check cannot yet mark a step's settings; `suite-world.js` is not touched here). The answer note is a server act but still a sound: a look. N9 proves the server reaches the play with the resolved sound at each rising pitch (its log is written beside the play call, once the sound event resolved); its control jar (every answer at the base pitch) fails N9's notes row, which proves the rise. The play call itself is read in the code, not tested.

## Tests

**Unit tests** (`step/Vein06Test`), with every rule in a pure `step/` helper so the mutants can reach it:
- `Recall.spectrum` on the white base colour (red, then violet at the end; one flash red; alpha kept);
- `Recall.fade` at 0, the midpoint (0.125 for exponent 3 at half the share) and the share;
- `Recall.answerPitch` for k = 0 … 6, clamped;
- `Recall.flashAnchor` for all six faces: `BlockPos.containing(p)` is the block in front, and the normal is the face's;
- `Recall.dotMarks`: one per notch, none below 0;
- `Recall.newRights(seen, rights)`: fresh sight fires nothing, a rise fires the new rights only, a wrong answer fires nothing;
- each new key refused where wrong, and loading at its bounds (`answer_sound` over 64 characters refused);
- (held, with the wrap):
  - the lattice for N = 3, 4 and 8 pinned, with smallest pair angles of 113.3°, 97.6° and 66.3° (asserted at 95° or more for N = 4);
  - the sphere ideals distinct and on open faces;
  - an L vein where a cell behind the centre would be nearer (a control for the stretch);
  - the tour against a brute-force check;
  - the props all spliced in;
  - the notches even;
  - coverage at W = 9: a bar, a slab, a snake, an L, the 5×15×4 column and the 1×1×48 rod, every member within 2.5 blocks of the web (at most 2.5, a bound kept from the mean-centre figures, where the real 4×11×3 vein sat at exactly 2.5000 at W = 8; round the box centre at W = 9 the real veins reach 2.06), with the mean centre failing the column and `wrap` 0 failing the bar (controls);
  - the same members giving the same loop twice.

**`Vein03Test`:** the bounds case with every new shown key at its largest, and both byte figures.

**Test world:**
- **N9** (point 1): every flash of a built tier-1 vein answered rightly; the server's notes for that record (`RecallStep.notesForTest(key)`, logged with the play itself once the sound event resolved, never for an unknown ID) are one a right answer, rising by the step from the base. It proves the server reaches the play with the resolved sound at each pitch; what is heard is the author's page. Its control jar plays every answer at the base pitch and fails the notes row.
- (Held) **N10**: tier 2 with `layout` sphere, `grid` 3 and `wrap` 9 (the default). Its rows: the ideals are the sphere's; the web passes within a block of each wrap point. Its control reads `layout` as spread and `wrap` as 0.

**Mutants** (`tools/stint-mutants.js`):
- the spectrum's 270° turned into 360°;
- the spectrum's saturation 0 (white stays white);
- the fade without its exponent;
- the pitch step not compounded;
- the flash anchor on the face itself;
- the dot start not clamped;
- the dots dropped;
- a wrong answer firing;
- a fresh sight firing.

The server's note is not reachable by a plain test (no plain test runs `RecallStep.act`). N9 proves the server reaches the play with the resolved sound at each pitch, and its control jar proves the rise; the play call itself is read in the code, not tested.

The wrap's mutants come with the wrap: the golden angle, the stretch dropped, a cell taken twice, the tour's first order kept, a prop not spliced, notches per gap under `wrap`.

**The author's page** (`docs/author-checks.md`, "Stint 0.6.0"; the wrap's rows come with the wrap, among them three real veins of World 75, seed -8791913780387875670, each with its `/tp`: deepslate tin 4×11×3 at `/tp -660 -23 338`, deepslate tin 4×5×6 at `/tp -777 -43 841`, tin 5×4×4 at `/tp -871 15 380` (each lands just over the vein's top, inside rock: in creative), each dug free and played on tier 2 with the web passing within about 2.5 blocks of its far ends), each point as a row to look at and hear:
- a point flash near an edge on north, west and down faces, in a cave and in daylight;
- seven rising notes, the last one included;
- a watcher, and a player joining mid-step, hearing nothing replayed;
- the fade at 60 and 144 fps;
- the outline's colour changing with each flash;
- the dots on the notches;
- a right answer's highlight: tier 1 the block outlined in gold, tier 2 the spot drawn larger and fading; on tier 2 the last right spot too; on tier 1 the last block is harvested at once, so it has none.

The test list gets the items for B-172.

## The client's frame

`RecallClient.frame` is split in three:
- **When the lit flash changes:** the outline, the sound, and the lit block's anchors and open faces, cached.
- **Each frame while a fade runs:** the alpha is worked out again, and the 1 to 7 decals are stamped again only when the alpha byte changes. `putDrawing` is a local stamp; a scene is never put per frame.
- **Each frame while a highlight lives:** it is stamped again, or removed when its ticks run out. A scene rebuild (the holder moving) drops stamps, so this branch draws it again.

The whole of `frame` and `tick` runs inside a guard per record that logs once and drops that record's drawing. Neither is guarded today, and a throw there (a full scene, a refused mark) would crash the client.

## Placeholders

The colours and sounds are placeholders in data, the author's to change. There is no new sound or texture file.
