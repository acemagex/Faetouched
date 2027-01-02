---
title: "Qualia (Faetouched Pack Integration)"
summary: "Faetouched pack integration notes for Qualia (0.14.0), linking its canonical standalone docs under suite/qualia/docs/."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/qualia/gradle.properties
  - suite/qualia/docs/index.md
depends_on:
  - suite/qualia/docs/index.md
---

# Qualia (Pack Integration)

Qualia (`qualia`, package `dev.acemagex.qualia`, version `0.14.0`, network version `"5"`) attaches pack-defined properties (**qualia**) to items, fluids, gases, and entities, with carry/breeding/spawn/effect/look engines, recipe grade demands, and unified tooltip/Jade/EMI display.

> **Canonical standalone technical docs:** [suite/qualia/docs/index.md](../../../suite/qualia/docs/index.md) ([README](../../../suite/qualia/README.md)).
> **Historical Phase 0 contract & build diary:** [archive/apis/suite-qualia-legacy.md](../../archive/apis/suite-qualia-legacy.md) and [archive/suite-v1-mods/qualia.md](../../archive/suite-v1-mods/qualia.md).

## Canonical Documentation Map (`suite/qualia/docs/`)

| Area | Canonical Docs |
|---|---|
| Architecture & shapes | [architecture.md](../../../suite/qualia/docs/architecture.md), [qualia-files.md](../../../suite/qualia/docs/qualia-files.md), [shapes.md](../../../suite/qualia/docs/shapes.md), [rules.md](../../../suite/qualia/docs/rules.md), [gases.md](../../../suite/qualia/docs/gases.md), [placed-blocks.md](../../../suite/qualia/docs/placed-blocks.md) |
| Carry, recipes & display | [carry-rules.md](../../../suite/qualia/docs/carry-rules.md), [carry-formulas-and-hooks.md](../../../suite/qualia/docs/carry-formulas-and-hooks.md), [recipes.md](../../../suite/qualia/docs/recipes.md), [display.md](../../../suite/qualia/docs/display.md) |
| Entities, effects & looks | [entities.md](../../../suite/qualia/docs/entities.md), [breeding.md](../../../suite/qualia/docs/breeding.md), [spawning.md](../../../suite/qualia/docs/spawning.md), [effects-attributes.md](../../../suite/qualia/docs/effects-attributes.md), [effects-status-and-particles.md](../../../suite/qualia/docs/effects-status-and-particles.md), [look-tints.md](../../../suite/qualia/docs/look-tints.md), [look-overlays-and-items.md](../../../suite/qualia/docs/look-overlays-and-items.md) |
| Scripts, commands & tests | [scripts.md](../../../suite/qualia/docs/scripts.md), [commands.md](../../../suite/qualia/docs/commands.md), [schemas.md](../../../suite/qualia/docs/schemas.md), [typings.md](../../../suite/qualia/docs/typings.md), [testing.md](../../../suite/qualia/docs/testing.md) |

## Faetouched Pack Integration & Mod Interactions

- **Where qualia are lost:** Vanilla and Create recipes without a carry rule (which of Create's machines can have one: [Cotter](../../../suite/cotter/docs/grades.md#which-machines); the pack has rules for washing wool and weaving cloth, `minecraft/kubejs/data/faetouched/qualia/carry/`), some ways a [placed block](../../../suite/qualia/docs/placed-blocks.md#what-happens-to-them) is moved or broken, buckets, fluids/settling gases placed in-world, and Create crushing wheels deleting rejected stacks.
- **A thing without a grade must count as the lowest:** an input that stores no value is read at its quale's `default`, so a default above the bottom lets crafting wash off a bad grade.
- **What values on creatures are for (the author):** behaviour, loot and look, a breeding system with traits that are inherited and mutate, and enemies that grow with quest progress. The means are built ([breeding](../../../suite/qualia/docs/breeding.md), [spawning](../../../suite/qualia/docs/spawning.md)); the pack breeds [the grade of a sheep's fleece](../../gameplay/textiles.md#wool-built), and uses the rest only in tests.
- **Create `6.0.10` storage behaviour (accepted for now; the author: "storage system problems are for the player to solve", and a storage system of our own can come later if it becomes a problem):**
  - Stock keepers split entries per exact component combination (up to 303 lines for two-quale ore).
  - Factory gauges count only exact component matches (cannot query `"at least X"` until a Create compat filter is built).
  - Create filters with data-matching off pass all grades together; with data-matching on they match one exact grade.
  - Create sequenced assembly checks graded ingredients on its first step only; EMI lists JEI-borrowed Create mixing recipes under `jei:/<ns>/<path>` IDs.
- **AttributeSetter tooltip fix:** Resolved in [Faetouched Fixes](../../../fixes/docs/runtime-and-ui.md) (`attributesetter_apothic_id`) so NeoForge/Apothic merged gold attack-damage lines display cleanly alongside Qualia item bonuses.
- **Installed client visual stack:** Verified under Tooltip Overhaul, Jade `15.10.6`, EMI (`show-recipe-decorators` shipped enabled in `config/emi.css`), EntityJS (read-only client `Qualia` + `Qualia.recoloured`), and Complementary Reimagined shaders.
- **Pre-release test data cleanup:** Before a public release, strip every `h<number>_*` and `showcase_*` file under `minecraft/kubejs/` and `mbd2/machines/`, the three model overrides in `assets/minecraft/models/item/` (`iron_ingot`, `gold_ingot`, `iron_sword`), both `test_world/` script folders and `startup_scripts/suite_test.js`, then their lines in `tools/headless-test.json` and `reference/dumps/extra-ids.txt`. **Search for the prefixes: no list is complete.**
