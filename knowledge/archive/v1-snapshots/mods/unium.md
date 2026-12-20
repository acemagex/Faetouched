---
type: Mod
title: Unium
description: World loading and chunk generation performance mod; next to C2ME it runs as C2ME's companion in single player and takes over chunk scheduling on a dedicated server.
resource: https://www.curseforge.com/minecraft/mc-mods/unium
tags: [performance, optimization]
mods: { unium: "2.1" }
integrates: [c2me, chunky, modernfix, balm, lithium, sodium, journeymap]
testpack: full
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:59Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/unium-neoforge-1.21.1-2.0.1.jar
    title: "The installed jar. Claims marked [^jar] were read on 2026-12-03 from the 1.1 jar (unium-neo-1.21.1-1.1.jar, since replaced: neoforge.mods.toml, unium.mixins.json, Companion and ChunkyInFlight with javap -c, a string search for ModernFix) and describe 1.1 unless the 2.0.1 section repeats them"
  - id: jar201
    resource: ../../reference/research/unium/2.0.1-neoforge-jar.md
    title: The 2.0.1 jar read on 2026-12-12 (a researcher; unium.mixins.json, Companion, Config and other classes with javap, each claim marked bytecode or inferred)
  - id: check201
    resource: ../../tools/headless-test.js
    title: Headless run 2026-12-13T045755Z-pack-1 (test tier, flat, test module H1) with 2.0.1, its report and console log
  - id: bench201
    resource: ../../prototypes/unium-bench/README.md
    title: The benchmark's ten runs with 2.0.1 on 2026-12-12 (results git-ignored in minecraft/local/unium-bench/v201-companion and v201-lead)
  - id: source
    resource: https://github.com/Hxtomi/unium-src
    title: Public source, its only commit f608c1d "Unium 2.0.1 (Forge 1.20.1)", README and Companion.java, cloned 2026-12-03 into reference/source/unium
  - id: config
    resource: ../../minecraft/config/unium-common.toml
    title: The default config the mod wrote on first launch, 2026-12-03
  - id: log
    resource: ../../minecraft/logs/latest.log
    title: The author's first launch with Unium, 2026-12-03 16:12-16:24 local
  - id: headless
    resource: ../../prototypes/unium-bench/run.js
    title: Headless smoke runs of 2026-12-03 (one in lead mode, one with -Dunium.leadOnServer=false), their server logs
---

# What it adds

By Norevy (`authors` in its `neoforge.mods.toml`); "A powerful performance mod that accelerates world loading and chunk generation". It is the renamed Yuna Boost: it declares `yunaboost` incompatible.[^jar] Licence PolyForm Shield 1.0.0 (source-available; modpacks may include it).[^jar][^source] Everything is mixins (128 in the public source) plus its own worker pool; it adds no blocks, items or other registry entries, and the jar holds no `data/` or `assets/`, so the dumps don't change.[^jar]

**Two modes next to C2ME** (the important part for this pack). One of the two mods must schedule chunks:[^jar][^source]

- **Companion** (C2ME keeps chunk scheduling and generation order; Unium adds only "exact shortcuts in code C2ME leaves alone": fast biome zoom, a flattened climate search tree, beardifiers that answer zero at once, single-value chunk sections saved without repacking, cached game rules and vanilla registries, and similar). This is the mode in **single player**: the author's first launch logged "client with C2ME: C2ME keeps the chunk scheduling of the integrated server, Unium runs as its companion".[^log] `-Dunium.leadInClient=true` would make it lead there too (1.1 only: 2.0.1 dropped that switch).
- **Lead** (Unium schedules: its own `Unium-Worker` pool runs surface, carvers, structure starts and features off vanilla's serial lane, in nearest-first priority, and it leaves out C2ME's chunk system, no-tick view distance, enhanced autosave and mid-tick task mixins). In 1.1 this is the **dedicated server's default** when the C2ME version is one it tested; the jar lists exactly the pack's `0.4.0-alpha.0.124+1.21.1`. `-Dunium.leadOnServer=false` keeps the companion mode there.[^jar] (The public 1.20.1 source has the opposite server default: lead only with `-Dunium.leadOnServer=true`.[^source])

**ModernFix** (enabled in the pack) has code of its own in the jar: `ProtoDropMap` changes ModernFix's proto-chunk drop map (`mfix$protoChunksToDrop`, logging "ModernFix proto-chunk drop map no longer shrinks"), `UnloadPacing` reports ModernFix's drop loop idling, and `SkyCells` and `BiomeZoomGrid` check for ModernFix's classes; the lead-mode start summary counts "ModernFix drop maps adjusted". Its other mod-specific hooks (Lost Cities, Zeta, Integrated API) are for mods outside the pack.[^jar][^headless]

