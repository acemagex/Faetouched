---
title: Tendon
summary: Standalone client-side inverse kinematics mod fitting GeckoLib creatures to terrain height, steps, slopes, quadrupedal sprints, and arm clearance.
kind: router
status: active
updated: 2026-12-20
covers:
  - suite/tendon/src/**
  - suite/tendon/schemas/**
---

# Tendon

Client-side inverse kinematics mod (`tendon`, package `dev.acemagex.tendon`, v0.3.1) for Minecraft 1.21.1 NeoForge. Adjusts GeckoLib creature bones post-animation so planted feet hold ground, bodies sink to uneven steps, quadrupedal palms bear weight on slopes, and arms fold clear of terrain — without changing server hitboxes, damage, or pathfinding.

## Invariants

- **Standalone & client-only:** Depends only on NeoForge and Minecraft (no other suite mods). GeckoLib is optional (no-op if absent). Registers no content and sends no packets, so servers do not require it.
- **Visual only:** Never modifies entity position, bounding boxes, or pathing.
- **Data-driven per creature:** Configured via client resource-pack JSON (`assets/<namespace>/tendon/<name>.json`), hot-reloadable with `F3+T`. Invalid files log a clear error and fall back cleanly to raw animation.
- **Performance ceiling:** Target ≤ 0.5 ms/frame for 30 nearby fitted creatures.

## Docs

| File | Kind | Read when you need... |
|---|---|---|
| [Architecture & Performance](architecture.md) | spec | Render pipeline, client commands, four GeckoLib/JOML/VoxelShape traps, benchmark timings, and test suite |
| [Data Formats](data-formats.md) | reference | Complete JSON schema (`schemas/creature.schema.json`), leg/arm/palm keys, defaults, and model requirements |
