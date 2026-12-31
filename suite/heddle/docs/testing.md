---
title: "Heddle Testing & Verification"
summary: "JUnit tests, build rule mutants, bare-server rows, the pack's test world, the /heddle test switch, and what only a real game shows."
kind: guide
status: active
updated: 2026-12-31
covers:
  - suite/heddle/src/test/java/**
  - suite/heddle/testing/**
depends_on:
  - suite/heddle/docs/architecture.md
---

# Heddle Testing & Verification

Four layers run by themselves (sections 1 to 3); what is drawn, clicked and heard shows only in a real game (section 5).

## 1. Plain JUnit Suite (`src/test/java`)

Run with `./suite/gradlew -p suite :heddle:test` or `node tools/suite.js check`. The test classes cover every pure subsystem without starting Minecraft:

- **Rules & registries:** Context subjects, random seeds, vanilla predicates/loot bridge, late binding, reserved keys, `answersOnClient` default safety, mergers with rational remainders, `DataFormat`.
- **Services & arbitration:** `Activities` exclusivity/priorities/player clock, `InputClaims` band resolution, `PlayerData`, `Targets` flood fills and unloaded-chunk safety, `ZoneWatches` disturbance causes and non-chunk-loading reads, `ChunkHolds` line, caps, clocks and save (`HoldBookTest`) and which chunks they keep (`HoldPlanTest`), clocks and curves (`TimeCurveTest`), stacks in a stack (`PartWalkTest`), `Describers`, `Worn`.
- **Timed input & calibration:** `BeatClockTest`, `BeatCueTest`, `BeatLedgerTest`, `TimingReadoutTest`, `CalibrationTest`.
- **Scenes, picking & carving:** Scene size caps, props/drawings/darken-grain layer sorting, pick ray hit tests (`Boxes`, `Cells`, `Faces`), `CellGrid` snapshot/change codecs, `CellReplay` validation, `CellShapes` exact collision, `CarveCubeTest` (cubes and whole planes), `FaceOutline` edge visibility, and the first start of each settings file (`ClientConfigTest`, `ServerConfigTest`). `SceneFrontTest`: which scenes and props are in front, what is written when, and when a broken frame stops them. `SceneTintTest`: a look changed while shown, the tints' picture, and the order of see-through faces.

All JUnit tests run in `build/test-run` and avoid triggering `BuiltInRegistries` bootstrap (pass registry types via injected functions and use translation keys rather than rich hover-event JSON components).

## 2. Suite Build Rules & Mutants

- `node tools/suite.js check` verifies bytecode isolation (Rule 1 public `api` surface, Rule 2 zero cross-mod leaks, Rule 3 zero pack namespace leaks, Rule 4 server safety and `compat/<mod>/` fences, Rule 6 language keys, Rule 7 embedded schemas and typings in `META-INF/heddle/`, Rule 8 world-fault coverage).
- `node tools/suite.js mutants` builds deliberate single-rule breaches and requires `check` to reject every one.
- `node tools/suite-schemas.js` validates `suite/heddle/schemas/` (`rule.schema.json`, `effect.schema.json`), doc JSON examples, and negative fixtures.
- `node tools/suite-typings.js` verifies `suite/heddle/typings/heddle.d.ts` against Java signatures and TypeScript compilation.

## 3. Bare Dedicated Server & Rule 8 World Faults

- `node tools/suite.js server --bare` boots NeoForge with Heddle alone (verifying zero client-class loading and optional KubeJS/Photon/GeckoLib/Curios absence).
- `suite/heddle/testing/behaviours.json`, `world.json`, and `world-faults.json` define server-tick watched rows (chunk holds, clocks, held strokes and more) paired with code faults verified by `node tools/suite.js world-faults --mod heddle`.
- The row `clocks` runs both clocks on a real server, with the day at half speed (NeoForge's `setDayTimePerTick`, which mods that bend the day use too), a night slept through and a day set back. Its answer says how far the day ran in 200 ticks. Where a mod has set a speed of its own, the row leaves that alone.
- The row `stroke-crossing` holds a stroke while its player crosses into another dimension: the handler must hear one cancel. From the console a stand-in player crosses the game's own way. Run as a player (`execute as <player> run heddle test row stroke-crossing`), it waits a minute for that player to cross by any means but the End's credits, and judges at the first tick after the crossing, so it also tells whether a mod's own crossing posts NeoForge's `PlayerChangedDimensionEvent`, on which Heddle relies. A crossing that posts none answers `FAIL the stroke is still held after the crossing`.
- The row `stroke-refused` lets a stand-in player go of a held stroke with a time the server refuses: the handler must hear one cancel all the same (0.26.2).
- The row `stroke-late` hands the server a stroke of three seconds in one moment, as after a hitch: its handler must hear all of it (0.26.3).
- The chunk holds' restart test needs a second start on the same world: `hold-restart-before` ends `world.json`, and `world-again.json` holds `hold-restart-after`. Run both with `node tools/headless-test.js run --bare --jvm-prop heddle.test=true --extra-mod <heddle jar> --commands suite/heddle/testing/world.json --then suite/heddle/testing/world-again.json`. Neither has a mark or a world fault, since the fault run starts each world once. To try them, break one of these by hand, each of which must make `hold-restart-after` fail: the ticket check that throws the saved tickets away (`ChunkHoldsImpl`), the drop of a hold nobody asked for again (`ChunkHoldsImpl`), the read of `held` (`HoldBook`), and `HoldFile.setDirty`. No server test covers a dimension that goes or comes while the server runs or is gone at its start, a level at rest, a second world opened in the same game, that a place hears it is frozen before its chunks go, or that a change is saved while no hold is running (while one runs, its clock has the file saved every time).

**The pack's test world** holds the tests that need scripts, stand-in players or the full pack: carving and its collision (H25), a zone's watch (H22, H23), timed input (H16, H21), tool actions and the arbiter (H14), the unused right-click (H15), claims (H24), guards and unbreakable blocks (H19, H20), scripts (H2, H17) and a machine recipe that asks a rule (H27). They are in `minecraft/kubejs/server_scripts/test_world/tests/`, each file's head says what its rows prove, and most say "skipped" without the switch:

```bash
node tools/headless-test.js run --test-world H25 --jvm-prop heddle.test=true
```

## 4. In-Game Test Switch

Enable Heddle's built-in test commands, test workpiece block, and test guards via:
- JVM property `-Dheddle.test=true`, or
- Operator command `/heddle test on|off` (writes git-ignored `local/heddle-test.json` for the next launch; fake-player test activities need the JVM property or `debug.allow_fake_players` in the server config).

Under the switch, `/heddle test draw` and `/heddle test chip` run on the client, for anybody; `/heddle test scene`, `carve` and `timed` run on the server and need an operator. `/heddle look` and `/heddle timing` are always there, without the switch.

- **Single player only.** The switch registers a block and synced player data at launch, so a client that has it on differs from a server that hasn't. An old note says joining then fails; nobody has tried it.
- **`/heddle test carve block` belongs in a throwaway world.** Without the switch the block is gone from the save; with it again it can come back invisible, solid and unknown to `carve clear`: break it.

## 5. What No Test Shows

A headless server has no client: its rows hand the server the reports a client would send, so nothing drawn, clicked or heard is proved by them. After a change there, look in a real game with the switch on:

- **Beat:** `/heddle test timed start`, pickaxe in hand, at stone. A press on the beat hits and nothing mines; dirt beside it mines as always; pausing the game keeps the beat in step; it starts again after a death or a portal.
- **HUD row:** `/heddle test draw hud on`. It sits above the crosshair, clear of the attack indicator, at every GUI scale; F1 and F3 hide it.
- **Unused right-click:** the log has one line for each report. A chest, a torch that can be placed and a shield report nothing; a held button reports once.
- **Scenes:** `/heddle test draw here`, `entity` and `trace`. Props sit on the face and are lit like it, a pick mines nothing, everything rides a moving entity, the stroke follows the crosshair.
- **Carving:** `/heddle test carve here log`. The outline shows what a chip will take, the guide shows through its own wood only.
- **Tint:** `/heddle test draw front tint`, `front tint half`, `front tint usual` and `geo tint`, each with a shader pack and without. All props of the ring are blue, also the grey apple, which shows its sheet through itself.
- **Outlines and darkening:** `/heddle test draw faces` and `dark`. Only the front edges show, none over a spike or a ribbon; darkened rock keeps its texture.
- **Two players:** `/heddle test scene here` on a server. The second sees the same scene, and chat names who picked.
