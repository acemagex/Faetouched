---
title: "Trellis (Faetouched Pack Integration)"
summary: "Faetouched pack integration notes for Trellis (0.7.0), the Stint-based live-session gardening mod, linking suite/trellis/docs/."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/trellis/gradle.properties
  - suite/trellis/docs/index.md
depends_on:
  - suite/trellis/docs/index.md
---

# Trellis (Pack Integration)

Trellis (`trellis`, package `dev.acemagex.trellis`, version `0.7.0`, requiring Heddle `>= 0.18.1`, Stint `>= 0.9.0` and Helve `>= 0.6.0`) is the suite's live-session gardening mod.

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
- **Upcoming pack work:** what each species leaves besides seeds (`produce`, empty for all of them), the tool's recipe (with progression), and Segment 12 (4-plot author play stop).

## The Pack's Garden Data

`minecraft/kubejs/data/faetouched/trellis/` holds the pack's own garden: 25 species, 15 pairs, 4 pests, 3 weeds, 11 tiers and the settings. It is a **placeholder roster**: the author renames, strikes and adds. Seventeen species, the hazards, the tiers and the settings carry the suite's checked reference values ([tiers-and-balance.md](../../../suite/trellis/docs/tiers-and-balance.md)); eight crossbreeds see to it that every tier breeds something no lower tier can. From tier 9 a garden has more than one round, so what it breeds first can be a parent in the same garden:

| Crossbreed | Tier | Parents | First bred at tier |
|---|---|---|---|
| Suncurl | 5 | Sunthistle × Fernwhistle | 4 |
| Brinebell | 6 | Saltreed × Dewcap | 5 |
| Palewick | 7 | Ghostcap × Hushmoss | 6 |
| Thornlace | 8 | Bramblethorn × Brindlewort | 7 |
| Duskclover | 9 | Owlclover × Glimmerbean | 8 |
| Nightbriar | 11 | Wyrdrose × Duskclover | 9 |
| Gloamcrown | 11 | Nightbriar × Wyrdrose | 10 |
| Aurorabell | 11 | Faerune × Starglass | 11 |

The visualizer's Garden tab does all of this from a form, with a plot to try a plant on ([Garden Plant Editor](../../guides/garden-editor.md)). By hand:

- **To rename a plant:** give it a language line, `trellis.species.faetouched.<file name>`. The file's name is its ID, which seeds, planted gardens and players' unlocks save: change it only before anyone plays, and in `pairs/crossbreeds.json` too.
- **To add or strike one:** a species is one file in `species/`; its parents are a line in `pairs/crossbreeds.json`; its ID goes in `tools/headless-test.d/trellis.json`, since no registry holds it and the headless server's ID check would fail on it. Strike one only before anyone plays: its seeds and unlocks stay in the world and no longer work, and a running garden that holds it does not resume. Run `node tools/suite-schemas.js`, then `node tools/suite.js gradle :trellis:test`, whose `PackDataTest` says which tier is left without a crossbreed of its own or can no longer be won in time.
- **Keep the way up open:** tiers 4, 9, 10 and 11 have only crossbreeds, so a player reaches them by winning one in a lower garden first. That is meant. No test follows this chain: after moving or striking a crossbreed, check that a lower tier still breeds a species of each of these four.
- **To try one in the game:** `/reload`, then take the tool and four seeds of different species, and begin a garden in survival mode ([staking and seeds](../../../suite/trellis/docs/gameplay.md)). One item is every species' seed, and a component names the species. A crossbreed's seed is refused until that player has won it once: bring its parents.

```mcfunction
/give @s trellis:gardening_tool
/give @s trellis:seed[trellis:species="faetouched:dewcap"]
```

- **Pacing:** at each tier a prompt scripted player, with the least difficult seeds that breed one of the tier's own crossbreeds, wins in 42% to 53% of the timer (tier 1 255 s of 540, tier 5 329 s of 780, tier 9 586 s of 1320, tier 10 736 s of 1380, tier 11 840 s of 1980).

## A Placeholder Way In

How a survival player really comes to a first garden belongs to the progression, which isn't designed. Until then `minecraft/kubejs/server_scripts/faetouched_garden_start.js` stands in for it:

- **The gardening tool:** two sticks, a flint and a string, in any order. Only the game's own things, so changes to the pack's materials don't reach it.
- **The four first seeds** (Dewcap, Glimmerbean, Hushmoss, Thimbleroot): one tuft of short grass in 20 gives one of them, never to shears. Thistle seeds (one in 40) and AgriCraft's seeds (one in 5) come from the same tufts as before.

**What wins that first garden:** these four make two pairs, Dewcap with Glimmerbean (Moonbell) and Thimbleroot with Hushmoss (Fernwhistle). Either child, planted and kept alive until it is grown, wins it, though both are of a higher tier than the garden. Harvesting in a running garden gives mana only; seeds come from the plants that are left once it has ended.

**To take it out:** delete that script, `minecraft/kubejs/server_scripts/test_world/tests/g2_garden_start.js`, `reference/dumps/extra-ids-garden-start.txt` and this section. Tools and seeds that players already hold go on working.
