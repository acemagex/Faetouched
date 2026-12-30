# What the knowledge refactor changed in the guides

**Asked** on 2026-12-25: compare the old guides, maintainer pages, decisions, lessons and rule files with where their content lives today. **Compared only:** no page was changed, nothing was put back. "Old" is the repository's first public state (`4edcb3a99`, 2026-12-19), "today" is `main` at `373f2c885`. The mod pages have a report of their own: [What the mod pages took with them](2026-12-25-refactor-audit-mods.md).

**Acted on, 2026-12-30** (the author: put back what is lost and still true, check what changed its meaning, ask only the real questions). Every finding ends with what became of it: 44 restored, 32 corrected, 15 asked, 7 left. The author answered every question the same day; those marks now give the answer. The text of the findings is as it was on 2026-12-25.

## The answer in short

- **The refactor kept most of what matters.** By a rough count 1,300 old statements are rightly gone (Cascadeur and Blockbench not counted), and most others live on. 98 are worth your eye.
- **40 say something else now** (class 1), **49 are lost, still true and useful** (class 2), and **9 are questions for you** (class 3). 13 of them already come back with pull request 387.
- **The worst kind is not a missing sentence but a too certain one:** a page that promises a check that does not check (1), a guard without its holes (16), a source nobody read (2).
- **Text that was moved line by line lost nothing.** 42 old lessons stand word for word, the others were only updated, and all 54 archived ones are there. The losses come from text that was rewritten shorter.

## Page by page

Class 1: meaning changed. 2: lost, still true. 3: a question. 4: rightly gone, a rough count. Pages without a folder stood directly in `knowledge/`. "Today" adds up the pages that took over the content; a few of those also hold newer text.

