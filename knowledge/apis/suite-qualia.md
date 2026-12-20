---
type: Scripting API
title: Qualia (Suite Mod)
summary: Present-tense index and Faetouched pack integration notes for Qualia (0.9.0), linking its canonical modular docs under suite/qualia/docs/.
tags: [java, qualia, library, recipes, architecture]
mods: { create: "6.0.10", mbd2: "21.1.3" }
status: active
generated: { by: antigravity/gemini-neon-xhigh, at: 2026-12-20T03:01:05Z }
files: [../../suite/qualia/README.md, ../../suite/qualia/docs/architecture.md, ../../suite/qualia/typings/qualia.d.ts]
---

# Qualia

Qualia (`qualia`, package `dev.acemagex.qualia`, version `0.9.0`, network version `"5"`) adds data-driven named properties (**qualia**) to items, fluids, gases, and entities, along with carry/breeding/spawn/effect/look engines, recipe grade requirements, and unified tooltip/Jade/EMI display.

> **Canonical technical documentation lives beside the code** in [suite/qualia/README.md](../../suite/qualia/README.md) and [suite/qualia/docs/architecture.md](../../suite/qualia/docs/architecture.md).
> **Historical Phase 0 contract & `0.2.0`–`0.9.0` build diary:** preserved verbatim in [archive/apis/suite-qualia-legacy.md](/archive/apis/suite-qualia-legacy.md).

## Canonical Documentation Map (`suite/qualia/docs/`)

| Area | Canonical Doc | Scope |
|---|---|---|
| Architecture & invariants | [architecture.md](../../suite/qualia/docs/architecture.md) | Settled author rules, shape/combine invariants, display/entity/look/recipe contracts, open items |
| Qualia & shapes | [qualia-files.md](../../suite/qualia/docs/qualia-files.md), [shapes.md](../../suite/qualia/docs/shapes.md) | `qualia/quale/` format, `levels`/`percentage`/`number`/`labels`, `min_share`, `RegisterShapesEvent` |
| Rules & recipes | [rules.md](../../suite/qualia/docs/rules.md), [carry-rules.md](../../suite/qualia/docs/carry-rules.md), [recipes.md](../../suite/qualia/docs/recipes.md) | 5 Heddle rule types, `qualia/carry/`, `qualia:quale` & `qualia:fluid_quale` ingredients, EMI plugin |
| Entities & effects | [entities.md](../../suite/qualia/docs/entities.md), [breeding-spawning.md](../../suite/qualia/docs/breeding-spawning.md), [effects.md](../../suite/qualia/docs/effects.md) | `Carrier.ENTITY`, `on_death`, `breeding/` & `spawn/` rules, `effect/` attributes/mob effects/particles |
| Display & client looks | [display.md](../../suite/qualia/docs/display.md), [look.md](../../suite/qualia/docs/look.md) | Unified formatter, bands & triangles, Jade plugin, `multiply`/`colourise`/`hue_shift` looks & overlays |
| Pack scripting & tooling | [scripts.md](../../suite/qualia/docs/scripts.md), [commands.md](../../suite/qualia/docs/commands.md), [schemas.md](../../suite/qualia/docs/schemas.md), [typings.md](../../suite/qualia/docs/typings.md), [testing.md](../../suite/qualia/docs/testing.md) | KubeJS `Qualia` / `QualiaEvents`, `/qualia` commands, JSON Schemas, `.d.ts` typings, `H3`–`H13` tests |

## Faetouched Pack Integration & Mod Interactions

- **Where qualia are lost:** Unmodified vanilla/Create recipes without carry rules, placing non-suite blocks, buckets, fluids/settling gases placed in-world, and Create crushing wheels deleting rejected stacks.
- **Create 6.0.10 storage behaviour (accepted for now):**
  - Stock keepers split entries per exact component combination (up to 303 lines for two-quale ore).
  - Factory gauges count only exact component matches (cannot query `"at least X"` until a Create compat filter is built).
  - Create filters with data-matching off pass all grades together; with data-matching on they match one exact grade.
  - Create sequenced assembly checks graded ingredients on its first step only; EMI lists JEI-borrowed Create mixing recipes under `jei:/...` IDs.
- **AttributeSetter tooltip colour fix:** AttributeSetter 2.3 previously overrode NeoForge's merged gold attack-damage line because it checked the 1.20 ID `attributeslib` instead of `apothic_attributes`; resolved in [Faetouched Fixes](/mods/faetouched_fixes.md) (`attributesetter_apothic_id`).
- **Installed client visual stack:** Tested under Tooltip Overhaul, Jade 15.10.6, EMI (`show-recipe-decorators` on; clicking grid ingredients does not spawn creative marker stacks), EntityJS (uses read-only client `Qualia` + `Qualia.recoloured`), and Complementary Reimagined shaders (auto-generated normals work cleanly on recoloured entities).
- **Pre-release test data cleanup:** Test-world files (`h3_*`, `h4_*`, `h8_*`, `h10_*`, `h11_*` under `minecraft/kubejs/data/faetouched/qualia/`, `startup_scripts/suite_test.js`, `mbd2/machines/h4_machine.json`, and test-world scripts — catalogued in [testing.md](../../suite/qualia/docs/testing.md)) must be stripped before public pack release.

## Key Settled Pack-Facing Invariants

- **Defaults never store:** Plain stacks stay stackable; values at default emit no tooltip/Jade line.
- **Display rules:** Optional per-quale `colour` colours only the quale's name; pack-defined `bands` colour values red/yellow/green with triangles beside good/bad only; loss warning appears under `F3+H` only.
- **Player death & events:** Player entity qualia default to `on_death: "clear"`. Change events fire on entities only (`QualiaEvents.entityChanged`), never on item stacks.
- **Multi-portion blends & remainders:** `weighted` merges preserve rational remainders on holders so repeated pours never drift downward.
- **Recipe demands anywhere:** Any recipe type may require grades; graded outputs come from carry rules or `MadeEvent`.
