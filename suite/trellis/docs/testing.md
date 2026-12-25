---
title: "Trellis Testing & Verification"
summary: "Plain JUnit tests, rule mutants, architecture boundary check, Rule 8 world faults, schema validation, and -Dtrellis.test=true."
kind: guide
status: active
updated: 2026-12-24
covers:
  - suite/trellis/src/test/java/**
  - suite/trellis/testing/**
  - tools/trellis-mutants.js
depends_on:
  - suite/trellis/docs/architecture.md
---

# Trellis Testing & Verification

Trellis isolates its pure rules from Minecraft and Stint so gameplay logic, Stint wiring, and world pest behaviour are each verified independently.

## 1. Plain JUnit Suite (`src/test/java`)

Run with `./suite/gradlew -p suite :trellis:test` or `node tools/suite.js check`. The test classes verify:

- **Pure rules (`core.rules`):** `GeneratorTest`, `BeginTest`, `ActsTest`, `TickTest`, `CheckpointTest`, `ScriptedTest` (full multi-round garden simulations, watering/wilting, crossbreeding, pests/weeds, party unlocks).
- **A pack's own garden data (`PackDataTest`):** the pack folder that `build.gradle` names: every file in a folder the garden reads, and read with no refusal and no warning; for every tier a crossbreed no lower tier can make, by trying every four seeds through the tier's rounds; and a prompt scripted player winning each tier on 20 boards, with one of those crossbreeds in its plan, 18 or more in time and the median within 60% of the timer. Without that folder it is skipped, and the build says so and where the folder belongs; the mod needs none of it to build or run. A game started with `-Dtrellis.test=true` loads the test data's tiers and settings over the pack's: look at the pack's own numbers without it.
- **Data & world rules:** `ReadersTest` (all 6 data kinds), `WorldRulesTest` (staking verdicts and fist-only pest damage filter).
- **What a player is told (`core.world`):** `SeedTest` (the seed book over the wire, a seed's lines, a species' name).
- **What a player sees (`client`):** `LooksTest` (which model each plant and weed is drawn with; every block state has a model file whose textures exist; every placeholder is a model the game reads, its parents and textures with it; no two of 32 fully grown species, nor two of eight weeds, look alike). How `TileModels` bakes, colours and redraws them has no automatic test. `HudRowTest` says what the row shows for a given view, and `TileEffectTest` in `core.world` which change of a tile makes which burst.
- **Recorded cases (`PreviewGardensTest`, `PreviewReadersTest`, `PreviewLooksTest`):** whole gardens, loads and looks with what the mod makes of them, in `src/test/resources/preview/`. The pack's plant editor plays the same cases in a browser, so a changed rule shows on both sides. After a change that is meant, `-PtrellisRecord` writes the new answers; a case with `since` waits for that version. `PreviewReadersTest` also loads files which that editor saved (`editor.json`).
- **Stint wiring & boundary:** `WiringTest` (Stint `0.9.0` `LiveMechanic` integration, checkpoint serialization, party acts) and `ArchitectureTest` (bytecode check enforcing that only `dev.acemagex.trellis.wiring` references `dev.acemagex.stint.api`).

## 2. Rule Mutants, Schemas & Rule 8 World Faults

- `node tools/trellis-mutants.js` runs every rule mutant listed in it and asserts the JUnit suite catches each; `--only <name prefix>` runs some.
- `node tools/suite.js check` verifies bytecode isolation, Heddle + Stint dependency ranges, server safety, embedded `META-INF/trellis/schemas/`, and Rule 8 marks.
- `node tools/suite-schemas.js` validates all 6 schemas (`species`, `pairs`, `pest`, `weed`, `tier`, `settings`) against doc examples in [data-formats.md](data-formats.md) and negative fixtures.
- `node tools/suite.js world-faults --mod trellis` runs `suite/trellis/testing/` (`behaviours.json`, `garden-rows.json`, `host-commands.json`, `world-faults.json`) on a bare server, watching pest movement (`swarm`, `flee`, `flying`, `burrowing`, `speed`), `settings.party`, tier `timer`, and live-session behaviours over ticks and verifying every injected fault is caught.
- **The order of the rows counts:** a run stops at the first row that fails, and a fault proves only the row that catches it. `garden-pace` therefore stands before every row that needs a pest to arrive in time, and counts the ways a pest sets out on, not its reports.
- **A block changed with neighbour updates ends the garden inside `setBlock`:** Heddle's watch hears of it before the game updates the shapes beside the block, so a plant above falls by its own rule. What the garden's end itself clears away shows only when the change goes unheard, as in the second garden of `garden-changed` (flag `2`, while the garden isn't read).

## 3. Bare Dedicated Server & Test Switch

- `node tools/suite.js server --bare` boots NeoForge with Heddle, Stint, and Trellis alone.
- Passing `-Dtrellis.test=true` loads the built-in placeholder datasets (`data/trellis_test/` and fast-growth `data/trellis_test_quick/`) and enables `/trellis test begin|tick|end|restart` on the standalone `WorldHost`.
- **Client checks deferred to Segment 10+:** The radial menu, the seed picker and the begin screen.