| Old page | Old | Today | 1 | 2 | 3 | 4 | Findings |
|---|---|---|---|---|---|---|---|
| `playbooks/cascadeur.md` | 49.6 KB | 26.7 KB | 6 | 11 | - | not counted | 10, 17, 18, 29, 47, 48, 49, 50, 51, 67, 69, 70, 71, 72, 73, 74, 75 |
| `playbooks/blockbench.md` | 30.0 KB | 16.8 KB | 1 | 6 | 1 | not counted | 9, 37, 68, 76, 77, 78, 79, 80 |
| `playbooks/custom-npcs.md` | 22.7 KB | 14.6 KB | 2 | 1 | - | ~22 | 14, 21, 41 |
| `playbooks/faetouched-fixes.md` | 14.4 KB | 13.3 KB | 2 | 1 | - | ~20 | 6, 40, 81 |
| `playbooks/git-basics.md` | 12.6 KB | 13.5 KB | - | 1 | - | ~40 | 15 |
| `playbooks/mod-concepts.md` | 13.1 KB | 3.8 KB | - | 1 | 1 | ~65 | 22, 33 |
| `playbooks/mod-scout.md` | 14.8 KB | 6.7 KB | - | - | - | ~35 | - |
| `playbooks/pack-visualizer.md` | 2.5 KB | 5.3 KB | - | - | - | ~1 | - |
| `playbooks/refresh-reference.md` | 15.6 KB | 13.0 KB | 1 | 2 | - | ~25 | 43, 83, 84 |
| `playbooks/structure-dev.md` | 19.1 KB | 13.5 KB | 1 | - | - | ~15 | 42 |
| `playbooks/test-pack.md` | 44.7 KB | 5.0 KB | 1 | - | - | ~15 | 44 |
| `playbooks/tester-pack.md` | 5.9 KB | 6.6 KB | - | - | - | ~8 | - |
| `playbooks/testing-loop.md` | 35.5 KB | 40.0 KB | 3 | 3 | - | ~45 | 5, 23, 24, 45, 46, 82 |
| `playbooks/index.md` | 2.2 KB | 2.6 KB | - | - | - | - | - |
| `maintainer/job-board.md` | 12.2 KB | 7.0 KB | 2 | 1 | - | ~81 | 52, 53, 85 |
| `maintainer/knowledge-tools.md` | 51.4 KB | 14.0 KB | 2 | 3 | 1 | ~180 | 1, 11, 27, 35, 66, 86 |
| `maintainer/model-routing.md` | 70.1 KB | 21.0 KB | 3 | 3 | 2 | ~100 | 4, 13, 16, 25, 30, 36, 54, 87 |
| `maintainer/suite-plan-session.md` | 32.8 KB | archived | - | 4 | - | ~50 | 20, 26, 88, 89 |
| `maintainer/task-branches.md` | 36.8 KB | in `git-and-prs.md` | - | 6 | 1 | ~122 | 19, 31, 65, 90, 91, 92, 93 |
| `maintainer/index.md` | 1.1 KB | 2.1 KB | - | - | - | ~6 | - |
| `decisions/0001-instance-folder-is-project-root.md` | 1.2 KB | 1.3 KB | - | - | - | ~1 | - |
| `decisions/0002-okf-knowledge-base.md` | 1.4 KB | archived | - | - | - | ~9 | - |
| `decisions/0003-factories-use-mmr.md` | 1.8 KB | archived | - | - | - | ~10 | - |
| `decisions/0004-mod-manifest-from-prism-index.md` | 1.6 KB | 1.5 KB | - | - | - | ~1 | - |
| `decisions/0005-model-routing-mod.md` | 3.1 KB | archived | - | - | - | ~16 | - |
| `decisions/0006-knowledge-and-companion-mods.md` | 2.4 KB | 2.0 KB | - | - | - | ~1 | - |
| `decisions/0007-shared-mods-repository.md` | 3.7 KB | 2.0 KB | 1 | - | - | ~7 | 56 |
| `decisions/0008-commit-gate-and-session-meter.md` | 5.7 KB | archived | - | - | - | ~26 | - |
| `decisions/0009-session-integrity.md` | 13.6 KB | 2.7 KB | - | - | - | ~45 | - |
| `decisions/0010-pack-visualizer.md` | 2.9 KB | 2.7 KB | - | - | - | ~1 | - |
| `decisions/0011-fae-and-fantasy-mobs.md` | 5.5 KB | 2.9 KB | 3 | 1 | - | ~12 | 8, 57, 58, 94 |
| `decisions/0012-disabling-biomes.md` | 35.6 KB | 3.6 KB | 1 | - | 1 | ~125 | 7, 34 |
| `decisions/0013-factories-use-mbd2.md` | 6.4 KB | 2.7 KB | - | - | - | ~12 | - |
| `decisions/0014-tester-pack-on-packwiz.md` | 7.2 KB | 2.8 KB | 1 | 1 | - | ~14 | 59, 95 |
| `decisions/0015-creative-work-on-gemini.md` | 4.5 KB | archived | - | - | - | ~20 | - |
| `decisions/0016-structure-keep-list.md` | 8.8 KB | 4.2 KB | 1 | - | - | ~15 | 60 |
| `decisions/0017-faetouched-fixes.md` | 4.9 KB | 2.8 KB | 1 | 1 | - | ~6 | 3, 96 |
| `decisions/index.md` | 3.5 KB | 4.1 KB | - | - | - | - | - |
| `archive/decisions/0010 build log` | 62.2 KB | archived | - | 2 | - | ~148 | 97, 98 |
| `lessons.md` | 19.0 KB | split: 27.6 KB always loaded | 3 | 1 | 1 | ~1 | 12, 28, 32, 39, 62 |
| `lessons-archive.md` | 19.3 KB | 19.6 KB | - | - | - | - | - |
| `reserve.md` | 21.0 KB | 16.6 KB | 2 | - | - | ~5 | 2, 55 |
| `reserve-archive.md` | 22.1 KB | 24.7 KB | - | - | 1 | ~38 | 38 |
| `AGENTS.md (knowledge)` | 2.7 KB | 3.7 KB | 1 | - | - | - | 61 |
| `AGENTS.md (root)` | 4.5 KB | 6.3 KB | - | - | - | - | - |
| `CLAUDE.md (root)` | 0.8 KB | 2.9 KB | - | - | - | - | - |
| Markdown outside `knowledge/` | 32 files | 32 files | 2 | - | - | - | 63, 64 |
| **Together** | | | **40** | **49** | **9** | **~1343** | |

## 1. The meaning changed

Old places without a folder are the old page's name. Today's places are in `knowledge/`, those of the guides in `knowledge/guides/`.

**1. A safety net that does not exist.** Old: scripts that write pack files bypass the ID guard, "so confirm the IDs it will write in the dumps [...] first" (`knowledge-tools.md:44`). Today: "`tools/id-check.js` in `verify.js` catches any slips" (`maintainer/knowledge-tools.md:43`). It does not: I gave it `minecraft:not_a_real_item_xyz` and it said OK. It fails only on an unknown mod name, and it never looks in `config/`, `trees/` or `ldlib2/`. `AGENTS.md` rule 1 and `CONTRIBUTING.md` promise the same check. **Ask:** A. correct the sentences and make the check compare whole IDs (my pick). B. only correct the sentences. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)); a check of whole IDs is with the session that does the tools.**

