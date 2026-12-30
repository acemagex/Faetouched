---
title: "Lode Testing & Verification"
summary: "Plain JUnit tests, JSON Schema checks, bare-server runs, Rule 8 world-fault checks, and -Dlode.test=true."
kind: guide
status: active
updated: 2026-12-30
covers:
  - suite/lode/src/test/java/**
  - suite/lode/testing/**
depends_on:
  - suite/lode/docs/architecture.md
---

# Lode Testing & Verification

Lode is verified across plain JUnit tests, schema checks, bare-server runs, and Rule 8 world-fault tests.

## 1. Plain JUnit Suite (`src/test/java`)

Run with `./suite/gradlew -p suite :lode:test` or `node tools/suite.js check`. The classes cover:

- `VeinFileTest` — Datapack JSON parsing, range validation, and refusal of unknown keys.
- `PlannerTest` — Deterministic RNG seeding, face-connected growth, cover sealing, cross-chunk spacing margins, and retry limits.
- `ChunkVeinsTest` — `lode:veins` chunk attachment serialization.
- `DowsingTest` — `RodAim` horizontal bearing maths, 4-block target hysteresis, smoothstep gradual closing (`close`), and continuous two-vein distance blending (`blend`).
- `ServerStopTest` — A stopped server is let go of, and the next one starts with none of its ores.

## 2. Schemas, Suite Rules & Rule 8 World Faults

- `node tools/suite.js check` verifies public API isolation (`dev.acemagex.lode.api`), Heddle dependency, server safety, embedded `META-INF/lode/schemas/`, and Rule 8 coverage.
- `node tools/suite-schemas.js` validates `vein.schema.json` and `rod.schema.json` against pack files, marked JSON examples in [data-formats.md](data-formats.md), and negative fixtures.
- `node tools/suite.js world-faults --mod lode` runs all Rule 8 world-fault checks (`suite/lode/testing/world.json` and `world-faults.json`): every `lode:vein` placement key plus the dowsing rod's `veins`, `range`, `over`, `worked`, `close` and `blend`, and two rows without a fault: `lode-rod-cost` (the time of a lookup) and `lode-rod-flow` (the whole path from the item through the server's step, the message and the client's handler to the rods' angles). `lode-rod-blend` checks that no quarter-block step between two veins turns the rods more than 4 degrees.

## 3. Bare Dedicated Server & Test Switch

- `node tools/suite.js server --bare` boots NeoForge with Heddle and Lode alone.
- Passing `-Dlode.test=true` enables Lode's built-in test ore definitions and `/lode test` commands for bare-server rows.

## 4. Generated Veins (the pack's test world, module L)

Only these judge veins in real generated land. The module is off unless its tests are named; run them after a change to the generator, with `node tools/headless-test.js run --tier test --collect-dir <folder>` and:

- `--test-world L1`, alone (about 5 of the 10 minutes a run may take): 2,304 new chunks, every vein's size, cover and distance judged, and each found vein matched with a recorded one. The count can differ by one between two runs of one seed.
- `--test-world L2,L3 --jvm-prop lode.test.failOnce=300,300`: veins still enclosed after their chunks ticked hard, and a chunk whose placement threw finished on its next load. Without the property L3 says "skipped".

The rows are only in the collected `latest.json`. **Two controls must fail:** `--overlay prototypes/lode/overlays/vanilla` without Lode, and `--overlay prototypes/lode/overlays/cover0` with it.
