# Multiblocked2 machine specs

This folder holds the source of every Multiblocked2 (MBD2) machine in the pack: one JSON spec per machine in
`machines/<name>.json`. No machine is made by hand in MBD2's editor (the author's call, 2026-11-21).
`tools/mbd2-gen.js` turns each spec into the plain NBT file MBD2 loads. The file format, every key, enum and
default, and what MBD2 fails on silently are in [MBD2 machine file format](../knowledge/technical/mbd2/mbd2-file-format.md);
kinetic machines in [MBD2 kinetic machines](../knowledge/technical/mbd2/mbd2-kinetic.md).

## A spec

```json
{
  "kind": "create_machine",
  "name": "gas_vent",
  "comment": "optional, ignored",
  "definition": { "id": "faetouched:gas_vent", "kineticMachineSettings": { "torque": { "f": 4 } } }
}
```

- `kind`: `create_machine` (a Create kinetic machine, `.cm`), `machine` (a single machine, `.sm`) or `multiblock`
  (a structure of blocks around a controller, `.mb`; see below).
- `gate` (optional): a file under `minecraft/`, such as `local/multiblock-test.json`. The spec is left out while that file is
  missing, empty or `null`, so a throwaway test machine stays off in normal play.
- `name`: the spec's own file name without `.json`; also the output's file name.
- `definition`: the `data.definition` tree, keys in the order they are written.

JSON to NBT: a string is TAG_String; `true`/`false` TAG_Byte 1/0; an integer TAG_Int; `{"f": n}` TAG_Float;
`{"d": n}` TAG_Double; `{"b": n}` TAG_Byte; `{"l": n}` TAG_Long (a string for values past 2^53);
`{"int_array": [n, ...]}` TAG_Int_Array; an array TAG_List
(one element type; an empty array is a list of TAG_End, as the editor writes it); an object TAG_Compound. A bare
non-integer number is an error: write `{"f": n}` or `{"d": n}`. An object with exactly one key `f`, `d`, `b` or `l`
holding a number is always read as a typed number, never as a compound.

The generator wraps the definition in the editor's envelope (`meta {suffix, version: "1.0", name}`, `data
{definition}`) and writes uncompressed big-endian NBT to `minecraft/ldlib2/assets/mbd2/<create_machine|machine|multiblock>/<name>.<cm|sm|mb>`.

## A multiblock

A `multiblock` spec adds two keys beside `definition`. [multiblock_test.json](machines/multiblock_test.json) is a whole example.

```json
"predicates": {
  "casing": { "type": "blocks", "blocks": ["minecraft:stone_bricks"] },
  "hatch": { "type": "blocks", "blocks": ["minecraft:dropper"], "minCount": 1, "maxCount": 1 }
},
"pattern": {
  "layers": [["CCC", "CCC"], ["C@C", "CCC"]],
  "layerAxis": "Y",
  "repeats": [[1, 3], [1, 1]],
  "key": { "C": ["casing", "hatch"] }
}
```

- `layers` go from bottom to top. A layer's rows go from north to south and a row's characters from west to east, with the
  controller facing north: **the first row is the machine's front**. In the world the structure turns with the controller.
- `@` is the controller (exactly one), a space is any block, `.` is air. Every other character is in `key`: one predicate name,
  or a list of which any one may stand there.
- `repeats` (optional) gives `[min, max]` for each slice along `layerAxis` (default `Y`, so one pair a layer): that slice may
  be built that many times over. The controller's own slice can't repeat. MBD2 takes one more repeat whenever it fits and never
  steps back, so the slice after a repeating one must differ in at least one cell: draw hollows with `.`, not a space.
  Keep a counted block (`minCount`, `maxCount`) out of either the repeating slice or the one after it, where it can be
  counted several times over; the generator warns.
- `predicates` are named block tests, by `type`: `blocks` (`blocks`), `tags` (block `tags`, no `#`), `blockstates` (`states`:
  `{Name, Properties}`), `partial_state` (`block` and `requirements`: `{property, value}`), `fluids` (`fluids`). All may add
  `minCount`, `maxCount` (over the whole structure, however many symbols name the predicate), `minLayerCount`, `maxLayerCount`,
  `previewCount`, `io`, `slotName`, `recipeLogics`, `nbt`, `controllerNbt`, `controllerFront`, `rotateFollowController`, `allowOpenUI`.
