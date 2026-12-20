---
title: "Lessons: Gas Prototype Stubs & Controls"
summary: "Path-scoped lessons for testing the prototypes/gases/ KubeJS simulation stubs, multi-seed checks, and mutant controls."
kind: reference
status: active
updated: 2026-12-20
covers:
  - "prototypes/gases/**"
relates_to:
  - knowledge/lessons/index.md
  - knowledge/lessons/kubejs.md
---

# Lessons: Gas Prototype Stubs & Controls

Loaded on demand when working on `prototypes/gases/**` (mirrored to `.claude/rules/` and `.agents/rules/` by `tools/agents-rules.js`). Split from `kubejs.md` in Wave 6 with zero rules dropped.

- A broken-copy control proves a rule only if some test case reaches it: in B-034's stub test a mixing mutant that ignored direction passed, because the test's steam and CO2 sit beyond the mixing range anyway. Pick test partners where the broken rule changes the outcome. (2026-11-18)
- Gas stub tests: a leak check must keep what leaks. The stub's test ceiling (Y 10) and its void destroy escaped gas, so `/gas debug`'s "no gas outside" check passed on a copy with an air window until the rig level got a stone floor and no ceiling. Run chance-based checks under several seeds (`SEED=`): two rig checks passed only under the default one. (2026-11-18)
- Stub tests: run to an empty queue with a tick limit a few times what the real script needs (log the ticks), not a fixed long run: a control mutant that never settles ran over 7 minutes at 5,000-30,000 ticks per case; limits at 4x the measured drain times cut its run from about 700,000 ticks to 70,000 (B-034 spec 4). (2026-11-18)
- A stub case that sets its own seed ignores the `SEED` a multi-seed run passes in: spec 4's cases gave identical numbers under 16 seeds until each was seeded from `SEED`. Check that the numbers change between seeds before calling a check seed-proof. (2026-11-18)
- Gas rules: when a change lets a move or search see farther (spec 5: permeable runs, the flow search through leaves), check every waker can wake that far: reactions woke only the 3x3x3 cube and moves didn't wake past a run, and only the multi-seed end-state scans (2 of 8 seeds) caught the stalls. (2026-11-19)
- Don't edit a script while a background stub run or control reads it: the runs mix versions, so rerun them on the final text (spec 5). (2026-11-19)
- Gas stub controls go stale silently: after the R5 flip change three R5 mutants matched nothing or expected renamed checks, and `condition-rule-built` expected "48 chambers" (quest-gas slice 1 found all four in a baseline run). When a change renames a check or rewrites code a mutant targets, update `control.js` with it, and count each mutation's matches before a run. A mutant that throws stops the stub run: guard dispatching checks with try/catch. (2026-11-19)
- To test a gas timer's threshold, make the cell update at the boundary tick itself: `gasEnqueue` keeps a queued cell's existing place, even when a wake asks for an earlier tick, so a wake at tick 19 for a cell queued for 20 was dropped, and a copy settling a tick early passed until the test took the cell out of the queue and queued it for 19 (B-034 condensate). (2026-11-18)
- A gas-gas rule with a chance rolls on both cells' updates (it counts for both gases), so its real rate is about 1 - (1 - p)^2 when both cells update: R20 (0.25) turned 16 to 27 of 40 argent cells to vermilion in the stub test, and a check bounded at a quarter failed under 2 of 6 seeds (quest-gas slice 2). Bound such checks by both outcomes happening, not by p. (2026-11-19)
- Gas stub tests: later script copies (reload and loader checks) overwrite the shared `handlers`, so a block placed after them ran its ticks on the wrong copy: save `MAIN_HANDLERS` after the main copy loads and restore it at a late block's start. An always-true rule (R38) wakes into every chamber holding its gas: park it for earlier slices' checks. (2026-11-19)
- A stub for `BlockEvents.blockEntityTick` must throw only for the IDs under test (throwing for the collector's and the vent's own registrations stopped the whole script load), and a stub fake must carry every member a new call reads: the mask check failed older effect checks until their fake entity had headArmorItem, isPlayer, getStringUuid and the game time. (slice 5, 2026-11-19)
