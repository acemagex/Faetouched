# Stint 0.5.0 and Heddle 0.12.0: the flash's outline and the vein's tint (sketch)

B-171's second release. Revised after an analyst's check (2026-12-13): the first draft sent both looks as new scene drawings, but Stint's scenes are built on each client and never sent, so the tint had no way to reach a client; the see-through pass also needs a later draw stage than Heddle uses. This version draws the tint with Heddle's existing block cues, and the outline with a new client service in Heddle, in a pass of its own.

The author's answers of 2026-12-13 ([Stint's contract](../../../knowledge/apis/suite-stint.md), "The author's answers on the memory step's loop and the reveal"):

- **79, V1 "A, but I think I want blocks to flash with an outline that you can see through everything, for clarity."** Any block with an open face may flash, the far side of the vein included (as built). New: each flash is also drawn as an outline of its block, seen through everything. The chime stays.
- **80, V2 "A".** While the stint is in play, every open face of every member is tinted, redrawn as he digs. No buried blocks through the rock, no line giving the size.

The plan session, for the author: build with a player's switch for the see-through lines (S1), and the colours are placeholders in data (S2).

## 1. What is there now, read in the code

- **A flash** is a set of `Drawing.Decal`s on the flashed block's open faces (`RecallClient.java:186-191`, judge `face`; size 0.9, `Layer.FILL`), stamped by each client into a scene that client builds for itself (`stint:recall`). Decals are depth tested and write depth (`SceneDraw.java:211`, `entityTranslucent`). A flash on the far side of the vein is hidden; only its chime says where it is.
- **Heddle never sends a scene** (`heddle/docs/scenes.md:8`). What reaches a watcher from Stint is the record's **summary** (`Sender.java`, `Summary.java`): its identity, target file ID, steps with their shown data, numbers, preview and members. Every client builds its scenes from that, so every watcher sees the flashes. The recall scene exists only while the memory step is pending (`RecallClient.java:76-77`).
- **The client never reads target files** (`ClientRecord` holds only the file's ID).
- **Heddle's block cues** (`HeddleClientApi.cues()`, `BlockCue`): a colour on the faces of a block a caller names (`CueFaces.Fixed(faces)`), depth tested, writing no depth, lifted 0.002, with no count cap; `move` changes the faces; a cue ends on respawn, dimension change or leaving. `heddle/docs/client.md` already foresees cues "on every exposed face of a vein".
- **Heddle draws** scenes and cues only at `AFTER_BLOCK_ENTITIES` (`SceneDraw.java:60`, `CueService.java:116`). Under Iris, what is written there on the shared path waits for Iris's flush at the translucent terrain, and what Heddle draws on its own buffer there is painted over by everything Iris holds back (mobs, block entities, the shared-path decals), and by water and glass (`heddle/docs/client.md`, the `own` column).
- **The open-face rule** is Stint's `VeinFaces.exposed` (`VeinFaces.java:46-50`), with "full" from `VeinFaces.full` (`:41-43`, a collision-full block, an unloaded chunk counted full). Set-props, the web, the memory pool, the drive and the ideals use it.
- **A member gone mid-stint** ends the stint: a hand break, a chunk loading or an entity joining queues a recheck (`Sessions.java:177-178`, `Engine.java:971-979, 991`), and `checkThere` asks the kind (`Engine.java:1006-1013`), which answers gone if any member no longer matches (Heddle's `target/Kinds.java:189-200`). The record ends as target gone and the client forgets it. Members never shrink mid-stint. A `/setblock` is not noticed until the chunk loads again.

## 2. What is drawn

| Look | When | How it looks (placeholder colours, data) | Through blocks |
|---|---|---|---|
| **The flash's outline** | while a flash is lit; gone between flashes, in the pause between passes, after the first answer | the 12 edges of the flashed block's cube, 0.002 outside it, as lines of a medium width, opaque gold `0xFFFFC832` | **yes**: no depth test, drawn after the translucent terrain, so rock, the vein, water, glass, mobs and block entities do not hide it (particles, weather and the hand still draw over it) |
| **The vein's tint** | from the mark until the record ends or is released, through every step (tier 2's spikes and drive included) | a faint wash on every open face of every member, translucent teal `0x3840D8C8` (about 22%) | **no**: depth tested, only faces you could see anyway |

**Told apart at a glance:** the tint is a cool translucent wash lying flat on faces; the outline is warm opaque lines on the block's edges, and the only thing drawn through rock. A lit block reads as white faces (its decals) inside gold edges, over the teal of the rest. Flashed faces stay white, as now.

**Redrawn as he digs:** the tint's faces are worked out again on Stint's client tick from the level by `VeinFaces` (64 members, six neighbours: 384 block reads a tick per vein), and each member's cue is moved to its new set of open faces (an empty set draws nothing). A face opened by digging beside the vein shows within a tick.

**Layers:** cues sit at 0.002 and write no depth, under the decals (0.004 to 0.012) and the point flash's glow and the beat's cracks, so the tint never speckles against them. **The tier-1 beat's own cue** (`BeatClient.java:226`, a block cue on the face the player looks at) is on the same layer and faces as the tint, and two cues blend in the order shown; the beat's colours are its timing signal. So while the record's beat runs on this client (Heddle's client timed input, the holder's only, owned by the record), the tint leaves off the face the player's crosshair is on (`Reveal.without`, a pure rule), and the beat's cue shows clean there. (Added in review; narrowed in the next, from "a beat step pending".)

## 3. Where the code goes

**Heddle 0.12.0** (additive: a client api; nothing sent changes, so `NETWORK_VERSION` stays "5"):

- **`HeddleClientApi.outlines()`**, a client service like the cues: `OutlineHandle show(BlockOutline outline)`, with `BlockOutline(BlockPos pos, int argb, OutlineWidth width, boolean through)`; the handle has `move(BlockPos)`, `remove()` and `shown()`, and ends as a cue does (respawn, dimension change, leaving). `OutlineWidth` is `THIN`, `MEDIUM`, `THICK`: the game's line widths 1.5, 2.5 and 4.0, **fixed in pixels** (the line shader offsets each line by the width over the screen size; only a render type that asks for no width, the selection box's, is widened with the window, by `max(2.5, window width / 1920 x 2.5)`, in `RenderStateShard.LineStateShard`). So on a window 2,560 pixels wide the selection box is about 3.3 pixels and a medium outline 2.5. Six render types serve every outline (three widths, each seen through or depth tested). (Corrected in review: the first version said the widths grow with the window.)
- **Its own pass:** outlines are drawn at `AFTER_TRANSLUCENT_BLOCKS` on a buffer source of Heddle's own, ended at once, inside the per-pass failure guard Heddle's cues have. `through` true: no depth test, translucent blending, view-offset layering; false: depth tested, view-offset layering (as vanilla's lines, so no fighting with the block). The camera transform at that stage is taken from the event as `SceneDraw` takes it; that NeoForge hands this stage a fresh pose stack is to be checked by eye, in the author's rows 48 to 50 (Heddle's test scene gains no outline: Stint's flash is the first to show one).
- **A player's switch,** `outline_through` in `config/heddle-client.toml` (default true): false draws every outline depth tested. It changes only that player's screen. A pure function picks the pass and depth state from `through` and the switch, unit-tested beside `CueDrawSettingTest`.
- **`OpenFaces`, not moved.** Heddle's `block_blob` already uses a different rule for anchors (face sturdiness, Heddle's `target/Kinds.java:219-222`); Stint keeps `VeinFaces` for its own looks and pool. The docs name which rule is which.
- **Docs:** README release entry, `client.md` (outlines, the pass, `outline_through`), `Drawing.java`'s and `Layer.java`'s stale "may join in 0.11.0".

