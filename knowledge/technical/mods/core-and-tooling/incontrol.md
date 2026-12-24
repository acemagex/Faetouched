---
title: InControl
summary: Gives control over mob spawns.
kind: reference
status: active
updated: 2026-12-24
covers:
  - minecraft/config/incontrol-server.toml
  - minecraft/config/incontrol/**
---

# InControl

**Mod ID:** `incontrol` `1.21-10.4.0` (`incontrol-1.21-10.4.0.jar`)

## What it adds

- Lets you control mob spawns.
- The config folder has rule files named spawn, spawner, loot, experience, phases, events and others, so it covers more than spawns.

## Role in the pack

No pack-specific role decided yet.

## Dependencies

- **Optional / integrates with:** [KubeJS](kubejs.md).

## Config

- [incontrol-server.toml](../../../../minecraft/config/incontrol-server.toml): `cacheRetentionTicks` is at 10000 instead of 10, since every rule file is empty and the counting would serve nobody (the author, 2026-12-24). **Set it back to 10 before writing a rule that counts creatures**, or its counts may be off for minutes.
- [incontrol/](../../../../minecraft/config/incontrol/), JSON rule files such as spawn.json, loot.json and phases.json

## Integration points

- [KubeJS](kubejs.md): an optional dependency backed by compat code (`mcjty/incontrol/compat/KubeJSSupport` with boolean, integer, double and variable conditions), which the spawn, loot, experience, phase and event rules refer to.
- Also has compat for Enigma, Baubles, CustomNPCs, Game Stages, Lost Cities and Serene Seasons, which are not in the pack.
- The other direction: [Astages](astages.md) ships an InControl integration folder.

## Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: management, mobs, utility).

## Open questions

- Which rules the pack sets, if any, is not recorded.
- What the KubeJS rule conditions are called and how a script sets them has not been read from the code.

## Sources

- Installed jar `incontrol-1.21-10.4.0.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/incontrol-server.toml`, `minecraft/config/incontrol/**`.
