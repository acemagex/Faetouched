---
type: Mod
title: Multiblocked2
description: Custom machines and multiblocks with state-driven models, GeckoLib animation and a node-graph logic editor.
resource: https://modrinth.com/mod/R2gjKEpa
tags: [core, factories, multiblock]
mods: { mbd2: "21.1.3" }
integrates: [create, emi, geckolib, jade, jei, kubejs, photon]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-22T07:15:33Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/Multiblocked2-1.21-1.21.1-21.1.3-all.jar
    title: Installed jar, META-INF/neoforge.mods.toml and META-INF/jarjar
  - id: modrinth
    resource: https://modrinth.com/mod/multiblocked2
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/multiblocked2
    title: Modrinth project page body and 1.21.1 version list, fetched through the API (2026-11-20)
  - id: src
    resource: https://github.com/Low-Drag-MC/Multiblocked2
    title: Multiblocked2 source, branch 1.21 at 972c48a (mod_version 21.1.3), read 2026-11-20
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: log
    resource: ../../minecraft/logs/latest.log
    title: Game log of the first launch with Multiblocked2 (2026-11-20)
  - id: decision
    resource: ../decisions/0013-factories-use-mbd2.md
    title: "Decision 0013: Factories use Multiblocked2"
files: [../../minecraft/config/mbd2-common.toml]
---

# What it adds

- Custom single-block machines, multiblocks and Create kinetic machines, each with traits (item, fluid, energy, entity slots), recipe logic and a GUI.[^src]
- Machine states (built-in `unformed` and `formed`, plus custom children), each with its own renderer, light level, hitbox, render box and sound. A renderer can be a block model or a GeckoLib model with an animation file.[^src]
- A unity-like in-game editor and a logic node graph, built on [LDLib2](/mods/ldlib2.md) and its bundled KilaGraph, so machines can be made without code.[^page]
- Machines can also be defined from KubeJS startup scripts, with recipes from a KubeJS recipe schema and about 25 machine events.[^src]
- Built-in recipe content for items, fluids, Forge energy and entities, plus Create stress and RPM.[^page][^src]
- Details of patterns, recipes, modifiers and rendering are in [MBD2 machines](/apis/mbd2-machines.md).

# Role in the pack

The engine for [Factories](/gameplay/factories.md), chosen in [decision 0013](/decisions/0013-factories-use-mbd2.md) over [Modular Machinery Reborn](/archive/mods-legacy/modular-machinery-reborn.md) for its state-driven models and animation.[^decision] Machine models are co-authored in Blockbench with Claude ([Blockbench playbook](/playbooks/blockbench.md)).

# Dependencies

- **Requires:** [LDLib2](/mods/ldlib2.md). KilaGraph is bundled inside the jar (21.1.0.16), so the separate [KilaGraph](/archive/mods-legacy/kilagraph.md) jar is disabled.[^meta][^jar]
- **Optional / integrates with:** [Photon](/mods/photon.md) for visual effects (mod ID `photon`; Modrinth names the `photon` project as the optional dependency, while the pack has the Photon Editor project, which provides that mod ID).[^meta][^page]
- Modrinth's dependency list for 21.1.3 names KilaGraph and Photon but not LDLib2, which the jar requires (2.2.46 or later), so Prism installed it without LDLib2 and the game refused to load until it was added (2026-11-20).[^page][^jar]

# Config

- [mbd2-common.toml](../../minecraft/config/mbd2-common.toml): asynchronous recipe search, VBO preview rendering, and how long the in-world structure preview and pattern error markers show (10 s each by default).
- Machine files (`.sm`, `.mb`, `.cm`, `.rt`) load from `minecraft/ldlib2/assets/mbd2/`, outside `config/`; only the generated kinetic machines (`create_machine/`) are in git, re-included by `.gitignore`. They are plain NBT, and the pack writes them with a generator from JSON specs, not in the editor (the author's call, 2026-11-21): [MBD2 machine file format](/apis/mbd2-file-format.md). Create kinetic machines: [MBD2 kinetic machines](/apis/mbd2-kinetic.md).

# Integration points

- [Create](/mods/create.md): stress and RPM recipe content, a rotation condition and a Create kinetic machine type (`integration/create`); built against Create 6.0.10.[^src][^meta]
- [EMI](/mods/emi.md) and [JEI](/archive/mods-legacy/jei.md): recipe viewer plugins (`integration/emi`, `integration/jei`).[^meta][^src]
- [GeckoLib](/mods/geckolib.md): an animated machine renderer, keyframe events and animation stages (`integration/geckolib`); built against GeckoLib 4.8.4, the pack has 4.9.3.[^src]
- [Jade](/mods/jade.md): a Jade integration folder.[^meta]
- [KubeJS](/mods/kubejs.md): `MBDKubeJSPlugin`, with machine registration, a recipe schema and machine events.[^src]
- [Photon](/mods/photon.md): particle and visual effects on machines.[^meta][^src]
- Also compat for AE2, Ars Nouveau, Astral Sorcery, Botania, Embers, GregTech Modern, Mekanism, Nature's Aura, PneumaticCraft and REI, which are not in the pack.[^src]

# Test pack

`light`: the factory multiblocks: machine definitions, recipes and the KubeJS plugin.

# Open questions

- It loads beside the full pack and a world opens (2026-11-20),[^log] and an editor test machine registers and can be given (the author, 2026-11-21), and the first pack machine, the kinetic gas vent `faetouched:gas_vent` (generated from `mbd2/machines/gas_vent.json`, 2026-11-21), is built but not yet run in game. First check: it loads, connects to a shaft and renders ([gases](/gameplay/gases/index.md) lists the checks).
- Whether its GeckoLib renderer works with GeckoLib 4.9.3; it was built against 4.8.4.
- The open questions in [MBD2 machines](/apis/mbd2-machines.md) (output components, formed-structure recheck cost, entity inputs, KubeJS builder coverage).

[^jar]: `neoforge.mods.toml` (dependencies: ldlib2 2.2.46 or later, kilagraph 21.1.0.16 or later, photon optional) and `META-INF/jarjar/` in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body (features, compatibility list) and the 1.21.1 version's dependency list, read 2026-11-20.
[^src]: Source at the installed version: `integration/`, `common/machine/definition/config/MachineState.java`, `integration/kubejs/`, `gradle.properties`.
[^meta]: `reference/mod-meta.json` entry for this jar.
[^decision]: Decision 0013, Context and Decision sections.
[^log]: `minecraft/logs/latest.log`, 2026-11-20 09:44-09:48: Multiblocked2 21.1.3 found and initialized, KilaGraph 21.1.0.16 loaded from its jar, the registry dump written on world load. A local file, not tracked in git.