**Stint 0.5.0** (a minor release with one break, named: the summary's sent form; requires Heddle `[0.12,)`):

- **The recall step** gains `outline`: `{ "colour": <argb>, "width": "thin" | "medium" | "thick" (default medium), "through": <default true> }`, unknown keys refused. Without it, 0.4.0's drawings exactly. Shown data carries it (`outline_colour`, `outline_width`, `outline_through`), and the 4 KiB shown-data bound is proved again.
- **Which block is outlined** is a pure rule, `Recall.outlineAt(lit, drawn)`: the lit flash's block while a flash is lit and the showing is drawn, none otherwise. `RecallClient` shows an outline handle there, moves it as the flash moves, and removes it when none, when the scene goes and when the record goes.
- **The target file** gains `reveal`: `{ "colour": <argb> }`. It joins `Readers.TARGET_KEYS` (else it reaches Heddle's kind, and `block_blob` refuses unknown keys, Heddle's `target/Kinds.java:75-77, 131`); refused at load on Heddle's zone and entity kinds, which have no members (by kind ID, as `watch` already is, `Readers.java:144-145`; another mod's kind is not known at load, so `reveal` is taken there); the block kind's key list in `target.schema.json` and Heddle's reserved keys in `targets.md` gain it.
- **The summary carries the colour:** `Summary` gains `OptionalInt reveal` (absent: no tint). `Summary.FORMAT` 1 to 2 and `Payloads.VERSION` "1" to "2", so a 0.4.0 client and a 0.5.0 server refuse each other at login rather than misread. `SummaryTest`'s 8 KiB bound is proved again (5 bytes more). The public `ClientRecord` stays as it is: the colour is kept in `RevealClient`.
- **The tint's client half,** `RevealClient`: for each record in `ClientMap` with a colour and not released, one block cue per member, its faces from `VeinFaces` each client tick; a cue Heddle ended (respawn) is shown again; all removed when the record is forgotten or released. The colour a record gets is a pure function (`Reveal.colour(reveal, released)`: none once released), and which faces of which members a pure function (`Reveal.faces(members, full)`), both tested.
- **The pack's files:** `sequence/vein/tier1.json` and `tier2.json` set `outline` (gold, medium, through); `target/vein/tin.json` and `deepslate_tin.json` set `reveal` (teal).
- **Dependents:** no suite mod reads `Summary` or Stint's payloads (they are internal); Trellis (on `task/B-163`, requiring Stint `[0.2,)` and Heddle `[0.10,)`) is rebuilt with the suite as every build does. Every other suite mod's Heddle range is open above (Qualia `[0.6,)`, Knack `[0.9,)`, Cantrip and Lode `[0.10,)`, the spike `[0.8,)`, read 2026-12-13), so Heddle 0.12.0 changes none of them.

