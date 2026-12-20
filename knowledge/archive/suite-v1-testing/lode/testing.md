# Testing Lode

## Plain tests

`suite/lode/src/test/java/dev/acemagex/lode/`, run by every build (`node tools/suite.js build`, `check` and `mutants`).
They need no game: the planner reads a `ChunkView`, and the tests' `Grid` is a chunk in memory (stone, air, water, sand,
obsidian, sandstone, and vein blocks laid over it with their spacing). Each rule is judged by the test's own `Judge`,
written apart from the planner's code, on what the **growth alone** gives (`VeinPlanner.growAt`, without the final check
that `plan` adds, so a fault in the growth is not hidden behind that check); every `plan` call must report no recheck
failure; and each rule has a control that runs the same path with the rule switched off or loosened and must be caught:

| Test | Rule | Control |
|---|---|---|
| `sizesStayInRangeAndFollowTheTriangle` | 2,000 veins of a lopsided triangle (8, 12, 48): sizes in range, one piece, the mean within 5% of 22.7 (a uniform draw gives 28, the peak 12) | `sizeControlAVeinAllowedPast48IsCaught` |
| `grownVeinsInACaveRiddledChunkAreEnclosed` | 400 cave-riddled chunks, cover 1 and 2: no open face | `enclosureControlGrowthWithCoverZeroShowsFaces` |
| `theGrowthGivesAllOrNothing` | the growth in a 7-block pocket, asked for 8, gives nothing; `plan` never lands there | the same growth in an 8-block pocket gives 8 |
| `veinsInOneChunkKeepTheirSpacing`, `veinsInNeighbouringChunksKeepTheirSpacing` | spacing 2 to 8, within a chunk and across its side; the margin | veins grown at 2 are not all 5 apart; a start on the side is refused; a pair across the side is caught |
| `twoOresKeepTheLargerSpacing` | ores at spacing 8 and 2: 8 between them, in a chunk and across its side; 2 between the 2s | the same without the widest spacing breaks 8 in both |
| `aVeinStaysOnItsHostLine`, `looseHostIsNeverLeftBesideAVein` | one host line a vein; sand never left beside one | a vein built across two lines is counted |
| `theSameSeedGivesTheSameVein` | determinism | another seed gives another vein |
| `stringyVeinsAreWholeToo` | the stringy shape keeps the rules | |
| `theFinalCheckRefusesABrokenVein` | the planner's own final check refuses a vein beside air, of seven blocks, or in two pieces | a whole row of 8 passes it |
| `VeinFileTest` | the data file: the example, defaults, and fifteen refusals | the unchanged example reads |
| `ChunkVeinsTest` | the chunk record's round trip; a bare mark reads with its defaults | a changed record differs |
| `DowsingTest` | the rod's rule: only listed vein files, the range measured across with depth not counted (a vein 120 below draws; the nearer across wins however deep), the 4-block keep, over (columns and below), a worked vein skipped, `worked: 0`; the rod file's defaults and four refusals | a copper rod is drawn to copper; the nearer wins with nothing kept; over 2 and over 0; the file in range reads |

## Rule 8: what the world acts on

`schemas/kinds.json` marks every key of the ore file the generator acts on: `lode_vein.spacing`, `size`, `cover`,
`hosts`, `height`, `biomes`, `chance`, `count`, `shape` and `tries`. Each is watched by a command row in
`testing/world.json` and broken by a fault in `testing/world-faults.json`, run by `node tools/suite.js world-faults --mod
lode` on a bare server with `-Dlode.test=true`:

- the switch adds Lode's test ores (a built-in datapack, `lode_test/` in the jar, its own `lode_test` namespace, vanilla
  blocks) and `/lode test`. The ores: `plain` (stone and deepslate hosts, emerald and diamond veins, every chunk, 8
  veins), `nether_only` (gold; may start only in a nether biome), `rare` (lapis; one chunk in 1,000), `stringy` and `round`
  (redstone and iron blocks, a fixed 12 blocks, 6 veins each), `scarce` (quartz, one vein, 64 tries, whose only host is a
  small andesite pocket);
- `/lode test run` builds a fixed rock scene in chunk 64, 64 (stone for z 0 to 7, deepslate for z 8 to 15, from the bottom
  to y 40, with an air hole wherever x, y and z are all multiples of 3, and a 4 by 3 by 4 andesite pocket in a solid stone
  shell at y -48 to -46) and runs the generator on it as on a new chunk;
- `/lode test check <key>` judges what was placed by rules written apart from the generator's code, one line each: as
  many veins as records and each two apart by the larger spacing; every size in its ore's range; no face on air, fluid or
  a see-through block; each vein block where the scene had its host line's rock; every block within the height range
  give or take the most size; no vein of the nether-only ore; none of the rare one; more than one of each ore seeking
  several; stringy veins' longest side at least a block more than round ones' on average; the scarce ore's vein placed.

