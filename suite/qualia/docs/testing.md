---
title: "Qualia Testing & Verification"
summary: "Plain JUnit test suite, build rule and mixin checks, JSON Schema and KubeJS typing checks, and bare-server verification for Qualia."
kind: guide
status: active
updated: 2027-01-01
covers:
  - suite/qualia/src/test/java/**
  - suite/qualia/schemas/**
  - suite/qualia/typings/**
depends_on:
  - suite/qualia/docs/architecture.md
---

# Qualia Testing & Verification

Qualia is verified across unit tests, bytecode/mixin checks, schema and typing checks, and bare dedicated-server runs.

## 1. Plain JUnit Suite (`src/test/java`)

Run with `./suite/gradlew -p suite :qualia:test` or `node tools/suite.js check`. The classes cover, among other things (each one's own names say the rest):

- **Definitions & shapes:** `DefinitionsTest`, `CombineTest` (rounding down once, `min_share`), `LabelsTest` (strength groups, `union`, `shared`), `ValuesTest` (defaults never stored, the saved and network forms, merges and the remainders a holder keeps).
- **Gases:** `GradesTest` (one object per grade, joins by amount, a tank and back, the saved form, a closed room of wandering layers whose mean must not move, and a stream that must keep its value).
- **Placed blocks:** `KeptTest` (a place as one number, shared entries, the saved form, a block that is gone, refusals).
- **Carry rules & recipes:** `CarryReaderTest`, `CarryFormulaTest`, `CarryRunTest`, `ClientCarryTest`, `RecipeDemandTest` (`qualia:quale`, `qualia:fluid_quale`, `stored`, `lacks`); `ClientReadTest` (the read-only `Qualia` object of client scripts).
- **Entities, breeding, spawning & effects:** Entity attachment persistence/death rules, breeding inheritance/mutations, spawn scaling, `EffectReaderTest`, `EffectPlanTest` (which modifiers and mob effects go on or off, the kept share of health, and which item formulas a tooltip may work out, as decisions without a mob), `EffectsTest` (a client lets go of its files on leaving a world). A real mob wears an effect only in the pack's test world (H10).
- **Client config & compat safety:** `ClientConfigTest` (first-launch `qualia-client.toml` validation without null-hostile collections) and `EmiPluginFirstLoadTest`.

## 2. Suite Build Rules, Mixins, Schemas & Typings

- `node tools/suite.js check` enforces public API isolation, Heddle-only dependency rules, server safety (all four mixins stand under `client` alone in `qualia.mixins.json`, so no server applies them; `MixinSwitch` is the player's off-switch), verified mixin targets on NeoForge patched classes (Rule 5), language-file completeness (Rule 6), and byte-identical embedded `META-INF/qualia/schemas/` + `META-INF/qualia/typings/qualia.d.ts` (Rule 7).
- `node tools/suite-schemas.js` validates all 7 Qualia schemas (`quale`, `carry`, `effect`, `look`, `breeding`, `spawn`, `rules`), every marked JSON example in `suite/qualia/docs/`, and negative fixtures.
- `node tools/suite-typings.js` verifies `suite/qualia/typings/qualia.d.ts` against Java bindings and TypeScript compilation.

## 3. Bare Dedicated Server & Client Diagnostics

- `suite/qualia/testing/` holds the server rows of rule 8, `/qualia test row describer|gas|effect-follows|conversion-keeps|inline-tag|placed|placed-pushed|placed-saved`, each with a mark and a world fault (`node tools/suite.js world-faults --mod qualia`), and `placed-cost`, which has neither: it writes what [placed blocks](placed-blocks.md#what-it-costs) cost into the log, and `node tools/suite-rows.js qualia` prints it. They need `-Dqualia.test=true`, which also loads four test qualia and two effects from the folder `qualia_test/` in the jar; no other world ever sees those.
- `node tools/suite.js server --bare` starts several servers one after another: every suite mod, Heddle alone, then each mod with only what it requires. Qualia with Heddle, without KubeJS, Jade or EMI, is one of them, confirming optional compat packages never load when absent and client mixins never apply server-side.
- In-game inspection commands: `/qualia` (inspect/set/test carry and recipes), `/qualia look list|refused|status|at|recipe` (the look files, the refused ones, what is drawn on a mob or beside a recipe; nothing to switch), and `/qualia probe`.
- Client hard off-switch: setting `mixins = false` in `config/qualia-client.toml` disables all four Qualia client mixins before load on the next launch.
- What a fleece looks like: `prototypes/fleece-look` shows sheep of three grades side by side in a hidden client, and measures fifty of them.
