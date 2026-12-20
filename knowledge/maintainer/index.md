---
title: Maintainer Operations
summary: Maintainer-only guides for verification tools, Claude Code mods, session analytics, model routing, Antigravity delegation, briefs, job board, and mod scouting.
kind: router
status: active
updated: 2026-12-20
---

# Maintainer Operations

Internal workflows and tooling maintained for running multi-agent sessions on the Faetouched repository. Excluded from the public GitHub Pages documentation portal (`tools/build-pages.js`), though kept portable and free of personal paths or credentials.

| Document | Scope |
|---|---|
| [Knowledge & Session Tools](knowledge-tools.md) | Canonical `verify.js` + `check-knowledge-v2.js`, `where-said.js` & `open-items.js`, ID guard, command checks, Claude Code mods (`okf-knowledge`, `game-watch`, spare blocker), and local legacy `check-knowledge.ps1` |
| [Session Analytics & Timeline](session-analytics.md) | Transcript digests (`session-digest.js`), multi-step knowledge audits, and the `/timeline` local session chart (`histogram.js`) |
| [Model Routing & Review Tiers](model-routing.md) | Claude Code `model-router` defaults, steering prefixes/phrases, review tiers, optional local commit gate, session meter, and `claude-mods` updates |
| [Antigravity Delegation & Guard](antigravity-delegation.md) | Shared `AGENTS.md` + `.agents/rules/` twins, `tools/agy.js` overflow/reddit/creative runs, `agy-guard.js` fail-closed hook rules, `ask-claude`, and live run watching |
| [Delegation, Budgets & Briefs](delegation-and-briefs.md) | Multi-session budgets, scheduled tasks, writing cold-start briefs, output-file locking (`out-file.js`), and web-source constraints |
| [The Job Board](job-board.md) | Asynchronous cross-app job queue (`tools/board.js`, `.board/`, visualizer `/board`) bridging Claude Code, Antigravity, and the author |
| [Mod Scout](mod-scout.md) | Automated Modrinth 1.21.1 NeoForge discovery (`tools/mod-scout.js`), v3.1 scoring weights, verdict rules, digest publishing, and scheduled runs |

For universal contributor and PR workflows (branching, `gh-new`/`gh-pr`, CI gates, testing), see [Contributor & Workflow Guides](../guides/index.md).
