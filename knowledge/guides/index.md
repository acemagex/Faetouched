---
title: Contributor & Workflow Guides
summary: Practical workflows for git and PRs, testing, Blockbench, Cascadeur, custom NPCs, jigsaw structures, visualizer, reference refreshes, and mod inspection.
kind: router
status: active
updated: 2026-12-24
---

# Contributor & Workflow Guides

Operational guides for building, modeling, animating, testing, and shipping Faetouched. Every workflow applies equally to human contributors, Claude Code, and Antigravity (`AGENTS.md`, [ADR 0019](../decisions/0019-equal-agent-parity.md)).

## Workflow & Engineering

| Guide | Scope |
|---|---|
| [Git, Branches & Pull Requests](git-and-prs.md) | Worktree task branches (`gh-new` / `gh-pr`), PR + CI gates, KubeJS linting, shared-file hygiene, and secret checks |
| [Testing & Verification](testing/index.md) | Dev testing loop, author playtest rules, headless server slots/options, and light/test pack tiers |
| [Tester Pack Releases](tester-pack.md) | Building and publishing self-updating packwiz releases (including bundled suite and Fixes jars) |
| [Pack Visualizer](pack-visualizer.md) | Running and maintaining the local React/Vite pack explorer (`visualizer/`) |
| [Garden Plant Editor](garden-editor.md) | The visualizer's Garden tab: making and changing Trellis's plants, and trying them on a plot through time |
| [Refreshing Reference Data](refresh-reference.md) | Updating `modlist.csv`, Prism `.pw.toml` indexes, registry dumps, `mod-meta.json`, source clones, and generated indexes |
| [Reading Mod Jars & Sources](reading-mod-jars.md) | Inspecting installed mod jars, bytecode, nested archives, vanilla jars, and `reference/source/` clones with `tools/jar.js` |
| [Curated Mod Notes](curated-mod-notes.md) | How and when to author or update curated mod docs under `knowledge/technical/mods/` |

## Art, Animation & World Authoring

| Guide | Scope |
|---|---|
| [Blockbench Modeling](blockbench/index.md) | Blockbench MCP setup, parallel copies, Java/GeckoLib/creature exports, glowmask previews, and texture checks |
| [Cascadeur Mob Animation](cascadeur/index.md) | Exporting `.bbmodel` to glTF, Test C biped rigging, AutoPosing + AutoPhysics, one-shot moves, audit gates, and GeckoLib conversion |
| [Custom NPCs (Easy NPC & EME)](custom-npcs/index.md) | Choosing NPC bodies, Easy Model Entities Blockbench setup, SNBT presets, translation keys, and behavior rules |
| [Structure Dev & Jigsaw Wiring](structure-dev/index.md) | Building jigsaw pieces in the Structure Dev world, `spec.json` authoring, pool wiring, and placement testing |

For maintainer-only session tooling, agents and models, delegation, job board, and mod scouting, see [Maintainer Operations](../maintainer/index.md).
