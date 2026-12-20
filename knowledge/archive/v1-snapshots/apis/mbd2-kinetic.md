---
type: Scripting API
title: MBD2 kinetic machines
description: Multiblocked2's Create kinetic machine type (.cm): which faces take a shaft, stress and speed limits, placement, how the rotating part is drawn and which model it needs, how to copy a Gearshift's look, and reaching the kinetic block entity from KubeJS.
tags: [machines, create, rendering, kubejs]
mods: { mbd2: "21.1.3", ldlib2: "2.2.51", create: "6.0.10", kubejs: "2101.7.2-build.381" }
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:04Z }
sources:
  - id: src
    resource: https://github.com/Low-Drag-MC/Multiblocked2
    title: Multiblocked2 source, branch 1.21 at 972c48a (mod_version 21.1.3), integration/create/machine/, read 2026-11-21
  - id: jar
    resource: ../../minecraft/mods/Multiblocked2-1.21-1.21.1-21.1.3-all.jar
    title: Installed Multiblocked2 jar, bytecode of MBDKineticInstance, CreateMachineState and ConfigKineticMachineSettings with tools/jar.js (2026-11-21)
  - id: create
    resource: ../../minecraft/mods/create-1.21.1-6.0.10.jar
    title: Installed Create 6.0.10 jar, models under assets/create/models/block/, the gearshift blockstate, RotatingInstance, SplitShaftVisual, KineticNetwork and the nested Flywheel 1.0.6 PartialModel (2026-11-21)
  - id: ldlib
    resource: https://github.com/Low-Drag-MC/LDLib2
    title: LDLib2 source at 6cc1f974 (v2.2.46.a), IModelRenderer, ClientProxy and ModelFactory, read 2026-11-21
---

# Summary

A `.cm` file defines a machine block that is itself a Create kinetic block: it joins shaft networks, imposes stress and draws a rotating part, unlike a KubeJS block that only reads a neighbouring shaft. The first one is the kinetic gas vent for [gases](/gameplay/gases/index.md). The file format is in [MBD2 machine file format](/apis/mbd2-file-format.md); this concept covers what is specific to kinetic machines. All of it is read from source and bytecode at the installed versions; **none of it has been seen in game**, the rotation of the rotating model included. Paths are under `src/main/java/com/lowdragmc/mbd2/integration/create/machine/` unless given in full.[^src]

# kineticMachineSettings

`ConfigKineticMachineSettings.java:51-82` (field names confirmed in the jar[^jar]); all optional:

| Key | Type | Default | Meaning |
|---|---|---|---|
| `isGenerator` | byte | 0b | consumer (0b) or source (1b) |
| `torque` | float | 4 | stress **per RPM**: impact for a consumer, capacity for a generator |
| `frontRotation` | enum `FRONT`, `BACK`, `LEFT`, `RIGHT`, `UP`, `DOWN` | `FRONT` | which way the rotation points, relative to the machine's front |
| `hasBackRotation` | byte | 1b | a shaft at both ends of the axis (1b) or only on the `frontRotation` side (0b) |
| `maxRPM` | int | 256 | a consumer breaks above this speed |
| `connectionType` | enum `SHAFT`, `SMALL_COGWHEEL`, `LARGE_COGWHEEL`, `SHAFT_AND_SMALL_COG`, `SHAFT_AND_LARGE_COG` | `SHAFT` | what Create may connect to it |

Neither enum is `StringRepresentable`, so write the upper-case names.

# Shaft faces and axis

- The rotation direction is `R = frontRotation` applied to the front (`ConfigKineticMachineSettings.java:19-38`). With a horizontal front: `FRONT` = front, `BACK` = its opposite, `LEFT` = `front.getClockWise()`, `RIGHT` = `front.getCounterClockWise()`, `UP` = up, `DOWN` = down. With a vertical front (only with `rotationState` `ALL` or `Y_AXIS`): `FRONT`/`BACK` as before, `LEFT` = west, `RIGHT` = east, **`UP` = north, `DOWN` = south**. So pair `UP`/`DOWN` with `NON_Y_AXIS` (the default) or `NONE`.
- A shaft connects through face `f` when the connection type includes a shaft, `f` lies on R's axis, and `hasBackRotation` is on or `f == R` (lines 104-113). `FRONT` with `hasBackRotation:1b` is a shaft through front and back, like the pack's KubeJS vent today.
- Every kinetic machine's block state carries vanilla `axis` beside its facing property (`MBDKineticMachineBlock.java:46, 70-74`). It is derived from R and re-derived by the block entity on its first tick and every 10 ticks (`MBDKineticMachineBlockEntity.java:263-293`): never set it.
- **Placement:** the front faces the player (`common/block/MBDMachineBlock.java:176-203`). Unless the player sneaks, a neighbouring kinetic block's preferred axis wins: MBD2 picks a facing allowed by `rotationState` whose R lies on that axis (`MBDKineticMachineBlock.java:170-188`). Create's wrench turns the front, not the axis, around the clicked face's axis; with `NONE` it does nothing (lines 95-109). With a horizontal-only `rotationState` (`NON_Y_AXIS`) a click on a side face would point the front up or down, so MBD2 skips on to the next allowed facing, the opposite one: a half-turn flip, seen in game on the gas vent (2026-11-22). A click on the front or back changes nothing (around the front's own axis it stays put). The gas vent hands side clicks to `onWrenched` as if on the top, from KubeJS ([Gases](/gameplay/gases/index.md)).