**2. Mod notes now name a jar nobody read for them.** Old: facts carried the version they were read at, and two work items (R-013, R-038) asked for a reread after updates. Today: both items are closed as "superseded", and a stock line names the newest jar as the source. In 15 notes the old page had read an older one, for example Supplementaries 4.1.4, now given as 4.1.7. I did not check whether any fact is wrong now. **Ask:** A. add "read at version X" to those 15 lines and open one issue for the reread (my pick). B. only the lines. C. leave it. The 15 are in the appendix. **Now: corrected ([493](https://github.com/acemagex/Faetouched/pull/493), the rule for rereading in [491](https://github.com/acemagex/Faetouched/pull/491)); each note is reread when somebody next works with its mod ([issue 535](https://github.com/acemagex/Faetouched/issues/535)).**

**3. Your "nothing is reported until we publish" has a loophole.** Old: nothing goes to any mod's developer until the pack is published, and "Sessions do not ask [...] about single reports and draft none unasked" (`0017:31`). Today: "Do not file single upstream issues or draft bug reports unasked" (`0017:36`). Now an agent may ask you about a single report, or file one when it seems asked for. **Put back** the old sentence. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).**

**4. The review of an Antigravity write run became optional.** Old: write runs are "best effort", and "the real control" is the Claude session that reads the branch; the run itself cannot build or test (`model-routing.md:195`, `:203`). Today: its commits "are reviewed on the task branch like any other" (`maintainer/model-routing.md:62`), and a review like any other "is optional" (`:50`). **Put back:** "A write run can't build or test. The session that started it always reads the whole diff and runs the checks." **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).**

**5. The one plainly false sentence on the testing pages.** Old: beside C2ME a chunk just loaded ticks its creatures about two seconds late, seen in a run that was alone; "Rerun alone before treating such a failure as the change's" (`testing-loop.md:90`). Today: several servers at once "starve C2ME's entity-ticking threads" and cause the delay (`testing/headless-server.md:106`). So a reader thinks that running alone cures it. **Put back** the old meaning; `c2me.md:42` still has it right. **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).**

**6. "Test in game" became "verify".** Old, after a mod updates: "check, test in game, install" (`faetouched-fixes.md:81`). Today: "verify, and merge via PR" (`fixes/docs/development.md:65`). No build or server run shows that a client fix still fits, so the crash would come in your game. **Put back:** "see the fix applied in a game (client) or a server run (the others)". **Now: left to the session that owns `fixes/docs/`.**

**7. A biome check that fails on 11 healthy biomes.** Old: 83 injectors, 11 of which only take slices (`0012:4`). Today: "all 165 disabled biomes show `dims: []`" (`0012:40` and `biomes-and-injectors.md:90`). In the game's export of today exactly those 11 still list the overworld (I counted), so the check cries wolf. Line 44 of the same page has it right. **Correct** both lines: 154 show none, the 11 sliced ones do. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).**

**8. A draft's idea is recorded as your decision.** Old: Twilight mobs can be placed "in the overworld" (`0011:29`). Today, in the list of your calls: "via Overworld/Nether/End spawn rules" (`0011:22`). Nether and End were a draft's suggestion, and `dimensions.md:67` still lists them as open. **Correct** the line. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).**

**9. Two named scripts became any script.** Old: running free code in Blockbench had a standing yes for two named scripts, on the test copies only, "never the author's at 3000" (`blockbench.md:87`). Today: explicit approval, "or on isolated benchmark copies with standing approval" (`blockbench/setup-and-mcp.md:31`). **Ask:** A. any script on a test copy is fine (then today's line stands, plus "never on port 3000"). B. only the two scripts, as before. **Now: answered 2026-12-30: any code on a test copy, never on port 3000 ([533](https://github.com/acemagex/Faetouched/pull/533)).**

**10. What the two animation gates look at.** Old: "Both gates look at the finished clips, not the scene" (`cascadeur.md:246`), for moves laid over a loop. Today only: the tool "previews finished clips on a bare skeleton" (`cascadeur/posing-physics-and-export.md:66`). Someone can pass the gates on the scene and ship a clip that never went through them. **Put back** as one sentence. **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).**

**11. The search after a changed decision covers less.** Old: run `where-said.js` on the old wording, fix every hit in the same commit, and search `suite/` and the scripts by hand as well (`knowledge-tools.md:27`). Today that second search is only "on code renames" (`maintainer/knowledge-tools.md:30`), and nothing says that the suite's own docs are never searched. **Put back:** "for any changed wording, `fixes/` too". **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).**

**12. Decision records may now be rewritten.** Old: "Decision records keep their history: add a superseded note instead of rewriting" (`.claude/rules/knowledge.md:26`). Today: a retired one gets a header and moves to the archive (`lessons/knowledge.md:35`); "instead of rewriting" is gone. The refactor itself rewrote them (0012 from 36 KB to 4 KB), which is where findings 7 and 8 come from. **Ask:** A. shortening is allowed, but each of your calls keeps its date and its words (my pick). B. never rewrite. C. as today. **Now: answered 2026-12-30: decisions may be shortened, the author's calls keep date and words ([533](https://github.com/acemagex/Faetouched/pull/533)).**

