---
type: Mod
title: Modular Machinery Reborn
description: JSON-defined multiblock machines (disabled 2026-11-20 with MMR Create: Multiblocked2 replaced it).
resource: https://modrinth.com/mod/oPdlqv8D
tags: [core, factories, multiblock]
integrates: [emi, jade, jei, kubejs]
testpack: light
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/modular_machinery_reborn-1.21.1-3.0.25.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: changelog
    resource: https://modrinth.com/mod/modular-machinery-reborn/version/1.21.1-3.0.18
    title: MMR 1.21.1-3.0.18 changelog
  - id: create-jar
    resource: ../../../minecraft/mods/mmrcreate-0.1.1.jar.disabled
    title: MMR Create 0.1.1, installed jar metadata
  - id: kjs-log
    resource: ../../../minecraft/logs/kubejs/server.log
    title: KubeJS server log, loaded plugins list (2026-10-09)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mods as they were at the versions the pack last had (modular_machinery_reborn 3.0.25, mmrcreate 0.1.1). Their jars and `.index` entries are gone, so the `jar` source no longer exists. They were already disabled (see "Why it's disabled").

# Role in the pack

None now. It was the engine for [Factories](/systems/factories.md), chosen over Custom Machinery in [decision 0003](/decisions/0003-factories-use-mmr.md), until [decision 0013](/decisions/0013-factories-use-mbd2.md) replaced it with [Multiblocked2](/mods/mbd2.md) on 2026-11-20. No factory had been built with it. What research found it can do stays in [MMR structures](/apis/mmr-structures.md).

# What it provides

- Custom multiblock machines and recipes, defined from scratch in JSON.[^jar]
- Structure previews in JEI and EMI (only with LDLib2, which wasn't installed while MMR was in use and came in with Multiblocked2 on 2026-11-20: see [MMR structures](/apis/mmr-structures.md)), and fluid hatch filters that can be set by dragging a fluid from EMI or JEI.[^changelog]
- The addon [MMR Create](/mods/mmrcreate.md) (`mmrcreate`) adds kinetic power to MMR machines.[^create-jar]
- MMR registers a KubeJS plugin (`es.degrassi.mmreborn.common.integration.kubejs.MMRKubeJSPlugin`), so machines or recipes are likely scriptable from KubeJS.[^kjs-log]

# Integration points

Only MMR's own integrations are listed here; [MMR Create](/mods/mmrcreate.md) lists its own.

- [EMI](/mods/emi.md): an EMI plugin, with structure previews (LDLib2 only, not installed while MMR was in use) and fluid hatch filters that take a fluid dragged from EMI.[^jar][^changelog]
- [Jade](/mods/jade.md): a built-in Jade integration folder.[^meta]
- [JEI](/mods/jei.md): a JEI plugin, with the same structure previews (LDLib2 only) and fluid filter dragging as EMI.[^jar][^changelog]
- [KubeJS](/mods/kubejs.md): a KubeJS plugin, `MMRKubeJSPlugin`.[^meta][^kjs-log]
- Its `athena` integration is for a required library, so Athena is not listed. Also has compat for Almost Unified, The One Probe, Item Filters, Applied Energistics 2 and XEI (through LowDragLib 2), which are not in the pack.[^meta][^jar]

# Why it's disabled

The author disabled it and [MMR Create](/mods/mmrcreate.md) on 2026-11-20 after comparing it with Multiblocked2 ([decision 0013](/decisions/0013-factories-use-mbd2.md)). MMR can only swap a static controller model by machine status and retexture hatches when formed; it has no animation, and a formed structure stays a set of separate blocks. Multiblocked2 gives each machine state its own model, including GeckoLib animation, and covers the factory functions MMR was chosen for.

Its required libraries: [Athena](/mods/athena.md) stays for [FramedBlocks](/mods/framedblocks.md)' connected textures (the author's call, 2026-11-20); [ExperienceLib](/mods/experiencelib.md) has no other user.[^meta]

# Open questions

- Answered in [MMR structures](/apis/mmr-structures.md) before it was disabled: where machine JSON lives, the hatch types and what the KubeJS plugin exposes. Nothing was tested in game.

[^jar]: Installed jar contents (compat code, data and metadata).
[^meta]: `reference/mod-meta.json`: dependencies, compat folders, data namespaces and registry counts.
[^changelog]: Changelog entries for 1.21.1-3.0.18.
[^create-jar]: Description in `META-INF/neoforge.mods.toml`.
[^kjs-log]: "Loaded plugins" list at KubeJS startup. A local log file, not tracked in git.