In lead mode on the pack's headless server, features stayed serial: "another mod keeps mutable state on the generator (ChunkGenerator.wover_configuredWorldPreset)", Wover being BetterX's library under BetterEnd and BetterNether.[^headless]

**Config** (`config/unium-common.toml`, every switch back to vanilla, applied after a restart): `[general]` Chunky's chunks in flight (`chunkyInFlight = 200`, Chunky's own default 50), player ticket slots, prefetch while flying (off); `[worldgen]` the off-lane steps, priority pool, sky cells, stronghold ring shortcut, lock-free jigsaws and vanilla structures, layer and column caches, fast biome search; `[compat]` Lost Cities, game-rule cache, vanilla lookup cache.[^config] Most `[worldgen]` switches belong to the lead mode, so in single player they do nothing. So does `chunkyInFlight`: the jar's `ChunkyInFlight` sets Chunky's `chunky.maxWorkingCount` system property and logs "Chunky works on up to {} chunks at once"; the lead-mode server's start summary reported "Chunky in flight 200", while neither the author's single-player log nor the companion-mode server log has the line or the count.[^jar][^log][^headless]

**Source against the jar:** the public repository holds the Forge 1.20.1 build (2.0.1) only; the installed NeoForge 1.21.1 build (1.1) has no published source. The two share most mixin names (the jar's `unium.mixins.json`), but not all, and the server default above differs, so a claim from the source is checked against the jar's classes before it is recorded here.[^jar][^source]

# 2.0.1 (installed since 2026-12-12)

Everything above this heading describes 1.1 except where repeated here. Read from the 2.0.1 jar, with the benchmark's full-pack server logs where a run is cited:[^jar201]

- **It is the 2.0 feature set on NeoForge.** 118 mixins (103 common, 15 client) against 1.1's 78; 46 added since 1.1, 6 removed. 29 of the 1.20.1 source's 128 are absent, several of them 1.20.1-only (Forge's handshake, Quark, Aether Redux, Xenon, Moog's, Wroughtnaut).
- **Its companion set beside C2ME has 51 names** (1.1: 21; the 1.20.1 source also has 51, of which 41 are the same): distant terrain previews (`distantPreviews`), flight without waiting on chunks (`flightNoWait`, with a hook for Lithium), the climate memo and tag-key lookups (both switched by JVM properties, `unium.climateMemo` and `unium.fastTags`, not by config keys; the memo is live in this pack, 1,715,968 samples answered from memory in a headless start of 2026-12-16, `minecraft/local/unium-bench/b111-climate-stats/on-stats-1/unium.log`, [the notes](../../reference/research/unium/speed-additions.md), "The climate point"; measured 2026-12-16 on the benchmark square, with a counting probe in: a biome lookup in the surface step takes 13.5 and 14.3 microseconds with it and 48.0 with it off, one run, "A2 counted again with Unium in"), a wait counter (no switch). Not all 51 apply in this pack: the hooks for Farsight, Xaero's, FTB Chunks, Bobby, Zeta and Integrated API need those mods, which the pack lacks; `ClimateRTreeVerifyMixin` is opt-in; and `FlywheelPageBoundsMixin` is pinned to Flywheel 1.0.4 while Create 6.0.10 bundles 1.0.6. A companion-mode server of the full pack logged "server started: no feature switched off after an error, all companion hooks in place" (run 2026-12-13T052824Z-pack-1).[^bench201]
- **Compat code for mods the pack runs:** Balm (`BalmConfigMixin`), Lithium, Sodium and JourneyMap, besides C2ME, Chunky and ModernFix.
- **Previews beside C2ME use the heights-only tier** (`SharpTerrain`); the accurate tier (`RawTerrain`, `exactPreviews`) runs only when Unium is not C2ME's companion, so on a leading dedicated server. The jar reads C2ME's original noise router (`c2me$getOriginalNoiseRouter`), and has its own gated hooks for Sodium and JourneyMap (in the pack) and for Xaero's, FTB Chunks and Bobby (not in it); nothing for Iris. Previews need Unium on the client too.
- **Modes:** a dedicated server leads by default when C2ME is exactly `0.4.0-alpha.0.124+1.21.1` (the pack's), and `-Dunium.leadOnServer=false` keeps it C2ME's companion, as in 1.1; Distant Horizons (disabled in the pack) would stop it leading. **A client can no longer be made to lead:** 2.0.1 dropped 1.1's `-Dunium.leadInClient` (and `leadWithDistantHorizons`, `distantHorizonsMode`, `companionLead`); on a client it is always the companion.
- **Config:** 23 keys (7 general, 13 worldgen, 3 compat); new are `distantPreviews`, `exactPreviews` and `flightNoWait`, all true by default. The file in git is 2.0.1's since 2026-12-12 (the game rewrote it on the author's first launch); the benchmark runs of that night still started from 1.1's 20-key file, which NeoForge corrected at load to the same defaults.
- **New diagnostic:** `StallWatch` logs long server-thread waits (1.1 already had `HeapGuard`).
- **Features still stay serial when it schedules chunks:** a test-tier server (no C2ME there, so Unium runs its own engine) logged "FEATURES stays serial ... (ChunkGenerator.wover_configuredWorldPreset)" for the overworld and the flat generator, as 1.1 did.[^check201]
- **First check (2026-12-12):** that test-tier server started in 105 s with no mod loading error, logged "server started: no feature switched off after an error, all hooks in place", passed test module H1 and stopped cleanly.[^check201] The test tier leaves C2ME out, so a test-tier run exercises Unium's own engine, not the companion mode single player gets.
- **Not measured:** previews and flight in game (headless runs have no player; `/biome bench` in game flies one), and whether terrain stays exact (the pack's own ores differ per launch).

## Measured with 2.0.1 (B-109, 2026-12-12)

The same benchmark as for 1.1 below (the 4,225-chunk square, seed, full tier with C2ME loaded in every run, 8 GB heap), in a quiet window the author gave it; ten runs, none beside another headless server.[^bench201]

| Setup | Chunks per CPU second, by run | Chunks/s, by run | Average tick |
|---|---|---|---|
| Without Unium | 2.98, 2.97, 3.00 | 30.1, 29.5, 29.5 | about 1 ms |
| 2.0.1 as C2ME's companion (single player's mode) | 4.29, 2.99, 5.47 | 50.8, 31.7, 56.8 | about 1 ms |
| 2.0.1 leading (a dedicated server's default) | 4.33, 5.45 | 24.5, 18.3 | 2.2 and 23.0 ms |
| 2.0.1 leading, without its Chunky boost | 2.36, 3.28 | 6.1, 12.1 | 40.7 and 25.8 ms |

- **Companion mode: these runs cannot tell whether 2.0.1 gains anything.** The means differ by 42% per CPU second, but launches of this pack land at random on one of a few speed levels (about 3.0, 3.6-4.3 and 5.0-5.5 chunks per CPU second; Lithostitched tests biome injector conditions in a per-launch order, [the assessment](/archive/proposals/unium-port.md) "Paused"), and a run's level is known only from its own speed, so a faster run with Unium cannot be told from a lucky draw. What the runs do show: all three without Unium came out at 2.97-3.00, one of three with 2.0.1 came out the same (2.99) and two higher (4.29, 5.47), and 1.1's batches reached every one of these levels with and without Unium. A real gain is possible: 2.0.1 adds the climate memo and tag-key lookups to the companion set, on by default, and they act on biome lookups, the pack's largest cost. Settling it takes eight or more launches a setup, or the order fixed first (B-111), which removes the draw. That fix is in the pack since 2026-12-16 (Faetouched Fixes 1.10.0) and gains 72% per CPU second with Unium in, with a small spread (sd 0.23 on 5.48 over eight launches; `reference/research/unium/speed-additions.md`, "Batch 4"); what Unium itself gains on top of it has not been measured.
- **Lead mode still delivers chunks slower than not leading.** 18-25 chunks a second against about 30 without Unium, 6-12 without its Chunky boost, with average ticks up to 40 ms: it uses far fewer cores (the machine was 20-39% busy against about 70%). Of its CPU per chunk, 3.28, 4.33 and 5.45 sit on levels runs without Unium also reach, while the slowest run's 2.36 (696 s, a 40.7 ms average tick) is below every run without Unium on record (the lowest of those is 2.72, an instrumented diagnostic run, and 2.92 among the benchmark batches): one run, so not settled, and two runs a setup say nothing firmer. Against 1.1's lead mode: no run stalled as 1.1's worst did (5.2 chunks/s with stalls of a minute and more), and the best is a little higher (24.5 against 21.2). **`-Dunium.leadOnServer=false` stays the advice for a dedicated server of this pack.**
- One `off` run (round 1) overlapped another session's Gradle builds (4.5 other busy cores against 0.6-1.0 in the rest); its CPU per chunk matches the other two, so it is kept.
- Every run ended with the tool's exit 1 for an ID of the suite's test files that does not resolve (`stint:recall`), not for anything of Unium's.

# Role in the pack

Added by the author on 2026-12-03 for chunk generation speed (slow generation in new land: [Now](/now.md) "Next" item 10). Whether it helps is measured by B-109: `/biome bench` in game and a controlled headless A/B ([Unium benchmark](../../prototypes/unium-bench/README.md)).

# Measured (B-109, 2026-12-03)

**The figures below are for Unium 1.1.** The author updated the mod to 2.0.1 on 2026-12-12 (`unium-neoforge-1.21.1-2.0.1.jar`, from CurseForge) and asked for the measurement again: "I have updated unium; have whatever session did the profiling before do it again, since in theory this version is the big deal. We can leave it in the test tiers unless it causes problems" That measurement is "Measured with 2.0.1" above; this section stays as the 1.1 record.

Headless, the same 4,225-chunk square and seed, a fresh world each run ([the benchmark](../../prototypes/unium-bench/README.md)):

- **Companion mode (what single player gets): no measurable effect.** Four runs without Unium and four with: 37.9 against 37.5 chunks/s, 3.74 against 3.87 chunks per CPU second, 20 TPS both, while identical runs spread from 2.9 to 5.4 chunks per CPU second for reasons that have nothing to do with Unium.
- **Lead mode (a dedicated server's default): harmful here.** 5.2 and 21.2 chunks/s (12.1 and 16.8 without its Chunky boost) against 31-48 without Unium. The slowest run (5.2) sat at 0 chunks/s for minutes at a time with an average tick of 45.9 ms; the other three averaged 2.4, 13.2 and 24.4 ms, against about 1 ms without Unium. A dedicated server of this pack should run with `-Dunium.leadOnServer=false`.
- What 2.0 would add in companion mode, and the port: [the assessment](/archive/proposals/unium-port.md) (B-110).

# Test pack

`full`: performance only, no content, blocks or recipes.

# Open questions

- **In the author's game (2026-12-13, 2.0.1):** "Unium works and feels smooth. It pre-generates the terrain ahead of the player. The big problem is that it doesn't pre-gen dynamic trees, which are a large portion of the terrain. Can we patch that easily?" So flight and the distant terrain work for him, and the distant terrain shows no Dynamic Trees. Why, and whether a fix of ours is small (a setting, a data file, or a mixin in Faetouched Fixes; Unium's own jar is not changed), was asked of the Unium session the same evening. Its reading of the two jars (`reference/research/unium/unium-dynamic-trees.md`; nothing was run): real chunks arrive with their trees, and it is Unium's distant preview that lacks them. The preview sketches crowns from each biome's vanilla tree features, which Dynamic Trees removes, and otherwise learns them from real chunks, only once leaves top 18% of the columns it has looked at. No setting or data file changes that; one mixin of ours in Faetouched Fixes could seed or loosen it, which would give blob crowns and never Dynamic Trees' shapes. Unconfirmed until the author looks at far ground after standing in a Dynamic Trees forest for a minute. **Since then (B-230, 2026-12-17):** measured headless with Unium 2.1, Unium's own crowns in Dynamic Trees forests stand on real trees, on average, no more often than when compared with deliberately shifted land, and run short; Faetouched Fixes 1.12.0's `unium_dt_preview` draws Dynamic Trees' own trees instead, on the spots Dynamic Trees will grow them ([Faetouched Fixes](../../fixes/docs/index.md), "unium_dt_preview", with the figures).
- Flight and what the player sees while chunks arrive: smooth to the author's eye (2026-12-13, above), unmeasured in figures (headless runs have no player; `/biome bench` in game measures it).
- Whether its shortcuts keep terrain exact here cannot be tested yet: two launches of the same seed already differ in ores without Unium ([the assessment](/archive/proposals/unium-port.md)).
- Why lead mode stalls here: 1.1 has no stall watch, and no code found explains 0 chunks/s; the Wover field only explains the serial features.

[^jar]: The 1.1 jar, read 2026-12-03 (since replaced by 2.0.1).
[^jar201]: The 2.0.1 jar, read 2026-12-12: `reference/research/unium/2.0.1-neoforge-jar.md`.
[^check201]: Headless run 2026-12-13T045755Z-pack-1, 2026-12-12 local.
[^bench201]: `node prototypes/unium-bench/compare.js minecraft/local/unium-bench/v201-companion` and `v201-lead` (git-ignored results), runs of 2026-12-13 05:20-06:05 UTC.
[^source]: Public source (Forge 1.20.1, 2.0.1), cloned 2026-12-03.
[^config]: `minecraft/config/unium-common.toml` as first written, 2026-12-03.
[^log]: The author's game log, 2026-12-03.
[^headless]: Headless smoke run's server log, 2026-12-03.