**13. An open question answered without you: peak hours.** Old: you kept one task out of weekday peak hours; whether reserve runs follow "is open for the author" (`model-routing.md:159`). Today it is a rule for all runs that can wait (`delegation-and-briefs.md:40`), and `reserve.md` says nothing. **Ask:** keep out of 13:00 to 18:59 UTC: A. everything that can wait, B. all but reserve runs, C. nothing any more? **Now: answered 2026-12-30: no longer needed, the rule is gone ([533](https://github.com/acemagex/Faetouched/pull/533)).**

**14. Your call on the NPC editor became a habit.** Old: you don't build NPCs in the editor; the agent writes each one from your description, and you place it with one command (your call, 2026-11-21, `custom-npcs.md:110`). Today: presets "rather than building them exclusively in" the editor (`custom-npcs/presets-and-behavior.md:18`). **Put back** the old sentence. **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).**

## 2. Lost, still true, useful

**15. "Never stash" is gone.** Old: "Never stash for it (the stash list is shared [...]), never `git checkout --` another session's file by hand" (`git-basics.md:65`; also `task-branches.md:71` and `:97`). Today no page says it. Work item R-043 even points at the section that should. There are 136 checkouts on this computer now, all sharing one stash list, and an accident of 2026-12-01 is on record. **Put back** in `git-and-prs.md`, "Safety", and build the check of R-043. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).**

**16. What the Antigravity guard does not stop.** Old: in your own chats the guard is "the only check" and "a thin one": it lets through deleting files, reading a secrets file with a command, changing the guard itself, and any call to Blockbench or Cascadeur (`model-routing.md:195`). Today the page lists only what it blocks (`antigravity-delegation.md:54`), and the job board page calls it applied "automatically" (`job-board.md:73`). The guard's own comments still admit it. **Put back** in two lines. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).**

**17. A save that keeps the old file.** "A save over a file another tab has open leaves the old file there" (`cascadeur.md:237`). *Already back in pull request 387.* **Now: restored earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).**

**18. Hand-made patches a reinstall would lose.** The Cascadeur bridge on your computer is patched by hand (`cascadeur.md:74`). I looked: four files differ from the release. *Already back in pull request 387.* **Now: restored earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).**

**19. The game runs from the main folder.** Old: a change on a branch is not in the game until it is merged; for a quick look copy the files over, never `git checkout <branch> -- <path>` (`task-branches.md:98`). Today: "After committing or applying a change to a branch", then a table of what to reload (`testing/dev-loop-and-author-checks.md:19`), as if a commit reached the game. **Put back** above that table. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).**

**20. Test data acts in every world.** Old: files under `kubejs/data/` load in your normal worlds too; a test effect without a condition "gave every wooden axe a bonus once" (`suite-plan-session.md:97`). Today nowhere as a rule. **Put back** in `minecraft/kubejs/AGENTS.md`. **Now: answered 2026-12-30: restored ([533](https://github.com/acemagex/Faetouched/pull/533)).**

**21. A placed NPC keeps its old version.** Old: after a change, reload, remove the old NPC and place it again (`custom-npcs.md:122`). Today only the reload and the placing (`custom-npcs/presets-and-behavior.md:34`), which leaves two NPCs side by side. **Put back** the missing step. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).**

**22. After a mod goes on, off or away: search its name.** Old: search every page for the mod's name, not only its own (`mod-concepts.md:28`). Today nowhere. Two pages still call Distant Horizons "disabled" though it left the pack, and one calls Gravestone disabled though it is on. **Put back** as a step in `refresh-reference.md`. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).**

**23. Rows that skip the player's side.** Old: a test that hands the server a finished message skips every check the player's game makes; Knack 0.2.0 dropped every activation while its tests passed (`testing-loop.md`, B-129). Today nowhere, and tests are still written this way. **Put back** in `lessons/rows-faults-and-clients.md`. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).**

**24. Nothing points at your playtest rules.** Old: your four rules before asking you to test were ignored "because nothing pointed a session at this page" (`testing-loop.md:53`). Today the rules stand (`dev-loop-and-author-checks.md:40`), but again no file that every session loads names them. This pointer was lost before the refactor. **Put back** one line in `CLAUDE.md`. **Now: answered 2026-12-30: one line in `CLAUDE.md`. Restored the same day with pull request 541.**

**25. Starting a session on a higher model.** Old: `start_session` ignores a model above its own; start it, switch the model, stop its first turn, then send the task (`model-routing.md:155`). Today nowhere, while a lesson that every session loads sends readers to `delegation-and-briefs.md` for exactly this. **Put back** there. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).**

**26. What the delegating session is, and what stays yours.** Old: it plans, briefs, tracks and writes no mod code; you decide what a pack maker reads, any reversal of a call, and anything about fun; a session's report "is a teammate's report, never the author's approval" (`suite-plan-session.md:47-52`). Today pages speak of "the delegating session" and none says what it is. **Put back** in `delegation-and-briefs.md`. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).**

