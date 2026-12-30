---
title: "Lode Documentation"
summary: "Canonical standalone technical documentation for Lode (0.2.3), chunk-complete sealed ore veins and attuned dowsing rods."
kind: router
status: active
updated: 2026-12-30
covers:
  - suite/lode/gradle.properties
  - suite/lode/src/main/java/dev/acemagex/lode/api/**
---

# Lode (`0.2.3`)

Standalone NeoForge 1.21.1 ore vein generator and dowsing rod mod (`lode`, `dev.acemagex.lode`, network format `3`, requires Heddle `>= 0.10.0`, MIT). Places whole face-connected veins sealed inside solid host rock when new chunks complete, tracks them per chunk via `LodeApi`, and provides data-attuned dowsing rods.

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [architecture.md](architecture.md) | spec | Chunk-complete vein generator, cover/spacing invariants, `LodeApi`, dowsing rod aiming/blending, `/lode` commands |
| [data-formats.md](data-formats.md) | reference | Schema-validated `lode:vein` datapack registry and `lode:rod` attunement JSON formats |
| [testing.md](testing.md) | guide | JUnit classes, JSON Schema checks, bare server, Rule 8 world faults, `-Dlode.test=true`, the generation tests in the pack's test world |
