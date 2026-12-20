---
type: Mod
title: CoroUtil
description: Shared library for Corosus's mods.
resource: https://modrinth.com/mod/rLLJ1OZM
tags: [library]
mods: { coroutil: "1.21.0-1.3.8" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-21T01:11:36Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/coroutil-neoforge-1.21.0-1.3.8.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/coroutil
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/CoroUtil/General.toml]
---

# What it adds

- Shared library mod for Corosus's mods; the jar's own description is only "It utils".[^modrinth][^jar]
- Has a config folder, CoroUtil, with a General.toml.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [What Are They Up To (Watut)](/mods/watut.md) and [Zombie Awareness](/mods/zombieawareness.md).[^meta]

# Dependencies

- **Required by:** [What Are They Up To (Watut)](/mods/watut.md), [Zombie Awareness](/mods/zombieawareness.md).[^meta]

# Config

- [General.toml](../../../minecraft/config/CoroUtil/General.toml)

# Integration points

- None found.

# Test pack

`test`: required by [Zombie Awareness](/mods/zombieawareness.md), which is in the test pack.

# Open questions

- Its jar holds utilities (paths, physics, particles, attributes), a config framework and the `/coro config` command; no entities, items, AI goals or mixins (`reference/research/2026-11-20-born-in-chaos-zombie-awareness.md`, the CoroUtil section).

[^jar]: Installed jar coroutil-neoforge-1.21.0-1.3.8.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for coroutil, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
