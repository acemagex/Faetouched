# Refactor Audit: Design, Systems and Mod Pages (2026-12-25)

What the knowledge refactor of 2026-12-19 and 20 changed or lost in the pages on systems, design, proposals, mods and APIs. The old text is commit `4edcb3a99`, today's is `main` at `373f2c885`. Nothing is changed or restored here. Every finding has a number, so an answer can be "1 yes, 2 leave out, 31 put back".

**Acted on, 2026-12-30** (the author: put back what is lost and still true, check what changed its meaning, ask only the real questions). Every finding ends with what became of it: 78 restored, 64 corrected, 14 asked, 28 left. The number behind it is the pull request. "Asked" means that the question is with the author and nothing has changed yet; 17 of those left stand in places where other sessions work, and are passed on. The text of the findings is as it was on 2026-12-25, "today" included.

Sizes are in KB. A finding that touches two old pages counts in both rows, some of today's pages serve several rows, and the figure for the suite's mods holds all of their own docs. *Changed*: the meaning is another one now. *Lost*: gone, still true and useful. *Ask*: gone, and only the author can say whether it matters.

| Old page | Old | Today | Changed | Lost | Ask |
|---|---:|---:|---:|---:|---:|
| `design/vision.md`, `index.md` | 8.0 | 14 | 1 | 1 | - |
| `systems/gases.md` | 278 | 45 | 7 | 4 | 1 |
| `proposals/gas-mod.md` | 12 | 6.1 | 4 | 1 | - |
| `systems/leshy.md` | 24 | 13 | 2 | 3 | - |
| `systems/mobs.md` | 12 | 11 | 1 | - | - |
| `proposals/custom-mobs.md` | 39 | 7.7 | 1 | 1 | - |
| `proposals/fae-creatures.md` | 57 | 50 | 4 | 1 | - |
| `proposals/fae-places.md` | 61 | 51 | 1 | 1 | - |
| `proposals/fae-glades.md` | 26 | 6.2 | - | 2 | - |
| `proposals/nether-end-twilight-uses.md` | 26 | 6.8 | 1 | 1 | 1 |
| `proposals/worldgen-tuning.md` | 26 | 6.4 | 1 | 3 | - |
| `systems/worldgen.md` | 11 | 18 | 1 | - | 1 |
| `apis/structure-placement.md` | 26 | 12 | - | 1 | - |
| `systems/professions.md` | 3.1 | 5.7 | 2 | - | - |
| `systems/profession-principles.md` | 28 | 14 | - | 2 | 1 |
| `systems/profession-palette.md` | 27 | 8.5 | - | - | - |
| `systems/materials.md` | 16 | 17 | 3 | 2 | - |
| `systems/processing-techniques.md` | 28 | 22 | 1 | 1 | - |
| `systems/factories.md` | 9.0 | 7.4 | - | - | - |
| `proposals/textiles.md` | 8.8 | 8.3 | - | - | - |
| `proposals/suite-magic.md` | 49 | 13 | 4 | - | - |
| `proposals/branching-plotline.md` | 20 | 14 | 1 | 1 | - |
| `proposals/story-delivery.md`, `systems/merchant.md` | 16 | 6.0 | 1 | - | - |
| `proposals/exclusive-choices.md`, `progression-gating.md`, `systems/contracts.md` | 42 | 22 | - | 1 | - |
| `systems/stock-demand.md` | 4.8 | 5.4 | 2 | 1 | - |
| `proposals/stock-demand-market.md` | 29 | 5.4 | 2 | 4 | - |
| `proposals/builder-track.md` | 9.7 | 4.5 | 1 | - | 1 |
| `proposals/recipe-pipeline.md` | 18 | none | - | 1 | - |
| `proposals/systems-suite.md` | 37 | 73 | 3 | 1 | - |
| `proposals/systems-suite-gameplan.md` | 103 | 51 | 4 | 6 | 3 |
| `proposals/systems-suite-components.md` | 58 | 51 | 1 | - | - |
| `apis/mbd2-machines.md` | 25 | 7.8 | 2 | 3 | - |
| `apis/mbd2-file-format.md` | 28 | 28 | 1 | 1 | - |
| `apis/mbd2-kinetic.md` | 14 | 6.9 | 1 | - | - |
| `apis/kubejs-hooks.md`, `create-heat-js.md` | 30 | 22 | 2 | - | - |
| `apis/recipe-types.md` | 19 | 12 | - | 1 | - |
| `apis/mmr-structures.md` | 12 | none | - | 1 | - |
| `index.md` of `systems/`, `proposals/`, `apis/` | 15 | 6.8 | - | - | - |
| mods: the suite's own (8 pages) | 179 | 892 | 6 | 7 | 1 |
| mods: worldgen (17) | 114 | 77 | 5 | 1 | - |
| mods: content, mobs, tools (26) | 157 | 80 | 10 | 4 | - |
| mods: performance (11) | 72 | 39 | - | 1 | 2 |
| mods: KubeJS, EntityJS, Multiblocked2 (5) | 24 | 16 | - | - | - |
| `mods/faetouched_fixes.md` | 83 | 76 | 4 | 3 | - |

All 113 old pages are read whole. With the archived texts of Part Two there are **184 findings: 80 changed, 81 lost, 23 to ask.** 93 of them touch a decision or the words of the author.

**The five that matter most**

- **43 (answered 2026-12-25):** open pull request 329 builds the way of holding a player that the author had answered against. The seat stays, and the camera turn is added.
- **1:** the author's own notes on cast and places are linked nowhere, and the story page contradicts them.
- **50 and 51:** what the author wants from biomes and caves stands on no live page.
- **2 and 3:** two decisions on the suite read as changed, with no words of the author's to show it.
- **4, 5 and 6:** advice stands as the author's decision, or replaces it.

**What came through well.** All 17 gases, all 40 gas reactions, the 298 creatures of the glossary, the places list, 43 techniques (the 44th was dropped by a ruling), the names and defaults of Multiblocked2 and the suite, and nearly all small mod pages, almost word for word. All 55 open tasks of the old backlog are GitHub issues with their full text.

# Part One: The Pages the Refactor Rewrote

Paths are inside `knowledge/` unless they begin with another folder. "Before" is the old page, "today" the live one.

## Changed

