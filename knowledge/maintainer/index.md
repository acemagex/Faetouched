---
title: Maintainer Operations
summary: Maintainer-only guides for verification tools, Claude Code mods, session analytics, agents and models, Antigravity delegation, briefs, job board, and mod scouting.
kind: router
status: active
updated: 2026-12-29
---

# Maintainer Operations

Internal workflows and tooling maintained for running multi-agent sessions on the Faetouched repository. Excluded from the public GitHub Pages documentation portal (`tools/build-pages.js`), though kept portable and free of personal paths or credentials.

| Document | Scope |
|---|---|
| [Knowledge & Session Tools](knowledge-tools.md) | Canonical `verify.js` + `check-knowledge-v2.js`, `where-said.js` & `open-items.js`, ID guard, command checks, Claude Code mods (`okf-knowledge`, `game-watch`, spare blocker), and local legacy `check-knowledge.ps1` |
| [Session Analytics & Timeline](session-analytics.md) | Transcript digests (`session-digest.js`), multi-step knowledge audits, and the `/timeline` local session chart (`histogram.js`) |
| [Agents, Models & Usage Meter](model-routing.md) | The agents in `.claude/agents/`, when to use each, session model and effort, optional reviews, and the usage meter |
| [Antigravity Delegation & Guard](antigravity-delegation.md) | Shared `AGENTS.md` + `.agents/rules/` twins, `tools/agy.js` overflow/reddit/creative runs, `agy-guard.js` fail-closed hook rules, `ask-claude`, and live run watching |
| [Delegation, Budgets & Briefs](delegation-and-briefs.md) | Multi-session budgets, scheduled tasks, writing cold-start briefs, output-file locking (`out-file.js`), and web-source constraints |
| [The Job Board](job-board.md) | Asynchronous cross-app job queue (`tools/board.js`, `.board/`, visualizer `/board`) bridging Claude Code, Antigravity, and the author |
| [Mod Scout](mod-scout.md) | Automated Modrinth 1.21.1 NeoForge discovery (`tools/mod-scout.js`), v3.1 scoring weights, verdict rules, digest publishing, and scheduled runs |
| [Moving Prism's Data](moving-prism.md) | Moving Prism's data folder, instances and git worktrees included, to another drive with `tools/move-prism.js`: steps, stops, way back |

For universal contributor and PR workflows (branching, `gh-new`/`gh-pr`, CI gates, testing), see [Contributor & Workflow Guides](../guides/index.md).
