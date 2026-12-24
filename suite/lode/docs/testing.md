---
title: "Lode Testing & Verification"
summary: "Plain JUnit tests, JSON Schema checks, bare-server runs, Rule 8 world-fault checks, and -Dlode.test=true."
kind: guide
status: active
updated: 2026-12-24
covers:
  - suite/lode/src/test/java/**
  - suite/lode/testing/**
depends_on:
  - suite/lode/docs/architecture.md
---

# Lode Testing & Verification

Lode is verified across plain JUnit tests, schema checks, bare-server runs, and Rule 8 world-fault tests.

## 1. Plain JUnit Suite (`src/test/java`)

Run with `./suite/gradlew -p suite :lode:test` or `node tools/suite.js check`. Four test classes cover:

- `VeinFileTest` — Datapack JSON parsing, range validation, and refusal of unknown keys.
- `PlannerTest` — Deterministic RNG seeding, face-connected growth, cover sealing, cross-chunk spacing margins, and retry limits.
- `ChunkVeinsTest` — `lode:veins` chunk attachment serialization.
- `DowsingTest` — `RodAim` horizontal bearing maths, 4-block target hysteresis, smoothstep gradual closing (`close`), and continuous two-vein distance blending (`blend`).

## 2. Schemas, Suite Rules & Rule 8 World Faults

- `node tools/suite.js check` verifies public API isolation (`dev.acemagex.lode.api`), Heddle dependency, server safety, embedded `META-INF/lode/schemas/`, and Rule 8 coverage.
- `node tools/suite-schemas.js` validates `vein.schema.json` and `rod.schema.json` against pack files, marked JSON examples in [data-formats.md](data-formats.md), and negative fixtures.
- `node tools/suite.js world-faults --mod lode` runs all Rule 8 world-fault checks (`suite/lode/testing/world.json` and `world-faults.json`): every `lode:vein` placement key plus the dowsing rod's `veins`, `range`, `over`, `worked`, `close` and `blend`, and two rows without a fault, `lode-rod-cost` and `lode-rod-flow` (verifying no step exceeds 4 degrees across quarter-block walks between two veins).

## 3. Bare Dedicated Server & Test Switch

- `node tools/suite.js server --bare` boots NeoForge with Heddle and Lode alone.
- Passing `-Dlode.test=true` enables Lode's built-in test ore definitions and `/lode test` commands for bare-server rows.
