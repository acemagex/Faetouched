---
title: MBD2 File Format & Generator
summary: Plain-NBT rules for .sm/.mb/.cm/.rt files, multiblock patterns, LDLib2 traps and generator checks. To write a machine spec, start at mbd2/README.md.
kind: reference
status: active
updated: 2026-12-24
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
| Multiblock | `multiblock/` | `.mb` | `multiblock_machine_project` | `MultiblockMachineDefinition` |
| Create kinetic machine | `create_machine/` | `.cm` | `create_machine_project` | `CreateKineticMachineDefinition` (Create only) |
| Recipe type | `recipe_type/` | `.rt` | *(unread)* | `MBDRecipeType` |

Generated `create_machine/`, `multiblock/` and `predicate/` files are explicitly allow-listed in `.gitignore` so both headless runs and players receive them; clients also require the referenced models, textures, and lang entries under `minecraft/kubejs/assets/`.

## NBT Container & Envelopes

- **Uncompressed root compound:** `NbtIo.read(Path)` reads uncompressed NBT with an empty root name. A gzipped, truncated, or non-compound file throws `IOException` which MBD2 **swallows silently with zero log output**. Uncaught exceptions (duplicate `id`, bad ID syntax, null enum crash) abort mod loading.
- **Machine envelope (`.sm` / `.cm`):**
  ```text
  { meta: { suffix: ".cm", version: "1.0", name: "create_machine_project" },
    data: { definition: { id: "faetouched:<id>", ... } } }
  ```
  The loader reads only `data.definition`; writing `meta` keeps files inspectable in MBD2's editor.
