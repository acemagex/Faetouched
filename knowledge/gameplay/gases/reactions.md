---
title: Gases — Reactions, Bleaching & Vibrations
summary: Reaction schema, conditions, block results, all 40 rules (R1-R40), explosions, R24 porous bleaching, sculk frequencies, and reaction fluids.
kind: spec
status: active
updated: 2026-12-31
covers:
  - minecraft/kubejs/startup_scripts/faetouched_gases.js
  - minecraft/kubejs/server_scripts/faetouched_gases.js
  - minecraft/kubejs/data/faetouched/effluvia/**
depends_on:
  - knowledge/gameplay/gases/index.md
relates_to:
  - knowledge/gameplay/textiles.md
  - knowledge/gameplay/suite-roadmap/effluvia.md
---

# Gases — Reactions, Bleaching & Vibrations

Part of the [Gases](index.md) pack system. Full historical build logs live in [archive/systems/gases-legacy.md](../../archive/systems/gases-legacy.md).

## Reaction Engine & Schema

Each rule is a file, `minecraft/kubejs/data/faetouched/effluvia/reaction/<rule>.json`, whose keys are described in [Effluvia's data formats](../../../suite/effluvia/docs/data-formats.md#reaction); this page names them as the design does. A rule between two gases counts for both. Rules are tried in the order of their `order`; first firing ends the update and wakes neighbours via Rule E. Failed chance rolls with a matching partner retry after `max(interval, 10)` ticks.

- **Fields:** `gas`, `with` (`{ gas }`, `{ block: id|#tag, state, growing }`, `{ fluid: id|#tag, source }`, or `{ condition }`), `minLayers` (default `1`), `chance` (default `1`), `consume` (`n` or `'all'`), `consumeOther`, `result`, `effect` (`explode` or `particles`), `skipUltraWarm`, `bleach`, `vibration`.
- **Product placement:** When the reacting cell empties, gas products write in place (up to 8 layers; excess spills via `gasAdd`). Rules with `at: 'partner'` place via `gasAdd` at the partner cell only when all layers fit — unless `whenFull: 'flip'` (`R5`, `R7`), which flips the whole reacting cell layer-for-layer while conserving mass.
- **Conditions (`GAS_CONDITION_TESTS`):** Evaluated at the reacting cell, ANDed cheapest-first (`always` → `ultrawarm`, `day` → `storm` → `warm`, `snowy` → `sky`) and cached per cell update. False conditions let the cell settle until woken by a random tick (~68s):
  - `always`: constant decay timer (`R38`).
  - `ultrawarm`: `dimensionType().ultraWarm()` (Nether).
  - `day`: `level.isDay()` (clear `23460`–`12541`, rain `23992`–`12009`; false during thunderstorms, Nether, End).
  - `sky`: `level.canSeeSky(pos)` (sky light 15 — leaves, water, solid blocks, and tinted glass count as roofs) AND no `#effluvia:sky_shade` or `*stained_glass*` block in the column above up to `GAS_SKY_SCAN_MAX = 64` blocks. Plain glass, glass panes, Create framed glass, and iron bars count as open.
  - `storm`: `level.isThundering()` AND `level.isRainingAt(pos)` (glass, panes, iron bars, and leaves shelter the cell; deserts and snow biomes never trigger).
  - `warm`: biome base temperature `≥ 1.0` (desert, savanna, badlands; not jungle `0.95` or plains `0.8`).
  - `snowy`: `Biome.coldEnoughToSnow(pos)` (height-adjusted `< 0.15`; used by rime intakes).
- **Block results (`K1`):** Reactions never drop items directly (one `setBlock` flags `3` or one `randomTick`; vanilla neighbour pop-offs accepted). Forms: `{ block, at: 'partner'|'self' }`, `{ state: { prop: val }, at: 'partner' }`, `{ tick: n, at: 'partner' }` (skips lava-logged AgriCraft crop sticks), `{ fluid, at: 'partner' }` (water in ultrawarm becomes air). Partner filters: `source: true` matches pure fluid source blocks only; `growing: true` checks `isValidBonemealTarget` AND raw light `≥ GAS_GROW_LIGHT (9)`.

### Shared Partner Lists

- **`GAS_OPEN_FLAME`** (`R2`, `R13`, `R16`, `R17`, `R40`; extinguished by `R29`/`R30`): `#minecraft:fire`, lit `#minecraft:campfires`, lit `#minecraft:candles`, `#minecraft:lava`. Never torches, lanterns, furnaces, or blaze burners.
- **`GAS_COLD_IRON`** (`R25`): `minecraft:iron_block`, `minecraft:iron_bars`, `minecraft:chain`, `minecraft:iron_door`, `minecraft:iron_trapdoor`, `faetouched:steel_block`.

## Complete 40-Rule Reaction Tables

### Engine Core Rules (`R1`–`R6`)

| Rule | Gas + Partner | Result / Effect | Chance |
|---|---|---|---|
| **R1** `condensation` | `steam` (≥2) + `#minecraft:ice` | All steam → `condensate` 2:1 (`floor(L/2)`); skipped in ultrawarm | `1` |
| **R2** `ignition` | `hydrogen` + open flame | Consumes all; explodes (`1`/layer, max `8`, fire, `mode: 'tnt'`, ~14b reach) | `1` |
| **R3** `dissolving` | `chlorine` + `#minecraft:water` | `-1` chlorine | `0.2` |
| **R4** `annihilation` | `chlorine` + `hydrogen` | `-1` each, `minecraft:smoke` (8) | `0.5` |
| **R5** `souring` | `glimmermist` + `bog_miasma` | `1` glimmermist → `1` bog miasma `at: 'partner'` (`whenFull: 'flip'`) | `0.1` |
| **R6** `evaporation` | `condensate` + `ultrawarm` | Whole cell → `steam` 1:2 (up to 8 in cell, rest spills) | `1` |

### Quest-Gas Rules (`R7`, `R9`–`R28`, `R37`, `R40`)

Checked in table order (`R20` precedes `R11`/`R12`; `R8` precedes `R19`; `R39` precedes `R37`).

| Rule | Gas + Partner | Result (`x -n` = partner consumed) | Chance |
|---|---|---|---|
| **R7** `souring_sulfur_dioxide` | `glimmermist` + `sulfur_dioxide` | As R5 → `sulfur_dioxide` (`at: 'partner'`, `whenFull: 'flip'`) | `0.1` |
| **R9** `moonwater_ice` | `glimmermist` (8) + `#minecraft:ice` | `8` `moonwater_condensate` (settles → `faetouched:moonwater`) | `1` |
| **R10** `moonwater_rime` | `glimmermist` (8) + `rime` | `8` `moonwater_condensate`, `rime -1` | `1` |
| **R20** `recombination` | `argent` (8) + `sulfur_dioxide` | `8` `vermilion_condensate` (settles → `faetouched:vermilion`), `sulfur_dioxide -2` | `0.25` |
| **R11** `quicksilver_ice` | `argent` (8) + `#minecraft:ice` | `8` `quicksilver_condensate` (settles → `faetouched:quicksilver`) | `1` |
| **R12** `quicksilver_rime` | `argent` (8) + `rime` | `8` `quicksilver_condensate`, `rime -2` | `1` |
| **R13** `thaw` | `rime` + open flame | Whole cell → `steam` | `1` |
| **R14** `frost_condensation` | `steam` (≥2) + `rime` | `condensate` 2:1, `rime -2`; skipped in ultrawarm | `1` |
| **R15** `fouling` | `rime` + `sulfur_dioxide` | `-1` each, `minecraft:white_ash` | `0.25` |
| **R16** `afterdamp` | `methane` + open flame | Flash (`0.15`/layer, max `1.2`, no fire, `mode: 'none'`), `carbon_dioxide` 2:1 | `1` |
| **R17** `burn_off` | `bog_miasma` + open flame | Whole cell → `carbon_dioxide`, `minecraft:flame` | `0.5` |
| **R18** `sweetening` | `bog_miasma` + `chlorine` | `-1` each, `minecraft:white_ash` | `0.3` |
| **R19** `acid_mist` | `sulfur_dioxide` (8) + `steam`/`scalding_steam` | `8` `sulfuric_acid_mist` (settles → `faetouched:sulfuric_acid`), partner `-4` | `0.25` |
| **R21** `sublimate` | `argent` + `chlorine` | `-1` each, `minecraft:white_ash` | `0.25` |
| **R22** `hepar` | `hydrogen` + `sulfur_dioxide` | Whole cell → `bog_miasma`, `sulfur_dioxide -1` | `0.25` |
| **R23** `thaw_ultrawarm` | `rime` + `ultrawarm` | Whole cell → `steam` | `1` |
| **R24** `bleaching` | `glimmermist` + `chlorine` | `-1` each, `minecraft:white_ash`; bleaches porous blocks (radius 2) | `0.25` |
| **R25** `grounding` | `zephyr` + cold iron | `-1` zephyr | `0.25` |
| **R26** `quenching_wind` | `zephyr` + `#minecraft:lava` | Whole cell → `steam` | `1` |
| **R27** `ventilation` | `methane` + `zephyr` | `-1` each | `0.25` |
| **R28** `flash_boil` | `condensate` + `#minecraft:lava` | `steam` 1:2 (up to 8 in cell, rest spills) | `1` |
| **R37** `cooling` | `scalding_steam` + water/ice/rime/condensate | Whole cell → `steam` (partner unchanged) | `1` |
| **R40** `scorching` | `steam` + open flame | Whole cell → `scalding_steam` | `0.25` |

### Block-Result Rules (`R8`, `R29`–`R33`, `R39`)

| Rule | Gas + Partner | Result | Used | Chance |
|---|---|---|---|---|
| **R8** `acid_scrub` | `sulfur_dioxide` (8) + `#minecraft:water` (`source`) | Water cell → `faetouched:sulfuric_acid` source | `8` | `1` |
| **R29** `smothering` | `carbon_dioxide` + `#minecraft:fire` | Fire → `minecraft:air` | `0` | `0.5` |
| **R30** `snuffing` | `carbon_dioxide` + lit campfire/candle | `lit: false` (other properties kept) | `0` | `0.5` |
| **R31** `fertilizing` | `carbon_dioxide` + `#minecraft:crops` or `agricraft:crop` (`growing`, light ≥9) | `1` random tick (~every 46t) | `0` | `0.2` |
| **R32** `freezing` | `rime` + `#minecraft:water` (`source`) | Water → `minecraft:ice` | `2` | `0.25` |
| **R33** `ice_formation` | `condensate` (8) + `rime` | Condensate cell → `minecraft:ice`, `rime -1` | `8` | `1` |
| **R39** `ice_melt` | `scalding_steam` + `minecraft:ice` (plain only) | Ice → water source (air in ultrawarm); packed/blue ice hold | `1` | `1` |

### Condition Rules (`R34`–`R36`, `R38`)

Placed last in each gas's rule list so partner rules run first.

| Rule | Gas + Conditions | Result | Used | Chance |
|---|---|---|---|---|
| **R34** `sublimation` | `rime` + `warm` | `1` layer → `steam` (~25–30s mean) | `1` | `0.02` |
| **R35** `fading` | `glimmermist` + `day`, `sky` | `-1` layer | `1` | `0.2` |
| **R36** `thunder_flash` | `methane` + `storm` | As R16 flash + `carbon_dioxide` 2:1; primes nearby explosives | `all` | `0.02` |
| **R38** `slow_cooling` | `scalding_steam` + `always` (not ultrawarm) | Whole cell → `steam` (~10s settled, ~7s rising) | `all` | `0.05` |

- **Steam at an open flame never comes to rest, by design:** it swings between `R40` and `R38` for as long as the flame stands, and loses nothing.
- **Scalding steam is made only by an open flame (`R40`) or a machine,** such as a quench.
- **Explosions & chains:** Calls 9-arg `level.explode(null, null, null, x, y, z, strength, fire, mode)`, capped at `GAS_IGNITIONS_PER_TICK = 2`. `ExplosionEvents.after` strips explosive gas cells from blast destruction and primes them for chained ignition.

## Bleaching (`R24`)

Each firing of `R24` scans radius `2` (`dx² + dy² + dz² ≤ 4`, 33 cells) around the glimmermist cell and converts matching porous dyed blocks (`GAS_BLEACH`, cached per state, skipping already-plain blocks and **all block entities**): `#minecraft:wool` → `white_wool`, `#minecraft:wool_carpets` → `white_carpet` (Twilight coronation carpet included; BWG cattail thatch carpet excepted), `#minecraft:terracotta` → `terracotta`, `#c:concretes` → `white_concrete`, `#minecraft:concrete_powder` → `white_concrete_powder`. Glazed terracotta, glass, metals, and candles never bleach.

> **Textile cloth bleaching (settled 2026-12-20):** Because `R24` skips block entities and needs chlorine, [Textiles](../textiles.md) grass bleaching stands apart from it, built for linen and wool cloth on [Hand and Hearth](../suite-roadmap/hand-and-hearth.md), as **glimmermist + sky/day on placed cloth while preserving Qualia**.

## Vibrations (Sculk Sensors)

Every fired reaction and condensate settle posts one vanilla `GameEvent` via `new GameEventDispatcher(level).post(...)` (never on movement, swaps, or failed rolls):

| Shape (priority) | Rules | GameEvent | Freq |
|---|---|---|---|
| **explode** | `R2`, `R16`, `R36` | vanilla `explode` | `15` |
| **block** (`K1`) | `R8`, `R29`–`R33`, `R39` | `block_activate` | `10` |
| **fluid** / **settle** | custom fluid rules; all 5 condensates settling | `fluid_place` | `13` |
| **gas** | `R1`, `R5`–`R7`, `R9`–`R14`, `R17`, `R19`–`R20`, `R22`–`R23`, `R26`, `R28`, `R34`, `R37`–`R38`, `R40` | `block_change` | `11` |
| **vanish** | `R3`, `R4`, `R15`, `R18`, `R21`, `R24`, `R25`, `R27`, `R35` | `fluid_pickup` | `12` |

Rules may override via `vibration: 'minecraft:<event>'` or `vibration: false`.

## Reaction Fluids & Recipes

- Registered KubeJS fluids (with blocks and buckets; **not** in `#faetouched:gases`): `faetouched:sulfuric_acid` (`thin`, `0xC8D86A`), `faetouched:moonwater` (`thin`, `0xD8D0FF`), `faetouched:vermilion` (`thick`, `0xC8302C`). `faetouched:quicksilver` comes from the metals script.
- **Vermilion compacting (`faetouched:gases/vermilion_compacting`):** Create compactor presses `1,000 mB` `faetouched:vermilion` → `1` `faetouched:cinnabar` (~250 mB quicksilver recovery).

## Sources

- Live scripts (`startup_scripts/faetouched_gases.js`, `server_scripts/faetouched_gases.js`) and [gases-legacy.md](../../archive/systems/gases-legacy.md).
