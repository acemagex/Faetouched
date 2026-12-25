---
title: "Cotter Documentation"
summary: "Standalone technical documentation for Cotter (0.1.0): gas from open ends of Create's pipes, through Heddle's medium."
kind: router
status: active
updated: 2026-12-24
covers:
  - suite/cotter/gradle.properties
  - suite/cotter/build.gradle
  - suite/cotter/src/main/java/dev/acemagex/cotter/Cotter.java
---

# Cotter (`0.1.0`)

Compatibility between the suite and Create (`cotter`, `dev.acemagex.cotter`, MIT).

Built: gas that leaves Create's open pipe ends. Not built: grades carried through Create's machines, and fans and nozzles that move gas. The design is [here](../../../knowledge/gameplay/suite-roadmap/cotter.md).

Requires Heddle `>= 0.20` and exactly Create `6.0.10`: what the mod does was read in that version's source. It patches nothing of Create.

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [pipe-ends.md](pipe-ends.md) | spec | Which fluids, whole layers, what waits and what is lost, the settings file, tests |
