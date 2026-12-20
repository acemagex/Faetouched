---
type: Mod
title: InControl
description: Gives control over mob spawns.
resource: https://modrinth.com/mod/KpICtuVx
tags: [pack-tooling, management, mobs, utility]
mods: { incontrol: "1.21-10.4.0" }
integrates: [kubejs]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/incontrol-1.21-10.3.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/in-control
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../minecraft/config/incontrol-server.toml, ../../minecraft/config/incontrol/]
---

# What it adds

- Lets you control mob spawns.[^modrinth]
- The config folder has rule files named spawn, spawner, loot, experience, phases, events and others, so it covers more than spawns.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [KubeJS](/mods/kubejs.md).[^jar]

# Config

- [incontrol-server.toml](../../minecraft/config/incontrol-server.toml)
- [incontrol/](../../minecraft/config/incontrol/), JSON rule files such as spawn.json, loot.json and phases.json

# Integration points

- [KubeJS](/mods/kubejs.md): an optional dependency backed by compat code (`mcjty/incontrol/compat/KubeJSSupport` with boolean, integer, double and variable conditions), which the spawn, loot, experience, phase and event rules refer to.[^jar]
- Also has compat for Enigma, Baubles, CustomNPCs, Game Stages, Lost Cities and Serene Seasons, which are not in the pack.[^jar]
- The other direction: [Astages](/mods/astages.md) ships an InControl integration folder.[^meta]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: management, mobs, utility).

# Open questions

- Which rules the pack sets, if any, is not recorded.
- What the KubeJS rule conditions are called and how a script sets them has not been read from the code.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `in-control`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
