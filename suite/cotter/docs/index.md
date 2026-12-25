---
title: "Cotter Documentation"
summary: "Standalone technical documentation for Cotter (0.2.0): grades through Create's machines, and gas from open ends of its pipes."
kind: router
status: active
updated: 2026-12-24
covers:
  - suite/cotter/gradle.properties
  - suite/cotter/build.gradle
  - suite/cotter/src/main/java/dev/acemagex/cotter/Cotter.java
---

# Cotter (`0.2.0`)

Compatibility between the suite and Create (`cotter`, `dev.acemagex.cotter`, MIT).

Built: grades carried through Create's machines, and gas that leaves its open pipe ends. Not built: fans and nozzles that move gas. The design is [here](../../../knowledge/gameplay/suite-roadmap/cotter.md).

Requires Heddle `>= 0.20` and exactly Create `6.0.10`: what the mod does was read in that version's source, and five of its classes are [patched](grades.md#the-patches), on the server alone.

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [grades.md](grades.md) | spec | Which machines, the ID each posts under, basins, assemblies, the rules for patching Create, tests |
| [pipe-ends.md](pipe-ends.md) | spec | Which fluids, whole layers, what waits and what is lost, the settings file, tests |
