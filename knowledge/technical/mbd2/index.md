---
title: Multiblocked2 (MBD2) Reference
summary: Factory machine design, KubeJS events, JSON-to-NBT generator format, NBT compound schemas, and Create kinetic machines for Multiblocked2 21.1.3.
kind: router
status: active
updated: 2026-12-23
---

# Multiblocked2 (MBD2) Reference

Technical reference for Faetouched's factory engine (`mbd2` `21.1.3`, `ldlib2` `2.2.51`, `create` `6.0.10`, `geckolib` `4.9.6`; [ADR 0013](../../decisions/0013-factories-use-mbd2.md)). Machine files are generated deterministically from JSON specs via `tools/mbd2-gen.js` rather than authored by hand in MBD2's in-game editor. **To make a machine, start at [mbd2/README.md](../../../mbd2/README.md):** the spec format, multiblock drawings, GeckoLib models and the commands.

| Document | Scope |
|---|---|
| [MBD2 Machine Design](mbd2-machine-design.md) | Multiblock patterns, filler-tier recipe modifiers, ports, recipes/conditions, scripted block effects, proxy-while-formed looks, rendering, and performance rules |
| [MBD2 KubeJS & Testing](mbd2-kubejs-and-testing.md) | KubeJS builders, `MBDMachineEvents`, `setCanceled(true)` trap, traits/customData, recipe schemas, creative tabs/EMI, reload rules, and world-save safety |
| [MBD2 File Format & Generator](mbd2-file-format.md) | `.sm`/`.mb`/`.cm`/`.rt` folders, uncompressed NBT container, multiblock patterns, LDLib2 encoding traps, the `mbd2-gen.js` checks, and minimal `.cm` template |
| [MBD2 NBT Schema Reference](mbd2-nbt-reference.md) | Field-by-field NBT tables for `data.definition`, `blockProperties`, `itemProperties`, `machineSettings`, all 6 traits, `stateMachine`, and all 7 renderer types |
| [MBD2 Kinetic Machines](mbd2-kinetic.md) | Create kinetic `.cm` machines, `kineticMachineSettings`, shaft axes/wrenching, stress/RPM, Flywheel rotating-model rules, Gearshift layout, and KubeJS kinetic ticking |

For mod-level metadata and dependencies, see [Multiblocked2](../mods/core-and-tooling/mbd2.md). For factory gameplay architecture, see [Factories](../../gameplay/factories.md).
