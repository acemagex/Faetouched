---
title: Gases — Testing & Open Items
summary: In-game /gas and /gas debug test rig reference, 542-mutant control workflow, remaining in-game verifications, and open design questions.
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

- **`/gas <layers> [gas]`** (`1`–`48` layers, default `steam`): places active gas via `gasAdd` 3 blocks above the caller. Always use `/gas` instead of `/setblock` (which does not trigger KubeJS wake events).
- **`/gas debug [section | gas <key> | rule <id> | fans | clear [force]]`** (perm level 2): generates sealed `create:framed_glass` test chambers `+3` X from the caller with dormant gas (`gasWrite`) and floating `minecraft:text_display` signs (What / Expect / Start / Warning, `line_width: 200`).
  - Break the red stained glass (or red concrete in condition chambers) divider through the invisible `minecraft:light` (`level=0`) window to start each chamber.
  - Rows wrap at `64` blocks (`GAS_DEBUG_ROW_LEN`); builds over `65,536` cells (`GAS_DEBUG_MAX_CELLS`) are refused (the full 17-gas rig is `230` chambers / `149,632` cells, so build one section or one `gas <key>` at a time — max `36,729` cells).
  - `/gas debug clear` reads the saved box in `server.persistentData` and refuses if any chunk isn't loaded/entity-ticking or the glass corner is missing (`/gas debug clear force` overrides).

| Section | Chambers | Purpose |
|---|---|---|
| `solo` | `17` | Rise/sink clearance through a roof/floor hole (settling gases start at 7-layer rows so they stay dormant) |
| `density` | `136` | `1×1×7` vertical sorting columns for every gas pair |
| `side` | `16` | Side-by-side chambers for adjacent gases in density order |
| `permeable` | `14` | Leaves (1/2/5 thick), fence, iron bars, chain, glass pane for `steam` and `bog_miasma` |
| `reactions` | `35` | Non-explosive reactions, block results, and 3 condition chambers (`R34`, `R35`, `R38`) |
| `gear` | `7` | Walk-in light-doorway rooms (mask, lamp, scald), rime intake chambers, and any registered sensors (no dividers) |
| `blasts` | `5` | Explosive chambers (`R2`, `R16`, `R36`; `R36` uses a light-block roof for rain) and chain pockets (`R2`, `R16`) with 14-block blast gaps — test in Creative on cleared ground |
| `fans` | `3` | Separate command only (not in `all`): pushing shaft, pulling shaft, and 5×4×3 nozzle chamber with filtered/plain collectors |

- **Extending the rig:** New gases and rules auto-populate on restart. Tag-partner rules need a test partner in `GAS_DEBUG_TEST_PARTNERS` (or an inline `test` field on the rule). Run `/gamerule randomTickSpeed 0` during timing checks so self-starting condition chambers (`R34`, `R38`) stay dormant.

## Automated Stub & Mutant Control

- `prototypes/gases/tests/control-par.js <server script> <startup script>` runs the offline stub + mutant control (`542` mutants full run, ~46 min; use `ONLY=<prefix>` while iterating).
- Runs over `40` mutants wait their turn for the whole computer (`tools/whole-run.js`, `--wait <min>`) at the full worker count, and nobody has to approve them (the author, 2026-12-23). Exit `3`: nothing ran; `4`: no verdict.
- **Engine traces:** `node prototypes/gases/traces/record.js --check` replays `432` seeded scenarios (all `40` rules) through the live scripts and compares every tick with the recordings [Effluvia](../suite-roadmap/effluvia.md) is judged against. The live gas scripts stay unchanged while the port runs; format, replay rules and what the traces cannot reach are in `prototypes/gases/traces/README.md`.

## Remaining In-Game Checks

Already confirmed in game by the author (2026-11-18 to 2026-11-22): core simulation & `/gas debug`, sculk vibrations, overworld height ceiling, drift + split plumes, side faces, Curios-only Beaked Mask, Sapper's Safety Lamp, all four fluid condensates settling, gas filters, nozzles, fan push/pull, Tank View screens + hoppers/funnels, and top/bottom wrenching on the kinetic Gas Vent.

Still unchecked in game:
- **Bleaching (`R24`), replaceable clouds & Jade:** Confirm dyed wool/carpet/terracotta/concrete/powder bleach within radius 2 while glass stays untouched; open pipe end tops up 1-layer cloud; falling sand destroys cloud cell; Jade displays collector/vent tanks cleanly.
- **Kinetic Gas Vent & pump-speed fixes:** Verify vent tank drains `125 mB`/layer without Rhino overload warnings, RPM-scaled vent/nozzle output rates, side-face wrench quarter-turns, and orphan screen closure when broken by a Create drill.
- **Rime intake & condition rules (`R34`–`R36`, `R38`):** Verify `rime_blue_ice` / `rime_packed_ice` fill collector tanks in snowy biomes, `faetouched:sky_shade` tag population, clouds passing sky light `15` for `R35`/`R36`, End ceiling (`Y 255`), and Nether ceiling (`Y 120`) under Amplified Nether's `~Y 250` roof.
- **Block results (`R8`, `R29`–`R33`, `R39`):** Confirm `randomTick` on vanilla + AgriCraft crops (`R31`), `source: true` protecting waterlogged blocks, and `R26` lava flow timing in the rig.
- **Performance (`spark`):** Measure tick time under a large drifting/split leak, long permeable runs (up to 64 blocks), pressure BFS + Rule E wake-ups, and active fans/nozzles (target `64` updates/tick under `~2 ms`).
- **Rig signs:** Confirm 3–4 line floating signs wrap cleanly at `line_width: 200` without crowding across 2-block gaps.

## Open Design Questions

- **Open pipe backpressure:** With replaceable clouds, an open pipe pointing into a full sealed cloud accumulates unplaced mB indefinitely in memory (lost on restart). Cap and discard excess, or leave uncapped?
- **Condensate edge cases:** (1) Keep `R8` and `R39` as direct block results? (2) Allow the 4 fluid condensates to settle in the Nether via a per-gas flag (currently all settling is off in ultrawarm)? (3) Should `moonwater_condensate` cool `scalding_steam` (`R37`) or flash-boil on lava (`R28`)? (4) Tune densities/yields (`8` for `8`) and vermilion compacting (`1,000 mB` → `1` cinnabar)?
- **Reaction balance:** (1) `R20` rolls on both `argent` and `reek` updates (~44% vs `R11`, not 25%) — keep or restrict to `argent`? (2) Thin firedamp cells (`2`–`3` layers) flash too weakly to chain neighbours — keep or always prime neighbours? (3) Keep lava-under-packed-ice reflux loop (`R1`/`R28`) and `R37` cooling in the Nether? (4) `R31` keeps ticking full-grown BWG oddion crops in light (`isValidBonemealTarget` stays true until hatching) — accept or special-case?
- **Fans & gear tuning:** Slow nozzle minimum (`1` layer/step = `10.4`–`11.4 mB/t` at 1–22 RPM), nozzle `256`-cell search radius, overlapping fan currents, whether held gas should drift, whether putting on the Beaked Mask should clear existing effects, Safety Lamp detection box (`3×3×5`) and `custom_model_data: 0` strict-match quirk, and quest recipes for the Beaked Mask and Safety Lamp.
- **Collector & fire wake:** Keep shared tank for cloud + ice rime intake? Should placing fire beside dormant hydrogen wake it immediately?

## Sources

- Live `server_scripts/faetouched_gases.js`, `prototypes/gases/tests/control-par.js`, and [gases-legacy.md](../../archive/systems/gases-legacy.md).