## 4. Shader packs

- **The tint** is a block cue: flat and depth tested, drawn as cues have been since 0.7.1, seen with shaders off; cues with shaders on are what the first drawing trial's verdict covers (2026-12-11, "Everything seems to work well regarding the spike trial!"), so the tint should hold.
- **The see-through outline** is drawn in a pass Heddle has not used before. With shaders off: vanilla's line shader, no depth test, after the translucent terrain: what vanilla's own debug lines do. With shaders on: Iris replaces the line shader with the pack's line program and widens lines itself (`MixinGameRenderer`, `VanillaTransformer` in `reference/source/iris`, whose version against the installed 1.8.14-beta.1 is unconfirmed), and what the pack's later passes do with a line where the rock's depth is nearer is not known. That is what `outline_through` is for.
- **Fabulous graphics** puts water over it afterwards; the author plays on Fancy (`options.txt`, `graphicsMode:1`).
- **To see it before 0.5.0** (optional; the plan session put S1 to him as a choice): `/spiketrial2 path own`, `stage after_translucent_blocks`, `guide outline`, with shaders on and off; look through rock, through water or glass and through a mob; check the lines sit on the block; and look in a window 2,560 pixels wide or more (the game scales its own outline by the window's width).

## 5. Watchers

Both looks are built by each client from the summary, so every player watching the vein's chunk sees the tint from the mark and the flashes' outlines as the holder does, as with the flashes in 0.4.0. No reason was found to hide them: the vein is marked already.

## 6. Tests, rows and what a server can prove

**A server has no screen.** It can prove that the data reaches every client: the settings load or are refused, and the summary and shown data carry the colour and the outline settings, at the right times. It cannot see a pixel.

- **Plain tests, Heddle:** the pass and depth state picked from `through` and the switch; `BlockOutline`'s bounds; the 12 edges with the margin.
- **Plain tests, Stint:** a width, a depth and a colour none of which is a default or the pack's (thick, not through, `0x12345678`) carried through to the shown data as written (`RecallStep.putOutline`, a pure function `shown` calls), and a reveal colour that is not the pack's teal read from a target file; the settings' defaults (no `outline`, no `reveal`: 0.4.0's shown data and summary exactly) and load checks (bad width, unknown keys in `outline`, `reveal` on a zone or an entity target); `Recall.outlineAt` (lit: the block; dark between flashes, in the pause, after the first answer, after a one-pass showing ends: none); `Reveal.faces` (a face open beside air, shut beside a member or a full block, none for a released record); the summary's bound with `reveal`; the shown data's bound with `outline`.
- **Mutants:** the outline's width pinned to medium, its depth to through, its colour to the pack's gold; the reveal colour pinned to the pack's teal; the outline drawn while dark; the outline kept after the first answer; a member's face open beside another member; the tint kept on a released record; `reveal` dropped from the summary; `outline` dropped from shown data; the outline's `through` ignored by the pass choice.
- **Test-world rows (module N, N8),** read through `Sender`'s test log, its `describe()` extended to the summary's `reveal` and the shown data's outline: the pack's tin target marked sends a summary with the teal colour to the holder and a watcher; the tier-1 memory step's shown data carries the gold, medium, through outline (the refusal of `reveal` on a zone is a plain test). **Control jar:** a build that leaves `reveal` out of the summary and `outline` out of shown data fails both.
- **Rule 8:** looks only; the server acts on neither key. No world mark.
- **The author's page** (`docs/author-checks.md`), shaders on and off: the tint on every open face from the mark through every step, a dug neighbour's face appearing at once, the outline seen through the vein, through rock, water and a mob, and only while lit, `outline_through = false` making it depth tested, the two told apart at a glance, tier 2's point flashes and glow over the tint, and a window 2,560 pixels wide or more.

## 7. Docs to bring up

Stint: `data-formats.md` (both settings), the README (release note naming the break), `author-checks.md`, `testing.md`, `sequence.schema.json`, `target.schema.json` (with `<!-- schema: -->` markers on new examples). Heddle: README, `client.md`, `targets.md`. `suite/README.md`'s rows. The contract pages and the concepts' version lines are the plan session's. Typings and the KubeJS fixtures: no change (nothing reaches scripts).

## 8. Choices for the author

- **S1** (the plan session: not a blocker): see the trial's outline under shaders first, or in 0.5.0 itself; the switch covers a bad case.
- **S2, the colours** (placeholders, data): outline gold `0xFFFFC832` at medium width, tint teal about 22% (`0x3840D8C8`), flashed faces white as now.
