---
title: "Lessons: Headless Runs & GitHub"
summary: "Path-scoped traps with server runs, the PC's line of turns, test-world runs and runs on GitHub: what an exit code says, and why a run waits or dies."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/**
  - fixes/**
  - tools/headless-test.js
  - tools/suite.js
  - tools/jobs.js
  - tools/*-mutants.js
  - prototypes/performance/**
relates_to:
  - knowledge/lessons/index.md
  - knowledge/guides/testing/headless-server.md
---

# Lessons: Headless Runs & GitHub

Loaded automatically when working on `suite/`, `fixes/`, or the tools that start runs. Jobs and the line as scripts see them: [Jobs, Processes & the Line](jobs-and-processes.md).

- **Read every non-pass row in `report.md` beside `--extra-mod`:** a mod dropped and given as a new jar has its names under `"From mods left out of this run (not checked)"` (status `look`, not `FAIL`), so a name missing from the server's list fails only after the merge. `tools/id-check.js` finds such names of ours at every commit since 2026-12-31: write one once, in an `extra-ids` file, with `# held by nothing: <what it is>` behind it. (2026-12-12, -16, -31)
- **Taking the slots one by one to have the computer alone jams it:** on 2026-12-23 a quiet gap, a workshop client and a portals client each held part of the slots and waited for the rest, with every build and server queued behind them for 18 minutes. `node tools/headless-test.js whole` takes them all in one turn. A holder whose command line does not name `headless-test.js` also loses its locks to older copies of the tool. (2026-12-23)
- **Isolate parallel test-world state & scope `where-said.js`:** Key shared test logs by record/scene so parallel test-world rows cannot mix output, and fence/drain dry-ground test pads against flat-world water. Remember `tools/where-said.js` scans `knowledge/` and rules only — also run `git grep` across `suite/` and `minecraft/kubejs/` on renames. (2026-12-13)
- **A run queued behind a "no client is open" wait starts in the gap between another session's runs:** Effluvia's queued full-pack server started that way between two Immersive Portals test clients. Ask the other session, or the one that started both, before queueing. (2026-12-22)
- **Immersive Portals 6.0.7 crashes at load without Cloth Config, which its file does not declare; both are in the test tier since 2026-12-23** (`NoClassDefFoundError: me/shedaniel/autoconfig/ConfigData`): if the run needs no portals, add `--drop-mod immersive_portals_core`. (2026-12-22)
- **A `--bare` run with C2ME fails "No client code is touched"** (its nested client mixins), and so does KubeJS beside LDLib2 (Rhino reads `IRendererResource`). The run then exits 1: judge it by its rows, never by its exit code. (2026-12-22, 2027-01-01)
- **A `--test-world` run exits 0 when its tests fail:** `tools/headless-test.js` checks only that the run finished ("The console commands run: pass"), so M1, M2 and M3 were taken as passed on exit 0 while each had failed. Read the counts in `[testworld] run ... finished: 1 fail`, or `latest.json` in the collected folder; "skipped" counts as no pass either. (2026-12-23)
- **Test-world tests run at the same time:** `/leshy` and a test's clean-up reach 64 blocks, and M2 and M3 stood 32 apart, so each swept away the other's creatures and stands, and both failed at things that work. Lay the grounds of tests that act on what is near farther apart than they reach. (2026-12-23)
- `--jvm-prop` takes no slashes, so no path: put the path in a file inside the test mod's jar. (2026-12-23)
- **A look for an open game must be able to stop the run:** joined to it with `;` it stopped nothing. It showed Shipbreaker open, and 18 seconds of tests ran beside it all the same. Join them with `&&`, and let the look fail when a game is open. (2026-12-25)
- **`jobs.js github` waits for a free machine first and reads the checkout's branch only then:** a commit not yet pushed, or a changed file, ends it too (2026-12-30). Instinct's rows were asked for, another branch was checked out while they waited, and the job ended with "GitHub has nothing for" that branch. Start such jobs from a second worktree that stays on the pushed branch (`git worktree add <folder> <branch>`, then that folder's own `tools/jobs.js`). (2026-12-26)
- **Commit, merge and switch nothing in a checkout where `jobs.js run` or `github-twin.js local` is at work:** at the end it compares the commit and the files with those at the start, and a change makes the log useless for the comparison, though a mutant set works on a copy. To join `main` meanwhile, do it in another worktree (`git switch --detach <branch>`, then `git push origin HEAD:<branch>`), and bring this one up with `git merge --ff-only` afterwards. (2027-01-01)
- **The game begins a new `latest.log` at midnight** (`TimeBasedTriggeringPolicy` in the `log4j2.xml` of NeoForge's loader) and packs the old one as `<date>-<n>.log.gz`; on GitHub that is midnight UTC. `tools/headless-test.js` read `latest.log` alone, so such a run failed with "no Mod List: block" though every row had passed, and errors before midnight went unseen. It reads them all now (`readServerLog`): use that in a tool of your own. A branch without it: read the rows' `ok` lines, and run again. (2026-12-27, -30)
- **GitHub cuts a run off after 90 minutes, and calls it "cancelled":** the clean rows took 17, each of Instinct's faults 7 to 8, so nine of ten were judged. No fault had failed: read `BITES` in the run's log, and run the rest alone. One fault can't be named to GitHub, since its name holds a colon: here, `node tools/line.js add --kind build -- node tools/suite-server.js --faults <mod> --only "<beginning>,<beginning>"`. (2026-12-26)
- **`--flat` makes no flat overworld in a pack run:** WorldWeaver's `force_default_world_preset` (`config/wover/main.json`) puts the pack's own world in place of what `server.properties` says (Wicket's castle got a sea instead of a void, 2026-12-30). A land built there with `fill` stood inside hills up to y 170, a creature began its trips inside rock and "never moved", and 46 trips were measured and reported before anybody looked. Build above the hills, clear the place first, and let the run compare the blocks at every start and goal, and a sample of the rest, with what was meant. A creature that never moves is a reason to look at the blocks before its figures are used. (2026-12-27)
- **A `--test-world` run whose rows were skipped still ends with exit 0** and "all checks passed": read the line `finished:` before the exit code. The stand-in player comes by itself; other switches (`heddle.test`, `knack.test`, `stint.test`) still have to be given. (2026-12-27, 2027-01-01)
- **A time limit on a test is there for a hang, so keep it far from the test's usual time on GitHub:** Hand and Hearth's `jumpingEqualsStepping` takes 6 to 20 seconds on a desktop and 20 to 80 on GitHub's shared machines, and once ran past the two minutes every test has: a red build with nothing wrong. Read the usual time from the job's log, and give a slow test a `@Timeout` of its own. (2026-12-30)
- **A test mod's thread that waits for the server must end with it:** a proof's server crashed after a minute, and the run held its slot for 28. Make the thread a daemon, and say FAILED at `ServerStoppedEvent`. (2026-12-31)
- **In a `waitFor` write a bracket as a dot (`.mine. `), never `[[]mine[]] `:** in JavaScript `[]` is an empty class that never matches. A run had its answer after 11 seconds and waited 12 minutes. (2027-01-01)
- **Run planted faults on GitHub from a branch of their own at a fixed commit:** they start only after the rows, and only if the branch's tip is still the checked-out commit, so a push in between stops them. (2026-12-24, read in the code)
- **A rows run on GitHub counts as failed without verdict lines,** even if every row passed. (2026-12-24)
- **A test of a recorder that samples must not judge how often it got to look:** `aLittleTooMuchWork` asked that 70% of the lost time be named and got 65% on GitHub, where the watcher had one or two looks at some pictures instead of ten. Ask that nothing goes to a wrong cause, and let "unknown" count as an honest answer. (2026-12-25)
- **A timed check can fail on the quiet computers and pass on the busy ones:** Snag's `aLittleTooMuchWork` on the real clock draws 1.94 s of 5 ms pictures and asked for more than 200 in the full seconds, of which one holds 200 at most. Only where a busy computer stretched it past two seconds did it pass. Before calling a red test a busy server's doing, work out what an exact computer gives, and run it alone a few times. (2026-12-25)
- **`--collect-dir` takes only what the commands of `--commands` wrote:** a script of an overlay wrote its list while the server loaded, and the run ended with "collected 0 file(s)". It still lay in `slots/<slot>/server/local` of the scratch folder, until the next run in that slot. Let a command write such a file, or copy it at once. (2027-01-02)
- A ticket for the whole computer (`node tools/headless-test.js whole`) gives up after 240 minutes unless `--wait <min>` says more, and a long line outlasts that: the second tilted-tree run stood third after 3 h 40 min and would have lost its place. Give `--wait` for the line there is, queue the new ticket before ending the old one, and let the script's last line say whether the client ever started ("started pid" in its log), never the exit code alone. (2026-12-24)
