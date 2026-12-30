# Refactor audit: the suite's pages, before and after (2026-12-25)

What the knowledge refactor of 2026-12-20 changed or lost in the suite mods' pages. "Before" is commit `4edcb3a99` (2026-12-19), "today" is `main` at `373f2c885`. This report changes no page. It is written to the author: "you" is the author.

## In short

- **The reference pages came through.** Data formats, rules, scripts and commands live on nearly word for word.
- **The faults sit in the short pages written new:** each mod's architecture, testing and index page, and the bridge pages. The old contracts, sketches and testing pages went to the archive, and the new pages retell them.
- **75 changed meanings, 58 useful things lost, 5 questions for you.** 13 of the changed meanings are not the refactor's doing: the old page was wrong already, or the mod moved on later.
- **If you read only five:** 1 (a timed stint does not pause), 2 (gems are not cut by a recipe), 17 (how the Leshy holds a player), 3 (a part called unused that Stint needs) and 31 (what only a real game shows).

**To answer:** the numbers run through the whole report. "Do all but 12 and 40" is enough, and the questions have letters. Every finding told in full has its proposed line in Appendix B.

**What was done (2026-12-30):** the author chose to have what was lost and still true put back, and every changed meaning checked against today's code and their later decisions. Each finding below ends with what became of it: 55 corrected, 34 restored, 4 asked, 9 left for good with the reason, and 19 left for now, since other work is going on in their pages. The numbers in brackets are pull requests. Line numbers and "today" are those of 2026-12-25.

## 1. The pages compared

Classes: **1** meaning changed, **2** lost, still true and useful, **3** lost, a question for you, **4** rightly gone (rough counts). One number in the lists can cover several pages, so the columns add up to more than the numbered findings. A dot is none.

| Old page | Old size | Today | Today's size | 1 | 2 | 3 | 4 (about) |
|---|---|---|---|---|---|---|---|
| **Cantrip** | | | | | | | |
| contract (`suite-cantrip.md`) | 264 KB | bridge, architecture, rules, enemies, playable core, roadmap | 52 KB | 5 | 4 | · | 240 |
| README, testing | 12 KB | README, testing | 7.4 KB | 3 | 1 | · | 25 |
| 3 design sketches | 118 KB | archive only | - | 2 | 2 | · | 165 |
| data formats | 32 KB | 4 data pages | 47 KB | · | · | · | 0 |
| **Stint** | | | | | | | |
| contract (`suite-stint.md`) | 224 KB | bridge, architecture, veins, carving, woodcutting | 43 KB | 9 | 4 | · | 150 |
| `suite-first-vein-stint.md` | 16 KB | archive only | - | · | · | · | 15 |
| README, testing, author checks | 105 KB | README, testing | 6.6 KB | 6 | 2 | · | 355 |
| 13 design sketches | 361 KB | archive only | - | 4 | 5 | · | 685 |
| 3 reference pages | 56 KB | 8 reference pages | 79 KB | 3 | · | · | 5 |
| **Heddle** | | | | | | | |
| contract (`suite-heddle.md`) | 79 KB | bridge, architecture | 17 KB | 1 | 3 | · | 110 |
| README, testing | 149 KB | README, index, testing | 13 KB | 5 | 1 | · | 230 |
| 10 design sketches | 506 KB | archive only | - | 1 | 2 | · | 505 |
| 20 reference pages | 206 KB | 32 reference pages | 260 KB | 2 | · | · | 30 |
| **Qualia** | | | | | | | |
| contract (`suite-qualia.md`) | 83 KB | bridge, architecture | 14 KB | 5 | 1 | · | 110 |
| README, testing | 94 KB | README, testing | 6.1 KB | 3 | 1 | · | 160 |
| 8 design sketches | 447 KB | archive only | - | 1 | 2 | · | 535 |
| 14 reference pages | 174 KB | 18 reference pages | 182 KB | 2 | · | · | 0 |
| **Knack** | | | | | | | |
| contract (`suite-knack.md`) | 39 KB | bridge | 3.5 KB | · | 1 | 2 | 70 |
| README, testing | 24 KB | README, index, testing | 7.0 KB | 4 | 1 | · | 65 |
| 2 design sketches | 186 KB | archive only | - | 1 | 1 | · | 290 |
| 8 reference pages | 37 KB | 8 reference pages | 41 KB | · | · | · | 0 |
| **Trellis** | | | | | | | |
| contract (`suite-garden.md`) | 106 KB | bridge, architecture, gameplay, tiers | 34 KB | 5 | 2 | · | 90 |
| README, testing | 24 KB | README, testing | 6.1 KB | 1 | 2 | · | 34 |
| 2 design sketches | 48 KB | archive only | - | · | · | · | 75 |
| data formats | 5.0 KB | data formats | 6.1 KB | · | · | · | 2 |
| **Lode, Tendon** | | | | | | | |
| Lode README, testing | 27 KB | README, architecture, testing, bridge | 11 KB | 3 | 2 | · | 40 |
| Lode design sketch | 28 KB | archive only | - | · | · | · | 40 |
| Lode data formats | 10.0 KB | data formats | 10 KB | · | · | · | 0 |
| Tendon README, data formats | 9.4 KB | all Tendon pages | 15 KB | 1 | · | · | 10 |
| **Shared** | | | | | | | |
| `suite/README.md`, `suite/AGENTS.md` | 46 KB | the same two | 17 KB | 1 | 4 | 1 | not counted |
| playbook `faetouched-fixes.md` | 14 KB | `fixes/docs/development.md` | 8.1 KB | 1 | 3 | · | not counted |
| pointers in code comments | - |  | - | 1 | · | · |  |
| **Added: archived just before** | | | | | | | |
| `ik-mod.md` | 49 KB | archive only | - | 1 | 6 | · | 60 |
| `state-tree.md` | 71 KB | archive only | - | 3 | 2 | 2 | 90 |
| `systems-suite-spike.md` | 47 KB | archive only | - | · | 1 | · | 45 |
| `fixes-candidates.md` | 13 KB | archive only | - | · | 1 | · | 25 |
| `unium-port.md` | 19 KB | archive only | - | · | 4 | · | 40 |
| Tempo README, timed strike | 9.9 KB | archive only | - | 1 | · | · | 26 |

**Added to the list I was given:** the pages under the last heading, which had gone to the archive shortly before the refactor. There was no Markdown under `fixes/` at the old commit. The mods' pages under `knowledge/mods/` belong to the second audit.

## 2. Findings

Most harmful first in each class. Paths leave out the common start: `suite-stint.md` is `knowledge/apis/suite-stint.md`, `stint/docs/...` is under `suite/`, and the rest is under `knowledge/`. Old line numbers are those of the old commit.

### 2a. Meaning changed

**1. Stint: walking away does not pause a timed step.** Was: "an open step waits, a time-gated step's deadline runs on", with your reason: "I don't want people to be able to pause buffer a timed stint." Now: "Leaving pauses progress intact without expiring." The code still does what the old page said.<br>Old: suite-stint.md:299, :312. Today: stint/docs/architecture.md:18. **→ Correct, with your reason.** **Done: corrected (508).**

**2. Magic: gems are not cut by a crafting recipe.** Was: cutting happens at the workstation, since a recipe "cannot know what a player has learned" (you answered "Yes"). Now: "Cut gems via recipe first, upgrading to a Stint refining loop later." A recipe written from this page would give players spells they haven't learned.<br>Old: suite-cantrip.md:382, :1438. Today: gameplay/magic.md:52. **→ Correct.** **Done: corrected (510).**

