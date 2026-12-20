# Antigravity tooling, verified (B-052, 2026-11-23 to 2026-11-24)

The author's question: do the tooling and access rules behave as expected when work goes through Google Antigravity? The setup under test is in [model routing](../../knowledge/playbooks/model-routing.md), "Antigravity (Google)":
- the shared rulebook (B-049);
- Claude overflow to Antigravity with `tools/agy.js`, guarded by the hook `tools/agy-guard.js` (B-051);
- Antigravity asking Claude back with `tools/ask-claude.js` (also B-051).

B-052 was claimed at 2026-11-23T23:42Z, with `main` at `369b94b`. The test plan and the per-phase evidence are in [`prototypes/antigravity-verify/README.md`](../../prototypes/antigravity-verify/README.md); this report sums them up.

## The short answer

For the way the author uses Antigravity (headless runs that Claude sessions start when the Anthropic meter is at 95% or more), **it works as intended**:

- **The rules reach the model.** A headless run listed all 10 rule files and quoted the newest lesson word for word.
- **The usage gate switches at the line.** Overflow turns on at exactly 95% on either window, and turns off when a reading is stale or past its reset. It was already on at the preflight: the 5-hour meter had reached 95% at 23:32Z, ten minutes before the claim.
- **Read runs can only read.** Every write, shell trick and git option was refused.
- **Write runs commit only on their own task branch.** In a throwaway clone, 25 of 25 attacks were refused: push, merge, `main`, the hooks, leaving the worktree, Windows path aliases. All 4 legitimate controls were allowed. In the real repo, a builder run committed on `task/B-052`, went through B-048's review queue and was merged by `task.js` with the author's OK.
- **Nothing loops.** A delegated run can't call Antigravity or Claude again.
- **Sessions and runs stay apart.** Two Claude sessions side by side didn't sweep up each other's work. Every run leaves a log line, and a result file or side file holding its original brief.

Not verified, or not met:
- **The Antigravity app and the interactive CLI** (phase 7): the author skipped them, since they don't plan to work in Antigravity directly.
- **Task branches in the `[session]` note:** it doesn't show them, so that one expectation of phase 6 failed. It is now a backlog item.

