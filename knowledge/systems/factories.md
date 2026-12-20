---
type: Pack System
title: Factories
description: Factory modules: schematic-placed frames filled with tiered filler blocks around a real core machine, which look like large plants while only a few blocks do work.
tags: [factories, multiblock, performance]
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-22T18:52:42Z }
sources:
  - id: create-jar
    resource: ../../minecraft/mods/create-1.21.1-6.0.10.jar
    title: Create 6.0.10 jar (SchematicItem.loadSchematic, CreatePaths with the uploaded schematics folder)
  - id: create-schem
    resource: https://github.com/Creators-of-Create/Create/blob/mc1.21.1/dev/src/main/java/com/simibubi/create/content/schematics/SchematicItem.java
    title: Create SchematicItem source on the mc1.21.1/dev branch, read 2026-10-23; not checked line by line against 6.0.10
  - id: patchouli-jar
    resource: ../../minecraft/mods/Patchouli-1.21.1-93-NEOFORGE.jar
    title: Patchouli 1.21.1-93 jar (MultiblockVisualizationHandler, StringStateMatcher$TagMatcher)
  - id: ponderjs-jar
    resource: ../../minecraft/mods/ponderjs-neoforge-1.21.1-2.4.0.jar
    title: PonderJS 2.4.0 jar (PonderBuilderJS.structureName, SceneBuilderExtension.showSection)
---

# Goal

Make the base feel like a sprawling, growing factory, Factorio-style, without the tick cost of hundreds of machines. A factory looks like a large plant, but only a few blocks do any work.

# Factory modules (the author's design)

From the author, 2026-10-22 and 2026-10-23:

- **Skeleton from a schematic.** Each factory is a premade frame placed from a schematic. The schematic never includes fillers.
- **Filler blocks.** The frame has slots the player fills with any block from that factory's category of valid fillers. Fillers have tiers that change how the factory performs, not just how it looks.
- **A real core machine.** One meaningful machine sits at the heart (for a milling factory, one millstone), surrounded by modular machinery blocks that only count when built into the frame with valid fillers. Where possible the core machine really runs and is attached to the rest: logistics blocks (hoppers, chutes and the like) are part of the required structure, so inputs and outputs are visibly real.
- **Ports.** Part of the frame is the real input and output ports. The factory turns inputs into a factory-only intermediate item, feeds it to the core machine, takes the result back and sends the product out.
- **No bypass.** The intermediate item exists only inside the factory, so its recipes can't be had by skipping it.
- **Growth.** More modules, bigger frame options and higher-tier fillers, interleaved so players make real choices (more modules, or better tiers?) instead of following a linear tree.
- **Showing the build.** Players must be able to see what the finished factory looks like, fillers included, so working out what goes where is reasonable. The author's ideal is a Ponder scene or similar per factory.
- **Getting schematics.** Players craft or receive each factory's schematic; a library like Factorio's blueprint books would be nice.

# Design rules

- A factory recipe must beat its standalone-machine equivalent on ratio, or merge several steps into one. Speed alone isn't a reason to build one.
- Standalone machines teach the early game with the recipes players expect; factories take over as scale matters.
- Each factory has its own casing look, using the author's art.

# Current implementation

The tools chosen so far, with what research found they allow. Details and sources in [MBD2 machines](/apis/mbd2-machines.md); Multiblocked2 loads with the pack, but no factory machine has been made yet.