**3. Heddle: the timed input is not unused.** Was: you keep it, unused, after Tempo left (2026-12-14). Now: "remain in Heddle (unused after Tempo's retirement)". Stint's beat step is built on it, so a clean-up that trusts the page breaks Stint. Only the pack's own files leave it idle.<br>Old: suite/archive/tempo/README.md:19. Today: technical/suite-bridges/suite-heddle.md:40. **→ Correct.** **Done: corrected (510).**

**4. Stint: a ruined carving fails the stint only if the file says so.** Was: a chipped staff cell "ruins it, which fails the stint", said of the staff, whose file is written that way. Now: chipping any guide cell fails the stint and gives the `remains`. Without `"on_fail": "fail_stint"` the default goes on to the next step, and the broken piece never comes.<br>Old: suite-stint.md:676. Today: stint/docs/carving-and-tracing.md:63. **→ Correct.** **Done: corrected (508).**

**5. Cantrip: two of its test files are never run by the command the page names.** Was: worn curios and the restart test are runs of their own. Now: `world-faults` runs "every other file" too. It skips both, so a break in worn curios, or in what survives a restart, looks tested. *(Not the refactor's doing.)*<br>Old: cantrip/docs/testing.md:19, :34. Today: cantrip/docs/testing.md:40. **→ Correct.** **Done: left for now: Cantrip's pages are being worked on; the words are ready.**

**6. Cantrip: carving a staff in the pack is told as there, and it is only planned.** Was: planned for segment 16. Now: "The pack's sequences make staves, glyphs and enchantments" and "Faetouched supplies" the broken staff's fuel value and recipe. Nothing in the pack names any of them, and Stint's bridge page says they are still to be added.<br>Old: mods/cantrip.md:129. Today: technical/suite-bridges/suite-cantrip.md:38. **→ Correct.** **Done: left: the pack carves a staff now, so the page is right.**

**7. Cantrip: gem grades are told as working, and nothing of them is built.** Was: "Not built, and where it goes". Now: "Better gem grades improve the spell in the single way its spell file specifies." A spell file with such a key is refused, and the open work is on no list.<br>Old: suite-cantrip.md:1066. Today: cantrip/docs/architecture.md:22. **→ Correct, and list it as open.** **Done: left for now: Cantrip's pages are being worked on; the words are ready.**

**8. Qualia: the list of test files to take out before a release misses many.** Was: a full list in the testing page. Now: five name patterns. They miss every `h12_`, `h13_` and `showcase_` file, two test recipes that load for every player, and test copies that replace the look of the vanilla iron ingot, gold ingot and iron sword.<br>Old: suite-qualia.md:339; qualia/docs/testing.md:307-348. Today: technical/suite-bridges/suite-qualia.md:40. **→ Correct, as a search instead of a list.** **Done: corrected (510).**

**9. Tools: `suite.js status` does not compare the installed jars.** Was: it shows "only their file names", so compare the files yourself, since a rebuild keeps the name. Now: "Compare built jar stamps against current source stamp & installed jars." An old jar in the game looks current.<br>Old: suite/README.md. Today: suite/README.md, commands table. **→ Correct.** **Done: left for now: `suite/README.md` is being worked on; the words are ready.**

**10. Heddle: the claims page gives a wrong reason for a choice of yours.** Was: Stint claims no kinds of creature, by your choice of 2026-12-12, so a staff still casts at a cow. Now: "no entity types (stint band 20 beats spell band 10)", which explains nothing and hides that you chose it.<br>Old: heddle/docs/claims.md:56; api-sketch-0.11.md:191. Today: heddle/docs/claims.md:67. **→ Correct.** **Done: corrected (506).**

**11. Heddle: the testing page leaves out the tests in the pack's world.** Was: tests H1 to H26, each described. Now: "four layers", none of them the pack's world, and carving is said to be tested on the bare server. It is tested only by H25 in the pack.<br>Old: heddle/docs/testing.md, section 2. Today: heddle/docs/testing.md:16, :39. **→ Correct.** **Done: corrected (506).**

**12. Five testing pages name the wrong test for a job, or a test that does not exist.** Was: one row per test class. Now: short lists that mix them up, in Knack, Qualia, Stint, Trellis and Lode. Stint's names `RecallTest` and `SetPropsTest`, which do not exist, and Trellis's credits a unit test with checks that only a server run makes.<br>Old: each mod's docs/testing.md. Today: knack :23-25, qualia :23-26, stint :24, trellis :23 and :29, lode :31. **→ Correct; better, name what is covered and let the test's own header say the rest.** **Done: corrected (508 and 509).**

**13. All mods: 414 code files point at design pages that have moved to the archive.** Was: `docs/api-sketch-*.md` lay beside the code. Now: they are in `knowledge/archive/suite-api-sketches/`, and no page under `suite/` says so.<br>Old: suite/*/docs/api-sketch-*.md. Today: comments in heddle (222 files), stint (130), qualia (33), knack (26), lode (2), trellis (1). **→ One line in `suite/AGENTS.md`, not 414 edits.** **Done: asked.**

**14. Instinct: the Leshy's area uses the height map that its design warned against.** Was: the surface is the bare land, "the lowest of that land within 8 blocks", since the game's height map counts trunks and buildings. Now: two pages say "the surface" without saying which, and the code uses the height map. From the code (not tried in the game), a player well under an arch or an overhang is not noticed. *(Not the refactor's doing.)*<br>Old: archive/proposals/state-tree.md:361-367. Today: world/creatures/guardians.md:23; `Life.java:192`. **→ Put back, and an issue for the code.** **Done: left: the author chose real blocks on 2026-12-26, and Instinct is built so.**

**15. The Leshy's hounds are listed as an open question, and its bats are gone.** Was: "the Leshy summons hounds and bats" (your notes of 2026-12-17). Now: "Whether the Leshy calls its hounds by itself" is open, though the log has your call that it howls for them. Bats are on no page. *(Not the refactor's doing.)*<br>Old: archive/proposals/state-tree.md:470. Today: world/creatures/hunting-together.md:124. **→ Correct.** **Done: corrected (510).**

**16. Trellis: four pages still plan screens you have replaced with things in the world.** Was: a begin screen, a radial menu and a seed picker. Now: the same, though on 2026-12-23 and 24 you chose fans and sockets in the world, and `garden-fan.md` plans them. The refactor carried the old plan over correctly; the design moved on later. *(Not the refactor's doing.)*<br>Old: suite-garden.md:551. Today: trellis/docs/architecture.md:70, :45; gameplay.md:47; testing.md:42; technical/suite-bridges/suite-trellis.md:36. **→ Correct, with a link.** **Done: left: the page already matches today's Trellis.**

More in Appendix A: 41 to 46 in full, 65 to 111 as a table of small ones.

### 2b. Lost, still true and useful

#### Your decisions

**17. How the Leshy holds a player.** You decided that the player rides the Leshy itself, and that their camera always turns with it. No page has either, and the prototype's page says the opposite ("The player does not ride the Leshy"), for a reason in EntityJS that nobody has answered. The traps are gone too: getting on something else, and logging out while held.<br>Old: archive/proposals/state-tree.md:76, :319. Today: nowhere (nearest: world/creatures/leshy-design.md:73); against it: prototypes/leshy-moves/README.md:58. **→ Put back, and correct the prototype's page.** **Done: left: the author chose an unseen seat on 2026-12-25, and the Leshy's page has it.**

**18. Glyphs are not found in the world.** "Glyphs will not be discoverable in world, I will solve the acquisition method for them later." No page says it, and the roadmap speaks of dungeon finds beside "glyph acquisition", so loot is the obvious wrong guess.<br>Old: suite-cantrip.md:116, :383. Today: nowhere (nearest: gameplay/magic.md:63). **→ Put back.** **Done: left for now: waits with Cantrip's pages; the words are ready.**

**19. Tier 2 veins have no clock.** You chose a clock for the tiers above 2 only. Today's page says "higher-tier sequences may declare a clock", and tier 2 is the highest there is.<br>Old: suite-stint.md:974. Today: nowhere (nearest: stint/docs/veins.md:48). **→ Put back.** **Done: restored (508).**

**20. The Leshy breaks trees in its way at a sprint.** Your call, without slowing. Today's pages say only that a guardian may fell trees, and the list of its moves leaves this out. Also gone: leaves are solid walls to creatures in this pack, and which call of Dynamic Trees fells a tree and gives wood.<br>Old: archive/proposals/state-tree.md:243, :476. Today: part only: world/creatures/guardians.md:25. **→ Put back, on two pages.** **Done: restored (510).**

**21. Every player sees everything in every stint.** Your rule. Today's page tells it as a fact of the code, so a new step could break it unnoticed. Only the holder's own aids (the ghost, the picks) are private.<br>Old: stint/docs/api-sketch-0.3.md:12. Today: as a fact only: stint/docs/architecture.md:55. **→ Put back.** **Done: restored (508).**

**22. A rule watch is built once, in Heddle.** When a mod needs a server's answer shown on a client, Heddle gets the service, and no mod syncs answers itself. Today's page says only that it is deferred. What it must do (start from the client, answer at once) is gone too.<br>Old: suite-heddle.md:413; heddle/docs/api-sketch-0.6.md:254. Today: nowhere (nearest: heddle/docs/architecture.md:32). **→ Put back.** **Done: restored (506).**

**23. Tendon: what its later stages are, and that it is for the pack's own creatures.** Living pages say only "Stage 2+". The plan: stage 2 pushes off walls and trees, stage 3 reaches and holds; both waited for your word. You also limited it to our own creatures, since vanilla legs are one box and Alex's Caves' dinosaurs have their own solver.<br>Old: archive/proposals/ik-mod.md:81-85, :384-431. Today: nowhere (nearest: gameplay/suite-roadmap/deferred-and-compat.md:33). **→ Put back.** **Done: restored (510).**

#### Traps and limits

**24. Changing Heddle's saved target changes every Stint record in a world.** Stint stores Heddle's `Target` inside its records, and that form has no version number of its own. Someone changing it in Heddle has no hint that old worlds stop loading their stints.<br>Old: stint/docs/api-sketch-0.1.md:336, :454. Today: nowhere (nearest: heddle/docs/targets.md:57). **→ Put back in Heddle's page.** **Done: restored (506).**

**25. An entity behind a prop must never be saved with the world.** A saved one comes back beside the new one after every restart. Any mod can use this field today, and two comments still point to the lost text.<br>Old: suite-stint.md:326. Today: nowhere (nearest: heddle/docs/scenes-props-and-drawings.md:51). **→ Put back in Heddle's page.** **Done: restored (506).**

**26. A bad client config is blamed on another mod, and no server test shows it.** After one fails, NeoForge loads no later client config, and the crash report names whichever mod reads its own next. The rule "every config gets a first-load test" stands only on Qualia's page, and Cantrip, Helve, Tendon and Stint have configs without one.<br>Old: suite-qualia.md:335. Today: the rule alone: qualia/docs/architecture.md:19. **→ Put back, for all mods.** **Done: restored on Qualia's page (509); the rule for all mods is asked.**

**27. Redstone ore uses up a tool's right-click.** It lights up and ends the click. So a knack started there, or the first redstone vein, needs the player to sneak.<br>Old: heddle/docs/api-sketch-0.7.md:1054. Today: nowhere. **→ Put back.** **Done: restored (506).**

**28. Cantrip: a protective coat that comes back needs three switches on.** The page recommends the pattern without them, and written the plain way the coat is lost for good, silently. The first trigger also needs a cooldown.<br>Old: suite-cantrip.md:806. Today: the pattern without the trap: cantrip/docs/enemies-and-break.md:79. **→ Put back.** **Done: left for now: Cantrip's pages are being worked on; the words are ready.**

**29. Trellis: four tiers can be started only with plants bred in lower tiers.** Tiers 4, 9, 10 and 11 have no seeds of their own, on purpose. No test follows that chain, so moving one crossbreed can close a tier for everyone while all tests pass.<br>Old: suite-garden.md:356. Today: nowhere. **→ Put back; better, a test.** **Done: restored (508).**

**30. Multiblocked2: a machine stops when its full slot holds the same item with another value.** An output slot takes only an identical item, so an iron ingot of another grade blocks it, and nothing says why. A tank does the same with a fluid (seen in a test; the item half was only read in its code).<br>Old: archive/proposals/systems-suite-spike.md:98, :203. Today: nowhere. **→ Put back in `mbd2-machine-design.md`.** **Done: restored (510).**

#### Testing and licences

**31. Four mods no longer say what only a real game shows.** Heddle, Stint, Knack and Trellis had a list of things no automatic test can see (what is drawn, whether a click lands, a second player joining) and how to check them. Two Heddle pages still point to those steps. Trellis's page names only three screens that aren't built, and its "restart" test never restarts a server.<br>Old: each mod's docs/testing.md (heddle :282-302, stint :200, knack :52 and :79, trellis :63 and :92). Today: nowhere. **→ Put back, about six lines a mod.** **Done: restored (506, 508 and 509).**

**32. How to run three mods' tests in the pack's world is gone.** Cantrip's C1 and C2, Lode's L1 to L3 (the only tests that judge real generated veins) and Stint's T, V and U each need special switches, and without them every row says "skipped". The test files still send readers to the pages that no longer say it.<br>Old: cantrip/docs/testing.md:40; lode/docs/testing.md:112; stint/docs/testing.md:49. Today: nowhere (only the test files' own heads). **→ Put back, two or three lines a mod.** **Done: restored for Stint and Lode (508, 509); left for now for Cantrip, whose pages wait.**

**33. Heddle's test switch: a throwaway world, and off before joining a server.** The test block vanishes from a world opened without the switch, and can come back invisible. A code comment says the testing page tells you, and it no longer does.<br>Old: suite-heddle.md:309; heddle/docs/testing.md:399. Today: nowhere. **→ Put back.** **Done: restored (506).**

**34. Which mods' code may not be copied into the suite.** The suite is MIT. The old plan ruled out copying from EntityJS, Citadel, Epic Fight and Mowzie's Mobs because of their licences. No page states a rule. (I didn't read those licences again.)<br>Old: archive/proposals/ik-mod.md:109, :369. Today: nowhere. **→ Put back in `suite/AGENTS.md`.** **Done: asked.**

**35. Streams Reflowing's author forbids reading its code.** The general rule lives in a guide, and `hot-paths.js` keeps such jars closed. But the mod's own page doesn't say it is one of them, and it even gives a figure "inferred from bytecode". `jar.js` doesn't check.<br>Old: playbooks/faetouched-fixes.md. Today: the general rule only: guides/reading-mod-jars.md:69. **→ Put back on its page, and ask whether the bytecode figure should go.** **Done: restored (503); asked what to do with the lines that name its inner parts.**

More in Appendix A: 47 to 64 in full, 112 to 121 as a table of small ones.

### 2c. Questions for you

**36. Is a guardian's area a sphere or a circle?** The plan and the guardians page say a sphere. Instinct's code and page use a circle with no upper limit, so nobody escapes upward. **A.** Keep the circle. **B.** Make it a sphere.<br>Old: archive/proposals/state-tree.md:357. Today: world/creatures/guardians.md:19; instinct/docs/in-the-game.md:45. **→ Ask.** **Done: left: settled, a sphere; Instinct's `area.md` has it.**

**37. Should Instinct's plan have a living page?** Leaps, climbs, way-finding and the hold are still to be built, from a 73 KB page in the archive that is in part out of date. Living pages do link to it. **A.** A short page with only the decided rules (my pick). **B.** Leave it in the archive.<br>Old: archive/proposals/state-tree.md. Today: gameplay/suite-roadmap/deferred-and-compat.md:46 (link). **→ Ask.** **Done: left: settled, Instinct has `not-built.md`.**

**38. Which knack wins when several could act?** The plan: the tool in hand is asked first, so a player's own knack never hides the tool's. Knacks on worn gear, players and tool parts are the next Knack work, and no page has the order. **A.** Tool in hand first (the old plan). **B.** The player's own first. **C.** Decide when it is built.<br>Old: suite-knack.md:58. Today: nowhere. **→ Ask.** **Done: left: the order stands on the roadmap as a proposal until it is built.**

**39. Are knack costs still meant to be high?** You set durability costs "high enough to feel" until tools wear. Haft and Helm's tools now wear. **A.** Keep them as they are. **B.** Set them again in the balance pass.<br>Old: suite-knack.md:106. Today: the number alone: technical/suite-bridges/suite-knack.md:32. **→ Ask.** **Done: asked.**

**40. When may a mod marked "not installed" go into the pack?** The old rule: after it has run in the full pack, in a commit of its own. Today's page says only "until that mark is removed". **A.** The old rule. **B.** When you have tried it. **C.** Both.<br>Old: suite/README.md:55, :105. Today: suite/README.md. **→ Ask.** **Done: asked.**

### 2d. Rightly gone

About 4,300 statements, by the readers' rough counts: build orders and segment plans, run logs and proof counts, test rows told one by one, code drafts that are now code, review rounds, measurements, options you have since chosen between, and Tempo. Many traps that look lost are alive in a code comment or a test, and are not listed.

## 3. Patterns

1. **A new summary says more than the page it sums up.** The limit goes, the sentence gets stronger: "can" for "always", "never loses" without the crash, "every" for "two of them". Nearly all the changed meanings are of this kind. The pages that were only split or copied hold few, mostly dead links and lines that were out of date before.
2. **Your decisions lose their mark, their reason, or both.** Nine are gone (17 to 23, 47, 48) and four are bent (1, 2, 10, 43). A rule told as a plain fact of the code looks free to change.
3. **Plans are told as built.** Six times: 6, 7, 42, 75, 92 and 104.
4. **Silent failures go first.** About 20 of the lost things are traps or limits, and in most of them nothing complains: a coat that never comes back, a choreography that is replaced, a machine that waits.
5. **Testing pages keep what is tested and drop what is not.** The lists of what no test shows, and the switches without which every row says "skipped", are gone in six mods (5, 11, 31, 32).

## 4. Rules for the next time pages are shortened

1. **Move decisions first, and whole.** Every line with the author's word goes over as one line with its date and its reason. Count them before and after.
2. **Give every "must", "never", "only", "unless" and "silently" a new home,** or a note of why it may go. A search finds them all.
3. **Check a summary against the code, not the old plan.** Write "built" or "planned" beside each feature.
4. **On a testing page keep three things:** how to run it with its switches, what it does not show, and what to look at in the game. Leave out counts and lists of test names, which go stale.
5. **After a split or a move, search for the old name** in pages, code comments and error messages, and for "above" and "below". Leave one line that says where the old pages went.

## 5. How this was done, and its limits

- **Read whole:** the contracts, READMEs, testing pages, design sketches and archived plans, by 14 readers, each checking claim by claim against today's pages, code, tests and lessons. I then checked every finding here myself against both texts, and against the code where it says something about the code.
- **Compared by script, not read line by line:** the reference pages that live on nearly word for word. Every line that differed was read.
- **Nothing was built or run.** "The code still does this" means that it was read. The commands in Appendix B come from the tools' code and are not tried.
- **Resting on the old page's word:** what Iris does with an unknown shader (53), EntityJS and a ridden creature (17), Dynamic Trees' felling (20), Multiblocked2's item slot (30), the licences (34), and how much ore differs today (63).
- **Found on the way, not part of the audit:** Stint, Anneal, Effluvia and Haft and Helm still use a lookup that Heddle's page says can refuse a tag at a server's first start. Whether their files can hold one was not checked.

## Appendix A: the other findings

### Meaning changed

**41. Qualia: no script starts by itself for world-generated mobs.** Was: these cases are not covered, and "a script runs the rules by hand". Now: they "invoke scripts manually", which reads as if Qualia calls one. A villager's child, listed with them, does get spawn rules.<br>Old: suite-qualia.md:286. Today: qualia/docs/architecture.md:61. **→ Correct.** **Done: corrected (509).**

**42. Stint: two pages say opposite things about where a station keeps its record.** Was: with the station (the plan then). Now: the same on Stint's page, while the newer station design keeps steps, scores and inputs in Stint's own file. Whoever builds stations finds both.<br>Old: suite-stint.md:270. Today: stint/docs/architecture.md:30; gameplay/suite-roadmap/station-contract.md:34. **→ Correct.** **Done: corrected (508).**

**43. Heddle: a question you have answered is still listed as open.** Was: the outline's edges were open, then seen and settled by you on 2026-12-16, and planing passed on 2026-12-14. Now: both wait for an "author playtest choice".<br>Old: suite-heddle.md:348. Today: heddle/docs/architecture.md:84. **→ Delete the line.** **Done: corrected (506).**

**44. Qualia: an error message sends pack makers to a page that is gone.** Was: `look.md` existed. Now: the message still names it, though the page was split in two. Twelve comments do the same with three old page names.<br>Old: qualia/docs/look.md. Today: qualia `LookReader.java:100`. **→ Correct the message at the next Qualia change.** **Done: left: a fault in the code, on the Delegator's list.**

**45. Two creature pages say Instinct does pathfinding, and pair it with script goals it switches off.** Was: a creature that gets a mind has "its script's goals taken out". Now: script goals "while utilizing Instinct for state-tree pathfinding". Someone who follows this writes a goal that never runs.<br>Old: archive/proposals/state-tree.md:345. Today: world/creatures/custom-mob-engineering.md:21; index.md:24. **→ Correct.** **Done: corrected (510).**

**46. Stint: other mods can name the cause of a disturbance.** Was and is: "No other mod can name its own cause yet." Heddle has had this since 0.11.0. A gas mod that uses it would fail a plot from the air, the opposite of what the page's table says. The old page was already wrong. *(Not the refactor's doing.)*<br>Old: stint/docs/data-formats.md:78. Today: stint/docs/data-formats-targets-and-sequences.md:91. **→ Correct.** **Done: corrected (508).**

### Lost

**47. Tinting by value: GeckoLib models belong in a compatibility mod, and items need a detour.** The first is your call; today's lists put it inside Qualia. For items, registering a colour handler replaces the item's own, so the way is to wrap the game's answer. Both are still listed as work to come.<br>Old: qualia/docs/api-sketch-0.6.md:276, :647. Today: nowhere (nearest: qualia/docs/architecture.md:69). **→ Put back.** **Done: restored (509).**

**48. The shared biome cache was counted twice, and you dropped it.** A profile still shows biome lookups as a big share, so the idea comes back by itself. Beside Unium's own memory it would save next to nothing.<br>Old: archive/proposals/unium-port.md:50. Today: nowhere. **→ Put back.** **Done: restored (510).**

**49. A yield can still change how much an ore gives.** Two pages promise the full base count on ore. A `yield` outcome that changes the count breaks that, and no load check sees it. The pack's files don't do it today.<br>Old: stint/docs/api-sketch-0.1.md:312. Today: the promise without the gap: stint/docs/architecture.md:39. **→ Put back.** **Done: restored (508).**

**50. A stint plays one choreography at a time.** A second one silently replaces the first, and the step that waited for the first is never told.<br>Old: stint/docs/api-sketch-0.13.md:29. Today: nowhere. **→ Put back, in the code comment of `StepContext.choreograph`.** **Done: restored (508).**

**51. What counts as a breaking change.** A field that means something else, or an event sent at another moment, breaks other mods although everything still compiles. Today's rule names only signatures and formats.<br>Old: suite-stint.md:381. Today: part only: stint/docs/architecture.md:93. **→ Put back.** **Done: restored (508).**

**52. The version check does not catch a range that starts too low.** It only asks whether today's version fits. A mod that uses a call added in 0.2 and still says "0.1 or newer" passes, and breaks for a player with the older library.<br>Old: suite/README.md. Today: nowhere. **→ Put back.** **Done: left for now: `suite/README.md` is being worked on; the words are ready.**

**53. A shader of our own draws nothing in the world while a shader pack is on.** The pack tells Iris to refuse shaders it doesn't know. Heddle's page says it brings no shader, without the reason. (I checked the setting; what Iris does with it comes from the research file.)<br>Old: heddle/docs/api-sketch-0.13.md:179. Today: nowhere (nearest: heddle/docs/effect-files.md:117). **→ Put back.** **Done: restored (506).**

**54. Two faults in translated texts that the checks miss.** Passing an ordinary object into a text is refused in development, but in the released game it breaks only when the text is sent or saved. And the check for missing texts can't see keys that are put together while the game runs.<br>Old: suite/README.md:67, :80. Today: nowhere. **→ Put back.** **Done: left for now: `suite/README.md` is being worked on; the words are ready.**

**55. Knack: a condition on time or light loads without complaint, and its first answer sticks.** The page says not to write one, but not that nothing stops you. Heddle has since gained the call that would let Knack refuse it.<br>Old: knack/docs/api-sketch-0.1.md:662, :1176. Today: the rule without the gap: knack/docs/knack-files.md:86. **→ Put back; better, let Knack refuse it (an issue).** **Done: restored (509).**

**56. Cantrip: what a break effect is worth, and what it can't do.** It fires once for every creature an area spell breaks, and small creatures break on nearly any hit, so wards, heals and summons need a cooldown. It does nothing to a creature that the breaking hit killed.<br>Old: suite-cantrip.md:695, :739, :741. Today: nowhere (nearest: cantrip/docs/enemies-and-break.md:44). **→ Put back.** **Done: left for now: Cantrip's pages are being worked on; the words are ready.**

**57. Cantrip: a break display has to empty itself.** When the break ends the meter empties without the usual step event, so a display that leaves out `on_end` stays full.<br>Old: cantrip/docs/api-sketch-0.4.md:252. Today: nowhere (nearest: cantrip/docs/data-formats-enemies.md:114). **→ Put back.** **Done: left for now: Cantrip's pages are being worked on; the words are ready.**

**58. Cantrip: Apothic's extra hits would each count as a sword swing.** That is why its damage types are in the "not weapon hits" tag, and why a new mod's extra damage has to go there too.<br>Old: cantrip/docs/api-sketch-0.4.md:191. Today: nowhere (nearest: cantrip/docs/enemies-and-break.md:59). **→ Put back in the bridge page.** **Done: left for now: Cantrip's pages are being worked on; the words are ready.**

**59. Qualia: one unknown creature makes a whole look file fail.** So each optional mod's creatures need a file of their own. Today's list of what is checked leaves creatures out.<br>Old: qualia/docs/testing.md:198. Today: part only: qualia/docs/look-tints.md:49. **→ Put back.** **Done: restored (509).**

**60. Lode: raise `chance` for more veins, not `tries`.** `tries` makes the slowest chunk slower, `chance` doesn't. A wide `spacing` on one ore makes the search dearer for every ore.<br>Old: lode/README.md:120. Today: nowhere (nearest: lode/docs/data-formats.md:52). **→ Put back.** **Done: restored (509).**

**61. Knack: a higher speed number may change nothing.** The game waits about 6 ticks after each block, and mining time counts in whole ticks. The balance pass is still open, and whoever does it would raise the number and see no difference.<br>Old: suite-knack.md:120. Today: nowhere. **→ Put back.** **Done: restored (510).**

**62. Tendon: known limits that look like bugs.** Boats, creatures and moving Create machines are not ground; feet still hang on long stairs; and the hitbox, name tag and fire stay at the real place while the drawn body climbs or crouches.<br>Old: archive/proposals/ik-mod.md:51, :208, :240, :269, :320. Today: nowhere (nearest: tendon/docs/index.md:19). **→ Put back.** **Done: restored (509).**

**63. Two worlds from one seed don't have the same ores.** Biomes and land shape match, but more than a tenth of the deep blocks differed, cause never found. Someone could blame a change for it. I can't tell whether today's mods still do this.<br>Old: archive/proposals/unium-port.md:42, :117. Today: nowhere (nearest: unium.md:52). **→ Put back as a lesson.** **Done: restored (510).**

**64. A share in a profile is not the time a fix saves.** Two Lithostitched costs looked like nearly a fifth each, and mending them brought nothing you could measure. The code comments still give those shares as the reason for the fixes.<br>Old: archive/proposals/unium-port.md:124. Today: nowhere (the result alone: fixes/docs/worldgen-and-c2me.md:70). **→ Put back as a lesson.** **Done: restored (510).**

### Small ones

A star marks the ones that are not the refactor's doing.

| No. | Meaning changed | Old | Today | Suggestion |
|---|---|---|---|---|
| 65 | A creature that hunts only a friend counts as at peace with you. | suite-cantrip.md:778 | cantrip/docs/enemies-and-break.md:76 ("neither targeting the player/allies") | correct; **left for now: Cantrip's pages are being worked on; the words are ready** |
| 66 | Every spell hit ignores the short pause after a hit; the page says it "can", "where needed". | suite-cantrip.md:616 | gameplay/magic.md:41 | correct; **corrected (510)** |
| 67 | Only the staff and the cut gem keep fields they don't know; the page says "every stored form". | suite-cantrip.md:906 | cantrip/docs/architecture.md:48 | correct; **left for now: Cantrip's pages are being worked on; the words are ready** |
| 68 | A machine's stand-in player (a deployer) deals no weapon hits; the page leaves that out. | cantrip/docs/api-sketch-0.4.md:365 | cantrip/docs/enemies-and-break.md:59 | put back; **left for now: Cantrip's pages are being worked on; the words are ready** |
| 69 | Summons also go when their owner changes dimension. | cantrip/docs/api-sketch-0.4.md:216 | cantrip/docs/playable-core.md:77 | put back; **left for now: Cantrip's pages are being worked on; the words are ready** |
| 70 | The README leaves Instinct out of the optional mods. * | (came later) | cantrip/README.md:10 | correct; **left for now: Cantrip's pages are being worked on; the words are ready** |
| 71 | Lode has five test classes, not four. * | (came later) | lode/docs/testing.md:20; index.md:22 | drop the number; **corrected (509)** |
| 72 | The dowsing rods can still turn a little when a third vein comes in; the page says "without snapping". | lode/README.md:46 | lode/docs/architecture.md:35 | correct; **corrected (509)** |
| 73 | Tendon's public code surface is empty, not "minimal". | tendon/README.md:13 | tendon/docs/architecture.md:22 | correct; **corrected (509)** |
| 74 | Tendon does not require a creature to send its place every tick; a slower rate only trails more. | archive/proposals/ik-mod.md:69, :316 | world/creatures/leshy-rig-and-ik.md:26 | correct; **corrected (510)** |
| 75 | The server does tell a client to forget a target; the page says it sends nothing. | suite-stint.md:279 | stint/docs/architecture.md:61 | correct; **corrected (508)** |
| 76 | There is no step state "Active": an open step is still `Pending`. | suite-stint.md:242 | stint/docs/architecture.md:36 | correct; **corrected (508)** |
| 77 | In a record, `file` names the target file and `target` is the target itself; four fields are missing from the list. | suite-stint.md:347 | stint/docs/architecture.md:46 | correct; **corrected (508)** |
| 78 | A clock sets the scores of steps to zero, not the quale Cut. | suite-stint.md:979 | stint/docs/veins.md:51 | correct; **corrected (508)** |
| 79 | Tracing needs no tool; the page names a "tracing tool". | suite-stint.md:950 | stint/docs/carving-and-tracing.md:76 | correct; **corrected (508)** |
| 80 | The woodcutting page's summary still tells of two mods; Pollard is the one. | suite-stint.md:183 | stint/docs/woodcutting-and-roadmap.md:3 | correct; **corrected (508)** |
| 81 | `suite.js server --bare` starts many servers one after another, not one with two mods (on Stint's and Knack's pages). | knack/docs/api-sketch-0.1.md:1265 | stint/docs/testing.md:42; knack/docs/testing.md:37 | correct; **corrected (508 and 509)** |
| 82 | `/stint client` works for every player, without the test switch. | stint/README.md:30 | stint/docs/testing.md:43 | correct; **corrected (508)** |
| 83 | Stint's planted faults cover versions up to 0.20, not "0.2 to 0.11". | stint/docs/testing.md | stint/docs/testing.md:33 | drop the bracket; **corrected (508)** |
| 84 | Stint's index describes older pages ("0.13.0 status", and recall without the word deprecated). * | (came later) | stint/docs/index.md:21, :25 | correct; **corrected (508)** |
| 85 | The vein line flickered from drawing order, not from "Z-fighting"; the usual cure for that would not help. | stint/README.md:28 | stint/docs/veins.md:35 | correct; **corrected (508)** |
| 86 | "Never loses or duplicates drops" leaves out a crash. | stint/docs/api-sketch-0.11.md:87 | stint/docs/architecture.md:78; veins.md:39 | put back; **corrected (508)** |
| 87 | A chisel click cuts `reach` blocks in all, half to each side; the page reads as twice that. | stint/docs/api-sketch-0.11.md:14 | stint/docs/veins.md:34 | correct; **corrected (508)** |
| 88 | At the finish the blocks go after the light has run, not as it passes. | stint/docs/api-sketch-0.11.md:60 | stint/docs/veins.md:39 | correct; **corrected (508)** |
| 89 | A workpiece two blocks tall needs `max_size` 2; the page says 1. | stint/docs/api-sketch-patterns.md:204 | stint/docs/carving-and-tracing.md:24 | correct; **corrected (508)** |
| 90 | Links and words such as "below" that lead nowhere since a page was split (three in Stint, four in Qualia). | stint/docs/data-formats.md:118; qualia/docs/effects.md, look.md, breeding-spawning.md | stint/docs/data-formats-targets-and-sequences.md:125; qualia/docs/effects-status-and-particles.md:68, :70; look-tints.md:41; breeding.md:12 | correct; **corrected (508 and 509)** |
| 91 | A trace step can be optional since 0.16.0; one line still says never. * | stint/docs/data-formats.md:341 | stint/docs/data-formats-carving-and-patterns.md:21 | correct; **corrected (508)** |
| 92 | The garden mechanic's types are written as planned, not as built. | suite-garden.md:446 | trellis/docs/architecture.md:18 | correct; **corrected (508)** |
| 93 | Trellis does not use Heddle's zone watch itself; Stint does it for it. | suite-garden.md:448 | trellis/docs/architecture.md:31 | delete the item; **corrected (508)** |
| 94 | A plot with water above it is refused; the page's wording lets it through. | suite-garden.md:134 | trellis/docs/gameplay.md:20 | correct; **corrected (508)** |
| 95 | The garden's balance figures are called "verified"; they were measured on earlier rules, without walking or a party. | suite-garden.md:395, :412, :424 | trellis/docs/tiers-and-balance.md:112 | put the limit back, or drop the figures; **corrected (508)** |
| 96 | Three of the five "client" test commands run on the server and need an operator. | heddle/docs/testing.md:350 | heddle/docs/testing.md:52 | correct; **corrected (506)** |
| 97 | The dependency rule leaves out Helve. * | (came later) | heddle/docs/architecture.md:17 | correct; **corrected (506)** |
| 98 | Heddle has 97 test classes, not 80. * | (came later) | heddle/docs/index.md:68 | drop the number; **corrected (506)** |
| 99 | "Registers only one loot condition and one loot function" is true of the game's own lists; Heddle also saves data on players. | heddle/README.md:3 | heddle/docs/architecture.md:16 | correct; **corrected (506)** |
| 100 | One page says the rule watch comes "with Knack"; Knack shipped without it. * | heddle/docs/rules.md:359 | heddle/docs/rules-custom-types.md:79 | correct; **corrected (506)** |
| 101 | Stint's vein mark and Cantrip's claims are written as still to come. * | heddle/docs/actions.md; claims.md | heddle/docs/zone-watches-and-input.md:50; claims.md:68; timing-readout.md:77 | correct; **corrected (506)** |
| 102 | `min_share` adds small sides together before it ignores them. | suite-qualia.md:107 | qualia/docs/architecture.md:34 | correct; **corrected (509)** |
| 103 | A `number` quale has no curve setting; the curve goes in the rule. | suite-qualia.md:76 | qualia/docs/architecture.md:30 | correct; **corrected (509)** |
| 104 | Values that change over time are a proposal, not a built and enforced rule. | suite-qualia.md:119 | qualia/docs/architecture.md:41 | move to the deferred list; **corrected (509)** |
| 105 | Qualia's client changes stay off a server because of the file they are listed in, not because of the player's off-switch. | qualia/README.md:28 | qualia/docs/testing.md:31 | correct; **corrected (509)** |
| 106 | `/qualia look` has nothing to switch on or off. | qualia/docs/testing.md | qualia/docs/testing.md:39 | correct; **corrected (509)** |
| 107 | Two promises too strong: lines are not kept under 250 pixels, and milk can cure an effect if its file says so. | qualia/docs/api-sketch-0.3.md:194 | qualia/docs/architecture.md:50, :62 | correct; **corrected (509)** |
| 108 | A summary names an event that does not exist (`RegisterKnackBehavioursEvent`). | knack/README.md:10 | knack/docs/behaviours.md:3 | correct; **corrected (509)** |
| 109 | A summary names a rule type that does not exist (`has_knack`) and leaves out `running`. | knack/README.md:13 | knack/docs/rules.md:3 | correct; **corrected (509)** |
| 110 | The index promises a swap command that does not exist, and 17 test classes (there are 19). | knack/README.md:14 | knack/docs/index.md:27, :28 | correct, and drop the number; **corrected (509)** |
| 111 | One checksum is named for two different Gradle files; the wrapper jar never matches it. | playbooks/faetouched-fixes.md | fixes/docs/development.md:49 | correct; **left for now: the pages under `fixes/` are being worked on; the words are ready** |

| No. | Lost | Old | Today | Suggestion |
|---|---|---|---|---|
| 112 | Why the pattern editor's undo is `,` and not Ctrl+Z: Sophisticated Building's undo would run too and take back blocks in the world. | stint/docs/api-sketch-patterns.md:97 | nowhere | put back, as a code comment; **restored (508)** |
| 113 | Something lit on each beat must follow the timed input's own clock, or a player who calibrated sees it out of step. | suite-heddle.md:272 | nowhere (nearest: heddle/docs/timed-input.md) | put back; **restored (506)** |
| 114 | Why garden tiers 3 to 8 share one timer: each asks about the same work. | suite-garden.md:376 | nowhere (nearest: trellis/docs/tiers-and-balance.md:85) | put back, without the figures; **restored (508)** |
| 115 | Why Tendon finds a planted foot from the pose alone: a creature that turns on the spot still plays its walk. | archive/proposals/ik-mod.md:262 | nowhere | put back, as a code comment; **restored (509)** |
| 116 | Streams Reflowing's cheaper settings change the streams' shape, for a small gain. | archive/proposals/unium-port.md:137 | nowhere (nearest: technical/mods/worldgen/streamsreflowing.md:34) | put back the first half; leave the estimates out; **restored (510)** |
| 117 | When a rule of the build check has to change, change `suite.js` and say why; never work around a failing check. | suite/README.md:88 | nowhere | put back; **left for now: `suite/README.md` is being worked on; the words are ready** |
| 118 | How to measure a drawing fix on a server: a control that must be worse, and the same Java for both runs. | playbooks/faetouched-fixes.md | nowhere | put back; **left for now: the pages under `fixes/` are being worked on; the words are ready** |
| 119 | C2ME writes the OpenCL code it generates to `cache/c2me-dfc/cl/`, handy when that add-on fails. | playbooks/faetouched-fixes.md:57 | nowhere | put back; **left for now: the pages under `fixes/` are being worked on; the words are ready** |
| 120 | Chunk data goes out on NeoForge's `Sent` event, not `Watch`. | suite-stint.md:278 | the choice without the reason: stint/docs/architecture.md:59 | leave out: NeoForge's own comment says it; **left: NeoForge's own comment says it** |
| 121 | How to mend the clash of Structure Generation Improver with YUNG's API: take its wrapper off before YUNG's check. Only if the treehouse village keeps `aquifer_override` and a test world shows the fault. | archive/proposals/fixes-candidates.md:83 | the risk without the cure: technical/mods/worldgen/structure_generation_improver.md | put back; **restored (510)** |

## Appendix B: proposed lines

- **1.** Leaving keeps all progress, and an untimed step waits for good. A deadline or a sequence's clock runs on while the player is away, on purpose: a timed stint must not be paused by walking off (the author).
- **2.** Gems are cut at the workstation, not by a recipe (a recipe cannot know which cuts a player has learned); a cutting stint may come later.
- **3.** Heddle's timed input, timing readout and `/heddle calibrate` stay in Heddle: Stint's `stint:beat` step is built on them, though no pack file uses that step now (the author's call, 2026-12-14).
- **4.** Chipping any guide cell fails the step at once. Write `"on_fail": "fail_stint"` (the author's design): without it the default `count_as_missed` goes on to the next step, and `remains` gives nothing.
- **5.** `world-faults` runs `world.json` and `world-instinct.json` only. `node tools/suite-rows.js cantrip` adds the restart rows, and `node tools/suite-rows.js cantrip --with curios --list world-curios.json` runs the worn curios.
- **6.** **Planned (segment 6):** no pack sequence makes a staff, a glyph or an enchantment yet. Cantrip has the five making outcomes and `cantrip:broken_staff`; its fuel value and the recipe to 4 sticks (the author's decision) are still to be added.
- **7.** Decided, not built: a better gem grade improves the spell in the one way its spell file names (no key for it yet).
- **8.** Before a release strip every `h<number>_*` and `showcase_*` file under `minecraft/kubejs/`, the model overrides in `assets/minecraft/models/item/` (`iron_ingot`, `gold_ingot`, `iron_sword`), both `test_world/` script folders, `startup_scripts/suite_test.js`, the machines `h4_machine` and `h12_machine`, and their lines in `tools/headless-test.json` and `reference/dumps/extra-ids.txt`. Search for the prefixes: no list is complete.
- **9.** Stamps of the built jars against the source; of the installed jars only the file names (a rebuild keeps the name, so compare the file itself).
- **10.** no entity types (the author's choice, 2026-12-12: a creature is claimed only while a stint runs on it, so a staff still casts at every other cow)
- **11.** Carving, player actions, the arbiter, timed input and scripts are tested in the pack's test world, by the H tests in `minecraft/kubejs/server_scripts/test_world/tests/` (each file's head says what it proves): `node tools/headless-test.js run --test-world H25 --jvm-prop heddle.test=true`.
- **12.** (rewrite each list from the heads of the test files)
- **13.** `docs/api-sketch-*.md` in a code comment means `knowledge/archive/suite-api-sketches/<mod>/`: it is history, and today's code and docs win.
- **14.** **The surface** is the bare land as the generator makes it, the lowest within 8 blocks of the place, not the game's height map: that counts trunks, water and buildings, and calls ground under an arch deep. A world with a roof has no surface. Instinct's area still uses the height map (`Life.inArea`).
- **15.** How many hounds the Leshy calls (that it howls for them itself is the author's call, 2026-12-25). It can also summon a swarm of bats (the author, 2026-12-17; after the hounds).
- **16.** Beginning, purchases and seed choice as sockets and fans in the world, not screens ([the garden's fans](../../../knowledge/gameplay/diegetic-ui/garden-fan.md)).
- **17.** **The hold (the author, 2026-12-17):** the player rides the Leshy itself, to be looked at again if it looks wrong; their camera always turns with it, with no setting. While held, refuse getting off and also getting on anything else. Keep their head out of blocks. Let go in the log-out event, or the Leshy is saved into the player's file. EntityJS gives a ridden creature's movement to its rider's computer: solve that first.
- **18.** Glyphs are never found in the world (author call, 2026-12-15); how a player gets one is the author's to design, so ask first.
- **19.** Tier 2 has no clock (the author): a clock is for the tiers above it, once they are written.
- **20.** Leshy: "**Felling at a sprint (the author, 2026-12-17):** it breaks trees in its way with its hands, without slowing." Dynamic Trees: "Leaves are full solid blocks for creatures here (`vanillaLeavesCollision`), but for those in the tag `dynamictrees:can_pass_through_leaves`. To fell a tree by a creature call `BranchBlock.futureBreak`: a plain `destroyBlock` gives no wood with this pack's settings."
- **21.** The author's rule: every player sees everything in every stint equally. A new step draws for all who watch; only aids under the holder's own crosshair (the ghost, the picks) are the holder's alone.
- **22.** The first mod that needs it has it built here, never a syncing of its own. The client asks (a tooltip hovers a stack the server knows nothing about), gets an answer at once and again when it changes, at a limited rate. Worked design: `knowledge/archive/suite-api-sketches/heddle/api-sketch-0.7.md`, section 9.
- **23.** Stage 2, pushing off: an arm meets a wall or trunk in passing, on each client alone. Stage 3, reaching and holding: the server says what is reached for, so all see the same. Both wait for the author's word. Only the pack's own creatures get a file (the author, 2026-12-16).
- **24.** Stint saves `Target` inside every record in a world, and `Target` has no format number of its own: changing one of these codecs is a migration of Stint's record file, and a new saved field moves `Rec.FORMAT`.
- **25.** Give that entity a type that never saves, and make it again from the line when its chunk loads: a saved one comes back beside the new one.
- **26.** Every config gets a first-load test (`ClientConfigTest` in Heddle and Qualia), and its validators must take null. A headless server registers no client config, so no server run shows the fault; in the game NeoForge loads no client config after the bad one, and the crash report names whichever mod reads its own next.
- **27.** Redstone ore uses up a tool's right-click (it lights up), so nothing is reported there unless the player sneaks: a knack or a vein mark on it needs sneaking.
- **28.** The restoring trigger needs `include_free`, `include_periodic` and `include_minions`, or the coat never comes back; the quenching one wants a `cooldown` and leaves free hits out, so the restore is never dropped for depth.
- **29.** Tiers 4, 9, 10 and 11 have only crossbreeds, so a player reaches them by winning one at a lower tier first. That is meant. No test follows this chain: after moving or striking a crossbreed, check that each of these tiers still has a species that a lower tier breeds.
- **30.** **Graded outputs can stop a machine:** an output slot takes only the same item with the same components, so a run whose value differs from what lies there waits, and uses nothing up. Empty the slot after each run, or write a value that can't differ. A tank refuses a second value of its fluid in the same way.
- **31.** **What no test shows:** the rows hand the server the report a client would send; none runs a real client. After a change to what is drawn, to input or to the HUD, look in the game: (each mod's five or six steps, from its old testing page).
- **32.** Cantrip: `--test-world C1,C2 --jvm-prop cantrip.standin=true`, never with `cantrip.test=true`. Lode: `--test-world L1` alone, then `L2,L3` with `--jvm-prop lode.test.failOnce=300,300`; two overlays in `prototypes/lode/overlays/` must fail. Stint: `--test-world T,V --jvm-prop stint.test=true --jvm-prop heddle.test=true`; U1 to U3 each alone, by name.
- **33.** The switch is for single player: it registers a block and synced player data, so turn it off and restart before joining a server that runs without it. Try `/heddle test carve block` in a throwaway world: without the switch the block is gone from the save, and with it again it can come back invisible (break it).
- **34.** The suite is MIT: copy no code from GPL, LGPL or all-rights-reserved mods (EntityJS, Citadel, Epic Fight and others); read them for ideas where their licence allows it, and write it fresh. Code from an MIT or Apache mod keeps its notice in the jar.
- **35.** Its notice (`META-INF/NOTICE-AI.txt`) forbids decompiling or analysing its code: leave the jar closed. Its settings, and logs that name it, are fine to read.
- **36.** (your answer, on both pages)
- **37.** (a page `suite/instinct/docs/still-to-build.md`)
- **38.** A tool-use trigger looks at the held tool first, so a player's own knack never hides the tool's.
- **39.** Costs are meant to be felt, so that choosing a knack is a real trade.
- **40.** The mark goes in a commit of its own, once the mod has run in the full pack.
- **41.** No rule runs by itself for worldgen mobs, `/summon` with data or a baby from a spawn egg used on a grown mob: a script must call `Qualia.breed` or `Qualia.spawned`. A villager's child gets spawn rules (type `breeding`, no parents), not breeding rules.
- **42.** Not built. The record stays in `stint_records.dat` as for any target; the station's block entity keeps only its slots and the hold ([station contract](../../../knowledge/gameplay/suite-roadmap/station-contract.md)).
- **43.** (delete the line)
- **44.** `suite/qualia/docs/look-overlays-and-items.md`, "Items: a model by value"
- **45.** [Instinct] for what it decides and does (state trees). A creature with an Instinct tree runs none of its flagged goals, except in a state that says `own_goals`: use goals or a tree, not both.
- **46.** A mod may name its own cause (`HeddleApi.zoneWatches().noteCause`, Heddle 0.11.0). Stint counts it as named, so it fails the zone from the air too; the player is told "unknown", since Stint has no text for it yet.
- **47.** GeckoLib tint and overlay (in a compatibility mod, not in Qualia: the author's call); item tint (registering a colour handler replaces the item's own, so wrap `ItemColors.getColor` in a client mixin; it shows only on model layers with a `tintindex`).
- **48.** Not built: a biome cache shared by all threads. Beside Unium's climate memo it would save next to nothing; the author dropped it (2026-12-16).
- **49.** A `yield` outcome that changes the count would break this floor, and no load check sees it: on ore, let outcomes only mark the items.
- **50.** A record plays one at a time: starting another replaces it, and the replaced one's end is never told. A step that waits for its own end must also check in `resumed`.
- **51.** A data field that means something else, an event posted at another moment, and a new abstract method on an interface other mods implement are breaks too, though everything still compiles.
- **52.** The check only shows that the workspace's version lies in the range: raise the low end by hand when a mod starts using a newer call.
- **53.** Draw with the game's own shaders. The pack sets Iris's `allowUnknownShaders=false`, so with a shader pack on, a shader of a mod's own draws nothing in the level.
- **54.** `Component.translatable` takes only components, strings, numbers and booleans: development runs refuse anything else, and a released game breaks only when the text is sent or saved. The key check can't see keys built at run time from a prefix: keep those in the language file by hand.
- **55.** Knack does not refuse one that reads the world: it loads, and its first answer is kept for that stack until a reload.
- **56.** Small creatures break on the first hit, and an area spell fires the effect once for each creature it breaks: cost damage for that, and give an effect that wards, heals or summons a `cooldown`. If the breaking hit killed the creature, pieces aimed at it do nothing: write a burst on death as a trigger on `died` with `match: { broken: true }`.
- **57.** The meter empties here without crossing a step, so `on_fill` does not run: a display that shows `cantrip:break_step` must set its number back to 0 in `on_end`.
- **58.** Apothic's extra melee hits name the player as what struck, so each would count as another sword swing and fill the break meter: they are in `#cantrip:not_weapon_hits`. Add any new damage type that a player deals beside their swing.
- **59.** An entity type that is not registered refuses the whole file, the other mobs in it too: give each optional mod's mobs a look file of their own.
- **60.** For more veins raise `chance`: the worst chunk stays as it is. `tries` raises the worst chunk's time, so lower it first if new chunks stutter. A wide `spacing` on one ore makes the search dearer for every ore.
- **61.** The game adds about 6 ticks after every block not broken at once, and mining time is whole ticks, so a higher multiplier may change nothing: compare ticks per block, not multipliers.
- **62.** **Known limits, not bugs:** only blocks are ground (no boats, creatures or moving Create contraptions); a hand still goes into a wall higher than 1.25 blocks; on long stairs a planted foot still hangs part of the time. Only bones move, so the hitbox, name tag, fire and lead stay at the real place, and the climb is not eased while the creature is ridden.
- **63.** Two launches with the same seed gave the same biomes and heights but different ores and blobs below Y 64 (cause unknown, 2026-12-03). Before blaming a change for different land, compare two runs without it.
- **64.** A share in a spark profile is not the time a fix will save: the profiler inflates small, often-called code. Time a change with and without it before keeping it.
