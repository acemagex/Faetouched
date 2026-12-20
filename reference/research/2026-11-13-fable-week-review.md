# Fable week review (2026-11-11 to 2026-11-13)

What the Fable 5.2 launch week produced, what it cost, and everything that now waits on the author: decisions, tests, integration and fixes. Written by the supervising session (Opus 5.5) on 2026-11-13 from the branch's commits, every item's Status line, a researcher's read of all 14 outputs, and a run of every tool test. Nothing on the branch has been reviewed by a reviewer agent or run in game, except item 12's server runs.

- Branch: `reserve/2026-11-18-fable`, worktree `C:\Users\Ace\reserve-worktrees\Faetouched-fable`. 52 commits, 64 files, +12,573 lines. Not merged, not pushed.
- Queue and per-item Status lines (costs, caveats): `.claude/fable-week.md` on the branch.
- All 14 items are done. All 11 tool test suites pass (136 tests, run 2026-11-13 by the supervisor).

## 1. How the week ran

**Phase 1: the scheduled task (2026-11-11 to the morning of 2026-11-12).** The hourly `fable-week` task (Fable 5.2, never in weekday peak hours) did item 1 (F8, 35% of the Fable meter) and item 2 (F4, 4%), and started item 3. Problems, all logged in `knowledge/lessons.md`:
- Its stop line of 45% misread the "Weekly - Fable" meter, which counts against the Fable allowance itself, not the week: runs stopped at about a quarter of the cap.
- Every hourly start that found nothing to do still cost about 0.8% Fable; overnight idle starts took the meter from 54% to 68%. 30 run sessions in all.
- Auto mode refused `run_scheduled_task` and `request_directory` (cause unknown); the scheduled-tasks tools can't set model, effort or folder (the author set them by hand); PushNotification sometimes answered "Not sent - this terminal is active" with nobody watching.
- The author paused it on 2026-11-12; it was deleted on 2026-11-13 (its prompt file is kept at `~/.claude/scheduled-tasks/fable-week/SKILL.md`).

**Phase 2: a supervising session (2026-11-12 to 2026-11-13).** This session started one Fable session per item, checked each item's commits, Status line and tests, and kept `now.md` current. Items 3 to 14 ran this way. What worked: reusing a session when the next item built on its context (F5 then F6), a fresh session otherwise (cheaper per turn); committing in pieces so a usage stop lost nothing; holding work out of peak hours. The one-off usage reset was pressed once the Fable meter was full (the author's correction of an early-reset suggestion); it also cleared the weekly all-models meter.

**Cost.** The items' own figures add up to about 155% of one Fable allowance; two allowances (the original and the reset) were used to 99%. About 44% is not attributed to any item: the idle scheduled starts, and each item measuring only from its own start while other sessions used the same meter. Weekly all-models: 57% at the end of the week, after the reset brought it back to 5%.

| # | Item | Effort | Fable | Main output |
|---|---|---|---|---|
| 1 | F8 Where our stack hits its limits | xhigh | 35% | `reference/research/2026-11-11-stack-limits.md` |
| 2 | F4 How modern packs handle scale | medium | 4% | `reference/research/2026-11-11-packs-at-scale.md` |
| 3 | F3 Better Nether, Better End, Twilight Forest | medium | 9% | `reference/research/2026-11-11-nether-end-twilight-inventory.md` |
| 4 | F7 New uses for that content | medium | 5% | `knowledge/proposals/nether-end-twilight-uses.md` |
| 5 | F5 How exclusive choices would work | xhigh | 11% | `knowledge/proposals/exclusive-choices.md`, `prototypes/exclusive-choices/` |
| 6 | F6 The branching plotline | xhigh | 7% | `knowledge/proposals/branching-plotline.md` |
| 7 | Spark report reader | medium | 10% | `tools/spark-report.js` |
| 8 | Config drift after mod updates | medium | 9% | `tools/config-drift.js`, `reference/research/2026-11-12-config-drift.md` |
| 9 | F1 Recipe graph | xhigh | 17% | `tools/recipe-graph.js`, `visualizer/src/shared/recipe-graph.ts`, `reference/research/2026-11-12-recipe-graph.md` |
| 10 | F2 The market | xhigh | 16% | `knowledge/proposals/stock-demand-market.md`, `tools/market-sim.js`, `prototypes/stock-demand/` |
| 11 | F9 Data-driven recipe pipeline | medium | 8% | `knowledge/proposals/recipe-pipeline.md`, `tools/pack-data.js`, `prototypes/recipe-pipeline/` |
| 12 | Headless test server | medium | 9% | `tools/headless-test.js`, `reference/research/2026-11-13-headless-server.md` |
| 13 | Pillar checker | medium | 6% | `tools/pillar-check.js`, `reference/research/2026-11-13-pillar-check.md` |
| 14 | Ratio planner | xhigh | 9% | visualizer tab `/ratios` (`visualizer/src/tabs/ratios.tsx`, `shared/create-rates.ts`, `shared/ratio-plan.ts`) |

