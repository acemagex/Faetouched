---
type: Decision
title: 0009 Session integrity
description: Every session starts by checking the handoff against git, installed mods and tool health; checks report ok, failed or unknown; now.md stays short and current without a handoff ritual; lessons load every session; a claimable backlog lets parallel sessions avoid collisions.
tags: [claude-code, workflow, okf]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-06T17:25:39Z }
sources:
  - id: post
    resource: https://www.reddit.com/r/ClaudeCode/comments/1x2os3k/
    title: I've used Claude Code every day for a year (r/ClaudeCode), pasted by the author on 2026-10-14
  - id: analysis
    resource: Claude Code session 4643418e (local transcript, not in the repository)
    title: Analyst review of this plan against every tool's code and the engine API (2026-10-14; summarized in the body)
---

# Context

A post on a year-long Claude Code workflow (session-start checks, handoff, archived notes, a lessons file, a claimable backlog) prompted a comparison.[^post] We have the handoff and the decision record. Three gaps showed on the day:

- On 2026-10-14, `now.md` was wrong on arrival. It said model-router 0.4.4 and companion 0.2.0 weren't installed (they were), its version list was a release behind, and one unpushed commit was unmentioned.
- The meter's recording stalled silently in a session after hot reloads. game-watch reports nothing when it can't read a log, which looks the same as "no errors".
- `now.md`'s "In progress" had grown into a changelog, and "Watch out" (the lessons) lives in a file each handoff rewrites.

The thread's rule: a check that can't run or can't be read is unknown, not passed. The author also wants **no command at the start or end of a session**.

An analyst then checked a first draft of this plan against every tool's code and the engine API.[^analysis] Its corrections are folded in below.

# Decisions settled by the author

- **Parallel sessions share status files.**
- **The `now.md` limits are warnings,** not problems.
- **`/clear`: whatever is simplest.**
- **No handoff ritual.** Nothing to type at the start or at the end.

# Proposal

## A. Health in status files

- **The three existing status writers gain the same fields** (okf-knowledge, model-router, game-watch):
  - `version`, read from the plugin's own `.claude-plugin/plugin.json` through `$.plugin.root`;
  - `session`;
  - `health`: a list of `{ check, state: ok | failed | unknown, detail, at }`.

  Each keeps its existing `active` and `errors`. A failed version read writes `version: null` plus an unknown health record.
- **Files are rewritten when a check changes state,** through one serialized writer per plugin.
- **Companion writes a status file (version only),** and only where `.claude/` already exists, since it has no config to switch it on.
- **game-watch writes through its path helper,** not raw `$.fs.write`: that follows the shell's current directory.
- **Owners announce their own failures.** A check that turns failed or unknown is announced once, by the plugin that owns it: a toast, plus a note on the next message. The session check (B) runs only at the start, so a mid-session failure like the meter stall must be reported by its owner. This is ARCHITECTURE principle 11: every check reports ok, failed or unknown, and silence counts as unknown.

## B. Session check (automatic, no command)

- **It replaces today's first-message note** with one `[session]` note.
- **The last-seen session id is kept in `$.state`.** That's per session, and it survives hot reloads, unlike a module variable (lost on reload) or `$.store` (shared across processes). okf-knowledge gets a `types/index.d.ts` contract for it.

  The note appears:
  - at a session's first message;
  - after `/clear` (the id changes);
  - after 6 hours without a message, for a window left open.

  It doesn't repeat after a plugin reload.
- **Facts per repository** in `session.repos` (`.claude/knowledge.json`; Faetouched lists `.` and `D:/Modding/claude-mods`), using an absolute working directory, the repos in parallel, and a 5 s timeout. Each git command is a single offline call:
  - `git status --porcelain=v2 --branch` gives branch, ahead/behind, and dirty files;
  - `git log -1` gives the last commit;
  - `git log -1 -- knowledge/now.md` gives commits since the handoff;
  - `git config core.hooksPath` shows whether the hooks are on. If it's unset, the secret scan and the gate are silently off.
- **The tools' state comes from their status files**, classified like this:

  | Classification | When |
  |---|---|
  | **running** | Written at or after okf's own start |
  | **this window** | The session id is current, or one okf saw earlier in this process |
  | **another session** | Unknown id, written recently |
  | **didn't start** | Older than this process |
  | **unknown** | Unparseable |

  Each tool takes one line, unless something failed.
