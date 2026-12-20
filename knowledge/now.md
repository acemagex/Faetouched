---
type: Status
title: Now
summary: Executive snapshot of Faetouched's current focus; live task tracking lives on GitHub Issues and the Project board.
status: active
generated: { by: antigravity/gemini-neon-xhigh, at: 2026-12-20T02:37:09Z }
---

# Current Focus

> Active work items, claims, and contributor-ready tasks live on the **GitHub Project Board** and **GitHub Issues**.
> Full pre-refactor history (Oct–Dec 2026) is preserved in [archive/now-2026-12-19.md](/archive/now-2026-12-19.md) and [archive/log-2026-q4.md](/archive/log-2026-q4.md).

## Active Pillars

- **Systems Suite (`suite/`):** Eight NeoForge 1.21.1 mods (`heddle`, `qualia`, `knack`, `stint`, `cantrip`, `lode`, `trellis`, `tendon`) compiling cleanly via Modrinth Maven. Next gameplay areas: Cantrip workstation/spells, Stint woodcutting/felling/blacksmithing/bow-making (`B-237`–`B-240`), Tendon stages 2+, and Trellis visuals.
- **Pack Content (`minecraft/`):** Gases (`systems/gases.md`), biomes & structure remapping (`decisions/0012-disabling-biomes.md`, `0016-structure-keep-list.md`), custom mobs (Leshy walk + Tendon IK), and ward block (`task/B-064` ready to merge).
- **Project Infrastructure & Knowledge Refactor:** Cross-platform `tools/verify.js`, Linux GitHub Actions CI, clean-start public repository, GitHub Issues/Projects v2 migration, GitHub Pages Docs Portal, and Wave 3 monolith doc splits.
- **Visualizer Rework (Upcoming):** Local React/Vite pack explorer (`visualizer/`) scheduled for rework separately from the public Docs Portal.

## Repository State

- The maintainer's Prism instance is the one live workspace, on the public `acemagex/Faetouched` (clean history, since 2026-12-19). `main` is protected: changes enter by pull request passing both required CI checks (`verify` + `gradle`, with `required_approving_review_count: 0` for solo-maintainer parity; external fork PRs require maintainer merge).
- The public [GitHub Project #1](https://github.com/users/acemagex/projects/1) (*Faetouched Roadmap & Work Board*) tracks all 61 migrated issues across 5 views (`Roadmap`, `In Progress`, `Ready for Contributors`, `Agent-Ready`, `Needs Playtest`), and the Docs Portal + Decision Timeline are live on [GitHub Pages](https://acemagex.github.io/Faetouched/).
- The pre-refactor history and earlier branches are archived in private `acemagex/Faetouched-archive`; parked work (`B-064`, `B-228`, `B-065`) comes across as fresh pull requests.
- Both Claude Code and Antigravity use the unified PR workflow (`node tools/task.js gh-new <issue#>` / `gh-pr <issue#>` / `gh-remove <issue#> --yes`). Remaining legacy migration: updating local `claude-mods` (`okf-knowledge`) to read GitHub Issues natively.

## Open Maintenance Follow-Ups

- Split remaining grandfathered monoliths tracked in `tools/check-docs-baseline.json` (`suite-cantrip`, `suite-stint`, `gases`, `suite-garden`, `suite-qualia`, `suite-heddle`) via individual PRs.
- Update `D:/Modding/claude-mods` (`okf-knowledge`) to read GitHub Issues natively instead of relying on the compatibility stub in `knowledge/backlog.md`.
- Review `task/B-228` (Instinct 0.1.0 WIP — paused with an open NPE finding) and `claude/quest-catalogue-885577` (`B-065`) before merging.