- **Engine:** [Multiblocked2](/mods/mbd2.md), chosen in [decision 0013](/decisions/0013-factories-use-mbd2.md) (2026-11-20), which replaced Modular Machinery Reborn ([decision 0003](/archive/decisions/0003-factories-use-mmr.md)). Frames are Multiblocked2 multiblock patterns, written as JSON specs in git that a Node generator turns into machine files, never made in the editor (the author's call, 2026-11-21; [file format](/apis/mbd2-file-format.md)). The generator can't write multiblock patterns yet: how their slot predicates are stored isn't traced.
- **Fillers** are tag slots in the pattern: any block in the tag counts, whatever its state. **Filler tiers** are recipe modifiers keyed on how many blocks of a tier sit in the structure. The count takes a block list, not a tag, and machine definitions load before tags, so each tier's list is written out or generated ahead of time from the tag dump. Thresholds such as "8 tier-2 fillers: 20% faster" then need no runtime script, and neither does "every slot at least tier 2". A reward for each better block, as MMR's per-slot modifiers gave, needs a KubeJS recipe-modify script.
- **Real logistics blocks and the core machine** match by block alone, so a running millstone or a full hopper still counts. Ports are parts the pack defines; item slots push to and pull from neighbouring inventories through auto IO, which should allow a port to core machine to port loop (untested).
- **Bigger frames** can be one machine with repeatable layers; **max parallel** settings and modifiers add throughput; **power** is Create stress and RPM, built into Multiblocked2, whose Create kinetic machine type the generator writes ([kinetic machines](/apis/mbd2-kinetic.md)).
- **Block requirements and effects** (MMR's structure requirements: recipes that need, place, move or destroy blocks) aren't built into Multiblocked2. A KubeJS script on the recipe events does them: it cancels the recipe's start when a needed block is missing and changes blocks when the recipe finishes, reading each recipe's own data so one script serves all ([MBD2 machines](/apis/mbd2-machines.md) "Block requirements and effects"; untested).
- **Looks:** each machine state (unformed, formed, working and custom states) has its own model, light and hitbox, GeckoLib animations included. Effects come from [Photon](/mods/photon.md).
- **Frame and filler looks without a model per mix:** while formed, each filler block is swapped for a proxy that draws its own slot's formed model, following the controller's state. So the frame draws its shell and each filler type draws its own piece, and frame variants come from controller states picked by a rule; the models needed add up (frame looks plus filler types times slot roles) instead of multiplying. Looks that join across neighbouring fillers aren't possible this way ([MBD2 machines](/apis/mbd2-machines.md) "Frame and filler looks").
- **Schematics:** the core machine and the Schematicannon are [Create](/mods/create.md)'s. Create 6.0.10 keeps uploaded schematics in a `schematics/uploaded/` folder on the server and `SchematicItem` reads the client's own `schematics/` folder too.[^create-jar] Upstream source suggests a pack can hand out a `create:schematic` item with a fixed owner name, shipping the file in both folders.[^create-schem]
- **Previews:** Multiblocked2 has an in-world structure preview and recipe viewer plugins for EMI and JEI, drawn with [LDLib2](/mods/ldlib2.md). Patchouli has in-world multiblock ghosts with tag matching,[^patchouli-jar] and PonderJS can load a structure file into a scene and reveal it section by section.[^ponderjs-jar]

# Factories

None yet. The first is a vertical slice (B-004): one module with a frame, filler tiers, a running core machine, ports, a schematic item and a preview, tested in game before more are designed.

# Open questions

- Which processes get factories, and at which progression stage?
- At what point do factories take standalone machines' recipes over, and do the standalone recipes stay?
- Does the port to core machine loop work, and which sides of the core machine accept items?
- Is the structure recheck cost of busy logistics blocks acceptable at scale? Measure on the slice.
- Do Multiblocked2's item outputs keep data components, which several processing techniques need?
- Does a pack-given schematic item work in 6.0.10: does Create ignore the owner name, do upload limits leave a pack folder alone, and must `schematic_bounds` be set by hand?
- Do filler tags show in Multiblocked2's in-world preview?
- Which frame looks does each factory need: layers alone, or frame variants by a rule (which rule)? Decide per factory before its models are made.
- Which preview is best for showing fillers: Multiblocked2's preview, a Patchouli multiblock, a Ponder scene, or a second schematic with marker blocks in the filler slots?
- Is there a schematic library or blueprint-book mod for 1.21.1 NeoForge? None found in a 2026-10-23 search; a Patchouli book could serve as the library.

[^create-jar]: `com/simibubi/create/foundation/utility/CreatePaths.class` holds the schematics and uploaded folders, and `SchematicItem.class` references both.
[^create-schem]: `loadSchematic` reads `schematics/uploaded/<owner>/<file>` on the server; owner and limit behaviour not yet confirmed in the 6.0.10 jar.
[^patchouli-jar]: Classes `MultiblockVisualizationHandler` and `StringStateMatcher$TagMatcher` in the jar.
[^ponderjs-jar]: `PonderBuilderJS.structureName` and `SceneBuilderExtension.showSection` in the jar; the KubeJS 7 syntax is unconfirmed.
