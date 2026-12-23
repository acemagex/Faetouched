---
title: Architectural Decisions (ADRs)
summary: Active immutable records of structural choices across setup, tooling, worldgen, structures, creatures, factories, knowledge, and agent parity.
kind: router
status: active
updated: 2026-12-22
---

# Architectural Decisions (ADRs)

Active records of what was chosen, why, alternatives rejected, and when to revisit. Live `knowledge/decisions/` holds **active decisions only** — superseded or retired ADRs move to `knowledge/archive/decisions/` and are listed at the bottom below.

## Active Decisions

| ADR | Summary |
|---|---|
| [0001 Instance Folder Is Project Root](0001-instance-folder-is-project-root.md) | Keep the Prism Launcher instance folder as the git repository root |
| [0004 Mod Manifest From Prism Metadata](0004-mod-manifest-from-prism-index.md) | Track Prism `.pw.toml` metafiles and `reference/modlist.csv` instead of jars |
| [0006 Knowledge Tooling and Companion as Reusable Plugins](0006-knowledge-and-companion-mods.md) | Project-agnostic `okf-knowledge` ID guard, pointers, and `companion` |
| [0007 Shared Plugins Repository and Hardening](0007-shared-mods-repository.md) | Host plugins in `acemagex/claude-mods`, project config in `.claude/`, secret scan + CI |
| [0009 Session Integrity](0009-session-integrity.md) | Automatic session-start health checks, "unknown is not a pass", no handoff ritual |
| [0010 Pack Visualizer](0010-pack-visualizer.md) | Local React/Vite developer app reading KubeJS runtime dumps |
| [0011 Fae and Fantasy Mobs](0011-fae-and-fantasy-mobs.md) | Source mobs from curated Twilight Forest, Longwings, Alex's Caves; Mowzie's and Alex's Mobs have left |
| [0012 Disabling Biomes](0012-disabling-biomes.md) | Disable 165 Overworld biomes via mod toggles (82) + Lithostitched `replace_fully` (83) |
| [0013 Factories Use Multiblocked2](0013-factories-use-mbd2.md) | MBD2 + LDLib2 + Photon for recipe-shaped frames; interactive/unloaded blocks in planned Hand and Hearth |
| [0014 Self-Updating Tester Pack on Packwiz](0014-tester-pack-on-packwiz.md) | Commit-pinned packwiz releases synced by Prism from `acemagex/faetouched-testpack` |
| [0016 Structure Keep List](0016-structure-keep-list.md) | Keep 40 structures only; disable Strongholds, End cities, wild Waystones, and ruins |
| [0017 Faetouched Fixes Compat Mod](0017-faetouched-fixes.md) | Pack-specific compat mixins in `fixes/` pinned to exact tested versions |
| [0018 Knowledge v2 Bounded-Fractal Architecture](0018-knowledge-v2-fractal-architecture.md) | Bounded-fractal domain folders, 6-field frontmatter, `covers:` drift checks, `knowledge/lessons/` |
| [0019 Equal Agent Parity and Universal PR Workflow](0019-equal-agent-parity.md) | Retire Gemini/Claude duty separation; full functional parity under one PR + CI workflow |
| [0020 A Public Project Built for Contributors and Agents](0020-public-project-for-contributors.md) | Why the project is public; outsiders first, open by default, personal automation opt-in |
| [0021 Agent Files Instead of Routing](0021-agent-files-instead-of-routing.md) | Agents in `.claude/agents/` with fixed models and efforts; `model-router` keeps only its meter |

## Superseded & Retired Decisions (`knowledge/archive/decisions/`)

- [0002 Knowledge Base Uses OKF 0.2](../archive/decisions/0002-okf-knowledge-base.md) — superseded 2026-12-19 by [ADR 0018](0018-knowledge-v2-fractal-architecture.md)
- [0003 Factories Use Modular Machinery Reborn](../archive/decisions/0003-factories-use-mmr.md) — superseded 2026-11-20 by [ADR 0013](0013-factories-use-mbd2.md)
- [0005 Model Routing Through a Reusable Plugin](../archive/decisions/0005-model-routing-mod.md) — superseded 2026-12-22 by [ADR 0021](0021-agent-files-instead-of-routing.md)
- [0008 Commit Gate and Session Meter](../archive/decisions/0008-commit-gate-and-session-meter.md) — superseded 2026-12-19 by [ADR 0019](0019-equal-agent-parity.md), gate removed 2026-12-22; its session meter stays in use ([Agents, Models & Usage Meter](../maintainer/model-routing.md))
- [0015 Creative Work on Gemini Neon XHigh](../archive/decisions/0015-creative-work-on-gemini.md) — retired 2026-12-19 by [ADR 0019](0019-equal-agent-parity.md)
