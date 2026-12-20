# How GTNH got its performance (research, 2026-11-23)

The author's question: how did the GregTech: New Horizons team get so much performance out of a 1.7.10 pack, especially beyond installing other people's mods? Two researchers read the GTNewHorizons GitHub org (PRs, source, pack configs at `master`, 2026-11-23), the GTNH-Dev-Doc repo and wiki.gtnewhorizons.com. Every figure below is self-reported in a GTNH PR; none was re-measured. Written by claude-code/claude-opus-5-5.

## The short answer

It's mostly not clever config. In rough order of impact:

1. **A modern JVM.** Their own mod lwjgl3ify (with RetroFuturaBootstrap) lets 1.7.10 run on Java 17 to 26. The wiki: "the best performance gains are from switching to Java 17-21, not by tweaking Java 8"; Java 25 with `-XX:+UseCompactObjectHeaders` is recommended. No GC flags on modern Java: Shenandoah was dropped from the server script because "the defaults also work fine" ([Installing and Migrating](https://wiki.gtnewhorizons.com/wiki/Installing_and_Migrating), [DreamAssemblerXXL #101](https://github.com/GTNewHorizons/DreamAssemblerXXL/pull/101)).
2. **They own the source of their big mods and fix them like ordinary software.** GT5-Unofficial, AE2, NEI, EnderIO, Railcraft, Forestry and Twilight Forest are all GTNH forks, so the fix for a laggy machine is a PR, not a config workaround.
3. **Fewer things tick, by design.** Machines check recipes on change instead of on a timer, idle tile entities take themselves off the tick list, and gameplay features (batch mode, parallels, mega machines) exist partly as anti-lag measures.
4. **Hodgepodge**, their in-house fix mod: hundreds of ASM and mixin patches to Forge, vanilla and closed-source mods, each behind a toggle.
5. **Angelica**, their renderer (a Sodium lineage port plus an Iris backport).
6. **Measurement culture:** before and after profiles on the same world, in nearly every performance PR.

## 1. Custom code (the biggest part)

### GregTech itself
- **Recipe lookup.** A trie keyed by ingredient plus recipe deduplication, backported from GregTech-Modern: startup "20min -> 1:05min", `findRecipeMatches` about 4x faster, about 20% off a stargate base's tick ([GT5 #6813](https://github.com/GTNewHorizons/GT5-Unofficial/pull/6813)). Skipping map setup for small branches saved about 70 MB ([#7929](https://github.com/GTNewHorizons/GT5-Unofficial/pull/7929)).
- **Event-driven recipe checks.** Multiblocks re-check only when hatch contents, output space or conditions change: "should do big things for lategame TPS" ([#6893](https://github.com/GTNewHorizons/GT5-Unofficial/pull/6893), [#7141](https://github.com/GTNewHorizons/GT5-Unofficial/pull/7141), [#7185](https://github.com/GTNewHorizons/GT5-Unofficial/pull/7185)).
- **Non-ticking tile entities.** `BaseMetaTileEntity.tryDisableTicking()` removes a machine from the tickable list unless it has covers ([source](https://github.com/GTNewHorizons/GT5-Unofficial/blob/master/src/main/java/gregtech/api/metatileentity/BaseMetaTileEntity.java)); hatches and mufflers 45 to 40 mspt ([#5900](https://github.com/GTNewHorizons/GT5-Unofficial/pull/5900)); wireless energy hatches, laser pipes (6 ms/tick for 20k pipes before), beam pipes ([#7409](https://github.com/GTNewHorizons/GT5-Unofficial/pull/7409), [#7682](https://github.com/GTNewHorizons/GT5-Unofficial/pull/7682), [#8802](https://github.com/GTNewHorizons/GT5-Unofficial/pull/8802)).
- **Power grids marked stale on change** instead of rebuilt on a timer, cables tick only when needed ([#8105](https://github.com/GTNewHorizons/GT5-Unofficial/pull/8105)).
- **Update floods.** A structure change used to visit "100k+" blocks through cables; now about 2k-8k ([#4865](https://github.com/GTNewHorizons/GT5-Unofficial/pull/4865)).
- **Spark-found offenders.** Mega Apiary queens stored as a count map: about 800 MB to 50 KB, spikes of 64-113 ms to 0.1 ms ([#8493](https://github.com/GTNewHorizons/GT5-Unofficial/pull/8493)); a large molecular assembler rescanning NBT patterns every second ([#8140](https://github.com/GTNewHorizons/GT5-Unofficial/pull/8140)); per-machine event registration 200x faster ([#4457](https://github.com/GTNewHorizons/GT5-Unofficial/pull/4457)).
- **Ores were tile entities.** Postea converts old tile-entity ores to plain blocks as chunks load ([Postea](https://github.com/GTNewHorizons/Postea/blob/master/README.md)).

### Hodgepodge ([repo](https://github.com/GTNewHorizons/Hodgepodge))
- Chunk generation on a time budget with deferred population; entity and random ticks can't trigger generation ([#784](https://github.com/GTNewHorizons/Hodgepodge/pull/784)). Worldgen 10-20% faster from allocation fixes ([#515](https://github.com/GTNewHorizons/Hodgepodge/pull/515)).
- Crops, fire, vines, liquids and pathfinding no longer load neighbouring chunks ([#778](https://github.com/GTNewHorizons/Hodgepodge/pull/778), [#787](https://github.com/GTNewHorizons/Hodgepodge/pull/787)).
- Faster chunk saving and unloading, pooled compression, unchanged files not rewritten ([#733](https://github.com/GTNewHorizons/Hodgepodge/pull/733), [#735](https://github.com/GTNewHorizons/Hodgepodge/pull/735), [#1008](https://github.com/GTNewHorizons/Hodgepodge/pull/1008)).
- Startup: one Forestry config caused 7 GB of allocations, now 30 ms ([#775](https://github.com/GTNewHorizons/Hodgepodge/pull/775)); event registration 1.9 s to 0.3 s ([#768](https://github.com/GTNewHorizons/Hodgepodge/pull/768)); an `Enum.values()` call made 1,060,000 times at boot started a sweep across 12 repos ([#763](https://github.com/GTNewHorizons/Hodgepodge/pull/763)).
- Memory: a leak campaign across 15+ repos (static references to old worlds), NBT map sizes cut (21 million tags at launch, 94% with 6 entries or fewer, [#630](https://github.com/GTNewHorizons/Hodgepodge/pull/630)).
- Built-in profiling switches (`-Dhodgepodge.logModTimes`, `logEventTimes`, `logConfigTimes`, `logEnumValues`), which is how the startup offenders were found.

### Other forks
- AE2: storage buses track changes with a full rebuild every 256 polls; grid traversal allocations down 97% ([#1596](https://github.com/GTNewHorizons/Applied-Energistics-2-Unofficial/pull/1596), [#1598](https://github.com/GTNewHorizons/Applied-Energistics-2-Unofficial/pull/1598)).
- NEI: recipe dump 1 hour to 1:20 ([#920](https://github.com/GTNewHorizons/NotEnoughItems/pull/920)).
- Twilight Forest: the portal check scanned every dropped item near players each second, able to drive TPS to 0 ([#18](https://github.com/GTNewHorizons/twilightforest/pull/18)).
- Angelica: terrain rebuilds down 85%, weather instancing +30% fps, a shader-transform cache 13 s to 2 s ([#2312](https://github.com/GTNewHorizons/Angelica/pull/2312), [#2127](https://github.com/GTNewHorizons/Angelica/pull/2127), [#2194](https://github.com/GTNewHorizons/Angelica/pull/2194)).

## 2. Scripts: MineTweaker moved into compiled Java

In 2023 they deleted all 93 MineTweaker scripts (2 MB of `.zs`, [modpack #13354](https://github.com/GTNewHorizons/GT-New-Horizons-Modpack/pull/13354)) and moved them into NewHorizonsCoreMod as 112 Java classes ([NHCM #575](https://github.com/GTNewHorizons/NewHorizonsCoreMod/pull/575)). The reason: 1.7.10 MineTweaker sends the script text to every joining client and re-runs all of it ([handler](https://github.com/GTNewHorizons/CraftTweaker/blob/master/src/main/java/minetweaker/mc1710/network/MineTweakerLoadScriptsHandler.java)), so it cost load time and login time. A commenter called it "one of the best improvements made to the pack speaking of loading times and server login times"; no number was published. Each script declares its mod dependencies and is skipped whole if one is missing, and the loader times every script ([ScriptLoader](https://github.com/GTNewHorizons/NewHorizonsCoreMod/blob/master/src/main/java/com/dreammaster/scripts/ScriptLoader.java)).

Afterwards: whole-recipe-map scans at load complete were deleted and replaced by generating the right recipes directly, each checked with a before-and-after recipe dump ([#7743](https://github.com/GTNewHorizons/GT5-Unofficial/pull/7743), [#7756](https://github.com/GTNewHorizons/GT5-Unofficial/pull/7756)). The recipe collision check runs only with `-Dgt.recipebuilder.recipe_collision_check=true` on test instances ([GTRecipeBuilder](https://github.com/GTNewHorizons/GT5-Unofficial/blob/master/src/main/java/gregtech/api/util/GTRecipeBuilder.java)).

## 3. Config and pack design

Fewer config changes than expected; many values are mod defaults. The ones that matter:
- **One ore system.** `disableVanillaOres=true`, and ore generation off in RTG, Forestry, EtFuturum, Thaumcraft and AE2. GT veins are seed-derived per 3x3-chunk grid with cached geometry, at most 5 queued chunks per worldgen pass ([GTWorldgenerator](https://github.com/GTNewHorizons/GT5-Unofficial/blob/master/src/main/java/gregtech/common/GTWorldgenerator.java)).
- **Targeted caps from profiling:** Forestry butterflies 1000 to 50 ([#2472](https://github.com/GTNewHorizons/GT-New-Horizons-Modpack/pull/2472)); Storage Drawers controllers 2048 to 50 drawers, range 12 to 4 ([#9049](https://github.com/GTNewHorizons/GT-New-Horizons-Modpack/pull/9049)); GT's AE2 stack watcher off, as `postChanges` took "over 50% of the total tick time" ([#26109](https://github.com/GTNewHorizons/GT-New-Horizons-Modpack/pull/26109)).
- **Chunk loading off by default and priced:** World Anchors uncraftable, timed Chunk Loader Coins instead, per-player caps and decay after 2 weeks of inactivity ([ServerUtilities](https://wiki.gtnewhorizons.com/wiki/ServerUtilities), [SU #81](https://github.com/GTNewHorizons/ServerUtilities/pull/81)).
- **Batch mode** was added as "only an anti-lag measure", cutting a 1-ticking processing array's tick time by 99% ([GT5 #1446](https://github.com/GTNewHorizons/GT5-Unofficial/pull/1446)).
- **Server policy:** 15 ms of load per endgame base on official servers, animal caps, ground items treated as lag ([Official Servers](https://wiki.gtnewhorizons.com/wiki/Official_Servers)); loading-screen tips teach players what lags.
- **Server scripts:** fixed `-Xms6G -Xmx6G`, no GC flags on Java 17+; ServerUtilities backports pause-when-empty and max-tick-time, and does async backups and pregeneration ([server assets](https://github.com/GTNewHorizons/DreamAssemblerXXL/tree/master/server_assets/forge)).

## 4. How they measure

[Measure a performance change](https://github.com/GTNewHorizons/GTNH-Dev-Doc/blob/master/src/content/docs/testing/measure-a-performance-change.md): JDK Flight Recorder with `method-timing` on the server tick, `/forge tps`, the same copied world for both builds, fixed warm-up and capture, at least three runs, and the worst tick as well as the mean. [Understand ticks and updates](https://github.com/GTNewHorizons/GTNH-Dev-Doc/blob/master/src/content/docs/minecraft-forge-internals/understand-ticks-and-updates.md): recompute caches only when inputs change, and give periodic work a stable per-instance offset so it doesn't all land on the same tick. PRs tick "tested in Fullpack"; changes run on a test server (Zeta) first.

A warning from their history: their threaded chunk saving corrupted worlds twice ([Hodgepodge #1018](https://github.com/GTNewHorizons/Hodgepodge/pull/1018), [#1002](https://github.com/GTNewHorizons/Hodgepodge/pull/1002)).

## What carries over to Faetouched

Already covered by installed mods (Sodium, Lithium, C2ME, ModernFix, FerriteCore): the renderer, threaded chunk work, blockstate dedup, entity and spawn optimisations. Not transferable: the 1.7.10 internals, the LWJGL shim, Java 8 flag tuning. Java 25's compact headers would need NeoForge 1.21.1 on Java 25, which is unconfirmed.

What does carry over, in our terms:
1. **Machine rules for B-004, the gas vent and the professions on Multiblocked2 and KubeJS:** check recipes when inputs change, never every tick; let idle machines stop ticking; stagger periodic work by a per-position offset; offer batch or parallel processing so fast machines don't look up a recipe every tick. The gas scripts already cap updates per tick; the offset rule fits the same place.
2. **Recipes as load cost** ([recipe pipeline](../../knowledge/proposals/recipe-pipeline.md)): generate the right recipes instead of "for every recipe, find and replace" loops, gate whole KubeJS files on their mods, time each file, and diff a recipe dump before and after a big refactor (the visualizer export can be that dump).
3. **One ore system:** turn off every other mod's ores that the materials plan replaces (B-026), as GTNH did across five mods. Alex's Caves' galena and coprolith ores are already an open question.
4. **Measure like they do** for the chunk generation work (Next 10 in `now.md`): same seed, same square, three runs, worst tick as well as mean. The 2026-11-19 profile already followed most of this.
5. **Don't add more threaded saving:** C2ME already threads chunk work, and GTNH's own attempt corrupted worlds.
6. **For a server later:** chunk loading off by default or priced (FTB Chunks), a load budget per base, fixed heap, no GC flags.

## Could not confirm

Any GTNH ruling on ZGC or Shenandoah for clients; a number for the scripts move; a list of mods removed specifically for lag; whether Supernova (their lighting engine) ships; whether EndlessIDs, BugTorch and TC4Tweaks in the pack are the GTNH forks.

## Problems during the research

- A sparse `git clone` of the modpack repo hung after about 2 MB (cause unknown); the researcher fetched 315 config files through `gh api` instead. The clone finished or stopped by the time of writing (no `git` process left).
- `gh --jq` filters with `\n` or `:` failed under PowerShell quoting; piping the JSON into Node worked.
- A `tree.json` saved by PowerShell started with a byte-order mark, breaking `JSON.parse` (already in lessons for BetterEnd's files).
- Guessed wiki URLs 404'd (`/wiki/Changelog_2.8.0`, `/wiki/Spark`, `/wiki/Batch_Mode`); the real form is `/wiki/Version_2.8.0`. None were cited.
- GTNH's GitHub release bodies are empty, so release notes came from PRs and the wiki.
