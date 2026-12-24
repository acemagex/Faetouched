---
title: "Qualia Testing & Verification"
summary: "Plain JUnit test suite, build rule and mixin checks, JSON Schema and KubeJS typing checks, and bare-server verification for Qualia."
kind: guide
status: active
updated: 2026-12-24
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

Run with `./suite/gradlew -p suite :qualia:test` or `node tools/suite.js check`. Thirty-five test classes verify:

- **Definitions & shapes:** `DefinitionsTest`, `CombineTest` (rounding down, `min_share` floors, label strength groups, rational remainder preservation across multi-portion merges).
- **Gases:** `GradesTest` (one object per grade, joins by amount, a tank and back, the saved form, a closed room of wandering layers whose mean must not move, and a stream that must keep its value).
- **Carry rules & recipes:** `CarryReaderTest`, `CarryFormulaTest`, `CarryRunTest`, `ClientCarryTest`, `RecipeDemandTest` (`qualia:quale`, `qualia:fluid_quale`, `stored`, `lacks`), and client-safe tooltip formula gating (`ClientReadTest`).
- **Entities, breeding, spawning & effects:** Entity attachment persistence/death rules, breeding inheritance/mutations, spawn scaling, `EffectPlanTest`, `EffectReaderTest`, `EffectsTest` (attribute modifiers, max-health share preservation, non-milkable mob effects).
- **Client config & compat safety:** `ClientConfigTest` (first-launch `qualia-client.toml` validation without null-hostile collections) and `EmiPluginFirstLoadTest`.

## 2. Suite Build Rules, Mixins, Schemas & Typings

- `node tools/suite.js check` enforces public API isolation, Heddle-only dependency rules, server safety (all three client mixins fenced under `client/` and disabled on servers via `MixinSwitch`), verified mixin targets on NeoForge patched classes (Rule 5), language-file completeness (Rule 6), and byte-identical embedded `META-INF/qualia/schemas/` + `META-INF/qualia/typings/qualia.d.ts` (Rule 7).
- `node tools/suite-schemas.js` validates all 7 Qualia schemas (`quale`, `carry`, `effect`, `look`, `breeding`, `spawn`, `rules`), every marked JSON example in `suite/qualia/docs/`, and negative fixtures.
- `node tools/suite-typings.js` verifies `suite/qualia/typings/qualia.d.ts` against Java bindings and TypeScript compilation.

## 3. Bare Dedicated Server & Client Diagnostics

- `suite/qualia/testing/` holds the server rows of rule 8, `/qualia test row describer|gas|effect-follows|conversion-keeps|inline-tag`, each with a mark and a world fault (`node tools/suite.js world-faults --mod qualia`). They need `-Dqualia.test=true`, which also loads four test qualia and two effects from the folder `qualia_test/` in the jar; no other world ever sees those.
- `node tools/suite.js server --bare` boots NeoForge with Heddle and Qualia alone (no KubeJS, Jade, or EMI), confirming optional compat packages never load when absent and client mixins never apply server-side.
- In-game inspection commands: `/qualia` (inspect/set/test carry and recipes), `/qualia look` (list active look files, inspect entity/recipe look status, toggle client debug diagnostics), and `/qualia probe`.
- Client hard off-switch: setting `mixins = false` in `config/qualia-client.toml` disables all three Qualia client mixins before load on the next launch.
