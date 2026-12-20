---
type: Scripting API
title: MBD2 machine file format
description: The plain-NBT machine files Multiblocked2 loads (.sm, .mb, .cm, .rt), written by a generator instead of the editor: folders, encoding rules, every definition section with keys, types, enum names and defaults, traits, states and renderers, what fails silently, and what reloads or breaks worlds.
tags: [factories, multiblock, machines, tools]
mods: { mbd2: "21.1.3", ldlib2: "2.2.51", create: "6.0.10" }
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:04Z }
sources:
  - id: src
    resource: https://github.com/Low-Drag-MC/Multiblocked2
    title: Multiblocked2 source, branch 1.21 at 972c48a (mod_version 21.1.3, the installed version), clone in reference/source/multiblocked2, read 2026-11-21
  - id: ldlib
    resource: https://github.com/Low-Drag-MC/LDLib2
    title: LDLib2 source at 6cc1f974 ("v2.2.46.a", the installed version), clone in reference/source/ldlib2, read 2026-11-21
  - id: jar
    resource: ../../minecraft/mods/Multiblocked2-1.21-1.21.1-21.1.3-all.jar
    title: Installed Multiblocked2 jar, spot checks of ConfigKineticMachineSettings, CreateMachineState and MBDKineticInstance with tools/jar.js (2026-11-21)
  - id: truth
    resource: ../../minecraft/ldlib2/assets/mbd2/machine/new.sm
    title: An editor-saved single machine (mbd2:new_machine, 2026-11-21), decoded with an NBT dump script; a local file, not in git
---

# Summary

