---
title: MBD2 File Format & Generator
summary: Plain-NBT container rules for .sm/.mb/.cm/.rt files, LDLib2 persistence traps, tools/mbd2-gen.js validation checks, and minimal .cm template.
kind: reference
status: active
updated: 2026-12-20
covers:
  - tools/mbd2-gen.js
  - mbd2/machines/*.json
  - minecraft/ldlib2/assets/mbd2/**
relates_to:
  - knowledge/technical/mbd2/mbd2-nbt-reference.md
  - knowledge/technical/mbd2/mbd2-kinetic.md
  - knowledge/technical/mbd2/mbd2-kubejs-and-testing.md
---

# MBD2 File Format & Generator

Multiblocked2 machine files are **plain, uncompressed NBT** keyed by Java field names. Faetouched generates them deterministically from JSON specs (`mbd2/machines/*.json`) using `tools/mbd2-gen.js` rather than hand-editing them in MBD2's in-game editor (author call, 2026-11-21). Generated `faetouched:gas_vent` (`minecraft/ldlib2/assets/mbd2/create_machine/gas_vent.cm`) was placed, used, and wrenched in game on 2026-11-22.

## File Kinds & Folder Layout

Base folder: `minecraft/ldlib2/assets/mbd2/` (`CommonProxy` loads recursively on both client and dedicated server). Filenames are arbitrary — only `data.definition.id` sets the registry ID.

| Kind | Subfolder | Suffix | `meta.name` | Java Definition |
|---|---|---|---|---|
| Single machine | `machine/` | `.sm` | `single_machine_project` | `MBDMachineDefinition` |
| Multiblock | `multiblock/` | `.mb` | *(unread)* | `MultiblockMachineDefinition` |
| Create kinetic machine | `create_machine/` | `.cm` | `create_machine_project` | `CreateKineticMachineDefinition` (Create only) |
| Recipe type | `recipe_type/` | `.rt` | *(unread)* | `MBDRecipeType` |

Generated `create_machine/` files are explicitly allow-listed in `.gitignore` so both headless runs and players receive them; clients also require the referenced models, textures, and lang entries under `minecraft/kubejs/assets/`.

## NBT Container & Envelopes

- **Uncompressed root compound:** `NbtIo.read(Path)` reads uncompressed NBT with an empty root name. A gzipped, truncated, or non-compound file throws `IOException` which MBD2 **swallows silently with zero log output**. Uncaught exceptions (duplicate `id`, bad ID syntax, null enum crash) abort mod loading.
- **Machine envelope (`.sm` / `.cm`):**
  ```text
  { meta: { suffix: ".cm", version: "1.0", name: "create_machine_project" },
    data: { definition: { id: "faetouched:<id>", ... } } }
  ```
  The loader reads only `data.definition`; writing `meta` keeps files inspectable in MBD2's editor.
- **Multiblock envelope (`.mb`):** Adds siblings beside `definition` under `data`: `placeholders` (`{holders:[...], x, y, z, pattern:int[]}`), `layer_axis` (`X|Y|Z`, default `Y`), `aisle_repetitions` (int pairs per layer), and `shape_infos`. Because holder predicate library references are not yet traced, `tools/mbd2-gen.js` does not yet generate `.mb` files.
- **Recipe type envelope (`.rt`):** `data = { recipe_type: {...}, ui: <UI template> }` with `registryName` (required, never `mbd2:dummy`), `icon`, `fuelRecipeConfig` (`fuelRecipeTypes`), `isXEIVisible` (`1b`), `isProxyRecipeXEIVisible` (`0b`), `proxyRecipeTypes`, and `uiTemplate`. Registers as a vanilla recipe type and serializer.

## LDLib2 Persistence Rules & Silent Traps

1. **Java field names & sparse defaults:** Missing keys retain Java defaults and unknown keys are silently ignored. **Exception:** a state's `children` list is always cleared and rebuilt from NBT — omitting `children` (or `stateMachine`) strips default child states (`working`, `waiting`, `suspend`).
2. **Primitive types:** Booleans are bytes (`0b`/`1b`); `ResourceLocation` values are lowercase `ns:path` strings; `tools/mbd2-gen.js` encodes explicit numeric wrappers (`{"f": n}` float, `{"d": n}` double, `{"b": n}` byte, `{"l": n}` long).
3. **Enums fail silently to `null`:** LDLib2 reads `Enum.name()` (or `getSerializedName()` for `StringRepresentable`). Unknown names assign `null` with no warning. MBD2 enums (`RotationState`, `IO`, `RotationFacing`, `ConnectionType`) use **UPPERCASE** (`IN`, `OUT`, `BOTH`, `NONE`, not `IO`'s lowercase display field). Vanilla `Rarity` uses lowercase (`common`, `uncommon`, `rare`, `epic`).
4. **Toggle compounds (`IToggleConfigurable`):** `{ _enable: 1b, ... }`. **Omitting `_enable` decodes as disabled even when inner fields are populated.** Omitting the entire toggle key keeps Java defaults (enabled for `creativeTab`, `recipeLogicSettings`, and root state `renderer`/`shape`/`lightLevel`; disabled elsewhere).
5. **Lists replace, never merge:** `traitDefinitions` and state `children` wipe the Java list before deserializing; unparseable elements become `null`.
6. **Polymorphic compounds:** Traits place fields flat beside `type`; renderers wrap fields inside `{ type, data: {...} }`.

## Nine Checks Enforced by `tools/mbd2-gen.js`

Because MBD2 fails silently on almost every schema mistake, `node tools/mbd2-gen.js` validates every spec before writing (use `--check` for byte-identical drift verification and `--decode <file>` to inspect any `.sm`/`.cm`/NBT file):

1. Uncompressed NBT compound root.
2. Required lowercase `id`, unique across all `.sm`/`.cm`/`.mb` files (duplicates throw `IllegalStateException` at startup), non-colliding with other mods, and confirmed in `reference/dumps/` or `extra-ids.txt`.
3. Every trait `type` is one of the 6 installed types; trait `name` values are unique and stable.
4. Every enum string matches an exact Java enum member name.
5. Every toggle includes `_enable`; every state name used by scripts is explicitly present in `children`.
6. Every renderer `type` is registered; every referenced model ID and its textures exist.
7. Zero unparseable list elements; omit `blueprints`, `photonFXs`, and `proxyControllerCapabilities`.
8. For `.cm`: `{ type: "!create_rotation" }` appears first in `traitDefinitions`, root `rotationRenderer` is set explicitly, and `rotationState` agrees with `frontRotation`.
9. Explicit `recipeLogicSettings: { _enable: 0b }` when recipeless, and explicit `hasUI`: use `0b` for inert blocks, or **`1b` when a KubeJS `onOpenUI` script intercepts right-clicks** (calling `e.event.setCanceled(true)` on the server) so the client returns `SUCCESS` instead of predicting held-item placement.

> **Verification tip:** MBD2 logs only `Loading machines` with no per-machine line. Verify new machines with `/give <id>` and diff `--decode` output against an editor-saved file after MBD2 updates.

## Minimal Valid `.cm` Template

```text
{ meta: { suffix: ".cm", version: "1.0", name: "create_machine_project" },
  data: { definition: {
    id: "faetouched:<machine>",
    kineticMachineSettings: { isGenerator: 0b, torque: 4.0f, frontRotation: "FRONT",
                              hasBackRotation: 1b, maxRPM: 256, connectionType: "SHAFT" },
    blockProperties: { rotationState: "NON_Y_AXIS" },
    itemProperties: { creativeTab: { _enable: 1b, value: "minecraft:redstone_blocks" } },
    stateMachine: { root: {
      name: "base", children: [],
      renderer:         { _enable: 1b, value: { type: "json_model", data: { modelLocation: "faetouched:block/<casing>" } } },
      rotationRenderer: { _enable: 1b, value: { type: "json_model", data: { modelLocation: "create:block/shaft" } } } } },
    machineSettings: { hasUI: 0b, traitDefinitions: [
      { type: "!create_rotation" },
      { type: "fluid_tank", name: "gas", capacity: 4000, recipeHandlerIO: "NONE",
        capabilityIO: { internal: "BOTH", frontIO: "NONE", backIO: "NONE", leftIO: "BOTH",
                        rightIO: "BOTH", topIO: "BOTH", bottomIO: "BOTH" },
        fluidFilterSettings: { _enable: 1b, isWhitelist: 1b, filterTags: ["<confirmed fluid tag>"] } } ] },
    recipeLogicSettings: { _enable: 0b },
    partSettings: { _enable: 0b } } } }
```

## Open Questions

- Trace `.mb` pattern predicate library references so `tools/mbd2-gen.js` can emit multiblock files.
- Verify generated `.sm`, `.mb`, and `.rt` files in game (only `.cm` is live-verified via `gas_vent.cm`).

## Sources

- `tools/mbd2-gen.js`, Multiblocked2 `21.1.3` source (`972c48a`), LDLib2 `2.2.46.a` (`6cc1f974`), and decoded editor ground truth (`new.sm`).
- Archived v1 monolith: [archive/v1-snapshots/apis/mbd2-file-format.md](../../archive/v1-snapshots/apis/mbd2-file-format.md).
