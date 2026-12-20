---
type: Decision
title: 0007 Shared mods repository and hardening
description: The mods moved to acemagex/claude-mods and are configured per project; the nine weak points of the first architecture review were resolved.
tags: [setup, claude-code, okf, security]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-16T22:29:58Z }
files: [../../.claude/settings.json, ../../.claude/routing.json, ../../.claude/knowledge.json, ../../.claude/game-watch.json, ../../.githooks/pre-commit, ../../tools/update-mods.ps1]
sources:
  - id: repo
    resource: https://github.com/acemagex/claude-mods
    title: acemagex/claude-mods (private), ARCHITECTURE.md
verified: { by: human:acemagex, at: 2026-10-09T19:31:43Z }
---

# Context

The first architecture review found nine weak points and a roadmap.[^repo] The mods lived inside this repository, so other projects could not reuse them, and the router's policy was hard-coded.

# Decision

- **The mods live in [acemagex/claude-mods](https://github.com/acemagex/claude-mods).** It is a private marketplace (`acemagex-mods`) with `autoUpdate`. Faetouched installs `game-watch` at project scope. `project-kit` is installed at user scope, so the bootstrap skill is available in new projects; since 2026-10-16 `model-router`, `companion` and `okf-knowledge` are too, so the goat, the session meter and `/commands` appear in every session (model-router routes only where `.claude/routing.json` exists; okf-knowledge checks knowledge only where its bundle exists). A fresh machine installs those four with `claude plugin install <name>@acemagex-mods --scope user`.
- **Everything project-specific is configuration in `.claude/`:** the routing classes, roster, prompts and policy, the knowledge settings, and the game-watch log list.
- **Weak points resolved:**
  1. Registry dumps: a KubeJS script plus `tools/import-dumps.ps1`. The guard checks full IDs once dumps exist.
  2. Both frontmatter parsers are tested against shared fixtures.
  3. A documented YAML profile, with lint in both checkers.
  4. Router: a decision log, `/route stats`, better classification, and complaint detection limited to a message's opening.
  5. The reviewer's change count comes from `git status`.
  6. No machine-specific paths: the marketplace comes from GitHub, and `tools/claude.ps1` finds the CLI.
  7. A secret-scan pre-commit hook covers every commit, from Claude or not, with tested controls.
  8. `/handoff` and `knowledge/now.md`.
  9. `game-watch` attaches new game errors to the next message.
- **Checks run in GitHub Actions** on every push, in both repositories.

# Consequences

- Changing a mod means: edit it in `D:\Modding\claude-mods`, validate and test, push, then update the installed copies and start a new session. `autoUpdate` can't be relied on: on 2026-10-09 the marketplace clone went seven hours without refreshing, across several new sessions. A manual refresh updates only the catalog; each plugin also needs `plugin update`:
  - `tools\update-mods.ps1` does both steps for every installed mod and prints the versions before and after. By hand:
  - `tools\claude.ps1 plugin marketplace update acemagex-mods`
  - `tools\claude.ps1 plugin update <name>@acemagex-mods` for each mod (`tools\claude.ps1 plugin list` shows the installed versions)
- Claude Code needs `git` on its PATH to update the marketplace.
- Commits can no longer skip the secret scan from Claude (`--no-verify` is denied).

# Revisit if

- Plugin updates lag or fail. Fall back to a `directory` marketplace pointing at the local clone. (Triggered on 2026-10-09, see Consequences. acemagex chose to keep GitHub and add `tools/update-mods.ps1` instead.)

[^repo]: `ARCHITECTURE.md` in acemagex/claude-mods.
