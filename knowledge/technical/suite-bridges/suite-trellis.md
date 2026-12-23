---
title: "Trellis (Faetouched Pack Integration)"
summary: "Faetouched pack integration notes for Trellis (0.5.0), the Stint-based live-session gardening mod, linking suite/trellis/docs/."
kind: reference
status: active
updated: 2026-12-23
covers:
  - suite/trellis/gradle.properties
  - suite/trellis/docs/index.md
depends_on:
  - suite/trellis/docs/index.md
---

# Trellis (Pack Integration)

Trellis (`trellis`, package `dev.acemagex.trellis`, version `0.5.0`, requiring Heddle `>= 0.18.1` and Stint `>= 0.9.0`) is the suite's live-session gardening mod.

> **Canonical standalone technical docs:** [suite/trellis/docs/index.md](../../../suite/trellis/docs/index.md) ([README](../../../suite/trellis/README.md)).
> **Historical Phase 2b contract & build diary:** [archive/apis/suite-garden-legacy.md](../../archive/apis/suite-garden-legacy.md) and [archive/suite-v1-mods/trellis.md](../../archive/suite-v1-mods/trellis.md).

## Canonical Documentation Map (`suite/trellis/docs/`)

| Area | Canonical Docs |
|---|---|
| Rules, balance & wiring | [gameplay.md](../../../suite/trellis/docs/gameplay.md), [tiers-and-balance.md](../../../suite/trellis/docs/tiers-and-balance.md), [architecture.md](../../../suite/trellis/docs/architecture.md) |
| Data formats & testing | [data-formats.md](../../../suite/trellis/docs/data-formats.md), [testing.md](../../../suite/trellis/docs/testing.md) |
| Art & sound files to make | [art-and-sound.md](../../../suite/trellis/docs/art-and-sound.md) |

## Key Settled Pack & Author Decisions

- **Real blocks that stay:** Plots do not revert when a stint ends (won or failed); weeds and pests vanish, rocks/obstacles become breakable decoration, bred plants remain farmable crops, and Trellis soil stays stakeable (`#trellis:plot_ground`).
- **Four distinct seeds, highest tier wins:** Exactly 4 distinct species begin a plot (consumed, never returned); the highest seed's tier sets the plot tier (`1`–`11`, combined difficulty currently unused). Only survival-mode players may begin or join.
- **Anti-cheese & pacing rules:** Watering speeds ordinary plants (`5 s`), **never** accelerates session-bred `magical` crossbreeds, and **never** speeds pollination. Each tool charge refills independently (`15 s`); cap raises add `+1` cap only; spare charges are single-use.
- **Edge & disturbance rules:** The outer edge cannot be tilled, planted, or trowelled, though weeds and pests on it are cleared normally. Mobs walking on a plot or gas/fire drifting through plot air stay on Stint's default zone-watch rules; block changes fail the plot with no griefing arbitration.
- **Data boundary with Qualia:** Seed properties and pair tables are plain Trellis data; Trellis writes its own seed tooltip through a Heddle describer, and Qualia never alters garden performance.
- **Upcoming pack work:** Segment 10 (the begin screen, radial menu and seed picker), what each species leaves besides seeds (`produce`, empty for all of them), the tool's recipe (with progression), and Segment 12 (4-plot author play stop).

## The Pack's Garden Data

`minecraft/kubejs/data/faetouched/trellis/` holds the pack's own garden: 23 species, 13 pairs, 4 pests, 3 weeds, 11 tiers and the settings. It is a **placeholder roster**: the author renames, strikes and adds. Seventeen species, the hazards, the tiers and the settings carry the suite's checked reference values ([tiers-and-balance.md](../../../suite/trellis/docs/tiers-and-balance.md)); six crossbreeds give tiers 4 to 8 and 10 a crossbreed no lower tier can make:

| Crossbreed | Tier | Parents | First bred at tier |
|---|---|---|---|
| Suncurl | 5 | Sunthistle × Fernwhistle | 4 |
| Brinebell | 6 | Saltreed × Dewcap | 5 |
| Palewick | 7 | Ghostcap × Hushmoss | 6 |
| Thornlace | 8 | Bramblethorn × Brindlewort | 7 |
| Duskclover | 9 | Owlclover × Glimmerbean | 8 |
| Nightbriar | 11 | Wyrdrose × Duskclover | 10 |

- **To change it:** a species is one file in `species/`; its parents are a line in `pairs/crossbreeds.json`. Run `node tools/suite-schemas.js`, then `node tools/suite.js gradle :trellis:test`, whose `PackDataTest` says which tier is left without a crossbreed of its own or can no longer be won in time.
- **Pacing:** a prompt scripted player with the least difficult seeds of each tier wins in 42% to 50% of its timer (tier 1 255 s of 540, tier 5 329 s of 780, tier 9 586 s of 1320, tier 11 904 s of 1980).
- **Spares beside a parent:** a harvest takes every joined plant of a species, so a spare planted beside a parent of the same species takes the parent with it.
