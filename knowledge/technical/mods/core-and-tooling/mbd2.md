---
title: Multiblocked2
summary: "Custom machines and multiblocks with state-driven models, GeckoLib animation and a node-graph logic editor."
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/mbd2-common.toml
---

# Multiblocked2

**Mod ID:** `mbd2` `21.1.3` (`Multiblocked2-1.21-1.21.1-21.1.3-all.jar`)

## What it adds

- Custom single-block machines, multiblocks and Create kinetic machines, each with traits (item, fluid, energy, entity slots), recipe logic and a GUI.
- Machine states (built-in `unformed` and `formed`, plus custom children), each with its own renderer, light level, hitbox, render box and sound. A renderer can be a block model or a GeckoLib model with an animation file.
- A unity-like in-game editor and a logic node graph, built on [LDLib2](ldlib2.md) and its bundled KilaGraph, so machines can be made without code.
- Machines can also be defined from KubeJS startup scripts, with recipes from a KubeJS recipe schema and about 25 machine events.
- Built-in recipe content for items, fluids, Forge energy and entities, plus Create stress and RPM.
- Details of patterns, recipes, modifiers and rendering are in [MBD2 machines](../../mbd2/mbd2-machine-design.md).

## Role in the pack

The engine for [Factories](../../../gameplay/factories.md) ([ADR 0013](../../../decisions/0013-factories-use-mbd2.md)) chosen for state-driven models and animation. Machine models are authored in Blockbench ([Blockbench playbook](../../../guides/blockbench/index.md)).

## Dependencies

- **Requires:** [LDLib2](ldlib2.md). KilaGraph is bundled inside the jar (21.1.0.16), so the separate [KilaGraph](../../../archive/mods-legacy/kilagraph.md) jar is disabled.
- **Optional / integrates with:** [Photon](../content-and-qol/photon.md) for visual effects (mod ID `photon`; Modrinth names the `photon` project as the optional dependency, while the pack has the Photon Editor project, which provides that mod ID).
- Modrinth's dependency list for 21.1.3 names KilaGraph and Photon but not LDLib2, which the jar requires (2.2.46 or later), so Prism installed it without LDLib2 and the game refused to load until it was added (2026-11-20).

## Config

- [mbd2-common.toml](../../../../minecraft/config/mbd2-common.toml): asynchronous recipe search, VBO preview rendering, and how long the in-world structure preview and pattern error markers show (10 s each by default).
- Machine files (`.sm`, `.mb`, `.cm`, `.rt`) load from `minecraft/ldlib2/assets/mbd2/`, outside `config/`; only the generated kinetic machines (`create_machine/`) are in git, re-included by `.gitignore`. They are plain NBT, and the pack writes them with a generator from JSON specs, not in the editor (the author's call, 2026-11-21): [MBD2 machine file format](../../mbd2/mbd2-file-format.md). Create kinetic machines: [MBD2 kinetic machines](../../mbd2/mbd2-kinetic.md).

## Integration points

- [Create](create.md): stress and RPM recipe content, a rotation condition and a Create kinetic machine type (`integration/create`); built against Create 6.0.10.
- [EMI](emi.md) and [JEI](../../../archive/mods-legacy/jei.md): recipe viewer plugins (`integration/emi`, `integration/jei`).
- [GeckoLib](geckolib.md): an animated machine renderer, keyframe events and animation stages (`integration/geckolib`); built against GeckoLib `4.8.4`, the pack runs `4.9.6`.
- [Jade](../../../archive/mods-legacy/jade.md): a Jade integration folder.
- [KubeJS](kubejs.md): `MBDKubeJSPlugin`, with machine registration, a recipe schema and machine events.
- [Photon](../content-and-qol/photon.md): particle and visual effects on machines.
- Also compat for AE2, Ars Nouveau, Astral Sorcery, Botania, Embers, GregTech Modern, Mekanism, Nature's Aura, PneumaticCraft and REI, which are not in the pack.

## Test pack

`light`: the factory multiblocks: machine definitions, recipes and the KubeJS plugin.

## Open questions

- Loads beside the full pack; generated `faetouched:gas_vent` (`minecraft/ldlib2/assets/mbd2/create_machine/gas_vent.cm`) was placed, used, and wrenched in game on 2026-11-22 ([Gases](../../../gameplay/gases/index.md)).
- Whether its GeckoLib renderer works cleanly with installed GeckoLib `4.9.6` (compiled against `4.8.4`).
- Remaining MBD2 open questions (formed-structure recheck cost, entity inputs, `.mb` predicate storage, KubeJS recipe syntax) live in [MBD2 Machine Design](../../mbd2/mbd2-machine-design.md); item-output data components are verified working (`Qualia 0.9.1`).

## Sources

- Installed jar `Multiblocked2-1.21-1.21.1-21.1.3-all.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/mbd2-common.toml`.
