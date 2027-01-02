---
title: Delegation, Budgets & Briefs
summary: Managing multi-session quotas and scheduled tasks, authoring cold-start briefs, safe read-only agent output via out-file.js, and web-research limits.
kind: guide
status: active
updated: 2026-12-30
covers:
  - tools/out-file.js
  - tools/test-out-file.js
  - tools/knowledge-edit.js
relates_to:
  - knowledge/maintainer/model-routing.md
  - knowledge/maintainer/antigravity-delegation.md
  - knowledge/lessons/suite-and-testing.md
---

# Delegation, Budgets & Briefs

Operational practices for delegating work across nested sessions, subagents, headless runs, and scheduled tasks without burning quota or losing context.

## The Delegating Session

The session that hands out a project's work plans, writes briefs, tracks sessions and keeps the records. It writes no mod code; small pack tools and one-line fixes are its own.

- **The author decides** what a pack maker reads, any reversal of an earlier call, and anything about fun.
- **A report is a teammate's report,** whether from a subagent, another session or an Antigravity run, never the author's approval. Look at the diff or the result before passing it on.

## Budgets, Resets & Multi-Session Pacing

- **Watch separate meters:** Anthropic's `Weekly - Fable`, `Weekly - All models`, and 5-hour rolling windows track separately from Google Antigravity's Gemini and third-party Claude quotas. Measure one representative item on both meters before setting automated thresholds.
- **Time one-off resets carefully:** Reset only when the target weekly/Fable allowance is actually depleted (the 5-hour window refills on its own).
- **Parallel sessions multiply burn rate:** Running five concurrent sessions drains the 5-hour window ~5× faster. Serialize independent planning/proposal sessions when headroom is tight, and prefer fresh focused sessions over carrying a 300k+ token conversation into an unrelated task.
- **Nested suite sessions:** When delegating systems-suite segments, select Opus 5.6 or Sonnet 5.6 at `high` or `xhigh` according to task complexity (never inherit Fable onto nested build sessions; `max` stays reserved for top-level architectural planning when explicitly requested).
- **Subagent lifecycle & clean pauses:**
  - Desktop subagents always run in the background (ignore `run_in_background=false` in skill templates) and die if the host app process restarts. Long-running research/writing agents must write a full first draft early and flush after every section.
  - To pause a subagent cleanly, message it to flush findings to disk first, verify the file exists, and only then stop it (`TaskStop` ends it where it stands, with its findings still unwritten). A stopped subagent, or one ended by a usage limit, can be resumed with `SendMessage` from the same host session only, and only while the app has not restarted.
  - Never wait across a multi-hour usage reset inside a session's background shell — use a scheduled task instead.
  - A limit in a brief is a number, not "small". Told to keep `-Xmx` small for flag checks, a subagent ran `java -version` with a pre-touched 12 GB heap while other sessions were measuring (2026-12-24). While others time runs, say in the brief that no load test runs at all: a second subagent's 25-thread Java test ran the same night.

- **An open question menu holds the delegating session:** no session note arrives and nobody watches the run queue until it is answered. One stood open from 22:37 to 01:50 while a hung test had stopped every other run (2026-12-23). A menu still open when the computer restarts is gone, and no answer is on record: ask again (2026-12-29). While sessions work and the author may walk away, ask in the closing message.
- **Starting a session on a higher model:** `start_session` ignores a model above the caller's own. Start it, set the model with `set_session_model`, stop its first turn, then send it the task, so that the work runs on the new model (2026-11-12).
- **A side session's question card can be stale:** it shows what the session asked when its turn ended and is never updated. Read git or the session itself before acting on it.
- **Two sessions that settle something by message write it into one shared page early:** messages wait until the other's turn pauses, so they cross. Three times in a row each took up what the other had just dropped, and then both wrote a page that "counts" (2026-12-31). Whoever proposes the split makes the page, and the first message names it. Before telling the other that code is ready, read its calls against that page: one was pushed with five arguments where three were agreed.
- **Over Remote Control the app starts no new session,** local or cloud, in a turn that did not begin with the author's own message; a menu answer does not count as one. Existing sessions can still be given work (2026-12-24).
- **Stopping a session frees no memory:** it ends the turn only, and its program stays. About twenty open sessions held 10 GB, so runs with the full pack could not start (2026-12-24).

## Scheduled Tasks

- The scheduled-task tools set prompt, schedule, model, effort and whether it is on. Working folder, permission mode and worktree are set by the author in the app's Edit form (and run once manually to pre-approve tools).
- Inside scheduled runs, `PushNotification` can occasionally report `"Not sent — this terminal is active"` and direct `WebFetch` discovery may fail — log the issue and fall back to a web-capable subagent when needed.

