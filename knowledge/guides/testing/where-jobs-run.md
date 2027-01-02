---
title: Where Jobs Run
summary: One command runs a build, test or mutant job on this PC, on GitHub or in a cloud session; what each can do, whose result counts, and the switch.
kind: guide
status: active
updated: 2026-12-31
covers:
  - tools/jobs.js
  - tools/jobs.json
  - tools/github-twin.js
  - tools/suite-server.js
  - tools/fixes-server.js
  - tools/parts.js
  - .github/workflows/twin.yml
relates_to:
  - knowledge/guides/testing/headless-server.md
  - knowledge/guides/testing/how-much-is-tested.md
---

# Where Jobs Run

`node tools/jobs.js run <job>` runs a job where it belongs, and its exit code is that of the result that counts. Run it in the background: here it waits in the usual line ([Headless Server & Slots](headless-server.md)).

| Command | What it does |
|---|---|
| `jobs.js run <job> [--only <name prefix>] [--where pc]` | The job runs on GitHub if its result counts there (below). Else this PC runs it, and GitHub beside it, for the comparison. |
| `jobs.js github <mod>` | A mod's rows, on GitHub alone (next section). Any job's name works too. |
| `jobs.js where <job>` | Where it could run now, where not, and why. Starts nothing. |
| `jobs.js status` | The line here, GitHub's runs, the evidence per job, the switch. It also compares pairs that have ended. |
| `jobs.js here <job> [--part 2/4]` | The job alone, or one part of it, on whatever machine this is. GitHub and a cloud session call this. |
| `jobs.js brief <job>` | The text to start a cloud session with. |

**While the author plays**, this PC's side waits until 5 minutes after the game closes ([While the Author Plays](while-the-author-plays.md)). GitHub's side starts at once if the checkout is clean, its commit is pushed and no limit below holds it back. The command ends with this PC's side.

Jobs: `suite-tests`, `fixes-tests`, `suite-server` (every suite mod on bare servers), `rows-fixes` (the Fixes' server rows, `tools/fixes-server.js`; its row `join` needs AStages' jar and runs only on this PC), `<mod>-mutants` for Anneal, Cantrip, Effluvia, Hand and Hearth, Knack, Stint and Trellis, and two for each mod with a `testing/world-faults.json`: `rows-<mod>`, the rows its faults use, which must pass, and `faults-<mod>`, where every planted fault must fail its row (none for a mod without faults). Both run on bare servers. A new mod gets them by itself. The few faults whose row needs the whole pack are left out; `suite.js world-faults` runs them here.

## A Branch's Own Rows on GitHub

```bash
node tools/jobs.js github haftandhelm
```

Run it in the background, from the branch's checkout. It needs only `git` and `gh api`, so a cloud session can use it; its GitHub login must be allowed to start workflows. Nothing runs on this PC.