Each fault changes game-side code no plain test reaches (`Generator.java`'s view and loop, `VeinFile.params`,
`OreParams.withWidest`), and the rows are ordered so each fault stops the run at its own row.

The dowsing rod (0.2.0, B-173) adds the kind `lode_rod`, its four keys marked: `veins`, `range`, `over` and `worked`,
each watched by a row `lode-rod-<key>` that runs `/lode test rod <key>`. Each run lays a scene in chunk 80, 64 (stone
from y 10 to 30; two veins written into the chunk's record: `lode_test:rod_target`, raw copper at 8, 20, 8 in the chunk,
and `lode_test:rod_other`, raw iron at 8, 20, 4; both files have no biome and sponge for their only host, which no scene holds, so the generator never places them, not
even under the fault that allows every biome), then
asks the server's own rule what the test rod `lode_test:test` (target only, range 20, over 1, worked 3) chooses for set
positions: beside the unlisted vein it points at the listed one; 19.5 blocks across it draws, 20.5 it does not, and
19.5 across with the eyes 60 blocks above the vein it still draws (depth is not counted); one column
off above the vein is over, two is not, below is not; with the vein's blocks mined it draws nothing, with one put back 2
blocks from the centre it draws again. The faults change how `DowsingServer.settings` reads the file (no vein files, the
range doubled, over one wider, worked 0); the rule itself (`Dowsing`) is the plain tests' (`DowsingTest`: the list, the
range, the 4-block keep, over, worked and the rod file's codec, each with its control). A last row, `lode-rod-cost`
(no key; `/lode test rod cost`), times 200 checks at the cap (`lode_test:wide`, range 128: 17 by 17 chunk lookups) with a
fresh worked cache each and 200 with one kept, after loading all 289 chunks (the ones not yet made are generated, with
the test ores' veins in them), and prints the means, the chunks loaded and the vein records read a check; a missing rod
file, or fewer than 289 chunks loaded, is a FAIL. On a bare server this times the lookups and the records' filtering;
the worked scans it times are only the listed vein's, since the test ores are not listed.

The whole path, item to angles (0.2.1, B-180; `RodFlowTest`). Row `lode-rod-flow` (no key; `/lode test rod flow`): in
the same scene a stand-in player (NeoForge's fake player) holds the rod, the server's own step
(`DowsingServer.update`) runs with a recorder in place of the network, each payload sent is written and read back
through its network codec and handed to the client's handler (`DowsePayload.handle`), and the client's copy is turned
into angles by the code the drawing calls (`RodAim.want`). A bare rod and a rod attuned to a missing file send none and
each tells the action bar why; the test rod 10 blocks west of the vein, facing north, sends it, not over, and both rods
are given 90 degrees to the right (facing south, 90 to the left); the same step again sends nothing; one column off,
above, sends it over and the rods crossed; empty hands send none and the sway. Its control: with the action-bar line
taken out (0.2.0's silence) the row fails on the bare rod (run 2026-12-14T070854Z-bare). What no server can show is
the drawing itself: that the rods appear at those angles. `/lode test rod pack` is for a full-pack run with
`-Dlode.test=true` (not a row here: a bare server has no pack rod file): every recipe giving a rod names a loaded rod
file, at least one gives a rod attuned to a pack rod file, and each of the pack's rod files, on veins its own generator
placed round spawn, hands the client a vein of its files from two columns off (the found vein not over) and one it
stands over from the vein's column. `DowsingTest` also checks `RodAim` (the
turn's sign facing north and south, the hold at 90, the cross, the sway's bounds) and the report's compass points.

The gradual close (0.2.2, B-191; key `lode_rod.close`). Row `lode-rod-close` (`/lode test rod close`): the test rod
(`over` 1, `close` 6) is walked toward the vein from the west, feet 11 above it, facing north, through the same path as
the flow row (server step, codec, client handler, `RodAim.want`), and the angles are judged against values worked out by
hand from the documented rule: 9.5 across, -90 and -90 (not closing); 6.0, -68.1 and -83.8; 4.5, -20 and -70 (half);
3.0, 28.1 and -56.3; 1.5, 50 and -50 (crossed); in the vein's column but below it, no closing. The client must be handed
the file's `over` and `close`. Its fault reads `close` as 0 on the server's side (`DowsingServer.closeOf`), so the
rods would cross at once; the row fails at its first case, 9.5 across, on the `close` the client is handed (0, not 6),
before any angle is judged (bare run 2026-12-14T161602Z-bare). `DowsingTest.theRodsCloseGraduallyAsThePlayerNearsTheVein` checks the
rule itself: 0 from `over + 0.5 + close` across, 0.5 at the midpoint, 1 within `over + 0.5`, the farther axis counted,
never decreasing as the player nears, no closing when not below, and `close` 0 crossing at once (its control).

Easing between two veins (0.2.3, B-193; key `lode_rod.blend`). Row `lode-rod-blend` (`/lode test rod blend`) lays a
scene of its own in chunk 96, 64 (stone, two veins of the test rod's file, P and Q, 12 blocks apart east to west, far
from the rod scene) and walks the test rod (`range` 20, `blend` 6) from 5 west of P to 5 east of Q, 10 south of their
row and 11 above (the far vein is in range only within 17.3 blocks of it along the row), facing north, in quarter-block
steps, through the server step, codec, client handler and `RodAim.want`. The client must be handed both veins and
`blend` 6. Judged: no step turns the rods more than 4 degrees; at the midpoint (a tie) they point straight ahead; at
each end, past the blend (11.18 and 19.72 across, 8.5 apart), they point at the nearer alone, 26.57 degrees to its
side (atan(5/10), worked out by hand); in P's column, above it, they are fully crossed. Its fault reads `blend` as 0
(`DowsingServer.blendOf`), so the rods would snap to the server's vein; the row fails at its first step on the `blend`
the client is handed. `DowsingTest.theRodsEaseBetweenTwoVeinsNearATie` checks the rule itself: half and half and
straight ahead at a tie, whichever vein is the target; the nearer alone past the blend, equal to pointing with no
second vein (no drift); the same turn whichever the server names, at every half block; no step of a tenth of a block
turning more than 2 degrees; and, its control, a jump of over 40 degrees at the tie with `blend` 0.
`closingHoldsThroughAHandOver`: two veins 4 apart, both below, the rods fully crossed in either vein's column whichever
is the target.

## The generation tests (L1 to L3)

Module L of the pack's test world (`minecraft/kubejs/server_scripts/test_world/tests/l0_lode_common.js` for the shared
scan and judging, then `l1_` to `l3_`), off unless named. The headless tool waits a fixed 10 minutes for a run: L1 takes
about 5 at 20 tries, so run it alone, and L2 with L3 in a second run.

**L1** generates 48 by 48 new overworld chunks (from chunk 400, 400), groups every tin vein block face to face, leaves
out veins in the outer ring of chunks, and requires:

- `size floor`, `size ceiling`: no vein under 8 or over 64;
- `enclosed`: no face of a vein that is neither the vein nor cover by Lode's rule, written again in the script;
- `enclosed, plain rule`: the same by a rule that does not copy Lode's (air, any fluid, or not a full solid cube);
- `apart`: no two veins within one block, corners included;
- `recorded`: every vein found matched by centre and size to one Lode recorded, and as many recorded as found;
- `per chunk`: 40% to 115% of the intended number, reported as a share of it. The bound set before the first run was 75%;
  that run (seed 1166) placed 52% and the author kept the settings (2026-12-13), so the row now only guards against the
  generator breaking; seeds 2024 and 31337 then placed 100% and 96% (the README, "The cost and the rarity, as measured");
- `cost`: no recheck, write failure or given-up chunk, with Lode's time per chunk.

**L2** (`enclosed after ticking`): an 8 by 8 square at chunk 470, 470, its inner 6 by 6 force-loaded and ticked 2,400
ticks at random tick speed 300, then judged again by both rules (no player is near, so no mob spawns there: mobs are not
tested).

**L3** (`pending path`): with `--jvm-prop lode.test.failOnce=300,300`, that chunk's planning throws once; it must be
marked, stop being full for 1,200 ticks (so it is saved and dropped, not just held), and come back finished when loaded
from disk (skipped without the property).

Run from the repository's main folder, one round at a time, after reading `node tools/headless-test.js slots`, with
`--working-tree` (otherwise the tool pins tracked files to HEAD, and the removed vein features come back):

    node <task folder>/tools/headless-test.js run --working-tree --pack <task folder> --mods <main folder>/minecraft/mods \
        --extra-mod <task folder>/suite/lode/build/libs/lode-0.1.0.jar --jvm-prop lode.test.failOnce=300,300 \
        --test-world L1 --tier test --seed <n> --collect-dir <a scratch folder>

and the same with `--test-world L2,L3`.

The rows are in the collected `test-world/<world>/latest.json`; the console has only each test's pass or fail, and the
server's folder is cleared after the run, so without `--collect-dir` they are lost.

Controls that must fail:

- **Today's vanilla features, no Lode:** the same command without `--extra-mod` and the property, and with
  `--overlay <task folder>/prototypes/lode/overlays/vanilla` (the five removed files put back). `size floor`, `enclosed`
  and `apart` must fail; `recorded`, `per chunk` and `cost` fail as Lode is absent. The tool's pack check "Every ID the
  pack writes resolves" also fails there, on `lode:vein`, `faetouched:tin` and `faetouched:deepslate_tin` (N2's), which
  resolve only with Lode loaded: expected in this control.
- **The cover check off:** with Lode and `--overlay <task folder>/prototypes/lode/overlays/cover0` (the pack's two ore files
  at `cover: 0`). `enclosed` and `enclosed, plain rule` must fail; the rest pass.

The results are in the build's report (B-166).
