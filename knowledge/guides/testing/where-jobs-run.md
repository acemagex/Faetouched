---
title: Where Jobs Run
summary: One command runs a build, test or mutant job on this PC, on GitHub or in a cloud session; what each can do, whose result counts, and the switch.
kind: guide
status: active
updated: 2026-12-24
covers:
  - tools/jobs.js
  - tools/jobs.json
  - tools/github-twin.js
  - tools/suite-server.js
  - .github/workflows/twin.yml
relates_to:
  - knowledge/guides/testing/headless-server.md
---

# Where Jobs Run

`node tools/jobs.js run <job>` runs a job where it belongs, and its exit code is that of the result that counts. Run it in the background: here it waits in the usual line ([Headless Server & Slots](headless-server.md)).

| Command | What it does |
|---|---|
| `jobs.js run <job> [--only <name prefix>] [--where pc]` | This PC runs the job. If GitHub can take it, it runs there too, for the comparison. |
| `jobs.js where <job>` | Where it could run now, where not, and why. Starts nothing. |
| `jobs.js status` | The line here, GitHub's runs, the evidence per job, the switch. It also compares pairs that have ended. |
| `jobs.js here <job>` | The job alone, on whatever machine this is. GitHub and a cloud session call this. |
| `jobs.js brief <job>` | The text to start a cloud session with. |

**While the author plays**, this PC's side waits until 5 minutes after the game closes ([While the Author Plays](while-the-author-plays.md)). GitHub's side starts at once if the checkout is clean, its commit is pushed and no limit below holds it back. The command ends with this PC's side.

Jobs: `suite-tests`, `fixes-tests`, `anneal-mutants`, `effluvia-mutants` and `suite-server` (every suite mod on bare servers); on this PC only `cantrip-`, `knack-`, `stint-` and `trellis-mutants`.

## What Each Place Can Do

| | This PC | GitHub | Cloud session |
|---|---|---|---|
| Machine | 31 GB, shared with the author and every session | 4 processors, 16 GB, a fresh one per job; free for a public repository | About 4 processors, 16 GB; costs the author's plan usage |
| Can run | Everything | Whatever builds from the repository and public libraries | The same, once its network allows NeoForged's and Mojang's hosts (not tried) |
| Can't run | | The full pack, clients, timings, anything that needs the mod jars | The same |
| Starts by | The line | `jobs.js run`, by itself | A session or the author; no script can start one without a trigger the author sets up |
| Result comes as | The log | The run's log, readable by anyone signed in | The session's answer, or a branch it pushes |
| When full or failing | The job waits | It is left out, or asked once more at the end; this PC goes on | Nothing depends on it |

- **Minecraft's own files** never go into a log, an artifact, a cache or the repository: anyone can read those.
- **A server on GitHub** needs Minecraft's licence accepted there. The author said yes on 2026-12-24, for this repository's bare test servers on GitHub's machines and nothing else. One step of `twin.yml` does it, for `suite-server` only; no tool passes it on.
- **Use a cloud session** for work that needs Claude, not for a plain job: GitHub does that for nothing.

## Planted Faults in One Go

`suite.js world-faults` builds before each fault's run, so it gains nothing from a [series](headless-server.md). A script that makes all fault jars first and then runs their servers in one series does. It works in a plain copy without `.git`, which needs `suite/`, `tools/`, `reference/modlist.csv` and `mmc-pack.json`; without the last, no server starts.

## Whose Result Counts

This PC's, always, while `githubDecides` in `tools/jobs.json` is `false`. **That one switch is the author's**, and turning it on is a pull request they decide.

When it is on, a kind of job counts as proven after 10 pairs (`pairsNeeded`) that all match, some on code that must fail. For such a job GitHub's result is taken while others wait in the line here. If GitHub gives none, this PC runs the job. Jobs that aren't proven go on as before. The checks a pull request needs never change with it.

## One Form for Every Result

Every log ends with one `JOB VERDICT ["name","verdict"]` line per test, planted fault or failed task, and one `JOB END {...}` with their number. A log without a complete end is no result. Neither is a run that died of the network, the disk or its time limit, since that says nothing about the code.

## The Comparison (`tools/github-twin.js`)

`jobs.js` does this by itself; by hand, for a clean checkout whose commit is pushed: `github-twin.js start <job>`, `local <job>`, then `compare <job>` (exit 0: all verdicts agree, 1: some differ, each is named, 3: a side isn't done).

- **Limits:** at most 8 runs at once over all sessions, one per commit and job, none while a pull request's checks wait for a runner, 60 minutes each. A new start on the same branch cancels the older one. No schedule.
- **A new job** needs an entry in `JOBS` (`tools/github-twin.js`) and, unless it says `notOnGithub`, its name in `.github/workflows/twin.yml`.
- **Tests:** `node tools/test-jobs.js`, `node tools/test-github-twin.js`, `node tools/test-suite-server.js`.
