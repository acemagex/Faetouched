---
type: Mod
title: Lode
description: The pack's own ore mod; at 0.2.3 the vein generator, which places each ore vein whole the first time a new chunk is complete, grown into rock that seals it, at the size, rarity and height the pack's lode:vein files set, never touching another vein, with a record of the veins kept with each chunk, and a dowsing rod, held in both hands, whose two rods turn toward the nearest vein of the ore it is attuned to and cross over one.
tags: [pack-own, systems-suite, worldgen, ores]
mods: { lode: "0.2.3", heddle: "0.20.0" }
integrates: []
testpack: test
status: draft
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T03:36:50Z }
sources:
  - id: src
    resource: ../../suite/lode/
    title: The mod's source in this repository (the generator in src/main/java/dev/acemagex/lode/gen/)
  - id: readme
    resource: ../../suite/lode/README.md
    title: Lode's README, with "The cost and the rarity, as measured" and "Where later work attaches"
  - id: formats
    resource: ../../suite/lode/docs/data-formats.md
    title: Lode's data files, the cover rule and how a vein is placed
  - id: sketch
    resource: ../../suite/lode/docs/api-sketch-0.1.md
    title: The signatures sketch, with the analyst's trace of the installed C2ME (sections 3, 6 and 13)
  - id: testing
    resource: ../../suite/lode/docs/testing.md
    title: Lode's plain tests, its rule 8 rows and faults, and the pack's generation tests L1 to L3
  - id: design
    resource: ../../prototypes/stint/vein-feature.md
    title: The design on paper (B-156) and the author's answers it follows
  - id: packfiles
    resource: ../../minecraft/kubejs/data/faetouched/lode/vein/
    title: The pack's two ore files, tin.json and deepslate_tin.json
files: [../../suite/lode/, ../../minecraft/kubejs/data/faetouched/lode/vein/, ../../minecraft/kubejs/server_scripts/test_world/tests/l0_lode_common.js, ../../minecraft/kubejs/server_scripts/test_world/tests/l1_lode_generation.js, ../../minecraft/kubejs/server_scripts/test_world/tests/l2_lode_after_ticking.js, ../../minecraft/kubejs/server_scripts/test_world/tests/l3_lode_pending.js, ../../prototypes/lode/overlays/, ../../tools/suite.js]
---

# What it does

Lode is the suite's ore mod (B-166). At 0.1.0 its one job is the vein generator: the ore veins a player works through a
stint are placed by Lode, no longer by vanilla ore features.[^readme] It requires [Heddle](/mods/heddle.md) by the
suite's rule and names nothing of it; it names no block, biome or ore of any pack.[^src] At 0.1.0 it was server side only. From 0.2.0 (B-173, the dowsing rod) it holds an item, a data component and a
network payload, so it is needed on both sides and a client without it can no longer join.[^readme]