- `"schematic": true` (optional, beside `pattern`) also writes the frame as a Create schematic, as drawn and facing north, to
  `minecraft/schematics/<name>.nbt` (the player's copy) and `schematics/uploaded/faetouched/` (the server's). A symbol gives its
  first predicate's first block; one that names a tag is a slot the player fills, and stays empty.
- `definition` needs a state named `formed`; `multiblockSettings` is optional.

Each predicate is written to its own file, `minecraft/ldlib2/assets/mbd2/predicate/<name>/<predicate>.predicate.nbt`, which the
`.mb` names by path: ship them together. `tooltips` and `proxyWhileFormed` are refused until something needs them. No dump lists
block properties, so they go unchecked: a wrong one in `partial_state` never matches, and in `blockstates`, which compares the
whole state, a wrong or missing one silently means the block's default. Prefer `partial_state`.

## A GeckoLib model

Any state's `renderer` may be a `geckolib_model` in place of `json_model`:

```json
"value": { "type": "geckolib_model", "data": {
  "modelPath": "faetouched:geo/kiln.geo.json",
  "texturePath": "faetouched:textures/block/kiln.png",
  "animationPath": "faetouched:animations/kiln.animation.json",
  "scheduleStateAnimation": true,
  "_additional": [{ "name": "working", "stages": [{ "animationName": "burn", "loopType": "LOOP" }] }]
} }
```

`_additional` is the list of named animations. With `scheduleStateAnimation` the one named like the machine's current state
plays; otherwise a script triggers it by name. All three files must exist, the animation file even for a still model: without
one of them the machine is invisible.

## Running it

```
node tools/mbd2-gen.js                 validate every spec, then write every output
node tools/mbd2-gen.js --check         validate and compare each output byte for byte; writes nothing
node tools/mbd2-gen.js --decode <file> print any .sm/.cm/NBT file as a tree with tag types
```

- Every spec is validated before anything is written; one error in any spec writes nothing. Each error is named
  (`ERROR CM_ROTATION_TRAIT machines/gas_vent.json: ...`): the id (format, namespace, one of the pack's own
  namespaces from `.claude/knowledge.json` so it can't clash with another mod's block, confirmed in
  `reference/dumps/`, unique across the specs and the machine files already on disk), sound and creative tab ids
  (confirmed like any id: MBD2 silently drops an unknown one), enum names, trait types and
  names, toggles without `_enable`, renderer types, model, texture and animation files, fluid filter tags, forbidden keys, the
  keys every machine must write, the `.cm` rules, and a multiblock's drawing, predicates and counts (including counts that
  could never be met). A new machine's id is confirmed by adding it to
  `reference/dumps/extra-ids.txt`, or the `extra-ids-<system>.txt` of its system, with a comment naming its spec.
- Only `create_machine/`, `multiblock/` and `predicate/` of `minecraft/ldlib2/assets/mbd2/` are in git, and only they are
  copied to a test server (`MACHINE_FOLDERS` in `tools/headless-test.js`). A multiblock with a `gate` is left out of both: name
  its `.mb`, its predicate folder and its schematic in `.gitignore`; test servers go by the spec.
- A `kind: machine` spec writes to `machine/`, which is still ignored: the generator warns, and `machine/` must be added to the `.gitignore` chain before the first `.sm` is committed (it also holds the editor's
  test file `new.sm`, which must stay out), and to `MACHINE_FOLDERS`, or test servers won't have it.
- `--check` exits 1 if an output is missing or differs from what its spec gives (the first differing byte is
  printed); use it before committing and in review.
- `--decode` reports a gzipped file, which MBD2 skips silently. Decoding an editor-saved file and comparing it with
  a generated one catches format changes after an MBD2 update.
- Tests: `node tools/test-mbd2-gen.js` (round trip, the format concept's minimal `.cm`, a `.mb` read back with Multiblocked2's
  own cell order, one failing spec per validation rule, `--check`, decoding the editor's `new.sm`). They run in a temporary folder
  (`$MBD2_GEN_TEST_DIR`, or the system temp folder), never in `machines/`.

## In game

MBD2 loads `minecraft/ldlib2/assets/mbd2/`. A new machine, a removed one or a changed id needs a full restart;
edits to states, renderers, traits and kinetic settings reload with `/mbd2 reload_machine_projects` (singleplayer,
permission level 2); `blockProperties` need a restart.
