---
type: Status
title: Now
summary: Executive snapshot of Faetouched's current focus; live task tracking lives on GitHub Issues and the Project board.
status: active
generated: { by: antigravity/gemini-neon-xhigh, at: 2026-12-20T04:06:43Z }
---

# Current Focus

> Active work items, claims, and contributor-ready tasks live on the **GitHub Project Board** and **GitHub Issues**.
> Full pre-refactor history (Oct–Dec 2026) is preserved in [archive/now-2026-12-19.md](/archive/now-2026-12-19.md) and [archive/log-2026-q4.md](/archive/log-2026-q4.md).

## Active Pillars

- **Systems Suite (`suite/`):** Eight NeoForge 1.21.1 mods (`heddle`, `qualia`, `knack`, `stint`, `cantrip`, `lode`, `trellis`, `tendon`) compiling cleanly via Modrinth Maven, with modular canonical docs living beside each mod under `suite/*/docs/`. Next gameplay areas: Cantrip enemies/survival (`Segments 5–7`), Stint woodcutting/felling/blacksmithing/bow-making (`B-237`–`B-240`), Tendon stages 2+, and Trellis client visuals.
- **Pack Content (`minecraft/`):** Gases ([gameplay/gases/index.md](/gameplay/gases/index.md)), biomes & structure remapping ([0012](/decisions/0012-disabling-biomes.md), [0016](/decisions/0016-structure-keep-list.md)), custom mobs (Leshy walk + Tendon IK), and ward block (`task/B-064` archived for fresh PR).
- **Project Infrastructure & Knowledge v2 Rollout:** Cross-platform `tools/verify.js`, Linux GitHub Actions CI, public GitHub Pages Docs Portal, and Knowledge v2 Waves 1–5 complete (`world/`, `decisions/`, `lessons/`, `suite/*/docs/`, `fixes/docs/`, `vision/`, `gameplay/`, `technical/`, `generated/`, `guides/`, `maintainer/`; grandfathered baseline **`36 → 0`**).
- **Visualizer Rework (Upcoming):** Local React/Vite pack explorer (`visualizer/`) scheduled for rework separately from the public Docs Portal.

## Repository State

- The maintainer's Prism instance is the live workspace on public `acemagex/Faetouched`. `main` is protected: changes enter by PR passing both required CI checks (`Verify` + `Gradle`, `required_approving_review_count: 0` for solo-maintainer parity; external fork PRs require maintainer merge).
- The public [GitHub Project #1](https://github.com/users/acemagex/projects/1) (*Faetouched Roadmap & Work Board*) tracks all open issues across 5 views (`Roadmap`, `In Progress`, `Ready for Contributors`, `Agent-Ready`, `Needs Playtest`), and the Docs Portal + Decision Timeline deploy automatically on [GitHub Pages](https://acemagex.github.io/Faetouched/).
- Pre-refactor history and parked work (`B-064`, `B-228`, `B-065`) live in private `acemagex/Faetouched-archive` to port across as fresh PRs when ready.
- Both Claude Code and Antigravity use the unified PR workflow (`node tools/task.js gh-new <issue#>` / `gh-pr <issue#>` / `gh-remove <issue#> --yes`), with `okf-knowledge` 0.12.0 reading live GitHub Issues via `.claude/knowledge.json`.

## Open Maintenance Follow-Ups

- Complete Wave 6 final cleanup (`ideas.md`/`reserve.md` review, port missing-dependency & untracked `.pw.toml` checks from `check-knowledge.ps1` into `verify.js`, and final strict docs sweep).
- Port or close parked archive branches when ready: `#27` (`task/B-064` ward block, 4 commits ready for playtest/PR), `#45` (`task/B-228` Instinct 0.1.0 WIP paused mid-Step-1 with open NPE), and `#28` (`claude/quest-catalogue-885577` old visualizer tab — keep its 610-entry `catalogue-descriptions.json` as reference for the visualizer rework).
