---
title: "Trellis Documentation"
summary: "Canonical standalone technical documentation for Trellis (0.2.1), the Stint-based live-session gardening mod."
kind: router
status: active
updated: 2026-12-20
covers:
  - suite/trellis/gradle.properties
  - suite/trellis/src/main/java/dev/acemagex/trellis/**
---

# Trellis (`0.2.1`)

Standalone NeoForge 1.21.1 gardening mod (`trellis`, `dev.acemagex.trellis`, requires Heddle `>= 0.18.1` and Stint `>= 0.9.0`, MIT). Runs timed multi-round crossbreeding plots on staked real blocks with shared party tools, mana, pests, weeds, and permanent species unlocks.

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [architecture.md](architecture.md) | spec | Pure rules vs world layer vs `trellis.wiring` boundary, Stint `0.9.0` `S1`–`S12` live contract, segments 9a–12 |
| [gameplay.md](gameplay.md) | spec | Staking, 2-layer board, edge rules, 6 tool modes, independent charges, watering/wilting, crossbreeding, pests/weeds |
| [tiers-and-balance.md](tiers-and-balance.md) | reference | 11-tier progression table, board generator shares, starting placeholder roster, balance simulations |
| [data-formats.md](data-formats.md) | reference | Schema-validated JSON formats for `species`, `pairs`, `pest`, `weed`, `tier`, and `settings` |
| [testing.md](testing.md) | guide | 10 JUnit classes, 29 rule mutants, `ArchitectureTest`, Rule 8 world faults, `-Dtrellis.test=true` |
