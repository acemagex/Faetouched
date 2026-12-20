---
type: Scripting API
title: Trellis (Gardening Suite Mod)
summary: Present-tense index and pack notes for Trellis (0.2.0), the Stint-based gardening mod, linking its canonical modular docs under suite/trellis/docs/.
tags: [java, stint, trellis, garden, architecture]
mods: { stint: "0.13.0", heddle: "0.20.0" }
status: active
generated: { by: antigravity/gemini-neon-xhigh, at: 2026-12-20T03:06:05Z }
files: [../../suite/trellis/README.md, ../../suite/trellis/docs/gameplay.md, ../../suite/trellis/docs/tiers-and-balance.md, ../../suite/trellis/docs/architecture.md]
---

# Trellis

Trellis (`trellis`, package `dev.acemagex.trellis`, version `0.2.0`) is the systems suite's gardening mod and the first system mod built on both **Heddle** (`[0.18.1,)`) and **Stint** (`[0.9,)`). Players stake a real-block garden plot in survival, commit four distinct seed species, manage shared tool charges and mana, crossbreed magical hybrids through 1–3 rounds, defend them from pests and weeds, and unlock bred species permanently.

> **Canonical technical documentation lives beside the code** in [suite/trellis/README.md](../../suite/trellis/README.md) and `suite/trellis/docs/`.
> **Historical Phase 2b paper contract, author Q&A transcripts (G1–G25), and balance logs:** preserved verbatim in [archive/apis/suite-garden-legacy.md](/archive/apis/suite-garden-legacy.md).

## Canonical Documentation Map (`suite/trellis/docs/`)

| Area | Canonical Doc | Scope |
|---|---|---|
| Gameplay rules & mechanics | [gameplay.md](../../suite/trellis/docs/gameplay.md) | Staking, 2-layer board, edge rules, 6 tool modes, independent charge refills, radial menu, watering/wilting, harvest multipliers, pollination, magical crossbreeds, pests/weeds, party & unlocks |
| Tiers & balance | [tiers-and-balance.md](../../suite/trellis/docs/tiers-and-balance.md) | 11-tier progression table, board generator shares/guarantees, starting placeholder species/tiers/pests/weeds, and balance simulation findings |
| Architecture & Stint wiring | [architecture.md](../../suite/trellis/docs/architecture.md) | Pure rules vs world layer vs `trellis.wiring` boundary, Stint `0.9.0` `S1`–`S12` contract, Heddle services, rendering ownership, segments `9a`–`12`, open items |
| Data formats & testing | [data-formats.md](../../suite/trellis/docs/data-formats.md), [testing.md](../../suite/trellis/docs/testing.md) | Datapack schemas (`data/<ns>/trellis/`), JUnit suite, mutants, and test-host / server rows |

## Key Settled Pack & Author Decisions

- **Real blocks that stay:** Plots do not revert when a stint ends (won or failed); weeds and pests vanish, rocks/obstacles become breakable decoration, bred plants remain farmable crops, and Trellis soil stays stakeable (`#trellis:plot_ground`).
- **Four distinct seeds, highest tier wins:** Exactly 4 distinct species begin a plot (consumed, never returned); the highest seed's tier sets the tier (`1`–`11`, combined difficulty currently unused). Only survival-mode players may begin or join.
- **Anti-cheese & pacing rules:** Watering always speeds ordinary plants (`5s`), **never** accelerates session-bred `magical` crossbreeds, and **never** speeds pollination. Each tool charge refills independently (`15s`); cap raises add `+1` cap only; spare charges are single-use and never refill.
- **Edge & disturbance rules:** The outer edge cannot be tilled, planted, or trowelled, but weeds and pests on it are cleared normally. Mobs walking on a plot or gas/fire drifting through plot air stay on Stint's default zone-watch rules; block changes fail the plot with no griefing arbitration.
- **Data boundary with Qualia:** Seed properties and pair tables are plain Trellis data (Qualia formats tooltips only and never modifies garden performance).
- **Upcoming pack work:** Segment 10 (client screens, HUD, renderers, placeholder art), Segment 11 (real Faetouched species with unique crossbreeds per tier + aftermath crop loot; tool recipe deferred with progression), and Segment 12 (4-plot author play stop).
