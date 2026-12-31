---
title: "Cantrip Testing & Verification"
summary: "Plain JUnit oracle and random-loadout tests, cantrip mutants, Rule 8 world faults, schema validation, and -Dcantrip.test=true."
kind: guide
status: active
updated: 2026-12-31
covers:
  - suite/cantrip/src/test/java/**
  - suite/cantrip/testing/**
  - tools/cantrip-mutants.js
depends_on:
  - suite/cantrip/docs/architecture.md
---

# Cantrip Testing & Verification

Cantrip's pure rules engine, enemy break system, playable casting core, and LDLib2 workstation are verified across five layers.

## 1. Plain JUnit & Balance Oracle Suite (`src/test/java`)

Run with `./suite/gradlew -p suite :cantrip:test` or `node tools/suite.js check`. Its test classes verify:

- **Data loaders & forms:** `DataReaderTest`, `DefinitionsLoaderTest` (a file that is not JSON), `EnemyDataTest`, `LookTest` (whose sound and effect a spell shows), `FormsTest`, `CodexTest` (all 21 data kinds, transitive refusal on broken references).
- **What a pack writes & what a player reads:** `MakeSettingsTest` (the settings of the five making outcomes), `PagesTest` (what a recipe viewer's page says, and that no cut is named to who has not learned it), `EmiPluginFirstLoadTest`, `LangTest` (every text the code asks for is in `en_us.json`), `CantripConfigTest` and `ClientConfigTest` (the first start of each settings file).
- **Rules engine & enemy rules:** `EngineRulesTest`, `EnemyRulesTest`, `PlayableRulesTest`, `HeldSpellTest`, `HeldCountTest`, `HandCountTest`, `BoltLeadTest` (a bolt drawn at the press and the server's that comes after it), `KeepingTest`, `LandedTest` (whom a landing is shown on), `ShownTest` (which resistance displays run, and when), `KeptPressesTest`.
- **Balance & ceiling verification:** `SliceFiguresTest` and `RandomLoadoutTest` simulate 2,000+ seeded staves over the built-in vertical slice and enforce deterministic oracle outputs, runaway ceilings, CC clarity limits, and 10 negative controls (see [slice-and-roadmap.md](slice-and-roadmap.md)).
- **A setting that is read and never used gives no error:** a free cast's `from` and `at_target` stood in the reader, the schema and the docs, and changed nothing, for no test asked. Every key gets a test in which another value makes something else happen.

## 2. Mutants, Schemas & Balance Audits

- `node tools/cantrip-mutants.js` runs rule-engine mutants and confirms JUnit tests catch every breach.
- `node tools/suite-schemas.js` validates all Cantrip schemas (`suite/cantrip/schemas/`; `pieces.schema.json` lists the pieces, their settings and the stats, and is no kind of file), every marked JSON block across `suite/cantrip/docs/*.md`, and negative fixtures.
- `SchemasMatchTheCodeTest` holds the schemas to the loader: every key of a file, and the pieces, stats, events and reasons. The limits of numbers are the next line's.
- `EditorVerdictsTest`, `EditorStavesTest` and `EditorFilesTest` read what the visualizer's Magic editor recorded in `src/test/resources/editor/`: which of thousands of altered files of every kind Cantrip refuses (each limit of a schema and just past it, and a number past them all where the schema has none), what 86 staves come to, and the files a spell, a gem and a staff made in the editor are. After a change to a rule, run `node visualizer/src/magic-editor/record.ts` ([its README](../../../visualizer/src/magic-editor/README.md)), then these tests. In a schema, a limit on the plain number of a setting that also takes a Heddle quantity needs `"type": "object"` beside the quantity's `$ref`: a quantity may be a bare number, so the limit is else never met.
- `node tools/suite.js staves [--data <folder>]` runs Cantrip's random-loadout balance audit over any pack's datapack folder and lists outlier staves worst-first.

## 3. Bare Dedicated Server & Rule 8 World Faults

- `node tools/suite.js server --bare` boots NeoForge with Heddle, Helve, LDLib2, Photon and Cantrip alone (confirming LDLib2 client screens never load server-side). Add `--extra-mod <Jade's jar>` to load its plugin too.
- `suite/cantrip/testing/` (`behaviours.json`, `world.json`, `world-again.json`, `world-curios.json`, `world-instinct.json`, `world-faults.json`) drives bare-server rows watched over ticks; verify with `node tools/suite.js world-faults --mod cantrip`. It runs `world-instinct.json` with Instinct's jar beside Cantrip's (`with` in `world-faults.json`), and `world.json` without it. Two files it leaves out:
  - `node tools/suite-rows.js cantrip` runs `world.json`, then `world-again.json` after a restart.
  - `node tools/suite-rows.js cantrip --with curios --list world-curios.json` runs the worn curios.

## 4. Built-In Test Slice Switch

Passing `-Dcantrip.test=true` loads Cantrip's built-in placeholder datapack (`data/cantrip_test/`) containing spells `S1`–`S9`, glyphs `L1`–`L6`, frames `F1`–`F2`, woods `W1`–`W2`, enchantments `N1`–`N3`, curios, and test enemies `E1`–`E4`. A second one, `cantrip_rows/`, holds what only the server's rows need. Without the switch, Cantrip loads only pack-supplied data.

## 5. In The Pack's Test World

`node tools/headless-test.js run --test-world C1,C2,C3,C4 --jvm-prop cantrip.standin=true` works the pack's own parts with a stand-in player: `C1` the pens and both ready staves, `C2` the station, held spells and curios, `C3` one staff from a log to a cast, `C4` the whole way from a standing tree, by the messages a player's client sends. Without the property all four say "skipped". Never pass `cantrip.test=true` there: the test slice and the pack's copy of it would claim the same gems. `C2` and `C3` work the old workstation, so they need new steps once the pack gives it up.
