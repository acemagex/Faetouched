# Phase 2b numbers, 2026-12-10: the analyst's check of Stint's numbers

A `model-router:analyst` (read-only) checked the first draft of the numbers in [Stint's contract](../../knowledge/apis/suite-stint.md), "The numbers" (B-132). Every figure is computed in [`prototypes/stint/numbers.js`](../../prototypes/stint/numbers.js), the analyst's own script, kept so the figures can be repeated: `node prototypes/stint/numbers.js` gives the page's values (fair's bonus 0.12); `node prototypes/stint/numbers.js 0.10` gives the first draft's. Nothing was played.

## What was read

- Heddle 0.8.0: `BeatLedger` (the hit bucket, `refill`, the "beyond the next beat" refusal), `PlayerClock` (the player's clock as an offset over game time), `BeatClock` and `TimedClient` (the client's beat on `System.nanoTime`), `Builtins.randomBetween`, `ServerConfig` (`result_grace_ticks` 20), and the pages `timed-input.md`, `actions.md`, `activities.md`.
- Qualia 0.9.0: `LevelsShape.fromScore` and `Landing.SNAP` (a score meets a threshold with a margin of 1e-9).
- Vanilla 1.21.1: the copper ore loot table (2 to 5 raw copper, `ore_drops` Fortune) and `ApplyBonusCount$OreDrops.calculateNewCount`, from the client jar. `reference/vanilla/` does not exist in the main folder, so the jar was read directly.
- Create 6.0.10 (`node tools/jar.js`): crushing copper ore gives 5 crushed raw copper plus a 25% chance of one more (deepslate copper ore 7 plus 25%); crushing raw copper gives 1 crushed raw copper plus a 75% chance of an experience nugget; washing crushed raw copper gives 9 copper nuggets.
- The pack's recipe export of 2026-12-10 (`minecraft/local/visualizer/recipes/` in the main folder): every recipe taking raw copper, copper ore or a tag holding them. It found BetterEnd 21.0.40's `betterend:additional_copper` (`bclib:alloying`): 2 of `#betterend:alloying_copper` (raw copper, copper ore, deepslate copper ore) give 3 copper ingots.
- The market proposal (`knowledge/proposals/stock-demand-market.md`, Finding 1 and the options table) and Knack's tick formula (`knowledge/apis/suite-knack.md`).

## What it found

**Held:** the beat counts (n = clamp(s + 4, 12, 60) at 10 ticks a beat); the hit bucket (`burst` 3 covers the most hits that can arrive bunched); Cut's thresholds and the exact boundaries (Qualia's margin lands them on the higher step); copper's yield (3.5 raw per block, 4.67, 6.13, 7.7 with Fortune I to III); Richness uniform over 0 to 100; every worked example of the draft.

**Corrected in the contract:**

1. Fair's bonus of 0.10 added nothing over rough at 12 of the 101 Richness values (0, 1, 2, 23, 24, 45, 46, 67, 68, 89, 90, 91): 0.9 of a nugget is floored away. At 0.12 it always adds at least one nugget; clean is unchanged.
2. The price helper must use the floored multiplier, 1 + e/9: the unfloored one paid up to 0.11 of a base more for selling raw than for smelting (0.054 on average).
3. Ten veins at fair give about 645 ingots (587 rough, 708 clean), not 653: a floored formula does not average through its mean Richness.
4. Silk Touch giving ordinary copper ore would open Create's crushing at 5.25 ingots a block, which beats the graded smelter for a player without Fortune on 100% of rough veins, 87% of fair (91% with the draft's 0.10) and 61% of clean ones.
5. BetterEnd's End Stone Smelter gives 1.5 ingots per raw copper and beats the grade whenever the smelter's multiplier is under 1.5 (inferred: that a graded stack matches its tag ingredient).
6. The harvest could lower the count: `breakBlock` refuses members out of reach (5.5 blocks) and, once a tool breaks partway, the rest as "not the right tool". Fix: `anyDistance()` and a durability check for every member first.
7. A session touched only on presses could time out on a no-skill run; touch it every beat.
8. **Lag (a model of the code, not seen):** the server refuses a hit for a beat beyond the next one counted on the player's game-time clock, while the client counts real time, with nothing to bring them back in step. With 50 ms of delay each way and presses two ticks early, a server holding 19.5 ticks a second refuses 20 of a 60-beat run; at 19, up to 4 of 24 and 40 of 60; at 18, 2 of 12, 8 of 18, 14 of 24 and 50 of 60. So a perfect player on an 18-beat vein at 18 ticks a second gets at most 10 hits.
9. The precision alternative (a hit scoring 1 − 0.5 × |offset| / window) does not fit thresholds 0.6 and 0.9: every beat hit with presses spread evenly scores 0.75; clean would need the average offset within 20 ms.
10. A stint's pace ignores tool speed: ten 18-beat veins are 90 seconds of beats, in which hand-mining copper ore gives about 300 ingots with an iron pickaxe, 350 with diamond, 700 with diamond and Efficiency V (speed inferred), 790 with Tempo striking; the veins give about 645 at fair. Veins of 5 blocks or fewer are slower per block than an iron pickaxe on loose ore.

## What it left open

The lag finding (to see with `/tick rate`); vein sizes (worldgen not written); whether BCLib's alloying and vanilla furnaces match graded stacks (expected, by Qualia's central claim); recipe types the export does not hold; copper ore's hardness and Efficiency V's speed as vanilla values not reread.

## In game, when there is something to try

`/tick rate 19` and `/tick rate 18` with a perfect counted beat of 18 and 60; Silk Touch on a vein block; graded raw copper in the End Stone Smelter and a furnace; a harvest with part of the vein out of reach, a nearly broken tool and a full inventory; the smelter at Richness 0, 23 and 89 at fair; Fortune III's average over a large vein.
