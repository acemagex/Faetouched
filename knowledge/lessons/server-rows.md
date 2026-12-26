---
title: "Lessons: Writing Server Rows & Planted Faults"
summary: "Traps in writing a suite mod's own server rows, their stand-in players and the faults planted against them."
kind: reference
status: active
updated: 2026-12-26
covers:
  - suite/*/testing/**
  - suite/*/src/main/java/**/test/**
  - suite/*/src/test/java/**
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/suite-and-testing.md
---

# Lessons: Writing Server Rows & Planted Faults

Loaded automatically when working on a suite mod's rows, faults or unit tests. How a run behaves is in [Suite & Headless Testing](suite-and-testing.md).

- **A row that takes its points from the code under test cannot catch that code:** Pollard's rows asked its own path source where the notch lies and then traced there, so a notch on the wrong side passed. Work the point out in the row, or let the row check what came of it. (2026-12-24)
- **A row that touches before it looks can end what it checks:** a touch on a target whose tree was gone made Stint look, and end the record, so "the work is over" passed with the code that ends it taken out. Look first, touch after. (2026-12-24)
- **A look for an open game must be able to stop the run:** joined to it with `;` it stopped nothing. It showed Shipbreaker open, and 18 seconds of tests ran beside it all the same. Join them with `&&`, and let the look fail when a game is open. (2026-12-25)
- **Two averages are only alike over the same trips:** the JavaScript trial's 13.6 s for terraces was a mean over the 14 of 200 lands that every method crossed, and stood beside Instinct's over all of them. The gap hid a fault: a climb was priced by its distance, so walks with moves in them came out seconds too short and looked as good. Run both over the same cases before setting them side by side, and let a test hold each part of a sum. (2026-12-25)
- **Test lands must hold every kind of thing the code tells apart:** Instinct's way-finding passed a hundred lands of each kind, all of whole blocks, and stood for good beside a fence post. It looked at thin things every eighth of a block counted from where a line began, so the same line answered differently from a point along it. A reviewer's field of posts showed it at once. Where an answer may not depend on the start, a test must ask from several. (2026-12-25)
- **"It got there in the end" hides why it lost its way:** the long trial let a body ask for a new route and counted the walk as good. Printing the ticks before each such ask showed two causes at once: a body in the air cannot step up, and the game takes one step up in a move. With both held, asks fell from 14 to 1 in 1,649 walks. The trial also printed only its first twelve notes, and lines of no weight pushed out the one walk of 2,691 that never arrived: print what failed first, and all of it. (2026-12-25)
- **An edit to a mod's code can cut an older planted fault off from its line, and `verify.js` says nothing:** `level` became `near` in `Cubes.java`, the fault "way-finding blind to what harms" no longer found its text, and both of GitHub's runs ended on it. `worldProblems` of `tools/suite-world.js` tells in a second, without a build, and `suite.js check` asks it too: look before the push. (2026-12-26)
- **A row that holds a sum of time to the real clock tests the computer:** `way-crowd` would have failed on a slow machine and passed a broken share-out on a quick one (a reviewer). Hand the code a clock, and let the row's own go on by so much for each look. (2026-12-26)
- **What counts inside an object that is made anew never gets to its limit:** Instinct's follower says "stuck" after 20 ticks, and a goal on the move had it made anew every 10, so a creature ran against a hidden block for good. Each of the two had passed its own tests. A reviewer held the body fast and let the goal move. Try such a counter together with whatever begins it anew. (2026-12-26)
- **A test that waits for something can pass because that was about to happen anyway:** "a goal elsewhere ends the wait" passed with its rule taken out, since the next look fell into its 25 ticks by itself. Right after a new test is green, take its rule out once: 3 of 13 of Instinct's new ones showed nothing. (2026-12-26)
- **A quicker way through the code puts older tests out of work:** once Instinct tried a straight line first and took a way's end along, 11 of 90 planted faults were no longer caught, and every test still passed: the new step answered before the rule under test was reached. Two server rows failed at things that worked, for the same reason: a creature with 100 places to look at got out of a trap made for it, and an answer came before one had walked into a dead end. After an optimisation run the mod's planted unit faults and the rows it touches again, and give each idle test a case that the new step can't answer. (2026-12-26)
- **An object that begins anew keeps what its arrays held:** Instinct's search began again in place, its places still marked as seen from the first round, and answered "walled in" after one place. 16 new tests were green, since on their flat ground a straight line always answered. A table of the trial showed it: "no way" had gone from 7 to 29 %, while the cost everybody looked at was better than ever. After an optimisation compare every column of behaviour, not only the cost, and hold each answer against the slow way's (4,051 of them, none wrong after the mend). (2026-12-26)
- **A count that is too good is a wrong count:** in the row `way-known` twelve searches had seen 11 places more than one alone, though each sees 100 before it waits: one line set the count to 1 in place of adding 1. Work out what a figure must be at the least before being glad of it. (2026-12-26)
- **`jobs.js github <mod> --only` takes no colon:** a fault named "looks for ways: ..." is asked for as `--only "looks for ways"`. With the colon it ends with exit 2 and starts nothing. (2026-12-26)
- **`jobs.js github` waits for a free machine first and reads the checkout's branch only then:** Instinct's rows were asked for, another branch was checked out while they waited, and the job ended with "GitHub has nothing for" that branch. Start such jobs from a second worktree that stays on the pushed branch (`git worktree add <folder> <branch>`, then that folder's own `tools/jobs.js`). (2026-12-26)
- **GitHub cuts a run off after 90 minutes, and calls it "cancelled":** the clean rows took 17, each of Instinct's faults 7 to 8, so nine of ten were judged. No fault had failed: read `BITES` in the run's log, and run the rest alone. One fault can't be named to GitHub, since its name holds a colon: here, `node tools/line.js add --kind build -- node tools/suite-server.js --faults <mod> --only "<beginning>,<beginning>"`. (2026-12-26)
- **A stand-in's blow is a weak one:** a `FakePlayer` never ticks, so its attack strength stays near 0. Set the base of `Attributes.ATTACK_SPEED` to 1024 for the blow, and back to 4. (2026-12-24)
- **Stint's hammer with nothing to strike ends a tick later, not at once:** it ends through a choreography of 0 ticks. A row that looks in the same tick sees the step still open. (2026-12-24)
- **A unit test that reads Stint's hammer settings needs the game's registries:** without them it fails with "Not bootstrapped", on GitHub first when nothing is built here. Call `SharedConstants.tryDetectVersion()` and `Bootstrap.bootStrap()` in `@BeforeAll`, with an empty `LoadingModList` before them (Pollard's `ShippedTest`). (2026-12-24)