# Stress and speed

- A consumer's `getImpact()` returns `torque` and the block entity's `calculateStressApplied()` returns it (`ConfigKineticMachineSettings.java:115-121`; `MBDKineticMachineBlockEntity.java:164-171`). Create's network multiplies each member's value by its speed (`KineticNetwork.getActualStressOf`, read in the Create jar[^create]), so a consumer takes **torque x |RPM|** su: torque 4 at 64 RPM is 256 su.
- At block creation a consumer is registered in Create's `BlockStressValues.IMPACTS` through a method reference to the live settings, a generator in `CAPACITIES` and `RPM` (`CreateKineticMachineDefinition.java:116-126`). Goggles and tooltips show the startup values until a restart (MBD2's own lang says so); the machine itself follows `/mbd2 reload_machine_projects`.
- A consumer spun faster than `maxRPM` is destroyed and drops (`MBDKineticMachineBlockEntity.java:154-162`). Create's top speed is 256, so the default only bites with speed-increasing addons; overstress stops the network as usual.
- From a script, `setDynamicTorqueOverride(Float)` changes the stress the machine imposes at runtime and refreshes the network (lines 190-199): a vent could cost stress only while it vents. `scheduleWorking`, `scheduleWorkingRPM` and `stopWorking` drive generators only (lines 124-147).

# How the rotating part is drawn

- **Two layers.** The root state's `renderer` is the static model, baked into the chunk. On top, `initRenderer` registers a Flywheel visual, `MBDKineticInstance`, with one `RotatingInstance` of the **rotation model**, spinning at the block entity's speed (`CreateKineticMachineDefinition.java:133-143`; `MBDKineticInstance.java:20-32`). Without Flywheel the block entity renderer draws the rotation model instead (`KineticInstanceRenderer.java:93-125`, which returns early when Flywheel visualizes), never both.
- **Which model.** `getRotationPartialModel()` unwraps the **root** state's `rotationRenderer`; only if it is a `json_model` (directly or inside a `ui_resource_renderer`) does it become `PartialModel.of(modelLocation)`. Anything else, or no rotation renderer, falls back to Create's `AllPartialModels.SHAFT_HALF` (`CreateMachineState.java:49-70`; `CreateKineticMachineDefinition.java:150-155`; bytecode confirms[^jar]). Under Flywheel, child states can change the static renderer but not the rotating one. The non-Flywheel path differs: `getRealRenderer` wraps each state with its own inherited rotation renderer, and with no `json_model` rotation renderer draws no rotating part at all, where Flywheel draws the fallback (`CreateMachineState.java:74-81`). Set it on the root and leave child states' rotation renderers off, and the two paths agree.
- **Registration.** Nothing extra is needed for a pack model. LDLib's `IModelRenderer` registers `ModelResourceLocation.standalone(modelLocation)` during `ModelEvent.RegisterAdditional`, and Flywheel's `PartialModel` reads its baked model from the same standalone key (`L:client/renderer/impl/IModelRenderer.java:254-258`; `L:client/ClientProxy.java:125-141`; Flywheel 1.0.6 inside the Create jar[^create]). So a model JSON in `minecraft/kubejs/assets/faetouched/models/block/` works, with textures from any `textures/block/` folder. A new model id needs F3+T.
- **Orientation: author the rotating model along +Y.** The visual calls the one-argument `rotateToFace(R)`, which in Create's `RotatingInstance` rotates from **up** to R (`MBDKineticInstance.java:27-31`; Create bytecode[^create]); the non-Flywheel path uses `rotateToFaceVertical`, which agrees. The model spins about the block centre.
- **Drawn once.** One instance per machine whatever `hasBackRotation` says (that flag is connectivity only). A shaft through both ends needs a model spanning both ends.
- **Create's own models:** `create:block/shaft` is a full 4x4x16 shaft along Y (`from [6,0,6] to [10,16,10]`, textures `create:block/axis` and `axis_top`): right for MBD2 as is. `create:block/shaft_half` is authored along **Z** (`from [6,6,8]`, for Create's two-argument `rotateToFace(SOUTH, dir)`), so through MBD2, the fallback included, it would be drawn a quarter turn off (deduced from the rotation, not seen). **Always set `rotationRenderer` explicitly.**
- **No rotating part** has no switch; the only route is a `json_model` with no elements (whether Flywheel takes an empty mesh is untested; a one-pixel transparent element is the safe variant).

# The static model and the facing

MBD2 turns the static model with the front, as a block-model rotation: north 0, east Y90, south Y180, west Y270, up X270, down X90 (`L:client/model/ModelFactory.java:220-229`; `common/block/MBDMachineBlock.java:143-145`).[^ldlib] **Author the static model with its front on north.** A machine whose shaft runs front to back (`FRONT`) therefore needs its casing's shaft opening along Z.

