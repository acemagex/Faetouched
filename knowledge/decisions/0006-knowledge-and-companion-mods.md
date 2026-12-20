---
type: Decision
title: 0006 Knowledge tooling and companion as reusable mods
description: OKF tooling (pointers, ID guard, /verify-concept, staleness and bookkeeping checks) and the companion avatar are built as project-agnostic mods, configured per project.
tags: [setup, claude-code, okf]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-09T19:14:23Z }
files: [../../.claude/knowledge.json]
verified: { by: human:acemagex, at: 2026-10-09T19:31:43Z }
---

> Updated by [0007](/decisions/0007-shared-mods-repository.md): these mods now live in acemagex/claude-mods, and the router became generic too.

# Context

The OKF bundle and the "never invent IDs" rule only worked as long as Claude remembered them. The author also wanted an animated avatar, and wanted both to be reusable in future projects.

# Decision

- **`okf-knowledge`** reads its settings from `.claude/knowledge.json` and does nothing in a project without that file. It provides:
  - relevant-concept pointers on each message and on each subagent task;
  - an ID guard on writes to pack files, checking namespaces against the mod list and, once they exist, full IDs against registry dumps;
  - `/verify-concept` and `/knowledge` commands (`/verify-concept` was `/verify` until okf-knowledge 0.2.1, when Claude Code took that name for a built-in);
  - staleness checks at session start and bookkeeping checks after turns that changed knowledge.
- **`companion`** draws a goat avatar as animated SVG above the prompt in the desktop app. It shows nine moods driven by tool use, and `/companion` hides or shows it.
- **`faetouched-router`** stayed project-specific at first. [0007](/decisions/0007-shared-mods-repository.md) reversed this: it became the generic `model-router`, with this project's roles in `.claude/routing.json` and `.claude/routing-policy.md`.

# Consequences

- Rules that were instructions are now enforced by the mods: the ID guard, the version check and the index check.
- A future project reuses `okf-knowledge` and `companion` by copying them (or adding this repository as a marketplace) and writing its own `.claude/knowledge.json`.
- The ID guard can block a legitimate write. The fix is to confirm the ID and record it, never to disable the guard.

# Revisit if

- The guard blocks legitimate writes often: tune `guard.paths`, or move from a namespace check to a dump check once dumps exist.
