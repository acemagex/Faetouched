---
type: Proposal
title: Unium 2.0 on NeoForge 1.21.1, and what would speed up this pack's chunk generation
description: The assessment for B-110. Unium 1.1 does nothing measurable in single player and 2.0's gain there is previews and flight, not chunks per second; the pack's own biome lookups are 65-70% of worldgen worker time, so the speed additions and the port are two separate pieces of work.
tags: [performance, worldgen, unium, port]
status: draft
verdict: adopted
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:10Z }
mods: { unium: "2.1", c2me: "0.4.0-alpha.0.124+1.21.1", lithostitched: "1.8.1", streamsreflowing: "2.17.5" }
sources:
  - id: bench
    resource: ../../../prototypes/unium-bench/README.md
    title: The headless benchmark (B-109) and its three batches of 2026-12-03, results in minecraft/local/unium-bench/ (git-ignored)
  - id: maps
    resource: ../../../reference/research/unium/2.0-map-B1-core.md
    title: Four maps of Unium 2.0's source against the 1.1 jar (2.0-map-A-worldgen, -B1-core, -B2-locks-io, -C-previews-flight), 2026-12-03
  - id: survey
    resource: ../../../reference/research/unium/port-survey.md
    title: Port survey, all 128 hooks checked against 1.21.1 with javap, work packages and risks, 2026-12-03
  - id: profiles
    resource: ../../../tools/spark-report.js
    title: Two spark profiles of 2026-12-03, read by thread with this tool; the profiles themselves are git-ignored results (the .sparkprofile files in minecraft/local/unium-bench/companion2/off-1 and on-1, the profiled second squares)
---

# Verdict

Adopted by the author on 2026-12-03, with these calls:

