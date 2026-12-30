---
title: Economy & Stock Demand (Parked)
summary: Parked Vision Pillar 4 rotating market design: 2026-12-10 freeze, Create Numismatics removal, Create-6 stock-keeper ruling, and ratchet simulator takeaways.
kind: proposal
status: draft
updated: 2026-12-20
covers:
  - tools/market-sim.js
  - tools/test-market-sim.js
  - prototypes/stock-demand/**
relates_to:
  - knowledge/vision/pack-vision.md
  - knowledge/gameplay/progression/contracts-and-choices.md
  - knowledge/gameplay/story/merchant-and-delivery.md
---

# Economy & Stock Demand

> **Status: Parked (2026-12-10) & Currency Provider TBD (2026-12-17).**
> - On 2026-12-10 the author froze all market work (*"just ignore anything related to the market from now on"*), excluding market integration from the Systems Suite. It stays frozen until the author reopens it.
> - On 2026-12-17 **Create Numismatics** and **Numismatics Utils** were removed from the pack (zero entries in `reference/modlist.csv`; orphaned `numismatics*.toml` configs deleted 2026-12-20). Zero market scripts exist in live `minecraft/kubejs/`.
> - The full 29 KB pre-revamp F2 market specification (written around Numismatics and removed MMR) is preserved verbatim in [archive/proposals/stock-demand-market.md](../archive/proposals/stock-demand-market.md).

## Goal & Vision Role

Vision Pillar 4 ([pack-vision.md](../vision/pack-vision.md)): give late-game factories a purpose beyond progression. Unlocked at the end of Stage 3 when the player develops automated selling technology, the market periodically asks for demanded goods and pays currency for sustained factory output — distinct from one-off story/noble deliveries handled via [Contracts](progression/contracts-and-choices.md).

## Settled Design Decisions & Rulings

- **Create 6 stock keepers & shops ruled out (author, 2026-10-24):** Create's stock keeper/shop blocks solve storage logistics, not rotating demand tracking or sustained-throughput pricing.
- **No currency mod currently installed:** Any future market revival must choose a replacement currency layer (a custom item/ledger currency, a Heddle/KubeJS account, or an approved economy mod) and define meaningful sinks.
- **Sustained-throughput rate ratchet (author, 2026-10-24):** Rather than trying to forbid stockpiling, the market rewards steady throughput — accepting up to a current rate cap per good, stepping that cap **and the payout rate** upward when held for a set time, which becomes the new baseline. Deliveries that fall below the baseline **reset the market to step 1**. Oversupply lowers a good's price, and the demanded goods rotate.
- **The simulator below recommends otherwise on four of these points.** The author has not answered; until then the rule above is the design.
- **Nothing a builder needs may depend on the market.**

## Ratchet Simulator Takeaways (`tools/market-sim.js`)

The offline simulator (`node tools/market-sim.js`, 16/16 unit tests in `tools/test-market-sim.js`, testing `prototypes/stock-demand/server_scripts/market_core.js`) uncovered five failure modes in the rules as written, for any future revival to weigh:

| Rule as Written | Failure Found in Simulation | Recommended Replacement |
|---|---|---|
| Stepping up **price per item** (`×1.25` / `×1.5`) alongside the rate cap | Saving for 2 hours then dumping earns **158%–233%** of steady factory delivery, breaking anti-hoard intent | **Flat price per item** with a **rising acceptance cap** (coins/sec still grows cleanly with factory scale, zero hoarding bonus) |
| Full **reset to step 1** on any missed window | With a 1,728-item intake buffer, an honest 3/s factory overshoots its own step and suffers **41 false resets/day** (6/s loses 40% income) | **`onMiss: 'drop'` one step** (or reset paired with growing hold windows) |
| **Oversupply price decay** on factory intake | Cuts honest factory income by a third and punishes larger factories hardest, fighting the ratchet | Apply saturation to **manual hand sales only**, never to ratcheted factory intake |
| **Exclusive demand rotation** (only active goods accepted) & **in-game day counter** | Exclusive rotation idles single-good factories and forces ratchet resets; sleeping in beds advances the day counter and rerolls demands | Accept **every unlocked good continuously** while rotation moves a **bonus multiplier**, clocked on the overworld's game time (in KubeJS `getLevelData().getGameTime()`; the plain `getGameTime()` is renamed and throws) |
| **A gap in deliveries pauses the step** (the prototype's `gap: 'pause'`) | Taking the intake away to refill keeps the step and earns **276%** of steady delivery, the worst exploit found | A gap resets the step; the baseline is the **previous** step's cap, since with the current cap no step below the top is stable |

*Note:* The untested KubeJS prototype in `prototypes/stock-demand/` still reflects older pre-sim defaults (`×1.25` price step, `onMiss: 'reset'`, exclusive rotation, `gap: 'pause'`, online-only `/numismatics pay`) and was never run in game; treat `market_core.js` strictly as the math harness for `tools/market-sim.js`.

## Intake Mechanics Notes (Unbuilt)

- Counting deliveries via a KubeJS block entity (`BlockEvents.blockEntityTick` every 20 ticks) was estimated well under 1 ms/tick for dozens of intakes (unmeasured in game).
- An alternative intake built as a [Multiblocked2](factories.md) machine remains viable if the market revives with physical bulk-hand-in structures.

## Open Questions (Deferred Until Market Unfreezes)

1. Replacement currency provider and late-game sinks (post-Numismatics removal). What do coins buy, and is anything bought with them needed to progress? Recommended: coins as a convenience, everything they buy can also be made, slower.
2. Shared world-wide vs per-team vs per-player demand pools and intake ownership.
3. Exact ratchet step curve, hold duration, and whether one ratchet runs per good or per market.
4. Does the market stand anywhere or in one place, and does selling by hand use the ratchet or a flat rule?
5. Candidate demand-pool goods rebuilt against the current post-revamp modlist and recipe graph.

## Sources

- Archived pre-revamp market RFC: [stock-demand-market.md](../archive/proposals/stock-demand-market.md) (F2, 2026-11-12).
- Archived v1 system note: [stock-demand.md](../archive/wave3-v1-systems/stock-demand.md).
- Market freeze record: [systems-suite-gameplan.md](../archive/proposals/systems-suite-gameplan.md#L112) (2026-12-10); Numismatics removal: [numismatics.md](../archive/mods-legacy/numismatics.md#L31) (2026-12-17).