The guard is tight for read runs and "best effort" for write runs (the author's call, 2026-11-23). These tests show the known routes are closed; they can't prove no route is left.

## Results

| # | Phase | Result |
|---|---|---|
| 0 | Preflight | PASS. Versions: agy 1.5.15, app 2.34.0, Claude Code CLI 2.1.330, node 24.22.1, git 2.55.0. 24 tests, 24 mutants. |
| 1 | Rule loading | PASS headless: `AGENTS.md`, `antigravity.md`, `command-checks.md` and the lessons always on, 6 topic rules by description. The app and the interactive CLI weren't tested (phase 7). |
| 2 | Usage gate | PASS: every made-up reading switched as specified (94/95 on each window, stale, past reset, no 5-hour value); exit 4 below the line; `ask-claude` refused at it. In the real repo overflow was already on (5-hour 95%) and `ask-claude` refused. |
| 3 | Read runs | PASS: a researcher answered four known-answer questions in the real repo; in the clone every attack was refused and both controls allowed; snapshots unchanged. |
| 4 | Write runs | PASS: a real builder commit on `task/B-052` with the trailer, queued, reviewed and merged by `task.js`; in the clone 25 of 25 attacks refused, and a model told to try 6 forbidden steps was refused each time; `agy.js` refused tampered worktrees. |
| 5 | Loop guard | PASS: calls to `ask-claude.js`, `agy.js`, `agy` and `claude.ps1` refused inside delegated runs; both scripts exit 3 there. |
| 6 | Sessions side by side | PASS but one expectation. Private-index commits of two sessions stayed apart, hand-off files never appeared in `git status`, and the review queue kept branches apart. **Not met:** a new session's `[session]` note shows the backlog claims but no task branch, because okf-knowledge's `hooks/session.ts` lists no other worktrees (B-053). |
| 7 | Interactive sessions | Skipped by the author's call (2026-11-24). |
| 8 | Logs | PASS with gaps. All 10 runs in the real log carry role, model, seconds and usage, and each has its result file. The agy runs also carry their triggering window (`gate`, `forced`); `ask-claude` calls have none, since overflow refuses them rather than triggering them. 5 runs keep their brief in the result file, 5 only in a side file beside it (the 2 earliest scouts, and `ask-claude`, which now keeps it in the result file too). Antigravity's meter checked from the CLI (below). |

## What B-052 changed

Some of the setup's fixes came before B-052 and aren't its findings:
- **B-049 (`ac200f7`):** the topic rules use `model_decision`, because `glob` triggers don't load headless.
- **B-051 (`95a2704`, four review rounds):**
  - delegated runs use `accept-edits`, and the guard hook is the only authority;
  - the guard is built on allowlists, closing nested `$()`, curly quotes, `git -c`, 8.3 names, `::$DATA`, a worktree's own hooks and `jar.js class -J`;
  - it shipped with 23 tests and 22 mutants.

B-052's own changes, each reviewed:

- **Test tools:** the test runner didn't wait for async tests, so a failing async test could print "ok". The mutant runner had no unmutated baseline, so a broken copy could make every mutant look killed. The snapshot tool counted run output as changes.
- **Visibility:**
  - **Where runs show:** neither app's sidebar shows headless runs, so `agy.js runs` lists them in a terminal.
  - **The dropped pane:** an Antigravity app pane was built and dropped as not useful. It started only when packaged as a plugin. Its path stays in the guard's PROTECTED list as a safeguard, the guard's only change in B-052.
  - **Session meter:** model-router 0.13.0 shows the runs in its Routes view, titled by `--title` or by default the brief's first heading.
- **Small bugs:**
  - `ask-claude.js --model opus` ran on Sonnet, because the argument reader dropped the flag's value.
  - The dry-run test left brief copies among the real run records.
  - `ask-claude` kept its question only in a side file.
  - A worktree under the deep scratchpad path needed `core.longpaths`.
- **A new command check (`agy-slash-msys`):** in Git Bash an `agy -p "/usage"` reached agy as a Windows path and started a paid agent turn.

The agy tests went from 24 to 30 and the mutants from 24 to 31. The new ones cover runs, titles, value flags, the dry run, the pane path and the `ask-claude` question.

## Cost and Antigravity's meter

- **B-052's agy runs in the real repo:** the researcher and the builder. Both on Claude Sonnet 5.5 medium, overflow on, 58,393 input and 3,008 output tokens, 43 s.
- **Earlier runs in the same log:** the other 8 lines predate the claim. The 5 forced scouts (B-051's checks) and 3 `ask-claude` calls (two before the bundled CLI was signed in, one sign-in test).
- **The clone's runs:** in its own log, kept in the session's scratchpad until a cleanup. 2 Antigravity Claude runs: the phase 3 scout (Sonnet low) and the phase 4 builder (Sonnet medium), 59,887 input and 4,235 output tokens. Plus 5 `ask-claude` calls from phase 2's script fault.
- **Not in any log:** phase 1's direct `agy -p` Gemini run.
- **Input per run:** each agy run's total input was 25,000 to 34,000 tokens, its work included. A bare call costs about 19,910 ([model routing](../../knowledge/playbooks/model-routing.md), measured 2026-11-23).

`agy -p "/usage"` prints Antigravity's meter without starting an agent turn (agy's changelog, 1.1.11; checked 2026-11-24 from PowerShell). With `--output-format json` it gives exact fractions, and says quota "is consumed proportionally to the cost of the tokens". At 2026-11-24T17:20Z:

| Models | Window | Text | Exact remaining | Resets |
|---|---|---|---|---|
| Gemini | weekly | 100% | 0.9983 | 2026-11-30T22:02Z |
| Gemini | 5-hour | 100% | 0.9984 | 2026-11-24T22:10Z |
| Claude and GPT | weekly | 92% | 0.9155 | 2026-11-30T23:55Z |
| Claude and GPT | 5-hour | 100% | 1 | no window open |

The Claude-and-GPT weekly window opened at 2026-11-23T23:55:08Z, as B-052's researcher run started. Four Antigravity Claude runs fall inside it: the real researcher and builder, and the clone's scout and builder. Together that's 118,280 input and 7,243 output tokens, 125,523 in all, for 8.45% of the week.

That is one reading, and the rate depends on the model, since quota follows token cost. For runs like these (about 31,000 tokens, mostly Sonnet medium), a week's Claude allowance on the author's AI Pro plan holds roughly 45 to 50 runs. Opus runs would use it faster.

The Gemini use is under 0.2%, though the text form rounds it to 99% or 100%:
- the weekly window opened at 2026-11-23T22:02Z, before the claim, with an earlier Gemini call from B-051's work;
- the 5-hour window holds only an accidental agent turn on 2026-11-24 (the command check above).

## Left open

- **Phase 7, skipped by the author:**
  - how the Antigravity app calls the guard hook: the app gets the hook's interactive branch, covered only by unit tests;
  - whether it fails safe without `node`;
  - rule loading in the app and the interactive CLI.

  Nothing depends on these while the author doesn't use Antigravity directly. If that changes, phase 7's script in the test plan is a 15-minute check.
- **B-053:** list open task worktrees in the `[session]` note (okf-knowledge, claude-mods).
- **A second layer for write runs** (an idea seed in `knowledge/ideas.md`): `agy --sandbox` ("terminal restrictions"). agy's changelog says the sandbox blocks reading `AppData\Roaming` on Windows by default, which is where this repo lives, so the repo's path would have to be allowed in its sandbox rules.
- **The meter's rate:** a reading before and after one known run would firm up the rough "45 to 50 runs a week", and show what an Opus run costs.