## 2. What each item found

1. **F8 stack limits.** Create never loads chunks itself; Create: Power Loader (on by default) is the chunk-loading risk, and an ore outpost only produces while loaded. Trains are simulated every tick, loaded or not, and their collision check grows with the square of the train count (guessed limit: about 20 trains per network, 40 per world). Ore Excavation veins are placed like vanilla structures (spacing, separation, one biome test), with no per-chunk chance. Unformed MMR controllers recheck every ~1.25 s. A spark profiling plan (scenarios S0-S5, `--save-to-file`). All limits are estimates. Two concepts were corrected from it.
2. **F4 packs at scale.** Thin: from listings only, no pack configs read, almost no player praise or complaints found. None of the Create packs tunes Create for scale. Led to B-033 (read the packs' server files) and Create: Threaded Trains on Create's "Mods to evaluate". Disagrees with item 1 on whether trains stop while chunks load (unresolved).
3. **F3 dimension inventory.** The pack changes none of the three mods yet. Better Nether adds its naga to every vanilla Nether biome, and two of its mobs drop wither skeleton skulls. Market leaks: oreberries to nuggets, the Cinder Furnace multiplier, End Stone Smelter extras, Better End gear to nuggets, the Uncrafting Table, essence berry XP.
4. **F7 new uses.** Recommends: do the cuts now (13 rows), adopt the Unseelie Nether and the Veil's-edge End as the direction, hand the large ideas to items 5, 6 and 10; first test is three spawn rules.
5. **F5 exclusive choices.** FTB Quests' Stage reward never reaches Astages. The AStages - FTB Quests addon (installed 2026-11-12) would bridge for a whole team, but its rewards' `claim` returns nothing where FTB Quests 2101.1.38 expects true or false, so a claim will probably fail. Astages recipe locks cover vanilla recipe types only (no Create or MMR; the Mechanical Crafter probably leaks). Recommends per-team choices held in FTB Quests, a soft lock by path token, locked recipes shown in EMI.
6. **F6 plotline.** A cast of eight (the Merchant, five nobles in two courts, the Queen and King), one wiring for every choice, ten choice pairs C1-C10 over stages 2-4, all unchosen recipes unlocked at the end. Stage gates, the war's enemy and the recipe sets are placeholders.
7. **Spark reader.** Reads a saved `.sparkprofile` and attributes tick time to systems, mods, block entities and entities; compares profiles; checks a budget. Built from spark 1.10.124's classes; never run on a real profile.
8. **Config drift.** One real run: Supplementaries' `naval_raid_chance` is frozen at its old default (0.75; the new default is 0.4 and its meaning changed); stale files nothing reads (the root `astages-client.toml`, `platform-client.toml`, EMI++, Effortless Building, `jei-client.ini`); keys renamed or removed by updates; 10 configs of removed mods; 53 `.bak`/`.old` files; Waystones `warpRequirements` changed.
9. **F1 recipe graph.** `faetouched:sidhe_silver_ingot`, `starfall_iron_ingot` and `argetlam_ingot` have no origin. Five Create Diesel Generators wood-chip loops multiply items. The Uncrafting Table returns more than it took for 991 items. 179 recipes belong to `feywild`, which is not installed. Coins have no source. Choice pairs: C2, C3, C4, C6, C8 hold; C7 holds with a flaw; C5 fails for the market; C9 fails; C1 and C10 can't be checked yet.
10. **F2 market.** All of it is buildable with KubeJS and `/numismatics pay`; Numismatics Vendors trade by hand only. On placeholder numbers: a rising price pays stockpile-and-dump 158% of steady delivery; pausing the ratchet on a gap earns 276%. Only 1,103 of 9,417 made items are free of loops, so no goods pool is proposed yet.
11. **F9 recipe pipeline.** The metal chain as one 108-line data file; the generator's output matches the game's export exactly (105 recipes, 243 tag entries, 69 names), with a control and three planted mistakes caught. The live scripts are unchanged.
12. **Headless server.** The pack runs as a dedicated server: up in 57 s with 232 of 262 jars, all 12 checks pass; the pack's 105 recipes, 228 IDs and 13 loot tables load clean. Other mods: 33 recipes fail to parse (Dramatic Doors 24, Cosmetic Armours 6, others), 11 Beautify loot tables fail, about 7,300 recipes sit in pre-1.21 folders the game never reads (Recipes For Create 7,237), 241 Every Compat tags fail.
13. **Pillar checker.** Recipe IDs pass. 21 tools and armour pieces need a machine (Better End's smithing and infusion, cardboard), and 197 building blocks have no machine-free route (Create Deco 102, chip wood 49); one hand recipe for metal sheets would settle 111 of the 197.
14. **Ratio planner.** Item, rate and RPM give the whole chain: machines, cycle ticks, stress, raw inputs, leftovers, from Create 6.0.10's bytecode. Not modelled: the Mechanical Crafter, sequenced assembly, add-on machines.

## 3. What needs the author

### 3a. Merge the branch (or leave it)

1. `git merge reserve/2026-11-18-fable` into `main` conflicts in two files: `.claude/fable-week.md` (main has the older copy: take the branch's) and `knowledge/lessons.md` (both sides added lessons: keep both, about 56 in all, under the cap of 60).
2. After the merge, build the visualizer (`npm run build` in `visualizer/`): item 9 moved the machine table into `src/shared/` and item 14 added the tab. The supervisor's type check of the branch passed in a scratch copy; nobody has opened the tab in a browser.
3. Run `tools/check-knowledge.ps1`; then the reviewer on the merge, since the gate will count it as big.

Nothing on the branch loads in game: prototypes are under `prototypes/`, never `minecraft/`. Merging changes no pack content.

**Done 2026-11-13 (`94a0c8f`)**, with conflicts resolved as above (55 lessons). The visualizer type-checks and builds, all 11 test suites pass, check-knowledge is clean, and a reviewer passed the merge. The branch and its worktree are kept. Low findings from that review, added to 3d: 7 to 10.

### 3b. Decisions (36, in six outputs)

Each output ends with a "Questions for the author" section. In order of what unblocks most:

| Output | Questions | The ones that unblock others |
|---|---|---|
| `exclusive-choices.md` (F5) | 6 | one party or each player alone; soft or hard lock; may EMI hide the unchosen path (an exception to pillar 5) |
| `stock-demand-market.md` (F2) | 7 | flat price with a rising cap, or a rising price; full reset or one-step fall; what coins buy |
| `branching-plotline.md` (F6) | 6 | two courts or plain rivals; who the war is against; about four or ten choices in a first playthrough |
| `nether-end-twilight-uses.md` (F7) | 6 | do the cuts go ahead (the Uncrafting Table is decided: disabled, 2026-11-17); the End quiet or dangerous |
| `recipe-pipeline.md` (F9) | 6 | output as datapack files, a generated script, or scripts reading the data; commit generated files |
| `pillar-check.md` (item 13) | 5 | which stations count as by hand; a hand recipe for metal sheets; wire the checker into the hook (it would block every commit as shipped) |

Plus item 1's nine open questions (outposts loaded while nobody is there, vein spacing, finite veins) and item 4's question on whether to download the packs (already B-033). Every proposal awaits a `verdict`; with these five, ten proposals are now waiting.

### 3c. Tests in game or by hand

In order; each has written steps:
1. **The addon claim** (5 minutes, first): `prototypes/exclusive-choices/README.md`, Part 0. If a claim fails, F5 and F6's crafted-seal choices need another bridge (remove the addon or pin FTB Quests 2101.1.36; that fallback is unchecked). Fix its Part 2 first (3d, item 1).
2. **The metal chain round trip** (one short session): `knowledge/proposals/recipe-pipeline.md`, "The in-game test". Proves the generated files load like the scripts.
3. **The Ratios tab**: open it after the merge, check one line with a stopwatch (`README.md`, "Planning ratios").
4. **A first spark profile**: item 1's plan (`stack-limits.md` section 6), then check `tools/spark-report.js`'s report against spark's web viewer.
5. **The market prototype** (test instance only; it registers a block): `prototypes/stock-demand/README.md`, Parts 1-4.
6. **Three spawn rules** from F7 (redcap, wraith, lantern) and its open questions: mobs outside their dimensions, Twilight Forest's restrictions outside its dimension, the BCLib and infusion recipe formats.
7. **Exclusive choices Parts 1-5** once the decisions in 3b are made.

### 3d. Fixes this review found

1. `prototypes/exclusive-choices/README.md`, Part 2 tells the tester to edit `minecraft/config/astages-client.toml`; item 8 shows AStages 2.5.3 reads `minecraft/config/astages/astages-client.toml` and the root file is a January leftover. Correct the path. **Done 2026-11-17 (`c336443`)**: path read in the AStages 2.5.3 jar.
2. `branching-plotline.md` calls pairs "verified", but item 9's check only shows the named materials exist on today's recipes. C9 fails, C5 fails for the market, C7's sides share an input: the proposal should say "materials exist" and carry those results. **Done (`c336443`)**: marks say "materials exist"; the description carries C5, C7 and C9.
3. F7 cuts the Uncrafting Table's reversing while F6's C5 side B uses the table; item 9 says tuning can't make it safe. One decision settles both. **Decided (the author's call, 2026-11-17)**: the Uncrafting Table is disabled entirely (`disableUncraftingTable = true`); both proposals and the Twilight Forest concept record it, and C5 needs another side B.
4. `reference/research/2026-11-12-recipe-graph.md` predates item 13's two new world rules (concrete, stripping): rerun `node tools/recipe-graph.js report` and refresh its numbers. **Done (`152c948`)**: rerun on the same export; reach unchanged, source and depth tables and the andesite alloy lock (777, was 1,197) refreshed.
5. Concepts left stale: `knowledge/systems/stock-demand.md` and the Numismatics concepts (F2 answers three of their open questions), `knowledge/systems/contracts.md` and `reference/research/2026-10-24-astages-ftbq.md` (F5 shows them wrong), `knowledge/playbooks/test-pack.md` (item 12 answers its open question on pre-1.21 folders). **Done (`3811a53`, `b38234d`)**, with `knowledge/mods/astages.md` from item 8. Still stale, left for the coming audit: `knowledge/mods/recipesforcreate.md` (asks whether its recipes load) and `knowledge/proposals/story-delivery.md` (Vendors buying from players).
6. `reference/modlist.csv` and the dumps were not regenerated for the AStages - FTB Quests addon. **Partly done 2026-11-17**: `modlist.csv` regenerated (adds the addon; nothing else changed) and `mod-meta.json` with it (it also lacked 16 mods added since its last run, still showed TerraBlenderFix as enabled, and its `required_by` lists were stale; config paths are read from the files in git). The dumps still need the game.
7. `tools/headless-test.js:655`: the "Couldn't parse element" regex stops at the first space, so the "Data files" list in `2026-11-13-headless-server.md` is 11 identical `ResourceKey[minecraft:root` lines (the count in its text is right). **Done (`152c948`)**: regex and test; the report notes that its list needs a rerun.
8. `2026-11-12-config-drift.md:23` says AStages' `config/astages/*.toml` files are not in git; they are, since `32591bb`. `knowledge/mods/astages.md:19,33` still names the stale root files as its config (add to item 5). **Done (`3811a53`)**.
9. `tools/recipe-graph.js:223` gives made-up reverse-uncrafting recipes the type `twilightforest:uncrafting_reverse`, which looks real but isn't; the other made-up types use `world:`, `source:` or `loot:`. **Done (`152c948`)**: now `uncraft:reverse`; nothing else in the repo matched. A `--mods twilightforest` lock no longer locks these recipes by type (same items lost).
10. `CLAUDE.md`'s Layout table has no row for the new `prototypes/` folder. **Done (`152c948`)**.

### 3e. Housekeeping

- Delete the 833 MB scratch server `C:\Users\Ace\faetouched-headless` when no longer needed (the EULA there was accepted unasked by item 12's session; the author kept it).
- Config findings from item 8 (Supplementaries' raid chance, stale files, 53 backups) and item 12 (the 33 failing recipes, the unread pre-1.21 folders): no backlog item holds them yet.
- Item 9's findings (three metals with no origin, wood-chip loops, `feywild` recipes, coins with no source): no backlog item yet.
- The linked Fable sessions (nine) can be archived once this review is read.

## 4. For the coming audit

Points the audit of knowledge, systems, proposals, issues and structure should weigh:

- **Review load.** Ten proposals await a verdict (the reserve's own limit is 4); the five new ones and the pillar report carry 36 questions. The funnel bypassed its brake by design this week.
- **Tools without concepts.** Eight new tools are documented only as README sections (+94 lines); no concept, index entry or log line points to them, so a session searching `knowledge/` won't find them. The ratios tab has no concept either. Options: one "Tools" playbook or index, or concepts per tool.
- **Overlapping checks.** Three tools now check that IDs resolve (`pack-data lint`, `headless-test`, the okf ID guard), and item 13's `faetouched:` ID rule overlaps item 12's ID count and decision 0010.
- **Coupling.** Items 10, 11, 13 and 14 all build on item 9's graph (good reuse; it is also the largest logic file with no second reader). `tools/market-sim.js` loads a file under `prototypes/`, so moving the prototype breaks the tool.
- **Lessons.** About 56 after the merge, near the cap of 60. Several are about the Fable week's mechanics and are now obsolete or archivable: the scheduled run's PushNotification quirk, the two Fable budget lessons on the branch, the Fable meter and reset-timing lessons on main. Two overlap: the branch's worktree type-check lesson and main's `npx tsc` lesson.
- **`.claude/fable-week.md`.** Once merged, it is a record, not a queue: keep it as history, fold its Status lines into this review, or archive it.
- **Stale mod concepts.** `tools/check-knowledge.ps1` (2026-11-13) warns that seven concepts cite jars no longer installed (Amendments, C2ME, Collective, Icarus, Immersive Melodies, Reliable Recipes, Sophisticated Backpacks): those mods were updated since, so their `mods` versions and claims need a reread.
- **Verification gap.** Everything is read from jars and data, nothing confirmed in game; reports mark claims, but the next sessions should treat them as unverified until the tests in 3c run.

## 5. A suggested order

1. Read this review; merge the branch (3a, done).
2. The 5-minute addon claim test (3c, 1), with the path fix (3d, 1).
3. The decisions in 3b, starting with exclusive choices and the market, since the plotline and goods depend on them.
4. The fixes in 3d, as one Opus session.
5. The audit, using section 4.