Multiblocked2 machine files are **plain, uncompressed NBT** with a flat schema keyed by Java field names, so a Node generator can write them from JSON specs kept in git (the author's call, 2026-11-21: no machine is made by hand in the editor). This concept is the generator's reference. Everything here is read from the source at the installed version and checked against one editor-saved file;[^truth] **the generated `gas_vent.cm` (41a9f7b, `minecraft/ldlib2/assets/mbd2/create_machine/`) was placed, used and wrenched in game by the author on 2026-11-22** (see [Gases](/gameplay/gases/index.md)). The source clone matches the installed jar where it was spot-checked.[^jar] Paths `M:` are under `src/main/java/com/lowdragmc/mbd2/` in the MBD2 source,[^src] `L:` under `src/main/java/com/lowdragmc/lowdraglib2/` in LDLib2.[^ldlib] Create kinetic machines (shaft faces, stress, the rotating model) are in [MBD2 kinetic machines](/apis/mbd2-kinetic.md); events, recipes and patterns in [MBD2 machines](/apis/mbd2-machines.md).

# Files and folders

| Kind | Folder under `minecraft/ldlib2/assets/mbd2/` | Suffix | `meta.name` | Definition |
|---|---|---|---|---|
| Single machine | `machine/` | `.sm` | `single_machine_project` | `MBDMachineDefinition` (`M:common/machine/definition/MBDMachineDefinition.java:76-77`) |
| Multiblock | `multiblock/` | `.mb` | (not read) | `MultiblockMachineDefinition` (`…/MultiblockMachineDefinition.java:52-53`) |
| Create kinetic machine | `create_machine/` | `.cm` | `create_machine_project` | `CreateKineticMachineDefinition` (`M:integration/create/machine/CreateKineticMachineDefinition.java:38-40`), registered only when Create is loaded |
| Recipe type | `recipe_type/` | `.rt` | (not read) | `MBDRecipeType` (`M:common/CommonProxy.java:117-119`) |

- The base folder is `<game dir>/ldlib2/assets/mbd2` (`L:LDLib2.java:50-54`, `M:MBD2.java:39-41`). The loader walks each type's folder **recursively** and reads every file whose name ends with the suffix (`M:utils/FileUtils.java:21-26`). The file name doesn't matter; only `data.definition.id` does.[^src]
- The folder is git-ignored today (`.gitignore` denies `minecraft/*`; checked with `git check-ignore`). Generated files need an allow-list entry, or the generator runs as a build step; the generator's design decides which.
- A dedicated server loads the same files (common proxy), so it needs them too; the client also needs the models, textures and lang the files name (`M:common/CommonProxy.java:63-93, 204-215`).[^src]

# Container

- Root: a compound with an empty name. `NbtIo.read(Path)` reads it **uncompressed** (`M:utils/FileUtils.java:26`). A gzipped, truncated or non-compound file throws `IOException`, which the loader swallows (lines 30, 35): **the machine is skipped with no log line**. Any other exception (duplicate id, a bad id string, a null from a bad enum later) is not caught and breaks mod loading.[^src]
- Envelope, as the editor writes it (`L:editor/project/IProject.java:116-130`; `M:common/gui/editor/MachineProject.kt:92-94`):[^ldlib][^src]

```
{ meta: { suffix: ".cm", version: "1.0", name: "create_machine_project" },
  data: { definition: { id: "faetouched:…", … } } }
```

- The loader reads only `data.definition` (`MBDMachineDefinition.java:220-242`); `meta` is for the editor. Write it anyway, so the editor can open a file for inspection. The ground-truth file has exactly these two top-level keys and only `definition` under `data`.[^truth]
- `.mb` adds siblings of `definition` under `data` for the pattern: `placeholders` (`{holders:[…], x, y, z, pattern:int[]}`), `layer_axis` (`X|Y|Z`, default `Y`), `aisle_repetitions` (int pairs per layer) and `shape_infos` (`MultiblockMachineDefinition.java:123-170`; `M:common/gui/editor/MultiblockMachineProject.kt:59-111`). Each holder's predicates are references into the editor's predicate library, whose storage wasn't traced, so **a multiblock generator isn't covered yet** (an open question).[^src]
- `.rt`: `data = { recipe_type: {…}, ui: <UI template> }` (`M:common/gui/editor/RecipeTypeProject.kt:54-58`). Keys: `registryName` (string id, required, never `mbd2:dummy`), `icon` (format not traced), `fuelRecipeConfig` (toggle with `fuelRecipeTypes`, a list of ids), `isXEIVisible` (byte, 1), `isProxyRecipeXEIVisible` (byte, 0), `proxyRecipeTypes` (list of recipe type ids), `uiTemplate` (`M:api/recipe/MBDRecipeType.java:91-121, 216-225`). The id is also registered as a vanilla recipe type and serializer (`CommonProxy.java:211-214`).[^src]

# Encoding rules

LDLib2's persistence (`L:utils/PersistedParser.java`, `L:syncdata/`):[^ldlib]

- **Key = the Java field name** (or the annotation's `key`); superclass fields come first (`PersistedParser.java:30-43, 330-352`).
- **A missing key keeps the Java default; unknown keys are ignored.** A file can be as sparse as wanted: only `id` is required. The generator should still write the keys it means, since defaults are code, not data. **The one exception is a state's `children`:** it is always cleared and rebuilt from the file, so leaving it out (or leaving out `stateMachine`) leaves no child states (see "stateMachine, states and renderers").
- Types: boolean = byte `0b`/`1b`; int, float, double as named (any numeric tag reads as any numeric type, but write the editor's types); `ResourceLocation` = string `ns:path`, lowercase; lists = list tags.
- **Enums = the string of `name()`**, or `getSerializedName()` for a `StringRepresentable` enum (`L:syncdata/accessor/direct/EnumAccessor.java:47-53`). **An unknown name sets the field to null** without an error (lines 22-37, 61-68): a later crash or silent wrong behaviour. MBD2's own enums (`RotationState`, `IO`, `RotationFacing`, `ConnectionType`) serialize by plain upper-case name; `IO` has a lower-case `name` field (`import`, …) that is **not** used, so write `IN`, `OUT`, `BOTH`, `NONE` (`M:api/capability/recipe/IO.java:11-15`). Vanilla `Rarity` is `StringRepresentable`: `common`, `uncommon`, `rare`, `epic`.
- **Toggles** (`IToggleConfigurable`: renderers, shape, light, creative tab, filters, auto IO, recipe logic, part settings) are compounds `{ _enable: byte, …fields }`. `deserializeNBT` sets enabled from `_enable` and reads the other fields only if enabled (`L:configurator/IToggleConfigurable.java:59-77`). **A toggle written without `_enable` reads as disabled, even with fields.** A toggle key left out entirely keeps the Java default object, which is enabled for `creativeTab`, `recipeLogicSettings` (`ConfigRecipeLogicSettings.java:43`) and the default root state's `renderer` (empty), `shape` (full block) and `lightLevel` (0) (`StateMachine.java:38-41`), and disabled elsewhere.
- **Lists replace, they don't merge:** the collection accessor clears the Java list and refills it from the file (`L:syncdata/accessor/arraylike/CollectionAccessor.java:66, 87`); an element that fails to parse becomes null. This matters for `traitDefinitions` (see Traits) and for a state's `children`.
- Polymorphic values are `{ type: "<registered name>", …}`: traits flat beside `type`, renderers as `{ type, data: {…} }`.

# `data.definition`

| Key | NBT | When read | Notes |
|---|---|---|---|
| `id` | string | at load | **Required**, lowercase `ns:path`, any namespace; the block, item and block entity type are all registered under it (`MBDMachineDefinition.java:223, 267-276`) |
| `blockProperties` | compound | at load | below |
| `itemProperties` | compound | at load | below |
| `stateMachine` | compound `{root: state}` | at load | below |
| `machineSettings` | compound | post task | below |
| `recipeLogicSettings` | toggle | post task | if the key is absent, the loader reads `machineSettings` as an old-format tag and recipe logic ends up off (lines 229-236); write `{_enable:0b}` for a machine without recipes |
| `partSettings` | toggle | post task | `.sm` and `.cm` only; `{_enable:0b}` for a plain machine |
| `kineticMachineSettings` | compound | at load | `.cm` only ([kinetic machines](/apis/mbd2-kinetic.md)) |
| `multiblockSettings` | compound | post task | `.mb` only: `catalyst` toggle, `showUIOnlyFormed` (byte, 1), `showUIWhenClickStructure` (byte, 0) (`…/config/ConfigMultiblockSettings.java`) |

The post task runs at `FMLLoadCompleteEvent` on a client and from `WorldLoaderMixin` on a dedicated server (`CommonProxy.java:181-189`; `M:core/mixins/WorldLoaderMixin.java:20-31`).[^src] Every single and kinetic machine is created as an `MBDPartMachine` with part settings off, since `partSettings` is never null for them (`MBDMachineDefinition.java:161, 327-329`); harmless.

## blockProperties

`M:common/machine/definition/config/ConfigBlockProperties.java:47-162`; all optional; read when the block is built, so changes need a restart.[^src]

| Key | Type | Default |
|---|---|---|
| `rotationState` | enum `ALL` (property `facing`, 6 directions), `NONE` (no property; front treated as north), `Y_AXIS` (vertical only), `NON_Y_AXIS` (`facing`, horizontal) (`M:api/block/RotationState.java:10-14`) | `NON_Y_AXIS` |
| `renderTypes` | compound `{solid, cutout, cutoutMipped, translucent}` of bytes | `cutout` 1b, others 0b |
| `useAO`, `hasCollision`, `canOcclude` | byte | 1b |
| `ignitedByLava`, `isAir`, `isSuffocating`, `emissive`, `transparent`, `forceSolid`, `replaceable`, `noParticleOnBreak`, `canBeWaterlogged`, `collisionShapeFullBlock` | byte | 0b |
| `friction`, `speedFactor`, `jumpFactor`, `destroyTime`, `explosionResistance` | float | 0.6, 1, 1, 1.5, 6 |
| `blockSound` | compound `{volumeIn, pitchIn: float; breakSound, stepSound, placeSound, hitSound, fallSound: sound id}` | stone sounds |

`hasCollision` true also calls `noOcclusion()`, so machine blocks don't occlude neighbours by default.

## itemProperties

`…/config/ConfigItemProperties.java:37-70`:[^src] `useBlockLight` (1b), `isGui3d` (1b), `maxStackSize` (int 1-64, 64), `rarity` (`common`), `itemTooltips` (list of text components: a string, or a compound such as `{translate:"key"}`; only the empty list is confirmed), `renderer` (toggle renderer; `_enable:0b` uses the state renderer), `creativeTab` (toggle `{_enable, value: tab id}`; **enabled with `minecraft:redstone_blocks` when the key is missing**; `{_enable:0b}` keeps the item out of every tab). Recipe viewers and the creative tab: [MBD2 machines](/apis/mbd2-machines.md) "Names, creative tabs and recipe viewers".

## machineSettings

`…/config/ConfigMachineSettings.java:87-154`:[^src]

| Key | Type | Default | Notes |
|---|---|---|---|
| `machineLevel` | int | 0 | read by the `machineLevel` recipe condition |
| `hasUI` | byte | **1b** | a right click opens the default "Machine UI" screen; write 0b for a machine without a screen |
| `dropMachineItem` | byte | 1b | |
| `signalConnection` | compound of bytes `frontConnection`, `backConnection`, `leftConnection`, `rightConnection`, `topConnection`, `bottomConnection` | all 0b | redstone connection per side |
| `uiTemplate` | compound | null = the default screen | a large UI tree; leave it out |
| `traitDefinitions` | list of trait compounds | empty | below |
| `blueprints`, `photonFXs` | (internal) | | the editor writes `{payload:[], uid:0}`,[^truth] while the source serializes an element count (lines 165-186); **leave both out** |

## Traits

Each entry of `traitDefinitions` is `{ type: "<name>", …fields flat }` (`M:common/trait/TraitDefinition.java:57-64`). **An unknown type decodes to the empty trait without an error** (line 63), so a typo silently drops the tank.[^src] Types available in this pack (the integration ones for AE2, Mekanism, Ars Nouveau, Astral Sorcery, Botania, Nature's Aura and PneumaticCraft register only with their mods, none installed):

| `type` | Class | Own keys and defaults |
|---|---|---|
| `fluid_tank` | `FluidTankCapabilityTraitDefinition.java:57-86` | `tankSize` int 1 (number of tanks), `capacity` int 1000 (mB per tank), `allowSameFluids` 1b, `fluidFilterSettings` toggle `{_enable, isWhitelist:1b, matchComponent:0b, filterFluids:[FluidStack], filterTags:["ns:tag"]}` (tag ids without `#`, resolved live, so data-pack tags work; the filter applies to every fill, pipes and auto IO included: `FluidFilterSettings.java:22-65`, `FluidTankCapabilityTrait.java:126-127`), `autoIO` toggle `{_enable, frontIO…bottomIO: IO (NONE), interval: 20}`, `autoInput`/`autoOutput` toggles `{_enable, range: AABB, interval: 20, speed: 1}` (pick up and place fluid source blocks), `fancyRendererSettings` toggle |
| `item_slot` | `ItemSlotCapabilityTraitDefinition.java:56-79` | `slotSize` 1, `allowSameItems` 1b, `slotLimit` 64, `ignoreItemStackLimit` 0b, `dropItems` 1b, `itemFilterSettings` (toggle `{_enable, isWhitelist, ...}`; an enabled whitelist with empty lists refuses every item, since `matches` returns `!isWhitelist` when nothing is listed: `common/trait/item/ItemFilterSettings.java:24-73`, applied by the storage in `ItemSlotCapabilityTrait.java:120-129`), `autoIO`, `autoWorldInput`, `autoWorldOutput`, `itemRendererSettings` |
| `forge_energy_storage` | `ForgeEnergyCapabilityTraitDefinition.java:58-77` | `capacity` 5000, `maxReceive` 5000, `maxExtract` 5000, `autoIO`, `fancyRendererSettings` |
| `entity_handler` | `EntityHandlerTraitDefinition.java:35-40` | `area` AABB (-1,-1,-1 to 2,2,2) |
| `!create_rotation` | `CreateRotationTrait.java:35-41` | none (one shared definition; at most one per machine) |
| `empty` | `TraitDefinition.java:30` | none |

- Common keys (`TraitDefinition.java:74-86`): `name` (string, default the type name; **saved data and `getTraitByName` are keyed by it**, so keep names unique and stable), `priority` (int 0, higher first), `keepDataOnDrop` (byte 0).
- Recipe traits (`fluid_tank`, `item_slot`, `forge_energy_storage`, `entity_handler`) add `recipeHandlerIO` (IO, `IN`), `isDistinct` (0b), `slotNames` and `recipeLogics` (lists of strings) (`RecipeCapabilityTraitDefinition.java:15-29`).
- Capability traits (`fluid_tank`, `item_slot`, `forge_energy_storage`) add `guiIO` (IO, `BOTH`) and `capabilityIO` `{internal, frontIO, backIO, leftIO, rightIO, topIO, bottomIO}`, each an IO name, all `BOTH` by default (`M:common/trait/CapabilityIO.java:21-35`). Faces are machine-relative: with a horizontal front, `rightIO` is `front.getClockWise()` and `leftIO` `front.getCounterClockWise()`; with a vertical front every face but front and back uses `internal`, as does a query with no side (lines 59-86). The NeoForge capability is registered on every machine's block entity type, and a face set to `NONE` still returns an inert handler rather than none (`SimpleCapabilityTraitDefinition.java:34-50`; `FluidHandlerWrapper.java:45-111`). Create connects a pipe to any face whose capability isn't null (`FluidPropagator.hasFluidCapability`, read in the Create jar), so a pipe at a `NONE` face likely draws a connection but moves nothing (from the code, not seen in game).
- `fancyRendererSettings` turns on client sync of a tank's contents (`FluidTankCapabilityTrait.java:91-93`) **and draws the fluid**: enabled with its defaults, it renders a full-block translucent cube of the tank's fluid over the machine whenever the tank isn't empty, in every state (`FluidFancyRendererSettings.java:44-89`, `FancyRendererSettings.java:24-66`). Jade's fluid tooltip reads server data only, so leave it out unless the client needs the contents; `{_enable:1b, isWhiteList:1b}` with no `filters` syncs without drawing (note `isWhiteList`, unlike the filter's `isWhitelist`: a wrong key is ignored silently).
- **Light:** an MBD2 machine block lets light and sky through: `hasCollision` adds `noOcclusion()` (`ConfigBlockProperties.java:174-178`) and `MBDMachineBlock.propagatesSkylightDown` is true unless the block is waterlogged (`MBDMachineBlock.java:377-380`). No setting changes it; MBD2 also has no tool requirement for drops (add a mining tag from a script for the right tool to be fast).
- **Write `{type:"!create_rotation"}` first in every `.cm` list.** `loadFactory` adds the mandatory trait before the post task, but the post task then replaces the list with the file's (`CreateKineticMachineDefinition.java:88-101`), so a file without it ends without it. It serves only Create rotation recipe conditions and the stress bar; editor files always have it.

## stateMachine, states and renderers

`stateMachine = { root: <state> }` (`…/config/StateMachine.java:76-86`). The root starts from Java defaults (`base` > `working` > `waiting`, plus `suspend`; for a `.cm` the class is `CreateMachineState`), then the file's root fields are read and **its `children` list replaces the default children; a missing list means none** (`MachineState.java:136-150`; a file without `stateMachine` gets an empty compound, `MBDMachineDefinition.java:226`, so it loses them too). Write the child states the machine's scripts use. The root keeps the name `base`; children take theirs from the file.[^src]

State keys (`MachineState.java:58-134`; all seen in the ground truth[^truth]):

| Key | Type | Default | Notes |
|---|---|---|---|
| `name` | string | | the name scripts pass to `setMachineState`; an unknown name falls back to the root (`StateMachine.java:105-107`) |
| `children` | list of states | | default single-machine tree: `base` > `working` > `waiting`, and `suspend` |
| `renderer` | toggle renderer | root: empty (invisible) | the static model |
| `shape` | toggle `{_enable, aabbs:[{min:[d,d,d], max:[d,d,d]}]}` | full block | **doubles**, authored for a north front and rotated with the facing (`ToggleShape.java:14-56`) |
| `lightLevel` | toggle `{_enable, value:int}` | 0 | |
| `renderingBox` | toggle `{_enable, value: AABB}` | off | how far the model may draw beyond its block (value format not traced) |
| `machineSound` | toggle `{_enable, sound, soundSource, loop, loopWithShuffle, delay, volume, pitch}` | off | `ToggleMachineSound.java:44-61`; `soundSource` serialization not traced |
| `machineFXs` | toggle | off | Photon effects; list format not traced |
| `isGlobalVisible` | byte | 0b | |
| `renderingRadius` | int | 64 | |
| `rotationRenderer` | toggle renderer | | `.cm` only (`CreateMachineState.java:29-32`); [kinetic machines](/apis/mbd2-kinetic.md) |

A disabled setting inherits from the parent state, so only the root needs a renderer. A toggle renderer is `{_enable:1b, value:{type:"<name>", data:{…}}}`. On a client an **unknown renderer `type` decodes to the empty renderer: invisible, no error**; a dedicated server ignores renderers entirely (`L:client/renderer/IRenderer.java:78-86`).[^ldlib]

| `type` | `data` keys |
|---|---|
| `json_model` | `modelLocation` (model id, default `minecraft:block/furnace`); any model the resource manager sees, KubeJS assets included; LDLib registers it as a standalone model itself (`L:client/renderer/impl/IModelRenderer.java:46-50, 112-131, 254-258`) |
| `ui_resource_renderer` | `resourcePath`, e.g. `built-in(mbd:MACHINE)`, resolved through the editor's resource library (`UIResourceRenderer.java:46-60`); built-in names: `MACHINE`, `MACHINE_UNFORMED`, `MACHINE_FORMED`, `MACHINE_WAITING`, `MACHINE_WORKING`, `GEAR_BOX`, `PEDESTAL`, and with Create `SHAFT`, `COG_WHEEL`, `COG_WHEEL_SHAFTLESS`, `LARGE_COG_WHEEL`, `LARGE_COG_WHEEL_SHAFTLESS` (`M:client/MBDRenderers.java:14-43`), each wrapping a `json_model` |
| `renderer_group` | `renderers` (element format not traced) |
| `geckolib_model` | `modelPath`, `texturePath`, `animationPath`, `itemTransformModel`, `scaleWidth`, `scaleHeight`, `useGlowingLayer`, `useTranslucent`, … (`M:integration/geckolib/GeckolibRenderer.java:94-136`) |
| `beacon_beam` | `texture`, `color` (ARGB int), `yOffset`, `height`, `beamRadius`, `glowRadius`, `textureScale`, `viewDistance` |
| `custom_script` | `rendererName`, `data` (a renderer registered from a KubeJS client script) |
| `empty` | none |

**Generated files use `json_model` directly**: a `built-in(…)` name depends on the editor's resource provider having loaded, and an unknown one resolves to empty.

# What a generator must validate

MBD2 reports almost nothing, so the generator checks before writing:

1. Uncompressed NBT, a compound root (a gzipped file is skipped silently).
2. `id` present, lowercase, unique across every `.sm`, `.cm` and `.mb` (a duplicate throws `IllegalStateException` and stops the game loading: `M:api/registry/MBDRegistry.java:69-77`), not another mod's block id, and confirmed in `reference/dumps/extra-ids.txt` (or a fresh dump) before any pack file names it.
3. Every trait `type` is one of the six above; trait `name`s unique and stable.
4. Every enum value an exact member name (lists in this concept and in [kinetic machines](/apis/mbd2-kinetic.md)).
5. Every toggle has `_enable`; every state the scripts name is written in `children` (a missing list means no child states).
6. Every renderer `type` registered; every model id exists (in Create's jar, `minecraft/kubejs/assets/` or a resource pack), and so do its textures.
7. No unparseable list elements; no `blueprints`, `photonFXs` or `proxyControllerCapabilities`.
8. `.cm`: `!create_rotation` first in the traits, `rotationRenderer` set on the root state, `rotationState` consistent with `frontRotation`.
9. `recipeLogicSettings:{_enable:0b}` unless the machine has recipes, and `hasUI` written either way: `0b` for no screen, but `1b` for a machine whose right-click a script answers. With `hasUI:0b` the block passes the click on the client, which then predicts the held item's use (a ghost block placed against it); with `1b` the client gets SUCCESS, and an `onOpenUI` handler calling `e.event.setCanceled(true)` stops MBD2's default screen on the server (the kinetic gas vent, 2026-11-21).

After a run, the only positive signals in game are the log's `Loading machines` line (`CommonProxy.java:130`, no per-machine line) and `/give <id>`. Decoding the output and comparing it with an editor-saved file catches format drift after an MBD2 update.

# Minimal `.cm`

Types: (c) compound, (s) string, (b) byte, (i) int, (f) float, (l) list. Everything not written keeps its default, except the state children (none here: the vent has one look). The model choices are explained in [kinetic machines](/apis/mbd2-kinetic.md); `faetouched:…` ids and the gas tag are placeholders until confirmed.

```
{ meta: { suffix: ".cm", version: "1.0", name: "create_machine_project" },
  data: { definition: {
    id: "faetouched:<machine>",                                         (s)
    kineticMachineSettings: { isGenerator: 0b, torque: 4.0f, frontRotation: "FRONT",
                              hasBackRotation: 1b, maxRPM: 256, connectionType: "SHAFT" },
    blockProperties: { rotationState: "NON_Y_AXIS" },
    itemProperties: { creativeTab: { _enable: 1b, value: "minecraft:redstone_blocks" } },
    stateMachine: { root: {
      name: "base", children: [],                                       (l) replaces working/waiting/suspend
      renderer:         { _enable: 1b, value: { type: "json_model", data: { modelLocation: "faetouched:block/<casing>" } } },
      rotationRenderer: { _enable: 1b, value: { type: "json_model", data: { modelLocation: "create:block/shaft" } } } } },
    machineSettings: { hasUI: 0b, traitDefinitions: [
      { type: "!create_rotation" },
      { type: "fluid_tank", name: "gas", capacity: 4000, recipeHandlerIO: "NONE",
        capabilityIO: { internal: "BOTH", frontIO: "NONE", backIO: "NONE", leftIO: "BOTH",
                        rightIO: "BOTH", topIO: "BOTH", bottomIO: "BOTH" },
        fluidFilterSettings: { _enable: 1b, isWhitelist: 1b, filterTags: [ "<confirmed fluid tag>" ] } } ] },
    recipeLogicSettings: { _enable: 0b },
    partSettings: { _enable: 0b } } } }
```

# Reloading and restarting

| Change | Needs |
|---|---|
| A new, removed or renamed file, or a changed `id` | a **full restart**: registries are open only while MBD2 constructs (`CommonProxy.java:127-145, 204-215`) |
| `blockProperties` (including `rotationState`), `maxStackSize`, `rarity` | a restart: they're baked into the block and item |
| States and renderers, traits, recipe logic, `kineticMachineSettings`, tooltips | `/mbd2 reload_machine_projects`, which re-reads every file-loaded definition (`MBDMachineDefinition.java:247-265`). It works **only in singleplayer, with permission level 2** (`M:common/ServerCommands.java:24`), never registers new machines, and skips machines registered from KubeJS. Placed machines keep traits they already built, apart from values read live (tank capacity, filter); new or reloaded block entities take the new list |
| A new model id in a renderer | F3+T (the standalone model is registered at a model reload); edits to an existing model JSON also need only F3+T |

# What breaks existing worlds

A machine's block entity saves under `managed`, keys `<field>` for the machine (`customName`, `customData`, `machineState`, `runtimeValues`, signals, `recipeLogic`) and `trait.<name>.<field>` for traits, e.g. `trait.gas.storages` (`MBDMachine.java:115-175, 680-681`; `L:syncdata/holder/IPersistManagedHolder.java:17-52`); a kinetic machine also saves Create's own kinetic data.[^src][^ldlib]

- **Changing an `id` or deleting a file** removes the block, item and block entity type: placed machines and items of that id are lost like any removed mod's content. Keep retired machines' files.
- **Renaming a trait** orphans its saved data (the tank empties); order and priority don't matter. Adding a trait starts empty; a removed trait's data is ignored.
- **Shrinking a tank** is safe: loading re-applies the definition's capacity and spills the excess (`FluidTankCapabilityTrait.java:112-140`). A changed `tankSize` against a saved array of another length is untested.
- **Changing `rotationState`** changes which block-state properties exist; placed blocks take the new property's default (vanilla palette behaviour, not tested).

# Open questions

- Closed: the generated `gas_vent.cm` was loaded in game on 2026-11-22 (placed, used and wrenched by the author); other generated file types (`.sm`, `.mb`, `.rt`) haven't been loaded in game.
- How `.mb` pattern predicates are stored (needed before factories are generated).
- Exact formats not traced: `renderer_group.renderers`, `renderingBox.value`, `machineFXs`, `itemFilterSettings`, the `soundSource` value, a non-empty `itemTooltips` list, the `.rt` `icon`.
- What a missing `id` does (`ResourceLocation.parse("")` may register `minecraft:`): never write one without it.
- Whether Create pipes draw a connection toward a face whose IO is `NONE` (likely yes, moving nothing; see Traits).

[^src]: Multiblocked2 source at the installed version; paths and lines as given in each section.
[^ldlib]: LDLib2 source at the installed version: `PersistedParser`, `EnumAccessor`, `CollectionAccessor`, `IToggleConfigurable`, `IRenderer`, `IModelRenderer`, `IPersistManagedHolder`, `IProject`.
[^jar]: Installed jar: `ConfigKineticMachineSettings` field names, `CreateMachineState` and `MBDKineticInstance` bytecode, and (by the reviewer) the `integration/create/machine` class list and `ConfigMachineSettings` fields.
[^truth]: The editor-saved `new.sm`, decoded to depth 14: every key of `machineSettings`, `itemProperties`, `recipeLogicSettings`, `blockProperties` and the four default states, with their NBT types (AABB bounds as doubles; `blueprints` and `photonFXs` as `{payload, uid}`).