- **Multiblock envelope (`.mb`):** adds the siblings below beside `definition` under `data` ([Multiblock Patterns](#multiblock-patterns)).
- **Recipe type envelope (`.rt`):** `data = { recipe_type: {...}, ui: <UI template> }` with `registryName` (required, never `mbd2:dummy`), `icon`, `fuelRecipeConfig` (`fuelRecipeTypes`), `isXEIVisible` (`1b`), `isProxyRecipeXEIVisible` (`0b`), `proxyRecipeTypes`, and `uiTemplate`. Registers as a vanilla recipe type and serializer.

## Multiblock Patterns

How a spec draws one is in [mbd2/README.md](../../../mbd2/README.md). In the file:

- `placeholders` = `{holders: [...], x, y, z, pattern: int[]}`. Cell `i` is `x = i / (sy * sz)`, `y = (i / sz) % sy`, `z = i % sz`; its value is an index into `holders` (`-1`: any block). `x` runs east, `y` up and `z` south with the controller facing north. No holders, or a size of 0, silently gives a single-block machine.
- A holder is `{predicates: [<path>...], isController, facing: "north"}`. Any one of its predicates may match; the controller's cell also accepts the machine's own block by itself. No controller at all is a null crash while loading.
- A predicate path is `built-in(built-in:any)`, `built-in(built-in:air)` or `file(./<path under the game folder>.predicate.nbt)`. LDLib2 reads such a file from any folder. A path that resolves to nothing is **dropped silently**, so the cell can never match.
- A predicate file is `{data: {type, ...fields}, type: "predicate"}`, fields flat beside the inner `type`. An unknown inner `type` reads as "any block", an unknown ID in `blocks` as air, an unknown fluid as "no fluid" (any dry block matches), and an unknown block in `blockstates` disables the predicate with a log warning. An empty list falls back to an example (barrier, water or `#minecraft:sand`).
- `layer_axis` (`X|Y|Z`, uppercase, default `Y`) names the axis whose slices `aisle_repetitions` counts (an **int array** of min, max pairs; a list reads as empty). `shape_infos` may be left out: previews are then made, varying one repeating slice at a time.
- **Repeats are greedy.** The matcher takes another repeat whenever the next slice fits, up to max, and never steps back. If the slice after a repeating one could pass as a repeat, the structure forms only at its largest or never.
- **Counts survive a failed repeat.** Each try for one more repeat counts its blocks again, so a `minCount` or `maxCount` predicate that may stand in both slices can be counted several times over.
- A predicate's counts are kept per predicate file, over every cell that names it. `minLayerCount` and `maxLayerCount` are read only when `minCount` or `maxCount` is set too.
- The machine enters the state `formed` when the structure is complete. MBD2 first reads the structure's cells, 20 a tick, then checks again only when one of them changes. With a `catalyst` it forms only when a player uses one.
- The controller must face sideways (`rotationState` `NON_Y_AXIS` or `NONE`): a vertical front throws while its blocks are tracked.

A **GeckoLib renderer** is `{type: "geckolib_model", data: {modelPath, texturePath, animationPath, ...}}`, whole file paths, with its named animations in `data._additional` (LDLib2's key for extra data). It draws nothing, and logs nothing, if any of the three files is missing. It exists only on the client: a dedicated server reads every renderer as empty.

## LDLib2 Persistence Rules & Silent Traps

1. **Java field names & sparse defaults:** Missing keys retain Java defaults and unknown keys are silently ignored. **Exception:** a state's `children` list is always cleared and rebuilt from NBT — omitting `children` (or `stateMachine`) strips default child states (`working`, `waiting`, `suspend`).
2. **Primitive types:** Booleans are bytes (`0b`/`1b`); `ResourceLocation` values are lowercase `ns:path` strings; `tools/mbd2-gen.js` encodes explicit numeric wrappers (`{"f": n}` float, `{"d": n}` double, `{"b": n}` byte, `{"l": n}` long).
3. **Enums fail silently to `null`:** LDLib2 reads `Enum.name()` (or `getSerializedName()` for `StringRepresentable`). Unknown names assign `null` with no warning. MBD2 enums (`RotationState`, `IO`, `RotationFacing`, `ConnectionType`) use **UPPERCASE** (`IN`, `OUT`, `BOTH`, `NONE`, not `IO`'s lowercase display field). Vanilla `Rarity` uses lowercase (`common`, `uncommon`, `rare`, `epic`).
4. **Toggle compounds (`IToggleConfigurable`):** `{ _enable: 1b, ... }`. **Omitting `_enable` decodes as disabled even when inner fields are populated.** Omitting the entire toggle key keeps Java defaults (enabled for `creativeTab` and root state `renderer`/`shape`/`lightLevel`; disabled elsewhere). Without `recipeLogicSettings` the loader reads `machineSettings` as an old format and turns recipe logic off, so always write it.
5. **Lists replace, never merge:** `traitDefinitions` and state `children` wipe the Java list before deserializing; unparseable elements become `null`.
6. **Polymorphic compounds:** Traits place fields flat beside `type`; renderers wrap fields inside `{ type, data: {...} }`.

## Checks Enforced by `tools/mbd2-gen.js`

Because MBD2 fails silently on almost every schema mistake, `node tools/mbd2-gen.js` validates every spec before writing (use `--check` for byte-identical drift verification and `--decode <file>` to inspect any `.sm`/`.cm`/NBT file):

1. Uncompressed NBT compound root.
2. Required lowercase `id`, unique across all `.sm`/`.cm`/`.mb` files (duplicates throw `IllegalStateException` at startup), non-colliding with other mods, and confirmed in `reference/dumps/` or `extra-ids.txt`.
3. Every trait `type` is one of the 6 installed types; trait `name` values are unique and stable.
4. Every enum string matches an exact Java enum member name.
5. Every toggle includes `_enable`, and `children` is written. **The tool does not read scripts:** check yourself that each name passed to `setMachineState` is in `children`.
6. Every renderer `type` is registered; every referenced model ID and its textures exist, and for `geckolib_model` its three files, keys, animation names and loop types.
7. Zero unparseable list elements; omit `blueprints`, `photonFXs`, and `proxyControllerCapabilities`.
8. For `.cm`: `{ type: "!create_rotation" }` appears first in `traitDefinitions`, root `rotationRenderer` is set explicitly, and `rotationState` agrees with `frontRotation`.
9. Explicit `recipeLogicSettings: { _enable: 0b }` when recipeless, and explicit `hasUI`: use `0b` for inert blocks, or **`1b` when a KubeJS `onOpenUI` script intercepts right-clicks** (calling `e.event.setCanceled(true)` on the server) so the client returns `SUCCESS` instead of predicting held-item placement.
10. For `.mb`: a `formed` state, a rectangular drawing with one controller, every symbol and predicate defined and used, real blocks, block tags and fluids, repeats that fit the axis and can't swallow the next slice, a sideways controller, and counts each single predicate can meet (not whether several capped ones together fill every cell).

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

- Verify a generated `.mb` file in game (`.cm` is live-verified by `gas_vent`, `.sm` by `h12_machine`; the generator writes no `.rt`).

## Sources

- `tools/mbd2-gen.js`, Multiblocked2 `21.1.3` source (`972c48a`), LDLib2 `2.2.46.a` (`6cc1f974`), and decoded editor ground truth (`new.sm`).
- Archived v1 monolith: [archive/v1-snapshots/apis/mbd2-file-format.md](../../archive/v1-snapshots/apis/mbd2-file-format.md).
