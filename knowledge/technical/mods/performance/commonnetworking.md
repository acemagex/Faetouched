---
title: Common Network
summary: Library that unifies networking code across Forge and Fabric for other mods.
kind: reference
status: active
updated: 2026-12-20
---

# Common Network

**Mod ID:** `commonnetworking` `1.0.21-1.21.1` (`common-networking-neoforge-1.0.21-1.21.1.jar`)

## What it adds

- Puts networking in a single place that works on both Forge and Fabric, so mod developers only write it once in a common module.

## Role in the pack

A library needed by [Icarus](../../../archive/mods-legacy/icarus.md) and [JourneyMap](../../../archive/mods-legacy/journeymap.md), which also bundles the same version. No pack-specific role decided yet.

## Dependencies

- **Required by:** [Icarus](../../../archive/mods-legacy/icarus.md) and [JourneyMap](../../../archive/mods-legacy/journeymap.md).

## Config

No config files found under `minecraft/config/` for this mod.

## Integration points

- [Faetouched Fixes](../../../../fixes/docs/index.md) `commonnetworking_packet_queue` makes its queue of early registrations safe for mods that load at the same time (B-205). 1.0.21 can lose one, and the player then can't enter a world.

## Test pack

`test`: required by [Icarus](../../../archive/mods-legacy/icarus.md), which is in the test pack.

## Open questions

- The lost registration is not yet reported to the library's developer (https://github.com/mysticdrew/common-networking); its draft waits, with every other fix's report, until the pack is published (the author, 2026-12-16; backlog B-222).

## Sources

- Installed jar `common-networking-neoforge-1.0.21-1.21.1.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
