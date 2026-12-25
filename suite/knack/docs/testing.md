---
title: "Knack Testing & Verification"
summary: "Plain JUnit tests, behaviour mutants, schema and KubeJS typing validation, bare-server runs, and -Dknack.test=true."
kind: guide
status: active
updated: 2026-12-25
covers:
  - suite/knack/src/test/java/**
  - tools/knack-mutants.js
  - suite/knack/testing/**
depends_on:
  - suite/knack/docs/behaviours.md
---

# Knack Testing & Verification

Knack is verified through plain JUnit tests, targeted behaviour mutants, schema/typing validation, and bare-server runs.

## 1. Plain JUnit Suite (`src/test/java`)

Run with `./suite/gradlew -p suite :knack:test` or `node tools/suite.js check`. Nineteen test classes cover:

- **Files, slots & rules:** `KnackReaderTest`, `DefinitionsLoaderTest` (one data load from the files in a pack, every refused one named), `ResolutionTest` (tool-type ordering, single active slot enforcement, refusing `knack:` pack overrides), `RulesTest`, `OutcomesTest`.
- **Activation & lifecycle:** `ActivationNoteTest` (1-`long` Heddle unused-right-click hash agreement), `ModeToEndTest` (all 8 end reasons, death keeping cooldowns, switching tools without ending runs), `RunningElsewhereTest`, `CacheAndSidesTest`, `LifecycleTest` (one world's definitions never reach the next world).
- **Built-in behaviours:** `RampTest` (active-mining buildup, told from the player's swings, stall/grace window, `block_bonus_ticks`, worn cap, server-sent HUD pixels), `BurstTest` (activation-only cost refusal of per-block cost, duration, cooldown), `CostAndSpeedTest` (non-breaking tool cost guard and client-first drop guard), `HeldPieceTest`.

## 2. Behaviour Mutants, Schemas & Typings

- `node tools/knack-mutants.js` mutates core ramp, burst, and speed-guard code in a temporary copy and asserts the JUnit suite catches every mutant.
- `node tools/suite.js check` enforces suite bytecode isolation, server safety, and embedded `META-INF/knack/schemas/` + `META-INF/knack/typings/knack.d.ts`.
- `node tools/suite-schemas.js` validates `knack.schema.json`, `tool_type.schema.json`, `rules.schema.json`, `settings/ramp.schema.json`, and `settings/burst.schema.json` against doc examples and negative fixtures.
- `node tools/suite-typings.js` verifies `suite/knack/typings/knack.d.ts` against Java KubeJS bindings.

## 3. Bare Server & Test Switch

- `suite/knack/testing/world.json` holds Knack's own server rows, played on a bare server under the switch (`/knack test row <name>`): `menu-open` (a stand-in sends the packets a real client sends; a screen opens and the ramp stops building, and a block out of reach builds nothing), `tags-reload` (a stack seen between a reload's files and its tags is asked again), `idle-cost` (a player who holds no knack is passed over; it logs what a tick costs each kind of hand) and `inline-tag` (a tag named only in a file's own predicate is known at a server's first start: it proves that only on a server that has loaded its data once). `node tools/suite.js world-faults --mod knack` plants each row's faults.
- `node tools/suite.js server --bare` boots NeoForge with Heddle and Knack alone (no KubeJS), confirming zero client-class leaks and clean startup.
- Passing `-Dknack.test=true` enables Knack's test commands and its test data, one knack in the folder `knack_test/` of the jar, for headless integration runs; without the switch Knack registers no default knacks or tool types.
