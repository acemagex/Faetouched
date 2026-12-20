---
type: Decision
title: 0013 Factories use Multiblocked2
description: Multiblocked2 replaces Modular Machinery Reborn and MMR Create, for state-driven models and animation; supersedes 0003. Narrowed on 2026-11-30 to big factory frames: hand-worked and world-process blocks go to a machine mod of the pack's own.
tags: [factories, multiblock, create, rendering]
status: stable
mods: { mbd2: "21.1.3", ldlib2: "2.2.51", photon: "2.2.13" }
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:04Z }
sources:
  - id: mbd2-src
    resource: https://github.com/Low-Drag-MC/Multiblocked2
    title: Multiblocked2 source, branch 1.21 at 972c48a (mod_version 21.1.3), read 2026-11-20
  - id: mmr-src
    resource: https://github.com/alec016/modular-machinery-reborn
    title: MMR source at 828278c (3.0.23), rendering classes read 2026-11-20; key fields confirmed in the 3.0.25 jar
  - id: cm-src
    resource: https://github.com/Frinn38/Custom-Machinery
    title: Custom Machinery source, branch 1.21 at a7f453b (0.10.77), read 2026-11-20
---

# Context

The author wants factory machines with custom looks that change with the machine's state, animation included ([factories](/systems/factories.md)). [Decision 0003](/decisions/0003-factories-use-mmr.md) had chosen [Modular Machinery Reborn](/archive/mods-legacy/modular-machinery-reborn.md) with MMR Create. Research on 2026-11-20 found:

- **MMR** can swap the controller's static model by status (missing structure, idle, running, errored, paused) and retexture hatches when formed. It has no animation code; the controller is one block, and a formed structure stays separate blocks.[^mmr]
- **Custom Machinery** (0.10.77) works the same way for looks, adds per-status light and hitboxes, and still has no EMI support, the reason 0003 dropped it.[^cm]
- **Multiblocked2** gives each machine state its own renderer (a block model or a GeckoLib model with animations), light, hitbox and render box, can render frame parts differently while formed, and covers the factory functions: patterns with tag slots and repeatable layers, ports, parallelism, Create stress and RPM, world conditions, KubeJS recipes and events, and EMI.[^mbd2]

# Decision

Use [Multiblocked2](/mods/mbd2.md) for factories, with [LDLib2](/mods/ldlib2.md) and [Photon](/mods/photon.md) (the author, 2026-11-20). Modular Machinery Reborn and MMR Create are disabled. This supersedes [decision 0003](/decisions/0003-factories-use-mmr.md).

# Consequences

- Machines get state-driven models and animation without a custom Java mod. Animated models are drawn every frame, so they suit showpiece machines more than ones players build by the dozen.
- **Filler tiers change shape.** MMR rewarded each better block in its slot; Multiblocked2's recipe modifiers fire on block counts across the structure ("8 of these blocks: 20% faster"), from a block list rather than a tag. Exact per-block scaling needs a KubeJS recipe-modify script. See [MBD2 machines](/apis/mbd2-machines.md).
- **Three MMR built-ins become scripts:** recipes that build, use up or demolish blocks; experience outputs; loot table and command outputs. Designs that use them ([processing techniques](/systems/processing-techniques.md) and the profession concepts) are updated separately.
- **Machine definitions stay in text.** Amended 2026-11-21 (the author's call): machines are JSON specs in git, turned into Multiblocked2's machine files by a Node generator, never made by hand in the editor. The files turned out to be plain NBT with a documented schema ([MBD2 machine file format](/apis/mbd2-file-format.md)), and KubeJS can't build Create kinetic machines, which the first machine (a kinetic gas vent) needs. (The first plan was KubeJS startup scripts.)
- Bigger frames can be one machine with repeatable layers, instead of one machine ID per size.
- LDLib2, which [B-009](/backlog.md) wanted for MMR's EMI structure view, is now installed as a hard dependency.
- Multiblocked2 loads with the pack and a world opens (2026-11-20), but no machine has been made; the first factory slice (B-004) is the test.

# Amended 2026-11-30: big factory frames only

The author's call (2026-11-30): "our own mod for interactive and world-process blocks, with Multiblocked2 kept for big factory frames." Multiblocked2 stays the engine for the large factory multiblocks this decision was made for. Blocks the player works by hand or that advance in the world (several clickable parts, items placed in or on them, processes that run while the player is away) go to a machine mod of the pack's own, not yet built ([The systems suite](/proposals/systems-suite.md), "The author's present direction"). What prompted it, from [MBD2 machines](/apis/mbd2-machines.md): no script event for using an item on a machine, one hitbox per state, machines that run only while loaded, and parts that know only their controller. (The main session's note, not the author's call: the gas vent, built as a Multiblocked2 kinetic machine, would likely become a block of the gas mod once the gas system moves to its own mod.)

**The line, sharpened the same day** (the author, 2026-11-30, agreeing to the wording both analysts of [the gameplan](/proposals/systems-suite-gameplan.md) reached): "it is fitting that exclusively anything that MBD2 can't do, we can write into Hand and Hearth." So the test is what a block does, not its size. A block that is recipe-shaped and only needs to run while loaded is a Multiblocked2 machine, small ones included (the textile plan's scutcher, hackler and reeling machine). A block with parts a player clicks, a state a player reads, or time that passes while unloaded belongs to Hand and Hearth, the pack's own machine mod.

# Revisit if

- The first factory slice needs something Multiblocked2 can't express without heavy scripting.
- An LDLib2, GeckoLib or Create update breaks it.

[^mmr]: MMR `DynamicMachine` codec (`controller` model by status, `formed_textures`), `ControllerRenderer` (structure preview only) and `ControllerBakedModel`; the two codec fields confirmed in the installed 3.0.25 jar with `node tools/jar.js grep`.
[^cm]: Custom Machinery `Registration.java` appearance properties, `MachineAppearanceManager` statuses, `CustomMachineRenderer`; only a JEI integration folder; no GeckoLib add-on found on Modrinth (CurseForge not checked).
[^mbd2]: Multiblocked2 `MachineState`, `PatternPredicate`, `RecipeModifier`, `BlockCondition`, `MBDRecipeSchema`, `MBDServerEvents`, `integration/` folders and `gradle.properties` (built against Create 6.0.10, GeckoLib 4.8.4, KubeJS 2101.7.2).
