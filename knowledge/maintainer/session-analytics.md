---
title: Session Analytics & Timeline
summary: Extracting Claude Code session transcripts with session-digest.js, running batch knowledge audits, and serving the /timeline activity chart via histogram.js.
kind: guide
status: active
updated: 2026-12-30
covers:
  - tools/session-digest.js
  - tools/test-session-digest.js
  - tools/histogram.js
  - tools/histogram-page.html
  - tools/test-histogram.js
  - .claude/commands/timeline.md
relates_to:
  - knowledge/maintainer/knowledge-tools.md
---

# Session Analytics & Timeline

Local-only analytics tools that summarize git-ignored Claude Code transcripts (`~/.claude/projects/`) for knowledge audits and project history visualization. All generated outputs stay git-ignored under `reference/sessions/` because they include user prompts and pasted text.

## Session Digests (`tools/session-digest.js`)

```bash
node tools/session-digest.js [--new] [--with-reserve]
node tools/session-digest.js mark
node tools/session-digest.js status
node tools/test-session-digest.js
```

Compresses raw session JSONL transcripts (Faetouched, its worktrees, and `<claude-mods>`) with zero AI tokens:

- **`reference/sessions/digests/<project>/<date>-<id8>.md`:** Dates, branches, commits, knowledge writes, user messages (pastes truncated to 400 chars), subagent/scheduled briefs, closing messages, wrap-up recaps, first line of failed tool calls, and compaction summaries.
- **`index.csv` & `index.json`:** Risk-ranked table counting user messages, correction heuristics, interrupts, commits, knowledge edits, relocated (hookless) sessions, compactions, errors, and cut-off sessions.
- **`state.json` watermark:** `--new` processes only sessions ended after the last `mark`. Recycle `reference/sessions/` with `tools/recycle.ps1` before a full rerun so renamed digests do not linger.

### Transcript Parsing Invariants

- **Forked sessions:** Transcripts copy their parent's records verbatim. Reading oldest-first and deduplicating seen record IDs ensures each fork's digest contains only its own turns.
- **Quiet commits:** Commit hashes printed without `[branch hash]` count only if present in repo git history within 15 minutes of the output and newest among candidates.
- **Non-user entries:** Subagent reports (`origin.kind: peer`) and hook feedback (`isMeta`) are excluded from user message counts.

### Multi-Stage Knowledge Audit Pipeline

When auditing accumulated digests against live knowledge docs, run in four offline/batch stages (all artifacts under git-ignored `reference/sessions/`). The scripts and brief templates of the November 2026 audit still lie there in the main folder, where no search finds them: `check-claims.js`, `merge-prep.js`, `merge-assemble.js`, `check-evidence.js`, `check-step5.js`, `check-report.js`, `open-collect.js`, `open-report.js` and four `*brief-template.md`.

1. **Claim extraction:** Pack digests (`<= 240 KB` or `<= 12` digests/batch) and extract typed JSONL claims using `node tools/out-file.js` (to avoid `ENAMETOOLONG` and parallel write races).
2. **Bucket merge:** Number claims, group by domain, classify each as `current`, `duplicate`, `superseded`, or `transient`, and assemble `merge/current.jsonl`.
3. **Knowledge comparison:** Attach top matching knowledge lines and commits in batches of ~70; verify claims at Opus `xhigh` (lower effort missed stale docs in testing) into `consistent`, `kb-outdated`, `claim-stale`, `missing`, `not-needed`, or `unsure`.
4. **Open-item check:** Pair pending `open-items.js` entries with strictly newer claims to surface answered or obsolete open questions (filter out accidental keyword hits inside settled lessons).

## Session Timeline Chart (`/timeline`, `tools/histogram.js`)

Serves a local interactive browser chart on port `5179` (`.claude/launch.json` `histogram` entry; `node tools/histogram.js serve`, tested via `node tools/test-histogram.js`) with three views persisted in the URL hash:

- **`#timeline` (default):** Continuous zoomable/pannable time axis splitting each session into active stretches (`activeSpans` breaks gaps `> 30 min`) under a daily summary band.
- **`#journal`:** Reverse-chronological day list with day summaries and clickable session details.
- **`#blocks`:** Stacked daily session blocks.

### Automatic Haiku Summaries

- **`node tools/histogram.js auto [--if-due] [--force]`:** Batches unsummarized sessions (`pending`, 30/batch, 8–160 chars each) and completed past days (10/batch, 20–320 chars each, fingerprinted against session summaries) through headless Haiku (`--no-session-persistence --strict-mcp-config --tools ""`, `FAETOUCHED_HISTOGRAM_AUTO=1` loop guard), writing `reference/sessions/histogram/{summaries,days,auto}.json`.
- A `SessionStart` hook triggers `auto --background` detached when `>= 1 h` since the last run finished or began (a run that fails is not repeated at every session start), no `whole` turn holds the PC and no game of the author's is open, `auto.lock` is free (`> 30 min` counts stale), and neither usage meter has hit the 95% overflow threshold (`--force` bypasses meters only when requested). The run has no console, so every program it starts is hidden (`windowsHide`): else Windows opens a terminal window for it, over whatever is on the screen ([lesson](../lessons/jobs-and-processes.md)).
- `/timeline nosum` opens the chart without running summarization.
- **Testing UI edits in a worktree:** Serve the branch copy on an alternate port (`--port 5180`), restart the `histogram` server after merge (20 s page cache), and use `location.reload()` when only the `#hash` changed.

## Sources

- Archived v1 snapshot: [knowledge-tools-v1.md](../archive/maintainer/knowledge-tools-v1.md).
