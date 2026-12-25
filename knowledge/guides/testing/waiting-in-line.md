---
title: Waiting in Line
summary: A build, test server or whole turn that waits is a file, not a program (tools/line.js); how to queue one, be woken, read its result.
kind: guide
status: active
updated: 2026-12-25
covers:
  - tools/line.js
  - tools/line-wait.sh
relates_to:
  - knowledge/guides/testing/headless-server.md
  - knowledge/guides/testing/where-jobs-run.md
---

# Waiting in Line

A command that waits for its slot by itself holds about 35 MB, and 15 to 20 MB more for the shells around it, for hours. In the lean line one small runner holds the tickets of all jobs, and a job's program starts only once it is the first of its kind.

| To | Command |
|---|---|
| Queue a command | `node tools/line.js add [--what "<text>"] [--wait <min>] -- <the same command as before>` |
| Be woken when it ends | `sh tools/line-wait.sh <job> [<job>...]`, in the background. One for all your jobs: it ends with the first of them |
| See every job | `node tools/line.js list` |
| Read a result | `node tools/line.js show <job>`: its last lines, and its exit code |
| Take it back | `node tools/line.js cancel <job>`, for your own only. One that runs is ended with all it started |

`add` returns at once and prints the job's name and where its output goes.

- **What can queue:** `headless-test.js run`, `series` and `whole`, and what builds first (`suite.js`, `fixes.js`, `*-mutants.js`, `jobs.js run`). For a script of your own say `--kind pack`, `bare`, `build` or `whole`: the slot it takes first. The rest starts by itself: `hold`, `place`, `whole --first`, `--no-wait`, and anything inside a slot or a turn.
- **Same order, same rules:** the job's ticket is an ordinary one with the time of `add`. Its program takes over that place and gets its slot as every run does ([Headless Server & Slots](headless-server.md)). Only its first slot has the old place: a mutant set that queues again for its next build stands behind the others, as before.
- **One of each kind waits as a program:** the first in the line, since it looks at memory, turns and the author's game.
- **Your checkout must contain `tools/line.js`,** or the program would queue again at the end: `add` refuses then. It must also stay as it is until the job has ended.
- **Exit codes** are the command's own. 75: gave up, never ran. 130: cancelled. 70: not known, since the runner died while the job ran. None of them is a pass.
- **No command lengthens a wait.** A job gives up `--wait` minutes after `add`, and one queued again stands at the end, so count what is ahead before you choose the number. For a job of one's own that still waited, a later `givesUp` in its `<scratch>/slots/line/<job>.json` was taken over with its place kept (2026-12-25); a command that waits by itself has its own `--wait` besides.
- **The runner** starts with the first `add` and ends after 10 minutes without a job. If it dies, `line-wait.sh`, `list`, `show` or `add` start another, and every job keeps its place. Its errors are in `<scratch>/slots/line/runner.log`.
- **A job outlives its session.** Cancel what you no longer need.
- Results are kept for 7 days. Test: `node tools/test-line.js`.