- **Also in the note:**
  - the session id (8 characters) and the time, for backlog claims;
  - `now.md`'s age and its D counts;
  - the instruction: "compare with `now.md`, correct every mismatch first, treat unknown as unknown".
- **`/knowledge` gains Session, Warnings and Backlog blocks.** There's no new command: each new command name risks a clash with a built-in, as `/verify` did.

## C. Unknown is not a pass

- **ID guard (a real bug, not yet hit):**
  - The problem: the 16 MB `tags.txt` is over the 4 MB read cap, so the guard silently never loads it, and a quoted tag such as `'#c:ingots'` would be denied.
  - The fix: `tools/import-dumps.ps1` also writes a small tag-names file, and no file in the guard's folder may exceed 4 MB.
  - okf's health reports any skipped file as unknown.
- **model-router 0.4.5:** make a stalled or failed write visible, not just time it out. A late write could land after newer records and erase them.
  - read the debug log first, for the real cause;
  - every write failure updates health, not only the first;
  - at each prompt, flag any write pending more than 30 s;
  - drain the queue from a long-lived timer.

  Two sessions writing the same log at once can lose records. That's recorded as a limit.
- **game-watch 0.3.0:** each log is ok, unknown ("not found", "over 4 MB, not read") or failed (read error). It says so once in a `[game]` note. `latest.log` will pass 4 MB in long play sessions.
- **Tools that print nothing, or "OK", on failure, each to be fixed:**
  - `secret-scan.ps1`: says "OK" outside a repository, and skips a file whose `git show` fails;
  - `commit-gate.ps1`: a failed `git log` lets any review count;
  - `check-mod-coverage.ps1`: "OK (0 mods)";
  - `modlist.ps1`: "Wrote 0 mods";
  - `mods-index.ps1`: "Wrote 0 entries";
  - `mod-meta.ps1`: misses a short Modrinth answer;
  - `import-dumps.ps1`: imports stale JSON without checking its date.

  The kit tools get controls. The Faetouched-only ones are tested by hand with a planted failure, recorded in `log.md`.

## D. Short now.md

- **A warning channel in both checkers.** The PS checker prints `warning: <file>: <message>` and exits 0 when there are only warnings, and CI and the router treat any non-zero exit as failure. The fixtures gain a `warn` list, and the TS side gets a new function.
- **Rules keyed on `type`, not file names:**
  - Status: "In progress" at most 8 items, the file at most 60 lines;
  - Lessons: at most 60 lessons of 400 characters each (80 lines until 2026-11-06: a line count rewarded folding new lessons into old ones).

  Items and sections are counted identically in both checkers. Today's `now.md` (63 lines, 9 items) is a real-world control.
- **`now.md` drops the "Watch out" section and the version lists.** Versions now come from B, and the version list is what drifted.
- **Upkeep edits `now.md` section by section, never rewrites it whole,** so a parallel session's edits survive.
- **The handoff concept is exempt from the "changed knowledge without a `log.md` entry" rule.** Finished work is logged instead. Otherwise continuous upkeep would raise that notice every time.
- **The archive is git history.**

## E. Lessons file

- **`knowledge/lessons.md`**, with a new `Lessons` type. Each lesson is one line: the rule, why, and the date.
- **It's loaded by a bare `@knowledge/lessons.md` line in CLAUDE.md.** That puts it in the first message's context, and subagents get it too. Frontmatter is stripped on load. The file is re-read only at session start, compaction or `/clear`.
- **Ownership:**
  - lessons.md: pack, shell and git lessons;
  - claude-mods' CLAUDE.md "Gotchas": plugin and engine lessons;
  - a few shared shell lines may appear in both.
- **Migration:**
  - `now.md`'s "Watch out" moves in. Project facts go to their concepts instead; Every Compat's noise goes to its mod concept.
  - The two auto-memory notes move in, and the files are recycled with the author's OK. The reviewer one describes a router limit, which also goes to ARCHITECTURE.
  - A CLAUDE.md rule: project lessons go in lessons.md, not auto-memory.
- **It's excluded from the relevant-concept pointers,** since it's always loaded.
- **Split 2026-11-06 (B-032):** the file reached its cap with lessons arriving faster than any could leave, so sessions began leaving lessons out or squeezing them into other lines. Lessons tied to one area of files, and not needed while searching or running a command, moved to `.claude/rules/`, which load on demand, and `lessons-archive.md` gives retired lessons somewhere to go.

