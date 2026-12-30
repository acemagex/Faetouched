---
title: "Knack (Faetouched Pack Integration)"
summary: "Faetouched pack integration notes for Knack (0.4.4): Momentum, Surge, pickaxe tool type, Knack Swapper, and retired Tempo."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/knack/gradle.properties
  - minecraft/kubejs/data/faetouched/knack/**
depends_on:
  - suite/knack/docs/index.md
---

# Knack (Pack Integration)

Knack (`knack`, package `dev.acemagex.knack`, version `0.4.4`, requiring Heddle `>= 0.21.0`) supplies data-driven tool abilities with unused-right-click activation, player-bound runs/cooldowns, and non-breaking durability costs.

> **Canonical standalone technical docs:** [suite/knack/docs/index.md](../../../suite/knack/docs/index.md) ([README](../../../suite/knack/README.md)).
> **Historical Phase 2a paper contract & build diary:** [archive/apis/suite-knack-legacy.md](../../archive/apis/suite-knack-legacy.md) and [archive/suite-v1-mods/knack.md](../../archive/suite-v1-mods/knack.md).

## Canonical Documentation Map (`suite/knack/docs/`)

| Area | Canonical Docs |
|---|---|
| Core & built-in behaviours | [behaviours.md](../../../suite/knack/docs/behaviours.md), [knack-files.md](../../../suite/knack/docs/knack-files.md), [ramp.md](../../../suite/knack/docs/ramp.md), [burst.md](../../../suite/knack/docs/burst.md) |
| Rules, scripts & testing | [rules.md](../../../suite/knack/docs/rules.md), [scripts.md](../../../suite/knack/docs/scripts.md), [typings.md](../../../suite/knack/docs/typings.md), [commands.md](../../../suite/knack/docs/commands.md), [testing.md](../../../suite/knack/docs/testing.md) |

## Faetouched Pack Content (`minecraft/kubejs/data/faetouched/knack/`)

- **Active pack knacks:**
  - `faetouched:momentum` (`knack:ramp`): Builds mining speed only while actively mining a block (stalls when looking away or releasing mining, resets after the 1-second grace window), fills over `600` mining ticks, gains `6` `block_bonus_ticks` per finished block, caps when worn, and draws a server-driven HUD bar.
  - `faetouched:surge` (`knack:burst`): Temporary `8x` flat break-speed burst for `100` ticks (`5 s`), `600`-tick (`30 s`) player-bound cooldown, activation-only durability cost (`10`).
- **Tool type (`faetouched:pickaxe`):** Matches any stack passing `heddle:tool_can` with `pickaxe_dig` (queried from the stack, never an item tag) and enforces at most **one active knack per tool**.
- **Test swapper item (`faetouched:knack_swapper`):** KubeJS placeholder item (no recipe, placeholder texture) used from the off-hand to cycle conferred pickaxe knacks via `knack:swap` until the real acquisition loop is built. Note: while held in the off-hand it consumes right-clicks, so Surge cannot activate until it is put away.
- **Retired rhythm ability (Tempo striking):** `faetouched:tempo` (`knack:timed_strike`) was removed from Knack and the pack in `0.4.0` (author call, 2026-12-13) and preserved in [suite/archive/tempo/README.md](../../../suite/archive/tempo/README.md) for possible reuse in a future system.
- **Settled design invariants:** Running knacks and cooldowns live on the player (switching tools does not cancel a run; death ends runs while preserving cooldowns); a knack acts only while a tool carrying it is held; sneak right-click at a usable block and right-clicking while mining both allow activation; Stint vein marks outrank Knack activation on vein blocks.
- **Open tuning:** Balance/feel pass deferred by author call; it also sets what a knack costs, since Haft and Helm's tools now wear by themselves, and today's costs stay until then (the author, 2026-12-30); Momentum's stalled bar stays at 1 second (the author, 2026-12-12). **Compare ticks per block, not multipliers:** the game adds about 6 ticks after every block not broken at once, and mining time is whole ticks, so a higher multiplier may change nothing (with iron on stone, 2.5 and 3 times are the same pace).
- **Pack tests:** test-world module K (K1 to K4, K6), with `--jvm-prop knack.test=true --jvm-prop heddle.test=true`; without them its rows say "skipped".
