---
title: MBD2 Kinetic Machines
summary: Create kinetic .cm machines in Multiblocked2: kineticMachineSettings, shaft faces, wrenching, stress/RPM, Flywheel rotating models, and KubeJS ticking.
kind: reference
status: active
updated: 2026-12-23
covers:
  - minecraft/ldlib2/assets/mbd2/create_machine/**
relates_to:
  - knowledge/technical/mbd2/mbd2-file-format.md
  - knowledge/technical/mbd2/mbd2-nbt-reference.md
  - knowledge/gameplay/gases/index.md
---

# MBD2 Kinetic Machines (`.cm`)

A `.cm` file defines a Multiblocked2 block that is natively a Create `KineticBlockEntity` — joining shaft networks, imposing or generating stress, and drawing a Flywheel-animated rotating model. Because MBD2 `21.1.3` has its KubeJS `kinetic` builder commented out (`CommonProxy.java:151-153`), kinetic machines must be generated as `.cm` files (`tools/mbd2-gen.js`).

Live pack usage: `faetouched:gas_vent` (`minecraft/ldlib2/assets/mbd2/create_machine/gas_vent.cm`), placed, used, and wrenched in game on 2026-11-22 ([Gases](../../gameplay/gases/index.md)).

## `kineticMachineSettings`

All keys optional (`ConfigKineticMachineSettings`); write UPPERCASE enum names:

| Key | Type | Default | Meaning |
|---|---|---|---|
| `isGenerator` | byte | `0b` | Stress consumer (`0b`) or generator (`1b`) |
| `torque` | float | `4.0` | Stress **per RPM** (impact for consumer, capacity for generator) |
| `frontRotation` | enum `FRONT`, `BACK`, `LEFT`, `RIGHT`, `UP`, `DOWN` | `FRONT` | Rotation axis direction relative to machine front |
| `hasBackRotation` | byte | `1b` | Shaft on both axis ends (`1b`) or `frontRotation` face only (`0b`) |
| `maxRPM` | int | `256` | Consumer breaks and drops above this speed |
| `connectionType` | enum `SHAFT`, `SMALL_COGWHEEL`, `LARGE_COGWHEEL`, `SHAFT_AND_SMALL_COG`, `SHAFT_AND_LARGE_COG` | `SHAFT` | Permitted Create kinetic connections |

## Shaft Faces, Axis & Wrenching

- **Rotation vector `R`:** Derived from `frontRotation` applied to the machine's front. For horizontal fronts: `FRONT` = front, `BACK` = opposite, `LEFT` = `front.getClockWise()`, `RIGHT` = `front.getCounterClockWise()`, `UP` = up, `DOWN` = down. For vertical fronts (`ALL`/`Y_AXIS`): `LEFT` = west, `RIGHT` = east, `UP` = north, `DOWN` = south (pair `UP`/`DOWN` with `NON_Y_AXIS` or `NONE`).
- **Connectivity:** A shaft connects through face `f` when `connectionType` allows shafts, `f` lies on `R`'s axis, and either `hasBackRotation == 1b` or `f == R`.
- **Automatic `axis` property:** `MBDKineticMachineBlock` holds vanilla `axis` beside `facing` and re-derives it on tick 1 and every 10 ticks; never set `axis` manually.
- **Placement & Create Wrench:** Front faces the player; unless sneaking, adjacent kinetic blocks' preferred axis takes priority. Create's wrench rotates the front around the clicked face's axis (`NONE` ignores wrenches). With horizontal-only `NON_Y_AXIS`, wrenching a side face skips vertical facings and flips 180° (confirmed on `gas_vent`, 2026-11-22); clicking front/back stays put. `gas_vent` forwards side wrench clicks to `onWrenched` as top clicks via KubeJS.

## Stress & Speed

- **Total stress:** Create's `KineticNetwork.getActualStressOf` multiplies `torque * |RPM|` (e.g., `torque: 4.0f` at `64 RPM` = `256 su`).
- **Goggles & reload:** Consumers register in `BlockStressValues.IMPACTS` and generators in `CAPACITIES`/`RPM` at startup. Goggles display startup values until a full restart, while runtime stress follows `/mbd2 reload_machine_projects`.
- **Dynamic script overrides:** `be.setDynamicTorqueOverride(Float)` updates live stress impact and refreshes the kinetic network (e.g., applying stress only while actively venting). `scheduleWorking`, `scheduleWorkingRPM`, and `stopWorking` control generators only.

## Rotating & Static Model Rules

1. **Two render layers:** Root state's `renderer` is the chunk-baked static casing; root state's `rotationRenderer` drives a single Flywheel `RotatingInstance` (`MBDKineticInstance`) spinning at the block entity's RPM (non-Flywheel falls back to `KineticInstanceRenderer`).
2. **Always set root `rotationRenderer` explicitly:** Unset or non-`json_model` values fall back under Flywheel to `create:block/shaft_half` (which is authored along **Z**, rendering a quarter-turn off!) while non-Flywheel draws nothing. Under Flywheel, child states can change the static `renderer` but **not** `rotationRenderer` — leave `rotationRenderer` disabled on child states so both paths match.
3. **Orient rotating models along `+Y`:** `MBDKineticInstance` calls single-argument `rotateToFace(R)`, rotating from `+Y` (`UP`) to `R`. One instance renders regardless of `hasBackRotation`, so through-shaft machines need a full-length shaft model. `create:block/shaft` (`from [6,0,6] to [10,16,10]` along `Y`) works out of the box; for one-sided shafts (`hasBackRotation: 0b`), author a half-shaft along `+Y` (`from [6,8,6] to [10,16,10]`).
4. **Orient static casings facing `north`:** MBD2 rotates static block models from north (`east: Y90`, `south: Y180`, `west: Y270`, `up: X270`, `down: X90`). A `FRONT` through-shaft machine therefore places its shaft openings on north and south (`Z`).
5. **Standalone model registration:** Any model JSON under `minecraft/kubejs/assets/faetouched/models/block/` is automatically registered standalone by LDLib2 (`IModelRenderer`) and read by Flywheel's `PartialModel` (new model IDs require a game restart).
6. **Item rendering:** `KineticInstanceRenderer.renderItem` draws static + rotation models combined unless `itemProperties.renderer` overrides it (e.g., `create:block/gearshift/item`).

### Copying Create's Gearshift Look
- **Vertical shaft (`frontRotation: "UP"`, `hasBackRotation: 1b`):** Static `create:block/gearshift/block` + rotating `create:block/shaft`.
- **Horizontal front-to-back shaft (`frontRotation: "FRONT"`, `hasBackRotation: 1b`):** Pack casing model rotating Gearshift openings onto north/south + rotating `create:block/shaft`.

## KubeJS Kinetic Ticking

```js
MBDMachineEvents.onTick('faetouched:<machine>', e => {
  const machine = e.event.machine
  if (Number(machine.getOffsetTimer()) % 10 !== 0) return
  const be = machine.getHolder() // MBDKineticMachineBlockEntity
  const rpm = be.getSpeed()      // signed RPM; also getTheoreticalSpeed(), hasNetwork()
  const tank = machine.getTraitByName('gas').storages[0]
})
```
Cancelling `onTick` with `e.event.setCanceled(true)` skips MBD2's own tick (recipe logic / auto-IO) but does **not** cancel Create's kinetic tick.

## Open Questions

- A one-sided half shaft is untested, and the fallback's quarter turn is worked out from the code, not seen.
- Verify in game whether Create pipes visually connect to `NONE` tank faces and how pipes/funnels behave on shaft faces.
- Verify whether Flywheel accepts an empty-element `json_model` to hide the rotating part (1-pixel transparent element is the safe fallback).

## Sources

- Multiblocked2 `21.1.3` (`integration/create/machine/`), Create `6.0.10` (`shaft.json`, `gearshift`, `RotatingInstance`, `KineticNetwork`, Flywheel `1.0.6`), LDLib2 `2.2.46.a`.
- Archived v1 snapshot: [archive/v1-snapshots/apis/mbd2-kinetic.md](../../archive/v1-snapshots/apis/mbd2-kinetic.md).
