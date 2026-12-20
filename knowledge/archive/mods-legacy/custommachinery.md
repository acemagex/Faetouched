---
type: Mod
title: Custom Machinery
description: Datapack-defined custom machines with their own appearance, inputs, outputs and recipes (removed 2026-10-28).
resource: https://modrinth.com/mod/OrB5XFtI
tags: [factory-economy, technology, utility]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-20T16:47:31Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/CustomMachinery-neoforge-1.21.1-0.10.73.jar.disabled
    title: Installed (disabled) jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/custom-machinery
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/OrB5XFtI
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: decision
    resource: ../../decisions/0003-factories-use-mmr.md
    title: "Decision 0003: Factories use Modular Machinery Reborn"
files: [../../../minecraft/config/custommachinery-common.toml]
---

# What it adds

- Machines defined in datapacks: appearance (model, textures, sounds, light), status-dependent looks, inputs and outputs, and recipes.[^page]
- Recipes that can combine items, several fluids and energy in one machine.[^page]
- It has no registry entries in the dumps, because it was disabled (removed 2026-10-28).[^meta]

# Role in the pack

Not used. [Decision 0003](/decisions/0003-factories-use-mmr.md) chose [Modular Machinery Reborn](/mods/modular-machinery-reborn.md) for factories instead, and [decision 0013](/decisions/0013-factories-use-mbd2.md) replaced MMR with [Multiblocked2](/mods/mbd2.md) on 2026-11-20. 0013 looked at Custom Machinery again (0.10.77 source): it changes models, light and hitbox by status but has no animation, and still has no EMI support.

# Dependencies

- **Required by:** [Custom Machinery Create](/mods/custommachinerycreate.md), also removed 2026-10-28.[^meta]
- **Optional / integrates with:** the jar has integration folders for [Jade](/mods/jade.md), [JEI](/mods/jei.md) and [KubeJS](/mods/kubejs.md).[^meta]

# Config

- [custommachinery-common.toml](../../../minecraft/config/custommachinery-common.toml): shared settings, left from when the mod was enabled.

# Removed

Removed from the instance on 2026-10-28 by the author, cleaning up the pack; it was already disabled. The jar and its `.index` entry are gone, so the `jar` source in the frontmatter no longer exists.

# Why it's disabled

Together with [Custom Machinery Create](/mods/custommachinerycreate.md), Custom Machinery can build multiblocks with item, fluid and kinetic ports, but it doesn't work with [EMI](/mods/emi.md). Its workaround, Too Many Recipe Viewers, would have forced several mod downgrades, so the pack kept it installed but disabled.[^decision]

# Open questions

- Revisit only if Multiblocked2 fails the first factory prototype ([decision 0013](/decisions/0013-factories-use-mbd2.md), Revisit if).

[^jar]: `neoforge.mods.toml` in the disabled jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
[^decision]: Decision 0003, Context and Decision sections.
