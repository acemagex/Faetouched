---
title: "Trellis Tiers & Balance Baselines"
summary: "Eleven-tier garden progression, board generator shares, starting placeholder roster, and balance simulation findings."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/trellis/src/main/resources/data/trellis_test/**
depends_on:
  - suite/trellis/docs/gameplay.md
---
# Trellis Tiers, Board Generation & Balance

Reference data and simulation-checked balance targets for Trellis (`trellis` `0.7.0`). All values live in datapacks under `data/<namespace>/trellis/` ([data-formats.md](data-formats.md)) and are tunable without code changes.

## Eleven-Tier Progression

Session tier equals the highest-tier seed brought (`1`–`11`). Each tier inherits everything introduced by lower tiers.

| Tier | Mechanics Introduced | Crossbreed Rounds to Win |
|---|---|---|
| **1** | Tillable dirt tiles, decorative static obstacles (unclearable), base loop (tilling, planting, water/dryness/wilting, fist harvest, seed summons, cap upgrades), **Round 1 crossbreeding** & defence | `1` |
| **2** | Small rocks, **fairy rings** | `1` |
| **3** | Easy pests (walking), medium rocks | `1` |
| **4** | Short grass, **trowel** | `1` |
| **5** | Easy weeds, **spare charges** | `1` |
| **6** | Tall grass, large rocks | `1` |
| **7** | Medium pests (**flying** + `flee`, walking **swarm**), medium pest mix | `1` |
| **8** | Medium weeds | `1` |
| **9** | **Round 2 crossbreeding** | `2` |
| **10** | Hard pests (**burrowing**), hard weeds | `2` |
| **11** | **Round 3 crossbreeding** | `3` |

- At **tiers 1–2**, no pests or weeds spawn; dryness and the tier timer are the entire challenge.
- **Unique crossbreeds per tier:** The data schema supports crossbreeds at every tier; the test data below keeps tiers 5–8 thin. A pack that carries its own garden data is held to more by `PackDataTest`: at every tier, a crossbreed no lower tier can make ([testing.md](testing.md)).

## Board Generator

`generate(size, tier, combinedDifficulty, tierData, seed)` is pure and deterministic (seeded from the world seed, the plot's corner and the game time at the start, so a plot staked again is another board). `combinedDifficulty` is accepted for future within-tier scaling but currently unused (`tier` alone drives generation).

- **Edge ring:** Always empty untilled `trellis:soil` (`edge = true`).
- **Interior tile shares (enabled only at/above introducing tier):**
  - Small rocks `8%`, medium rocks `4%`, large rocks `2%`
  - Short grass `20%` (tall grass replaces one-third from tier 6)
  - Decorative static obstacles `4%` (from tier 1)
  - Fairy rings `1` per `50` interior tiles (min `1`, from tier 2; never starts tilled)
  - Initial weeds `2` per `100` interior tiles (max `4`, from tier 5)
  - Starting tilled soil `10%`; remaining interior is untilled soil
- **Hard invariants:** No obstacle on the interior's outer ring; blockers placed first and kept only while every open tile remains reachable on foot from the edge; free non-rock/non-obstacle tiles are at least the summed seed plot-size requirements (or zero rocks/obstacles if the interior itself is smaller).

## Starting Reference Data (Placeholder Species & Tuning)

`water`, `growth`, `fertility`, and `wilt` are simulation seconds (`wilt` = `45s` for tiers 1–2, `30s` for tiers 3+). `Plot` is plot-size requirement in tiles.

### Species & Pair Table

| Species | Tier | Parents (Unordered Pair) | Plot | Diff | Water | Growth | Hardiness | Fertility | Mana |
|---|---|---|---|---|---|---|---|---|---|
| `Dewcap` | 1 | — | 4 | 1 | 50 | 20 | 2 | 40 | 2 |
| `Glimmerbean` | 1 | — | 4 | 2 | 45 | 20 | 1 | 45 | 3 |
| `Thimbleroot` | 1 | — | 6 | 2 | 65 | 25 | 3 | 50 | 3 |
| `Hushmoss` | 1 | — | 6 | 3 | 80 | 30 | 4 | 60 | 4 |
| `Brindlewort` | 2 | — | 8 | 4 | 50 | 30 | 2 | 70 | 6 |
| `Emberpod` | 3 | — | 8 | 5 | 40 | 35 | 3 | 80 | 7 |
| `Saltreed` | 5 | — | 6 | 4 | 55 | 30 | 3 | 60 | 5 |
| `Ghostcap` | 6 | — | 6 | 5 | 50 | 35 | 3 | 70 | 6 |
| `Bramblethorn` | 7 | — | 8 | 6 | 45 | 35 | 4 | 75 | 7 |
| `Owlclover` | 8 | — | 8 | 7 | 45 | 40 | 4 | 80 | 8 |
| `Moonbell` | 2 | Dewcap × Glimmerbean | 6 | 5 | 50 | 30 | 2 | 60 | 8 |
| `Fernwhistle` | 3 | Thimbleroot × Hushmoss | 8 | 6 | 70 | 35 | 4 | 70 | 9 |
| `Sunthistle` | 4 | Glimmerbean × Brindlewort | 8 | 7 | 45 | 35 | 3 | 80 | 11 |
| `Ashblossom` | 9 | Hushmoss × Emberpod | 10 | 8 | 55 | 40 | 4 | 90 | 12 |
| `Wyrdrose` | 10 | Sunthistle × Ashblossom | 12 | 10 | 45 | 45 | 4 | 100 | 16 |
| `Starglass` | 11 | Moonbell × Fernwhistle | 10 | 9 | 50 | 45 | 3 | 100 | 15 |
| `Faerune` | 11 | Wyrdrose × Starglass | 12 | 12 | 40 | 50 | 5 | 120 | 20 |

*(A crossbreed's tier in data must be at least its higher parent's tier; loaders warn otherwise.)*

### Tier Timers & Hazard Tables

| Tier | Timer | Rounds | Weed Mix | `weed_interval` / 100t | Pest Mix | `pest_interval` | Defence × | Pest Cap |
|---|---|---|---|---|---|---|---|---|
| 1 | 9 min | 1 | — | — | — | — | 3 | — |
| 2 | 11 min | 1 | — | — | — | — | 3 | — |
| 3 | 13 min | 1 | — | — | Nibbler | 40s | 3 | 6 |
| 4 | 13 min | 1 | — | — | Nibbler | 40s | 3 | 6 |
| 5 | 13 min | 1 | Creepvine | 40s | Nibbler | 40s | 3 | 6 |
| 6 | 13 min | 1 | Creepvine | 40s | Nibbler | 40s | 3 | 6 |
| 7 | 13 min | 1 | Creepvine | 40s | Nibbler / Mothling / Swarmlet (`2:1:1`) | 30s | 3 | 8 |
| 8 | 13 min | 1 | Creepvine / Thornrush (`2:1`) | 35s | Nibbler / Mothling / Swarmlet (`2:1:1`) | 30s | 3 | 8 |
| 9 | 22 min | 2 | Creepvine / Thornrush (`2:1`) | 35s | Nibbler / Mothling / Swarmlet (`2:1:1`) | 30s | 3 | 8 |
| 10 | 23 min | 2 | Creepvine / Thornrush / Strangleroot (`2:1:1`) | 30s | Nibbler / Mothling / Grubling / Swarmlet (`2:1:1:1`) | 25s | 3 | 12 |
| 11 | 33 min | 3 | Creepvine / Thornrush / Strangleroot (`2:1:1`) | 30s | Nibbler / Mothling / Grubling / Swarmlet (`2:1:1:1`) | 25s | 3 | 12 |

### Starting Pest & Weed Types

| Pest | Grade | Movement | Tier | Speed (b/s) | Health | Strength | Pattern |
|---|---|---|---|---|---|---|---|
| `Nibbler` | Easy | Walking | 3 | `1.5` | 2 | 1 | Plain |
| `Mothling` | Medium | Flying | 7 | `3.0` | 1 | 1 | Flee |
| `Swarmlet` | Medium | Walking (in 3s) | 7 | `2.0` | 1 | 1 | Swarm |
| `Grubling` | Hard | Burrowing | 10 | `1.0` underground | 3 | 2 | Plain |

| Weed | Grade | Tier | Fertility (s) | Health | Damage (water s/s) |
|---|---|---|---|---|---|
| `Creepvine` | Easy | 5 | 60 | 1 | 1 |
| `Thornrush` | Medium | 8 | 40 | 2 | 2 |
| `Strangleroot` | Hard | 10 | 30 | 3 | 3 |

## Balance Simulation Findings

From simulations in steps of one second (`100` boards a tier, `10×10` interiors) of an earlier version of the rules, with obstacles, rings and spare charges at other tiers; walking round rocks, a party and time spent choosing were not modelled, so shares of runs won are upper bounds. `ScriptedTest` and `PackDataTest` test today's rules, with a player who does not walk.

- **Tiers 3 to 8 share 13 minutes on purpose:** each asks one round of crossbreeding, about the same work, so timers that grew made tier 8 easier than tier 3. The time a prompt player has left is no slack to cut: it is what slower players live on.

- **Prompt player pacing:** Wins take `36%`–`47%` of tier timers across tiers 1–11 (medians: T1 `222s` / 9m, T2 `295s` / 11m, T3 `367s` / 13m, T9 `522s` / 22m, T10 `540s` / 23m, T11 `793s` / 33m with touchable edge).
- **Anti-cheese floor holds:** Pollination + magical crossbreed growth cannot be shortened by watering or purchases (`133s` floor at T1, `383s` at T9, `633s` at T11); maxing watering can to 8 caps saves `≤ 20s` and spares save `≤ 8s`, provided spares are single-use and watering never speeds pollination.
- **Hazard curve:** Ignoring water loses T1 100%; ignoring pests loses T3+; weeds are intentionally gentle while teaching (T5–10) and decisive at T11 (`5%` win rate without scything). Capping weed arrival area at `196` tiles prevents `24×24` boards from flooding.
- **In-game entity speeds:** Ground movement scales quadratically with speed modifier (`0.675` / `2.698` / `10.79` b/s at `0.5` / `1` / `2`); flying speed scales linearly up to vanilla's `3.11` b/s ceiling.