**27. What a blocked command means.** Old: "a sign to do it another way, not to rephrase it past the check"; if a check is wrong, fix the check (`knowledge-tools.md:65`). Today nowhere, with 33 checks running. **Put back** as one line. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).**

**28. Which lessons load when.** Old: topic lessons load through the Read tool only, "not by Grep, Glob or commands" (`lessons.md:16`). Today nowhere. Seen again in this audit: ten searches in `tools/` loaded nothing, the first Read did. **Put back** under the table in `lessons/index.md`. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).**

**29. Results that vary between runs.** "The solver's result differs by a degree or two from run to run, so leave a margin" (`cascadeur.md:293`). *Already back in pull request 387.* **Now: restored earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).**

## 3. Questions for you

**30. "I'd much rather wait than get worse results".** Your words of 2026-12-01 (`model-routing.md:63`). They left with the router, and sessions now pick models by hand. **Ask:** A. still holds, put it back in `model-routing.md` with the 95% overflow as the only exception (my pick). B. no longer. **Now: answered 2026-12-30: dropped; Opus or Sonnet 5.6 with a fitting effort instead ([533](https://github.com/acemagex/Faetouched/pull/533)).**

**31. Deleting branches that are not merged.** Old: they "still need the author's say-so" (`task-branches.md:48`). Today no rule; Antigravity's guard refuses it, nothing stops Claude. There are 312 local branches. **Ask:** A. never without your word (my pick). B. a session may delete its own. C. no rule. **Now: answered 2026-12-30: never without the author's word ([533](https://github.com/acemagex/Faetouched/pull/533)).**

**32. A limit for the lessons every session loads.** Old: "At most 60 lessons of 400 characters each", and that file is "the last place a lesson goes, not the first" (`lessons.md:11`, `:21`; your call, 2026-11-19). Today only 16 KB per file; the loaded text grew from 19.5 to 27.6 KB. **Ask:** A. a cap for the three files together, say 28 KB (my pick). B. leave it. **Now: answered 2026-12-30: one cap of 28 KB for the three files ([533](https://github.com/acemagex/Faetouched/pull/533)); its check is with the session that does the tools.**

**33. Why a mod was switched off.** Old: its page got a "Why it's disabled" section (`mod-concepts.md:26`). Today the catalog lists six disabled mods without a reason. **Ask:** where should the reason stand? A. one line in `log.md` (my pick). B. a column in the catalog. C. the pull request is enough. **Now: answered 2026-12-30: with the session that does the tools.**

**34. A test setting still on.** Old: Lithostitched's `log_debug_messages` was on "for the test only", to be turned off afterwards (`0012:167`). It is still on, and testers get it. **Ask:** A. turn it off. B. keep it, and say why. **Now: answered 2026-12-30: with the session that does the pack's files.**

**35. Pages you have read and found right.** Old: `verified` meant that (`knowledge-tools.md:18`). Today the command is still listed, the meaning and the field are gone. **Ask:** A. drop the command too (my pick). B. bring the mark back. **Now: answered 2026-12-30: the command is off the list.**

**36. A review and an audit after each big batch.** Your wish of 2026-11-14 (`model-routing.md:158`), nowhere today. **Ask:** A. still wanted each time. B. it was meant for that week. **Now: answered 2026-12-30: it was meant for that week only.**

**37. Two drafts when you will choose.** Old: "When the author will choose, run two drafts" (`blockbench.md:128`). It costs a second run each time. **Ask** only if you do not want it back: pull request 387 restores it. *Already back in pull request 387.* **Now: restored earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).**

**38. Live checks of the Claude Code mods.** Item R-015 was closed as "superseded", but the list it asked for (checks 2, 3, 7 and 8 of decision 0009) stands nowhere. **Ask:** A. drop them (my pick). B. one issue that lists them. **Now: answered 2026-12-30: dropped.**

The 60 small findings of classes 1 and 2 are in the appendix, one line each.

## 4. Rightly gone

- **Replaced by your later decisions:** the review queue, the commit gate and the local merge (ADR 0019), the model router (ADR 0021), one page per mod (ADR 0018).
- **Now held by a tool:** test tiers, drop lists, the checks on NPC files, most traps of the visualizer (as comments beside the code).
- **Records:** run times, costs, versions, test histories, who found what on which day.

## Patterns

Each finding is counted once.

1. **The command stayed, the half that makes it safe went (40).** "Reload, then place the NPC" without "remove the old one".
2. **A doubt or a limit went (18).** "Untested", "probably", "the guard is thin" and "read at 4.1.4" cost few words, and the sentence then claims more than anyone knows.
3. **A good rule went out with its section (18).** "Never stash" stood in a chapter about commits on `main`. The chapter had to go, the rule did not.
4. **A rule got wider or looser (14).** Two named scripts became any script, and "nothing is reported" became "nothing unasked".
5. **The pointer broke, not the text (8).** A page names a section that is gone, or nothing that sessions load names the page.

## Suggested rules for the next shortening

1. **Before a sentence goes, ask what happens to someone who doesn't know it.** If they lose work, or believe something worked when it didn't, it stays as one short line. Its story may go.
2. **Keep the doubt, or cut the whole claim.** "Untested", "probably", "in one run" and "read at version X" are never the words to save.
3. **Your calls keep their date and their scope,** and shortening never answers an open question.
4. **When a section or a page goes, read it once for rules that hold without it.** Carry over its corrections and open questions, and close a work item only when the work is done.
5. **Move in one change, reword in another.** Then someone who did not write it compares old and new, and a script lists links to sections that are gone.

## How far to trust this

- **Method:** each old page was read whole, by me or by one of ten reading helpers. A script compared the helpers' quotes with both texts, and I read every finding of medium or high harm in both versions. The small ones rest on the helper's reading and the quote check. Nothing was tried in the game.
- **Blind test:** I listed the Cascadeur and Blockbench losses before opening your restore branch (now pull request 387).
  - Both sides found 13: the numbers marked above.
  - I missed or waved through five that it restores: the camera setting for foot close-ups, which box turns an elbow, why the trunk gives way in a sprint, the two frame-rate options, and the switch for crossed arms.
  - It misses twelve of mine, for example 10 and 9.
  - So one reader alone misses things on either side. Expect a few small losses that this report doesn't have.
  - One line there says more than its source: the old page never said that a save over an open file fails "with no error".
- **Blind spot:** the root `AGENTS.md` and `CLAUDE.md` had already been rewritten before the first public state. What they lost earlier can't be seen in this repository. One trace: finding 24.

# Appendix

## The small findings

| No. | Class | Old page | What, and what I suggest |
|---|---|---|---|
| 39 | 1 | `lessons` | "Project lessons go in `lessons/index.md` [...] loads every session" (`lessons/knowledge.md:32`) was true of the old single file. The index is not loaded, three files beside it are. Name them. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 40 | 1 | `faetouched-fixes` | The Gradle wrapper jar is to be compared with the wrong checksum: the distribution's, not its own (`fixes/docs/development.md:49`). Correct it. **Now: left to the session that owns `fixes/docs/`.** |
| 41 | 1 | `custom-npcs` | That Easy NPC, not EME, moves the body was marked "(inference)"; now a fact (`bodies-and-eme.md:57`). Add "(inferred)". **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 42 | 1 | `structure-dev` | Legs under single pieces read as if the tool wrote them; it still writes one setting for the whole structure (`authoring-and-spec.md:57`). Add that. **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 43 | 1 | `refresh-reference` | "Never build or run anything from a clone" became "Never execute build commands" (`refresh-reference.md:98`). Put the old one back. **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 44 | 1 | `test-pack` | "Else `full`" and "the light list is closed" are gone, so a new speed mod fits no row (`test-packs.md:31-33`). Put back. **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 45 | 1 | `testing-loop` | Edit no pack file until the batch ends became "while a batch is copying"; each run copies anew (`headless-server.md:83`). Put back. **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 46 | 1 | `testing-loop` | A quick survey needs a baseline of the same seed and tier too, not only the same radius (`headless-server.md:94`). Add. **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 47 | 1 | `cascadeur` | "Run both gates before presenting or exporting" became "before export". Add "or showing it to the author". **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 48 | 1 | `cascadeur` | Limits for jog and sprint: an estimate from two clips became what they "need". *Back in pull request 387.* **Now: corrected earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).** |
| 49 | 1 | `cascadeur` | "Check `traps.md` before writing new scripts" became "docs live at". *Back in pull request 387.* **Now: corrected earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).** |
| 50 | 1 | `cascadeur` | Crashes with several heavy tabs open: "cause not proven" is gone. Add "(cause unknown)". **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 51 | 1 | `cascadeur` | Facts read in GeckoLib 4.9.3 and 4.9.4 now say 4.9.6. One still holds (I checked the jar), one on glow is not re-proved. Name the version read. **Now: left: the sentence on glow is proved again in the jar of 4.9.6, so the page is right.** |
| 52 | 1 | `job-board` | Exit code 4 of `wait`: "cause unknown, probably the app" became a fact (`job-board.md:67`). Add "(probably)". **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 53 | 1 | `job-board` | Opening Cascadeur from a board chat "has not been tried"; today nothing says so (`job-board.md:40`). Add to its open questions. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 54 | 1 | `model-routing` | Stopping a subagent "immediately discards" its findings (`delegation-and-briefs.md:29`); the old page saw one resumed the next morning. Soften. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 55 | 1 | `reserve` | R-034 asks for a row on a page that no longer has it, about the mod Vitae (`reserve.md:38`). Ask: still of interest beside Instinct? If not, archive the item. **Now: answered 2026-12-30: archived.** |
| 56 | 1 | `0007-shared-mods-repository` | "Revisit if GitHub updates fail" already happened on 2026-10-09 and was answered (`0007:35`). Say so. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 57 | 1 | `0011-fae-and-fantasy-mobs` | Removing Born in Chaos became "No [...] MCreator mob packs: Explicitly rejected" (`roster-and-spawns.md:29`). Name only the mod. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 58 | 1 | `0011-fae-and-fantasy-mobs` | Six mods "not taken up" are now "rejected" with reasons nobody gave (`0011:31`). Split the line. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 59 | 1 | `0014-tester-pack-on-packwiz` | The relaunch after a loader update was "untested"; the record states it as fact (`0014:35`), the guide still has it open. Add "(untested)". **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 60 | 1 | `0016-structure-keep-list` | BetterEnd chest loot: "unchecked" became lost (`0016:44`). Add "(unchecked)", or someone builds a replacement for loot that still drops. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 61 | 1 | `AGENTS.md (knowledge)` | Two small rules thinned: proposals are temporary and get folded in once adopted; a mod note goes when its mod goes. Leave out, `curated-mod-notes.md` covers the second. **Now: left: `curated-mod-notes.md` covers it.** |
| 62 | 1 | `lessons` | "A failure that could repeat stays findable as a lesson, even with its cause unknown" is gone from the table in `lessons/index.md`. Your own global rules still say it. Put back for other agents. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 63 | 1 | `Markdown outside knowledge/` | The worldgen lessons no longer load for `terralith.json` and `visualizer/biome-picks.json`, the visualizer ones no longer for `minecraft/local/visualizer/`. Add the paths. **Now: corrected ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 64 | 1 | `Markdown outside knowledge/` | Eleven pointers name a page section that is gone (list below). Repoint, and let a check find them. **Now: corrected ([491](https://github.com/acemagex/Faetouched/pull/491) and [492](https://github.com/acemagex/Faetouched/pull/492)), but for two that were no pointers: the line on fuel is an example, and the host table stands in the archived proposal.** |
| 65 | 2 | `task-branches` | When cleaning up a branch folder says "Permission denied": a session that started in it holds it open until it ends. Put back at step 6 of `git-and-prs.md`. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 66 | 2 | `knowledge-tools` | The scripts of the big session audit lost their names (`session-analytics.md:45`). They are in `reference/sessions/`, which git ignores, so no search finds them. Put back one line. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 67 | 2 | `cascadeur` | Lock the arms and feet a move does not use, or the solver lets them wander. *Back in pull request 387.* **Now: restored earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).** |
| 68 | 2 | `blockbench` | A second Blockbench whose port is taken starts no server and says nothing. *Back in pull request 387.* **Now: restored earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).** |
| 69 | 2 | `cascadeur` | `camera.track` can report `changed: false` without having bound anything. *Back in pull request 387.* **Now: restored earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).** |
| 70 | 2 | `cascadeur` | Wait for the solver with a timer, never a shell sleep loop (`cascadeur.md:174`). Leave out. **Now: left out, as suggested here.** |
| 71 | 2 | `cascadeur` | After editing frame 0 of a loop, copy the pose to the last frame. *Back in pull request 387.* **Now: restored earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).** |
| 72 | 2 | `cascadeur` | Why the handles are locked first: unlocked ones are overwritten by the solver (`cascadeur.md:148`). Put back as a half sentence. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 73 | 2 | `cascadeur` | The first gate said ok to a landing that flew past its ledge (`cascadeur.md:285`). Put back: "the gate does not see a missed landing". **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 74 | 2 | `cascadeur` | Climbing: hips back and up, the knee told where to point. *Back in pull request 387.* **Now: restored earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).** |
| 75 | 2 | `cascadeur` | Limbs solved afresh come out worse than the approved loop's. *Back in pull request 387.* **Now: restored earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).** |
| 76 | 2 | `blockbench` | Self-reviews run too kind (one called a sheet with 36 stray pixels clean). *Back in pull request 387.* **Now: restored earlier ([387](https://github.com/acemagex/Faetouched/pull/387)).** |
| 77 | 2 | `blockbench` | Models for machines go in `minecraft/ldlib2/assets/`, which git ignores, so they are not committed. Put back. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 78 | 2 | `blockbench` | The plugin has only 4 offscreen views; a script must free its own. Put back as a half sentence. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 79 | 2 | `blockbench` | Closing a project unloads all project tools, and can hang at the save question. Put back. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 80 | 2 | `blockbench` | `Undo.cancelEdit()` does not undo; kept in a code comment. Leave out. **Now: left: it stands in the code it concerns.** |
| 81 | 2 | `faetouched-fixes` | Streams Reflowing's jar holds a notice that refuses reading by AI; its own page does not say so. Add one line there. **Now: restored ([493](https://github.com/acemagex/Faetouched/pull/493)).** |
| 82 | 2 | `testing-loop` | Put every command one question needs into one file: a second run starts and queues again. Put back. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 83 | 2 | `refresh-reference` | Take a repository as a mod's source only if its owner is the jar's author or the package matches. Put back. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 84 | 2 | `refresh-reference` | Judge new errors after an update against the last launch on the old jars. Put back. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 85 | 2 | `job-board` | After the app restarts nobody listens to the board until that session gets a message. Put back. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 86 | 2 | `knowledge-tools` | A side session's question card is never updated and can be stale. Put back in `delegation-and-briefs.md`. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 87 | 2 | `model-routing` | A delegated run can search the web, so put nothing private in a brief. Put back. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 88 | 2 | `suite-plan-session` | A new command needs a test that types the command; eight tests of its parts never ran it. Put back in the lessons on rows. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 89 | 2 | `suite-plan-session` | You called the showcase deprecated on 2026-12-08; its page reads as current and its module is on. Put one line on top; ask whether to switch it off. **Now: answered 2026-12-30: with the session that does the pack's files.** |
| 90 | 2 | `task-branches` | A search from the main folder also walks the checkouts in `.tasks/`: use `git grep`. Put back. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 91 | 2 | `task-branches` | Commit messages give only results already run. Put back. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 92 | 2 | `task-branches` | `mod-meta.ps1` lists untracked files too; 28 of its 289 config paths are not in git. Put back, or let the script ask git. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 93 | 2 | `task-branches` | A tool fix found on the way gets its own issue. Leave out, `CONTRIBUTING.md` nearly says it. **Now: left: `CONTRIBUTING.md` nearly says it.** |
| 94 | 2 | `0011-fae-and-fantasy-mobs` | The first sketch of which Twilight mob spawns where, for work still open. Put back in `roster-and-spawns.md`. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 95 | 2 | `0014-tester-pack-on-packwiz` | Prism 12's new hook runs before Java is installed, so the command may find none. Add to the revisit line. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 96 | 2 | `0017-faetouched-fixes` | Why version ranges and separate settings per mod were rejected for our fixes. Put back as one line. **Now: restored ([492](https://github.com/acemagex/Faetouched/pull/492)).** |
| 97 | 2 | `archive/decisions/0010 build log` | How to make the visualizer's item icons: `/iconexporter export 32` in the game. The last export is of 2026-10-27 and holds none of our own items. Put back in `visualizer/README.md`. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |
| 98 | 2 | `archive/decisions/0010 build log` | `/biome shots reshoot`: about seven names fit in one command, and a new run replaces the one still going. Put back as a half sentence. **Now: restored ([491](https://github.com/acemagex/Faetouched/pull/491)).** |

## Notes whose source names a newer jar than the one read (finding 2)

- **The version read is named nowhere:** BCLib, Oh The Biomes We've Gone, FTB Quests, GeckoLib, In Control, Keeper Wisps, ModernFix, Photon, Sodium, Structure Generation Improver.
- **Named only in passing:** Easy NPC, EntityJS, Just Enough Structures, LDLib2, Supplementaries.
- **Done well, as a model:** AgriCraft, "verified at `4.0.29`/`4.0.30`".

## Pointers to sections that are gone

- `.claude/commands/timeline.md:6`: "Session history chart" (now in `session-analytics.md`).
- `.claude/knowledge.json:49` and its twin in `.agents/rules/command-checks.md`: "Working beside another session".
- `art/blockbench/npcs/README.md:74` and `:148`, `prototypes/blockbench-bench/README.md:136`: "Modelling lessons", "Tool quirks".
- `suite/handandhearth/docs/scripts-and-viewers.md:48`: "Fuel: 12 of 8000".
- `tools/tree-hosts-draft.js`: "Host table, rebuilt".
- `prototypes/stint/` (`prospector-script-brief.md`, `trial-2.md` twice, `trial-3.md`): the removed page `apis/suite-stint.md`.

## Wrong today, but not the refactor's doing

- `delegation-and-briefs.md:39` says a scheduled task's model can only be set in the app. The tools take model and effort now.
- `delegation-and-briefs.md:82` reads PDFs with `pdftotext`; `lessons/agent-tools.md` says to give up on them.
- `.claude/agy-routes.json` still sends work without a right answer to Gemini first, which ADR 0019 ended.
- `reserve.md`: R-016, R-045 and R-046 are about the commit gate and the router, both gone.
- `lessons/pack.md:26`, loaded into every session, tells how to reload EMI Accelerator, which left the pack.
- `decisions/0012` names `/biomeshare`; it is `/biome share` now. `decisions/0013` calls Hand and Hearth not yet built.
- `prototypes/test-world/README.md` still lets a session ask you for "a feel", against your later rule.
