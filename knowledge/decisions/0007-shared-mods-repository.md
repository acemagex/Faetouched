---
title: "0007 Shared Plugins Repository and Hardening"
summary: Host reusable Claude Code plugins in acemagex/claude-mods, keep all project policy in .claude/ config files, and enforce secret-scan hooks and CI.
kind: decision
status: active
updated: 2026-12-30
covers:
  - .claude/settings.json
  - .githooks/pre-commit
  - tools/update-mods.ps1
relates_to:
  - knowledge/decisions/0021-agent-files-instead-of-routing.md
  - knowledge/decisions/0006-knowledge-and-companion-mods.md
---

# 0007 Shared Plugins Repository and Hardening

## Context

Early Claude Code plugins lived inside the Faetouched repository with hard-coded routing policies, preventing reuse across projects. An initial architecture review also identified nine reliability and security gaps (registry dumps, frontmatter parity, secret scanning, game-error surfacing, and machine-path leaks).

## Decision

- **Extract plugins to `acemagex/claude-mods`:** Published as private marketplace `acemagex-mods`. `model-router`, `okf-knowledge`, `companion`, and `project-kit` install at user scope; `game-watch` installs at project scope.
- **Keep all project policy in `.claude/` config files:** `knowledge.json`, `game-watch.json`, and `settings.json`.
- **Harden local & CI safety:** Add KubeJS registry dumps + `tools/import-dumps.ps1`, shared frontmatter test fixtures, universal `.githooks/pre-commit` secret scanning (`--no-verify` denied), `game-watch` error attachment, and GitHub Actions CI in both repositories.

## Consequences

- Never rely on marketplace `autoUpdate` (can lag hours); update installed plugins explicitly with `tools/update-mods.ps1` after pushing `D:\Programming\claude-mods`, then start a fresh session.
- `git` must remain on `PATH` for Claude Code marketplace refreshes.

## Revisit If

- `tools/update-mods.ps1` stops working too. Lagging GitHub updates already came up on 2026-10-09: the author kept GitHub and had that script written, instead of a local `directory` marketplace.

## Sources

- Archived v1 ADR: [0007-shared-mods-repository.md](../archive/decisions-v1/0007-shared-mods-repository.md); `acemagex/claude-mods` `ARCHITECTURE.md`.