1. **Before:** bring `main` into the branch (its own `twin.yml` and tools run), commit, push. A checkout with changes, or one that GitHub's branch has moved past, is refused, and it looks again after each wait for a machine: work on in another checkout until the run has started (an edit meanwhile ended one with "no result", 2026-12-27).
2. **It runs the rows** (`rows-<mod>`), on one machine: every command file that `world-faults.json` names, on the code as it is. Each file has a server of its own and 25 minutes. Before a file is full, give new rows one of their own (`"commands"` in their faults, as Instinct's `water.json`): a planted fault then plays that file only, not every row before its own.
3. **Planted faults only when named:** `--only "<name prefix>"` runs those of a new row, on one machine; several prefixes with commas between them, 81 characters in all. The full set is the job `faults-<mod>`, in up to 8 parts, three at a time: [before a release](how-much-is-tested.md).
4. **It prints** the failing row, the server's last 40 lines, a `FAILS <name>` line per failure and the run's link. Exit 0: all passed; 1: something failed; 3: no result, which is no pass.

- **New rows play here first, each alone:** a run ends at its first failed row, so five new rows of Instinct cost 28 minutes on GitHub for a mistake in the first of them (2027-01-01). Here a row takes about a minute: `headless-test.js run --bare --commands <list with that row>`, several in one `series` ([Headless Server](headless-server.md)).
- **It counts** (below): give the run's link in the pull request. For a commit whose ID starts with 0 the command says that this PC runs it too.
- **A job that waits here for the same rows** is withdrawn only once its GitHub run has started.
- **When GitHub is full** it asks again every 5 minutes for up to 4 hours. There is no order among those that wait, but no set needs more than 3 free machines to start, so don't split one by hand: push once, when the branch is ready, not after each edit.
- **Not covered:** command files that no fault names (a second start, a row beside another mod) and rows that need the full pack. This PC runs those.

## What Each Place Can Do

| | This PC | GitHub | Cloud session |
|---|---|---|---|
| Machine | 31 GB, shared with the author and every session | 4 processors, 16 GB, a fresh one per job, several for a long one; free for a public repository | About 4 processors, 16 GB; costs the author's plan usage |
| Can run | Everything | Whatever builds from the repository and public libraries | The same, once its network allows NeoForged's and Mojang's hosts (not tried) |
| Can't run | | The full pack, clients, timings, anything that needs the mod jars | The same |
| Starts by | The line | `jobs.js run`, by itself | A session or the author; no script can start one without a trigger the author sets up |
| Result comes as | The log | The run's log, readable by anyone signed in | The session's answer, or a branch it pushes |
| When full or failing | The job waits | Below | Nothing depends on it |

- **Minecraft's own files** never go into a log, an artifact, a cache or the repository: anyone can read those.
- **A server on GitHub** needs Minecraft's licence accepted there. The author said yes on 2026-12-24, for this repository's bare test servers on GitHub's machines and nothing else. One step of `twin.yml` does it, for `suite-server`, the `rows-` and the `faults-` jobs only; no tool passes it on.
- **Use a cloud session** for work that needs Claude, not for a plain job: GitHub does that for nothing.

## Planted Faults in One Go

`suite.js world-faults` builds before each fault's run, so it gains nothing from a [series](headless-server.md). A script that makes all fault jars first and then runs their servers in one series does. It works in a plain copy without `.git`, which needs `suite/`, `tools/`, `reference/modlist.csv` and `mmc-pack.json`; without the last, no server starts.

## Whose Result Counts

`tools/jobs.json` says it per kind of job. **Only the author's word turns a kind on.** On 2026-12-24 they said: each kind once its comparison matches.

| Kind | Jobs | Counts |
|---|---|---|
| `gradle` | `-tests` and `-mutants` | GitHub's result, for a job of which one whole run matched here and there |
| `servers` | `suite-server`, `rows-`, `faults-` | GitHub's result, for every mod: all run through the same code, so one matching set of planted faults stood for all (`onePairForAll`) |
| | Full-pack servers, clients, anything that draws or is timed | This PC only, never a job here |

For the caller nothing changes: `jobs.js run <job>`, started in the background from a clean checkout whose commit is pushed. GitHub runs it also while the author plays. It prints a `FAILS <name>: <why>` line per failure and the run's link, and its exit code is the result's. `--where pc` keeps a run here. `jobs.js status` says per job where it stands. The checks a pull request needs never change with it.

**Still compared:** a commit whose ID starts with 0, one in sixteen, runs in both places. If they differ once, every job of that kind runs in both places again, with this PC's result counting. Tell the delegating session, and turn the kind off in `jobs.json` by pull request: a cloud session sees only that file, not the comparisons. Once the cause is known and mended, a pull request puts the GitHub run's number under `settled`.

| GitHub | What `jobs.js run` does when its result counts |
|---|---|
| Has run this commit already | Reads that result, at once |
| Is full, or a pull request's checks wait | Asks again every 5 minutes for an hour, then runs the job here |
| Refuses because the hour's API calls are used up | Waits until the reset, then goes on (`tools/gh-limit.js`) |
| Ends without a result (network, disk, a machine lost) | Starts it there once more, then runs it here |
| Is slow | Waits 120 minutes (180 for a set in more than 3 parts), then runs the job here |
| Can't be reached, or the commit isn't pushed | Runs it here at once, or after 10 minutes if the run had begun |

A failing test is a result, never a reason to run again. Where this PC's result counts, a full or failing GitHub is only left out of the comparison, or asked once more at the end.

## One Form for Every Result

Every log ends with one `JOB VERDICT ["name","verdict"]` line per test, planted fault or failed task, and one `JOB END {...}` with their number. A log without a complete end is no result. Neither is a run that died of the network, the disk or its time limit, since that says nothing about the code.

## Parts

A long job is split over several of GitHub's machines (`parts` in `JOBS`): each runs every n-th fault, and the clean copy first. One run works on 3 parts at a time (`max-parallel` in `twin.yml`), and the next begins as one ends. The result counts only if every part is there, came to its end, and agrees on what all of them ran. This PC runs a job whole. A run with `--only` stays on one machine; for planted server faults it takes several beginnings (`--only "a cut,a hit"`), so a few runs do where each small group would start one.

## The Comparison (`tools/github-twin.js`)

`jobs.js` does this by itself; by hand, for a clean checkout whose commit is pushed: `github-twin.js start <job>`, `local <job>`, then `compare <job>` (exit 0: all verdicts agree, 1: some differ, each is named, 3: a side isn't done).

- **Limits:** at most 14 machines at once over all sessions, one run per commit and job, none while a pull request's checks wait for a runner, 90 minutes a machine. A new start on the same branch cancels the older one. No schedule.
- **GitHub's own rules** (read 2026-12-24): standard machines are [free and unlimited for public repositories](https://docs.github.com/en/actions/reference/runners/github-hosted-runners); a free account gets [20 jobs at once, 6 hours each, 256 per run](https://docs.github.com/en/actions/reference/limits), pull request checks included. They are [only for producing, testing and publishing the repository's own software](https://docs.github.com/en/site-policy/github-terms/github-terms-for-additional-products-and-features), and excessive use may be cut off: so only a commit that needs testing, once.
- **API calls:** 5,000 an hour for the author's account, all sessions together, the cloud's too. Once they are used up, merges stand still as well (2026-12-24, 16:48). Measured then: about 180 calls a minute, of which this PC's `gh` made about 5. So let `jobs.js` wait, once per job, in the cloud too: no loop of your own round `github-twin.js start` or a run's state, since one start asks once per busy run. `gh api rate_limit` showed a wrong count (209, when 5,200 were used): the headers of any real call (`gh api -i`) say it right (cause unknown).
- **A new job** needs an entry in `JOBS` (`tools/github-twin.js`), nothing in the workflow.
- **Tests:** `node tools/test-jobs.js`, `node tools/test-gh-limit.js`, `node tools/test-parts.js`, `node tools/test-github-twin.js`, `node tools/test-suite-server.js`.
