---
title: "Stint Testing & Verification"
summary: "Plain JUnit tests, stint mutants, Rule 8 world-fault rows, schema and typing checks, bare-server runs, and /stint test."
kind: guide
status: active
updated: 2026-12-25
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

Run with `./suite/gradlew -p suite :stint:test` or `node tools/suite.js check`. Seventy-two test classes verify:

- **Core library & persistence:** Target/sequence readers (`StintLoaderTest`: a file that is not JSON is refused by name), builder's floor validation, `stint_records.dat` serialization & forward-version freeze, sync summary size caps (`≤ 8 KiB`), world clock deadlines, input draw/return, held-zone failure rules, whether a stint begins at all (`BeginsTest`, `DrawnTest`), what a failed step says (`FailWordsTest`), which target file a workpiece goes by (`CraftReadTest`), and live-session `ActBucketsTest`.
- **Vein mechanics:** `BeatAndDriveTest`, `RecallTest`, `SetPropsTest`, `ChiselTest` (click radius, progressive spread, cut grain), `ClockTest`, `FinishReadTest` (lit-web block-by-block completion), sphere layout & web wrapping.
- **Carving, tracing & patterns:** `CarveDataTest`, `CarvingTest`, `CarvedIdentityTest`, `CarveDragPredictTest`, `CarveSweepTest` (walking drag face-skip regression), `CarveShownAndLoadTest`, `TraceStrokeTest`, `TraceAgainTest` (a trace taken up again), `StrokeTest` (a trace of one stroke), `OptionalTraceTest`, `EditorInputTest` (box/push-pull/undo), `PortalFrameTest` (a portal's view of another dimension changes no stroke), `WorkWordsTest` and `WordPlaceTest` (which words stand beside the work, and where), `NextTest` (what clients are told a right-click does), `TurnTest` and `ReplayTest` (a recorded carving played at a turned piece), and `SceneRegistrationTest` (source check ensuring every client scene Stint renders is registered).

A plain test that starts the registries (`Bootstrap.bootStrap()`) gives the game an empty mod list first, `LoadingModList.of(...)`, or `FeatureFlagLoader` fails for want of one (`PortalFrameTest`).

- `RecountTest`: what a player is told after a change of dimension (`0.16.1`). That the chunks are counted rightly beside Immersive Portals shows only in a client that walks through a portal beside a running stint.

## 2. Mutants, Schemas, Typings & Rule 8 World Faults

- `node tools/stint-mutants.js` runs targeted rule mutants across Stint's step mechanics (0.2–0.11 features) and confirms unit tests catch each breach.
- `node tools/suite.js check` verifies public library API isolation (`dev.acemagex.stint.api`), Heddle dependency range, server safety, embedded `META-INF/stint/schemas/` + `typings/stint.d.ts`, and Rule 8 coverage.
- `node tools/suite-schemas.js` validates `target.schema.json`, `sequence.schema.json`, and `pattern.schema.json` against every marked JSON block in `suite/stint/docs/`.
- `node tools/suite-typings.js` verifies `suite/stint/typings/stint.d.ts` against Java KubeJS bindings.
- `node tools/suite.js world-faults --mod stint` runs the rows of `suite/stint/testing/world.json` and `world-live.json`, then the planted faults of `world-faults.json` (marks: `behaviours.json`), on bare servers, proving every marked world behaviour is watched over ticks and caught when faulted.
- **Two row lists, for speed:** a fault's server runs its list from the top down to the fault's own row. The 36 `live-` rows take about 6 minutes, nearly all of it waiting; the 81 others about 2 (measured on GitHub, 2026-12-25). So the `live-` rows stand in `world-live.json`, and a new row that waits long belongs there too. A fault names that list with `"commands": "world-live.json"`; `node tools/suite-rows.js stint` runs `world.json` alone, and `--list world-live.json` the other. A fault no longer shows whether a row of the other list breaks first.

## 3. Bare Server & Test Switch

- `node tools/suite.js server --bare` boots NeoForge with Heddle and Stint alone (no KubeJS or Qualia).
- Stint follows Heddle's test switch (`Boolean.getBoolean("stint.test") || TestSwitch.on()`), enabling `/stint test carve`, `/stint test pattern`, and `/stint client` inspection commands. `/stint client` lists the records this client was sent and, since 0.22.0, says which words stand beside the work in the crosshair, so a run with no one watching can check them.
