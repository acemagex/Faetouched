---
title: "0019 Equal Agent Parity and Universal PR Workflow"
summary: Retire all standing Gemini/Claude duty separation; give all AI agents and contributors functional parity under one branch-and-PR GitHub CI workflow.
kind: decision
status: active
supersedes: knowledge/archive/decisions/0015-creative-work-on-gemini.md
updated: 2026-12-22
covers:
  - AGENTS.md
  - CLAUDE.md
  - tools/task.js
  - .githooks/prepare-commit-msg
relates_to:
  - knowledge/decisions/0018-knowledge-v2-fractal-architecture.md
---

# 0019 Equal Agent Parity and Universal PR Workflow

## Context

Earlier workflow rules gave Claude Code special direct-commit authority guarded by local hooks ([archived ADR 0008](../archive/decisions/0008-commit-gate-and-session-meter.md)) and routed ground-truth-free creative writing, proposal critiques, and art drafts exclusively to Gemini Neon XHigh ([archived ADR 0015](../archive/decisions/0015-creative-work-on-gemini.md)). With the repository now public and both Claude Code and Antigravity operating directly on the project, asymmetric permissions and rigid model specialization add friction without improving quality.

## Decision

Settled by the author (2026-12-19), retiring [ADR 0015](../archive/decisions/0015-creative-work-on-gemini.md) and [ADR 0008](../archive/decisions/0008-commit-gate-and-session-meter.md)'s commit gate, and superseding older workflow rules wherever they conflict:

- **Full functional parity between Claude and Gemini:** All standing separation of duties is deprecated. Either agent may perform engineering, design, creative writing, reviews, or research. When the author prefers a specific agent or model for a task, the author specifies it explicitly.
- **Equal branch-and-PR merge workflow:** Every agent (Claude Code, Antigravity, or external contributor) works on a feature or task branch (`node tools/task.js gh-new <issue#>` or `feat/`/`fix/`/`docs/`/`chore/`/`refactor/`), never commits directly to `main`, and merges only via Pull Requests passing GitHub Actions CI (`Verify` + `Gradle`).
- **New rules supersede older conflicting docs:** Whenever a settled newer workflow or architecture decision conflicts with an older ADR or playbook, the newer rule governs.

## Consequences

- `tools/agy.js` remains available as an optional cross-tool utility when explicitly requested, never a mandatory creative-routing gate.
- GitHub CI + branch protection enforce merge integrity uniformly across all tools; the local `reviewer` agent is an optional pre-PR quality check. No local merge gate or review queue exists.
- Commits on `main` are refused locally for both agents: `.githooks/prepare-commit-msg` for Claude Code, `tools/agy-guard.js` for Antigravity.
- ADR 0008's session usage meter stays in use ([Agents, Models & Usage Meter](../maintainer/model-routing.md)).
- Project art and audio finals remain author-owned regardless of which agent drafts scripts, placeholders, or proposals.

## Revisit If

- A specific future benchmark warrants reintroducing an opt-in specialization rule for a narrow workflow.
