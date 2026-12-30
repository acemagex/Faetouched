---
title: Antigravity Delegation & Guard
summary: Shared AGENTS.md and .agents/rules/ twins, tools/agy.js headless delegation (overflow, reddit, creative), agy-guard.js fail-closed rules, and ask-claude.
kind: guide
status: active
updated: 2026-12-30
covers:
  - AGENTS.md
  - .agents/rules/antigravity.md
  - .agents/hooks.json
  - .agents/guard-failed.json
  - tools/agents-rules.js
  - tools/agy.js
  - tools/agy-guard.js
  - tools/agy-guard-run.js
  - tools/agy-live.js
  - tools/agy-watch.js
  - tools/ask-claude.js
relates_to:
  - knowledge/decisions/0019-equal-agent-parity.md
  - knowledge/maintainer/model-routing.md
  - knowledge/maintainer/job-board.md
---

# Antigravity Delegation & Guard

Antigravity (desktop app + `agy` CLI) operates as a first-class peer alongside Claude Code under [ADR 0019](../decisions/0019-equal-agent-parity.md). Both read the universal contract in `AGENTS.md` and submit changes via feature branches and Pull Requests.

## Shared Rulebook & Rule Twins (`tools/agents-rules.js`)

- **`AGENTS.md`** is the single cross-agent contract (`CLAUDE.md` imports `@AGENTS.md` and adds only Claude-specific mechanics; Antigravity reads `AGENTS.md` directly).
- **`node tools/agents-rules.js`** generates Antigravity twins under `.agents/rules/`:
  - Always-loaded lessons and full `command-checks.md` (mirroring `.claude/knowledge.json`, since Claude command hooks do not run inside Antigravity).
  - Path-scoped topic twins using `trigger: model_decision` (Windows `agy` ignored `trigger: glob`, whereas `model_decision` descriptions trigger reliably).
  - Warns if any expanded rule file exceeds `22,000` bytes (Antigravity truncates past `24,000` bytes). Verified automatically by `node tools/verify.js`.
- **`.agents/rules/antigravity.md`** is hand-maintained alongside the generated twins.

## Headless Delegation (`tools/agy.js`)

`tools/agy.js` invokes `agy -p` headlessly under `.claude/agy-routes.json`, recording briefs, replies, and token usage to git-ignored `.claude/handoffs/` and `.claude/agy-log.jsonl` (displayed in `node tools/agy.js runs` and the session meter):