- **The speed additions start now** (A1 to A3: B-111, in Faetouched Fixes).
- **The port is built before Norevy is asked** ("If we duplicate work, he can yoink what we do better, and I don't want to wait"), **at full size** (every work package below, the lead engine and the adapters included), **in a repository of its own** (`unium-port/` in this folder, git-ignored here). Question 1's recommendation to write first is declined.
- **Nothing is written to Streams Reflowing's developer** (A8 dropped: "Given the license, I don't expect they're interested"). Optimizing around Streams Reflowing comes last, "with hooks and what not around the restriction", as far as its licence leaves room.
- Not answered, so unchanged: A6 and A7 (Streams Reflowing's settings stay as they are, `fastChunkLoading=false` still under test), and whether the notes drawn from its decompile are kept (they stay out of git, untouched).

# The port dropped, the Lithostitched fix resumed (2026-12-12)

The author updated Unium to its own 2.0.1 for NeoForge 1.21.1 and had it measured ([Unium](/mods/unium.md)): it is the 2.0 feature set this port was building, three runs a side could not tell whether it gains anything as C2ME's companion, and lead mode still delivers chunks slower than not leading. His calls of 2026-12-12: **"Drop the port"** (B-110 closed; `unium-port/` stays on disk as it stopped, never run or pushed; "The port" below is history), and **"start an appropriate session to work on the lithostitched problem. We'll add it to Faetouched Fixes"** (B-111 resumed, narrowed to Lithostitched: the parameter-order fix and A1's two fixes). The rest of "Paused" below still describes what is parked.

Later the same day, asked what else was worth developing, he called:

- **A3 (the surface step's biome reads) starts too**, "with the re-profiling, when the cpu is available": after the Lithostitched fixes are measured, on the same branch.
- **A2 (the biome cache) is decided after the re-profile that follows the Lithostitched fixes** ("we decide on A2 after lithostitched re-profiling"): the profile comes to him with an opinion, and nothing of A2 is built before.
- **A5 (ores differing per launch) is set aside:** "Since we're building our own ore vein system I'm not worried about the differing problem til it is more complete".
- **A test of a pinned heap is queued** (`-Xms` equal to `-Xmx`; the analyst saw the collector's concurrent marking cost about 1.3 cores in every launch, unverified): two setups in the next timed batch.

**His calls of 2026-12-16, on the measured results:**

- **A3 stays parked** (it was not exact: 14 mismatches in 144,097 lookups).
- **A2: count first.** One run that changes no answer counts how often a biome lookup repeats; he decides on the cache from that (he dropped it the same day, below).
- **Reusing the climate point** (sampled twice per biome lookup; up to about 15% of worldgen worker time by the profile, an estimate) **is to be tried, after the order fix is in.** Looked into the same day and not built: Unium 2.0.1, which his pack runs and the benchmark leaves out, already does exactly this (1,715,968 samples answered from memory in one short headless start, `minecraft/local/unium-bench/b111-climate-stats/on-stats-1/unium.log`; [the notes](../../../reference/research/unium/speed-additions.md), "The climate point"). The 15% was the benchmark's share, not his game's.
- **A2 is counted again with Unium in, and the order fix is timed with Unium in** (his answer to both open questions: "Recount with Unium on, and test the order fix with Unium on."). Every B-111 figure before that is from a pack without Unium. The new count (2026-12-16) found the same repeats (90.6% of the surface step's lookups), but put A2 at about 1.5-2% of the server's CPU at most (inferred from measured lookup times, since Unium's climate memo makes each lookup cheap; [the notes](../../../reference/research/unium/speed-additions.md), "A2 counted again with Unium in"), and he dropped it the same day ("Skip the biome cache"); nothing of it was built. The order fix was timed the same evening, on his word: with Unium in it gives 72% more chunks per CPU second (95% interval 55% to 93%; eight headless launches a side; without Unium it was 42%, 17% to 80%; the notes, "Batch 4").
- **The pinned heap is to be tried in his game:** Prism's minimum memory set equal to its maximum (12,000 MB; the minimum was 512).
- **A1's two fixes stay out** ("Yes, leave them out"; `litho_density_memo`, `litho_cellular_cells`: exact, nothing measurable on top of the order fix), parked on the code side like A3. He first asked whether they could cause trouble later. Read from their code: the memo's map answers only `computeIfAbsent`, so a mod that read it any other way would find it empty; the cells fix is a copy of Lithostitched's own sampling, to be compared again at each update. Both stand down at any Lithostitched version but 1.8.1.

# Paused (2026-12-03)

The author paused all of this on the evening of 2026-12-03 to keep usage for the systems suite, "to get back to
in the near future". Where it stands, and how to pick it up:

- **Found since the assessment** (an analyst, `reference/research/unium/two-clusters.md` on `task/B-109`, commit
  `10767e3e9`, unreviewed): the per-launch speed levels (A4) come from Lithostitched 1.8.1's `ParameterMap`, which
  tests each biome injector's parameters in `HashMap` order, drawn anew at every launch; when an expensive density
  function comes first, every biome lookup pays for it across the 104 pool injectors (25.6% against 5.8% of worker
  samples in the re-hashing, in a slow and a fast launch). The fix, a fixed order with climate parameters first, is
  the first speed addition. Not yet built or measured.
- **The ores (A5) are still open.** Two launches with identical feature order (dumps `d3`, `d4` in
  `minecraft/local/unium-bench/diag/`) still differ in 4.4% of blocks, evenly across each chunk, so feature
  numbering is not the cause, though it does vary a little between some launches (a few Regions Unexplored biomes
  change places in the order: `d2` against `d3`). Next suspects: parallel feature placement, an unseeded random.
- **B-111, the speed additions:** `task/B-111` in `.tasks/B-111`, stopped mid-work; its state and next steps are in
  `prototypes/unium-bench/B-111-RESUME.md` on that branch. It also carries two tool fixes for `tools/headless-test.js`
  (refusing while a server runs; the recipe-ID check honouring `ignoreIds`), neither merged: until then, check by
  hand that no `java.exe` with `nogui` runs before a headless run.
- **B-110, the port:** its own repository `unium-port/` (git-ignored here), branch `neoforge-1.21.1`, work package 0a
  under way; its state is in `unium-port/PORT.md`. Never pushed.
- **Kept, not in git:** `.tasks/B-109/reference/research/unium/streams-reflowing-assessment.md` (held out on
  purpose; removing the task folder would lose it), the benchmark results under `minecraft/local/unium-bench/`,
  the decompile `reference/source/unium-1.1-decompiled/`.
- **To resume:** read this section, the two resume files and the analyst's note; start build sessions on Opus at
  xhigh effort (`.claude/routing-policy.md`); ask the systems suite's session for a quiet machine before any
  benchmark; `task/B-109` has one unreviewed commit (the analyst's note and scripts) to review and merge.

# The question

The author added Unium 1.1 (2026-12-03), asked whether it works, and then decided to port its 2.0 (public only for
Forge 1.20.1) to NeoForge 1.21.1 with additions for this pack, expecting Streams Reflowing to be the big win
(B-110). This is the assessment asked for before building: what the measurements and the source say, a menu of
additions to cut, and the port as work packages. Nothing here is built.

# What was found

**Unium 1.1 makes no measurable difference in single player.** Next to C2ME it runs as "C2ME's companion": 21
small exact shortcuts, none of its scheduler, parallel steps, locks or saving.[^maps] Eight timed headless runs of
one 4,225-chunk square, same seed: 3.74 chunks per CPU second without it, 3.87 with it, while identical runs spread
from 2.9 to 5.4.[^bench] In lead mode (a dedicated server's default in 1.1) it stalled generation here: 5 and 21
chunks/s against 31-48 without it.[^bench]

**2.0's gain over 1.1 in companion mode is what the player sees, not chunks per second.** It applies 51 mixins
there against 1.1's 21: 14 for distant terrain previews, 8 for flight without waiting on chunks, 3 lookups (a
climate memo, tag checks), 2 fixes for other mods, 2 for log and network hygiene and 1 counter. Its new worldgen
maths is not applied whenever C2ME is present.[^maps]

**The pack's own biome lookups are the cost.** In both profiles a noise-biome lookup is on the stack for 65-70% of
C2ME worker time (about 19% in the profile of 2026-11-19): the SURFACE step through Oh The Biomes We've Gone's
extension asking for biomes position by position (31-34% of worker time), the BIOMES step (25-29%), and inside
them Lithostitched's cellular density function (20-34%), reached from the pack's own `faetouched:cave_zone/pick`
and the pool functions in injector conditions, added with the cave zones on 2026-11-21.[^profiles]

**Streams Reflowing is 7-9% of worldgen thread time in these runs**, plus workers blocked on it for 1-2% of their
capacity; removing it would save about 9-11%.[^profiles] Those figures are modelled from the profiles. The direct
runs came out higher and settle nothing: with streams and lakes off, 20.8% more chunks per CPU second than the
baseline, and 11.5% more with its cheaper settings, on two runs each, where one setting's own two runs differ by
more than that (2.92 and 5.04 with streams off).[^bench] These are headless squares with no player: its share in
flight on 2.17.5 is unmeasured. It is closed source, and its jar carries a notice refusing any decompiling or
analysis of its code, so nothing here rests on its internals and no hook into it is proposed.

**Every launch runs at its own speed, and the same seed never gives the same ores.** Runs sit at about 3.0, 3.6
or 5.0 chunks per CPU second from their first ten seconds, in every setup.[^bench] Between two launches biomes and
terrain shape match while 11-16% of blocks below Y 64 differ, all ore and blob features. Causes: under
investigation (an analyst with the benchmark, 2026-12-03); the cellular function's time doubles between a fast
and a slow profile on the same call paths.[^profiles]

# The menu: additions for this pack

Shares are of C2ME worker time in the profiled runs; they overlap (the same lookups), so they do not add up, and
spark's overhead inflates them, and not always alike (B-111 found that in some launches it inflated Lithostitched's record
hashing far beyond its timed cost, which a whole launch shows as about 1.9x its timed length under the profiler
against about 1.4x for the others: `reference/research/unium/speed-additions.md`, A1's "Runs"). Each needs its own benchmark rounds (four or more per setup, by
chunks per CPU second and by profile seconds, because of the per-launch levels).

| # | Addition | Reaches | Exact? | Where it would live | Size |
|---|---|---|---|---|---|
| A1 | **The cellular functions in injector conditions** (the cave-zone picker `cave_zone/pick` and the pool functions `pool/cell` and `pool/dist`) evaluated once per lookup, not once per condition, and their cells memoised | 20-34% for the three together; the split between them is not measured | Yes | The pack's datapack first (restructure the conditions); a small hook on Lithostitched (MIT) if the data cannot | S-M |
| A2 | **Dropped by the author, 2026-12-16.** Exact noise-biome cache shared across threads (quart position to biome, with a verify mode) | counted 2026-12-16 (B-111): 90.6% of the surface step's lookups repeat, 12.8% of all; at most about 7-8% of the server's CPU without Unium and about 1.5-2% with it, and a small table for each thread gets nearly all of it (`reference/research/unium/speed-additions.md`, "A2") | As exact as the game: at 31 positions of 115,142 the source itself gave two answers, probably where two biomes are equally close | Our mod (Unium has nothing like it) | M |
| A3 | **Surface step reads the chunk's stored biomes** instead of asking the biome source again | 31-34% | No (B-111, 2026-12-13: 14 mismatches in 144,097 lookups at vanilla coastal borders; `reference/research/unium/speed-additions.md`, "A3") | A compat hook (Faetouched Fixes or the port) | S-M |
| A4 | **Whatever sets a launch's speed level** | fast launches need about 40% less CPU | n/a | Depends on the cause (a JVM flag, a hook, a datapack change) | unknown |
| A5 | **Feature order that repeats per seed** (the ores) | correctness, and a fair benchmark | n/a | Depends on the cause | unknown |
| A6 | Streams Reflowing's cheaper settings (`terrainAccuracyLevel=LOW`, `adaptiveGridRead=false`) | about 2% | No: streams come out different | Config | S |
| A7 | Streams Reflowing `fastChunkLoading=true` | at most the 1-2% of worker capacity the profiles show blocked | Untested | Config; it is the setting under test for the protocol errors (the author's call, 2026-11-22) | S |
| A8 | A write-up for Streams Reflowing's developer from logs and profiles only (its share of worldgen time, workers blocked on it, its plans differing in one run of eight) | unknown; bounded by its 9-11% | n/a | A message from the author | S |

**Recommendation (2026-12-03, since overtaken: the order fix came first and is in; A1 and A3 are parked and A2 is dropped, see the calls above):** A1, A2 and A3 first, with A4 and A5 as soon as their cause is known. None of them needs the
port: they can ship in Faetouched Fixes (the pack's own compat mod, [decision 0017](/decisions/0017-faetouched-fixes.md))
or as a small module that later folds into the port, and they are where the chunks per second are. A6 and A7 are
the author's taste and risk calls. Streams Reflowing is not the big win the author expected, on this evidence.

# The port

From the survey:[^survey] build from the 2.0 source, with the decompiled 1.1 as the reference for each hook and
1.1's twelve 1.21.1-only files carried over. Of 128 mixins: 94 copy with renames, 19 adapt, 5 redesign, 10 drop.

| WP | Contents | Size | Gives this pack |
|---|---|---|---|
| 0a | Build project, all 88 classes compiling on 1.21.1, accessors | L | A base |
| 0b | 1.1 parity: its 21 companion mixins, checked against 1.1's own counters and terrain fingerprints | M | 1.1's behaviour from readable source |
| 1 | Climate memo, tag checks, log hygiene | S | A small broad gain |
| 2 | Flight without waits | M | Smoother fast flight in new land |
| 3a | Preview probe: which preview tier runs under C2ME's density compiler, and how accurate | S | The go or stop for previews |
| 3, 4 | Previews, server and client | L + M | Terrain visible ahead of generation, if 3a says go |
| 5 | Worldgen maths that runs only without C2ME | M | Nothing next to C2ME; for Unium's author |
| 6 | The lead engine | L + L | Nothing in single player; optional, last |
| 7 | Adapters for mods outside the pack | S each | Nothing; for Unium's author |

0b, 1, 2 and 3a can be built in parallel once 0a exists. **Recommendation:** 0a, 0b, 1, 2 and 3a; decide 3 and 4
on the probe; leave 5, 6 and 7 to Unium's author unless they ask.

**Risks**, most serious first:[^survey] (1) Unium's licence (PolyForm Shield 1.0.0) allows changes and sharing but
no competing product, free ones included, and Unium's README lists 2.0 for NeoForge 1.21.1 as planned. On the
survey's reading (an inference, not legal advice), using the port here and handing it to its author (Norevy) is
within the licence, while the friends' tester pack or a public download may not be.
(2) Previews may be coarse here: with C2ME's density compiler on, the accurate tier may give up. (3) The 1.1
decompile does not recompile as it stands, so it is a reference, not a base.

# How it serves the pillars

Exploration that keeps up with the player: chunk generation speed in new land is the author's standing complaint
([Now](/now.md), "Next" 10). The speed additions serve it directly; previews and flight change how exploring
feels while chunks arrive.

# Rough cost

Additions A1-A3: about three build sessions with benchmark rounds between them. The port's recommended packages:
one large session (0a), then four in parallel, then the previews decision. Each package is reviewed and verified on
the headless server; flight and previews need the author's eyes in game.

# Questions for the author

1. **Write to Norevy before building the port?** To ask whether a port is welcome, whether 2.0 for 1.21.1 is
   under way, whether they would share 1.1's source (which removes risk 3), and whether the tester pack may carry
   the port. Recommended: yes, and start the speed additions meanwhile, since they do not depend on the answer.
2. **Which additions (A1-A8)?**
3. **Which port packages?** And is the port still wanted at its full size, given that its gain here is previews
   and flight?
4. **Where the port lives:** a new top-level folder in this repository (like `fixes/`), with Unium's source
   imported as its first commit so the port reads as a diff, or a repository of its own.
5. **Streams Reflowing:** its notice refuses analysis of its code. A decompile was made for this assessment before
   the notice was seen and has been removed; the notes drawn from it are held out of git. Keep or discard them,
   and write to its developer (A8) or not?
6. **`fastChunkLoading=true`** (A7): end the protocol-error test, or leave it?

[^bench]: `node prototypes/unium-bench/compare.js` over `minecraft/local/unium-bench/companion`, `lead`, `companion2` and `sr`, 2026-12-03.
[^maps]: The four 2.0 maps in `reference/research/unium/`, 2026-12-03.
[^survey]: `reference/research/unium/port-survey.md`, 2026-12-03.
[^profiles]: spark profiles of the profiled squares of `companion2/off-1` and `on-1`, 2026-12-03, by thread.
