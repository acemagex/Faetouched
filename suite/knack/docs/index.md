---
title: "Knack Documentation"
summary: "Canonical standalone technical documentation for Knack (0.4.4), data-driven tool abilities with unused-right-click activation."
kind: router
status: active
updated: 2026-12-30
covers:
  - suite/knack/gradle.properties
  - suite/knack/src/main/java/dev/acemagex/knack/api/**
---

# Knack (`0.4.4`)

Standalone NeoForge 1.21.1 mod (`knack`, `dev.acemagex.knack`, requires Heddle `>= 0.21.0`, MIT). Supplies Java tool behaviours (`knack:ramp`, `knack:burst`) while packs declare knacks, tool types, slots, costs, and cues as data. *(Retired rhythm behaviour `knack:timed_strike` is archived in `suite/archive/tempo/`.)*

## Documentation Map

| Doc | Kind | Scope |
|---|---|---|
| [behaviours.md](behaviours.md) | spec | Behaviour vs knack split, Java registration API, context object, and break-speed drop guarding |
| [knack-files.md](knack-files.md) | reference | Schema-validated `knack/knack/` and `knack/tool_type/` JSON formats, slots, and costs |
| [ramp.md](ramp.md) | reference | `knack:ramp` settings: active-mining buildup, grace window, `block_bonus_ticks`, worn cap, server HUD bar |
| [burst.md](burst.md) | reference | `knack:burst` settings: flat speed multiplier, activation-only cost, duration, cooldown, HUD timer |
| [rules.md](rules.md) | reference | Heddle conditions, quantities, and outcomes registered by Knack |
| [scripts.md](scripts.md) | guide | KubeJS `Knack` global and `KnackEvents` activation/end hooks |
| [typings.md](typings.md) | reference | Embedded KubeJS typings (`META-INF/knack/typings/knack.d.ts`) |
| [commands.md](commands.md) | reference | `/knack` commands for listing, inspecting, granting, removing, ending runs, and clearing cooldowns |
| [testing.md](testing.md) | guide | JUnit classes, what no test shows, `knack-mutants.js`, schema/typing checks, bare server, `-Dknack.test=true` |
