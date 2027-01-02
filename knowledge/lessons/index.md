---
title: "Lessons"
summary: "Categorized engineering, pack, and workflow traps that could repeat — split into always-loaded core rules, path-scoped domain rules, and archive."
kind: router
status: active
updated: 2027-01-01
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

**Together at most 28 KB** (28,672 bytes; the author's call, 2026-12-30). `tools/check-knowledge-v2.js` fails above it. When they near it, move the lessons that only concern some tasks to a page that loads when needed, word for word, and leave a signpost. None is deleted for room.

| File | Scope |
|---|---|
| [Shells & Git](shells-and-git.md) | PowerShell 5.1, Git Bash/MSYS, worktree & private-index git safety |
| [Agent Tools & Workflows](agent-tools.md) | Web fetching, Grep/Glob traps, browser preview, subagent forecasting, approval rules |
| [Modpack & Registry Traps](pack.md) | `modlist.csv` quoting, CRLF dumps, visualizer data paths, disabled jars, spark uploads |

## Path-Scoped Domain Lessons (Loaded via `covers:`)

They load when the Read tool opens a matching file, never through Grep, Glob or a shell command. Working by those alone, read the page yourself. A page that nears its cap of 16 KB is split by topic, word for word: `verify.js` names each with less than 300 bytes left.

| File | Covers |
|---|---|
| [KubeJS 7 & Rhino](kubejs.md) | `minecraft/kubejs/**`, `prototypes/**/kubejs/**`: what the language can't do, calls refused or ambiguous |
| [Scripts in the Game](scripts-in-game.md) | The same files: loading, events, chunks, blocks, creatures, loot, assets |
| [Gas Prototype Stubs](gases-prototype.md) | `prototypes/gases/**` |
| [Worldgen & Biomes](worldgen.md) | Lithostitched injectors, biome configs, `knowledge/world/worldgen/**` |
| [Node Tools & Scripts](node-tools.md) | `tools/**/*.js`, `tools/**/*.mjs`, `prototypes/**/*.js` |
| [Jobs, Processes & the Line](jobs-and-processes.md) | The same files: tools that start, end or wait for other programs, slots and turns |
| [Mod Jars & Sources](mod-jars.md) | `tools/jar.js`, `reference/sources.json`, `knowledge/technical/mods/**`, the guide to reading jars |
| [Merging](merging.md) | `tools/merge-train.js`, the guide to git and pull requests |
| [PowerShell 5.1 & Git Hooks](powershell.md) | `**/*.ps1`, `.githooks/**` |
| [Knowledge Base & Verification](knowledge.md) | `knowledge/**`, doc checkers |
| [Pack Visualizer](visualizer.md) | `visualizer/**` |
| [Measuring Smoothness](measuring.md) | `prototypes/performance/**`: how flights and figures compare |
| [Java's Clocks, Threads & Recorders](java-timing.md) | The same files: what Java's own times and recorders say |
| [Suite Builds & Unit Tests](suite-and-testing.md) | `suite/**`, `fixes/**`, `tools/headless-test.js`, `tools/suite.js` |
| [Headless Runs & GitHub](headless-runs.md) | The same files, `tools/jobs.js`, `tools/*-mutants.js`, `prototypes/performance/**`: server runs, turns, runs on GitHub |
| [Installs, Mods Folders & Server Copies](installs.md) | A mod's tests, `prototypes/performance/**`, `tools/suite.js`, `tools/fixes.js`, `tools/headless-test.js` |
| [Writing Server Rows](server-rows.md) | `suite/*/testing/**`, `suite/*/src/test/**`, the rows in `suite/*/src/main/java/**/test/**`, `tools/*-mutants.js` |
| [Stand-Ins, Creatures & Chunks in Rows](stand-ins-and-chunks.md) | The same files |
| [Planted Faults](planted-faults.md) | The same files, `tools/suite.js` |
| [Shipped Data, Saves & Test Switches](shipped-data.md) | The same files, `suite/*/src/main/resources/**`, `tools/id-check.js` |
| [Client Drawing](client-drawing.md) | `suite/**/client/**` |
| [Meshes & Shapes](meshes.md) | `suite/**/client/**` |
| [Mixins](mixins.md) | `suite/**/mixin/**`, `fixes/**/mixin/**` |
| [Test Clients](test-clients.md) | A mod's tests, `tools/*-mutants.js`, `prototypes/performance/**`: clicks, aim, focus, keys |
| [Client Scenes & Their Pictures](client-scenes.md) | The same files, `suite/**/client/**`: what a scene and its pictures prove |
| [Trials That Play the Game](play-trials.md) | `prototypes/wicket-title/**`, `prototypes/truly-tiny/**` |

## Retired Lessons

- [Lessons Archive](archive/index.md) — retired lessons kept verbatim with their replacement check/doc (never auto-loaded).