- **When:** once, the moment a new chunk is first complete (NeoForge's chunk load for a new chunk, at the lowest
  priority, on the server's main thread). By then every neighbouring chunk has finished writing into it, so world
  generation cannot cut a vein. Under C2ME the event is posted by C2ME itself, on the main thread, before the chunk can be
  sent to a player (the analyst's reading of the installed jar, then a full-pack run).[^sketch]
- **How:** each ore, in the order of their IDs, rolls its `chance` with a random source of its own (from the world seed,
  the dimension, the chunk and the ore's ID), draws a size, picks a spot, and grows a vein face to face from it through
  host rock; if it cannot reach the size, nothing is kept and another spot is tried, up to `tries`. Everything is planned
  in memory, then written through the chunk alone.[^formats]
- **Chunks generated before Lode** keep the veins they have; Lode does nothing to them.[^formats]

# Its data: the `lode:vein` registry

One file an ore, `data/<namespace>/lode/vein/<path>.json`: a datapack registry read when the server starts, like other
worldgen data. `/reload` does not reread the files but rebinds the tags they name.[^formats] Keys: `chance` (one chunk in
this many), `count` (veins sought in a chunk that wins), `size` (`min`, `typical`, `max`, from 8 to 64, a triangle),
`height` (`min`, `max`, `shape` uniform or triangle), `biomes`, `hosts` (lines of rock and the vein block put there; the
first line holding the vein's first block wins, and the vein grows only through that line's rock), `spacing` (default 2),
`cover` (default 1; 0 lets a vein show), `shape` (round or stringy), `tries` (default 20). An unknown key or a value out of
range stops the world loading, naming the file; so does a vein block that is not a full opaque block that stays put.[^formats]

The pack's two files: tin (in `#minecraft:stone_ore_replaceables`, 1 chunk in 6, y 8 to 80) and deepslate tin (in
`#minecraft:deepslate_ore_replaceables`, 1 in 8, y -48 to 0), each one vein of 8 to 48 blocks peaking at 28, in
`#minecraft:is_overworld`, placing `faetouched:tin_vein` and `faetouched:deepslate_tin_vein`.[^packfiles] They replaced
the two vanilla features in the same change, so a world never gets both.

# The rules a vein keeps

- 8 blocks at least and 64 at most whatever a file says, in one face-connected piece.[^formats]
- **Sealed when placed:** every face of every vein block, out to `cover` blocks, is the vein or **cover**: a full block
  you cannot see through that blocks motion, with no fluid, that does not fall, melt, hide a silverfish, catch fire from
  lava or burn, is not carried off by endermen (`#minecraft:enderman_holdable`), is no vein block, is not in
  `#lode:not_cover` (empty) and is not a block generation left to update when the chunk starts ticking.[^formats]
- **Apart:** no other vein's block nearer than the larger of the two veins' spacings (the largest of the three axis
  gaps; 2 means never touching, not even at a corner), within a chunk and across its sides (a margin kept from the sides,
  taken from the widest spacing of all ores).[^formats]
- **After placement** a vein may be opened by play: a player, an explosion, or a mob, such as Enderman Overhaul's cave
  endermen, which pick up stone and deepslate.[^formats]

# The record and the commands

Each chunk Lode placed a vein in carries the attachment `lode:veins`, saved with it: each vein's ore, the block nearest
its middle and its size. A chunk whose planning threw is marked, tried again on its next load, and given up after three
tries, each logged.[^sketch] `dev.acemagex.lode.api.LodeApi` reads it (`veinsIn`, `pending`) and the generator's numbers
(`stats`). `/lode stats` prints those numbers, the time per chunk among them; `/lode here` the record of the chunk you
stand in (operators).[^readme] Under `-Dlode.test=true` only, test ores and `/lode test` exist for the suite's rule 8
rows.[^testing]

# Rarity and cost, as measured

On the pack's headless server, 2,304 new chunks a run, the pack's two ores at 20 tries a vein (B-166, 2026-12-13):[^readme]

| Seed, tier | Veins a chunk (0.292 intended) | Mean time a new chunk | Worst chunk |
|---|---|---|---|
| 1166, test | 0.153 (52%) | 84 to 87 µs | 7.4 to 11.8 ms |
| 2024, test | 0.291 (100%) | 90 µs | 15.3 ms |
| 31337, test | 0.279 (96%) | 88 µs | 31.5 ms |
| 2024, full with C2ME | 0.291 (100%) | 122 µs | 23.9 ms |

The time is spent on the main thread, in the tick where a chunk finishes generating. Seed 1166's shortfall is not the
cover rule (with `cover: 0` the same square still gave 53%).[^readme] Its cause was measured on the author's word
("82. A", 2026-12-13, a scratch build that counts why each try failed): the square is mostly ocean (65% of its biome
samples; the tin band is 47% water and about 22% host rock) with Alex's Caves' Abyssal Chasm under it (40% of the
deepslate band's samples; its rock is no host and its biome is not in `#minecraft:is_overworld`). Failed starts: 2,724
tin and 1,807 deepslate in water, 714 deepslate in Alex's Caves rock, 427 refused for the biome, none for size and few
for cover. On seed 2024, with no ocean, 99% of tin rolls and 84% of deepslate rolls place a vein. So it is the rules
working as chosen, carried over from the old features, not a fault. The
settings that would move the rarity: `tries`, `chance` and `size`; `tries` is the lever on the worst chunk.

# The author's calls

- **Veins only in solid rock** (2026-12-12): "B, so that a player HAS to dig for ores."[^design]
- **Our own system, in a mod of its own needing only Heddle** (2026-12-12): "A. We will want our own system so we can
  build all the control we need easily."; the name: "Lode is good."[^design]
- **Size:** today's typical size with a floor of 8, never over 64 (2026-12-12).[^design]
- **Rarity kept** (2026-12-13): "We'll keep today's settings for the time.", answered on seed 1166's 52%; the other
  two seeds came after.[^readme]
- **Endermen may open a vein** (2026-12-13): "An enderman opening a vein is fine."[^formats]
- **The search budget kept** (2026-12-13): the worst new chunk of about 31 ms left as it is, `tries` unchanged ("81. A", recorded on main in ee848079).

# Where later work attaches

Neither is designed or built; both are the author's to specify.[^readme]

- **Prospecting:** `LodeApi.veinsIn(chunk)` for the chunks round a player, a record of placement only (it does not know
  what has been mined since).
- **Ores for particular host materials** (a cave biome's sandstone, say): one more host line in an ore's file, ahead of
  the general one, with its own vein block and texture.

A hand-made blob of the vein blocks (`/vein`, B-171) is still a vein to [Stint](/mods/stint.md), which finds veins
through its own target files; Lode keeps no record of it and gives it none of its guarantees.

# Test pack

`test`: Lode is world generation, and the pack's tin veins depend on it. Its tests: 18 plain tests; the suite's rule 8,
all ten keys of the ore file marked, each watched by a bare-server row and broken by a fault; and the pack's test-world
module L (L1 generation over 2,304 chunks, L2 after hard ticking, L3 the mark), off unless named, with two controls that
must fail (today's vanilla features without Lode; the ores at cover 0).[^testing]

# Open questions

- **0.2.3 (B-193, merged and installed 2026-12-14; passed by the author the same day, "A - Works"): the rods ease between two veins.** For his "Can we make the dowsing rod ease between two veins, rather than snapping it's orientation to the nearest one?" The server now sends the nearest other vein too, and the client points the rods along a blend of the two directions weighted by distance: half and half where the two are equally far, the nearer alone once past `blend`, a new rod file key (blocks, 0 to 32, default 6, the session's pick; 0 behaves as 0.2.2 did; the pack's `tin.json` takes the 6). It is continuous in the player's position and does not depend on which vein the server names, so a hand-over has no jump; the drawing's time ease stays on top. The closing is the greater of the two veins' own, so it holds through a hand-over. Limits named in the mod's docs: when the pair itself changes while its second vein still holds a share (a third vein, the range's edge, a worked vein), the aim steps by up to that share and the time ease spreads it; two veins exactly opposite at a tie point at the server's vein. Network format 3. `/lode rod` adds "easing between". A server row, `lode-rod-blend`, walks a two-vein scene in quarter-block steps: no step over 4 degrees. The session's figures, not rerun by the plan session; it saw the full-pack run's result (`2026-12-14T213402Z-pack-1`, 13 checks passed) and ran the suite's check and the tool's 45 tests on main.
- **0.2.2's gradual close works in the author's game (2026-12-14), and he asks that the rod ease between two veins. B-193.** "Can we make the dowsing rod ease between two veins, rather than snapping it's orientation to the nearest one? Regardless, the dowsing rod closing gradually works."
- **0.2.2 (B-191, merged and installed 2026-12-14; passed by the author the same day, "the dowsing rod closing gradually works"): the rods close gradually.** For his "It should gradually move closer to the fully crossed state as you get to the vein." A rod file gets a key `close`, blocks across, 0 to 32, default 8; the pack's `tin.json` is unchanged and takes the 8. For a vein below the feet the rods are fully crossed within the `over` columns, and from 8 blocks beyond that (9.5 across by default) they ease shut on a smoothstep curve, measured on the farther axis, the same square the server's "over" uses; `close` 0 crosses at once, as 0.2.1 did. `lode:dowse` carries `over` and `close` (network format 2), and the client works the closing out each frame from its own position. `/lode rod` says "over it (fully crossed): yes" where it did, and adds "closing: NN%" by the drawing's own rule. His settled numbers stand (64 across, mined veins dropped, the recipe). A new server row, `lode-rod-close`, checks the angles at 9.5, 6, 4.5, 3 and 1.5 blocks across against hand-worked values, and its fault is caught at the row. The session's figures, not rerun by the plan session; it saw the full-pack run's result (`2026-12-14T161802Z-pack-1`, 13 checks passed) and ran the suite's check and the tool's 45 tests on main. The default of 8 blocks is the session's pick.
- **The rod works in the author's game (2026-12-14, Lode 0.2.1, pass A): B-180 is confirmed fixed, and he asks for a gradual close. B-191.** His words: "Dowsing rod works correctly, but it's quite abrupt when you walk over a vein. It should gradually move closer to the fully crossed state as you get to the vein." Today the rods cross only once he stands in the vein's column or the next.
- **0.2.1 (B-180, merged and installed 2026-12-14, not yet seen by the author): a rod that finds nothing says so.** A rod with no attunement, or attuned to a rod file the world lacks, says why on the action bar every 2 seconds while held, and its tooltip reads "Not attuned: finds nothing". `/lode rod` with no file prints what the held rod knows: its attunement and numbers, the veins in range, the vein it is drawn to (distance across, compass point, turn, depth, whether he is over it) and what the server last sent the client. The pack lists the tin rod beside the bare one in EMI; the bare one cannot be hidden by ID, since EMI applies removals after additions. The angle maths moved from the client's drawing into common code (`RodAim`), so a new server row, `lode-rod-flow`, follows the rod from the server's answer through the codec and the client's handler to the angles the drawing is given, and fails when 0.2.0's silence is put back; `/lode test rod pack` checks the pack's tin rod on generated veins. The session's figures, not rerun by the plan session: full-pack runs `2026-12-14T071111Z-pack-1` (L1: 615 veins, 99.6% of the intended rate, worst chunk 11.3 ms) and `2026-12-14T072444Z-pack-1` (both rod checks, 82 tin veins round spawn); the plan session read both reports (13 checks passed each) and ran the suite's check and its 32 tests on main. Only the drawing at those angles is left for his eyes. The same seed gave 82 and 83 tin veins in two runs, and L1 gave 614 on 2026-12-13 and 615 now: cause unknown, probably the order chunks are generated in. The model and textures are still B-173's placeholders.
- **The rod neither aims nor crosses in the author's game (2026-12-13, third sitting, 0.2.0): B-180.** His words: "the dowsing rods render and sway, but do not aim like I was hoping at the nearest vein. They also don't cross when directly over a vein found with /lode here." The held drawing and the idle sway work, and Lode's record knew the vein, so the answer never reached the drawing or the rod he held never asked. The cause, found by the Lode session from the log of his sitting: his rod came from EMI's list ("cheated in 1 lode:dowsing_rod"), and that rod carries no `lode:attunement`, so 0.2.0's server answered "none" every time and nothing said why. Fixed in 0.2.1, below. Natural veins and both commands are closed by him.
- **0.2.0 (B-173, merged and installed 2026-12-13; played by the author the same night, when it neither aimed nor crossed, B-180 above): the dowsing rod.** One item, `lode:dowsing_rod`, with the data component `lode:attunement` naming a file of the new data kind `lode:rod` (`veins`, `range`, `over`, `worked`); the pack's `minecraft/kubejs/data/faetouched/lode/rod/tin.json` lists both tin vein files at range 64. Every 10 ticks, for each player holding a rod, the server looks through the records of loaded chunks only and sends the payload `lode:dowse` when the answer changes; it points at the nearest vein across, depth not counted (his 87 A), keeps a vein until another is nearer by 4 blocks, calls it over when the vein's centre is below the feet within one column, and lets a vein go once none of its ore is left within 3 blocks of its centre (his 88 A, cached 2 seconds). The rods are drawn in first person in the map's two-handed pose and cross over a vein; one hand holds one rod; third person shows a plain item. `/lode rod <file>` gives an operator one, and the pack's placeholder recipe `faetouched:lode/dowsing_rod_tin` is two sticks and a tin ingot, shapeless (his 89 A). Read by the plan session from the full-pack run `2026-12-14T023121Z-pack-1` (seed 2024, 0.2.0 in place of 0.1.0): 13 checks pass, 114 pack recipes with none missing, L1 finished with 1 pass. The session's figures, not rerun: 614 veins found and recorded (99.5% of the intended rate), 104.5 µs a chunk, all 14 world faults stopping at their own rows, 60.5 µs a rod check at the cap. The drawing is unseen: the hand positions and the rod's size are estimates for his look. Placeholders for him to replace, all under `suite/lode/src/main/resources/assets/lode/`: `textures/item/dowsing_rod.png`, `textures/item/dowsing_rod_held.png`, `models/item/dowsing_rod.json`, `models/item/dowsing_rod_held.json` (two cuboids, for Blockbench). The new IDs are in `reference/dumps/extra-ids.txt` from the mod's own files; the dumps are not regenerated yet (that needs his game).
- **The author's answers on the dowsing rod (2026-12-13, B-173; questions 87 to 89):** "87. A": the rod senses a vein within 64 blocks sideways, depth not counted, so it works from the surface over a deepslate vein. "88. A": a vein already mined stops drawing the rod. "89. A": its recipe, a placeholder, is two sticks and a tin ingot, shapeless. The session's other defaults stand: the rod lives in Lode (0.2.0, which makes Lode needed on clients too), knows only generated and loaded chunks, counts as over a vein within one column of its centre, is one item with a data component naming a `lode:rod` file, keeps its rods level, and is a plain item in third person.
- **The author's first look (2026-12-13) and the dowsing rod (B-173):** "I'm not hunting for tin veins manually during this phase of testing. I did find one, so they spawn. Both commands work. Not noticing stutter that is discernable from standard gameplay lag." So natural placement, `/lode stats` and `/lode here` are confirmed in his game and no stutter stood out; the rate, and how the veins read underground, are still unjudged. To find veins he asks: "Build a dowsing rod that the player holds like a map, that dynamically points to it's attuned ore vein. For now, that's just tin. If directly over a vein, the two held rods should cross." That is B-173.
- **Seen in a game once (the author, 2026-12-13, above):** installed 2026-12-13; tested only on headless servers (test and full tiers). Whether the
  veins read as the author wants underground, and how the worst chunk feels while exploring, are for play.
- **The registry dumps are not regenerated** since Lode was installed: `lode:vein`, `lode:not_cover` and the pack's two
  ore IDs are confirmed only in the B-166 branch's `extra-ids.txt` lines (now on main) and Lode's source.
- **Tin is scarce under oceans and in Alex's Caves' biomes** (seed 1166's 52%, measured 2026-12-13): the author's to
  call (2026-12-13, "85. A and C"): left as it is now, and those cave biomes get ores of their own when he specifies
  the per-material ores; starting veins only within each column's rock is not taken up. Lode's README carries the
  measured cause since B-173's branch.
- **Not read:** Streams Reflowing's chunk-load listener (its classes are marked not for analysis) and Twilight Forest's
  transformer of `ChunkStatusTasks`; neither showed in the generation tests.

[^src]: The mod's source under `suite/lode/` (B-166).
[^readme]: `suite/lode/README.md`, "The cost and the rarity, as measured" and "Where later work attaches", and the build's report of 2026-12-13.
[^formats]: `suite/lode/docs/data-formats.md`, "An ore" and "How a vein is placed".
[^sketch]: `suite/lode/docs/api-sketch-0.1.md`, sections 3, 6 and 13.
[^testing]: `suite/lode/docs/testing.md`.
[^design]: `prototypes/stint/vein-feature.md` and `reference/research/2026-12-12-author-answers.md`.
[^packfiles]: `minecraft/kubejs/data/faetouched/lode/vein/tin.json` and `deepslate_tin.json`.
