---
type: Status
title: Now
summary: Executive snapshot of Faetouched's current focus; live task tracking lives on GitHub Issues and the Project board.
status: active
generated: { by: claude-code/claude-opus-5-6, at: 2026-12-30T02:51:17Z }
---

# Current Focus

> Active work items, claims, and contributor-ready tasks live on the **GitHub Project Board** and **GitHub Issues**.
> Full pre-refactor history (Oct–Dec 2026) is preserved in [archive/now-2026-12-19.md](/archive/now-2026-12-19.md) and [archive/log-2026-q4.md](/archive/log-2026-q4.md).

## Active Pillars

- **Performance (first, the author's call, 2026-12-23):** gameplay must run without hitches, worst when moving into new land. Hitches per minute are the measure, not average frame rate. The largest known cause was spark's background profiler together with Flywheel's low-priority helper threads ([figures](../fixes/docs/flywheel-helpers.md)): the profiler is off, and Faetouched Fixes raises the helpers (in the game since 1.28.0). ModernFix no longer lowers the server thread's rank. What is left is mostly Java stopping the game to clear its memory. Java's settings for that were chosen by flights on 2026-12-25, and Snag is in the game: `/snag` names what caused each stutter. Water and lava at the edge of new land no longer make the server wait (in the game since Faetouched Fixes 1.33.0, 2026-12-29).
- **Distant Horizons is switched off** (the author's call, 2026-12-26): no setting flew over new land as smoothly as without it ([what was measured](../reference/research/2026-12-25-distant-horizons.md)). Its jar stays, disabled.
- **Truly tiny (the author's choice, 2026-12-28):** players become fairy-sized, 1/32 of normal (5.6 cm, the author's choice of 2026-12-29), in the normal world ([study and build order](../reference/research/2026-12-27-truly-tiny/README.md)). Steps 1 and 2, a body that works and is safe anywhere, are [Dwindle](../suite/dwindle/docs/index.md): in the game since 2026-12-29, the drink still a stand-in. Being built since 2026-12-30: what a tiny player meets first, with flight and climbing, then tiny blocks.
- **Systems Suite (`suite/`):** Twenty NeoForge 1.21.1 mods are in the game ([list](../suite/README.md)), compiling cleanly via Modrinth Maven, with modular canonical docs living beside each mod under `suite/*/docs/`. Being built since 2026-12-30: the [staff workshop](gameplay/diegetic-ui/staff-station.md) and [guardians](world/creatures/guardians.md). In work since 2026-12-22: shared Heddle and Qualia services ([#120](https://github.com/acemagex/Faetouched/issues/120)), Effluvia's gas engine (live, [#119](https://github.com/acemagex/Faetouched/issues/119)), Instinct ([#45](https://github.com/acemagex/Faetouched/issues/45)), Stint's carving and tracing ([#121](https://github.com/acemagex/Faetouched/issues/121)), Haft and Helm ([#122](https://github.com/acemagex/Faetouched/issues/122)), the garden ([#124](https://github.com/acemagex/Faetouched/issues/124)), and the hand crafts [#51](https://github.com/acemagex/Faetouched/issues/51), [#53](https://github.com/acemagex/Faetouched/issues/53), [#54](https://github.com/acemagex/Faetouched/issues/54) and [#55](https://github.com/acemagex/Faetouched/issues/55); the fifth, woodcutting ([#52](https://github.com/acemagex/Faetouched/issues/52)), is Pollard, in the game. Parts and rings worked by hand in the world (`helve`) serve the garden and the stations. In the game since 2026-12-26: the Leshy's hounds, tools and armour put together from pieces, carving with the right tool in hand, hitboxes that follow leaning trees, and Gobo, the editor for spell effects (Photon is what they are played with). The goal is every system working on placeholder content; progression, materials and recipes are the author's later task.
- **Pack Content (`minecraft/`):** Gases ([gameplay/gases/index.md](/gameplay/gases/index.md)), biomes & structure remapping ([0012](/decisions/0012-disabling-biomes.md), [0016](/decisions/0016-structure-keep-list.md)), the pack's own creatures (the Leshy and its hounds first; the author switched off four creature mods on 2026-12-29 and means to remove nearly everything vanilla), and ward block (`task/B-064` archived for fresh PR).
- **Project Infrastructure & Knowledge v2 Rollout (Complete):** Cross-platform `tools/verify.js` (among its checks `check-knowledge-v2.js` and `check-mods.js`), Linux GitHub Actions CI, public GitHub Pages Docs Portal, and Knowledge v2 Waves 1–6 complete across every live domain (`36 → 0` grandfathered, `0` strict check-docs warnings).
- **Visualizer Rework (Upcoming):** Local React/Vite pack explorer (`visualizer/`) scheduled for rework separately from the public Docs Portal.

## Repository State

- The maintainer's Prism instance is the live workspace on public `acemagex/Faetouched`. `main` is protected: changes enter by PR passing both required CI checks (`Verify` + `Gradle`, `required_approving_review_count: 0` for solo-maintainer parity; external fork PRs require maintainer merge).
- The public [GitHub Project #1](https://github.com/users/acemagex/projects/1) (*Faetouched Roadmap & Work Board*) tracks all open issues across 5 views (`Roadmap`, `In Progress`, `Ready for Contributors`, `Agent-Ready`, `Needs Playtest`), and the Docs Portal + Decision Timeline deploy automatically on [GitHub Pages](https://acemagex.github.io/Faetouched/).
- Pre-refactor history and parked work (`B-064`, `B-065`) live in private `acemagex/Faetouched-archive` to port across as fresh PRs when ready.
- Both Claude Code and Antigravity use the unified PR workflow (`node tools/task.js gh-new <issue#>` / `gh-pr <issue#>` / `gh-remove <issue#> --yes`), with `okf-knowledge` reading live GitHub Issues via `.claude/knowledge.json`.

## Open Maintenance Follow-Ups

- Prism's data folder, this repository included, lies on another drive since 2026-12-29 ([how](maintainer/moving-prism.md)). The pack hasn't been started from there yet.
- Port or close parked archive branches when ready: `#27` (`task/B-064` ward block, 4 commits ready for playtest/PR) and `#28` (`claude/quest-catalogue-885577` old visualizer tab — keep its 610-entry `catalogue-descriptions.json` as reference for the visualizer rework).