1. **Your notes on the cast and the places are linked by no page, and the story page contradicts them.** Your notes of 2026-12-14 (`reference/research/2026-12-14-author-cast-and-places.md`) say of the Unseelie Court: "Nether nobility, not interactable, aggressive"; only the Seelie give contracts. `gameplay/story/cast-and-plotline.md:60` has "Rival pairs (Seelie vs Unseelie) compete for the player's factory output". The creature and place menus also offer Claude's shortlists without a word of the notes. Older than the refactor, which kept the gap. → **Put back** one line on top of the four pages: the notes come first where they differ. **Ask:** do the Pale Huntsman and the Ember Countess stay as patrons? **Now: Restored (501, 502).** Question 2.
2. **Your rule of no blocks or items inside the mods was turned round.** Before (`proposals/systems-suite-gameplan.md:479`), your decision 9: "no blocks or items are defined inside the mods." Today (`gameplay/suite-roadmap/index.md:50`): "Suite mods **may** register generic, pack-agnostic mechanic primitives", "so every mod plays standalone without KubeJS". Most mods do register some now, but Effluvia's and Haft and Helm's own docs say that a pack has to. The page says "Amended" and gives no words of yours. → **Ask:** did you change it, and do those two stay mods that need a pack's scripts? **Now: Corrected (502).** Question 1.
3. **Your two floors for ore became one.** Before (`systems-suite-gameplan.md:471`): "both floors for ore." Loose surface deposits stay normally mineable, and a vein can always be finished without skill. Today (`gameplay/enchanting-and-mining.md:53`) the floor "is preserved" by the second half alone. The ruling behind it (2026-12-20) speaks of loose tin only. → **Ask:** does the first floor still hold for the ores after tin? **Now: Corrected (502).** The page says that the rule for later ores belongs to the task on materials.
4. **Your market rule is rewritten and listed as "naive".** Before (`systems/stock-demand.md:34`): "the acceptance rate and the payout rate both step up", and a drop "resets to step 1". `gameplay/economy.md:32` gives the rule as yours without the payout step, and with "penalizing drops" for the reset. The table below it sets your own rule under the heading "Naive Rule" against the simulator's advice. The old page said "None is decided." → **Put back** your rule in full, then the advice as advice you have not answered. **Now: Corrected (502).**
5. **A "mandatory" clean-room rule stands where you gave a go-ahead.** Before (`proposals/suite-magic.md:100`), you on Rift Wizard: "we can use whatever is accessible to save some suffering here"; only copying its code, names, text and art was ruled out. Today (`gameplay/magic.md:42`): "Rift Wizard 3 clean-room IP policy (mandatory)", with an audit at the end. Clean-room means not looking at the source at all. → **Correct:** reading and mirroring the mechanics is allowed, copying content is not. **Now: Corrected (502).**
6. **The Carpenter's border and charcoal are stamped as your call.** You added the profession, no more. Before (`systems/professions.md:25`): "where the line between the two falls, whether the Carpenter gets its own NPC and whether it takes charcoal are open". Today (`gameplay/professions/index.md:37`, `craft-designs.md:45`) "Added by author call on 2026-11-30, splitting forestry at tree fall", charcoal included. → **Correct** both: the split is the researchers' advice. **Now: Corrected (502).**
7. **A page tells the reader to press F3+T, which hangs this pack.** `technical/suite-bridges/suite-tendon.md:36`: "reload in-game with `F3+T`". `lessons/kubejs.md:27` and several other pages warn against exactly that. The refactor wrote the line. → **Correct:** restart the game. **Now: Corrected (503).**
8. **A machine keeping an item's grade is called "verified"; it isn't.** Before (`apis/mbd2-machines.md:83`): "Whether item outputs keep data components (purity, grade, provenance) isn't checked." Today three pages (`technical/mbd2/mbd2-machine-design.md:41` first) say "Verified working through MBD2 item outputs". The test only showed that a script can write them afterwards. → **Correct:** a script can; the recipe's own output is untested. This matters for every graded ware. **Now: Corrected (503).**
9. **Gravestone is called disabled; you switched it back on.** `technical/mods/mobs-and-combat/keeper_wisps.md:38` and `:68` say "disabled". Both Gravestone mods are on since your revamp of 2026-12-17. → **Correct. Ask:** which mod handles a death, Gravestone, Keeper Wisps or both? **Now: Left.** Keeper Wisps has left the pack, so Gravestone alone handles a death.
10. **The quest page says a bridge works that is expected to fail.** `technical/mods/core-and-tooling/ftbquests.md:38` says AStages FTB Quests "bridges them." Two live pages and the archived note ("It will probably fail when a reward is claimed") say otherwise. → **Correct**, with a link to `gameplay/progression/stage-mechanics-reference.md`. **Now: Corrected (503).**
11. **The plot's cast keeping "original titles" is stamped as your call.** Your call of 2026-12-16 covers creatures: they keep their folklore names. `world/folklore/index.md:20` adds "the main plotline's cast uses original titles (author call, 2026-12-16", while your notes name Oberon and Titania. → **Correct. Ask:** do the king and queen keep those names? **Now: Corrected (501).** The names of the draft are open; question 2.
12. **BetterEnd's and BetterNether's stations are "disabled" on four overview pages; nothing disables them.** Before (`mods/betterend.md:78`): "only its machines are to be disabled and hidden", "Not done yet". `technical/mods/worldgen/index.md:16`, `bclib.md:26`, `gameplay/materials/index.md:25` and `gameplay/processing/index.md:39` tell it as done; the detail pages have it right. No issue holds the job. → **Correct**, and open an issue. **Now: Corrected (502).**
13. **The Nether as Unseelie lands and the End as the Veil's edge read as fact.** Before (`design/vision.md:53`): "Where the dimensions sit in the story is still open. Claude proposed" it. Today `world/index.md:14` and `world/worldgen/index.md:14` state it. Your lean, to rework both with many biomes off, stands nowhere. → **Put back** "(proposed)" and your lean. **Ask:** do your notes of 2026-12-14 settle the Nether? **Now: Corrected (501).**
14. **Cold iron "accepted for now" became a "settled invariant".** Before (`systems/materials.md:38`): "accepted for now, and may change later." Today it stands under "Settled Material Invariants" (`gameplay/materials/index.md:18`). → **Put back** "for now, may change later". **Now: Corrected (502).**
15. **The set-aside professions design creeps back as settled.** Before (`systems/professions.md:28`): "no rule of the old design carries over unless the author picks it again." That sentence is gone, and `gameplay/professions/reusable-patterns.md:63` calls one of the old rules "Settled author principle (2026-11-18)". → **Put back** the sentence, and mark the rule as not picked again yet. **Now: Corrected (502).**
16. **The researchers' menu for the crafts reads as the design.** Before (`proposals/systems-suite.md:26`): "It is a menu for the author to cut from." `gameplay/professions/craft-designs.md:17` calls the same content "Faetouched-specific gameplay designs". → **Put back** one line on top: a menu; only what carries a date of yours is chosen. **Now: Corrected (502).**
17. **Equipment building: you put off all of it, the page only a part.** Before (`systems-suite-gameplan.md:486`): "We will solve equipment building later". `gameplay/suite-roadmap/haft-and-helm.md:44` puts off only the "exact crafting ritual", and `:27` states "haft geometry decides tool function" as core, a researchers' idea. Open pull request 310 builds the assembly now. → **Ask:** is the haft rule what you want? **Now: Corrected (502).** Assembly is built since; only the haft's shape is marked as an idea.
18. **Every status shown as a quale: your rule became optional.** Before (`proposals/suite-magic.md:96`): "A qualia should be granted while a status or resistance is active." Today (`gameplay/magic.md:26`) "using optional pack Heddle outcomes", "only where the pack wants Qualia display". → **Put back** your sentence. **Now: Corrected (502).**
19. **The Merchant as an Easy NPC: open before, "settled" now.** Before (`design/vision.md:55`): "Open: how to call and dismiss him, and whether he is an Easy NPC." Today `gameplay/story/merchant-and-delivery.md:29` heads it "Settled NPC & Contract Stack" and `:34` calls trades "verified from jars & playtest", though they were read from a web page. `easy_npc.md:23` still says "Nothing decided." → **Ask:** is it settled? **Now: Corrected (502).**
20. **Gas feeding AgriCraft crops is called "live today"; nothing is built.** `gameplay/suite-roadmap/effluvia.md:48`: "Settled AgriCraft route (live today)". You chose the route from below; how the gas then acts was left as a question for the building (`proposals/gas-mod.md:87`). `agricraft.md:43` gives one answer as yours. → **Correct:** chosen, not built, the way it acts is open. **Now: Corrected (502).**
21. **Gas rules marked "Keep?" for you became plain rules.** The builder's own readings, in `gameplay/gases/reactions.md:30`, `:31`, `:35` and `:106`: a thunderstorm at noon counts as night, melted ice leaves air in the Nether, only `stained_glass` shades, moving scalding steam cools sooner. → **Ask:** keep all four? **Now: Corrected (502).**
22. **Ideas without a first user became "retired".** Before (`proposals/systems-suite-components.md:487`): "with no user under the direction decided so far". Today (`suite-roadmap/deferred-and-compat.md:49`) they stand with the ideas you turned down, "so future sessions do not re-propose them". Batch tracking, verdicts, pacing and illusions are meant. → **Correct:** two lists, "turned down" and "waits for a user". **Now: Corrected (502).**
23. **A draft's six points became a must for every creature.** Your rule: new mobs are mechanically engaging, "never a new model on zombie behaviour" (`proposals/custom-mobs.md:65`). The six points were Claude's test for it. `world/creatures/index.md:23`: "**Every custom mob must pass the 6-point Engagement Checklist:**" → **Ask:** a rule for all, or a guide for the big ones? **Now: Corrected (501).** The page calls the six points our own test, not the author's rule.
24. **An untested worldgen idea reads as the method, and uses a function that crashed world creation.** `world/worldgen/tuning-ladder.md:54` says to blend terrain with `mix`; `lessons/worldgen.md:33` says that this crashed world creation. Gone are "none is tested" (`proposals/worldgen-tuning.md:92`) and that you dropped terrain stretching after seeing it. → **Correct:** not built, untested, put off by you, vanilla functions only. **Now: Corrected (501).**
25. **The wrong reason why C2ME's graphics-card add-on is off.** It hangs worlds beside Structure Generation Improver, which is why you switched it off on 2026-12-18. `fixes/docs/worldgen-and-c2me.md:62` gives only slightly different caves as the reason, and issue 47 invites switching it on. → **Put back** the hang, there and in the issue. **Now: Restored (503).** On the page of Structure Generation Improver; the page in `fixes/` is passed on.

## Lost, Still True and Useful

26. **"Vanilla progression stays largely untouched" is gone from the pitch.** Before: `design/vision.md:12`. Today nowhere, while `vision/pack-vision.md` speaks of rebalancing the modded systems. Without it, vanilla progress looks free to change. → **Put back** in the pitch. **Now: Restored (502).**
27. **Two rules of yours for recipes and items.** Before (`systems/materials.md:40`): "Every recipe starts simple and the author decides where to deepen it."; `:39`: "no new items are added to stand in for renamed ones". Today (`gameplay/materials/index.md:23`) only the starting simple and the vanilla names are left. → **Put back** both halves. **Now: Restored (502).**
28. **When a process should use a gas.** Before (`systems/profession-principles.md:132`): "where a gas gives the player a problem to solve", "not decoration", and at least three reactions for each gas (your request). → **Put back** in `gameplay/gases/index.md`. **Now: Restored (502).**
29. **Why enchanting is to be replaced.** Before (`proposals/systems-suite.md:45`): "The author wants first a way of using tools that a player can get better at", which an enchantment then bolsters. The page has the ban on flat bonuses, not this. → **Put back** in `gameplay/enchanting-and-mining.md`. **Now: Restored (502).**
30. **That nobody may need the market.** Before (`systems/stock-demand.md:16`): "nothing on the builder track should depend on it". The questions what coins buy, and whether anything bought is required, went too. → **Put back** in `gameplay/economy.md`. **Now: Restored (502).**
31. **What values on creatures are for.** Before (`systems-suite-gameplan.md:326`), you: "for a breeding system with inherited and mutating traits and for enemies scaled by quest progress." Both are built in Qualia, but no page names a use. → **Put back** in `suite-qualia.md`. **Now: Restored (502).**
32. **How the Leshy should move.** Before (`systems/leshy.md:108`), you: "Make sure these animations have good weight and a quick but noticeable wind up." Today nowhere, while its fight moves are being built. `prototypes/leshy-moves/states.md:5` sends the reader to a page that is gone. → **Put back** in `world/creatures/leshy-design.md`. **Now: Restored (501).**
33. **Why the rhythm mechanic was dropped.** Before (`mods/knack.md:72`), you: "a rhythm system in Minecraft isn't gonna be particularly enjoyable." Today only that Tempo is archived. → **Put back** the reason, or a new craft on a beat looks welcome. **Now: Restored (502).**
34. **Version ranges between the suite's mods are to be closed before a release.** Your answer 155. Today nowhere, and `tools/suite.js:566` says "bounded ranges are the author's choice, not made". → **Put back** in `suite/README.md`. **Now: Restored (502, 503).**
35. **Icarus: slower wings, and why.** You want flight slow enough to balance travel on the ground and spare chunk generation. That, and the trap that `wings_speed` "is a push, not a speed" and saves only with the game closed, stand only in the archive and issue 50. → **Put back** beside the flight fix in `fixes/docs/runtime-and-ui.md`. **Now: Restored (503).** A page of its own; question 7.
36. **The Nether gas ceiling at Y 120.** It was set for vanilla's roof; here the roof is near Y 250, so gas stops in mid-cavern, and the old page said "the author may want this changed". Today the number stands alone (`catalog-and-simulation.md:76`). → **Put back** the reason. **Ask:** change it? **Now: Restored (503).** Question 5.
37. **Is carbon dioxide too strong on crops?** It ticks a crop "some 30 times the game's own rate" (`systems/gases.md:797`) and is never used up. The question to you is gone. → **Put back** under "Reaction balance". **Ask:** accept? **Now: Restored (502).** As open points on the page.
38. **The recipe generator is built.** It matched all 105 metal recipes and waits for one test in the game. `gameplay/processing/index.md:20` says only that its proposal was archived, and `ideas.md:38` offers it as undone. → **Put back. Ask:** refused, or only waiting? **Now: Restored (502).**
39. **Trap: a machine repeats its first modified recipe.** A Multiblocked2 machine scaled only by a script keeps the first run's numbers while it works on, unless `alwaysModifyRecipe` is on. `mbd2-machine-design.md:30` recommends such scripts. → **Put back** there. **Now: Restored (503).**

## Questions

40. **Are the rulings of 2026-12-19 and 20 yours as written?** The refactor's commits list "author rulings" with none of your words: items of BetterEnd and BetterNether stay open, the strict builder and engineer tracks are dropped, Exaltation is out, Ore Growth is out, loose tin is out, Sequenced and Astral mining are out, gas inside blocks stays open, decision 9 is amended (number 2). Live pages rest on all of them. Is any of them wrong? **Now: Asked.** Question 1.
41. **Do you still want the stop to play and judge?** Before (`systems-suite-gameplan.md:452`): skilled mining, graded ore and a hand-worked textile chain are played, and only then "Whether to go on is decided". **Now: Left.** Overtaken: the author has ordered the next mods since.
42. **Does AgriCraft stay beside Trellis?** Your call of 2026-11-30 was to work with it; `deferred-and-compat.md:41` says "only if AgriCraft remains". **Now: Asked.** Question 3.

## Patterns

Counted over all 184 findings by their main fault; one can show two patterns, and some show none.

1. **The word of doubt goes.** "For now", "untested", "likely", "not decided", "Keep?" drop out, and a plan reads as built or a guess as proven. 34 findings, the largest group.
2. **"Author call" grows.** The stamp spreads from what the author said to the advice beside it, by Claude, a researcher or the simulator. 14.
3. **The rule stays, the reason goes.** So does the wish behind it: the page counts 43 balance files and not what they balance. 25.
4. **One page says more than the page on the thing itself.** Mostly an overview: one line turns "to be disabled" into "disabled", and later corrections reach the detail page only. 11.
5. **A page archived as done takes its living parts along.** Goals, traps and open questions of adopted proposals have no live home. 27, most of them in Part Two.

## Rules for the Next Time Pages Are Shortened

1. A doubt word is part of the fact. "For now", "untested" and "not decided" are kept, or the whole sentence goes.
2. "Author call" stands only on what the author said, with the date and, where it is short, their words. Advice says whose it is.
3. A rule keeps its reason in half a sentence.
4. Before a page goes to the archive, its goals, traps and open questions each get a live line or an issue.
5. After a rewrite, a second reader compares old and new claim by claim, and overview lines against the detail pages.

<!-- end of the front part -->

# Part Two: Texts Archived Before the First Public Commit

These were in the archive already at `4edcb3a99`, so the later refactor did not remove them; the first wave did. Compared is whether what was adopted, decided or left open stands on a live page. For the old log and backlog only decisions, warnings and open tasks count, and an issue counts as a home.

| Old text (`archive/`) | Size | Changed | Lost | Ask |
|---|---:|---:|---:|---:|
| `biome-distribution.md` | 44 | 2 | 1 | 1 |
| `caves.md` | 35 | 1 | 3 | - |
| `tree-hosts.md` | 39 | - | 1 | 1 |
| `twilight-biomes-overworld.md` | 40 | 2 | 1 | 1 |
| `custom-structures.md` | 21 | - | 1 | - |
| `quest-gases.md` | 22 | 3 | 2 | - |
| `profession-crossings.md`, `profession-questlines.md` | 458 | 4 | 2 | 1 |
| `now-2026-12-19.md`, `backlog-legacy.md` | 351 | 3 | 4 | 6 |
| `log-2026-q4.md` | 698 | 6 | 16 | 2 |
| `ideas.md`, and `index.md`, `now.md`, `log.md`, `backlog.md` (stubs) | 28 | - | - | - |

Both profession tables lie unchanged in the archive. Their rules, notes and exceptions are compared whole; of the plain data rows 102 of 814 chain steps, about 70 of 377 questline steps, 59 of 219 materials and 9 of 45 milestone parts are read. `gameplay/professions/index.md` says where the data is.

## Changed

43. **How the Leshy holds a player: a pull request is building what you turned down.** You were asked twice on 2026-12-17: it holds a player who rides the Leshy itself ("we can do A and if it looks wrong we can go fromt here"), with the camera always turned (178: "B"). No live page has either. `prototypes/leshy-moves/README.md:58` says "**The player does not ride the Leshy.**", and open pull request 329 builds the unseen seat, with no camera turn that I found. It gives a reason: the game would let the first rider steer. → **Answered on 2026-12-25** (asked by the delegating session): "1. A", which is "Keep the seat and add the camera turn". It was chosen over "Ride the Leshy itself, with the camera turn" and "Keep the seat, no camera turn". The session that owns the creature pull requests builds the turn and writes both decisions into `leshy-design.md`. **Now: Left.** Answered on 2026-12-25 and built.
44. **Momentum's stalled bar is shown as open; you answered it.** You: "A stalled momentum bar can last for 1 second". `suite-knack.md:37` says it "remains open". → **Correct.** **Now: Corrected (502).**
45. **Terralith is said to own the caves.** `world/worldgen/index.md:18` and two more. About 70% of the open space is carved, almost all by YUNG's Better Caves, and the pack changes both. → **Correct.** **Now: Corrected (501).**
46. **Quenching makes scalding steam, not steam.** Before (`archive/proposals/quest-gases.md:129`): "quenches make scalding steam". `techniques-extraction-and-thermal.md:56` has the harmless one. → **Correct.** **Now: Corrected (502).**
47. **The land shares on the page are from before the balancing.** `biomes-and-injectors.md:91`. → **Correct** with the last result. **Now: Corrected (501).**
48. **Twilight's structures and features are said to stay in its own dimension.** `twilightforest.md:25`; the pack rewrites eleven tags because they do reach the overworld. → **Correct.** **Now: Corrected (501).**
49. **What a pair or trio chain may use.** The old rule allowed the cores of all its professions; `reusable-patterns.md:39` forbids them. → **Put back**, if such chains stay. **Now: Restored (502).**

## Lost, Still True and Useful

50. **What you want from the biome layout.** About equal shares for every land biome (half to twice an equal share; 102 of 109 met it), patches from small to massive, small pools of any biome inside large ones, and some kept rare: the skylands, `mirage_isles`, `mushroom_fields`, and eroded borealis at a tenth. Today `world/worldgen/biomes-and-injectors.md:40` counts the files that do this ("`balance_*` (43)") and not what for. → **Put back** as a short section there. **Now: Restored (501).**
51. **Your cave design has no live page.** Large caves and tunnels, thicker pillars, about 85% cave biomes, deep-ocean caves kept, no deep dark and no ancient cities, at a quarter to a third more generation time. The files are in the pack; the reasons are only in `archive/proposals/caves.md`. → **Put back** as a small page `world/worldgen/caves.md`. **Now: Restored (501).**
52. **Ores tied to a surface biome should mostly fail underground.** Cave biomes fill about 86% of the noise caves, and an ore's biome check looks at the cave biome. Cinnabar and mountain nickel are reckoned by surface share alone (`metals-and-ores.md:62`). Worked out from the files, not seen in the game. → **Put back** there and in issue 12. **Now: Restored (501).**
53. **What a claim raid is.** Your idea of 2026-11-27: win a raid that fits the biome, get a token for a ward that allows tiered blocks there. Three pages mention claim raids, none explains them, and one lists them under "Not Planned" (`deferred-and-compat.md:57`). → **Put back** in `ideas.md` and issue 27. **Now: Restored (502).**
54. **Dungeons still generate in one cave biome.** You decided that dungeons go (`decisions/0016-structure-keep-list.md:37`). Terralith's Infested Caves have a dungeon feature of their own, 12 tries in each chunk, which the pack's removal file doesn't name. Checked in the jar, not in a world. → Open an issue: one line in one file. **Now: Left.** A data change, not a page; passed on as a follow-up.
55. **Your test rules and your answers have no signpost.** The nine rules for test lists are kept, but no `AGENTS.md` or lesson points to them any more; the old log named that as the reason they were broken before. The file with your answers word for word (`reference/research/2026-12-12-author-answers.md`) is named by no live page. → **Put back** one line for each in `AGENTS.md` and `suite/AGENTS.md`. **Now: Asked.** Question 5 of the first audit, for the pointer to the test rules.
56. **Two of your wishes for the Leshy.** It breaks down trees in its way at a sprint without slowing, and its head or a hand can follow a target of its own. → **Put back** in `leshy-design.md`. **Now: Restored (501).**
57. **Switching off a biome takes its trees along.** You wanted every wood of a disabled biome to grow in one that stays. The steps in `biomes-and-injectors.md:60` don't name the tool that sees to it. → **Put back** `node tools/apply-tree-hosts.js --check`. **Now: Restored (501).**
58. **Two pack files are full copies of mod files.** `better_cave.json` and `pillars.json`, with one or two numbers changed. An update of Better Caves or Terralith would have no effect, silently. → **Put back:** compare both at each update. **Now: Restored (501).**
59. **AgriCraft Create Compat may harvest each crop twice.** AgriCraft holds the same code. The archived note says "Settled by removing this addon"; it is still on. → **Ask:** remove it? **Now: Asked.** Question 17 of the first audit.
60. **Why the twelve rebuilt biomes keep Twilight's IDs.** The leaf colours go by ID. → **Put back** in `twilightforest.md`. **Now: Restored (501).**
61. **Nothing stays loaded at the world spawn since Ksyxis.** `prototypes/test-world/README.md:131` tells test writers to rely on it. → **Correct.** **Now: Left.** Already right on `main`.
62. **A quest can't ask for "at least" a grade by itself.** It needs a script (`FTBQuestsEvents.customTask`). → **Put back** in `stage-mechanics-reference.md:56`. **Now: Restored (502).**
63. **The Cascadeur bridge is patched by hand on this PC.** An update loses the patches. Open pull request 387 already puts this back. → Nothing to do. **Now: Left.** Pull request 387 has it.
64. **A shared milestone closes each tier.** One object with a part from every profession, the only place where each craft is needed. → **Put back**, if you still like it. **Now: Restored (502).**

## Questions

65. **Should testers be told not to press Neruina's "Report Issue"?** It can file a public report on another project's page. **Now: Asked.** Question 21 of the first audit.
66. **May the showcase's scripts and tests go?** You called it deprecated; sessions still mended it on 2026-12-24. **Now: Asked.** Question 26 of the first audit.
67. **Do the tree homes that Claude picked in November stand?** They waited for your word; `tools/tree-hosts.json` no longer says so. **Now: Asked.** Question 4, all five together.
68. **May three leftover settings be tidied?** Chunks Fade In is installed but switched off in its config, an old JEI file is unread, and Lithostitched's debug messages are still on. **Now: Asked.** Question 8; its third setting is question 25 of the first audit.
69. **Are `willow_forest` and `grassland` fine since the balancing?** Nine rows to spread them waited for your approval. **Now: Asked.** Question 4, all five together.
70. **Would the pack ever take Create Aeronautics, and do you want a CurseForge key for the mod scout?** Both questions are gone. **Now: Asked.** Question 9.
71. **Do you still want more open land, a coast and something warm or dry?** The old list of gaps is from before your biome review. **Now: Asked.** Question 4, all five together.
72. **Should rivers keep their biome inside a pool?** Pools rename the stretch they cover. **Now: Asked.** Question 4, all five together.
73. **Keep the spooky forest's bare look, or more Twilight oak?** It waited for your look in the game. **Now: Asked.** Question 4, all five together.
74. **May the five old milestones stand as candidates in the story outline?** Veil Lantern, First Consignment, Market Engine, Regalia, Veil Gate; the outline has three open slots. **Now: Restored (502).** As ideas, not as candidates chosen.

# Appendix

## A. Smaller Findings of Part One

The first 35 can still mislead a session; the rest do little harm. Unless a line says otherwise, the suggestion is to correct it, or to put it back as a short line.

75. (changed) The machine generator is said to check something it doesn't. `technical/mbd2/mbd2-file-format.md:80`, under "Checks Enforced": "every state name used by scripts is explicitly present in `children`". `tools/mbd2-gen.js` never reads scripts; the old page gave this as a list to check. A wrong name fails without a word. → **Correct:** check it yourself. **Now: Corrected (503).**
76. (changed) Shader checks that you closed are shown as open. Before (`mods/heddle.md:95`): "I'll let you know if there are problems". Four lines in Heddle's and Stint's docs still call them unseen or open, for example `suite/stint/docs/woodcutting-and-roadmap.md:56`. → **Put back** "taken as working until the author reports a problem" in `suite/heddle/docs/testing.md`, and correct the four. **Now: Left.** Passed on: others work in that place now.
77. (changed) The block-logging mod is parked "permanently", for a reason you didn't give. Before (`proposals/gas-mod.md:82`): the other options "stay here in case that changes". Today (`effluvia.md:49`): "Permanently **parked** (author call, 2026-11-27 — too high maintenance against Lithium/Sodium/C2ME)." → **Correct:** not worth a new mod now, kept in case that changes. **Now: Corrected (502).**
78. (changed) Your review of the disabled Alex's Caves items became "hide". Before (`mods/alexscaves.md:60`): "The author reviews them later", to adopt, hide or leave. Today (`alexscaves.md:59`): "hide disabled biomes' items/recipes/advancements". → **Correct:** you go through them (issue 19); until then they stay visible. **Now: Corrected (503).**
79. (changed) "No separate builder system for now" lost its "for now". Before (`proposals/builder-track.md:55`) it waited for the economy design. Today (`vision/builder-guidelines.md:16`): the pack "does not maintain" one. → **Put back:** whether builders can sell their goods waits for the economy. **Now: Corrected (503).**
80. (lost) What each profession covers. Only ten names are left (`gameplay/professions/index.md:37`); the old table said what an Artificer or a Mason does. → **Put back** a few words after each name. **Now: Restored (503).**
81. (lost) Why three Alex's Caves biomes are off. Before (`mods/alexscaves.md:56`): "for thematic reasons (the author's call)". Today they are just listed. → **Put back.** **Now: Restored (503).**
82. (lost) Three costs in the open choice of progression. A player who joins a party later gets no stage; a locked recipe looks craftable in EMI; stages as mere signals give up your choice of 2026-10-24. → **Put back** in the table of `gameplay/progression/stage-gating.md`. **Now: Restored (502).**
83. (lost) Knack or stint? Before (`systems-suite-gameplan.md:317`): "A knack turns skill into throughput; a stint turns skill into quality." It is the test for where a new skill idea belongs. → **Put back** in `gameplay/enchanting-and-mining.md`. **Now: Restored (502).**
84. (lost) Trap: a placed machine keeps its old parts list. After `/mbd2 reload_machine_projects` an added slot is missing on machines already placed. → **Put back** in `mbd2-kubejs-and-testing.md:63`. **Now: Restored (503).**
85. (lost) Trap: EntityJS can't use up a right-click. The game's own action always runs after `onInteract`, and `modifyEntity` does nothing for a method the creature overrides. → **Put back** in `world/creatures/custom-mob-engineering.md`. **Now: Restored (503).**
86. (lost) Trap: worldgen files reach every world of the instance. New chunks of an old world too, so worldgen settles before the first real world. → **Put back** in `tuning-ladder.md`. **Now: Restored (501).**
87. (lost) Trap: the gas test rig wipes its box. It overwrites what stands there, and `clear` doesn't mend blast damage outside. → **Put back** in `testing-and-open-items.md`. **Now: Restored (503).**
88. (ask) Does joining a server fail with Heddle's test switch on? An old note said so, no page does, and nobody has checked. You keep the switch on. **Now: Left.** Passed on: others work in that place now.
89. (ask) May friends share the professions out in one quest team? The question was to be raised again with the smaller quest line, and is gone. **Now: Left.** The scope of progress in a group is open on the page, and progression is a later task.
90. (ask) May the Merchant also buy a builder's goods, or does that stay set aside? Clocks, chimes and paintings were the old examples. **Now: Restored (502).** As an open question on the page.
91. (changed) `betterend.md:25` calls the Eternal Portal a "return ritual"; it also opens the way into the End from any other dimension (read in the jar). Correct. **Now: Corrected (503).**
92. (changed) `chains-and-catalogue.md:44` makes cold iron from bog iron; the old road was bog iron to steel to adamant. Correct. **Now: Corrected (502).**
93. (changed) `hand-and-hearth.md:48` "Exposes" a query for the nearest site; it isn't built. Say so. **Now: Corrected (502).**
94. (changed) `gases/testing-and-open-items.md:48` counts the core simulation as confirmed in the game, though spec 5 never ran there; the scald, about 15 quest-gas rules and the gas-reading blocks are missing from "Still unchecked". Put back. **Now: Left.** Overtaken: the port to Effluvia is a new list to check, and the page has it.
95. (changed) `machines-and-gear.md:54` lists machines of the set-aside professions design as "Planned consumers". Cut to the steam rule, or ask whether they are planned. **Now: Corrected (502).**
96. (changed) Gas inside host blocks: open on `gases/index.md:36` and `suite-roadmap/index.md:38`, left out on two later pages. Make them agree. **Now: Corrected (502).**
97. (changed) `suite/heddle/docs/architecture.md:84` lists the vein outline and planing as your open choice; both are settled. Correct. **Now: Left.** Passed on: others work in that place now.
98. (changed) `suite-qualia.md:40`, the test files to strip before a release: the groups `h12_*` and `h13_*` are missing. Put back. **Now: Corrected (503).**
99. (changed) `alexscaves.md:40` says cabins generate and chests hold tablets; the keep list ended both. The map trades are still on. Correct. **Now: Corrected (503).**
100. (changed) "Sources" on ten mod pages name the installed jar; the facts were read in an older one. Put back the version read. **Now: Left.** Pull request 493 has it.
101. (changed) `fixes/docs/runtime-and-ui.md:122` and `:130` call two race fixes "Proven"; the race was never reproduced, and one named test case isn't in the code. Correct. **Now: Left.** Passed on: others work in that place now.
102. (changed) `worldgen-and-c2me.md:62` says "traced" where the old page said likely; that the processor differs from itself in 43 chunks is gone. Correct. **Now: Left.** Passed on: others work in that place now.
103. (changed) Cancelling a recipe by script and the look of fillers lost "untested in game" (`mbd2-machine-design.md:44`, `:50`). Put back. **Now: Corrected (503).**
104. (changed) `leshy-design.md:47`: there is no clip `.0`, and a stop slides 0.85 to 1.1 blocks, more than the "worst case". Correct. **Now: Corrected (501).**
105. (lost) The worst market exploit (taking the intake away keeps the step: 276% of steady pay) is not in `economy.md`, and is still the prototype's default. Put back. **Now: Restored (502).**
106. (lost) Wood chips multiply without end through five recipe loops. Put back in `createdieselgenerators.md`; ask which recipe goes. **Now: Restored (503).** Which recipe goes belongs to the task on recipes.
107. (lost) AgriCraft: a plant in the wrong fluid shrinks back; what each way of sensing gas shows the player. Put back in `agricraft.md`. **Now: Restored (503).**
108. (lost) Millstone: every side is alike, it takes only what it can mill and gives only its output. `factories.md:68` asks it again. Put back. **Now: Restored (502).**
109. (lost) Server configs in `minecraft/config/` work for every world here, though the mod's comment says per world. Put back in `createoreexcavation.md`. **Now: Restored (503).**
110. (changed) `leshy-design.md:34` "Never shrinks into blocks" should be "never grows". **Now: Corrected (501).**
111. (changed) `guardians.md:16`: some "Author Calls" are defaults you were told of and let stand. Say so. **Now: Left.** Passed on: others work in that place now.
112. (changed) `world/creatures/candidates.md:67`: the stalled wheel is marked as the default; the old default was only "a light touch". **Now: Corrected (501).**
113. (changed) `world/creatures/candidates.md:35` "Already Covered" by Twilight creatures that have no spawns yet. **Now: Corrected (501).**
114. (lost) The Leshy's way-finding gives up at a wall about 40 blocks long. Put back in Instinct's docs. **Now: Left.** Passed on: others work in that place now.
115. (lost) The Leshy's locomotion report has outdated figures; the page no longer warns. **Now: Restored (501).**
116. (lost) The meaning of the glossary's roles (neutral, spirit of place, event) is gone from `folklore/index.md`. **Now: Restored (501).**
117. (lost) So is the key to the places list ("realm" is the overworld, S, M and L). **Now: Restored (501).**
118. (changed) `dimensions.md:28`: the drying rack is "never a step" in a chain, not "never a mandatory step". **Now: Corrected (501).**
119. (lost) Fae glades: your request ("discreet NPCs, not the main quest givers", nobody locked out by chance) is not on the page. **Now: Restored (501).**
120. (lost) Terrain work comes after biomes, by your word; and biomes on narrow climate ranges vanish when a terrain mod moves them. **Now: Restored (501).**
121. (lost) Dynamic Trees' filter round structures misses `cave_rooted_tree`. **Now: Restored (501).**
122. (lost) Oreberry bushes do grow in the rebuilt Twilight biomes, so their six recipes are a live leak. **Now: Restored (501).**
123. (ask) Is the End to be quiet, or dangerous too? The old page also wanted a small spawn test before the Nether is designed. **Now: Restored (501).** As an open point on the page.
124. (ask) Are more Nether or End terrain mods on the table? Which ones clash stands only in a research file. **Now: Restored (501).** As an open point on the page.
125. (lost) Why Mekanism was not taken (its gases can't run in Create pipes); three others were skipped, not rejected. **Now: Restored (502).**
126. (changed) `gases/index.md:35` "8-for-8" was "8 for now". **Now: Corrected (502).**
127. (changed) `effluvia.md:24` leaves out your first reason for the port: the limits of KubeJS. **Now: Corrected (502).**
128. (changed) `prototypes/gases/specs/design.md:195` lists five answered questions as "Still open". **Now: Corrected (502).**
129. (ask) Small gas questions that nobody asks any more: a thin sheet that stays, whether a small hydrogen cloud chains, retuning a collector. Do any matter before Effluvia takes over? **Now: Restored (502).** As open points on the page.
130. (changed) `world/worldgen/index.md:30` calls the BetterNether and BetterEnd items an unresolved conflict; `dimensions.md:27` has the ruling. **Now: Corrected (501).**
131. (lost) What BetterEnd adds to vanilla End biomes changes by datapack, not by config. **Now: Restored (501).**
132. (lost) A block that a script demands probably doesn't show in the recipe viewer. **Now: Restored (503).**
133. (changed) `create-and-mod-hooks.md:32` "can be added" by no script was "no KubeJS builder was found". **Now: Corrected (503).**
134. (changed) `mbd2-kinetic.md:50`: a deduction and an untested half shaft read as seen. **Now: Corrected (503).**
135. (lost) `tools/mbd2-gen.js` refuses the filler looks that the design page recommends. **Now: Restored (503).**
136. (changed) That explosions fire no `BlockEvents.broken` was read, not seen. **Now: Corrected (503).**
137. (lost) The pack doesn't use Multiblocked2's node graph. **Now: Restored (503).**
138. (changed) `agricraft.md:49`: switching off its metal crops now waits for our own plants; the old advice was to do it first. **Now: Corrected (503).**
139. (lost) The fertilizer lock stops growth, not crossbreeding or seeds. **Now: Restored (503).**
140. (changed) "Not seen in game" is gone from two Alex's Caves lines and one of EMI. **Now: Corrected (503).**
141. (lost) No general fluidlogging mod reaches AgriCraft's crop. **Now: Restored (503).**
142. (changed) `apothic_attributes.md:67` lists changes as active that do nothing by default. **Now: Corrected (503).**
143. (changed) `lessons/pack.md` names a command of EmiAccelerator, which is gone. Removing a lesson needs your yes. **Now: Asked.** Question 16 of the first audit.
144. (lost) Combine recipe types and never drop one to look unique; the full list of hand-only routes. **Now: Restored (502).**
145. (lost) Steel follows real life because the character knows how it is made. **Now: Restored (502).**
146. (changed) `chains-and-catalogue.md:68` lists fossils as an open coal leak; they are removed. **Now: Corrected (502).**
147. (lost) Seals and locks sit in technical recipes only, so that a builder can ignore every noble. **Now: Restored (502).**
148. (changed) `magic.md:39` "destroys them": you spoke of consequences, not of certain ruin. **Now: Corrected (502).**
149. (changed) `magic.md:62` "author-settled immunity profiles": you have not set them. **Now: Corrected (502).**
150. (changed) `economy.md:20` gives the freeze a condition that you did not state. **Now: Corrected (502).**
151. (changed) `economy.md:43` gives a clock call that fails in KubeJS (older than the refactor). **Now: Corrected (502).**
152. (lost) FTB Quests' currency reward pays nothing here. **Now: Restored (503).**
153. (lost) Far trees need the right mix and heights, not the same tree in the same place (you). **Now: Left.** Passed on: others work in that place now.
154. (lost) How to tell whether the helmet fix saved a launch. **Now: Left.** Passed on: others work in that place now.
155. (changed) Decision 0017 says test tier `full`; it is `test`, by your call of 2026-12-12. **Now: Corrected (503).**
156. (lost) With Wall-Jump, the first press in the air is a double jump, the second opens the wings. **Now: Restored (503).**
157. (lost) Unium's public source has the opposite server default to the installed jar. **Now: Restored (503).**
158. (ask) CreateBetterFps: have you seen a Ponder scene and a running boiler since mid-December? **Now: Restored (503).** As a habit after each update of Sodium.
159. (ask) Do you want Create's faster drawing with shaders on? The add-on for it crashed in January. **Now: Restored (503).** As one line.
160. (lost) Storage trouble with graded goods "are for the player to solve" (you). **Now: Restored (502).**
161. (lost) An ungraded item counts as the lowest, or a bad grade could be washed off by crafting. **Now: Restored (503).**
162. (changed) A vein's random richness was "for now". **Now: Corrected (502).**
163. (lost) Whose knack counts first: the player's, the tool's, then worn gear, but the held tool first for tool use. **Now: Restored (502).**
164. (ask) Do you want another review round by two models for the mods built since phase 1? **Now: Left.** Reviews are optional by now.
165. (changed) How a running mode ends once its tool is gone: your two answers are missing in `suite/knack/docs/rules.md:36`. **Now: Left.** Passed on: others work in that place now.
166. (lost) Lode's vein count can differ by one between runs of one seed. **Now: Left.** Passed on: others work in that place now.
167. (changed) `suite/lode/docs/testing.md:31` describes one test row with another's check. **Now: Left.** Passed on: others work in that place now.
168. (lost) A pest that both burrows and flees can hardly be hit. **Now: Left.** Passed on: others work in that place now.
169. (lost) Trellis: a real server restart with a garden in play is untested. **Now: Left.** Passed on: others work in that place now.
170. (lost) A quale's name written with its own colour keeps it. **Now: Left.** Passed on: others work in that place now.
171. (lost) `/stint inspect` doesn't show a sequence's clock. **Now: Left.** Passed on: others work in that place now.

## B. Smaller Findings of Part Two

172. (changed) `suite-cantrip.md:38` says the pack supplies the broken staff's fuel value and recipe; it has neither. **Now: Corrected (503).**
173. (changed) `suite/stint/docs/architecture.md:28`: a zone is 1 to 64 on each axis, not 64 x 8 x 64 at most. **Now: Left.** Passed on: others work in that place now.
174. (lost) BetterNether's and BetterEnd's growing trees are missing from the list of what could remove a vein. **Now: Restored (501).**
175. (lost) BetterDays runs the day at half speed and sleep up to 55 times faster. **Now: Restored (503).**
176. (lost) Better Combat can be switched off for a player by one tag, which a planned step needs. **Now: Restored (503).**
177. (lost) The world types Default and BetterX give the same worlds. **Now: Left.** Already right on `main`.
178. (lost) Underground Rivers' lichen cost 6 to 7% of generation time when measured; one small file would win it back. **Now: Restored (501).** As a proposal; question 6.
179. (lost) A jigsaw structure can't make loops; only Lithostitched can promise "exactly one". **Now: Restored (501).**
180. (changed) Twilight's biome locks are "dropped" on `dimensions.md:24`; nobody has stood there to see. **Now: Corrected (501).**
181. (ask) Does EMI show how a Dynamic Trees seed becomes a sapling? **Now: Restored (501).** As an open point on the page.
182. (lost) Steam at an open flame swings between two states for ever, by design. **Now: Restored (502).**
183. (changed) `machines-and-gear.md:55`: mask and lamp as "quest reward" was open for you. **Now: Corrected (502).**
184. (lost) `prototypes/professions/` doesn't say that it is set aside, nor which files are the last version. **Now: Restored (502).**

## C. Rightly Gone

Rough numbers, estimated by the readers: about 2,500 claims in Part One, not counting the content tables of professions, and about 3,500 in the old log, now page and backlog. Examples:

- Measurements, dates, test counts, run names, version by version diaries.
- What stands in a tool, a script or a mod's own docs now: tables of gases, tree hosts, schedules, defaults.
- What was replaced: Tempo, the memory flash in the veins, Create Numismatics, the review gate, the first naming of the suite's jars.
- Placeholder content: recipe ideas, 814 chain steps, week counts.

## D. Seen Beside the Comparison

Not caused by the refactor, and not mended here:

- `technical/scripting/kubejs-gui-and-blocks.md:42` advises `level.isLoaded` before `getBlockState`; `lessons/kubejs.md:45` says that this can stop the server.
- `technical/mbd2/mbd2-machine-design.md:63` names `alwaysReSearchRecipe`; the key in the file is `alwaysSearchRecipe`, and a wrong key is ignored silently.
- `world/worldgen/dimensions.md:54` gives a wrong path; the right one is `data/betternether/wover/worldgen/biome_modifications/entities.json`.
- Hearths and TerraBlenderFix are gone from the pack, and some live pages still name them.
- `suite-roadmap/deferred-and-compat.md:26` to `:33` has old versions for Stint, Cantrip and Trellis.
- `prototypes/caves/build.js` names a Better Caves jar that is no longer installed.
- `azimuth.md:46`, `structure_layout_optimizer.md:48` and `structure_generation_improver.md:60` have open points that are settled.

## E. How It Was Done, and What Is Not Read

Twenty readers went through the old pages, each with one share. A script checked their quotes against both texts; 37 of 691 found no match, mostly file names, titles and quotes from a third file. A second script did the same for the quotes and places in this report. I read every finding and checked the larger ones again in the live files, the code or the jars. The small ones in this appendix rest on the reader's own check. 216 reader findings became 184 here, because several shares met the same gap.

- Not read whole: the plain rows of the two profession tables (numbers above), and 185 finished items of the old backlog, which are skimmed, so a rule deep inside one of them can be missed.
- Today's pages outside the direct successors are searched by meaning, not read from end to end, so a fact that stands somewhere in quite other words could be counted as lost.
- `reference/research/2026-11-13-fable-week-review.md` lists 36 decisions that waited for the author in November. They are not followed one by one.
- Nothing was built or run in the game. Where a finding is worked out from files, it says so.
- Left to the other audits: the 258 mod pages archived earlier, the pages on the suite's scripts (`apis/suite-*`), and the archived proposals `ik-mod`, `state-tree`, `systems-suite-spike`, `fixes-candidates` and `unium-port`.
