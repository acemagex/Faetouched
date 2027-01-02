---
title: How Much Is Tested
summary: Which tests a change needs to show that it works, which wait for a release, when a result still counts, and what a failing test gets.
kind: guide
status: active
updated: 2027-01-01
covers:
  - tools/suite-world.js
  - tools/needs-build.js
  - tools/*-mutants.js
  - tools/check-faults.js
relates_to:
  - knowledge/guides/testing/where-jobs-run.md
  - knowledge/guides/testing/dev-loop-and-author-checks.md
  - knowledge/lessons/rows-faults-and-clients.md
---

# How Much Is Tested

The author, 2026-12-25: "How much is necessary to ensure things function, as oppose to ensuring they are optimal? Optimal can come later." So a test runs when it can say something new about whether a thing works, and it runs once. No test is thrown away for this.

## What Runs When

| When | What runs |
|---|---|
| Every change | `node tools/verify.js --changed`. For a mod also its build, its unit tests and `suite.js check` or `fixes.js check` |
| A pack file in `stint/sequence/`, `instinct/` or `trellis/` | That mod's unit tests too (`node tools/suite.js gradle :stint:test`): they load the pack's own files, and `verify.js` does not run them |
| A mod's behaviour changes | That mod's server rows, once, on the final text: `node tools/jobs.js github <mod>` |
| Code is only moved or renamed | The build and the unit tests |
| A new visible feature | One short [hidden client](hidden-clients.md) that shows it. Again only if it failed or that code changed |
| Jars are about to be installed | One start of the full pack for the whole batch. If saved items or worlds change their form, one world made with the old jars is opened with the new ones |
| The final version of something that could touch Wicket's castle | One run [with the castle](hidden-clients.md#starting-one): every other test game starts without it |
| A new test guards against lost items, duplicated items or damaged saves | One planted fault for it, once: `jobs.js github <mod> --only "<its name>"` |
| Work on stutter, or code that runs every tick or frame | A timing: one pair, before and after. A second pair only if the first is unclear |
| Before a release that others download | The full sets of planted faults (`faults-<mod>`, `*-mutants.js`), and the rest of what touches items, saves and joining |

**A planted fault** (or mutant) is a copy of the code broken on purpose, to see that a test notices. It tests the test, not the mod. For any other new test, name in one sentence what would make it fail; whoever reviews reads that.

## When a Result Still Counts

- **Until its code changes:** the mod's own, or that of a mod it requires. Bringing `main` into a branch is no reason to run again if neither changed.
- **In a stack of branches,** once, at the top. A layer below runs alone only if it lands alone.
- **A document, a comment or a version number** changes no result. GitHub leaves the build of the mods out of a pull request that changes documents alone (`tools/needs-build.js`; Instinct's docs still build, since its tests run their examples); the document checks still run.
- **Don't wait** for a set that isn't needed any more. Go on, and cancel it if you started it.

## When a Test Fails

- **For a real fault:** mend it, then run what failed and the rows of the same mod once.
- **For its own fault** (timing, chance, a wrong setup): it gets one mend. If it fails so again, switch it off, open an issue that names it, and return to it when its feature is worked on. Never do this to a test that guards items or saves.
- **Beside other work on the same PC:** run it once more alone before it counts as a failure.

## Checks of Our Own Tools

A tool's tests (`tools/test-*.js`, `suite.js mutants`) run when that tool changes, and only those that belong to the change.

`tools/check-faults.js`, a check of `node tools/verify.js`, looks whether every fault of every `*-mutants.js` and every world fault still finds its text exactly once. It builds nothing. If your change took one's text away, give it a text that plants the same fault in the new code and run that one (`--only`); take it out only if the code it broke is gone.

## Reviews

One round, then a look at the mends. A second full round only for what can lose items or saves, and for what players send each other over the network.

## Why So Lean

Over 34 hours on 24 and 25 December 2026, 510 of 890 small-server runs on the author's PC were planted faults (9.3 of 13.7 hours), as were about 70 of the 80 hours of runs that sessions started on GitHub. In the nine pull requests read for this, what they caught was in the tests; the real faults came from rows, reviews and looks at the game. Why 32 fault runs on GitHub had failed was not found out.

**The price:** a badly written test can pass without checking anything, and it shows later, probably in play. That is accepted until a release.

**ShipCoop** follows the same choice in its own `docs/build-order.md` ("How much is tested"). The two needn't match word for word.