## F. Claimable backlog

- **`knowledge/backlog.md`**, with a new `Backlog` type. One item per line, ASCII only, with markdown links so the link check validates them:
  - open: `- [ ] B-007 Crushing works prototype - [factories](/systems/factories.md)`
  - claimed: `- [~] B-007 ... - owner: 4643418e since 2026-10-14T23:00Z`
  - done: `- [x] B-007 ... - done 2026-10-15`
- **Parsing:** both checkers parse it, with shared fixtures. `/knowledge` lists it, and B shows items claimed by other sessions and claims older than 12 hours.
- **`now.md`'s "Next"** names backlog IDs.
- **A new lesson:** in a shared folder, commit with explicit paths, never `git add -A` or `commit -a`, since that sweeps up the other session's files.

## G. No handoff ritual

- **The end needs no event.** `session.end` doesn't fire on a crash, a usage limit, or (probably) closing the window, and when it does fire, all plugins together get 1.5 s. So nothing is written at the end. Everything is derived at the next start (B): unpushed and uncommitted work, and commits since `now.md`.
- **A same-turn nudge.** At each turn's start, okf-knowledge notes the time. When the turn is about to stop, it checks each repository's last commit time, plus `now.md`'s file time. If the turn committed but `now.md` wasn't touched:
  - it blocks the stop with a reason (`classic.Stop`), so Claude updates `now.md` in the same turn, even if the author has walked away;
  - a guard (`stop_hook_active`) keeps it from looping;
  - a turn that ended in an error or a usage limit leaves a note for the next message instead;
  - a toast tells the author either way.

  Checking per turn, not per session, matters: resumed sessions can span days.
- **`/handoff` stays, optional,** with the same rules.

# Build order

Each step is tested, with at least one shown-failing test per behaviour, then reviewed and committed. The gate counts every staged file in claude-mods.

| Step | Contents | Versions | Gate |
|---|---|---|---|
| 1 | A and C: health, the tag fix, the router, game-watch, companion, the tool audit; principle 11 in ARCHITECTURE | okf 0.3.0, router 0.4.5, game-watch 0.3.0, companion 0.2.1 | One commit per plugin, under 8 files; reviewed anyway |
| 1F | Faetouched: `import-dumps` and the tag-names file | - | Dumps are gate-ignored |
| 2 | D and E: checker warnings, the lint rules, templates | okf 0.3.1, project-kit 0.3.0 | About 20 files: gated |
| 3 | B and G: the session check, the same-turn nudge | okf 0.4.0, project-kit 0.3.1 | About 10 files: gated |
| 4 | Faetouched adoption, after a new session: CLAUDE.md, knowledge.json, now.md, lessons.md, playbooks, this decision | - | Gated, or split |
| 5 | F: the backlog | okf 0.5.0, project-kit 0.3.2 | Gated |

**Progress:** steps 1-3 were built, reviewed and installed on 2026-10-15, and step 4 was written the same day: the decision is in effect. Step 5 was built, reviewed, pushed and installed later that day, and Faetouched has [its backlog](/backlog.md). Only the live checks below remain (B-001).

# Live checks the test kit can't do

1. A commit without a `now.md` update: does the Stop block continue the same turn in the desktop app?
2. The note after `/clear`, and none after a mid-session `update-mods`.
3. Status versions match the installed versions; status classification after `/clear` and with a parallel session.
4. Git from the plugin against both repositories, including `core.hooksPath` unset in a scratch clone.
5. `/memory` lists lessons.md, and a subagent can quote it.
6. The ID guard on `'#c:ingots'`: denied before the tag fix, allowed after.
7. `latest.log` over 4 MB gives one `[game]` line.
8. A reload mid-turn, and two sessions writing at once, both show in the router's health.

# Risks

- `classic.Stop` and `$.state` behaviour in the desktop app are unverified, and B and G depend on them.
- Parallel sessions can still lose router records, and can clash on edits to `now.md`.
- B could become noise if it lists harmless unknowns every time, so it gives one line per tool unless something failed.
- The meter stall's root cause is still unknown; these changes make it visible but may not cure it.
- Lessons cost tokens in every subagent.

[^post]: The post and its top comment thread, as pasted by the author; the URL itself was blocked for every tool.
[^analysis]: The model-router analyst's report in session 4643418e, with file and line references for each claim.
