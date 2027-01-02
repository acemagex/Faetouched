---
title: "Qualia Documentation"
summary: "Canonical standalone technical documentation for Qualia (0.14.0), data-driven properties on items, fluids, gases, and entities."
kind: router
status: active
updated: 2027-01-01
covers:
  - suite/qualia/gradle.properties
  - suite/qualia/src/main/java/dev/acemagex/qualia/api/**
---

# Qualia (`0.14.0`)

Standalone NeoForge 1.21.1 mod (`qualia`, `dev.acemagex.qualia`, network version `"5"`, requires Heddle `>= 0.21.0`, MIT). Attaches pack-defined properties (**qualia**) to items, fluids, gases, and entities with carry rules, recipes, effects, client looks, and unified display.

## Architecture, Qualia & Shapes

| Doc | Kind | Scope |
|---|---|---|
| [architecture.md](architecture.md) | spec | Terminology, shape/combine/remainder contracts, storage defaults, display, and open items |
| [qualia-files.md](qualia-files.md) | reference | Schema-validated `data/<ns>/qualia/quale/` format, carriers, combine rules, and bands |
| [shapes.md](shapes.md) | spec | Built-in shapes (`levels`, `percentage`, `number`, `labels`) and `RegisterShapesEvent` |
| [rules.md](rules.md) | reference | Heddle conditions, quantities, and outcomes registered by Qualia |
| [gases.md](gases.md) | reference | `GasGrade` and `QualiaApi.gas()`: gas mixed, saved and shown cell by cell |
| [placed-blocks.md](placed-blocks.md) | spec | A placed block keeps its item's qualia: storage, pistons, drops, cost, and what is not kept |

## Crafting, Recipes & Display

| Doc | Kind | Scope |
|---|---|---|
| [carry-rules.md](carry-rules.md) | reference | Schema-validated `data/<ns>/qualia/carry/` format, aggregates, `through`, and named inputs |
| [carry-formulas-and-hooks.md](carry-formulas-and-hooks.md) | guide | Formula carry rules, multi-carrier machines, and crafting/MBD2/script/`MadeEvent` hooks |
| [recipes.md](recipes.md) | reference | `qualia:quale` and `qualia:fluid_quale` ingredients, demand markers, and optional EMI plugin |
| [display.md](display.md) | spec | Unified `QualiaApi.lines` formatter, bands/triangles, `F3+H` warning, and optional Jade plugin |

## Entities, Effects & Client Looks

| Doc | Kind | Scope |
|---|---|---|
| [entities.md](entities.md) | spec | `Carrier.ENTITY` storage, sync, `on_death` policies, conversion survival, and `QualeChangedEvent` |
| [breeding.md](breeding.md) | reference | Schema-validated `data/<ns>/qualia/breeding/` inheritance and mutation rules |
| [spawning.md](spawning.md) | reference | Schema-validated `data/<ns>/qualia/spawn/` rules, player scaling, and manual hooks |
| [effects-attributes.md](effects-attributes.md) | reference | Schema-validated `data/<ns>/qualia/effect/` format and entity/item attribute modifiers |
| [effects-status-and-particles.md](effects-status-and-particles.md) | reference | Mob effects, server particles, reconciliation lifecycle, and worked examples |
| [look-tints.md](look-tints.md) | reference | Schema-validated `assets/<ns>/qualia/look/` format and cached texture tint modes |
| [look-overlays-and-items.md](look-overlays-and-items.md) | reference | Overlays, a sheep's fleece, glow, particles, names, item model properties, EntityJS helpers, `qualia-client.toml` |

## Scripting, Schemas, Commands & Testing

| Doc | Kind | Scope |
|---|---|---|
| [scripts.md](scripts.md) | guide | KubeJS `Qualia` / `QualiaEvents` bindings and read-only client helper |
| [commands.md](commands.md) | reference | Server and client `/qualia` commands (`/qualia look`, `/qualia probe`, carry/recipe tools) |
| [schemas.md](schemas.md) | reference | Embedded `META-INF/qualia/schemas/` and Draft 2020-12 validation |
| [typings.md](typings.md) | reference | Embedded KubeJS typings (`META-INF/qualia/typings/qualia.d.ts`) |
| [testing.md](testing.md) | guide | 36 JUnit classes, mixin/schema/typing checks, and the bare-server rows |