| Command | Purpose & Gate |
|---|---|
| `node tools/agy.js status` | Displays current Anthropic 5-hour / 7-day usage readings (the newest in `model-router`'s meter records) and configured routes. |
| `node tools/agy.js run <role> <brief.md> [--worktree <dir>] [--force]` | Overflow delegation for `builder`, `researcher`, `scout`, `analyst`, or `suite-builder*` routes when either Anthropic meter is `>= 95%` (exits `4` below 95% unless `--force` is explicitly requested by the user). Each run gets its role's instructions from `.claude/agents/<role>.md`. Write runs require a task worktree whose guard files match `main` byte-for-byte. |
| `node tools/agy.js reddit "<question>" [--model <slug>]` | Unmetered read-only Gemini 4 Neon (`medium`) web-grounded Reddit synthesis (4 sections: Answer, Signal, Gaps, Summary). In Git Bash write `r/feedthebeast` without a leading slash so MSYS does not rewrite paths; treat returned identifiers as leads to verify in source/jars. |
| `node tools/agy.js creative <writer\|critic> <brief.md>` | Optional read-only Gemini 4 Neon (`xhigh`) drafting or critique when requested (`artist` is not wired in headless mode; use interactive Antigravity or the [Job Board](job-board.md) for MCP-driven Blockbench/Cascadeur work). |
| `node tools/agy.js runs [<#>]` | Lists delegated `agy` and `ask-claude` runs or prints a specific run's brief, reply, guard refusals, and resume command. |

- **Nothing private in a brief:** a delegated run can search the web, so what it knows can end up in a search.
- **Quota exit (`5`):** On `RESOURCE_EXHAUSTED` (HTTP 429), `agy.js` prints `QUOTA:` with the reset time and exits `5` — stop and ask the user before falling back to another model. Check Antigravity's own quota without spending a turn via `agy -p "/usage"` (prefix `MSYS_NO_PATHCONV=1` in Git Bash).
- **Live watching:** Follow active headless runs in a terminal with `node tools/agy-watch.js` (`--all`, `--once`, `--list`, `--feed`); `agy.js` also updates `.claude/agy-live.js` every ~2 s, a live feed for the session meter that its meter-only mode doesn't draw (mark `.claude/agy-live.js` off-limits in blind-review briefs).
- **Ask Claude (`.agents/skills/ask-claude/`):** `node tools/ask-claude.js <question.md> [--model sonnet|opus]` queries the signed-in local Claude CLI read-only from inside Antigravity chats (refuses inside delegated runs or above the 95% overflow threshold).

## Fail-Closed Guard Hook (`tools/agy-guard.js`)

`.agents/hooks.json` invokes `tools/agy-guard-run.js` → `tools/agy-guard.js` before every tool call in Antigravity (`node tools/test-agy.js`, `node tools/test-agy-mutants.js`).

- **Fail-closed wrapper:** Because Antigravity workspace hooks fail open on crash/timeout, `agy-guard-run.js` catches any crash, malformed JSON, or 10 s timeout and emits a `deny`; if `node` itself fails to launch, `.agents/hooks.json` falls back to printing `.agents/guard-failed.json`.
- **Every session (interactive AND delegated) — secrets protection:** File tools are blocked from opening secret files by resolved realpath (`minecraft/kubejs/config/web_server.json`, `minecraft/config/resourceful-config-web.json`, `.claude/settings.local.json`, any `.env*`) and refuse Windows path obfuscations (`::$DATA` streams, trailing dots/spaces, device paths, `\??\`, stray `?`, control chars).
- **Interactive Antigravity sessions (`interactiveProblem`, equal parity with Claude Code):** Allows normal feature-branch development, pushing feature branches, and `gh` PR commands while blocking destructive history/hook hazards and direct writes to `main`:
  - Direct commits, cherry-picks, reverts, `am`, or pushes targeting `main`/`master` (including via `git -C` or unresolvable shell variables — always pass literal quoted paths to `git -C`).
  - Force-pushes (`-f`/`--force`), `update-ref`, `rebase`, `filter-branch`/`filter-repo`, `reset --hard`, `branch -D/-M/-f`, forced checkouts, `clean -f`, hook bypasses (`--no-verify`, `commit -n`, `core.hooksPath`), and tampering with `review-queue.js record|waive`.
  - **What it doesn't stop there:** deleting files, reading a secrets file with a shell command, changing the guard itself, and any call to Blockbench or Cascadeur. In a chat whose own permissions ask nothing, this thin guard is the only check.
- **Delegated headless runs (`FAETOUCHED_DELEGATE=1`):** Strict allowlist mode scoped to the single workspace root (`FAETOUCHED_AGY_ROOT`; never pass `--add-dir`):
  - **Read runs:** Only `git grep|ls-files|status|diff|log|show` (plain flags), `node tools/jar.js`, and `node tools/peek.js` (read-only access to main-folder git-ignored files, skipping secrets and `.git`).
  - **Write runs:** Adds explicit `git add <paths>`, `git commit -F .claude/handoffs/<name>.txt`, `agents-rules.js --check`, and edits strictly inside the worktree excluding `PROTECTED` paths (`.agents/`, `.githooks/`, `.claude/`, guard/verify scripts, `.git*`). No shell metacharacters, quotes, or wildcards.

## Sources

- Archived v1 snapshot (including B-051/B-052/B-117/B-217 guard verification history): [model-routing-v1.md](../archive/maintainer/model-routing-v1.md).
