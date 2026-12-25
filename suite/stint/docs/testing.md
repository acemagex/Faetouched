---
title: "Stint Testing & Verification"
summary: "Plain JUnit tests, stint mutants, Rule 8 world-fault rows, schema and typing checks, bare-server runs, and /stint test."
kind: guide
status: active
updated: 2026-12-20
covers:
  - suite/stint/src/test/java/**
  - suite/stint/testing/**
  - tools/stint-mutants.js
depends_on:
  - suite/stint/docs/architecture.md
---

# Stint Testing & Verification

Stint is verified across JUnit tests, dedicated mechanic mutants, schema/typing validation, bare-server runs, and Rule 8 world-fault checks.

## 1. Plain JUnit Suite (`src/test/java`)

Run with `./suite/gradlew -p suite :stint:test` or `node tools/suite.js check`. Fifty-two test classes verify:

- **Core library & persistence:** Target/sequence readers (`StintLoaderTest`: a file that is not JSON is refused by name), builder's floor validation, `stint_records.dat` serialization & forward-version freeze, sync summary size caps (`≤ 8 KiB`), world clock deadlines, input draw/return, held-zone failure rules, and live-session `ActBucketsTest`.
- **Vein mechanics:** `BeatAndDriveTest`, `RecallTest`, `SetPropsTest`, `ChiselTest` (click radius, progressive spread, cut grain), `ClockTest`, `FinishReadTest` (lit-web block-by-block completion), sphere layout & web wrapping.
- **Carving, tracing & patterns:** `CarveDataTest`, `CarvingTest`, `CarvedIdentityTest`, `CarveDragPredictTest`, `CarveSweepTest` (walking drag face-skip regression), `CarveShownAndLoadTest`, `TraceStrokeTest`, `StrokeTest` (a trace of one stroke), `OptionalTraceTest`, `EditorInputTest` (box/push-pull/undo), `PortalFrameTest` (a portal's view of another dimension changes no stroke), and `SceneRegistrationTest` (source check ensuring every client scene Stint renders is registered).

A plain test that starts the registries (`Bootstrap.bootStrap()`) gives the game an empty mod list first, `LoadingModList.of(...)`, or `FeatureFlagLoader` fails for want of one (`PortalFrameTest`).

- `RecountTest`: what a player is told after a change of dimension (`0.16.3`). That the chunks are counted rightly beside Immersive Portals shows only in a client that walks through a portal beside a running stint.

## 2. Mutants, Schemas, Typings & Rule 8 World Faults

- `node tools/stint-mutants.js` runs targeted rule mutants across Stint's step mechanics (0.2–0.11 features) and confirms unit tests catch each breach.
- `node tools/suite.js check` verifies public library API isolation (`dev.acemagex.stint.api`), Heddle dependency range, server safety, embedded `META-INF/stint/schemas/` + `typings/stint.d.ts`, and Rule 8 coverage.
- `node tools/suite-schemas.js` validates `target.schema.json`, `sequence.schema.json`, and `pattern.schema.json` against every marked JSON block in `suite/stint/docs/`.
- `node tools/suite-typings.js` verifies `suite/stint/typings/stint.d.ts` against Java KubeJS bindings.
- `node tools/suite.js world-faults --mod stint` runs `suite/stint/testing/world.json` and `world-faults.json` (plus `behaviours.json`) on a bare server, proving every marked world behaviour is watched over ticks and caught when faulted.
- **How long a row list takes:** on 2026-12-24 the 84 rows before `piece-place` took about seven minutes and the 18 `piece-` and `craft-` rows after them eight seconds. A fault is judged at its own row, so a set of faults for the late rows is quick on a command list that holds only `place-loaded` and those rows. It no longer shows whether an older row breaks first, as the full list does.

## 3. Bare Server & Test Switch

- `node tools/suite.js server --bare` boots NeoForge with Heddle and Stint alone (no KubeJS or Qualia).
- Stint follows Heddle's test switch (`Boolean.getBoolean("stint.test") || TestSwitch.on()`), enabling `/stint test carve`, `/stint test pattern`, and `/stint client` inspection commands.
