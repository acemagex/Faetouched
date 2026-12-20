---
type: Mod
title: ExperienceLib
description: Library for handling experience in other mods.
resource: https://modrinth.com/mod/SglcIh0L
tags: [library, utility]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/experiencelib-1.21.1-1.2.1.jar.disabled
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/experiencelib
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.2.1, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- Library made to handle experience.[^modrinth]

# Role in the pack

None. Its only user, [Modular Machinery Reborn](/mods/modular-machinery-reborn.md), was disabled on 2026-11-20.[^meta]

# Dependencies

- **Required by (disabled):** [Modular Machinery Reborn](/mods/modular-machinery-reborn.md).[^meta]

# Config

No config files found under `minecraft/config/` for this mod.

# Integration points

- [EMI](/mods/emi.md): an EMI plugin (`ExperienceLibEmiPlugin`) that registers experience as an EMI ingredient type, with helpers for mods that show it in recipes.[^meta][^jar]
- [JEI](/mods/jei.md): a JEI plugin (`ExperienceLibJeiPlugin`) with an experience ingredient type and renderer, and matching helpers.[^meta][^jar]

# Why it's disabled

No enabled mod needed it once Modular Machinery Reborn was disabled (2026-11-20, [decision 0013](/decisions/0013-factories-use-mbd2.md)); the author disabled the jar the same day, as [Now](/now.md) had proposed. Seen in the mod list refresh of 2026-11-20.

# Open questions

- None.

[^jar]: Jar experiencelib-1.21.1-1.2.1.jar (now disabled), mod metadata (as summarised in reference/mod-meta.json) and its `api/xei` classes.
[^modrinth]: Modrinth project summary for experiencelib, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