# Copying a Gearshift's look

Create's Gearshift is a static casing (`create:block/gearshift/block`, or `block_powered` with the lit texture) authored along **Y**, turned per `axis` by its blockstate (x: X90 Y90, z: X90 Y180), plus two spinning `shaft_half` instances drawn by `SplitShaftVisual`.[^create] Two ways to get that look on a kinetic machine:

| | Shaft vertical (`frontRotation: "UP"`) | Shaft front to back (`frontRotation: "FRONT"`) |
|---|---|---|
| Static `renderer` | `json_model create:block/gearshift/block`, unchanged | a pack model: the Gearshift casing's elements turned so the openings face north and south (Create's textures; Claude can write it) |
| `rotationRenderer` | `json_model create:block/shaft` | `json_model create:block/shaft` (R turns +Y to the front) |
| `hasBackRotation` | 1b (top and bottom) | 1b (front and back) |
| Fits | a vent fed from above or below | the current KubeJS vent's layout, fed from either end of a horizontal line |

- The one spinning `create:block/shaft` looks like Create's two halves; they differ only in the Gearshift's per-side speed, which a vent doesn't have.
- For a shaft on **one** end only (`hasBackRotation:0b`), write a half model along +Y (from `shaft.json` with `from [6,8,6] to [10,16,10]` and matching UVs) and point `rotationRenderer` at it (not tested).
- The item: `KineticInstanceRenderer.renderItem` draws the static model plus the rotation model at a fixed angle (lines 60-90), so the item shows a shaft already. Enabling `itemProperties.renderer` (for example `create:block/gearshift/item`, which has a static shaft along Z) replaces that wrapper (`common/machine/definition/MBDMachineDefinition.java:379`).

# From KubeJS

```js
// server script; ids are placeholders until confirmed
MBDMachineEvents.onTick('faetouched:<machine>', e => {
  const machine = e.event.machine
  if (machine.getOffsetTimer() % 10 != 0) return
  const be = machine.getHolder()        // MBDKineticMachineBlockEntity, a Create KineticBlockEntity
  const rpm = be.getSpeed()             // signed RPM; also getTheoreticalSpeed(), hasNetwork()
  const tank = machine.getTraitByName('gas').storages[0]   // getFluid(), drain(...), fill(...)
})
```

- Kinetic machines tick and post `onTick` like any machine: `MBDKineticMachineBlock.getTicker` runs `machine.serverTick()` and then Create's `tick()` (lines 206-217). Cancelling the tick event skips MBD2's own tick (recipe logic, trait auto IO) but not Create's; cancel with `e.event.setCanceled(true)`, never `e.cancel()` or `return false`, which MBD2's KubeJS handlers ignore ([MBD2 machines](/apis/mbd2-machines.md) "Cancelling"). `onTick` fires every server tick, so gate work on `Number(machine.getOffsetTimer()) % n` (game time plus a per-block-entity offset, `api/machine/IMachine.java:80-83`).
- Events, custom data and the tank are covered in [MBD2 machines](/apis/mbd2-machines.md) "KubeJS events and data". Drain with a `FluidStack` or an amount and `FluidAction` from `Java.loadClass('net.neoforged.neoforge.fluids.capability.IFluidHandler$FluidAction')`; mind the overload Rhino picks ([gases](/gameplay/gases/index.md) records a case).
- The KubeJS `kinetic` builder is commented out (`common/CommonProxy.java:151-153`, no reason in the history), so `.cm` files are the route.

# Open questions

- Everything in game: the vent's placement, the shaft connection, the rotating model's orientation and speed, stress in goggles.
- Whether Create pipes connect to faces whose tank IO is `NONE`, and whether a Create pipe or a funnel on a shaft face behaves.
- Whether Flywheel accepts a rotation model with no elements.

[^src]: Multiblocked2 source at the installed version: `ConfigKineticMachineSettings`, `MBDKineticMachineBlock`, `MBDKineticMachineBlockEntity`, `CreateKineticMachineDefinition`, `CreateMachineState`, `MBDKineticInstance`, `KineticInstanceRenderer`, lines as given.
[^jar]: Installed jar: `ConfigKineticMachineSettings` field names; in `CreateMachineState` the `instanceof IModelRenderer`, `PartialModel.of` and `AllPartialModels.SHAFT_HALF` calls; in `MBDKineticInstance` the one-argument `rotateToFace`.
[^create]: Create 6.0.10 jar: `shaft.json`, `shaft_half.json`, `gearshift/block.json`, `gearshift/item.json`, `blockstates/gearshift.json`; bytecode of `RotatingInstance.rotateToFace(Direction)` (rotates from 0,1,0), `SplitShaftVisual` (two-argument form from south), `KineticNetwork.getActualStressOf`; Flywheel 1.0.6 `PartialModel` nested in the jar.
[^ldlib]: LDLib2 source at the installed version: `IModelRenderer`, `ClientProxy`, `ModelFactory.getRotation`.
