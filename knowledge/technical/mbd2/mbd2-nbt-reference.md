---
title: MBD2 NBT Schema Reference
summary: Exact NBT field names, types, enums, defaults, and traps for data.definition, blockProperties, itemProperties, machineSettings, traits, states, and renderers.
kind: reference
status: active
updated: 2026-12-20
relates_to:
  - knowledge/technical/mbd2/mbd2-file-format.md
  - knowledge/technical/mbd2/mbd2-kinetic.md
---

# MBD2 NBT Schema Reference

Field-by-field NBT schema for `data.definition` inside Multiblocked2 `21.1.3` machine files, verified from MBD2/LDLib2 source and decoded editor output.

## Top-Level `data.definition`

| Key | NBT Type | Load Phase | Notes |
|---|---|---|---|
| `id` | string | startup | **Required**, lowercase `ns:path`; registers block, item, and block entity type |
| `blockProperties` | compound | startup | Baked into block; changes require restart |
| `itemProperties` | compound | startup | Item stack, rarity, tooltips, renderer, creative tab |
| `stateMachine` | compound | startup | `{ root: <state> }` |
| `machineSettings` | compound | post task | Level, `hasUI`, redstone signals, traits |
| `recipeLogicSettings` | toggle | post task | If omitted, loader treats `machineSettings` as legacy and disables recipe logic; write `{ _enable: 0b }` when unused |
| `partSettings` | toggle | post task | `.sm` / `.cm` only; write `{ _enable: 0b }` for standard machines |
| `kineticMachineSettings` | compound | startup | `.cm` only ([MBD2 Kinetic Machines](mbd2-kinetic.md)) |
| `multiblockSettings` | compound | post task | `.mb` only (`catalyst` toggle, `showUIOnlyFormed: 1b`, `showUIWhenClickStructure: 0b`) |

The post task executes at `FMLLoadCompleteEvent` on clients and via `WorldLoaderMixin` on dedicated servers.

## `blockProperties`

All keys optional; baked at block construction (`ConfigBlockProperties`):

| Key | Type | Default |
|---|---|---|
| `rotationState` | enum `ALL` (6-way `facing`), `NONE` (no property; front=north), `Y_AXIS`, `NON_Y_AXIS` (horizontal `facing`) | `NON_Y_AXIS` |
| `renderTypes` | `{ solid, cutout, cutoutMipped, translucent }` (bytes) | `cutout: 1b`, others `0b` |
| `useAO`, `hasCollision`, `canOcclude` | byte | `1b` |
| `ignitedByLava`, `isAir`, `isSuffocating`, `emissive`, `transparent`, `forceSolid`, `replaceable`, `noParticleOnBreak`, `canBeWaterlogged`, `collisionShapeFullBlock` | byte | `0b` |
| `friction`, `speedFactor`, `jumpFactor`, `destroyTime`, `explosionResistance` | float | `0.6`, `1`, `1`, `1.5`, `6` |
| `blockSound` | `{ volumeIn, pitchIn: float; breakSound, stepSound, placeSound, hitSound, fallSound: id }` | stone sounds |

**Light & mining behavior:** `hasCollision: 1b` calls `noOcclusion()`, and `MBDMachineBlock.propagatesSkylightDown` returns `true` unless waterlogged (machines do not block skylight). MBD2 defines no tool-speed tag; add mining tags via KubeJS/datapack.

## `itemProperties`

`useBlockLight` (`1b`), `isGui3d` (`1b`), `maxStackSize` (int `1`–`64`, default `64`), `rarity` (`common`), `itemTooltips` (list of text components; non-empty format untraced), `renderer` (toggle renderer; `_enable: 0b` reuses state renderer), and `creativeTab` (toggle `{ _enable, value: tabId }`; defaults enabled to `minecraft:redstone_blocks` when omitted, `{ _enable: 0b }` hides from all tabs).

## `machineSettings`

| Key | Type | Default | Notes |
|---|---|---|---|
| `machineLevel` | int | `0` | Read by `machineLevel` recipe condition |
| `hasUI` | byte | **`1b`** | `1b` opens default Machine UI (or lets `onOpenUI` cancel cleanly); set `0b` only for non-interactive blocks |
| `dropMachineItem` | byte | `1b` | Drops machine item when broken |
| `signalConnection` | `{ frontConnection, backConnection, leftConnection, rightConnection, topConnection, bottomConnection }` | all `0b` | Redstone side connections |
| `uiTemplate` | compound | `null` | Omit unless using an exported editor UI tree |
| `traitDefinitions` | list | empty | Replaces default list completely |
| `blueprints`, `photonFXs` | internal | omit | Editor writes `{ payload: [], uid: 0 }` while source expects counts — **always omit both** |

## `traitDefinitions` (6 Installed Types)

Each entry is `{ type: "<name>", ...flatFields }`. **An unknown `type` silently decodes as `empty` with no error.**

