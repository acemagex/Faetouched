---
type: Status
title: Now
summary: Executive snapshot of Faetouched's current focus; live task tracking lives on GitHub Issues and the Project board.
status: active
generated: { by: claude-code/claude-opus-5-6, at: 2026-12-25T14:50:00Z }
---

# Current Focus

> Active work items, claims, and contributor-ready tasks live on the **GitHub Project Board** and **GitHub Issues**.
> Full pre-refactor history (Oct–Dec 2026) is preserved in [archive/now-2026-12-19.md](/archive/now-2026-12-19.md) and [archive/log-2026-q4.md](/archive/log-2026-q4.md).

## Active Pillars

- **Performance (first, the author's call, 2026-12-23):** gameplay must run without hitches, worst when moving into new land. Hitches per minute are the measure, not average frame rate. The largest known cause was spark's background profiler together with Flywheel's low-priority helper threads ([figures](../fixes/docs/flywheel-helpers.md)): the profiler is off, and Faetouched Fixes raises the helpers (1.26.0 is in the game). ModernFix no longer lowers the server thread's rank. What is left is mostly Java stopping the game to clear its memory. Next: another way for Java to clear it, compared in flights, and a recorder that names each stutter (`snag`, pull request 233).
- **Systems Suite (`suite/`):** Eleven NeoForge 1.21.1 mods in the game (`heddle`, `qualia`, `knack`, `stint`, `cantrip`, `lode`, `trellis`, `tendon`, `instinct`, `haftandhelm`, `anneal`) compiling cleanly via Modrinth Maven, with modular canonical docs living beside each mod under `suite/*/docs/`. In parallel build since 2026-12-22, on the author's go for all paused suite work: shared Heddle and Qualia services, Effluvia's Java gas engine (beside the live KubeJS one, not switched on), Instinct ([#45](https://github.com/acemagex/Faetouched/issues/45)), and the five hand crafts ([#51](https://github.com/acemagex/Faetouched/issues/51)–[#55](https://github.com/acemagex/Faetouched/issues/55)). Parts and rings worked by hand in the world (`helve`) are built and wait for the first mod that uses them. Smithing with the bloomery (`anneal`), Hand and Hearth's gas-free parts, Cotter and most of the bows (`nock`) are on `main`, not yet in the game. Being built: Cantrip's systems, felling (`pollard`), the garden's ring, hounds. New jars go in after the author's update of the whole pack. The goal is every system working on placeholder content; progression, materials and recipes are the author's later task.
- **Pack Content (`minecraft/`):** Gases ([gameplay/gases/index.md](/gameplay/gases/index.md)), biomes & structure remapping ([0012](/decisions/0012-disabling-biomes.md), [0016](/decisions/0016-structure-keep-list.md)), custom mobs (Leshy walk + Tendon IK), and ward block (`task/B-064` archived for fresh PR).
- **Project Infrastructure & Knowledge v2 Rollout (Complete):** Cross-platform `tools/verify.js` (14 checks, among them `check-knowledge-v2.js` and `check-mods.js`), Linux GitHub Actions CI, public GitHub Pages Docs Portal, and Knowledge v2 Waves 1–6 complete across every live domain (`36 → 0` grandfathered, `0` strict check-docs warnings).
- **Visualizer Rework (Upcoming):** Local React/Vite pack explorer (`visualizer/`) scheduled for rework separately from the public Docs Portal.

## Repository State

- The maintainer's Prism instance is the live workspace on public `acemagex/Faetouched`. `main` is protected: changes enter by PR passing both required CI checks (`Verify` + `Gradle`, `required_approving_review_count: 0` for solo-maintainer parity; external fork PRs require maintainer merge).
- The public [GitHub Project #1](https://github.com/users/acemagex/projects/1) (*Faetouched Roadmap & Work Board*) tracks all open issues across 5 views (`Roadmap`, `In Progress`, `Ready for Contributors`, `Agent-Ready`, `Needs Playtest`), and the Docs Portal + Decision Timeline deploy automatically on [GitHub Pages](https://acemagex.github.io/Faetouched/).
- Pre-refactor history and parked work (`B-064`, `B-065`) live in private `acemagex/Faetouched-archive` to port across as fresh PRs when ready.
- Both Claude Code and Antigravity use the unified PR workflow (`node tools/task.js gh-new <issue#>` / `gh-pr <issue#>` / `gh-remove <issue#> --yes`), with `okf-knowledge` reading live GitHub Issues via `.claude/knowledge.json`.

## Open Maintenance Follow-Ups

- Port or close parked archive branches when ready: `#27` (`task/B-064` ward block, 4 commits ready for playtest/PR) and `#28` (`claude/quest-catalogue-885577` old visualizer tab — keep its 610-entry `catalogue-descriptions.json` as reference for the visualizer rework).
