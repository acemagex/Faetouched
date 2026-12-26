# Unium benchmark (B-109)

Measures what [Unium](../../knowledge/technical/mods/performance/unium.md) does for chunk generation in this pack, in two ways that share one
command, `/biome bench` (`minecraft/kubejs/server_scripts/zz_unibench.js`; its header lists what it measures).

## In game (the author)

`/biome bench` (operator) in any world: Chunky generates a 49 x 49 chunk square in fresh land far out (x 200,000+), the
centre 256 chunks are fingerprinted, then the player is flown along +X at 30 blocks/s for 60 s as a spectator and put
back. It takes about 3-5 minutes. `/biome bench profile` adds a spark profile of every thread during generation (saved
to `minecraft/config/spark/`, never uploaded); `/biome bench stop` ends a run early. Results go to
`minecraft/local/unibench/` (git-ignored), and Claude reads them from there.

For a fair comparison between Unium on and off in game:

1. Make a new world with seed `7637826658531608882` (the headless runs' seed), wait for it to settle, run `/biome bench`.
2. Quit, disable Unium in Prism (right-click the mod, Disable), start again, make another new world with the same
   seed, run `/biome bench`.
3. Ideally once more each way: one setup's generation time varies by 25 s or more between runs (testing loop playbook).

A fresh world of the same seed always uses slot 0, so every run generates the same land. Close other heavy programs;
in single player the game's rendering shares the CPU with generation, which is why the headless runs exist.

## Headless (Claude)

    node prototypes/unium-bench/run.js [--rounds 2] [--variants off,on,nochunky] [--mode companion|lead] [--profile] [--keep-region]
    node prototypes/unium-bench/compare.js minecraft/local/unium-bench/companion

`run.js` runs `/biome bench` on the scratch dedicated server (`tools/headless-test.js`, full tier, fixed seed, a fresh
world every run), interleaving the setups so drift on the machine spreads over all of them:

| Setup | What |
|---|---|
| `off` | Unium left out (`--drop-mod unium`) |
| `on` | Unium as shipped |
| `nochunky` | Unium with `chunkyInFlight = 0` (Chunky's own 50 at once), to separate its Chunky boost from its worldgen work |
| `on-stats`, `on-stats-nomemo` | Unium with its own counters logged (`unium.stats`) and kept as `unium.log` in the run's results, and the same with its climate memo off: for reading what it does, not for timing |
| `unium-order-on`, `unium-order-off` | The pack as installed, nothing left out: Unium in, and the Faetouched Fixes jar of the mods folder with its parameter-order fix on or off by its Java property. Each run keeps `fixes.log` and `unium.log`, and `run.js` prints whether the fix was armed and whether Unium ran as C2ME's companion. How the batch is judged: `reference/research/unium/speed-additions.md`, "how batch 4 will be judged"; its result is the section after it |
| `sr-off` | Unium out, Streams Reflowing with `generateStreams=false` and `generateLakes=false`: the most any optimization of Streams Reflowing could save (different terrain, so compare speed only) |
| `sr-low` | Unium out, Streams Reflowing with `adaptiveGridRead=false` and `terrainAccuracyLevel=LOW`, its own cheaper settings |
| `dh-out`, `dh-plain`, `dh-kept` | Without Distant Horizons, beside it, and beside it with the shortcuts that `unium_beside_dh` keeps, all with the Faetouched Fixes jar built in this checkout: whether the land is the same |
| `lean-off`, `lean-on`, `lean-verify` | The pack as installed, with the Faetouched Fixes jar built in this checkout: its `litho_lean_lookup` off, on, and compared answer by answer (never timed) |
| `fastnoise-biome-on`, `fastnoise-biome-off` | The pack as installed, with and without Fast Noise writing out biomes itself (`mixin.perf.biome`, issue 381) |
| `b111-*` | The speed additions of B-111: Unium and the installed Faetouched Fixes jar out, the jar built in this checkout (`node tools/fixes.js build`) in, and each addition on, off or in verify mode by its Java property (`faetouched.fixes.<id>` and `faetouched.fixes.<id>.verify`; the `b111()` table in `run.js`). `b111-off` is the baseline, and `compare.js` compares against it when there is no `off` run (`--base <setup>` picks another) |
| `b231-*` | C2ME's OpenCL add-on with Faetouched Fixes' `c2me_opencl_lithostitched` (B-231), on the `b111` base, with `--java <a Java 25 java.exe>` (the add-on needs it) and Chunky's chunks in flight pinned at 192 on both sides (the add-on sets that itself): `b231-off` and `b231-on` time it (`compare.js ... --base b231-off`); `b231-verify` compares each chunk's terrain on the card with the processor's, `b231-verify-cpu` is its control (no card), and the `-nolr` and `-bare` ones take Better Caves' liquid regions and then the fix's own nodes out of the terrain. Results: [Faetouched Fixes](../../knowledge/archive/fixes-v1/faetouched_fixes.md), `c2me_opencl_lithostitched` |

The `b111-*` setups: `b111-off` (the baseline); `b111-order` (`litho_parameter_order`, the fix for the per-launch
speed levels); `b111-orderv`, the same in verify mode (slow: never timed); and `b111-order-heap`, `b111-order` with the
heap pinned (`--min-memory 8`, so `-Xms` equals `-Xmx`). A1's `litho_cellular_cells` and A3 are parked out of the
jar's fix list (the author's calls, 2026-12-16) and A1's `litho_density_memo` is part of `litho_lean_lookup`, so no
`b111` setup names them; the ones that measured A1 (`b111-order-memo`,
`b111-order-cells`, `b111-all`, `b111-all-heap` and others) are in `run.js` at `577e6b7b`. The count of repeated biome lookups
(A2, 2026-12-16) used a probe and a setup, `b111-count`, that are not kept in the code: they are in git at
`577e6b7b`. The recount with Unium in (same day) used it again, uncommitted; its patch is kept as
`minecraft/local/unium-bench/b111-count-unium/probe-and-setups.patch`. The traces are read with `node --max-old-space-size=9000 prototypes/unium-bench/lookups.js <folder>`
(tested by `test-lookups.js`).
Each such run keeps the mod's lines of its slot's server log as `fixes.log` in its results: the fixes armed or
skipped, the mixins applied, and verify mode's `Fix <id> verify: N checks, M mismatches`. `biomes.js` compares the
stored biomes of two kept region files cell by cell, the second exactness check:

    node prototypes/unium-bench/run.js --keep-region --rounds 6 --variants b111-off,b111-order --out minecraft/local/unium-bench/b111
    node prototypes/unium-bench/biomes.js minecraft/local/unium-bench/b111/b111-off-1/r.390.390.mca minecraft/local/unium-bench/b111/b111-order-1/r.390.390.mca

Runs wait for a free headless slot by themselves (below), and a run another headless server overlapped is marked in
its `cpu.json` and left out of `compare.js`'s means; a timed batch still needs a quiet machine, arranged beforehand.

The `sr-*` setups change a `.properties` config, which `headless-test.js`'s config edits can't (they know `.toml`
only): `run.js` builds an overlay per run from the committed file (`git show HEAD:`), as the other setups get it by
pinning. `--keep-region` copies slot 0's centre region file (`r.390.390.mca`) out of the scratch world after each
run, so two runs' blocks and biomes can be compared offline. `--profile` records the call stacks of every thread, Streams Reflowing's
among them, and that mod asks not to be analysed: leave it out (2026-12-16).

`--mode companion` (the default) passes `-Dunium.leadOnServer=false`, because next to C2ME Unium 1.1 is only C2ME's
companion in single player but takes over chunk scheduling on a dedicated server; `--mode lead` measures the latter.
Results: `minecraft/local/unium-bench/<mode>/<setup>-<round>/` (git-ignored). Headless runs have no player, so
they measure Chunky throughput, tick times and terrain only; flights need the game.

While each run goes, `cpu-sampler.ps1` samples the server's CPU time and other Java processes', and `run.js` the whole
machine's load; `cpu.json` beside the results gives the server's CPU seconds during generation, chunks per CPU
second and the busy cores the server did not use. Wall-clock speed swung between about 30 and 50 chunks/s for the
same setup in the first batch (2026-12-03), in two clusters, which points at other work on the machine: chunks per
CPU second is the figure that load barely moves, and "others" says which runs were contended.

`compare.js` prints every run, chunks/s and chunks per CPU second per setup on the same land (unprofiled runs only)
with the change against `off`, and how many fingerprinted chunks match the first run on that land, with identical
sections by height band and identical heightmaps. Compare `off` against `off` before blaming Unium for a
difference: in the first batch no two runs matched in a single chunk, Unium or not.

## Slots and overlapped runs (since 2026-12-12)

Every run takes a headless slot through `tools/headless-test.js` (B-143) and waits its turn for one; with an 8 GB
heap the slots' memory rule wants 13.5 GB free, so a batch needs a machine with no other server up. `run.js` reads
the slot its run took (the "slot pack-N taken" line on stderr), takes that slot's server as its own in the sampler's
output (one entry per server, named by its `-Dfaetouched.slot` marker; a server without the marker counts as one
too), and writes `overlapped: true` into `cpu.json` when another server was seen while it generated. `compare.js`
marks such a run `!` and leaves it out of the means: it measured the machine, not the mod. Builds do not show as
servers: read "others" (busy cores the server did not use; 0.6-1.0 on a quiet machine, 1.4-3.5 in the 2026-12-03
batches) and judge a run above that yourself. A run that cannot tell its slot gets no CPU figure and keeps no
profile or region. Ask the author (or the session planning the day's work) for a quiet window before a batch:
at radius 384 a run takes about 1.7 minutes, plus a profiled square in round 1 with `--profile` (B-111's batches of
2026-12-13: 12 runs in 26 minutes, 16 in 31); ten runs at radius 512 took about 45 minutes (B-109).

## What a result can and cannot say

Launches of this pack land at random on one of a few speed levels (about 3.0, 3.6-4.3 and 5.0-5.5 chunks per CPU
second), from the order Lithostitched tests biome injector conditions in, drawn anew at every launch
(`reference/research/unium/two-clusters.md`). Three runs a setup cannot separate a mod's effect from the draw:
on 2026-12-12 all three runs without Unium came out at the slow level and two of three with Unium 2.0.1 did not,
which reads as +42% and may be the draw, a real gain or both: a run's level is known only from its own speed, so
the runs cannot say. Until that order is fixed, use eight or more launches a setup. Results so far: `knowledge/technical/mods/performance/unium.md`.

`diag/` holds an analyst's diagnostic scripts from 2026-12-03 (region and feature-dump comparers, JFR and spark
readers). `diag/diag-run.js` predates the slots and refuses to run until ported; `diag/watch-server.ps1` needs `-Slot`.