| `type` | Specific Keys & Defaults |
|---|---|
| `fluid_tank` | `tankSize` (`1`), `capacity` (`1000` mB), `allowSameFluids` (`1b`), `fluidFilterSettings` (`{ _enable, isWhitelist: 1b, matchComponent: 0b, filterFluids: [FluidStack], filterTags: ["ns:tag"] }` — tag IDs **without `#`**, resolved live), `autoIO` (`{ _enable, frontIO..bottomIO: "NONE", interval: 20 }`), `autoInput`/`autoOutput` (`{ _enable, range: AABB, interval: 20, speed: 1 }`), `fancyRendererSettings` |
| `item_slot` | `slotSize` (`1`), `allowSameItems` (`1b`), `slotLimit` (`64`), `ignoreItemStackLimit` (`0b`), `dropItems` (`1b`), `itemFilterSettings` (`{ _enable, isWhitelist, filterTags: ["ns:tag"] }`, tag IDs **without `#`**, works on a server: test FAC1; an empty enabled whitelist refuses all items), `autoIO`, `autoWorldInput`, `autoWorldOutput`, `itemRendererSettings` |
| `forge_energy_storage` | `capacity` (`5000`), `maxReceive` (`5000`), `maxExtract` (`5000`), `autoIO`, `fancyRendererSettings` |
| `entity_handler` | `area` AABB (`-1,-1,-1` to `2,2,2`) |
| `!create_rotation` | None. **Must be written first in every `.cm` `traitDefinitions` list** (post-task list replacement wipes MBD2's auto-added copy otherwise). |
| `empty` | None |

### Common Trait Keys & Capability Traps
- **All traits:** `name` (string, default=type; **keys both saved NBT and `getTraitByName`**), `priority` (`0`), `keepDataOnDrop` (`0b`).
- **Recipe traits (`fluid_tank`, `item_slot`, `forge_energy_storage`, `entity_handler`):** `recipeHandlerIO` (`IN`), `isDistinct` (`0b`), `slotNames`, `recipeLogics`.
- **Capability traits:** `guiIO` (`BOTH`) and `capabilityIO` (`{ internal, frontIO, backIO, leftIO, rightIO, topIO, bottomIO }`, default `BOTH`). For horizontal fronts, `rightIO = front.getClockWise()` and `leftIO = front.getCounterClockWise()`. For vertical fronts or null-side queries, faces other than front/back use `internal`. A `NONE` face still returns an inert capability wrapper (not `null`), so Create pipes likely visually connect without transferring fluid.
- **`fancyRendererSettings` trap:** Enabling it syncs tank contents to clients **and draws a full-block translucent fluid cube over the machine**. Jade reads tank data server-side, so omit `fancyRendererSettings` unless client rendering needs it; `{ _enable: 1b, isWhiteList: 1b }` (capital `L`, unlike `isWhitelist`) with no `filters` syncs without drawing.

## `stateMachine` & Renderers

`stateMachine = { root: <state> }`. Root always keeps name `base`; `children` **replaces** default children (`working` > `waiting`, `suspend`). Disabled toggle settings inherit from parent states.

| State Key | Type | Default | Notes |
|---|---|---|---|
| `name` | string | `base` | Target for `setMachineState`; unknown names fall back to root |
| `children` | list of states | `[]` if omitted | Explicitly declare every state name scripts set |
| `renderer` | toggle renderer | root: empty | Static block model |
| `shape` | toggle `{ _enable, aabbs: [{ min:[d,d,d], max:[d,d,d] }] }` | full block | **Doubles** authored for north front, rotated with facing |
| `lightLevel` | toggle `{ _enable, value: int }` | `0` | Emitted block light |
| `renderingBox` | toggle `{ _enable, value: AABB }` | off | Out-of-block render culling box (format untraced) |
| `machineSound` | toggle `{ _enable, sound, soundSource, loop, loopWithShuffle, delay, volume, pitch }` | off | `soundSource` encoding untraced |
| `machineFXs` | toggle | off | Photon VFX list (format untraced) |
| `isGlobalVisible` | byte | `0b` | Bypass frustum culling |
| `renderingRadius` | int | `64` | Render distance in blocks |
| `rotationRenderer` | toggle renderer | off | `.cm` only ([MBD2 Kinetic Machines](mbd2-kinetic.md)) |

### Renderer Types (`{ _enable: 1b, value: { type, data: {...} } }`)
Unknown renderer `type` silently decodes to `empty` (invisible, zero error); dedicated servers ignore renderers. **Generated files use `json_model` or `geckolib_model` directly** instead of editor-dependent `ui_resource_renderer`.

| `type` | `data` Keys |
|---|---|
| `json_model` | `modelLocation` (any resource-pack / KubeJS model ID; LDLib registers standalone automatically) |
| `ui_resource_renderer` | `resourcePath` (`built-in(mbd:MACHINE)`, `SHAFT`, `COG_WHEEL`, `GEAR_BOX`, etc.) |
| `geckolib_model` | `modelPath`, `texturePath`, `animationPath`, `itemTransformModel`, `scaleWidth`, `scaleHeight`, `useGlowingLayer`, `useTranslucent`, `useEntityGuiLighting`, `scheduleStateAnimation`, `_additional` (named animations) |
| `beacon_beam` | `texture`, `color` (ARGB int), `yOffset`, `height`, `beamRadius`, `glowRadius`, `textureScale`, `viewDistance` |
| `custom_script` | `rendererName`, `data` (KubeJS client script renderer) |
| `renderer_group` | `renderers` (element schema untraced) |
| `empty` | None |

## Untraced Fields (Open)

Exact NBT layouts remain untraced for `renderer_group.renderers`, `renderingBox.value`, `machineFXs`, `itemFilterSettings.filterItems`, `machineSound.soundSource`, non-empty `itemTooltips`, and `.rt` `icon`.

## Sources

- Multiblocked2 `21.1.3` (`ConfigBlockProperties`, `ConfigItemProperties`, `ConfigMachineSettings`, `TraitDefinition`, `MachineState`, `StateMachine`) and LDLib2 `2.2.46.a`.
- Archived v1 monolith: [archive/v1-snapshots/apis/mbd2-file-format.md](../../archive/v1-snapshots/apis/mbd2-file-format.md).
