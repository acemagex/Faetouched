---
title: "Cotter Documentation"
summary: "Standalone technical documentation for Cotter (0.3.0): grades through Create's machines, placed blocks on its contraptions, and gas from open ends of its pipes."
kind: router
status: active
updated: 2027-01-01
covers:
  - suite/cotter/gradle.properties
  - suite/cotter/build.gradle
  - suite/cotter/src/main/java/dev/acemagex/cotter/Cotter.java
---

# Cotter (`0.3.0`)

Compatibility between the suite and Create (`cotter`, `dev.acemagex.cotter`, MIT).

Built: grades carried through Create's machines, the values of placed blocks that ride on its contraptions, and gas that leaves its open pipe ends. Not built: fans and nozzles that move gas. The design is [here](../../../knowledge/gameplay/suite-roadmap/cotter.md).

Requires Heddle `>= 0.20` and exactly Create `6.0.10`: what the mod does was read in that version's source, and seven of its classes are [patched](grades.md#the-patches), on the server alone. Qualia `>= 0.14` is optional.

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [grades.md](grades.md) | spec | Which machines, the ID each posts under, basins, assemblies, the rules for patching Create, tests |
| [contraptions.md](contraptions.md) | spec | A placed block's Qualia values on a contraption: taken up, saved, set down, what is lost, tests |
| [pipe-ends.md](pipe-ends.md) | spec | Which fluids, whole layers, what waits and what is lost, the settings file, tests |
