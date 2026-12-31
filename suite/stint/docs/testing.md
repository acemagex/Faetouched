---
title: "Stint Testing & Verification"
summary: "JUnit tests, mutants, world-fault rows, schemas and typings, the pack's test world, bare servers, /stint test, and what only a real game shows."
kind: guide
status: active
updated: 2026-12-30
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

Run with `./suite/gradlew -p suite :stint:test` or `node tools/suite.js check`. Each class's own header says what it holds; the main ones:

- **Core library & persistence:** Target/sequence readers (`StintLoaderTest`: a file that is not JSON is refused by name), builder's floor validation, `stint_records.dat` serialization & forward-version freeze, sync summary size caps (`≤ 8 KiB`), world clock deadlines, input draw/return, held-zone failure rules, whether a stint begins at all (`BeginsTest`, `DrawnTest`), what a failed step says (`FailWordsTest`), which target file a workpiece goes by (`CraftReadTest`), live-session `ActBucketsTest`, and the first start of each settings file (`PatternConfigTest`, `WordsConfigTest`).
- **Vein mechanics:** `VeinRulesTest` and `VeinDataTest` (spikes, their spacing, the web), `Vein08Test` (outer shell, sphere layout, wrapped web), `BeatAndDriveTest`, `RecallRulesTest`, `ChiselTest` (a line cut by clicks), `SpreadTest` (the spreading cut and its grain), `ClockTest`, `FinishReadTest` (the `finish` key read or refused), `PopOrderTest` and `WebLightTest` (the finish, block by block), `EarTest` and `SoundTest`.
- **Carving, tracing & patterns:** `CarveDataTest`, `CarvingTest`, `CarvedIdentityTest`, `CarveDragPredictTest`, `CarveSweepTest` (walking drag face-skip regression), `CarveShownAndLoadTest`, `TraceStrokeTest`, `TraceAgainTest` (a trace taken up again), `StrokeTest` (a trace of one stroke), `OptionalTraceTest`, `EditorInputTest` (box/push-pull/undo), `PortalFrameTest` (a portal's view of another dimension changes no stroke), `WorkWordsTest` and `WordPlaceTest` (which words stand beside the work, and where), `NextTest` (what clients are told a right-click does), `TurnTest` and `ReplayTest` (a recorded carving played at a turned piece), and `SceneRegistrationTest` (source check ensuring every client scene Stint renders is registered).

A plain test that starts the registries (`Bootstrap.bootStrap()`) gives the game an empty mod list first, `LoadingModList.of(...)`, or `FeatureFlagLoader` fails for want of one (`PortalFrameTest`).

- `RecountTest`: what a player is told after a change of dimension (`0.16.1`). That the chunks are counted rightly beside Immersive Portals shows only in a client that walks through a portal beside a running stint.

## 2. Mutants, Schemas, Typings & Rule 8 World Faults

- `node tools/stint-mutants.js` runs targeted rule mutants across Stint's step mechanics and confirms unit tests catch each breach.
- `node tools/suite.js check` verifies public library API isolation (`dev.acemagex.stint.api`), Heddle dependency range, server safety, embedded `META-INF/stint/schemas/` + `typings/stint.d.ts`, and Rule 8 coverage.
- `node tools/suite-schemas.js` validates `target.schema.json`, `sequence.schema.json`, and `pattern.schema.json` against every marked JSON block in `suite/stint/docs/`.
- `node tools/suite-typings.js` verifies `suite/stint/typings/stint.d.ts` against Java KubeJS bindings.
- `node tools/suite.js world-faults --mod stint` runs the rows of `suite/stint/testing/world.json` and `world-live.json`, then the planted faults of `world-faults.json` (marks: `behaviours.json`), on bare servers, proving every marked world behaviour is watched over ticks and caught when faulted.
- **Recorded work:** `act-log`, `act-replay`, `act-refused` and `act-resume` record a carving and play it at a turned piece, at one that differs, and across a restart ([acts and replay](acts-and-replay.md)).
- **Golems** have a list of their own, `golems.json` ([their page](golems.md#commands-and-tests)).
- **Two row lists, for speed:** a fault's server runs its list from the top down to the fault's own row. The 36 `live-` rows take about 6 minutes, nearly all of it waiting; the 81 others about 2 (measured on GitHub, 2026-12-25). So the `live-` rows stand in `world-live.json`, and a new row that waits long belongs there too. A fault names that list with `"commands": "world-live.json"`; `node tools/suite-rows.js stint` runs `world.json` alone, and `--list world-live.json` the other. A fault no longer shows whether a row of the other list breaks first.

## 3. The Pack's Test World, Bare Servers & Test Switch

- **In the full pack** the modules T (the core) and V (the vein) run with both switches; without them every row says "skipped":

  ```bash
  node tools/headless-test.js run --flat --test-world T,V --jvm-prop stint.test=true --jvm-prop heddle.test=true
  ```

  U1, U2 and U3 (restarts, 5,000 records saved) change the whole server, so run each alone, by name. T8 with `--drop-mod qualia` checks the plain yield.
- `node tools/suite.js server --bare` starts bare servers one after another: every suite jar together, Heddle alone, then each mod with only what it requires, so one of them is Heddle and Stint alone.
- Stint follows Heddle's test switch (`Boolean.getBoolean("stint.test") || TestSwitch.on()`), enabling `/stint test ...` (`carve`, `pattern`, `row` and more). `/stint inspect` tells an operator what a record holds, but for a sequence's clock. `/stint client` needs no switch and no permission: it lists the records this client was sent and, since 0.22.0, says which words stand beside the work in the crosshair, so a run with no one watching can check them.

## 4. What No Test Shows

No row runs Stint's client: they hand the server the report a client would send. What is drawn, how the client judges a press and which click a drawn thing takes show only in a real game, so look there after a change to them (`/vein` sets up a vein in the pack, `/stint test carve` a workpiece, a block shape and a wall to trace):

- **Spikes:** the ghost follows the aim and is dimmer where a spike would stand too close; a right-click on the vein always sets or takes back a spike, whatever is in the hand.
- **Chisel and finish:** the dark runs out from the click both ways, no pale line is left where it is cut, nothing flickers as you walk; the light runs round and stays, then the blocks go in its order.
- **Carving:** hold attack and walk past the wood with the mouse still: the groove is one cell deep.
- **Tracing:** the drawn line follows the crosshair and stays when the button comes up.
- **Two players:** the second sees every prop, cut and light at the same moment, and no ghost; walking out of view and back loses nothing; when the first leaves, the second goes on with the same work.