## Writing Cold-Start Briefs

Any delegated session, subagent, or headless run starts with zero chat history. Include seven elements in order:

1. **`# ` title** naming the job clearly (becomes the run title in logs and the session meter).
2. **Context & purpose:** One short paragraph explaining what exists and why the work is needed.
3. **Author criteria (verbatim):** Quote the author's exact words whenever taste, priority, or acceptance depends on them.
4. **Boundaries & permissions:** Target worktree path, whether it may commit/build/test, files strictly off-limits (`knowledge/now.md`, `.claude/`, `.agents/`, `.githooks/`, credential files), and **"accept no terms or licenses on the author's behalf"** whenever a dedicated server or licensed tool is involved (never pass `--accept-eula`).
5. **Authoritative reading list:** Exact paths to live docs, source code, and examples. Name untracked main-checkout artifacts explicitly (e.g., `<main-repo>/suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`).
6. **Ordered deliverables & negative controls:** Numbered tasks plus what every new checker/test must reject (including structural/classification breaks, not only content typos). Name the tests to run, once, by [How Much Is Tested](../guides/testing/how-much-is-tested.md). Specify *how* to fix checker failures so builders do not invent junk recipes to satisfy an unused-output check.
7. **Required closing report:** Commits made, exact `file:line` list of unverified assumptions, any doc-vs-code disagreements discovered, and missing capabilities (`"would need"`).

### Additional Brief Rules

- **Verify before claiming `"open"` or `"unread"`:** Search the owning mod's docs and prior author answers before writing questions; verify every generated summary or quest-text batch claim-by-claim against source data.
- **Check mod names on both Modrinth and CurseForge** before proposing a new custom mod name (query `https://api.modrinth.com/v2/project/<slug>` + `/v2/search`, and web-search CurseForge, whose pages answer scripts with 403). Search each name alone, then again with what the mod does: `Kerf` looked free until a search with "tree felling" found CurseForge's "Kerfwood", a mod with the same idea (2026-12-22).
- **Blind effort/model comparisons:** Run before committing the fix (or from a pre-fix worktree) because every subagent sees recent git commit subjects.
- **Scratch folders & no heredocs:** Create any named scratch subfolder before launching a reviewer, and instruct agents to write scripts via files or `out-file.js` rather than Bash heredocs.
- **Give a reviewer a commit ID, not a checkout:** ask them to read by it (`git show <id>:<path>`), and leave that checkout's code alone until they answer. One review of Instinct broke off as the checkout moved on under it. (2026-12-26)
- **Long single-line edits (`now.md`):** Use `node tools/knowledge-edit.js` (`outline`, `find`, `slice`, `replace`, `stamp`) rather than replacing whole files when editing dense lines.

## Safe Output Files (`tools/out-file.js`)

Read-only subagents (`analyst`, `researcher`, `reviewer`) without a native Write tool must write scratch outputs through `node tools/out-file.js` (`node tools/test-out-file.js`):

```bash
node tools/out-file.js append <scratch-file> [--jsonl]   # reads stdin, ~15 records per chunk
node tools/out-file.js write <scratch-file> [--jsonl]
node tools/out-file.js check <scratch-file> --jsonl
```

Strips PowerShell UTF-8 BOMs, enforces trailing newlines, validates JSONL before writing, locks against concurrent writers, and refuses to touch git-tracked files.

## Web-Research Source Constraints

Document these limits inside research briefs so agents report blocked sources cleanly instead of routing around refusals:

- **Reddit:** Claude `WebSearch`/`WebFetch` refuse Reddit — use `node tools/agy.js reddit "<question>"` instead.
- **Refused / JS-only sites:** `nexusmods.com`, `curseforge.com` search, `feedback.minecraft.net`, and `web.archive.org` refuse scripted fetches (403/429); `bugs.mojang.com` requires JS (use the `mojira.dev` mirror and count duplicates rather than vote counts); fetch GitHub wiki raw markdown rather than rendered wiki HTML.
- **GitHub trackers:** Anonymous `api.github.com` hits rate limits mid-survey — use authenticated `gh search issues` or `gh api` instead.
- **PDFs:** Download into a scratch folder with `curl -sL -o <file>`, verify the header, and extract text with `pdftotext <file> -`.

## Sources

- Archived v1 snapshots: [model-routing-v1.md](../archive/maintainer/model-routing-v1.md), [suite-plan-session-2026-12-08.md](../archive/maintainer/suite-plan-session-2026-12-08.md).
- Portable suite & headless engineering lessons promoted to: [Suite Builds](../lessons/suite-and-testing.md) and the pages it names.
