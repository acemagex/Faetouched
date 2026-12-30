---
title: "Lessons"
summary: "Categorized engineering, pack, and workflow traps that could repeat — split into always-loaded core rules, path-scoped domain rules, and archive."
kind: router
status: active
updated: 2026-12-30
relates_to:
  - knowledge/maintainer/knowledge-tools.md
---

# Lessons

One line per lesson: the rule, why it matters, and when it was learned. Add new categories freely as new subsystems grow — never cram unrelated lessons into one monolithic file.

## Where a New Lesson Goes

| If the lesson... | Put it in... |
|---|---|
| Can be caught mechanically by a command regex | `.claude/knowledge.json` `commandChecks` + `tools/test-command-checks.js` |
| Concerns one area of files (needed when editing/reading them) | The matching topic file below (or add a new topic leaf with `covers:` globs) |
| Concerns a single mod, system, or guide | That doc's own `## Invariants` or gotchas section |
| Could repeat, but its cause is unknown | Still a lesson, in the place its row here gives, marked "cause unknown" |
| Is a one-off that won't repeat | The PR description / closing message only |
| Is a universal cross-cutting shell, git, tool, or pack trap | One of the three always-loaded core files below |

Remove a lesson only with the author's approval; retiring a lesson that is now enforced by a check or moved to a canonical doc goes to [Lessons Archive](archive/index.md). Plugin/engine lessons live in `claude-mods/CLAUDE.md`.

## Always-Loaded Core Lessons

Together they hold at most 28 KB, since every session pays for them: `tools/check-knowledge-v2.js` fails above it. For a new one, move an old one to the page of its area.

| File | Scope |
|---|---|
| [Shells, Jars & Git](shells-and-git.md) | PowerShell 5.1, Git Bash/MSYS, `tools/jar.js`, worktree & private-index git safety |
| [Agent Tools & Workflows](agent-tools.md) | Web fetching, Grep/Glob traps, browser preview, subagent forecasting, approval rules |
| [Modpack & Registry Traps](pack.md) | `modlist.csv` quoting, CRLF dumps, visualizer data paths, biome tags, EMI cache reloads |

## Path-Scoped Domain Lessons (Loaded via `covers:`)

They load when the Read tool opens a matching file, never through Grep, Glob or a shell command. Working by those alone, read the page yourself.

| File | Covers |
|---|---|
| [KubeJS 7 & Rhino](kubejs.md) | `minecraft/kubejs/**`, `prototypes/**/kubejs/**` |
| [Gas Prototype Stubs](gases-prototype.md) | `prototypes/gases/**` |
| [Worldgen & Biomes](worldgen.md) | Lithostitched injectors, biome configs, `knowledge/world/worldgen/**` |
| [Node Tools & Scripts](node-tools.md) | `tools/**/*.js`, `tools/**/*.mjs`, `prototypes/**/*.js` |
| [PowerShell 5.1 & Git Hooks](powershell.md) | `**/*.ps1`, `.githooks/**` |
| [Knowledge Base & Verification](knowledge.md) | `knowledge/**`, doc checkers |
| [Pack Visualizer](visualizer.md) | `visualizer/**` |
| [Measuring Smoothness](measuring.md) | `prototypes/performance/**` |
| [Suite & Headless Testing](suite-and-testing.md) | `suite/**`, `fixes/**`, `tools/headless-test.js`, `tools/suite.js` |
| [Server Rows & Planted Faults](server-rows.md) | `suite/*/testing/**`, `suite/*/src/main/java/**/test/**`, `suite/*/src/test/java/**` |
| [Client Drawing & Hidden-Client Trials](client-drawing.md) | `suite/**/client/**` |
| [Test Clients & Installs](test-clients.md) | `suite/*/testing/**`, `suite/*/src/test/**`, `tools/*-mutants.js`, `prototypes/performance/**` |
| [Server Rows & Shipped Data](rows-faults-and-clients.md) | `suite/*/testing/**`, `suite/*/src/test/**`, the rows in `suite/*/src/main/java/**/test/**`, `tools/*-mutants.js` |

## Retired Lessons

- [Lessons Archive](archive/index.md) — retired lessons kept verbatim with their replacement check/doc (never auto-loaded).
