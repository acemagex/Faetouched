---
title: Waiting in Line
summary: A build, test server or whole turn that waits is a file, not a program (tools/line.js); how to queue one, be woken, read its result.
kind: guide
status: active
updated: 2027-01-02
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
| Queue a command | `node tools/line.js add [--what "<text>"] [--wait <min>] [--not-after <HH:MM>] [--minutes <n>] -- <the same command as before>` |
| Let it wait longer | `node tools/line.js longer <job> --until <HH:MM>` or `--minutes <n>` (added to its present end) |
| Be woken when it ends | `sh tools/line-wait.sh <job> [<job>...]`, in the background. One for all your jobs: it ends with the first of them |
| See every job | `node tools/line.js list` |
| Read a result | `node tools/line.js show <job>`: its last lines, and its exit code |
| Take it back | `node tools/line.js cancel <job>`, for your own only. One that runs is ended with all it started |

`add` returns at once and prints the job's name and where its output goes.

- **What can queue:** `headless-test.js run`, `series` and `whole`, and what builds first (`suite.js`, `fixes.js`, `*-mutants.js`, `jobs.js run`). For a script of your own say `--kind pack`, `bare`, `build` or `whole`: the slot it takes first. `suite-server.js` builds first, so it is `build`: queued as `bare` it held a server's place that its own build then waited behind, two minutes for each such job in the line. The rest starts by itself: `hold`, `place`, `whole --first`, `--no-wait`, and anything inside a slot or a turn.
- **`--kind` takes no slot and no turn,** it only names the one the script takes itself. A client started by `--kind whole -- sh x.sh` holds nothing and runs beside other sessions' servers, and `add` doesn't say so: on 2026-12-25 one did for four minutes. Queue `headless-test.js whole --what "<text>" --minutes <n> -- sh x.sh`, and look for `WHOLE COMPUTER HELD` in the job's output.
- **Limits:** `whole` takes at most 120 minutes and `place` whole gigabytes only. A turn booked for another program must carry exactly the name that program looks for.
- **Two waits, one after the other:** `--wait` limits only the one in this line. The command then waits for its slot by its own `--wait` (240 or 900 minutes), so a job meant for the night can begin by day. `--not-after 08:00` holds for both: it gives up (75) at that time, and hours that the author's game took don't move it. It is about the job's first slot, so a set that has begun goes on. A script of your own must use this version's `headless-slots.js`, or only the line's wait keeps it. Times are this computer's; one that has passed means tomorrow.
- **Never edit a job's file.** The runner may write it at that moment, and the job could start twice. `longer` leaves a request that the runner takes up, and says what came of it: the new time, or an error (exit 2) if the job had started, ended or been cancelled. `NOT YET` (exit 1) means that the runner hasn't taken it up: one of an older version first makes way, which it does once nothing that it started runs.
- **Whose job it is** stands at the end of its line in `list`, as the session's name for `SendMessage`. `longer` refuses another session's job unless you say `--anyone`. Jobs from before 2026-12-25 name nobody.
- **Same order, same rules:** the job's ticket is an ordinary one with the time of `add`. Its program takes over that place and gets its slot as every run does ([Headless Server & Slots](headless-server.md)). Only its first slot has the old place: a mutant set that queues again for its next build stands behind the others, as before.
- **One of each kind waits as a program:** the first in the line, since it looks at memory, turns and the author's game.
- **A wait that belongs to a session ends with the app:** a `headless-test.js whole` in the background was dropped after four hours in the line when the app was restarted. For a long wait use `add`, and `line-wait.sh` to be woken: then only the waking is lost.
- **Your checkout must contain `tools/line.js`,** or the program would queue again at the end: `add` refuses then. It refuses with the same words ("from before the lean line") when the shell stands in another folder and the script's path is relative: give that path in full. It must also stay as it is until the job has ended.
- **A job sees the files as they are when it starts, not when it was queued:** a build queued from the folder one goes on working in compiles a half-made edit (Instinct, 2026-12-30). Give builds a checkout of their own (`git worktree add --detach <folder> <commit>`). While the job still waits, that folder may be moved to a newer commit, and one turn then serves for both.
- **Exit codes** are the command's own. 75: gave up, never ran. 130: cancelled. 70: not known, since the runner died while the job ran. None of them is a pass.
- **The runner** starts with the first `add` and ends after 10 minutes without a job. If it dies, `line-wait.sh`, `list`, `show` or `add` start another, and every job keeps its place. Its errors are in `<scratch>/slots/line/runner.log`.
- **A job outlives its session.** Cancel what you no longer need.
- Results are kept for 7 days. Test: `node tools/test-line.js`.

## Short Builds Between Two Turns

A build that says it takes at most 3 minutes, and has waited 15 when a whole turn ends, goes next. It goes before every waiting whole turn, also one with `--first`, and before the other builds, even if it [stands behind](#who-stands-behind). That is the author's word.

- **How to say it:** `node tools/line.js add --minutes 2 -- <command>`. Without the lean line: `FAETOUCHED_BUILD_MINUTES=2` around the command, or `withBuildSlot(what, fn, { minutes: 2 })` in a script. Nothing else counts: a script that takes its slot with `acquireSlot` directly gets no gap.
- **They are kept:** when its minutes are over, the line ends the build and all it started. The last line then begins with `ENDED BY THE LINE` and says that this is no verdict.
- **One gap between two whole turns:** up to three such builds, side by side if the slots are free. Whoever comes fourth, or has not waited long enough when the turn ends, waits for the end of the next one.
- **In `slots`** such a build has `a short build (2 min) that goes next when a whole turn ends` behind its name, with `after 10:35 UTC` while it has not waited long enough, or `that goes next, before every whole turn` in the gap.
- **Nothing else changes:** a build without stated minutes, or a set of planted faults, waits as before. While the author's game is open, nothing starts.
- A whole turn that waits since before this rule doesn't know it, and may still go first.

Test, with planted faults: `node tools/test-short-builds.js`.

## Who Stands Behind

The line goes by arrival. At the author's word some tickets stand behind all others, whenever they came: `"order": "<path>"` in `~/faetouched-headless/settings.json` names a file that says whose.

`{ "behind": ["<name>", "<name>"], "until": null }`

- **Who:** every ticket whose text (`--what`, or what a tool calls its build) begins with one of the names, in capitals or not. What a job of the lean line starts counts by the job's text too.
- **How long:** `until` is a time in milliseconds, or `null` for no end. Without the file, with one that can't be read, or once it has run out, the order is that of arrival. Other entries in the file are ignored.
- **What it does:** runs, builds and whole turns that stand behind wait for all others of their kind, and for whole turns, even those that came later. A whole turn that stands behind and has begun to collect slots gives them back while another run or build waits. Among themselves they keep their order.
- **What it doesn't:** what runs is never stopped, and `whole --first` still goes before everyone but a [short build](#short-builds-between-two-turns) that is due. Memory is shared as before: a server that stands behind may take it before one of our builds does.
- **While tickets wait:** each waiting program looks at the mark every few seconds and moves its own ticket. One started with an older copy of the tools keeps its place until it has had its turn.

Test, with planted faults: `node tools/test-line-order.js`.
