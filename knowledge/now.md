---
type: Status
title: Now
summary: Executive snapshot of Faetouched's current focus; live task tracking lives on GitHub Issues and the Project board.
status: active
generated: { by: claude-code/claude-opus-5-6, at: 2026-12-31T20:05:43Z }
---

# Current Focus

> Active work items, claims, and contributor-ready tasks live on the **GitHub Project Board** and **GitHub Issues**.
> Full pre-refactor history (Oct–Dec 2026) is preserved in [archive/now-2026-12-19.md](/archive/now-2026-12-19.md) and [archive/log-2026-q4.md](/archive/log-2026-q4.md).

## Active Pillars

- **Performance (first, the author's call, 2026-12-23):** gameplay must run without hitches, worst when moving into new land. Hitches per minute are the measure, not average frame rate. The largest known cause was spark's background profiler together with Flywheel's low-priority helper threads ([figures](../fixes/docs/flywheel-helpers.md)): the profiler is off, and Faetouched Fixes raises the helpers (in the game since 1.28.0). ModernFix no longer lowers the server thread's rank. What is left is mostly Java stopping the game to clear its memory. Java's settings for that were chosen by flights on 2026-12-25, and Snag is in the game: `/snag` names what caused each stutter. Water and lava at the edge of new land no longer make the server wait (in the game since Faetouched Fixes 1.33.0, 2026-12-29).
- **Distant Horizons is switched off** (the author's call, 2026-12-26): no setting flew over new land as smoothly as without it ([what was measured](../reference/research/2026-12-25-distant-horizons.md)). Its jar stays, disabled.
- **Truly tiny (the author's choice, 2026-12-28):** players become fairy-sized, 1/32 of normal (5.6 cm, the author's choice of 2026-12-29), in the normal world ([study and build order](../reference/research/2026-12-27-truly-tiny/README.md)). Steps 1 and 2, a body that works and is safe anywhere, are [Dwindle](../suite/dwindle/docs/index.md): in the game since 2026-12-29, the drink still a stand-in. In the game since then: flight and climbing, a tiny house one can carry, and building, carving and furnishing with tiny blocks that keep their grade.
- **Systems Suite (`suite/`):** twenty-one NeoForge 1.21.1 mods ([list](../suite/README.md)), each with its docs beside it. The goal is every system working on placeholder content; progression, materials and recipes are the author's later task.
  - **In the game since 2026-12-30, to be played:** the [staff workshop](gameplay/diegetic-ui/staff-station.md), [guardians](world/creatures/guardians.md), slower wings, the [Sheerie](world/creatures/sheerie.md), the first [factory](gameplay/factories.md), [golems](gameplay/professions/golems.md), [textiles](gameplay/textiles.md), and a screen for tuning creatures ([Instinct](../suite/instinct/docs/debug-view.md)). Since then also [armour making](gameplay/professions/armour-making.md)'s first two pieces, [moon silk](gameplay/textiles-moon-silk.md), and metal and wood whose quality one feels.
  - **Being built first (the author's call, 2026-12-31):** the [lobby](gameplay/lobby-world.md). In the game since then: a castle like its loading picture, a better [wheel](gameplay/lobby-wheel.md), [menus for a new world](gameplay/lobby-new-world.md) and a door that works both ways. Since January 2 they start in a second one, on an island in the clouds. Next: a door that other players see, and a step back that leaves the world standing still. The rest of the armour waits until they have played its first two pieces.
  - **Open besides:** [#119](https://github.com/acemagex/Faetouched/issues/119) to [#125](https://github.com/acemagex/Faetouched/issues/125), and the hand crafts [#51](https://github.com/acemagex/Faetouched/issues/51), [#53](https://github.com/acemagex/Faetouched/issues/53) and [#55](https://github.com/acemagex/Faetouched/issues/55).
- **Pack Content (`minecraft/`):** Gases ([gameplay/gases/index.md](/gameplay/gases/index.md)), biomes & structure remapping ([0012](/decisions/0012-disabling-biomes.md), [0016](/decisions/0016-structure-keep-list.md)), the pack's own creatures (the Leshy and its hounds first; the author switched off four creature mods on 2026-12-29 and means to remove nearly everything vanilla), and the [ward block](/world/creatures/wards.md), which waits for the quests that give it.
- **Project Infrastructure & Knowledge v2 Rollout (Complete):** Cross-platform `tools/verify.js` (among its checks `check-knowledge-v2.js` and `check-mods.js`), Linux GitHub Actions CI, public GitHub Pages Docs Portal, and Knowledge v2 Waves 1–6 complete across every live domain (`36 → 0` grandfathered, `0` strict check-docs warnings).
- **Visualizer Rework (Upcoming):** Local React/Vite pack explorer (`visualizer/`) scheduled for rework separately from the public Docs Portal.

## Repository State

- The maintainer's Prism instance is the live workspace on public `acemagex/Faetouched`. `main` is protected: changes enter by PR passing both required CI checks (`Verify` + `Gradle`, `required_approving_review_count: 0` for solo-maintainer parity; external fork PRs require maintainer merge).
- The public [GitHub Project #1](https://github.com/users/acemagex/projects/1) (*Faetouched Roadmap & Work Board*) tracks all open issues across 5 views (`Roadmap`, `In Progress`, `Ready for Contributors`, `Agent-Ready`, `Needs Playtest`), and the Docs Portal + Decision Timeline deploy automatically on [GitHub Pages](https://acemagex.github.io/Faetouched/).
- Pre-refactor history and parked work (`B-065`) live in private `acemagex/Faetouched-archive` to port across as fresh PRs when ready.
- Both Claude Code and Antigravity use the unified PR workflow (`node tools/task.js gh-new <issue#>` / `gh-pr <issue#>` / `gh-remove <issue#> --yes`), with `okf-knowledge` reading live GitHub Issues via `.claude/knowledge.json`.

## Open Maintenance Follow-Ups

- Port or close the parked archive branch when ready: `#28` (`claude/quest-catalogue-885577` old visualizer tab — keep its 610-entry `catalogue-descriptions.json` as reference for the visualizer rework).
