---
title: Gases — Testing & Open Items
summary: Placing gas and building the test rig in game, the recordings of the script engine, remaining in-game checks, and open design questions.
kind: guide
status: active
updated: 2026-12-24
covers:
  - prototypes/gases/tests/control-par.js
  - prototypes/gases/traces/record.js
  - minecraft/kubejs/server_scripts/faetouched_gases.js
depends_on:
  - knowledge/gameplay/gases/index.md
---

# Gases — Testing & Open Items

Part of the [Gases](index.md) pack system. Full historical test logs and stub runs live in [archive/systems/gases-legacy.md](../../archive/systems/gases-legacy.md).

## In-Game Commands & Test Rig

- **`/effluvia put <gas> <layers>`** (`1`–`48` layers) puts gas 3 blocks above the caller, such as `/effluvia put faetouched:steam 8`.
- **`/effluvia rig <section>`** builds sealed glass chambers, each asleep until its red block is broken: `solo`, `density`, `side`, `permeable`, `reactions`, `blasts`, or `gas <gas>` and `rule <reaction>` ([the rig](../../../suite/effluvia/docs/testing.md#the-test-rig)). The rig has no chambers for mask, lamp, intake, vent, pipes or fans: build those by hand. **It empties the box it builds in,** whatever stood there, and `/effluvia rig clear` doesn't mend what its explosions broke outside.
- **`/effluvia data`** says what was read, and which file was left out with why.
- `/gamerule randomTickSpeed 0` keeps chambers that start by themselves asleep.

## The Script Engine's Recordings

- **The engine before Effluvia,** two KubeJS scripts, is kept in `prototypes/gases/engine/`. The game doesn't load it.
- **`prototypes/gases/traces/`** holds what it did tick by tick in 432 scenarios, and a copy of the pack's files from the day of the switch. Effluvia's own tests replay them, so a later change to a gas in the pack breaks no test.
- **`prototypes/gases/tests/`** are the old engine's own checks and mutants (`control-par.js`), needed only if that engine is ever run again.

## Remaining In-Game Checks

Confirmed in game by the author on the script engine (2026-11-18 to 2026-11-22): core simulation and its test rig, sculk vibrations, overworld height ceiling, drift + split plumes, side faces, Curios-only Beaked Mask, Sapper's Safety Lamp, all four fluid condensates settling, gas filters, nozzles, fan push/pull, Tank View screens + hoppers/funnels, and top/bottom wrenching on the kinetic Gas Vent.

Still unchecked in game:
- **Bleaching (`R24`), replaceable clouds & Jade:** Confirm dyed wool/carpet/terracotta/concrete/powder bleach within radius 2 while glass stays untouched; open pipe end tops up 1-layer cloud; falling sand destroys cloud cell; Jade displays collector/vent tanks cleanly.
- **On Effluvia (all of it is new to the author's eye):** clouds beside each other, plain and with shaders; the collector's screen and filters; the vent's screen; fans and nozzles.
- **Kinetic Gas Vent & pump-speed fixes:** Verify vent tank drains `125 mB`/layer without Rhino overload warnings, RPM-scaled vent/nozzle output rates, side-face wrench quarter-turns, and orphan screen closure when broken by a Create drill.
- **Rime intake & condition rules (`R34`–`R36`, `R38`):** Verify `rime_blue_ice` / `rime_packed_ice` fill collector tanks in snowy biomes, `effluvia:sky_shade` tag population, clouds passing sky light `15` for `R35`/`R36`, End ceiling (`Y 255`), and Nether ceiling (`Y 120`) under Amplified Nether's `~Y 250` roof.
- **Block results (`R8`, `R29`–`R33`, `R39`):** Confirm `randomTick` on vanilla + AgriCraft crops (`R31`), `source: true` protecting waterlogged blocks, and `R26` lava flow timing in the rig.
- **Performance (`spark`):** Measure tick time under a large drifting/split leak, long permeable runs (up to 64 blocks), pressure BFS + Rule E wake-ups, and active fans/nozzles (target `64` updates/tick under `~2 ms`).
- **Rig signs:** Confirm 3–4 line floating signs wrap cleanly at `line_width: 200` without crowding across 2-block gaps.

## Open Design Questions

- **Open pipe backpressure:** An open pipe that finds no room lets one bucket wait and loses the rest (a placeholder, as in Cotter). Another amount, or none?
- **Condensate edge cases:** (1) Keep `R8` and `R39` as direct block results? (2) Allow the 4 fluid condensates to settle in the Nether via a per-gas flag (currently all settling is off in ultrawarm)? (3) Should `moonwater_condensate` cool `scalding_steam` (`R37`) or flash-boil on lava (`R28`)? (4) Tune densities/yields (`8` for `8`) and vermilion compacting (`1,000 mB` → `1` cinnabar)?
- **Reaction balance:** (1) `R20` rolls on both `argent` and `sulfur_dioxide` updates (~44% vs `R11`, not 25%) — keep or restrict to `argent`? (2) Thin methane cells (`2`–`3` layers) flash too weakly to chain neighbours — keep or always prime neighbours? (3) Keep lava-under-packed-ice reflux loop (`R1`/`R28`) and `R37` cooling in the Nether? (4) `R31` keeps ticking full-grown BWG oddion crops in light (`isValidBonemealTarget` stays true until hatching) — accept or special-case? (5) `R31` ticks a crop about 30 times as often as the game does, and like `R29` and `R30` it uses no gas, so one layer of carbon dioxide feeds a crop as long as it stays: is that the strength wanted?
- **The builder's readings, never confirmed by the author:** `day` ends in a thunderstorm, so mist does not fade in one; `R8` uses the whole cell of sulfur dioxide for one bucket; a water result leaves air in the Nether; `source` skips waterlogged blocks; scalding steam that moves cools sooner; only glass with `stained_glass` in its ID shades.
- **Small amounts:** Thin gas more than about 6 cells from a way out can stay as a sheet. Hydrogen of one layer may explode too weakly to reach the next cell. `R1` may lose an odd layer of steam. Accept them?
- **Fans & gear tuning:** Slow nozzle minimum (`1` layer/step = `10.4`–`11.4 mB/t` at 1–22 RPM), nozzle `256`-cell search radius, overlapping fan currents, whether held gas should drift, whether putting on the Beaked Mask should clear existing effects, Safety Lamp detection box (`3×3×5`) and `custom_model_data: 0` strict-match quirk, and how players get the Beaked Mask and the Safety Lamp.
- **Collector & fire wake:** Keep shared tank for cloud + ice rime intake? Should placing fire beside dormant hydrogen wake it immediately?

## Sources

- The pack's scripts (`server_scripts/faetouched_gas*.js`), `prototypes/gases/tests/control-par.js`, and [gases-legacy.md](../../archive/systems/gases-legacy.md).
